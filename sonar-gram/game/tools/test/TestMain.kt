package com.sabbir.sonargram
fun check(name: String, cond: Boolean) { println((if (cond) "PASS " else "FAIL ") + name); if (!cond) kotlin.system.exitProcess(1) }
fun main() {
    val g = GameState(); g.generate()
    val land = g.tiles.flatMap { it.asList() }.count { it.type != TileType.WATER }
    val pond = g.tiles.flatMap { it.asList() }.count { it.type == TileType.POND }
    println("land=$land pond=$pond villagers=${g.villagers.size} buildings=${g.buildings.size}")
    check("map is 128x96", GameState.W == 128 && GameState.H == 96)
    check("island land tiles > 900", land > 900)
    check("pond exists", pond > 5)
    check("starter tents", g.countBuilt(BuildingType.TENT) == 3)
    // find grass tiles for houses
    val grass = g.tiles.flatMap { it.asList() }.filter {
        (it.type == TileType.GRASS || it.type == TileType.FERTILE) && !it.tree && it.x%6==0 && it.y%6==0 && Kit.MARKET.footprint.problem(g,it.x,it.y)==null }
    val taka0 = g.taka
    repeat(3) { i -> Simulation.applyTool(g, Tool.HOUSE, grass[i].x, grass[i].y) }
    check("3 houses placed, taka deducted", g.buildings.count { it.type == BuildingType.HOUSE } == 3 && g.taka == taka0 - 360)
    // construction completes over time
    repeat(60) { Simulation.tick(g, 0.5f) }
    check("houses built after time", g.countBuilt(BuildingType.HOUSE) == 3)
    check("quest 1 done -> index>=1", g.questIndex >= 1)
    // farm cycle
    val farmSpots = g.tiles.flatMap { it.asList() }.filter {
        (it.type == TileType.GRASS || it.type == TileType.FERTILE) && !it.tree && it.x%6==0 && it.y%6==0 && Kit.MARKET.footprint.problem(g,it.x,it.y)==null }
    repeat(4) { i ->
        Simulation.applyTool(g, Tool.FARM, farmSpots[i].x, farmSpots[i].y)
        Simulation.applyTool(g, Tool.SEED, farmSpots[i].x, farmSpots[i].y)
    }
    check("4 sown", g.sownTiles() == 4)
    var guard = 0
    while (g.ripeTiles() < 4 && guard++ < 4000) Simulation.tick(g, 0.5f)
    println("ticks to ripe=$guard day=${g.day} month=${g.month}")
    check("crops ripen", g.ripeTiles() == 4)
    val rice0 = g.rice
    repeat(2) { i -> Simulation.applyTool(g, Tool.HARVEST, farmSpots[i].x, farmSpots[i].y) }
    check("harvest adds rice", g.rice > rice0 && g.harvested == 2)
    // SELECT tap on a ripe crop harvests directly (no tool switch)
    val rice1 = g.rice
    val selMsg = Simulation.applyTool(g, Tool.SELECT, farmSpots[2].x, farmSpots[2].y)
    println("select-harvest msg=$selMsg rice $rice1->${g.rice} harvested=${g.harvested}")
    check("SELECT tap harvests ripe crop", g.rice > rice1 && g.harvested == 3 &&
        g.tile(farmSpots[2].x, farmSpots[2].y)!!.crop == -1f)
    // SELECT tap on unripe crop reports progress and harvests nothing
    Simulation.applyTool(g, Tool.SEED, farmSpots[2].x, farmSpots[2].y)
    g.tile(farmSpots[2].x, farmSpots[2].y)!!.crop = 0.5f
    val rice2 = g.rice
    val unripeMsg = Simulation.applyTool(g, Tool.SELECT, farmSpots[2].x, farmSpots[2].y)
    println("select-unripe msg=$unripeMsg")
    check("SELECT tap on unripe shows 50% and keeps crop", g.rice == rice2 && g.harvested == 3 &&
        g.tile(farmSpots[2].x, farmSpots[2].y)!!.crop == 0.5f &&
        unripeMsg != null && unripeMsg.contains("৫০%"))
    // market + school + mosque
    val spots = g.tiles.flatMap { it.asList() }.filter {
        (it.type == TileType.GRASS || it.type == TileType.FERTILE) && !it.tree && it.x%6==0 && it.y%6==0 && Kit.MARKET.footprint.problem(g,it.x,it.y)==null }
    g.taka += 5000; g.wood += 500
    Simulation.applyTool(g, Tool.MARKET, spots[0].x, spots[0].y)
    Simulation.applyTool(g, Tool.SCHOOL, spots[1].x, spots[1].y)
    Simulation.applyTool(g, Tool.MOSQUE, spots[2].x, spots[2].y)
    repeat(80) { Simulation.tick(g, 0.5f) }
    check("market/school/mosque built", g.countBuilt(BuildingType.MARKET) == 1 &&
        g.countBuilt(BuildingType.SCHOOL) == 1 && g.countBuilt(BuildingType.MOSQUE) == 1)
    println("questIndex=${g.questIndex}")
    check("quests progressed to >=4", g.questIndex >= 4)
    // pathfinding across island
    val path = Simulation.findPath(g, 56, 48, 72, 48)
    println("path 56,48->72,48 length=${path.size}")
    check("path found", path.isNotEmpty())
    // Observe a clear workday. Comparing only the endpoints misses round trips
    // and random storms can legitimately keep the whole village indoors.
    g.dayFraction = 7f / 24f
    g.weather.kind = WeatherKind.CLEAR
    g.weather.rainIntensity = 0f
    g.weather.changeTimer = 51f
    val before = g.villagers.associate { it.id to (it.x to it.y) }
    val walkers = mutableSetOf<Int>()
    var inWater = 0
    repeat(200) {
        Simulation.tick(g, 0.25f)
        for (v in g.villagers) {
            val b = before[v.id] ?: continue
            if (kotlin.math.abs(v.x - b.first) + kotlin.math.abs(v.y - b.second) > 0.5f) walkers.add(v.id)
            if (g.tile(v.x.toInt(), v.y.toInt())?.type == TileType.WATER) inWater++
        }
    }
    val moved = walkers.size
    println("villagers moved=$moved/${g.villagers.size} inWater=$inWater pop=${g.population}")
    check("villagers move", moved >= 3)
    check("no villager in water", inWater == 0)
    // demolish + tree chop
    val tree = g.tiles.flatMap { it.asList() }.firstOrNull { it.tree }
    if (tree != null) { val w0 = g.wood; Simulation.applyTool(g, Tool.DEMOLISH, tree.x, tree.y)
        check("tree chop gives wood", g.wood == w0 + 25) }
    // monsoon flooding
    g.month = 2; repeat(600) { Simulation.tick(g, 0.5f) }
    val flooded = g.tiles.flatMap { it.asList() }.count { it.flooded }
    println("monsoon rain=${g.rain} waterLevel=${g.waterLevel} flooded=$flooded")
    check("monsoon rain + flooding", g.rain > 0.4f && flooded > 0)
    // ---------- v0.2.0: migration, tool audit, new features ----------
    fun fresh(): GameState { val s = GameState(); s.generate(); s.taka = 100000; s.wood = 10000; return s }
    fun freeSpots(s: GameState) = s.tiles.flatMap { it.asList() }.filter {
        (it.type == TileType.GRASS || it.type == TileType.FERTILE) && !it.tree && it.x%6==0 && it.y%6==0 && Kit.MARKET.footprint.problem(s,it.x,it.y)==null }
    fun nextDay(s: GameState) { s.dayFraction = 0.999f; Simulation.tick(s, 1.5f) }

    // old-save migration: 40x30 village centred on 128x96 char
    val mig = GameState()
    val oldTiles = List(40 * 30) { i ->
        if (i == 5 * 40 + 5) GameState.OldTile(TileType.FARM, 0.5f, false, 0, 2f)
        else GameState.OldTile(TileType.GRASS, -1f, false, 0, 2f)
    }
    mig.loadOldMap(40, 30, oldTiles)
    val migTile = mig.tile(34,28)!!
    check("migration centres old village, crop preserved", mig.migrated &&
        migTile.type == TileType.FARM && migTile.crop == 0.5f && mig.buildings.isEmpty())

    // tool audit: every failure explains itself, nothing silently fails
    val a = fresh()
    val water = a.tiles.flatMap { it.asList() }.first { it.type == TileType.WATER }
    val grassT = freeSpots(a).first()
    val roadT = a.tiles.flatMap { it.asList() }.first { it.type == TileType.ROAD }
    val treeT = a.tiles.flatMap { it.asList() }.first { it.tree }
    check("audit: house on water explains", Simulation.applyTool(a, Tool.HOUSE, water.x, water.y) != null)
    check("audit: road on water explains", Simulation.applyTool(a, Tool.ROAD, water.x, water.y) != null)
    check("audit: farm on road explains", Simulation.applyTool(a, Tool.FARM, roadT.x, roadT.y) != null)
    check("audit: seed/veg/mustard on grass explains",
        Simulation.applyTool(a, Tool.SEED, grassT.x, grassT.y) != null &&
        Simulation.applyTool(a, Tool.VEG, grassT.x, grassT.y) != null &&
        Simulation.applyTool(a, Tool.MUSTARD, grassT.x, grassT.y) != null)
    check("audit: harvest/demolish/pond-fish on grass explains",
        Simulation.applyTool(a, Tool.HARVEST, grassT.x, grassT.y) != null &&
        Simulation.applyTool(a, Tool.DEMOLISH, grassT.x, grassT.y) != null &&
        Simulation.applyTool(a, Tool.POND_FISH, grassT.x, grassT.y) != null)
    check("audit: barn on water explains", Simulation.applyTool(a, Tool.BARN, water.x, water.y) != null)
    check("audit: out of bounds explains", Simulation.applyTool(a, Tool.SELECT, -1, -1) != null)
    check("audit: select tree tells which tool", Simulation.applyTool(a, Tool.SELECT, treeT.x, treeT.y)!!.contains("ভাঙা"))
    check("audit: select grass suggests tools", Simulation.applyTool(a, Tool.SELECT, grassT.x, grassT.y)!!.contains("টুল"))
    val broke = fresh(); broke.taka = 0
    check("audit: insufficient taka explains", Simulation.applyTool(broke, Tool.HOUSE, freeSpots(broke)[0].x, freeSpots(broke)[0].y)!!.contains("টাকা কম"))
    val nowood = fresh(); nowood.wood = 0
    check("audit: insufficient wood explains", Simulation.applyTool(nowood, Tool.HOUSE, freeSpots(nowood)[0].x, freeSpots(nowood)[0].y)!!.contains("কাঠ কম"))
    // road must not silently destroy a ripe crop
    val rf = freeSpots(a)[1]
    Simulation.applyTool(a, Tool.FARM, rf.x, rf.y); Simulation.applyTool(a, Tool.SEED, rf.x, rf.y)
    a.tile(rf.x, rf.y)!!.crop = 1f
    check("audit: road on ripe farm blocked, crop intact",
        Simulation.applyTool(a, Tool.ROAD, rf.x, rf.y) != null && a.tile(rf.x, rf.y)!!.crop == 1f)
    check("audit: embank on farm explains", Simulation.applyTool(a, Tool.EMBANK, rf.x, rf.y) != null)
    // SELECT on empty farm sows rice directly
    val ef = freeSpots(a)[2]
    Simulation.applyTool(a, Tool.FARM, ef.x, ef.y)
    val takaBeforeSow = a.taka
    Simulation.applyTool(a, Tool.SELECT, ef.x, ef.y)
    check("select empty farm sows rice", a.tile(ef.x, ef.y)!!.crop == 0f &&
        a.tile(ef.x, ef.y)!!.cropKind == CropKind.RICE && a.taka == takaBeforeSow - 15)

    // crop variety: veg + mustard sow and harvest via SELECT
    val vf = freeSpots(a)[3]; Simulation.applyTool(a, Tool.FARM, vf.x, vf.y)
    Simulation.applyTool(a, Tool.VEG, vf.x, vf.y); a.tile(vf.x, vf.y)!!.crop = 1f
    Simulation.applyTool(a, Tool.SELECT, vf.x, vf.y)
    check("veg harvest adds veg", a.veg > 0)
    Simulation.applyTool(a, Tool.MUSTARD, vf.x, vf.y); a.tile(vf.x, vf.y)!!.crop = 1f
    Simulation.applyTool(a, Tool.SELECT, vf.x, vf.y)
    check("mustard harvest adds mustard", a.mustard > 0)

    // fish: stock via SELECT on pond, harvest when grown
    val pondT = a.tiles.flatMap { it.asList() }.first { it.type == TileType.POND }
    val takaBeforeFish = a.taka
    Simulation.applyTool(a, Tool.SELECT, pondT.x, pondT.y)
    check("select pond stocks fingerlings", a.tile(pondT.x, pondT.y)!!.fish == 0f && a.taka == takaBeforeFish - 60)
    a.tile(pondT.x, pondT.y)!!.fish = 1f
    Simulation.applyTool(a, Tool.SELECT, pondT.x, pondT.y)
    check("select ripe pond harvests fish", a.fishStock == 8 && a.fishHarvested == 1 &&
        a.tile(pondT.x, pondT.y)!!.fish == -1f)

    // new buildings: all place successfully; ghat needs water beside it
    val b = fresh(); val bs = freeSpots(b)
    Simulation.applyTool(b, Tool.TUBEWELL, bs[0].x, bs[0].y)
    Simulation.applyTool(b, Tool.WAREHOUSE, bs[1].x, bs[1].y)
    Simulation.applyTool(b, Tool.TEASTALL, bs[2].x, bs[2].y)
    Simulation.applyTool(b, Tool.BARN, bs[3].x, bs[3].y)
    check("new buildings placed", b.buildings.count { it.type == BuildingType.TUBEWELL } == 1 &&
        b.buildings.count { it.type == BuildingType.WAREHOUSE } == 1 &&
        b.buildings.count { it.type == BuildingType.TEASTALL } == 1 &&
        b.buildings.count { it.type == BuildingType.BARN } == 1)
    val inland = freeSpots(b).first { s -> listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
        .none { (dx, dy) -> b.tile(s.x + dx, s.y + dy)?.type == TileType.WATER } }
    check("ghat inland explains", Simulation.applyTool(b, Tool.GHAT, inland.x, inland.y)!!.contains("কিনারে"))
    val shore = b.tiles.flatMap { it.asList() }.first { s ->
        (s.type == TileType.SAND || s.type == TileType.GRASS) && !s.tree && b.buildingAt(s.x, s.y) == null &&
        listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1).any { (dx, dy) -> b.tile(s.x + dx, s.y + dy)?.type == TileType.WATER } }
    Simulation.applyTool(b, Tool.GHAT, shore.x, shore.y)
    check("ghat on shore placed", b.buildings.count { it.type == BuildingType.GHAT } == 1)

    // barn: panel buys chosen kinds (v1.0.2); SELECT tap never buys
    val barn = b.buildings.first { it.type == BuildingType.BARN }; barn.progress = 1f
    val takaBeforeAnimal = b.taka
    Simulation.applyTool(b, Tool.SELECT, barn.x, barn.y)
    check("select barn does not buy", b.animals.isEmpty() && b.taka == takaBeforeAnimal)
    Simulation.buyAnimalKind(b, barn, AnimalKind.COW)
    check("panel buys cow", b.animals.size == 1 && b.animals[0].kind == AnimalKind.COW &&
        b.taka == takaBeforeAnimal - 400)
    Simulation.buyAnimalKind(b, barn, AnimalKind.GOAT)
    Simulation.buyAnimalKind(b, barn, AnimalKind.DUCK)
    check("panel goat+duck chosen", b.animals.size == 3 &&
        b.animals[1].kind == AnimalKind.GOAT && b.animals[2].kind == AnimalKind.DUCK)
    // A clear daytime path isolates grazing from the separate return-in-rain tests.
    b.dayFraction=.4f; b.weather.kind=WeatherKind.CLEAR; b.weather.changeTimer=60f
    for (dx in 1..2) b.tile(barn.x-dx,barn.y)!!.apply {
        type=TileType.GRASS; height=3f; this.tree=false
    }
    val ax0 = b.animals[0].x; b.animals[0].wait = 0f
    b.animals[0].tx = ax0 - 2f; b.animals[0].ty = b.animals[0].y
    repeat(20) { Simulation.tick(b, 0.25f) }
    check("animals wander", kotlin.math.abs(b.animals[0].x - ax0) > 0.3f)
    b.buildings.forEach { it.progress = 1f }
    val takaBeforeDay = b.taka; nextDay(b)
    check("daily income from animals/tea/ghat", b.taka > takaBeforeDay)

    // embankment protects nearby low land from flooding
    val e = fresh()
    val lowTiles = e.tiles.flatMap { it.asList() }.filter {
        (it.type == TileType.SAND || it.type == TileType.GRASS) && !it.tree &&
e.buildingAt(it.x,it.y)==null && it.height in 0.1f..0.5f && listOf(1 to 0,-1 to 0,0 to 1,0 to -1).any { (x,y)->e.tile(it.x+x,it.y+y)?.type==TileType.WATER } }
    val embSpot = lowTiles.first()
    Simulation.applyTool(e, Tool.EMBANK, embSpot.x, embSpot.y)
    e.buildings.first { it.type == BuildingType.EMBANK }.progress = 1f
    val farLow = lowTiles.first { kotlin.math.abs(it.x - embSpot.x) > 6 || kotlin.math.abs(it.y - embSpot.y) > 6 }
    e.month = 2; e.waterLevel = 0.85f; Simulation.tick(e, 0.1f)
    check("embank protects nearby, far low land floods",
        !e.tile(embSpot.x, embSpot.y)!!.flooded && e.tile(farLow.x, farLow.y)!!.flooded)

    // market prices fluctuate within bounds
    val p = fresh(); p.day = 1; p.month = 0; Simulation.updatePrices(p)
    val prices1 = listOf(p.ricePrice, p.vegPrice, p.mustardPrice, p.fishPrice)
    p.day = 12; Simulation.updatePrices(p)
    val prices2 = listOf(p.ricePrice, p.vegPrice, p.mustardPrice, p.fishPrice)
    check("prices fluctuate and stay sane", prices1 != prices2 &&
        prices2.all { it in 20..200 })

    // warehouse prevents rice spoilage
    val w1 = fresh(); w1.rice = 200; nextDay(w1)
    check("rice spoils without warehouse", w1.rice == 195)
    val w2 = fresh(); w2.rice = 200
    val wspot = freeSpots(w2)[0]
    Simulation.applyTool(w2, Tool.WAREHOUSE, wspot.x, wspot.y)
    w2.buildings.first { it.type == BuildingType.WAREHOUSE }.progress = 1f
    nextDay(w2)
    check("warehouse keeps rice safe", w2.rice == 198)

    // events: mela income + flood warning
    val m = fresh(); m.rice = 20; m.month = 0; m.day = 14
    val mspot = freeSpots(m)[0]
    Simulation.applyTool(m, Tool.MARKET, mspot.x, mspot.y)
    m.buildings.first { it.type == BuildingType.MARKET }.progress = 1f
    val takaBeforeMela = m.taka; nextDay(m)
    check("mela day income", m.day == 15 && m.taka == takaBeforeMela + 200 + m.population * 5)
    m.month = 1; m.day = 19; nextDay(m)
    check("flood warning before monsoon", m.message.contains("বর্ষা"))

    // boat sails around the char
    val bt = fresh(); val angle0 = bt.boatAngle
    repeat(10) { Simulation.tick(bt, 0.5f) }
    val (bx, by) = Simulation.boatPos(bt)
    check("boat moves on river", bt.boatAngle != angle0 && bx in 0f..128f && by in 0f..96f)

    // needs/complaints and happiness respond to facilities
    val n = fresh(); Simulation.refreshNeeds(n)
    check("complaint when facilities missing", n.complaint.isNotEmpty())
    val ns = freeSpots(n)
    listOf(Tool.HOUSE, Tool.HOUSE, Tool.HOUSE, Tool.TUBEWELL, Tool.MARKET,
        Tool.SCHOOL, Tool.MOSQUE, Tool.TEASTALL).forEachIndexed { i, tool ->
        Simulation.applyTool(n, tool, ns[i].x, ns[i].y)
    }
    n.buildings.forEach { it.progress = 1f }; n.rice = 100
    Simulation.refreshNeeds(n)
    check("happy village, no complaint", n.complaint.isEmpty() && n.happiness >= 70)

    // story expanded, progress text for every quest
    check("story has 12 quests with progress", Story.quests.size == 12 &&
        Story.quests.indices.all { Story.questProgress(n, it).isNotEmpty() })
    saveTests()
    guardTests()
    v023Tests()
    v024Tests()
    v024bTests()
    v4EngineTests()
    livingNatureTests()
    economyStoryTests()
    officialTests()
    v102Tests()
    v11Tests()
    v121Tests()
    v122Tests()
    v123Tests()
    v123BuildCategoryTests()
    v127Tests()
    v128Tests()
    auditTests()
    audit2Tests()
    toolMatrixTests()
    tokenRewardsTests()
    promoHudSaveTests()
    workersPathTests()
    canalTradeTests()
    haatWarehouseTests()
    ruralTests()
    v129Tests()
    println("ALL TESTS PASSED")
}
