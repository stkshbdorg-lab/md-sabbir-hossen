package com.sabbir.sonargram

import java.math.BigDecimal
import kotlin.math.abs
import org.json.JSONObject

private fun town(dayOfMonth: Int=1,market: Boolean=true) = GameState().apply {
    for (row in tiles) for (t in row) { t.type=TileType.GRASS; t.height=3f }
    buildings.add(Building(BuildingType.TENT,29,24).apply { progress=1f })
    if (market) buildings.add(Building(BuildingType.MARKET,32,24).apply { progress=1f })
    villagers.add(Villager(29.5f,24.5f,"রফিক",5).apply { id=1 })
    population=1; ensureDefaultSystems(); dialogue="test"; questIndex=Story.quests.size
    weather.kind=WeatherKind.CLEAR; weather.changeTimer=500f
    day=dayOfMonth; dayFraction=0f; rice=30; wood=150; taka=5000
}
private fun GameState.restoreTown() = checkNotNull(SaveManager.parseForTest(SaveManager.serialize(this)))
private fun GameState.roll() { dayFraction=.99999f; Simulation.tick(this,.02f) }
private fun verify(label: String,ok: Boolean) = check("Market v126 $label",ok)

private fun clockTests126() {
    val g=town(market=false)
    Simulation.tick(g,60f)
    verify("60 real seconds equal one game hour",Living.hourOf(g)==1f && g.clockSeconds==60.0)
    g.speed=0; Simulation.tick(g,60f)
    verify("pause freezes village time",g.clockSeconds==60.0)
    g.speed=3; Simulation.tick(g,60f)
    verify("fast adds three hours per minute",Living.hourOf(g)==4f)
    g.dayFraction=0f; g.speed=1
    repeat(3600) { Simulation.tick(g,1f/60) }
    verify("60 Hz integrates an hour without frame drift",abs(g.clockSeconds-60.0)<.00001)
    for (m in 0..11) {
        val daylight=(0 until 1440).count { !DayNight.isNight(it/1440f,m) }
        verify("month $m daylight and night complement",daylight==60*DayNight.dayHours(m) && daylight in 600..840 &&
            (0..1440).all { DayNight.daylight(it/1440f,m) in .38f..1f })
    }
    verify("summer 05 to 19, winter 07 to 17",DayNight.sunrise(0)==5f && DayNight.sunset(0)==19f &&
        DayNight.sunrise(9)==7f && DayNight.sunset(9)==17f)
    val resident=g.villagers.single(); resident.job="কৃষক"
    g.buildings.add(Building(BuildingType.MOSQUE,35,23).apply { progress=1f })
    g.dayFraction=5.25f/24; g.month=0
    verify("summer dawn prayer",Living.scheduleActivity(g,resident)==Activity.PRAY)
    g.month=8
    verify("winter still sleeping during summer dawn",Living.scheduleActivity(g,resident)==Activity.SLEEP)
    g.dayFraction=7.25f/24
    verify("winter dawn prayer",Living.scheduleActivity(g,resident)==Activity.PRAY)
    val old=JSONObject(SaveManager.serialize(g)).apply { remove("workers"); put("dayFraction",.625) }
    val migrated=checkNotNull(SaveManager.parseForTest(old.toString()))
    verify("old v4 time preserved at 15h in winter",migrated.month==8 && Living.hourOf(migrated)==15f)
    Simulation.tick(migrated,60f)
    verify("old v4 resumes at new speed",Living.hourOf(migrated)==16f && migrated.restoreTown().clockSeconds==960.0)
    val farm=town(market=false); val tile=farm.tiles[10][10]; tile.type=TileType.FARM
    val pond=farm.tiles[14][14]; pond.type=TileType.POND
    Simulation.applyTool(farm,Tool.SEED,10,10); Simulation.applyTool(farm,Tool.POND_FISH,14,14)
    verify("seed and fry paid",tile.crop==0f && pond.fish==0f && farm.taka==4925)
    Simulation.tick(farm,240f)
    verify("summer rice and pond reach exact 100 percent within four hours",tile.crop==1f && pond.fish==1f && farm.day==1)
    Simulation.applyTool(farm,Tool.HARVEST,10,10); Simulation.applyTool(farm,Tool.HARVEST,14,14)
    verify("real harvest during the same day",farm.rice>30 && farm.fishStock>0 && tile.crop<0 && pond.fish<0)
    val crops=town(market=false)
    for (c in V12Crop.entries) {
        val t=crops.tiles[5][5+c.ordinal]; t.type=TileType.FARM
        V12.sowV12(crops,t,c)
    }
    Simulation.tick(crops,1200f)
    for (c in V12Crop.entries) {
        val t=crops.tiles[5][5+c.ordinal]; val ripe=t.crop==1f
        Simulation.applyTool(crops,Tool.HARVEST,t.x,t.y)
        verify("$c sown and harvested within one day",ripe && crops.day==1 && t.crop<0 && crops.v12.stock(c)>0)
    }
    val payroll=town(market=false)
    Workers.hire(payroll,WorkerRole.WOOD)
    val balance=payroll.taka
    Simulation.tick(payroll,1439f)
    verify("no early wages in 1439 seconds",payroll.day==1 && payroll.taka==balance)
    Simulation.tick(payroll,1f)
    verify("one midnight one wage and food",payroll.day==2 && payroll.clockSeconds==0.0 && payroll.taka==balance-25 && payroll.rice==29)
    Simulation.tick(payroll,1440f)
    verify("second 24 minute day also pays exactly once",payroll.day==3 && payroll.taka==balance-50)
}

private fun warehouseTests126() {
    val source=town(7)
    source.rice=47; source.veg=11; source.fishStock=15; source.wood=6278; source.fruit=3
    source.v12.cropStock[V12Crop.JUTE]=17; source.v12.cropPrices[V12Crop.JUTE]=81
    source.economy.addStock(ShopItem.SALT,9); source.economy.tradeDockedDays=1
    source.life.chain.lots.getValue(Ware.MILK).apply { store=.6; stall=1.125; transit=.45; eta=1 }
    source.life.chain.lots.getValue(Ware.EGG).store=.8
    source.life.chain.market.history.getValue(Ware.MILK).add(39)
    Simulation.updatePrices(source)
    val g=source.restoreTown(); val report=Warehouse(g)
    val rows=report.rows
    fun row(p: Enum<*>)=rows.single { it.product==p && it.source !in listOf(Warehouse.Source.STALL,Warehouse.Source.TRANSIT) }
    verify("known fish jute vegetables wood from save",row(Good.FISH).quantity.toInt()==15 && row(V12Crop.JUTE).quantity.toInt()==17 &&
        row(Good.VEG).quantity.toInt()==11 && row(Good.WOOD).quantity.toInt()==6278 && row(Good.FRUIT).quantity.toInt()==3)
    verify("Bengali and zero stock",row(Good.RICE).name=="ধান" && row(V12Crop.JUTE).name=="পাট" && row(Ware.EGG).name=="ডিম" &&
        row(Good.MUSTARD).quantity.signum()==0 && row(ShopItem.CLOTH).quantity.signum()==0)
    verify("all classic goods and crops",Good.entries.all { row(it).price==Economy.currentPrice(g,it) && row(it).quantity.toInt()==Economy.stockOf(g,it) } &&
        CropKind.entries.all { row(Good.valueOf(it.name)).name==it.label })
    verify("nine extra crops and current jute quote",V12Crop.entries.all { row(it).price==g.v12.price(it) && row(it).quantity.toInt()==g.v12.stock(it) } && row(V12Crop.JUTE).price==81)
    verify("all eight shop lines with real purchase and import prices",ShopItem.entries.all { row(it).price==Economy.shopPrice(g,it) &&
        row(it).quantity.toInt()==g.economy.stock(it) && bn(Economy.importPrice(g,it)) in row(it).detail } && row(ShopItem.SALT).quantity.toInt()==9)
    verify("export quotes in warehouse",Good.entries.all { bn(Economy.exportPrice(g,it)) in row(it).detail })
    for (w in Ware.entries) {
        val lot=g.life.chain.lots.getValue(w); val items=rows.filter { it.product==w }
        verify("$w store stall domestic freight and live quote",items.map { it.quantity.toDouble() }==listOf(lot.store,lot.stall,lot.transit) &&
            items.all { it.price==g.life.chain.market.price(w) })
    }
    val exact=Good.entries.sumOf { Economy.stockOf(g,it)*Economy.currentPrice(g,it) }+17*81+9*Economy.shopPrice(g,ShopItem.SALT)
    val expected=exact.toBigDecimal()+BigDecimal("2.175")*39.toBigDecimal()+BigDecimal("0.8")*9.toBigDecimal()
    verify("44 separate rows exact products and independent grand total",rows.size==44 && rows.all { it.value.compareTo(it.quantity*it.price.toBigDecimal())==0 } &&
        report.total.compareTo(expected)==0 && report.total.compareTo(rows.sumOf { it.value })==0)
    g.settings.language=Lang.EN
    verify("English catalog including zero products",Warehouse(g).rows.all { it.name.first() in 'A'..'Z' } && Warehouse(g).rows.last().name=="Wood")
    val before=g.taka; val qty=g.fishStock
    Economy.sellAtMarket(g,Good.FISH,3)
    verify("warehouse valuation equals actual haat sale",g.taka-before==row(Good.FISH).price*3 && g.fishStock==qty-3 &&
        (report.total-Warehouse(g).total).compareTo((g.taka-before).toBigDecimal())==0)
    g.life.chain.lots.getValue(Ware.RICE).store=3.0
    g.buildings.add(Building(BuildingType.GHAT,40,22).apply { progress=1f })
    val shipped=g.life.trade.sail(0,true,3)
    val manifest=Warehouse(g.restoreTown())
    verify("export cargo only on manifest after save",shipped && manifest.contracts.single().contains("Export Rice") &&
        manifest.rows.single { it.product==Ware.RICE && it.source==Warehouse.Source.STORE }.quantity.signum()==0)
    val big=town(); V12Crop.entries.forEach { big.v12.cropStock[it]=1_000_000; big.v12.cropPrices[it]=it.basePrice*2 }
    Good.entries.forEach { Economy.addStock(big,it,1_000_000); big.economy.priceHistory[it]=mutableListOf(PricePoint(1,it.basePrice*2)) }
    verify("grand total safely exceeds Int",Warehouse(big).total>Int.MAX_VALUE.toBigDecimal())
}

private fun haatTests126() {
    fun atOpening(day: Int) = town(day-1).apply {
        buildings.add(Building(BuildingType.GROCERY,26,22).apply { progress=1f })
        veg=28; v12.cropStock[V12Crop.JUTE]=23
        roll()
    }
    val plain=atOpening(6); val fair=atOpening(7)
    verify("weekly announcement in Bengali",!Haat.today(plain) && Haat.today(fair) && "রবিবার" in fair.message && "হাট" in fair.message)
    val english=town(6); english.settings.language=Lang.EN; english.roll()
    verify("weekly announcement in English","Sunday haat" in english.message)
    verify("double automatic trade volume at haat",plain.veg==18 && fair.veg==8 && plain.v12.stock(V12Crop.JUTE)==15 && fair.v12.stock(V12Crop.JUTE)==7)
    verify("daily sales at warehouse prices and premium for open approaches",listOf(plain,fair).all { s ->
        val rows=Warehouse(s).rows
        s.taka==5000+(28-s.veg)*rows.single { it.product==Good.VEG }.price+(23-s.v12.stock(V12Crop.JUTE))*rows.single { it.product==V12Crop.JUTE }.price+s.works.groceryBase()
    } && fair.works.groceryBase()==40 && plain.works.groceryBase()==24 && fair.taka>plain.taka)
    verify("haat higher vegetable and jute prices",fair.vegPrice>plain.vegPrice && fair.v12.price(V12Crop.JUTE)>plain.v12.price(V12Crop.JUTE))
    verify("haat shop imports cheaper",Economy.shopPrice(fair,ShopItem.CLOTH)==108 && Economy.shopPrice(plain,ShopItem.CLOTH)==120)
    val closed=town(7); closed.tiles[23][31].type=TileType.WATER
    verify("footfall changes when one entrance floods",Haat.footfall(closed)==7 && closed.works.groceryBase()==38)
    for (s in listOf(plain,fair)) { s.dayFraction=.375f; Simulation.tick(s,.1f) }
    val crowd=fair.guests.filter { it.haatSlot>=0 }; val starts=crowd.map { it.x to it.y }
    verify("real extra haat crowd and both roles",plain.guests.isEmpty() && crowd.size==8 && crowd.map { it.haatSlot%2 }.distinct().size==2 &&
        EntitySystem.collect(fair).count { it.kind==EntityKind.GUEST }==8)
    var dry=true
    repeat(160) {
        Simulation.tick(fair,.1f)
        dry=dry && crowd.all { Land.safe(fair,fair.tile(it.x.toInt(),it.y.toInt())) }
    }
    verify("haat visitors walk to the market on land",dry && crowd.indices.all { (crowd[it].x to crowd[it].y)!=starts[it] && crowd[it].path.isEmpty() })
    val resumed=fair.restoreTown(); Simulation.tick(resumed,.1f)
    verify("reload midday rebuilds crowd without paying twice",resumed.guests.count { it.haatSlot>=0 }==8 && resumed.taka==fair.taka &&
        Warehouse(resumed).total.compareTo(Warehouse(fair).total)==0)
    fair.dayFraction=16f/24; Simulation.tick(fair,.25f)
    verify("visitors leaving in stages",crowd.any { it.leaving } && crowd.any { !it.leaving })
    repeat(200) { Simulation.tick(fair,.25f) }
    verify("visitors gone by sunset",fair.guests.isEmpty() && fair.population==1)
    val g=town(7); g.veg=16
    val demand=Economy.priceFor(g,Good.VEG); g.veg=1000
    verify("supply lowers price",Economy.priceFor(g,Good.VEG)<demand)
    g.veg=16; g.population=30
    verify("more residents raise demand",Economy.priceFor(g,Good.VEG)>demand)
    g.day=2; g.month=2; val rain=Economy.priceFor(g,Good.VEG); g.month=8
    verify("in-season vegetables cheaper in winter",Economy.priceFor(g,Good.VEG)<rain)
    for (good in Good.entries) verify("bounded $good through seasons and supply extremes",(0..11).all { m ->
        g.month=m; g.day=7-(30*m)%7
        listOf(0,10,1_000_000).all { qty ->
            Economy.addStock(g,good,qty-Economy.stockOf(g,good))
            val p=Economy.priceFor(g,good); p>=good.basePrice*.45 && p<=good.basePrice*2.2
        }
    })
    val rollover=town(30); rollover.month=0; rollover.roll(); rollover.day=5
    verify("weekly haat continues across month boundary",Haat.today(rollover) && !Living.isFriday(rollover))
    val jetty=town(6); jetty.buildings.add(Building(BuildingType.GHAT,40,26).apply { progress=1f })
    jetty.economy.tradeNextDayAbs=16; jetty.roll()
    verify("haat brings a ship to the ghat",jetty.economy.tradeDockedDays==2 && jetty.economy.tradeVisits==1)
    val price=Economy.importPrice(jetty,ShopItem.CLOTH); val start=jetty.taka
    Economy.buyImport(jetty,ShopItem.CLOTH,2)
    verify("import charged and reflected in stock",jetty.taka==start-price*2 && Warehouse(jetty).rows.single { it.product==ShopItem.CLOTH }.quantity.toInt()==2)
    jetty.fishStock=15; val export=Economy.exportPrice(jetty,Good.FISH); Economy.sellExport(jetty,Good.FISH,4)
    verify("export credits quoted price and reduces stock",jetty.taka==start-price*2+4*export && jetty.fishStock==11)
    verify("canal uses current haat quote",jetty.canalBoat.quote(jetty)==6*Warehouse(jetty).rows.single { it.product==Good.RICE }.price)
    jetty.settings.language=Lang.EN
    for (item in ShopItem.entries) {
        val cash=jetty.taka; val count=jetty.economy.stock(item); val quote=Economy.importPrice(jetty,item)
        val message=Economy.buyImport(jetty,item,1)
        val row=Warehouse(jetty).rows.single { it.product==item }
        verify("boat import $item uses warehouse quote and English item name",row.name in message && "৳$quote" in row.detail &&
            jetty.taka==cash-quote && row.quantity.toInt()==count+1)
    }
    for (good in Good.entries) {
        Economy.addStock(jetty,good,10)
        val cash=jetty.taka; val count=Economy.stockOf(jetty,good); val quote=Economy.exportPrice(jetty,good)
        val message=Economy.sellExport(jetty,good,5)
        val row=Warehouse(jetty).rows.single { it.product==good }
        verify("boat export $good uses warehouse quote and English product name",row.name in message && "৳$quote" in row.detail &&
            jetty.taka==cash+5*quote && row.quantity.toInt()==count-5)
    }
    verify("local sale identifies market separately from boat",Economy.sellAtMarket(jetty,Good.WOOD,1).let { "market" in it && "Wood" in it && "boat" !in it })
    fun workerSale(d: Int): Int {
        val s=town(d); s.dayFraction=.42f; s.veg=20; Simulation.updatePrices(s)
        Workers.hire(s,WorkerRole.MARKET); val old=s.taka
        val p=Warehouse(s).rows.single { it.product==Good.VEG }.price
        var n=0
        while (s.taka==old && n++<400) Simulation.tick(s,.1f)
        val batch=if (d==7) 9 else 6
        verify("day $d paid worker sells exact batch at panel quote",s.veg==20-batch && s.taka-old==batch*p && s.works.groceryBase()==if (d==7) 52 else 36)
        return s.taka-old
    }
    verify("worker earns more at haat",workerSale(7)>workerSale(6))
}

fun haatWarehouseTests() {
    clockTests126()
    warehouseTests126()
    haatTests126()
}
