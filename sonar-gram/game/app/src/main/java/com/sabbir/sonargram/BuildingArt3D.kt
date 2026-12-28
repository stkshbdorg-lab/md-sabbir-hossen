package com.sabbir.sonargram

import kotlin.math.*

/** Supply simulation values when available. Level is 1..3, wear and repair are 0..1. */
interface BuildingAppearance {
    fun level(g: GameState,b: Building): Int = g.works.level(b)
    fun wear(g: GameState,b: Building): Float = unit(g.works.age(b)/600f + .4f*unit(g.tile(b.x,b.y)?.erosion ?: 0f))
    fun repair(g: GameState,b: Building): Float = g.works.repairFinish(b)
    fun open(g: GameState,b: Building): Boolean = !DayNight.isNight(g.dayFraction,g.month) && unit(g.rain) < .85f
}

/** Front facade recedes 1 unit per 10 toward the left. Far gable recedes 14 units. */
internal class BuildingArt3D(private val ink: CharInk,private val style: BuildingAppearance) {
    private var tier = 1
    private var age = 0f
    private var patch = 0f
    private var seed = 0
    private var open = false
    private val walls = intArrayOf(0xd6a35d,0xe3b877,0xcfa06b,0xeac68c,0xdfc493,0xffe3ad)
    private val trims = intArrayOf(0x316975,0x7a4a2b,0x2e6b4f)
    private val tileRoofs = intArrayOf(0xbc5141,0x9c4a3a,0x647888)
    private val tinRoofs = intArrayOf(0x548caf,0x468778,0x8a6b4a,0x496281)
    private val wood = 0x643c2b
    private val inkBlue = 0x192f39
    private val chalk = 0xffedbc
    private val gold = 0xfcc250
    private var lamp = 0f
    private var h = 42f
    private var lightSide = 0f
    private val glass get() = raw(mixColor(ink.light.tint(inkBlue),0xffce67,lamp))

    fun draw(g: GameState,b: Building) = with(ink) {
        if (b.type == BuildingType.ROAD) return@with
        seed = b.seed xor (37*b.x+131*b.y)
        tier = style.level(g,b).coerceIn(1,3)
        patch = unit(style.repair(g,b)); age = unit(style.wear(g,b))*(1f-patch)
        open = style.open(g,b)
        lamp = if (b.type==BuildingType.HOUSE && g.villageDay.lamps) max(.85f,light.lamp) else light.lamp
        lightSide = unit(.28f-light.sun*.48f)
        val s = .88f+.045f*tier
        push(0f,0f,s)
        val p = unit(b.progress)
        h = 34f+4*tier
        when {
            p < 1f -> frame(p)
            b.type == BuildingType.SOLARPLANT -> solarArray()
            b.type == BuildingType.TENT -> tent()
            b.type == BuildingType.EMBANK -> levee(g,b)
            b.type == BuildingType.GHAT -> landing(g,b)
            b.type == BuildingType.TUBEWELL -> pump()
            b.type == BuildingType.PLAYGROUND -> playground()
            else -> dwelling(b.type)
        }
        if (p>=1f && (b.type==BuildingType.HOUSE || b.type==BuildingType.TENT)) {
            if (g.villageDay.crowing) rooster()
            if (g.villageDay.cooking && b.type==BuildingType.HOUSE && q>0) steam(14f,-h-16,noise(seed))
        }
        pop()
    }
    private fun rooster() = with(ink) {
        push(33f,4f,.8f)
        val lift=sin(time*6f)
        oval(0f,0f,12f,3f,inkBlue,82)
        for (i in -1..1 step 2) segment(i*3f,-6f,i*3f,0f,gold,1.5f)
        for(i in 0..2) arc(-4f,-9f,-16f,-26f+i*4,-18f,-11f+i*2,0x1a695c,3f)
        oval(0f,-9f,9f,6f,0xa33e19); oval(-3f,-11f,6f,3f,0xef8d25)
        segment(5f,-10f,8f,-17f-lift*2,gold,6f)
        push(8f,-17f-lift*2)
        oval(0f,-4f,4f,3f,0xe22e21); oval(0f,0f,4f,4f,gold); oval(1f,-1f,1f,1f,inkBlue)
        segment(3f,-1f,8f,-3f-lift,0xe96914,2f); segment(3f,1f,7f,1f,0xe96914,2f)
        if (lift>0) for(i in -1..1) segment(11f,i*4f-1,15f,i*6f-2,chalk,1.5f)
        pop(); pop()
    }
    private fun playground() = with(ink) {
        oval(0f,-24f,49f,27f,0x8e693b); oval(0f,-26f,48f,26f,0x659940)
        plane(0x85af4f,-44f,-12f,19f,-5f,44f,-39f,-20f,-46f)
        oval(0f,-26f,12f,7f,chalk); oval(0f,-26f,10f,5f,0x85af4f)
        segment(-12f,-9f,12f,-42f,chalk,1.4f)
        for(i in -1..1 step 2) {
            val x=i*34f; val y=-26f+i*4
            segment(x-6,y+8,x+13,y+5,inkBlue,4f,80)
            plane(0xcee4dd,x-6,y+8,x+6,y-8,x+6,y-25,x-6,y-9,100)
            for (j in -1..1 step 2) segment(x+j*6,y-j*8,x+j*6,y-j*8-17,chalk,2.8f)
            segment(x-6,y-9,x+6,y-25,chalk,3f)
            if (tier>=2) flag(x+6,y-25,.55f)
            if (tier==3) glow(x,y-18,30f,(lamp*145).toInt())
        }
    }

    private fun solarArray() = with(ink) {
        for (row in tier-1 downTo 0) {
            push(-row*3f,-row*25f)
            for (i in -1..1 step 2) {
                segment(i*30f,0f,i*30f,-23f,0x343940,5f)
                segment(i*30f-1,0f,i*30f-1,-23f,0xbac9ce,1.5f)
            }
            plane(0x374751,-41f,-11f,38f,-4f,38f,-10f,-41f,-17f)
            plane(0xcadbdc,-42f,-15f,38f,-8f,46f,-37f,-34f,-44f)
            plane(0x20497b,-39f,-17f,36f,-10f,43f,-35f,-32f,-42f)
            for (i in 1..5) segment(-39f+i*12.5f,-17f+i*1.16f,-32f+i*12.5f,-42f+i*1.16f,0x95bfdb,1f)
            segment(-35f,-30f,39f,-23f,0x95bfdb,1f)
            plane(0xc0e7ff,-31f,-41f,-2f,-39f,-24f,-16f,-39f,-17f,65)
            pop()
        }
    }

    private fun frame(p: Float) = with(ink) {
        val top = -19f-49*p
        plane(0x99724b,-44f,-5f,19f,2f,45f,-12f,-18f,-19f)
        plane(0xb96240,-37f,-7f,19f,-1f,19f,-5f-32*p,-37f,-11f-32*p)
        for (i in 0..2) {
            val x = i*31f-39f
            segment(x,-3f+x*.1f,x+1f,top+x*.1f,wood,3f)
            segment(x-1f,-4f+x*.1f,x,top+x*.1f,0xd3b562,1.3f)
            if (i<2) segment(x,x*.1f-6f,x+31,top+6f,0xcfab60,2f)
            segment(x-2,top+6,x+3,top+7,inkBlue,2f)
        }
        segment(-44f,top+1,28f,top+8,0xeac47a,3f)
        segment(22f,top+8,43f,top-5,wood,2f)
        segment(43f,top-10,43f,-11f,0xc99a5a,3f)
        if (p>.64f) { segment(23f,top+7,34f,top-14,wood,3f); segment(34f,top-14,45f,top-6,wood,3f) }
    }

    private fun dwelling(t: BuildingType) = with(ink) {
        val mosque = t==BuildingType.MOSQUE
        val school = t==BuildingType.SCHOOL
        val clinic = t==BuildingType.CLINIC
        val grocery = t==BuildingType.GROCERY
        val shop = VillageShops.special(t) || grocery || t==BuildingType.TEASTALL || t==BuildingType.MARKET
        val shed = t==BuildingType.BARN || t==BuildingType.WAREHOUSE
        if (shop) h += 3f
        if (shed) h += 5f
        if (mosque) minaret(36f,-18f,.78f+.10f*tier)
        val wall = when (t) {
            BuildingType.SCHOOL -> if (tier==3) 0xf4c272 else 0xffdf94
            BuildingType.MOSQUE -> 0xfff4cc
            BuildingType.CLINIC -> 0xe4f4e7
            BuildingType.WAREHOUSE -> if (tier==1) 0xb28a60 else 0xb86240
            BuildingType.BARN -> 0xad6840
            BuildingType.BANK -> 0xf6dfac
            else -> walls[(tier-1)*2 + ((seed ushr 3) % 2)]
        }
        val trim = when(t) {
            BuildingType.CLINIC -> 0x158b89
            BuildingType.SCHOOL -> 0xa93c2e
            BuildingType.MOSQUE -> 0x14835c
            else -> if (tier==3) trims[(seed ushr 5) % 3] else wood
        }
        val clay = mixColor(wall,0x755038,age*.26f)
        val side = mixColor(clay,0x24203a,.46f-lightSide*.36f)
        val front = mixColor(clay,0x5d3941,lightSide*.26f)
        // Plinth, side, gable, sun-facing wall, damp course and shadow under eaves.
        plane(0x563c33,-43f,-10f,21f,-4f,21f,3f,-43f,-3f)
        plane(0x382d32,21f,-4f,45f,-19f,45f,-11f,21f,3f)
        plane(side,19f,-2f,43f,-16f,43f,-h-12f,19f,-h+2f)
        if((tier<3 && !mosque) || shed) { m(19f,2f-h); l(34f,-h-25); l(43f,-h-12); fill(side) }
        plane(front,-41f,-8f,19f,-2f,19f,2f-h,-41f,-4f-h)
        plane(trim,-41f,-8f,19f,-2f,19f,-7f,-41f,-13f)
        segment(19f,-4f,43f,-18f,trim,3f)
        if (q>0) {
            if (tier==1 && !mosque && !clinic) {
                for (i in 0..14) {
                    val x = -40f+i*4
                    segment(x,-9f+x*.1f,x,-h+2+x*.1f,wood,1f,94)
                    if (q==2) segment(x+1,-10f+x*.1f,x+1,-h+1+x*.1f,chalk,.8f,95)
                }
                for (i in 1..3) segment(-40f,-7f-i*8,18f,-1f-i*8,wood,1f,94)
            } else if (shed || tier==3) {
                for (i in 0..5) {
                    val y = -10f-i*5
                    segment(-40f,y-4,18f,y+2,wood,.7f,60)
                    for (j in 0..3) {
                        val x = -37f+j*14+(i%2)*6
                        segment(x,y+x*.1f,x,y+x*.1f+4,wood,.8f,48)
                    }
                }
            }
            for (i in 0..5) segment(21f+i*4,-5f-i*2.33f,21f+i*4,-h-i*2.33f,0x302333,1.2f,62)
        }
        plane(inkBlue,-41f,-h-5,19f,-h+1,19f,-h+10,-41f,-h+6,84)
        segment(19f,-3f,19f,-h,trim,2f)
        if (!shed) {
            plane(inkBlue,26f,-14f,37f,-20f,37f,-h-1,26f,-h+5)
            plane(glass,27f,-16f,36f,-21f,36f,-h+1,27f,-h+6)
            segment(31f,-17f,31f,-h+4,trim,1.4f)
            segment(27f,-23f,36f,-28f,trim,1f)
            segment(27f,-18f,30f,-21f,chalk,.7f,145)
            segment(25f,-14f,38f,-21f,trim,2f)
            glow(31f,-25f,17f,(lamp*120).toInt())
        }
        when {
            mosque -> { for (i in 0..2) portal(-30f+19*i,if (i==1) 14f else 11f,trim,true,i==1); dome() }
            shop -> {
                plane(inkBlue,-37f,-14f,15f,-9f,15f,-h+6,-37f,-h+1)
                stall(t,t==BuildingType.MARKET,grocery)
            }
            shed -> barn(t==BuildingType.BARN)
            else -> {
                portal(-12f,13f,trim,clinic || tier==3,true)
                portal(-30f,10f,trim,false,false); portal(6f,10f,trim,false,false)
                plane(0xad916f,-22f,-6f,-4f,-4f,-13f,2f,-32f,0f)
                segment(-29f,-1f,-12f,.7f,chalk,1.5f)
                oval(-8f,-16f,1.2f,1.2f,gold)
                for(i in 0..2) segment(-26f+i*2,-3f-i*2,-9f+i*2,-1f-i*2,wood,.7f,180)
                if (tier>1 || school) {
                    segment(-45f,-2f,-45f,-h+1,trim,2.8f); segment(15f,4f,15f,-h+6,trim,2.8f)
                    for (i in 0..3) segment(-45f+i*4,-2f,-45f+i*4,-10f,trim,1.4f)
                    segment(-46f,-11f,-30f,-9f,trim,2f)
                }
            }
        }
        if (!mosque) {
            val straw = !VillageShops.special(t) && !grocery && tier==1 && t!=BuildingType.BANK && !clinic && !school && t!=BuildingType.WAREHOUSE
            val roof = when(t) {
                BuildingType.CLINIC -> 0x2ba39b
                BuildingType.SCHOOL -> 0xc64c38
                BuildingType.WAREHOUSE -> 0x647888
                BuildingType.BARN -> 0x914337
                BuildingType.FISH_MARKET -> 0x167f9c
                BuildingType.CLOTH_SHOP -> 0x983d8e
                BuildingType.MEAT_SHOP -> 0xa32c2b
                BuildingType.GROCERY -> 0xb84b32
                BuildingType.TEASTALL -> 0x468778
                BuildingType.MARKET -> 0x496281
                else -> if (tier==3) tileRoofs[(seed ushr 7) % 3]
                        else tinRoofs[(seed ushr 7) % 4]
            }
            roof(roof,straw,tier==3 && !shed)
            if(q>0) for(i in 0..9) {
                val x=-39f+6*i
                oval(x,-h+x*.1f,.7f,.6f,chalk,182)
            }
            if (t == BuildingType.BANK) {
                for (x in -36..12 step 16) {
                    segment(x+1f,0f,x+1f,-h+6,0x926d46,6f)
                    segment(x-1f,-2f,x-1f,-h+5,chalk,4f)
                }
                m(-44f,-h+3); l(-12f,-h-18); l(23f,-h+9); fill(0x19574a)
                segment(-44f,-h+3,23f,-h+9,chalk,4f)
                oval(-12f,-h-3,6f,6f,gold)
                segment(-14f,-h-6,-10f,-h,wood,1.7f)
            }
            if (shop) awning(t==BuildingType.MARKET)
            if (school) {
                flag(-25f,-h-32,1f)
                plane(0x174c4d,-27f,-h+1,4f,-h+4,4f,-h+13,-27f,-h+10)
                for (i in 0..4) segment(-23f+5*i,-h+5+i*.45f,-21f+5*i,-h+7+i*.45f,chalk,1.6f)
                if (tier>=2) clock(11f,-h-13)
            }
            if (clinic) {
                segment(-13f,-h-8,-13f,-h-22,chalk,19f)
                segment(-13f,-h-8,-13f,-h-22,0xcd3937,5f)
                segment(-20f,-h-15,-6f,-h-15,0xcd3937,5f)
                if (tier==3) flag(25f,-h-24,.7f)
            }
            if (t==BuildingType.HOUSE && tier==3) {
                plane(0x244563,-19f,-h-26,7f,-h-23,-3f,-h-8,-29f,-h-11)
                for(i in 0..3) segment(-19f+8*i,-h-26+i*.9f,-29f+8*i,-h-11+i*.9f,0x92ceef,1f)
                segment(-24f,-h-19,2f,-h-16,0x94bdd4,1f)
            }
        }
        if (q>0 && !shop && !mosque) pot(12f,2f)
    }

    private fun portal(x: Float,width: Float,trim: Int,arch: Boolean,door: Boolean) = with(ink) {
        val r = width*.5f; val ground = x*.1f
        val y = ground-if (door) 4f else 13f
        val top = ground-h+11
        m(x-r,y); l(x-r,top)
        if (arch) { bend(x-r,top-4,x,top-7); bend(x+r,top-4,x+r,top) } else l(x+r,top+1)
        l(x+r,y+1); fill(glass); trace(trim,2f)
        if (door && !open) {
            plane(wood,x-r,y,x+r,y+1,x+r,top+3,x-r,top+2)
            segment(x,y,x,top+3,0xbd8151,1f)
            oval(x+2,y-9,1f,1.1f,gold)
        } else if (!door) {
            segment(x,y,x,top,trim,1.4f); segment(x-r,y-6,x+r,y-5,trim,1.3f)
            segment(x-r-1,y,x+r+1,y+1,chalk,1.5f)
            if (!arch) {
                val w = if (open) -4f else 3f
                plane(trim,x-r,top,x-r+w,top+2,x-r+w,y-2,x-r,y)
                plane(trim,x+r,top+1,x+r-w,top+3,x+r-w,y-1,x+r,y+1)
            }
        } else if (!arch) plane(wood,x+r,top,x+r+5,top+3,x+r+5,y+4,x+r,y+1)
        if (lamp>0f) {
            glow(x,(top+y)*.5f,width*1.85f,(lamp*148).toInt())
            if (door && open) plane(raw(0xffba43),x-r,y,x+r,y,x+r-4,5f,x-r-13,3f,(lamp*90).toInt())
        }
    }

    private fun roof(hue: Int,straw: Boolean,hip: Boolean) = with(ink) {
        val e = -h+4; val top = e-if(straw) 38 else 34
        val x0 = if (hip) -19f else -33f
        val x1 = if (hip) 24f else 36f
        val base = if (straw) mixColor(0xe6ac43,0x926134,age) else mixColor(hue,0x835e4a,age*.68f)
        val face = mixColor(base,0xffecaf,.13f+.14f*light.sun)
        plane(0x492f2a,-48f,e-5,22f,e+2,22f,e+6,-48f,e-1)
        plane(mixColor(base,inkBlue,.38f),x1,top+3,48f,e-14,47f,e-9,21f,e+6)
        plane(face,-48f,e-5,22f,e+2,x1,top+3,x0,top-4)
        if (!hip) {
            m(25f,e); l(35f,top+9); l(46f,e-13); fill(0x986841)
            segment(31f,e-12,38f,e-16,inkBlue,2f)
        }
        val n = if(q==0) 5 else if(q==1) 11 else 19
        val glint = mixColor(face,0xfff5cc,.45f*(1f-age)+.17f)
        for(i in 0..n) {
            val t = i.toFloat()/n
            val x = x0+(x1-x0)*t; val y = top-4+7*t
            val u = -48+70*t; val v = e-5+7*t
            if(straw) {
                val len = noise(i+seed)*4f
                segment(x,y+2,u,v+len,0x6c3b20,1.5f,102)
                segment(x+1,y+2,u+1,v+len-1,glint,1.7f,195)
            } else {
                segment(x,y,u,v,inkBlue,1.7f,99)
                segment(x+1,y,u+1,v,glint,1f,200)
                if (q>0 && noise(seed+i)<age*.8f) {
                    val f = noise(i+123)*.7f+.2f
                    leaf(x+(u-x)*f,y+(v-y)*f,(u-x)*.14f,5f,3f,0x963f20,194)
                }
            }
        }
        if(straw) for (i in 1..3) {
            val u = x0-i*3.8f; val v = top-4+i*9f
            arc(u,v,u+34,v+7,u+68,v+7,wood,2.5f,130)
            arc(u,v-1,u+34,v+5,u+68,v+6,0xffde83,1f,226)
        }
        if (patch>.05f) {
            plane(if(straw) gold else 0xbed2ce,-6f,top+8,8f,top+10,1f,top+23,-13f,top+21)
            segment(-7f,top+20,-2f,top+10,inkBlue,1f,120)
        }
        segment(x0,top-4,x1,top+3,wood,3.8f); segment(x0,top-5,x1,top+2,glint,2.1f)
        segment(x1,top+3,48f,e-13,glint,2.4f); segment(22f,e+2,x1,top+3,glint,2.6f)
        if(!straw) segment(-48f,e-5,22f,e+2,chalk,1.5f)
    }
    private fun pot(x: Float,y: Float) = with(ink) {
        oval(x,y,6f,2f,inkBlue,90)
        plane(0xb94f2c,x-5,y-7,x+5,y-7,x+3,y,x-3,y)
        segment(x-5,y-7,x+5,y-7,0xffad65,2f)
        for(i in -2..2) leaf(x,y-7,i*4f,-10f+abs(i)*3,4f,if(i<0) 0x86b72e else 0x286443)
    }
    private fun flag(x: Float,y: Float,s: Float) = with(ink) {
        push(x,y,s); segment(0f,0f,0f,-26f,wood,1.7f)
        val w = sin(time*3+seed%7)*(1+light.breeze*2)
        m(0f,-25f); curve(10f,-30f,14f,-20f,25f,-25+w); l(24f,-12+w)
        curve(16f,-8f,9f,-16f,0f,-12f); fill(0x00674d)
        oval(11f,-19f,4.7f,4.5f,0xf43243); pop()
    }
    private fun clock(x: Float,y: Float) = with(ink) {
        oval(x,y,9f,10f,wood); oval(x,y,7f,8f,chalk)
        segment(x,y,x-1,y-5,inkBlue,1.5f); segment(x,y,x+4,y+1,inkBlue,1.5f)
    }
    private fun minaret(x: Float,y: Float,s: Float) = with(ink) {
        push(x,y,s)
        plane(0xffedbe,-8f,0f,7f,0f,5f,-76f,-5f,-76f)
        plane(0xc29c75,1f,0f,7f,0f,5f,-76f,1f,-76f)
        for (i in 0..1) {
            val a = -51f-22*i
            oval(0f,a,9f,3.5f,0x116049); segment(-7f,a-2,7f,a-2,0x71cf94,2f)
        }
        segment(-2f,-60f,-2f,-68f,glass,3f)
        m(-7f,-76f); bend(-10f,-83f,0f,-91f); bend(9f,-83f,6f,-76f); fill(0x06765d)
        segment(0f,-90f,0f,-98f,gold,1.6f); oval(0f,-94f,2.4f,2.3f,gold); pop()
    }
    private fun dome() = with(ink) {
        plane(0x148365,-43f,-h-4,20f,-h+3,45f,-h-13,-18f,-h-20)
        segment(-43f,-h-3,20f,-h+4,0x075142,5f); segment(20f,-h+4,44f,-h-12,0x075142,5f)
        if(tier>=2) minaret(-39f,-6f,if(tier==3) 1.08f else .8f)
        push(-3f,-h-9,.78f+tier*.08f)
        oval(0f,0f,26f,7f,0x094b47); oval(0f,-4f,26f,7f,0x65b885)
        m(-24f,-5f); curve(-33f,-29f,-6f,-32f,0f,-44f); curve(6f,-33f,34f,-28f,24f,-5f)
        bend(0f,6f,-24f,-5f); fill(0x168667)
        m(0f,-43f); curve(10f,-28f,19f,-18f,10f,-1f); bend(20f,-2f,24f,-5f)
        curve(32f,-28f,8f,-31f,0f,-43f); fill(0x07504d)
        m(-19f,-9f); bend(-26f,-24f,-2f,-37f); bend(-13f,-22f,-10f,-9f); fill(0x72da91)
        if(q>0) for(i in -2..2) arc(0f,-42f,i*14f,-23f,i*9f,-2f-abs(i),0xddf9ae,1f,108)
        segment(0f,-43f,0f,-53f,gold,2f); oval(0f,-46f,3f,3f,gold)
        m(4f,-61f); curve(-8f,-63f,-10f,-48f,4f,-52f); curve(-3f,-53f,-4f,-59f,4f,-61f); fill(gold)
        pop()
        if(tier==3) minaret(20f,2f,.68f)
    }
    private fun barn(cattle: Boolean) = with(ink) {
        val x = if(cattle) -37f else -29f
        plane(inkBlue,x,-7f,12f,-2f,12f,-h+8,x,-h+4)
        if(cattle) {
            if(q>0) {
                oval(-15f,-19f,10f,12f,0xbf8055); oval(-14f,-14f,8f,5f,0xe8b68b)
                arc(-21f,-28f,-27f,-29f,-27f,-34f,chalk,2.6f)
                arc(-9f,-28f,-4f,-29f,-4f,-34f,chalk,2.6f)
                oval(-19f,-22f,1.4f,1.6f,inkBlue); oval(-10f,-22f,1.4f,1.6f,inkBlue)
            }
            for(i in 0..3) segment(-38f+17*i,-7f+i*1.7f,-38f+17*i,-24f,wood,3f)
            for(i in 0..1) segment(-39f,-10f-7*i,15f,-5f-7*i,0xcf9856,3f)
        } else {
            val r = if(open) 3f else -8f
            plane(wood,x,-7f,r,-4f,r,-h+6,x,-h+4)
            plane(0x8f4b31,r,-4f,12f,-2f,12f,-h+8,r,-h+6,if(open) 0 else 255)
            segment(x,-7f,r,-h+6,0xd0935d,2.5f); segment(r,-4f,x,-h+4,0xd0935d,2.5f)
            segment(-34f,-h+3,15f,-h+8,inkBlue,3f)
        }
        for(i in 0..tier) {
            val a = 30f-i*9; val b = -9f+i*3
            m(a-8,b); bend(a-10,b-6,a-5,b-12); l(a+4,b-12); bend(a+10,b-6,a+7,b); bend(a,b+2,a-8,b)
            fill(if(cattle) 0xe0a645 else 0xdeb47a); trace(wood,1.2f)
            segment(a-4,b-11,a+3,b-11,wood,1.7f)
            if(cattle) for(j in -2..2) segment(a+j*2,b-9,a+j*4,b-17+abs(j),gold,1.6f)
        }
        glow(-14f,-h+9,21f,(lamp*133).toInt())
    }
    private fun stall(t: BuildingType,market: Boolean,grocery: Boolean) = with(ink) {
        if(!open) for(i in 0..6) segment(-37f,-h+3+i*3,15f,-h+8+i*3,0x936544,2.6f)
        plane(0x905030,-44f,-14f,11f,-8f,11f,3f,-44f,-3f)
        plane(0xe3ac67,-44f,-14f,11f,-8f,17f,-13f,-37f,-19f)
        segment(-45f,-14f,12f,-8f,chalk,1.6f)
        for(i in 0..2) {
            val x = -33f+16*i; val y = -16f+1.6f*i
            if(t==BuildingType.FISH_MARKET) {
                oval(x,y,9f,4f,0x356974); oval(x,y-1,8f,3f,0xc7eff9)
                m(x-4,y-5); l(x-10,y-10); l(x-9,y-2); fill(0x469eae)
                oval(x,y-6,6.5f,3.6f,0x438fa9); oval(x,y-5,6f,2f,0xc1e9ea)
                oval(x+4,y-6,1f,1f,inkBlue); segment(x-3,y-8,x+2,y-8,chalk,1f)
            } else if(t==BuildingType.MEAT_SHOP) {
                arc(x,-h+4,x+6,y-12,x-1,y-10,0xb7bdc2,1.7f)
                segment(x+2,y-13,x,y-8,chalk,3f)
                oval(x,y-6,6f,6.8f,0x902e2b); oval(x-1,y-7,5f,5f,0xf26950)
                oval(x-1,y-6,2f,2f,chalk)
            } else if(t==BuildingType.CLOTH_SHOP) {
                val cloth=when(i) { 0->0xdc3663; 1->0x21868e; else->0xa15cd8 }
                m(x-6,y-17); l(x+6,y-16); l(x+7,y+2); bend(x,y+7,x-6,y+1); fill(cloth)
                segment(x-4,y-16,x-3,y+1,inkBlue,3f,85); segment(x-6,y-2,x+6,y,gold,2f)
                segment(x+3,y-15,x+4,y-2,chalk,1.5f,135); oval(x,y-16,6f,2f,chalk)
            } else if(grocery) {
                oval(x,y-5,7f,9f,0xdfaf68)
                oval(x,y-12,7f,3f,wood)
                oval(x,y-13,5.5f,2f,when(i) { 0 -> chalk; 1 -> 0xe66631; else -> gold })
                segment(x-6,y-5,x+6,y-4,0x2d7361,2f)
            } else if(market) {
                oval(x,y,8f,4f,wood)
                val fruit = when(i) { 0->0xed4724; 1->0xffc433; else->0x84ba38 }
                for (j in -2..2) oval(x+j*2.3f,y-4+abs(j),2.9f,3f,fruit)
                if(q>0) segment(x-4,y-5,x,y-6,chalk,1.2f)
            } else if(i==0) {
                arc(x-4,y-6,x,y-21,x+5,y-6,0xb9d0d0,2f)
                oval(x,y-5,7f,6f,0x84a4ac); segment(x+4,y-4,x+11,y-11,0xc5dcd5,3f)
                segment(x-4,y-11,x+4,y-11,chalk,2f)
                for(j in 0..q) steam(x+10,y-12,j*1.9f)
            } else {
                plane(chalk,x-4,y-7,x+4,y-7,x+3,y,x-3,y)
                oval(x,y-7,4f,1.2f,wood); arc(x+4,y-6,x+10,y-4,x+3,y-2,chalk,1.3f)
            }
        }
        segment(-46f,-3f,-46f,-h+4,wood,2.4f); segment(12f,4f,12f,-h+9,wood,2.4f)
        if(!market) { segment(17f,2f,38f,-9f,wood,5f); segment(19f,3f,19f,8f,wood,2f); segment(36f,-6f,36f,0f,wood,2f) }
        glow(-12f,-20f,38f,(lamp*150).toInt())
    }
    private fun steam(x: Float,y: Float,start: Float) = with(ink) {
        val a = (time*.6f+start)%1f
        val u = x+a*light.wind*13+sin(a*9f)*2f
        arc(u,y-a*19,u-5,y-a*19-4,u+1,y-a*19-8,0xfff4d9,1.5f+a*2,(150*(1-a)).toInt())
    }
    private fun awning(market: Boolean) = with(ink) {
        val n = if(market) 9 else 6
        for(i in 0 until n) {
            val d = 65f/n; val x = -41f+d*i; val y = -h+2+i*d*.1f
            val col = if(i%2==0) { if(market) 0xd73729 else 0xe09025 } else chalk
            m(x,y); l(x+d+.4f,y+d*.1f); l(x+d-9,y+10+d*.1f)
            bend(x+d*.5f-9,y+17,x-9,y+10); fill(col)
            segment(x-9,y+10,x+d-9,y+10+d*.1f,wood,1.1f,126)
        }
        if(tier>1) for(i in 0..tier) {
            val x = 31f+i*4
            segment(x,-h,x,-h+11,wood,1f); oval(x,-h+12,2f,4f,gold)
        }
    }
    private fun tent() = with(ink) {
        val a = -49f-tier*6
        val cloth = mixColor(when(tier){1->0xcd9141; 2->0x699e89; else->0x527da3},wood,age*.4f)
        segment(-14f,a,-47f,0f,chalk,1.3f); segment(14f,a-11,47f,-10f,chalk,1.3f)
        m(-15f,a); l(14f,a-11); bend(23f,a*.5f,44f,-17f); l(17f,-2f); bend(-9f,-32f,-15f,a)
        fill(mixColor(cloth,inkBlue,.3f))
        m(-15f,a); bend(-25f,-18f,-42f,-6f); bend(-15f,1f,18f,-2f); bend(-1f,-18f,-15f,a)
        fill(cloth); trace(chalk,1.5f)
        m(-14f,a+10f); bend(-11f,-22f,4f,-3f); l(-28f,-4f); bend(-16f,-19f,-14f,a+10f); fill(if(open) glass else wood)
        m(-14f,a+9); bend(-15f,-22f,-22f,-3f); l(-31f,-4f); fill(chalk)
        if(!open) plane(cloth,-15f,a+9,-13f,a+11,4f,-3f,-20f,-3f)
        for(i in 0..tier) {
            val x = -15f+29f*i/tier; val y = a-11f*i/tier
            arc(x,y,x+13,y+37,x+31,-3f-14f*i/tier,chalk,1.4f)
        }
        for(i in 0..1) segment(-47f+94*i,2f-10*i,-46f+94*i,-5f-10*i,wood,2.7f)
        if(tier>=2) plane(0x62372c,5f,a*.5f,19f,a*.5f-6,27f,-24f,13f,-17f)
        if(tier==3) { flag(14f,a-10,.72f); pot(24f,-3f) }
        glow(-13f,-15f,27f,(lamp*150).toInt())
    }
    private fun pump() = with(ink) {
        val metal = mixColor(if(tier<3) 0x187967 else 0x3477a8,0x96472d,age)
        val base = if(tier==1) 0xb6794e else 0xadafa0
        plane(0x665047,-36f,-15f,12f,1f,41f,-19f,-9f,-33f)
        plane(base,-36f,-20f,12f,-4f,41f,-24f,-9f,-38f)
        oval(4f,-18f,18f,6f,0x568f98,160)
        segment(-11f,-23f,-11f,-65f,inkBlue,12f); segment(-12f,-23f,-12f,-65f,metal,9f)
        segment(-14f,-24f,-14f,-64f,0x98dfae,1.9f)
        for(i in 0..2) segment(-18f,-24f-18*i,-5f,-24f-18*i,metal,5f)
        segment(-8f,-51f,9f,-50f,metal,7f); segment(9f,-50f,9f,-46f,metal,6f)
        segment(-11f,-65f,-10f,-74f,inkBlue,4f)
        val a = if(open) sin(time*3f) else 1f
        arc(-15f,-74f,3f,-77f,28f,-63f-9*a,metal,5f)
        segment(24f,-65f-8*a,32f,-61f-10*a,wood,4f)
        oval(-10f,-73f,2f,2f,chalk)
        if(tier>1) {
            plane(0xb1c6cc,1f,-31f,19f,-31f,16f,-16f,4f,-16f)
            oval(10f,-31f,9f,3f,0x226780); arc(1f,-31f,11f,-44f,19f,-31f,inkBlue,1f)
        }
        if (open) {
            val y = if(tier>1) -31f else -19f
            arc(9f,-43f,10f+a,-37f,11f,y,0xc2f8f8,2.1f,185)
            oval(11f,y,4f+a,1.2f,0xe6fffd,220)
        }
        if(tier==3) { segment(-29f,-23f,-29f,-80f,wood,3f); plane(0x345271,-38f,-83f,-8f,-92f,8f,-84f,-23f,-74f); segment(-31f,-79f,0f,-88f,chalk,1.2f) }
    }
    private fun landing(g: GameState,b: Building) = with(ink) {
        val right = g.tile(b.x+1,b.y)?.type == TileType.WATER
        val left = g.tile(b.x-1,b.y)?.type == TileType.WATER
        val north = !left && !right && g.tile(b.x,b.y-1)?.type==TileType.WATER
        push(0f,-35f,if(left) -1f else 1f,1f)
        val dx = if(left || right) 8f else -3f
        val dy = if(north) -9f else if(left || right) 3f else 8f
        val steps = 8+tier
        val board = mixColor(when(tier){1->0xc28946; 2->0xdf9958; else->0xbac2ba},wood,.42f*age)
        for(i in 0 until steps) {
            val j = if(north) steps-1-i else i
            val x = dx*(j-2); val y = dy*(j-2)
            val u = if(left || right) 7f else 23f
            val v = if(left || right) -15f else 2f
            plane(wood,x-u,y-v+3,x+u,y+v+3,x+u+dx,y+v+dy+3,x-u+dx,y-v+dy+3)
            plane(board,x-u,y-v,x+u,y+v,x+u+dx,y+v+dy,x-u+dx,y-v+dy)
            segment(x-u,y-v,x+u,y+v,wood,1.5f)
            if(q>0) segment(x-u+.4f*dx,y-v+.4f*dy,x+u+.4f*dx,y+v+.4f*dy,chalk,1f,139)
        }
        for(i in 0..2) {
            val t = i*(steps*.5f)-2; val x = dx*t+if(left || right) -7 else 22
            val y = dy*t+if(left || right) 15 else 2
            segment(x,y+4,x,y-22,wood,5f); oval(x,y-22,2.6f,1.6f,chalk)
            if(tier>=2 && i>0) arc(x,y-17,x-dx*steps*.25f,y-10-dy*steps*.25f,x-dx*steps*.5f,y-17-dy*steps*.5f,wood,2f)
            if(i==2) { oval(x,y-25,3f,4f,if(lamp>0) glass else gold); glow(x,y-25,26f,(lamp*180).toInt()) }
        }
        if(tier==3) {
            segment(-17f,0f,-17f,-38f,wood,3f); segment(14f,2f,14f,-36f,wood,3f)
            plane(0x247c86,-25f,-38f,18f,-33f,28f,-48f,-13f,-53f)
            for(i in 0..4) segment(-24f+i*10,-38f+i,-13f+i*10,-53f+i,0x88ccbe,1.3f)
        }
        pop()
    }
    private fun levee(g: GameState,b: Building) = with(ink) {
        val vertical = g.tile(b.x-1,b.y)?.type==TileType.WATER || g.tile(b.x+1,b.y)?.type==TileType.WATER
        push(0f,-38f)
        if(vertical) c.rotate(90f)
        val y = -12f-tier*7
        m(-52f,21f); bend(0f,29f,52f,22f); l(52f,y); bend(0f,y-6,-52f,y); fill(when(tier){1->0xad7342; 2->0x927756; else->0x777c78})
        arc(-51f,y,0f,y-6,51f,y,0x627038,13f); arc(-51f,y-2,0f,y-8,51f,y-2,0xd1b468,8f)
        for(j in 0..tier) for(i in 0..(if(q==0) 4 else 7)) {
            val x = -45f+i*(if(q==0) 21f else 12f)+j%2*5
            val v = 16f-11*j+noise(i+j*13)*3f; val r = if(q==0) 11f else 7f
            m(x-r,v); bend(x-r-1,v-7,x+3,v-6); bend(x+r+2,v-6,x+r,v+3); bend(x,v+7,x-r,v)
            fill(if(tier==3) 0xb2afa2 else 0xcc9a5e); trace(wood,1.1f,164)
        }
        for(i in 0..4) leaf(-41f+20*i,y-6,4f,-10f,4f,0x587431)
        if(tier>1) { for(i in 0..3) segment(-46f+i*30,y,-46f+i*30,y-15,wood,3f); segment(-46f,y-12,44f,y-12,chalk,2.3f) }
        pop()
    }
}
