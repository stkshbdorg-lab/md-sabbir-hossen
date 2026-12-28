package com.sabbir.sonargram

import kotlin.math.*
import kotlin.random.Random

enum class TileType { WATER, SAND, GRASS, FERTILE, POND, ROAD, FARM }
// NOTE: new building types are appended at the END so old save ordinals stay valid.
enum class BuildingType(val label: String, val cost: Int, val wood: Int) {
    HOUSE("ঘর", 120, 20), ROAD("রাস্তা", 10, 0), MARKET("বাজার", 400, 60),
    SCHOOL("স্কুল", 600, 80), MOSQUE("মসজিদ", 500, 70), TENT("তাঁবু", 0, 0),
    TUBEWELL("নলকূপ", 180, 10), WAREHOUSE("গুদাম", 350, 50), TEASTALL("চায়ের দোকান", 250, 30),
    GHAT("নৌকার ঘাট", 300, 45), EMBANK("বাঁধ", 150, 15), BARN("গোয়াল", 300, 45),
    CLINIC("চিকিৎসা কেন্দ্র", 550, 60),
    // v1.2: শেষে যোগ — পুরনো সেভের ordinal/নাম দুটোই অক্ষত
    BANK("ব্যাংক", 900, 50), SOLARPLANT("সোলার প্যানেল", 1500, 30),
    GROCERY("মুদি দোকান", 320, 36),
    FISH_MARKET("মাছের বাজার", 380, 40), MEAT_SHOP("মাংসের দোকান", 360, 38),
    CLOTH_SHOP("কাপড়ের দোকান", 420, 42), PLAYGROUND("খেলার মাঠ", 200, 16)
}
enum class Tool(val label: String) {
    SELECT("বাছাই"), HOUSE("ঘর"), ROAD("রাস্তা"), MARKET("বাজার"), SCHOOL("স্কুল"),
    MOSQUE("মসজিদ"), FARM("জমি"), SEED("ধান বীজ"), HARVEST("ফসল তোলা"), DEMOLISH("ভাঙা"),
    VEG("সবজি"), MUSTARD("সরিষা"), POND_FISH("পোনা"), BARN("গোয়াল"),
    TUBEWELL("নলকূপ"), WAREHOUSE("গুদাম"), TEASTALL("চা দোকান"), GHAT("ঘাট"), EMBANK("বাঁধ"),
    CLINIC("চিকিৎসা"), PLANT_TREE("চারা")
}
enum class CropKind(val label: String, val growSec: Float, val seedCost: Int, val yieldAmt: Int, val basePrice: Int) {
    RICE("ধান", 95f, 15, 20, 45), VEG("সবজি", 55f, 20, 14, 60), MUSTARD("সরিষা", 75f, 25, 10, 90)
}
enum class AnimalKind(val label: String, val cost: Int, val dailyIncome: Int) {
    COW("গরু", 400, 34), GOAT("ছাগল", 150, 12), DUCK("হাঁস", 60, 9)
}

class Tile(var type: TileType, val x: Int, val y: Int) {
    var crop: Float = -1f          // -1 = no crop, 0..1 growth
    var cropKind: CropKind = CropKind.RICE
    var weeds = 0f
    var moisture = .65f
    var compost = .3f
    var fish: Float = -1f          // pond only: -1 = no fish, 0..1 growth
    var tree: Boolean = false
    var treeSeed: Int = 0
    var height: Float = 0f         // land elevation, for flooding
    var flooded: Boolean = false
    // ---- C: পানি/প্রকৃতি ফিজিক্স (saved as optional v4 fields) ----
    var mud: Float = 0f            // 0 শুকনো .. 1 গভীর কাদা (বৃষ্টি/বন্যায় বাড়ে)
    var fertility: Float = 0.45f   // 0..1 মাটির উর্বরতা (পলি পড়লে বাড়ে)
    var erosion: Float = 0f        // 0..1 কিনারা ভাঙার অগ্রগতি (সেভে টিকে)
    var treeGrowth: Float = 1f     // 0 চারা .. 1 পূর্ণ গাছ
    var fruit: Float = 0f          // 0..1 পাকা ফলের পরিমাণ (ঋতুতে ধরে)
    // transient flood physics (re-derived; never saved)
    var floodDepth: Float = 0f
    var wasFlooded: Boolean = false
    var spillHeight: Float = 99f   // minimax barrier height to the river
}

class Animal(val kind: AnimalKind, var x: Float, var y: Float, val homeX: Int, val homeY: Int) {
    var collectedDay = -1
    var returning = false
    var path = mutableListOf<Pair<Int,Int>>()
    var tx: Float = x; var ty: Float = y
    var wait: Float = 0f
    var phase: Float = Random.nextFloat() * 6.28f
    // Engine kinematics (transient; derived each tick, not saved)
    var id: Int = 0
    var prevX: Float = x; var prevY: Float = y
    var vx: Float = 0f; var vy: Float = 0f; var facing: Float = 1f
    var anim: AnimState = AnimState.GRAZE
    var ageDays: Int = 0 // grows with the village; next parts: breeding/milk yield
}

class Building(val type: BuildingType, val x: Int, val y: Int, val legacy:Boolean=false) {
    val area = if(legacy) Footprint.OLD else Footprint.of(type)
    var progress: Float = 0f       // construction 0..1
    var seed: Int = 0
}

open class Villager(var x: Float, var y: Float, val name: String, val hue: Int) {
    var tx: Float = x; var ty: Float = y
    var path: MutableList<Pair<Int, Int>> = mutableListOf()
    var wait: Float = 0f
    var phase: Float = Random.nextFloat() * 6.28f
    var speed: Float = 0.9f + Random.nextFloat() * 0.5f
    var job: String = "কৃষক"
    // v4 identity/family (saved): stable id survives save/load so
    // relationships and story choices can point at a person forever.
    var id: Int = 0
    var familyId: Int = -1
    var age: Int = 30
    var ageMonths: Int = 0
    var mood: Int = 60 // 0..100, per-person happiness
    // ---- B: জীবন্ত গ্রাম (saved as optional v4 fields) ----
    var health: Int = 90        // 0..100 শরীরের অবস্থা
    var sickDays: Int = 0       // >0 = অসুস্থ, এত দিন বাকি
    var expectingMonths: Int = 0 // >0 = পরিবারে নতুন অতিথি আসছে (মাস বাকি)
    // transient daily-routine state (derived from clock/weather)
    var activity: Activity = Activity.HOME
    var activityKey: String = ""
    var reliefHome: Pair<Int,Int>? = null
    var destX: Int = -1; var destY: Int = -1
    var umbrella: Boolean = false
    var scene = Scene.NONE
    var sceneTime = 0f
    var sceneSite = -1
    var sceneSlot = -1
    var lastCatch = -1
    var lastPurchase = -1
    // Engine kinematics (transient; derived each tick, not saved)
    var prevX: Float = x; var prevY: Float = y
    var vx: Float = 0f; var vy: Float = 0f; var facing: Float = 1f
    var anim: AnimState = AnimState.IDLE
}

// ------------------------------------------------- v4 systems data model
// Space for the next build parts (পরিবার/ঋণ/গল্প/অর্জন/সেটিংস/আবহাওয়া).
// Every class has safe defaults; old (v3) saves load with these defaults
// via GameState.ensureDefaultSystems() and nothing is lost.

enum class RelationKind(val label: String) {
    SPOUSE("স্বামী-স্ত্রী"), PARENT("বাবা-মা"), CHILD("সন্তান"),
    SIBLING("ভাই-বোন"), FRIEND("বন্ধু"), RIVAL("মনোমালিন্য")
}

class Family(val id: Int, var name: String) {
    val memberIds = mutableListOf<Int>()
    var homeX: Int = -1; var homeY: Int = -1 // house tile, -1 = tent/none
    var happiness: Int = 60
    var savings: Int = 0 // পরিবারের নিজের জমা (পেশার আয় এখানে জমে)
    var griefDays: Int = 0 // শোকের দিন বাকি (সুখে সাময়িক প্রভাব)
}

/** What a villager is doing right now (দিনচক্র). Derived, never saved. */
enum class Activity(val label: String) {
    SLEEP("ঘুমাচ্ছে"), WORK("কাজ করছে"), EAT("খাচ্ছে"), SOCIAL("আড্ডা দিচ্ছে"),
    MARKET("বাজারে কেনাকাটা করছে"), PRAY("নামাজ পড়ছে"), SCHOOL("স্কুলে পড়ছে"),
    HOME("ঘরে আছে"), SHELTER("বৃষ্টিতে আশ্রয়ে আছে"), PLAY("খেলছে"),
    REST("বিশ্রাম নিচ্ছে"), CLINIC("চিকিৎসা নিচ্ছে"),
    RETURN_HOME("ঘরে ফিরছে") // v1.2: রাতে ঘরে না পৌঁছানো পর্যন্ত ঘুম নয়
}

enum class GuestKind(val label: String) { RELATIVE("আত্মীয়"), TRADER("ব্যবসায়ী") }

/** অতিথি: নৌকায় এসে কয়েক দিন থেকে যায়। Not counted in population. */
class Guest(x: Float, y: Float, name: String, hue: Int,
            val kind: GuestKind, var daysLeft: Int, var hostFamilyId: Int)
    : Villager(x, y, name, hue) {
    var leaving: Boolean = false
    var giftGiven: Boolean = false
    var haatSlot = -1
}

enum class FloaterKind(val label: String) {
    KACHURIPANA("কচুরিপানা"), LOG("ভাসা কাঠ"), BASKET("ভাসা ঝুড়ি")
}

/** ভাসমান বস্তু: স্রোতে ভেসে যায় (কচুরিপানা/কাঠ/ঝুড়ি)। */
class Floater(val kind: FloaterKind, var x: Float, var y: Float, val seed: Int) {
    var vx: Float = 0f; var vy: Float = 0f
    var age: Float = 0f
    var beached: Boolean = false
}

class Relationship(val aId: Int, val bId: Int, var kind: RelationKind) {
    var affinity: Int = 50 // -100 (শত্রুতা) .. 100 (গভীর টান)
}

class Loan(val id: Int, var lender: String, var principal: Int, var balance: Int) {
    var interestPctPerMonth: Int = 10
    var takenYear: Int = 1; var takenMonth: Int = 0; var takenDay: Int = 1
    var dueYear: Int = 1; var dueMonth: Int = 3; var dueDay: Int = 1
    var active: Boolean = true
    fun isOverdue(year: Int, month: Int, day: Int): Boolean =
        active && (year > dueYear || (year == dueYear &&
            (month > dueMonth || (month == dueMonth && day > dueDay))))
}

class StoryChoiceRecord(val id: String, var chapter: Int, var choiceId: String) {
    var year: Int = 1; var month: Int = 0; var day: Int = 1
}

class Achievement(val id: String, val label: String) {
    var unlocked: Boolean = false
    var progress: Int = 0
    var unlockedYear: Int = 0; var unlockedMonth: Int = 0; var unlockedDay: Int = 0
}

/** Achievement catalogue (data-driven; next parts extend the list). */
object Achievements {
    val CATALOG: List<Pair<String, String>> = listOf(
        "first_house" to "প্রথম ঘর", "first_harvest" to "প্রথম ফসল",
        "market_open" to "হাট বসেছে", "school_mosque" to "স্কুল ও মসজিদ",
        "pop_20" to "কুড়ি জনের গ্রাম", "fish_first" to "প্রথম মাছ",
        "barn_first" to "গোয়ালঘর", "embank_first" to "বাঁধ বাঁধা",
        "ghat_first" to "ঘাটে নৌকা", "rich_5000" to "পাঁচ হাজার টাকা",
        "monsoon_survive" to "বর্ষা পার", "sonar_gram" to "সোনার গ্রাম",
        "first_baby" to "চরে প্রথম শিশু", "first_marriage" to "প্রথম বিয়ে",
        "guest_welcome" to "অতিথি আপ্যায়ন", "plant_tree" to "চারা রোপণ",
        "clinic_first" to "চিকিৎসা কেন্দ্র",
        "first_loan" to "মহাজনের ঋণ", "debt_free" to "ঋণমুক্ত",
        "fund_first" to "উন্নয়ন তহবিল", "trade_first" to "বাণিজ্য নৌকা",
        "help_given" to "সাহায্যের হাত", "story_half" to "গল্পের মাঝপথ",
        "ending_reached" to "গ্রামের ভবিষ্যৎ"
    )
}

class GameSettings {
    var soundOn: Boolean = true      // UI/effect synth tones
    var ambientOn: Boolean = true    // rain/bird ambient loops
    var sfxVolume: Float = 0.8f      // 0..1
    var ambientVolume: Float = 0.5f  // 0..1
    var particleQuality: Int = 1     // 0 কম, 1 মাঝারি, 2 বেশি (A38 default 1)
    var showWeatherHud: Boolean = true
    // সাব্বিরের নির্দেশের ভিত্তি: ভাষা, অ্যাভাটার, ভাইব্রেশন, ফন্ট আকার
    var language: Lang = Lang.BN
    var avatarId: Int = 0            // প্রোফাইল অ্যাভাটার বাছাই (0..7)
    var vibrationOn: Boolean = true
    var fontScale: Float = 1f        // 0.85 .. 1.3
    // F পলিশ (অফিসিয়াল): টিউটোরিয়াল ও দৈনিক পুরস্কার — optional ক্ষেত্র,
    // পুরনো সেভে না থাকলে ডিফল্ট (টিউটোরিয়াল দেখানো হবে, পুরস্কার বাকি)।
    var tutorialDone: Boolean = false
    var tutorialStep: Int = 0
    var dailyLastClaimDay: Long = -1L // epoch day (আসল তারিখ), -1 = কখনো নয়
    var dailyStreak: Int = 0          // টানা কত দিন নেওয়া হয়েছে
    var dailyTotalClaims: Int = 0
    fun sanitise() {
        sfxVolume = finiteClamp(sfxVolume, 0.8f, 0f, 1f)
        ambientVolume = finiteClamp(ambientVolume, 0.5f, 0f, 1f)
        particleQuality = particleQuality.coerceIn(0, 2)
        avatarId = avatarId.coerceIn(0, 7)
        fontScale = finiteClamp(fontScale, 1f, 0.85f, 1.3f)
        tutorialStep = tutorialStep.coerceIn(0, 32)
        dailyStreak = dailyStreak.coerceIn(0, 100000)
        dailyTotalClaims = dailyTotalClaims.coerceIn(0, 100000)
        if (dailyLastClaimDay < -1L) dailyLastClaimDay = -1L
    }
}

/** প্রোফাইলের পরিসংখ্যান (সেভে থাকে; পলিশ অংশের প্রোফাইল পর্দা পড়বে)। */
class GameStats {
    var playSeconds: Long = 0
    var totalEarned: Long = 0        // মোট আয় (টাকা বাড়লেই যোগ)
    fun recordIncrease(amount: Int) {
        if (amount > 0) totalEarned = totalEarned.coerceAtMost(Long.MAX_VALUE - amount) + amount
    }
    var peakPopulation: Int = 0
    var births: Int = 0
    var marriages: Int = 0
    var deaths: Int = 0
    var guestsHosted: Int = 0
    var treesPlanted: Int = 0
    var treesCut: Int = 0
    var buildingsBuilt: Int = 0
    fun sanitise() {
        playSeconds = playSeconds.coerceIn(0, 100_000_000)
        totalEarned = totalEarned.coerceAtLeast(0)
        peakPopulation = peakPopulation.coerceIn(0, 1000)
        births = births.coerceIn(0, 100_000); marriages = marriages.coerceIn(0, 100_000)
        deaths = deaths.coerceIn(0, 100_000); guestsHosted = guestsHosted.coerceIn(0, 100_000)
        treesPlanted = treesPlanted.coerceIn(0, 100_000); treesCut = treesCut.coerceIn(0, 100_000)
        buildingsBuilt = buildingsBuilt.coerceIn(0, 100_000)
    }
}

/** Deep weather state (saved). Engine.WeatherSystem drives it. */
class WeatherState {
    var kind: WeatherKind = WeatherKind.CLOUDY
    var cloudCover: Float = 0.4f     // 0..1
    var rainIntensity: Float = 0f    // 0..1, mirrored to GameState.rain
    var windDirRad: Float = 0.6f    // direction wind blows TOWARD
    var windSpeed: Float = 2.5f      // m/s, 0..15
    var gust: Float = 1f             // transient multiplier
    var temperatureC: Float = 29f
    var humidity: Float = 0.6f       // 0..1
    var changeTimer: Float = 30f     // seconds until next kind pick
    var seedPhase: Float = 1.7f
    fun sanitise() {
        cloudCover = finiteClamp(cloudCover, 0.4f, 0f, 1f)
        rainIntensity = finiteClamp(rainIntensity, 0f, 0f, 1f)
        windDirRad = wrapAngle(windDirRad)
        windSpeed = finiteClamp(windSpeed, 2.5f, 0f, 15f)
        gust = finiteClamp(gust, 1f, 0.3f, 1.8f)
        temperatureC = finiteClamp(temperatureC, 29f, 0f, 45f)
        humidity = finiteClamp(humidity, 0.6f, 0f, 1f)
        changeTimer = finiteClamp(changeTimer, 30f, 0f, 600f)
        seedPhase = finiteClamp(seedPhase, 1.7f, 0f, 100f)
    }
}

/** One purchasable village map. Shape/fertility/risk differ per map. */
data class MapDef(
    val id: String, val name: String, val desc: String,
    val price: Int, val requiredLevel: Int, val seed: Long,
    val blobScale: Float, val fertileProb: Float, val treeProb: Float,
    val pondScale: Float, val heightBonus: Float,
    val floodRisk: Float,   // multiplies monsoon water target
    val salinity: Float,    // 0..1, slows crops
    val yieldBonus: Float   // harvest multiplier
)

object Maps {
    val CATALOG: List<MapDef> = listOf(
        MapDef("sonar_char", "সোনার চর", "নদীর বুকে নতুন চর — শুরুর গ্রাম, সবকিছু মাঝারি।",
            0, 1, 20261227L, 1.0f, 0.45f, 0.10f, 1.0f, 0f, 1.0f, 0f, 1.0f),
        MapDef("nodi_par", "নদীপাড়ের গ্রাম", "উর্বর পলিমাটি, ফলন বেশি — কিন্তু বর্ষায় বন্যার ঝুঁকিও বেশি।",
            3000, 2, 777001L, 1.08f, 0.72f, 0.13f, 0.8f, -0.35f, 1.35f, 0f, 1.25f),
        MapDef("bil_par", "বিলপাড়", "বড় বড় পুকুর-বিল, মাছের রাজ্য। জমি কম, পানি বেশি।",
            7000, 3, 555013L, 0.92f, 0.38f, 0.08f, 1.7f, -0.15f, 1.15f, 0f, 1.05f),
        MapDef("lobon_char", "লবণাক্ত চর", "সমুদ্রের কাছের চর — লবণে ফসল ধীরে বাড়ে, কিন্তু জমি সস্তা আর বড়।",
            12000, 4, 999331L, 1.16f, 0.30f, 0.06f, 0.7f, 0.25f, 0.85f, 0.55f, 0.9f),
        MapDef("haor_par", "হাওরপাড়", "বিশাল হাওরের ধার — বর্ষায় পানি, শীতে সোনার ফসল। অভিজ্ঞদের জন্য।",
            20000, 5, 313370L, 1.12f, 0.65f, 0.11f, 1.35f, -0.5f, 1.5f, 0.1f, 1.35f),
        // v1.2 নতুন ম্যাপ: আকার/ঝুঁকি/সম্পদ আলাদা, লেভেল+টাকায় কেনা
        MapDef("dweep_char", "দ্বীপ চর", "ছোট্ট দ্বীপ — জমি কম, চারদিকে নদী। বন্যার ঝুঁকি বেশি, কিন্তু মাছ আর নৌ-বাণিজ্যে সেরা।",
            9000, 3, 424242L, 0.78f, 0.55f, 0.09f, 0.9f, -0.2f, 1.45f, 0.05f, 1.1f),
        MapDef("bon_par", "বনপাড়", "ঘন বনের ধারের গ্রাম — কাঠ অঢেল, গাছে ছায়া, বন্যা কম। জমি সাফ করে চাষ বাড়াতে হয়।",
            14000, 4, 606060L, 1.0f, 0.5f, 0.28f, 0.85f, 0.35f, 0.8f, 0f, 1.0f),
        MapDef("pahari_par", "পাহাড়ি পাড়", "উঁচু পাহাড়ি জমি — বন্যা প্রায় নেই, কিন্তু মাটি কম উর্বর আর জমি ছোট ছোট।",
            16000, 4, 707070L, 0.88f, 0.35f, 0.2f, 0.6f, 0.9f, 0.55f, 0f, 0.95f),
        MapDef("mohona", "মোহনা", "নদীর মোহনার বড় চর — পলিতে সোনার ফসল, বাণিজ্যের কেন্দ্র। লবণ আর বন্যা দুটোই সামলাতে হয়।",
            26000, 6, 808080L, 1.2f, 0.62f, 0.1f, 1.1f, -0.1f, 1.2f, 0.3f, 1.2f)
    )
    fun byId(id: String): MapDef = CATALOG.firstOrNull { it.id == id } ?: CATALOG[0]
}

/** Promo codes (data-driven). Each code works once per player, ever. */
data class PromoDef(val code: String, val label: String, val taka: Int, val xp: Int)
object PromoCodes {
    val CATALOG: List<PromoDef> = listOf(
        PromoDef("SONAR500", "স্বাগত বোনাস", 500, 20),
        PromoDef("CHOR2026", "নতুন চর উপহার", 600, 20),
        PromoDef("UTSAB750", "উৎসব উপহার", 750, 30),
        PromoDef("BONNA1000", "বন্যা-ত্রাণ সহায়তা", 1000, 30),
        // v0.2.5-এ সাব্বিরকে দেওয়া কোড — দুই সেটই চলবে (v1.0.1)
        PromoDef("SONARCHOR", "সোনার চর বোনাস", 500, 20),
        PromoDef("NOTUNGRAM", "নতুন গ্রাম বোনাস", 1000, 30),
        PromoDef("HAATBAZAR", "হাটবাজার বোনাস", 1500, 40),
        PromoDef("BORSHABONDHU", "বর্ষাবন্ধু সহায়তা", 2000, 50)
    )
    /** Case/space/hyphen-insensitive matching. */
    fun normalise(raw: String): String =
        raw.trim().uppercase().replace(Regex("""[\s\-_]+"""), "")
    fun find(raw: String): PromoDef? {
        val n = normalise(raw)
        return CATALOG.firstOrNull { normalise(it.code) == n }
    }
}

/** Village level from XP: thresholds are cumulative XP per level. */
object Levels {
    val THRESHOLDS = listOf(0, 250, 700, 1400, 2400, 3800, 5600, 8000)
    fun levelFor(xp: Int): Int {
        var lvl = 1
        for (i in THRESHOLDS.indices) if (xp >= THRESHOLDS[i]) lvl = i + 1
        return lvl
    }
    fun xpForNext(level: Int): Int? =
        THRESHOLDS.getOrNull(level) // xp needed to reach level+1
}

// ------------------------------------------------- D: অর্থনীতি/সমাজ মডেল
// সব ক্ষেত্রের নিরাপদ ডিফল্ট আছে; পুরনো (v4) সেভে না থাকলে ডিফল্ট নিয়ে
// লোড হয় — গ্রাম অক্ষত থাকে (অংশ ২-এর optional-ক্ষেত্র ধারা)।

/** বাজারে বিক্রিযোগ্য পণ্য। basePrice = স্বাভাবিক দর (টাকা/একক)। */
enum class Good(val label: String, val unit: String, val basePrice: Int) {
    RICE("ধান", "মণ", 45), VEG("সবজি", "ঝুড়ি", 60),
    MUSTARD("সরিষা", "ঝুড়ি", 90), FISH("মাছ", "ঝুড়ি", 120),
    FRUIT("ফল", "ঝুড়ি", 35), WOOD("কাঠ", "গাঁট", 18)
}

/** দোকান/আমদানির জিনিস: কিনে মজুদে থাকে, ব্যবহারে খরচ হয়। */
enum class ShopItem(val label: String, val basePrice: Int, val desc: String) {
    SEED_RICE("ধান বীজের প্যাক", 40, "৩ জমির বীজ; বোনার সময় টাকার বদলে খরচ হয়"),
    SEED_VEG("সবজি বীজের প্যাক", 55, "৩ জমির সবজি বীজ"),
    SEED_MUSTARD("সরিষা বীজের প্যাক", 70, "৩ জমির সরিষা বীজ"),
    FERTILIZER("সার", 90, "সব বোনা জমিতে দিলে উর্বরতা ও বৃদ্ধি বাড়ে"),
    NET("মাছের জাল", 220, "মাছ ধরলে বেশি ওঠে; ব্যবহারে ক্ষয় হয়"),
    BOAT_REPAIR("নৌকা মেরামত", 260, "বাণিজ্য নৌকা দ্রুত আসে, ঘাটের আয় বাড়ে"),
    SALT("লবণ", 30, "ঘরের দরকারি জিনিস; থাকলে পরিবার খুশি"),
    CLOTH("কাপড়", 120, "ঘরের দরকারি জিনিস; থাকলে পরিবার খুশি")
}

class PricePoint(var dayAbs: Int, var price: Int)

class LedgerEntry(var dayAbs: Int, var label: String, var amount: Int)

/** অর্থনীতির পুরো অবস্থা (সেভে থাকে, সব optional)। */
class EconomyState {
    var reputation: Int = 60          // 0..100 গ্রামের সুনাম (সুদ/দরদামে প্রভাব)
    var fund: Int = 0                 // উন্নয়ন তহবিলের জমা
    var taxRatePct: Int = 5           // 0/৫/১০ — পরিবার ও ব্যবসার আয়ের অংশ
    var helpEnabled: Boolean = false  // সাহায্য/যাকাত ব্যবস্থা (ঐচ্ছিক, ডিফল্ট বন্ধ)
    var helpGivenTotal: Int = 0
    var businessIncomeMonth: Int = 0  // এই মাসের ব্যবসা-আয় (করের ভিত্তি)
        set(value) { field = value.coerceIn(0,10_000_000) }
    var lastTaxMonthAbs: Int = -1
    val inventory = mutableMapOf<ShopItem, Int>()
    val seedUses = mutableMapOf<ShopItem, Int>() // খোলা প্যাকের বাকি বোনা (০..২)
    val priceHistory = mutableMapOf<Good, MutableList<PricePoint>>()
    val ledger = mutableListOf<LedgerEntry>() // তহবিলের হিসাব (শেষ ২৪টা)
    // তহবিলের মেরামতের সুফল কত দিন থাকবে
    var roadBoostDays: Int = 0
    var embankBoostDays: Int = 0
    var schoolBoostDays: Int = 0
    var clinicBoostDays: Int = 0
    // বাণিজ্য নৌকা
    var tradeNextDayAbs: Int = -1     // পরের নৌকা আসার দিন (-1 = ঠিক হয়নি)
    var tradeDockedDays: Int = 0      // >0 = নৌকা ঘাটে আছে
    var tradeHaggle: Int = 0          // এই সফরে দরদামের ধাপ 0..2
    var tradeFactorPct: Int = 100     // নৌকার দরের গুণক (দরদামে বদলায়)
    var tradeVisits: Int = 0
    var boatRepairDays: Int = 0
    var netUses: Int = 0              // জালের বাকি ব্যবহার
    var monopolyDeal: Boolean = false // গল্প: একচেটিয়া বিক্রির চুক্তি
    fun stock(item: ShopItem): Int = inventory[item] ?: 0
    fun addStock(item: ShopItem, n: Int) {
        inventory[item] = (stock(item).toLong() + n).coerceIn(0, 9999).toInt()
    }
    fun sanitise() {
        reputation = reputation.coerceIn(0, 100)
        fund = fund.coerceIn(0, 10_000_000)
        taxRatePct = when (taxRatePct) { 0, 5, 10 -> taxRatePct; else -> 5 }
        helpGivenTotal = helpGivenTotal.coerceIn(0, 10_000_000)
        businessIncomeMonth = businessIncomeMonth.coerceIn(0, 10_000_000)
        roadBoostDays = roadBoostDays.coerceIn(0, 90)
        embankBoostDays = embankBoostDays.coerceIn(0, 90)
        schoolBoostDays = schoolBoostDays.coerceIn(0, 90)
        clinicBoostDays = clinicBoostDays.coerceIn(0, 90)
        tradeDockedDays = tradeDockedDays.coerceIn(0, 10)
        tradeHaggle = tradeHaggle.coerceIn(0, 2)
        tradeFactorPct = tradeFactorPct.coerceIn(70, 140)
        boatRepairDays = boatRepairDays.coerceIn(0, 90)
        netUses = netUses.coerceIn(0, 9999 * 12)
        for (k in inventory.keys.toList())
            inventory[k] = (inventory[k] ?: 0).coerceIn(0, 9999)
        for (k in priceHistory.keys.toList()) {
            val list = priceHistory[k] ?: continue
            while (list.size > 30) list.removeAt(0)
        }
        while (ledger.size > 24) ledger.removeAt(0)
    }
}

// ------------------------------------------------- E: গল্পের অবস্থা

/** গল্পের অগ্রগতি (সেভে থাকে, সব optional — পুরনো গ্রাম যেখানে আছে
 *  সেখান থেকেই দৃশ্যগুলো একে একে আসবে, কিছু হারাবে না)। */
class StoryState {
    var sceneIndex: Int = 0            // পরের দৃশ্যের সূচক (StoryArc.SCENES)
    var endingId: String = ""          // StoryArc.ENDINGS (courtyards/crossings সহ)
    var endingSeen: Boolean = false
    val flags = mutableSetOf<String>() // দৃশ্যের পার্শ্ব-চিহ্ন (যেমন child_arrived)
    // transient: এখন পর্দায় থাকা পছন্দ (সেভে নয়; লোডে আবার আসবে)
    var extra: StoryPage? = null
    var nextCompletion = -1 // pending main quest notices, rewards already granted
    var threadCursor = 0 // transient cache, rebuilt from flags on load
    var pendingChoiceScene: Int = -1
    var presentedScene: Int = -1 // transient: পর্দায় থাকা দৃশ্য
    fun sanitise() {
        sceneIndex = sceneIndex.coerceIn(0, 999)
        if (endingId.isNotEmpty() && StoryArc.ending(endingId) == null) endingId = ""
        flags.retainAll { it.length in 1..40 }
    }
}

class GameState {
    var config: RemoteConfig = RemoteConfig.DEFAULT; private set
    fun applyConfig(value: RemoteConfig) {
        config = value
        workers.forEach { it.baseWage = value.wage(it.role) }
        Economy.syncPrices(this)
    }
    companion object { const val W = 128; const val H = 96; const val OLD_W = 40; const val OLD_H = 30 }
    val tiles: Array<Array<Tile>> = Array(H) { y -> Array(W) { x -> Tile(TileType.WATER, x, y) } }
    private val sites=Sites()
    val buildings:MutableList<Building> = sites
    val villagers = mutableListOf<Villager>()
    internal val lifeMemories = mutableListOf<LifeStories.Memory>()
    val animals = mutableListOf<Animal>()
    val workers = mutableListOf<Worker>()
    internal val routes by lazy { LandRoutes(this) }
    internal var nextWorkerDecision = 0
    internal var nextWorkerSerial = WorkerRole.entries.size+1
    val guests = mutableListOf<Guest>()       // B: নৌকার অতিথি
    val floaters = mutableListOf<Floater>()   // C: স্রোতে ভাসা বস্তু
    var taka = 1500; var rice = 40; var wood = 120; var population = 0
    var veg = 0; var mustard = 0; var fishStock = 0; var fruit = 0
    var pondLevel = 0.75f // C: পুকুরের পানির মাত্রা 0..1.3 (বৃষ্টি/খরায় বদলায়)
    internal val floodCells=ArrayList<Tile>()

    var terrainDirty = true // C: spill-height (বন্যার পথ) আবার হিসাব লাগবে
    // market prices (taka per unit), fluctuate daily
    var ricePrice = CropKind.RICE.basePrice; var vegPrice = CropKind.VEG.basePrice
    var mustardPrice = CropKind.MUSTARD.basePrice; var fishPrice = 120
    var complaint: String = ""
    var fishHarvested = 0
    var migrated = false
    val riverBoat = RiverBoat()
    val canalBoat = CanalBoat()
    internal val voyages = Voyages()
    internal val villageDay = VillageDay()
    internal var haatDate = -1
    internal var haatMinute = -1
    var boatAngle = 0.6f; var boatDocked = false
    var day = 1; var month = 0            // 0 = বৈশাখ
    // Accumulate seconds in double precision. Keep the v4 fraction API for tools and saves.
    internal var clockSeconds = 0.32 * DayNight.DAY_SECONDS
    var dayFraction: Float
        get() = (clockSeconds / DayNight.DAY_SECONDS).toFloat().coerceAtMost(.99999994f)
        set(value) { clockSeconds = finiteClamp(value,.32f,0f,.99999994f).toDouble()*DayNight.DAY_SECONDS }
    var speed = 1                         // 0 pause, 1, 3
    var questIndex = 0
    var dialogue: String? = null
    var dialogueWho: String = ""
    var dialogueKind = 0 // 0 = quest line, 1 = completion line
    var message: String = ""
    var messageTime = 0f
    var elapsed = 0f
    var rain = 0f                         // 0..1 rain intensity
    var waterLevel = 0f
    var happiness = 60
    var started = false
    var harvested = 0
    // Entry-screen names (v0.2.4): empty = not chosen yet, ask on entry.
    var charName: String = ""
    var playerName: String = ""
    val namesChosen: Boolean get() = charName.isNotEmpty() && playerName.isNotEmpty()
    // ---- v4 systems (saved; defaults keep v3 villages whole) ----
    var year = 1
    val families = mutableListOf<Family>()
    val relationships = mutableListOf<Relationship>()
    val loans = mutableListOf<Loan>()
    val storyChoices = mutableListOf<StoryChoiceRecord>()
    val achievements = mutableListOf<Achievement>()
    val settings = GameSettings()
    val stats = GameStats()
    val economy = EconomyState()   // D: বাজার/ঋণ/তহবিল/নৌকা/দোকান
    val story = StoryState()       // E: ছয় অধ্যায়ের গল্প
    /** পরম দিনের হিসাব (বছর×৩৬০+মাস×৩০+দিন) — দর-ইতিহাস/নৌকার সময়সূচি। */
    fun dayAbs(): Int = (year - 1) * 360 + month * 30 + day
    fun monthAbs(): Int = (year - 1) * 12 + month
    var prevTakaForStats: Int = -1 // transient: আয়ের হিসাবের জন্য
    var playSecondAccum: Float = 0f // transient: ভগ্নাংশ সেকেন্ড জমা (ছোট dt-তেও সময় গোনে)
    val weather = WeatherState()
    var nextVillagerId = 1; var nextFamilyId = 1; var nextLoanId = 1
    // ---- player meta (shared across maps, saved in v4) ----
    var mapId: String = Maps.CATALOG[0].id
    var level: Int = 1
    var xp: Int = 0
    val usedPromoCodes = mutableSetOf<String>() // normalised codes
    val ownedMaps = mutableSetOf(Maps.CATALOG[0].id)
    /** Inactive villages by mapId; each is a full GameState (own save). */
    val otherVillages = mutableMapOf<String, GameState>()
    /** v1.0.2 (audit blocker 3): raw JSON of inactive villages that
     *  failed to parse. Kept verbatim and re-saved under "brokenMaps" so
     *  a broken village is NEVER silently deleted by the next autosave;
     *  switching to it is refused with an explanation instead of
     *  quietly creating a fresh village over the player's old one. */
    val brokenVillages = mutableMapOf<String, String>()
    /** Transient load warnings shown to the player (never saved). */
    val loadWarnings = mutableListOf<String>()
    fun mapDef(): MapDef = Maps.byId(mapId)
    /** Gain XP; returns the new level if it rose, else 0. */
    fun gainXp(amount: Int): Int {
        if (amount <= 0) return 0
        xp = (xp.toLong() + amount).coerceIn(0, 10_000_000).toInt()
        val newLevel = Levels.levelFor(xp)
        if (newLevel > level) { level = newLevel; return newLevel }
        return 0
    }
    // ---- v1.1: GPT works/wallet/panels + physics (lazy, per village) ----
    val works: VillageWorks by lazy { VillageWorks(this) }
    val waterPhysics: WaterPhysics by lazy { WaterPhysics(this, works) }
    val weatherPhysics: WeatherPhysics by lazy { WeatherPhysics(this) }
    val erosionPhysics: ErosionPhysics by lazy { ErosionPhysics(this, waterPhysics, 0, works) }
    val cropModel: CropModel by lazy { CropModel() }
    // v1.2: নতুন ফসল/গাছ/খাল/ব্যাংক/সোলার/নৌকার অবস্থা + GPT sim
    val v12 = V12State()
    val life: FamilyLife by lazy { FamilyLife(this) }
    // ---- transient engine state (never saved) ----
    val particles = ParticleSystem()
    var boatVx = 0f; var boatVy = 0f; var boatPrevX = 0f; var boatPrevY = 0f
    var viewCentreX = 64f; var viewCentreY = 48f
    var viewTilesW = 18f; var viewTilesH = 12f

    // ---- v4 helper API for the next build parts ----
    fun familyOf(v: Villager): Family? = families.firstOrNull { it.id == v.familyId }
    fun villagerById(id: Int): Villager? = villagers.firstOrNull { it.id == id }
    fun relationshipBetween(aId: Int, bId: Int): Relationship? =
        relationships.firstOrNull { (it.aId == aId && it.bId == bId) || (it.aId == bId && it.bId == aId) }
    fun activeLoans(): List<Loan> = loans.filter { it.active && it.balance > 0 }
    fun totalDebt(): Int = activeLoans().sumOf { it.balance.toLong() }.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    fun hasChoice(id: String): Boolean = storyChoices.any { it.id == id }
    fun choiceOf(id: String): String? = storyChoices.firstOrNull { it.id == id }?.choiceId
    /** Record a story decision once; re-recording the same id is a no-op. */
    fun recordChoice(id: String, chapter: Int, choiceId: String): Boolean {
        if (id.isEmpty() || hasChoice(id)) return false
        storyChoices.add(StoryChoiceRecord(id, chapter.coerceIn(0, 99), choiceId).apply {
            year = this@GameState.year; month = this@GameState.month; day = this@GameState.day
        })
        return true
    }
    fun achievement(id: String): Achievement? = achievements.firstOrNull { it.id == id }
    /** Unlock once; returns true only on the moment it first unlocks. */
    fun unlockAchievement(id: String): Boolean {
        val a = achievement(id) ?: Achievements.CATALOG.firstOrNull { it.first == id }
            ?.let { Achievement(it.first, it.second).also { na -> achievements.add(na) } }
            ?: return false
        if (a.unlocked) return false
        a.unlocked = true
        works.wallet.earnTokens(config.achievementTokenReward)
        a.unlockedYear = year; a.unlockedMonth = month; a.unlockedDay = day
        return true
    }

    /**
     * Fill every v4 system with safe defaults if absent (v3 migration and
     * fresh games share this path). Existing data is never overwritten:
     * families are only invented when there are none, achievements only
     * topped up from the catalogue, ids only assigned where missing.
     */
    fun ensureDefaultSystems() {
        // Stable villager ids
        var maxId = villagers.maxOfOrNull { it.id } ?: 0
        val seenIds = hashSetOf<Int>()
        for (v in villagers) if (v.id <= 0 || !seenIds.add(v.id)) v.id = ++maxId
        if (nextVillagerId <= maxId) nextVillagerId = maxId + 1
        var maxAnimalId = animals.maxOfOrNull { it.id } ?: 0
        seenIds.clear()
        for (a in animals) if (a.id <= 0 || !seenIds.add(a.id)) a.id = ++maxAnimalId
        // Families: pair up the founding villagers (old saves have none).
        if (families.isEmpty() && villagers.isNotEmpty()) {
            var i = 0
            while (i < villagers.size) {
                val head = villagers[i]
                val fam = Family(nextFamilyId++, "${head.name}-এর পরিবার")
                fam.memberIds.add(head.id); head.familyId = fam.id
                if (i + 1 < villagers.size) {
                    val partner = villagers[i + 1]
                    fam.memberIds.add(partner.id); partner.familyId = fam.id
                    if (relationshipBetween(head.id, partner.id) == null)
                        relationships.add(Relationship(head.id, partner.id, RelationKind.SPOUSE)
                            .apply { affinity = 75 })
                }
                families.add(fam)
                i += 2
            }
        } else {
            // Repair membership mirrors; unknown familyId -> unassigned.
            val known = families.map { it.id }.toSet()
            for (v in villagers) if (v.familyId !in known)
                v.familyId = families.firstOrNull { v.id in it.memberIds }?.id ?: -1
            for (f in families) {
                f.memberIds.clear()
                for (v in villagers) if (v.familyId == f.id) f.memberIds.add(v.id)
            }
            val maxFam = families.maxOfOrNull { it.id } ?: 0
            if (nextFamilyId <= maxFam) nextFamilyId = maxFam + 1
        }
        // Achievements: top up from catalogue, keep unlocked state.
        for ((id, label) in Achievements.CATALOG)
            if (achievements.none { it.id == id }) achievements.add(Achievement(id, label))
        val maxLoan = loans.maxOfOrNull { it.id } ?: 0
        if (nextLoanId <= maxLoan) nextLoanId = maxLoan + 1
        settings.sanitise(); weather.sanitise()
        economy.sanitise(); story.sanitise()
        rain = weather.rainIntensity
        pondLevel = finiteClamp(pondLevel, 0.75f, 0f, 1.3f)
        for (v in villagers) {
            v.health = v.health.coerceIn(0, 100)
            v.sickDays = v.sickDays.coerceIn(0, 60)
            v.expectingMonths = v.expectingMonths.coerceIn(0, 12)
            v.mood = v.mood.coerceIn(0, 100)
        }
        v12.sanitise(this)
        if (prevTakaForStats < 0) prevTakaForStats = taka
        if (population > stats.peakPopulation) stats.peakPopulation = population
        Living.assignHomes(this)
    }

    fun tile(x: Int, y: Int): Tile? = if (x in 0 until W && y in 0 until H) tiles[y][x] else null
    fun buildingAt(x:Int,y:Int):Building? = sites.at(x,y)
    fun countBuilt(t: BuildingType) = buildings.count { it.type == t && it.progress >= 1f }
    fun farmTiles() = tiles.flatMap { it.asList() }.filter { it.type == TileType.FARM }
    fun sownTiles() = farmTiles().count { it.crop >= 0f }
    fun ripeTiles() = farmTiles().count { it.crop >= 1f }

    fun generate(seed: Long = mapDef().seed) {
        val def = mapDef()
        val rnd = Random(seed)
        // Organic island (128x96): sum of radial blobs with noisy edge, river all around
        val blobs = listOf(
            Triple(32f, 24f, 18.5f), Triple(21f, 17f, 10f), Triple(43f, 19f, 11f),
            Triple(25f, 32f, 9.5f), Triple(40f, 32f, 10f), Triple(32f, 14f, 8f),
            Triple(15f, 26f, 7f), Triple(49f, 28f, 7.5f), Triple(32f, 36f, 8f)
        )
        for (y in 0 until H) for (x in 0 until W) {
            val t = tiles[y][x]
            var field = -99f
            for ((cx, cy, r) in blobs) {
                val d = sqrt((x*.5f - cx).pow(2) + (y*.5f - cy).pow(2))
                field = max(field, r * def.blobScale - d)
            }
            val noise = sin(x * 1.7f + seed % 7) * cos(y * 1.3f) * 0.9f + rnd.nextFloat() * 0.7f
            val e = field + noise + def.heightBonus
            t.height = e
            t.type = when {
                e < -0.6f -> TileType.WATER
                e < 0.7f -> TileType.SAND
                e < 2.2f -> TileType.GRASS
                else -> if (rnd.nextFloat() < def.fertileProb) TileType.FERTILE else TileType.GRASS
            }
            t.fertility = when (t.type) {
                TileType.FERTILE -> 0.82f; TileType.GRASS -> 0.5f
                TileType.SAND -> 0.25f; else -> 0.4f
            }
            if ((t.type == TileType.GRASS || t.type == TileType.FERTILE) && rnd.nextFloat() < def.treeProb*.25f) {
                t.tree = true; t.treeSeed = rnd.nextInt(10000); t.treeGrowth = 1f
            }
        }
        // Ponds: two organic ponds (south-west big, north-east small)
        for (y in 0 until H) for (x in 0 until W) {
            val d1 = sqrt((x*.5f - 22f).pow(2) + ((y*.5f - 31f) * 1.25f).pow(2))
            val d2 = sqrt((x*.5f - 44f).pow(2) + ((y*.5f - 16f) * 1.3f).pow(2))
            if (d1 < (3.6f + sin(x * 2.1f) * 0.4f) * def.pondScale ||
                d2 < (2.4f + cos(y * 1.9f) * 0.3f) * def.pondScale) {
                tiles[y][x].type = TileType.POND; tiles[y][x].tree = false; tiles[y][x].height = -1f
            }
        }
        // Landing tents near the centre + a dirt path
        placeStarter(BuildingType.TENT, 62, 46); placeStarter(BuildingType.TENT, 66, 46)
        placeStarter(BuildingType.TENT, 64, 50)
        for (x in 56..73) tile(x, 48)?.let { if (it.type != TileType.POND) { it.type = TileType.ROAD; it.tree = false } }
        val names = listOf("রহিম", "করিমা", "জসিম", "ফাতেমা", "আলম", "নূরজাহান", "সেলিম", "রোজিনা")
        val ages = listOf(62, 55, 34, 30, 28, 26, 24, 22) // বুড়ো রহিম সবার বড়ো
        names.forEachIndexed { i, n ->
            villagers.add(Villager(61f + i * 1.4f, 48.5f, n, (i * 47) % 360)
                .apply { age = ages[i]; prevX = x; prevY = y })
        }
        population = villagers.size
        started = true
        ensureDefaultSystems()
    }

    data class OldTile(val type: TileType, val crop: Float, val tree: Boolean,
                       val treeSeed: Int, val height: Float)

    /** Migrate an old 40x30 save onto the new 128x96 char: old village is centred,
     *  new land grows around it. Buildings/villagers are offset by the caller. */
    fun loadOldMap(oldW: Int, oldH: Int, old: List<OldTile>) {
        generate()
        buildings.clear(); villagers.clear(); animals.clear()
        val scale=if(oldW<=64 && oldH<=48) 2 else 1
        val dx = (W/scale - oldW) / 2; val dy = (H/scale - oldH) / 2
        var i = 0
        for (oy in 0 until oldH) for (ox in 0 until oldW) {
            if (i >= old.size) break
            val o = old[i++]
            val t = tile((ox + dx)*scale, (oy + dy)*scale) ?: continue
            t.type = o.type; t.crop = o.crop; t.cropKind = CropKind.RICE
            t.tree = o.tree; t.treeSeed = o.treeSeed; t.height = o.height; t.fish = -1f
            if(scale==2) FineGrid.expand(this,t)
        }
        migrated = true
    }
    fun migrationOffset(oldW: Int, oldH: Int) = (W - oldW) / 2 to (H - oldH) / 2
    private fun placeStarter(type: BuildingType, x: Int, y: Int) {
        Footprint.of(type).cells(x,y) { u,v -> tile(u,v)?.let { it.type = TileType.GRASS; it.tree = false } }
        buildings.add(Building(type, x, y).apply { progress = 1f; seed = x * 31 + y })
    }
}

object Story {
    val months = listOf("বৈশাখ","জ্যৈষ্ঠ","আষাঢ়","শ্রাবণ","ভাদ্র","আশ্বিন","কার্তিক","অগ্রহায়ণ","পৌষ","মাঘ","ফাল্গুন","চৈত্র")
    val seasons = listOf("গ্রীষ্ম","গ্রীষ্ম","বর্ষা","বর্ষা","শরৎ","শরৎ","হেমন্ত","হেমন্ত","শীত","শীত","বসন্ত","বসন্ত")
    data class Quest(val title: String, val goal: String, val who: String, val line: String, val done: String)
    val quests = listOf(
        Quest("অধ্যায় ১: চরে নামা", "৩টি ঘর বানাও", "বুড়ো রহিম",
            "এই চরটাই এখন আমাদের ঘর। তাঁবুতে আর কতদিন? আগে তিনটা ঘর তোলো, ছেলেমেয়েরা মাথা গোঁজার ঠাঁই পাক।",
            "ঘর উঠেছে! এখন পেটের চিন্তা — জমি তৈরি করে বীজ বোনো।"),
        Quest("অধ্যায় ১: মাটি তৈরি", "৪টি জমি বানিয়ে বীজ বোনো", "করিমা",
            "চরের মাটি নরম, ধান ভালো হবে। জমি কেটে বীজ বুনে দাও, আমি পানি দেব।",
            "বীজ বোনা হয়েছে। ফসল পাকলে তুলে গুদামে রাখতে হবে।"),
        Quest("অধ্যায় ১: প্রথম ফসল", "পাকা ফসল তোলো (২টি জমি)", "জসিম",
            "ধান পেকেছে! দেরি করলে পাখিতে খেয়ে যাবে। ফসল তোলার টুলে সোনালি জমি চিহ্নিত করে 🔨 চাপো।",
            "প্রথম ফসল ঘরে উঠল। এবার বেচার জায়গা চাই — একটা বাজার বসাও।"),
        Quest("অধ্যায় ১: হাট বসানো", "১টি বাজার বানাও", "আলম",
            "নৌকা ঘাটে এলে লোকজন কেনাবেচা করবে। বাজার বসালে টাকা আসবে, গ্রাম বাড়বে।",
            "হাট জমেছে! এবার ছেলেমেয়েদের পড়ার জায়গা আর নামাজের ঘর দরকার।"),
        Quest("অধ্যায় ১: গ্রামের প্রাণ", "স্কুল ও মসজিদ বানাও", "ফাতেমা",
            "ঘর হলো, ফসল হলো, হাট হলো। এখন স্কুল আর মসজিদ হলেই এটা সত্যিকারের গ্রাম।",
            "আলহামদুলিল্লাহ! চরটা এখন গ্রাম। বর্ষা আসার আগে আরও ঘর আর জমি বাড়াও।"),
        Quest("অধ্যায় ২: গ্রাম বাড়ানো", "৮টি ঘর ও ১০টি জমি করো", "বুড়ো রহিম",
            "নতুন পরিবার আসতে চায়। ঘর আর জমি বাড়ালে গ্রামটা বড় হবে, বর্ষার আগেই তৈরি হতে হবে।",
            "গ্রাম বড় হচ্ছে। বর্ষা এলে পানি বাড়বে — নিচু জমিতে সাবধান!"),
        Quest("অধ্যায় ২: পুকুরের মাছ", "পুকুরে পোনা ছেড়ে মাছ ধরো", "জসিম",
            "পুকুরটা খালি পড়ে আছে। পানি থেকে পোনা বেছে পুকুরে চিহ্ন দিয়ে 🔨 চাপো, মাছ বড় হলে ধরে বেচা যাবে।",
            "মাছ উঠেছে! পুকুর এখন গ্রামের আরেকটা আয়।"),
        Quest("অধ্যায় ২: পানি ও গুদাম", "নলকূপ ও গুদাম বানাও", "করিমা",
            "নদীর পানি খেয়ে পেট খারাপ হচ্ছে, আর ধান রাখার জায়গা নেই। নলকূপ আর গুদাম দরকার।",
            "পরিষ্কার পানি আর গুদাম হলো। এবার গবাদি পশু পালার কথা ভাবো।"),
        Quest("অধ্যায় ২: গোয়ালঘর", "গোয়াল বানিয়ে ৩টি পশু কেনো", "আলম",
            "গরু-ছাগল-হাঁস পাললে দুধ-ডিম থেকে রোজ আয় হবে। গোয়াল বানিয়ে পশু বেছে গোয়ালে চিহ্ন দিয়ে 🔨 চাপো।",
            "পশুপাখি এসেছে! গ্রামে এখন রোজের আয় আছে।"),
        Quest("অধ্যায় ৩: বাঁধ বাঁধো", "বর্ষার আগে ২টি বাঁধ দাও", "বুড়ো রহিম",
            "আষাঢ় এলেই নিচু জমি ডুববে। চরের কিনারায় বাঁধ দিলে আশপাশের জমি বাঁচবে।",
            "বাঁধ উঠেছে। বর্ষা এলেও গ্রাম টিকে থাকবে, ইনশাআল্লাহ।"),
        Quest("অধ্যায় ৩: ঘাট ও চা", "নৌকার ঘাট ও চায়ের দোকান বানাও", "ফাতেমা",
            "নদীর কিনারে ঘাট হলে মাঝি আসবে, বাণিজ্য বাড়বে। আর চায়ের দোকান হলে আড্ডা জমবে।",
            "ঘাটে নৌকা, দোকানে আড্ডা — চরটা এখন সত্যিকারের গ্রাম!"),
        Quest("অধ্যায় ৩: সোনার গ্রাম", "জনসংখ্যা ২০ ও সুখ ৭০% করো", "বুড়ো রহিম",
            "আরো পরিবার আসুক, সবার চাহিদা মিটুক — তাহলেই এই চরের নাম হবে সোনার গ্রাম।",
            "সোনার গ্রাম! শূন্য চর থেকে গড়া এই গ্রাম এখন সবার গর্ব।")
    )
    fun questDone(g: GameState, i: Int): Boolean = when (i) {
        0 -> g.countBuilt(BuildingType.HOUSE) >= 3
        1 -> g.sownTiles() >= 4
        2 -> g.harvested >= 2
        3 -> g.countBuilt(BuildingType.MARKET) >= 1
        4 -> g.countBuilt(BuildingType.SCHOOL) >= 1 && g.countBuilt(BuildingType.MOSQUE) >= 1
        5 -> g.countBuilt(BuildingType.HOUSE) >= 8 && g.farmTiles().size >= 10
        6 -> g.fishHarvested >= 1
        7 -> g.countBuilt(BuildingType.TUBEWELL) >= 1 && g.countBuilt(BuildingType.WAREHOUSE) >= 1
        8 -> g.countBuilt(BuildingType.BARN) >= 1 && g.animals.size >= 3
        9 -> g.countBuilt(BuildingType.EMBANK) >= 2
        10 -> g.countBuilt(BuildingType.GHAT) >= 1 && g.countBuilt(BuildingType.TEASTALL) >= 1
        11 -> g.population >= 20 && g.happiness >= 70
        else -> false
    }
    /** Human-readable progress for the quest panel, e.g. "ঘর ২/৩". */
    fun questProgress(g: GameState, i: Int): String = when (i) {
        0 -> "ঘর ${g.countBuilt(BuildingType.HOUSE)}/৩"
        1 -> "বীজ বোনা জমি ${g.sownTiles()}/৪"
        2 -> "ফসল তোলা ${g.harvested}/২"
        3 -> "বাজার ${g.countBuilt(BuildingType.MARKET)}/১"
        4 -> "স্কুল ${g.countBuilt(BuildingType.SCHOOL)}/১ · মসজিদ ${g.countBuilt(BuildingType.MOSQUE)}/১"
        5 -> "ঘর ${g.countBuilt(BuildingType.HOUSE)}/৮ · জমি ${g.farmTiles().size}/১০"
        6 -> "মাছ ধরা ${g.fishHarvested}/১"
        7 -> "নলকূপ ${g.countBuilt(BuildingType.TUBEWELL)}/১ · গুদাম ${g.countBuilt(BuildingType.WAREHOUSE)}/১"
        8 -> "গোয়াল ${g.countBuilt(BuildingType.BARN)}/১ · পশু ${g.animals.size}/৩"
        9 -> "বাঁধ ${g.countBuilt(BuildingType.EMBANK)}/২"
        10 -> "ঘাট ${g.countBuilt(BuildingType.GHAT)}/১ · চা দোকান ${g.countBuilt(BuildingType.TEASTALL)}/১"
        11 -> "মানুষ ${g.population}/২০ · সুখ ${g.happiness}%/৭০%"
        else -> ""
    }
}

