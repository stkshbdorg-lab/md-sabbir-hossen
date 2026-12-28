package com.sabbir.sonargram

import kotlin.math.*

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path

/** Finished buildings only. Local units = 1/100 tile, origin at front footing.
 * 30 fps target, ~10–105 primitives/visible structure. No varargs or frame objects. */
class BuildingArt(private val depth: DepthArt) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val path = Path()
    private var active: Canvas? = null
    private val c get() = checkNotNull(active)
    private var q = 0
    private var wear = 0f
    private var sun = 0f
    private var night = false
    private var open = false
    private var level = 1
    private var seed = 0
    private var light = 1f
    private val wood = 0x754329
    private val dark = 0x402E25
    private val straw = 0xD9A447
    private val green = 0x23816C
    private val cream = 0xFFE6A5
    private fun mix(a: Int,b: Int,f: Float): Int {
        val u = (f.coerceIn(0f,1f)*256f).toInt()
        val v = 256-u
        return ((((a and 0xff00ff)*v+(b and 0xff00ff)*u) ushr 8) and 0xff00ff) or
            ((((a and 0xff00)*v+(b and 0xff00)*u) ushr 8) and 0xff00)
    }
    private fun ink(rgb: Int,stroke: Float = 0f) {
        p.style = if (stroke>0f) Paint.Style.STROKE else Paint.Style.FILL
        p.strokeWidth = stroke
        val col = if (rgb==0xFFCB58 && night) rgb else mix(0x162845,rgb,.58f+.42f*light)
        p.color = col or -0x1000000
    }
    private fun line(x: Float,y: Float,u: Float,v: Float,w: Float,col: Int) {
        ink(col,w)
        c.drawLine(x,y,u,v,p)
    }
    private fun oval(x: Float,y: Float,rx: Float,ry: Float,col: Int) {
        ink(col)
        c.drawOval(x-rx,y-ry,x+rx,y+ry,p)
    }
    private fun start(x: Float,y: Float) { path.rewind(); path.moveTo(x,y) }
    private fun to(x: Float,y: Float) = path.lineTo(x,y)
    private fun bend(a: Float,b: Float,x: Float,y: Float) = path.quadTo(a,b,x,y)
    private fun finish(col: Int) { path.close(); ink(col); c.drawPath(path,p) }
    private fun panel(col: Int,x: Float,y: Float,a: Float,b: Float,u: Float,v: Float,m: Float,n: Float) {
        start(x,y); to(a,b); to(u,v); to(m,n); finish(col)
    }
    private fun lit(rgb: Int) = mix(rgb,0xFFF5CA,.14f+.11f*sun)
    private fun side(rgb: Int) = mix(rgb,0x231F30,.36f-.18f*sun)
    private fun aged(rgb: Int) = mix(rgb,0x95563B,wear*.54f)

    /** px,py = tile top left in screen pixels. Age in game days, repair 0..1.
     * Returns false for the caller's scaffold or road pass. */
    fun draw(canvas: Canvas,b: Building,t: Tile,px: Float,py: Float,tile: Float,
             ageDays: Int = 0,repair: Float = 0f,tier: Int = 1): Boolean {
        if (b.type==BuildingType.ROAD || !b.progress.isFinite() || b.progress<1f) return false
        if (!depth.visible(px,py,2f*tile)) return true
        active = canvas
        level = tier.coerceIn(1,3)
        seed = b.seed
        wear = (ageDays.coerceIn(0,720)/720f+.45f*finiteClamp(t.erosion,0f,0f,1f)).coerceAtMost(1f)*
            (1f-finiteClamp(repair,0f,0f,1f))
        light = depth.light
        sun = depth.sunX*light
        night = light<.44f
        open = !night && !t.flooded
        q = if (tile<25f) 0 else depth.quality
        val x = px+tile*.5f
        val y = depth.baseY(py+tile*.94f,tile,t.height)
        val s = tile*depth.scale(t.height)
        depth.shadow(c,x,y,s,when (b.type) {
            BuildingType.MOSQUE -> 1.2f
            BuildingType.EMBANK,BuildingType.GHAT -> .28f
            else -> .81f
        })
        c.save()
        try {
            c.translate(x,y)
            c.scale(s*.01f*(1f+.06f*(level-1)),s*.01f*(1f+.09f*(level-1)))
            if (level>1) {
                oval(0f,-4f,49f,10f,side(if (level==2) wood else 0xB4AB99))
                oval(0f,-7f,48f,9f,if (level==2) 0xC89A66 else 0xE5D0A4)
            }
            if (level==3) {
                panel(0x416D80,12f,-66f,28f,-85f,55f,-81f,48f,-61f)
                line(48f,-61f,48f,-14f,3f,wood)
                if (q>0) for (i in 1..3) line(13f+i*8f,-66f+i,27f+i*7f,-84f+i,1f,0x91CED6)
            }
            when (b.type) {
                BuildingType.TENT -> tent()
                BuildingType.TUBEWELL -> pump()
                BuildingType.EMBANK -> bank()
                BuildingType.GHAT -> jetty()
                BuildingType.MOSQUE -> mosque()
                BuildingType.FISH_MARKET,BuildingType.CLOTH_SHOP,BuildingType.MEAT_SHOP,
                BuildingType.MARKET,BuildingType.GROCERY,BuildingType.TEASTALL -> stall(b.type!=BuildingType.TEASTALL)
                else -> house(b.type)
            }
        } finally { c.restore(); active = null }
        return true
    }
    private fun roof(tin: Int,hay: Boolean = false) {
        val base = aged(if (level==3) 0x488696 else if (hay && level==1) straw else tin)
        // Ridge, shaded hip, thick eave with a slight sag and rolled edges.
        start(-52f,-44f); bend(-30f,-60f,-21f,-79f); to(31f,-83f)
        bend(38f,-67f,53f,-54f); to(26f,-38f); bend(-15f,-37f,-52f,-44f); finish(side(base))
        start(-52f,-48f); bend(-34f,-60f,-21f,-80f); to(31f,-84f)
        bend(24f,-62f,26f,-43f); bend(-14f,-41f,-52f,-48f); finish(lit(base))
        if (q>0) {
            if (hay && level==1) {
                for (i in 1..q*3) {
                    val f = i/(q*3f+1f)
                    line(-21f-30f*f,-80f+32f*f,30f-5f*f,-84f+41f*f,2f,side(base))
                }
                for (i in 0..q*6) {
                    val x = -48f+72f*i/(q*6)
                    line(x+3f,-52f+(x+48f)*.07f,x,-43f+(x+48f)*.06f,1.6f,cream)
                }
            } else for (i in 1..q*5) {
                val f = i/(q*5f+1f)
                val x = -21f+52f*f
                val u = -51f+77f*f
                line(x,-80f-4f*f,u,-48f+5f*f,1.8f,side(base))
                if (q==2) line(x+1f,-79f-4f*f,u+1f,-49f+5f*f,.9f,0xE7F1E5)
                if (wear>.35f && (seed+i)%3==0) oval(u+3f,-53f,2.1f,wear*4f,0xA44F2D)
            }
        }
        if (q==2) {
            for (i in 1..4) {
                val f = i*.2f
                line(31f,-82f,26f+26f*f,-43f-12f*f,1f,mix(base,dark,.17f))
            }
            line(31f,-83f,26f,-43f,1.8f,lit(base))
        }
        line(-21f,-80f,31f,-84f,3.4f,lit(base))
        line(-50f,-45f,25f,-40f,2f,dark)
    }
    private fun wall(base: Int,brick: Boolean,tin: Boolean = false) {
        val col = aged(if (level==3) 0xE6C394 else if (level==2) mix(base,0xAF7046,.36f) else base)
        panel(side(col),22f,-50f,45f,-58f,44f,-12f,21f,0f)
        panel(lit(col),-43f,-53f,22f,-50f,21f,0f,-42f,-6f)
        if (q>0) {
            if (brick || level>1) for (i in 0..q*2) {
                val y = -10f-i*7f
                line(-41f,y,20f,y+5f,1f,side(col))
                if (q==2) for (j in 0..3) {
                    val x = -38f+14f*j+7f*(i%2)
                    line(x,y+(x+41f)*.08f,x,y-6f+(x+41f)*.08f,1f,side(col))
                }
            } else for (i in 1..q*5) {
                val x = -42f+62f*i/(q*5f+1f)
                line(x,-46f,x,-6f+(x+42f)*.09f,if (tin) 2f else 1.3f,side(col))
            }
            if (!brick && !tin) for (i in 1..3) line(-42f,-11f*i,21f,4f-11f*i,1.6f,wood)
        }
        if (q>0) {
            for (i in 1..q*3) {
                val f = i/(q*3f+1f)
                if (brick) line(22f,-2f-f*39f,44f,-14f-f*39f,.8f,mix(col,dark,.59f))
                else line(22f+22f*f,-42f-11f*f,21f+22f*f,-12f*f,1.2f,mix(col,dark,.58f))
            }
            line(22f,-40f,21f,-2f,2.2f,lit(col))
            panel(mix(col,dark,.59f),-43f,-46f,22f,-41f,22f,-36f,-43f,-41f)
            if (wear>.3f) {
                line(-39f,-11f,-34f,-15f,1.3f,wood)
                line(-34f,-15f,-38f,-19f,1f,wood)
            }
        }
        line(-42f,-5f,21f,0f,3f,side(wood))
        line(21f,0f,44f,-12f,3f,dark)
    }
    private fun opening(x: Float,y: Float,w: Float,h: Float,door: Boolean = false) {
        start(x-w,y); to(x-w,y-h+4f); bend(x,y-h-5f,x+w,y-h+4f); to(x+w,y+1f)
        finish(if (night) 0xFFCB58 else if (open) 0x262631 else wood)
        line(x-w,y-h+3f,x-w,y,2f,dark)
        line(x+w,y-h+3f,x+w,y+1f,2f,dark)
        if (q>0 && open) panel(aged(0x358473),x+w,y-h+3f,x+w+4f,y-h,x+w+4f,y-2f,x+w,y)
        if (!door || !open) line(x,y-h,x,y,1.5f,wood)
        if (!door) line(x-w,y-h*.5f,x+w,y-h*.5f,1.2f,wood)
        if (night && door) panel(wood,x-w,y-h+6f,x+w,y-h+7f,x+w,y+1f,x-w,y)
        line(x-w-1f,y,x+w+1f,y+1f,2f,lit(wood))
    }
    private fun house(type: BuildingType) {
        val school = type==BuildingType.SCHOOL
        val clinic = type==BuildingType.CLINIC
        val store = type==BuildingType.WAREHOUSE
        val barn = type==BuildingType.BARN
        if (school || store) c.scale(1.12f,1.02f)
        if (barn) c.scale(1f,.86f)
        wall(when { clinic -> 0xE1EEDC; school -> 0xD88858; store -> 0x889997
            barn -> 0x946137; else -> 0xD9AA6E },school || clinic,store)
        if (!store && !barn && q>0) {
            panel(if (night) 0xFFCB58 else 0x283330,27f,-32f,39f,-38f,39f,-23f,27f,-17f)
            line(33f,-35f,33f,-20f,1.7f,wood)
            line(27f,-24f,39f,-30f,1.2f,wood)
            line(26f,-16f,40f,-23f,2.4f,lit(wood))
        }
        opening(-11f,-3f,if (store || barn) 21f else 8f,33f,true)
        if (barn || store) {
            for (i in 0..2) line(-35f,-8f-i*9f,12f,-4f-i*9f,3f,wood)
            if (store) {
                line(-33f,-33f,9f,-5f,3f,lit(wood))
                line(9f,-31f,-33f,-7f,3f,lit(wood))
                for (i in 0..2) oval(27f+(i%2)*10f,-8f-7f*(i/2),7f,5f,0xC5A46F)
            } else {
                if (q>0) {
                    oval(-12f,-24f,7f,8f,0xAF7046)
                    oval(-12f,-20f,6f,3f,0xE1B285)
                    oval(-19f,-29f,4f,2f,0xAF7046)
                    oval(-5f,-29f,4f,2f,0xAF7046)
                    oval(-15f,-26f,1f,1f,dark); oval(-9f,-26f,1f,1f,dark)
                    line(-35f,-17f,12f,-13f,3f,wood)
                }
                oval(30f,-11f,12f,9f,straw)
                line(24f,-16f,34f,-6f,2f,cream)
            }
        } else {
            opening(-31f,-17f,6f,15f)
            opening(9f,-14f,6f,15f)
            if (school || clinic) {
                panel(0xEACFA8,-28f,-5f,5f,-2f,10f,4f,-32f,1f)
                line(-27f,-40f,-27f,-4f,3f,cream)
                line(5f,-39f,5f,-2f,3f,cream)
            }
        }
        roof(when { school -> 0xA3382C; clinic -> 0x227C93; store -> 0x627180
            seed and 1==0 -> 0x7694A1; else -> 0xAD5940 },barn)
        if (school) {
            line(40f,-9f,40f,-101f,2f,0xD5CEAE)
            start(40f,-101f); bend(51f,-105f,62f,-98f); to(62f,-86f)
            bend(50f,-93f,40f,-88f); finish(0x087747)
            oval(50f,-95f,4f,4f,0xEF3737)
        }
        if (clinic) {
            oval(-11f,-44f,11f,10f,0xFFFBE2)
            oval(-11f,-44f,7f,7f,0xCE323B)
            oval(-8f,-46f,6f,6f,0xFFFBE2)
        }
    }
    private fun stall(market: Boolean) {
        if (!market) c.scale(.86f,.88f)
        wall(if (market) 0xA46233 else 0xCA9247,false)
        opening(-10f,-10f,27f,31f,true)
        panel(aged(wood),-46f,-17f,19f,-12f,17f,1f,-44f,-4f)
        line(-46f,-17f,19f,-12f,4f,lit(wood))
        for (i in 0..1) line(-45f+i*65f,-48f,-45f+i*65f,-1f,3f,wood)
        roof(if (market) 0xB44530 else straw,!market)
        if (market) {
            for (i in 0..6) {
                val x = -49f+i*10.5f
                val y = -45f+i*.7f
                start(x,y); to(x+11f,y+1f); bend(x+6f,y+18f,x,y)
                finish(if (i%2==0) cream else 0xDB4934)
            }
            if (q>0) {
                line(-33f,-35f,-33f,-26f,1.5f,cream)
                oval(-33f,-27f,3f,4f,straw)
                line(7f,-35f,7f,-26f,1.5f,cream)
                oval(7f,-27f,3f,4f,straw)
            }
            for (i in 0..2) {
                val x = -32f+17f*i
                oval(x,-18f+i,9f,5f,straw)
                val produce = when (i) { 0 -> 0xD7391F; 1 -> 0x72A22A; else -> 0xF59723 }
                oval(x,-20f+i,7f,4f,produce)
                if (q==2) for (j in 0..2) oval(x-4f+j*4f,-22f+i-j%2,2.4f,2.4f,lit(produce))
            }
        } else {
            oval(-19f,-23f,7f,7f,0x899795)
            line(-24f,-23f,-30f,-28f,3f,0x899795)
            line(-24f,-30f,-14f,-30f,2f,dark)
            oval(2f,-19f,4f,4f,cream)
            line(15f,0f,41f,-10f,5f,wood)
            line(20f,-1f,20f,6f,3f,dark); line(38f,-9f,38f,-3f,3f,dark)
        }
    }
    private fun dome(x: Float,y: Float,r: Float) {
        start(x-r,y); bend(x-r*1.2f,y-r*.76f,x,y-r*1.42f)
        bend(x+r*1.2f,y-r*.76f,x+r,y); bend(x,y+r*.22f,x-r,y); finish(side(aged(green)))
        start(x-r*.94f,y); bend(x-r,y-r*.72f,x,y-r*1.42f)
        bend(x+r*(.3f+.58f*sun),y-r*.7f,x+r*.53f,y); finish(lit(aged(green)))
        if (q>0) line(x-r*.52f,y-r*.41f,x-r*.34f,y-r*.8f,1.6f,0x95D2AB)
        line(x,y-r*1.42f,x,y-r*1.42f-8f,1.7f,straw)
        oval(x,y-r*1.42f-7f,2.5f,2.5f,cream)
    }
    private fun mosque() {
        wall(0xEEDBB1,true)
        for (i in 0..2) opening(-31f+i*20f,-5f+i,7f,if (i==1) 35f else 28f,true)
        line(-45f,-53f,23f,-49f,6f,side(green))
        line(23f,-49f,45f,-58f,6f,green)
        dome(-7f,-54f,26f)
        panel(aged(cream),32f,-91f,44f,-91f,47f,-13f,29f,-10f)
        line(43f,-87f,45f,-16f,4f,side(cream))
        oval(38f,-78f,11f,3f,green)
        oval(38f,-91f,9f,3f,side(green))
        oval(37f,-85f,2f,4f,if (night) 0xFFCB58 else dark)
        dome(38f,-92f,9f)
    }
    private fun tent() {
        line(-8f,-76f,-55f,0f,1.7f,cream)
        line(18f,-81f,55f,-7f,1.7f,cream)
        start(-10f,-74f); to(19f,-82f); bend(29f,-38f,46f,-12f)
        to(24f,0f); bend(0f,-21f,-10f,-74f); finish(side(aged(0xA29458)))
        start(-47f,-6f); bend(-19f,-40f,-10f,-74f); bend(0f,-32f,25f,0f)
        bend(-10f,-5f,-47f,-6f); finish(lit(aged(0xDBBE79)))
        start(-26f,-4f); bend(-12f,-22f,-10f,-49f); to(if (open) 9f else -8f,-2f)
        finish(if (night) 0xFFCB58 else dark)
        if (q>0) for (i in 0..2) line(-6f+i*9,-69f-i*3,24f+i*8,-3f-i*4,1f,cream)
        line(-10f,-74f,19f,-82f,3f,wood)
    }
    private fun jetty() {
        val plank = aged(0xB17B48)
        for (i in 0..3) {
            val x = if (i%2==0) -37f else 15f
            line(x,-4f,x+16f,-55f,6f,side(plank))
        }
        for (i in 0..6) {
            val x = -44f+3f*i
            val y = -9f-7f*i
            panel(if (i%2==0) lit(plank) else plank,x,y,x+60f,y+6f,x+63f,y-1f,x+3f,y-7f)
            line(x,y,x+60f,y+6f,1.5f,dark)
            if (q>0) line(x+6f,y-3f,x+35f,y,1f,side(plank))
        }
        for (i in 0..1) {
            val x = -41f+58f*i
            val y = -7f+i*5f
            line(x,y,x,y-28f,6f,wood); oval(x,y-28f,3f,2f,cream)
            line(x+18f,y-46f,x+18f,y-73f,5f,wood)
            line(x,y-25f,x+18f,y-68f,3f,lit(plank))
        }
        if (q>0) { oval(-8f,-20f,9f,5f,cream); oval(-8f,-20f,5f,2f,wood) }
    }
    private fun pump() {
        oval(0f,-10f,39f,14f,side(0xA9AAA2))
        oval(0f,-15f,39f,14f,lit(aged(0xB0B8AF)))
        oval(-13f,-13f,18f,6f,0x6EADA4)
        val iron = aged(0x388077)
        line(4f,-17f,4f,-68f,15f,side(iron))
        line(1f,-18f,1f,-68f,7f,lit(iron))
        oval(4f,-18f,12f,4f,iron); oval(4f,-69f,11f,4f,lit(iron))
        line(0f,-55f,-15f,-53f,7f,iron); line(-15f,-53f,-16f,-47f,6f,side(iron))
        line(3f,-71f,8f,-80f,4f,dark)
        line(8f,-80f,37f,-61f,5f,iron); oval(8f,-80f,3f,3f,cream)
        if (q>0 && open) { line(-16f,-44f,-16f,-16f,1.7f,0xC1F7FA); oval(-16f,-14f,5f,1f,cream) }
    }
    private fun bank() {
        start(-54f,-9f); bend(-47f,-23f,-40f,-40f); bend(-9f,-54f,42f,-53f)
        to(54f,-21f); bend(8f,-3f,-54f,-9f); finish(side(aged(0xA67C4A)))
        start(-47f,-26f); to(-39f,-43f); bend(0f,-57f,41f,-54f)
        to(47f,-40f); bend(-6f,-39f,-47f,-26f); finish(lit(0x779244))
        for (i in 0..6) {
            val x = -41f+14f*i
            val y = -10f-i*1.7f
            oval(x,y,10f,6f,side(0xBAA27B)); oval(x-1f,y-2f,9f,5f,aged(0xC4AD83))
            if (q>0) {
                line(x,y-11f,x-2f,y-23f,3f,wood)
                line(x,y-28f,x+4f,y-34f,2f,green)
            }
        }
    }
}
