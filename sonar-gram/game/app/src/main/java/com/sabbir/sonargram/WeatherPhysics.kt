package com.sabbir.sonargram

import kotlin.math.*

/** 20 Hz springs/particles. ~40N + 50P scalar ops, cached spatial
 * phases. Fixed pool, no tick allocations. Coordinates in tiles. */
class WeatherPhysics(private val g: GameState,capacity: Int = 180) {
    private val tilt = FloatArray(GameState.W*GameState.H)
    private val omega = FloatArray(tilt.size)
    private fun offset(i: Int) = -.51f*(i%GameState.W)+.73f*(i/GameState.W)+(i%7)*.29f
    private val sine = FloatArray(tilt.size) { sin(offset(it)) }
    private val cosine = FloatArray(tilt.size) { cos(offset(it)) }
    private var phase = 0f
    private var pending = 0f
    var windX = 0f // m/s, east
        private set
    var windY = 0f // m/s, south
        private set
    // Spatial gust travels across the map. Local stream direction turns with it.
    private val gustLine = FloatArray(GameState.W+GameState.H)
    private fun local(x: Int,y: Int) = gustLine[x.coerceIn(0,GameState.W-1)+y.coerceIn(0,GameState.H-1)]
    fun east(x: Int,y: Int) = windX+local(x,y)*(.12f*windX-.08f*windY)
    fun south(x: Int,y: Int) = windY+local(x,y)*(.12f*windY+.08f*windX)
    fun lean(x: Int,y: Int) = if (g.tile(x,y)==null) 0f else tilt[y*GameState.W+x] // radians
    fun walkFactor(t: Tile?): Float {
        if (t==null) return 1f
        val mud = finiteClamp(t.mud,0f,0f,1f)
        return (1f-mud*(if (t.type==TileType.ROAD) .15f else .52f))*
            (if (t.flooded) .65f else 1f)
    }
    enum class Kind { DROP, SPLASH, SMOKE }
    inner class Puff {
        var kind = Kind.DROP; private set
        var x = 0f; private set
        var y = 0f; private set
        var z = 0f; private set // draw at y-z
        var vx = 0f; private set
        var vy = 0f; private set
        var vz = 0f; private set
        var radius = 0f; private set
        var alpha = 0f; private set
        private var life = 0f
        private var seed = 0f
        internal fun start(smoke: Boolean,a: Float,b: Float,s: Float) {
            kind = if (smoke) Kind.SMOKE else Kind.DROP
            seed = finiteClamp(s,0f,0f,1f)
            x = finiteClamp(a,64f,0f,128f)
            y = finiteClamp(b,48f,0f,96f)
            z = if (smoke) 0f else 3f+3f*seed
            vz = if (smoke) .65f else -9f
            vx = windX*(if (smoke) .012f else .18f)
            vy = windY*(if (smoke) .012f else .18f)
            life = if (smoke) 3f else 1f
            radius = if (smoke) .09f else .025f
            alpha = 1f
        }
        internal fun tick() {
            if (alpha<=0f) return
            val dt = .05f
            life -= dt
            when (kind) {
                Kind.DROP -> {
                    vz -= 14f*dt
                    vx += (.2f*windX-vx)*.25f
                    vy += (.2f*windY-vy)*.25f
                }
                Kind.SPLASH -> { vz -= 12f*dt; radius += dt*.68f; alpha = max(0f,life*5f) }
                Kind.SMOKE -> {
                    vx += (.10f*windX+.16f*sin(phase+seed*6f)-vx)*.08f
                    vy += (.10f*windY-vy)*.08f
                    vz += (.22f+life*.18f-vz)*.12f
                    radius += dt*.16f
                    alpha = max(0f,life/3f)
                }
            }
            x += vx*dt
            y += vy*dt
            z += vz*dt
            if (kind==Kind.DROP && z<=0f) {
                z = 0f
                vz = 1.35f
                vx *= .12f
                vy *= .12f
                life = .2f
                kind = Kind.SPLASH
            }
            if (life<=0f || z<0f) alpha = 0f
        }
    }
    private val pool = Array(capacity.coerceIn(16,450)) { Puff() }
    val size get() = pool.size
    operator fun get(i: Int) = pool[i.coerceIn(0,size-1)]
    private var cursor = 0
    // Emit at intended ground point or chimney. Drop excess events under load.
    fun emit(smoke: Boolean,x: Float,y: Float,seed01: Float): Boolean {
        repeat(8) {
            val p = pool[cursor]
            cursor = (cursor+1)%size
            if (p.alpha<=0f) { p.start(smoke,x,y,seed01); return true }
        }
        return false
    }
    fun advance(seconds: Float) {
        pending += finiteClamp(seconds,0f,0f,.5f)
        while (pending>=.049999f) {
            pending = max(0f,pending-.05f)
            phase = (phase+.05f)%(20f*PI.toFloat())
            val w = g.weather
            val dir = wrapAngle(w.windDirRad)+.12f*sin(phase*.4f)
            val gust = finiteClamp(w.gust,1f,.4f,1.8f)*(1f+.17f*sin(phase*2.1f))
            val speed = min(22f,max(if (w.kind==WeatherKind.STORM) 10f else 0f,
                finiteClamp(w.windSpeed,2f,0f,15f))*gust)
            windX += (speed*cos(dir)-windX)*.08f
            windY += (speed*sin(dir)-windY)*.08f
            for (i in gustLine.indices) gustLine[i] = sin(.8f*phase-.22f*i)
            val sinTime = sin(phase*3f)
            val cosTime = cos(phase*3f)
            // Nature.updateMud owns moisture at simulation speed.
            val top=(g.viewCentreY-g.viewTilesH*.5f-4).toInt().coerceIn(0,GameState.H-1)
            val bottom=(g.viewCentreY+g.viewTilesH*.5f+4).toInt().coerceIn(top,GameState.H-1)
            for (y in top..bottom) for (t in g.tiles[y]) {
                val i = t.y*GameState.W+t.x
                if (!t.tree && t.type!=TileType.GRASS && !(t.type==TileType.FARM && t.crop>=0f)) {
                    tilt[i] = 0f; omega[i] = 0f; continue
                }
                // Semi-implicit spring: k in s^-2, damping 7/s, dt*sqrt(k) < .4.
                val k = if (t.tree) 22f else 58f
                val ripple = sinTime*cosine[i]+cosTime*sine[i]
                val target = ((east(t.x,t.y)+.25f*south(t.x,t.y))*(if (t.tree) .014f else .024f)+
                    ripple*(.018f+.003f*speed)).coerceIn(-.55f,.55f)
                omega[i] += .05f*(k*(target-tilt[i])-7f*omega[i])
                tilt[i] = (tilt[i]+omega[i]*.05f).coerceIn(-.6f,.6f)
            }
            for (p in pool) p.tick()
        }
    }
}
