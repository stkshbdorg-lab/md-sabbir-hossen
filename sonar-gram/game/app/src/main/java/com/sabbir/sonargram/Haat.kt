package com.sabbir.sonargram

import kotlin.math.abs
import kotlin.math.max

/** The same dry approaches determine the shop footfall premium and visitor slots.
 * Day visitors are reconstructed from the clock, without gifts, wages or family meals. */
internal object Haat {
    private val names = arrayOf("হালিমা","সাজু","রিনা","কাসেম","সালমা","ফরিদ","বীণা","আলম")
    private val english = arrayOf("Halima","Saju","Rina","Kashem","Salma","Farid","Bina","Alam")
    fun market(g: GameState): Building? = if (g.dayAbs()%7 != 0) null else
        g.buildings.firstOrNull { it.type==BuildingType.MARKET && it.progress>=1f }
    fun today(g: GameState) = market(g)!=null
    fun notice(g: GameState) = if (L10n.isEn(g)) "Sunday haat today! More buyers, double sales capacity and 10% off shop goods."
        else "আজ রবিবারের হাট! বেশি ক্রেতা, দ্বিগুণ বিক্রিসীমা আর দোকানের পণ্যে ১০% ছাড়।"
    fun banner(g: GameState) = when {
        today(g) -> notice(g)
        L10n.isEn(g) -> "Weekly haat on Sundays · Build a market and keep its entrances clear."
        else -> "প্রতি রবিবার হাট বসে। বাজার বানিয়ে আশপাশের পথ খোলা রাখুন।"
    }
    private fun approach(g: GameState,b: Building,i: Int): Tile? {
        val dx=when(i%4){0->-1; 1->b.area.w; else->if(i<4) 0 else b.area.w-1}
        val dy=when(i%4){2->-1; 3->b.area.h; else->if(i<4) 0 else b.area.h-1}
        val t=g.tile(b.x+dx,b.y+dy)
        return if (Land.walkable(g,t)) t else null
    }
    fun footfall(g: GameState): Int {
        val b = market(g) ?: return 0
        var count = 0
        for (i in names.indices) if (approach(g,b,i)!=null) count++
        return count
    }
    fun description(g: GameState,i: Int): String = if (L10n.isEn(g))
        english[i]+if (i%2==0) " · Haat buyer" else " · Haat seller"
        else names[i]+if (i%2==0) " · হাটের ক্রেতা" else " · হাটের বিক্রেতা"

    // Visitors approach from outside the stalls and walk back out before dusk.
    // Stagger arrival, shopping and departure. Never steer toward an unreachable tile.
    fun arrivals(g: GameState) {
        val minute = g.clockSeconds.toInt()
        val first = g.dayAbs()!=g.haatDate || abs(minute-g.haatMinute)>1
        if (minute == g.haatMinute && !first) return
        g.haatMinute = minute; g.haatDate = g.dayAbs()
        if (minute !in 480..999) return
        val b = market(g) ?: return
        for (i in names.indices) {
            if (minute < 480+i*2 || minute >= 960+i*4 || g.guests.any { it.haatSlot==i }) continue
            if (!first && (minute-480-i*2)%17!=0) continue
            val t = approach(g,b,i) ?: continue
            val start = Living.walkableNear(g,t.x+4*(t.x-b.x-b.area.w/2).coerceIn(-1,1),t.y+4*(t.y-b.y-b.area.h/2).coerceIn(-1,1),i) ?: continue
            val path = Simulation.findPath(g,start.first,start.second,t.x,t.y)
            if (path.isEmpty()) continue
            g.guests.add(Guest(start.first+.5f,start.second+.5f,names[i],i*43,GuestKind.TRADER,1,-1).apply {
                id = -30000-i; haatSlot = i; job = "দোকানদার"; activity = Activity.MARKET
                this.path = path; destX=t.x; destY=t.y; wait=15f+i
            })
        }
    }
    fun move(g: GameState,v: Guest,dt: Float) {
        val i = v.haatSlot
        val b = market(g)
        v.umbrella=g.weather.rainIntensity>.25f
        v.scene=when { v.leaving -> Scene.BASKET; v.path.isEmpty() -> Scene.BARGAIN; else -> Scene.WALK_SHOP }
        if (b==null || g.clockSeconds>=1020) { g.guests.remove(v); return }
        if (!v.leaving && g.clockSeconds>=960+i*4) {
            v.leaving = true
            v.path = Simulation.findPath(g,v.x.toInt(),v.y.toInt(),v.tx.toInt(),v.ty.toInt())
        }
        if (v.path.isNotEmpty()) { Simulation.followPath(g,v,dt); return }
        if (v.leaving) { g.guests.remove(v); return }
        v.wait -= dt
        if (v.wait>0) return
        v.wait = 17f + i
        val dx = v.x.toInt()-b.x; val dy = v.y.toInt()-b.y
        val t = approach(g,b,if (max(abs(dx),abs(dy))>1) i else (i+1+g.clockSeconds.toInt()/30)%8) ?: return
        v.path = Simulation.findPath(g,v.x.toInt(),v.y.toInt(),t.x,t.y)
    }
}
