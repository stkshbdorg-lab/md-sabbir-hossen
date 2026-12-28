package com.sabbir.sonargram

import kotlin.math.abs

/** A canal is an overlay. Silt or a dry season does not fill in the trench. */
internal object Land {
    fun water(g: GameState, t: Tile) = t.type == TileType.WATER || t.type == TileType.POND ||
        g.v12.isCanal(t.x, t.y)

    fun safe(g: GameState, t: Tile?): Boolean {
        if (t == null) return false
        if (water(g,t)) return g.works.at(t) == VillageWorks.Job.BRIDGE
        return !t.flooded
    }

    fun walkable(g: GameState, t: Tile?): Boolean {
        if (t == null || t.tree || !safe(g,t)) return false
        val b = g.buildingAt(t.x,t.y) ?: return true
        return canTraverse(b)
    }
    fun canTraverse(b: Building) = b.type == BuildingType.EMBANK && b.progress >= 1f

    // Only rescue (and initial placement) may skip a tile. Never interpolate
    // through water. Prefer open ground over an equally near dry courtyard.
    fun nearest(g: GameState, x: Int, y: Int, openOnly: Boolean = false): Tile? {
        var best: Tile? = null
        var score = Int.MAX_VALUE
        for (row in g.tiles) for (t in row) {
            val cost = (abs(t.x-x) + abs(t.y-y))*2
            if (cost >= score || t.flooded || water(g,t)) continue
            val open = walkable(g,t)
            if (openOnly && !open) continue
            val rank = if (open) cost else cost+1
            if (rank < score) { best = t; score = rank }
        }
        return best
    }

    fun sameLot(g:GameState,x:Int,y:Int,u:Int,v:Int)=g.buildingAt(x,y)?.let { it===g.buildingAt(u,v) }==true
    private fun trapped(g:GameState,x:Int,y:Int)=g.buildingAt(x,y)!=null &&
        !walkable(g,g.tile(x+1,y)) && !walkable(g,g.tile(x-1,y)) && !walkable(g,g.tile(x,y+1)) && !walkable(g,g.tile(x,y-1))
    fun rescue(g: GameState, v: Villager, keepPosition:Boolean=false): Boolean {
        val x = finiteClamp(v.x,32.5f,.5f,GameState.W-.5f)
        val y = finiteClamp(v.y,24.5f,.5f,GameState.H-.5f)
        if (x == v.x && y == v.y && safe(g,g.tile(x.toInt(),y.toInt())) && (keepPosition || !trapped(g,x.toInt(),y.toInt()))) return true
        v.path.clear(); v.activityKey = ""; v.wait = 0f; v.reliefHome = null
        if (v is Worker) v.stop()
        val t = nearest(g,x.toInt(),y.toInt(),true) ?: return false
        v.x = t.x+.5f; v.y = t.y+.5f; v.tx = v.x; v.ty = v.y; v.prevX = v.x; v.prevY = v.y
        return true
    }

    fun rescue(g: GameState, a: Animal, keepPosition:Boolean=false): Boolean {
        val x = finiteClamp(a.x,a.homeX+.5f,.5f,GameState.W-.5f)
        val y = finiteClamp(a.y,a.homeY+.5f,.5f,GameState.H-.5f)
        if (x == a.x && y == a.y && safe(g,g.tile(x.toInt(),y.toInt())) && (keepPosition || !trapped(g,x.toInt(),y.toInt()))) return true
        a.path.clear(); a.wait = 0f
        val t = nearest(g,x.toInt(),y.toInt(),true) ?: return false
        a.x = t.x+.5f; a.y = t.y+.5f; a.tx = a.x; a.ty = a.y; a.prevX = a.x; a.prevY = a.y
        return true
    }

    fun rescueAll(g: GameState, keepPosition:Boolean=false) {
        for (i in g.villagers.indices) rescue(g,g.villagers[i],keepPosition)
        for (i in g.guests.indices) rescue(g,g.guests[i],keepPosition)
        for (i in g.animals.indices) rescue(g,g.animals[i],keepPosition)
        for (i in g.workers.indices) rescue(g,g.workers[i],keepPosition)
    }
}

/** Per-village Dijkstra scratch, shared by sequential decisions. An indexed
 * min-heap keeps one entry per tile. Only the chosen route needs path pairs. */
internal class LandRoutes(private val g: GameState) {
    private companion object {
        const val W = GameState.W
        const val N = W * GameState.H
    }
    private val prev = IntArray(N)
    private val cost = IntArray(N)
    private val heap = IntArray(N)
    private val pos = IntArray(N)
    private var door = -1
    // Tile pairs are immutable and shared by routes, lists belong to movers.
    private val steps = arrayOfNulls<Pair<Int,Int>>(N)
    private var size = 0
    private var start = 0

    private fun insert(i: Int) {
        var k = pos[i]
        if (k < 0) k = size++
        while (k > 0) {
            val p = (k-1)/2
            if (cost[heap[p]] <= cost[i]) break
            heap[k] = heap[p]; pos[heap[k]] = k; k = p
        }
        heap[k] = i; pos[i] = k
    }

    private fun pop(): Int {
        val result = heap[0]
        val last = heap[--size]
        var k = 0
        while (2*k+1 < size) {
            var child = 2*k+1
            if (child+1 < size && cost[heap[child+1]] < cost[heap[child]]) child++
            if (cost[last] <= cost[heap[child]]) break
            heap[k] = heap[child]; pos[heap[k]] = k; k = child
        }
        heap[k] = last; pos[last] = k
        return result
    }

    private fun relax(from: Int, i: Int) {
        if (cost[i] <= cost[from]) return
        val t = g.tiles[i/W][i%W]
        val next = cost[from] + Nature.pathCost(t)
        if (next >= cost[i] || !(if(i==door) Land.safe(g,t) else Land.walkable(g,t))) return
        cost[i] = next; prev[i] = from; insert(i)
    }

    fun search(sx: Int, sy: Int, end: Int = -1, yards: Boolean = false) {
        cost.fill(Int.MAX_VALUE); pos.fill(-1); size = 0
        if (!Land.safe(g,g.tile(sx,sy))) return
        door=if(yards) end else -1
        start = sy*W+sx; cost[start] = 0; insert(start)
        while (size > 0) {
            val i = pop()
            if (i == end) return
            if (i%W < W-1) relax(i,i+1)
            if (i%W > 0) relax(i,i-1)
            if (i < N-W) relax(i,i+W)
            if (i >= W) relax(i,i-W)
        }
    }

    fun distance(i: Int) = if (i in 0 until N) cost[i] else Int.MAX_VALUE
    fun writePath(end: Int, path: MutableList<Pair<Int,Int>>) {
        path.clear()
        if (distance(end) == Int.MAX_VALUE) return
        var i = end
        while (i != start) { path.add(steps[i] ?: (i%W to i/W).also { steps[i]=it }); i = prev[i] }
        path.reverse()
    }
    fun path(sx: Int,sy: Int,tx: Int,ty: Int,yards: Boolean = false): MutableList<Pair<Int,Int>> {
        val path = mutableListOf<Pair<Int,Int>>()
        if (g.tile(tx,ty) == null || sx == tx && sy == ty) return path
        val end = ty*W+tx
        // Only the final home/barn door is passable, never a shortcut.
        if(!yards && !Land.walkable(g,g.tile(tx,ty))) return path
        val home=if(yards) g.buildingAt(tx,ty) else null
        if(home!=null && home===g.buildingAt(sx,sy)) return path
        search(sx,sy,end,yards); writePath(end,path)
        // A fenced north-west corner must not trap occupants. The last step may
        // enter the edge cell at any dry facade, never cross the building.
        if(home!=null && path.isEmpty()) {
            var best=Int.MAX_VALUE; var approach=-1; var entry=-1
            home.area.perimeter(home.x,home.y) { u,v ->
                val i=V12.idx(u,v)
                if(g.tile(u,v)!=null && distance(i)<best) {
                    val x=u.coerceIn(home.x,home.x+home.area.w-1)
                    val y=v.coerceIn(home.y,home.y+home.area.h-1)
                    if(g.buildingAt(x,y)===home && Land.safe(g,g.tile(x,y))) {
                        best=distance(i); approach=i; entry=V12.idx(x,y)
                    }
                }
            }
            if(approach>=0) { writePath(approach,path); path.add(entry%W to entry/W) }
        }
        return path
    }
}
