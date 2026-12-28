package com.sabbir.sonargram

import android.content.Context
import org.json.JSONObject
import java.io.File
import kotlin.math.abs
import kotlin.random.Random

/**
 * v1.0-dev part 1 tests: save v4 roundtrip + v3->v4 migration, entity /
 * animation / particle / weather logic, synth buffers, loan/choice/
 * achievement APIs, pre-restore pruning.
 */
private var failures4 = 0
private fun check4(name: String, cond: Boolean) {
    println((if (cond) "PASS " else "FAIL ") + name)
    if (!cond) failures4++
}

fun v4EngineTests() {
    val dir = File(System.getProperty("sonargram.test.filesDir", "/tmp/sonargram-test-files"))
    dir.deleteRecursively(); dir.mkdirs()
    val ctx = Context()
    val saveFile = File(dir, "sonargram-save.json")

    // ---------- save v4 roundtrip with every new system populated ----------
    val g = GameState(); g.generate()
    g.charName = "সোনার চর"; g.playerName = "সাব্বির"; g.year = 2
    g.settings.soundOn = false; g.settings.particleQuality = 2
    g.settings.sfxVolume = 0.35f
    g.weather.kind = WeatherKind.STORM; g.weather.cloudCover = 0.95f
    g.weather.rainIntensity = 0.8f; g.weather.windSpeed = 9.5f
    g.weather.windDirRad = 1.2f; g.weather.temperatureC = 26.5f
    g.weather.humidity = 0.9f
    val loan = Simulation.takeLoan(g, "মহাজন", 1000, months = 4, interestPctPerMonth = 8)
    check4("loan taken: cash + balance", loan != null && g.taka == 2500 && g.totalDebt() == 1000)
    g.recordChoice("ch1_landing", 1, "share_water")
    check4("story choice recorded once", g.hasChoice("ch1_landing") &&
        g.choiceOf("ch1_landing") == "share_water" &&
        !g.recordChoice("ch1_landing", 1, "other"))
    check4("achievement unlock once", g.unlockAchievement("first_house") &&
        !g.unlockAchievement("first_house"))
    val famCount = g.families.size
    check4("founders grouped into families", famCount == 4 &&
        g.villagers.all { it.familyId > 0 && it.id > 0 } &&
        g.relationships.any { it.kind == RelationKind.SPOUSE })
    SaveManager.save(ctx, g)
    val text4 = saveFile.readText()
    check4("v4 save version + enum names", text4.contains("\"version\":4") &&
        text4.contains("\"kind\":\"STORM\"") && !Regex("\"t\":\\d").containsMatchIn(text4))
    val back = SaveManager.load(ctx)
    check4("v4 roundtrip systems", back != null && back.year == 2 &&
        back.families.size == famCount && back.loans.size == 1 &&
        back.totalDebt() == 1000 && back.hasChoice("ch1_landing") &&
        back.achievement("first_house")?.unlocked == true &&
        back.achievements.size >= Achievements.CATALOG.size)
    check4("v4 roundtrip settings+weather", back != null &&
        !back.settings.soundOn && back.settings.particleQuality == 2 &&
        abs(back.settings.sfxVolume - 0.35f) < 0.01f &&
        back.weather.kind == WeatherKind.STORM &&
        abs(back.weather.windSpeed - 9.5f) < 0.01f &&
        abs(back.rain - 0.8f) < 0.01f)
    check4("v4 roundtrip villager identity", back != null &&
        back.villagers.map { it.id }.toSet().size == back.villagers.size &&
        back.villagers.all { v -> back.familyOf(v) != null })
    if (back != null) repeat(300) { Simulation.tick(back, 0.016f) }
    check4("v4 roundtrip ticks", back != null && back.weather.temperatureC in 0f..45f)

    // repay logic
    if (back != null) {
        val paid = Simulation.repayLoan(back, back.loans[0].id, 400)
        check4("loan partial repay", paid == 400 && back.totalDebt() == 600)
        val paid2 = Simulation.repayLoan(back, back.loans[0].id, 99999)
        check4("loan full repay closes", paid2 == 600 && back.totalDebt() == 0 &&
            !back.loans[0].active)
    }

    // ---------- v3 -> v4 migration: strip every v4 field ----------
    val v3 = JSONObject(SaveManager.serialize(g))
    v3.put("version", 3)
    for (k in listOf("year", "nextVillagerId", "nextFamilyId", "nextLoanId",
        "families", "relationships", "loans", "storyChoices",
        "achievements", "settings", "weather")) v3.remove(k)
    val vs = v3.getJSONArray("villagers")
    for (i in 0 until vs.length()) {
        val o = vs.getJSONObject(i)
        for (k in listOf("id", "familyId", "age", "mood", "job")) o.remove(k)
    }
    saveFile.writeText(v3.toString())
    val mig = SaveManager.load(ctx)
    check4("v3 save loads into v4 defaults", mig != null && mig.villagers.size == 8 &&
        mig.families.isNotEmpty() && mig.achievements.size == Achievements.CATALOG.size &&
        mig.settings.soundOn && mig.settings.particleQuality == 1 &&
        mig.loans.isEmpty() && mig.storyChoices.isEmpty() && mig.year == 1)
    check4("v3 migration keeps village", mig != null && mig.charName == "সোনার চর" &&
        mig.buildings.size == g.buildings.size)
    if (mig != null) {
        repeat(300) { Simulation.tick(mig, 0.016f) }
        // and re-saves as v4
        SaveManager.save(ctx, mig)
        check4("migrated village re-saves as v4",
            saveFile.readText().contains("\"version\":4"))
    }

    // hostile v4 block degrades to defaults, never crashes
    val hostile = JSONObject(SaveManager.serialize(g))
    hostile.put("families", org.json.JSONArray().put(
        JSONObject().put("id", -5).put("name", "x".repeat(200))))
    hostile.put("loans", org.json.JSONArray().put(
        JSONObject().put("id", 1).put("principal", -999).put("balance", 999999999)))
    hostile.put("settings", JSONObject().put("sfxVolume", 99.0).put("particleQuality", 77))
    hostile.put("weather", JSONObject().put("kind", "HURRICANE_X")
        .put("windSpeed", 9999.0).put("temperatureC", -50.0))
    saveFile.writeText(hostile.toString())
    val hg = SaveManager.load(ctx)
    check4("hostile v4 sanitised", hg != null && hg.settings.particleQuality in 0..2 &&
        hg.settings.sfxVolume in 0f..1f && hg.weather.windSpeed <= 15f &&
        hg.weather.temperatureC >= 0f && hg.loans.all { it.balance <= 20_000_000 })
    if (hg != null) repeat(120) { Simulation.tick(hg, 0.016f) }
    check4("hostile v4 ticks", hg != null)

    // ---------- pre-restore pruning ----------
    dir.listFiles()?.forEach { it.delete() }
    val village = GameState(); village.generate()
    val good = SaveManager.serialize(village)
    saveFile.writeText("নষ্ট {{{")
    File(dir, "sonargram-save.json.bak").apply { writeText(good); setLastModified(1_000_000L) }
    for (i in 0 until 5) {
        File(dir, "sonargram-save.bak-${2000 + i}-pre-restore.json").apply {
            writeText(good); setLastModified(2_000_000L + i * 1000L)
        }
    }
    val restored = SaveManager.restoreLatestBackup(ctx)
    val preLeft = SaveManager.previews(ctx).count { it.valid && it.file.name.contains("-pre-restore") }
    check4("restore works + pre-restore copies pruned to 2",
        restored != null && preLeft == 2 && SaveManager.previews(ctx).any { !it.valid && it.file.readText()=="নষ্ট {{{" } &&
            File(dir, "sonargram-save.json.bak").exists())

    // ---------- entity system ----------
    val e = GameState(); e.generate()
    repeat(120) { Simulation.tick(e, 0.05f) }
    val entities = EntitySystem.collect(e)
    check4("entities cover villagers+boat, depth sorted",
        entities.count { it.kind == EntityKind.VILLAGER } == e.villagers.size &&
            entities.count { it.kind == EntityKind.BOAT } == 1 &&
            entities.zipWithNext().all { (a, b) -> a.depth <= b.depth })
    check4("kinematics finite", e.villagers.all {
        it.vx.isFinite() && it.vy.isFinite() && it.facing == 1f || it.facing == -1f })

    // animation poses: walk swings, sleep closes eyes, work leans
    val walkA = Animation.pose(AnimState.WALK, 0f, 0f)
    val walkB = Animation.pose(AnimState.WALK, 1.57f, 0f)
    check4("walk pose swings + bobs", walkA.swing != walkB.swing && walkB.bob > walkA.bob)
    check4("sleep pose eyes closed + breathes",
        Animation.pose(AnimState.SLEEP, 0f, 0f).eyesClosed &&
            Animation.pose(AnimState.SLEEP, 0f, 0f).breath !=
            Animation.pose(AnimState.SLEEP, 0f, 1.4f).breath)
    check4("work pose leans + arm chops",
        Animation.pose(AnimState.WORK, 0f, 0.4f).lean > 0.05f &&
            Animation.pose(AnimState.WORK, 0f, 0f).armSwing !=
            Animation.pose(AnimState.WORK, 0f, 0.8f).armSwing)
    check4("graze head dips", Animation.pose(AnimState.GRAZE, 0f, 0.9f).headTilt > 0.3f)

    // ---------- particles ----------
    val ps = ParticleSystem(capacity = 120)
    ps.burst(ParticleKind.SPARK, 32f, 24f, 80, Random(5))
    check4("burst spawns within cap", ps.aliveCount in 1..120 &&
        ps.countOf(ParticleKind.SPARK) == ps.aliveCount)
    repeat(200) { ps.update(0.05f, 1f, 0f) }
    check4("particles die out", ps.aliveCount == 0)
    // rain falls, smoke rises, leaf flutters sideways with wind
    val ps2 = ParticleSystem()
    ps2.spawn(ParticleKind.RAIN, 32f, 10f, 0f, 8f, 2f, 0.05f)
    ps2.spawn(ParticleKind.SMOKE, 32f, 20f, 0f, -0.5f, 4f, 0.16f)
    val rainY0 = 10f; var rainY = rainY0; var smokeY = 20f
    repeat(20) {
        ps2.update(0.05f, 0.5f, 0f)
        ps2.forEachAlive { if (it.kind == ParticleKind.RAIN) rainY = it.y
                          if (it.kind == ParticleKind.SMOKE) smokeY = it.y }
    }
    check4("rain falls, smoke rises", rainY > rainY0 + 2f && smokeY < 20f)
    // pool never exceeds capacity under spam
    val ps3 = ParticleSystem(capacity = 64)
    repeat(500) { ps3.spawn(ParticleKind.DUST, 32f, 24f, 0f, 0f, 5f, 0.1f) }
    check4("particle pool hard cap", ps3.aliveCount <= 64)

    // engine emission: monsoon rain particles appear near the view
    val wet = GameState(); wet.generate(); wet.month = 2
    wet.weather.kind = WeatherKind.RAIN; wet.weather.rainIntensity = 0.9f
    wet.weather.cloudCover = 0.95f
    repeat(60) { Simulation.tick(wet, 0.05f) }
    check4("engine emits rain particles in monsoon",
        wet.particles.countOf(ParticleKind.RAIN) > 0 &&
            wet.particles.aliveCount <= 450)
    Engine.festivalBurst(wet, 32f, 24f, 50)
    check4("festival burst sparks", wet.particles.countOf(ParticleKind.SPARK) > 0)

    // ---------- weather deep ----------
    check4("monsoon rain probability high, winter fog",
        WeatherSystem.probability(2, WeatherKind.RAIN) > 0.35f &&
            WeatherSystem.probability(8, WeatherKind.FOG) >
            WeatherSystem.probability(2, WeatherKind.FOG) &&
            WeatherSystem.probability(0, WeatherKind.HEAT) > 0.1f)
    val rnd = Random(11)
    val kinds = (0 until 400).map { WeatherSystem.pickKind(2, rnd) }
    check4("monsoon picks mostly wet kinds",
        kinds.count { it == WeatherKind.RAIN || it == WeatherKind.STORM ||
            it == WeatherKind.CLOUDY } > 300)
    val w = GameState(); w.generate(); w.month = 8; w.dayFraction = 0.5f
    w.weather.temperatureC = 20f
    repeat(600) { WeatherSystem.update(w, 0.5f, Random(3)) }
    check4("winter noon temperature sane", w.weather.temperatureC in 12f..32f &&
        w.weather.windSpeed in 0f..15f && w.weather.cloudCover in 0f..1f &&
        w.rain == w.weather.rainIntensity)
    val hot = GameState(); hot.generate(); hot.month = 1; hot.dayFraction = 0.62f
    hot.weather.kind = WeatherKind.HEAT; hot.weather.changeTimer = 9999f
    repeat(600) { WeatherSystem.update(hot, 0.5f, Random(3)) }
    check4("summer heat hotter than winter", hot.weather.temperatureC > w.weather.temperatureC + 5f)
    check4("weather describe Bengali", WeatherSystem.describeBn(w).contains("°"))
    check4("day/night helpers", DayNight.daylight(0.5f) > 0.9f &&
        DayNight.daylight(0f) in 0.35f..0.45f && DayNight.isNight(0.95f) &&
        !DayNight.isNight(0.5f) && DayNight.twilight(0.76f) > 0.8f &&
        DayNight.moonPhase(15, 0) in 0.4f..0.6f)

    // ---------- synth ----------
    val click = Synth.effect(SoundKind.CLICK)
    val harvest = Synth.effect(SoundKind.HARVEST)
    check4("synth effects non-silent + sized", click.isNotEmpty() &&
        harvest.size > click.size && click.any { it != 0.toShort() } &&
        harvest.all { it in -32767..32767 })
    val rainBed = Synth.noise(1f, 0.8f, seed = 1L)
    check4("rain noise loop edges fade", rainBed.size == Synth.SAMPLE_RATE &&
        abs(rainBed.first().toInt()) < 4000 && rainBed.any { abs(it.toInt()) > 1000 })
    val birds = Synth.birds(4f)
    check4("bird chirps sparse", birds.any { it != 0.toShort() } &&
        birds.count { it == 0.toShort() } > birds.size / 3)

    // ---------- promo codes ----------
    val pg = GameState(); pg.generate(); val taka0 = pg.taka
    val okPromo = Simulation.redeemPromo(pg, " sonar-500 ")
    check4("promo success case/space-insensitive", okPromo.success &&
        pg.taka == taka0 + 500 && okPromo.message.contains("সফল"))
    val again = Simulation.redeemPromo(pg, "SONAR500")
    check4("promo second use refused", !again.success && pg.taka == taka0 + 500 &&
        again.message.contains("আগেই"))
    val wrong = Simulation.redeemPromo(pg, "NOPE123")
    check4("promo wrong code refused", !wrong.success && pg.taka == taka0 + 500)
    check4("promo empty refused", !Simulation.redeemPromo(pg, "  ").success)
    // used codes survive save/load and map switch
    SaveManager.save(ctx, pg)
    val pgBack = SaveManager.load(ctx)
    check4("promo used survives save", pgBack != null &&
        !Simulation.redeemPromo(pgBack, "sonar500").success &&
        Simulation.redeemPromo(pgBack, "utsab750").success)
    // v1.0.1: v0.2.5-এর কোডগুলোও চলবে — দুই সেট মিলিয়ে মোট ৮টি
    check4("promo catalog has 8 unique codes", PromoCodes.CATALOG.size == 8 &&
        PromoCodes.CATALOG.map { PromoCodes.normalise(it.code) }.toSet().size == 8)
    val lg = GameState(); lg.generate(); val lt0 = lg.taka
    val legacyOk = listOf("SONARCHOR" to 500, "notun gram" to 1000,
        "HAAT-BAZAR" to 1500, "borshabondhu" to 2000).all { (code, amount) ->
        val before = lg.taka
        val r = Simulation.redeemPromo(lg, code)
        r.success && lg.taka == before + amount
    }
    check4("legacy v0.2.5 promo codes redeem with right amounts",
        legacyOk && lg.taka == lt0 + 5000)
    check4("legacy promo second use refused",
        !Simulation.redeemPromo(lg, "SONARCHOR").success && lg.taka == lt0 + 5000)
    // v0.2.5 সেভের "promo" তালিকা আপগ্রেডে অক্ষত থাকবে
    val legacyJson = JSONObject(SaveManager.serialize(lg))
    legacyJson.remove("usedPromoCodes")
    legacyJson.put("promo", org.json.JSONArray(listOf("SONARCHOR", "HAATBAZAR")))
    saveFile.writeText(legacyJson.toString())
    val lgBack = SaveManager.load(ctx)
    check4("legacy promo used-list migrates from old save field", lgBack != null &&
        !Simulation.redeemPromo(lgBack, "sonarchor").success &&
        !Simulation.redeemPromo(lgBack, "haatbazar").success &&
        Simulation.redeemPromo(lgBack, "notungram").success)

    // ---------- level + maps ----------
    check4("level thresholds", Levels.levelFor(0) == 1 && Levels.levelFor(250) == 2 &&
        Levels.levelFor(700) == 3 && Levels.levelFor(99999) == Levels.THRESHOLDS.size)
    val mg = GameState(); mg.generate(); mg.taka = 100000
    val tooLow = Simulation.buyMap(mg, "nodi_par")
    check4("map buy blocked by level with reason", !tooLow.success &&
        tooLow.message.contains("লেভেল") && mg.taka == 100000)
    mg.gainXp(300)
    check4("xp raises level", mg.level == 2)
    val poor = GameState(); poor.generate(); poor.gainXp(300); poor.taka = 100
    val tooPoor = Simulation.buyMap(poor, "nodi_par")
    check4("map buy blocked by taka with reason", !tooPoor.success &&
        tooPoor.message.contains("টাকা কম") && poor.taka == 100)
    val bought = Simulation.buyMap(mg, "nodi_par")
    check4("map bought, taka deducted, village parked", bought.success &&
        mg.taka == 97000 && "nodi_par" in mg.ownedMaps &&
        mg.otherVillages["nodi_par"] != null && mg.mapId == "sonar_char")
    check4("map re-buy refused", !Simulation.buyMap(mg, "nodi_par").success)
    // distinct terrain identity per map def
    val bil = GameState(); bil.mapId = "bil_par"; bil.generate()
    val starterPonds = mg.tiles.flatten().count { it.type == TileType.POND }
    val bilPonds = bil.tiles.flatten().count { it.type == TileType.POND }
    check4("bil map has more pond water", bilPonds > starterPonds)
    // switch: villages keep separate money/buildings, meta travels
    mg.taka = 4242
    Simulation.redeemPromo(mg, "BONNA1000")
    val inNodi = Simulation.switchMap(mg, "nodi_par")
    check4("switch to bought map", inNodi != null && inNodi.mapId == "nodi_par" &&
        inNodi.level == mg.level && "BONNA1000" in inNodi.usedPromoCodes &&
        inNodi.taka != 5242)
    if (inNodi != null) {
        inNodi.taka = 777
        val backHome = Simulation.switchMap(inNodi, "sonar_char")
        check4("switch back keeps separate villages", backHome != null &&
            backHome.taka == 5242 && backHome.mapId == "sonar_char" &&
            backHome.otherVillages["nodi_par"]?.taka == 777)
        // multi-map save: both villages roundtrip separately
        if (backHome != null) {
            SaveManager.save(ctx, backHome)
            val loaded = SaveManager.load(ctx)
            check4("multi-map save roundtrip", loaded != null &&
                loaded.mapId == "sonar_char" && loaded.taka == 5242 &&
                loaded.otherVillages["nodi_par"]?.taka == 777 &&
                loaded.level == backHome.level &&
                "BONNA1000" in loaded.usedPromoCodes &&
                "nodi_par" in loaded.ownedMaps)
            if (loaded != null) {
                val again2 = Simulation.switchMap(loaded, "nodi_par")
                check4("loaded inactive village playable", again2 != null &&
                    again2.villagers.isNotEmpty() && again2.taka == 777)
                if (again2 != null) repeat(120) { Simulation.tick(again2, 0.05f) }
            }
        }
    }
    check4("switch to unowned refused", Simulation.switchMap(mg, "haor_par") == null &&
        Simulation.lastMapError.isNotEmpty())

    if (failures4 > 0) { println("V4/ENGINE TESTS FAILED: $failures4"); kotlin.system.exitProcess(1) }
    println("ALL V4/ENGINE TESTS PASSED")
}
