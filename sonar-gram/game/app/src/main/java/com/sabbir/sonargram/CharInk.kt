package com.sabbir.sonargram

import android.graphics.*
import kotlin.math.*

internal fun unit(x: Float, fallback: Float = 0f) = finiteClamp(x, fallback, 0f, 1f)
internal fun phase(x: Float) = finiteClamp(x, 0f, -1e7f, 1e7f)
internal fun noise(seed: Int): Float {
    var z = seed * -1640531527
    z = (z xor (z ushr 16)) * -2048144789
    return ((z xor (z ushr 13)) ushr 8) / 16777216f
}
internal fun mixColor(a: Int,b: Int,t: Float) = TerrainPalette.mixRgb(a,b,unit(t))
internal fun raw(rgb: Int) = rgb or -0x1000000

/** Bitmap and vector colors share a transfer function. All filters are built off the draw path. */
internal class CharLight {
    var daylight = 1f
    var twilight = 0f
    var rain = 0f
    var cloud = 0f
    var wind = 0f
    var breeze = 0f
    var sun = 0f
    var month = 0
    var lamp = 0f
    private val mul = IntArray(33 * 9)
    private val add = IntArray(mul.size)
    private val filters = Array(mul.size) { i ->
        val l = (i / 9) / 32f
        val w = (i % 9) / 8f
        mul[i] = mixColor(mixColor(0x8498ad,0xffffff,l),0xffb172,w*.72f)
        add[i] = mixColor(mixColor(0x040814,0,l),0x190507,w)
        LightingColorFilter(raw(mul[i]),raw(add[i]))
    }
    private var key = 32*9
    val filter get() = filters[key]
    private val keys = IntArray(1024) { -1 }
    private val colors = IntArray(1024)
    fun read(g: GameState) {
        val f = unit(g.dayFraction,.5f)
        daylight = unit((DayNight.daylight(f,g.month)-.38f)/.62f)
        month = g.month.coerceIn(0,11)
        rain = unit(g.rain); cloud = unit(g.weather.cloudCover)
        twilight = DayNight.twilight(f,g.month)*(1f-rain*.8f)
        sun = sin(DayNight.sunAngle(f,g.month)) // সকালে -১ (পূবের রোদ, ছায়া পশ্চিমে), সন্ধ্যায় +১
        lamp = unit((.46f-daylight)*3.5f)
        breeze = unit(g.weather.windSpeed/12f)*finiteClamp(g.weather.gust,1f,.3f,1.8f)
        wind = cos(phase(g.weather.windDirRad))*breeze
        val k = (daylight*(1f-.24f*rain)*32).roundToInt()*9 + (twilight*8).roundToInt()
        if (k != key) { key = k; keys.fill(-1) }
    }
    fun tint(rgb: Int): Int {
        if (rgb < 0) return rgb
        val i = (rgb * -1640531527) ushr 22
        if (keys[i] == rgb) return colors[i]
        val m = mul[key]; val a = add[key]
        val r = min(255, (rgb shr 16)*(m shr 16)/255+(a shr 16))
        val g = min(255, ((rgb shr 8) and 255)*((m shr 8) and 255)/255+((a shr 8) and 255))
        val b = min(255, (rgb and 255)*(m and 255)/255+(a and 255))
        val c = raw((r shl 16) or (g shl 8) or b)
        keys[i] = rgb; colors[i] = c
        return c
    }
}

/** One private brush per render thread. A negative color marks an emissive surface. */
internal class CharInk {
    private var target: Canvas? = null
    val c get() = checkNotNull(target)
    val light = CharLight()
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val path = Path()
    private val box = RectF()
    private val aureole = RadialGradient(0f,0f,1f,raw(0xffbb50),0x00ff971c,Shader.TileMode.CLAMP)
    val river = LinearGradient(0f,0f,0f,1f,raw(0x1a6b96),raw(0x094873),Shader.TileMode.CLAMP)
    val mist = LinearGradient(0f,0f,0f,1f,raw(0xc7e4ed),0x00c7e4ed,Shader.TileMode.CLAMP)
    val sunset = LinearGradient(0f,0f,0f,1f,raw(0xffaa68),0x00ff8454,Shader.TileMode.CLAMP)
    var time = 0f
    var q = 1
    var neutral = false
    var tiny = false
    fun attach(canvas: Canvas?) { target = canvas; reset() }
    fun reset() = resetOpaque()
    fun resetOpaque() {
        paint.shader = null; paint.colorFilter = null; paint.isFilterBitmap = false
        paint.color = -1; paint.alpha = 255; paint.style = Paint.Style.FILL
    }
    private fun brush(color: Int,a: Int,width: Float = 0f): Paint {
        paint.color = if (neutral) raw(color) else light.tint(color)
        paint.alpha = a.coerceIn(0,255)
        if (width > 0f) {
            paint.style = Paint.Style.STROKE; paint.strokeWidth = width
        } else paint.style = Paint.Style.FILL
        return paint
    }
    fun push(x: Float,y: Float,sx: Float = 1f,sy: Float = sx) {
        c.save(); c.translate(x,y)
        if (sx != 1f || sy != 1f) c.scale(sx,sy)
    }
    fun pop() { c.restore() }
    fun m(x: Float,y: Float) { path.rewind(); path.moveTo(x,y) }
    fun l(x: Float,y: Float) = path.lineTo(x,y)
    fun bend(x: Float,y: Float,u: Float,v: Float) = path.quadTo(x,y,u,v)
    fun curve(x: Float,y: Float,u: Float,v: Float,a: Float,b: Float) = path.cubicTo(x,y,u,v,a,b)
    fun fill(color: Int,alpha: Int = 255) {
        path.close(); c.drawPath(path,brush(color,alpha))
    }
    fun trace(color: Int,width: Float,alpha: Int = 255) = c.drawPath(path,brush(color,alpha,width))
    fun segment(x: Float,y: Float,u: Float,v: Float,col: Int,width: Float,a: Int = 255) =
        c.drawLine(x,y,u,v,brush(col,a,width))
    fun arc(x: Float,y: Float,u: Float,v: Float,a: Float,b: Float,col: Int,width: Float,opacity: Int = 255) {
        m(x,y); bend(u,v,a,b); trace(col,width,opacity)
    }
    fun plane(col: Int,x: Float,y: Float,u: Float,v: Float,a: Float,b: Float,d: Float,e: Float,opacity: Int = 255) {
        m(x,y); l(u,v); l(a,b); l(d,e); fill(col,opacity)
    }
    fun oval(x: Float,y: Float,rx: Float,ry: Float,col: Int,a: Int = 255) {
        if (rx <= 0f || ry <= 0f) return
        box.set(x-rx,y-ry,x+rx,y+ry); c.drawOval(box,brush(col,a))
    }
    fun leaf(x: Float,y: Float,dx: Float,dy: Float,w: Float,col: Int,alpha: Int = 255) {
        val s = w / max(.01f,sqrt(dx*dx+dy*dy))
        val u = x+dx*.54f; val v = y+dy*.54f
        m(x,y); bend(u-dy*s,v+dx*s,x+dx,y+dy); bend(u+dy*s*.7f,v-dx*s*.7f,x,y); fill(col,alpha)
    }
    fun glow(x: Float,y: Float,r: Float,a: Int) {
        if (a <= 0 || r <= 0f) return
        push(x,y,r); reset(); paint.shader = aureole; paint.alpha = a.coerceAtMost(255)
        c.drawRect(-1f,-1f,1f,1f,paint); reset(); pop()
    }
    fun wash(shader: Shader,w: Float,h: Float,a: Int,lit: Boolean = false) {
        if (a <= 0) return
        push(0f,0f,w,h); reset(); paint.shader = shader
        if (lit) paint.colorFilter = light.filter
        paint.alpha = a.coerceAtMost(255)
        c.drawRect(0f,0f,1f,1f,paint); reset(); pop()
    }
    fun blit(b: Bitmap,w: Float,h: Float) {
        reset(); paint.isFilterBitmap = true; paint.colorFilter = light.filter
        box.set(0f,0f,w,h); c.drawBitmap(b,null,box,paint); reset()
    }
}
