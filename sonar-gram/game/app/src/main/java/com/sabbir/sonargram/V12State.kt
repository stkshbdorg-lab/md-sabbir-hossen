package com.sabbir.sonargram

import kotlin.math.*

/**
 * v1.2 নতুন কনটেন্টের অবস্থা ও যুক্তি (সাব্বিরের নির্দেশ, ২৭ ডিসেম্বর ২০২৬)।
 *
 * কেন আলাদা overlay: CropKind/Tree-তে নতুন enum যোগ করলে
 * DepthArt/L10n-এর exhaustive `when` (অন্য এজেন্টের ফাইল) ভেঙে যেত।
 * তাই নতুন ফসল/গাছ টাইল-সূচক ধরে এখানে থাকে; পুরনো টাইলের
 * crop/tree ক্ষেত্রই বৃদ্ধি বহন করে, ফলে রেন্ডারার/সেভের পুরনো
 * ধারা অক্ষত। সেভে optional "v12" ব্লক (enum নামভিত্তিক) —
 * পুরনো v4 সেভে না থাকলে সব ডিফল্ট, গ্রাম অক্ষত।
 */

/** নতুন ফসল: মৌসুম (সেরা মাস ০=বৈশাখ), বীজের দাম, ফলন, বাজারদর আলাদা। */
enum class V12Crop(
    val bn: String, val en: String, val growSec: Float, val seedCost: Int,
    val yieldAmt: Int, val basePrice: Int, val bestMonths: Set<Int>,
    val floodTolerance: Float // 0..1 বন্যার পানি সহ্য
) {
    JUTE("পাট", "Jute", 110f, 20, 16, 70, setOf(0, 1, 2), 0.55f),
    SUGARCANE("আখ", "Sugarcane", 180f, 35, 24, 85, setOf(10, 11, 0), 0.35f),
    BANANA("কলা", "Banana", 150f, 40, 20, 95, setOf(0, 1, 11), 0.25f),
    ONION("পেঁয়াজ", "Onion", 70f, 30, 12, 110, setOf(7, 8, 9), 0.08f),
    CHILLI("মরিচ", "Chilli", 80f, 28, 10, 140, setOf(8, 9, 10), 0.10f),
    LENTIL("ডাল", "Lentil", 65f, 22, 11, 100, setOf(7, 8, 9), 0.08f),
    SESAME("তিল", "Sesame", 60f, 18, 9, 120, setOf(10, 11, 0), 0.12f),
    MAIZE("ভুট্টা", "Maize", 85f, 24, 18, 65, setOf(8, 9, 10), 0.20f),
    POTATO("আলু", "Potato", 75f, 32, 22, 55, setOf(7, 8, 9), 0.08f);

    fun seasonFactor(month: Int): Float = when {
        month in bestMonths -> 1.35f
        month == 2 || month == 3 -> 0.45f + floodTolerance * 0.7f // বর্ষায় কষ্ট
        else -> 0.9f
    }
}

/** নতুন গাছ: রোপণ খরচ, কাঠ, ফল (মাস অনুযায়ী), বৃদ্ধির গতি আলাদা। */
enum class V12Tree(
    val bn: String, val en: String, val cost: Int, val woodYield: Int,
    val fruitYield: Int, val fruitMonths: Set<Int>, val growthFactor: Float
) {
    MANGO("আম", "Mango", 35, 18, 6, setOf(1, 2, 3), 1.0f),
    JACKFRUIT("কাঁঠাল", "Jackfruit", 35, 22, 7, setOf(1, 2, 3, 4), 0.95f),
    COCONUT("নারকেল", "Coconut", 45, 14, 5, setOf(0, 1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11), 0.8f),
    BETEL("সুপারি", "Betel nut", 30, 10, 4, setOf(4, 5, 6, 7), 0.9f),
    BAMBOO("বাঁশ", "Bamboo", 25, 30, 0, emptySet(), 1.8f),
    SHIMUL("শিমুল", "Shimul", 25, 26, 2, setOf(10, 11), 1.1f),
    KRISHNACHURA("কৃষ্ণচূড়া", "Krishnachura", 30, 16, 0, emptySet(), 1.0f),
    HIJOL("হিজল", "Hijol", 25, 18, 2, setOf(2, 3, 4), 1.05f),
    TAL("তাল", "Palmyra", 40, 20, 5, setOf(2, 3, 4, 5), 0.7f)
}

class V12State {
    val cropStock = mutableMapOf<V12Crop, Int>()      // গুদামে নতুন ফসলের মজুদ
    val cropPrices = mutableMapOf<V12Crop, Int>()     // আজকের দর (রোজ বদলায়)
    val tileCrop = mutableMapOf<Int, V12Crop>()       // টাইল সূচক -> নতুন ফসল
    val tileTree = mutableMapOf<Int, V12Tree>()       // টাইল সূচক -> গাছের প্রজাতি
    val canals = mutableSetOf<Int>()                  // সেচের খালের টাইল
    // Reuse boxed keys in the movement and rendering loops.
    private companion object { val keys = Array(GameState.W * GameState.H) { it } }
    internal fun isCanal(x: Int,y: Int) = canals.isNotEmpty() && keys[V12.idx(x,y)] in canals
    val canalSilt = mutableMapOf<Int, Int>()          // খালে পলি ০..১০০
    // Derived from the map, never persisted. Rebuild after excavation, silt,
    // erosion or pond construction. Only orthogonal edges carry water.
    internal var flowDirty = true
    private val fed = BooleanArray(GameState.W * GameState.H)
    private val queue = IntArray(fed.size)
    fun flowing(g: GameState, i: Int): Boolean {
        if (i !in fed.indices || canals.isEmpty()) return false
        if (flowDirty) {
            fed.fill(false)
            var head = 0; var tail = 0
            fun enqueue(j: Int) {
                if (!fed[j] && j in canals && (canalSilt[j] ?: 0) < 80) {
                    fed[j] = true; queue[tail++] = j
                }
            }
            fun source(t: Tile?) = t?.type == TileType.WATER || t?.type == TileType.POND
            for (j in canals) {
                val x = j % GameState.W; val y = j / GameState.W
                if (source(g.tile(x-1,y)) || source(g.tile(x+1,y)) ||
                    source(g.tile(x,y-1)) || source(g.tile(x,y+1))) enqueue(j)
            }
            while (head < tail) {
                val j = queue[head++]
                if (j % GameState.W > 0) enqueue(j-1)
                if (j % GameState.W < GameState.W-1) enqueue(j+1)
                if (j >= GameState.W) enqueue(j-GameState.W)
                if (j < fed.size-GameState.W) enqueue(j+GameState.W)
            }
            flowDirty = false
        }
        return fed[i]
    }
    // গ্রাম ব্যাংক (ভবন থাকলে): সঞ্চয়-সুদ, ঋণের কিস্তি
    var bankSavings = 0
    var bankLoan = 0            // বাকি ঋণ (সুদসহ)
    var bankInstalment = 0      // মাসিক কিস্তি
    var bankDueDayAbs = -1      // পরের কিস্তির দিন
    var bankPrepaid = 0         // চলতি কিস্তির আগাম দেওয়া অংশ
    fun instalmentDue() = min(bankLoan, max(1,bankInstalment-bankPrepaid))
    var bankMissed = 0          // কিস্তি মিসের সংখ্যা (সুনামে প্রভাব)
    // নিজের বাণিজ্য নৌকা (ঘাট থেকে)
    var hasBoat = false
    var boatDaysLeft = 0        // যাত্রায় বাকি দিন, ০ = ঘাটে
    var boatPendingIncome = 0   // ফিরলে পাওয়া টাকা
    var boatTrips = 0
    var lastDailyAbs = -1       // দ্বিগুণ দৈনিক হিসাব আটকাতে

    fun stock(c: V12Crop) = cropStock[c] ?: 0
    fun price(c: V12Crop) = cropPrices[c] ?: c.basePrice

    /** নষ্ট/অবৈধ মান ছেঁটে ফেলা; ভাঙা টাইলের overlay মুছে ফেলা। */
    fun sanitise(g: GameState) {
        for (k in cropStock.keys.toList())
            cropStock[k] = (cropStock[k] ?: 0).coerceIn(0, 1_000_000)
        for (k in cropPrices.keys.toList())
            cropPrices[k] = (cropPrices[k] ?: k.basePrice)
                .coerceIn(max(3, k.basePrice / 2), k.basePrice * 2)
        tileCrop.keys.retainAll { i ->
            val t = g.tiles.getOrNull(i / GameState.W)?.getOrNull(i % GameState.W)
            t != null && t.type == TileType.FARM && t.crop >= 0f
        }
        tileTree.keys.retainAll { i ->
            val t = g.tiles.getOrNull(i / GameState.W)?.getOrNull(i % GameState.W)
            t != null && t.tree
        }
        flowDirty = true
        canals.retainAll { i ->
            val t = g.tiles.getOrNull(i / GameState.W)?.getOrNull(i % GameState.W)
            t != null && t.type != TileType.WATER && t.type != TileType.POND &&
                g.buildingAt(t.x, t.y) == null
        }
        canalSilt.keys.retainAll { it in canals }
        for (k in canalSilt.keys.toList())
            canalSilt[k] = (canalSilt[k] ?: 0).coerceIn(0, 100)
        bankSavings = bankSavings.coerceIn(0, 10_000_000)
        bankLoan = bankLoan.coerceIn(0, 10_000_000)
        bankInstalment = bankInstalment.coerceIn(0, 1_000_000)
        bankMissed = bankMissed.coerceIn(0, 99)
        if (bankLoan <= 0) { bankLoan = 0; bankInstalment = 0; bankPrepaid = 0; bankDueDayAbs = -1 }
        else {
            if (bankInstalment == 0) bankInstalment = (bankLoan + 5) / 6
            bankPrepaid = bankPrepaid.coerceIn(0,bankInstalment-1)
            if (bankDueDayAbs < 1) bankDueDayAbs = g.dayAbs() + 30
        }
        boatDaysLeft = boatDaysLeft.coerceIn(0, 30)
        boatPendingIncome = boatPendingIncome.coerceIn(0, 1_000_000)
        boatTrips = boatTrips.coerceIn(0, 1_000_000)
        if (!hasBoat) { boatDaysLeft = 0; boatPendingIncome = 0 }
    }
}

object V12 {
    fun idx(x: Int, y: Int) = y * GameState.W + x
    private fun tr(g: GameState, bn: String, en: String) = if (L10n.isEn(g)) en else bn

    // ---------------------------------------------------------- ঘুম/আশ্রয়
    /**
     * রাতে ঘুমের গন্তব্য: নিজের পরিবারের ঘর, না থাকলে তাঁবু, তাও না
     * থাকলে যেকোনো ঘর/তাঁবু (ভাগাভাগি)। রাস্তা কখনো নয়।
     * কোনো আশ্রয়ই না থাকলে কেন্দ্রের কাছে ত্রাণ-তাঁবু বসে (একবার)।
     */
    fun homeAt(g: GameState,x: Int,y: Int): Boolean {
        val b = g.buildingAt(x,y) ?: return false
        return b.progress >= 1f && (b.type == BuildingType.HOUSE || b.type == BuildingType.TENT)
    }
    fun insideHome(g: GameState,v: Villager) = homeAt(g,v.x.toInt(),v.y.toInt())

    fun reachableShelter(g: GameState,v: Villager): Pair<Int,Int>? {
        val x = v.x.toInt(); val y = v.y.toInt()
        for (b in g.buildings) if (homeAt(g,b.x,b.y) &&
            (x == b.x && y == b.y || pathHome(g,x,y,b.x,b.y).isNotEmpty())) return b.x to b.y
        return ensureEmergencyTent(g,v)
    }

    fun shelterTile(g: GameState, v: Villager): Pair<Int, Int>? {
        v.reliefHome?.let { if (homeAt(g,it.first,it.second)) return it }
        val fam = g.familyOf(v)
        if (fam != null && fam.homeX >= 0) {
            val b = g.buildingAt(fam.homeX, fam.homeY)
            if (b != null && (b.type == BuildingType.HOUSE || b.type == BuildingType.TENT) &&
                b.progress >= 1f) return fam.homeX to fam.homeY
        }
        val shelters = g.buildings.filter {
            (it.type == BuildingType.HOUSE || it.type == BuildingType.TENT) && it.progress >= 1f
        }
        if (shelters.isNotEmpty()) {
            // তাঁবু আগে নয় — কাছের আশ্রয়; ঘর থাকলে ঘরই ভালো
            val best = shelters.minByOrNull {
                abs(it.x - v.x) + abs(it.y - v.y) + if (it.type == BuildingType.TENT) 2f else 0f
            }!!
            return best.x to best.y
        }
        return ensureEmergencyTent(g, v)
    }

    /** আশ্রয়হীন গ্রামে ত্রাণ-তাঁবু: মানুষের কাছের শুকনো ডাঙায় (রাস্তায় নয়)। */
    fun ensureEmergencyTent(g: GameState, near: Villager?): Pair<Int, Int>? {
        val cx = near?.x?.toInt() ?: 32; val cy = near?.y?.toInt() ?: 24
        // Search the reachable component only. A closer bank across a river
        // can otherwise accumulate inaccessible relief tents every night.
        if (g.tile(cx,cy) == null) return null
        val visited = BooleanArray(GameState.W*GameState.H)
        val queue = ArrayDeque<Tile>()
        fun visit(x: Int,y: Int) {
            val t = g.tile(x,y) ?: return
            val i = idx(x,y)
            if (visited[i]) return
            visited[i] = true
            if (!Land.safe(g,t)) return
            queue.addLast(t)
        }
        visit(cx,cy)
        var best: Tile? = null
        while (queue.isNotEmpty()) {
            val t = queue.removeFirst()
            if ((t.type==TileType.GRASS || t.type==TileType.FERTILE || t.type==TileType.SAND) &&
                Footprint.of(BuildingType.TENT).problem(g,t.x,t.y)==null) {
                best=t; break
            }
            visit(t.x-1,t.y); visit(t.x+1,t.y); visit(t.x,t.y-1); visit(t.x,t.y+1)
        }
        val spot = best ?: return null
        g.buildings.add(Building(BuildingType.TENT, spot.x, spot.y)
            .apply { progress = 1f; seed = spot.x * 31 + spot.y })
        Living.assignHomes(g)
        Simulation.say(g, tr(g,
            "আশ্রয় না থাকায় ত্রাণ-তাঁবু বসানো হয়েছে — রাতে সবাই সেখানে ঘুমাবে। ঘর বানালে আরাম বাড়বে।",
            "A relief tent was pitched — everyone sleeps there at night. Build houses for comfort."))
        return spot.x to spot.y
    }

    fun atShelter(g: GameState, v: Villager): Boolean {
        if (!insideHome(g,v)) return false
        val s = shelterTile(g, v) ?: return false
        return Land.sameLot(g,v.x.toInt(),v.y.toInt(),s.first,s.second)
    }

    /**
     * ঘরে ফেরার পথ: ভবন/গাছের পাশ দিয়ে যাওয়া যায় (উঠোন), কিন্তু
     * নদী/পুকুর/বন্যার পানি নয়। শেষ টাইলটাই ঘর/তাঁবু।
     * সাধারণ findPath ভবনের টাইলে ঢুকতে দেয় না বলেই রাস্তায় ঘুম হতো।
     */
    fun pathHome(g: GameState, sx: Int, sy: Int, tx: Int, ty: Int) =
        g.routes.path(sx,sy,tx,ty,yards = true)

    // ---------------------------------------------------------- খাল/সেচ
    /** খালের পাশের জমি সেচ পায় কি না (পলি বেশি হলে প্রবাহ বন্ধ)। */
    fun canalIrrigated(g: GameState, t: Tile): Boolean {
        if (g.works.at(t) == VillageWorks.Job.IRRIGATE) return true
        if (g.v12.canals.isEmpty()) return false
        for (dy in -1..1) for (dx in -1..1) {
            if (g.tile(t.x+dx,t.y+dy) == null || dx == 0 && dy == 0) continue
            if (g.v12.flowing(g,idx(t.x + dx, t.y + dy))) return true
        }
        return false
    }

    fun canalSource(g: GameState, x: Int, y: Int): Boolean {
        fun wet(t: Tile?) = t != null && (t.type == TileType.WATER || t.type == TileType.POND ||
            g.v12.flowing(g,idx(t.x,t.y)))
        return wet(g.tile(x-1,y)) || wet(g.tile(x+1,y)) || wet(g.tile(x,y-1)) || wet(g.tile(x,y+1))
    }

    fun canalCount(g: GameState) = g.v12.canals.size

    /** খাল খনন: প্রতি টাইল ১০০ টাকা। নদী/পুকুর/ভবন/রাস্তা/ফসলে নয়। */
    fun digCanal(g: GameState, x: Int, y: Int): String {
        val t = g.tile(x, y) ?: return tr(g, "মানচিত্রের বাইরে।", "Outside the map.")
        val i = idx(x, y)
        if (i in g.v12.canals) return tr(g,
            "এখানে আগেই খাল আছে (পলি ${bn(g.v12.canalSilt[i] ?: 0)}%)। পলি ৮০% ছাড়ালে সেচ বন্ধ হয়ে যায় — ভাঙা টুলে খাল তুলে আবার কাটলে পলি সাফ হবে।",
            "A canal is already here (silt ${g.v12.canalSilt[i] ?: 0}%). Above 80% silt irrigation stops.")
        if (t.type == TileType.WATER) return tr(g, "নদীতে খাল কাটা যায় না — পাড়ের ডাঙা থেকে জমির দিকে কাটুন।", "Dig from the bank toward the fields, not in the river.")
        if (t.type == TileType.POND) return tr(g, "পুকুরে খাল নয় — পুকুরের পাড় থেকে কাটুন।", "Dig from the pond bank.")
        if (t.type == TileType.ROAD) return tr(g, "রাস্তার ওপর খাল নয়। পাশের জমি দিয়ে কাটুন।", "No canal over a road.")
        if (g.buildingAt(x, y) != null) return tr(g, "ভবনের জায়গায় খাল নয়। খালি জায়গায় কাটুন।", "No canal under a building.")
        if (t.tree) return tr(g, "গাছ আছে — আগে ভাঙা টুলে গাছ কেটে কাঠ নিন, তারপর খাল কাটুন।", "Cut the tree first.")
        if (t.crop >= 0f) return tr(g, "ফসল আছে — ফসল তুলে তারপর খাল কাটুন, নইলে ফসল নষ্ট হবে।", "Harvest first, then dig.")
        if (t.flooded) return tr(g, "বন্যার পানি জমে আছে — পানি নামলে খাল কাটুন।", "Wait for floodwater to recede.")
        // খালের কাজ তখনই, যখন পানির উৎস বা আরেক খালের সঙ্গে যুক্ত
        if (g.works.at(t) != null) return tr(g,"আগে সরঞ্জাম সরান।","Remove the fixture first.")
        val linked = canalSource(g,x,y)
        if (!linked) return tr(g,
            "খাল পানির সঙ্গে যুক্ত হতে হবে — নদী/পুকুরের পাশ থেকে শুরু করে জমির দিকে একটার পর একটা কাটুন।",
            "A canal must connect to water — start at a river/pond bank and dig tile by tile.")
        val cost = g.config.canalCostPerTile
        if (g.taka < cost) return tr(g,
            "টাকা কম: খাল কাটতে প্রতি টাইলে ${bn(cost)} টাকা লাগবে, আছে ${bn(g.taka)} টাকা।",
            "Not enough taka: a canal tile costs $cost, you have ${g.taka}.")
        g.taka -= cost
        g.v12.canals.add(i); g.v12.canalSilt[i] = 0
        Land.rescueAll(g)
        g.v12.flowDirty = true; g.terrainDirty = true
        return tr(g,
            "খাল কাটা হয়েছে। পাশের জমিতে সেচ পৌঁছাবে — ফসল দ্রুত বাড়বে, শুকনো মৌসুমেও পানি মিলবে।",
            "Canal dug. Neighbouring fields are now irrigated.")
    }

    fun removeCanal(g: GameState, x: Int, y: Int): Boolean {
        val i = idx(x, y)
        if (g.tile(x,y) == null || i !in g.v12.canals) return false
        g.v12.flowDirty = true; g.terrainDirty = true
        g.works.clearSite(g.tiles[y][x])
        g.v12.canals.remove(i); g.v12.canalSilt.remove(i)
        g.canalBoat.checkRoute(g)
        return true
    }

    // ---------------------------------------------------------- ব্যাংক
    fun hasBank(g: GameState) = g.countBuilt(BuildingType.BANK) > 0

    fun bankDeposit(g: GameState, amount: Int): String {
        if (!hasBank(g)) return tr(g, "আগে ব্যাংক ভবন বানান — ব্যাংক টুলে খালি জমিতে ছুঁন।", "Build a bank first.")
        if (amount !in 1..1_000_000) return tr(g,"১ থেকে ১০ লক্ষ টাকার মধ্যে পরিমাণ দিন।","Enter 1 to 1,000,000 taka.")
        val n = amount
        if (g.taka < n) return tr(g, "টাকা কম: জমা দিতে ${bn(n)} টাকা লাগবে, আছে ${bn(g.taka)} টাকা।", "Not enough taka to deposit $n.")
        if (g.v12.bankSavings > 10_000_000 - n) return tr(g,"সঞ্চয়ের সীমা পেরিয়ে যাবে।","Savings limit exceeded.")
        g.taka -= n; g.v12.bankSavings += n
        return tr(g, "ব্যাংকে ${bn(n)} টাকা জমা হয়েছে। মোট সঞ্চয় ${bn(g.v12.bankSavings)} টাকা, মাসে ১% সুদ আসবে।",
            "Deposited $n taka. Savings ${g.v12.bankSavings}, 1% monthly interest.")
    }

    fun bankWithdraw(g: GameState, amount: Int): String {
        if (!hasBank(g)) return tr(g, "আগে ব্যাংক ভবন বানান।", "Build a bank first.")
        if (amount !in 1..1_000_000) return tr(g,"১ থেকে ১০ লক্ষ টাকার মধ্যে পরিমাণ দিন।","Enter 1 to 1,000,000 taka.")
        val n = amount
        if (g.v12.bankSavings < n) return tr(g,
            "সঞ্চয়ে টাকা কম: তুলতে চাইছেন ${bn(n)} টাকা, জমা আছে ${bn(g.v12.bankSavings)} টাকা।",
            "Savings too low: want $n, have ${g.v12.bankSavings}.")
        g.v12.bankSavings -= n; g.works.wallet.credit(n)
        return tr(g, "ব্যাংক থেকে ${bn(n)} টাকা তোলা হয়েছে। সঞ্চয় বাকি ${bn(g.v12.bankSavings)} টাকা।",
            "Withdrew $n taka. Savings left ${g.v12.bankSavings}.")
    }

    /** ব্যাংক ঋণ: সুনাম অনুযায়ী সীমা, মাসে ২% সুদ, ৬ কিস্তি। */
    fun bankBorrow(g: GameState, amount: Int): String {
        if (!hasBank(g)) return tr(g, "আগে ব্যাংক ভবন বানান — ঋণ সেখান থেকেই মিলবে।", "Build a bank first to borrow.")
        if (g.v12.bankLoan > 0) return tr(g,
            "আগের ব্যাংক ঋণ বাকি ${bn(g.v12.bankLoan)} টাকা — সেটা শোধ হলে নতুন ঋণ মিলবে।",
            "Previous bank loan of ${g.v12.bankLoan} is still unpaid.")
        val limit = 1000 + g.economy.reputation.coerceIn(0, 100) * 40 +
            g.countBuilt(BuildingType.BANK) * 500
        if (amount !in 1..1_000_000) return tr(g,"১ থেকে ১০ লক্ষ টাকার মধ্যে পরিমাণ দিন।","Enter 1 to 1,000,000 taka.")
        val n = amount
        if (n > limit) return tr(g,
            "ঋণের সীমা ছাড়িয়েছে: সুনাম অনুযায়ী সর্বোচ্চ ${bn(limit)} টাকা মিলবে, চাইছেন ${bn(n)} টাকা। সুনাম বাড়লে সীমা বাড়বে।",
            "Loan limit is $limit taka at your reputation; you asked for $n.")
        val total = n + n * 2 * 6 / 100 // ৬ মাসে ২% করে সরল সুদ
        g.works.wallet.credit(n)
        g.v12.bankPrepaid = 0
        g.v12.bankLoan = total
        g.v12.bankInstalment = (total + 5) / 6
        g.v12.bankDueDayAbs = g.dayAbs() + 30
        return tr(g,
            "ব্যাংক থেকে ${bn(n)} টাকা ঋণ মিলেছে। সুদসহ শোধ ${bn(total)} টাকা, মাসে ${bn(g.v12.bankInstalment)} টাকা করে ৬ কিস্তি।",
            "Borrowed $n taka. Repay $total in 6 monthly instalments of ${g.v12.bankInstalment}.")
    }

    fun bankRepay(g: GameState, amount: Int): String {
        if (g.v12.bankLoan <= 0) return tr(g, "ব্যাংকের কোনো ঋণ বাকি নেই।", "No bank loan outstanding.")
        if (amount <= 0) return tr(g,"শূন্যের চেয়ে বেশি পরিমাণ দিন।","Enter a positive amount.")
        val pay = minOf(amount, g.v12.bankLoan, g.taka)
        if (pay <= 0) return tr(g,
            "টাকা কম: কিস্তি দিতে টাকা লাগবে, হাতে আছে ${bn(g.taka)} টাকা, ঋণ বাকি ${bn(g.v12.bankLoan)} টাকা।",
            "No taka in hand to repay; loan left ${g.v12.bankLoan}.")
        g.taka -= pay; g.v12.bankLoan -= pay
        if (g.v12.bankInstalment > 0) {
            val paid = g.v12.bankPrepaid + pay
            val periods = paid / g.v12.bankInstalment
            g.v12.bankPrepaid = paid % g.v12.bankInstalment
            if (periods > 0) g.v12.bankDueDayAbs = max(g.dayAbs(),g.v12.bankDueDayAbs) + 30 * periods
        }
        if (g.v12.bankLoan <= 0) {
            g.v12.bankLoan = 0; g.v12.bankInstalment = 0; g.v12.bankPrepaid = 0; g.v12.bankDueDayAbs = -1
            g.economy.reputation = min(100, g.economy.reputation + 4)
            return tr(g, "ব্যাংকের ঋণ পুরো শোধ হয়েছে! সুনাম বেড়েছে।", "Bank loan fully repaid! Reputation up.")
        }
        return tr(g, "${bn(pay)} টাকা কিস্তি দেওয়া হয়েছে। ঋণ বাকি ${bn(g.v12.bankLoan)} টাকা।",
            "Paid $pay taka. Loan left ${g.v12.bankLoan}.")
    }

    // ---------------------------------------------------------- সোলার/বিদ্যুৎ
    fun solarPanels(g: GameState) = g.countBuilt(BuildingType.SOLARPLANT)
    /** মেঘলা/বৃষ্টিতে কম, রোদে বেশি: ০..১ বিদ্যুৎ-সরবরাহের মান। */
    fun powerLevel(g: GameState): Float {
        val panels = solarPanels(g)
        if (panels == 0) return 0f
        val sun = (1f - finiteClamp(g.weather.cloudCover, 0.4f, 0f, 1f) * 0.75f) *
            (1f - finiteClamp(g.weather.rainIntensity, 0f, 0f, 1f) * 0.6f)
        val homes = max(1, g.countBuilt(BuildingType.HOUSE) + g.countBuilt(BuildingType.TENT))
        return finiteClamp(panels * 2.2f * sun / homes, 0f, 0f, 1f)
    }

    // ---------------------------------------------------------- নৌ-বাণিজ্য
    fun buyBoat(g: GameState): String {
        if (g.v12.hasBoat) return tr(g, "নিজের বাণিজ্য নৌকা আগেই আছে। ঘাটে ছুঁলে যাত্রায় পাঠানো যাবে।", "You already own a trade boat.")
        if (g.countBuilt(BuildingType.GHAT) == 0) return tr(g,
            "আগে নদীর কিনারে ঘাট বানান — নৌকা ঘাটেই ভিড়বে।", "Build a jetty on the river bank first.")
        if (g.level < 2) return tr(g,
            "নৌকা কিনতে গ্রামের লেভেল ২ লাগবে, এখন লেভেল ${bn(g.level)}।", "Village level 2 required for a boat.")
        if (g.taka < 1800) return tr(g,
            "টাকা কম: বাণিজ্য নৌকা কিনতে ১৮০০ টাকা লাগবে, আছে ${bn(g.taka)} টাকা।",
            "A trade boat costs 1800 taka; you have ${g.taka}.")
        g.taka -= 1800; g.v12.hasBoat = true
        return tr(g, "নিজের বাণিজ্য নৌকা কেনা হয়েছে! ঘাট থেকে পণ্য পাঠালে অন্য গ্রামে বেশি দরে বিক্রি হবে।",
            "Trade boat bought! Send goods from the jetty for better prices.")
    }

    fun boatCrop(g: GameState): V12Crop? {
        // পণ্য বাছাই: নতুন ফসল আগে (দর বেশি), তারপর পুরনো মজুদ
        var bestCrop: V12Crop? = null; var bestValue = 0
        for (c in V12Crop.values()) {
            val v = g.v12.stock(c) * Economy.cropPrice(g,c)
            if (g.v12.stock(c) >= 5 && v > bestValue) { bestValue = v; bestCrop = c }
        }
        return bestCrop
    }

    fun boatSurplus(g: GameState) = max(0, g.rice - g.population * 2) + g.veg + g.mustard + g.fishStock

    /**
     * নৌকায় পণ্য পাঠানো: মজুদ থেকে সবচেয়ে দামি বাড়তি পণ্য (নতুন ফসলসহ)
     * তুলে ৩–৫ দিনে ১৩০% দরে বিক্রি। বর্ষায় যাত্রা ধীর ও ঝুঁকি বেশি।
     */
    fun sendBoat(g: GameState): String {
        if (!g.v12.hasBoat) return tr(g,"আগে বাণিজ্য নৌকা কিনুন।","Buy a trade boat first.")
        if (g.v12.boatDaysLeft > 0) return tr(g,
            "নৌকা যাত্রায় আছে — ফিরতে আরো ${bn(g.v12.boatDaysLeft)} দিন। ফিরলে ${bn(g.v12.boatPendingIncome)} টাকা আসবে।",
            "Boat is away, back in ${g.v12.boatDaysLeft} days with ${g.v12.boatPendingIncome} taka.")
        if (g.countBuilt(BuildingType.GHAT) == 0) return tr(g,
            "ঘাট নেই — নৌকা ভেড়ার জায়গা চাই। নদীর কিনারে ঘাট বানান।", "No jetty for the boat.")
        val bestCrop = boatCrop(g)
        val monsoon = g.month == 2 || g.month == 3
        val days = if (monsoon) 5 else 3
        if (bestCrop != null && g.v12.stock(bestCrop) >= 5) {
            val qty = min(30, g.v12.stock(bestCrop))
            g.voyages.pending="c"+bestCrop.name+"="+qty
            g.v12.cropStock[bestCrop] = g.v12.stock(bestCrop) - qty
            val income = (qty * Economy.cropPrice(g,bestCrop) * 1.3f).roundToInt()
            g.v12.boatDaysLeft = days; g.v12.boatPendingIncome = income; g.v12.boatTrips++
            return tr(g,
                "নৌকায় ${bn(qty)} ঝুড়ি ${bestCrop.bn} পাঠানো হয়েছে। ${bn(days)} দিনে ফিরে প্রায় ${bn(income)} টাকা আসবে।",
                "Sent $qty baskets of ${bestCrop.en}. Back in $days days with about $income taka.")
        }
        val surplus = boatSurplus(g)
        if (surplus < 10) return tr(g,
            "পাঠানোর মতো বাড়তি পণ্য নেই — ফসল/মাছের মজুদ বাড়লে নৌকা ছাড়া যাবে (কমপক্ষে ১০ একক বাড়তি চাই)।",
            "Not enough surplus goods to ship (need at least 10 units).")
        val qty = min(30, surplus)
        var left = qty
        val takeVeg = min(left, g.veg); g.veg -= takeVeg; left -= takeVeg
        val takeMus = min(left, g.mustard); g.mustard -= takeMus; left -= takeMus
        val takeFish = min(left, g.fishStock); g.fishStock -= takeFish; left -= takeFish
        val takeRice = min(left, max(0, g.rice - g.population * 2)); g.rice -= takeRice
        g.voyages.pending=buildList {
            if (takeVeg>0) add("gVEG="+takeVeg)
            if (takeMus>0) add("gMUSTARD="+takeMus)
            if (takeFish>0) add("gFISH="+takeFish)
            if (takeRice>0) add("gRICE="+takeRice)
        }.joinToString(",")
        val income = qty * 75
        g.v12.boatDaysLeft = days; g.v12.boatPendingIncome = income; g.v12.boatTrips++
        return tr(g,
            "নৌকায় ${bn(qty)} একক পণ্য পাঠানো হয়েছে। ${bn(days)} দিনে ফিরে প্রায় ${bn(income)} টাকা আসবে।",
            "Sent $qty units of goods. Back in $days days with about $income taka.")
    }

    // ---------------------------------------------------------- দৈনিক হিসাব
    /**
     * রোজ একবার: নতুন ফসলের দর, বাজারে বিক্রি, খালে পলি, ব্যাংকের
     * সুদ/কিস্তি, সোলারের আয়-সুখ, নৌকার ফেরা। Simulation.daily ডাকে।
     */
    internal fun tradeCrops(g:GameState):Int {
        // দর: মৌসুমে সস্তা, অফ-মৌসুমে দামি, মজুদের চাপ
        val haat = Haat.today(g)
        for (c in V12Crop.values()) {
            val season = if (g.month in c.bestMonths) 0.82f else 1.12f
            val demand = 14f + g.population
            val pressure = sqrt(demand / (g.v12.stock(c) + demand * 0.6f))
            val wave = 1f + 0.1f * sin(g.day * 0.9f + c.ordinal * 1.7f)
            g.v12.cropPrices[c] = (c.basePrice * season * pressure * wave * (if (haat) 1.25f else 1f)).roundToInt()
                .coerceIn(max(3, c.basePrice / 2), c.basePrice * 2)
        }
        // বাজারে নতুন ফসল বিক্রি (গুদাম থাকলে দ্বিগুণ)
        if (g.countBuilt(BuildingType.MARKET) > 0) {
            val cap = (if (haat) 16 else 8) * (1 + g.countBuilt(BuildingType.WAREHOUSE) + g.works.extra(BuildingType.WAREHOUSE))
            var sales = 0
            val keep = if (g.workers.any { it.role == WorkerRole.MARKET }) 4 else 0
            for (c in V12Crop.values()) {
                val s = min(g.v12.stock(c)-keep, cap)
                if (s > 0) {
                    g.v12.cropStock[c] = g.v12.stock(c) - s
                    sales += s * Economy.cropPrice(g,c)
                }
            }
            if (sales > 0) {
                g.works.wallet.credit(sales)
                g.economy.businessIncomeMonth += sales
                return sales
            }
        }
        return 0
    }

    fun daily(g: GameState) {
        if (g.v12.lastDailyAbs == g.dayAbs()) return
        g.v12.lastDailyAbs = g.dayAbs()
        g.v12.sanitise(g)
        tradeCrops(g)
        // খালে পলি: বর্ষায় দ্রুত, শুকনোতে ধীরে; সেচ পাওয়া জমির কাদা/আর্দ্রতা
        val siltRate = if (g.month == 2 || g.month == 3) 4 else 1
        for (i in g.v12.canals) {
            val s = ((g.v12.canalSilt[i] ?: 0) + siltRate).coerceAtMost(100)
            g.v12.canalSilt[i] = s
            if (s < 80+siltRate) g.terrainDirty = true
            if (s in 80 until 80+siltRate) Simulation.say(g, tr(g,
                "খালে পলি জমে সেচ প্রায় বন্ধ — ভাঙা টুলে খাল তুলে আবার কাটলে প্রবাহ ফিরবে।",
                "Canal silt is choking irrigation — re-dig it to restore flow."))
        }
        g.v12.flowDirty = true
        g.canalBoat.checkRoute(g)
        // ব্যাংক: মাসের ১ তারিখে সঞ্চয়ে ১% সুদ; কিস্তির দিনে অটো-কাটা
        if (hasBank(g) && g.day == 1 && g.v12.bankSavings > 0) {
            val interest = g.v12.bankSavings / 100
            g.v12.bankSavings = (g.v12.bankSavings + interest).coerceAtMost(10_000_000)
        }
        if (g.v12.bankLoan > 0 && g.v12.bankDueDayAbs in 1..g.dayAbs()) {
            val need = g.v12.instalmentDue()
            g.v12.bankPrepaid = 0
            if (g.taka >= need) {
                g.taka -= need; g.v12.bankLoan -= need
                Simulation.say(g, tr(g,
                    "ব্যাংকের কিস্তি ${bn(need)} টাকা কাটা হয়েছে। ঋণ বাকি ${bn(g.v12.bankLoan)} টাকা।",
                    "Bank instalment of $need taka paid. Loan left ${g.v12.bankLoan}."))
                if (g.v12.bankLoan <= 0) {
                    g.v12.bankLoan = 0; g.v12.bankInstalment = 0; g.v12.bankPrepaid = 0; g.v12.bankDueDayAbs = -1
                    g.economy.reputation = min(100, g.economy.reputation + 4)
                } else g.v12.bankDueDayAbs = g.dayAbs() + 30
            } else {
                g.v12.bankMissed++
                g.v12.bankLoan = (g.v12.bankLoan + g.v12.bankLoan * 2 / 100).coerceAtMost(10_000_000)
                g.economy.reputation = max(0, g.economy.reputation - 5)
                g.v12.bankDueDayAbs = g.dayAbs() + 30
                Simulation.say(g, tr(g,
                    "ব্যাংকের কিস্তি মিস হয়েছে — হাতে টাকা ছিল না। জরিমানা সুদ যোগ হয়েছে, সুনাম কমেছে। ঋণ এখন ${bn(g.v12.bankLoan)} টাকা।",
                    "Bank instalment missed — penalty interest added, reputation down. Loan now ${g.v12.bankLoan}."))
            }
        }
        // সোলার: বিদ্যুৎ থাকলে রাতের আলো/দোকানের আয় ও সুখ
        val power = powerLevel(g)
        if (power > 0f) {
            val income = (solarPanels(g) * 18 * power).roundToInt() +
                if (g.countBuilt(BuildingType.MARKET) > 0) (30 * power).roundToInt() else 0
            if (income > 0) {
                g.works.wallet.credit(income)
                g.economy.businessIncomeMonth += income
            }
            if (power > 0.5f) for (f in g.families)
                f.happiness = min(100, f.happiness + 1)
        }
        // নৌকা ফেরা (বর্ষায় ঝুঁকি: কিছু পণ্য নষ্ট হতে পারে)
        if (g.v12.hasBoat && g.v12.boatDaysLeft > 0) {
            g.v12.boatDaysLeft--
            if (g.v12.boatDaysLeft == 0) {
                var income = g.v12.boatPendingIncome
                if ((g.month == 2 || g.month == 3) && income > 0 && g.day % 4 == 0) {
                    income = income * 3 / 4
                    Simulation.say(g, tr(g,
                        "বর্ষার স্রোতে নৌকার কিছু পণ্য নষ্ট হয়েছে — আয় কম এসেছে: ${bn(income)} টাকা।",
                        "Monsoon current spoiled some cargo — income reduced to $income taka."))
                } else Simulation.say(g, tr(g,
                    "বাণিজ্য নৌকা ফিরেছে — ${bn(income)} টাকা আয় হয়েছে।",
                    "Trade boat returned — earned $income taka."))
                g.works.wallet.credit(income)
                if (income > 0) g.works.wallet.earnTokens(Official.TRADE_TOKENS)
                g.economy.businessIncomeMonth += income
                g.voyages.record(g,-1,true,g.voyages.pending.ifEmpty { "old=0" },0,income)
                g.voyages.pending=""
                g.v12.boatPendingIncome = 0
            }
        }
    }

    /** নতুন ফসলের বৃদ্ধি-গুণক (Nature.cropGrowthFactor-এর সঙ্গে মিলিয়ে)। */
    fun cropGrowthFactor(g: GameState, t: Tile, crop: V12Crop): Float {
        var f = crop.seasonFactor(g.month)
        f *= 0.82f + t.fertility * 0.42f
        f *= 1f - g.mapDef().salinity * 0.45f
        if (canalIrrigated(g, t)) f *= 1.35f
        else if (Simulation.nearWater(g, t.x, t.y)) f *= 1.2f
        if (Simulation.nearBuilding(g, t.x, t.y, BuildingType.TUBEWELL, 3)) f *= 1.2f
        if (t.flooded) f *= when {
            t.floodDepth < 0.30f -> 0.35f + crop.floodTolerance * 0.6f
            t.floodDepth < 0.65f -> 0.12f + crop.floodTolerance * 0.3f
            else -> 0.05f
        }
        return finiteClamp(f, 1f, 0.15f, 3f)
    }

    fun sowV12(g: GameState, t: Tile, crop: V12Crop): String {
        if (idx(t.x,t.y) in g.v12.canals) return tr(g,"খালের ওপর বীজ নয়।","Cannot sow in a canal.")
        if (t.type != TileType.FARM) return tr(g,
            "আগে জমি তৈরি করুন (জমি টুল দিয়ে ঘাসজমিতে ছুঁন), তারপর ${crop.bn} বীজ বুনুন।",
            "Prepare farmland first, then sow ${crop.en}.")
        if (t.crop >= 0f) {
            val cur = g.v12.tileCrop[idx(t.x, t.y)]?.bn ?: t.cropKind.label
            return tr(g, "এখানে $cur আছে। ফসল তুলে তারপর বীজ বুনুন।", "A crop is already growing here.")
        }
        if (t.flooded) return tr(g, "বন্যার পানি জমে আছে — পানি নামলে ${crop.bn} বুনুন।", "Wait for floodwater to recede.")
        val seedCost = g.config.seedCost(crop.seedCost)
        if (g.taka < seedCost) return tr(g,
            "টাকা কম: ${crop.bn} বীজ কিনতে ${bn(seedCost)} টাকা লাগবে, আছে ${bn(g.taka)} টাকা।",
            "Not enough taka: ${crop.en} seed costs $seedCost, you have ${g.taka}.")
        g.taka -= seedCost
        FieldCare.sow(t); t.cropKind = CropKind.VEG // রেন্ডারের জন্য সবুজ ফসল-আকৃতি
        g.v12.tileCrop[idx(t.x, t.y)] = crop
        val seasonNote = if (g.month in crop.bestMonths)
            tr(g, " এখনই ${crop.bn}-এর সেরা মৌসুম।", " This is the best season for ${crop.en}.")
        else tr(g, " ${crop.bn}-এর সেরা মৌসুমে ফলন আরো ভালো হতো।", " Yield is best in its season.")
        return tr(g, "${crop.bn} বীজ বোনা হয়েছে।", "${crop.en} sown.") + seasonNote
    }

    fun harvestV12(g: GameState, t: Tile, crop: V12Crop): String {
        if (g.tile(t.x,t.y) !== t || t.type != TileType.FARM || t.crop != 1f ||
            g.v12.tileCrop[idx(t.x,t.y)] != crop)
            return tr(g,"নির্বাচিত ফসল পাকা অবস্থায় নেই।","Select a ripe plot of this crop.")
        Simulation.harvestStorageError(g,t)?.let { return it }
        val amt = Simulation.cropYield(g,t)
        g.v12.cropStock[crop] = g.v12.stock(crop) + amt
        g.v12.tileCrop.remove(idx(t.x, t.y))
        t.crop = -1f; g.harvested++
        Simulation.gainXpSay(g, 6)
        val hint = if (g.countBuilt(BuildingType.MARKET) == 0)
            tr(g, " বাজার থাকলে রোজ বিক্রি হয়ে টাকা আসত।", " A market would sell it daily.")
        else tr(g, " বাজারে রোজ বিক্রি হবে, দর এখন ${bn(Economy.cropPrice(g,crop))} টাকা/ঝুড়ি।",
            " It will sell at the market, now ${Economy.cropPrice(g,crop)} taka/basket.")
        return tr(g, "${crop.bn} তোলা হয়েছে: +${bn(amt)} ঝুড়ি।", "${crop.en} harvested: +$amt baskets.") + hint
    }

    fun plantTreeV12(g: GameState, t: Tile, tree: V12Tree): String {
        if (g.works.busy(t.x,t.y) || g.works.at(t)!=null) return tr(g,"খালি জায়গায় চারা লাগান।","Choose an empty tile.")
        if (t.type == TileType.WATER) return tr(g, "নদীতে ${tree.bn} হবে না। ডাঙায় ছুঁন।", "Plant on land, not in the river.")
        if (t.type == TileType.POND) return tr(g, "পুকুরে ${tree.bn} নয়। পাড়ের ঘাসজমিতে লাগান।", "Plant on the pond bank.")
        if (t.type == TileType.ROAD) return tr(g, "রাস্তার ওপর ${tree.bn} নয়। পাশের খালি জায়গায় লাগান।", "Not on a road.")
        if (t.type == TileType.FARM) return tr(g, "জমিতে ${tree.bn} নয়, ফসল হবে। খালি ঘাসজমিতে লাগান।", "Not on farmland.")
        if (t.tree) {
            val cur = g.v12.tileTree[idx(t.x, t.y)]?.bn ?: "গাছ"
            return tr(g, "এখানে আগেই $cur আছে।", "A tree is already here.")
        }
        if (g.buildingAt(t.x, t.y) != null) return tr(g, "ভবনের জায়গায় ${tree.bn} নয়। খালি জায়গায় লাগান।", "Not on a building.")
        if (idx(t.x, t.y) in g.v12.canals) return tr(g, "খালের ওপর গাছ নয় — পাড়ে লাগালে মাটি ধরবে।", "Plant beside the canal, not in it.")
        if (t.flooded && tree != V12Tree.HIJOL) return tr(g,
            "পানি জমে আছে — পানি নামলে ${tree.bn} লাগান, নইলে পচে যাবে। হিজল হলে পানির ধারেও চলে।",
            "Wait for water to recede (hijol tolerates wet banks).")
        if (g.taka < tree.cost) return tr(g,
            "টাকা কম: ${tree.bn} চারা কিনতে ${bn(tree.cost)} টাকা লাগবে, আছে ${bn(g.taka)} টাকা।",
            "Not enough taka: ${tree.en} sapling costs ${tree.cost}, you have ${g.taka}.")
        g.taka -= tree.cost
        t.tree = true; t.treeGrowth = 0.08f; t.fruit = 0f
        t.treeSeed = (t.x * 131 + t.y * 57 + tree.ordinal * 977 + g.day * 7) % 10000
        g.v12.tileTree[idx(t.x, t.y)] = tree
        g.stats.treesPlanted++
        g.unlockAchievement("plant_tree")
        return tr(g, "${tree.bn} চারা রোপণ হয়েছে। বড় হলে ${if (tree.fruitYield > 0) "ফল ও " else ""}কাঠ মিলবে।",
            "${tree.en} sapling planted.")
    }

    /** গাছ কাটলে প্রজাতি অনুযায়ী কাঠ/ফল। Simulation.demolish ডাকে। */
    fun treeCutYield(g: GameState, t: Tile): Pair<Int, Int> {
        val species = g.v12.tileTree[idx(t.x, t.y)]
        val growth = finiteClamp(t.treeGrowth, 1f, 0f, 1f)
        val wood = if (species == null) Nature.woodFromTree(t)
            else (3f + species.woodYield * growth).roundToInt()
        val fruit = if (t.fruit >= 0.5f) (species?.fruitYield ?: 3) else 0
        return wood to fruit
    }

    // ---------------------------------------------------------- GPT sim টুল
    fun fundDonate(g: GameState, amount: Int): String {
        if (amount !in 1..1_000_000) return tr(g,"১ থেকে ১০ লক্ষ টাকার মধ্যে পরিমাণ দিন।","Enter 1 to 1,000,000 taka.")
        val n = amount
        if (g.taka < n) return tr(g,
            "টাকা কম: তহবিলে দিতে ${bn(n)} টাকা লাগবে, আছে ${bn(g.taka)} টাকা।",
            "Not enough taka to donate $n.")
        return if (g.life.fund.donate(n)) tr(g,
            "উন্নয়ন তহবিলে ${bn(n)} টাকা দেওয়া হয়েছে। তহবিল এখন ${bn(g.economy.fund)} টাকা।",
            "Donated $n taka to the development fund.")
        else tr(g, "তহবিলে এখন টাকা দেওয়া যাচ্ছে না।", "Donation failed.")
    }

    fun nextProject(g: GameState): Works? = with(g.life.fund) {
        Works.entries.filter { it !in remaining && it !in active }.maxByOrNull { priority(it) }
    }

    fun fundStartProject(g: GameState): String {
        val fund = g.life.fund
        val next = nextProject(g) ?: return tr(g,
            "সব উন্নয়ন প্রকল্প হয় চলছে, নয়তো শেষ হয়েছে।", "All projects are running or done.")
        if (g.economy.fund < next.cost) return tr(g,
            "তহবিলে টাকা কম: পরের প্রকল্প ‘${next.icon}’ শুরু করতে ${bn(next.cost)} টাকা লাগবে, তহবিলে আছে ${bn(g.economy.fund)} টাকা। আগে তহবিলে টাকা দিন।",
            "Fund too low: next project needs ${next.cost}, fund has ${g.economy.fund}.")
        return if (fund.start(next)) tr(g,
            "উন্নয়ন প্রকল্প শুরু: ‘${next.icon}’ — ${bn(next.days)} দিনে শেষ হবে।",
            "Project started, done in ${next.days} days.")
        else tr(g, "প্রকল্প শুরু করা গেল না।", "Could not start the project.")
    }

    data class Training(val villager: Villager, val job: String, val cost: Int)
    fun nextCourse(g: GameState): Training? {
        val skills = g.life.skills
        if (!skills.school) return null
        for (v in g.villagers) {
            if (v.age !in 18..65 || v.sickDays > 0 || v.id in skills.courses) continue
            val job = skills.suggest(v, g.life.chain.market) ?: continue
            val fam = g.familyOf(v) ?: continue
            val cost = if (job == v.job) 45 else 95
            if (fam.savings < cost) continue
            return Training(v,job,cost)
        }
        return null
    }

    fun trainVillager(g: GameState): String {
        val skills = g.life.skills
        if (!skills.school) return tr(g,
            "প্রশিক্ষণের জন্য স্কুল লাগবে — আগে স্কুল বানান।", "Build a school for training.")
        nextCourse(g)?.let { (v,job,cost) ->
            if (skills.train(v, job)) return tr(g,
                "${v.name} ‘$job’ প্রশিক্ষণ শুরু করেছে — পরিবারের জমা থেকে ${bn(cost)} টাকা খরচ হয়েছে।",
                "${v.name} started training.")
        }
        return tr(g,
            "প্রশিক্ষণের উপযুক্ত কেউ পাওয়া গেল না — বয়স, সুস্থতা আর পরিবারের জমা (৪৫–৯৫ টাকা) লাগবে।",
            "No eligible trainee found.")
    }

    fun disasterPrepare(g: GameState): String {
        val d = g.life.disaster
        if (d.alert == null) return tr(g,
            "এখন কোনো দুর্যোগের সতর্কতা নেই। সতর্কতা এলে প্রস্তুতি নেওয়া যাবে।",
            "No disaster alert right now.")
        d.nextStep()?.let { bit ->
            if (d.prepare(bit)) return tr(g,
                "দুর্যোগের প্রস্তুতি নেওয়া হয়েছে (${bn(d.steps.countOneBits())}/৩ ধাপ) — ক্ষতি কমবে।",
                "Disaster preparation done (${d.steps.countOneBits()}/3).")
        }
        return tr(g,
            "প্রস্তুতির উপকরণ নেই — ধান ৫ মণ বা কাঠ ৬ গাঁট মজুদ রাখুন, উঁচু জমি থাকতে হবে।",
            "No supplies for preparation — stock rice or wood.")
    }

    fun neighborSail(g: GameState): String {
        val trade = g.life.trade
        if (trade.trip != null) return tr(g,
            "প্রতিবেশী গ্রামের নৌকা যাত্রায় আছে — ফিরতে ${bn(trade.trip!!.days)} দিন বাকি।",
            "Neighbour trade boat is away.")
        if (g.countBuilt(BuildingType.GHAT) == 0) return tr(g,
            "ঘাট ছাড়া প্রতিবেশী বাণিজ্য হবে না — নদীর কিনারে ঘাট বানান।",
            "Build a jetty for neighbour trade.")
        trade.exportPort()?.let { i ->
            val port = trade.ports[i]
            if (g.taka < trade.freight(i)) return tr(g,"নৌকা পাঠাতে টাকা কম।","Not enough for freight.")
            if (trade.sail(i, true, 3)) return tr(g,
                "${port.name} গ্রামে পণ্য পাঠানো হয়েছে — নৌকা ফিরলে টাকা আসবে।",
                "Goods sent to ${trade.portName(i)}.")
        }
        return tr(g,
            "পাঠানোর মতো পণ্য মজুদে নেই — সরবরাহ শৃঙ্খলে মজুদ জমলে আবার চেষ্টা করুন।",
            "No goods in store to ship yet.")
    }
}
