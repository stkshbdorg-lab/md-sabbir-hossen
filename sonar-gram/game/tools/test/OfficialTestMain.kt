package com.sabbir.sonargram

import android.content.Context
import java.io.File

/**
 * F পলিশ টেস্ট: অফিসিয়াল স্তর (দৈনিক পুরস্কার, টিউটোরিয়াল, প্রোফাইল,
 * অ্যাভাটার), ভাষা পূর্ণতা, সেভ স্লট/রপ্তানি-আমদানি নিরাপত্তা, আর
 * ছোট dt ধাপে ফসল ১০০% পৌঁছে তোলা যায় কি না (৯৯% অভিযোগের প্রমাণ)।
 */
fun officialTests() {
    val ctx = Context()
    val g = GameState(); g.generate()
    g.charName = "সোনার চর"; g.playerName = "সাব্বির"

    // ---- সংস্করণ ও অ্যাভাটার ----
    check("F version 1.2.9 code 25",
        Official.VERSION_NAME == "1.2.9" && Official.VERSION_CODE == 25)
    check("F 8 avatars, ids 0..7, bilingual names",
        Official.AVATARS.size == 8 &&
            Official.AVATARS.map { it.id } == (0..7).toList() &&
            Official.AVATARS.all { it.nameBn.isNotEmpty() && it.nameEn.isNotEmpty() })
    check("F avatar id clamped", Official.avatar(99).id == 7 && Official.avatar(-3).id == 0)
    check("F 3 save slots", Official.SAVE_SLOT_COUNT == 3)

    // ---- টিউটোরিয়াল ----
    check("F tutorial steps bilingual",
        Official.TUTORIAL.size >= 6 && Official.TUTORIAL.all {
            it.titleBn.isNotEmpty() && it.titleEn.isNotEmpty() &&
                it.bodyBn.length > 40 && it.bodyEn.length > 40
        })
    val tg = GameState(); tg.generate()
    check("F tutorial starts undone", !tg.settings.tutorialDone)
    var guard = 0
    while (Official.advanceTutorial(tg) && guard++ < 50) { /* ধাপ এগোয় */ }
    check("F tutorial finishes and marks done", tg.settings.tutorialDone)
    Official.replayTutorial(tg)
    check("F tutorial replay resets", !tg.settings.tutorialDone && tg.settings.tutorialStep == 0)
    Official.skipTutorial(tg)
    check("F tutorial skip marks done", tg.settings.tutorialDone)

    // ---- দৈনিক পুরস্কার (আসল তারিখ/epoch day) ----
    val dg = GameState(); dg.generate()
    val taka0 = dg.taka
    check("F daily available first time", Official.dailyAvailable(dg, 20000L))
    val r1 = Official.claimDaily(dg, 20000L)
    check("F daily day1 claimed +100 taka",
        r1.claimed && r1.taka == 100 && r1.streak == 1 && dg.taka == taka0 + 100)
    val rSame = Official.claimDaily(dg, 20000L)
    check("F daily same day twice blocked",
        !rSame.claimed && dg.taka == taka0 + 100)
    val rBack = Official.claimDaily(dg, 19999L)
    check("F daily clock-back blocked", !rBack.claimed)
    val r2 = Official.claimDaily(dg, 20001L)
    check("F daily next day streak 2 +150", r2.claimed && r2.streak == 2 && r2.taka == 150)
    val rGap = Official.claimDaily(dg, 20010L)
    check("F daily gap resets streak to 1", rGap.claimed && rGap.streak == 1 && rGap.taka == 100)
    // ৭ দিন টানা -> সপ্তম দিন সবচেয়ে বড়, অষ্টম দিন চক্র ঘোরে
    val dg2 = GameState(); dg2.generate()
    var last = Official.claimDaily(dg2, 30000L)
    for (d in 1..6) last = Official.claimDaily(dg2, 30000L + d)
    check("F daily day7 biggest reward", last.streak == 7 && last.taka == 750)
    val day8 = Official.claimDaily(dg2, 30007L)
    check("F daily day8 cycle wraps", day8.streak == 8 && day8.taka == 100)
    check("F daily total claims counted", dg2.settings.dailyTotalClaims == 8)

    // ---- প্রোফাইল অগ্রগতি ----
    val pg = GameState(); pg.generate()
    pg.xp = 0; pg.level = 1
    check("F level progress 0 at start", Official.levelProgress(pg) == 0f)
    pg.xp = 125
    check("F level progress half to level 2",
        Official.levelProgress(pg) in 0.49f..0.51f)
    pg.level = Levels.THRESHOLDS.size; pg.xp = 99999
    check("F level progress 1 at max", Official.levelProgress(pg) == 1f)
    pg.stats.playSeconds = 3661
    check("F play time text bn", Official.playTimeText(pg).contains("ঘণ্টা"))
    pg.settings.language = Lang.EN
    check("F play time text en", Official.playTimeText(pg).contains("1h"))

    // ---- ভাষা পূর্ণতা ----
    val officialKeys = listOf(
        "game_title", "continue_game", "new_game", "pause", "resume", "main_menu",
        "help", "credits", "version", "save_slots", "slot_save", "slot_load",
        "export_save", "import_save", "sound", "music", "vibration", "graphics",
        "font_size", "tutorial", "next", "back", "skip", "daily_reward",
        "daily_claim", "player_name", "char_name", "rename", "avatar",
        "statistics", "achievements", "settings", "language", "profile", "close"
    )
    check("F all official L10n keys exist", officialKeys.all { L10n.hasKey(it) })
    val lg = GameState(); lg.generate()
    val bnTexts = officialKeys.map { L10n.tr(lg, it) }
    lg.settings.language = Lang.EN
    val enTexts = officialKeys.map { L10n.tr(lg, it) }
    check("F official keys translated (en differs, none empty/key)",
        enTexts.zip(bnTexts).all { (en, bn) -> en.isNotEmpty() && en != bn } &&
            enTexts.none { it in officialKeys })
    check("F quest EN complete for all quests",
        Official.QUESTS_EN.size == Story.quests.size &&
            Official.QUESTS_EN.all {
                it.title.isNotEmpty() && it.goal.isNotEmpty() &&
                    it.line.length > 30 && it.done.isNotEmpty()
            })
    check("F help lines both languages",
        Official.helpLines(GameState().apply { settings.language = Lang.BN }).size >= 12 &&
            Official.helpLines(GameState().apply { settings.language = Lang.EN })
                .any { it.contains("Select tool") })
    check("F achievement EN for whole catalog",
        Achievements.CATALOG.all { L10n.achievementEn(it.first) != null })
    check("F map/good/shop labels EN",
        Maps.CATALOG.all { L10n.mapName(lg, it).isNotEmpty() && L10n.mapDesc(lg, it).isNotEmpty() } &&
            Good.values().all { L10n.goodLabel(lg, it).isNotEmpty() } &&
            ShopItem.values().all { L10n.shopLabel(lg, it).isNotEmpty() })
    check("F month/season/clock EN",
        L10n.monthLabel(lg, 0) == "Boishakh" && L10n.seasonLabel(lg, 2) == "Monsoon" &&
            L10n.clockLabel(lg, 0.9f) == "Night")

    // ---- সেটিংস সেভে টেকে (ভাষা/অ্যাভাটার/ফন্ট/ভাইব্রেশন/টিউটোরিয়াল/দৈনিক) ----
    val sg = GameState(); sg.generate()
    sg.charName = "সোনার চর"; sg.playerName = "সাব্বির"
    sg.settings.language = Lang.EN
    sg.settings.avatarId = 5
    sg.settings.fontScale = 1.15f
    sg.settings.vibrationOn = false
    sg.settings.soundOn = false
    sg.settings.ambientOn = true
    sg.settings.particleQuality = 0
    sg.settings.tutorialDone = true
    Official.claimDaily(sg, 21000L)
    SaveManager.save(ctx, sg)
    val loaded = SaveManager.load(ctx)
    check("F settings survive save/load",
        loaded != null && loaded.settings.language == Lang.EN &&
            loaded.settings.avatarId == 5 &&
            kotlin.math.abs(loaded.settings.fontScale - 1.15f) < 0.001f &&
            !loaded.settings.vibrationOn && !loaded.settings.soundOn &&
            loaded.settings.ambientOn && loaded.settings.particleQuality == 0 &&
            loaded.settings.tutorialDone &&
            loaded.settings.dailyLastClaimDay == 21000L &&
            loaded.settings.dailyStreak == 1)

    // ---- সেভ স্লট ----
    val slotG = GameState(); slotG.generate()
    slotG.charName = "স্লটের চর"; slotG.playerName = "পরীক্ষক"; slotG.taka = 4321
    check("F slot save ok", SaveManager.saveToSlot(ctx, slotG, 2))
    val info = SaveManager.slotInfo(ctx, 2)
    check("F slot info reads summary",
        info.exists && info.charName == "স্লটের চর" && info.taka == 4321)
    check("F empty slot info", !SaveManager.slotInfo(ctx, 3).exists ||
        SaveManager.slotInfo(ctx, 3).slot == 3)
    val slotLoaded = SaveManager.loadSlot(ctx, 2)
    check("F slot load returns village",
        slotLoaded != null && slotLoaded.charName == "স্লটের চর" && slotLoaded.taka == 4321)
    // নষ্ট স্লট: বর্তমান সেভ অক্ষত
    val mainBefore = File(ctx.filesDir, "sonargram-save.json").readText()
    File(ctx.filesDir, "sonargram-slot1.json").writeText("{নষ্ট json!!!")
    check("F corrupt slot load fails safely", SaveManager.loadSlot(ctx, 1) == null)
    check("F corrupt slot leaves main save untouched",
        File(ctx.filesDir, "sonargram-save.json").readText() == mainBefore)

    // ---- রপ্তানি/আমদানি ----
    val exported = SaveManager.exportText(slotG)
    val imported = SaveManager.importText(ctx, exported)
    check("F export/import roundtrip",
        imported != null && imported.charName == "স্লটের চর" && imported.taka == 4321)
    val mainBefore2 = File(ctx.filesDir, "sonargram-save.json").readText()
    check("F import garbage rejected", SaveManager.importText(ctx, "hello world") == null)
    check("F import garbage leaves main save untouched",
        File(ctx.filesDir, "sonargram-save.json").readText() == mainBefore2)
    check("F import oversized rejected",
        SaveManager.importText(ctx, "x".repeat(8_000_001)) == null)

    // ---- ফসল: ছোট dt ধাপে ১০০% ও তোলা যায় (৯৯% অভিযোগের প্রমাণ) ----
    val cg = GameState(); cg.generate()
    cg.taka = 5000; cg.speed = 1
    val spot = cg.tiles.flatMap { it.asList() }.first {
        (it.type == TileType.GRASS || it.type == TileType.FERTILE) && !it.tree &&
            cg.buildingAt(it.x, it.y) == null
    }
    Simulation.applyTool(cg, Tool.FARM, spot.x, spot.y)
    Simulation.applyTool(cg, Tool.SEED, spot.x, spot.y)
    val tile = cg.tile(spot.x, spot.y)!!
    check("F crop sown at 0%", tile.crop == 0f)
    var steps = 0
    var saw99 = false
    while (tile.crop < 1f && steps < 20000) {
        Simulation.tick(cg, 0.016f) // আসল ফ্রেমের মতো ছোট ধাপ
        steps++
        if (tile.crop in 0.985f..0.999f) saw99 = true
    }
    println("crop small-dt steps=$steps final=${tile.crop} saw99=$saw99")
    check("F crop reaches exactly 100% in small dt steps", tile.crop == 1f)
    check("F crop ripe counted", cg.ripeTiles() >= 1)
    val riceBefore = cg.rice; val harvestedBefore = cg.harvested
    val msg = Simulation.applyTool(cg, Tool.SELECT, spot.x, spot.y)
    check("F ripe crop harvestable by tap",
        cg.rice > riceBefore && cg.harvested == harvestedBefore + 1 && tile.crop == -1f)
    println("harvest msg=$msg")
    // সবজি ও সরিষাও ছোট ধাপে পাকে
    for (tool in listOf(Tool.VEG, Tool.MUSTARD)) {
        val s2 = cg.tiles.flatMap { it.asList() }.first {
            (it.type == TileType.GRASS || it.type == TileType.FERTILE) && !it.tree &&
                cg.buildingAt(it.x, it.y) == null
        }
        Simulation.applyTool(cg, Tool.FARM, s2.x, s2.y)
        Simulation.applyTool(cg, tool, s2.x, s2.y)
        val t2 = cg.tile(s2.x, s2.y)!!
        var n = 0
        while (t2.crop < 1f && n++ < 20000) Simulation.tick(cg, 0.016f)
        check("F $tool ripens to 100% in small dt", t2.crop == 1f)
    }
    // খেলার সময় ছোট dt-তেও গোনে (প্রোফাইল)
    val pg2 = GameState(); pg2.generate(); pg2.speed = 1
    repeat(200) { Simulation.tick(pg2, 0.016f) }
    check("F play seconds accumulate from small dt", pg2.stats.playSeconds >= 3)

    // ---- রাতের রঙের দূরত্ব বজায় ----
    check("F night colour distance kept",
        TerrainPalette.minNightPairDistance() >= TerrainPalette.MIN_NIGHT_DISTANCE)
    println("official tests done")
}
