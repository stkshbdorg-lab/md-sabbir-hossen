package com.sabbir.sonargram

import android.graphics.Canvas
import kotlin.math.*

/** Reuse one instance on the render thread. All projection is in 100 world units per tile. */
class DepthEngine(appearance: BuildingAppearance = object : BuildingAppearance {}) {
    internal val ink = CharInk()
    internal val ground = TerrainArt(ink)
    private val buildings = BuildingArt3D(ink,appearance)
    private val nature = NatureArt(ink)
    private val living = LivingArt(ink)
    private val sky = CharWeather(ink)
    private val queue = FootOrder()
    private var left = 0f
    private var top = 0f
    private var span = 0f
    private var rows = 0f
    var qualityOverride = -1
    val visibleCount get() = queue.size
    val overflowCount get() = queue.overflow

    /** Optional loading-time warmup of lazy model data and software raster cache. */
    fun prepare(g: GameState) {
        g.works; g.waterPhysics
        ink.light.read(g); ink.q = quality(g,60f)
        ink.attach(warmup)
        try { ground.base(g,60f,0,0,0,0) } finally { ink.attach(null) }
    }
    private val warmup = Canvas(android.graphics.Bitmap.createBitmap(1,1,android.graphics.Bitmap.Config.ARGB_8888))
    private fun quality(g: GameState,tile: Float): Int {
        val choice = if(qualityOverride<0) g.settings.particleQuality else qualityOverride
        return min(choice.coerceIn(0,2),if(tile<24) 0 else if(tile<44) 1 else 2)
    }
    fun draw(c: Canvas,g: GameState,camXIn: Float,camYIn: Float,tileIn: Float,w: Int,h: Int,selected: Pair<Int,Int>?) {
        if(w<=0 || h<=0) return
        val tile = finiteClamp(tileIn,64f,8f,256f)
        left = finiteClamp(camXIn,18f,-16f,GameState.W+16f)
        top = finiteClamp(camYIn,15f,-16f,GameState.H+16f)
        span = w/tile; rows = h/tile
        val x0 = max(0,floor(left).toInt()-2); val x1 = min(GameState.W-1,ceil(left+span).toInt()+1)
        val y0 = max(0,floor(top).toInt()-2); val y1 = min(GameState.H-1,ceil(top+rows).toInt()+2)
        val save = c.save()
        ink.attach(c)
        try {
            ink.time = finiteClamp(g.elapsed,0f,0f,1e6f)
            ink.light.read(g); ink.q = quality(g,tile); ink.tiny = tile<27f
            c.clipRect(0f,0f,w.toFloat(),h.toFloat())
            ink.wash(ink.river,w.toFloat(),h.toFloat(),255,true)
            ink.push(-left*tile,-top*tile,tile*.01f)
            sky.current(g,left,top,span,rows)
            ink.resetOpaque()
            ground.base(g,tile,x0,x1,y0,y1)
            queue.clear()
            for(y in y0..y1) for(x in x0..x1) {
                val t = g.tiles[y][x]
                if(t.type==TileType.POND || t.flooded || t.mud>.24f || (t.type==TileType.ROAD && ink.light.rain>.25f)) ground.overlay(t)
                if(t.type==TileType.FARM && t.crop>=0f) queue.add(CROP,t,x+.5f,y+.97f)
                if(t.tree) queue.add(TREE,t,x+.5f,y+.88f)
                val fixture = g.works.at(t)
                if (fixture!=null) queue.add(WORK,t,x+.5f,if (fixture==VillageWorks.Job.BRIDGE) y.toFloat() else y+.89f)
            }
            ink.resetOpaque()
            drawCanals(g,x0,x1,y0,y1)
            // Low hulls go below raised footbridges and the people on them.
            val dinghy = g.canalBoat
            if (dinghy.visible && visible(dinghy.x,dinghy.y)) {
                ink.push(dinghy.x*100f,dinghy.y*100f)
                living.dinghy(dinghy)
                ink.pop()
                ink.resetOpaque()
            }
            collect(g)
            sky.clouds(left,top,span,rows)
            render(g,true)
            ink.resetOpaque()
            render(g,false)
            sky.particles(g,left,top,span,rows)
            ink.pop()
            ink.resetOpaque()
            sky.air(g,w.toFloat(),h.toFloat(),left,top)
            ink.push(-left*tile,-top*tile,tile*.01f)
            if(selected!=null && g.tile(selected.first,selected.second)!=null) {
                val b=g.buildingAt(selected.first,selected.second)
                if(b!=null) b.area.cells(b.x,b.y) { x,y -> selection(x,y,tile) } else selection(selected.first,selected.second,tile)
            }
            if(tile>=27f) for(y in y0..y1) for(x in x0..x1) {
                val t = g.tiles[y][x]
                if (ripe(t) && (!ripe(g.tile(x-1,y)) && !ripe(g.tile(x,y-1)) ||
                    selected?.first == x && selected.second == y)) ready(t,tile)
            }
            ink.pop()
        } finally {
            queue.release(); ink.attach(null); c.restoreToCount(save)
        }
    }
    // Draw after the flood layer and below roofs, walkers and atmospheric light.
    private fun drawCanals(g: GameState,x0: Int,x1: Int,y0: Int,y1: Int) = with(ink) {
        if (g.v12.canals.isEmpty()) return@with
        for (y in y0..y1) for (x in x0..x1) {
            val i = V12.idx(x,y)
            if (!g.v12.isCanal(x,y)) continue
            val wet = g.v12.flowing(g,i)
            val water = if (wet) mixColor(0x129db4,0x759a80,(g.v12.canalSilt[i] ?: 0)/100f) else 0x94683f
            push(100*x+50f,100*y+50f)
            c.clipRect(-50f,-50f,50f,50f)
            for (layer in 0..2) {
                val color = when(layer) { 0 -> 0xb89053; 1 -> 0x603d25; else -> water }
                val radius = 35f-6f*layer
                oval(0f,0f,radius,radius,color)
                for (d in 0..3) {
                    val dx = if (d==0) -1 else if (d==1) 1 else 0
                    val dy = if (d==2) -1 else if (d==3) 1 else 0
                    val t = g.tile(x+dx,y+dy) ?: continue
                    if (t.type==TileType.WATER || t.type==TileType.POND || V12.idx(t.x,t.y) in g.v12.canals)
                        arc(0f,0f,dx*26f+dy*4,dy*26f-dx*4,dx*55f,dy*55f,color,2*radius)
                }
            }
            if (wet) {
                val wave = sin(time*2+x+y)*6
                arc(-14f,wave,-2f,wave-5,11f,wave,0xa4f4e6,2.4f,188)
                arc(-6f,wave+8,2f,wave+5,16f,wave+7,0x23687c,2f,164)
            }
            pop()
        }
    }
    private fun visible(x: Float,y: Float) = x>=left-2 && x<=left+span+2 && y>=top-2 && y<=top+rows+2
    private fun collect(g: GameState) {
        for(i in g.buildings.indices) {
            val b = g.buildings[i]
            if(b.type!=BuildingType.ROAD && b.x<=left+span+1 && b.x+b.area.w>=left-1 && b.y<=top+rows+2 && b.y+b.area.h>=top-1)
                queue.add(HOME,b,b.x+b.area.w*.5f,b.y+b.area.h-.13f)
        }
        for(i in g.villagers.indices) person(g.villagers[i])
        for(i in g.guests.indices) person(g.guests[i])
        for(i in g.workers.indices) person(g.workers[i])
        for(i in g.animals.indices) {
            val a = g.animals[i]; if(visible(a.x,a.y)) queue.add(ANIMAL,a,a.x,a.y)
        }
        for(i in g.floaters.indices) {
            val f = g.floaters[i]; if(visible(f.x,f.y)) queue.add(FLOAT,f,f.x,f.y)
        }
        val (x,y) = Simulation.boatPos(g)
        if(visible(x,y) && g.tile(x.toInt(),y.toInt())?.type==TileType.WATER) queue.add(BOAT,g,x,y)
    }
    private fun person(v: Villager) { if(visible(v.x,v.y)) queue.add(PERSON,v,v.x,v.y) }

    private fun render(g: GameState,shadows: Boolean) = with(ink) {
        for(slot in queue.first.indices) {
            var i = queue.first[slot]
            while(i>=0) {
                val kind = queue.type[i]; val obj = queue.ref[i]!!
                val x = queue.x[i]; val y = queue.y[i]
                i = queue.next[i]
                if(shadows && (kind==BOAT || kind==FLOAT || kind==CROP || kind==WORK)) continue
                val tile = g.tile(floor(x).toInt(),floor(y).toInt())
                val wet = tile?.type==TileType.WATER || tile?.type==TileType.POND
                val z = if(wet || kind==CROP || kind==BOAT) 0f else unit((tile?.height ?: 0f)/14f)
                val distance = unit((y-top)/rows)
                val scale = if(kind==CROP || kind==WORK) 1f else .968f+distance*.047f+z*.064f
                val drift = (x-left-span*.5f)*z*1.8f/max(1f,span*.5f)
                push(100*x+drift,100*y-z*6,scale)
                if(obj is Building) push(0f,0f,obj.area.w*.96f,obj.area.h*(if(obj.type==BuildingType.MOSQUE) .81f else .96f))
                if(shadows) {
                    if(!wet) shadow(kind,obj,z)
                    val below = g.tile(floor(x).toInt(),floor(y).toInt()+1)?.type
                    if((kind==TREE || kind==HOME) && (below==TileType.WATER || below==TileType.POND)) {
                        reflection(kind,(floor(y)+1-y)*100+z*6)
                    }
                } else when(kind) {
                    CROP -> nature.crops(obj as Tile,if (g.v12.tileCrop.isEmpty()) null else g.v12.tileCrop[V12.idx(obj.x,obj.y)])
                    TREE -> nature.tree(obj as Tile,if (g.v12.tileTree.isEmpty()) null else g.v12.tileTree[V12.idx(obj.x,obj.y)])
                    HOME -> buildings.draw(g,obj as Building)
                    PERSON -> living.person(obj as Villager)
                    ANIMAL -> living.beast(obj as Animal,wet)
                    BOAT -> living.boat(g.boatDocked,sin(wrapAngle(g.boatAngle))>0)
                    FLOAT -> living.flotsam(obj as Floater)
                    WORK -> feature(g,obj as Tile)
                }
                if(obj is Building) pop()
                pop()
            }
        }
    }
    private fun shadow(kind: Int,obj: Any,z: Float) = with(ink) {
        val r = when(kind) { HOME -> if((obj as Building).type==BuildingType.TUBEWELL) 24f else 44f
            TREE->30f*(.28f+.72f*unit((obj as Tile).treeGrowth,1f)); PERSON->12f; else->19f }
        val rise = when(kind) {
            HOME -> when((obj as Building).type) { BuildingType.GHAT,BuildingType.EMBANK->.22f; BuildingType.MOSQUE->1.12f; else->.78f }*max(.24f,unit(obj.progress))
            TREE->r/29f; PERSON->if((obj as Villager).anim==AnimState.SLEEP) .1f else .46f; else->.29f
        }
        val dx = light.sun*(30+abs(light.sun)*29)*(rise+z*.12f)
        val dy = (14+12*abs(light.sun))*rise
        val a = (46+light.daylight*41-light.cloud*28).toInt()
        val col = 0x192238
        if(q>0) oval(0f,-1f,r*1.17f,r*.28f,col,65)
        if(kind==HOME) {
            m(-r,-4f); l(-r+dx,dy-3); l(r*.5f+dx,dy+2); l(r+dx,dy-12); l(r,-12f); l(-r*.2f,-17f); fill(col,a)
        } else {
            oval(dx,dy,r,r*.42f,col,a)
            if(!tiny) segment(0f,0f,dx,dy,col,r*.34f,a)
        }
    }
    private fun reflection(kind: Int,y: Float) = with(ink) {
        for(i in 0..3+3*q) {
            val x = sin(time*2+i*2)*4f; val w = if(kind==TREE) 11f+min(5,i)*4 else 38f-2*i
            val color = if(kind==TREE) 0x164937 else if(i<4) 0xe3ae63 else 0x3a3651
            leaf(x-w,y+10+5*i,2*w,2f,6f,color,99-i*6)
            if(kind==HOME && light.lamp>.1f) leaf(x-19,y+13+5*i,13f,1f,3f,raw(0xffc762),(light.lamp*(154-i*12)).toInt())
        }
    }
    private fun feature(g: GameState,t: Tile) = with(ink) {
        when(g.works.at(t)) {
            VillageWorks.Job.BRIDGE -> {
                // The bridge sorts at the top of its tile, below every walker.
                push(0f,50f)
                if(!g.works.bridgeHorizontal(t)) c.rotate(90f)
                for(i in -5..5) {
                    val x = i*9f; val y = i*i*.34f
                    segment(x,y-23,x,y+23,0x572d1e,9f); segment(x,y-23,x,y+21,0xdf9852,7f)
                }
                for(j in -1..1 step 2) {
                    val y = j*24f
                    for(i in -2..2) segment(i*23f,y+8,i*23f,y-13,0x743b20,3f)
                    arc(-48f,y-9,0f,y-22,48f,y-9,0xffcd7f,2.5f)
                    if (light.lamp>0f) {
                        oval(-46f,y-14f,3f,3f,raw(0xffde91))
                        glow(-46f,y-14f,19f,(light.lamp*170).toInt())
                    }
                }
                pop()
            }
            VillageWorks.Job.SOLAR -> {
                segment(19f,0f,19f,-68f,0x304556,4f)
                plane(0x1c4772,3f,-67f,28f,-64f,36f,-77f,11f,-80f)
                segment(15f,-66f,23f,-78f,0xb1cdde,1.5f)
                segment(18f,-61f,6f,-61f,0x283746,4f); oval(8f,-58f,5f,3f,raw(0xffefad)); glow(8f,-57f,49f,(light.lamp*216).toInt())
            }
            VillageWorks.Job.IRRIGATE -> {
                arc(-47f,-1f,-4f,-6f,46f,-1f,0x5ec7cd,5f); segment(-42f,-1f,-40f,-80f,0x388db5,5f)
            }
            else -> Unit
        }
    }
    private fun selection(x: Int,y: Int,tile: Float) = with(ink) {
        push(x*100f+50,y*100f+50)
        for(i in 0..3) {
            m(-46f,-25f); bend(-48f,-49f,-25f,-46f); trace(raw(0x503c22),max(5f,460/tile),170)
            trace(raw(0xffdb64),max(3f,270/tile)); c.rotate(90f)
        }
        pop()
    }
    private fun ripe(t: Tile?) = t != null && (t.type==TileType.FARM && t.crop>=1f || t.type==TileType.POND && t.fish>=1f)
    private fun ready(t: Tile,tile: Float) = with(ink) {
        push(t.x*100f+76,t.y*100f+14+sin(time*3+t.x+t.y)*2,(46f/tile).coerceIn(.52f,1.05f))
        m(-11f,-9f); bend(-12f,-22f,0f,-22f); bend(15f,-20f,11f,-7f); l(0f,6f); l(-11f,-9f)
        fill(raw(0xffdb57)); trace(raw(0x533e22),2f)
        m(-5f,-12f); l(-1f,-7f); l(6f,-16f); trace(raw(0x295f3c),3f); pop()
    }
    private companion object {
        const val CROP = 0; const val TREE = 1; const val HOME = 2; const val PERSON = 3
        const val ANIMAL = 4; const val BOAT = 5; const val FLOAT = 6; const val WORK = 7
    }
}

/** Bucketed insertion with exact float order and stable ties. Memory is bounded independently of save data. */
internal class FootOrder {
    private val capacity = GameState.W*GameState.H*4+4096
    val type = IntArray(capacity)
    val ref = arrayOfNulls<Any>(capacity)
    val x = FloatArray(capacity); val y = FloatArray(capacity)
    val next = IntArray(capacity)
    val first = IntArray((GameState.H+2)*32) { -1 }
    private val last = IntArray(first.size)
    var size = 0
    var overflow = 0
    fun clear() { first.fill(-1); size = 0; overflow = 0 }
    fun release() { ref.fill(null,0,size) }
    fun add(k: Int,item: Any,u: Float,v: Float) {
        if(size>=capacity) { overflow++; return }
        val slot = ((v+1)*32).toInt().coerceIn(0,first.lastIndex)
        val i = size++
        ref[i] = item; x[i] = u; y[i] = v; type[i] = k; next[i] = -1
        val start = first[slot]
        if(start<0) { first[slot] = i; last[slot] = i }
        else if(y[last[slot]]<=v) { next[last[slot]] = i; last[slot] = i }
        else if(y[start]>v) { next[i] = start; first[slot] = i }
        else {
            var n = start
            while(next[n]>=0 && y[next[n]]<=v) n = next[n]
            next[i] = next[n]; next[n] = i
        }
    }
}
