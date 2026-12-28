package com.sabbir.sonargram

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

private fun words(g: GameState, bn: String, en: String) = if (L10n.isEn(g)) en else bn

enum class WorkerRole(val bn: String, val en: String, val wage: Int, val givenName: String,
                     val englishName: String, val profession: String, val color: Int,
                     private val dutyBn: String, private val dutyEn: String) {
    FIELD("খেতের কর্মী","Field worker",45,"রূপা","Rupa","কৃষক",0xf7bd37,
        "ফসল কাটা, ধান বোনা, আগাছা তোলা, সার ও পানি দেওয়া","Reap, sow rice, weed, fertilize and water"),
    FARM("খামারের কর্মী","Livestock worker",8,"বকুল","Bokul","পশুপালক",0x79d9a2,
        "পশুর যত্ন ও দুধ-ডিম সংগ্রহ","Tend animals and collect milk and eggs"),
    MARKET("বাজারের কর্মী","Market worker",35,"জয়নাল","Zainal","দোকানদার",0xf98862,
        "বিক্রি ৬, হাটে ৯। মুদি +১২, বিশেষ দোকান +১০। নৌঝুঁকি কমে।","Sell 6 or 9 at haat. Grocery +12, stalls +10. Lower boat risk."),
    FISH("মাছের কর্মী","Fish worker",30,"শাপলা","Shapla","জেলে",0x6fd5ff,
        "বড় মাছ ধরা ও পোনা ছাড়া","Catch mature fish and stock fry"),
    WOOD("কাঠের কর্মী","Woodcutter",25,"পলাশ","Palash","ছুতার",0xd4aaed,
        "বড় গাছ কেটে চারা লাগানো","Cut mature trees and replant");
    fun label(g: GameState) = words(g,bn,en)
    fun duty(g: GameState) = words(g,dutyBn,dutyEn)
}

enum class WorkerTask(val bn: String, val en: String) {
    IDLE("কাজের অপেক্ষায়","Waiting for work"), BLOCKED("শুকনো পথ নেই","No dry route"),
    FULL("মজুত পূর্ণ","Storage full"), FUNDS("উপকরণের টাকা কম","Need money for supplies"),
    UNPAID("মজুরি বাকি, কাজ বন্ধ","Unpaid, work paused"),
    NO_MARKET("বাজার তৈরি হয়নি","Market required"), LIMIT("আজকের কাজ শেষ","Daily limit reached"),
    SOW("ধান বুনছে","Sowing rice"), HARVEST("ফসল তুলছে","Harvesting"),
    WEED("আগাছা তুলছে","Weeding"), FERTILIZE("সার দিচ্ছে","Fertilizing"), WATER("সেচ দিচ্ছে","Watering"),
    MILK("দুধ দোহাচ্ছে","Milking"), EGGS("ডিম তুলছে","Collecting eggs"),
    SELL("বাড়তি পণ্য বিক্রি করছে","Selling surplus"), STOCK("পোনা ছাড়ছে","Stocking fry"),
    CATCH("মাছ ধরছে","Catching fish"), CUT("গাছ কেটে চারা লাগাচ্ছে","Cutting and replanting")
}

/** Contractors use the same body, paths and poses as residents. Keeping them
 * out of families avoids a second salary or an automatic job reassignment. */
class Worker(val role: WorkerRole, x: Float, y: Float, val hiredDay: Int,
             val nameSlot: Int = 0, val serial: Int = role.ordinal+1) :
    Villager(x,y,Workers.name(role,nameSlot).first,role.ordinal*3+1+nameSlot) {
    init { id = -20000-serial; job = role.profession; speed = 1.25f }
    internal var baseWage = role.wage
    val wage get() = baseWage + ((baseWage * (level-1) + 4) / 5)
    var xp = 0
        internal set
    val level get() = (1 + xp / Workers.XP_PER_LEVEL).coerceAtMost(Workers.MAX_SKILL)
    val nextLevelXp get() = if (level == Workers.MAX_SKILL) 0 else level * Workers.XP_PER_LEVEL - xp
    val workSpeed get() = 1f + .1f*(skill-1) + .05f*(level-1)
    internal var targetAnimal: Animal? = null
    var lastPayDay = hiredDay
    var unpaid = 0
    var skill = 1
    var worked = false
    var suppliesUsed = 0
    var task = WorkerTask.IDLE
    var site = -1
    var effort = 0f
    val dailyLimit get() = when (role) {
        WorkerRole.FIELD -> 6
        WorkerRole.WOOD, WorkerRole.FISH -> 2
        else -> 0
    }
    fun displayName(g: GameState) = words(g,name,Workers.name(role,nameSlot).second)
    fun status(g: GameState) = when {
        path.isNotEmpty() && site >= 0 -> words(g,"কাজে যাচ্ছে","Walking to work")
        path.isNotEmpty() && task == WorkerTask.IDLE -> words(g,"বিশ্রামে ফিরছে","Returning to rest")
        else -> words(g,task.bn,task.en)
    }
    fun stop(reason: WorkerTask = WorkerTask.IDLE) {
        scene=Scene.NONE; targetAnimal=null; path.clear(); site = -1; effort = 0f; wait = 0f; activity = Activity.HOME
        task = if (unpaid > 0) WorkerTask.UNPAID else reason
    }
}

object Workers {
    const val MAX_PER_ROLE = 10
    const val CAP = MAX_PER_ROLE * 5
    const val XP_PER_LEVEL = 30
    const val MAX_XP = XP_PER_LEVEL * 9
    private val rosters = listOf(
        "রেণু|Renu;বিভা|Bibha;খোকন|Khokon;লাবণী|Laboni;ইদ্রিস|Idris;আলো|Alo;সুফিয়া|Sufia;বাসেদ|Based;কণা|Kona",
        "দুলাল|Dulal;মিনা|Mina;ফুলু|Fulu;রাশেদা|Rasheda;জনি|Joni;পদ্মা|Padma;তপন|Tapan;কুশল|Kushal;শিরিন|Shirin",
        "রতন|Ratan;মমতা|Momota;সহিদ|Sohid;পলি|Poli;কাদেরী|Kaderi;নিতাই|Nitai;ময়ূরী|Moyuri;সলিমা|Salima;বরুণ|Barun",
        "নয়ন|Noyon;জলি|Joli;মুকুল|Mukul;দীপু|Dipu;জুঁই|Jui;বাবর|Babor;কেয়া|Keya;আবির|Abir;সুবল|Subol",
        "চন্দন|Chandan;মুকতা|Mukta;রবি|Robi;কমলা|Komola;জহির|Johir;লিপি|Lipi;শঙ্কর|Shankar;বীথি|Bithi;বাদল|Badol"
    ).map { row -> row.split(';').map { val (bn,en)=it.split('|'); bn to en } }
    fun name(role: WorkerRole, slot: Int) = if (slot==0) role.givenName to role.englishName else rosters[role.ordinal][slot-1]
    fun capacity(g: GameState): Int {
        val houses = g.countBuilt(BuildingType.HOUSE)
        return (5 + houses).coerceAtMost(MAX_PER_ROLE)
    }
    fun dailyWages(g: GameState) = g.workers.sumOf { it.wage }
    const val MAX_SKILL = 10
    private const val W = GameState.W
    private fun result(g: GameState, ok: Boolean, bn: String, en: String) =
        VillageWorks.Result(ok,words(g,bn,en))

    fun hire(g: GameState, role: WorkerRole): VillageWorks.Result = synchronized(g) {
        val cap = capacity(g)
        val roster = g.workers.filter { it.role == role }
        if (roster.size >= cap || g.workers.size >= CAP) return result(g,false,
            "এই পদের সীমা "+bn(cap)+" জন। প্রতি বাড়িতে ১ জন বাড়ে, সর্বোচ্চ ১০।",
            "This role is capped at $cap. Each house adds one slot up to ten.")
        if (role == WorkerRole.MARKET && g.countBuilt(BuildingType.MARKET) == 0)
            return result(g,false,"আগে বাজার তৈরি করুন।","Build a market first.")
        g.works.wallet.settle()
        val wage = g.config.wage(role)
        if (g.taka < wage) return result(g,false,
            "মজুরি লাগবে "+bn(wage)+" টাকা, আছে "+bn(g.taka)+"।",
            "Wage requires "+wage+" taka, you have "+g.taka+".")
        val homes = g.buildings.filter { V12.homeAt(g,it.x,it.y) && Land.safe(g,g.tile(it.x,it.y)) }
        val nameSlot = (0 until MAX_PER_ROLE).first { slot -> roster.none { it.nameSlot == slot } }
        val home = if (homes.isEmpty()) null else homes[(role.ordinal+nameSlot) % homes.size]
        val spot = Land.nearest(g,home?.x ?: 32,home?.y ?: 24,true)
            ?: return result(g,false,"কর্মীর জন্য শুকনো জায়গা নেই।","No dry ground for the worker.")
        g.taka -= wage
        val w = Worker(role,spot.x+.5f,spot.y+.5f,g.dayAbs(),nameSlot,g.nextWorkerSerial++)
        w.baseWage = wage
        g.workers.add(w)
        result(g,true,w.name+" কাজে যোগ দিয়েছেন।",name(role,nameSlot).second+" was hired.")
    }

    fun fire(g: GameState, w: Worker): VillageWorks.Result = synchronized(g) {
        if (!g.workers.remove(w)) return result(g,false,"কর্মী আর এখানে নেই।","Worker has already left.")
        w.stop()
        result(g,true,w.name+"কে ছাঁটাই করা হয়েছে।",name(w.role,w.nameSlot).second+" was dismissed.")
    }

    // Called at midnight before any new income. Publish after the other daily
    // events so harvest/quest messages cannot mask a payroll failure.
    internal fun payroll(g: GameState): String? {
        val day = g.dayAbs()
        var left = ""; var paused = ""
        var i = 0
        while (i < g.workers.size) {
            val w = g.workers[i]
            if (day <= w.lastPayDay) { i++; continue }
            w.lastPayDay = day
            if (w.worked) w.skill = min(MAX_SKILL,w.skill+1)
            w.worked = false; w.suppliesUsed = 0
            g.works.wallet.settle()
            if (g.taka >= w.wage) {
                g.taka -= w.wage
                if (w.unpaid > 0) { w.unpaid = 0; w.stop() }
            } else {
                w.unpaid++; w.stop()
                if (w.unpaid >= 2) {
                    left += (if (left.isEmpty()) "" else ", ")+w.displayName(g)
                    g.workers.removeAt(i); continue
                }
                paused += (if (paused.isEmpty()) "" else ", ")+w.displayName(g)
            }
            i++
        }
        if (left.isEmpty() && paused.isEmpty()) return null
        return (if (left.isEmpty()) "" else left+words(g," দুই দিন মজুরি না পেয়ে চলে গেছেন। "," quit after two unpaid days. ")) +
            (if (paused.isEmpty()) "" else paused+words(g," মজুরি না পেয়ে কাজ বন্ধ করেছেন।"," stopped work without pay."))
    }

    fun riceReserve(g: GameState) = max(30,2*g.population.coerceIn(0,500000))
    private fun reserve(g: GameState, good: Good) = when (good) {
        Good.RICE -> riceReserve(g)
        Good.WOOD -> 200
        else -> 4
    }

    // Re-read quantities and today's quote at the moment of sale. One batch
    // uses one real inventory, with a larger batch on Sunday.
    private fun surplus(g: GameState, sell: Boolean): Boolean {
        val batch = if (Haat.today(g)) 9 else 6
        for (good in Good.entries) {
            val qty = min(batch,Economy.stockOf(g,good)-reserve(g,good))
            if (qty <= 0) continue
            if (sell) Economy.sellAtMarket(g,good,qty)
            return true
        }
        for (crop in V12Crop.entries) {
            val qty = min(batch,g.v12.stock(crop)-4)
            if (qty <= 0) continue
            if (sell) Economy.sellCrop(g,crop,qty)
            return true
        }
        return false
    }

    internal fun tick(g: GameState, dt: Float) {
        val count = g.workers.size
        if (count == 0 || dt <= 0f) return
        // Rotate the decision slot. Motion uses the cached path every tick.
        val slot = g.nextWorkerDecision % count
        g.nextWorkerDecision = (slot+1)%count
        for (i in 0 until count) {
            val w = g.workers[i]
            if (!Land.rescue(g,w) || w.unpaid > 0) continue
            w.umbrella=g.weather.rainIntensity>.25f
            if (w.path.isNotEmpty()) {
                val step = w.path[0]
                if (!Simulation.walkable(g,step.first,step.second)) { w.stop(WorkerTask.BLOCKED); continue }
                Simulation.followPath(g,w,dt)
                if (w.path.isEmpty() && (w.x.toInt()!=w.destX || w.y.toInt()!=w.destY)) w.stop()
                continue
            }
            if (w.site < 0) {
                if (w.wait > 0f) w.wait -= dt else if (i == slot) plan(g,w)
                continue
            }
            // Saves omit path caches. A walking worker must plan again, never
            // complete the saved task from across the map.
            if (w.x.toInt()!=w.destX || w.y.toInt()!=w.destY) { w.stop(); continue }
            if (w.effort == 0f && (w.task == WorkerTask.MILK || w.task == WorkerTask.EGGS)) {
                val animal = nearbyAnimal(g,w)
                if (animal == null) { w.stop(); w.wait = .5f; continue }
                // Pause grazing while the handler works. A storm or a return
                // to the barn can interrupt this, so recheck at collection.
                if (!animal.returning) animal.wait = max(animal.wait,4.2f)
            }
            w.activity = Activity.WORK
            w.effort += dt*w.workSpeed
            w.scene = when(w.task) {
                WorkerTask.SOW -> if (w.effort<2f) Scene.PLOUGH else Scene.SOW
                WorkerTask.CATCH -> when { w.effort<1.6f -> Scene.CAST; w.effort<3.3f -> Scene.PULL; else -> Scene.CATCH }
                WorkerTask.HARVEST -> Scene.HARVEST
                WorkerTask.WEED -> Scene.TEND
                WorkerTask.WATER -> Scene.FIELD_WATER
                WorkerTask.FERTILIZE -> Scene.COMPOST
                WorkerTask.SELL -> Scene.BARGAIN
                else -> Scene.NONE
            }
            if (w.effort < 4f) continue
            val t = g.tiles[w.site/W][w.site%W]
            val problem = perform(g,w,t)
            if (problem == null) {
                w.worked = true
                val oldLevel = w.level
                w.xp = (w.xp + 5).coerceAtMost(MAX_XP)
                if (w.level > oldLevel) Simulation.say(g,words(g,
                    w.name + " লেভেল " + bn(w.level) + "-এ পৌঁছেছেন।",
                    w.displayName(g) + " reached level " + w.level + "."))
            }
            w.stop(problem ?: WorkerTask.IDLE)
            if (problem != null) w.wait = 1f
        }
    }

    private fun plan(g: GameState,w: Worker) {
        val routes = g.routes
        routes.search(w.x.toInt(),w.y.toInt())
        var best = Int.MAX_VALUE
        var goal = -1
        var site = -1
        var task = WorkerTask.IDLE
        var reason = WorkerTask.IDLE
        var animal: Animal? = null
        fun offer(x: Int,y: Int, job: WorkerTask, priority: Int = 0, target: Animal? = null) {
            val t = g.tile(x,y) ?: return
            val index = V12.idx(x,y)
            // A market can host several sellers. Each sale rechecks and debits
            // remaining surplus on this thread, so no batch can be sold twice.
            if (job != WorkerTask.IDLE && job != WorkerTask.SELL && g.workers.any {
                it !== w && it.site >= 0 && (if (target == null) it.site == index else it.targetAnimal === target)
            }) return
            // Work on a plot or beside an animal. Approach trees, water and
            // buildings from a cardinal neighbour, never across a diagonal.
            val building=g.buildingAt(x,y)
            if (building!=null && (job==WorkerTask.SELL || job==WorkerTask.IDLE)) {
                building.area.perimeter(building.x,building.y) { u,v ->
                    if (Simulation.walkable(g,u,v)) {
                        val j=V12.idx(u,v); val distance=routes.distance(j)
                        if(distance<best) { goal=j; site=index; best=distance; task=job; animal=target }
                    }
                }
            } else for (d in 0..4) {
                val dx = if (d==1) 1 else if (d==2) -1 else 0
                val dy = if (d==3) 1 else if (d==4) -1 else 0
                if (d==0 && !Land.walkable(g,t) || g.tile(x+dx,y+dy)==null) continue
                val j = V12.idx(x+dx,y+dy)
                val distance = routes.distance(j)
                if (distance == Int.MAX_VALUE || distance+priority >= best) continue
                goal = j; site = index; best = distance+priority; task = job; animal = target
            }
            if (goal < 0 && reason == WorkerTask.IDLE) reason = WorkerTask.BLOCKED
        }
        when (w.role) {
            WorkerRole.MARKET -> {
                if (g.countBuilt(BuildingType.MARKET)==0) reason = WorkerTask.NO_MARKET
                else if (surplus(g,false)) for (b in g.buildings) {
                    if (b.type == BuildingType.MARKET && b.progress >= 1f && Land.safe(g,g.tile(b.x,b.y)))
                        offer(b.x,b.y,WorkerTask.SELL)
                }
            }
            WorkerRole.FARM -> for (a in g.animals) {
                if (a.collectedDay == g.dayAbs()) continue
                if (!roomFor(g,a)) { reason = WorkerTask.FULL; continue }
                offer(a.x.toInt(),a.y.toInt(),if (a.kind == AnimalKind.DUCK) WorkerTask.EGGS else WorkerTask.MILK,target=a)
            }
            else -> for (row in g.tiles) for (t in row) {
                if (w.role == WorkerRole.FIELD && t.type == TileType.FARM && !t.flooded && !g.v12.isCanal(t.x,t.y)) {
                    if (t.crop == 1f) {
                        if (Simulation.harvestStorageError(g,t)!=null) reason = WorkerTask.FULL
                        else offer(t.x,t.y,WorkerTask.HARVEST)
                    } else if (t.crop < 0f) {
                        if (g.rice >= 1_000_000) reason = WorkerTask.FULL
                        else if (w.suppliesUsed >= w.dailyLimit) reason = WorkerTask.LIMIT
                        else if (!canSow(g)) reason = WorkerTask.FUNDS
                        else offer(t.x,t.y,WorkerTask.SOW,100000)
                    } else FieldCare.needed(t)?.let { offer(t.x,t.y,it,50000) }
                } else if (w.role == WorkerRole.FISH && t.type == TileType.POND) {
                    if (t.fish == 1f) {
                        if (Simulation.harvestStorageError(g,t)!=null) reason = WorkerTask.FULL
                        else offer(t.x,t.y,WorkerTask.CATCH)
                    } else if (t.fish < 0f) {
                        if (g.fishStock >= 1_000_000) reason = WorkerTask.FULL
                        else if (w.suppliesUsed >= w.dailyLimit) reason = WorkerTask.LIMIT
                        else if (g.taka < 60) reason = WorkerTask.FUNDS
                        else offer(t.x,t.y,WorkerTask.STOCK,100000)
                    }
                } else if (w.role == WorkerRole.WOOD && t.tree && t.treeGrowth == 1f && !t.flooded) {
                    if (w.suppliesUsed >= w.dailyLimit) reason = WorkerTask.LIMIT
                    else if (!Simulation.canStoreSalvage(g,t,null)) reason = WorkerTask.FULL
                    else if (g.taka < (g.v12.tileTree[V12.idx(t.x,t.y)]?.cost ?: 15)) reason = WorkerTask.FUNDS
                    else if (!Land.water(g,t)) offer(t.x,t.y,WorkerTask.CUT)
                }
            }
        }
        if (goal < 0) {
            for (b in g.buildings) if (b.progress >= 1f && (b.type == BuildingType.MARKET ||
                    b.type == BuildingType.TENT || b.type == BuildingType.HOUSE)) offer(b.x,b.y,WorkerTask.IDLE)
            w.stop(reason); w.wait = 3f
        } else { w.task = task; w.site = site; w.targetAnimal = animal }
        if (goal >= 0) {
            w.destX = goal%W; w.destY = goal/W
            routes.writePath(goal,w.path)
        }
    }

    private fun nearbyAnimal(g: GameState,w: Worker) = w.targetAnimal?.takeIf {
        it in g.animals && (it.kind==AnimalKind.DUCK)==(w.task==WorkerTask.EGGS) && it.collectedDay!=g.dayAbs() &&
            abs(it.x.toInt()-w.x.toInt())+abs(it.y.toInt()-w.y.toInt())<=1
    }
    private fun canSow(g: GameState) = g.taka >= g.config.seedCost(CropKind.RICE.seedCost) ||
        g.economy.stock(Economy.seedPackFor(CropKind.RICE)) > 0
    private fun portion(a: Animal) = if (a.kind == AnimalKind.DUCK) .8 else .6
    private fun roomFor(g: GameState,a: Animal) = g.life.chain.room >= portion(a)

    /** Null means the transaction completed. Targets may have changed during
     * the walk, e.g. a player harvested first or a bridge was removed. */
    private fun perform(g: GameState,w: Worker,t: Tile): WorkerTask? {
        val x = t.x; val y = t.y
        if (w.task==WorkerTask.SELL && g.buildingAt(x,y)?.distance(w.x.toInt(),w.y.toInt())!=1 || w.task!=WorkerTask.SELL && abs(w.x.toInt()-x)+abs(w.y.toInt()-y)>1) return WorkerTask.BLOCKED
        if (w.role != WorkerRole.FISH && !Land.safe(g,t)) return WorkerTask.BLOCKED
        if ((w.task==WorkerTask.CUT || w.task==WorkerTask.SOW || w.task==WorkerTask.STOCK) &&
            w.suppliesUsed >= w.dailyLimit) return WorkerTask.LIMIT
        when (w.task) {
            WorkerTask.HARVEST, WorkerTask.CATCH -> {
                if (w.task == WorkerTask.HARVEST && (t.type!=TileType.FARM || t.crop!=1f || g.v12.isCanal(x,y))) return WorkerTask.IDLE
                if (w.task == WorkerTask.CATCH && (t.type!=TileType.POND || t.fish!=1f)) return WorkerTask.IDLE
                if (Simulation.harvestStorageError(g,t)!=null) return WorkerTask.FULL
                Simulation.applyTool(g,Tool.HARVEST,x,y)
            }
            WorkerTask.SOW -> {
                if (t.type!=TileType.FARM || t.crop>=0 || g.v12.isCanal(x,y)) return WorkerTask.IDLE
                if (g.rice >= 1_000_000) return WorkerTask.FULL
                if (!canSow(g)) return WorkerTask.FUNDS
                Simulation.applyTool(g,Tool.SEED,x,y); w.suppliesUsed++
            }
            WorkerTask.WEED, WorkerTask.WATER, WorkerTask.FERTILIZE -> {
                if (g.v12.isCanal(x,y) || !FieldCare.perform(t,w.task)) return WorkerTask.IDLE
            }
            WorkerTask.STOCK -> {
                if (t.type!=TileType.POND || t.fish>=0) return WorkerTask.IDLE
                if (g.fishStock >= 1_000_000) return WorkerTask.FULL
                if (g.taka<60) return WorkerTask.FUNDS
                Simulation.applyTool(g,Tool.POND_FISH,x,y); w.suppliesUsed++
            }
            WorkerTask.CUT -> {
                if (!t.tree || t.treeGrowth!=1f || g.buildingAt(x,y)!=null || g.works.at(t)!=null ||
                    t.type==TileType.ROAD || t.type==TileType.FARM || g.works.busy(x,y)) return WorkerTask.IDLE
                val tree = g.v12.tileTree[w.site]
                if (g.taka < (tree?.cost ?: 15)) return WorkerTask.FUNDS
                if (!Simulation.canStoreSalvage(g,t,null)) return WorkerTask.FULL
                Simulation.applyTool(g,Tool.DEMOLISH,x,y)
                if (tree == null) Simulation.applyTool(g,Tool.PLANT_TREE,x,y) else V12.plantTreeV12(g,t,tree)
                w.suppliesUsed++
            }
            WorkerTask.SELL -> {
                val market = g.buildingAt(x,y)
                if (market?.type != BuildingType.MARKET || market.progress < 1f) return WorkerTask.NO_MARKET
                if (!surplus(g,true)) return WorkerTask.IDLE
            }
            WorkerTask.MILK, WorkerTask.EGGS -> {
                val duck = w.task == WorkerTask.EGGS
                val a = nearbyAnimal(g,w) ?: return WorkerTask.IDLE
                if (!roomFor(g,a)) return WorkerTask.FULL
                g.life.chain.put(if (duck) Ware.EGG else Ware.MILK,portion(a))
                g.works.wallet.credit((a.kind.dailyIncome*Nature.animalIncomeFactor(g)).roundToInt())
                a.collectedDay = g.dayAbs()
            }
            else -> return WorkerTask.IDLE
        }
        return null
    }
}
