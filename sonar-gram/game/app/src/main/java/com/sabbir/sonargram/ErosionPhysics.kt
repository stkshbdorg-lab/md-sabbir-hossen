package com.sabbir.sonargram

import kotlin.math.*

/** Daily, O(4N+B), ~130k scalar ops. Reuses two grids, no daily allocations.
 * Shoreline decisions use yesterday's neighbours. At most one loss and one gain/day. */
class ErosionPhysics(private val g: GameState,private val water: WaterPhysics,baseArea: Int = 0,private val works: VillageWorks? = null) {
    companion object {
        private const val W = GameState.W
        private const val N = W*GameState.H
        fun recede(t: Tile) {
            t.fertility = min(1f,finiteClamp(t.fertility,.45f,0f,1f)+.09f)
            t.mud = 1f
        }
        // Saved erosion is also the damage meter. Never remove an occupied tile.
        fun stage(t: Tile) = when (finiteClamp(t.erosion,0f,0f,1f)) {
            in .9f..1f -> 2
            in .65f..1f -> 1
            else -> 0
        }
        fun repair(t: Tile) { t.erosion = max(0f,finiteClamp(t.erosion,0f,0f,1f)-.5f) }
    }
    private val occupied = BooleanArray(N)
    private val protected = BooleanArray(N)
    private val flow = WaterPhysics.Flow()
    private fun land(t: Tile) = t.type!=TileType.WATER && t.type!=TileType.POND
    private fun area(): Int {
        var n = 0
        for (row in g.tiles) for (t in row) if (land(t)) n++
        return n
    }
    val baseline = if (baseArea in 1..N) baseArea else area()
    // Consume the daily loss report before advancing another day. No save writes here.
    var lostCrop: CropKind? = null
        private set
    var lostTree = false
        private set
    var lostType: TileType? = null
        private set
    var lost: Tile? = null
        private set
    var formed: Tile? = null
        private set
    fun daily(rnd: kotlin.random.Random = kotlin.random.Random.Default) {
        val highWater = g.month in 2..3 || g.waterLevel > .55f
        val deposit = !highWater && rnd.nextFloat() < .10f
        var warned = false
        lostType = null
        lostTree = false
        lostCrop = null
        lost = null
        formed = null
        occupied.fill(false)
        protected.fill(false)
        for (k in g.buildings.indices) {
            val b = g.buildings[k]
            if (g.tile(b.x,b.y)==null) continue
            val i = b.y*W+b.x
            occupied[i] = true
            if (b.type==BuildingType.EMBANK && b.progress.isFinite() && b.progress>=1f) {
                val radius = (if (g.economy.embankBoostDays > 0) 6 else 4) + (works?.level(b) ?: 1)-1
                for (y in b.y-radius..b.y+radius) for (x in b.x-radius..b.x+radius)
                    if (g.tile(x,y)!=null) protected[y*W+x] = true
            }
        }
        // Do not strand a resident, guest or livestock by removing their footing.
        for (k in g.villagers.indices) protectFoot(g.villagers[k].x,g.villagers[k].y)
        for (k in g.workers.indices) protectFoot(g.workers[k].x,g.workers[k].y)
        for (k in g.guests.indices) protectFoot(g.guests[k].x,g.guests[k].y)
        for (k in g.animals.indices) protectFoot(g.animals[k].x,g.animals[k].y)
        val n = area()
        val season = when (g.month) { 2,3 -> 2.6f; 7,8,9 -> .035f; else -> .6f }
        val start = (g.dayAbs() and Int.MAX_VALUE)%N
        for (k in 0 until N) {
            val i = (start+k)%N
            val x = i%W
            val y = i/W
            val t = g.tiles[y][x]
            if (works?.at(t)!=null || i in g.v12.canals) occupied[i] = true
            t.erosion = finiteClamp(t.erosion,0f,0f,1f)
            if (t.type==TileType.POND) continue
            var roots = if (t.tree) finiteClamp(t.treeGrowth,1f,0f,1f) else 0f
            var speed = 0f
            var shore = false
            var banks = 0
            for (d in 0..3) {
                val a = g.tile(x+(if (d==0) -1 else if (d==1) 1 else 0),
                    y+(if (d==2) -1 else if (d==3) 1 else 0)) ?: continue
                if (a.tree) roots = max(roots,.45f*finiteClamp(a.treeGrowth,1f,0f,1f))
                if (land(t) && a.type==TileType.WATER) {
                    shore = true
                    water.sample(a.x.toFloat(),a.y.toFloat(),flow)
                    speed = max(speed,sqrt(flow.x*flow.x+flow.y*flow.y))
                } else if (!land(t) && land(a)) { shore = true; banks++ }
            }
            if (!shore) continue
            if (land(t)) {
                if (!highWater) {
                    t.erosion = max(0f,t.erosion-.012f)
                    t.fertility = min(1f,t.fertility+.004f)
                    continue
                }
                val soil = when (t.type) { TileType.SAND -> 1.6f; TileType.ROAD -> .45f
                    TileType.FERTILE,TileType.FARM -> 1.1f; else -> .8f }
                val shield = if (!protected[i]) 1f else if (g.economy.embankBoostDays>0) .05f else .14f
                // Fraction/day. Damage stages persist until repair or demolition.
                val rate = .022f*season*(.035f+speed*speed)*soil*(1f-.76f*roots)*shield
                t.erosion = min(1f,t.erosion+min(.045f,rate))
                if (occupied[i]) {
                    val building = g.buildingAt(x,y)
                    if (building != null) {
                        t.erosion = min(.85f,t.erosion)
                        if (!warned && t.erosion>.55f) {
                            warned = true
                            Simulation.say(g,L10n.tr(g,"erosion_warn",L10n.buildingLabel(g,building.type)))
                        }
                    }
                    continue
                }
                if (t.erosion>=1f && lost==null && (n-1)*100>=baseline*90) lost = t
            } else if (!occupied[i] && x in 1 until W-1 && y in 1 until GameState.H-1) {
                water.sample(x.toFloat(),y.toFloat(),flow)
                val calm = max(0f,1f-2f*(flow.x*flow.x+flow.y*flow.y))
                val h = finiteClamp(t.height,-2f,-64f,0f)
                if (highWater || calm<=0f || n>=baseline*105/100) continue
                if (deposit && banks>=2 && formed==null && h>=-1.6f && g.waterLevel<.35f) formed=t
                if (h < -1.6f) continue
                // নদীর তলায় পলি, ক্ষতি হলে দ্রুত ভরাট। উচ্চতাই সঞ্চিত পলি।
                t.height = min(-.6f,h+calm*(if (n<baseline) .014f else .002f))
                if (formed==null && t.height>=-.6f && finiteClamp(g.waterLevel,1f,0f,2f)<.35f) formed = t
            }
        }
        lost?.let {
            lostType = it.type
            lostTree = it.tree
            if (it.crop>=0f) lostCrop = it.cropKind
            if (it.type==TileType.SAND) convert(it,TileType.WATER,-1.15f)
            else {
                convert(it,TileType.SAND,min(it.height,.45f))
                it.erosion = .55f
            }
        }
        formed?.let { convert(it,TileType.SAND,.34f) }
    }
    private fun protectFoot(x: Float,y: Float) {
        if (x>=0f && x<W && y>=0f && y<GameState.H) occupied[y.toInt()*W+x.toInt()] = true
    }
    private fun convert(t: Tile,type: TileType,height: Float) {
        works?.clearSite(t)
        g.v12.tileCrop.remove(V12.idx(t.x,t.y)); g.v12.tileTree.remove(V12.idx(t.x,t.y))
        g.v12.flowDirty = true
        t.type = type
        t.height = height
        t.fertility = if (type==TileType.SAND) .52f else .25f
        t.tree = false
        t.fruit = 0f
        t.crop = -1f
        t.fish = -1f
        t.erosion = 0f
        t.mud = 0f
        t.floodDepth = 0f
        t.flooded = false
        t.wasFlooded = false
        g.terrainDirty = true
    }
}
