package com.sabbir.sonargram

import org.json.JSONObject
import java.io.File
import java.math.BigInteger

/** v1.1: unlimited promos, tokens, fold panels, tool catalog, upgrades,
 *  profile language, physics tick, old-save migration. */
fun v11Tests() {
    val g = GameState(); g.generate()
    // 1. unlimited promos, case-insensitive, twice each
    val taka0 = g.taka
    check("v11 SABBIR74 first", Simulation.redeemPromo(g, "sabbir74").success && g.taka == taka0 + 9999)
    check("v11 SABBIR74 second unlimited", Simulation.redeemPromo(g, "SABBIR74").success && g.taka == taka0 + 19998)
    check("v11 SABBIR tokens first", Simulation.redeemPromo(g, "sabbir").success &&
        g.works.wallet.tokens == BigInteger.valueOf(2222))
    check("v11 SABBIR tokens second unlimited", Simulation.redeemPromo(g, "SABBIR").success &&
        g.works.wallet.tokens == BigInteger.valueOf(4444))
    // old 8 codes still once-ever
    check("v11 old code works", Simulation.redeemPromo(g, "sonar500").success)
    check("v11 old code once only", !Simulation.redeemPromo(g, "SONAR500").success)
    check("v11 bad code rejected", !Simulation.redeemPromo(g, "NOPE123").success)
    check("v11 token HUD text", g.works.wallet.hudBn.contains("টোকেন") && g.works.wallet.hudEn.contains("Tokens"))

    // 2. fold state + save round-trip (tokens, fold, language)
    g.works.panels.toggle(FoldPanels.Part.HUD)
    g.works.panels.toggle(FoldPanels.Part.QUEST)
    g.works.panels.toggle(FoldPanels.Part.TOOLS)
    check("v11 fold hidden", g.works.panels.hidden(FoldPanels.Part.HUD) &&
        g.works.panels.hidden(FoldPanels.Part.QUEST) && g.works.panels.hidden(FoldPanels.Part.TOOLS))
    g.settings.language = Lang.EN
    val json = SaveManager.serialize(g)
    val loaded = SaveManager.parseForTest(json)
    check("v11 save tokens survive", loaded != null && loaded.works.wallet.tokens == BigInteger.valueOf(4444))
    check("v11 save fold survives", loaded != null && loaded.works.panels.hidden(FoldPanels.Part.HUD) &&
        loaded.works.panels.hidden(FoldPanels.Part.QUEST))
    check("v11 save language survives", loaded?.settings?.language == Lang.EN)
    check("v11 language switch back", loaded != null && loaded.works.switchLanguage() == Lang.BN)

    // old save migration: strip worksV11 -> tokens default 0, village intact
    val oldObj = JSONObject(json); oldObj.remove("worksV11")
    val oldLoaded = SaveManager.parseForTest(oldObj.toString())
    check("v11 old save loads, tokens 0", oldLoaded != null &&
        oldLoaded.works.wallet.tokens == BigInteger.ZERO && oldLoaded.villagers.isNotEmpty())

    // 3. tool catalog: 60 kits, buy + failure with Bengali reason
    g.settings.language = Lang.BN
    check("v12 tool count >=100 (${Kit.values().size})", Kit.values().size >= 100)
    check("v11 categories 9", Category.values().size == 9)
    val catalog = ToolCatalog(g.works)
    val grass = g.tiles.flatMap { it.asList() }.first {
        (it.type == TileType.GRASS || it.type == TileType.FERTILE) && !it.tree &&
            g.buildingAt(it.x, it.y) == null && !it.flooded }
    val takaBefore = g.taka
    val houseQuote = catalog.preview(Kit.HOUSE, grass.x, grass.y)
    check("v11 house quote ok", houseQuote.error == null && houseQuote.cash == BuildingType.HOUSE.cost)
    val houseResult = catalog.confirm(houseQuote)
    check("v11 house tool buys", houseResult.success && g.taka == takaBefore - BuildingType.HOUSE.cost &&
        g.buildingAt(grass.x, grass.y)?.type == BuildingType.HOUSE)
    val water = g.tiles.flatMap { it.asList() }.first { it.type == TileType.WATER }
    val badQuote = catalog.preview(Kit.HOUSE, water.x, water.y)
    check("v11 tool failure Bengali reason", badQuote.error != null &&
        badQuote.error!!.any { it.code in 0x0980..0x09FF })
    check("v11 failed confirm no charge", !catalog.confirm(badQuote).success && g.taka == takaBefore - BuildingType.HOUSE.cost)
    // demolish + select kits work
    val demQuote = catalog.preview(Kit.DEMOLISH, grass.x, grass.y)
    check("v11 demolish kit", catalog.confirm(demQuote).success && g.buildingAt(grass.x, grass.y) == null)

    // 4. upgrade with tokens: house -> level 2, tier saved
    val spot = g.tiles.flatMap { it.asList() }.first {
        (it.type == TileType.GRASS || it.type == TileType.FERTILE) && !it.tree &&
            g.buildingAt(it.x, it.y) == null && !it.flooded }
    val house = Building(BuildingType.HOUSE, spot.x, spot.y).apply { progress = 1f; seed = 7 }
    g.buildings.add(house); g.works.completed(house)
    val upQuote = catalog.preview(Kit.UPGRADE, spot.x, spot.y)
    check("v11 upgrade quote tokens", upQuote.error == null && upQuote.tokens > 0)
    val tokensBefore = g.works.wallet.tokens
    val upResult = catalog.confirm(upQuote, useTokens = true)
    check("v11 upgrade pays tokens, level 2", upResult.success && g.works.level(house) == 2 &&
        g.works.wallet.tokens == tokensBefore - BigInteger.valueOf(upQuote.tokens.toLong()))
    val reloaded = SaveManager.parseForTest(SaveManager.serialize(g))
    val reHouse = reloaded?.buildingAt(spot.x, spot.y)
    check("v11 upgrade tier saved", reloaded != null && reHouse != null && reloaded.works.level(reHouse) == 2)
    // clinic/warehouse/market plans exist
    check("v11 upgrade plans clinic+warehouse+market",
        g.works.plan(BuildingType.CLINIC).cash > 0 && g.works.plan(BuildingType.WAREHOUSE).cash > 0 &&
        g.works.plan(BuildingType.MARKET).cash > 0)

    // 6. physics tick runs without NaN
    repeat(20) { Simulation.tick(g, 0.25f) }
    check("v11 physics tick finite", g.taka >= 0 && g.pondLevel.isFinite() &&
        g.tiles.all { row -> row.all { it.mud.isFinite() && it.erosion.isFinite() } })
    g.erosionPhysics.daily()
    check("v11 erosion daily ok", true)

    // UI wiring source checks (MainActivity/Renderer not JVM-compiled)
    val main = File("app/src/main/java/com/sabbir/sonargram/MainActivity.kt").readText()
    val renderer = File("app/src/main/java/com/sabbir/sonargram/Renderer.kt").readText()
    check("v11 panels wired", main.contains("panels.draw") && main.contains("panels.tap") && main.contains("panels.paintAt") && main.contains("drawGhostAndBuild") && File("app/src/main/java/com/sabbir/sonargram/DepthEngine.kt").readText().contains("drawCanals(g") && main.contains("showTopMenu"))
    check("v11 profile language button", main.contains("switchLanguage"))
    val hud = File("app/src/main/java/com/sabbir/sonargram/ResourceHud.kt").readText()
    check("v11 token HUD in main", "resourceHud.draw(c,g,u,chipsX,chipsW)" in main &&
        "wallet.hudBn" in hud && "wallet.hudEn" in hud && "wallet.displayBalance()" in hud)
    check("v12 depth engine wired + resetOpaque", renderer.contains("DepthEngine") &&
        renderer.split("resetOpaque()").size - 1 >= 2)
    check("v11 version at least 1.2.1/17", Official.VERSION_CODE >= 17)
}
