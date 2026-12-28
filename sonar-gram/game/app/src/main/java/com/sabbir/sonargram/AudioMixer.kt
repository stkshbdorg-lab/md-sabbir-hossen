package com.sabbir.sonargram

import kotlin.math.*

data class AudioLevels(
    val master: Float = .88f, val sfx: Float = .8f, val ambient: Float = .5f,
    val music: Float = .34f, val ui: Float = .8f, val mute: Boolean = false,
    val ambientOn: Boolean = true, val musicOn: Boolean = true, val prayerOn: Boolean = false
) {
    fun masterGain() = if (mute) 0f else master.unit()
    fun ambientGain() = if (ambientOn) ambient.unit() else 0f
    fun musicGain() = if (musicOn) music.unit() else 0f
}

/** Linear sample ramp. Repeated identical snapshots must not restart a fade. */
internal class Glide(private val length: Int, initial: Float = 0f) {
    var value = initial; private set
    var target = initial; private set
    private var left = 0; private var delta = 0f
    fun to(x: Float, samples: Int = length) {
        val next = x.unit()
        if (next == target) return
        target = next; left = max(1,samples); delta = (target-value)/left
    }
    fun tick(): Float {
        if (left > 0) value = if (--left == 0) target else value + delta
        return value
    }
}

/** Bounded mono readers with stereo placement. An evicted voice leaves a short declick tail. */
internal class VoicePool(limit: Int) {
    private class Voice {
        lateinit var data: ShortArray
        var pos = 0f; var speed = 1f; var l = 0f; var r = 0f
        var rank = 0; var last = 0f; var tag = 0
    }
    private val slots = Array(limit) { Voice() }
    var size = 0; private set
    var left = 0f; private set
    var right = 0f; private set
    private var tailL = 0f; private var tailR = 0f
    fun start(data: ShortArray, gain: Float, speed: Float = 1f, pan: Float = 0f,
              priority: Int = 1, tag: Int = 0): Boolean {
        if (gain <= 0f || data.size < 2) return false
        val v: Voice
        if (size < slots.size) v = slots[size++] else {
            var old = slots[0]
            for (other in slots) if (other.rank < old.rank ||
                (other.rank == old.rank && other.pos > old.pos)) old = other
            if (old.rank > priority) return false
            retire(old); v = old
        }
        v.data = data; v.pos = 0f; v.speed = speed.safe(1f).coerceIn(.4f,2.2f)
        v.rank = priority; v.last = 0f; v.tag = tag
        v.l = SynthVoice.left(pan) * gain.unit()/32768f
        v.r = SynthVoice.right(pan) * gain.unit()/32768f
        return true
    }
    private fun retire(v: Voice) { tailL += v.last*v.l; tailR += v.last*v.r }
    private fun remove(i: Int) {
        val v = slots[i]; size--; slots[i] = slots[size]; slots[size] = v
    }
    fun cancel(tag: Int) {
        for (i in size-1 downTo 0) if (slots[i].tag == tag) { retire(slots[i]); remove(i) }
    }
    fun clear() { size = 0; tailL = 0f; tailR = 0f; left = 0f; right = 0f }
    fun tick() {
        var l = tailL; var r = tailR
        tailL = if (abs(l) < .000001f) 0f else l*.96f
        tailR = if (abs(r) < .000001f) 0f else r*.96f
        var i = 0
        while (i < size) {
            val v = slots[i]; val j = v.pos.toInt(); val data = v.data
            if (j >= data.size-1) { remove(i); continue }
            val x = data[j] + (data[j+1] - data[j]) * (v.pos-j)
            v.last = x; l += x*v.l; r += x*v.r
            v.pos += v.speed; i++
        }
        left = l; right = r
    }
}

/** Single rendering owner. For a thread-safe game-facing API use AudioPlayer. */
class AudioMixer(seed: Long, take: Long = 0L) {
    private val actions = Array(AudioAction.entries.size) { ActionSounds.render(AudioAction.entries[it], 417L) }
    private val effects = VoicePool(6); private val interfaceSounds = VoicePool(2)
    private val ambience = Ambience(seed, actions)
    private val score = VillageMusic(seed,take)
    private val random = GrainNoise(seed xor 0xA53B42)
    private val nextAllowed = LongArray(actions.size)
    private val master = Glide(900); private val sfx = Glide(400); private val ui = Glide(400)
    private val amb = Glide(4200); private val music = Glide(5400)
    private val transport = Glide(660); private val duck = Glide(144,1f)
    private var holdUntil = 0L; private var clock = 0L
    private var levels = AudioLevels()
    val cacheBytes: Int get() = actions.sumOf { it.size * 2 } + ambience.cacheBytes + score.cacheBytes
    internal val duckGain get() = duck.value
    internal val actionCount get() = effects.size + interfaceSounds.size
    internal val prayerCount get() = ambience.prayerCount
    init {
        setGains(levels)
        score.update(AudioWorld())
        resume()
    }

    private fun setGains(settings: AudioLevels) {
        levels = settings
        master.to(settings.masterGain()); sfx.to(settings.sfx); ui.to(settings.ui)
        amb.to(settings.ambientGain()); music.to(settings.musicGain())
    }
    fun update(world: AudioWorld, settings: AudioLevels = levels) {
        setGains(settings)
        ambience.update(world, settings.prayerOn, amb.target > 0f && master.target > 0f)
        score.update(world)
    }
    fun pause() { transport.to(0f, 441) }
    fun resume() { transport.to(1f, 1102) }
    fun play(action: AudioAction, pan: Float = 0f): Boolean {
        val id = action.ordinal
        val pool = if (action.ui) interfaceSounds else effects
        if (clock < nextAllowed[id] || master.target == 0f || transport.target == 0f ||
            (if (action.ui) ui.target else sfx.target) == 0f) return false
        val speed = .966f + random.uniform()*.068f
        val gain = (.86f + random.uniform()*.12f) * if (action.ui) .78f else .91f
        if (!pool.start(actions[id], gain, speed, pan, action.priority)) return false
        nextAllowed[id] = clock + if (action == AudioAction.HOVER) RATE/6 else RATE/16
        val target = when {
            action.priority >= 3 -> .26f
            action.ui -> .79f
            else -> .52f
        }
        if (target <= duck.target) {
            duck.to(target)
            holdUntil = max(holdUntil,clock + (actions[id].size/speed).toLong() + RATE/18)
        }
        return true
    }

    /** Interleaved PCM16. Keeps all timing in samples, independent of the caller's chunk size. */
    fun render(out: ShortArray, frames: Int = out.size / 2) {
        require(frames in 0..out.size/2)
        var p = 0
        repeat(frames) {
            val g = master.tick()*transport.tick()
            val fg = sfx.tick(); val ug = ui.tick(); val bg = amb.tick(); val mg = music.tick()
            if (clock == holdUntil) duck.to(1f, RATE/3)
            val d = duck.tick(); clock++
            if (bg == 0f || g == 0f) ambience.silenceCalls()
            if (g == 0f) {
                effects.clear(); interfaceSounds.clear()
                out[p++] = 0; out[p++] = 0
            } else {
                if (fg == 0f) effects.clear() else effects.tick()
                if (ug == 0f) interfaceSounds.clear() else interfaceSounds.tick()
                if (bg > 0f) ambience.tick()
                if (mg > 0f) score.tick()
                val bed = bg * (.44f + .56f*d)
                val song = mg * d
                val l = effects.left*fg + interfaceSounds.left*ug + ambience.left*bed + score.left*song
                val r = effects.right*fg + interfaceSounds.right*ug + ambience.right*bed + score.right*song
                out[p++] = SynthVoice.pcm(l*g); out[p++] = SynthVoice.pcm(r*g)
            }
        }
    }
}
