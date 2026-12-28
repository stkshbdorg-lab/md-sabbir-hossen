package com.sabbir.sonargram

import android.graphics.Canvas
import kotlin.random.Random
import org.json.JSONObject

private fun GameState.addPlace(t:BuildingType,x:Int=11,y:Int=10)=Building(t,x,y).also { it.progress=1f; buildings.add(it) }
private fun hamlet(hour:Float=10f,job:String="কৃষক",age:Int=28)=GameState().apply {
    for(row in tiles) for(t in row) { t.type=TileType.GRASS; t.height=3f }
    addPlace(BuildingType.TENT,5,10)
    villagers.add(Villager(5.5f,10.5f,"কামাল",4).apply { id=1; speed=1f; this.age=age; this.job=job })
    population=1; nextVillagerId=2; ensureDefaultSystems()
    villagers[0].job=job; villagers[0].age=age
    questIndex=Story.quests.size; dialogue="test"; level=6; month=0; day=1; dayFraction=hour/24
    weather.kind=WeatherKind.CLEAR; weather.changeTimer=500f; wood=600; taka=8000; rice=30
}
private fun GameState.resumeRural()=checkNotNull(SaveManager.parseForTest(SaveManager.serialize(this)))
private fun GameState.construct(k:Kit) {
    val b=BuildingType.valueOf(k.name)
    val panel=VillagePanels(works); val marks=BuildMarks(); panel.select(k); panel.draw(Canvas(1280,720),1f,.1f)
    val before=taka; val timber=wood
    panel.toggleMark(marks,11 to 10)
    fun build()=marks.build(k) { x,y -> panel.paintAt(x,y) }
    check("$k ghost with exact cost",taka==before && wood==timber && buildingAt(11,10)==null &&
        bn(b.cost) in panel.costAt(11,10) && bn(b.wood) in panel.costAt(11,10))
    taka=1; val fail=build()
    check("$k insufficient cash no debit",fail.done==0 && "টাকা" in fail.failure && taka==1 && wood==timber)
    taka=before
    check("$k hammer once",build().done==1 && build().done==0 && taka==before-b.cost && wood==timber-b.wood)
    Simulation.tick(this,20f)
    check("$k built and inspectable",countBuilt(b)==1 && Inspector.describe(this,11,10)!!.canUpgrade)
}
private fun GameState.observe(n:Int=300,worker:Boolean=false):Set<Scene> {
    val result=linkedSetOf<Scene>()
    repeat(n) {
        Simulation.tick(this,.1f)
        val v=if(worker) workers.single() else villagers[0]
        result+=v.scene
        require(Land.safe(this,tile(v.x.toInt(),v.y.toInt())))
    }
    return result
}
private fun specialShops() {
    for(k in listOf(Kit.FISH_MARKET,Kit.MEAT_SHOP,Kit.CLOTH_SHOP)) {
        val g=hamlet(); g.construct(k)
        val b=g.buildingAt(11,10)!!
        val catalog=ToolCatalog(g.works)
        check("$k in both languages",k in catalog.search(k.bn,Category.TRADE) && k in catalog.search(k.en,Category.TRADE))
        fun roll():Int {
            val old=g.taka; g.dayFraction=.99999f; Simulation.tick(g,.05f); return g.taka-old
        }
        check("$k no earnings without supply",roll()==0)
        when(k) {
            Kit.FISH_MARKET -> g.fishStock=6
            Kit.MEAT_SHOP -> g.animals.add(Animal(AnimalKind.GOAT,8.5f,9.5f,8,9))
            else -> g.economy.addStock(ShopItem.CLOTH,2)
        }
        repeat(2) { tier ->
            val earned=roll()
            val base=when(k) {
                Kit.FISH_MARKET -> Economy.currentPrice(g,Good.FISH)
                Kit.MEAT_SHOP -> 32
                else -> Economy.shopPrice(g,ShopItem.CLOTH)+22
            }
            check("$k daily tier "+(tier+1),earned==base+tier*14+(if(k==Kit.MEAT_SHOP) 5 else 0) &&
                g.works.level(b)==tier+1 && earned>0 && when(k) {
                    Kit.FISH_MARKET -> g.fishStock==5-tier
                    Kit.CLOTH_SHOP -> g.economy.stock(ShopItem.CLOTH)==1-tier
                    else -> g.animals.size==1
                })
            if (tier==0) check("$k upgrade",g.works.confirm(g.works.preview(VillageWorks.Job.UPGRADE,11,10)).success)
        }
        val restored=g.resumeRural(); val shop=restored.buildingAt(11,10)!!
        check("$k saved tiers",shop.type==b.type && restored.works.level(shop)==2)
        g.addPlace(BuildingType.MARKET,16,10); val ordinary=VillageShops.rate(g,b)
        Workers.hire(g,WorkerRole.MARKET)
        check("$k market worker increases sale",VillageShops.rate(g,b)==ordinary+10)
        if (k!=Kit.CLOTH_SHOP) {
            Workers.hire(g,if(k==Kit.FISH_MARKET) WorkerRole.FISH else WorkerRole.FARM)
            check("$k producer bonus",VillageShops.rate(g,b)==ordinary+16)
        }
    }
}
private fun sceneTests() {
    val afternoon=hamlet(15.6f); afternoon.addPlace(BuildingType.GROCERY)
    afternoon.tiles[0][8].type=TileType.WATER
    for(y in 1 until GameState.H) afternoon.v12.canals.add(V12.idx(8,y))
    val deck=afternoon.works.preview(VillageWorks.Job.BRIDGE,8,10)
    check("basket route bridge",afternoon.works.confirm(deck).success)
    val family=afternoon.families.first(); family.savings=100
    afternoon.life.chain.lots.getValue(Ware.RICE).stall=2.0
    val cash=afternoon.taka
    val walk=afternoon.observe(260)
    check("walk, bargain, head basket then home",walk.filter { it!=Scene.NONE }.take(3)==listOf(Scene.WALK_SHOP,Scene.BARGAIN,Scene.BASKET) &&
        afternoon.villagers[0].x<8f)
    check("real buyer pays once, stored on reload",family.savings==55 && afternoon.taka==cash+45 &&
        afternoon.life.chain.lots.getValue(Ware.RICE).stall==1.0 && afternoon.resumeRural().villagers[0].lastPurchase==afternoon.dayAbs())
    val divided=hamlet(15.5f); divided.addPlace(BuildingType.MARKET)
    for(y in 0 until GameState.H) divided.v12.canals.add(V12.idx(8,y))
    val unreachable=divided.observe(500)
    check("no remote shopping across canal",Scene.BARGAIN !in unreachable && Scene.BASKET !in unreachable && divided.villagers[0].x<8)
    val morning=hamlet(11.5f); morning.addPlace(BuildingType.MARKET)
    check("morning hand bag",Scene.BAG in morning.observe())
    val fisher=hamlet(10f,"জেলে"); fisher.addPlace(BuildingType.FISH_MARKET,15,10)
    fisher.tiles[10][8].type=TileType.WATER; val fishCash=fisher.taka
    val seq=fisher.observe(400)
    check("fisher net motion then carrying and sale",seq.filter { it!=Scene.NONE }==listOf(Scene.SHORE,Scene.CAST,Scene.PULL,Scene.CATCH,Scene.DELIVER,Scene.SELL))
    check("fish revenue and no duplicate stock",fisher.fishStock==0 && fisher.taka==fishCash+Economy.currentPrice(fisher,Good.FISH) && fisher.resumeRural().villagers[0].lastCatch==1)
    val pond=hamlet(10f,"জেলে"); pond.addPlace(BuildingType.FISH_MARKET,14,10)
    pond.tiles[10][8].apply { type=TileType.POND; fish=1f }
    check("market fisher draws on one mature pond",Scene.SELL in pond.observe(350) && pond.fishHarvested==1 && pond.fishStock==7 && pond.tiles[10][8].fish<0)
    val farmer=hamlet(); val t=farmer.tiles[10][8]; t.type=TileType.FARM
    val farm=farmer.observe(110)
    check("farmer plough and sow",Scene.PLOUGH in farm && Scene.SOW in farm)
    Simulation.applyTool(farmer,Tool.SEED,8,10)
    check("farmer reaps at full growth",Scene.HARVEST in farmer.observe(1400) && t.crop==1f)
    val workers=hamlet(); workers.tiles[10][8].apply { type=TileType.POND; fish=1f }; Workers.hire(workers,WorkerRole.FISH)
    val net=workers.observe(160,true)
    check("fish worker net cycle harvests once",net.containsAll(listOf(Scene.CAST,Scene.PULL,Scene.CATCH)) && workers.fishHarvested==1)
    val fields=hamlet(); fields.tiles[10][8].apply { type=TileType.FARM; crop=1f }; Workers.hire(fields,WorkerRole.FIELD)
    val field=fields.observe(190,true)
    check("field worker cuts ploughs sows",field.containsAll(listOf(Scene.HARVEST,Scene.PLOUGH,Scene.SOW)) && fields.harvested==1 && fields.sownTiles()==1)
    val play=hamlet(15.4f,age=11); val needs=Living.needs(play); play.construct(Kit.PLAYGROUND)
    val games=play.observe()
    check("afternoon children run and play ball",Scene.RUN in games && Scene.BALL in games)
    check("playground affects happiness and saves",Living.needs(play).entertainment==needs.entertainment+26 && Living.needs(play).overall>needs.overall && play.resumeRural().countBuilt(BuildingType.PLAYGROUND)==1)
    val school=hamlet(9.1f,age=9); school.addPlace(BuildingType.SCHOOL); school.observe(150)
    check("morning child arrives at school",school.villagers[0].let { it.activity==Activity.SCHOOL && it.x>=10 })
    school.dayFraction=13.1f/24; check("pupil walks home",Scene.SCHOOL_HOME in school.observe(160) && school.villagers[0].x<7f)
    val water=hamlet(6f); water.addPlace(BuildingType.TUBEWELL)
    check("morning water fetch cooking and return",water.observe(180).containsAll(listOf(Scene.WATER_POT,Scene.WATER_HOME)) && water.villageDay.cooking)
    val dawn=hamlet(5.05f); dawn.addPlace(BuildingType.MOSQUE); dawn.observe(160)
    check("rooster at dawn and prayer at mosque",dawn.villageDay.crowing && dawn.villagers[0].anim==AnimState.PRAY && dawn.villagers[0].x>=10)
    val dusk=hamlet(19.2f); dusk.addPlace(BuildingType.BARN); dusk.animals.add(Animal(AnimalKind.COW,7.5f,10.5f,11,10)); dusk.observe(200)
    check("evening lamp and cattle home",dusk.villageDay.lamps && dusk.animals[0].let { it.returning && it.x==11.5f && it.anim==AnimState.SLEEP })
    val rain=hamlet(); rain.weather.kind=WeatherKind.RAIN; rain.weather.rainIntensity=.4f; rain.villagers[0].x=8.5f; Simulation.tick(rain,.05f)
    check("rain umbrella outside",rain.villagers[0].umbrella)
    val winter=hamlet(7.4f,age=62); winter.month=8; Simulation.tick(winter,.1f)
    check("winter mist after sunrise",winter.villageDay.mist)
    winter.dayFraction=10f/24; check("sun warming after fog lifts",Scene.SUN in winter.observe() && !winter.villageDay.mist)
    val harvest=hamlet(15f); harvest.month=7
    check("Nabanna gathering in Agrahayan",Scene.NABANNA in harvest.observe() && harvest.villageDay.nabanna)
    harvest.day=2; Simulation.tick(harvest,.1f); check("Nabanna ends",!harvest.villageDay.nabanna && harvest.villagers[0].scene!=Scene.NABANNA)
    val wash=hamlet(7.6f); wash.tiles[10][9].type=TileType.POND; check("washing on dry bank",Scene.WASH in wash.observe())
    val tea=hamlet(18f); tea.addPlace(BuildingType.TEASTALL); check("tea gathering",Scene.TEA in tea.observe())
    val passenger=hamlet(8.6f); passenger.day=2; passenger.addPlace(BuildingType.GHAT); check("ghat passengers",Scene.PASSENGER in passenger.observe())
}
private fun voyageTests() {
    val g=hamlet(); val tr=g.life.trade
    val rice=g.life.chain.lots.getValue(Ware.RICE); rice.store=12.0
    check("jetty required for agreement and export","ঘাট" in tr.agreement(0) && "ঘাট" in tr.order(0,true) && tr.contract==null && g.taka==8000)
    g.addPlace(BuildingType.GHAT)
    check("neighbour missing stock clears no money","গুদামে" in tr.order(1,true) && g.taka==8000 && tr.trip==null)
    g.taka=0
    check("short freight leaves rice","টাকা" in tr.order(0,true) && rice.store==12.0 && tr.trip==null && g.taka==0)
    g.taka=8000; rice.store=40.0
    check("import blocked before prepayment","জায়গা" in tr.order(0,false) && g.taka==8000 && tr.chain.reserved==0)
    rice.store=12.0
    val price=tr.quote(0,true); tr.agreement(0)
    check("signed contract improves export and differs from local specialty spread",tr.quote(0,true)>price && tr.quote(0,false)>tr.quote(0,true,true))
    g.day=5; tr.daily(Random(0)); val sale=tr.trip!!
    check("contract auto shipment sends 3, charges only freight",sale.qty==3 && sale.price==tr.quote(0,true) && rice.store==9.0 && g.taka==7988)
    check("no double booking","পথে" in tr.order(0,true) && g.taka==7988 && rice.store==9.0)
    val copy=g.resumeRural(); val trade=copy.life.trade
    check("full pending manifest and deal restored",trade.trip==sale && trade.contract==0)
    val safe=(0..100).first { Random(it).nextInt(100)>=32 }
    val storm=(0..100).first { Random(it).nextInt(100)<22 }
    copy.day=6; repeat(2) { trade.daily(Random(safe)) }
    val receipt=copy.voyages.history.single()
    check("receipt exactly equals net cash",receipt.cost==12 && receipt.revenue==sale.price*3 && receipt.profit==receipt.revenue-12 && copy.taka==8000+receipt.profit)
    copy.settings.language=Lang.EN
    check("actual warehouse receipt line",Warehouse(copy).tradeLines.any { "Net cash "+receipt.profit in it } && Warehouse(copy).tradeLines.any { "Rice ×3" in it })
    val balance=copy.taka
    check("risk dry season baseline",trade.risk()==5)
    copy.month=2; check("monsoon risk",trade.risk()==22)
    copy.waterLevel=.85f; check("flood risk bounded",trade.risk()==32)
    copy.waterLevel=.5f; check("actual single unit leaves store",trade.sail(0,true,1) && trade.chain.lots.getValue(Ware.RICE).store==8.0)
    repeat(2) { trade.daily(Random(storm)) }
    check("lost load costs full freight",copy.taka==balance-12 && copy.voyages.history.last().profit== -12 && "loss" in copy.message)
    val ask=trade.quote(0,false); val prior=copy.taka
    trade.order(0,false); val imported=copy.resumeRural(); val t=imported.life.trade
    check("import prepays exact sum and reserves store",imported.taka==prior-12-3*ask && t.chain.reserved==3)
    repeat(2) { t.daily(Random(safe)) }
    check("import credited once, not cash revenue",t.chain.lots.getValue(Ware.FISH).store==3.0 && t.chain.reserved==0 && imported.voyages.history.last().let { it.received==360 && it.cost==12+3*ask && it.revenue==0 })
    val bid=t.quote(0,true,true); t.order(0,true,true); val returned=imported.resumeRural()
    check("same good re-export debits fish, keeps alternate quote",returned.life.trade.trip?.price==bid && returned.life.chain.lots.getValue(Ware.FISH).store==0.0)
    returned.life.chain.market.history.getValue(Ware.FISH).add(60)
    repeat(2) { returned.life.trade.daily(Random(safe)) }
    check("price slump limited to 15 percent",returned.voyages.history.last().let { it.drop==15 && it.revenue==3*bid*85/100 })
    val final=returned.resumeRural()
    check("cumulative receipts equal wallet change through reload",final.voyages.profit.toInt()==final.taka-8000 && final.voyages.history.size==4 && final.voyages.imported.toInt()==360)
    final.addPlace(BuildingType.MARKET,8,7); val risk=final.life.trade.risk(); Workers.hire(final,WorkerRole.MARKET)
    check("market worker manages voyage risk",final.life.trade.risk()==risk-4)
    val old=JSONObject(SaveManager.serialize(g)); old.remove("voyages")
    old.put("sim1",old.getString("sim1").split(';').toMutableList().apply { this[17]=this[17].split(':').take(6).joinToString(":") }.joinToString(";"))
    check("pre-ledger trip migration",SaveManager.parseForTest(old.toString())?.life?.trade?.trip?.qty==3)
    val river=hamlet(); river.v12.hasBoat=true; river.addPlace(BuildingType.GHAT); river.veg=20; river.rice=12
    V12.sendBoat(river); val r=river.resumeRural()
    check("river cargo debited and manifest persisted",r.veg==0 && r.rice==2 && "gVEG=20" in r.voyages.pending)
    repeat(3) { r.day++; V12.daily(r) }
    check("river sale once and ledger clears",r.voyages.pending.isEmpty() && r.voyages.history.single().revenue==2250 && r.taka==10250)
    val corrupt=JSONObject(SaveManager.serialize(r)); corrupt.getJSONObject("voyages").put("cost","NaN")
    check("damaged ledger rejected",SaveManager.parseForTest(corrupt.toString())==null)
}
private fun ruralArt() {
    val g=hamlet(); val render=DepthEngine(); val v=g.villagers.single()
    for ((i,t) in listOf(BuildingType.FISH_MARKET,BuildingType.CLOTH_SHOP,BuildingType.MEAT_SHOP,BuildingType.PLAYGROUND,BuildingType.HOUSE).withIndex()) g.addPlace(t,2+3*i,7)
    for (hour in listOf(5.1f,6f,12f,20f)) {
        g.dayFraction=hour/24; Simulation.tick(g,.1f)
        val c=Canvas(1280,900)
        for (s in Scene.entries) { v.scene=s; render.draw(c,g,0f,0f,70f,1280,900,null) }
        check("scene layers at $hour balanced",c.depth==0 && render.overflowCount==0)
    }
}
fun ruralTests() { specialShops(); sceneTests(); voyageTests(); ruralArt() }
