package com.sabbir.sonargram

import kotlin.math.*

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path

/** Local geometry in hundredths of a tile. 30 fps goal. ~5–26 calls/object,
 * no frame allocations. Use one instance on the render thread. */
class WorldArt(private val d: DepthArt) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val path = Path()
    private val dark = 0xFF3D2822.toInt()
    private val tan = 0xFFC58B51.toInt()
    private val ivory = 0xFFFFE4A4.toInt()
    private val green = 0xFF287866.toInt()
    private val q get() = d.quality
    private fun oval(c: Canvas,x: Float,y: Float,w: Float,h: Float,col: Int) {
        p.color = col
        c.drawOval(x-w,y-h,x+w,y+h,p)
    }
    private fun line(c: Canvas,x: Float,y: Float,u: Float,v: Float,w: Float,col: Int) {
        p.color = col; p.strokeWidth = w; c.drawLine(x,y,u,v,p)
    }
    private fun start(c: Canvas,x: Float,y: Float,tile: Float,h: Float,facing: Float,tall: Float): Boolean {
        if (!d.visible(x,y,2f*tile)) return false
        val s = tile*d.scale(h)
        val foot = d.baseY(y,tile,h)
        if (tall>0f) d.shadow(c,x,foot,s*.67f,tall)
        c.save(); c.translate(x,foot); c.scale(if (facing<0f) -.01f*s else .01f*s,.01f*s)
        return true
    }
    private fun curve(c: Canvas,x: Float,y: Float,cx: Float,cy: Float,u: Float,v: Float,
                      bx: Float,by: Float,col: Int) {
        path.rewind(); path.moveTo(x,y); path.quadTo(cx,cy,u,v); path.quadTo(bx,by,x,y); path.close()
        p.color = col; c.drawPath(path,p)
    }
    fun person(c: Canvas,v: Villager,x: Float,y: Float,tile: Float,h: Float,time: Float) {
        val size = if (v.age<12) .72f else 1f
        if (!start(c,x,y,tile*size,h,v.facing,1f)) return
        val phase = finiteClamp(v.phase,0f,-1e4f,1e4f)+finiteClamp(time,0f,0f,1e6f)*7f
        val step = if (v.anim==AnimState.WALK) sin(phase)*8f else 2f
        val lift = -abs(step)*.22f
        val skin = if (v.hue and 1==0) 0xFFB87045.toInt() else 0xFFD5965E.toInt()
        val cloth = when (v.hue and 3) { 0 -> green; 1 -> 0xFFBA493A.toInt(); 2 -> 0xFF406EB4.toInt(); else -> 0xFFD8982D.toInt() }
        if (v.anim==AnimState.SLEEP) { c.scale(.78f,.78f); c.rotate(78f); c.translate(-34f,0f) }
        if (v.anim==AnimState.PRAY) c.scale(1f,.7f)
        line(c,-3f,-22f,-step,-2f,5f,dark)
        line(c,3f,-22f,step,-2f,5f,skin)
        line(c,step,-2f,step+4f,-2f,3f,dark)
        c.translate(0f,lift)
        val arm = if (v.anim==AnimState.WORK) sin(phase)*10f else -step
        line(c,4f,-38f,11f+arm,-24f,5f,skin)
        curve(c,-10f,-15f,-8f,-65f,11f,-16f,1f,-11f,cloth)
        oval(c,0f,-35f,10f,12f,cloth)
        if (q>0) {
            line(c,-9f,-23f,9f,-22f,2.3f,ivory)
            line(c,d.sunX*6f,-37f,d.sunX*5f,-27f,2.5f,0x68FFF0C6)
        }
        line(c,-6f,-36f,-6f-arm,-24f,5f,skin)
        if (v.anim==AnimState.WORK) line(c,9f+arm,-24f,20f+arm,-9f,2f,tan)
        oval(c,1f,-51f,9f,11f,dark)
        oval(c,3f,-49f,8f,9f,skin)
        oval(c,0f,-57f,9f,5f,dark)
        if (q>0) {
            oval(c,7f,-50f,1.2f,1.4f,dark)
            oval(c,-4f,-49f,2f,2.5f,tan)
            if (v.job=="কৃষক") { oval(c,0f,-59f,15f,3f,tan); oval(c,0f,-62f,9f,4f,ivory) }
        }
        if (v.umbrella) {
            line(c,12f,-29f,6f,-82f,1.8f,dark)
            curve(c,-20f,-64f,5f,-94f,31f,-68f,8f,-73f,0xff3877ac.toInt())
            curve(c,-11f,-66f,6f,-92f,14f,-70f,4f,-73f,0xff6ebed1.toInt())
        }
        c.restore()
    }
    fun animal(c: Canvas,a: Animal,x: Float,y: Float,tile: Float,h: Float,time: Float) {
        val duck = a.kind==AnimalKind.DUCK
        val cow = a.kind==AnimalKind.COW
        val s = if (cow) .95f else if (duck) .49f else .68f
        if (!start(c,x,y,tile*s,h,a.facing,.7f)) return
        val cycle = sin(finiteClamp(a.phase,0f,-1e4f,1e4f)+finiteClamp(time,0f,0f,1e6f)*6f)
        val stride = if (a.anim==AnimState.WALK) cycle*5f else 0f
        val fur = if (cow) 0xFFF1D7A8.toInt() else if (duck) 0xFFF9F1DB.toInt() else tan
        for (i in 0 until (if (duck) 2 else 4)) {
            val u = if (duck) i*10f-5f else (i%2)*27f-16f+(i/2)*5f
            val v = u+if (i==0 || i==3) stride else -stride
            line(c,u,-20f,v,-2f,4f,if (duck) tan else dark)
        }
        if (!duck) line(c,-19f,-29f,-28f,-18f+cycle*3f,2f,dark)
        oval(c,0f,-22f,24f,13f,if (duck) tan else dark)
        oval(c,d.sunX*2f,-25f,23f,12f,fur)
        if (cow) oval(c,-7f,-26f,9f,10f,0xFF824226.toInt())
        if (duck) oval(c,-5f,-24f,13f,7f,0xFFD6CFB1.toInt())
        if (q>0) oval(c,d.sunX*9f,-32f,9f,2.5f,0x7AFFF0CA)
        val head = if (a.anim==AnimState.GRAZE && !duck) -15f+cycle*3f else -39f
        line(c,14f,-26f,23f,head,10f,fur)
        if (!duck) {
            line(c,19f,head-3f,14f,head-15f,3f,ivory)
            oval(c,13f,head,6f,3f,dark)
        }
        oval(c,24f,head,9f,9f,if (duck) green else fur)
        oval(c,31f,head+4f,6f,if (duck) 2.5f else 4f,if (duck) 0xffffab28.toInt() else dark)
        oval(c,26f,head-1f,1.6f,1.6f,dark)
        c.restore()
    }
    fun boat(c: Canvas,x: Float,y: Float,tile: Float,time: Float,facing: Float) {
        val phase = finiteClamp(time,0f,0f,1e6f)*2.5f
        if (!start(c,x,y,tile,0f,facing,0f)) return
        oval(c,0f,3f,62f,9f,0x38122230)
        c.translate(0f,2f*sin(phase)); c.rotate(2.5f*sin(phase))
        curve(c,-63f,-22f,0f,24f,64f,-29f,0f,49f,dark)
        curve(c,-63f,-22f,0f,22f,64f,-29f,3f,-20f,tan)
        curve(c,-52f,-17f,0f,13f,52f,-22f,3f,-18f,0xFF603A2B.toInt())
        if (q>0) for (i in 0..4) line(c,-37f+i*17f,-15f,-32f+i*16f,-7f,2f,tan)
        curve(c,-33f,-14f,-16f,-70f,23f,-15f,0f,-6f,0xFFC69048.toInt())
        curve(c,-10f,-11f,5f,-55f,23f,-15f,7f,-6f,dark)
        if (q>0) for (i in 0..2) line(c,-28f+i*8f,-16f,-20f+i*8f,-33f,1.8f,ivory)
        val oar = 31f+sin(phase)*12f
        line(c,17f,-23f,oar,15f,2.6f,tan)
        oval(c,oar,15f,3f,6f,ivory)
        if (q>0) oval(c,oar,19f,10f,1.4f,0x83BAE8EC.toInt())
        c.restore()
    }
    /** Road shoulders join cardinal neighbours. Solar halo is additive-looking low alpha. */
    fun terrain(c: Canvas,w: VillageWorks,t: Tile,x: Float,y: Float,tile: Float) {
        val f = w.at(t)
        if (f==null && t.type!=TileType.ROAD) return
        if (!start(c,x,y,tile,t.height,1f,0f)) return
        if (t.type==TileType.ROAD) {
            for (i in 0..3) {
                val a = if (i==0) -1 else if (i==1) 1 else 0
                val b = if (i==2) -1 else if (i==3) 1 else 0
                if (w.g.tile(t.x+a,t.y+b)?.type!=TileType.ROAD) continue
                line(c,0f,3f,a*50f,b*50f+3f,42f,0x6845261D)
                line(c,0f,0f,a*50f,b*50f,39f,0xFFBA915F.toInt())
                if (q>0) line(c,0f,0f,a*50f,b*50f,21f,0xFFE2BD83.toInt())
            }
            oval(c,0f,0f,18f,18f,0xFFDEB67F.toInt())
        }
        when (f) {
            VillageWorks.Job.BRIDGE -> {
                if (!w.bridgeHorizontal(t)) c.rotate(90f)
                line(c,-47f,6f,47f,6f,45f,0x46241910)
                for (i in -4..4) {
                    val a = i*11f
                    line(c,a,-20f,a,20f,10f,if (i%2==0) tan else 0xffa76c3a.toInt())
                }
                for (i in 0..1) {
                    val v = i*40f-20f
                    for (k in -1..1) line(c,k*45f,v,k*45f,v-13f,3f,dark)
                    line(c,-46f,v-13f,46f,v-13f,3f,ivory)
                }
            }
            VillageWorks.Job.SOLAR -> {
                if (d.light<.5f) { oval(c,0f,0f,58f,29f,0x42FFDB64); oval(c,0f,-57f,16f,16f,0x4CFFDF82) }
                line(c,0f,0f,0f,-64f,4f,dark)
                line(c,-11f,-62f,13f,-70f,7f,0xFF336791.toInt())
                oval(c,0f,-56f,7f,5f,ivory)
            }
            VillageWorks.Job.IRRIGATE -> {
                line(c,-42f,38f,42f,38f,7f,dark); line(c,-42f,37f,42f,37f,4f,0xff63c7cf.toInt())
            }
            else -> Unit
        }
        c.restore()
    }
}
