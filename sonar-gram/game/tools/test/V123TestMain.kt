package com.sabbir.sonargram

import kotlin.math.abs

/** v1.2.3: zoom math — pinch/button zoom clamps and keeps the focus
 *  world point fixed; version. */
fun v123Tests() {
    check("v128 version 1.2.8/24",
        Official.VERSION_NAME == "1.2.8" && Official.VERSION_CODE == 24)
    val cm = Official.CameraMath
    check("v123 zoom in grows tilePx", cm.zoomedTilePx(64f, 1.3f) > 64f)
    check("v123 zoom out shrinks tilePx", cm.zoomedTilePx(64f, 1f / 1.3f) < 64f)
    check("v123 zoom clamps at max", cm.zoomedTilePx(130f, 2f) == 130f)
    check("v123 zoom clamps at min", cm.zoomedTilePx(34f, 0.1f) == 34f)
    check("v123 bad factor safe", cm.zoomedTilePx(64f, Float.NaN) == 64f)
    // ফোকাসের নিচের বিশ্ব-বিন্দু জুমের আগে-পরে একই থাকবে
    val cam = 18f; val focus = 700f; val old = 64f
    val newPx = cm.zoomedTilePx(old, 1.5f)
    val newCam = cm.anchoredCam(cam, focus, old, newPx)
    check("v123 focus world point fixed",
        abs((cam + focus / old) - (newCam + focus / newPx)) < 0.001f)
    val outPx = cm.zoomedTilePx(old, 0.5f)
    val outCam = cm.anchoredCam(cam, focus, old, outPx)
    check("v123 zoom-out focus fixed",
        abs((cam + focus / old) - (outCam + focus / outPx)) < 0.001f)
}

/** v1.2.3 জরুরি: সব ক্যাটাগরির বিল্ড পথ — টুল সিলেক্ট করে জায়গা
 *  দেখানোর পর 🔨 বোতাম যে preview+confirm চালায়, সেটাই এখানে
 *  প্রতিটা ক্যাটাগরির একটা করে টুলে প্রমাণিত: তৈরি হয়, খরচ কাটে। */
fun v123BuildCategoryTests() {
    fun fresh(): GameState {
        val g = GameState(); g.generate()
        g.taka = 100000; g.wood = 10000
        return g
    }
    fun spot(g: GameState) = g.tiles.flatMap { it.asList() }.first {
        (it.type == TileType.GRASS || it.type == TileType.FERTILE) && !it.tree &&
            g.buildingAt(it.x, it.y) == null && !it.flooded && it.crop < 0f }
    fun build(g: GameState, kit: Kit, x: Int, y: Int): Boolean {
        val catalog = ToolCatalog(g.works)
        val q = catalog.preview(kit, x, y)
        if (q.error != null) return false
        return catalog.confirm(q, false).success
    }
    // HOME: ঘর
    run { val g = fresh(); val s = spot(g); val t0 = g.taka
        check("v123 build HOME house", build(g, Kit.HOUSE, s.x, s.y) &&
            g.buildingAt(s.x, s.y)?.type == BuildingType.HOUSE && g.taka < t0) }
    // LAND: জমি
    run { val g = fresh(); val s = spot(g); val t0 = g.taka
        check("v123 build LAND farm", build(g, Kit.FARM, s.x, s.y) &&
            s.type == TileType.FARM && g.taka == t0 - 30) }
    // WATER: খাল (পানির পাশে)
    run { val g = fresh()
        val s = g.tiles.flatMap { it.asList() }.firstOrNull { t ->
            (t.type == TileType.GRASS || t.type == TileType.FERTILE || t.type == TileType.SAND) &&
                !t.tree && g.buildingAt(t.x, t.y) == null && !t.flooded &&
                listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1).any { (dx, dy) ->
                    val n = g.tile(t.x + dx, t.y + dy)
                    n != null && (n.type == TileType.WATER || n.type == TileType.POND) } }
        val t0 = g.taka
        check("v123 build WATER canal", s != null && build(g, Kit.CANAL, s!!.x, s.y) &&
            V12.idx(s.x, s.y) in g.v12.canals && g.taka == t0 - 100) }
    // ROAD: রাস্তা
    run { val g = fresh(); val s = spot(g); val t0 = g.taka
        check("v123 build ROAD road", build(g, Kit.ROAD, s.x, s.y) &&
            s.type == TileType.ROAD && g.taka == t0 - 10) }
    // TRADE: বাজার
    run { val g = fresh(); val s = spot(g); val t0 = g.taka
        check("v123 build TRADE market", build(g, Kit.MARKET, s.x, s.y) &&
            g.buildingAt(s.x, s.y)?.type == BuildingType.MARKET && g.taka < t0) }
    // SERVICE: স্কুল
    run { val g = fresh(); val s = spot(g); val t0 = g.taka
        check("v123 build SERVICE school", build(g, Kit.SCHOOL, s.x, s.y) &&
            g.buildingAt(s.x, s.y)?.type == BuildingType.SCHOOL && g.taka < t0) }
    // NATURE: আম গাছ
    run { val g = fresh(); val s = spot(g); val t0 = g.taka
        check("v123 build NATURE mango", build(g, Kit.MANGO, s.x, s.y) &&
            s.tree && g.taka == t0 - 35) }
    // SUPPLY: ধান প্যাক (মজুদ বাড়ে, টাকা কাটে)
    run { val g = fresh(); val s = spot(g); val t0 = g.taka
        g.buildings.add(Building(BuildingType.MARKET, s.x, s.y).apply { progress = 1f })
        val stock0 = g.economy.stock(Economy.seedPackFor(CropKind.RICE))
        check("v123 build SUPPLY seed pack", build(g, Kit.SEED_RICE, s.x, s.y) &&
            g.economy.stock(Economy.seedPackFor(CropKind.RICE)) > stock0 && g.taka < t0) }
    // ANIMAL: গোয়ালে গরু
    run { val g = fresh(); val s = spot(g)
        g.buildings.add(Building(BuildingType.BARN, s.x, s.y).apply { progress = 1f })
        val t0 = g.taka; val a0 = g.animals.size
        check("v123 build ANIMAL cow", build(g, Kit.COW, s.x, s.y) &&
            g.animals.size == a0 + 1 && g.taka < t0) }
}
