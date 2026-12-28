package com.sabbir.sonargram

import kotlin.math.*

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path

/** Screen pixels except world coordinates (tiles). One instance per Renderer.
 * 30 fps target, 1–3 ovals/shadow, 0/5/9 reflection strips. No frame allocations. */
class DepthArt {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val pen = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeCap = Paint.Cap.ROUND }
    private val mask = Path()
    private var width = 0f
    private var height = 0f
    private var clock = 0f
    private var sunHeight = 0f
    var sunX = 0f; private set
    var light = 1f; private set
    var quality = 1; private set
    var nightAlpha = 0; private set
    private var reflections = 0
    fun begin(c: Canvas,g: GameState,brightness: Float,time: Float,detail: Int = g.settings.particleQuality) {
        width = c.width.toFloat()
        height = c.height.toFloat()
        quality = detail.coerceIn(0,2)
        light = finiteClamp(brightness,1f,0f,1f)
        nightAlpha = ((1f-light)*64f).roundToInt().coerceIn(0,64)
        val angle = DayNight.sunAngle(g.dayFraction,g.month)
        sunX = sin(angle)
        sunHeight = max(0f,cos(angle))
        clock = finiteClamp(time,0f,0f,1e6f)%628.31854f
        reflections = quality*10
    }
    fun visible(x: Float,y: Float,r: Float) = r.isFinite() && r>0f && r<=8192f &&
        x>=-r && x<=width+r && y>=-r && y<=height+r
    fun scale(elevation: Float) = 1f+.004f*finiteClamp(elevation,0f,-1f,8f)
    fun baseY(y: Float,tile: Float,elevation: Float) = finiteClamp(y,0f,-1e6f,1e6f)-
        finiteClamp(tile,0f,0f,512f)*.014f*finiteClamp(elevation,0f,-1f,8f)
    // Apply only to far scenery/clouds. Input is camera displacement in pixels.
    fun parallax(delta: Float,distance: Float) = -finiteClamp(delta,0f,-1e6f,1e6f)*
        (1f-.68f*finiteClamp(distance,0f,0f,1f))

    fun shadow(c: Canvas,x: Float,y: Float,tile: Float,tall: Float) {
        if (!visible(x,y,tile*3f)) return
        val h = tile*finiteClamp(tall,1f,.1f,2f)
        val dx = -sunX*h*(1f-sunHeight*.7f)*.82f
        val dy = h*(.12f+.17f*(1f-sunHeight))
        paint.color = 0x30221C16
        c.drawOval(x-.39f*tile,y-.095f*tile,x+.39f*tile,y+.065f*tile,paint)
        if (quality==0 || sunHeight<=0f) return
        c.save()
        c.translate(x,y)
        c.rotate(atan2(dy,dx)*57.29578f)
        val len = sqrt(dx*dx+dy*dy)
        paint.alpha = (32f*light).toInt()
        c.drawOval(-.16f*tile,-.19f*tile,len+.15f*tile,.19f*tile,paint)
        if (quality==2) {
            paint.alpha = (16f*light).toInt()
            c.drawOval(-.19f*tile,-.24f*tile,len+.19f*tile,.24f*tile,paint)
        }
        c.restore()
    }
    enum class Shape { TREE, HOUSE, BOAT }
    /** Low-cost mirrored silhouettes, clipped to inset water cells. x,y are the
     * screen anchor corresponding exactly to worldX,worldY before relief. */
    fun reflect(c: Canvas,g: GameState,shape: Shape,x: Float,y: Float,worldX: Float,worldY: Float,
                tile: Float,color: Int) {
        if (reflections<=0 || !visible(x,y,2f*tile) || !worldX.isFinite() || !worldY.isFinite() ||
            worldX<0f || worldX>64f || worldY<0f || worldY>48f) return
        mask.rewind()
        var wet = false
        for (b in worldY.toInt()..worldY.toInt()+2) for (a in worldX.toInt()-1..worldX.toInt()+1) {
            val t = g.tile(a,b) ?: continue
            if (t.type!=TileType.WATER && t.type!=TileType.POND) continue
            val left = x+(a-worldX)*tile
            val top = y+(b-worldY)*tile
            if (top>y+tile || left>x+.65f*tile || left+tile<x-.65f*tile) continue
            mask.addRoundRect(left,top,left+tile,top+tile,.11f*tile,.11f*tile,Path.Direction.CW)
            wet = true
        }
        if (!wet) return
        reflections--
        c.save()
        c.clipPath(mask)
        val strips = if (quality==2) 9 else 5
        val step = tile*(if (shape==Shape.BOAT) .42f else .94f)/strips
        for (i in 0 until strips) {
            val f = (i+.5f)/strips
            val cx = x+tile*.047f*sin(clock*3f+worldX+i*1.68f)
            val r = tile*when (shape) {
                Shape.TREE -> if (f<.27f) .055f else .41f*sqrt(max(0f,1f-7f*(f-.63f)*(f-.63f)))
                Shape.HOUSE -> if (f<.6f) .37f else .49f-(f-.6f)*.76f
                Shape.BOAT -> .59f*(1f-.8f*f)
            }
            val top = y+i*step
            paint.color = if (shape==Shape.HOUSE && f<.55f) 0xFFCAA468.toInt() else color
            paint.alpha = ((1f-.75f*f)*(32f+27f*light)).toInt()
            c.drawRoundRect(cx-r,top,cx+r,top+.82f*step,step*.4f,step*.4f,paint)
        }
        c.restore()
    }
    // Substitute for flat fog, before HUD. No second night tint.
    fun fog(c: Canvas,density: Float) {
        val d = finiteClamp(density,0f,0f,1f)
        if (d==0f || quality==0) return
        val n = quality*12
        paint.color = 0xFFD7E6DE.toInt()
        for (i in 0 until n) {
            val far = 1f-i.toFloat()/n
            paint.alpha = (42f*d*far*far).toInt()
            c.drawRect(0f,height*i/n,width,height*(i+1)/n,paint)
        }
    }
    /** Replace the tree sprite. Bend the crown, keep the root fixed. */
    fun tree(c: Canvas,t: Tile,x: Float,foot: Float,tile: Float,lean: Float) {
        if (!t.tree || !visible(x,foot,2f*tile)) return
        val y = baseY(foot,tile,t.height)
        val s = tile*scale(t.height)*(.34f+.66f*finiteClamp(t.treeGrowth,1f,0f,1f))
        val bend = finiteClamp(lean,0f,-.6f,.6f)*s
        shadow(c,x,y,s,1.24f)
        val a = x+bend*.64f
        val b = y-s*.78f
        pen.color = 0xff633f24.toInt()
        pen.strokeWidth = .11f*s
        c.drawLine(x,y,a,b,pen)
        pen.color = 0xffb88849.toInt()
        pen.strokeWidth = .028f*s
        c.drawLine(x+sunX*.035f*s,y,a,b,pen)
        val lobes = 4+quality*2
        for (i in 0 until lobes) {
            val phase = i*2.4f+(t.treeSeed and 15)*.4f
            val u = x+bend+cos(phase)*.22f*s
            val v = b+sin(phase)*.19f*s-.14f*s
            val r = s*(.22f+.035f*(i%3))
            paint.color = if (i%2==0) 0xff215537.toInt() else 0xff2a6938.toInt()
            c.drawOval(u-r,v-r,u+r,v+r,paint)
            paint.color = if (i%2==0) 0xff639837.toInt() else 0xff8bb443.toInt()
            paint.alpha = (100+135*light).toInt()
            c.drawCircle(u+sunX*r*.24f,v-r*.3f,r*.72f,paint)
            if (quality>0 && i<finiteClamp(t.fruit,0f,0f,1f)*lobes) {
                paint.color = 0xfff6a338.toInt()
                c.drawCircle(u,v+r*.45f,.046f*s,paint)
            }
        }
    }
    /** Grass tufts or crop tips. Call after cached soil, once per visible tile. */
    fun stems(c: Canvas,t: Tile,x: Float,y: Float,tile: Float,lean: Float) {
        if (quality==0 || !visible(x,y,tile*2f)) return
        val farm = t.type==TileType.FARM && t.crop.isFinite() && t.crop>=0f
        if (!farm && (t.type!=TileType.GRASS || (t.x+t.y*3)%4!=0)) return
        val growth = if (farm) finiteClamp(t.crop,0f,0f,1f) else .15f
        val height = tile*(.12f+growth*.26f)
        val dx = height*finiteClamp(lean,0f,-.6f,.6f)
        val n = if (farm) quality*3 else 2
        for (i in 0 until n) {
            val u = x+tile*(.2f+.6f*i/(n-1))
            val v = y+tile*(.65f+.14f*(i%2))
            val end = u+dx+tile*(i%3-1)*.041f
            pen.color = if (growth>.8f) 0xffa98929.toInt() else 0xff406829.toInt()
            pen.strokeWidth = .028f*tile
            c.drawLine(u,v,end,v-height,pen)
            if (farm && growth>.48f) {
                paint.color = when (t.cropKind) {
                    CropKind.MUSTARD -> 0xffffda34.toInt()
                    CropKind.RICE -> if (growth>.8f) 0xfff1c852.toInt() else 0xffb9cf53.toInt()
                    CropKind.VEG -> 0xff86bf43.toInt()
                }
                val r = tile*(if (t.cropKind==CropKind.VEG) .075f else .037f)
                c.drawOval(end-r,v-height-r*1.6f,end+r,v-height+r,paint)
            }
        }
    }
    /** Transparent moving highlights only. Preserve the underlying terrain palette. */
    fun ripples(c: Canvas,t: Tile,x: Float,y: Float,tile: Float) {
        if (quality==0 || !visible(x,y,tile*2f)) return
        val pond = t.type==TileType.POND
        if (!pond && t.type!=TileType.WATER) return
        val seed = t.x*13+t.y*7
        if (quality==1 && seed and 1==0) return
        val phase = clock*(if (pond) 1f else 2f)+seed*1.31f
        pen.strokeWidth = tile*.021f
        pen.color = if (pond) 0xffa5f8c5.toInt() else 0xffbbebff.toInt()
        for (i in 0 until quality) {
            val px = x+(.5f+.18f*sin(phase+i))*tile
            val py = y+(.33f+i*.32f+.05f*sin(phase))*tile
            pen.alpha = (19f+light*(30f+20f*cos(phase+i))).toInt()
            c.drawLine(px-tile*.14f,py,px+tile*.11f,py-tile*.019f,pen)
        }
    }
    /** Camera origin is the screen position of world (0,0), in pixels. */
    fun particles(c: Canvas,w: WeatherPhysics,originX: Float,originY: Float,tile: Float) {
        if (!tile.isFinite() || tile<=0f || tile>512f) return
        var remaining = 45+quality*75
        for (i in 0 until w.size) {
            val p = w[i]
            if (p.alpha<=0f) continue
            val x = originX+p.x*tile
            val y = originY+(p.y-p.z)*tile
            if (!visible(x,y,tile)) continue
            val r = p.radius*tile
            when (p.kind) {
                WeatherPhysics.Kind.DROP -> {
                    pen.color = 0x8fc8e7ff.toInt()
                    pen.strokeWidth = tile*.022f
                    c.drawLine(x,y,x-p.vx*.028f*tile,y-(p.vy-p.vz)*.028f*tile,pen)
                }
                WeatherPhysics.Kind.SPLASH -> {
                    pen.color = 0xffd5f6ff.toInt()
                    pen.alpha = (140f*p.alpha).toInt()
                    pen.strokeWidth = tile*.02f
                    c.drawLine(x-r,y-r*.52f,x,y,pen)
                    c.drawLine(x,y,x+r,y-r*.72f,pen)
                }
                WeatherPhysics.Kind.SMOKE -> {
                    paint.color = 0xffe9e1cc.toInt()
                    paint.alpha = (68f*p.alpha).toInt()
                    c.drawCircle(x,y,r,paint)
                    if (quality==2) c.drawCircle(x+r*.45f,y-r*.5f,r*.66f,paint)
                }
            }
            if (--remaining==0) break
        }
    }
}
