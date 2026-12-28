package com.sabbir.sonargram

import android.content.Context
import java.io.File
import java.nio.file.Files
import kotlin.random.Random
import org.json.JSONObject

private fun meadow() = GameState().apply {
    for (row in tiles) for (t in row) { t.type = TileType.GRASS; t.height = 2f }
    taka = 10000; wood = 1000; level = 5
}
private fun GameState.built(type: BuildingType, x: Int = 3, y: Int = 3) =
    Building(type,x,y).also { it.progress = 1f; buildings.add(it) }
private fun GameState.use(k: Kit, x: Int = 3, y: Int = 3) =
    ToolCatalog(works).run { confirm(preview(k,x,y)) }
private fun GameState.reload() = SaveManager.parseForTest(SaveManager.serialize(this))!!
private fun GameState.resident(x: Int, y: Int) = Villager(x+.5f,y+.5f,"জয়া",1).also {
    it.id = nextVillagerId++; villagers.add(it); population = villagers.size
    val f = Family(nextFamilyId++,"ঘর"); f.memberIds.add(it.id); it.familyId = f.id; families.add(f)
}

fun audit2Tests() {
    run {
        val g = meadow(); g.taka = Int.MAX_VALUE
        val gift = Official.claimDaily(g,500)
        check("daily credit cannot wrap",gift.claimed && g.works.wallet.balance().toLong()==Int.MAX_VALUE.toLong()+gift.taka)
        g.taka = 10000000
        val before = g.works.wallet.balance()
        g.life.trade.trip = NeighborTrade.Trip(0,true,6,80,0,1)
        g.life.trade.daily(Random(1))
        check("trade proceeds reach cash reserve",g.works.wallet.balance()-before==480.toBigInteger())
        g.rice=40; Economy.addStock(g,Good.RICE,Int.MAX_VALUE)
        check("stock addition saturates without wrap",g.rice==1000000)
        g.xp=20; g.gainXp(Int.MAX_VALUE)
        check("large xp cannot erase earlier progress",g.xp==10000000)
        g.loans.clear(); repeat(220) { g.loans.add(Loan(it+1,"ক",1000000,10000000)) }
        check("large total debt stays positive",g.totalDebt()==Int.MAX_VALUE)
    }
    run {
        val g=GameState().apply { generate() }
        g.families.forEach { it.savings=0 }; g.taka=200
        Economy.distributeHelp(g,101,false)
        check("all 101 taka reach families including remainder",g.taka==99 && g.families.sumOf { it.savings }==101 && g.economy.helpGivenTotal==101)
        g.economy.taxRatePct=10; g.economy.businessIncomeMonth=500
        val before=g.taka; val tax=Economy.collectTax(g)
        check("business tax is transferred once",tax==50 && g.taka==before-50 && g.economy.fund==50 && Economy.collectTax(g)==0)
        g.taka=1000; g.economy.fund=9999990; Economy.donateToFund(g,500)
        check("reject overflowing fund without spending",g.taka==1000 && g.economy.fund==9999990)
        g.families.first().savings=150000; g.day=5; Living.dailyLife(g,Random(2))
        check("daily wage preserves large savings",g.families.first().savings>=150000)
    }
    run {
        val g=meadow(); g.built(BuildingType.MARKET); g.rice=99
        Economy.buyItem(g,ShopItem.NET,0); Economy.sellAtMarket(g,Good.RICE,-1)
        check("nonpositive shop orders do nothing",g.taka==10000 && g.rice==99 && g.economy.netUses==0)
        Economy.takeOffer(g,Economy.LoanOffer(999999,0,-5))
        check("only current loan offers accepted",g.activeLoans().isEmpty() && g.taka==10000)
        val all=Good.values().all { good ->
            Economy.addStock(g,good,1000000)
            Economy.priceFor(g,good)*100>=good.basePrice*45
        }
        check("price floor 45 percent including wood",all)
        g.resident(5,5); g.rice=10; Economy.updatePrices(g)
        val price=Economy.currentPrice(g,Good.RICE); g.rice=900
        val back=g.reload(); Simulation.updatePrices(back)
        check("same day reload preserves quote and price history",Economy.currentPrice(back,Good.RICE)==price && MarketBrain.quote(back,Good.RICE)==price)
        check("manual and hammer fruit prices agree",Economy.currentPrice(back,Good.FRUIT)==MarketBrain.quote(back,Good.FRUIT))
    }
    run {
        val g=meadow(); g.built(BuildingType.BANK)
        V12.bankDeposit(g,-1); V12.bankBorrow(g,0)
        check("invalid bank amounts rejected",g.v12.bankSavings==0 && g.v12.bankLoan==0)
        g.v12.bankLoan=0; g.v12.bankSavings=0; g.taka=10000
        g.use(Kit.BANK_DEPOSIT); V12.daily(g); V12.daily(g)
        check("bank interest once per month",g.v12.bankSavings==505 && g.taka==9500)
        g.use(Kit.BANK_BORROW)
        check("second bank loan blocked",!g.use(Kit.BANK_BORROW).success && g.taka==10500 && g.v12.bankLoan==1120)
        val q=ToolCatalog(g.works).preview(Kit.BANK_REPAY,3,3)
        check("repayment quote includes actual debit",q.cash==187)
        g.day=30; g.use(Kit.BANK_REPAY); g.month=1; g.day=1; V12.daily(g)
        check("prepaid monthly instalment not collected again next day",g.taka==10313 && g.v12.bankLoan==933)
        V12.bankRepay(g,Int.MAX_VALUE)
        check("payoff clears schedule and permits new loan",g.v12.bankDueDayAbs == -1 && g.v12.bankInstalment==0 && g.use(Kit.BANK_BORROW).success)
        g.v12.bankDueDayAbs = -1; g.v12.bankInstalment=0; g.v12.sanitise(g)
        check("legacy debt missing schedule gets due date",g.v12.bankDueDayAbs>g.dayAbs() && g.v12.bankInstalment>0)
    }
    run {
        val g=meadow(); val t=g.tile(3,3)!!; t.type=TileType.FARM
        val c=V12Crop.JUTE
        V12.harvestV12(g,t,c); V12.harvestV12(g,t,c)
        check("cannot harvest empty plot repeatedly",g.harvested==0 && g.v12.stock(c)==0)
        g.use(Kit.JUTE); t.crop=1f; val before=g.harvested
        V12.harvestV12(g,t,V12Crop.BANANA)
        check("cannot harvest another species",g.harvested==before && t.crop==1f)
        g.v12.tileCrop[V12.idx(3,3)]=c; t.crop=1f; g.v12.cropStock[c]=999999
        check("full v12 store preserves ripe crop",!g.use(Kit.HARVEST).success && t.crop==1f && g.v12.stock(c)==999999)
        g.v12.tileCrop.clear(); t.crop=1f; t.cropKind=CropKind.RICE; g.rice=999999
        check("classic crop stays if no room",!g.use(Kit.HARVEST).success && g.rice==999999 && t.crop==1f)
        t.type=TileType.POND; t.fish=1f; g.fishStock=999999; g.economy.netUses=1
        check("full fish store keeps net use and fish",!g.use(Kit.CATCH).success && g.fishStock==999999 && t.fish==1f && g.economy.netUses==1)
        t.fish=-1f; g.fishStock=0; val cash=g.taka; g.use(Kit.SELECT)
        check("catalog selection never stocks fish",t.fish<0f && g.taka==cash)
    }
    run {
        val g=meadow(); g.built(BuildingType.WAREHOUSE); g.built(BuildingType.MARKET,4,4)
        g.use(Kit.UPGRADE); g.v12.cropStock[V12Crop.ONION]=100; V12.daily(g)
        check("upgraded warehouse boosts v12 throughput",g.v12.stock(V12Crop.ONION)==76)
        g.tile(1,5)!!.type=TileType.WATER
        g.use(Kit.CANAL,2,5); Nature.updateFlood(g); val t=g.tile(2,5)!!; val spill=t.spillHeight
        g.day++; V12.daily(g); Nature.updateFlood(g)
        check("silt changes spill height before complete blockage",t.spillHeight>spill)
        val farm=g.tile(2,6)!!; farm.type=TileType.FARM; farm.flooded=true; val before=g.taka
        Simulation.applyTool(g,Tool.SEED,2,6)
        check("legacy sow respects flood restriction",farm.crop<0 && g.taka==before)
    }
    run {
        val g=meadow(); g.month=10; val b=g.built(BuildingType.BARN)
        g.tile(3,4)!!.type=TileType.WATER
        repeat(2) { Simulation.buyAnimalKind(g,b,AnimalKind.COW) }
        repeat(40) { Nature.animalBreeding(g,Random(it)) }
        check("newborn animals stay inside riverside barn",g.animals.size>2 && g.animals.all { it.x.toInt()==3 && it.y.toInt()==3 })
        val a=g.animals.first(); a.path.add(4 to 3); g.dayFraction=.5f; g.weather.kind=WeatherKind.CLEAR; g.weather.rainIntensity=0f
        val bad=g.tile(4,3)!!; bad.height=-1f; g.waterLevel=1f; g.tile(4,4)!!.type=TileType.WATER
        Simulation.tick(g,5f)
        check("animals reject stale route through deep flood",bad.floodDepth>.7f && a.x<4f)
        val v=g.resident(5,3); v.activity=Activity.PRAY; v.destX=8; v.destY=3; v.path.add(6 to 3)
        repeat(2) { EntitySystem.updateKinematics(g,.1f) }
        check("waiting traveller does not pray en route",v.anim!=AnimState.PRAY)
        check("no sapling on occupied tile",!g.use(Kit.MANGO,5,3).success)
    }
    run {
        val g=meadow(); g.built(BuildingType.HOUSE); val a=g.resident(1,1); val b=g.resident(2,1)
        g.families.forEach { it.savings=500 }
        check("marriage conserves both household balances",Living.marry(g,a,b) && g.families.sumOf { it.savings }==1000)
        repeat(4) { g.resident(it+6,1) }
        check("death only recorded once",Living.handleDeath(g,a) && !Living.handleDeath(g,a) && g.stats.deaths==1)
        val c=g.villagers.last()
        check("widow can form new active spouse link",Living.marry(g,b,c) && Living.spouseOf(g,b)===c)
        val age=b.age; g.rice=0
        repeat(12) { g.month=(it+1)%12; Living.monthlyLife(g,Random(it)) }
        check("one year ages adults once",b.age==age+1)
        check("deceased parent cannot have a child",Living.birthChild(g,a,Random(1))==null)
    }
    run {
        val g=meadow(); g.taka=0
        val i=StoryArc.SCENES.indexOfFirst { it.choiceId=="embank_vs_boat" }
        g.story.sceneIndex=i; g.story.pendingChoiceScene=i; g.story.presentedScene=i
        StoryArc.choose(g,"boat")
        check("no free boat upgrade from empty purse",g.economy.boatRepairDays==0 && !g.hasChoice("embank_vs_boat") && StoryArc.pendingChoice(g)!=null)
    }
    saveAudit2()
    moreAudit2()
    storyAudit2()
    auditSaveEdges()
    auditMatrix()
    auditRender()
    auditRecords()
    auditYearAndRiver()
}

private fun saveAudit2() {
    val g=GameState().apply { generate() }; g.works.wallet.redeem("SABBIR")
    val text=SaveManager.serialize(g)
    for (key in listOf("worksV11","v12","sim1","buildings","economy")) {
        val broken=JSONObject(text).put(key,"unreadable").toString()
        check("refuse silent replacement of damaged $key",SaveManager.parseForTest(broken)==null)
    }
    check("future save protected",SaveManager.parseForTest(JSONObject(text).put("version",5).toString())==null)
    val maps=JSONObject().put("nodi_par",JSONObject(text).put("worksV11","invalid"))
    val loaded=SaveManager.parseForTest(JSONObject(text).put("maps",maps).toString())!!
    check("corrupt inactive wallet parked raw",loaded.brokenVillages["nodi_par"]?.contains("invalid")==true && Simulation.switchMap(loaded,"nodi_par")==null)
    val ctx=object:Context(){ override val filesDir=Files.createTempDirectory("audit2").toFile() }
    try {
        val main=File(ctx.filesDir,"sonargram-save.json"); val bak=File(ctx.filesDir,main.name+".bak")
        bak.writeText(text); main.writeText("corrupt")
        SaveManager.load(ctx); SaveManager.saveAsync(ctx,g); SaveManager.awaitWriterForTest()
        check("save layer guards recovery against queued writes",bak.readText()==text && main.readText()=="corrupt")
        check("restore still returns original tokens",SaveManager.restoreLatestBackup(ctx)?.works?.wallet?.tokens==2222.toBigInteger())
    } finally { ctx.filesDir.deleteRecursively() }
}

private fun moreAudit2() {
    val g=meadow()
    check("midnight is night in both languages",L10n.clockLabel(g,.01f)=="রাত" && run { g.settings.language=Lang.EN; L10n.clockLabel(g,.01f)=="Night" })
    val t=g.tile(3,3)!!; t.type=TileType.POND; val cash=g.taka
    Simulation.applyTool(g,Tool.HARVEST,3,3)
    check("harvest cannot spend on stocking",g.taka==cash && t.fish<0)
    t.type=TileType.GRASS; g.use(Kit.SOLAR); val money=g.taka
    Simulation.applyTool(g,Tool.ROAD,3,3)
    check("legacy road cannot overwrite fixture",g.taka==money && t.type==TileType.GRASS)
    val wet=meadow(); wet.weather.rainIntensity=1f; wet.weather.changeTimer=60f
    repeat(10) { wet.weather.rainIntensity=1f; Simulation.tick(wet,.05f) }
    check("rain has one mud integrator",kotlin.math.abs(wet.tile(1,1)!!.mud-.05f)<.00001f)
    val path=meadow()
    for(y in 1..8) for(x in 1..3) if(x!=2 || y==8) path.tile(x,y)!!.type=TileType.ROAD
    check("short dry route beats very long road",Simulation.findPath(path,1,1,3,1).size==2)
    val big=GameState().apply { generate() }
    repeat(201) { val barn=big.built(BuildingType.BARN,it%30,it/30); big.animals.add(Animal(AnimalKind.DUCK,barn.x+.5f,barn.y+.5f,barn.x,barn.y)) }
    check("all 201 animals survive reload",big.reload().animals.size==201)
    val resident=big.villagers.first(); val fam=big.families.last(); fam.memberIds.add(resident.id)
    big.ensureDefaultSystems()
    check("family membership cannot be counted twice",big.families.count { resident.id in it.memberIds }==1)
    val stock=meadow(); stock.built(BuildingType.MARKET); stock.fruit=0; Economy.updatePrices(stock); stock.fruit=900
    check("fruit sold at displayed daily price",MarketBrain.quote(stock,Good.FRUIT)==Economy.currentPrice(stock,Good.FRUIT))
    g.settings.language=Lang.EN
    val p=VillagePanels(g.works); val c=android.graphics.Canvas(1280,720)
    check("every toolbar card toggles on and off",Kit.values().all { k ->
        c.labels.clear(); p.search(k.label); p.draw(c,1f,.1f)
        val (x,y)=c.labels[k.en] ?: return@all false
        p.tap(x,y) && p.selectedKit()==k && p.tap(x,y) && p.selectedKit()==null
    })
    g.settings.language=Lang.BN
    check("Bengali toolbar toggles every kit",Kit.values().all { k ->
        c.labels.clear(); p.search(k.label); p.draw(c,1f,.1f)
        val (x,y)=c.labels[k.bn] ?: return@all false
        p.tap(x,y) && p.selectedKit()==k && p.tap(x,y) && p.selectedKit()==null
    })
    p.select(Kit.ROAD); g.works.panels.hide(FoldPanels.Part.TOOLS); p.draw(c,1f,.1f); p.draw(c,1f,.1f)
    check("folded panel rejects hammer",!p.paintAt(8,8).first)
    g.works.panels.show(FoldPanels.Part.TOOLS); p.draw(c,1f,.05f)
    check("partly opened panel rejects hammer",!p.paintAt(8,8).first)
    val preview=meadow(); preview.built(BuildingType.BANK); preview.v12.bankSavings=10000000
    check("full savings blocked in preview",ToolCatalog(preview.works).preview(Kit.BANK_DEPOSIT,3,3).error!=null)
    val cat=ToolCatalog(preview.works); val q=cat.preview(Kit.POTATO,8,8)
    check("invalid offer has no side effect",!cat.confirm(q).success && preview.taka==10000)
    preview.tile(8,8)!!.type=TileType.FARM
    check("cash-only seed refuses token request",!cat.confirm(cat.preview(Kit.POTATO,8,8),true).success && preview.taka==10000)
}

private fun storyAudit2() {
    fun choose(g:GameState,id:String,option:String) {
        val i=StoryArc.SCENES.indexOfFirst { it.choiceId==id }
        g.story.sceneIndex=i; g.story.pendingChoiceScene=i; g.story.presentedScene=i
        StoryArc.choose(g,option)
    }
    val g=meadow(); g.rice=0
    choose(g,"flood_rescue","people_first")
    check("food donation requires rice",!g.hasChoice("flood_rescue") && g.economy.reputation==60)
    g.taka=0; choose(g,"embank_vs_boat","defer")
    check("no cash still has a way through the story",g.choiceOf("embank_vs_boat")=="defer" && StoryArc.pendingChoice(g)==null && g.economy.embankBoostDays==0)
    val paid=meadow(); choose(paid,"embank_vs_boat","both"); StoryArc.choose(paid,"both")
    check("story investment charged exactly once",paid.taka==9700 && paid.economy.embankBoostDays==30 && paid.economy.boatRepairDays==30)
    val aged=meadow(); val person=aged.resident(1,1); aged.rice=0
    repeat(7) { Living.monthlyLife(aged,Random(it)) }
    val loaded=aged.reload(); repeat(5) { Living.monthlyLife(loaded,Random(it)) }
    check("birthday survives mid-year save",loaded.villagers.single().age==31 && person.age==30)
}

private fun auditSaveEdges() {
    val g=GameState().apply { generate() }; val tent=g.buildings.first()
    g.works.wallet.redeem("SABBIR"); g.use(Kit.UPGRADE,tent.x,tent.y)
    val o=JSONObject(SaveManager.serialize(g)); o.getJSONArray("buildings").getJSONObject(0).put("type","UNKNOWN")
    val restored=SaveManager.parseForTest(o.toString())
    check("unknown building recovers type tier and tokens from works",restored!=null && restored.buildings.first().type==BuildingType.TENT && restored.works.level(restored.buildings.first())==2 && restored.works.wallet.tokens==2222.toBigInteger())
    val high=GameState().apply { generate() }; val cash=JSONObject(SaveManager.serialize(high)).put("taka",10009000)
    check("legacy excess cash migrated to reserve",SaveManager.parseForTest(cash.toString())!!.works.wallet.balance()==10009000.toBigInteger())
    val other=GameState().apply { generate() }; val newBank=JSONObject(SaveManager.serialize(other))
    newBank.getJSONObject("v12").put("bankSavings","corrupt")
    check("malformed balance cannot silently zero savings",SaveManager.parseForTest(newBank.toString())==null)
    val broken=JSONObject(SaveManager.serialize(other)); broken.getJSONArray("tiles").put(0,JSONObject())
    check("missing terrain rejected before overwriting",SaveManager.parseForTest(broken.toString())==null)
    val old=JSONObject(SaveManager.serialize(other)); old.getJSONArray("villagers").getJSONObject(0).put("x",0.5).put("y",0.5)
    val stranded=SaveManager.parseForTest(old.toString())!!; val v=stranded.villagers.first()
    check("stranded villager rescued on load",stranded.tile(v.x.toInt(),v.y.toInt())!!.type !in listOf(TileType.WATER,TileType.POND))
    val large=GameState().apply { generate() }; repeat(193) { large.resident(32,24) }
    check("residents beyond old 200 limit survive",large.reload().villagers.size==201 && large.reload().families.size==197)
}

private fun auditMatrix() {
    val stats=meadow(); stats.resident(2,2); stats.taka=10000000
    Simulation.tick(stats,.01f); val oldEarned=stats.stats.totalEarned
    stats.works.wallet.redeem("SABBIR74"); Simulation.tick(stats,.01f)
    check("earned stat includes reserve deposits",stats.stats.totalEarned-oldEarned==9999L)
    stats.stats.totalEarned=3000000000L
    check("long total earnings survive save",stats.reload().stats.totalEarned==3000000000L)
    val rich=meadow(); rich.taka=10000000; rich.works.wallet.redeem("SABBIR74")
    rich.settings.language=Lang.EN
    check("ending shows cash plus promo reserve",StoryArc.endingStatsLines(rich).any { "10009999" in it })
    rich.settings.language=Lang.BN
    check("Bengali ending shows full taka",StoryArc.endingStatsLines(rich).any { "১০০০৯৯৯৯" in it })
    check("zoom recovers from NaN scale state",Official.CameraMath.zoomedTilePx(Float.NaN,1.25f) in 34f..130f)
    val g=meadow(); g.built(BuildingType.BANK); V12.bankBorrow(g,1000)
    V12.bankRepay(g,100)
    g.resident(5,5); val partial=g.reload(); val cat=ToolCatalog(partial.works)
    check("partial payment survives reload with 87 outstanding",cat.preview(Kit.BANK_REPAY,3,3).cash==87)
    partial.month=1; V12.daily(partial)
    check("partial payment deducted from next debit",partial.taka==10813 && partial.v12.bankLoan==933)
    val loan=meadow(); loan.built(BuildingType.BANK); V12.bankBorrow(loan,1000)
    for(m in 1..6) { loan.month=m; V12.daily(loan) }
    check("six monthly debits sum to 1120",loan.taka==9880 && loan.v12.bankLoan==0 && loan.v12.bankDueDayAbs == -1)
    V12.bankBorrow(loan,1000); loan.taka=0; loan.month++; V12.daily(loan); V12.daily(loan)
    check("missed instalment adds 2 percent once",loan.v12.bankMissed==1 && loan.v12.bankLoan==1142)
    val small=meadow(); small.built(BuildingType.BANK); V12.bankDeposit(small,1); V12.daily(small)
    check("one taka deposit cannot double overnight",small.v12.bankSavings==1)
    val crowded=meadow(); crowded.built(BuildingType.TENT)
    val a=crowded.resident(4,4); val b=crowded.resident(5,4); Living.marry(crowded,a,b)
    val zero=object:Random(){ override fun nextBits(bitCount:Int)=0 }
    Living.monthlyLife(crowded,zero)
    check("full shelter blocks planning another child",a.expectingMonths==0 && b.expectingMonths==0)
    crowded.use(Kit.UPGRADE); Living.monthlyLife(crowded,zero)
    check("upgrading shelter opens a place for a child",a.expectingMonths+b.expectingMonths==3)
    val village=meadow(); repeat(18) { village.built(BuildingType.HOUSE,it+1,10) }
    repeat(64) { village.resident(it,15) }; village.rice=1000
    repeat(28) { village.dayFraction=.99999f; Simulation.tick(village,.02f) }
    check("regular arrivals respect population ceiling",village.population==64)
    val midnight=meadow(); midnight.month=11; midnight.day=30; midnight.dayFraction=.99999f
    val year=midnight.year; Simulation.tick(midnight,.02f)
    check("last midnight rolls into new year exactly once",midnight.year==year+1 && midnight.day==1 && midnight.month==0 && midnight.dayFraction<.001f)
    for (kind in V12Crop.values()) {
        val field=meadow(); val t=field.tile(3,3)!!; t.type=TileType.FARM; t.fertility=.5f
        field.month=kind.bestMonths.first(); field.v12.tileCrop[V12.idx(3,3)]=kind; t.crop=.99999f
        repeat(3){ Simulation.tick(field,1f/60) }
        check("$kind ripens at 60Hz and yields once",t.crop==1f && field.use(Kit.HARVEST).success &&
            !field.use(Kit.HARVEST).success && field.v12.stock(kind)==kotlin.math.floor(kind.yieldAmt*1.06+0.5).toInt() && field.harvested==1)
    }
    for (kind in CropKind.values()) {
        val field=meadow(); val t=field.tile(3,3)!!; t.type=TileType.FARM; t.fertility=.5f
        val good=Good.valueOf(kind.name); val before=Economy.stockOf(field,good)
        t.cropKind=kind; t.crop=.99999f; repeat(3){ Simulation.tick(field,1f/60) }
        check("classic $kind ripens at 60Hz and yields once",t.crop==1f && field.use(Kit.HARVEST).success &&
            !field.use(Kit.HARVEST).success && Economy.stockOf(field,good)-before==kind.yieldAmt)
    }
    val pond=meadow(); val water=pond.tile(3,3)!!; water.type=TileType.POND; water.fish=.99999f
    pond.economy.netUses=1; repeat(3){ Simulation.tick(pond,1f/60) }
    check("fish mature at 60Hz and use one net",water.fish==1f && pond.use(Kit.CATCH).success &&
        !pond.use(Kit.CATCH).success && pond.economy.netUses==0 && pond.fishStock>0)
    for(type in BuildingType.values()) {
        val town=meadow(); town.resident(5,5); val w=town.works; repeat(2) { w.wallet.redeem("SABBIR") }
        if(type==BuildingType.ROAD) town.tile(3,3)!!.type=TileType.ROAD else town.built(type)
        val up=VillageWorks.Job.UPGRADE; val cash=w.preview(up,3,3); val plan=w.plan(type)
        val first=w.confirm(cash); val token=w.preview(up,3,3); val second=w.confirm(token,true)
        val max=w.confirm(w.preview(up,3,3)); val saved=town.reload()
        val level=if(type==BuildingType.ROAD) saved.works.roadLevel(saved.tile(3,3)!!) else saved.works.level(saved.buildingAt(3,3)!!)
        check("$type tiers cash then token, cap and reload",first.success && second.success && !max.success && level==3 &&
            saved.taka==10000-plan.cash && saved.wood==1000-3*plan.wood && saved.works.wallet.tokens==(4444-token.tokens).toBigInteger())
    }
    for (home in listOf(true,false)) {
        val state=meadow(); state.resident(5,5)
        for (d in StoryThreads.decisions.values) state.recordChoice(d.key,1,when {
            d.key=="charter" -> "sign"
            home -> d.home.option.id
            else -> d.river.option.id
        })
        val expected=if(home) "courtyards" else "crossings"
        check("charter votes reach $expected after save",StoryArc.computeEnding(state.reload())==expected)
    }
}

private fun auditRender() {
    val state=meadow(); state.dayFraction=0f
    val c=android.graphics.Canvas(1280,720)
    val ink=CharInk(); ink.attach(c); ink.light.read(state)
    val art=TerrainArt(ink)
    fun clean()=ink.paint.run { alpha==255 && shader==null && colorFilter==null && !isFilterBitmap &&
        style==android.graphics.Paint.Style.FILL && c.depth==0 }
    ink.glow(1f,1f,2f,59); ink.wash(ink.river,100f,100f,70,true)
    check("glow and lit river wash restore opaque paint",clean())
    val tile=state.tile(4,4)!!; tile.flooded=true; tile.floodDepth=.9f; tile.mud=.6f
    art.overlay(tile); ink.resetOpaque()
    check("flood overlay reset clears alpha and stroke",clean())
    art.base(state,45f,1,5,1,5); art.base(state,45f,1,5,1,5)
    check("terrain atlas reused without leaking filters",clean() && !ink.neutral && art.builds==1)
    fun center(kind:TileType):Int {
        for(y in 3..5) for(x in 3..5) state.tile(x,y)!!.type=kind
        art.base(state,90f,4,4,4,4)
        return c.lastFill
    }
    val colors=listOf(center(TileType.GRASS),center(TileType.FARM),center(TileType.POND),ink.light.tint(0x094873))
    check("midnight grass farm pond river distinct after CharLight",colors.indices.all { i ->
        (0 until i).all { j -> TerrainPalette.colorDistance(colors[i],colors[j])>=TerrainPalette.MIN_NIGHT_DISTANCE }
    })
}

private fun auditRecords() {
    val g=GameState().apply { generate() }; val start=g.taka
    val initial=g.stats.totalEarned
    Living.spawnGuest(g,GuestKind.TRADER,Random(21))
    check("guest proceeds recorded even if saved before tick",g.taka>start && g.reload().stats.totalEarned-initial==(g.taka-start).toLong())
    Simulation.takeLoan(g,"ঋণ",500)
    val text=SaveManager.serialize(g)
    for(key in listOf("buildings","villagers","animals","families","loans")) {
        val o=JSONObject(text); o.getJSONArray(key).put(0,"broken")
        check("damaged $key record cannot disappear on reload",SaveManager.parseForTest(o.toString())==null)
    }
    for((key,field) in listOf("families" to "savings","loans" to "balance","loans" to "principal")) {
        val o=JSONObject(text); o.getJSONArray(key).getJSONObject(0).put(field,"unreadable")
        check("invalid $key $field triggers recovery",SaveManager.parseForTest(o.toString())==null)
    }
    val damaged=JSONObject(text); damaged.getJSONObject("economy").put("fund","broken")
    check("unreadable village fund protected",SaveManager.parseForTest(damaged.toString())==null)
    val barn=meadow(); barn.built(BuildingType.BARN); barn.dayFraction=.5f
    val cow=Animal(AnimalKind.COW,3.5f,3.5f,3,3); barn.animals.add(cow)
    barn.weather.kind=WeatherKind.RAIN; repeat(2) { EntitySystem.updateKinematics(barn,.1f) }
    check("daytime rain means shelter without night sleep",cow.anim==AnimState.IDLE)
    barn.dayFraction=.01f; EntitySystem.updateKinematics(barn,.1f)
    check("night in barn means sleep",cow.anim==AnimState.SLEEP)
}

private fun auditYearAndRiver() {
    val g=meadow(); g.economy.tradeFactorPct=78
    check("two quotes agree before first market day",Good.values().all { Economy.currentPrice(g,it)==MarketBrain.quote(g,it) })
    for (good in Good.values()) g.economy.priceHistory[good]=mutableListOf(PricePoint(g.dayAbs(),good.basePrice*220/100))
    g.ricePrice=99
    check("boat export respects 220 percent ceiling",Good.values().all { Economy.exportPrice(g,it)*100<=it.basePrice*220 })
    g.day++
    check("yesterday's quote expires before close",Good.values().all { Economy.currentPrice(g,it)==MarketBrain.quote(g,it) })
    val field=g.tile(3,3)!!; field.type=TileType.FARM; field.crop=.5f
    val hint=Simulation.applyTool(g,Tool.HARVEST,3,3).orEmpty()
    check("unripe field explains hammer action", "🔨" in hint && "ছুঁলেই" !in hint)
    val main=File("app/src/main/java/com/sabbir/sonargram/MainActivity.kt").readText()
    check("journal no longer promises only three endings",StoryArc.ENDINGS.size==5 && "তিনটি সমাপ্তির" !in main)
    for (map in Maps.CATALOG) {
        val area=GameState().apply { mapId=map.id; generate() }
        val wet=(0 until 360).all { degrees ->
            area.boatAngle=Math.toRadians(degrees.toDouble()).toFloat()
            val (x,y)=Simulation.boatPos(area)
            area.tile(x.toInt(),y.toInt())?.type==TileType.WATER
        }
        check("river boat stays in water around "+map.id,wet)
    }
    val dock=GameState().apply { mapId="dweep_char"; generate() }
    val bank=dock.tiles[48].last { it.type!=TileType.WATER }
    val pier=dock.built(BuildingType.GHAT,bank.x,bank.y)
    dock.boatAngle=0f
    repeat(160) { Simulation.tick(dock,.25f) }
    val (x,y)=Simulation.boatPos(dock)
    check("docked boat actually alongside jetty",dock.boatDocked && dock.tile(x.toInt(),y.toInt())?.type==TileType.WATER &&
        kotlin.math.hypot(x-pier.x-.5f,y-pier.y-.5f)<1.6f)
    val restored=dock.reload(); val (rx,ry)=Simulation.boatPos(restored)
    check("moored boat remains by the jetty on reload",kotlin.math.hypot(rx-pier.x-.5f,ry-pier.y-.5f)<1.6f)
    val cruise=GameState().apply { mapId="lobon_char"; generate() }
    var last=Simulation.boatPos(cruise); var sailing=true; var travelled=0f
    repeat(900) {
        Simulation.tick(cruise,.25f); val pos=Simulation.boatPos(cruise)
        val distance=kotlin.math.hypot(pos.first-last.first,pos.second-last.second)
        sailing=sailing && distance<=.65f && cruise.tile(pos.first.toInt(),pos.second.toInt())?.type==TileType.WATER
        travelled+=distance; last=pos
    }
    check("boat route on large island stays wet without jumps or stalls",sailing && travelled>100f)
    val year=GameState().apply { generate(); rice=10000; speed=3 }
    val day=year.dayAbs(); var valid=true
    repeat(360 * 1440 / (5 * 3)) {
        Simulation.tick(year,5f)
        valid=valid && year.taka>=0 && year.rice>=0 && year.population==year.villagers.size && year.population in 4..64 &&
            year.happiness in 0..100 && year.dayFraction in 0f..1f && year.day in 1..30 && year.month in 0..11
    }
    check("360 days of continuous simulation keep core invariants",valid && year.dayAbs()==day+360)
}
