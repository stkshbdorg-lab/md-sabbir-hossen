package com.sabbir.sonargram

import kotlin.math.*



/** One per GameState. No new Tool or TileType ordinals. O(1) lookups, O(B+V)
 * purchases on taps. Strings and offers allocated on events, never in draw(). */
class VillageWorks(val g: GameState) {
    enum class Job(val bn: String,val en: String,val taka: Int,val wood: Int) {
        TREE("চারা","Sapling",15,0), REPAIR("বাঁধ সারাই","Repair dam",45,4),
        LEVEL("সমতল","Grade land",35,0), POND("পুকুর","Dig pond",140,8),
        BRIDGE("সেতু","Bridge",180,24), SOLAR("সৌরবাতি","Solar lamp",95,3),
        IRRIGATE("সেচ","Irrigate",65,5), UPGRADE("উন্নয়ন","Upgrade",0,0)
    }
    // Per extra tier. L3 adds the same benefit again and costs twice L2.
    enum class Plan(val cash: Int,val wood: Int,val bonus: Int,val bn: String,val en: String) {
        HOUSE(95,10,2,"বাসিন্দা","residents"), ROAD(25,2,5,"গতি %","speed %"),
        MARKET(300,20,25,"দৈনিক আয়","taka/day"), SCHOOL(420,30,9,"শিক্ষার্থী","pupils"),
        MOSQUE(380,24,8,"সামাজিক সুখ","community"), TENT(55,6,1,"বাসিন্দা","residents"),
        TUBEWELL(90,4,6,"পানির সেবা","water users"), WAREHOUSE(250,24,1,"বিক্রির গুণক","sale capacity"),
        TEASTALL(110,10,12,"দৈনিক আয়","taka/day"), GHAT(180,20,18,"দৈনিক আয়","taka/day"),
        EMBANK(120,12,15,"বাঁধের উচ্চতা %","crest %"), BARN(165,18,14,"দৈনিক আয়","taka/day"),
        CLINIC(460,28,10,"স্বাস্থ্যসেবা","health score"),
        BANK(500,25,20,"দৈনিক আয়","taka/day"), SOLARPLANT(700,20,25,"দৈনিক আয়","taka/day"),
        GROCERY(160,12,12,"দৈনিক আয়","taka/day"),
        FISH_MARKET(180,14,14,"প্রতি বিক্রিতে টাকা","taka/sale"),
        MEAT_SHOP(175,14,14,"প্রতি বিক্রিতে টাকা","taka/sale"),
        CLOTH_SHOP(210,16,14,"প্রতি বিক্রিতে টাকা","taka/sale"),
        PLAYGROUND(105,8,8,"বিনোদন","recreation")
    }
    private val plans = Array(BuildingType.values().size) { Plan.valueOf(BuildingType.values()[it].name) }
    fun plan(type: BuildingType) = plans[type.ordinal]
    private val n = GameState.W*GameState.H
    private val owner = arrayOfNulls<Building>(n)
    private val roads = arrayOfNulls<Building>(n)
    private fun structure(t: Tile): Building? {
        val b = g.buildingAt(t.x,t.y)
        if (b!=null || t.type!=TileType.ROAD) return b
        val i = index(t)
        return roads[i] ?: Building(BuildingType.ROAD,t.x,t.y).apply { progress=1f; roads[i]=this }
    }
    fun roadLevel(t: Tile): Int {
        val i = index(t)
        return if (i>=0 && t.type==TileType.ROAD) max(1,tier[i].toInt()) else 1
    }
    private val tier = ByteArray(n)
    private val feature = arrayOfNulls<Job>(n)
    private val born = IntArray(n) { -1 }
    private val fixed = IntArray(n) { -1 }
    val panels = FoldPanels()
    val wallet = VillageWallet(g)
    private fun index(t: Tile) = if (g.tile(t.x,t.y)===t) t.y*GameState.W+t.x else -1
    private fun id(b: Building) = if (g.tile(b.x,b.y)!=null) b.y*GameState.W+b.x else -1
    fun level(b: Building): Int {
        val i = id(b)
        return if (i>=0 && owner[i]===b) max(1,tier[i].toInt()) else 1
    }
    fun age(b: Building): Int {
        val i = id(b)
        return if (i<0 || owner[i]!==b || born[i]<0) 0 else max(0,g.dayAbs()-born[i])
    }
    fun repairFinish(b: Building): Float {
        val i = id(b)
        if (i<0 || owner[i]!==b || fixed[i]<0) return 0f
        return (1f-(g.dayAbs()-fixed[i])/90f).coerceIn(0f,1f)
    }
    fun completed(b: Building) {
        val i = id(b)
        if (i>=0 && owner[i]!==b && b.progress>=1f && b.progress.isFinite()) {
            owner[i] = b; tier[i] = 1; born[i] = g.dayAbs(); fixed[i] = -1
        }
    }
    init { for (b in g.buildings) completed(b) }
    fun at(t: Tile): Job? {
        val i = index(t)
        if (i<0) return null
        return when (val f = feature[i]) {
            Job.BRIDGE -> if (Land.water(g,t)) f else null
            Job.IRRIGATE -> if (t.type==TileType.FARM) f else null
            Job.SOLAR -> if (t.type!=TileType.WATER && t.type!=TileType.POND) f else null
            else -> null
        }
    }
    fun clearSite(t: Tile) {
        val i = index(t)
        if (i>=0) { feature[i] = null; roads[i] = null; owner[i] = null; tier[i] = 0; born[i] = -1; fixed[i] = -1 }
    }
    fun switchLanguage(): Lang = synchronized(g) {
        StoryArc.changeLanguage(g,if (L10n.isEn(g)) Lang.BN else Lang.EN)
        g.settings.language
    }
    fun extra(type: BuildingType): Int {
        var units = 0
        for (k in g.buildings.indices) {
            val b = g.buildings[k]
            if (b.type==type && b.progress>=1f && b.progress.isFinite()) units += level(b)-1
        }
        if (type==BuildingType.GROCERY) return g.buildings.sumOf { b ->
            if (b.type==type && b.progress>=1f && b.progress.isFinite()) g.config.groceryIncome(level(b))-g.config.groceryIncome(1) else 0
        }
        return units*plan(type).bonus
    }
    fun groceryBase() = g.config.groceryIncome(1) + 2*Haat.footfall(g) + if (g.countBuilt(BuildingType.MARKET)>0 &&
        g.workers.any { it.role==WorkerRole.MARKET && it.unpaid==0 }) 12 else 0
    fun groceryIncome(tier: Int) = groceryBase()-g.config.groceryIncome(1)+g.config.groceryIncome(tier)
    fun dailyIncome() = extra(BuildingType.MARKET)+extra(BuildingType.BARN)+
        extra(BuildingType.GHAT)+extra(BuildingType.TEASTALL)+
        extra(BuildingType.BANK)+extra(BuildingType.SOLARPLANT)+maxOf(0,extra(BuildingType.GROCERY))
    fun bridgeHorizontal(t: Tile) = bank(t.x-1,t.y) && bank(t.x+1,t.y)
    private fun bank(x: Int,y: Int): Boolean {
        val t = g.tile(x,y) ?: return false
        return !Land.water(g,t) && !t.tree && !t.flooded && g.buildingAt(x,y)==null
    }
    private fun source(x: Int,y: Int): Boolean {
        val t = g.tile(x,y) ?: return false
        val b = g.buildingAt(x,y)
        return t.type==TileType.WATER || t.type==TileType.POND ||
            (b?.type==BuildingType.TUBEWELL && b.progress>=1f && b.progress.isFinite())
    }
    internal fun busy(x: Int,y: Int) = g.villagers.any { it.x.toInt()==x && it.y.toInt()==y } ||
        g.workers.any { it.x.toInt()==x && it.y.toInt()==y } ||
        g.guests.any { it.x.toInt()==x && it.y.toInt()==y } || g.animals.any { it.x.toInt()==x && it.y.toInt()==y }
    private fun tr(bn: String,en: String) = if (L10n.isEn(g)) en else bn
    private fun num(i: Int) = L10n.num(g,i)
    private fun flatHeight(t: Tile): Float {
        var count = 0
        var sum = 0f
        for (y in t.y-1..t.y+1) for (x in t.x-1..t.x+1) {
            val a = g.tile(x,y) ?: continue
            if (a===t || a.type==TileType.WATER || a.type==TileType.POND) continue
            sum += finiteClamp(a.height,1f,-5f,30f); count++
        }
        val h = finiteClamp(t.height,1f,-5f,30f)
        return if (count==0) h else (sum/count).coerceIn(h-.5f,h+.5f)
    }
    private fun invalid(job: Job,t: Tile,b: Building?): String? {
        val x = t.x; val y = t.y
        if (job==Job.UPGRADE || job==Job.REPAIR) {
            if (b==null) return tr("ভবনে চাপুন।","Tap a building.")
            if (!b.progress.isFinite() || b.progress<1f) return tr("নির্মাণ শেষ হতে দিন।","Finish construction first.")
            if (job==Job.REPAIR) return when {
                b.type!=BuildingType.EMBANK -> tr("বাঁধে চাপুন।","Select an embankment.")
                !t.erosion.isFinite() || t.erosion<=0f -> tr("বাঁধ অক্ষত।","Dam is intact.")
                else -> null
            }
            if (t.type==TileType.ROAD && at(t)!=null) return tr("আগে বাতি সরান।","Remove the lamp first.")
            if (level(b)>=3) return tr("সর্বোচ্চ স্তর।","Already at maximum level.")
            if (t.flooded) return tr("পানি নামলে উন্নয়ন করুন।","Wait for floodwater to recede.")
            if (level(b)==2 && g.level<3) return tr("গ্রামের স্তর ৩ লাগবে।","Village level 3 required.")
            return null
        }
        if (job!=Job.BRIDGE && V12.idx(x,y) in g.v12.canals) return tr("আগে খাল সরান।","Remove the canal first.")
        if (b!=null || at(t)!=null || roadLevel(t)>1) return tr("জায়গাটি ব্যবহৃত হচ্ছে।","Site already in use.")
        if (t.tree) return tr("গাছ আছে। খালি জায়গা নিন।","Tree present. Pick an empty site.")
        if (job==Job.BRIDGE) {
            if (!Land.water(g,t)) return tr("খাল, নদী বা পুকুরে চাপুন।","Tap a canal, river or pond.")
            if (!bridgeHorizontal(t) && !(bank(x,y-1) && bank(x,y+1)))
                return tr("মুখোমুখি দুই শুকনো পাড় চাই।","Needs two opposite dry banks.")
            return null
        }
        if (t.flooded) return tr("বন্যার পানি নামতে দিন।","Wait for the flood to recede.")
        if (job==Job.IRRIGATE) {
            if (t.type!=TileType.FARM) return tr("ফসলের জমিতে চাপুন।","Choose a farm.")
            for (a in x-2..x+2) for (d in y-2..y+2) if (source(a,d)) return null
            return tr("দুই ঘরের মধ্যে নদী, পুকুর বা নলকূপ চাই।","Need water or a well within two tiles.")
        }
        if (t.type!=TileType.SAND && t.type!=TileType.GRASS && t.type!=TileType.FERTILE &&
            !(job==Job.SOLAR && t.type==TileType.ROAD) || t.crop>=0f || t.fish>=0f)
            return tr("খালি ডাঙা বাছুন।","Choose vacant land.")
        if (job==Job.LEVEL && abs(flatHeight(t)-finiteClamp(t.height,1f,-5f,30f))<.01f)
            return tr("জমি আগেই সমান।","Already level.")
        if ((job==Job.POND || job==Job.TREE) && busy(x,y)) return tr("মানুষ বা পশু সরে গেলে চেষ্টা করুন।","Wait for people or animals to move.")
        return null
    }
    class Offer internal constructor(val job: Job,val x: Int,val y: Int,val title: String,val effect: String,
        val cash: Int,val wood: Int,val tokens: Int,val error: String?,internal val b: Building?,
        internal val level: Int,internal val tile: Tile?,internal val kind: TileType?)
    fun preview(job: Job,x: Int,y: Int): Offer = synchronized(g) {
        val t = g.tile(x,y)
        val b = if (t==null) null else if (job==Job.UPGRADE) structure(t) else g.buildingAt(x,y)
        val error = if (t==null) tr("মানচিত্রের বাইরে।","Outside the map.") else invalid(job,t,b)
        val lv = if (b==null) 1 else level(b)
        val plan = if (job==Job.UPGRADE && b!=null) plan(b.type) else null
        val cash = if (job==Job.BRIDGE) g.config.bridgeCostTaka else if (plan==null) job.taka else plan.cash*lv
        val wood = if (job==Job.BRIDGE) g.config.bridgeCostWood else if (plan==null) job.wood else plan.wood*lv
        val title = if (plan==null) tr(job.bn,job.en) else L10n.buildingLabel(g,b!!.type)+"  "+num(lv)+
            (if (lv<3) " → "+num(lv+1) else "")
        val effect = when (job) {
            Job.TREE -> tr("চারা শিকড় ছড়িয়ে ক্ষয় কমাবে।","Roots slow erosion as the tree grows.")
            Job.REPAIR -> tr("ক্ষয় ৫০ শতাংশ পয়েন্ট কমবে।","Reduce damage by 50 points.")
            Job.LEVEL -> tr("পাশের উচ্চতার দিকে সর্বোচ্চ ০.৫।","Match nearby ground by up to 0.5.")
            Job.POND -> tr("পোনা ছাড়ার পুকুর হবে।","Create a pond for stocking fish.")
            Job.BRIDGE -> tr("স্রোত রেখেই হাঁটার পথ।","Walk across without blocking flow.")
            Job.SOLAR -> tr("রাতে পথ আলোকিত হবে।","Light the path at night.")
            Job.IRRIGATE -> tr("জমির আর্দ্রতা বাড়বে।","Raise root-zone moisture.")
            Job.UPGRADE -> if (plan==null) "" else if (b?.type==BuildingType.GROCERY)
                num(groceryIncome(lv))+" → "+num(groceryIncome(lv+1))+" "+tr(plan.bn,plan.en)
                else "+"+num(plan.bonus)+" "+tr(plan.bn,plan.en)
        }
        Offer(job,x,y,title,effect,cash,wood,if (plan!=null) cash*2 else 0,error,b,lv,t,t?.type)
    }
    data class Result(val success: Boolean,val message: String)
    fun confirm(o: Offer,useTokens: Boolean = false): Result = synchronized(g) {
        val fresh = preview(o.job,o.x,o.y)
        val t = fresh.tile
        if (o.error!=null) return@synchronized Result(false,o.error)
        if (fresh.error!=null) return@synchronized Result(false,fresh.error)
        if (t==null || t!==o.tile || o.kind!=fresh.kind || o.b!==fresh.b || fresh.level!=o.level || fresh.cash!=o.cash || fresh.wood!=o.wood || fresh.effect!=o.effect)
            return@synchronized Result(false,tr("জায়গা বদলেছে। আবার দেখুন।","Site changed. Review again."))
        if (g.wood<fresh.wood) return@synchronized Result(false,tr("কাঠ লাগবে ","Wood needed ")+num(fresh.wood)+tr(", আছে ",", have ")+num(g.wood))
        if (useTokens) {
            if (fresh.tokens<=0 || !wallet.pay(fresh.tokens)) return@synchronized Result(false,
                if (fresh.tokens<=0) tr("এখানে টোকেন চলে না।","Cash only.") else tr("টোকেন লাগবে ","Tokens needed ")+num(fresh.tokens)+tr(", আছে ",", have ")+if (L10n.isEn(g)) wallet.tokens.toString() else bnText(wallet.tokens.toString()))
        } else {
            wallet.settle()
            if (g.taka<fresh.cash) return@synchronized Result(false,tr("টাকা লাগবে ","Taka needed ")+num(fresh.cash)+tr(", আছে ",", have ")+num(g.taka))
            g.taka -= fresh.cash
        }
        g.wood -= fresh.wood
        val i = index(t)
        when (o.job) {
            Job.TREE -> {
                t.tree = true; t.treeGrowth = .08f; t.fruit = 0f
                t.treeSeed = (i*31+g.day) and 8191
                g.stats.treesPlanted++; g.unlockAchievement("plant_tree")
            }
            Job.REPAIR -> { completed(checkNotNull(fresh.b)); ErosionPhysics.repair(t); fixed[i] = g.dayAbs() }
            Job.LEVEL -> t.height = flatHeight(t)
            Job.POND -> { g.v12.flowDirty = true; t.type = TileType.POND; t.height = -1f; t.floodDepth = 0f; t.wasFlooded = false }
            Job.UPGRADE -> { completed(checkNotNull(fresh.b)); tier[id(fresh.b)] = (o.level+1).toByte(); fixed[id(fresh.b)] = g.dayAbs() }
            else -> feature[i] = o.job
        }
        g.terrainDirty = true
        Result(true,fresh.title+tr(" সম্পন্ন।"," complete."))
    }

    /** Optional v4 string. Validate all records before replacing anything. */
    fun encode(): String = synchronized(g) {
        buildString {
            append("v1|").append(panels.mask).append('|').append(wallet.encode())
            for (i in 0 until n) {
                val b = owner[i]
                if (b!=null && (g.buildingAt(b.x,b.y)===b || b===roads[i] && g.tiles[i/GameState.W][i%GameState.W].type==TileType.ROAD)) {
                    append('|').append(i).append(',').append(b.type.name).append(',').append(level(b))
                    append(',').append(born[i]).append(',').append(fixed[i])
                } else at(g.tiles[i/GameState.W][i%GameState.W])?.let { append('|').append(i).append(',').append(it.name) }
            }
        }
    }
    fun restore(raw: String?): Boolean = synchronized(g) {
        if (raw==null) return@synchronized true
        val fields = raw.split('|')
        if (fields.size !in 3..n+3 || fields[0]!="v1") return@synchronized false
        val mask = fields[1].toIntOrNull() ?: return@synchronized false
        if (mask !in 0..FoldPanels.MAX_MASK) return@synchronized false
        val temp = VillageWorks(g)
        if (!temp.wallet.restore(fields[2])) return@synchronized false
        val seen = BooleanArray(n)
        for (k in 3 until fields.size) {
            val row = fields[k].split(',')
            val i = row[0].toIntOrNull() ?: return@synchronized false
            if (i !in 0 until n || seen[i]) return@synchronized false
            seen[i] = true
            val t = g.tiles[i/GameState.W][i%GameState.W]
            if (row.size==2) {
                temp.feature[i] = Job.values().firstOrNull { it.name==row[1] } ?: return@synchronized false
                if (temp.at(t)==null || g.buildingAt(t.x,t.y)!=null) return@synchronized false
            } else {
                if (row.size==5 && row[1]=="ROAD" && t.type==TileType.ROAD) temp.structure(t)?.let { temp.completed(it) }
                if (row.size!=5 || temp.owner[i]?.type?.name!=row[1]) return@synchronized false
                val lv = row[2].toIntOrNull() ?: return@synchronized false
                if (lv !in 1..3) return@synchronized false
                temp.tier[i] = lv.toByte()
                temp.born[i] = row[3].toIntOrNull() ?: return@synchronized false
                temp.fixed[i] = row[4].toIntOrNull() ?: return@synchronized false
                if (temp.born[i]< -1 || temp.fixed[i]< -1) return@synchronized false
            }
        }
        temp.roads.copyInto(roads); temp.owner.copyInto(owner); temp.feature.copyInto(feature); temp.tier.copyInto(tier)
        temp.born.copyInto(born); temp.fixed.copyInto(fixed)
        panels.restore(mask)
        wallet.restore(fields[2])
    }
}
