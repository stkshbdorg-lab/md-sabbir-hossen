package com.sabbir.sonargram

import kotlin.math.*

/** The old orbit supplies waypoints. Movement between them follows river tiles,
 * including the approach to a pier. Only the position and orbit phase persist. */
class RiverBoat {
    var x = Float.NaN
    var y = Float.NaN
    private val route = ArrayDeque<Int>()
    private var pier: Building? = null
    private val w = GameState.W
    private fun wet(g: GameState, x: Int, y: Int) = g.tile(x,y)?.type == TileType.WATER

    private fun waypoint(g: GameState): Tile? {
        val a = wrapAngle(g.boatAngle)
        val tx = (w/2f + cos(a)*28f).toInt()
        val ty = (GameState.H/2f + sin(a)*20.5f).toInt()
        if (wet(g,tx,ty)) return g.tile(tx,ty)
        var best: Tile? = null
        var distance = Int.MAX_VALUE
        for (row in g.tiles) for (t in row) if (t.type == TileType.WATER) {
            val d = (tx-t.x)*(tx-t.x) + (ty-t.y)*(ty-t.y)
            if (d < distance) { best = t; distance = d }
        }
        return best
    }

    fun position(g: GameState): Pair<Float,Float> {
        if (x.isFinite() && y.isFinite() && wet(g,x.toInt(),y.toInt())) return x to y
        val t = waypoint(g) ?: return .5f to .5f
        return t.x+.5f to t.y+.5f
    }

    /** Rebuild only when a waypoint is reached, a pier changes or the route dries up. */
    private fun plan(g: GameState, dock: Building?): Boolean {
        val target = if (dock == null) waypoint(g) ?: return false else null
        val start = y.toInt()*w+x.toInt()
        val path = waterPath(start, { wet(g,it%w,it/w) }) {
            val col = it%w; val row = it/w
            if (dock != null) abs(col-dock.x)+abs(row-dock.y)==1 else col==target!!.x && row==target.y
        } ?: return false
        for (j in 1 until path.size) route.addLast(path[j])
        return true
    }

    fun advance(g: GameState, dt: Float) {
        if (!x.isFinite() || !y.isFinite() || !wet(g,x.toInt(),y.toInt())) {
            val start = waypoint(g) ?: run { g.boatDocked = false; return }
            x = start.x+.5f; y = start.y+.5f; route.clear()
        }
        val dock = g.buildings.firstOrNull { it.type==BuildingType.GHAT && it.progress>=1f }
        if (dock !== pier) { pier = dock; route.clear() }
        val alongside = dock != null && abs(x.toInt()-dock.x)+abs(y.toInt()-dock.y)==1
        if (alongside && route.isEmpty()) {
            if (!g.boatDocked) Simulation.say(g,"মাঝির নৌকা ঘাটে ভিড়েছে — কেনাবেচা চলছে।")
            g.boatDocked = true
            return
        }
        g.boatDocked = false
        var remaining = dt
        while (remaining > 0f) {
            if (route.isEmpty()) {
                if (dock == null || !plan(g,dock)) {
                    g.boatAngle = wrapAngle(g.boatAngle + .20f)
                    if (!plan(g,null)) return
                }
                if (route.isEmpty()) return
            }
            val next = route.first(); val nx = next%w; val ny = next/w
            if (!wet(g,nx,ny)) { route.clear(); return }
            val dx = nx+.5f-x; val dy = ny+.5f-y
            val distance = hypot(dx,dy)
            val (u,v) = Nature.currentAt(g,x,y)
            val speed = (1.15f + (u*dx+v*dy)/max(.001f,distance)).coerceIn(.55f,2.1f)
            if (distance > remaining*speed) {
                x += dx/distance*remaining*speed; y += dy/distance*remaining*speed
                return
            }
            x = nx+.5f; y = ny+.5f; remaining -= distance/speed
            route.removeFirst()
            if (dock != null && route.isEmpty()) return
        }
    }
}

/** Orthogonal waterway search shared by the river pilot and canal freight.
 * Both endpoints are included. Called only when choosing a new route. */
internal fun waterPath(start: Int, wet: (Int)->Boolean, destination: (Int)->Boolean): IntArray? {
    val w = GameState.W
    val parent = IntArray(w*GameState.H) { -1 }
    val queue = IntArray(parent.size)
    var head = 0; var tail = 0
    parent[start] = start; queue[tail++] = start
    while (head < tail) {
        val i = queue[head++]
        if (destination(i)) {
            var count = 1; var at = i
            while (at != start) { at = parent[at]; count++ }
            val path = IntArray(count); at = i
            for (j in path.lastIndex downTo 0) { path[j] = at; at = parent[at] }
            return path
        }
        fun visit(next: Int) {
            if (parent[next] != -1 || !wet(next)) return
            parent[next] = i; queue[tail++] = next
        }
        if (i%w < w-1) visit(i+1)
        if (i%w > 0) visit(i-1)
        if (i < parent.size-w) visit(i+w)
        if (i >= w) visit(i-w)
    }
    return null
}
