package com.sabbir.sonargram

import android.content.Context
import java.io.File
import kotlin.math.abs
import org.json.JSONObject

private fun verifyWorker(label: String, ok: Boolean) = check("v126 $label",ok)
private fun GameState.complete(type: BuildingType,x: Int,y: Int) {
    buildings.add(Building(type,x,y).apply { progress = 1f })
}
private fun meadow126() = GameState().apply {
    for (row in tiles) for (t in row) { t.type = TileType.GRASS; t.height = 3f }
    complete(BuildingType.TENT,30,24)
    taka = 10000; wood = 120; rice = 30; dayFraction = .34f
    weather.kind = WeatherKind.CLEAR; weather.changeTimer = 500f
    questIndex = Story.quests.size; dialogue = "test"
}
private fun GameState.withResident() = apply {
    villagers.add(Villager(29.5f,24.5f,"ময়না",1).apply { id = 1 })
    population = 1; nextVillagerId = 2; ensureDefaultSystems()
}
private fun GameState.step(n: Int) = repeat(n) { Simulation.tick(this,.1f) }
private fun GameState.midnight() { dayFraction = .99999f; step(1) }
private fun GameState.hireWorker(role: WorkerRole): Worker {
    val before = taka
    val result = Workers.hire(this,role)
    verifyWorker("hire $role and pay only first wage",result.success && taka==before-role.wage)
    return workers.last()
}
private fun GameState.reload126() = checkNotNull(SaveManager.parseForTest(SaveManager.serialize(this)))
private fun GameState.use126(k: Kit,x: Int,y: Int) = ToolCatalog(works).run { confirm(preview(k,x,y)).success }
private fun String.bengali() = any { it in 'অ'..'৿' }

fun workersPathTests() {
    val field = meadow126()
    val farm = field.tile(36,24)!!.apply { type = TileType.FARM; crop = 1f }
    val farmer = field.hireWorker(WorkerRole.FIELD)
    val startX = farmer.x
    field.step(16)
    verifyWorker("walk before harvest",farmer.x > startX && farmer.path.isNotEmpty() && field.rice==30 &&
        EntitySystem.collect(field).any { it.kind == EntityKind.WORKER && it.anim == AnimState.WALK })
    field.step(150)
    verifyWorker("ripe rice harvested exactly once",field.rice==50 && field.harvested==1)
    verifyWorker("rice replanted for 15",farm.crop in 0f..0.99f && field.taka==9940)
    val cash = field.taka
    field.midnight()
    verifyWorker("day boundary charges once and rewards actual work",field.taka==cash-45 && farmer.skill==2)
    field.step(12)
    verifyWorker("no repeated wage",field.taka==cash-45 && Workers.payroll(field)==null && field.taka==cash-45)
    verifyWorker("dismiss in Bengali",Workers.fire(field,farmer).message.bengali() && field.workers.isEmpty())
    farm.crop=1f; field.midnight(); field.step(110)
    verifyWorker("no more work or wages",farm.crop==1f && field.harvested==1 && field.taka==cash-45)

    val crops = meadow126(); val c = crops.tile(30,23)!!.apply { type=TileType.FARM; crop=1f }
    crops.v12.tileCrop[V12.idx(30,23)] = V12Crop.ONION
    crops.v12.cropStock[V12Crop.ONION] = 1_000_000
    val cropWorker = crops.hireWorker(WorkerRole.FIELD); crops.step(60)
    verifyWorker("full crop store waits",cropWorker.task==WorkerTask.FULL && c.crop==1f && crops.harvested==0)
    crops.v12.cropStock.clear(); crops.economy.addStock(ShopItem.SEED_RICE,1); crops.step(140)
    verifyWorker("v12 harvest and pack charged once",crops.v12.stock(V12Crop.ONION)==12 &&
        crops.economy.seedUses[ShopItem.SEED_RICE]==1 && crops.taka==9955)
    c.crop=1f; crops.step(12); Simulation.applyTool(crops,Tool.HARVEST,30,23); crops.step(40)
    verifyWorker("manual harvest wins during work",crops.harvested==2 && crops.rice==50)

    val fish = meadow126(); val pond = fish.tile(33,23)!!.apply { type=TileType.POND; this.fish=1f }
    fish.economy.netUses=1; fish.fishStock=1_000_000
    val fisher = fish.hireWorker(WorkerRole.FISH); fish.step(60)
    verifyWorker("full pond store protects net and fish",fisher.task==WorkerTask.FULL && pond.fish==1f && fish.economy.netUses==1)
    fish.fishStock=0; fish.step(180)
    verifyWorker("catch from bank consumes one net",fish.fishStock>=8 && fish.fishHarvested==1 && fish.economy.netUses==0 &&
        fish.tile(fisher.x.toInt(),fisher.y.toInt())!!.type!=TileType.POND)
    verifyWorker("fry paid once, immature fish left",fish.taka==9910 && pond.fish in 0f..0.99f)

    val wood = meadow126(); val tree=wood.tile(31,23)!!.apply { this.tree=true; treeGrowth=.5f }
    wood.v12.tileTree[V12.idx(31,23)] = V12Tree.MANGO
    val cutter=wood.hireWorker(WorkerRole.WOOD); wood.step(90)
    verifyWorker("young trees stay",wood.wood==120 && tree.tree && !cutter.worked)
    tree.treeGrowth=1f; wood.wood=999999; wood.step(60)
    verifyWorker("full wood store waits",tree.treeGrowth==1f && cutter.task==WorkerTask.FULL)
    wood.wood=120; wood.step(100)
    verifyWorker("mango cut and replanted at species price",wood.wood==141 && wood.taka==9940 && tree.tree &&
        tree.treeGrowth==.08f && wood.v12.tileTree[V12.idx(31,23)]==V12Tree.MANGO)

    val livestock=meadow126(); livestock.complete(BuildingType.BARN,33,23)
    for (kind in listOf(AnimalKind.COW,AnimalKind.DUCK)) livestock.animals.add(Animal(kind,33.5f,23.5f,33,23).apply { wait=100f })
    val tender=livestock.hireWorker(WorkerRole.FARM)
    val lots=livestock.life.chain.lots; lots.getValue(Ware.WOOD).store=40.0
    livestock.step(60)
    verifyWorker("full dairy store blocks payment and collection",tender.task==WorkerTask.FULL && livestock.taka==9992 &&
        livestock.animals.all { it.collectedDay<0 })
    lots.getValue(Ware.WOOD).store=0.0; livestock.step(230)
    verifyWorker("one milk and one egg collection per day",lots.getValue(Ware.MILK).store==.6 &&
        lots.getValue(Ware.EGG).store==.8 && livestock.taka==10031 && livestock.animals.all { it.collectedDay==1 })
    Workers.fire(livestock,tender); livestock.midnight()
    verifyWorker("midnight does not duplicate worker produce or income after firing",livestock.taka==10031 &&
        lots.getValue(Ware.MILK).store<.6 && lots.getValue(Ware.EGG).store<.8)

    val market=meadow126(); market.rice=100; market.population=22
    val denied=Workers.hire(market,WorkerRole.MARKET)
    verifyWorker("requires built market",!denied.success && denied.message.bengali() && market.taka==10000)
    market.complete(BuildingType.MARKET,34,23); market.veg=9; market.v12.cropStock[V12Crop.CHILLI]=7
    val trader=market.hireWorker(WorkerRole.MARKET)
    market.step(40)
    verifyWorker("no remote sales",market.rice==100 && market.taka==9965)
    market.step(660)
    verifyWorker("market sells only excess",market.rice==44 && market.veg==4 && market.wood==120 &&
        market.v12.stock(V12Crop.CHILLI)==4 && market.taka>9965 && trader.worked)
    val saleCash=market.taka; market.step(40)
    verifyWorker("reserve is stable",saleCash==market.taka && market.rice==44)
    market.taka=Int.MAX_VALUE; market.rice=50; market.step(90)
    verifyWorker("sales safely exceed Int",market.works.wallet.balance()>Int.MAX_VALUE.toBigInteger() && market.rice==44)

    val bounded=meadow126()
    for (x in 31..38) bounded.tile(x,23)!!.type=TileType.FARM
    val sower=bounded.hireWorker(WorkerRole.FIELD); bounded.step(500)
    verifyWorker("daily seed spending stops at six plots",sower.suppliesUsed==6 && bounded.sownTiles()==6 && bounded.taka==9865)
    repeat(4) { bounded.hireWorker(WorkerRole.FIELD) }
    val duplicate=Workers.hire(bounded,WorkerRole.FIELD)
    verifyWorker("sixth worker rejected at initial cap",!duplicate.success && duplicate.message.bengali() && bounded.taka==9685 && bounded.workers.size==5)
    val fast=meadow126(); val slow=meadow126()
    for (village in listOf(fast,slow)) {
        village.tile(30,23)!!.apply { type=TileType.FARM; crop=1f }
        village.hireWorker(WorkerRole.FIELD)
    }
    fast.workers.single().skill=10
    fast.step(30); slow.step(30)
    verifyWorker("higher skill finishes sooner with standard yield",fast.harvested==1 && fast.rice==50 && slow.harvested==0)
    val jobs=meadow126(); jobs.complete(BuildingType.MARKET,32,23); jobs.taka=7
    val poor=Workers.hire(jobs,WorkerRole.FIELD)
    verifyWorker("Bengali insufficient cash reason and no charge",!poor.success && poor.message.bengali() && jobs.taka==7)
    jobs.taka=500
    for (role in WorkerRole.entries) jobs.hireWorker(role)
    verifyWorker("five jobs and first payroll",jobs.workers.size==5 && jobs.taka==357)
    jobs.midnight(); jobs.step(15)
    verifyWorker("all five pay once even idle",jobs.taka==214 && jobs.workers.all { it.lastPayDay==2 && it.skill==1 })
    val expanded=meadow126(); expanded.complete(BuildingType.MARKET,32,23)
    expanded.taka=10000
    for (role in WorkerRole.entries) repeat(5) { expanded.hireWorker(role) }
    val full=Workers.hire(expanded,WorkerRole.FIELD)
    verifyWorker("five workers available for each role",!full.success && full.message.contains("৫") &&
        expanded.workers.size==25 && WorkerRole.entries.all { role -> expanded.workers.count { it.role==role }==5 } &&
        Workers.dailyWages(expanded)==715)
    expanded.midnight(); expanded.step(15)
    verifyWorker("all 25 workers paid once even idle",expanded.taka==8570 && expanded.workers.all { it.lastPayDay==2 && it.skill==1 })
    val unpaid=meadow126(); unpaid.taka=45
    val idle=unpaid.hireWorker(WorkerRole.FIELD); unpaid.midnight()
    verifyWorker("unpaid notice",unpaid.message.contains("মজুরি") && unpaid.messageTime>0 && idle.unpaid==1)
    val idleTile=unpaid.tile(31,23)!!.apply { type=TileType.FARM; crop=1f }; unpaid.step(120)
    verifyWorker("unpaid stops",idleTile.crop==1f && unpaid.taka==0 && idle.task==WorkerTask.UNPAID)
    unpaid.midnight()
    verifyWorker("quit on second missed day",unpaid.workers.isEmpty() && unpaid.taka==0 && unpaid.message.contains("চলে"))
    val resume=meadow126(); val back=resume.hireWorker(WorkerRole.FIELD); resume.taka=0; resume.midnight()
    resume.taka=100; resume.midnight()
    verifyWorker("paid again after grace",back.unpaid==0 && resume.taka==55 && resume.workers.size==1)
    workerSaves126()
    waterRoutes126()
}

private fun workerSaves126() {
    val transit=meadow126().withResident()
    transit.tile(45,23)!!.apply { type=TileType.FARM; crop=1f }
    val moving=transit.hireWorker(WorkerRole.FIELD); transit.step(24)
    val onRoad=transit.reload126(); val walker=onRoad.workers.single()
    verifyWorker("walking save rebuilds the route",moving.path.isNotEmpty() && walker.path.isNotEmpty() &&
        walker.x==moving.x && walker.site==moving.site && onRoad.harvested==0)
    onRoad.step(220)
    verifyWorker("saved route completes once",onRoad.harvested==1 && onRoad.rice==50)
    onRoad.taka=0; onRoad.midnight()
    val strike=onRoad.reload126()
    verifyWorker("unpaid day survives save",strike.workers.single().unpaid==1 && strike.workers.single().task==WorkerTask.UNPAID)
    strike.midnight()
    verifyWorker("quit after reload",strike.workers.isEmpty())
    val g=meadow126().withResident()
    val a=Animal(AnimalKind.DUCK,30.5f,23.5f,30,23); a.wait=100f; g.animals.add(a)
    val old=JSONObject(SaveManager.serialize(g))
    old.remove("workers"); old.getJSONArray("animals").getJSONObject(0).remove("collectedDay")
    val restored=SaveManager.parseForTest(old.toString())!!
    verifyWorker("v1.2.5 without worker or collection fields",restored.workers.isEmpty() && restored.taka==10000 &&
        restored.villagers.single().name=="ময়না" && restored.animals.single().collectedDay== -1)
    val w=g.hireWorker(WorkerRole.FIELD)
    val t=g.tile(31,23)!!.apply { type=TileType.FARM; crop=1f }
    g.step(72); g.midnight(); g.step(15)
    val earlierEggs=g.life.chain.lots.getValue(Ware.EGG).store
    val barnhand=g.hireWorker(WorkerRole.FARM); g.step(80)
    verifyWorker("on-map Bengali worker inspection",Inspector.worker(g,w).lines.any { it.contains("দক্ষতা") } &&
        Inspector.describe(g,barnhand.x.toInt(),barnhand.y.toInt())!!.title.bengali())
    g.settings.language=Lang.EN
    val info=Inspector.worker(g,w)
    verifyWorker("English description covers status, wage, days and skill",info.title.contains("Rupa") &&
        info.lines.first().contains("45") && info.lines.first().contains("day 2") &&
        info.lines.any { it.contains("Skill 2") } && info.lines.last()==w.status(g))
    t.crop=1f; g.step(38)
    val saved=g.reload126(); val wf=saved.workers.first()
    verifyWorker("worker round trip",wf.name==w.name && wf.role==WorkerRole.FIELD && wf.skill==2 && wf.wage==45 &&
        wf.x==w.x && wf.y==w.y && wf.task==w.task && wf.effort==w.effort && wf.lastPayDay==g.dayAbs())
    verifyWorker("collection survives load",saved.animals.single().collectedDay==g.dayAbs() &&
        saved.life.chain.lots.getValue(Ware.EGG).store==earlierEggs+.8)
    val oldCash=saved.taka; saved.step(3)
    verifyWorker("reload cannot pull a second wage or animal payout",saved.taka==oldCash &&
        saved.life.chain.lots.getValue(Ware.EGG).store==earlierEggs+.8)
    val map=Maps.CATALOG[1].id; g.ownedMaps.add(map)
    val other=Simulation.switchMap(g,map)!!
    verifyWorker("roster is map local",other.workers.isEmpty())
    other.hireWorker(WorkerRole.WOOD)
    val exported=SaveManager.exportText(other)
    val ctx=object: Context() { override val filesDir=File(super.filesDir,"workers126") }
    try {
        val imported=SaveManager.importText(ctx,exported)!!
        verifyWorker("export/import and disk reload retain both rosters",imported.workers.single().role==WorkerRole.WOOD &&
            SaveManager.load(ctx)!!.otherVillages.getValue(g.mapId).workers.size==2)
        verifyWorker("return to village",Simulation.switchMap(imported,g.mapId)!!.workers.first().skill==2)
        val corrupt=JSONObject(exported)
        corrupt.getJSONArray("workers").getJSONObject(0).put("wage",-2)
        verifyWorker("bad active record cannot overwrite disk",SaveManager.importText(ctx,corrupt.toString())==null &&
            SaveManager.load(ctx)!!.workers.single().wage==25)
        val badMap=JSONObject(exported)
        badMap.getJSONObject("maps").getJSONObject(g.mapId).getJSONArray("workers").getJSONObject(0).put("role","UNKNOWN")
        val safe=SaveManager.parseForTest(badMap.toString())!!.reload126()
        verifyWorker("inactive broken worker preserved and blocked",safe.brokenVillages[g.mapId]?.contains("UNKNOWN")==true &&
            Simulation.switchMap(safe,g.mapId)==null && safe.workers.single().role==WorkerRole.WOOD)
        verifyWorker("malformed roster rejected",SaveManager.parseForTest(JSONObject(exported).put("workers",42).toString())==null)
    } finally { ctx.filesDir.deleteRecursively() }
}

private fun waterRoutes126() {
    val g=meadow126().apply { buildings.clear(); complete(BuildingType.TENT,27,25); taka=25000 }.withResident()
    val v=g.villagers.single(); v.job="কৃষক"; v.speed=1.2f
    val child=Villager(29.5f,22.5f,"শিশু",4).apply { age=8; id=2 }; g.villagers.add(child)
    val guest=Guest(29.5f,22.5f,"মেহমান",2,GuestKind.TRADER,3,v.familyId); g.guests.add(guest)
    val a=Animal(AnimalKind.GOAT,29.5f,25.5f,37,25); g.animals.add(a)
    g.complete(BuildingType.BARN,37,25); g.complete(BuildingType.MARKET,40,24); g.complete(BuildingType.SCHOOL,36,18)
    val farm=g.tile(37,23)!!.apply { type=TileType.FARM; crop=1f }
    g.tile(32,0)!!.type=TileType.WATER
    for (y in 1 until GameState.H) V12.digCanal(g,32,y)
    verifyWorker("connected canal dug down the whole map",g.v12.canals.size==GameState.H-1 && g.tile(32,24)!!.type==TileType.GRASS)
    val worker=g.hireWorker(WorkerRole.FIELD)
    verifyWorker("Dijkstra and home cannot cross trench",Simulation.findPath(g,29,24,35,24).isEmpty() &&
        V12.pathHome(g,29,24,36,24).isEmpty() && !Simulation.walkable(g,32,23))
    VillageBrain(g,g.works).decideNext()
    verifyWorker("brain cannot select unreachable plot",v.destX<32 && v.path.none { it.first==32 })
    var stayed=true
    repeat(720) { i ->
        if (i==320) g.dayFraction=.84f
        if (i==500) { g.weather.kind=WeatherKind.STORM; g.weather.rainIntensity=1f }
        Simulation.tick(g,.1f)
        for (person in listOf(v,child,guest,worker)) if (person.x>=32 || person.path.any { it.first>=32 }) stayed=false
        if (a.x>=32 || a.path.any { it.first>=32 }) stayed=false
    }
    verifyWorker("720 routine, school, guest, grazing, shelter and worker ticks stay ashore",stayed && farm.crop==1f)
    verifyWorker("no route status",worker.task==WorkerTask.BLOCKED)
    verifyWorker("canal bridge tool",g.use126(Kit.BRIDGE,32,24) && g.works.at(g.tile(32,24)!!)==VillageWorks.Job.BRIDGE)
    fun viaBridge(path: List<Pair<Int,Int>>) = path.filter { it.first==32 }==listOf(32 to 24)
    verifyWorker("only bridge in both routes",viaBridge(Simulation.findPath(g,29,24,35,24)) && viaBridge(V12.pathHome(g,29,24,37,25)))
    val restored=g.reload126()
    verifyWorker("bridge and canal overlay survive together",restored.v12.canals.size==GameState.H-1 && viaBridge(Simulation.findPath(restored,29,24,35,24)))
    var animalCross=false; var workerCross=false; var dry=true; var occupiedRefused=false
    // Keep the return-home schedule fixed so a wandering visitor cannot
    // occupy the deck just as the second (unoccupied) removal is tested.
    repeat(320) {
        g.dayFraction=.95f
        Simulation.tick(g,.1f)
        if (!occupiedRefused && worker.x.toInt()==32) occupiedRefused = !g.use126(Kit.REMOVE,32,24)
        if (a.x.toInt()==32) { animalCross=true; if (a.y.toInt()!=24) dry=false }
        if (worker.x.toInt()==32) { workerCross=true; if (worker.y.toInt()!=24) dry=false }
    }
    verifyWorker("live animal and worker take bridge",animalCross && workerCross && dry && a.x>32 && worker.x>32 && g.harvested==1)
    verifyWorker("occupied bridge refuses removal",occupiedRefused)
    verifyWorker("remove only deck, leave irrigation canal",g.use126(Kit.REMOVE,32,24) && !Simulation.walkable(g,32,24) && g.v12.canals.size==GameState.H-1)
    g.step(100)
    verifyWorker("demolition leaves opposite bank isolated",worker.x>32 && a.x>32)

    val diverge=meadow126().withResident()
    val lead=diverge.villagers.single()
    lead.path.add(30 to 24)
    diverge.tile(29,25)!!.type=TileType.POND
    diverge.tile(30,25)!!.type=TileType.POND
    repeat(9) { diverge.villagers.add(Villager(29.5f,24.25f,"ভিড়",it)) }
    Simulation.followPath(diverge,lead,2f)
    verifyWorker("crowd steering constrained to dry corridor",lead.y.toInt()==24 && lead.x.toInt()==30)
    lead.path.clear(); lead.path.add(31 to 24)
    diverge.v12.canals.add(V12.idx(31,24))
    Simulation.followPath(diverge,lead,2f)
    verifyWorker("stale footpath cancels before canal",lead.path.isEmpty() && lead.x<31)

    val river=meadow126()
    for (y in 0 until GameState.H) river.tile(31,y)!!.type=if (y%2==0) TileType.WATER else TileType.POND
    verifyWorker("river and pond block normal and animal home paths",Simulation.findPath(river,29,23,34,23).isEmpty() &&
        V12.pathHome(river,29,23,34,23).isEmpty())
    river.tile(31,10)!!.type=TileType.GRASS; river.complete(BuildingType.EMBANK,31,10)
    val around=Simulation.findPath(river,29,23,34,23)
    verifyWorker("detour via completed embankment only",31 to 10 in around && around.none { (x,y) ->
        river.tile(x,y)!!.type in listOf(TileType.WATER,TileType.POND) })

    val dig=meadow126().withResident(); val person=dig.villagers.single()
    val cow=Animal(AnimalKind.COW,29.5f,24.5f,40,24); dig.animals.add(cow)
    val fisher=dig.hireWorker(WorkerRole.FISH); fisher.x=29.5f; fisher.y=24.5f
    dig.tile(29,25)!!.type=TileType.POND
    V12.digCanal(dig,29,24)
    fun escaped(x: Float,y: Float) = abs(x-29.5f)+abs(y-24.5f)==1f && y!=25.5f
    verifyWorker("dig under resident, worker and animal immediately relocates",escaped(person.x,person.y) &&
        escaped(cow.x,cow.y) && escaped(fisher.x,fisher.y))
    person.x=29.5f; person.y=24.5f; cow.x=29.5f; cow.y=24.5f
    val legacy=JSONObject(SaveManager.serialize(dig)); legacy.remove("workers")
    val fixed=SaveManager.parseForTest(legacy.toString())!!
    verifyWorker("old save rescue reads canals before placement",fixed.villagers.single().run { escaped(x,y) } &&
        fixed.animals.single().run { escaped(x,y) })
    val flood=meadow126().withResident(); val low=flood.tile(29,24)!!; low.height=.1f
    flood.tile(29,25)!!.type=TileType.WATER; flood.waterLevel=.3f
    val goat=Animal(AnimalKind.GOAT,29.5f,24.5f,29,24); goat.wait=10f; flood.animals.add(goat)
    flood.step(1)
    verifyWorker("even shallow rising flood evacuates waiting agents",low.flooded && low.floodDepth<.7f &&
        !flood.tile(goat.x.toInt(),goat.y.toInt())!!.flooded && flood.villagers.none { flood.tile(it.x.toInt(),it.y.toInt())!!.flooded })
}
