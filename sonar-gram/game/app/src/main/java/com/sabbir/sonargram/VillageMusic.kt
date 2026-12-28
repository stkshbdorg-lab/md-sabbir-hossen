package com.sabbir.sonargram

import kotlin.math.pow

/** Original modal phrases. seed fixes the village motif, take varies ornaments and rests. */
class VillageMusic(seed: Long, take: Long = 0L) {
    private val home = GrainNoise(seed xor 0xB61C31L)
    private val improv = GrainNoise(seed xor (take * 2971215073L) xor 0x163a60cL)
    private val tonic = (home.uniform()*4).toInt()-2
    private val motif = IntArray(8) { (home.uniform()*3).toInt()-1 }
    private val sombre = intArrayOf(0,1,3,5,7,8,10,12) // Bhairavi colours
    private val bright = intArrayOf(0,2,4,5,7,9,10,12) // Khamaj colours
    private val ratios = FloatArray(26) { 2f.pow((it-12)/12f) }
    private val flute = SynthVoice.flute(523.25f,1.94f)
    private val string = SynthVoice.pluck(293.66f,1.34f,712)
    private val second = SynthVoice.pluck(293.66f,.95f,119)
    private val low = SynthVoice.drum(102f,.41f)
    private val high = SynthVoice.drum(222f,.23f)
    private val reeds = SynthVoice.harmonium(196f,3.8f)
    internal val cacheBytes = 2*(flute.size+string.size+second.size+low.size+high.size+reeds.size)
    private val voices = VoicePool(7)
    private var world = AudioWorld()
    private var beat = 0; private var bar = 0; private var length = 6
    private var degree = (home.uniform()*3).toInt(); private var countdown = 0
    private var bpm = 68
    private val expression = Glide(RATE*2)
    var left = 0f; private set
    var right = 0f; private set

    internal fun update(w: AudioWorld) {
        world = w
        expression.to(.093f + .81f*w.light)
    }

    private fun pulse() {
        val w = world; val night = w.light < .22f
        val dawn = w.time < .35f && !night; val dusk = w.time > .704f && !night
        val festive = w.festival || w.harvest || w.month == 7
        val wet = w.monsoon || w.rain.unit() > .45f
        val day = !dawn && !dusk && !night
        if (beat == 0) {
            length = if (day && (festive || (!wet && !w.winter))) 8 else 6
            bpm = when {
                night -> 43
                dawn -> 58
                dusk -> 62
                festive -> 109
                wet -> 70
                w.winter -> 97
                else -> 86
            } + (w.happiness.coerceIn(0,100)-50)/12
        }
        val scale = if (wet || dawn || night) sombre else bright
        val first = beat == 0; val answer = beat == length/2
        val pause = bar%5 == 4 && !festive
        val accent = .89f + .11f*improv.uniform()
        val base = ratios[12+tonic]
        if (first && (dusk || wet || (night && bar%3 == 0) || (festive && day))) {
            voices.start(reeds,if (dusk) .31f else .17f,base*.892f,.12f,2)
            if (dusk) voices.start(reeds,.118f,base*1.337f,-.19f)
        }
        if (day && !pause) {
            // Six pulses grouped 3+3 or eight grouped 4+4, with unvoiced spaces.
            val bass = first || (length == 8 && beat == 5)
            val treble = answer || beat == length-1 || ((festive || w.winter) && beat == 2)
            if (bass || treble) {
                val strength = if (first) .48f else if (answer) .32f else .24f
                voices.start(if (bass) low else high, strength*accent*(if (wet) .66f else 1f),
                    .98f+.04f*improv.uniform(),-.15f)
            }
            if (first || answer || ((festive || w.winter) && beat%2 == 0)) {
                val ratio = base * if (answer) 1.4983f else 1f
                voices.start(string,.78f*accent,ratio,.23f,2)
                if (festive || w.winter) voices.start(second,.46f,ratio*1.006f,-.21f)
            }
        }
        val lead = when {
            night -> false
            dawn -> first || beat%2 == 0
            dusk -> answer || first
            day -> beat%2 == 1 || (first && festive)
            else -> false
        }
        if (lead && !pause && (first || improv.uniform() > if (dusk) .45f else .16f)) {
            val step = motif[(beat+bar)%8] + if (improv.uniform() < .32f) (if (degree < 3) 1 else -1) else 0
            degree = when {
                first && bar%4 == 0 -> 0
                first && bar%4 == 2 -> 4
                degree >= 6 -> 5
                degree == 0 && step <= 0 -> 1
                else -> (degree+step).coerceIn(0,7)
            }
            val rate = ratios[12 + (scale[degree]+tonic).coerceAtMost(13)]
            if (dawn || dusk || (wet && first) || (festive && answer)) {
                voices.start(flute,(if (dawn) .38f else .245f)*accent,rate*1.12246f,-.21f,3)
            } else {
                voices.start(second,.83f*accent,rate,.12f,2)
            }
        }
        val swing = if (beat%2 == 0) 1.027f else .973f
        countdown = (RATE * 60f / bpm * swing).toInt()
        if (++beat >= length) { beat = 0; bar = (bar+1)%240 }
    }

    internal fun tick() {
        if (countdown-- <= 0) pulse()
        voices.tick()
        val gain = expression.tick()
        left = voices.left*gain; right = voices.right*gain
    }

    /** Standalone interleaved preview or offline export. */
    fun render(out: ShortArray, world: AudioWorld) {
        update(world)
        for (i in 0 until out.size-1 step 2) { tick(); out[i] = SynthVoice.pcm(left); out[i+1] = SynthVoice.pcm(right) }
    }
}
