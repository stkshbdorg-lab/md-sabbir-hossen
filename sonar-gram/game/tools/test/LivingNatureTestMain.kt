package com.sabbir.sonargram

import android.content.Context
import org.json.JSONObject
import java.io.File
import kotlin.math.abs
import kotlin.random.Random

/**
 * v1.0-dev অংশ ২ (B জীবন্ত গ্রাম + C পানি/প্রকৃতি) টেস্ট:
 * দিনচক্র, পরিবার ঘটনা, সম্পর্ক, অতিথি, স্রোত, বন্যা বিস্তার ক্রম,
 * ভাঙন সীমা, কাদায় গতি, গাছ বৃদ্ধি, ভাষা-ভিত্তি, পরিসংখ্যান, সেভ।
 */
private var failuresBC = 0
private fun checkBC(name: String, cond: Boolean) {
    println((if (cond) "PASS " else "FAIL ") + name)
    if (!cond) failuresBC++
}

private fun freshBC(): GameState {
    val s = GameState(); s.generate(); s.taka = 100000; s.wood = 10000
    return s
}
private fun freeBC(s: GameState) = s.tiles.flatMap { it.asList() }.filter {
    (it.type == TileType.GRASS || it.type == TileType.FERTILE) && !it.tree &&
        s.buildingAt(it.x, it.y) == null
}
private fun buildBC(s: GameState, type: BuildingType): Building {
    val spot = freeBC(s).first()
    val b = Building(type, spot.x, spot.y).apply { progress = 1f; seed = 7 }
    s.buildings.add(b)
    return b
}

fun livingNatureTests() {
    // ---------- B: দিনচক্র ----------
    val g = freshBC()
    val mosque = buildBC(g, BuildingType.MOSQUE)
    buildBC(g, BuildingType.TEASTALL); buildBC(g, BuildingType.MARKET)
    buildBC(g, BuildingType.SCHOOL); buildBC(g, BuildingType.CLINIC)
    val farmSpot = freeBC(g).first()
    Simulation.applyTool(g, Tool.FARM, farmSpot.x, farmSpot.y)
    Living.assignJobs(g)
    val adult = g.villagers.first { it.age in 24..40 }
    adult.job = "কৃষক"; adult.sickDays = 0
    g.weather.rainIntensity = 0f; g.weather.kind = WeatherKind.CLEAR
    g.dayFraction = 0.95f
    checkBC("routine: night sleep", Living.scheduleActivity(g, adult) == Activity.SLEEP)
    g.dayFraction = 0.38f // সকাল ৯টা
    checkBC("routine: morning work", Living.scheduleActivity(g, adult) == Activity.WORK)
    g.dayFraction = 0.53f // দুপুরের খাওয়া
    checkBC("routine: lunch eat", Living.scheduleActivity(g, adult) == Activity.EAT)
    val devout = g.villagers.first { it.id % 4 != 0 && it.age in 24..40 }
    devout.job = "কৃষক"; devout.sickDays = 0
    g.dayFraction = 0.22f // ফজর
    checkBC("routine: dawn prayer at mosque",
        Living.scheduleActivity(g, devout) == Activity.PRAY)
    g.dayFraction = 0.74f // বিকেলের আড্ডা/বাজার
    checkBC("routine: evening social/market",
        Living.scheduleActivity(g, adult) in listOf(Activity.SOCIAL, Activity.MARKET))
    // বৃষ্টিতে বাইরের কাজ থামে, ঝড়ে আশ্রয়
    g.dayFraction = 0.38f; g.weather.rainIntensity = 0.7f
    g.weather.kind = WeatherKind.RAIN
    checkBC("routine: heavy rain shelters farmer",
        Living.scheduleActivity(g, adult) == Activity.SHELTER)
    g.weather.kind = WeatherKind.STORM; g.weather.rainIntensity = 1f
    checkBC("routine: storm shelters everyone",
        Living.scheduleActivity(g, adult) == Activity.SHELTER)
    g.weather.rainIntensity = 0f; g.weather.kind = WeatherKind.CLEAR
    // শিশু স্কুলে, বয়স্ক বিশ্রামে, অসুস্থ চিকিৎসায়
    val child = g.villagers[2].apply { age = 10; job = "শিক্ষার্থী"; sickDays = 0 }
    g.dayFraction = 0.42f
    checkBC("routine: child at school", Living.scheduleActivity(g, child) == Activity.SCHOOL)
    val elder = g.villagers[0].apply { age = 72; job = "অবসর"; sickDays = 0 }
    g.dayFraction = 0.60f
    checkBC("routine: elder midday rest", Living.scheduleActivity(g, elder) == Activity.REST)
    adult.sickDays = 3; g.dayFraction = 0.42f
    checkBC("routine: sick goes to clinic",
        Living.scheduleActivity(g, adult) == Activity.CLINIC)
    adult.sickDays = 0
    // গন্তব্য: ঘুম ঘরের কাছে, কাজ জমির কাছে
    val sleepDest = Living.destinationFor(g, adult, Activity.SLEEP)
    val home = Living.homeOf(g, adult)
    checkBC("routine: sleep destination near home", sleepDest != null && home != null &&
        abs(sleepDest.first - home.first) <= 3 && abs(sleepDest.second - home.second) <= 3)
    val workDest = Living.destinationFor(g, adult, Activity.WORK)
    checkBC("routine: work destination walkable", workDest != null &&
        Simulation.walkable(g, workDest.first, workDest.second))

    // ---------- B: পেশা ----------
    val j = freshBC()
    listOf(BuildingType.MARKET, BuildingType.SCHOOL, BuildingType.MOSQUE,
        BuildingType.TEASTALL, BuildingType.BARN, BuildingType.WAREHOUSE,
        BuildingType.CLINIC).forEach { buildBC(j, it) }
    val shore = j.tiles.flatMap { it.asList() }.first { t ->
        (t.type == TileType.SAND || t.type == TileType.GRASS) && !t.tree &&
            j.buildingAt(t.x, t.y) == null &&
            listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1).any { (dx, dy) ->
                j.tile(t.x + dx, t.y + dy)?.type == TileType.WATER
            }
    }
    j.buildings.add(Building(BuildingType.GHAT, shore.x, shore.y).apply { progress = 1f })
    Living.assignJobs(j)
    val jobs = j.villagers.map { it.job }.toSet()
    checkBC("professions assigned from buildings",
        jobs.containsAll(listOf("দোকানদার", "শিক্ষক", "ইমাম", "মাঝি", "চিকিৎসক")) ||
            jobs.size >= 5)
    checkBC("profession wage season: fisherman monsoon > winter",
        Professions.seasonWageFactor("জেলে", 2) > Professions.seasonWageFactor("জেলে", 8))
    // আয় পরিবারের জমায়
    val savingsBefore = j.families.sumOf { it.savings }
    Living.dailyLife(j, Random(42))
    checkBC("daily wages go to family savings",
        j.families.sumOf { it.savings } > savingsBefore)
    checkBC("family happiness in range",
        j.families.all { it.happiness in 5..100 && it.savings >= 0 })

    // ---------- B: চাহিদা-সুখ ----------
    val n = freshBC()
    n.villagers[0].sickDays = 3
    Living.refreshNeeds(n)
    checkBC("needs: sick without clinic complains", n.complaint.contains("অসুস্থ"))
    val needs = Living.needs(n)
    checkBC("needs scores in range", listOf(needs.food, needs.water, needs.housing,
        needs.education, needs.health, needs.entertainment, needs.overall)
        .all { it in 0..100 })
    val happy = n.villagers[1].apply { mood = 95; sickDays = 0 }
    val sad = n.villagers[2].apply { mood = 15; sickDays = 0 }
    val sickV = n.villagers[3].apply { mood = 95; sickDays = 2 }
    checkBC("happiness speeds work, sickness slows",
        Living.speedFactor(happy) > Living.speedFactor(sad) &&
            Living.speedFactor(sickV) < Living.speedFactor(happy))

    // ---------- B: সম্পর্ক ----------
    val r = freshBC()
    val ra = r.villagers[0]; val rb = r.villagers[2]
    Living.adjustAffinity(r, ra.id, rb.id, 30)
    val rel1 = r.relationshipBetween(ra.id, rb.id)
    checkBC("relationship created + affinity up", rel1 != null && rel1.affinity >= 45)
    Living.adjustAffinity(r, ra.id, rb.id, -90)
    checkBC("tension becomes rival", rel1!!.kind == RelationKind.RIVAL)
    Living.adjustAffinity(r, ra.id, rb.id, 120)
    checkBC("reconcile back to friend + clamp",
        rel1.kind == RelationKind.FRIEND && rel1.affinity <= 100)

    // ---------- B: বিয়ে / জন্ম / বয়স / মৃত্যু ----------
    val m = freshBC()
    m.rice = 200
    repeat(3) { buildBC(m, BuildingType.HOUSE) }
    fun newcomer(name: String, age: Int): Villager {
        val v = Villager(32.5f, 24.5f, name, 120).apply {
            id = m.nextVillagerId++; this.age = age; prevX = x; prevY = y
        }
        val fam = Family(m.nextFamilyId++, "$name-এর পরিবার")
        fam.memberIds.add(v.id); v.familyId = fam.id
        m.families.add(fam); m.villagers.add(v); m.population = m.villagers.size
        return v
    }
    val groom = newcomer("পরীক্ষা-বর", 27)
    val bride = newcomer("পরীক্ষা-কনে", 25)
    val married = Living.marry(m, groom, bride)
    checkBC("marriage forms couple + new family", married &&
        Living.spouseOf(m, groom) == bride && groom.familyId == bride.familyId &&
        m.stats.marriages == 1)
    checkBC("already married cannot remarry", !Living.marry(m, groom, newcomer("অন্য", 26)))
    val popBeforeBirth = m.population
    val baby = Living.birthChild(m, bride, Random(7))
    checkBC("birth adds baby with parent links", baby != null && baby.age == 0 &&
        m.population == popBeforeBirth + 1 &&
        m.relationshipBetween(bride.id, baby.id)?.kind == RelationKind.PARENT &&
        m.stats.births == 1)
    // অপেক্ষার পর জন্ম (মাসিক)
    bride.expectingMonths = 1
    val popBeforeMonthly = m.population
    Living.monthlyLife(m, Random(11))
    checkBC("expecting countdown -> birth in monthly life",
        m.population >= popBeforeMonthly + 1)
    // বয়স বাড়ে
    val ageBefore = groom.age
    m.villagers.forEach { if (it.age > 60) it.age = 40 }
    Living.monthlyLife(m, Random(13))
    checkBC("two months do not age an adult a year", groom.age == ageBefore)
    repeat(10) { Living.monthlyLife(m,Random(30+it)) }
    checkBC("twelve monthly updates age an adult once",groom.age==ageBefore+1)
    // মৃত্যু সংবেদনশীল বার্তাসহ
    val old = m.villagers.first { it.age >= 30 }
    val popBeforeDeath = m.population
    val died = Living.handleDeath(m, old)
    checkBC("death handled gently with message", died &&
        m.population == popBeforeDeath - 1 &&
        (m.dialogue?.contains("শান্তিতে") == true || m.message.contains("শান্তিতে")) &&
        m.stats.deaths == 1)
    val tiny = freshBC()
    while (tiny.villagers.size > 4) tiny.villagers.removeAt(tiny.villagers.size - 1)
    checkBC("death never wipes last villagers",
        !Living.handleDeath(tiny, tiny.villagers[0]) && tiny.villagers.size == 4)

    // ---------- B: অতিথি ----------
    val gu = freshBC()
    val gShore = gu.tiles.flatMap { it.asList() }.first { t ->
        (t.type == TileType.SAND || t.type == TileType.GRASS) && !t.tree &&
            gu.buildingAt(t.x, t.y) == null &&
            listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1).any { (dx, dy) ->
                gu.tile(t.x + dx, t.y + dy)?.type == TileType.WATER
            }
    }
    gu.buildings.add(Building(BuildingType.GHAT, gShore.x, gShore.y).apply { progress = 1f })
    buildBC(gu, BuildingType.MARKET)
    val guest = Living.spawnGuest(gu, GuestKind.RELATIVE, Random(5))
    checkBC("guest arrives by boat with host", guest != null && gu.guests.size == 1 &&
        gu.families.any { it.id == guest.hostFamilyId } && gu.stats.guestsHosted == 1)
    val daysBefore = guest!!.daysLeft
    Living.dailyLife(gu, Random(6))
    checkBC("guest stays and days count down",
        gu.guests.isEmpty() || gu.guests[0].daysLeft < daysBefore || gu.guests[0].leaving)
    val hostSavings = gu.families.firstOrNull { it.id == guest.hostFamilyId }?.savings ?: 0
    if (guest in gu.guests) Living.guestDepart(gu, guest, Random(7))
    checkBC("guest departs leaving gift", gu.guests.none { it === guest } &&
        (gu.families.firstOrNull { it.id == guest.hostFamilyId }?.savings ?: 0) >= hostSavings)
    val trader = Living.spawnGuest(gu, GuestKind.TRADER, Random(8))
    checkBC("trader guest spawns", trader != null && trader.kind == GuestKind.TRADER)

    // মানুষে ট্যাপ = পরিচিতি সংলাপ
    val info = Living.personInfo(gu, gu.villagers[0])
    checkBC("person info has family/job/need",
        info.contains("পরিবার") && info.contains("চাহিদা") && info.contains(gu.villagers[0].name))
    val tapV = gu.villagers[0]
    Simulation.applyTool(gu, Tool.SELECT, tapV.x.toInt(), tapV.y.toInt())
    checkBC("tap villager opens info dialogue",
        gu.dialogue != null && gu.dialogueWho == tapV.name)

    // ---------- ভাষা-ভিত্তি + পরিসংখ্যান ----------
    val lg = freshBC()
    checkBC("l10n default Bengali", L10n.tr(lg, "complaint_market").contains("বাজার") &&
        L10n.num(lg, 12) == "১২")
    lg.settings.language = Lang.EN
    checkBC("l10n English table", L10n.tr(lg, "complaint_market").contains("market") &&
        L10n.num(lg, 12) == "12" &&
        L10n.activityLabel(lg, Activity.SLEEP) == "sleeping" &&
        L10n.professionLabel(lg, "কৃষক") == "Farmer" &&
        L10n.buildingLabel(lg, BuildingType.CLINIC) == "Clinic" &&
        L10n.toolLabel(lg, Tool.PLANT_TREE) == "🌳 Sapling" &&
        L10n.tr(lg, "marriage", "A", "B").contains("wedding"))
    checkBC("l10n every key has both languages",
        L10n.keys().all { L10n.hasKey(it) } && L10n.keys().size >= 40)
    lg.settings.language = Lang.BN
    lg.taka += 500
    val earnedBefore = lg.stats.totalEarned
    Simulation.tick(lg, 0.5f)
    checkBC("stats track earnings + peak population",
        lg.stats.totalEarned >= earnedBefore + 500 &&
            lg.stats.peakPopulation >= lg.population)

    // ---------- C: স্রোত ও নৌকা ----------
    val c = freshBC()
    c.month = 8; c.waterLevel = 0.1f
    val winterCurrent = Nature.currentSpeed(c, 32f, 4f)
    c.month = 2; c.waterLevel = 0.8f
    val monsoonCurrent = Nature.currentSpeed(c, 32f, 4f)
    checkBC("current stronger in monsoon", monsoonCurrent > winterCurrent * 1.5f)
    val (cvx, cvy) = Nature.currentAt(c, 32f, 4f)
    checkBC("current direction finite downstream", cvx.isFinite() && cvy.isFinite() &&
        abs(cvx) + abs(cvy) > 0.05f)
    c.boatAngle = 0.6f
    val boatMonsoon = Nature.boatAngularSpeed(c)
    c.month = 8; c.waterLevel = 0.1f
    val boatWinter = Nature.boatAngularSpeed(c)
    checkBC("boat speed follows current", boatMonsoon != boatWinter &&
        boatMonsoon.isFinite() && boatWinter.isFinite())
    // ভাসা বস্তু স্রোতে ভাসে, কিনারায় আটকায়, তোলা যায়
    c.month = 2; c.waterLevel = 0.8f
    val waterTile = c.tiles.flatMap { it.asList() }.first { it.type == TileType.WATER }
    val floater = Floater(FloaterKind.LOG, waterTile.x + 0.5f, waterTile.y + 0.5f, 3)
    c.floaters.add(floater)
    val fx0 = floater.x; val fy0 = floater.y
    repeat(20) { Nature.updateFloaters(c, 0.5f, Random(1)) }
    checkBC("floater drifts with current",
        abs(floater.x - fx0) + abs(floater.y - fy0) > 0.05f || floater.beached)
    val woodBefore = c.wood
    val collectMsg = Nature.collectFloater(c, floater.x.toInt(), floater.y.toInt())
    checkBC("collect floater log gives wood",
        collectMsg != null && c.wood == woodBefore + 6 && floater !in c.floaters)

    // ---------- C: বন্যা বিস্তার ক্রম ----------
    val f = freshBC()
    f.terrainDirty = true
    Nature.computeSpillHeights(f)
    var prevFlooded = -1; var monotonic = true
    for (level in listOf(0.05f, 0.3f, 0.55f, 0.8f, 1.05f, 1.3f)) {
        f.waterLevel = level
        Nature.updateFlood(f)
        val count = Nature.floodedCount(f)
        if (count < prevFlooded) monotonic = false
        prevFlooded = count
    }
    checkBC("flood spreads stepwise with water level", monotonic && prevFlooded > 0)
    // নিচু আগে, উঁচু পরে
    val land = f.tiles.flatMap { it.asList() }.filter {
        it.type == TileType.GRASS || it.type == TileType.SAND
    }.sortedBy { maxOf(it.height, it.spillHeight) }
    val lowTile = land.first { maxOf(it.height, it.spillHeight) in 0.05f..0.55f }
    val highTile = land.last()
    f.waterLevel = (maxOf(lowTile.height, lowTile.spillHeight) + 0.15f) / 0.9f
    Nature.updateFlood(f)
    checkBC("low land floods before high land",
        lowTile.flooded && !highTile.flooded)
    // পানি নামলে কাদা + উর্বরতা
    val fertBefore = lowTile.fertility
    f.waterLevel = 0f
    Nature.updateFlood(f)
    checkBC("receding flood leaves mud + fertility",
        !lowTile.flooded && lowTile.mud >= 0.99f && lowTile.fertility > fertBefore)

    // ---------- C: ভাঙন সীমা ----------
    val e = freshBC()
    e.month = 2; e.waterLevel = 0.9f
    val shoreSand = e.tiles.flatMap { it.asList() }.firstOrNull { t ->
        t.type == TileType.SAND && e.buildingAt(t.x, t.y) == null &&
            listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1).any { (dx, dy) ->
                e.tile(t.x + dx, t.y + dy)?.type == TileType.WATER
            }
    }
    checkBC("erosion test shore exists", shoreSand != null)
    if (shoreSand != null) {
        shoreSand.erosion = 1.05f
        val changed = Nature.erosionDaily(e, Random(3))
        checkBC("erosion converts stepwise, bounded per day",
            changed in 1..2 && shoreSand.type == TileType.WATER)
    }
    val e2 = freshBC()
    e2.month = 2; e2.waterLevel = 0.9f
    val shoreBuild = e2.tiles.flatMap { it.asList() }.first { t ->
        (t.type == TileType.SAND || t.type == TileType.GRASS) && !t.tree &&
            e2.buildingAt(t.x, t.y) == null &&
            listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1).any { (dx, dy) ->
                e2.tile(t.x + dx, t.y + dy)?.type == TileType.WATER
            }
    }
    val house = Building(BuildingType.HOUSE, shoreBuild.x, shoreBuild.y)
        .apply { progress = 1f }
    e2.buildings.add(house)
    shoreBuild.erosion = 0.9f
    repeat(10) { Nature.erosionDaily(e2, Random(it.toLong())) }
    checkBC("building tile never erodes away (warning instead)",
        shoreBuild.type != TileType.WATER && house in e2.buildings &&
            shoreBuild.erosion <= 0.85f)
    // শুকনো মৌসুমে পলি/গড়ন বা ভাঙন কমা
    var accreted = false
    for (seed in 0 until 60) {
        val a = freshBC(); a.month = 8; a.waterLevel = 0.05f
        val waterBefore = a.tiles.sumOf { row -> row.count { it.type == TileType.WATER } }
        Nature.erosionDaily(a, Random(seed.toLong()))
        val waterAfter = a.tiles.sumOf { row -> row.count { it.type == TileType.WATER } }
        if (waterAfter < waterBefore) { accreted = true; break }
    }
    checkBC("dry season accretion raises new sandbar", accreted)

    // ---------- C: কাদায় গতি ----------
    val mudTile = Tile(TileType.ROAD, 0, 0).apply { mud = 0f }
    val drySpeed = Nature.walkSpeedFactor(mudTile)
    mudTile.mud = 1f
    val mudSpeed = Nature.walkSpeedFactor(mudTile)
    mudTile.flooded = true; mudTile.floodDepth = 0.5f
    val floodSpeed = Nature.walkSpeedFactor(mudTile)
    checkBC("mud and flood slow walking",
        drySpeed > mudSpeed && mudSpeed > floodSpeed && floodSpeed >= 0.25f)
    checkBC("path cost avoids mud/flood",
        Nature.pathCost(Tile(TileType.ROAD, 0, 0)) <
            Nature.pathCost(Tile(TileType.ROAD, 0, 0).apply { mud = 0.9f }) &&
            Nature.pathCost(Tile(TileType.ROAD, 0, 0).apply { mud = 0.9f }) <
            Nature.pathCost(Tile(TileType.ROAD, 0, 0).apply {
                mud = 0.9f; flooded = true; floodDepth = 0.4f
            }))
    val md = freshBC()
    val road = md.tiles.flatMap { it.asList() }.first { it.type == TileType.ROAD }
    road.mud = 0f; md.weather.rainIntensity = 1f
    repeat(30) { Nature.updateMud(md, 0.5f) }
    val mudAfterRain = road.mud
    md.weather.rainIntensity = 0f; md.weather.humidity = 0.2f
    md.weather.temperatureC = 34f; md.month = 0
    repeat(60) { Nature.updateMud(md, 0.5f) }
    checkBC("rain makes mud, sun dries it", mudAfterRain > 0.3f && road.mud < mudAfterRain)

    // ---------- C: গাছ বৃদ্ধি ----------
    val t = freshBC()
    val plantSpot = freeBC(t).first()
    val takaBeforePlant = t.taka
    val plantMsg = Simulation.applyTool(t, Tool.PLANT_TREE, plantSpot.x, plantSpot.y)
    val sapling = t.tile(plantSpot.x, plantSpot.y)!!
    checkBC("plant sapling tool", plantMsg != null && sapling.tree &&
        sapling.treeGrowth < 0.2f && t.taka == takaBeforePlant - 15 &&
        t.stats.treesPlanted == 1)
    t.month = 2
    val growthBefore = sapling.treeGrowth
    repeat(10) { Nature.treesDaily(t) }
    checkBC("sapling grows in monsoon", sapling.treeGrowth > growthBefore)
    checkBC("wood by tree size", Nature.woodFromTree(sapling) < 25 &&
        Nature.woodFromTree(Tile(TileType.GRASS, 0, 0).apply {
            tree = true; treeGrowth = 1f
        }) == 25)
    sapling.treeGrowth = 0.9f; t.month = 2
    repeat(20) { Nature.treesDaily(t) }
    checkBC("mature tree bears fruit in season", sapling.fruit >= 0.55f)
    val fruitBefore = t.fruit
    Simulation.applyTool(t, Tool.SELECT, plantSpot.x, plantSpot.y)
    checkBC("select ripe tree harvests fruit", t.fruit > fruitBefore)

    // ---------- C: পুকুর/ফসল/পশু ঋতু ----------
    val pf = freshBC()
    pf.month = 2; pf.pondLevel = 0.8f
    val fishMonsoon = Nature.fishGrowthFactor(pf)
    pf.month = 8
    val fishWinter = Nature.fishGrowthFactor(pf)
    pf.pondLevel = 0.15f; pf.month = 2
    val fishLow = Nature.fishGrowthFactor(pf)
    checkBC("fish growth by season + pond level",
        fishMonsoon > fishWinter && fishLow < fishMonsoon)
    val pondTile = pf.tiles.flatMap { it.asList() }.first { it.type == TileType.POND }
    pondTile.fish = 0.9f; pf.pondLevel = 1.25f
    var escapedSeen = false
    for (seed in 0 until 30) {
        pondTile.fish = 0.9f
        Nature.pondDaily(pf, Random(seed.toLong()))
        if (pondTile.fish < 0.9f) { escapedSeen = true; break }
    }
    checkBC("overflowing pond loses fish", escapedSeen)
    val cropTile = Tile(TileType.FARM, 30, 24).apply {
        crop = 0.5f; cropKind = CropKind.RICE; fertility = 0.8f
    }
    pf.month = 2; pf.pondLevel = 0.8f
    cropTile.flooded = true; cropTile.floodDepth = 0.15f
    val shallowRice = Nature.cropGrowthFactor(pf, cropTile)
    cropTile.floodDepth = 0.9f
    val deepRice = Nature.cropGrowthFactor(pf, cropTile)
    checkBC("shallow flood ok for rice, deep flood hurts", shallowRice > deepRice * 3)
    pf.month = 10; val springIncome = Nature.animalIncomeFactor(pf)
    pf.month = 2; val monsoonIncome = Nature.animalIncomeFactor(pf)
    checkBC("animal income by season", springIncome > monsoonIncome)

    // ---------- সেভ: B/C ক্ষেত্র + পুরনো সেভ ডিফল্ট ----------
    val dir = File(System.getProperty("sonargram.test.filesDir", "/tmp/sonargram-test-files"))
    dir.mkdirs()
    val ctx = Context()
    val sv = freshBC()
    sv.fruit = 17; sv.pondLevel = 0.42f
    sv.settings.language = Lang.EN; sv.settings.avatarId = 3
    sv.stats.births = 2; sv.stats.totalEarned = 9999; sv.stats.playSeconds = 3600
    sv.villagers[0].health = 55; sv.villagers[0].sickDays = 2
    sv.villagers[1].expectingMonths = 2
    val anyTile = sv.tiles[24][32]
    anyTile.mud = 0.7f; anyTile.fertility = 0.91f; anyTile.erosion = 0.44f
    anyTile.tree = true; anyTile.treeGrowth = 0.36f; anyTile.fruit = 0.8f
    val cashBeforeTrader = sv.taka
    Living.spawnGuest(sv, GuestKind.TRADER, Random(21))
    val earnedAtSave = 9999L + (sv.taka - cashBeforeTrader)
    sv.floaters.add(Floater(FloaterKind.KACHURIPANA, 5.5f, 6.5f, 99))
    SaveManager.save(ctx, sv)
    val back = SaveManager.load(ctx)
    checkBC("save roundtrip B/C fields", back != null && back.fruit == 17 &&
        abs(back.pondLevel - 0.42f) < 0.01f &&
        back.settings.language == Lang.EN && back.settings.avatarId == 3 &&
        back.stats.births == 2 && back.stats.totalEarned == earnedAtSave &&
        back.villagers[0].health == 55 && back.villagers[0].sickDays == 2 &&
        back.villagers[1].expectingMonths == 2 &&
        abs(back.tiles[24][32].mud - 0.7f) < 0.01f &&
        abs(back.tiles[24][32].fertility - 0.91f) < 0.01f &&
        abs(back.tiles[24][32].erosion - 0.44f) < 0.01f &&
        abs(back.tiles[24][32].treeGrowth - 0.36f) < 0.01f &&
        back.guests.size == sv.guests.size && back.floaters.isNotEmpty())
    // পুরনো সেভ: নতুন ক্ষেত্র মুছে দিলে ডিফল্টে লোড
    val oldJson = JSONObject(SaveManager.serialize(sv))
    for (k in listOf("fruit", "pondLevel", "guests", "floaters", "stats")) oldJson.remove(k)
    val tilesArr = oldJson.getJSONArray("tiles")
    for (i in 0 until tilesArr.length()) {
        val o = tilesArr.getJSONObject(i)
        for (k in listOf("mud", "fert", "ero", "tg", "tfruit")) o.remove(k)
    }
    val vsArr = oldJson.getJSONArray("villagers")
    for (i in 0 until vsArr.length()) {
        val o = vsArr.getJSONObject(i)
        for (k in listOf("health", "sickDays", "expecting")) o.remove(k)
    }
    File(dir, "sonargram-save.json").writeText(oldJson.toString())
    val oldBack = SaveManager.load(ctx)
    checkBC("old save without B/C fields loads with defaults",
        oldBack != null && oldBack.villagers.size == sv.villagers.size &&
            oldBack.villagers.all { it.health in 0..100 } &&
            oldBack.tiles[24][32].treeGrowth == 1f && oldBack.guests.isEmpty())
    if (oldBack != null) repeat(240) { Simulation.tick(oldBack, 0.25f) }
    checkBC("migrated old village ticks", oldBack != null)

    // ---------- দীর্ঘ চলা: ক্র্যাশ নয়, সীমা ঠিক ----------
    val long = freshBC()
    listOf(BuildingType.MARKET, BuildingType.SCHOOL, BuildingType.MOSQUE,
        BuildingType.TEASTALL, BuildingType.CLINIC, BuildingType.HOUSE,
        BuildingType.HOUSE, BuildingType.HOUSE).forEach { buildBC(long, it) }
    long.rice = 400
    repeat(3000) { Simulation.tick(long, 0.5f) }
    val inWater = long.villagers.count {
        long.tile(it.x.toInt(), it.y.toInt())?.type == TileType.WATER
    }
    checkBC("long run stable (3000 ticks)", long.population in 4..64 &&
        inWater == 0 && long.guests.size <= 3 && long.floaters.size <= 22 &&
        long.villagers.all { it.x.isFinite() && it.y.isFinite() && it.mood in 0..100 })
    println("long run: pop=${long.population} month=${long.month} day=${long.day} " +
        "guests=${long.guests.size} floaters=${long.floaters.size} " +
        "births=${long.stats.births} marriages=${long.stats.marriages}")

    if (failuresBC > 0) {
        println("LIVING/NATURE FAILURES: $failuresBC")
        kotlin.system.exitProcess(1)
    }
    println("ALL LIVING/NATURE TESTS PASSED")
}
