package com.sabbir.sonargram

import kotlin.math.*

internal class CharWeather(private val ink: CharInk) {
    private val flow = WaterPhysics.Flow()
    private var left = 0f
    private var top = 0f
    private var right = 0f
    private var bottom = 0f
    private var count = 0
    private val particleVisitor: (Particle) -> Unit = { p -> particle(p) }
    private fun wrap(x: Float,span: Float) = x-floor(x/span)*span
    fun current(g: GameState,x: Float,y: Float,w: Float,h: Float) = with(ink) {
        val n = if(tiny) 38 else (w*h*(1+q)).toInt().coerceIn(45,370)
        val a = x+w*.5f; val b = y+h*.5f
        g.waterPhysics.sample(a,b,flow)
        val dx = finiteClamp(flow.x,0f,-3f,3f); val dy = finiteClamp(flow.y,0f,-3f,3f)
        val speed = .24f+unit(g.waterLevel)*.55f
        val vx = if(abs(dx)+abs(dy)<.001f) speed*if(b<24) -1 else 1 else dx
        val vy = if(abs(dx)+abs(dy)<.001f) .06f else dy
        for(i in 0 until n) {
            val u = x-1+wrap(noise(i*77)*(w+2)+time*vx-x,w+2)
            val v = y-.3f+wrap(noise(i*89)*(h+.6f)+time*vy-y,h+.6f)
            val len = 17+noise(i*27)*77
            val z = sin(time*2.3f+i)*3
            val col = if(i%3==0) 0x0b4265 else 0xb7fcf6
            arc(u*100,v*100,u*100+len*.48f,v*100+z-4,u*100+len,v*100+vy*6,col,1.3f+noise(i)*1.8f,76)
            if(q==2 && i%3==1) leaf(u*100+23,v*100+4,len*.42f,1f,2f,0xe3ffff,158)
        }
        // Reflected sky on open river. Drawn before the island.
        if(light.lamp>.1f || light.twilight>.05f) {
            val moon = DayNight.moonPhase(g.day,g.month)
            val brightness = max(light.twilight,light.lamp*(1-abs(moon-.5f)*1.55f))*(1-light.cloud*.7f)
            val color = raw(if(light.twilight>.1f) 0xffba5e else 0xaff4ff)
            for(i in 0..29+q*12) {
                val u = (x+w*.74f)*100+noise(i)*90-45+sin(time*2+i)*9
                val v = (y+noise(i*37)*h)*100
                leaf(u,v,20+noise(i*13)*87,1f,2+noise(i)*3,color,(brightness*156).toInt())
            }
        }
    }
    fun clouds(x: Float,y: Float,w: Float,h: Float) = with(ink) {
        if(light.cloud<.12f || tiny) return@with
        val n = 1+(light.cloud*(3+q)).toInt()
        for(i in 0 until n) {
            val u = x-4+wrap(noise(i+17)*(w+8)-x*.62f+time*(.06f+light.wind*.13f),w+8)
            val v = y-2+wrap(noise(i+7)*(h+4)-y*.69f+time*.027f,h+4)
            push(u*100,v*100,1f+.35f*noise(i))
            m(-240f,0f); curve(-202f,-75f,-123f,-22f,-89f,-68f)
            curve(-49f,-115f,50f,-114f,112f,-43f); curve(224f,-54f,315f,48f,144f,47f)
            curve(116f,78f,-243f,91f,-240f,0f); fill(0x26395b,(light.cloud*33).toInt())
            if(q>0) trace(0x344262,25f,(light.cloud*10).toInt())
            pop()
        }
    }
    fun particles(g: GameState,x: Float,y: Float,w: Float,h: Float) {
        left=x-1; right=x+w+1; top=y-1; bottom=y+h+1; count=0
        g.particles.forEachAlive(particleVisitor)
    }
    private fun particle(p: Particle) = with(ink) {
        if(count>=110+q*170 || !(p.x>=left && p.x<=right && p.y>=top && p.y<=bottom)) return@with
        count++
        val x = p.x*100; val y = p.y*100; val r = finiteClamp(p.size,.06f,.005f,.7f)*100
        val a = unit(p.fade)
        when(p.kind) {
            ParticleKind.RAIN -> segment(x,y,x+phase(p.vx).coerceIn(-6f,6f)*2,y+17,0xceefff,1.1f,(a*174).toInt())
            ParticleKind.LEAF -> leaf(x,y,sin(phase(p.seed)+time)*r*2,r,r,0xeaa935,(a*216).toInt())
            ParticleKind.SPARK -> { leaf(x-r,y,r*2,0f,r*.66f,raw(0xffdd73),(a*255).toInt()); glow(x,y,r*2,(a*156).toInt()) }
            ParticleKind.DUST -> oval(x,y,r,r*.6f,0xeecf8a,(a*78).toInt())
            ParticleKind.SMOKE -> {
                val z = r*(1.2f-a*.67f)
                oval(x,y,z,z*.8f,0xffebc7,(a*81).toInt()); oval(x+z*.5f,y-z*.55f,z*.65f,z*.8f,0xffefe0,(a*58).toInt())
            }
        }
    }
    fun air(g: GameState,w: Float,h: Float,x: Float,y: Float) = with(ink) {
        val fog = g.weather.kind==WeatherKind.FOG || g.villageDay.mist
        val winter = light.month in 8..9
        val opacity = TerrainPalette.NIGHT_OVERLAY_MAX_ALPHA + (light.rain*22).toInt() +
            (light.daylight * (if (fog) 55 else if (winter) 18 else 0)).toInt()
        wash(mist,w,h,opacity)
        wash(sunset,w,h,(light.twilight*56).toInt())
        if(fog) for(i in 0..3+q) {
            val u = wrap(noise(i+3)*w+time*18-x*13,w*2)-w*.5f
            val v = wrap(noise(i+7)*h-y*6,h)
            leaf(u-w*.4f,v,w*1.36f,-h*.08f,h*.16f,raw(0xd3e7e7),8)
        }
        if(light.rain>.02f) {
            val n = ((60+q*103)*light.rain).toInt()
            for(i in 0 until n) {
                val u = wrap(noise(i+3)*w+time*light.wind*185-x*30,w)
                val v = wrap(noise(i+9)*h+time*(426+i%5*42)-y*24,h)
                val len = 10f+noise(i)*23
                segment(u,v,u+light.wind*.45f*len,v+len,raw(0xc3edff),1f+noise(i+4),88)
                if(i%4==0) {
                    val a = wrap(time*2+noise(i+7),1f)
                    val r = 3+a*10; val sx = noise(i+25)*w; val sy = noise(i+48)*h
                    arc(sx-r,sy,sx,sy+4,sx+r,sy,raw(0xd5f7ff),1.5f,((1-a)*168).toInt())
                    if(q>0) segment(sx+3,sy-1,sx+7,sy-5,raw(0xe2fbfc),1.2f,((1-a)*186).toInt())
                }
            }
        }
        reset()
    }
}
