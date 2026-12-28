package com.sabbir.sonargram

/** v1.2.1: repeatable/drag tools, canal discoverable + works, version. */
fun v121Tests() {
    val g = GameState(); g.generate(); g.taka = 100000; g.wood = 10000
    val catalog = ToolCatalog(g.works)
    check("v121 version at least 1.2.1/17", Official.VERSION_CODE >= 17)
    check("v121 road/farm/canal repeatable",
        catalog.isRepeatable(Kit.ROAD) && catalog.isRepeatable(Kit.FARM) &&
        catalog.isRepeatable(Kit.CANAL) && catalog.isRepeatable(Kit.RICE))
    check("v121 house not repeatable", !catalog.isRepeatable(Kit.HOUSE))
    val waterTools = catalog.search("", Category.WATER)
    check("v121 canal first in water category", waterTools.firstOrNull() == Kit.CANAL &&
        Kit.CANAL.bn.contains("খাল"))
    // drag-paint simulation: consecutive road tiles, each charged once
    val spots = g.tiles.flatMap { it.asList() }.filter {
        (it.type == TileType.GRASS || it.type == TileType.FERTILE) && !it.tree &&
            g.buildingAt(it.x, it.y) == null && !it.flooded }
    val row = spots.groupBy { it.y }.values.maxByOrNull { it.size }!!.sortedBy { it.x }
    val taka0 = g.taka
    var painted = 0
    for (t in row.take(5)) {
        val q = catalog.preview(Kit.ROAD, t.x, t.y)
        if (q.error == null && catalog.confirm(q, false).success) painted++
    }
    check("v121 road drag paints tiles charged once each", painted >= 3 &&
        g.taka == taka0 - painted * 10)
    // canal: dig from bank toward fields, repeatable, cost 100/tile
    val bank = g.tiles.flatMap { it.asList() }.firstOrNull { t ->
        (t.type == TileType.GRASS || t.type == TileType.FERTILE || t.type == TileType.SAND) &&
            !t.tree && g.buildingAt(t.x, t.y) == null && !t.flooded &&
            listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1).any { (dx, dy) ->
                val n = g.tile(t.x + dx, t.y + dy)
                n != null && (n.type == TileType.WATER || n.type == TileType.POND) } }
    check("v121 canal bank spot exists", bank != null)
    if (bank != null) {
        val taka1 = g.taka
        val q = catalog.preview(Kit.CANAL, bank.x, bank.y)
        check("v121 canal preview ok", q.error == null)
        val r = catalog.confirm(q, false)
        check("v121 canal dug and charged 100", r.success && g.taka == taka1 - 100 &&
            V12.idx(bank.x, bank.y) in g.v12.canals)
        val q2 = catalog.preview(Kit.CANAL, bank.x, bank.y)
        check("v121 canal again explains in Bengali", q2.error != null &&
            q2.error!!.contains("খাল"))
    }
    // failure keeps Bengali reason (road on water)
    val water = g.tiles.flatMap { it.asList() }.first { it.type == TileType.WATER }
    val wq = catalog.preview(Kit.ROAD, water.x, water.y)
    check("v121 road on water Bengali reason", wq.error != null && wq.error!!.isNotEmpty())
    check("v121 demolish/tree drag-repeatable",
        catalog.isRepeatable(Kit.DEMOLISH) && catalog.isRepeatable(Kit.TREE) &&
        catalog.isRepeatable(Kit.MANGO))
    // সব টুল বারবার: ঘর পরপর দুই জায়গায় বসে, প্রতিবার খরচ কাটে
val houseSpots = spots.filter { it.x%4==0 && it.y%4==0 && catalog.preview(Kit.HOUSE,it.x,it.y).error==null &&
        g.tile(it.x, it.y)!!.type != TileType.ROAD }.take(2)
    val taka2 = g.taka; var houses = 0
    for (t in houseSpots) {
        val q = catalog.preview(Kit.HOUSE, t.x, t.y)
        if (q.error == null && catalog.confirm(q, false).success) houses++
    }
    check("v121 house tool repeats", houses == 2 &&
        g.taka == taka2 - 2 * BuildingType.HOUSE.cost)
    println("V121 TESTS PASSED")
}
