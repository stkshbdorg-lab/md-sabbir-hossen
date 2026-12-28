package com.sabbir.sonargram

/** v1.2.2: build-button logic — preview/marking builds nothing,
 *  confirm (🔨 button) builds and charges once; version. */
fun v122Tests() {
    val g = GameState(); g.generate(); g.taka = 100000; g.wood = 10000
    val catalog = ToolCatalog(g.works)
    check("v122 version current",
        Official.VERSION_NAME == "1.2.9" && Official.VERSION_CODE == 25)
    val spot = g.tiles.flatMap { it.asList() }.first {
        (it.type == TileType.GRASS || it.type == TileType.FERTILE) && !it.tree &&
            g.buildingAt(it.x, it.y) == null && !it.flooded }
    val taka0 = g.taka; val type0 = spot.type
    // জায়গা দেখানো (preview) — কিছু তৈরি হবে না, টাকা কাটবে না
    val q = catalog.preview(Kit.ROAD, spot.x, spot.y)
    check("v122 preview ok", q.error == null)
    check("v122 marking builds nothing",
        spot.type == type0 && g.taka == taka0)
    // 🔨 বিল্ড বোতাম (confirm) — তৈরি হবে, একবারই খরচ
    val r = catalog.confirm(q, false)
    check("v122 build button builds and charges once",
        r.success && spot.type == TileType.ROAD && g.taka == taka0 - 10)
    // ঘরও একই: preview-তে ভবন নয়, confirm-এ ভবন
    val spot2 = g.tiles.flatMap { it.asList() }.first {
        (it.type == TileType.GRASS || it.type == TileType.FERTILE) && !it.tree &&
            g.buildingAt(it.x, it.y) == null && !it.flooded }
    val hq = catalog.preview(Kit.HOUSE, spot2.x, spot2.y)
    check("v122 house marking builds nothing",
        hq.error == null && g.buildingAt(spot2.x, spot2.y) == null)
    val hr = catalog.confirm(hq, false)
    check("v122 house build on confirm",
        hr.success && g.buildingAt(spot2.x, spot2.y) != null)
    // ---- খাল: শৃঙ্খল, সংযোগ, সেচ, খরচ, বাংলা কারণ ----
    val cg = GameState(); cg.generate(); cg.taka = 100000
    val cc = ToolCatalog(cg.works)
    // পাড় থেকে ডাঙার দিকে একটানা ৩ টাইলের পথ খোঁজো
    var chain: List<Tile>? = null
    outer@ for (row in cg.tiles) for (t in row) {
        if (t.type != TileType.GRASS && t.type != TileType.FERTILE &&
            t.type != TileType.SAND) continue
        if (t.tree || cg.buildingAt(t.x, t.y) != null || t.flooded) continue
        val nearWater = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1).any { (dx, dy) ->
            val n = cg.tile(t.x + dx, t.y + dy)
            n != null && (n.type == TileType.WATER || n.type == TileType.POND) }
        if (!nearWater) continue
        for ((dx, dy) in listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)) {
            val tiles = (0..2).map { cg.tile(t.x + dx * it, t.y + dy * it) }
            if (tiles.all { it != null && !it.tree && !it.flooded &&
                    cg.buildingAt(it.x, it.y) == null &&
                    (it.type == TileType.GRASS || it.type == TileType.FERTILE ||
                     it.type == TileType.SAND || it.type == TileType.FARM) }) {
                chain = tiles.filterNotNull(); break@outer
            }
        }
    }
    check("v122 canal chain spot exists", chain != null)
    if (chain != null) {
        // উল্টো ক্রমে দেখালেও বিল্ডের বহু-ধাপে শৃঙ্খল যুক্ত হবে
        val takaC = cg.taka
        var pending = chain.reversed()
        var dug = 0
        while (pending.isNotEmpty()) {
            val rest = mutableListOf<Tile>(); var progressed = false
            for (t in pending) {
                val q = cc.preview(Kit.CANAL, t.x, t.y)
                if (q.error == null && cc.confirm(q, false).success) {
                    dug++; progressed = true
                } else rest.add(t)
            }
            if (!progressed) break
            pending = rest
        }
        check("v122 canal chain dug reverse order", dug == 3 && pending.isEmpty())
        check("v122 canal cost 100 per tile", cg.taka == takaC - 300)
        check("v122 canal tiles recorded", chain.all {
            V12.idx(it.x, it.y) in cg.v12.canals })
        // পাশের জমি সেচ পায় ও ফসল দ্রুত বাড়ে
        val farmTile = chain.last()
        val neighbour = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
            .mapNotNull { (dx, dy) -> cg.tile(farmTile.x + dx, farmTile.y + dy) }
            .firstOrNull { V12.idx(it.x, it.y) !in cg.v12.canals }
        check("v122 canal irrigates neighbour", neighbour != null &&
            V12.canalIrrigated(cg, neighbour))
        // সংযোগহীন জায়গায় বাংলা কারণ
        val far = cg.tiles.flatMap { it.asList() }.firstOrNull { t ->
            (t.type == TileType.GRASS || t.type == TileType.FERTILE) && !t.tree &&
                cg.buildingAt(t.x, t.y) == null &&
                listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1).none { (dx, dy) ->
                    val n = cg.tile(t.x + dx, t.y + dy)
                    n != null && (n.type == TileType.WATER || n.type == TileType.POND ||
                        V12.idx(t.x + dx, t.y + dy) in cg.v12.canals) } }
        val fq = far?.let { cc.preview(Kit.CANAL, it.x, it.y) }
        check("v122 disconnected canal Bengali reason",
            fq?.error != null && fq.error!!.contains("খাল"))
        // টাকা কম হলে বাংলা কারণ
        cg.taka = 50
        val bankTile = chain.first()
        val again = cc.preview(Kit.CANAL, bankTile.x, bankTile.y)
        check("v122 canal again explains", again.error != null)
    }
    println("V122 TESTS PASSED")
}
