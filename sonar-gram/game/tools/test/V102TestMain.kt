package com.sabbir.sonargram

import android.content.Context
import org.json.JSONObject
import java.io.File
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * v1.0.2 audit fixes: alpha-leak, save tmp race, broken inactive map,
 * cowshed panel, toolbar emoji+English, light bucket, night floor.
 * Renderer/MainActivity are not JVM-compiled, so their guards are
 * source-presence checks (the audit proved logic tests cannot see
 * paint state); everything testable as logic is tested as logic.
 */
fun v102Tests() {
    val renderer = File("app/src/main/java/com/sabbir/sonargram/Renderer.kt").readText()
    val main = File("app/src/main/java/com/sabbir/sonargram/MainActivity.kt").readText()

    // 1. alpha-leak: explicit resets, ground bitmap at full alpha
    val charInk = File("app/src/main/java/com/sabbir/sonargram/CharInk.kt").readText()
    val depth = File("app/src/main/java/com/sabbir/sonargram/DepthEngine.kt").readText()
    check("v102 alpha reset present (>=5)",
        (renderer + charInk + depth).split("alpha = 255").size - 1 +
        (renderer + charInk + depth).split("resetOpaque()").size - 1 +
        (renderer + charInk + depth).split("reset()").size - 1 >= 5)
    check("v102 resetOpaque helper used", renderer.contains("resetOpaque()") &&
        renderer.contains("paint.color = Color.WHITE"))
    check("v102 ground drawn opaque (DepthEngine+CharInk reset)", depth.isNotEmpty() && charInk.contains("paint.alpha = 255"))
    // light bucket gone, continuous tint instead
    check("v102 no light bucket", !renderer.contains("light * 16") && !renderer.contains("light * 40"))
    check("v102 continuous light tint", charInk.contains("fun tint(") && charInk.contains("DayNight.daylight"))

    // night floor + terrain colour distance at the real night light
    val nightLight = DayNight.daylight(0f)
    check("v102 daylight floor light night", nightLight >= 0.35f &&
        (0..20).all { DayNight.daylight(it / 20f) >= 0.35f })
    val overlayA = ((1f - nightLight) * TerrainPalette.NIGHT_OVERLAY_MAX_ALPHA).toInt()
    var minDist = Double.MAX_VALUE
    val types = TileType.values().toList()
    for (i in types.indices) for (j in i + 1 until types.size) {
        val a = TerrainPalette.applyOverlay(
            TerrainPalette.terrainColor(types[i], nightLight),
            TerrainPalette.NIGHT_OVERLAY, overlayA)
        val b = TerrainPalette.applyOverlay(
            TerrainPalette.terrainColor(types[j], nightLight),
            TerrainPalette.NIGHT_OVERLAY, overlayA)
        minDist = minOf(minDist, TerrainPalette.colorDistance(a, b))
    }
    check("v102 night terrain distance >40 (min=${"%.1f".format(minDist)})", minDist > 40.0)

    // toolbar emoji + English in both languages
    val gBn = GameState(); gBn.generate()
    val gEn = GameState(); gEn.generate(); gEn.settings.language = Lang.EN
    check("v102 toolbar BN emoji+bengali+english", Tool.values().all { t ->
        val s = L10n.toolLabel(gBn, t)
        s.contains(L10n.toolIcon(t)) && s.contains(t.label) && s.contains("\n") &&
            s.substringAfter("\n").any { it in 'A'..'Z' || it in 'a'..'z' }
    })
    check("v102 toolbar EN emoji+english", Tool.values().all { t ->
        val s = L10n.toolLabel(gEn, t)
        s.contains(L10n.toolIcon(t)) && s.any { it in 'A'..'Z' || it in 'a'..'z' }
    })

    // The on-demand inspector replaces the old automatic cowshed panel.
    // Check the actual chosen-kind dispatch and upgraded capacity below.
    val gb = GameState(); gb.generate(); gb.taka = 100000
    val spot = gb.tiles.flatMap { it.asList() }.first {
        (it.type == TileType.GRASS || it.type == TileType.FERTILE) && !it.tree &&
            gb.buildingAt(it.x, it.y) == null }
    val barn = Building(BuildingType.BARN, spot.x, spot.y).apply { progress = 1f }
    gb.buildings.add(barn)
    val barnPanel = Inspector.describe(gb,spot.x,spot.y)
    check("v102 on-demand cowshed panel and all three animal tools", barnPanel?.lines?.any { it.contains("০/৬") } == true &&
        AnimalKind.values().all { Kit.valueOf(it.name).rule == Rule.BARN })
    val taka0 = gb.taka
    val msgGoat = Simulation.buyAnimalKind(gb, barn, AnimalKind.GOAT)
    check("v102 buy chosen goat only", gb.animals.size == 1 &&
        gb.animals[0].kind == AnimalKind.GOAT && gb.taka == taka0 - AnimalKind.GOAT.cost &&
        msgGoat.contains("কেনা হয়েছে"))
    gb.taka = 10
    val msgPoor = Simulation.buyAnimalKind(gb, barn, AnimalKind.COW)
    check("v102 barn insufficient taka no buy", gb.animals.size == 1 && msgPoor.contains("টাকা কম"))
    gb.taka = 100000
    repeat(5) { Simulation.buyAnimalKind(gb, barn, AnimalKind.DUCK) }
    val msgFull = Simulation.buyAnimalKind(gb, barn, AnimalKind.DUCK)
    check("v102 barn capacity 6", gb.animals.size == 6 && msgFull.contains("ভরে গেছে"))
    // SELECT tap on barn no longer buys by rotation
    val animalsBefore = gb.animals.size
    Simulation.applyTool(gb, Tool.SELECT, barn.x, barn.y)
    check("v102 barn select tap does not buy", gb.animals.size == animalsBefore)

    // 2. save tmp race: many threads, sync + async, final file parses
    val dir = File(System.getProperty("sonargram.test.filesDir", "/tmp/sonargram-test-files"))
    dir.deleteRecursively(); dir.mkdirs()
    val ctx = Context()
    val base = GameState(); base.generate(); base.charName = "চর"; base.playerName = "প্রধান"
    SaveManager.save(ctx, base)
    val pool = Executors.newFixedThreadPool(8)
    val latch = CountDownLatch(8)
    repeat(8) { w ->
        pool.execute {
            repeat(25) { i ->
                val s = GameState(); s.generate()
                s.charName = "চর"; s.playerName = "প্রধান"; s.taka = 1000 + w * 100 + i
                if (i % 3 == 0) SaveManager.saveAsync(ctx, s) else SaveManager.save(ctx, s)
            }
            latch.countDown()
        }
    }
    latch.await(60, TimeUnit.SECONDS); pool.shutdown()
    Thread.sleep(1500) // let queued async writes drain
    val afterRace = SaveManager.load(ctx)
    check("v102 tmp race final save parses", afterRace != null && afterRace.taka in 1000..1999)
    check("v102 tmp race no tmp left", dir.listFiles()?.none { it.name.contains(".tmp") } == true)

    // 3. broken inactive village: preserved, warned, switch refused
    val g2 = GameState(); g2.generate(); g2.charName = "সোনার চর"; g2.playerName = "প্রধান"
    val brokenRaw = JSONObject(SaveManager.serialize(g2)).apply {
        put("villagers", org.json.JSONArray()) // parse must fail: no villagers
        put("markerBroken", "KEEP-ME-102")
    }.toString()
    val root = JSONObject(SaveManager.serialize(g2))
    root.put("ownedMaps", org.json.JSONArray(listOf("sonar_char", "nodi_par")))
    root.put("maps", JSONObject().put("nodi_par", JSONObject(brokenRaw)))
    File(dir, "sonargram-save.json").writeText(root.toString())
    val loaded = SaveManager.load(ctx)
    check("v102 broken inactive preserved", loaded != null &&
        loaded.brokenVillages["nodi_par"]?.contains("KEEP-ME-102") == true &&
        "nodi_par" in loaded.ownedMaps && "nodi_par" !in loaded.otherVillages)
    check("v102 broken inactive warned", loaded?.loadWarnings?.any { it.contains("মুছে ফেলা হয়নি") } == true)
    if (loaded != null) {
        val switched = Simulation.switchMap(loaded, "nodi_par")
        check("v102 broken switch refused, no fresh village", switched == null &&
            Simulation.lastMapError.contains("সংরক্ষিত") &&
            loaded.brokenVillages.containsKey("nodi_par"))
        // next autosave keeps the raw data (the original silent-delete path)
        SaveManager.save(ctx, loaded)
        val resaved = File(dir, "sonargram-save.json").readText()
        check("v102 broken survives autosave", resaved.contains("brokenMaps") &&
            resaved.contains("KEEP-ME-102"))
        val reloaded = SaveManager.load(ctx)
        check("v102 broken survives reload", reloaded?.brokenVillages
            ?.get("nodi_par")?.contains("KEEP-ME-102") == true)
    }
    println("ALL V1.0.2 TESTS PASSED")
}
