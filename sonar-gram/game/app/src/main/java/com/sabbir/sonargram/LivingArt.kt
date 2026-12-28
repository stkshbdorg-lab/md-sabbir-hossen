package com.sabbir.sonargram

import kotlin.math.*

internal class LivingArt(private val ink: CharInk) {
    private val fabric = intArrayOf(0xd84c37,0x14687b,0xf6b833,0x28754d,0x885698,0x265296,0xcb4067,0xf17838)
    private val dark = 0x302531
    private val white = 0xfff3d5
    private val wood = 0x743a20
    private val skin = 0xbd693c

    private fun basket(x:Float,y:Float,fish:Boolean) = with(ink) {
        oval(x,y,13f,4f,wood)
        for(i in -1..1) {
            val a=x+i*6; val b=y-3+abs(i)*2
            if(fish) {
                oval(a,b,5f,2.7f,0x92d8da); oval(a+3,b,1f,1f,dark)
                segment(a-4,b,a-7,b-3,0x4c929f,2f)
            } else oval(a,b,4.3f,4f,if (i==0) 0xe85932 else 0x89bd46)
        }
        m(x-13,y); bend(x,y+4,x+13,y); l(x+8,y+8); bend(x,y+11,x-8,y+8); fill(0xb66426)
        arc(x-11,y+3,x,y+8,x+11,y+3,gold,1.7f)
        for(i in -2..2) segment(x+i*5,y+1,x+i*3,y+8,0xf3bc58,1f)
    }
    private fun action(v:Villager,a:Float,hand:Float,hy:Float,skinTone:Int) = with(ink) {
        when(v.scene) {
            Scene.BAG -> {
                arc(hand-5,hy+5,hand,hy-6,hand+5,hy+5,wood,2f)
                m(hand-6,hy+4); l(hand+6,hy+4); bend(hand+10,hy+15,hand,hy+15); bend(hand-9,hy+15,hand-6,hy+4); fill(0xe7b446)
                segment(hand-6,hy+8,hand+6,hy+8,0xad5130,2f)
            }
            Scene.BASKET -> {
                basket(0f,-37f,false)
                arc(5f,-9f,17f,-18f,10f,-34f,skinTone,3.4f)
            }
            Scene.DELIVER,Scene.SELL -> basket(hand+2,hy-4,true)
            Scene.BARGAIN -> { oval(hand,hy,2.8f,2.5f,skinTone); segment(hand,hy,hand+4,hy-4,skinTone,1.5f) }
            Scene.CAST,Scene.PULL,Scene.CATCH -> {
                val progress=if(v is Worker) when(v.scene) { Scene.CAST -> v.effort/1.6f; else -> (v.effort-1.6f)/1.7f }
                    else v.sceneTime/2.5f
                val spread=when(v.scene){ Scene.CAST -> unit(progress); Scene.PULL -> 1f-unit(progress); else -> 0f }
                val x=hand+10f+42*spread; val y=if(v.scene==Scene.CATCH) hy+4 else 10f-12*sin(spread*3.14f)
                val r=6+21*spread
                oval(x,y,r,4f+r*.18f,0x91d7ed,90)
                for(i in -2..2) segment(hand,hy,x+i*r*.5f,y+3-abs(i)*2,white,1f,200)
                arc(x-r,y-1,x,y+10,x+r,y-1,0xb5ebff,1.8f)
                if (v.scene==Scene.CATCH) { oval(x,y,5f,2.6f,0x7ccfd5); oval(x+3,y,1f,1f,dark) }
            }
            Scene.PLOUGH -> {
                segment(hand-3,hy-6,hand+8,14f,wood,3f); segment(hand+4,13f,hand+26,10f,wood,3f)
                m(hand+6,12f); l(hand+17,12f); l(hand+11,17f); fill(0xbfd0d1)
                segment(hand-3,16f,hand+9,16f,0x875222,2.4f)
            }
            Scene.SOW -> for (i in 1..5) {
                val f=(time*1.3f+i*.21f)%1f
                oval(hand+f*(10+i*3),hy+f*f*19-f*7,1.4f,1.2f,gold)
            }
            Scene.TEND -> {
                val x = hand+9; val y = hy+10
                segment(hand,hy,x,y,wood,2.4f)
                for (i in -1..1) arc(x+i*3,y+3,x+i*4,y-6,x+i*6,y-9,0x68a753,2f)
            }
            Scene.FIELD_WATER -> {
                oval(hand,hy+3,7f,5f,0x59888a)
                arc(hand-6,hy,hand,hy-8,hand+6,hy,0xb7d6d5,2f)
                segment(hand+4,hy+4,hand+13,hy-1,0x59888a,3f)
                for (i in 1..5) {
                    val f=(time*2f+i*.21f)%1f
                    oval(hand+13+f*10,hy-1+f*f*19,1.3f,1.8f,0x91dbfa)
                }
            }
            Scene.COMPOST -> {
                basket(hand,hy+5,false)
                for (i in 1..5) {
                    val f=(time*1.6f+i*.19f)%1f
                    oval(hand+6+f*(10+i*2),hy+f*f*16-f*8,1.7f,1.2f,wood)
                }
            }
            Scene.NABANNA,Scene.HARVEST -> {
                val x=hand+3; val y=hy+4
                for (i in -2..2) { segment(x,y,x+i*3,y-13,gold,1.2f); oval(x+i*3,y-14,1.6f,4f,gold) }
                if (v.scene==Scene.HARVEST) arc(x-1,y,x+16,y+4,x+13,y-9,0xe0edef,2.6f)
                else segment(x-4,y-6,x+4,y-6,0xc43725,2.6f)
            }
            Scene.BALL,Scene.RUN -> {
                val x=16f+a*6; val y=10f-abs(sin(time*5))*13
                oval(x,15f,7f,2f,dark,80); oval(x,y,5f,5f,white); oval(x+1,y+a,2.4f,2.5f,dark)
            }
            Scene.WATER_POT,Scene.WATER_HOME -> {
                oval(hand,hy+6,7f,7f,0xb7693b); oval(hand-2,hy+5,3f,4f,0xf2aa6a)
                oval(hand,hy,5f,2f,wood); oval(hand,hy,3f,1f,0x79cddb)
            }
            Scene.WASH -> { arc(hand,hy,hand+10,hy+21,hand+20,hy+9,0x6dded9,7f); oval(hand+14,hy+9,3f,2f,white,160) }
            Scene.SUN -> { oval(hand,hy,3f,3f,skinTone); arc(4f,-11f,14f,-6f,hand,hy,skinTone,3.2f) }
            Scene.PASSENGER -> { segment(hand,hy+6,hand,hy,wood,2f); oval(hand,hy+8,8f,5f,0x9c5530); segment(hand,hy+4,hand,hy+12,gold,2f) }
            Scene.TEA -> { oval(hand,hy,4f,5f,white); oval(hand,hy-4,4f,1.4f,wood); arc(hand,hy-7,hand+a*3,hy-11,hand,hy-14,white,1f,126) }
            else -> Unit
        }
    }
    fun person(v: Villager) = with(ink) {
        val child = v.age < 18; val old = v.age >= 62
        val size = if (child) .57f + .018f*v.age.coerceAtLeast(0) else if(old) .92f else 1f
        val dir = if (v.facing<0f) -size else size
        val dress = fabric[v.hue and 7]; val scarf = fabric[(v.hue+2) and 7]
        val state = v.anim; val sleep = state==AnimState.SLEEP
        val walk = if(state==AnimState.WALK) sin(phase(v.phase)) else 0f
        val act = sin(time*3+phase(v.phase))
        val work = state==AnimState.WORK && v.scene!=Scene.CAST && v.scene!=Scene.PULL && v.scene!=Scene.SOW
        val kneel = state==AnimState.PRAY
        val long = (v.hue and 1)==1 && !child && v.job!="ইমাম"
        val shirt = when(v.job) { "চিকিৎসক","ইমাম" -> white; "শিক্ষার্থী"->0x8fd9f2; else->dress }
        val hair = if(old) 0xd9cbb2 else 0x281c25
        val face = mixColor(skin,0xffb36c,noise(v.id)*.6f)
        push(0f,0f,dir,size)
        if(sleep) {
            plane(0x926047,-28f,-2f,22f,1f,30f,-12f,-20f,-15f)
            oval(18f,-8f,10f,6f,white); oval(16f,-10f,7f,6f,hair)
            oval(14f,-9f,6f,5f,face); segment(15f,-10f,17f,-10f,dark,1f)
            m(-24f,-5f); curve(-15f,-12f,-7f,-19f,9f,-13f); l(11f,-4f); bend(-7f,-1f,-24f,-5f); fill(shirt)
            arc(4f,-14f,2f,-9f,6f,-4f,white,2f); pop(); return@with
        }
        val hip = if(kneel) -6f else -16f-abs(walk)*1.6f
        for(i in -1..1 step 2) {
            val foot = if(kneel) -9f else i*(3f+walk*5)
            val lift = if(kneel) -2f else -max(0f,i*walk*4)
            arc(i*3f,hip,foot+2,hip*.5f,foot,lift,if(i<0) wood else face,4f)
            segment(foot-1,lift,foot+3,lift,dark,2.6f)
        }
        val hem = if(long || kneel) -2f else if (child) hip+6f else hip+12f
        m(-6f,hip-3); l(6f,hip-3); l(8f+walk*2,hem); bend(0f,hem+2,-8f+walk*2,hem); fill(if(long) dress else 0x244660)
        if(q>0) segment(-6f+walk*2,hem-2,6f+walk*2,hem-2,if(long) gold else 0x71bcb1,1.5f)
        if (!child && !kneel && q>0) {
            // Pleated sari with a gold border, or a checked lungi.
            for (i in -1..1) segment(i*4f,hip,i*4f+walk*2,hem-1,if(long) dark else 0x91d4c7,1.4f,115)
            if (!long) segment(-7f,hem-5,7f,hem-5,0x65b1aa,1.5f)
        }
        push(0f,hip)
        val tilt = when { work->22+act*14; kneel->18+act*10; old->12f; else->walk*4f }
        c.rotate(tilt)
        val hand = when(v.scene) {
            Scene.BARGAIN,Scene.SOW -> 15f+act*6
            Scene.TEA,Scene.SUN -> 9f
            Scene.NONE -> when(state){ AnimState.WORK -> 12+act*3; AnimState.EAT -> 6f; AnimState.CHAT->13f; else->4-walk*8 }
            else -> 11f+act*3
        }
        val hy = when(v.scene) {
            Scene.TEA,Scene.BARGAIN -> -13f+act*5
            Scene.SUN,Scene.NABANNA,Scene.DELIVER,Scene.SELL,Scene.SOW -> -6f+act*3
            Scene.NONE -> when(state){ AnimState.WORK -> 1+act*5; AnimState.EAT -> -18f; AnimState.CHAT->-11+act*4; else->0f }
            else -> -3f+act*2
        }
        segment(4f,-11f,6+walk*6,-1f,face,4f)
        m(-7f,1f); bend(-5f,-5f,-7f,-12f); bend(0f,-19f,6f,-13f); l(8f,1f); bend(2f,4f,-7f,1f); fill(shirt)
        m(-7f,1f); l(-6f,-12f); bend(-2f,-3f,5f,2f); fill(dark,79)
        if (!child && !long && !kneel) {
            if (v.id%3==0 || v.job=="ইমাম") {
                m(-6f,-2f); l(6f,-2f); l(8f,6f); bend(1f,8f,-8f,6f); fill(shirt)
                segment(2f,-13f,2f,-4f,gold,1.2f)
            } else {
                arc(-6f,-12f,-1f,-17f,6f,-13f,0xee5334,4f)
                segment(-5f,-13f,-8f,1f,0xdf3b2e,4.6f); segment(-10f,-2f,-6f,-1f,white,1.5f)
            }
        }
        if(long || v.job=="মাঝি") { arc(6f,-13f,-2f,-10f,-6f,0f,scarf,4f); segment(5f,-13f,-4f,-4f,white,1f) }
        if(v.job=="চিকিৎসক") arc(-3f,-14f,0f,-1f,4f,-14f,dark,1.3f)
        if(v is Guest || child) { oval(-7f,-8f,4f,7f,wood); segment(-9f,-10f,-5f,-10f,gold,1.5f) }
        if(v.scene==Scene.NONE && work && (v.job=="কৃষক" || v.job=="কামার" || v.job=="ছুতার")) {
            segment(hand-6,hy-11,hand+6,hy+12,wood,2f)
            segment(hand+4,hy+13,hand+10,hy+10,0x829bad,3.5f)
        } else if(v.scene==Scene.NONE && (v.job=="জেলে" || v.job=="মাঝি" || old)) segment(11f,-12f,10f,15f,wood,1.8f)
        arc(-4f,-11f,-4f,hy+3,hand,hy,face,3.8f)
        segment(-4f,-12f,-4f,-7f,shirt,5f)
        if(v.job=="শিক্ষক" || v.job=="শিক্ষার্থী") plane(0x934138,1f,-8f,8f,-10f,10f,-3f,3f,-1f)
        oval(0f,-21f,7f,8f,hair); oval(2f,-20f,5.7f,6.5f,face)
        m(-6f,-18f); curve(-10f,-29f,2f,-32f,8f,-24f); bend(2f,-22f,0f,-24f); l(-4f,-18f); fill(hair)
        if(long) oval(-7f,-21f,3.6f,4.2f,hair)
        oval(5f,-20f,1.05f,1.25f,dark); oval(-3f,-19f,1.6f,2f,face)
        if(q>0) { segment(6f,-18f,8f,-18f,face,1.5f); segment(3f,-16f,5f,-16f,wood,1f) }
        if(v.job=="কৃষক" && !v.umbrella && v.scene!=Scene.BASKET) {
            m(-12f,-24f); bend(-7f,-28f,0f,-33f); l(12f,-25f); bend(1f,-21f,-12f,-24f); fill(0xeab447); trace(wood,1f)
            segment(-8f,-25f,-1f,-30f,white,1.2f)
        } else if(v.job=="ইমাম" || old) {
            m(-7f,-25f); bend(0f,-35f,7f,-25f); bend(0f,-23f,-7f,-25f); fill(white)
            if(!long) { m(0f,-17f); bend(4f,-11f,7f,-17f); bend(5f,-6f,0f,-17f); fill(hair) }
        }
        if (v.scene!=Scene.NONE) action(v,act,hand,hy,face)
        if (v is Worker) {
            // Coloured work badge, visible even at low detail.
            val badge = if (v.unpaid > 0) 0xe34537 else v.role.color
            oval(0f,-39f,8f,8f,dark); oval(0f,-39f,6f,6f,badge)
            segment(-3f,-39f,3f,-39f,dark,2f)
            if (v.unpaid == 0) segment(0f,-42f,0f,-36f,dark,2f)
        }
        if(v.umbrella) {
            segment(7f,0f,4f,-42f,dark,1.6f)
            arc(-4f,-9f,1f,-3f,7f,-7f,face,3f)
            for(i in -2..1) {
                val x = 4f+i*10; val y = -32f+i*i*.8f
                m(4f,-41f); bend(x-1,-40f,x,y); bend(x+4,y-4,x+10,-32f+(i+1)*(i+1)*.8f)
                bend(x+11,-40f,4f,-41f); fill(if(i%2==0) dress else scarf); trace(dark,.8f)
            }
        }
        pop(); pop()
    }
    private val gold = 0xffc44b
    fun beast(a: Animal,wet: Boolean) = with(ink) {
        val duck = a.kind==AnimalKind.DUCK; val goat = a.kind==AnimalKind.GOAT
        val walk = if(a.anim==AnimState.WALK) sin(phase(a.phase)) else 0f
        val sleep = a.anim==AnimState.SLEEP
        val graze = if(a.anim==AnimState.GRAZE) .72f+.26f*sin(time*2+phase(a.phase)) else 0f
        val s = (if(duck) .63f else if(goat) .7f else 1f)*(.88f+.12f*unit(a.ageDays/30f))
        push(0f,if(sleep) 7f else 0f,if(a.facing<0) -s else s,s)
        if(duck) {
            if(wet) {
                arc(-25f,2f,-4f,7f,19f,1f,0xc0f3f0,1.5f,171)
                oval(2f,3f,13f,4f,white,65); c.translate(0f,6f)
            } else if(!sleep) for(i in -1..1 step 2) segment(i*3f,-9f,i*(4+walk*4),0f,0xe26d19,3f)
            val y = if(sleep) -14f else -24+graze*17
            m(-20f,-18f); bend(-9f,-12f,5f,-16f); bend(8f,-30f,13f,y); bend(17f,-1f,-6f,-5f); bend(-16f,-7f,-20f,-18f); fill(white)
            leaf(7f,-10f,-21f,-5f,8f,0xd2c1a3)
            oval(13f,y,6f,6f,if(a.id%2==0) 0x145a48 else white)
            leaf(17f,y+1,11f,2f,4f,0xff981e); oval(15f,y-1,1.4f,1.4f,dark)
        } else {
            val hide = if(goat) 0xd8af7b else if(a.id%2==1) 0xbc6139 else 0xf1d8ac
            val coat = if(goat) dark else 0x743923
            val y = -20f-abs(walk)*1.5f
            if(!sleep) for(i in 0..3) {
                val x = (if(i<2) -13f else 10f)+i%2*5
                val u = x+walk*(if(i==0 || i==3) 4 else -4)
                arc(x,y+3,x-3,-8f,u,0f,if(i%2==0) coat else hide,if(goat) 3f else 4.5f)
                segment(u,-2f,u+1,0f,dark,3.6f)
            }
            val tail = if(goat) -31f else -8f+sin(time*3)*4
            arc(-14f,y-6,-24f,y-10,-22f,tail,coat,2f); leaf(-22f,tail,-4f,4f,4f,dark)
            m(-17f,y+5); curve(-22f,y-14,-9f,y-9,5f,y-10); bend(20f,y-15,18f,y+3)
            curve(12f,y+11,-12f,y+13,-17f,y+5); fill(hide)
            m(-17f,y+4); bend(-20f,y-12,-5f,y-9); bend(1f,y+2,-17f,y+4); fill(coat)
            if(!goat) { oval(7f,y-2,5f,6f,coat); arc(-10f,y+7,0f,y+12,11f,y+6,wood,2f,122) }
            push(12f,y-4); c.rotate(if(sleep) 48f else -18+graze*72)
            segment(0f,2f,10f,-3f,hide,11f)
            oval(12f,-3f,7f,8f,coat); oval(17f,1f,6f,4f,0xe7ae85)
            oval(20f,1f,1.1f,1f,dark); oval(14f,-5f,1.4f,1.3f,white); oval(14f,-5f,.8f,1f,dark)
            leaf(8f,-6f,-8f,-2f,5f,wood); arc(10f,-9f,4f,-13f,if(goat) 1f else 6f,-17f,white,2.4f)
            if(goat) leaf(15f,4f,-3f,8f,4f,dark) else segment(3f,-5f,5f,6f,0xc72e22,2f)
            pop()
        }
        pop()
    }
    fun dinghy(boat: CanalBoat) = with(ink) {
        c.rotate(boat.heading)
        if (boat.sailing) for (sign in -1..1 step 2)
            arc(-8f,sign*11f,-23f,sign*16f,-40f,sign*18f,0xceffff,2f,180)
        m(-31f,0f); bend(-10f,-25f,33f,0f); bend(-10f,25f,-31f,0f)
        fill(0x502519); trace(0xffcd72,3f)
        for (i in -1..1) segment(i*10f,-8f,i*10f,8f,0xc08045,4f)
        if (boat.cargo>0) for (i in 0..1) {
            val cx = i*11f-3f
            oval(cx,0f,5.5f,8f,0xffe7af); segment(cx,-7f,cx,7f,0xbb792a,2f)
        }
        val swing = if (boat.sailing) sin(time*4)*8 else 0f
        segment(-12f,3f,-18f+swing,-20f,0xf4cb85,2.6f)
        oval(-14f,0f,5.5f,6f,0x269678); oval(-14f,0f,4f,4f,skin)
        oval(21f,0f,3.5f,3.5f,raw(0xffea8a)); glow(21f,0f,24f,(light.lamp*220).toInt())
    }
    fun boat(docked: Boolean,flip: Boolean) = with(ink) {
        val bob = sin(time*1.9f)*1.6f
        push(0f,bob,if(flip) -1f else 1f,1f)
        val sail = if(docked) 0xe2b468 else 0xffefbc
        // Broken mirror image attenuates rapidly below the keel.
        for(i in 0..3+q*4) {
            val y = 2f+i*4; val wobble = sin(i*5-time*3)*4
            val w = if(i<3) 46f-i*6 else 27f-i*1.35f
            leaf(wobble-w,y,w*2,1.5f,4.3f,if(i<3) dark else sail,104-i*6)
        }
        for(i in 0..q+1) arc(-69f-i*7,6f+i*4,-13f,2f+i*4,53f-i*6,-6f+i*4,0xd8fffc,1.6f,164-i*27)
        m(-65f,-25f); bend(-15f,-7f,65f,-28f); bend(45f,4f,-8f,0f); bend(-50f,0f,-65f,-25f); fill(0x391e20)
        arc(-58f,-21f,0f,-28f,57f,-25f,0xbb7343,4f)
        m(-64f,-25f); bend(-9f,-5f,65f,-28f); bend(37f,-1f,-12f,-6f); bend(-49f,-5f,-64f,-25f); fill(0x92502a)
        arc(-63f,-25f,2f,-4f,64f,-28f,gold,2.2f)
        arc(-53f,-16f,0f,2f,53f,-18f,0x31232b,2f)
        segment(5f,-17f,2f,-99f,wood,3.2f)
        segment(2f,-96f,58f,-26f,0xf5cf88,1.2f)
        segment(2f,-95f,-54f,-23f,0xf5cf88,1.1f)
        if(!docked) {
            val w = sin(time*2)*3+light.wind*3
            m(1f,-92f); curve(20f,-75f,44f+w,-54f,49f+w,-32f); bend(24f,-36f,-4f,-27f)
            bend(9f,-59f,1f,-92f); fill(sail)
            m(1f,-92f); bend(18f,-59f,12f,-32f); l(-4f,-27f); bend(9f,-64f,1f,-92f); fill(0xe3a356)
            arc(5f,-75f,30f,-52f,36f+w,-34f,0xcc9654,1.3f)
            arc(-3f,-32f,23f,-40f,47f+w,-36f,0xce4928,3f)
        } else segment(7f,-37f,7f,-84f,sail,6f)
        m(2f,-99f); l(25f,-95f+bob); l(3f,-89f); fill(0xcf3321)
        m(-28f,-18f); bend(-25f,-48f,-11f,-42f); bend(0f,-43f,3f,-18f); fill(0xd19b4f)
        for(i in 0..2+q) arc(-26f+i*5,-18f,-22f+i*5,-41f,-12f+i*3,-41f,wood,1.3f)
        oval(-43f,-38f,5f,6f,skin); segment(-48f,-42f,-38f,-43f,0xeb4428,3f)
        segment(-43f,-31f,-40f,-21f,white,10f)
        val a = if(docked) .8f else sin(time*2.5f)
        segment(-54f+a*11,-39f,-31f-a*11,5f,wood,2.6f)
        leaf(-35f-a*9,-3f,9-a*3,14f,6f,0xc18249)
        arc(-44f,-32f,-38f,-26f,-44f+a*6,-25f,skin,3f)
        glow(-11f,-22f,22f,(light.lamp*170).toInt()); pop()
    }
    fun flotsam(f: Floater) = with(ink) {
        if(!f.beached) { c.translate(0f,1.7f*sin(time*2+f.seed%13)); arc(-17f,0f,0f,6f,15f,0f,white,1.1f,134) }
        when(f.kind) {
            FloaterKind.LOG -> { segment(-14f,0f,13f,-7f,wood,8f); segment(-13f,-2f,12f,-9f,0xb27940,2f); oval(13f,-7f,3f,4f,0xf8c97c) }
            FloaterKind.BASKET -> {
                m(-12f,-9f); bend(0f,11f,12f,-9f); fill(0xcb873b); oval(0f,-9f,12f,4f,wood)
                arc(-10f,-8f,0f,-25f,10f,-8f,0xf1b44c,2f)
            }
            FloaterKind.KACHURIPANA -> {
                for(i in -3..3) leaf(0f,0f,i*5f,-16f+abs(i)*4,9f,if(i%2==0) 0x83b931 else 0x327d3e)
                oval(0f,-16f,4f,5f,0xcc93f1)
            }
        }
    }
}
