package com.sabbir.sonargram

import kotlin.math.*
import java.math.BigInteger

internal fun GameState.words(bn:String,en:String)=if(L10n.isEn(this)) en else bn
internal fun GameState.number(n:Any)=if(L10n.isEn(this)) n.toString() else bnText(n.toString())
internal fun GameState.dateOf(abs:Int):String {
    val n=(abs-1).coerceAtLeast(0)
    return number(n%30+1)+" "+L10n.monthLabel(this,n/30%12)+" · "+number(n/360+1)
}

internal object Forecast {
    data class Day(val date:Int,val wages:Map<WorkerRole,Int>,val shops:Int,val sales:Int,val farm:Int,
        val supplies:Int,val tax:Int,val bank:Int,val debts:Int,val interest:Int,val cash:BigInteger,val short:Boolean) {
        val income get()=shops+sales+farm
        val expense get()=wages.values.sum()+supplies+tax+bank+debts
    }
    fun week(source:GameState):List<Day> {
        val g=SaveManager.projection(source)
        var cash=source.works.wallet.balance()
        var fields=source.farmTiles().count { it.crop<0 && !it.flooded }
        var ponds=source.tiles.sumOf { row-> row.count { it.type==TileType.POND && it.fish<0f &&
            (Simulation.walkable(source,it.x-1,it.y)||Simulation.walkable(source,it.x+1,it.y)||
                Simulation.walkable(source,it.x,it.y-1)||Simulation.walkable(source,it.x,it.y+1)) } }
        val trees=ArrayDeque<Int>()
        for(row in source.tiles) for(t in row) if(t.tree && t.treeGrowth==1f && !t.flooded)
            trees.add(source.v12.tileTree[V12.idx(t.x,t.y)]?.cost ?: 15)
        val wages=WorkerRole.entries.associateWith { role -> g.workers.sumOf { if(it.role==role) it.wage else 0 } }
        fun capacity(role:WorkerRole)=g.workers.sumOf { if(it.role==role) it.dailyLimit else 0 }
        return List(7) { step ->
            val date=source.dayAbs()+step+1
            g.day=(date-1)%30+1; g.month=(date-1)/30%12; g.year=(date-1)/360+1
            g.works.wallet.settle()
            val wage=wages.values.sum(); val early=cash<wage.toBigInteger()
            g.taka=max(0,g.taka-wage)
            val before=g.works.wallet.balance()
            val (market,farm)=Simulation.tradingDay(g)
            val upgrades=g.works.dailyIncome(); g.works.wallet.credit(upgrades); g.economy.businessIncomeMonth+=upgrades
            val tax=if(g.day==1) { val old=g.works.wallet.balance(); Economy.collectTax(g); (old-g.works.wallet.balance()).toInt() } else 0
            val sales=market+V12.tradeCrops(g)
            val power=V12.powerLevel(g)
            val solar=(V12.solarPanels(g)*18*power).roundToInt()+if(g.countBuilt(BuildingType.MARKET)>0) (30*power).roundToInt() else 0
            val fair=if(g.month in listOf(0,8) && g.day==15 && g.countBuilt(BuildingType.MARKET)>0) 200+5*g.population else 0
            val shops=(g.works.wallet.balance()-before).toInt()+tax-sales-farm+solar+fair
            g.works.wallet.credit(solar+fair); g.economy.businessIncomeMonth+=solar+fair
            if(g.economy.boatRepairDays>0) g.economy.boatRepairDays--
            if(g.economy.tradeDockedDays>0) g.economy.tradeDockedDays--
            val bank=if(g.v12.bankLoan>0 && g.v12.bankDueDayAbs in 1..date) g.v12.instalmentDue().also { g.v12.bankDueDayAbs=date+30 } else 0
            var debts=0; var interest=0
            for(loan in g.activeLoans()) {
                if(g.day==1) {
                    val extra=min(10000000-loan.balance,(loan.balance.toLong()*loan.interestPctPerMonth/100).toInt())
                    interest+=extra; loan.balance+=extra
                }
                if((loan.dueYear-1)*360+loan.dueMonth*30+loan.dueDay<=date) { debts+=loan.balance; loan.active=false }
            }
            var supplies=0
            repeat(min(fields,capacity(WorkerRole.FIELD))) { fields--; if(!Economy.consumeSeedPack(g,CropKind.RICE)) supplies+=g.config.seedCost(CropKind.RICE.seedCost) }
            repeat(min(ponds,capacity(WorkerRole.FISH))) { ponds--; supplies+=Kit.STOCK.cash }
            repeat(min(trees.size,capacity(WorkerRole.WOOD))) { supplies+=trees.removeFirst() }
            g.taka=max(0,g.taka-bank-debts-supplies)
            cash+=(shops+sales+farm-wage-bank-debts-tax-supplies).toBigInteger()
            Day(date,wages,shops,sales,farm,supplies,tax,bank,debts,interest,cash,early || cash.signum()<0)
        }
    }
}

internal object Seeds {
    fun grade(f:Float)=when { f>1f -> 1; f<.8f -> -1; else -> 0 }
    fun multiplier(f:Float)=when(grade(f)) { 1->1.06f; -1->.89f; else->1f }
    data class Seed(val kit:Kit,val base:CropKind?,val extra:V12Crop?) {
        fun rate(month:Int)=extra?.seasonFactor(month) ?: Simulation.seasonFactor(month,base!!)
        fun water()=extra?.let { .55f+it.floodTolerance*.3f } ?: when(base) { CropKind.RICE->.8f; CropKind.VEG->.57f; else->.42f }
        fun hint(g:GameState)=when(grade(rate(g.month))) {
            1->g.words("★ এখন ভালো","★ Best now"); -1->g.words("△ এখন নয়","△ Poor now"); else->g.words("• চলবে","• Fair")
        }
        fun detail(g:GameState):String=with(g) {
            val best=(0..11).filter { grade(rate(it))==1 }.joinToString(", ") { L10n.monthLabel(g,it) }
            val days=(extra?.growSec ?: base!!.growSec)*FieldCare.GROWTH_SLOWDOWN/(rate(month)*config.cropGrowMultiplier*DayNight.DAY_SECONDS)
            val amount=(((extra?.yieldAmt ?: base!!.yieldAmt)*mapDef().yieldBonus).toInt()*multiplier(rate(month))).roundToInt()
            val price=extra?.let { Economy.cropPrice(g,it) } ?: Economy.currentPrice(g,Good.valueOf(kit.name))
            words(kit.bn,kit.en)+"   "+hint(g)+"\n"+words("সেরা বপন ","Best sowing ")+best+"\n"+
                number((days*100).roundToInt()/100.0)+words(" দিন · আর্দ্রতা "," days · moisture ")+number((100*water()).roundToInt())+"% · "+words("ফলন ","Yield ")+number(amount)+" · ৳"+number(price)+words(" প্রতি একক"," per unit")
        }
    }
    val all=CropKind.entries.map { Seed(Kit.valueOf(it.name),it,null) }+V12Crop.entries.map { Seed(Kit.valueOf(it.name),null,it) }
    fun forKit(k:Kit)=all.firstOrNull { it.kit==k }
}

internal object FamilyTree {
    data class Branch(val id:Int,val generation:Int,val parents:Set<Int>,val spouses:Set<Int>,val children:Set<Int>,val siblings:Set<Int>)
    fun branches(g:GameState,f:Family):List<Branch> {
        val parents=mutableMapOf<Int,MutableSet<Int>>(); val spouses=mutableMapOf<Int,MutableSet<Int>>()
        val siblings=mutableMapOf<Int,MutableSet<Int>>()
        fun link(map:MutableMap<Int,MutableSet<Int>>,x:Int,y:Int) { map.getOrPut(x) { linkedSetOf() }.add(y) }
        for(r in g.relationships) when(r.kind) {
            RelationKind.PARENT->link(parents,r.bId,r.aId)
            RelationKind.CHILD->link(parents,r.aId,r.bId)
            RelationKind.SPOUSE->{ link(spouses,r.aId,r.bId); link(spouses,r.bId,r.aId) }
            RelationKind.SIBLING->{ link(siblings,r.aId,r.bId); link(siblings,r.bId,r.aId) }
            else->Unit
        }
        val ids=f.memberIds.toMutableSet()
        for(m in g.lifeMemories) if(g.relationships.any { (it.aId==m.id && it.bId in ids || it.bId==m.id && it.aId in ids) && it.kind !in listOf(RelationKind.FRIEND,RelationKind.RIVAL) }) ids.add(m.id)
        val gen=mutableMapOf<Int,Int>()
        for(id in ids) if(id !in gen) {
            val q=ArrayDeque<Int>(); q.add(id); gen[id]=0
            while(q.isNotEmpty()) {
                val i=q.removeFirst(); val n=gen.getValue(i)
                fun add(j:Int,d:Int) { if(j in ids && j !in gen) { gen[j]=d; q.add(j) } }
                parents[i]?.forEach { add(it,n-1) }; spouses[i]?.forEach { add(it,n) }; siblings[i]?.forEach { add(it,n) }
                for((child,p) in parents) if(i in p) add(child,n+1)
            }
        }
        val top=gen.values.minOrNull() ?: 0
        return ids.map { id -> Branch(id,gen.getValue(id)-top,parents[id].orEmpty(),spouses[id].orEmpty(),parents.filterValues { id in it }.keys,siblings[id].orEmpty()) }.sortedBy { it.generation }
    }
}

internal object Festivals {
    data class Fair(val month:Int,val day:Int,val name:Words,val story:Words,val goal:Words,val ready:(GameState)->Boolean) {
        fun active(g:GameState)=g.day==day && g.month==month
        fun claimed(g:GameState)=stamp(g) in g.story.flags
        private fun stamp(g:GameState)="season.$month."+g.year
        fun claim(g:GameState):Boolean=synchronized(g) {
            if(!active(g) || claimed(g) || !ready(g)) return@synchronized false
            g.story.flags.removeAll { it.startsWith("season.$month.") }; g.story.flags.add(stamp(g))
            g.works.wallet.earnTokens(g.config.festivalTokenReward); true
        }
    }
    val all=listOf(
        Fair(0,8,Words("আমের শরবত","Mango coolers"),Words("বটতলায় পথিকদের জন্য কলস সাজাল রূপা।","Rupa sets out cool pitchers for travellers under the banyan."),Words("৩ ফল রাখুন","Have 3 fruit")){it.fruit>=3},
        Fair(2,12,Words("বর্ষার জাল","Monsoon nets"),Words("নতুন জালে প্রথম মাছ পেলে সবার পাতে ঝোল।","The first catch in the new net will feed the whole lane."),Words("৫ মাছ রাখুন","Have 5 fish")){it.fishStock>=5},
        Fair(4,18,Words("কাশবনের ঘুড়ি","Kites over the reeds"),Words("সেলিম সুতো এনেছে। শিশুরা খোলা মাঠ খুঁজছে।","Selim has brought twine. The children need an open field."),Words("খেলার মাঠ তৈরি রাখুন","Have a playground")){it.countBuilt(BuildingType.PLAYGROUND)>0},
        Fair(6,21,Words("সোনালি আঁটি","Golden sheaves"),Words("ধানের আঁটি দিয়ে তোরণ গাঁথবেন দাদি।","Grandmother plans a gateway woven from sheaves."),Words("৩০ ধান রাখুন","Have 30 rice")){it.rice>=30},
        Fair(8,9,Words("পুলি পিঠার রাত","Dumplings at dusk"),Words("গরম পুলি ভাগ করতে চায়ের দোকানে ডাক পড়েছে।","Neighbours gather at the tea stall to share warm rice dumplings."),Words("চায়ের দোকান ও ১০ ধান","Have tea stall and 10 rice")){it.rice>=10 && it.countBuilt(BuildingType.TEASTALL)>0},
        Fair(10,6,Words("হলুদ মালা","Garlands of gold"),Words("সরিষার হলুদে উঠান সাজাবে রোজিনা।","Rojina is decking the courtyard in mustard gold."),Words("৫ সরিষা রাখুন","Have 5 mustard")){it.mustard>=5})
    fun today(g:GameState)=all[g.month.coerceIn(0,11)/2].takeIf { it.active(g) }
}
