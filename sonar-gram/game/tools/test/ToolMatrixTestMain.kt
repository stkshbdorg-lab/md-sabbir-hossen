package com.sabbir.sonargram

import android.graphics.Canvas
import kotlin.random.Random

private fun toolVillage() = GameState().apply {
    for(row in tiles) for(t in row) { t.type=TileType.GRASS; t.height=2f }
    villagers.add(Villager(10.5f,10.5f,"সুমি",10).apply { id=1; age=28; familyId=1; job="কৃষক" })
    families.add(Family(1,"কৃষক").apply { memberIds.add(1); savings=500 })
    population=1; nextVillagerId=2; nextFamilyId=2; level=6; taka=10000; wood=1000
    works.wallet.redeem("SABBIR")
    // Keep the acquisition of the first-tree badge separate from the planting fee.
    unlockAchievement("plant_tree")
}
private fun GameState.place(type:BuildingType,x:Int=4,y:Int=4) =
    Building(type,x,y).apply { progress=1f; buildings.add(this) }

private class Scenario(val k:Kit) {
    val g=toolVillage()
    val t=g.tile(4,4)!!
    val i=V12.idx(4,4)
    val v=g.villagers.single()
    val crop=V12Crop.values().find { it.name==k.name }
    val tree=V12Tree.values().find { it.name==k.name }
    val sale=V12Crop.values().find { "SELL_"+it.name==k.name }
    val item=ShopItem.values().find { it.name==k.name }
    val good=Good.values().find { "SELL_"+it.name==k.name }
    val building=BuildingType.values().find { it.name==k.name || k==Kit.BANKBLDG && it==BuildingType.BANK }
    val animal=AnimalKind.values().find { it.name==k.name }
    val job=VillageWorks.Job.values().find { it.name==k.name }
    val chain=g.life.chain.lots.getValue(Ware.RICE)
    val fund=g.life.fund
    val baseMoney=10000
    var cash=k.cash; var timber=k.wood; var gain=0; var recovered=0
    fun river() { g.tile(3,4)!!.type=TileType.WATER }
    init {
        when {
            k.rule==Rule.BUILD -> {
                if(k==Kit.GHAT) river()
                if(k!=Kit.TENT) { cash=building!!.cost; timber=building.wood }
            }
            k.rule==Rule.SITE -> { cash=job!!.taka; timber=job.wood }
            item!=null -> { g.place(BuildingType.MARKET); cash=item.basePrice }
            animal!=null -> { g.place(BuildingType.BARN); cash=animal.cost }
            good!=null -> {
                g.place(BuildingType.MARKET); if(good!=Good.WOOD) Economy.addStock(g,good,55)
                Economy.updatePrices(g); gain=Economy.currentPrice(g,good)
            }
            sale!=null -> { g.place(BuildingType.MARKET); g.v12.cropStock[sale]=8; gain=sale.basePrice }
            crop!=null -> { t.type=TileType.FARM; cash=crop.seedCost }
            tree!=null -> cash=tree.cost
        }
        when(k) {
            Kit.SELECT -> { t.type=TileType.POND; t.fish=1f }
            Kit.DEMOLISH -> { g.place(BuildingType.HOUSE); recovered=10 }
            Kit.REPAIR -> { g.place(BuildingType.EMBANK); t.erosion=.8f }
            Kit.LEVEL -> t.height=3f
            Kit.COLLECT -> { t.type=TileType.WATER; g.floaters.add(Floater(FloaterKind.LOG,4.5f,4.5f,4)); recovered=6 }
            Kit.BRIDGE -> t.type=TileType.WATER
            Kit.IRRIGATE -> { t.type=TileType.FARM; river() }
            Kit.UPGRADE -> { g.place(BuildingType.HOUSE); cash=95; timber=10 }
            Kit.RICE,Kit.VEG,Kit.MUSTARD,Kit.MULCH -> t.type=TileType.FARM
            Kit.HARVEST -> { t.type=TileType.FARM; t.crop=1f }
            Kit.STOCK -> t.type=TileType.POND
            Kit.CATCH -> { t.type=TileType.POND; t.fish=1f; g.pondLevel=.75f }
            Kit.DRAIN -> t.mud=.7f
            Kit.PROP -> { river(); t.erosion=.8f }
            Kit.PRUNE -> { t.tree=true; t.treeGrowth=.5f }
            Kit.PICK -> { t.tree=true; t.fruit=.9f }
            Kit.WEED -> { t.type=TileType.FARM; t.crop=.5f }
            Kit.FEED -> { t.type=TileType.POND; t.fish=.5f }
            Kit.HEAL -> { g.place(BuildingType.CLINIC); v.sickDays=2; v.health=60 }
            Kit.LESSON -> g.place(BuildingType.SCHOOL)
            Kit.PATH -> t.type=TileType.ROAD
            Kit.LANTERN -> { g.place(BuildingType.HOUSE); v.mood=65 }
            Kit.REMOVE -> { river(); V12.digCanal(g,4,4); g.taka=baseMoney }
            Kit.CANAL -> river()
            Kit.CANAL_BUY,Kit.CANAL_SEND -> {
                river(); V12.digCanal(g,4,4); V12.digCanal(g,5,4); g.place(BuildingType.MARKET,6,4)
                if (k==Kit.CANAL_SEND) ToolCatalog(g.works).run { kotlin.check(confirm(preview(Kit.CANAL_BUY,4,4)).success) }
                g.taka=baseMoney
            }
            Kit.BANK_DEPOSIT,Kit.BANK_WITHDRAW,Kit.BANK_REPAY,Kit.BANK_BORROW -> {
                g.place(BuildingType.BANK)
                if(k==Kit.BANK_WITHDRAW) { g.v12.bankSavings=500; gain=500 }
                if(k==Kit.BANK_BORROW) gain=1000
                if(k==Kit.BANK_REPAY) { V12.bankBorrow(g,1000); g.taka=baseMoney; cash=187 }
            }
            Kit.BOAT_BUY,Kit.BOAT_SEND,Kit.NEIGHBOR_TRADE -> {
                river(); g.place(BuildingType.GHAT)
                if(k==Kit.BOAT_SEND) g.v12.hasBoat=true
                if(k==Kit.NEIGHBOR_TRADE) { chain.store=6.0; cash=12 }
            }
            Kit.FUND_PROJECT -> g.economy.fund=1500
            Kit.TRAIN -> g.place(BuildingType.SCHOOL)
            Kit.PREPARE -> g.life.disaster.alert=Hazard.FLOOD
            else -> Unit
        }
    }
    val course = if (k==Kit.TRAIN) g.life.skills.suggest(v,g.life.chain.market) else null
    val trainingCost = if(course==v.job) 45 else 95
    fun effect(before:Int)=when {
        k.rule==Rule.BUILD -> g.buildingAt(4,4)?.let { it.type==building && it.progress<1f }==true
        k.rule==Rule.SOW -> t.crop==0f && t.cropKind.name==k.name
        item!=null -> g.economy.stock(item)==1 && (k!=Kit.NET || g.economy.netUses==12)
        animal!=null -> g.animals.singleOrNull()?.let { it.kind==animal && it.homeX==4 && it.homeY==4 }==true
        good!=null -> Economy.stockOf(g,good)==before-1
        crop!=null -> t.crop==0f && g.v12.tileCrop[i]==crop
        sale!=null -> g.v12.stock(sale)==7
        tree!=null -> t.tree && g.v12.tileTree[i]==tree && t.treeGrowth in 0f..0.2f
        else -> when(k) {
            Kit.DEMOLISH -> g.buildingAt(4,4)==null
            Kit.TREE -> t.tree && t.treeGrowth==.08f
            Kit.REPAIR,Kit.PROP -> t.erosion in .299f..0.301f
            Kit.LEVEL -> t.height==2.5f
            Kit.COLLECT -> g.floaters.isEmpty()
            Kit.POND -> t.type==TileType.POND && t.height<0f
            Kit.BRIDGE,Kit.SOLAR,Kit.IRRIGATE -> g.works.at(t)==job
            Kit.UPGRADE -> g.works.level(g.buildingAt(4,4)!!)==2
            Kit.ROAD -> t.type==TileType.ROAD
            Kit.FARM -> t.type==TileType.FARM
            Kit.HARVEST -> t.crop<0f && g.rice==60 && g.harvested==1
            Kit.STOCK -> t.fish==0f
            Kit.CATCH -> t.fish<0f && g.fishStock==8
            Kit.COMPOST -> t.fertility==.65f
            Kit.MULCH -> t.mud==.55f
            Kit.DRAIN -> t.mud==0f
            Kit.PRUNE -> t.treeGrowth==.65f
            Kit.PICK -> t.fruit==0f && g.fruit==3
            Kit.WEED -> t.crop==.58f
            Kit.FEED -> t.fish==.6f
            Kit.HEAL -> v.sickDays==1 && v.health==70
            Kit.LESSON -> g.economy.schoolBoostDays==7
            Kit.PATH -> g.economy.roadBoostDays==7
            Kit.LANTERN -> v.mood==70
            Kit.REMOVE -> i !in g.v12.canals
            Kit.CANAL -> g.v12.flowing(g,i)
            Kit.CANAL_BUY -> g.canalBoat.owned && g.canalBoat.at(4,4)
            Kit.CANAL_SEND -> g.canalBoat.sailing && g.canalBoat.cargo==5 && g.rice==35
            Kit.BANK_DEPOSIT -> g.v12.bankSavings==500
            Kit.BANK_WITHDRAW -> g.v12.bankSavings==0
            Kit.BANK_REPAY -> g.v12.bankLoan==933
            Kit.BANK_BORROW -> g.v12.bankLoan==1120
            Kit.BOAT_BUY -> g.v12.hasBoat
            Kit.BOAT_SEND -> g.rice==10 && g.v12.boatDaysLeft==3 && g.v12.boatPendingIncome==2250
            Kit.FUND_DONATE -> g.economy.fund==500
            Kit.FUND_PROJECT -> fund.remaining[Works.ROAD]==12 && g.economy.fund==1050
            Kit.TRAIN -> course!=null && g.life.skills.courses[v.id]?.job==course && g.families.single().savings==500-trainingCost
            Kit.PREPARE -> g.life.disaster.steps==1 && g.rice==35
            Kit.NEIGHBOR_TRADE -> g.life.trade.trip?.qty==3 && chain.store==3.0
            else -> false
        }
    }
}

private fun String.hasBangla()=any { it in 'অ'..'হ' }
fun toolMatrixTests() {
    for (kit in listOf(Kit.PICK,Kit.COLLECT,Kit.DEMOLISH)) with(Scenario(kit)) {
        g.fruit=1_000_000; g.wood=1_000_000
        val cat=ToolCatalog(g.works); val prior=SaveManager.serialize(g)
        val r=cat.confirm(cat.preview(kit,4,4))
        check("$kit rejects full storage without loss", !r.success && r.message.hasBangla() && SaveManager.serialize(g)==prior)
    }
    with(Scenario(Kit.NEIGHBOR_TRADE)) {
        val cat=ToolCatalog(g.works)
        fun offer()=cat.preview(k,4,4)
        chain.store=0.0
        check("no cargo preview", offer().error?.hasBangla()==true)
        g.life.chain.lots.getValue(Ware.WOOD).store=4.0
        val old=offer()
        check("wood port charges 24",old.cash==24)
        g.life.chain.lots.getValue(Ware.EGG).store=4.0
        g.taka=17
        check("insufficient freight fee",offer().error?.contains("টাকা")==true)
        g.taka=18
        check("reject stale port", !cat.confirm(old).success && g.taka==18 && g.life.trade.trip==null)
        val cheap=offer()
        check("eligible alternative port",cheap.cash==18 && cat.confirm(cheap).success && g.life.trade.trip?.port==2 && g.taka==0)
    }
    with(Scenario(Kit.PREPARE)) {
        g.rice=0
        val cat=ToolCatalog(g.works); val q=cat.preview(k,4,4)
        check("alternate disaster supplies", q.wood==6 && cat.confirm(q).success && g.wood==994)
    }
    val tools=Kit.values()
    check("108 action kits and one inspection card",tools.size==109 && tools.count { it!=Kit.SELECT }==108)
    for (k in tools) with(Scenario(k)) {
        val p=VillagePanels(g.works); val c=Canvas(1280,720); val marks=BuildMarks()
        fun draw() { c.labels.clear(); p.draw(c,1f,.1f) }
        draw()
        val (tabX,tabY)=c.labels.getValue(k.category.bn)
        p.tap(tabX,tabY); draw()
        for (page in 1..tools.size) {
            if (k.bn in c.labels) break
            val next=c.labels["›"] ?: break
            p.tap(next.first,next.second); draw()
        }
        check("$k reachable from category and paging", k.bn in c.labels)
        val (x,y)=c.labels.getValue(k.bn)
        check("$k card select cancel reselect",p.tap(x,y) && p.selectedKit()==k && p.tap(x,y) && p.selectedKit()==null && p.tap(x,y) && p.selectedKit()==k)
        val tokens=g.works.wallet.tokens; val oldWood=g.wood; val oldCash=g.taka
        val before=good?.let { Economy.stockOf(g,it) } ?: 0
        val state=SaveManager.serialize(g)
        if (k==Kit.SELECT) {
            p.toggleMark(marks,4 to 4)
            val rejected=p.paintAt(4,4)
            check("SELECT inspect without ghost hammer or charge",marks.tiles.isEmpty() && Inspector.describe(g,4,4)!=null &&
                !rejected.first && rejected.second.hasBangla() && state==SaveManager.serialize(g))
            return@with
        }
        val quote=ToolCatalog(g.works).preview(k,4,4)
        val display=p.costAt(4,4)
        check("$k preview exact debit",quote.error==null && quote.cash==cash && quote.wood==timber &&
            (cash==0 || bn(cash) in display) && (timber==0 || bn(timber) in display) && (k!=Kit.LANTERN || "৫০" in display))
        when (k) {
            Kit.FUND_PROJECT -> check("project quotes fund", "৪৫০" in display && "তহবিল" in display)
            Kit.TRAIN -> check("course quotes family fee", bn(trainingCost) in display && "পরিবার" in display)
            Kit.PREPARE -> check("disaster quotes rice", "৫" in display && "ধান" in display)
            Kit.BOAT_SEND -> check("cargo quotes quantity", "৩০" in display)
            else -> Unit
        }
        p.toggleMark(marks,4 to 4)
        c.labels.clear(); p.drawMarks(c,marks,1f,1f,60f)
        val ghost=c.labels[k.icon]
        p.toggleMark(marks,4 to 4)
        c.labels.clear(); p.drawMarks(c,marks,1f,1f,60f)
        check("$k ghost draws at site and clears", ghost?.first==210f && ghost.second in 180f..240f && c.labels.isEmpty() && marks.tiles.isEmpty())
        p.toggleMark(marks,4 to 4)
        check("$k ghost toggles without mutation",marks.tiles.single()==4 to 4 && state==SaveManager.serialize(g))
        fun build()=marks.build(k) { a,b -> p.paintAt(a,b) }
        val result=build()
        check("$k hammer effect once",result.done==1 && result.failure.isEmpty() && marks.tiles.isEmpty() && build().done==0 && effect(before))
        check("$k cash wood tokens settled",g.taka==oldCash-cash+gain && g.wood==oldWood-timber+recovered-(if(k==Kit.SELL_WOOD) 1 else 0) &&
            g.works.wallet.tokens==tokens-(if(k==Kit.LANTERN) 50 else 0).toBigInteger())
        // Use an unsuitable site or missing funds, never just an out-of-map coordinate.
        val invalid=toolVillage(); invalid.taka=0; invalid.wood=0
        invalid.tile(4,4)!!.type=TileType.WATER
        if(k==Kit.BRIDGE) invalid.tile(4,4)!!.type=TileType.GRASS
        val bad=VillagePanels(invalid.works); bad.select(k); bad.draw(c,1f,.1f)
        val prior=SaveManager.serialize(invalid); bad.toggleMark(marks,4 to 4)
        val fail=marks.build(k){a,b -> bad.paintAt(a,b)}
        check("$k Bengali failure retains mark and state",fail.done==0 && fail.failure.hasBangla() && marks.tiles.single()==4 to 4 && prior==SaveManager.serialize(invalid))
    }
}
