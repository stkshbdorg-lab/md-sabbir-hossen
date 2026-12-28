package com.sabbir.sonargram

import kotlin.math.*
import kotlin.random.Random

/**
 * GPT sim মডিউল (~/workspace/sonar-gram-gpt-sim/) মূল খেলায় মেলানো — v1.2।
 * INTEGRATION.md-র নিরাপদ অংশ: পরিবার-জমি, দক্ষতা/প্রশিক্ষণ, সরবরাহ শৃঙ্খল,
 * মৌসুমি দর, ঋণ-সুনাম, উন্নয়ন প্রকল্প, দুর্যোগ প্রস্তুতি, প্রতিবেশী বাণিজ্য।
 * দ্বিগুণ হিসাব এড়াতে বাদ: FamilyLife-এর নিজস্ব মাসিক জীবনচক্র/বয়স/অসুখ
 * (Living.monthlyLife/healthDaily-ই করে), SkillTraining-এর বেতন
 * (Living.dailyLife দেয়), advance() (শুধু JVM টেস্টের সহায়ক ছিল)।
 * সেভ: optional "sim1" স্ট্রিং, enum নামভিত্তিক, পুরনো v4 সেভ অক্ষত।
 */

// ---- SeasonalMarket.kt ----
enum class Ware(val base:Int,val decay:Double,val harvest:Int) {
 RICE(45,.002,7), VEG(60,.09,8), MUSTARD(90,.005,9), FISH(120,.16,3),
 MILK(34,.12,10), EGG(9,.035,11), WOOD(18,0.0,5)
}
class SeasonalMarket {
 val history=Ware.entries.associateWith { mutableListOf(it.base) }
 fun price(w:Ware)=history.getValue(w).last()
 fun trend(w:Ware):Double {
  val h=history.getValue(w)
  return if(h.size<6) 0.0 else (h.takeLast(3).sum()-h.takeLast(6).take(3).sum())/9.0
 }
 fun season(w:Ware,m:Int)=1-.23*cos((m-w.harvest)*PI/6)
 fun quote(w:Ware,m:Int,supply:Double,demand:Double) {
  if(!supply.isFinite() || !demand.isFinite() || supply<0 || demand<0) return
  val pressure=((1+demand)/(1+supply)).coerceIn(.5,2.0)
  val p=price(w)
  val target=w.base*season(w,m)*sqrt(pressure)
  val h=history.getValue(w)
  h+= (p+.22*(target-p)).roundToInt().coerceIn(w.base/2,w.base*2)
  if(h.size>30) h.removeAt(0)
 }
 fun forecast(w:Ware,g:GameState,days:Int):Double {
  val d=days.coerceIn(0,60)
  val next=(g.month+(g.day-1+d)/30)%12
  return (price(w)*season(w,next)/season(w,g.month)+trend(w)*min(5,d)).coerceIn(.5*w.base,2.0*w.base)
 }
 fun sellIn(w:Ware,g:GameState,room:Double,qty:Double):Int {
  if(qty<=0 || room<qty) return 0
  return (0..60).maxBy { forecast(w,g,it)*(1-w.decay).pow(it)-.06*it }
 }
}

// ---- SkillTraining.kt ----
class SkillTraining(val g:GameState,val works:Set<Works>) {
 data class Course(val job:String,var days:Int,val mentor:Int?)
 val xp=mutableMapOf<Pair<Int,String>,Int>()
 val courses=mutableMapOf<Int,Course>()
 val chosen=mutableMapOf<Int,String>()
 val school get()=Works.SCHOOL in works || g.countBuilt(BuildingType.SCHOOL)>0
 fun level(v:Villager,j:String=v.job)=min(2,(xp[v.id to j]?:0)/180)
 fun allowed(v:Villager,j:String):Boolean {
  val p=Professions.byName(j)
  return p.name==j && p.minAge>=18 && p.name!="অবসর" && v.age in p.minAge..p.maxAge &&
   (p.workplace==null || g.countBuilt(p.workplace)>0 || j=="শিক্ষক" && school)
 }
 fun need(w:Ware)=when(w) {
  Ware.FISH -> "জেলে"
  Ware.MILK,Ware.EGG -> "পশুপালক"
  Ware.WOOD -> "ছুতার"
  else -> "কৃষক"
 }
 fun suggest(v:Villager,m:SeasonalMarket)=Ware.entries.filter{allowed(v,need(it))}
  .maxByOrNull{m.price(it).toDouble()/it.base/(1+g.villagers.count{p->p.job==need(it)})}?.let{need(it)}
 fun train(v:Villager,j:String,teacher:Villager?=null):Boolean {
  val f=g.familyOf(v)?:return false
  val cost=if(j==v.job) 45 else 95
  if(v !in g.villagers || !allowed(v,j) || v.id in courses || f.savings<cost) return false
  if(teacher==null && !school) return false
  if(teacher!=null && (teacher===v || teacher !in g.villagers || teacher.job!=j || level(teacher)<2)) return false
  f.savings-=cost
  courses[v.id]=Course(j,(if(cost==45) 6 else 14)+v.age/10,teacher?.id)
  return true
 }
 fun daily() {
  for(v in g.villagers) {
   chosen[v.id]?.let{if(allowed(v,it)) v.job=it else chosen.remove(v.id)}
   if(v.sickDays>0) continue
   val c=courses[v.id]
   if(c!=null && (!allowed(v,c.job) || (c.mentor!=null && g.villagerById(c.mentor)?.job!=c.job))) courses.remove(v.id)
   if(c!=null && allowed(v,c.job) && (if(c.mentor==null) school else g.villagerById(c.mentor)?.job==c.job)) {
    if(--c.days==0) { v.job=c.job; chosen[v.id]=v.job; courses.remove(v.id) }
   }
   val k=v.id to v.job
   if(allowed(v,v.job)) {
    xp[k]=min(540,(xp[k]?:0)+if(c!=null && c.days==0) 100 else 1)
    // বেতন Living.dailyLife দেয় — এখানে আবার দিলে দ্বিগুণ হতো (v1.2 মেলানো)
   } else if(v.age in 6..17 && school) {
    val key=v.id to "কৃষক"
    xp[key]=min(90,(xp[key]?:0)+1)
   }
  }
 }
}

// ---- SupplyChain.kt ----
class SupplyChain(val g:GameState,val skills:SkillTraining,val market:SeasonalMarket) {
 class Lot(var store:Double=0.0,var transit:Double=0.0,var stall:Double=0.0,var eta:Int=0)
 val lots=Ware.entries.associateWith{Lot()}
 val works get()=skills.works
 var reserved=0
 val room get()=max(0.0,40-reserved+100.0*g.countBuilt(BuildingType.WAREHOUSE)-lots.values.sumOf{it.store})
 fun put(w:Ware,n:Double):Double {
  if(!n.isFinite() || n<=0) return 0.0
  val added=min(room,n)
  lots.getValue(w).store+=added
  return added
 }
 fun spoil() {
  for((w,l) in lots) {
   l.store*=1-w.decay
   l.transit*=1-w.decay
   l.stall*=1-w.decay
   if(l.eta>0 && --l.eta==0) { l.stall+=l.transit; l.transit=0.0 }
  }
 }
 fun quality(w:Ware)=g.villagers.filter{it.job==skills.need(w) && it.sickDays==0}.sumOf{skills.level(it)}.coerceAtMost(4)
 fun daily(output:Double) {
  spoil()
  val rain=g.month in 2..3
  val boat=Works.DOCK in works || g.countBuilt(BuildingType.GHAT)>0
  val road=Works.ROAD in works || g.tiles.any{row->row.any{it.type==TileType.ROAD && !it.flooded}}
  val land=Works.BRIDGE in works || road && (!rain || g.waterLevel<.65f)
  val fair=if(Economy.isFairDay(g)) 1.4 else 1.0
  val workers=g.villagers.count{it.age in 18..67 && it.sickDays==0}
  for((w,l) in lots) {
   val units=when(w) {
    Ware.RICE -> .31*workers
    Ware.VEG,Ware.MUSTARD -> workers*(if(g.month in 7..9) .14 else .07)
    Ware.FISH -> workers*(if(Works.POND in works || rain) .14 else .07)
    Ware.MILK -> .6*g.animals.count{it.kind!=AnimalKind.DUCK && it.collectedDay!=g.dayAbs()-1}
    Ware.EGG -> .8*g.animals.count{it.kind==AnimalKind.DUCK && it.collectedDay!=g.dayAbs()-1}
    Ware.WOOD -> .06*workers
   }
   put(w,min(max(0.0,12-l.store),units*(1+.08*quality(w))*output))
   val demand=fair*g.population*(if(w==Ware.RICE) .22 else .08)
   market.quote(w,g.month,l.stall+.4*l.store,demand)
   if(l.eta==0 && (boat || land) && l.store>.01 && l.stall<demand*2) {
    val fee=if(land) 1 else 2
    val n=min(l.store,if(land) 5.0 else 9.0)
    if(g.economy.fund>=fee && n*market.price(w)>fee*2) {
     g.economy.fund-=fee
     l.transit=n; l.store-=n
     l.eta=if(!land || Works.ROAD in works) 1 else 2
    }
   }
  }
  val basket=Ware.entries.sortedBy{ market.price(it).toDouble()/it.base+(if(it==Ware.RICE) -.17 else 0.0) }
  var fees=0
  for(i in g.families.indices) {
   val f=g.families[(i+g.dayAbs())%g.families.size]
   var budget=min(f.savings,((f.memberIds.size*10+min(35,f.savings/80))*fair).toInt())
   for(w in basket) {
    val l=lots.getValue(w)
    val p=market.price(w)
    val pay=minOf(budget,(l.stall*p).toInt(),(p*.18*f.memberIds.size).toInt())
    l.stall=max(0.0,l.stall-pay.toDouble()/p)
    f.savings-=pay; budget-=pay; fees+=pay
    if(budget==0) break
   }
   f.savings-=max(0,f.savings-1800)/50
  }
  g.economy.fund=min(10000000,g.economy.fund+fees/20)
 }
}

// ---- CreditReputation.kt ----
enum class Source(val pct:Int,val limit:Int,val minRep:Int,val months:Int) {
 PRIVATE(8,900,0,3), BANK(4,2600,55,12), COOP(2,1200,35,6)
}
class Debt(val source:Source,var left:Int,val instalment:Int,var due:Int,var late:Int=0)
class CreditReputation(val g:GameState) {
 val loans=mutableMapOf<Int,Debt>()
 val scores=mutableMapOf<Int,Int>()
 fun score(id:Int)=if(id==0) g.economy.reputation else scores[id]?:60
 fun change(id:Int,d:Int) {
  val n=(score(id)+d).coerceIn(0,100)
  if(id==0) g.economy.reputation=n else scores[id]=n
 }
 fun limit(id:Int,s:Source)=if(score(id)<s.minRep) 0 else s.limit*(50+score(id))/100
 fun rate(id:Int,s:Source)=max(1,s.pct+2-score(id)/25)
 fun borrow(id:Int,s:Source,n:Int):Boolean {
  if(id in loans || n !in 1..limit(id,s)) return false
  if(id==0) {
   if(g.activeLoans().isNotEmpty() || g.taka>10000000-n) return false
   g.taka+=n
  } else {
   val f=g.families.find{it.id==id}?:return false
   if(f.savings>10000000-n) return false
   f.savings+=n
  }
  val total=n+(n*rate(id,s)*s.months+99)/100
  loans[id]=Debt(s,total,(total+s.months-1)/s.months,g.dayAbs()+30)
  return true
 }
 fun pay(id:Int,amount:Int):Int {
  val d=loans[id]?:return 0
  val f=g.families.find{it.id==id}
  val n=minOf(amount,d.left,if(id==0) g.taka else f?.savings?:0)
  if(n<=0) return 0
  if(id==0) g.taka-=n else f!!.savings-=n
  d.left-=n
  if(d.left==0) { loans.remove(id); change(id,6) }
  return n
 }
 fun daily() {
  for((id,d) in loans.toMap()) if(g.dayAbs()>=d.due) {
   val need=min(d.left,d.instalment)
   if(pay(id,need)<need) {
    d.late=min(12,d.late+1)
    change(id,-5)
    g.families.filter{id==0 || it.id==id}.forEach{it.happiness=max(5,it.happiness-3)}
   } else change(id,2)
   d.due=g.dayAbs()+30
  }
 }
 fun relief() {
  for(d in loans.values) { d.left-=d.left/10; d.due=min(d.due+15,g.dayAbs()+45) }
 }
}

// ---- FundProjects.kt ----
enum class Works(val cost:Int,val days:Int,val upkeep:Int,val icon:String) {
 ROAD(450,12,12,"পাকা পথ"), BRIDGE(900,30,25,"সেতু"), SCHOOL(700,22,16,"স্কুল"),
 HOSPITAL(1100,28,24,"হাসপাতাল"), BANK(800,18,15,"বাঁধ"), DOCK(520,14,14,"ঘাট"),
 SOLAR(360,9,8,"বাতি"), POND(400,10,9,"পুকুর")
}
class FundProjects(val g:GameState) {
 val e=g.economy
 val tokens get()=g.works.wallet.tokens
 val remaining=mutableMapOf<Works,Int>()
 val active=mutableSetOf<Works>()
 fun promo(raw:String)=Simulation.redeemPromo(g,raw).success
 fun donate(n:Int,token:Boolean=false):Boolean {
  if(n !in 1..(10000000-e.fund)) return false
  if(token) { if(!g.works.wallet.pay(n)) return false } else if(g.taka>=n) g.taka-=n else return false
  e.fund+=n
  return true
 }
 fun priority(p:Works)=when(p) {
  Works.BANK -> if(g.month in 1..3) 90 else 30
  Works.HOSPITAL -> 30+g.villagers.count{it.sickDays>0}*15
  Works.SCHOOL -> 30+g.villagers.count{it.age in 6..17}*8
  else -> 35+g.families.count{it.happiness<55}
 }
 fun start(p:Works):Boolean {
  if(p in remaining || e.fund<p.cost) return false
  val popular=remaining.keys.let{done->Works.entries.filter{it !in done}.maxOf{priority(it)}}==priority(p)
  e.fund-=p.cost
  remaining[p]=p.days
  for(f in g.families) f.happiness=(f.happiness+if(popular) 4 else -2).coerceIn(0,100)
  return true
 }
 fun daily() {
  for((p,n) in remaining.toMap()) {
   if(n>0) {
    remaining[p]=n-1
    if(n==1) active+=p
   } else if(g.day==1) {
    if(e.fund>=p.upkeep) { e.fund-=p.upkeep; active+=p } else active-=p
   }
  }
  if(g.day==1) {
   val helped=e.helpGivenTotal
   if(e.lastTaxMonthAbs!=g.monthAbs()) Economy.monthlyEconomy(g)
   if(e.helpEnabled && e.helpGivenTotal>helped) e.reputation=min(100,e.reputation+2)
   e.fund-=max(0,e.fund-12000)/10
   e.sanitise()
  }
 }
}

// ---- DisasterPrep.kt ----
enum class Hazard { FLOOD,STORM,DROUGHT,EROSION }
class DisasterPrep(val g:GameState,val projects:FundProjects,val credit:CreditReputation) {
 val damage=mutableMapOf<Int,Int>()
 fun silt(t:Tile) {
  if(t.wasFlooded && !t.flooded && t.type==TileType.FARM)
   t.fertility=finiteClamp(t.fertility+.16f,.45f,0f,1f)
 }
 var alert:Hazard?=null
 var wait=0
 var steps=0
 var recovery=0
 fun warning():Hazard?=when {
  g.month in 2..3 && g.waterLevel>.78f -> Hazard.FLOOD
  g.month in 0..2 && g.weather.windSpeed>10 -> Hazard.STORM
  g.month in 9..11 && g.pondLevel<.45f -> Hazard.DROUGHT
  g.month in 2..5 && g.tiles.any{r->r.any{it.erosion>.6f}} -> Hazard.EROSION
  else -> null
 }
 fun nextStep():Int? = when {
  alert==null -> null
  steps and 1==0 && g.rice>=5 -> 1
  steps and 2==0 && g.wood>=6 -> 2
  steps and 4==0 && g.tiles.any{r->r.any{it.height>.55 && !it.flooded}} -> 4
  else -> null
 }
 fun prepare(bit:Int):Boolean {
  if(alert==null || bit !in listOf(1,2,4) || steps and bit!=0) return false
  when(bit) {
   1 -> if(g.rice>=5) g.rice-=5 else return false
   2 -> if(g.wood>=6) g.wood-=6 else return false
   4 -> if(g.tiles.none{r->r.any{it.height>.55 && !it.flooded}}) return false
  }
  steps=steps or bit
  return true
 }
 fun loss(h:Hazard)= (when(h){Hazard.FLOOD->32; Hazard.STORM->25; Hazard.DROUGHT->21; Hazard.EROSION->28}
  -steps.countOneBits()*5-if(Works.BANK in projects.active && h in listOf(Hazard.FLOOD,Hazard.EROSION)) 7 else 0).coerceAtLeast(3)
 fun daily() {
  if(recovery>0 || damage.isNotEmpty()) {
   recovery=max(1,recovery)
   val aid=min(g.economy.fund,20)
   g.economy.fund-=aid
   g.rice=min(1000000,g.rice+aid/5)
   val help=1+g.villagers.count{it.age in 18..65 && it.sickDays==0}/6+aid/10
   damage.keys.toList().forEach{ k->val d=damage.getValue(k)-help; if(d<=0) damage.remove(k) else damage[k]=d }
   if(--recovery==0 && damage.isEmpty()) { credit.change(0,2); g.happiness=min(100,g.happiness+3) }
  } else if(alert==null) { alert=warning(); wait=3 }
  else if(--wait==0) {
   val h=alert!!
   val n=loss(h)
   g.rice-=g.rice*n/100
   g.happiness=max(5,g.happiness-n/3)
   for(b in g.buildings) if(b.progress>=1) {
    val k=b.y*GameState.W+b.x
    damage[k]=min(90,(damage[k]?:0)+n)
   }
   credit.relief(); recovery=30; alert=null; steps=0
  }
 }
}

// ---- NeighborTrade.kt ----
class NeighborTrade(val g:GameState,val chain:SupplyChain) {
 data class Port(val name:String,val km:Int,val buys:Ware,val sells:Ware,val pct:Int)
 val ports=listOf(Port("শাপলা",6,Ware.RICE,Ware.FISH,115),Port("চন্দ্রপুর",12,Ware.WOOD,Ware.VEG,130),Port("মধুচর",9,Ware.EGG,Ware.MUSTARD,120))
 data class Trip(val port:Int,val export:Boolean,val qty:Int,val price:Int,val risk:Int,var days:Int,val base:Int=0,val local:Boolean=false)
 val ties=IntArray(ports.size)
 var trip:Trip?=null
 var contract:Int?=null
 fun remote(id:String,w:Good):Int? {
  if(id==g.mapId || id !in g.ownedMaps || id in g.brokenVillages) return null
  return g.otherVillages[id]?.let{Economy.currentPrice(it,w)}
 }
 fun freight(i:Int) = ports[i].km * 2
 // Prefer the first affordable export. If none is affordable, quote the cheapest stocked port.
 fun exportPort():Int? {
  var cheapest:Int?=null
  for(i in ports.indices) {
   if(chain.lots.getValue(ports[i].buys).store<3) continue
   if(g.taka>=freight(i)) return i
   if(cheapest==null || freight(i)<freight(cheapest)) cheapest=i
  }
  return cheapest
 }
 private fun text(b:String,e:String)=if(L10n.isEn(g)) e else b
 fun portName(i:Int)=if(!L10n.isEn(g)) ports[i].name else when(i){0->"Shapla";1->"Chandrapur";else->"Madhuchar"}
 fun risk()=(when { g.waterLevel>.78f -> 32; g.month in 2..3 -> 22; else -> 5 } -
     if(VillageShops.staffed(g,WorkerRole.MARKET)) 4 else 0).coerceIn(1,32)
 fun cargo(i:Int,out:Boolean,local:Boolean=false)=if(out && !local) ports[i].buys else ports[i].sells
 fun quote(i:Int,out:Boolean,local:Boolean=false):Int {
  val p=ports[i]; val w=cargo(i,out,local)
  val bonus=(ties[i]+g.economy.reputation)/12 + if(contract==i) 8 else 0
  val base=chain.market.price(w)
  val ask=max(2,base*(200-p.pct-bonus)/100)
  return when {
   !out -> ask
   local -> max(1,ask*9/10) // reselling the port's own specialty always pays less
   else -> max(1,base*(p.pct+bonus+chain.quality(w))/100)
  }
 }
 private fun dock()=Works.DOCK in chain.works || g.countBuilt(BuildingType.GHAT)>0
 fun agreement(i:Int):String {
  if(contract==i) { contract=null; return text("চুক্তি বাতিল হয়েছে।","Agreement cancelled.") }
  if(i !in ports.indices || !dock()) return text("আগে ঘাট বানান।","Build a jetty first.")
  contract=i
  return portName(i)+text(" · চুক্তি হয়েছে। ৫ ও ২০ তারিখে ৩ একক রপ্তানির চেষ্টা হবে।"," · Agreement signed. Ship 3 on days 5 and 20 if available.")
 }
 fun order(i:Int,out:Boolean,local:Boolean=false):String {
  if(i !in ports.indices || !dock()) return text("আগে ঘাট বানান।","Build a jetty first.")
  if(trip!=null) return text("আগের নৌকা এখনও পথে।","Previous boat still away.")
  val w=cargo(i,out,local)
  if(out && chain.lots.getValue(w).store<3) return text("সরবরাহ গুদামে ৩ একক নেই।","Need 3 units in the supply store.")
  if(!out && chain.room<3) return text("সরবরাহ গুদামে জায়গা নেই।","Supply store full.")
  if(!sail(i,out,3,local)) return text("পণ্য বা ভাড়ার টাকা কম।","Insufficient cash for goods or freight.")
  return portName(i)+" · "+wareName(g,w)+text(" · নৌকা ছেড়েছে।"," · Boat dispatched.")
 }
 fun sail(i:Int,out:Boolean,n:Int,local:Boolean=false):Boolean {
  val p=ports.getOrNull(i)?:return false
  if(trip!=null || n !in 1..12 || !dock()) return false
  val w=cargo(i,out,local); val price=quote(i,out,local)
  val fee=freight(i)+if(out) 0 else n*price
  val lot=chain.lots.getValue(w)
  if(g.taka<fee || (if(out) lot.store<n else chain.room<n)) return false
  g.taka-=fee
  if(out) lot.store-=n else chain.reserved=n
  trip=Trip(i,out,n,price,risk(),1+p.km/4,chain.market.price(w),local)
  return true
 }
 fun daily(r:Random) {
  val t=trip
  if(t!=null && --t.days==0) {
   val w=cargo(t.port,t.export,t.local)
   val n=if(r.nextInt(100)<t.risk) t.qty/2 else t.qty
   val now=chain.market.price(w)
   val drop=if(t.export && t.base>0) ((t.base-now)*100/t.base).coerceIn(0,15) else 0
   val paid:Int; var stock=0
   val cost=freight(t.port)+if(t.export) 0 else t.price*t.qty
   if(t.export) {
    paid=n*t.price*(100-drop)/100
    if(paid>0) g.works.wallet.earnTokens(Official.TRADE_TOKENS)
    g.economy.businessIncomeMonth+=paid
   } else {
    chain.reserved=0
    val added=chain.put(w,n.toDouble())
    stock=(now*added).toInt(); paid=((n-added)*t.price).toInt()
   }
   g.works.wallet.credit(paid)
   g.voyages.record(g,t.port,t.export,"w"+w.name+"="+t.qty,cost,paid,stock,drop,t.qty-n)
   val net=L10n.num(g,paid-cost)
   val outcome=if(t.export) text("নগদ ফল ৳","Net cash ৳")+net else text("আমদানি · পণ্যমূল্য ৳","Imports · value ৳")+L10n.num(g,stock)
   val warning=when { n<t.qty -> text("পণ্য ক্ষতি · ","Cargo loss · "); drop>0 -> text("দরপতন · ","Price fell · "); else -> "" }
   Simulation.say(g,portName(t.port)+" · "+warning+outcome)
   ties[t.port]=(ties[t.port]+if(n==t.qty) 3 else -2).coerceIn(0,100)
   trip=null
  }
  if(g.day==5 || g.day==20) contract?.let{ Simulation.say(g,order(it,true)) }
 }
}

// ---- FamilyLife.kt ----
class FamilyLife(val g:GameState) {
 val fund=FundProjects(g)
 val skills=SkillTraining(g,fund.active)
 val credit=CreditReputation(g)
 val chain=SupplyChain(g,skills,SeasonalMarket())
 val trade=NeighborTrade(g,chain)
 val disaster=DisasterPrep(g,fund,credit)
 val plots=mutableMapOf<Int,Int>()
 val frail=mutableMapOf<Int,Int>()
 var last=0
 var fraction=0.0
 fun house()=g.buildings.firstOrNull{b->b.type==BuildingType.HOUSE && b.progress>=1 &&
  g.families.none{it.homeX==b.x && it.homeY==b.y}}
 fun split(a:Villager,b:Villager):Boolean {
  val h=house()?:return false
  val f=g.familyOf(a)?:return false
  if(f.memberIds.none{it!=a.id && it!=b.id && (g.villagerById(it)?.age?:0)>=18}) return false
  if(a.familyId!=b.familyId || Living.spouseOf(g,a)!==b || f.memberIds.size<=2) return false
  val n=Family(g.nextFamilyId++,a.name+" পরিবার")
  n.homeX=h.x; n.homeY=h.y
  n.savings=f.savings*2/f.memberIds.size; f.savings-=n.savings
  for(v in listOf(a,b)) { f.memberIds.remove(v.id); n.memberIds+=v.id; v.familyId=n.id }
  plots.filterValues{it==f.id}.keys.take(plots.values.count{it==f.id}/2).forEach{plots[it]=n.id}
  g.families+=n
  return true
 }
 fun marry(a:Villager,b:Villager):Boolean {
  if(house()==null || a.familyId==b.familyId || g.relationshipBetween(a.id,b.id)?.kind!=RelationKind.FRIEND ||
   (g.relationshipBetween(a.id,b.id)?.affinity?:0)<70 || g.population>=g.countBuilt(BuildingType.HOUSE)*4) return false
  val parents=listOf(g.familyOf(a)?:return false,g.familyOf(b)?:return false)
  if(parents.any{it.memberIds.size==1 && it.id in credit.loans}) return false
  // Living.marry transfers each partner's share exactly once.
  if(!Living.marry(g,a,b)) return false
  val n=g.familyOf(a)!!
  parents.forEach{f->
   if(f.memberIds.isEmpty()) plots.filterValues{it==f.id}.keys.forEach{plots[it]=n.id}
  }
  return true
 }
 fun monthly(r:Random) {
  val cap=min(64,4*g.countBuilt(BuildingType.HOUSE))
  val jobs=8+g.buildings.count{it.progress>=1}*2+plots.size
  val fed=g.rice>=g.population*2
  val available=min(cap,jobs)-g.population-g.villagers.count{it.expectingMonths>0}
  for(v in g.villagers.toList()) {
   if(v.expectingMonths>0 && --v.expectingMonths==0 && Living.birthChild(g,v,r)==null) v.expectingMonths=1
   if(v.age>=70) {
    val f=g.familyOf(v)?:continue
    val care=(if(Works.HOSPITAL in fund.active || g.countBuilt(BuildingType.CLINIC)>0) 2 else 0)+(if(f.happiness>=60) 1 else 0)
    val k=if(v.health<50 || v.sickDays>0) (frail[v.id]?:0)+1 else 0
    frail[v.id]=k
    if(k>=3 && r.nextDouble()<.18/(1+care) && g.population>4) {
     val child=g.relationships.firstOrNull{it.aId==v.id && it.kind==RelationKind.PARENT && g.villagerById(it.bId)!=null}
     val heir=child?.let{g.villagerById(it.bId)}?.let{g.familyOf(it)}
     if(f.memberIds.size==1) {
      if(heir==null || f.id in credit.loans || heir.savings+f.savings>10000000) continue
      heir.savings+=f.savings; heir.homeX=f.homeX; heir.homeY=f.homeY
      plots.filterValues{it==f.id}.keys.forEach{plots[it]=heir.id}
     }
     Living.handleDeath(g,v); frail.remove(v.id)
     skills.chosen.remove(v.id); skills.courses.remove(v.id)
     skills.xp.keys.removeAll{it.first==v.id}
     break
    }
    if(k==0 && r.nextDouble()<(v.age-65)*.005) { v.sickDays=12; v.health=40 }
    if(k>0) v.health=min(100,v.health+1+care)
   }
  }
  if(!fed || available<1) return
  val mother=g.villagers.firstOrNull{v->
   val partner=Living.spouseOf(g,v)
   partner!=null && v.id>partner.id && v.age in 20..40 && v.health>=70 && v.expectingMonths==0 &&
    partner.expectingMonths==0 && (g.familyOf(v)?.memberIds?.size?:4)<4
  }
  if(mother!=null && r.nextDouble()<.12) mother.expectingMonths=9
  else if(available>=2 && house()!=null && g.population<cap*.7 && r.nextDouble()<.25) {
   val f=Family(g.nextFamilyId++,"নতুন পরিবার")
   g.families+=f
   for(name in listOf("সজল","মিতা")) {
    val v=Villager(32.5f,24.5f,name,r.nextInt(360))
    v.id=g.nextVillagerId++; v.familyId=f.id; v.age=24
    Land.rescue(g,v)
    f.memberIds+=v.id; g.villagers+=v
   }
   g.relationships+=Relationship(f.memberIds[0],f.memberIds[1],RelationKind.SPOUSE).apply{affinity=80}
   g.population=g.villagers.size; Living.assignHomes(g)
  }
  for(rel in g.relationships.toList()) if(rel.kind==RelationKind.FRIEND && rel.affinity>=70) {
   if(marry(g.villagerById(rel.aId)?:continue,g.villagerById(rel.bId)?:continue)) break
  }
 }
 fun daily() {
  if(last>=g.dayAbs()) return
  last=g.dayAbs()
  val r=Random(g.mapId.hashCode() xor last)
  // বয়স/অসুখ/জীবনচক্র/পরিবারের সুখ Living-ই করে — এখানে শুধু sim অংশ
  if(g.day==1) {
   plots.keys.removeAll{g.tile(it%GameState.W,it/GameState.W)?.type!=TileType.FARM}
   if(g.families.isNotEmpty()) for(row in g.tiles) for(t in row) if(t.type==TileType.FARM) {
    val k=t.y*GameState.W+t.x
    plots.getOrPut(k){g.families[k%g.families.size].id}
   }
  }
  val alertBefore=disaster.alert
  fund.daily(); disaster.daily(); skills.daily(); credit.daily(); trade.daily(r)
  chain.daily(1.0-(disaster.damage.values.maxOrNull()?:0)/100.0)
  if(alertBefore==null && disaster.alert!=null) {
   val what=when(disaster.alert!!) {
    Hazard.FLOOD -> "বন্যার সতর্কতা"
    Hazard.STORM -> "ঝড়ের সতর্কতা"
    Hazard.DROUGHT -> "খরার সতর্কতা"
    Hazard.EROSION -> "ভাঙনের সতর্কতা"
   }
   Simulation.say(g,"$what: আগামী ৩ দিনে ক্ষতি হতে পারে — বাঁধ মজবুত করুন, ধান-কাঠ মজুদ রাখুন।")
  }
 }
}

/**
 * sim অবস্থার সেভ: optional "sim1" স্ট্রিং (INTEGRATION.md ধারা ৫)।
 * enum সব নামভিত্তিক, সংখ্যা range-check করা, অচেনা রেকর্ড বাদ —
 * পুরনো v4 সেভে এই ক্ষেত্র না থাকলে সব ডিফল্ট, গ্রাম অক্ষত।
 */
object SimSave {
    fun encode(g: GameState): String {
        val s = g.life
        fun <K, V> map(m: Map<K, V>, f: (K, V) -> String) =
            m.entries.joinToString("|") { f(it.key, it.value) }
        val parts = listOf(
            "sim1",
            s.last.toString(),
            map(s.plots) { k, v -> "$k:$v" },
            map(s.frail) { k, v -> "$k:$v" },
            s.skills.xp.entries.joinToString("|") { "${it.key.first}:${it.key.second}:${it.value}" },
            map(s.skills.chosen) { k, v -> "$k:$v" },
            s.skills.courses.entries.joinToString("|") {
                "${it.key}:${it.value.job}:${it.value.days}:${it.value.mentor ?: -1}"
            },
            s.credit.loans.entries.joinToString("|") {
                "${it.key}:${it.value.source.name}:${it.value.left}:${it.value.instalment}:${it.value.due}:${it.value.late}"
            },
            map(s.credit.scores) { k, v -> "$k:$v" },
            map(s.fund.remaining) { k, v -> "${k.name}:$v" },
            s.fund.active.joinToString("|") { it.name },
            map(s.disaster.damage) { k, v -> "$k:$v" },
            Ware.values().joinToString("|") { w ->
                w.name + ":" + s.chain.market.history.getValue(w).takeLast(30).joinToString(".")
            },
            Ware.values().joinToString("|") { w ->
                val l = s.chain.lots.getValue(w)
                "${w.name}:${l.store}:${l.transit}:${l.stall}:${l.eta}"
            },
            s.chain.reserved.toString(),
            (s.disaster.alert?.name ?: "-") + ":" + s.disaster.wait + ":" +
                s.disaster.steps + ":" + s.disaster.recovery,
            s.trade.ties.joinToString(","),
            s.trade.trip?.let {
                "${it.port}:${if (it.export) 1 else 0}:${it.qty}:${it.price}:${it.risk}:${it.days}:${it.base}:${if(it.local) 1 else 0}"
            } ?: "-",
            (s.trade.contract ?: -1).toString()
        )
        return parts.joinToString(";")
    }

    fun decode(g: GameState, raw: String?): Boolean {
        if (raw.isNullOrEmpty()) return true // পুরনো সেভ: ডিফল্টই ঠিক
        return try {
            val p = raw.split(";")
            if (p.size != 19 || p[0] != "sim1") return false
            val s = g.life
            fun records(i: Int) = if (p[i].isEmpty()) emptyList() else p[i].split("|")
            fun ints(rec: String) = rec.split(":").map { it.toIntOrNull() }
            s.last = p[1].toIntOrNull()?.coerceIn(0, 1_000_000) ?: return false
            s.plots.clear(); s.frail.clear()
            for (r in records(2)) { val a = ints(r); if (a.size == 2 && a.all { it != null } &&
                a[0]!! in 0 until GameState.W * GameState.H) s.plots[a[0]!!] = a[1]!! }
            for (r in records(3)) { val a = ints(r); if (a.size == 2 && a.all { it != null })
                s.frail[a[0]!!] = a[1]!!.coerceIn(0, 99) }
            s.skills.xp.clear(); s.skills.chosen.clear(); s.skills.courses.clear()
            for (r in records(4)) { val a = r.split(":"); if (a.size == 3)
                a[0].toIntOrNull()?.let { id -> a[2].toIntOrNull()?.let { xp ->
                    if (a[1].length in 1..24) s.skills.xp[id to a[1]] = xp.coerceIn(0, 540) } } }
            for (r in records(5)) { val a = r.split(":"); if (a.size == 2 && a[1].length in 1..24)
                a[0].toIntOrNull()?.let { s.skills.chosen[it] = a[1] } }
            for (r in records(6)) { val a = r.split(":"); if (a.size == 4 && a[1].length in 1..24)
                a[0].toIntOrNull()?.let { id ->
                    s.skills.courses[id] = SkillTraining.Course(a[1],
                        (a[2].toIntOrNull() ?: 1).coerceIn(1, 60),
                        a[3].toIntOrNull()?.takeIf { it > 0 }) } }
            s.credit.loans.clear(); s.credit.scores.clear()
            for (r in records(7)) { val a = r.split(":"); if (a.size == 6) {
                val src = Source.values().firstOrNull { it.name == a[1] }
                val id = a[0].toIntOrNull()
                if (src != null && id != null) s.credit.loans[id] = Debt(src,
                    (a[2].toIntOrNull() ?: 0).coerceIn(0, 10_000_000),
                    (a[3].toIntOrNull() ?: 1).coerceIn(1, 1_000_000),
                    (a[4].toIntOrNull() ?: 0).coerceIn(0, 1_000_000),
                    (a[5].toIntOrNull() ?: 0).coerceIn(0, 12))
            } }
            for (r in records(8)) { val a = ints(r); if (a.size == 2 && a.all { it != null })
                s.credit.scores[a[0]!!] = a[1]!!.coerceIn(0, 100) }
            s.fund.remaining.clear(); s.fund.active.clear()
            for (r in records(9)) { val a = r.split(":"); if (a.size == 2)
                Works.values().firstOrNull { it.name == a[0] }?.let {
                    s.fund.remaining[it] = (a[1].toIntOrNull() ?: 0).coerceIn(0, 365) } }
            for (r in records(10)) Works.values().firstOrNull { it.name == r }
                ?.let { s.fund.active.add(it) }
            s.disaster.damage.clear()
            for (r in records(11)) { val a = ints(r); if (a.size == 2 && a.all { it != null } &&
                a[0]!! in 0 until GameState.W * GameState.H)
                s.disaster.damage[a[0]!!] = a[1]!!.coerceIn(0, 90) }
            for (r in records(12)) { val a = r.split(":"); if (a.size == 2)
                Ware.values().firstOrNull { it.name == a[0] }?.let { w ->
                    val hist = a[1].split(".").mapNotNull { it.toIntOrNull() }
                        .map { it.coerceIn(w.base / 2, w.base * 2) }.takeLast(30)
                    if (hist.isNotEmpty()) {
                        val list = s.chain.market.history.getValue(w)
                        list.clear(); list.addAll(hist)
                    } } }
            for (r in records(13)) { val a = r.split(":"); if (a.size == 5)
                Ware.values().firstOrNull { it.name == a[0] }?.let { w ->
                    val lot = s.chain.lots.getValue(w)
                    fun amt(i: Int) = (a[i].toDoubleOrNull() ?: 0.0)
                        .let { if (it.isFinite()) it.coerceIn(0.0, 1000.0) else 0.0 }
                    lot.store = amt(1); lot.transit = amt(2); lot.stall = amt(3)
                    lot.eta = (a[4].toIntOrNull() ?: 0).coerceIn(0, 30)
                } }
            s.chain.reserved = (p[14].toIntOrNull() ?: 0).coerceIn(0, 1000)
            val alertParts = p[15].split(":")
            if (alertParts.size == 4) {
                s.disaster.alert = Hazard.values().firstOrNull { it.name == alertParts[0] }
                s.disaster.wait = (alertParts[1].toIntOrNull() ?: 0).coerceIn(0, 30)
                s.disaster.steps = (alertParts[2].toIntOrNull() ?: 0).coerceIn(0, 7)
                s.disaster.recovery = (alertParts[3].toIntOrNull() ?: 0).coerceIn(0, 365)
            }
            val ties = p[16].split(",").mapNotNull { it.toIntOrNull() }
            for (i in s.trade.ties.indices)
                s.trade.ties[i] = (ties.getOrNull(i) ?: 0).coerceIn(0, 100)
            s.trade.trip = if (p[17] == "-") null else {
                val a = p[17].split(":").map { it.toIntOrNull() }
                require((a.size==6 || a.size==8) && a.all { it!=null } && a[0]!! in s.trade.ports.indices &&
                    a[1]!! in 0..1 && a[2]!! in 1..100 && a[3]!! in 1..100_000 && a[4]!! in 0..100 && a[5]!! in 1..30)
                if (a.size==8) require(a[6]!! in 0..1000 && a[7]!! in 0..1)
                NeighborTrade.Trip(a[0]!!,a[1]==1,a[2]!!,a[3]!!,a[4]!!,a[5]!!,a.getOrNull(6)?:0,a.getOrNull(7)==1)
            }
            // আমদানির পথে থাকলে reserved = trip.qty (INTEGRATION ধারা)
            val trip = s.trade.trip
            s.chain.reserved = if (trip != null && !trip.export) trip.qty else
                if (trip == null) 0 else s.chain.reserved
            s.trade.contract = p[18].toIntOrNull()?.takeIf { it in s.trade.ports.indices }
            true
        } catch (e: Throwable) { false }
    }
}
