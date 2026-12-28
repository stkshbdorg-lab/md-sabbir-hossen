package com.sabbir.sonargram

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Save/migration crash tests (v0.2.1). Run via tools/test/run-tests.sh.
 * Covers: real v0.1.1-format save load+migration+ticks, corrupt/half saves
 * recovering instead of crashing, hostile values being sanitised, and a
 * new-format roundtrip.
 */
private var failures = 0
private fun check2(name: String, cond: Boolean) {
    println((if (cond) "PASS " else "FAIL ") + name)
    if (!cond) failures++
}

private fun oldSaveJson(): String {
    // Real v0.1.1 format after ~15 min play: 40x30, no mapW/mapH/animals,
    // tents + houses (one under construction), ripe farm, quest 2.
    val root = JSONObject()
    root.put("version", 1)
    root.put("taka", 900); root.put("rice", 35); root.put("wood", 60)
    root.put("day", 2); root.put("month", 0); root.put("dayFraction", 0.4)
    root.put("questIndex", 2); root.put("harvested", 0)
    val tiles = JSONArray()
    for (y in 0 until 30) for (x in 0 until 40) {
        val o = JSONObject()
        val dx = x - 20; val dy = y - 15
        val land = dx * dx / 2 + dy * dy < 120
        var t = if (!land) 0 else if (dx * dx / 2 + dy * dy > 95) 1 else 2
        var c = -1.0; var tree = false; var seed = 0
        if (x in 17..20 && y == 18) { t = 6; c = 1.0 }
        if (x == 22 && y == 20) t = 4
        if (x in 15..25 && y == 15) t = 5
        if (land && (x * 7 + y * 13) % 23 == 0) { tree = true; seed = x * 100 + y }
        o.put("t", t); o.put("c", c); o.put("tree", tree); o.put("seed", seed)
        o.put("h", if (land) 2.0 else -1.0)
        tiles.put(o)
    }
    root.put("tiles", tiles)
    val bs = JSONArray()
    fun b(type: Int, x: Int, y: Int, p: Double) {
        val o = JSONObject(); o.put("type", type); o.put("x", x); o.put("y", y)
        o.put("p", p); o.put("seed", x * 57 + y * 13); bs.put(o)
    }
    b(5, 19, 14, 1.0); b(5, 21, 14, 1.0); b(5, 20, 16, 1.0)
    b(0, 17, 13, 1.0); b(0, 23, 13, 1.0); b(0, 18, 17, 0.6)
    root.put("buildings", bs)
    val vs = JSONArray()
    val names = listOf("রহিম", "করিমা", "জসিম", "ফাতেমা", "আলম", "নূরজাহান", "সেলিম", "রোজিনা")
    names.forEachIndexed { i, n ->
        val o = JSONObject(); o.put("x", 18.5 + i * 0.7); o.put("y", 15.5 + (i % 2) * 0.6)
        o.put("name", n); o.put("hue", (i * 47) % 360); vs.put(o)
    }
    root.put("villagers", vs)
    return root.toString()
}

fun saveTests() {
    val dir = File(System.getProperty("sonargram.test.filesDir", "/tmp/sonargram-test-files"))
    dir.deleteRecursively(); dir.mkdirs()
    val ctx = Context()
    val saveFile = File(dir, "sonargram-save.json")

    // (a) old-format save: load + migration + first 600 ticks + UI accesses
    saveFile.writeText(oldSaveJson())
    val g = SaveManager.load(ctx)
    check2("old save loads", g != null)
    check2("old save migrated", g?.migrated == true)
    check2("old buildings/villagers preserved", g?.buildings?.size == 6 && g?.villagers?.size == 8)
    check2("old village centred (tent offset +12,+9)",
        g?.buildings?.any { it.type == BuildingType.TENT && it.x == 62 && it.y == 46 } == true)
    check2("ripe crop preserved through migration", (g?.ripeTiles() ?: 0) >= 4)
    if (g != null) {
        Simulation.updatePrices(g); Simulation.refreshNeeds(g)
        repeat(600) { Simulation.tick(g, 0.016f) }
        check2("600 ticks after migration", g.day in 1..30 && g.month in 0..11)
        check2("season/month/quest UI access safe",
            Story.seasons[g.month].isNotEmpty() && Story.months[g.month].isNotEmpty() &&
                (g.questIndex >= Story.quests.size || Story.questProgress(g, g.questIndex).isNotEmpty()))
        // migrated state saves and reloads cleanly (what GameView.init does)
        SaveManager.save(ctx, g)
        val g2 = SaveManager.load(ctx)
        check2("migrated save reloads", g2 != null && g2.buildings.size == 6)
        if (g2 != null) repeat(600) { Simulation.tick(g2, 0.016f) }
        check2("600 ticks after reload", g2 != null)
    }

    // (b) corrupt / half saves: recover with backup, never crash
    val corruptCases = listOf(
        "truncated json" to oldSaveJson().substring(0, 400),
        "not json at all" to "এটা সেভ নয় {{{",
        "empty file" to "",
        "missing tiles" to """{"taka":100}""",
        "tiles wrong size" to """{"tiles":[{"t":2,"c":-1,"tree":false,"seed":0,"h":1}],"buildings":[],"villagers":[]}""",
        "no villagers" to oldSaveJson().replace(Regex(""""villagers":\[.*?\]"""), """"villagers":[]""")
    )
    for ((name, content) in corruptCases) {
        dir.listFiles()?.forEach { it.delete() }
        saveFile.writeText(content)
        val loaded = try { SaveManager.load(ctx) } catch (e: Throwable) {
            check2("corrupt save ($name) does not throw", false); null
        }
        check2("corrupt save ($name) recovers to null", loaded == null)
        // H1 (v0.2.3) + H1-ক (v0.2.4): corrupt copy made under the
        // distinct .corrupt- name AND original kept untouched — recovery
        // must never destroy the only copy of a village, and the corrupt
        // copy must not pose as the newest restorable backup.
        check2("corrupt save ($name) flagged + corrupt-copy + original kept (H1-ক)",
            SaveManager.lastLoadRecovered &&
                dir.listFiles()?.any { it.name.startsWith("sonargram-save.corrupt-") } == true &&
                saveFile.exists() && saveFile.readText() == content)
    }

    // (c) hostile values are sanitised, game still ticks
    val hostile = JSONObject(oldSaveJson())
    hostile.put("month", 99); hostile.put("day", 999); hostile.put("dayFraction", 7.5)
    hostile.put("questIndex", 999); hostile.put("taka", -500)
    val hTiles = hostile.getJSONArray("tiles")
    hTiles.getJSONObject(0).put("t", 99)
    hTiles.getJSONObject(1).put("c", 42.0)
    val hBuildings = hostile.getJSONArray("buildings")
    hBuildings.getJSONObject(0).put("type", 99)
    hBuildings.getJSONObject(1).put("x", 5000); hBuildings.getJSONObject(1).put("y", -300)
    val hVillagers = hostile.getJSONArray("villagers")
    hVillagers.getJSONObject(0).put("x", 99999.0); hVillagers.getJSONObject(0).put("hue", -720)
    saveFile.writeText(hostile.toString())
    val hg = SaveManager.load(ctx)
    check2("hostile save loads sanitised", hg != null && hg.month in 0..11 && hg.day in 1..30 &&
        hg.questIndex in 0..Story.quests.size && hg.taka >= 0)
    if (hg != null) {
        repeat(600) { Simulation.tick(hg, 0.016f) }
        check2("hostile save ticks + UI access safe",
            Story.seasons[hg.month].isNotEmpty() &&
                hg.villagers.all { it.x in 0f..128f && it.y in 0f..96f && it.hue in 0..359 } &&
                hg.buildings.all { it.x in 0 until 128 && it.y in 0 until 96 })
    }

    // (d) new game first ticks + new-format roundtrip
    val fresh = GameState(); fresh.generate()
    repeat(600) { Simulation.tick(fresh, 0.016f) }
    check2("new game 600 ticks", fresh.population == 8)
    SaveManager.save(ctx, fresh)
    val rt = SaveManager.load(ctx)
    check2("new-format roundtrip", rt != null && !rt.migrated && rt.villagers.size == 8)
    if (rt != null) repeat(600) { Simulation.tick(rt, 0.016f) }
    check2("roundtrip ticks", rt != null)

    if (failures > 0) { println("SAVE TESTS FAILED: $failures"); kotlin.system.exitProcess(1) }
    println("ALL SAVE TESTS PASSED")
}

/** v0.2.2 guard tests: the phone-only crash and its neighbours. */
fun guardTests() {
    // THE crash: quest progress already contains Bengali digits; bnText must
    // leave them alone and convert only ASCII digits (old code threw
    // StringIndexOutOfBoundsException here, every frame, on the phone).
    check2("bnText keeps Bengali digits", bnText("ঘর ২/৩") == "ঘর ২/৩")
    check2("bnText converts ASCII digits", bnText("ঘর 2/৩") == "ঘর ২/৩")
    check2("bnText all quests safe", Story.quests.indices.all {
        bnText(Story.questProgress(GameState(), it)).isNotEmpty()
    })
    check2("bn negative and zero", bn(-12) == "-১২" && bn(0) == "০")
    // finiteClamp / wrapAngle
    check2("finiteClamp NaN/Infinity", finiteClamp(Float.NaN, 5f, 0f, 10f) == 5f &&
        finiteClamp(Float.POSITIVE_INFINITY, 5f, 0f, 10f) == 5f &&
        finiteClamp(99f, 5f, 0f, 10f) == 10f)
    check2("wrapAngle huge/NaN", wrapAngle(1e30f) in -3.15f..3.15f &&
        wrapAngle(Float.NaN) == 0.6f)
    // CrashInfo formatting for the safety screen / next-launch dialogue
    val boom = try { throw IllegalStateException("test boom") } catch (e: Throwable) { e }
    val lines = CrashInfo.detailLines(boom)
    check2("crash detail has class+message+frame",
        lines.first().contains("IllegalStateException") && lines.first().contains("test boom") &&
            lines.size >= 2 && lines[1].trimStart().startsWith("at "))
    check2("crash log lines truncated",
        CrashInfo.logLines("A".repeat(300) + "\n\nsecond\nthird", 2).let {
            it.size == 2 && it[0].length <= 118 && it[1] == "second"
        })
    // Hostile in-memory state: NaN positions/angles, bad month/quest — tick survives
    val g = GameState(); g.generate()
    g.month = 99; g.day = -5; g.dayFraction = Float.NaN; g.elapsed = Float.NaN
    g.rain = Float.POSITIVE_INFINITY; g.waterLevel = Float.NaN
    g.boatAngle = 1e30f; g.happiness = 9999; g.questIndex = 999
    g.villagers[0].x = Float.NaN; g.villagers[1].y = Float.POSITIVE_INFINITY
    g.villagers[2].speed = Float.NaN
    g.animals.add(Animal(AnimalKind.COW, Float.NaN, Float.NaN, 32, 24))
    repeat(300) { Simulation.tick(g, 0.016f) }
    check2("hostile state ticks sanitised",
        g.month in 0..11 && g.day in 1..30 && g.dayFraction.isFinite() &&
            g.boatAngle in -3.15f..3.15f && g.happiness in 0..100 &&
            g.villagers.all { it.x.isFinite() && it.y.isFinite() } &&
            g.animals.all { it.x.isFinite() && it.y.isFinite() })
    val (bx, by) = Simulation.boatPos(g)
    check2("boat pos finite after hostile angle", bx.isFinite() && by.isFinite())
    // Empty lists everywhere: no villagers/animals/buildings access crashes
    val empty = GameState(); empty.generate()
    empty.villagers.clear(); empty.animals.clear(); empty.buildings.clear()
    empty.population = 0
    repeat(120) { Simulation.tick(empty, 0.016f) }
    Simulation.refreshNeeds(empty); Simulation.updatePrices(empty)
    check2("empty village ticks", empty.happiness in 0..100)
    // NaN dt does not poison elapsed
    val nd = GameState(); nd.generate()
    Simulation.tick(nd, Float.NaN)
    check2("NaN dt safe", nd.elapsed.isFinite() && nd.dayFraction.isFinite())
    if (failures > 0) { println("GUARD TESTS FAILED: $failures"); kotlin.system.exitProcess(1) }
    println("ALL GUARD TESTS PASSED")
}

/** v0.2.3 audit tests: H1 save safety, enum names, backup restore, Unicode. */
fun v023Tests() {
    val dir = File(System.getProperty("sonargram.test.filesDir", "/tmp/sonargram-test-files"))
    dir.deleteRecursively(); dir.mkdirs()
    val ctx = Context()
    val saveFile = File(dir, "sonargram-save.json")

    // enum names in new saves (never ordinal)
    val fresh = GameState(); fresh.generate()
    SaveManager.save(ctx, fresh)
    val text = saveFile.readText()
    check2("v4 save stores enum names", text.contains("\"version\":4") &&
        (text.contains("\"t\":\"GRASS\"") || text.contains("\"t\":\"SAND\"")) &&
        text.contains("\"type\":\"TENT\""))
    check2("v4 save has no ordinal tile type", !Regex("\"t\":\\d").containsMatchIn(text))

    // rolling .bak keeps previous save
    val takaBefore = fresh.taka
    fresh.taka += 777
    SaveManager.save(ctx, fresh)
    val rolling = File(dir, "sonargram-save.json.bak")
    check2("rolling .bak holds previous save", rolling.exists() &&
        JSONObject(rolling.readText()).optInt("taka") == takaBefore)

    // ordinal (v2) save still loads: rewrite names back to ordinals
    val v2 = JSONObject(text)
    val tiles = v2.getJSONArray("tiles")
    for (i in 0 until tiles.length()) {
        val o = tiles.getJSONObject(i)
        o.put("t", TileType.valueOf(o.getString("t")).ordinal)
        o.put("ck", CropKind.valueOf(o.getString("ck")).ordinal)
    }
    val bs = v2.getJSONArray("buildings")
    for (i in 0 until bs.length()) {
        val o = bs.getJSONObject(i)
        o.put("type", BuildingType.valueOf(o.getString("type")).ordinal)
    }
    v2.put("version", 2)
    saveFile.writeText(v2.toString())
    val fromOrdinal = SaveManager.load(ctx)
    check2("ordinal v2 save loads (migration)", fromOrdinal != null &&
        fromOrdinal.buildings.size == fresh.buildings.size &&
        fromOrdinal.villagers.size == fresh.villagers.size)

    // unknown enum name falls back safely, village still loads
    val weird = JSONObject(text)
    weird.getJSONArray("tiles").getJSONObject(100).put("t", "NOT_A_TILE")
    weird.getJSONArray("buildings").getJSONObject(0).put("type", "CASTLE")
    saveFile.writeText(weird.toString())
    check2("unknown enum name sanitised", SaveManager.load(ctx) != null)

    // backup restore: corrupt current, good backup -> village returns,
    // current (corrupt) file is itself backed up first
    dir.listFiles()?.forEach { it.delete() }
    SaveManager.save(ctx, fresh)
    val goodText = saveFile.readText()
    File(dir, "sonargram-save.bak-1000.json").writeText(goodText)
    saveFile.writeText("নষ্ট সেভ {{{")
    val restored = SaveManager.restoreLatestBackup(ctx)
    check2("backup restore returns village", restored != null &&
        restored.villagers.size == fresh.villagers.size)
    check2("restore rewrote main save from backup", saveFile.readText() == goodText)
    check2("pre-restore backup kept", dir.listFiles()?.any {
        it.name.contains("pre-restore") } == true)

    // invalid backup: restore refuses, current save untouched
    dir.listFiles()?.forEach { it.delete() }
    saveFile.writeText(goodText)
    File(dir, "sonargram-save.bak-2000.json").writeText("এটাও নষ্ট")
    val refused = SaveManager.restoreLatestBackup(ctx)
    check2("invalid backup refused, current untouched",
        refused == null && saveFile.readText() == goodText)

    // background save eventually lands on disk
    dir.listFiles()?.forEach { it.delete() }
    fresh.taka = 4242
    SaveManager.saveAsync(ctx, fresh)
    var landed = false
    repeat(100) {
        if (saveFile.exists() && JSONObject(saveFile.readText()).optInt("taka") == 4242) {
            landed = true; return@repeat
        }
        Thread.sleep(50)
    }
    check2("background saveAsync writes", landed)

    // Unicode-safe truncation: Bengali conjunct + surrogate pair never split
    val conj = "ক্ষত্রিয়".repeat(30)
    val cut = truncateSafe(conj, 41)
    check2("truncateSafe Bengali conjunct", cut.length <= 41 && cut.endsWith("…") &&
        !cut.dropLast(1).endsWith("\u09CD"))
    val emoji = "গ্রাম\uD83D\uDE00".repeat(20)
    val cut2 = truncateSafe(emoji, 25)
    check2("truncateSafe surrogate pair", cut2.length <= 25 &&
        (cut2.length < 2 || !cut2[cut2.length - 2].isHighSurrogate()))
    check2("takeSafe keeps short text", takeSafe("সোনার গ্রাম", 40) == "সোনার গ্রাম")
    check2("bnText mixed digits safe", bnText("টাকা ১2৩") == "টাকা ১২৩")

    if (failures > 0) { println("V0.2.3 TESTS FAILED: $failures"); kotlin.system.exitProcess(1) }
    println("ALL V0.2.3 TESTS PASSED")
}

/** v0.2.4 tests: H1-ক restore walks past corrupt backups; Diagnostics guards. */
fun v024Tests() {
    val dir = File(System.getProperty("sonargram.test.filesDir", "/tmp/sonargram-test-files"))
    dir.deleteRecursively(); dir.mkdirs()
    val ctx = Context()
    val saveFile = File(dir, "sonargram-save.json")

    // A good village to use as backup content (two versions: old/new taka).
    val village = GameState(); village.generate()
    village.taka = 1111
    val olderGood = SaveManager.serialize(village)
    village.taka = 2222
    val newerGood = SaveManager.serialize(village)

    // (1) THE H1-ক gap: newest backup is corrupt, good rolling .bak behind
    // it — restore must walk past the corrupt one and take the good .bak.
    dir.listFiles()?.forEach { it.delete() }
    saveFile.writeText("বর্তমান সেভও নষ্ট {{{")
    val rolling = File(dir, "sonargram-save.json.bak")
    rolling.writeText(olderGood); rolling.setLastModified(1_000_000L)
    val corruptNewest = File(dir, "sonargram-save.bak-9999-pre-restore.json")
    corruptNewest.writeText("নষ্ট কপি {{{"); corruptNewest.setLastModified(2_000_000L)
    val restored = SaveManager.restoreLatestBackup(ctx)
    check2("restore walks past corrupt newest to good .bak (H1-ক)",
        restored != null && restored.taka == 1111)
    check2("restore rewrote main save from good .bak", saveFile.readText() == olderGood)
    check2("restore kept good rolling .bak intact", rolling.readText() == olderGood)
    check2("pre-restore copy of corrupt current kept", dir.listFiles()?.any {
        it.name.contains("pre-restore") && it != corruptNewest } == true)

    // (2) corrupt-save copy gets the distinct .corrupt- name and never
    // enters the restorable-backup list.
    dir.listFiles()?.forEach { it.delete() }
    saveFile.writeText("এটা সেভ নয় {{{")
    val loaded = SaveManager.load(ctx)
    check2("corrupt load recovers to null (v0.2.4)", loaded == null && SaveManager.lastLoadRecovered)
    check2("corrupt copy named .corrupt-<time>, original kept",
        dir.listFiles()?.any { it.name.startsWith("sonargram-save.corrupt-") } == true &&
            saveFile.readText() == "এটা সেভ নয় {{{")
    check2("corrupt copy not in backup list", !SaveManager.hasBackup(ctx) &&
        SaveManager.listBackups(ctx).none { it.name.contains("corrupt") })

    // (3) every backup corrupt: restore refuses, current save untouched.
    dir.listFiles()?.forEach { it.delete() }
    saveFile.writeText(newerGood)
    File(dir, "sonargram-save.json.bak").apply { writeText("নষ্ট"); setLastModified(1_000_000L) }
    File(dir, "sonargram-save.bak-5000.json").apply { writeText("এটাও নষ্ট"); setLastModified(2_000_000L) }
    val refused = SaveManager.restoreLatestBackup(ctx)
    check2("all backups corrupt: restore null, current untouched",
        refused == null && saveFile.readText() == newerGood)

    // (4) newest VALID still wins over older valid.
    dir.listFiles()?.forEach { it.delete() }
    saveFile.writeText("নষ্ট {{{")
    File(dir, "sonargram-save.json.bak").apply { writeText(olderGood); setLastModified(1_000_000L) }
    File(dir, "sonargram-save.bak-6000.json").apply { writeText(newerGood); setLastModified(2_000_000L) }
    val newest = SaveManager.restoreLatestBackup(ctx)
    check2("newest valid backup wins", newest != null && newest.taka == 2222 &&
        saveFile.readText() == newerGood)

    // (5) Diagnostics substring/take guards: negative caps never throw.
    val boom = try { throw IllegalStateException("guard boom") } catch (e: Throwable) { e }
    check2("detailLines negative caps safe",
        CrashInfo.detailLines(boom, maxFrames = -3, maxLine = -10).isNotEmpty())
    check2("logLines negative caps safe",
        CrashInfo.logLines("one\ntwo", maxLines = -1).isEmpty() &&
            CrashInfo.logLines("x".repeat(200), maxLines = 1, maxLine = -5)
                .first().length <= 8)
    check2("truncateSafe/takeSafe non-positive max",
        truncateSafe("সোনার গ্রাম", 0) == "" && truncateSafe("সোনার গ্রাম", -4) == "" &&
            takeSafe("সোনার গ্রাম", 0) == "" && takeSafe("সোনার গ্রাম", -2) == "")

    if (failures > 0) { println("V0.2.4 TESTS FAILED: $failures"); kotlin.system.exitProcess(1) }
    println("ALL V0.2.4 TESTS PASSED")
}

/** v0.2.4 phone-report tests: 99% crop/fish trap + entry-screen names. */
fun v024bTests() {
    val dir = File(System.getProperty("sonargram.test.filesDir", "/tmp/sonargram-test-files"))
    dir.deleteRecursively(); dir.mkdirs()
    val ctx = Context()
    val saveFile = File(dir, "sonargram-save.json")

    // THE 99% trap: small dt steps (like the phone's frame loop) used to
    // stop growth at crop>0.999 while ripe needs crop>=1 — stuck at 99%.
    val g = GameState(); g.generate(); g.speed = 1; g.month = 0
    val farm = g.tiles.flatten().first { it.type == TileType.GRASS || it.type == TileType.FERTILE }
    farm.type = TileType.FARM; farm.tree = false; farm.cropKind = CropKind.RICE; farm.crop = 0.99f
    var steps = 0
    while (farm.crop < 1f && steps < 20000) { Simulation.tick(g, 0.016f); steps++ }
    check2("crop ripens past 99% in small dt steps", farm.crop == 1f && steps in 1..20000)
    check2("ripe percent displays 100 only when ripe",
        growthPercent(0.999f) == 99 && growthPercent(1f) == 100 && growthPercent(0.5f) == 50)
    val riceBefore = g.rice
    val harvestMsg = Simulation.applyTool(g, Tool.SELECT, farm.x, farm.y)
    check2("ripe crop harvestable by tap", farm.crop == -1f && g.rice > riceBefore &&
        (harvestMsg?.contains("তোলা হয়েছে") == true))

    // Same trap for fish.
    val pond = g.tiles.flatten().firstOrNull { it.type == TileType.POND }
        ?: g.tiles.flatten().first { it.type == TileType.GRASS }.also { it.type = TileType.POND }
    pond.fish = 0.99f
    steps = 0
    while (pond.fish < 1f && steps < 20000) { Simulation.tick(g, 0.016f); steps++ }
    check2("fish ripens past 99% in small dt steps", pond.fish == 1f && steps in 1..20000)
    val fishBefore = g.fishStock
    Simulation.applyTool(g, Tool.SELECT, pond.x, pond.y)
    check2("ripe fish catchable by tap", pond.fish == -1f && g.fishStock > fishBefore)

    // Names: roundtrip through save.
    val named = GameState(); named.generate()
    named.charName = "সাতক্ষীরা চর"; named.playerName = "সাব্বির"
    SaveManager.save(ctx, named)
    val namedBack = SaveManager.load(ctx)
    check2("names persist in save", namedBack != null && namedBack.charName == "সাতক্ষীরা চর" &&
        namedBack.playerName == "সাব্বির" && namedBack.namesChosen)

    // Old save without names: loads, village intact, names empty (ask).
    saveFile.writeText(oldSaveJson())
    val old = SaveManager.load(ctx)
    check2("old save without names loads, village intact, names empty",
        old != null && old.buildings.size == 6 && old.charName.isEmpty() &&
            old.playerName.isEmpty() && !old.namesChosen)

    // Hostile names: control chars/newlines stripped, length capped.
    val hostile = JSONObject(SaveManager.serialize(named))
    hostile.put("charName", "চর\nনাম\t" + "ক".repeat(80))
    hostile.put("playerName", "  সাব্বির   হোসেন  ")
    saveFile.writeText(hostile.toString())
    val cleaned = SaveManager.load(ctx)
    check2("hostile names cleaned + capped",
        cleaned != null && !cleaned.charName.contains("\n") &&
            cleaned.charName.length <= 24 && cleaned.playerName == "সাব্বির হোসেন")
    check2("cleanName empty/blank -> empty (default proposal)",
        cleanName("   ").isEmpty() && cleanName("\n\t").isEmpty() &&
            cleanName("  সোনার   চর ") == "সোনার চর")

    if (failures > 0) { println("V0.2.4b TESTS FAILED: $failures"); kotlin.system.exitProcess(1) }
    println("ALL V0.2.4b TESTS PASSED")
}
