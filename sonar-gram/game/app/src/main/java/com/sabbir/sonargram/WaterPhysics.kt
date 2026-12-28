package com.sabbir.sonargram

import kotlin.math.*

/** One instance per map. Game seconds, tile² area, Model elevation units.
 * 5 Hz, 6032 faces + grid passes (~260k scalar ops), no tick allocations. */
class WaterPhysics(private val g: GameState,private val works: VillageWorks? = null) {
    private companion object {
        const val W = GameState.W
        const val H = GameState.H
        const val N = W*H
        const val DT = .2f
    }
    private val bed = FloatArray(N)
    private val depth = FloatArray(N)
    private val delta = FloatArray(N)
    private val river = BooleanArray(N)
    private val pond = BooleanArray(N)
    private val wall = FloatArray(N)
    private val ux = FloatArray(N)
    private val uy = FloatArray(N)
    private var pending = 0f
    var exchange = 0.0 // net river input to land since creation
        private set
    init {
        prepare()
        // Provide a valid current even before the first 200 ms water tick.
        for (i in 0 until N) if (river[i]) current(i,i%W,i/W,riverSpeed())
    }
    private fun riverSpeed() = (.22f+.55f*g.waterLevel)*(if (g.month in 2..3) 1.65f else 1f)*
        (if (g.weather.kind==WeatherKind.STORM) 1.2f else 1f)

    private fun prepare() {
        g.waterLevel = finiteClamp(g.waterLevel,0f,0f,2f)
        g.pondLevel = finiteClamp(g.pondLevel,.75f,.05f,1.3f)
        wall.fill(0f)
        for (k in g.buildings.indices) {
            val b = g.buildings[k]
            if (b.type == BuildingType.EMBANK && b.progress.isFinite() && b.progress >= 1f &&
                g.tile(b.x,b.y) != null) wall[b.y*W+b.x] = .5f*(1f+.15f*((works?.level(b) ?: 1)-1))
        }
        for (i in 0 until N) {
            val t = g.tiles[i/W][i%W]
            river[i] = t.type == TileType.WATER
            pond[i] = t.type == TileType.POND
            val h = finiteClamp(t.height,0f,-64f,64f)
            // An excavated bed fills before neighbouring land. Silt gradually
            // removes the extra capacity. The face solver still conserves volume.
            val cut = if (g.v12.canals.isNotEmpty() && i in g.v12.canals)
                .35f*(1f-(g.v12.canalSilt[i] ?: 0).coerceIn(0,100)/100f) else 0f
            bed[i] = if (river[i]) min(-.6f,h) else h+wall[i]-cut
            depth[i] = when {
                river[i] -> .9f*g.waterLevel-bed[i]
                pond[i] -> g.pondLevel
                else -> finiteClamp(t.floodDepth,0f,0f,4f)
            }
        }
    }
    fun depthAt(x: Int,y: Int) = if (g.tile(x,y)==null) 0f else depth[y*W+x]
    fun landVolume(): Double {
        var sum = 0.0
        for (i in 0 until N) if (!river[i] && !pond[i]) sum += depth[i]
        return sum
    }

    // Diffusive wave, q = head difference × conductance (1/s) × dt.
    // প্রতি মুখে সর্বোচ্চ ১/৪ মজুত ও ১/৪ খালি স্থান। একই q দুই পাশে।
    private fun face(a: Int,b: Int,axis: FloatArray) {
        if (pond[a] || pond[b] || river[a] && river[b]) return
        val dh = (bed[a]+depth[a])-(bed[b]+depth[b])
        val src = if (dh>0f) a else b
        val dst = if (src==a) b else a
        if (depth[src]<=0f || dh==0f) return
        val k = if (wall[a]>0f || wall[b]>0f) .14f else .95f
        var q = min(depth[src]*.25f,abs(dh)*k*DT)
        if (!river[dst]) q = min(q,(4f-depth[dst])*.25f)
        if (river[src]) exchange += q else delta[src] -= q
        if (river[dst]) exchange -= q else delta[dst] += q
        val flux = if (src==a) q else -q
        axis[a] += flux
        axis[b] += flux
    }
    // In the game Nature owns flood flags, recession deposits and pond level.
    // Sample the currents without publishing a second set of flood transitions.
    fun advance(seconds: Float, publishFlood: Boolean = true): Int {
        pending += finiteClamp(seconds,0f,0f,1f)
        var count = 0
        while (pending >= DT-1e-6f && count<5) {
            pending = max(0f,pending-DT)
            step(publishFlood)
            count++
        }
        return count
    }
    private fun step(publishFlood: Boolean) {
        val rain = finiteClamp(g.weather.rainIntensity,0f,0f,1f)
        val temp = finiteClamp(g.weather.temperatureC,28f,5f,48f)
        val evap = .0008f+max(0f,temp-20f)*.00009f // height/s
        if (publishFlood) g.pondLevel = (finiteClamp(g.pondLevel,.75f,.05f,1.3f)+DT*(rain*.01f-evap)).coerceIn(.05f,1.3f)
        prepare()
        delta.fill(0f)
        ux.fill(0f)
        uy.fill(0f)
        for (i in 0 until N) {
            if (i%W!=W-1) face(i,i+1,ux)
            if (i<N-W) face(i,i+W,uy)
        }
        val speed = riverSpeed()
        for (i in 0 until N) {
            val x = i%W
            val y = i/W
            val t = g.tiles[y][x]
            if (river[i] || pond[i]) {
                t.flooded = false
                t.wasFlooded = false
                t.floodDepth = 0f
                if (river[i]) current(i,x,y,speed)
                continue
            }
            val d = (depth[i]+delta[i]).coerceIn(0f,4f)
            depth[i] = d
            if (publishFlood) {
                t.floodDepth = d
                val wet = d > if (t.wasFlooded) .012f else .035f
                if (t.wasFlooded && !wet) ErosionPhysics.recede(t)
                t.wasFlooded = wet
                t.flooded = wet
            }
            val scale = .5f/(DT*max(.05f,d))
            ux[i] = (ux[i]*scale).coerceIn(-2f,2f)
            uy[i] = (uy[i]*scale).coerceIn(-2f,2f)
        }
    }
    private fun current(i: Int,x: Int,y: Int,speed: Float) {
        val bank = x>0 && !river[i-1] || x<W-1 && !river[i+1] ||
            y>0 && !river[i-W] || y<H-1 && !river[i+W]
        val rx = x+.5f-W*.5f
        val ry = y+.5f-H*.5f
        val inv = 1f/sqrt(rx*rx+ry*ry+1f)
        val dx = ry*inv+.42f
        val dy = -rx*inv+.16f
        val factor = if (bank) .32f else min(1f,.55f+.12f*depth[i])
        val s = speed*factor/sqrt(dx*dx+dy*dy+.001f)
        ux[i] = dx*s
        uy[i] = dy*s
    }
    fun fishFactor(): Float {
        val level = finiteClamp(g.pondLevel,.75f,.05f,1.3f)
        val season = when (g.month) { 2,3 -> 1.35f; 8,9 -> .6f; else -> 1f }
        return max(.2f,1.1f-abs(level-.8f)*1.2f)*season
    }
    class Flow { var x = 0f; var y = 0f; var spin = 0f }
    private val flow = Flow()
    // Caller-owned output, tile/s and half curl (rad/s).
    fun sample(x: Float,y: Float,out: Flow) {
        val a = finiteClamp(x,0f,0f,W-.001f).toInt()
        val b = finiteClamp(y,0f,0f,H-.001f).toInt()
        val i = b*W+a
        out.x = ux[i]
        out.y = uy[i]
        out.spin = .25f*(uy[min(W-1,a+1)+b*W]-uy[max(0,a-1)+b*W] -
            ux[min(H-1,b+1)*W+a]+ux[max(0,b-1)*W+a])
    }
    /** Returns radians. For a free boat pass a reusable Floater proxy. */
    fun drift(f: Floater,seconds: Float,angle: Float,boat: Boolean = false): Float {
        var left = finiteClamp(seconds,0f,0f,1f)
        var heading = wrapAngle(angle)
        f.x = finiteClamp(f.x,W*.5f,0f,W-.001f)
        f.y = finiteClamp(f.y,H*.5f,0f,H-.001f)
        f.vx = finiteClamp(f.vx,0f,-3f,3f)
        f.vy = finiteClamp(f.vy,0f,-3f,3f)
        f.age = min(1e6f,finiteClamp(f.age,0f,0f,1e6f)+left)
        val drag = when { boat -> .85f; f.kind==FloaterKind.KACHURIPANA -> 5f; else -> 2f }
        if (g.tile(f.x.toInt(),f.y.toInt())?.type!=TileType.WATER) f.beached = true
        if (f.beached) { f.vx = 0f; f.vy = 0f }
        while (left>0f && !f.beached) {
            val dt = min(.1f,left)
            left -= dt
            sample(f.x,f.y,flow)
            f.vx += (flow.x-f.vx)*dt*drag
            f.vy += (flow.y-f.vy)*dt*drag
            val x = f.x+dt*f.vx
            val y = f.y+dt*f.vy
            if (x<0f || y<0f || g.tile(x.toInt(),y.toInt())?.type!=TileType.WATER) {
                f.beached = true
                f.vx = 0f
                f.vy = 0f
            } else {
                f.x = x
                f.y = y
                val align = if (boat) wrapAngle(atan2(f.vy,f.vx)-heading) else 0f
                heading = wrapAngle(heading+dt*(flow.spin+align))
            }
        }
        return heading
    }
}
