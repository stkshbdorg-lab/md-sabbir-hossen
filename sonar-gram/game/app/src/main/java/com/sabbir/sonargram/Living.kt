package com.sabbir.sonargram

import kotlin.math.*
import kotlin.random.Random

/**
 * B — জীবন্ত গ্রাম (v1.0-dev, অংশ ২): দিনচক্র, পরিবার, পেশা, সম্পর্ক,
 * চাহিদা-সুখ ও অতিথি।
 *
 * Pure Kotlin (no Android types) so the JVM harness tests every rule.
 * সময়ের হিসাব: ১ খেলার দিন = ১৪৪০ সেকেন্ড, dayFraction 0.25 = ভোর ৬টা।
 * বয়সের হিসাব সংক্ষেপ: প্রতি খেলার মাসে সবার বয়স ১ বছর বাড়ে, তাই
 * শিশুর বড় হওয়া, বিয়ে, বুড়ো হওয়া — পুরো জীবনচক্র খেলায় দেখা যায়।
 * সব তালিকা (পেশা, নাম, খবর) ডেটা-চালিত।
 */

// ------------------------------------------------------------------ পেশা

data class Profession(
    val name: String,
    val workplace: BuildingType?,   // null = জমি/পুকুর/ঘরভিত্তিক
    val dailyWage: Int,              // পরিবারের জমায় যোগ হয়
    val outdoor: Boolean,            // বৃষ্টিতে কাজ থামে
    val minAge: Int = 18, val maxAge: Int = 67
)

object Professions {
    val CATALOG: List<Profession> = listOf(
        Profession("কৃষক", null, 34, outdoor = true),
        Profession("জেলে", null, 38, outdoor = true, maxAge = 62),
        Profession("দোকানদার", BuildingType.MARKET, 52, outdoor = false),
        Profession("কামার", BuildingType.MARKET, 48, outdoor = false),
        Profession("ছুতার", BuildingType.WAREHOUSE, 46, outdoor = true),
        Profession("শিক্ষক", BuildingType.SCHOOL, 50, outdoor = false, maxAge = 72),
        Profession("ইমাম", BuildingType.MOSQUE, 42, outdoor = false, maxAge = 80),
        Profession("মাঝি", BuildingType.GHAT, 44, outdoor = true, maxAge = 60),
        Profession("চা-ওয়ালা", BuildingType.TEASTALL, 40, outdoor = false),
        Profession("পশুপালক", BuildingType.BARN, 36, outdoor = true),
        Profession("চিকিৎসক", BuildingType.CLINIC, 58, outdoor = false, maxAge = 72),
        Profession("ব্যাংক কর্মকর্তা", BuildingType.BANK, 54, outdoor = false),
        Profession("সোলার মিস্ত্রি", BuildingType.SOLARPLANT, 46, outdoor = true),
        Profession("শিক্ষার্থী", BuildingType.SCHOOL, 0, outdoor = false, minAge = 6, maxAge = 17),
        Profession("শিশু", null, 0, outdoor = false, minAge = 0, maxAge = 5),
        Profession("অবসর", null, 8, outdoor = false, minAge = 68, maxAge = 120)
    )
    fun byName(name: String): Profession =
        CATALOG.firstOrNull { it.name == name } ?: CATALOG[0]

    /** ঋতু অনুযায়ী আয়ের গুণক: বর্ষায় জেলে-মাঝির রোজগার, ফসলের মৌসুমে কৃষকের। */
    fun seasonWageFactor(job: String, month: Int): Float = when (job) {
        "জেলে" -> when (month) { 2, 3 -> 1.55f; 8, 9 -> 0.65f; else -> 1f }
        "মাঝি" -> when (month) { 2, 3 -> 1.4f; 8, 9 -> 0.8f; else -> 1f }
        "কৃষক" -> when (month) { 7, 8 -> 1.35f; 2, 3 -> 0.85f; else -> 1f }
        "দোকানদার", "চা-ওয়ালা" -> when (month) { 0, 8 -> 1.25f; 2, 3 -> 0.85f; else -> 1f }
        "পশুপালক" -> when (month) { 2, 3 -> 0.8f; 10, 11 -> 1.2f; else -> 1f }
        else -> 1f
    }
}

object Names {
    val ADULT = listOf("হাসান", "শারমিন", "ইমরান", "তানিয়া", "রফিক", "মর্জিনা",
        "কামাল", "সুমি", "নাজমুল", "হালিমা", "আকবর", "রেহানা", "শাহীন", "পারভীন",
        "মোস্তফা", "আয়েশা", "হারুন", "বিলকিস", "সিরাজ", "মনোয়ারা")
    val BABY = listOf("আরিফ", "নুসরাত", "তানভীর", "সাদিয়া", "রাকিব", "মাহি",
        "ফারহান", "ইসরাত", "শাকিল", "রুমা", "আদনান", "তাসনিম")
    val GUEST_RELATIVE = listOf("চাচা আব্দুল", "মামা সোলায়মান", "খালা রোকেয়া",
        "ফুপু জাহানারা", "চাচি সালেহা", "মামি নাজমা", "দাদা ইসমাইল", "নানি ফরিদা")
    val GUEST_TRADER = listOf("ব্যবসায়ী গফুর", "পাইকার হানিফ", "মহাজন কাদের",
        "ব্যবসায়ী রশিদ", "পাইকার বাবুল")
    val NEWS = listOf(
        "পাশের গ্রামে নতুন স্কুল হয়েছে, ছেলেমেয়েরা খুব খুশি।",
        "নদীর ওপারে এবার ধানের ফলন ভালো হয়েছে শুনলাম।",
        "শহরে চালের দর বেড়েছে, পাইকাররা বেশি দামে কিনছে।",
        "ওপারের চরে নতুন বাঁধ দিয়েছে, বর্ষায় আর পানি ওঠেনি।",
        "পাশের হাটে এবার মেলায় অনেক লোক হয়েছিল।",
        "নদীতে এবার ইলিশের ঝাঁক এসেছে বলে জেলেরা বলছে।"
    )
    val TENSION = listOf(
        "জমির সীমানা নিয়ে দুজনের মধ্যে কথা কাটাকাটি হয়েছে।",
        "নলকূপের পানির পালা নিয়ে মনোমালিন্য হয়েছে।",
        "বাজারের দর নিয়ে দুজনের মধ্যে তর্ক হয়েছে।",
        "গরু জমিতে ঢুকে ফসল খাওয়ায় রাগারাগি হয়েছে।"
    )
}

object Living {
    // ------------------------------------------------------------ ঘর বণ্টন

    /** প্রতিটি পরিবারের ঘর ঠিক করা: খালি ঘর আগে, তারপর তাঁবু, তারপর ভাগাভাগি। */
    fun assignHomes(g: GameState) {
        val houses = g.buildings.filter { it.type == BuildingType.HOUSE && it.progress >= 1f }
        val tents = g.buildings.filter { it.type == BuildingType.TENT && it.progress >= 1f }
        val valid = (houses + tents).map { it.x to it.y }.toSet()
        val taken = mutableSetOf<Pair<Int, Int>>()
        // যাদের ঘর এখনো আছে, তাদেরটা ধরে রাখো (ঘর বদলালে মানুষ বিভ্রান্ত হয়)
        for (f in g.families) {
            val home = f.homeX to f.homeY
            if (home in valid && home !in taken) taken.add(home)
            else { f.homeX = -1; f.homeY = -1 }
        }
        val free = (houses + tents).map { it.x to it.y }.filter { it !in taken }
            .toMutableList()
        for (f in g.families) {
            if (f.homeX >= 0) continue
            val spot = free.firstOrNull()
            if (spot != null) { f.homeX = spot.first; f.homeY = spot.second; free.remove(spot) }
        }
        // ঘর-তাঁবু দুটোই শেষ: কারো ঘরে ভাগ করে থাকা (গাদাগাদি চাহিদায় ধরা পড়ে)
        val shareable = (houses + tents).map { it.x to it.y }
        var i = 0
        for (f in g.families) {
            if (f.homeX >= 0 || shareable.isEmpty()) continue
            val spot = shareable[i++ % shareable.size]
            f.homeX = spot.first; f.homeY = spot.second
        }
    }

    fun homeOf(g: GameState, v: Villager): Pair<Int, Int>? {
        val fam = g.familyOf(v)
        if (fam != null && fam.homeX >= 0) return fam.homeX to fam.homeY
        val tent = g.buildings.firstOrNull { it.type == BuildingType.TENT }
        return tent?.let { it.x to it.y }
    }

    // ------------------------------------------------------------ পেশা বণ্টন

    /**
     * ভবন অনুযায়ী পেশার আসন: বাজার থাকলে দোকানদার+কামার, স্কুলে শিক্ষক,
     * মসজিদে ইমাম, ঘাটে মাঝি, পুকুরে জেলে, গুদামে ছুতার, ক্লিনিকে চিকিৎসক।
     * বয়স অনুযায়ী উপযুক্ত মানুষ আগে; বাকিরা কৃষক। শিশু/শিক্ষার্থী/অবসর আলাদা।
     */
    fun assignJobs(g: GameState) {
        val slots = mutableListOf<String>()
        fun add(job: String, n: Int) { repeat(n.coerceIn(0, 6)) { slots.add(job) } }
        add("ইমাম", g.countBuilt(BuildingType.MOSQUE))
        add("শিক্ষক", g.countBuilt(BuildingType.SCHOOL))
        add("চিকিৎসক", g.countBuilt(BuildingType.CLINIC))
        add("ব্যাংক কর্মকর্তা", g.countBuilt(BuildingType.BANK))
        add("সোলার মিস্ত্রি", g.countBuilt(BuildingType.SOLARPLANT))
        add("দোকানদার", g.countBuilt(BuildingType.MARKET) * 2)
        add("কামার", g.countBuilt(BuildingType.MARKET))
        add("চা-ওয়ালা", g.countBuilt(BuildingType.TEASTALL))
        add("মাঝি", g.countBuilt(BuildingType.GHAT))
        add("পশুপালক", g.countBuilt(BuildingType.BARN))
        add("ছুতার", g.countBuilt(BuildingType.WAREHOUSE) +
            if (g.buildings.any { it.progress < 1f }) 1 else 0)
        val pondTiles = g.tiles.sumOf { row -> row.count { it.type == TileType.POND } }
        add("জেলে", g.countBuilt(BuildingType.FISH_MARKET).coerceAtMost(1) + when {
            pondTiles >= 12 -> 3; pondTiles >= 4 -> 2; pondTiles > 0 -> 1; else -> 0
        } + if (g.countBuilt(BuildingType.GHAT) > 0) 1 else 0)

        val adults = g.villagers.filter { it.age in 18..80 }.toMutableList()
        for (v in g.villagers) {
            v.job = when {
                v.age < 6 -> "শিশু"
                v.age < 18 -> "শিক্ষার্থী"
                v.age >= 81 -> "অবসর"
                else -> "কৃষক"
            }
        }
        // গল্পের চরিত্রদের পেশা পিন করা (নূরজাহান শিক্ষক, আলম দোকানদার...)
        val pins = mapOf("নূরজাহান" to "শিক্ষক", "আলম" to "দোকানদার",
            "সেলিম" to "মাঝি", "জসিম" to "জেলে", "রোজিনা" to "চিকিৎসক",
            "ফাতেমা" to "কৃষক")
        for ((name, job) in pins) {
            if (job !in slots && job != "কৃষক") continue
            val v = adults.firstOrNull { it.name == name } ?: continue
            val prof = Professions.byName(job)
            if (v.age !in prof.minAge..prof.maxAge) continue
            v.job = job; adults.remove(v); slots.remove(job)
        }
        for (job in slots) {
            val prof = Professions.byName(job)
            // উপযুক্ত বয়সের মধ্যে যার বর্তমান কাজ এইটাই, সে-ই আগে (স্থিতি);
            // তারপর মাঝবয়সের কাছাকাছি মানুষ।
            val cand = adults.filter { it.age in prof.minAge..prof.maxAge }
                .minByOrNull { v ->
                    (if (v.job == job) -100 else 0) + abs(v.age - 38)
                } ?: continue
            cand.job = job
            adults.remove(cand)
        }
        for (v in adults) if (v.age >= 68) v.job = "অবসর"
    }

    // ------------------------------------------------------------ দিনচক্র

    fun hourOf(g: GameState): Float = finiteClamp(g.dayFraction, 0.32f, 0f, 1f) * 24f
    fun isFriday(g: GameState): Boolean = g.dayAbs() % 7 == 5
    // Stretch only the early and late shifts. School and midday meals retain clock time.
    fun routineHour(g: GameState): Float {
        val h = hourOf(g)
        val rise = DayNight.sunrise(g.month); val set = DayNight.sunset(g.month)
        return when {
            h < rise -> h * 5f / rise
            h < 9f -> 5f + (h-rise)*4f/(9f-rise)
            h <= 15f -> h
            h < set -> 15f + (h-15f)*3.6f/(set-15f)
            else -> 18.6f + (h-set)*5.4f/(24f-set)
        }
    }
    private fun devout(v: Villager): Boolean = v.id % 4 != 0

    /**
     * এখন এই মানুষটা কী করবে — সময়, বয়স, পেশা, আবহাওয়া, অসুস্থতা মিলিয়ে।
     * বৃষ্টিতে বাইরের কাজ থামে (আশ্রয়), ঝড়ে সবাই ঘরে; রাতে ঘুম।
     */
    fun scheduleActivity(g: GameState, v: Villager): Activity {
        val h = routineHour(g)
        val rain = g.weather.rainIntensity
        val storm = g.weather.kind == WeatherKind.STORM || rain > 0.85f
        val heavyRain = rain > 0.45f
        val hasMosque = g.countBuilt(BuildingType.MOSQUE) > 0
        val hasSchool = g.countBuilt(BuildingType.SCHOOL) > 0
        val hasTea = g.countBuilt(BuildingType.TEASTALL) > 0
        val hasMarket = g.countBuilt(BuildingType.MARKET) > 0
        val hasClinic = g.countBuilt(BuildingType.CLINIC) > 0

        if (v.sickDays > 0) {
            if (h >= 21.5f || h < 6f) return Activity.SLEEP
            return if (hasClinic && h in 8.5f..12.5f) Activity.CLINIC else Activity.REST
        }
        if (storm && v.job != "ইমাম") {
            return if (h >= 21.5f || h < 5.5f) Activity.SLEEP else Activity.SHELTER
        }
        // শিশু
        if (v.age < 6) return when {
            h >= 21f || h < 6.5f -> Activity.SLEEP
            h in 6.5f..7.5f || h in 12.5f..13.5f || h in 19f..20f -> Activity.EAT
            heavyRain -> Activity.HOME
            h in 9f..12f || h in 15f..18f -> Activity.PLAY
            else -> Activity.HOME
        }
        // শিক্ষার্থী
        if (v.age < 18) return when {
            h in 5f..5.7f && hasMosque && devout(v) -> Activity.PRAY
            h >= 22f || h < 6f -> Activity.SLEEP
            h in 6.5f..7.5f || h in 13f..14f || h in 19f..20f -> Activity.EAT
            h in 9f..13f && hasSchool && !storm -> Activity.SCHOOL
            heavyRain -> Activity.HOME
            h in 15f..18.5f -> Activity.PLAY
            h in 20f..22f -> Activity.HOME
            else -> Activity.HOME
        }
        // বয়স্ক / অবসর
        if (v.age >= 68 && v.job != "ইমাম" && v.job != "শিক্ষক") return when {
            h >= 21.5f || h < 5f -> Activity.SLEEP
            h in 5f..5.7f && hasMosque -> Activity.PRAY
            h in 6.5f..7.5f || h in 12.5f..13.5f || h in 19f..20f -> Activity.EAT
            h in 13f..13.6f && hasMosque -> Activity.PRAY
            h in 13.6f..15.5f -> Activity.REST
            heavyRain -> Activity.SHELTER
            h in 16f..18.5f && (hasTea || hasMarket) -> Activity.SOCIAL
            h in 18.6f..19.2f && hasMosque -> Activity.PRAY
            else -> Activity.HOME
        }
        // প্রাপ্তবয়স্ক কর্মজীবী
        val prof = Professions.byName(v.job)
        val friday = isFriday(g)
        return when {
            h >= 22f || h < 5f -> Activity.SLEEP
            h in 5f..5.7f -> if (hasMosque && (devout(v) || v.job == "ইমাম"))
                Activity.PRAY else Activity.SLEEP
            h in 5.7f..6.5f -> if (v.job == "জেলে" && !heavyRain) Activity.WORK else Activity.HOME
            h in 6.5f..7.4f -> Activity.EAT
            h in 7.4f..12.4f -> workOrShelter(v, prof, heavyRain)
            h in 12.4f..13f -> Activity.EAT
            h in 13f..13.6f -> if (hasMosque && (devout(v) || friday)) Activity.PRAY
                else Activity.REST
            friday && h in 13.6f..17.4f ->
                if (hasTea || hasMarket) Activity.SOCIAL else Activity.HOME
            h in 13.6f..14.2f -> Activity.REST // দুপুরের বিশ্রাম (গরমে জরুরি)
            h in 14.2f..17.4f -> workOrShelter(v, prof, heavyRain)
            h in 17.4f..18.6f -> when {
                heavyRain -> Activity.SHELTER
                hasMarket && (v.id + g.day) % 3 == 0 -> Activity.MARKET
                hasTea -> Activity.SOCIAL
                hasMarket -> Activity.MARKET
                else -> Activity.HOME
            }
            h in 18.6f..19.2f -> if (hasMosque && devout(v)) Activity.PRAY
                else if (hasTea && !heavyRain) Activity.SOCIAL else Activity.HOME
            h in 19.2f..20.2f -> Activity.EAT
            h in 20.2f..22f -> if ((hasTea || v.job == "চা-ওয়ালা") && !heavyRain)
                Activity.SOCIAL else Activity.HOME
            else -> Activity.HOME
        }
    }

    private fun workOrShelter(v: Villager, prof: Profession, heavyRain: Boolean): Activity =
        if (heavyRain && prof.outdoor) Activity.SHELTER else Activity.WORK

    /** কাজের জায়গার নোঙর টাইল (ভবন/জমি/পুকুর-পাড়/ঘাট)। */
    fun workplaceAnchor(g: GameState, v: Villager): Pair<Int, Int>? {
        fun building(t: BuildingType) = g.buildings
            .firstOrNull { it.type == t && it.progress >= 1f }?.let { it.x to it.y }
        return when (v.job) {
            "দোকানদার", "কামার" -> building(BuildingType.MARKET)
            "শিক্ষক", "শিক্ষার্থী" -> building(BuildingType.SCHOOL)
            "ইমাম" -> building(BuildingType.MOSQUE)
            "মাঝি" -> building(BuildingType.GHAT)
            "চা-ওয়ালা" -> building(BuildingType.TEASTALL)
            "পশুপালক" -> building(BuildingType.BARN)
            "চিকিৎসক" -> building(BuildingType.CLINIC)
            "ব্যাংক কর্মকর্তা" -> building(BuildingType.BANK)
            "সোলার মিস্ত্রি" -> building(BuildingType.SOLARPLANT)
            "ছুতার" -> g.buildings.firstOrNull { it.progress < 1f }?.let { it.x to it.y }
                ?: building(BuildingType.WAREHOUSE) ?: building(BuildingType.MARKET)
            "জেলে" -> {
                val ponds = g.tiles.flatMap { it.asList() }.filter { it.type == TileType.POND }
                if (ponds.isEmpty()) building(BuildingType.GHAT)
                else ponds[(v.id * 7) % ponds.size].let { it.x to it.y }
            }
            "কৃষক" -> {
                val farms = g.farmTiles()
                if (farms.isEmpty()) null
                else farms[(v.id * 5 + g.day) % farms.size].let { it.x to it.y }
            }
            else -> null
        }
    }

    /**
     * কার্যকলাপ অনুযায়ী গন্তব্য (হাঁটার যোগ্য টাইল)। নোঙরের চারপাশে
     * মানুষভেদে আলাদা জায়গা, যাতে সবাই এক টাইলে গাদাগাদি না করে।
     */
    fun destinationFor(g: GameState, v: Villager, act: Activity): Pair<Int, Int>? {
        fun building(t: BuildingType) = g.buildings
            .firstOrNull { it.type == t && it.progress >= 1f }?.let { it.x to it.y }
        // v1.2: ঘুম/খাওয়া/বিশ্রাম/আশ্রয় নিজের ঘর-তাঁবুর টাইলেই —
        // পাশের রাস্তায় নয় (স্ক্রিনশটে রাস্তায় ঘুমের সমস্যা)
        if (act == Activity.SLEEP || act == Activity.EAT || act == Activity.HOME ||
            act == Activity.REST || act == Activity.SHELTER || act == Activity.RETURN_HOME)
            return V12.shelterTile(g, v)
        val anchor: Pair<Int, Int>? = when (act) {
            Activity.SLEEP, Activity.EAT, Activity.HOME, Activity.REST,
            Activity.SHELTER, Activity.RETURN_HOME -> homeOf(g, v)
            Activity.WORK -> workplaceAnchor(g, v) ?: homeOf(g, v)
            Activity.SCHOOL -> building(BuildingType.SCHOOL) ?: homeOf(g, v)
            Activity.PRAY -> building(BuildingType.MOSQUE) ?: homeOf(g, v)
            Activity.SOCIAL -> building(BuildingType.TEASTALL)
                ?: building(BuildingType.MARKET) ?: homeOf(g, v)
            Activity.MARKET -> building(BuildingType.MARKET) ?: homeOf(g, v)
            Activity.CLINIC -> building(BuildingType.CLINIC) ?: homeOf(g, v)
            Activity.PLAY -> {
                val trees = g.tiles.flatMap { it.asList() }.filter { it.tree }
                if (trees.isEmpty()) homeOf(g, v)
                else trees[(v.id * 11 + g.day) % trees.size].let { it.x to it.y }
            }
        }
        val a = anchor ?: return null
        return walkableNear(g, a.first, a.second, v.id)
    }

    /** নোঙরের আশপাশে হাঁটার যোগ্য টাইল; seed অনুযায়ী ছড়িয়ে বাছাই। */
    fun walkableNear(g: GameState, ax: Int, ay: Int, seed: Int): Pair<Int, Int>? {
        if (Simulation.walkable(g, ax, ay)) return ax to ay
        g.buildingAt(ax,ay)?.let { b ->
            var count=0
            b.area.perimeter(b.x,b.y) { x,y -> if(Simulation.walkable(g,x,y)) count++ }
            if(count>0) {
                var n=seed.mod(count)
                b.area.perimeter(b.x,b.y) { x,y -> if(Simulation.walkable(g,x,y) && n--==0) return x to y }
            }
        }
        val cands = mutableListOf<Pair<Int, Int>>()
        for (r in 1..3) {
            for (dy in -r..r) for (dx in -r..r) {
                if (max(abs(dx), abs(dy)) != r) continue
                if (Simulation.walkable(g, ax + dx, ay + dy)) cands.add(ax + dx to ay + dy)
            }
            if (cands.isNotEmpty()) break
        }
        if (cands.isEmpty()) return null
        return cands[((seed % cands.size) + cands.size) % cands.size]
    }

    /** সুখ/অসুস্থতা অনুযায়ী কাজ ও হাঁটার গতি: খুশি মানুষ দ্রুত, অসুস্থ ধীর। */
    fun speedFactor(v: Villager): Float {
        var f = 0.78f + v.mood.coerceIn(0, 100) / 220f // 0.78 .. 1.23
        if (v.sickDays > 0) f *= 0.55f
        if (v.age < 10) f *= 0.8f
        if (v.age >= 68) f *= 0.72f
        return finiteClamp(f, 1f, 0.3f, 1.4f)
    }

    // ------------------------------------------------------------ চাহিদা-সুখ

    data class Needs(
        val food: Int, val water: Int, val housing: Int, val education: Int,
        val health: Int, val entertainment: Int, val overall: Int, val complaint: String
    )

    fun housingCapacity(g: GameState) = g.countBuilt(BuildingType.HOUSE) * 4 +
        g.countBuilt(BuildingType.TENT) * 2 + g.works.extra(BuildingType.HOUSE) + g.works.extra(BuildingType.TENT)

    fun hasRoom(g: GameState) = g.villagers.size + g.villagers.count { it.expectingMonths > 0 } <
        min(64,housingCapacity(g))

    fun needs(g: GameState): Needs {
        val pop = max(1, g.population)
        val children = g.villagers.count { it.age in 6..17 }
        val sick = g.villagers.count { it.sickDays > 0 }
        val food = run {
            val per = g.rice.toFloat() / pop
            var s = when {
                per >= 4f -> 100; per >= 2.5f -> 82; per >= 1.2f -> 58
                per >= 0.4f -> 34; g.rice > 0 -> 16; else -> 4
            }
            if (g.veg + g.fishStock + g.fruit > 0) s += 8
            if (g.v12.cropStock.values.sum() > 0) s += 6 // নতুন ফসলের মজুদ
            s.coerceIn(0, 100)
        }
        // আপগ্রেডের সুবিধা সত্যিই হিসাবে: নলকূপ/ঘরের ধারণক্ষমতা বাড়ে
        val waterCap = g.countBuilt(BuildingType.TUBEWELL) * 12 +
            g.works.extra(BuildingType.TUBEWELL)
        val water = if (g.countBuilt(BuildingType.TUBEWELL) == 0) 26
            else min(100, waterCap * 100 / pop)
        val housingCap = housingCapacity(g)
        val housing = min(100, housingCap * 100 / pop)
        var education = when {
            children == 0 -> 82
            g.countBuilt(BuildingType.SCHOOL) == 0 -> 14
            else -> min(100, (g.countBuilt(BuildingType.SCHOOL) * 18 +
                g.works.extra(BuildingType.SCHOOL)) * 100 / children)
        }
        if (g.economy.schoolBoostDays > 0) education = min(100, education + 12)
        val health = run {
            var s = if (g.countBuilt(BuildingType.CLINIC) == 0)
                max(30, 62 - pop) else min(100, 55 + g.countBuilt(BuildingType.CLINIC) * 30 +
                    g.works.extra(BuildingType.CLINIC))
            if (g.countBuilt(BuildingType.TUBEWELL) > 0) s += 8
            if (g.economy.clinicBoostDays > 0) s += 10
            if (g.economy.stock(ShopItem.SALT) > 0) s += 3
            s -= sick * 9
            s.coerceIn(0, 100)
        }
        val funScore = min(100, 18 + g.countBuilt(BuildingType.TEASTALL) * 42 +
            g.countBuilt(BuildingType.MARKET) * 24 + g.countBuilt(BuildingType.MOSQUE) * 18 +
            g.works.extra(BuildingType.MOSQUE) + g.countBuilt(BuildingType.PLAYGROUND)*26 +
            g.works.extra(BuildingType.PLAYGROUND) +
            (V12.powerLevel(g) * 22).toInt() + // সোলার বিদ্যুতে রাতের আলো
            if (g.countBuilt(BuildingType.BANK) > 0) 6 else 0)
        val overall = ((food * 22 + water * 16 + housing * 20 + education * 14 +
            health * 14 + funScore * 14) / 100f).roundToInt().coerceIn(0, 100)
        val complaint = when {
            g.rice <= 10 -> L10n.tr(g, "complaint_food")
            sick > 0 && g.countBuilt(BuildingType.CLINIC) == 0 ->
                L10n.tr(g, "complaint_sick", L10n.num(g, sick))
            housingCap < pop -> L10n.tr(g, "complaint_housing")
            waterCap < pop ->
                L10n.tr(g, "complaint_water")
            children >= 3 && g.countBuilt(BuildingType.SCHOOL) == 0 ->
                L10n.tr(g, "complaint_school")
            pop >= 12 && g.countBuilt(BuildingType.SCHOOL) == 0 ->
                L10n.tr(g, "complaint_school")
            g.countBuilt(BuildingType.MARKET) == 0 -> L10n.tr(g, "complaint_market")
            g.countBuilt(BuildingType.MOSQUE) == 0 -> L10n.tr(g, "complaint_mosque")
            pop >= 16 && g.countBuilt(BuildingType.TEASTALL) == 0 ->
                L10n.tr(g, "complaint_tea")
            pop >= 20 && g.countBuilt(BuildingType.CLINIC) == 0 ->
                L10n.tr(g, "complaint_clinic")
            else -> ""
        }
        return Needs(food, water, housing, education, health, funScore, overall, complaint)
    }

    /** গ্রামের সুখ = চাহিদা পূরণ + মানুষের মনের গড়। */
    fun refreshNeeds(g: GameState) {
        val n = needs(g)
        g.complaint = n.complaint
        val avgMood = if (g.villagers.isEmpty()) 60
            else g.villagers.sumOf { it.mood } / g.villagers.size
        g.happiness = (n.overall * 0.8f + avgMood * 0.2f).roundToInt().coerceIn(5, 100)
    }

    fun topNeedOf(g: GameState, v: Villager): String {
        val n = needs(g)
        return when {
            v.sickDays > 0 && g.countBuilt(BuildingType.CLINIC) == 0 ->
                "অসুস্থ, চিকিৎসা কেন্দ্র চাই"
            v.sickDays > 0 -> "অসুস্থ, বিশ্রাম চাই"
            v.age in 6..17 && g.countBuilt(BuildingType.SCHOOL) == 0 -> "স্কুলে পড়তে চায়"
            n.food < 45 -> "খাবারের চিন্তা"
            n.housing < 60 -> "ঘরে গাদাগাদি, আরেকটা ঘর চাই"
            n.water < 60 -> "পরিষ্কার পানি চাই"
            n.health < 45 -> "চিকিৎসা কেন্দ্র চাই"
            n.entertainment < 45 -> "আড্ডার জায়গা চাই"
            else -> "সব চাহিদা মোটামুটি মিটেছে"
        }
    }

    // ------------------------------------------------------------ সম্পর্ক

    fun spouseOf(g: GameState, v: Villager): Villager? {
        val rel = g.relationships.firstOrNull {
            it.kind == RelationKind.SPOUSE && (it.aId == v.id || it.bId == v.id) &&
                g.villagerById(if (it.aId == v.id) it.bId else it.aId) != null
        } ?: return null
        return g.villagerById(if (rel.aId == v.id) rel.bId else rel.aId)
    }

    fun isCloseKin(g: GameState, a: Villager, b: Villager): Boolean {
        if (a.familyId > 0 && a.familyId == b.familyId) {
            val rel = g.relationshipBetween(a.id, b.id)
            if (rel == null || rel.kind != RelationKind.FRIEND) return true
        }
        val rel = g.relationshipBetween(a.id, b.id)
        return rel != null && rel.kind in listOf(
            RelationKind.PARENT, RelationKind.CHILD, RelationKind.SIBLING,
            RelationKind.SPOUSE)
    }

    /** affinity বদল; নতুন সম্পর্ক তৈরি হয়, টানাপোড়েনে RIVAL, মিটমাটে FRIEND। */
    fun adjustAffinity(g: GameState, aId: Int, bId: Int, delta: Int): Relationship? {
        if (aId <= 0 || bId <= 0 || aId == bId) return null
        var rel = g.relationshipBetween(aId, bId)
        if (rel == null) {
            rel = Relationship(aId, bId, RelationKind.FRIEND).apply { affinity = 20 }
            g.relationships.add(rel)
        }
        rel.affinity = (rel.affinity + delta).coerceIn(-100, 100)
        if (rel.kind == RelationKind.FRIEND && rel.affinity < -25)
            rel.kind = RelationKind.RIVAL
        if (rel.kind == RelationKind.RIVAL && rel.affinity > 35)
            rel.kind = RelationKind.FRIEND
        return rel
    }

    private fun relationshipEvents(g: GameState, rnd: Random) {
        val adults = g.villagers.filter { it.age >= 16 }
        if (adults.size < 2) return
        // আড্ডায় বন্ধুত্ব বাড়ে
        val social = adults.filter {
            it.activity == Activity.SOCIAL || it.activity == Activity.MARKET
        }
        if (social.size >= 2) {
            repeat(min(3, social.size / 2)) {
                val a = social[rnd.nextInt(social.size)]
                val b = social[rnd.nextInt(social.size)]
                if (a !== b) adjustAffinity(g, a.id, b.id, 2 + rnd.nextInt(3))
            }
        }
        // স্বামী-স্ত্রীর টান ধীরে বাড়ে
        for (rel in g.relationships.filter { it.kind == RelationKind.SPOUSE })
            if (rnd.nextFloat() < 0.4f) adjustAffinity(g, rel.aId, rel.bId, 1)
        // মাঝে মাঝে টানাপোড়েন
        if (rnd.nextFloat() < 0.10f) {
            val a = adults[rnd.nextInt(adults.size)]
            val b = adults[rnd.nextInt(adults.size)]
            if (a !== b && spouseOf(g, a) !== b) {
                val rel = adjustAffinity(g, a.id, b.id, -(4 + rnd.nextInt(7)))
                if (rel != null && rel.affinity < -15 && rnd.nextFloat() < 0.6f)
                    Simulation.say(g, "${a.name} ও ${b.name}: ${Names.TENSION[rnd.nextInt(Names.TENSION.size)]}")
            }
        }
        // মিটমাট
        val rivals = g.relationships.filter { it.kind == RelationKind.RIVAL }
        if (rivals.isNotEmpty() && rnd.nextFloat() < 0.25f) {
            val rel = rivals[rnd.nextInt(rivals.size)]
            adjustAffinity(g, rel.aId, rel.bId, 6 + rnd.nextInt(6))
            if (rel.kind == RelationKind.FRIEND) {
                val a = g.villagerById(rel.aId); val b = g.villagerById(rel.bId)
                if (a != null && b != null)
                    Simulation.say(g, L10n.tr(g, "reconcile", a.name, b.name))
            }
        }
    }

    // ------------------------------------------------------------ পরিবার ঘটনা

    /** দুই প্রাপ্তবয়স্কের বিয়ে: নতুন পরিবার (ঘর থাকলে) নয়তো এক পরিবারে যোগ। */
    fun marry(g: GameState, a: Villager, b: Villager): Boolean {
        if (a === b || a !in g.villagers || b !in g.villagers || a.age < 18 || b.age < 18) return false
        if (spouseOf(g, a) != null || spouseOf(g, b) != null) return false
        if (isCloseKin(g, a, b)) return false
        val housesFree = g.countBuilt(BuildingType.HOUSE) * 4 + g.works.extra(BuildingType.HOUSE) > g.population
        val oldFamA = g.familyOf(a); val oldFamB = g.familyOf(b)
        fun share(f: Family?) = if (f == null) 0 else f.savings / max(1,f.memberIds.size)
        val shareA = share(oldFamA); val shareB = share(oldFamB)
        if (housesFree) {
            if (shareA + shareB > 10_000_000) return false
            val fam = Family(g.nextFamilyId++, "${a.name}-এর পরিবার")
            fam.savings = shareA + shareB
            oldFamA?.let { it.savings -= shareA }; oldFamB?.let { it.savings -= shareB }
            oldFamA?.memberIds?.remove(a.id); oldFamB?.memberIds?.remove(b.id)
            fam.memberIds.add(a.id); fam.memberIds.add(b.id)
            a.familyId = fam.id; b.familyId = fam.id
            g.families.add(fam)
        } else if (oldFamA != null) {
            if (oldFamA.savings + shareB > 10_000_000) return false
            oldFamB?.let { it.savings -= shareB }; oldFamA.savings += shareB
            oldFamB?.memberIds?.remove(b.id)
            if (b.id !in oldFamA.memberIds) oldFamA.memberIds.add(b.id)
            b.familyId = oldFamA.id
        } else return false
        g.families.removeAll { it.memberIds.isEmpty() }
        val rel = Relationship(a.id, b.id, RelationKind.SPOUSE).apply { affinity = 82 }
        g.relationships.removeAll {
            (it.aId == a.id && it.bId == b.id) || (it.aId == b.id && it.bId == a.id)
        }
        g.relationships.add(rel)
        a.mood = min(100, a.mood + 12); b.mood = min(100, b.mood + 12)
        assignHomes(g)
        if (g.unlockAchievement("first_marriage")) { /* নীরব অর্জন */ }
        Engine.festivalBurst(g, a.x, a.y - 0.6f, 44)
        g.stats.marriages++
        val msg = L10n.tr(g, "marriage", a.name, b.name)
        if (g.dialogue == null) {
            g.dialogue = msg; g.dialogueWho = "বিয়ের খবর"; g.dialogueKind = 0
        } else Simulation.say(g, msg)
        return true
    }

    private fun tryMarriage(g: GameState, rnd: Random) {
        if (g.population >= 60) return
        val singles = g.villagers.filter {
            it.age in 18..42 && spouseOf(g, it) == null && it.sickDays == 0
        }
        if (singles.size < 2) return
        // যাদের মধ্যে টান বেশি, তারাই আগে
        val pairs = mutableListOf<Triple<Villager, Villager, Int>>()
        for (i in singles.indices) for (j in i + 1 until singles.size) {
            val a = singles[i]; val b = singles[j]
            if (isCloseKin(g, a, b)) continue
            val aff = g.relationshipBetween(a.id, b.id)?.affinity ?: 25
            pairs.add(Triple(a, b, aff))
        }
        if (pairs.isEmpty()) return
        pairs.sortByDescending { it.third }
        val (a, b, aff) = pairs.first()
        val chance = 0.16f + max(0, aff) / 220f +
            if (g.countBuilt(BuildingType.HOUSE) * 4 > g.population) 0.14f else 0f
        if (rnd.nextFloat() < chance) marry(g, a, b)
    }

    /** শিশু জন্ম: পরিবারে যোগ, বাবা-মা ও ভাই-বোনের সম্পর্কসহ। */
    fun birthChild(g: GameState, parent: Villager, rnd: Random): Villager? {
        val fam = g.familyOf(parent) ?: return null
        if (parent !in g.villagers || parent.age < 18 || g.villagers.size >= 64) return null
        val spouse = spouseOf(g, parent)
        val used = g.villagers.map { it.name }.toSet()
        val name = Names.BABY.firstOrNull { it !in used }
            ?: Names.BABY[rnd.nextInt(Names.BABY.size)]
        val home = homeOf(g, parent)
        val baby = Villager(
            (home?.first ?: 32) + 0.5f, (home?.second ?: 24) + 1.2f,
            name, rnd.nextInt(360)
        ).apply {
            id = g.nextVillagerId++; familyId = fam.id; age = 0
            health = 96; mood = 85; job = "শিশু"; prevX = x; prevY = y
            speed = 0.65f
        }
        // ঘরের পাশে হাঁটার জায়গায় রাখো
        walkableNear(g, baby.x.toInt(), baby.y.toInt(), baby.id)?.let {
            baby.x = it.first + 0.5f; baby.y = it.second + 0.5f
            baby.prevX = baby.x; baby.prevY = baby.y
        }
        Land.rescue(g,baby)
        g.villagers.add(baby)
        if (baby.id !in fam.memberIds) fam.memberIds.add(baby.id)
        for (p in listOfNotNull(parent, spouse)) {
            if (g.relationshipBetween(p.id, baby.id) == null)
                g.relationships.add(Relationship(p.id, baby.id, RelationKind.PARENT)
                    .apply { affinity = 90 })
        }
        for (mid in fam.memberIds) {
            if (mid == baby.id || mid == parent.id || mid == spouse?.id) continue
            val sib = g.villagerById(mid) ?: continue
            if (sib.age < 25 && g.relationshipBetween(sib.id, baby.id) == null)
                g.relationships.add(Relationship(sib.id, baby.id, RelationKind.SIBLING)
                    .apply { affinity = 78 })
        }
        g.population = g.villagers.size
        parent.expectingMonths = 0; spouse?.expectingMonths = 0
        g.unlockAchievement("first_baby")
        Engine.festivalBurst(g, baby.x, baby.y - 0.5f, 36)
        g.stats.births++
        val msg = L10n.tr(g, "birth", fam.name, name)
        if (g.dialogue == null) {
            g.dialogue = msg; g.dialogueWho = "সুখবর"; g.dialogueKind = 0
        } else Simulation.say(g, msg)
        return baby
    }

    private fun familyGrowth(g: GameState, rnd: Random) {
        // অপেক্ষার মাস শেষ হলে জন্ম
        for (v in g.villagers.toList()) {
            if (v.expectingMonths > 0) {
                v.expectingMonths--
                if (v.expectingMonths == 0) birthChild(g, v, rnd)
            }
        }
        // নতুন সন্তানের সম্ভাবনা (খাবার-ঘর-সুখ থাকলে)
        if (g.population >= 60 || g.rice <= g.population || !hasRoom(g)) return
        val couples = g.relationships.filter { it.kind == RelationKind.SPOUSE }
        for (rel in couples) {
            val a = g.villagerById(rel.aId) ?: continue
            val b = g.villagerById(rel.bId) ?: continue
            if (a.age !in 20..42 || b.age !in 20..42) continue
            if (a.expectingMonths > 0 || b.expectingMonths > 0) continue
            val fam = g.familyOf(a) ?: continue
            if (fam.memberIds.size >= 8) continue
            if (rnd.nextFloat() < 0.16f) {
                val carrier = if (a.age <= b.age) a else b
                carrier.expectingMonths = 3
                Simulation.say(g, L10n.tr(g, "expecting", fam.name))
                break // এক মাসে একটাই খবর, গ্রামে হইচই নয়
            }
        }
    }

    /**
     * মৃত্যু — সংবেদনশীলভাবে: শান্ত বার্তা, পরিবারে শোকের দিন, কোনো
     * আকস্মিক ধ্বংস নয়। শেষ কয়েকজনকে কখনো নেওয়া হয় না (গ্রাম টিকে থাকে)।
     */
    fun handleDeath(g: GameState, v: Villager): Boolean {
        if (g.villagers.size <= 4 || v !in g.villagers) return false
        val fam = g.familyOf(v)
        val spouse = spouseOf(g, v)
        LifeStories.remember(g,v)
        g.villagers.remove(v)
        fam?.memberIds?.remove(v.id)
        if (fam != null) {
            fam.griefDays = 14
            fam.happiness = max(5, fam.happiness - 18)
        }
        spouse?.let { it.mood = max(5, it.mood - 22) }
        g.families.removeAll { it.memberIds.isEmpty() }
        g.population = g.villagers.size
        assignHomes(g); assignJobs(g)
        g.stats.deaths++
        val msg = L10n.tr(g, "death", v.name, L10n.num(g, v.age))
        if (g.dialogue == null) {
            g.dialogue = msg; g.dialogueWho = "শোকসংবাদ"; g.dialogueKind = 0
        } else Simulation.say(g, msg)
        return true
    }

    /** মাসিক জীবনচক্র: ১২ মাসে বয়স +১ বছর, বিয়ে, সন্তান, বয়স্কের মৃত্যুঝুঁকি। */
    fun monthlyLife(g: GameState, rnd: Random) {
        for (v in g.villagers) if (++v.ageMonths >= 12) {
            v.ageMonths = 0
            v.age = min(120, v.age + 1)
        }
        assignJobs(g)
        familyGrowth(g, rnd)
        tryMarriage(g, rnd)
        // মৃত্যুঝুঁকি: বয়স ও শরীর অনুযায়ী, এক মাসে সর্বোচ্চ একজন
        val candidates = g.villagers.filter { it.age >= 70 }
            .sortedByDescending { it.age }
        for (v in candidates) {
            var risk = (v.age - 68) * 0.007f
            if (v.health < 45) risk += 0.05f
            if (v.sickDays > 0) risk += 0.04f
            if (g.countBuilt(BuildingType.CLINIC) > 0) risk *= 0.6f
            if (rnd.nextFloat() < min(0.30f, risk)) {
                handleDeath(g, v)
                break
            }
        }
    }

    // ------------------------------------------------------------ স্বাস্থ্য

    private fun healthDaily(g: GameState, rnd: Random) {
        val monsoon = g.month == 2 || g.month == 3
        val winter = g.month == 8 || g.month == 9
        val hasClinic = g.countBuilt(BuildingType.CLINIC) > 0
        val hasWater = g.countBuilt(BuildingType.TUBEWELL) > 0
        var newSick: Villager? = null
        for (v in g.villagers) {
            if (v.sickDays > 0) {
                v.sickDays--
                v.health = min(100, v.health + if (hasClinic) 7 else 3)
                if (v.sickDays == 0) v.health = max(v.health, 72)
                continue
            }
            var chance = 0.0035f
            if (monsoon && !hasWater) chance += 0.011f // পানিবাহিত রোগ
            if (monsoon) chance += 0.004f
            if (winter && v.age >= 60) chance += 0.009f // শীতে বয়স্কদের কষ্ট
            if (g.weather.temperatureC > 37f && v.age >= 60) chance += 0.006f
            if (g.rice <= 0) chance += 0.008f
            if (hasClinic) chance *= 0.55f
            if (rnd.nextFloat() < chance && v.age >= 2) {
                v.sickDays = 2 + rnd.nextInt(4)
                v.health = max(25, v.health - 22)
                if (newSick == null) newSick = v
            } else {
                val target = when {
                    g.rice > g.population -> 92
                    g.rice > 0 -> 78
                    else -> 55
                }
                v.health += (target - v.health).coerceIn(-2, 2)
                v.health = v.health.coerceIn(5, 100)
            }
        }
        if (newSick != null) {
            Simulation.say(g, if (hasClinic) L10n.tr(g, "sick_clinic", newSick.name)
            else L10n.tr(g, "sick_no_clinic", newSick.name))
        }
    }

    // ------------------------------------------------------------ অতিথি

    fun spawnGuest(g: GameState, kind: GuestKind, rnd: Random): Guest? {
        if (g.guests.size >= 3 || g.families.isEmpty()) return null
        val ghat = g.buildings.firstOrNull {
            it.type == BuildingType.GHAT && it.progress >= 1f
        }
        val anchor = ghat?.let { it.x to it.y } ?: (32 to 24)
        val spot = walkableNear(g, anchor.first, anchor.second, rnd.nextInt(1000))
            ?: return null
        val name = if (kind == GuestKind.RELATIVE)
            Names.GUEST_RELATIVE[rnd.nextInt(Names.GUEST_RELATIVE.size)]
        else Names.GUEST_TRADER[rnd.nextInt(Names.GUEST_TRADER.size)]
        val host = g.families[rnd.nextInt(g.families.size)]
        val guest = Guest(spot.first + 0.5f, spot.second + 0.5f, name,
            rnd.nextInt(360), kind, 2 + rnd.nextInt(3), host.id).apply {
            id = -(g.guests.size + 1) - rnd.nextInt(1000)
            age = 30 + rnd.nextInt(30); job = kind.label
            prevX = x; prevY = y
        }
        g.guests.add(guest)
        g.stats.guestsHosted++
        // উপহার ও খবর
        when (kind) {
            GuestKind.RELATIVE -> {
                when (rnd.nextInt(3)) {
                    0 -> g.rice += 6
                    1 -> g.wood += 15
                    else -> g.fruit += 5
                }
                host.savings += 40
                Simulation.say(g, L10n.tr(g, "guest_relative", name, host.name, Names.NEWS[rnd.nextInt(Names.NEWS.size)]))
            }
            GuestKind.TRADER -> {
                if (g.rice > 40) {
                    val sell = min(12, g.rice - 30)
                    g.rice -= sell; g.works.wallet.credit(sell * (g.ricePrice + 8))
                    Simulation.say(g, L10n.tr(g, "guest_trader_buy", name))
                } else {
                    g.works.wallet.credit(60)
                    Simulation.say(g, L10n.tr(g, "guest_trader", name))
                }
            }
        }
        g.unlockAchievement("guest_welcome")
        return guest
    }

    private fun guestDaily(g: GameState, rnd: Random) {
        // আসা: ঘাট থাকলে নৌকায় অতিথি আসতে পারে
        if (g.countBuilt(BuildingType.GHAT) > 0 && g.guests.size < 2 &&
            rnd.nextFloat() < 0.20f) {
            val kind = if (g.countBuilt(BuildingType.MARKET) > 0 && rnd.nextFloat() < 0.45f)
                GuestKind.TRADER else GuestKind.RELATIVE
            spawnGuest(g, kind, rnd)
        }
        // থাকা-খাওয়া ও বিদায়
        for (guest in g.guests.toList()) {
            if (guest.haatSlot>=0 || guest.leaving) continue
            guest.daysLeft--
            // আতিথেয়তা: খাবার লাগে
            if (g.rice > max(4, g.population / 2)) g.rice -= 1
            else {
                val host = g.families.firstOrNull { it.id == guest.hostFamilyId }
                if (host != null && host.savings >= 30) host.savings -= 30
                else guest.mood = max(10, guest.mood - 15)
            }
            if (guest.kind == GuestKind.TRADER &&
                g.countBuilt(BuildingType.MARKET) > 0) {
                g.works.wallet.credit(18 + rnd.nextInt(28)) // হাটে কেনাবেচা
            }
            if (guest.daysLeft <= 0) {
                guest.leaving = true
                guest.activityKey = "" // ঘাটের দিকে হাঁটা শুরু
            }
        }
    }

    /** অতিথি ঘাটে পৌঁছালে বিদায়: উপহার/টাকা রেখে নৌকায় ওঠে। */
    fun guestDepart(g: GameState, guest: Guest, rnd: Random) {
        g.guests.remove(guest)
        val host = g.families.firstOrNull { it.id == guest.hostFamilyId }
        when (guest.kind) {
            GuestKind.RELATIVE -> {
                host?.savings = (host?.savings ?: 0) + 60
                Simulation.say(g, L10n.tr(g, "guest_leave_relative", guest.name))
            }
            GuestKind.TRADER -> {
                g.works.wallet.credit(70 + rnd.nextInt(60))
                Simulation.say(g, L10n.tr(g, "guest_leave_trader", guest.name))
            }
        }
    }

    fun guestDestination(g: GameState, guest: Guest): Pair<Int, Int>? {
        val h = routineHour(g)
        if (guest.leaving) {
            val ghat = g.buildings.firstOrNull {
                it.type == BuildingType.GHAT && it.progress >= 1f
            }
            val anchor = ghat?.let { it.x to it.y } ?: (32 to 24)
            return walkableNear(g, anchor.first, anchor.second, guest.id)
        }
        val host = g.families.firstOrNull { it.id == guest.hostFamilyId }
        val home = if (host != null && host.homeX >= 0) host.homeX to host.homeY
            else 32 to 24
        val anchor = when {
            h >= 21.5f || h < 6.5f -> home
            h in 9f..12f && guest.kind == GuestKind.TRADER ->
                g.buildings.firstOrNull {
                    it.type == BuildingType.MARKET && it.progress >= 1f
                }?.let { it.x to it.y } ?: home
            h in 16f..19f ->
                g.buildings.firstOrNull {
                    it.type == BuildingType.TEASTALL && it.progress >= 1f
                }?.let { it.x to it.y } ?: home
            h in 12.5f..14f || h in 19f..20.5f -> home
            else -> g.buildings.firstOrNull {
                it.type == BuildingType.MARKET && it.progress >= 1f
            }?.let { it.x to it.y } ?: home
        }
        // রাতে অতিথিও ঘরের ভেতরে ঘুমাবে, রাস্তায় নয়
        if ((h >= 21.5f || h < 6.5f) && !guest.leaving) return if (V12.homeAt(g,home.first,home.second)) home else V12.shelterTile(g,guest)
        return walkableNear(g, anchor.first, anchor.second, guest.id)
    }

    // ------------------------------------------------------------ দৈনিক জীবন

    /**
     * রোজের জীবন: পেশার আয় পরিবারের জমায়, মন-সুখের হিসাব, স্বাস্থ্য,
     * সম্পর্কের ঘটনা, অতিথি। মাসের ১ তারিখে জীবনচক্র (বয়স/বিয়ে/জন্ম/মৃত্যু)।
     * গ্রামের টাকায় সরাসরি হাত দেয় না (অর্থনীতি Simulation-এর), শুধু
     * অতিথি-ব্যবসায়ীর কেনাবেচা ছাড়া।
     */
    fun dailyLife(g: GameState, rnd: Random) {
        assignHomes(g)
        assignJobs(g)
        val n = needs(g)
        val friday = isFriday(g)
        // পেশার আয় -> পরিবারের জমা (সুখ ও ঋতু অনুযায়ী)
        for (v in g.villagers) {
            val fam = g.familyOf(v) ?: continue
            val prof = Professions.byName(v.job)
            if (prof.dailyWage <= 0) continue
            var wage = prof.dailyWage *
                Professions.seasonWageFactor(v.job, g.month) *
                Economy.wageFactor(g, v) * // D: দর/জাল/নৌকা/সুনাম
                (0.75f + v.mood / 200f)
            if (v.sickDays > 0) wage *= 0.25f
            if (friday && v.job !in listOf("ইমাম", "দোকানদার", "চা-ওয়ালা")) wage *= 0.5f
            fam.savings = (fam.savings + wage.roundToInt()).coerceIn(0, 10_000_000)
        }
        // পরিবারের সুখ ও সদস্যদের মন
        for (fam in g.families) {
            if (fam.griefDays > 0) fam.griefDays--
            val members = fam.memberIds.mapNotNull { g.villagerById(it) }
            val sickCount = members.count { it.sickDays > 0 }
            val spouseAff = g.relationships
                .filter { it.kind == RelationKind.SPOUSE &&
                    (it.aId in fam.memberIds || it.bId in fam.memberIds) }
                .map { it.affinity }.average().let { if (it.isNaN()) 50.0 else it }
            var happy = n.overall + min(14, fam.savings / 60) +
                ((spouseAff - 50) / 6).roundToInt() - sickCount * 7
            if (fam.griefDays > 0) happy -= 12
            if (members.size > 6) happy -= 5
            fam.happiness = happy.coerceIn(5, 100)
            // খাবার কম হলে জমা টাকায় বাজার থেকে ধান কেনা
            if (g.rice < g.population && fam.savings > 200 &&
                g.countBuilt(BuildingType.MARKET) > 0) {
                fam.savings -= 120; g.rice += 6
            }
        }
        for (v in g.villagers) {
            val fam = g.familyOf(v)
            val target = fam?.happiness ?: n.overall
            v.mood += (target - v.mood).coerceIn(-4, 4)
            if (v.sickDays > 0) v.mood -= 2
            v.mood = v.mood.coerceIn(5, 100)
        }
        healthDaily(g, rnd)
        relationshipEvents(g, rnd)
        guestDaily(g, rnd)
        if (g.day == 1) monthlyLife(g, rnd)
        refreshNeeds(g)
    }

    // ------------------------------------------------------------ পরিচিতি

    private fun relationLabel(kind: RelationKind): String = when (kind) {
        RelationKind.SPOUSE -> "জীবনসঙ্গী"
        RelationKind.PARENT -> "বাবা-মা"
        RelationKind.CHILD -> "সন্তান"
        RelationKind.SIBLING -> "ভাই-বোন"
        RelationKind.FRIEND -> "বন্ধু"
        RelationKind.RIVAL -> "মনোমালিন্য"
    }

    /** মানুষে ট্যাপ করলে: পরিবার, সম্পর্ক, চাহিদা, মন, শরীর — সব একসাথে। */
    fun personInfo(g: GameState, v: Villager): String {
        val fam = g.familyOf(v)
        val sb = StringBuilder()
        sb.append("${v.name} · ${bn(v.age)} বছর · ${v.job} · এখন ${v.activity.label}")
        if (v.expectingMonths > 0) sb.append(" · পরিবারে নতুন অতিথি আসছে")
        sb.append("\n")
        if (fam != null) {
            val members = fam.memberIds.mapNotNull { g.villagerById(it) }
                .filter { it.id != v.id }
            sb.append("${fam.name} · জমা ${bn(fam.savings)} টাকা · পরিবারের সুখ ${bn(fam.happiness)}%")
            if (members.isNotEmpty()) {
                sb.append("\nপরিবার: ")
                sb.append(members.take(6).joinToString(", ") { m ->
                    val rel = g.relationshipBetween(v.id, m.id)
                    if (rel != null) "${m.name} (${relationLabel(rel.kind)})" else m.name
                })
            }
            sb.append("\n")
        }
        val rels = g.relationships.filter { it.aId == v.id || it.bId == v.id }
            .mapNotNull { rel ->
                val other = g.villagerById(if (rel.aId == v.id) rel.bId else rel.aId)
                other?.let { it to rel }
            }
        val closest = rels.filter { it.second.kind == RelationKind.FRIEND }
            .maxByOrNull { it.second.affinity }
        val rival = rels.filter { it.second.kind == RelationKind.RIVAL }
            .minByOrNull { it.second.affinity }
        if (closest != null && closest.second.affinity > 35)
            sb.append("ঘনিষ্ঠ বন্ধু: ${closest.first.name}। ")
        if (rival != null)
            sb.append("${rival.first.name}-এর সঙ্গে মনোমালিন্য আছে। ")
        sb.append("\nমন ${bn(v.mood)}% · শরীর " +
            if (v.sickDays > 0) "অসুস্থ (আরো ${bn(v.sickDays)} দিন বিশ্রাম)"
            else if (v.health >= 80) "ভালো" else "দুর্বল")
        sb.append("\nচাহিদা: ${topNeedOf(g, v)}।")
        return sb.toString()
    }

    fun guestInfo(g: GameState, guest: Guest): String {
        if (guest.haatSlot>=0) return Haat.description(g,guest.haatSlot)
        val host = g.families.firstOrNull { it.id == guest.hostFamilyId }
        return "${guest.name} · ${guest.kind.label} অতিথি\n" +
            "${host?.name ?: "গ্রাম"}-এর বাড়িতে উঠেছেন, " +
            if (guest.leaving) "বিদায়ের পথে ঘাটের দিকে যাচ্ছেন।"
            else "আরো ${bn(max(1, guest.daysLeft))} দিন থাকবেন।"
    }
}
