package com.sabbir.sonargram

import android.graphics.Bitmap
import android.graphics.Canvas
import kotlin.math.*

/** Static bank and soil atlas. Fixed resolution and storage independent of zoom and clock. */
internal class TerrainArt(private val ink: CharInk) {
    private val px = Habitat.PX
    var texture:Bitmap?=null
        set(value) { if(field!==value) { field=value; season=-1 } }
    private val from=android.graphics.Rect()
    private val to=android.graphics.RectF().apply { set(0f,0f,100f,100f) }
    private companion object { const val SIDE=8; const val COLS=GameState.W/SIDE }
    private val chunks=arrayOfNulls<Bitmap>(COLS*(GameState.H/SIDE))
    private val fingerprints=IntArray(chunks.size)
    var cacheBytes=0
        private set
    fun release() { chunks.fill(null); cacheBytes=0; texture=null; season=-1 }
    private fun fingerprint(g:GameState,x:Int,y:Int):Int {
        var hash=1
        for(v in maxOf(0,y-1)..minOf(GameState.H-1,y+SIDE)) for(u in maxOf(0,x-1)..minOf(GameState.W-1,x+SIDE)) {
            val t=g.tiles[v][u]
            hash=31*hash+t.type.ordinal+if(t.type==TileType.ROAD) g.works.roadLevel(t)*8 else 0
        }
        return hash
    }
    private var season = -1
    private var detail = -1
    // v1.2: রাতের tint-এর পরেও যেকোনো দুই ভূমির দূরত্ব >=40 (TerrainPalette টেস্ট)
    private val soil = intArrayOf(0x094873,0xffdd90,0x91c34f,0x3f7d33,0x0ec79b,0xf0a35e,0xb84a1e)
    var builds = 0
        private set
    private val pale = 0xffecb1
    private val deep = 0x462e25
    private fun seasonal() = with(ink) {
        soil[TileType.GRASS.ordinal] = when(light.month/2) {
            0->0x8fb84a; 1->0x78c65a; 3->0x93ba4b; 4->0x8db654; else->0x90c94c
        }
    }
    fun base(g: GameState,tile: Float,x0: Int,x1: Int,y0: Int,y1: Int) = with(ink) {
        seasonal()
        if(tile>68f && q>0) {
            for(y in y0..y1) for(x in x0..x1) ground(g,g.tiles[y][x])
            return@with
        }
        if(season!=light.month/2 || detail!=q) {
            fingerprints.fill(Int.MIN_VALUE); season=light.month/2; detail=q
        }
        if(x0>x1 || y0>y1) return@with
        var dirty=false
        for(cy in y0/SIDE..y1/SIDE) for(cx in x0/SIDE..x1/SIDE) {
            val i=cy*COLS+cx; val x=cx*SIDE; val y=cy*SIDE
            val hash=fingerprint(g,x,y)
            val cached=chunks[i]
            val bitmap=cached ?: run {
                val bytes=SIDE*SIDE*px*px*4
                if(cacheBytes+bytes+Habitat.SOIL_BYTES>Habitat.CACHE_BYTES) null else try {
                    Bitmap.createBitmap(SIDE*px,SIDE*px,Bitmap.Config.ARGB_8888).also { chunks[i]=it; cacheBytes+=bytes }
                } catch(_:OutOfMemoryError) { null }
            }
            if(bitmap==null) {
                for(v in y until y+SIDE) for(u in x until x+SIDE) ground(g,g.tiles[v][u])
                continue
            }
            if(cached==null || fingerprints[i]!=hash) {
                dirty=true
                val screen=c
                bitmap.eraseColor(0); attach(Canvas(bitmap)); neutral=true
                push(-x*px.toFloat(),-y*px.toFloat(),px/100f)
                try {
                    for(v in y until y+SIDE) for(u in x until x+SIDE) ground(g,g.tiles[v][u])
                    fingerprints[i]=hash
                } finally { pop(); neutral=false; attach(screen) }
            }
            push(x*100f,y*100f); blit(bitmap,SIDE*100f,SIDE*100f); pop()
        }
        if(dirty) builds++
    }
    private fun ground(g: GameState,t: Tile) = with(ink) {
        val k = t.type; if(k==TileType.WATER) return@with
        val x = t.x; val y = t.y; val seed = x*331+y*773
        val pond = k==TileType.POND; val road = k==TileType.ROAD
        val left = g.tile(x-1,y)?.type; val right = g.tile(x+1,y)?.type
        val up = g.tile(x,y-1)?.type; val down = g.tile(x,y+1)?.type
        val a = if(pond) left!=k else left==null || left==TileType.WATER
        val b = if(pond) up!=k else up==null || up==TileType.WATER
        val d = if(pond) right!=k else right==null || right==TileType.WATER
        val e = if(pond) down!=k else down==null || down==TileType.WATER
        val edge = a||b||d||e
        val grass = soil[TileType.GRASS.ordinal]
        val col = if(road) grass else soil[k.ordinal]
        push(x*100f,y*100f)
        reset()
        // Extend interior edges by one atlas pixel to suppress antialias seams.
        if(!edge || pond) {
            paint.color = if(neutral) raw(if(pond && edge) grass else col) else light.tint(if(pond && edge) grass else col)
            c.drawRect(-1.7f,-1.7f,101.7f,101.7f,paint)
        }
        if(edge) {
            val lft = if(a) 7f else -3.2f; val r = if(d) 93f else 101.7f
            val u = if(b) 7f else -3.2f; val v = if(e) 93f else 101.7f
            // Shared control points keep the wet rim attached to the land at
            // every zoom, even on a single-cell island. Stable across frames.
            val tl = if(a&&b) 28+noise(seed+21)*14 else 0f
            val tr = if(d&&b) 28+noise(seed+22)*14 else 0f
            val br = if(d&&e) 28+noise(seed+23)*14 else 0f
            val bl = if(a&&e) 28+noise(seed+24)*14 else 0f
            val west = noise(seed+3)*15-4; val north = noise(seed+7)*15-4
            val east = noise(seed+11)*15-4; val south = noise(seed+15)*15-4
            m(lft+tl,u); bend(51f,if(b) u-north else u,r-tr,u); bend(r,u,r,u+tr)
            bend(if(d) r+east else r,50f,r,v-br); bend(r,v,r-br,v)
            bend(50f,if(e) v+south else v,lft+bl,v); bend(lft,v,lft,v-bl)
            bend(if(a) lft-west else lft,50f,lft,u+tl); bend(lft,u,lft+tl,u); fill(col)
            if(a) bank(0f,0f,0f,tl,bl,pond,west)
            if(b) bank(100f,0f,90f,tr,tl,pond,north)
            if(d) bank(100f,100f,180f,br,tr,pond,east)
            if(e) bank(0f,100f,270f,bl,br,pond,south)
        }
        if((k==TileType.SAND || k==TileType.FERTILE) && up==TileType.GRASS) {
            m(-1f,-2f); l(101f,-2f); l(101f,15f)
            curve(69f,1f,34f,34f,-1f,14f); fill(grass)
            for(i in 0..9) {
                val u = i*10f+noise(seed+i)*4
                leaf(u,12f,6f,7+noise(seed+5*i)*14,7f,grass,213)
            }
        }
        if(k==TileType.SAND && (left==TileType.GRASS || right==TileType.GRASS)) {
            val edgeX = if(left==TileType.GRASS) 0f else 100f
            val sign = if(edgeX==0f) 1 else -1
            m(edgeX,0f); bend(edgeX+sign*23,44f,edgeX,93f); fill(grass)
            for(i in 0..8) leaf(edgeX,10f+i*9,sign*(11+noise(seed+i)*12),-4f,6f,grass,194)
        }
        when(k) {
            TileType.ROAD -> road(left==k,up==k,right==k,down==k,seed,g.works.roadLevel(t))
            TileType.FARM -> {
                for(i in 0..7) {
                    val v = 6f+11*i
                    arc(4f,v,52f,v-4,96f,v+4,deep,5f,126)
                    arc(5f,v+3,52f,v-1,95f,v+7,0xe5954f,2f,152)
                }
                arc(1f,95f,52f,91f,98f,96f,0x694923,5f,110)
                arc(1f,93f,52f,89f,98f,94f,0xc6a749,3f,120)
                arc(3f,4f,9f,53f,3f,94f,0xb39a39,3.5f,110)
            }
            TileType.POND -> {
                if(edge) {
                    val sx = if(a) 13f else if(d) 86f else 40f
                    val sy = if(e) 89f else if(b) 18f else 53f
                    for(i in -2..2) {
                        val h = 19+noise(seed+i)*15
                        leaf(sx+i*2,sy,i*6f,-h,5f,0x3f772e)
                        if(i%2==0) { segment(sx,sy,sx+i*4,sy-h,0x85ac39,1.3f); segment(sx+i*4,sy-h,sx+i*4+1,sy-h-6,0x89432a,2.8f) }
                    }
                }
                if((seed and 1)==0) lily(29f+noise(seed)*42,32f+noise(seed+3)*41)
            }
            else -> {
                val lush = k==TileType.FERTILE || k==TileType.GRASS
                if(lush && !edge) texture?.let { sheet ->
                    val u=(x%8)*32; val v=(y%8)*32
                    from.set(u,v,u+32,v+32); reset(); paint.alpha=if(k==TileType.GRASS) 125 else 73
                    if(!neutral) paint.colorFilter=light.filter
                    c.drawBitmap(sheet,from,to,paint); reset()
                }
                if(lush && q>0 && noise(seed+31)>.42f) {
                    val dx = noise(seed+13)*54+22; val dy = noise(seed+5)*48+25
                    push(dx,dy)
                    for(i in 0..6) {
                        val ux = noise(i+seed)*33-16; val uy = noise(seed-i)*9
                        leaf(ux,uy,3f,-7f,3f,0x507e24); leaf(ux,uy,-4f,-5f,3f,0xc0d646)
                        if(i%3==0) oval(ux+2,uy-8,1.9f,2.1f,if(seed%2==0) 0xffdf62 else 0xfffae5)
                    }
                    pop()
                }
                for(i in 0 until 4+q*5) {
                    val u = noise(seed+i*7)*78+11; val v = noise(seed+i*19+7)*78+11
                    if(lush && i%3==0) {
                        leaf(u,v,-4f,-6f,3f,0x386f2c,143); leaf(u,v,4f,-8f,3f,pale,134)
                    } else leaf(u,v,4+noise(i+seed)*10,1f,3f,if(i%2==0) pale else deep,50)
                }
                if(lush && q>0) {
                    if(right!=k && (right==TileType.GRASS || right==TileType.FERTILE)) for(i in 1..6)
                        leaf(100f,i*14f,-noise(seed+i)*22,3f,12f,soil[right.ordinal],144)
                    if(down!=k && (down==TileType.GRASS || down==TileType.FERTILE)) for(i in 1..6)
                        leaf(i*14f,100f,2f,-noise(seed+i)*17,14f,soil[down.ordinal],142)
                }
            }
        }
        pop()
    }
    private fun bank(x: Float,y: Float,angle: Float,a: Float,b: Float,pond: Boolean,bow: Float) = with(ink) {
        push(x,y); c.rotate(angle)
        val color = if(pond) 0x176552 else 0x9b6538
        m(7f+a,if(a>0) 7f else 0f)
        if(a>0) bend(7f,7f,7f,7f+a)
        bend(7f-bow,50f,7f,if(b>0) 93f-b else 100f)
        if(b>0) bend(7f,93f,7f+b,93f)
        if (!pond && q>0) {
            trace(0x07384e,21f,62)
            trace(0x477b74,14f,81)
        }
        if(q>0) for(j in 1..4) oval(2f-bow*.4f,17f*j+6,1.6f,3.4f,0xfff6d3,190)
        trace(color,8f,210); trace(if(pond) 0x7fab56 else 0xffdc87,3.2f,221)
        if(!pond) {
            arc(1f,6+a,-1f-bow,51f,1f,95-b,0xb9ecdc,2.7f,176)
            arc(-3f,10+a,-5f-bow,54f,-3f,90-b,0xb2f4ee,1.3f,98)
            if(q>0) for(i in 0..3) {
                val along = 9f+a+(82f-a-b)*(.12f+i*.25f)
                val dx = .5f*bow
                leaf(3f-dx,along,2f,5f,2.6f,0xeefff1,130)
                oval(12f-dx+i%2*3,along,1.4f+i%2,2f,0x805435,123)
            }
        }
        pop()
    }
    private fun road(left: Boolean,up: Boolean,right: Boolean,down: Boolean,seed: Int,tier: Int) = with(ink) {
        val x = 48+noise(seed)*5; val y = 48+noise(seed+13)*5
        val single = !left&&!right&&!up&&!down
        c.save(); c.clipRect(-2f,-2f,102f,102f)
        for(i in 0..2) {
            val w = when(i){0->72f; 1->65f; else->53f}
            val color = when(i){0->0x9e723e;1->0xbc8c50;else->when(tier){2->0xc98a5a;3->0x9d968a;else->soil[TileType.ROAD.ordinal]}}
            if(left || single) arc(x,y,27f,y-4,if(single) 34f else -6f,50f,color,w)
            if(right || single) arc(x,y,73f,y+2,if(single) 66f else 106f,50f,color,w)
            if(up) arc(x,y,x+3,24f,50f,-6f,color,w)
            if(down) arc(x,y,x-4,75f,50f,106f,color,w)
        }
        c.restore()
        val along = up || down
        if(q>0 && !((left||right)&&along)) {
            push(50f,50f)
            if(along) c.rotate(90f)
            for(j in -1..1 step 2) {
                val u = j*20f
                arc(-42f,u,0f,u+noise(seed+j)*7,46f,u-2,deep,1.2f,62)
                arc(-38f,u+2,0f,u+5,42f,u+1,pale,1.6f,81)
                for(i in 0..3) leaf(-46f+i*24,u*1.7f,5f,-5f,3f,0x7b922a,182)
            }
            pop()
        }
        if(tier>1) for(j in 0..4) {
            val v = 30f+j*10
            if(along) segment(30f,v,70f,v,deep,1f,94) else segment(v,30f,v,70f,deep,1f,94)
        }
        for(i in 0..2) {
            val a = 14f+noise(seed+i*7)*72; val b = 38f+noise(seed+i*13+1)*24
            val u = if(along) b else a; val v = if(along) a else b
            oval(u,v,if(along) 1.6f else 3.2f,if(along) 3.2f else 1.6f,deep,72)
        }
    }
    private fun lily(x: Float,y: Float) = with(ink) {
        oval(x,y+2,14f,7.5f,0x185744,159)
        m(x,y); l(x+10,y-5); curve(x-11,y-13,x-24,y+5,x-2,y+6); bend(x+16,y+6,x+14,y-2); fill(0x90c53e)
        oval(x+15,y+9,9f,4.5f,0x408746)
        for(i in -2..2) leaf(x,y,i*5f,-13f+abs(i)*4,7f,if(i%2==0) 0xffe4ca else 0xff95aa)
        oval(x,y-2,3f,2f,0xffbc37)
    }
    fun overlay(t: Tile) = with(ink) {
        val seed = t.x*47+t.y*29
        push(100f*t.x,100f*t.y)
        if(t.type==TileType.POND) {
            val x = 50f+sin(time+seed)*24; val y = 56f+cos(time*.8f+seed)*20
            arc(x-17,y,x,y+4,x+18,y,0xc6ffe7,1.8f,145)
            if(t.fish>=0f) {
                val size = 8f+unit(t.fish)*9
                leaf(x-size*.5f,y+3,size,1f,7f,0x15534f,191)
                leaf(x-size*.45f,y+3,-6f,sin(time*5)*4,5f,0x164f54,157)
            }
        }
        val mud = max(unit(t.mud),if(t.type==TileType.ROAD) light.rain*.7f else 0f)
        if(mud>.24f && (t.type!=TileType.ROAD || noise(seed+2)>.57f)) {
            val x = 32f+noise(seed)*36
            m(x-24,40f); bend(x-14,25f,x-3,31f); bend(x+9,26f,x+24,39f)
            bend(x+23,47f,x+9,45f); bend(x-6,51f,x-24,40f); fill(deep,(mud*142).toInt())
            arc(x-17,36f,x,34f,x+9,37f,0xe2d5ad,1.6f,137)
        }
        if(t.flooded) {
            reset(); paint.color = light.tint(0x429da7); paint.alpha = (77+unit(t.floodDepth)*76).toInt()
            c.drawRect(0f,0f,100f,100f,paint); arc(19f,72f,42f,69+sin(time*2+seed)*5,71f,72f,0xebffff,2f,129)
        }
        pop()
    }
}
