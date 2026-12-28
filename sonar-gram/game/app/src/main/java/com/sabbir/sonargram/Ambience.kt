package com.sabbir.sonargram

import kotlin.math.*

/** Immutable UI-thread snapshot. Distances in tiles, infinity means absent. */
data class AudioWorld(
    val month: Int = 0, val dayAbs: Int = 1, val fraction: Float = .32f,
    val rain: Float = 0f, val windMps: Float = 2f, val population: Int = 0,
    val river: Float = Float.POSITIVE_INFINITY, val market: Float = Float.POSITIVE_INFINITY,
    val roof: Float = Float.POSITIVE_INFINITY, val ghat: Float = Float.POSITIVE_INFINITY,
    val school: Float = Float.POSITIVE_INFINITY, val mosque: Float = Float.POSITIVE_INFINITY,
    val barn: Float = Float.POSITIVE_INFINITY, val cows: Int = 0, val goats: Int = 0, val ducks: Int = 0,
    val boat: Boolean = false, val festival: Boolean = false, val harvest: Boolean = false,
    val temple: Float = Float.POSITIVE_INFINITY, val happiness: Int = 60
) {
    val time get() = fraction.unit()
    val monsoon get() = month in 2..3
    val winter get() = month in 8..9
    val dawn get() = (1f-abs(time-DayNight.sunrise(month)/24f)/.095f).unit()
    val light get() = ((DayNight.daylight(time,month)-.38f)/.62f).unit()
}

private fun near(distance: Float, radius: Float): Float {
    if (!distance.isFinite()) return 0f
    val x = distance.coerceIn(0f, 1000f)/radius
    return 1f/(1f+x*x)
}

data class AmbientLevels(
    val birds: Float, val river: Float, val wind: Float, val rain: Float, val tin: Float,
    val market: Float, val livestock: Float, val insects: Float, val frogs: Float,
    val boats: Float, val prayer: Float, val school: Float, val bells: Float
)

/** Streaming beds never wrap. Only individual calls are sampled. */
class Ambience internal constructor(seed: Long, private val actions: Array<ShortArray>) {
    companion object {
        fun levels(w: AudioWorld, prayerOn: Boolean = false): AmbientLevels {
            val day = w.light; val rain = w.rain.unit(); val night = 1f-day
            val people = (w.population/38f).unit(); val river = near(w.river,9f)
            val breeze = (w.windMps/12f).unit(); val wet = if (w.monsoon) 1f else .25f
            val animals = w.cows > 0 || w.goats > 0 || w.ducks > 0
            return AmbientLevels(
                day*(.35f+.65f*w.dawn)*(1f-.92f*rain), river*(.43f+.36f*wet+.21f*rain),
                .06f+.94f*breeze, rain*(.75f+.25f*wet), near(w.roof,6f)*rain,
                near(w.market,8f)*day*people*(1f-.65f*rain),
                if (animals) day*(.28f+.72f*near(w.barn,10f)) else 0f,
                night*(1f-.65f*rain)*(if (w.winter) .26f else 1f),
                night*wet*(.27f+.73f*rain)*(.45f+.55f*river),
                day*max(near(w.ghat,10f),if (w.boat) river else 0f)*(1f-.7f*rain),
                if (prayerOn) near(w.mosque,18f) else 0f, near(w.school,12f),
                max(near(w.temple,14f),if (w.festival) .75f else 0f)
            )
        }
    }

    private val rng = GrainNoise(seed xor 0x54234L)
    private val stream = GrainNoise(seed xor 0x41ED81L)
    private val sky = GrainNoise(seed xor 0x992ff5L)
    private val wind = GrainNoise(seed xor 0x8114f6L)
    private val calls = VoicePool(7)
    private val bird = arrayOf(
        Clip(795,1).apply { // koel-like upward whistles
            sweep(0,270,720f,1090f,.57f,.36f,rise=1250); sweep(342,388,802f,1240f,.53f,.6f,rise=1400)
        }.finish(),
        Clip(630,2).apply { // magpie-robin trills
            sweep(0,138,2280f,1410f,.45f,1f); sweep(165,116,1410f,2100f,.38f,1f)
            repeat(4) { sweep(298+it*69,57,1980f,1620f,.38f,.6f) }
        }.finish(),
        Clip(410,3).apply { repeat(3) { sweep(123*it,88,1820f+it*80,3100f,.35f,1.2f) } }.finish()
    )
    private val cricket = Clip(750,5).apply {
        repeat(8) { sweep(it*86,47,3980f,4180f,.28f,.55f,rise=240) }
    }.finish()
    private val frog = Clip(530,6).apply {
        repeat(2) { sweep(it*244,195,287f,156f,.57f,.6f,Waveform.SOFT_SQUARE,.11f,590); rustle(it*244,163,645f,.31f) }
    }.finish()
    private val boatman = Clip(1480,7).apply {
        sweep(0,740,238f,308f,.45f,.25f,Waveform.SOFT_SQUARE,.014f,3000)
        sweep(644,800,308f,231f,.48f,1.4f,rise=1450)
    }.finish()
    // Wordless, distant sustained portamento. Never sample or approximate a vocal recording.
    private val prayer = Clip(3100,8).apply {
        sweep(0,1510,246f,278f,.59f,.44f,Waveform.SOFT_SQUARE,.003f,7900)
        sweep(0,1510,492f,556f,.12f,.58f,rise=7400)
        sweep(1370,1670,278f,246f,.55f,1.25f,Waveform.SINE,.004f,3400)
    }.finish()
    private val bell = SynthVoice.bell(648f,1.65f)
    private val drop = Clip(121,11).apply { rustle(0,54,3130f,.55f); sweep(0,115,1490f,1260f,.45f,5f) }.finish()
    internal val cacheBytes = (bird.sumOf { it.size } + cricket.size + frog.size + boatman.size +
        prayer.size + bell.size + drop.size) * 2
    private val water = Glide(RATE); private val air = Glide(RATE); private val drizzle = Glide(RATE)
    private val crowd = Glide(RATE); private val roof = Glide(RATE/2)
    private val riverLP = OnePole(870f); private val leaves = BandPass(2300f,.7f)
    private val gust = BandPass(391f,3.5f); private val streak = OnePole(1690f)
    private val voices = BandPass(403f,2f); private val vowels = BandPass(887f,4f)
    private val swell = Oscillator(); private val slow = Oscillator(); private val chatter = Oscillator()
    private val crowdA = Oscillator(); private val crowdB = Oscillator()
    private val pitchA = Oscillator(); private val pitchB = Oscillator()
    private var w = AudioWorld(); private var amount = levels(w)
    private var previousDay = Int.MIN_VALUE; private var previousTime = 0f
    private var lastPrayerDay = Int.MIN_VALUE; private var prayerMask = 0
    private val slots = floatArrayOf(.223f,.514f,.668f,.782f,.87f)
    internal var prayerCount = 0; private set
    private var birdWait = 3; private var bugWait = 2; private var frogWait = 7
    private var boatWait = 22; private var animalWait = 14; private var tinWait = 0
    private var control = 0; private var wave = 0f; private var breeze = 0f; private var talk = 0f
    var left = 0f; private set
    var right = 0f; private set

    internal fun silenceCalls() = calls.clear()

    internal fun update(world: AudioWorld, prayerOn: Boolean, audible: Boolean) {
        w = world; amount = levels(w,prayerOn)
        water.to(amount.river); air.to(amount.wind); drizzle.to(amount.rain)
        roof.to(amount.tin); crowd.to(amount.market)
        if (amount.prayer == 0f) calls.cancel(1)
        // Ignore loads, backwards jumps and large clock skips. Never replay a missed cue.
        val now = w.time
        if (audible && previousDay == w.dayAbs && now-previousTime in 0f..0.06f) {
            fun crossed(t: Float) = previousTime < t && now >= t
            if (lastPrayerDay != w.dayAbs) { lastPrayerDay = w.dayAbs; prayerMask = 0 }
            slots[0] = DayNight.sunrise(w.month)/24f
            slots[3] = DayNight.sunset(w.month)/24f
            for (i in slots.indices) {
                val bit = 1 shl i
                if (crossed(slots[i]) && prayerMask and bit == 0) {
                    prayerMask = prayerMask or bit
                    if (calls.start(prayer,.115f*amount.prayer, priority=4,tag=1)) prayerCount++
                }
            }
            if (crossed(.38f)) calls.start(bell,.17f*amount.school,1.12f,-.18f,3)
            if (crossed(slots[3])) calls.start(bell,.15f*amount.bells,.76f,.2f,3)
        }
        previousTime = now; previousDay = w.dayAbs
    }

    private fun call(data: ShortArray, gain: Float, priority: Int = 1) {
        calls.start(data,gain,.89f + .22f*rng.uniform(),rng.white()*.73f,priority)
    }
    private fun schedule() { // ~20 Hz, times below in control ticks
        if (--birdWait <= 0) {
            val a = amount.birds
            if (a > .02f) call(bird[(rng.uniform()*3).toInt()],.275f*a,2)
            birdWait = if (a < .02f) 5 else ((17+45*rng.uniform())/(.26f+a)).toInt()
        }
        if (--bugWait <= 0) {
            if (amount.insects > 0f) call(cricket,.19f*amount.insects)
            bugWait = (14+35*rng.uniform()).toInt()
        }
        if (--frogWait <= 0) {
            if (amount.frogs > .04f) call(frog,.23f*amount.frogs,2)
            frogWait = (22+73*rng.uniform()).toInt()
        }
        if (--animalWait <= 0) {
            if (amount.livestock > 0f) {
                val k = rng.uniform(); val a = when {
                    w.cows > 0 && k < .34f -> AudioAction.COW
                    w.goats > 0 && k < .67f -> AudioAction.GOAT
                    w.ducks > 0 -> AudioAction.DUCK
                    w.goats > 0 -> AudioAction.GOAT
                    else -> AudioAction.COW
                }
                call(actions[a.ordinal],.28f*amount.livestock,2)
            }
            animalWait = (179+345*rng.uniform()).toInt()
        }
        if (--boatWait <= 0) {
            if (amount.boats > .02f) {
                if (rng.uniform() < .18f) call(boatman,.17f*amount.boats,2)
                else call(actions[AudioAction.DEPART.ordinal],.34f*amount.boats)
            }
            boatWait = (45+121*rng.uniform()).toInt()
        }
    }

    internal fun tick() {
        if (--control <= 0) {
            control = RATE/20; schedule()
            wave = .78f + .16f*swell.next(.152f*control) + .06f*slow.next(.037f*control)
            breeze = 1.42f-wave*.75f
            talk = .8f + .2f*chatter.next(1.78f*control)
        }
        val river = water.tick(); val windLevel = air.tick(); val rain = drizzle.tick(); val people = crowd.tick()
        val tin = roof.tick()
        if (tin > .025f && --tinWait <= 0) {
            call(drop,tin*(.08f+.16f*rng.uniform()))
            tinWait = (420 + (1f-.86f*tin)*9400*rng.uniform()).toInt()
        }
        calls.tick()
        val ripple = if (river > 0f) river*wave*(.204f*riverLP.low(stream.white()) + .087f*stream.brown()) else 0f
        val hiss = if (windLevel > 0f) {
            val x = wind.pink()
            windLevel*breeze*(.192f*leaves.next(x) + .66f*windLevel*gust.next(x))
        } else 0f
        val drops = if (rain > 0f) {
            val x = sky.white()
            rain*(.049f*x + .107f*streak.low(x) + rain*.056f*sky.pink())
        } else 0f
        val market = if (people > 0f) {
            // Two independently drifting fundamentals under diffuse formant noise.
            val a = crowdA.next(139f + 21f*pitchA.next(1.23f), Waveform.SOFT_SQUARE)
            val b = crowdB.next(194f + 26f*pitchB.next(.77f), Waveform.SOFT_SQUARE)
            val x = stream.pink() + .18f*a + .14f*b
            people*talk*(.41f*voices.next(x)+.21f*vowels.next(x))
        } else 0f
        left = calls.left + ripple + .83f*hiss + drops + .81f*market
        right = calls.right + .81f*ripple + hiss + drops + market
    }
}
