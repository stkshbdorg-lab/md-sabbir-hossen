package com.sabbir.sonargram

import android.content.Context
import android.graphics.Canvas
import java.io.File
import org.json.JSONObject

private fun tradeVillage() = GameState().apply {
    for (row in tiles) for (t in row) { t.type=TileType.GRASS; t.height=3f }
    villagers.add(Villager(8.5f,10.5f,"জয়া",3).apply { id=1; age=24; speed=1f })
    nextVillagerId=2; population=1; ensureDefaultSystems()
    questIndex=Story.quests.size; dialogue="test"; dayFraction=.33f
    weather.kind=WeatherKind.CLEAR; weather.changeTimer=500f
    rice=40; taka=15000; wood=500; level=4
}
private fun GameState.built126(type: BuildingType,x: Int,y: Int) {
    buildings.add(Building(type,x,y).apply { progress=1f })
}
private fun GameState.roundTrip() = checkNotNull(SaveManager.parseForTest(SaveManager.serialize(this)))
private class Hammer(val town: GameState,val kit: Kit,x: Int,y: Int) {
    val panels=VillagePanels(town.works)
    val marks=BuildMarks()
    init {
        panels.select(kit); panels.draw(Canvas(1280,720),1f,.1f)
        panels.toggleMark(marks,x to y)
    }
    fun press()=marks.build(kit) { x,y -> panels.paintAt(x,y) }
}
private fun GameState.reject(label: String,k: Kit,x: Int,y: Int,word: String) {
    val state=SaveManager.serialize(this)
    val h=Hammer(this,k,x,y); val r=h.press()
    check("$label in Bengali, keeps mark and charges nothing",r.done==0 && word in r.failure &&
        h.marks.tiles.single()==x to y && state==SaveManager.serialize(this))
}
private fun bridgeFlow() {
    val g=tradeVillage()
    val cat=ToolCatalog(g.works)
    check("Bridge listed in both languages",cat.search("সেতু",Category.ROAD).single()==Kit.BRIDGE &&
        cat.search("Bridge",Category.ROAD).single()==Kit.BRIDGE)
    g.tile(12,0)!!.type=TileType.WATER
    val cut=Hammer(g,Kit.CANAL,12,1)
    for (y in 2 until GameState.H) cut.panels.toggleMark(cut.marks,12 to y)
    check("Dig a full canal by hammer",cut.press().done==GameState.H-1 && Simulation.findPath(g,8,10,16,10).isEmpty())
    g.reject("Bridge on dry ground",Kit.BRIDGE,7,8,"খাল")
    g.built126(BuildingType.HOUSE,6,6)
    g.reject("Bridge on house",Kit.BRIDGE,6,6,"ব্যবহৃত")
    g.taka=179; g.reject("Bridge short cash",Kit.BRIDGE,12,10,"টাকা")
    g.taka=500; g.wood=23; g.reject("Bridge short timber",Kit.BRIDGE,12,10,"কাঠ")
    g.wood=60
    val h=Hammer(g,Kit.BRIDGE,12,10)
    check("Canal deck ghost and price before charging",g.taka==500 && g.wood==60 && h.marks.tiles.size==1 &&
        g.works.at(g.tiles[10][12])==null && h.panels.costAt(12,10)=="৳১৮০ 🪵২৪")
    check("Canal deck debits 180 and 24 once",h.press().done==1 && h.press().done==0 && g.taka==320 && g.wood==36 &&
        g.works.at(g.tiles[10][12])==VillageWorks.Job.BRIDGE && g.v12.flowing(g,V12.idx(12,10)))
    g.reject("Duplicate deck",Kit.BRIDGE,12,10,"ব্যবহৃত")
    val saved=g.roundTrip(); val v=saved.villagers.single()
    v.path.clear(); v.path.addAll(Simulation.findPath(saved,8,10,16,10))
    var safe=true; var crossed=false
    repeat(400) {
        if (v.path.isNotEmpty()) Simulation.followPath(saved,v,.05f)
        val t=saved.tile(v.x.toInt(),v.y.toInt())!!
        if (t.x==12 && t.y==10) crossed=true
        else if (t.type==TileType.WATER || t.type==TileType.POND || V12.idx(t.x,t.y) in saved.v12.canals) safe=false
    }
    check("Live resident crosses only saved canal bridge",safe && crossed && v.x==16.5f &&
        saved.works.at(saved.tiles[10][12])==VillageWorks.Job.BRIDGE)
    val river=Hammer(saved,Kit.BRIDGE,12,0)
    check("River ghost has no charge",saved.taka==320 && saved.wood==36 && saved.works.at(saved.tiles[0][12])==null)
    check("River bridge hammer once and reload",river.press().done==1 && river.press().done==0 && saved.taka==140 &&
        saved.wood==12 && saved.roundTrip().works.let { it.at(it.g.tiles[0][12])==VillageWorks.Job.BRIDGE })
}

private fun canalRender(g: GameState) {
    val render=DepthEngine()
    val phase=g.dayFraction
    for (time in listOf(.5f,0f)) {
        g.dayFraction=time
        val colors=mutableListOf<Int>()
        val canvas=Canvas(1280,720).apply { opaqueColors=colors }
        render.draw(canvas,g,0f,0f,60f,1280,720,null)
        val light=render.ink.light
        val hull=colors.indexOf(light.tint(0x502519))
        val deck=colors.indexOf(light.tint(0xdf9852))
        check("$time opaque boat hull below bridge deck, clean paint",hull>=0 && deck>hull &&
            canvas.depth==0 && render.ink.paint.alpha==255 && render.ink.paint.shader==null)
    }
    g.dayFraction=phase
}

private fun boatFlow() {
    val g=tradeVillage()
    g.reject("Without boat",Kit.CANAL_SEND,5,5,"কিনুন")
    g.reject("No connected canal",Kit.CANAL_BUY,5,5,"খাল")
    g.tiles[5][4].type=TileType.POND
    for (x in 5..11) V12.digCanal(g,x,5)
    g.taka=449; g.reject("Boat price",Kit.CANAL_BUY,5,5,"টাকা")
    g.taka=1000
    val buy=Hammer(g,Kit.CANAL_BUY,5,5)
    check("Boat ghost and purchase",!g.canalBoat.owned && g.taka==1000 && buy.press().done==1 && g.taka==550 && g.canalBoat.at(5,5))
    g.reject("Already owns boat",Kit.CANAL_BUY,5,5,"আছে")
    g.built126(BuildingType.MARKET,15,7)
    g.reject("Unreachable landing",Kit.CANAL_SEND,5,5,"পথ")
    g.tiles[6][11].type=TileType.POND
    for (x in 11..14) g.tiles[7][x].type=TileType.WATER
    g.v12.flowDirty=true
    check("Raised bridge over cargo channel",Hammer(g,Kit.BRIDGE,8,5).press().done==1)
    g.rice=34; g.reject("Keep 30 rice",Kit.CANAL_SEND,5,5,"ধান")
    g.rice=35; g.taka=9; g.reject("Short freight",Kit.CANAL_SEND,5,5,"টাকা")
    g.taka=1000
    Economy.updatePrices(g)
    val pay=6*g.ricePrice
    val send=Hammer(g,Kit.CANAL_SEND,5,5)
    check("Launch quote and mark",bn(pay) in send.panels.costAt(5,5) && g.rice==35 && g.taka==1000)
    check("Launch debits freight and five rice exactly once",send.press().done==1 && send.press().done==0 && g.rice==30 &&
        g.taka==990 && g.canalBoat.cargo==5 && g.canalBoat.payout==pay)
    g.reject("Second launch in transit",Kit.CANAL_SEND,5,5,"পথে")
    canalRender(g)
    var state=g; val seen=mutableSetOf<Int>(); var wet=true; var moved=false; var delayed=true
    for (i in 0..320) {
        Simulation.tick(state,.05f)
        val b=state.canalBoat; val t=state.tile(b.x.toInt(),b.y.toInt())!!
        val ix=V12.idx(t.x,t.y); seen.add(ix)
        if (t.type!=TileType.WATER && t.type!=TileType.POND && !state.v12.flowing(state,ix)) wet=false
        if (b.x>5.5f) moved=true
        if (b.sailing && state.taka!=990) delayed=false
        if (i==24) {
            val desc=Inspector.describe(state,t.x,t.y)!!
            check("Side info contains boat, cargo and route",desc.title.contains("ছোট নৌকা") && desc.lines.any { "৫ ধান" in it } && desc.lines.any { "→" in it })
            val ctx=object: Context() { override val filesDir=File(super.filesDir,"canal126") }
            try {
                val export=SaveManager.exportText(state)
                kotlin.check(SaveManager.importText(ctx,export)!=null)
                state=SaveManager.load(ctx)!!
                val copy=state.canalBoat
                check("Freight export, import and disk resume",copy.sailing && copy.x==b.x && copy.y==b.y && copy.route.contentEquals(b.route) &&
                    copy.cargo==5 && copy.payout==pay && state.rice==30 && state.taka==990)
                val bad=JSONObject(export); bad.getJSONObject("canalBoat").put("cargo",99)
                check("Corrupt boat import preserves good village",SaveManager.importText(ctx,bad.toString())==null && SaveManager.load(ctx)!!.canalBoat.cargo==5)
            } finally { ctx.filesDir.deleteRecursively() }
        }
    }
    check("Dinghy stays wet through turn, deck, pond and river",moved && wet && (5..11).all { V12.idx(it,5) in seen } &&
        V12.idx(11,6) in seen && (11..14).all { V12.idx(it,7) in seen } && seen.size==12)
    check("Only delivery pays quoted amount once",delayed && state.taka==990+pay && state.rice==30 && state.economy.businessIncomeMonth==pay &&
        !state.canalBoat.sailing && state.canalBoat.at(14,7) && state.canalBoat.cargo==0)
    state=state.roundTrip(); Simulation.tick(state,1f)
    check("Canal receipt includes freight once after load",state.voyages.history.single().let {
        it.route== -2 && it.cost==10 && it.profit==pay-10 && it.manifest=="gRICE=5"
    } && state.voyages.profit.toInt()==pay-10)
    check("No duplicate delivery after save",state.taka==990+pay && state.canalBoat.owned && state.canalBoat.payout==0)
    state.rice=35
    check("Second trip launches",Hammer(state,Kit.CANAL_SEND,5,5).press().done==1)
    val cash=state.taka; val due=state.canalBoat.payout
    Simulation.tick(state,.7f); V12.removeCanal(state,7,5)
    check("Broken route lifted and cargo retained",!state.canalBoat.visible && state.canalBoat.cargo==5 && state.rice==30 && state.taka==cash)
    state=state.roundTrip()
    check("Free relaunch on remaining connected canal",Hammer(state,Kit.CANAL_SEND,9,5).press().done==1 && state.rice==30 && state.taka==cash)
    repeat(120) { Simulation.tick(state,.1f) }
    check("Interrupted shipment paid once",state.taka==cash+due && state.canalBoat.cargo==0)
}

private fun boatEdges() {
    val g=tradeVillage()
    val old=JSONObject(SaveManager.serialize(g)); old.remove("workers")
    check("Old village without dinghy has no freight",!old.has("canalBoat") &&
        SaveManager.parseForTest(old.toString())?.canalBoat?.owned==false)
    g.tiles[2][1].type=TileType.POND
    for (x in 2..4) V12.digCanal(g,x,2)
    g.tiles[2][6].type=TileType.WATER
    g.built126(BuildingType.GHAT,7,2)
    g.built126(BuildingType.EMBANK,5,2)
    check("Purchase before port connection",Hammer(g,Kit.CANAL_BUY,2,2).press().done==1)
    g.reject("Embankment breaks the water path",Kit.CANAL_SEND,2,2,"পথ")
    val cat=ToolCatalog(g.works)
    check("Canal trade preview explains blockage",cat.preview(Kit.CANAL_SEND,2,2).error?.contains("পথ")==true)
    Hammer(g,Kit.DEMOLISH,5,2).press(); V12.digCanal(g,5,2)
    val quote=cat.preview(Kit.CANAL_SEND,2,2)
    g.v12.canalSilt[V12.idx(3,2)]=80; g.v12.flowDirty=true
    val cash=g.taka
    check("Silt interrupts quote without charging",quote.error==null && !cat.confirm(quote).success && g.taka==cash && g.rice==40)
    g.reject("Silted launch",Kit.CANAL_SEND,3,2,"পলি")
    g.v12.canalSilt[V12.idx(3,2)]=0; g.v12.flowDirty=true
    g.settings.language=Lang.EN
    val send=Hammer(g,Kit.CANAL_SEND,2,2)
    g.taka=10_000_000; g.rice=1_000_000
    val value=Economy.currentPrice(g,Good.RICE)*6
    check("Full storage can export to jetty",send.press().done==1 && g.rice==999995 && g.canalBoat.cargo==5)
    val info=Inspector.describe(g,2,2)!!
    check("English boat status, cargo and price",info.title.contains("Small boat") && info.lines.any { "5 rice" in it && value.toString() in it })
    repeat(50) { Simulation.tick(g,.1f) }
    check("Delivery to jetty uses wallet above cash ceiling",g.canalBoat.at(6,2) && g.taka==10_000_000 &&
        g.roundTrip().works.wallet.balance()==(9_999_990+value).toBigInteger())
    g.settings.language=Lang.BN
    val trip=Hammer(g,Kit.CANAL_SEND,2,2).press()
    val removal=Hammer(g,Kit.DEMOLISH,3,2).press()
    check("Player sees recovery after removing canal",trip.done==1 && removal.done==1 && "নিরাপদ" in removal.message &&
        !g.canalBoat.visible && g.canalBoat.cargo==5)
}

private fun groceryFlow() {
    val g=tradeVillage()
    val shops=ToolCatalog(g.works).search("",Category.TRADE)
    check("All three shops on first trade page",shops.take(4).containsAll(listOf(Kit.GROCERY,Kit.TEASTALL,Kit.MARKET)) &&
        Kit.GROCERY.bn=="মুদি দোকান" && Kit.GROCERY.en=="Grocery shop")
    g.tiles[3][3].type=TileType.WATER
    g.reject("Grocery on water",Kit.GROCERY,3,3,"ডাঙা")
    g.taka=319; g.reject("Grocery short cash",Kit.GROCERY,8,8,"টাকা")
    g.taka=1000; g.wood=35; g.reject("Grocery short timber",Kit.GROCERY,8,8,"কাঠ")
    g.wood=100; g.rice=30
    val h=Hammer(g,Kit.GROCERY,8,8)
    check("Grocery ghost and cost",g.taka==1000 && g.wood==100 && g.buildingAt(8,8)==null && h.panels.costAt(8,8)=="৳৩২০ 🪵৩৬")
    check("Grocery hammer pays once",h.press().done==1 && h.press().done==0 && g.taka==680 && g.wood==64)
    val shop=g.buildingAt(8,8)!!
    fun dailyRate(town: GameState): Int {
        val before=town.taka
        town.dayFraction=.99999f; Simulation.tick(town,.05f)
        return town.taka-before
    }
    check("No grocery income under construction",shop.progress<1f && dailyRate(g)==0)
    repeat(4) { Simulation.tick(g,5f) }
    check("Complete shop pays 24 per day",shop.progress==1f && dailyRate(g)==24 && g.economy.businessIncomeMonth==24)
    g.reject("Grocery on existing shop",Kit.GROCERY,8,8,"ডাঙা")
    check("Grocery offers upgrade",Inspector.describe(g,8,8)!!.let { it.canUpgrade && it.upgradeCash==160 })
    val before=g.taka
    check("Normal grocery upgrade pays 160 and 12 wood",Hammer(g,Kit.UPGRADE,8,8).press().done==1 &&
        g.taka==before-160 && g.wood==52 && g.works.level(shop)==2)
    check("Tier two pays 36",dailyRate(g)==36)
    val town=g.roundTrip(); val saved=town.buildingAt(8,8)!!
    check("Grocery and level persist",saved.type==BuildingType.GROCERY && town.works.level(saved)==2)
    town.built126(BuildingType.MARKET,12,8)
    Simulation.checkAchievements(town)
    check("Market worker hired for shop",Workers.hire(town,WorkerRole.MARKET).success)
    check("Paid market worker adds 12, wage 35 deducted",dailyRate(town)==48-35)
    town.taka=0
    check("Unpaid market worker has no bonus",dailyRate(town)==36 && town.workers.single().unpaid==1)
    town.settings.language=Lang.EN
    check("English shop details",Inspector.describe(town,8,8)!!.let { "Grocery shop" in it.title && it.lines.any { line -> "market worker" in line } })
}
private fun woodPromo() {
    var g=tradeVillage()
    for ((i,code) in listOf("SABBIR24","sabbir24"," saB-Bir 2-4 ").withIndex()) {
        val r=Simulation.redeemPromo(g,code)
        check("Unlimited wood use "+(i+1),r.success && "২০০০ কাঠ" in r.message && g.wood==500+2000*(i+1) && g.usedPromoCodes.isEmpty())
    }
    g=g.roundTrip()
    check("6000 promo wood survives save",g.wood==6500)
    for (lang in Lang.values()) {
        g.settings.language=lang
        val c=Canvas(1280,720); ResourceHud().draw(c,g,1f,500f,610f)
        check("$lang HUD shows exact wood",(if(lang==Lang.EN) "🪵 Wood 6500" else "🪵 কাঠ ৬৫০০") in c.labels)
    }
    g.settings.language=Lang.BN
    val taka=g.taka; val tokens=g.works.wallet.tokens
    repeat(3) { Simulation.redeemPromo(g,"SABBIR74"); Simulation.redeemPromo(g,"SABBIR") }
    check("Other promos remain unlimited after wood",g.taka==taka+29997 && g.works.wallet.tokens==tokens+6666.toBigInteger() && g.wood==6500)
    g.wood=998001
    val r=Simulation.redeemPromo(g,"SABBIR24")
    check("No partial wood reward, explains storage",!r.success && "জায়গা" in r.message && g.wood==998001)
    g.wood=998000
    check("Retry up to exact cap",Simulation.redeemPromo(g,"SABBIR24").success && g.roundTrip().wood==1_000_000)
    g.wood=Int.MAX_VALUE
    check("No wood overflow",!Simulation.redeemPromo(g,"SABBIR24").success && g.wood==Int.MAX_VALUE)
}
fun canalTradeTests() {
    bridgeFlow(); boatFlow(); boatEdges(); groceryFlow(); woodPromo()
}
