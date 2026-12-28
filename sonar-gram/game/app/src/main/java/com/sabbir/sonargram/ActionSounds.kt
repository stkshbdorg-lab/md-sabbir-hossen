package com.sabbir.sonargram

import kotlin.math.*

enum class AudioAction(val priority: Int = 2, val ui: Boolean = false) {
    SOW, HARVEST, HAMMER, BAMBOO, TIN, COIN, SALE, DOCK, DEPART,
    BUY_ANIMAL, COW, GOAT, DUCK, CHOP, FISH, BUY_LAND, UPGRADE(3), QUEST(4), LEVEL_UP(4),
    PROMO_OK(3), PROMO_INVALID(3), FLOOD_WARNING(5), FESTIVAL_DRUM(3), ERROR(3),
    CLICK(1,true), HOVER(0,true), BACK(1,true)
}

/** Tiny additive editor used only when building the immutable bank. Times in milliseconds. */
internal class Clip(ms: Int, seed: Long) {
    private val data = FloatArray(frames(ms * .001f))
    private val random = GrainNoise(seed)
    fun add(at: Int, pcm: ShortArray, gain: Float) {
        val offset = at * RATE / 1000
        for (i in 0 until min(pcm.size,data.size-offset)) data[offset+i] += pcm[i] * (gain/32768f)
    }
    fun sweep(at: Int, ms: Int, from: Float, to: Float, gain: Float, decay: Float = 2f,
              shape: Waveform = Waveform.SINE, wobble: Float = 0f, rise: Int = 45) {
        val start = at * RATE / 1000; val n = ms * RATE / 1000
        val osc = Oscillator(); val vib = Oscillator()
        var amp = gain; val k = exp(-decay/n)
        for (i in 0 until min(n,data.size-start)) {
            val f = from + (to-from) * i / n
            data[start+i] += amp * edge(i,n,rise,min(n/3,1400)) * osc.next(f * (1f + wobble*vib.next(7.2f)),shape)
            amp *= k
        }
    }
    fun rustle(at: Int, ms: Int, hz: Float, gain: Float, q: Float = .8f) {
        val start = at * RATE / 1000; val n = ms * RATE / 1000
        val bp = BandPass(hz,q); var amp = gain; val k = exp(-3.3f/n)
        for (i in 0 until min(n,data.size-start)) {
            data[start+i] += bp.next(random.white()) * amp * edge(i,n,60,min(350,n/3))
            amp *= k
        }
    }
    fun splash(at: Int) {
        rustle(at,360,920f,.68f); rustle(at+45,210,2650f,.31f)
        repeat(9) {
            val f = 290f + 880f*random.uniform()
            sweep(at + (random.uniform()*180).toInt(),76,f,f*1.65f,.115f,3f)
        }
    }
    fun finish() = ShortArray(data.size) { SynthVoice.pcm(data[it] * edge(it,data.size,14,160)) }
}

object ActionSounds {
    fun render(action: AudioAction, seed: Long = 47): ShortArray {
        val rng = GrainNoise(seed + action.ordinal*9187L)
        val p = .975f + .05f * rng.uniform()
        val ms = when (action) {
            AudioAction.HOVER,AudioAction.CLICK -> 85
            AudioAction.BACK,AudioAction.ERROR -> 190
            AudioAction.FLOOD_WARNING,AudioAction.LEVEL_UP,AudioAction.COW,AudioAction.FESTIVAL_DRUM -> 930
            AudioAction.QUEST,AudioAction.UPGRADE,AudioAction.SALE,AudioAction.DEPART,AudioAction.GOAT -> 670
            else -> 440
        }
        return with(Clip(ms,seed)) {
            fun chime(at: Int, f: Float, gain: Float = .46f) = add(at,SynthVoice.bell(f*p,.31f),gain)
            fun beat(at: Int, f: Float, gain: Float = .62f) = add(at,SynthVoice.drum(f*p,.26f,seed),gain)
            fun tap(at: Int, f: Float, gain: Float = .5f) {
                sweep(at,125,f*p,.86f*f*p,gain,5f); rustle(at,87,1450f,.42f*gain)
            }
            when (action) {
                AudioAction.SOW -> repeat(6) { rustle(37*it,95,1800f+600*rng.uniform(),.33f); tap(37*it,470f+it*48,.14f) }
                AudioAction.HARVEST -> {
                    repeat(3) { rustle(it*53,200,1350f+570*it,.57f) }
                    add(118,SynthVoice.pluck(520f*p,.31f,seed),.73f)
                }
                AudioAction.HAMMER -> { tap(0,235f,.76f); tap(185,197f,.7f); chime(185,1240f,.13f) }
                AudioAction.BAMBOO -> { rustle(0,105,2100f,.6f); tap(43,650f); tap(98,395f); tap(224,282f,.29f) }
                AudioAction.TIN -> { rustle(0,212,3400f,.41f); chime(14,712f,.29f); chime(36,1017f,.26f); tap(136,318f) }
                AudioAction.COIN -> { chime(0,1080f); chime(68,1610f,.32f) }
                AudioAction.SALE -> { tap(0,320f); chime(92,792f); chime(162,1056f); chime(238,1320f) }
                AudioAction.DOCK -> { splash(0); tap(157,153f,.59f); tap(258,315f,.32f) }
                AudioAction.DEPART -> { sweep(0,263,270f*p,182f,.21f,2f,Waveform.TRIANGLE,.025f); splash(211) }
                AudioAction.BUY_ANIMAL -> { chime(0,880f); sweep(77,330,206f*p,286f,.27f,1f,Waveform.SOFT_SQUARE,.04f,450) }
                AudioAction.COW -> {
                    sweep(0,900,139f*p,91f,.46f,.45f,Waveform.SOFT_SQUARE,.018f,3200)
                    sweep(0,900,278f*p,182f,.25f,.75f,Waveform.SINE,.018f,2800)
                }
                AudioAction.GOAT -> repeat(2) { sweep(it*265,256,389f*p,254f,.39f,.5f,Waveform.TRIANGLE,.084f,640) }
                AudioAction.DUCK -> repeat(2) { sweep(it*182,144,530f*p,296f,.32f,1f,Waveform.SOFT_SQUARE,.025f,310); rustle(it*182,131,880f,.38f) }
                AudioAction.CHOP -> { rustle(0,224,1320f,.51f); tap(92,167f,.78f); rustle(178,246,620f,.42f) }
                AudioAction.FISH -> { splash(0); sweep(183,174,600f*p,1012f,.19f,3f) }
                AudioAction.BUY_LAND -> { beat(0,105f); add(100,SynthVoice.pluck(329f*p,.31f,seed),.74f); chime(175,660f) }
                AudioAction.UPGRADE -> { tap(0,250f); chime(103,440f); chime(202,660f); chime(326,880f) }
                AudioAction.QUEST -> { chime(0,587f); chime(136,880f); chime(292,1174f); beat(289,147f,.38f) }
                AudioAction.LEVEL_UP -> { beat(0,130f); chime(54,392f); chime(165,494f); chime(274,587f); chime(470,784f,.57f) }
                AudioAction.PROMO_OK -> { sweep(0,136,590f*p,780f,.26f); chime(109,987f) }
                AudioAction.PROMO_INVALID -> { tap(0,354f); sweep(95,253,264f*p,153f,.34f,2f) }
                AudioAction.FLOOD_WARNING -> repeat(2) { sweep(it*410,349,318f*p,463f,.36f,.52f,Waveform.SOFT_SQUARE,.012f,940) }
                AudioAction.FESTIVAL_DRUM -> { beat(0,105f); beat(167,221f,.41f); beat(246,255f,.33f); beat(381,126f); beat(592,184f) }
                AudioAction.ERROR -> sweep(0,188,275f*p,152f,.32f,2f,Waveform.SINE,0f,193)
                AudioAction.CLICK -> sweep(0,74,810f*p,555f,.31f,4f)
                AudioAction.HOVER -> sweep(0,63,658f*p,713f,.15f,3f)
                AudioAction.BACK -> { tap(0,543f,.22f); tap(65,398f,.21f) }
            }
            finish()
        }
    }
}
