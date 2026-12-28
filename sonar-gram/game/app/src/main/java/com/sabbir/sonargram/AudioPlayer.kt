package com.sabbir.sonargram

/** Blocking sink. Exclusively owned and closed by the renderer thread. */
interface StereoOutput : AutoCloseable {
    fun write(pcm: ShortArray, count: Int)
    fun drain()
}

/** Thread-safe control surface. No device calls, cache creation or joins on the UI thread. */
class AudioPlayer(private val asset: ((String)->java.io.InputStream)?=null,private val open: () -> StereoOutput) : AutoCloseable {
    private data class Snapshot(val seed: Long, val world: AudioWorld, val levels: AudioLevels)
    private var state = Snapshot(0,AudioWorld(),AudioLevels(mute=true))
    private var running = false; private var closed = false; private var busy = false
    private var retryAt = 0L
    private var cached: AudioMixer? = null; private var cachedSeed = 0L
    private val queue = arrayOfNulls<AudioAction>(12); private val pans = FloatArray(12)
    private var pending = 0
    @Volatile var failures = 0; private set
    @Volatile var lastError: String? = null; private set
    private fun enabled() = running && !closed && state.levels.masterGain() > 0f
    private fun needsOutput() = enabled() && (pending > 0 || state.levels.ambientGain()>0f || state.levels.musicGain()>0f)

    @Synchronized fun update(seed: Long, world: AudioWorld, levels: AudioLevels) {
        if (closed) return
        if (seed != state.seed || levels.masterGain() == 0f) pending = 0
        state = Snapshot(seed,world,levels)
        startIfNeeded()
    }
    @Synchronized fun resume() { running = true; startIfNeeded() }
    @Synchronized fun pause() { running = false; pending = 0 }
    @Synchronized override fun close() { closed = true; pending = 0; if (!busy) cached = null }
    @Synchronized fun isIdle() = !busy
    @Synchronized fun play(action: AudioAction, pan: Float = 0f) {
        if (!enabled() || (if (action.ui) state.levels.ui else state.levels.sfx).unit() == 0f) return
        var lowest = 0
        for (i in 0 until pending) {
            if (queue[i] == action) return
            if (queue[i]!!.priority < queue[lowest]!!.priority) lowest = i
        }
        val slot = if (pending < queue.size) pending++ else {
            if (queue[lowest]!!.priority >= action.priority) return
            lowest
        }
        queue[slot] = action; pans[slot] = pan
        startIfNeeded()
    }
    private fun failed(t: Throwable) {
        failures++; lastError = t.javaClass.simpleName
        pending = 0; retryAt = System.nanoTime() + 5_000_000_000L
    }
    private fun startIfNeeded() {
        if (busy || !needsOutput()) return
        if (retryAt != 0L && System.nanoTime()-retryAt < 0) { pending = 0; return }
        busy = true
        try {
            Thread({ pump() },"sonar-village-mix").apply { isDaemon = true; start() }
        } catch (e: Throwable) { busy = false; failed(e) }
    }
    private fun pump() {
        val bank=asset?.let { BankStream(it) }
        var output: StereoOutput? = null
        try {
            val initial = synchronized(this) { state }
            val mixer = cached?.takeIf { cachedSeed == initial.seed } ?: run {
                cached = null
                AudioMixer(initial.seed,System.nanoTime()).also { cachedSeed = initial.seed; cached = it }
            }
            if (synchronized(this) { !needsOutput() || state.seed != initial.seed }) return
            val sink = open(); output = sink
            val block = ShortArray(512*2)
            mixer.resume()
            var applied: Snapshot? = null
            var quiet = 0
            while (true) {
                val current = synchronized(this) { if (enabled() && state.seed == initial.seed) state else null } ?: break
                if (current !== applied) { mixer.update(current.world,current.levels); applied = current }
                synchronized(this) {
                    if (state === current && enabled()) {
                        for (i in 0 until pending) mixer.play(queue[i]!!,pans[i])
                        pending = 0
                    }
                }
                mixer.render(block)
                bank?.mix(current.world.month/2,current.levels.ambientGain()*current.levels.masterGain(),block)
                sink.write(block,block.size)
                if (current.levels.musicGain() == 0f && current.levels.ambientGain() == 0f && mixer.actionCount == 0) {
                    if (++quiet >= 13) break
                } else quiet = 0
            }
            mixer.pause(); mixer.render(block); sink.write(block,block.size); sink.drain()
        } catch (t: Throwable) {
            synchronized(this) { cached = null; failed(t) }
        } finally {
            bank?.close()
            try { output?.close() } catch (t: Throwable) { synchronized(this) { failed(t) } }
            synchronized(this) {
                if (closed) cached = null
                busy = false; startIfNeeded()
            }
        }
    }
}
