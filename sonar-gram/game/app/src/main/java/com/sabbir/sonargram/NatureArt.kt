package com.sabbir.sonargram

import kotlin.math.*

internal class NatureArt(private val ink: CharInk) {
    private val green = 0x327039
    private val shade = 0x174739
    private val yellow = 0xbad94c
    private val bark = 0x774021
    private val lightBark = 0xbb8143

    fun tree(t: Tile, species: V12Tree? = null) = with(ink) {
        val seed = t.treeSeed and 0x7fffffff
        val type = when (species) {
            V12Tree.COCONUT,V12Tree.BETEL,V12Tree.TAL -> 0
            V12Tree.JACKFRUIT,V12Tree.HIJOL -> 3
            V12Tree.BAMBOO -> 2
            null -> seed%4
            else -> 1
        }
        val size = (.31f+unit(t.treeGrowth,1f)*.69f)*(.86f+noise(seed)*.25f)
        val fruit = unit(t.fruit)*unit(t.treeGrowth,1f)
        val sway = (1.7f+light.breeze*3.8f)*sin(time*1.65f+seed%47)+light.wind*4f
        push(0f,0f,size)
        if (species == V12Tree.BAMBOO) {
            for (j in -2..2) {
                val dx = 11*j + sway; val dy = -90f + j*j*6
                arc(j*4f,0f,j*5f,-55f,dx,dy,shade,5f)
                arc(j*4f-1,0f,j*5f-1,-55f,dx-1,dy,0x8eaa44,2f)
                for (k in 1..5) {
                    val dir = if (k%2==0) -1 else 1
                    leaf(dx*k/5,dy*k/5,dir*23f,-10f,6f,green)
                }
            }
            pop(); return@with
        }
        val h = when(type){0->92f; 1->63f; 2->44f; else->78f}
        val lean = (noise(seed+65)-.5f)*21f+sway
        val r = if(type==2) 8f else 6f
        m(-r*1.6f,1f); curve(2f,-9f,-11f,-h*.64f,lean-3,-h)
        l(lean+4,-h); curve(-3f,-h*.5f,7f,-9f,r*1.6f,-1f); bend(-2f,-4f,-r*1.6f,1f)
        fill(if(type==2) 0x69933b else bark)
        arc(-4f,-5f,-10f,-h*.66f,lean-1,-h,if(type==2) yellow else lightBark,3f)
        if(type==0 && q>0) for(i in 1..10) {
            val a = i/11f; val u = lean*a*a-6*a*(1-a)
            segment(u-4,-h*a,u+2,-h*a+2,0x44291b,1.7f,140)
        }
        if (type==0 || type==2) {
            push(lean,-h)
            val banana = type==2
            for(i in 0..6) {
                val d = if(i%2==0) 1f else -1f
                val dx = d*(23f+noise(seed+i)*24)+sway*.4f
                val dy = (i-3)*10f+sin(time*2+i)*light.breeze*4
                val col = when(i%3){0->0x478b36; 1->0x7ab835; else->0x216039}
                val w = if(banana) 25f else 14f
                m(0f,0f); bend(dx*.61f,dy*.4f-27-w,dx,dy)
                bend(dx*.55f,dy*.4f-27+w,0f,0f); fill(col)
                arc(0f,0f,dx*.6f,dy*.4f-27,dx,dy,yellow,1.3f,169)
                if(q>0) for(j in 2..(if(q==1) 4 else 7)) {
                    val a = j/9f; val x = dx*a; val y = dy*a-52*a*(1-a)
                    leaf(x,y,d*6,if(banana) 6f else 11f,if(banana) 4f else 3f,col)
                }
            }
            if(fruit>.1f) for(i in 0..(fruit*7).toInt()) {
                val x = i%3*4f-5; val y = 4f+i/3*5
                if(banana) arc(x,y,x+2,y+7,x+7,y+3,0xffcc34,3f)
                else oval(x,y,4.1f,5f,if(i%2==0) 0x97632a else 0xb09e39)
            }
            pop()
        } else {
            val jack = type==3
            if(!tiny) for(i in -1..1 step 2) arc(-1f,-24f,lean*.6f,-h*.7f,lean+i*26,-h+3,bark,5f)
            push(lean,-h)
            val base = if (species == V12Tree.KRISHNACHURA && light.month in 0..2) 0xc64124 else if (species == V12Tree.SHIMUL && light.month in 10..11) 0xb83823 else if(jack) 0x33834c else if(light.month in 7..9) 0x739635 else 0x4d922f
            val n = if(tiny) 2 else 4+q*2
            for(i in 0 until n) {
                val x = if(i==n-1) 0f else (if(i%2==0) -1f else 1f)*(17+noise(seed+i)*10)
                val y = 15f-i*30f/n + if(i==n-1) -7 else 0
                crown(x,y,if(i==n-1) 29f else 22f,seed+i,base)
            }
            if(fruit>.1f) for(i in 0..(fruit*9).toInt()) {
                val x = noise(seed+i+23)*65-32; val y = noise(seed+i+95)*35-13
                oval(x,y,if(jack) 4f else 2.9f,if(jack) 7f else 4f,if(jack) 0xa1b22c else 0xff9823)
                segment(x-1,y-1,x,y-3,0xffdc59,1.6f)
            }
            pop()
        }
        pop()
    }
    private fun crown(x: Float,y: Float,r: Float,seed: Int,base: Int) = with(ink) {
        push(x,y,r/24)
        m(-22f,4f); curve(-33f,-3f,-23f,-18f,-14f,-16f); curve(-9f,-26f,9f,-25f,13f,-16f)
        curve(25f,-17f,31f,2f,21f,6f); curve(23f,18f,8f,21f,2f,17f); curve(-13f,25f,-26f,16f,-22f,4f); fill(shade)
        m(-23f,4f); curve(-29f,-6f,-22f,-19f,-14f,-16f); bend(-5f,-30f,13f,-16f)
        bend(26f,-14f,19f,0f); bend(13f,9f,4f,5f); bend(-8f,17f,-16f,6f); bend(-20f,9f,-23f,4f); fill(base)
        if(!tiny) {
            m(-22f,-6f); bend(-22f,-17f,-13f,-16f); bend(-5f,-28f,11f,-16f)
            bend(1f,-18f,-2f,-10f); bend(-10f,-12f,-12f,-6f); bend(-16f,-10f,-22f,-6f); fill(mixColor(base,yellow,.6f))
            for(i in 0 until q*5) {
                val u = noise(seed*13+i)*33-17; val v = noise(seed*31+i)*24-13
                leaf(u,v,if(i%2==0) -6f else 6f,4f,4f,if(v<0) yellow else green,149)
            }
        }
        pop()
    }
    fun crops(t: Tile, species: V12Crop? = null) = with(ink) {
        val growth = unit(t.crop)
        val n = if(tiny) 2 else q+3
        val ripe = unit((growth-.55f)*2.5f)
        val rice = t.cropKind==CropKind.RICE
        val tall = species == V12Crop.MAIZE || species == V12Crop.JUTE || species == V12Crop.SUGARCANE
        val veg = t.cropKind==CropKind.VEG && !tall
        val produce = when(species) {
            V12Crop.ONION -> 0xb25789
            V12Crop.POTATO -> 0xba8543
            V12Crop.BANANA -> 0xf3d651
            V12Crop.LENTIL,V12Crop.SESAME -> 0xe7d9af
            else -> 0xcd3725
        }
        val col = if(rice) mixColor(0x7cb62e,0xf6b62f,ripe) else 0x639a28
        val tips = if(rice) mixColor(yellow,0xffda59,ripe) else 0xffce0e
        for(j in 0 until n) for(i in 0 until n) {
            val seed = j*47+i+137*t.x+t.y*41
            val x = -44+(i+.5f)*87/n+noise(seed)*3
            val y = -88+(j+.5f)*85/n+noise(seed+12)*5
            val h = 4+growth*(if(tall) 41 else if(veg) 14 else 26)+noise(seed+5)*5
            val sway = sin(time*2.3f+x*.03f+t.x*3+t.y+y*.02f)*(1+light.breeze*4)+light.wind*3
            val dx = sway*growth
            if(!tiny && q>0) oval(x,y,9f,2.5f,0x342e10,93)
            leaf(x,y,dx-7,-h*.8f,if(veg) 11f else 5f,green)
            leaf(x,y,dx+7,-h*.65f,if(veg) 12f else 5f,col)
            if(tall) {
                segment(x,y,x+dx,y-h,if(species == V12Crop.SUGARCANE) 0x924c35 else 0x789837,3f)
                leaf(x+dx,y-h,11f,-5f,6f,green)
                if (species == V12Crop.MAIZE && ripe>.1f) leaf(x,y-h*.65f,-5f,-12f,8f*ripe,0xf7b626)
            } else if(veg) {
                leaf(x,y,dx-1,-h,10f,0x93cb34)
                if(ripe>.15f) { oval(x+4,y-5,4*ripe,4.8f*ripe,produce); leaf(x+3,y-7,2f,-2f,3f,green) }
            } else {
                arc(x,y,x-2,y-h*.6f,x+dx,y-h,col,2.7f)
                if(q>0) leaf(x,y,dx-6,-h*.97f,3f,if(rice) tips else 0x91c630)
                if(growth>.45f) {
                    if(rice) {
                        arc(x+dx,y-h,x+dx+5,y-h-5,x+dx+8,y-h+ripe*4,tips,3f)
                        if(q>0) leaf(x+dx-3,y-h+2,-4f,6f,3f,tips)
                    } else for(k in -1..1) oval(x+dx+k*3,y-h+abs(k)*3,2f+ripe,2.3f+ripe,tips)
                }
            }
        }
    }
}
