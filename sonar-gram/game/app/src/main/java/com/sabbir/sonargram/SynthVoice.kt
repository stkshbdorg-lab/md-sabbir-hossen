package com.sabbir.sonargram

import kotlin.math.*

internal const val RATE = 22050
internal fun Float.safe(fallback: Float = 0f) = if (isFinite()) this else fallback
internal fun Float.unit() = safe().coerceIn(0f, 1f)
internal fun frames(seconds: Float) = (seconds.safe(.1f).coerceIn(.005f, 8f) * RATE).roundToInt()
internal fun pitch(hz: Float) = hz.safe(440f).coerceIn(35f, 6400f)
internal fun edge(i: Int, size: Int, attack: Int = 40, release: Int = 240): Float =
    min(1f, min(i.toFloat() / attack, (size - 1 - i).toFloat() / release)).coerceAtLeast(0f)

/** Phase in cycles. Linear interpolation keeps the small table usable for slow LFOs too. */
internal object WaveTable {
    private val lut = FloatArray(2049) { sin(it * PI / 1024).toFloat() }
    fun sine(phase: Float): Float {
        val x = (phase - floor(phase)) * 2048f
        val n = x.toInt().coerceIn(0, 2047)
        return lut[n] + (lut[n + 1] - lut[n]) * (x - n)
    }
}

enum class Waveform { SINE, TRIANGLE, SOFT_SQUARE }
class Oscillator {
    private var phase = 0f
    fun next(hz: Float, shape: Waveform = Waveform.SINE): Float {
        val p = phase
        phase += hz.safe().coerceIn(0f, RATE * .45f) / RATE
        if (phase >= 1f) phase -= 1f
        return when (shape) {
            Waveform.SINE -> WaveTable.sine(p)
            Waveform.TRIANGLE -> 1f - 4f * abs(p - .5f)
            Waveform.SOFT_SQUARE -> {
                val s = WaveTable.sine(p)
                s * (1.5f - .5f * s * s)
            }
        }
    }
}

/** Independent deterministic sources. No shared Random or allocations on the sample path. */
class GrainNoise(seed: Long) {
    private var state = (seed xor (seed ushr 32)).toInt().let { if (it == 0) 1234567 else it }
    private var a = 0f; private var b = 0f; private var c = 0f; private var walk = 0f
    init { repeat(5) { uniform() } } // decorrelate the first draw of neighbouring village seeds
    fun uniform(): Float {
        var x = state
        x = x xor (x shl 13); x = x xor (x ushr 17); x = x xor (x shl 5)
        state = x
        return (x ushr 8) * (1f / 16777216f)
    }
    fun white() = uniform() * 2f - 1f
    fun pink(): Float {
        val w = white()
        a = .997f * a + .038f * w
        b = .963f * b + .14f * w
        c = .68f * c + .42f * w
        return ((a + b + c + .32f * w) * .48f).coerceIn(-1f, 1f)
    }
    fun brown(): Float {
        walk = (.994f * walk + .065f * white()).coerceIn(-1f, 1f)
        return walk
    }
}

class OnePole(cutoffHz: Float) {
    private val k = 1f - exp(-6.2831853f * cutoffHz.safe(500f).coerceIn(2f, RATE * .45f) / RATE)
    private var z = 0f
    fun low(x: Float): Float {
        z += k * (x.safe().coerceIn(-16f,16f) - z)
        return z
    }
    fun high(x: Float) = x.safe().coerceIn(-16f,16f) - low(x)
}

/** Constant peak gain resonator for roof drops, gusts and vocal formants. */
class BandPass(hz: Float, q: Float) {
    private val w = 6.2831853f * pitch(hz) / RATE
    private val alpha = sin(w) / (2f * q.safe(1f).coerceIn(.25f, 25f))
    private val b = alpha / (1f + alpha)
    private val a1 = -2f * cos(w) / (1f + alpha)
    private val a2 = (1f - alpha) / (1f + alpha)
    private var z1 = 0f; private var z2 = 0f
    fun next(x: Float): Float {
        val u = b * x.safe().coerceIn(-8f,8f)
        val y = (u + z1).safe()
        z1 = z2 - a1 * y; z2 = -u - a2 * y
        return y
    }
}

/** Segment lengths in seconds. Compress all three timed segments for short notes. */
class Adsr(size: Int, attack: Float, decay: Float, sustain: Float, release: Float) {
    private val last = size.coerceIn(4, 8 * RATE) - 1
    private val a = attack.unitSeconds(); private val d = decay.unitSeconds(); private val r = release.unitSeconds()
    private fun Float.unitSeconds() = safe().coerceIn(0f, 8f) * RATE
    private val scale = min(1f, (last - 2f) / max(1f, a + d + r))
    private val rise = max(1, (a * scale).toInt())
    private val fall = max(1, (r * scale).toInt())
    private val drop = max(1, (d * scale).toInt())
    private val hold = sustain.unit()
    fun at(i: Int): Float = when {
        i <= 0 || i >= last -> 0f
        i < rise -> i.toFloat() / rise
        i < rise + drop -> 1f - (1f - hold) * (i - rise) / drop
        i > last - fall -> hold * (last - i) / fall
        else -> hold
    }
}

class Modulation {
    private val lfo = Oscillator()
    fun vibrato(hz: Float, rate: Float, depth: Float) = pitch(hz) * (1f + lfo.next(rate) * depth.unit() * .05f)
    fun tremolo(rate: Float, depth: Float) = 1f - .5f * depth.unit() * (1f + lfo.next(rate))
}

class Echo(seconds: Float, feedback: Float) {
    private val line = FloatArray(frames(seconds.safe().coerceAtMost(.5f)))
    private val gain = feedback.unit().coerceAtMost(.85f)
    private val damping = OnePole(3200f)
    private var pos = 0
    /** Wet return only. */
    fun next(x: Float): Float {
        val y = line[pos]
        line[pos] = x.safe().coerceIn(-1f, 1f) + gain * damping.low(y)
        if (++pos == line.size) pos = 0
        return y
    }
}

object SynthVoice {
    const val SAMPLE_RATE = RATE
    fun left(pan: Float) = sqrt(.5f - .5f * pan.safe().coerceIn(-1f,1f))
    fun right(pan: Float) = left(-pan)
    /** Unity below -3.35 dBFS. Smooth knee, asymptote below full scale. */
    fun limit(x: Float): Float {
        val mag = abs(x.safe())
        if (mag <= .68f) return x.safe()
        val t = mag - .68f
        return sign(x) * (.68f + .29f * (t / (.29f + t)))
    }
    fun pcm(x: Float) = (limit(x) * 32767f).roundToInt().toShort()

    fun flute(hz: Float, seconds: Float, seed: Long = 17): ShortArray {
        val n = frames(seconds); val f = pitch(hz); val air = GrainNoise(seed)
        val env = Adsr(n,.078f,.12f,.82f,.21f)
        val noise = BandPass(1900f, .8f); val vib = Modulation(); val amp = Modulation()
        val body = Oscillator(); val overtone = Oscillator(); val room = Echo(.106f,.23f)
        return ShortArray(n) { i ->
            val t = i.toFloat()/RATE
            val v = vib.vibrato(f, 4.85f, .094f * min(1f,t*4)) * (1f - .026f * max(0f,1f-t*13))
            val x = env.at(i) * ((.64f * body.next(v) + .113f * overtone.next(v*2)) * amp.tremolo(3.3f,.09f) +
                noise.next(air.white()) * (.065f + .16f * max(0f,1f-t*8)))
            pcm(x + .14f * room.next(x) * edge(i,n,10,1800))
        }
    }

    /** Karplus–Strong with fractional delay, bridge damping and DC removal. */
    fun pluck(hz: Float, seconds: Float, seed: Long = 43): ShortArray {
        val n = frames(seconds); val rng = GrainNoise(seed)
        val length = RATE / pitch(hz) - .5f
        val delay = length.toInt(); val frac = length - delay
        val ring = FloatArray(delay + 2) { rng.white() }
        var p = 0; var prev = 0f
        val dc = OnePole(65f); val tone = OnePole(3800f)
        return ShortArray(n) { i ->
            val j = (p + 2) % ring.size
            val y = ring[j] + (ring[(p+1) % ring.size] - ring[j]) * frac
            ring[p] = .496f * (y + prev); prev = y
            if (++p == ring.size) p = 0
            pcm(1.22f * tone.low(dc.high(y)) * edge(i,n,24,min(1500,n/3)))
        }
    }

    fun drum(hz: Float, seconds: Float, seed: Long = 59): ShortArray {
        val n = frames(seconds); val f = pitch(hz); val rng = GrainNoise(seed)
        val bass = Oscillator(); val skin = Oscillator(); val slap = BandPass(1480f,1.2f)
        var body = 1f; var hit = 1f
        return ShortArray(n) { i ->
            val base = f * (1f + .83f * hit)
            val x = .67f * bass.next(base) + .23f * skin.next(1.58f * base) + .62f * hit * slap.next(rng.white())
            hit *= .996f; body *= .99951f
            pcm(x * body * edge(i,n,17,400))
        }
    }

    fun bell(hz: Float, seconds: Float): ShortArray {
        val n = frames(seconds); val f = pitch(hz)
        val a = Oscillator(); val b = Oscillator(); val c = Oscillator(); val d = Oscillator()
        var e = 1f
        return ShortArray(n) { i ->
            val y = .44f*a.next(f) + .21f*b.next(f*1.006f) +
                e*(.19f*c.next(2.71f*f) + e*.12f*d.next(4.13f*f))
            e *= .999855f
            pcm(y * e * edge(i,n,65,min(2500,n/3)))
        }
    }

    fun harmonium(hz: Float, seconds: Float): ShortArray {
        val n = frames(seconds); val f = pitch(hz); val env = Adsr(n,.21f,.17f,.82f,.34f)
        val a = Oscillator(); val b = Oscillator(); val c = Oscillator(); val pump = Modulation()
        val lp = OnePole(2100f)
        return ShortArray(n) { i ->
            val reed = .35f*a.next(f,Waveform.SOFT_SQUARE) + .31f*b.next(1.004f*f) + .15f*c.next(2f*f)
            pcm(lp.low(reed) * env.at(i) * pump.tremolo(.86f,.22f))
        }
    }
}
