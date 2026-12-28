package com.sabbir.sonargram

import kotlin.math.*

/** Per map. ~65 scalar ops per planted tile at 5 Hz, no tick allocations.
 * Moisture 0..1 is root-zone saturation, distinct from standing water. */
class CropModel {
    class Care {
        var fertilizer = 0f
        var tending = 0f
        var weeds = 0f
        var pests = 0f
    }
    private val residual = DoubleArray(GameState.W*GameState.H)
    private fun unit(v: Float) = finiteClamp(v,0f,0f,1f)
    fun moisture(g: GameState,t: Tile,irrigated: Boolean = false): Float =
        unit(.18f+.4f*unit(t.mud)+.25f*unit(g.weather.rainIntensity)+
            .22f*unit(g.waterLevel)+(if (irrigated) .29f else 0f))

    // Dimensionless growth multiplier. Severe stress slows surviving plants.
    fun factor(g: GameState,t: Tile,water: Float,care: Care? = null): Float {
        val v12crop = g.v12.tileCrop[V12.idx(t.x,t.y)] // v1.2 নতুন ফসল
        val rice = t.cropKind==CropKind.RICE && v12crop==null
        val ideal = if (v12crop!=null) .55f+v12crop.floodTolerance*.3f
            else if (rice) .8f else if (t.cropKind==CropKind.VEG) .57f else .42f
        val waterFit = 1f-abs(unit(water)-ideal)*1.05f
        val depth = finiteClamp(t.floodDepth,0f,0f,4f)
        val oxygen = 1f/(1f+max(0f,depth-(if (rice) .22f else .03f))*3f)
        val soil = .6f+.69f*finiteClamp(t.fertility,.45f,0f,1f)
        val season = v12crop?.seasonFactor(g.month.coerceIn(0,11))
            ?: Simulation.seasonFactor(g.month.coerceIn(0,11),t.cropKind)
        val upkeep = if (care==null) 1f else (1f+.22f*unit(care.fertilizer)+.16f*unit(care.tending))*
            (1f-.38f*unit(care.weeds))*(1f-.63f*unit(care.pests))
        return (waterFit*oxygen*soil*season*upkeep).coerceIn(.055f,2.2f)
    }
    // Fractional Float rounding error is carried per plot, including at 99.99%.
    fun advance(g: GameState,t: Tile,seconds: Float,water: Float = moisture(g,t),care: Care? = null) {
        if (t.type!=TileType.FARM || g.tile(t.x,t.y)!==t) return
        val i = t.y*GameState.W+t.x
        t.crop = if (!t.crop.isFinite() || t.crop<0f) -1f else min(1f,t.crop)
        if (t.crop<=0f || t.crop==1f) residual[i] = 0.0
        if (t.crop<0f || t.crop>=1f) return
        val dt = finiteClamp(seconds,0f,0f,15f)
        if (dt==0f) return
        val growSec = g.v12.tileCrop[V12.idx(t.x,t.y)]?.growSec ?: t.cropKind.growSec
        val next = t.crop.toDouble()+residual[i]+dt.toDouble()*factor(g,t,water,care)/growSec
        t.crop = min(1f,next.toFloat())
        residual[i] = if (t.crop>=1f) 0.0 else next-t.crop
    }
    // Units at maturity if current conditions persist. Use the same call at harvest.
    fun forecast(g: GameState,t: Tile,water: Float = moisture(g,t),care: Care? = null): Int {
        if (t.type!=TileType.FARM || !t.crop.isFinite() || t.crop<0f) return 0
        val scale = finiteClamp(g.mapDef().yieldBonus,1f,.5f,2f)
        val yieldAmt = g.v12.tileCrop[V12.idx(t.x,t.y)]?.yieldAmt ?: t.cropKind.yieldAmt
        return max(1,(yieldAmt*scale*sqrt(factor(g,t,water,care))).roundToInt())
    }
}
