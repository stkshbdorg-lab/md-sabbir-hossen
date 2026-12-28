package com.sabbir.sonargram

import com.sabbir.sonargram.BuildingType.*
import com.sabbir.sonargram.Scene.*
import kotlin.math.abs

/** Shared seasonal cues. The renderer reads these flags, never advances the clock. */
internal class VillageDay {
    var hour=0f
    var lamps=false
    var cooking=false
    var crowing=false
    var mist=false
    var nabanna=false
    var planner=0
    fun update(g: GameState) {
        hour=Living.routineHour(g)
        lamps=DayNight.isNight(g.dayFraction,g.month)
        cooking=hour in 5.7f..7.4f || hour in 11.6f..12.6f || hour in 18f..19.5f
        crowing=hour in 5f..5.55f && g.weather.kind!=WeatherKind.STORM
        mist=g.month in 8..9 && hour in 4.6f..8.5f && g.weather.rainIntensity<.25f
        nabanna=g.month==7 && g.day==1 && hour in 14.2f..17.4f && g.rice>=10
        planner=(planner+1)%maxOf(1,g.villagers.size)
    }
}

internal object VillageShops {
    fun special(t: BuildingType)=t==FISH_MARKET || t==MEAT_SHOP || t==CLOTH_SHOP
    fun shop(t: BuildingType)=special(t) || t==MARKET || t==GROCERY || t==TEASTALL
    fun staffed(g: GameState,role: WorkerRole)=g.workers.any { it.role==role && it.unpaid==0 }
    fun rate(g: GameState,b: Building): Int {
        val base=when(b.type) {
            FISH_MARKET -> Economy.currentPrice(g,Good.FISH)+if (staffed(g,WorkerRole.FISH)) 6 else 0
            MEAT_SHOP -> 32+if (staffed(g,WorkerRole.FARM)) 6 else 0
            CLOTH_SHOP -> Economy.shopPrice(g,ShopItem.CLOTH)+22
            else -> return 0
        }
        return base+(g.works.level(b)-1)*g.works.plan(b.type).bonus+Haat.footfall(g)+
            if (staffed(g,WorkerRole.MARKET)) 10 else 0
    }
    fun detail(g: GameState,b: Building): String {
        fun tr(bn:String,en:String)=if (L10n.isEn(g)) en else bn
        val source=when(b.type) {
            FISH_MARKET -> tr("রোজ ১ মাছ বিক্রি, ৪ রাখা হয়। মাছকর্মী +৬।","Sell 1 fish daily above 4. Fish worker +6.")
            CLOTH_SHOP -> tr("রোজ ১ কাপড় বিক্রি, দোকানের দর +২২।","Sell 1 cloth daily at shop price +22.")
            MEAT_SHOP -> tr("গরু বা ছাগল পিছু ১ দোকানে কমিশন। খামারকর্মী +৬।","Consignment fee for one stall per cow or goat. Farm worker +6.")
            else -> return tr("বিকেলে শিশুরা খেলে। বিনোদন +২৬, প্রতি উন্নয়নে +৮।","Afternoon ball games. Recreation +26, +8 per upgrade.")
        }
        val price=L10n.num(g,rate(g,b))
        return source+tr(" বিক্রিতে ৳$price। বাজারকর্মী +১০।"," ৳$price per sale. Market worker +10.")
    }
    fun credit(g:GameState,n:Int) { g.works.wallet.credit(n); g.economy.businessIncomeMonth+=n }
    fun daily(g:GameState) {
        var consignments=g.animals.count { it.kind!=AnimalKind.DUCK }
        for (b in g.buildings) {
            if (b.progress<1f || !special(b.type)) continue
            val income=rate(g,b)
            when (b.type) {
                FISH_MARKET -> if (g.fishStock>4) g.fishStock-- else continue
                MEAT_SHOP -> if (consignments>0) consignments-- else continue
                CLOTH_SHOP -> if (g.economy.stock(ShopItem.CLOTH)>0) g.economy.addStock(ShopItem.CLOTH,-1) else continue
                else -> continue
            }
            credit(g,income)
        }
    }
}

enum class Scene(val bn:String,val en:String) {
    NONE("",""), WALK_SHOP("কেনাকাটায় যাচ্ছে","Going shopping"), BARGAIN("দরদাম করছে","Bargaining"),
    BAG("ব্যাগ হাতে ফিরছে","Carrying a bag home"), BASKET("মাথায় বাজার নিয়ে ফিরছে","Returning with a head basket"),
    SHORE("জলধারে যাচ্ছে","Heading to the bank"), CAST("জাল ফেলছে","Casting a net"), PULL("জাল টানছে","Pulling a net"),
    CATCH("মাছ তুলছে","Landing fish"), DELIVER("মাছের বাজারে যাচ্ছে","Carrying fish to market"), SELL("মাছ বেচছে","Selling fish"),
    FIELD("খেতে যাচ্ছে","Walking to the field"), PLOUGH("লাঙল দিচ্ছে","Ploughing"), SOW("বীজ বুনছে","Sowing"),
    HARVEST("ফসল কাটছে","Reaping"), TEND("আগাছা তুলছে","Weeding"),
    FIELD_WATER("সেচ দিচ্ছে","Watering the field"), COMPOST("সার দিচ্ছে","Spreading compost"),
    RUN("মাঠে দৌড়াচ্ছে","Running on the playground"), BALL("বল খেলছে","Playing ball"),
    WATER_POT("নলকূপে পানি নিচ্ছে","Fetching water"), WATER_HOME("কলসি নিয়ে ফিরছে","Taking water home"),
    WASH("পুকুরপাড়ে কাপড় ধুচ্ছে","Washing at the pond"), SUN("রোদ পোহাচ্ছে","Warming in the sun"),
    PASSENGER("ঘাটে অপেক্ষা করছে","Waiting at the jetty"), NABANNA("নবান্নে নতুন ধান","Nabanna harvest gathering"),
    TEA("চায়ের আড্ডা","Tea stall gathering"), SCHOOL_HOME("স্কুল থেকে ফিরছে","Returning from school")
}

/** Only one resident starts a new excursion per tick. The ordinary timetable
 * owns sleep, school, meals, worship, health and shelter. Jobs reuse its paths. */
internal object VillageScenes {
    private const val W=GameState.W
    private fun finish(v:Villager) {
        v.scene=NONE; v.activityKey=""; v.path.clear(); v.wait=0f; v.sceneTime=0f
    }
    private fun change(v:Villager,s:Scene) { v.scene=s; v.sceneTime=0f }
    private fun home(g:GameState,v:Villager,s:Scene) {
        val target=V12.shelterTile(g,v) ?: return finish(v)
        v.destX=target.first; v.destY=target.second
        v.path=V12.pathHome(g,v.x.toInt(),v.y.toInt(),v.destX,v.destY)
        v.activity=Activity.RETURN_HOME; change(v,s)
    }
    private fun slot(g:GameState,v:Villager,a:Activity): Scene {
        val h=g.villageDay.hour
        if (v.sickDays>0 || v.age<4 || a==Activity.SHELTER || a==Activity.SLEEP || a==Activity.PRAY) return NONE
        if (v.age<18 && v.age>=6 && h in 13f..14f && g.countBuilt(SCHOOL)>0) return SCHOOL_HOME
        if (g.weather.rainIntensity>.45f) return NONE
        if (g.villageDay.nabanna) return Scene.NABANNA
        if (v.age<18) return if (a==Activity.PLAY && h>=15f && g.countBuilt(PLAYGROUND)>0) RUN else NONE
        if (h in 5.71f..6.49f && g.countBuilt(TUBEWELL)>0) return WATER_POT
        if (h in 7.5f..8.45f && v.job!="জেলে") return SHORE
        if (h in 8.5f..9.4f && g.countBuilt(GHAT)>0 && (v.id+g.day)%3==0) return PASSENGER
        if (g.month in 8..9 && h in 9.5f..11f && (v.age>=55 || v.id%3==0) && g.weather.kind==WeatherKind.CLEAR) return SUN
        if (h in 15.1f..17.35f || h in 11.4f..12.35f) return WALK_SHOP
        if (h in 17.4f..18.5f && g.countBuilt(TEASTALL)>0) return TEA
        if (a==Activity.WORK && v.job=="জেলে") return SHORE
        if (a==Activity.WORK && v.job=="কৃষক") return FIELD
        return NONE
    }
    private fun approach(g:GameState,v:Villager,x:Int,y:Int,offset:Int=0):Boolean {
        val dest=Living.walkableNear(g,x,y,v.id+offset) ?: return false
        if ((g.buildingAt(x,y)?.distance(dest.first,dest.second) ?: maxOf(abs(dest.first-x),abs(dest.second-y)))>1) return false
        v.destX=dest.first; v.destY=dest.second
        v.path=Simulation.findPath(g,v.x.toInt(),v.y.toInt(),v.destX,v.destY)
        return v.path.isNotEmpty() || at(v)
    }
    private fun at(v:Villager)=v.x.toInt()==v.destX && v.y.toInt()==v.destY
    private fun target(g:GameState,v:Villager,s:Scene):Boolean {
        if (s==SCHOOL_HOME) { home(g,v,s); return true }
        val wash=s==SHORE && v.job!="জেলে"
        if (s==FIELD || s==SHORE) {
            // Search once, then rank reachable banks. Never steer at the water itself.
            g.routes.search(v.x.toInt(),v.y.toInt())
            var best=Int.MAX_VALUE; var end=-1
            val selling=!wash && s==SHORE && g.countBuilt(FISH_MARKET)>0
            for (row in g.tiles) for (t in row) {
                if (s==FIELD) {
                    if (t.type!=TileType.FARM || !Land.walkable(g,t)) continue
                    val i=t.y*W+t.x; val score=g.routes.distance(i)
                    if (score<best) { best=score; end=i; v.sceneSite=i }
                } else {
                    if (t.type!=TileType.POND && (wash || t.type!=TileType.WATER)) continue
                    if (selling && t.type==TileType.POND && t.fish<1f) continue
                    for (d in 0..3) {
                        val bank=g.tile(t.x+when(d){0->1;1->-1;else->0},t.y+when(d){2->1;3->-1;else->0}) ?: continue
                        val i=bank.y*W+bank.x; val score=g.routes.distance(i)
                        if (score<best && !Land.water(g,bank) && Land.walkable(g,bank)) {
                            best=score; end=i; v.sceneSite=t.y*W+t.x
                        }
                    }
                }
            }
            if (end<0) return false
            v.destX=end%W; v.destY=end/W; g.routes.writePath(end,v.path)
        } else {
            var b:Building?=null
            for (i in g.buildings.indices) {
                val candidate=g.buildings[(i+v.id.coerceAtLeast(0)+g.day)%g.buildings.size]
                if (candidate.progress<1f) continue
                val t=candidate.type
                if (when(s) {
                    WALK_SHOP -> VillageShops.shop(t)
                    RUN -> t==PLAYGROUND
                    WATER_POT -> t==TUBEWELL
                    PASSENGER -> t==GHAT
                    TEA -> t==TEASTALL
                    DELIVER -> t==FISH_MARKET
                    SUN -> t==HOUSE || t==TENT
                    Scene.NABANNA -> t==MARKET || t==HOUSE || t==TENT
                    else -> false
                }) { b=candidate; break }
            }
            if (b==null || !approach(g,v,b.x,b.y)) return false
            v.sceneSite=b.y*W+b.x
        }
        v.activity=when(s) {
            RUN -> Activity.PLAY
            FIELD,SHORE,WATER_POT -> Activity.WORK
            WALK_SHOP,DELIVER -> Activity.MARKET
            else -> Activity.SOCIAL
        }
        v.activityKey="excursion"; change(v,s); return true
    }
    private fun shop(g:GameState,v:Villager) {
        // A real household purchase from the domestic stall when stock and savings allow.
        val f=g.familyOf(v)
        if (f!=null && v.lastPurchase!=g.dayAbs()) for (w in Ware.entries) {
            val lot=g.life.chain.lots.getValue(w); val price=g.life.chain.market.price(w)
            if (lot.stall<1 || f.savings<price) continue
            f.savings-=price; lot.stall-=1; v.lastPurchase=g.dayAbs()
            VillageShops.credit(g,price); break
        }
        home(g,v,if (g.villageDay.hour>=15f) BASKET else BAG)
    }
    private fun landFish(g:GameState,v:Villager,t:Tile) {
        if (v.lastCatch==g.dayAbs() || g.countBuilt(FISH_MARKET)==0) return finish(v)
        if (t.type==TileType.WATER && g.fishStock<1_000_000) g.fishStock++
        else if (t.type==TileType.POND && t.fish>=1f && Simulation.harvestStorageError(g,t)==null &&
            !VillageShops.staffed(g,WorkerRole.FISH)) Simulation.applyTool(g,Tool.HARVEST,t.x,t.y)
        else return finish(v)
        // Stock is debited only on arrival. Interruption leaves caught fish in storage.
        v.lastCatch=g.dayAbs()
        if (!target(g,v,DELIVER)) finish(v)
    }
    fun advance(g:GameState,v:Villager,a:Activity,dt:Float):Boolean {
        val day=g.villageDay; val s=v.scene
        if (s==NONE) {
            if (g.villagers[day.planner]!==v) return false
            val excursion=slot(g,v,a)
            if (excursion==NONE) return false
            val key=(g.dayAbs()*32+excursion.ordinal)*2+if (day.hour>=13) 1 else 0
            if (key==v.sceneSlot) return false
            v.sceneSlot=key
            if (!target(g,v,excursion)) { v.activityKey=""; return false }
        }
        if (a==Activity.SLEEP || a==Activity.SHELTER || a==Activity.PRAY || v.sickDays>0 ||
            (v.scene==BALL || v.scene==RUN) && a!=Activity.PLAY || v.scene==Scene.NABANNA && !day.nabanna) {
            finish(v); return false
        }
        v.umbrella=g.weather.rainIntensity>.25f && v.age>=6 && !V12.insideHome(g,v)
        if (v.scene==FIELD || v.scene==PLOUGH || v.scene==SOW || v.scene==TEND || v.scene==HARVEST) {
            val farm=g.tiles[v.sceneSite/W][v.sceneSite%W]
            if (a!=Activity.WORK || farm.type!=TileType.FARM || !Land.safe(g,farm) || day.nabanna ||
                day.hour in 15.1f..17.35f) { finish(v); return false }
        }
        if (v.path.isNotEmpty()) {
            Simulation.followPath(g,v,if (v.scene==RUN) dt*1.6f else dt)
            return true
        }
        if (!at(v)) { finish(v); return false }
        val x=v.sceneSite%W; val y=v.sceneSite/W
        val b=g.buildingAt(x,y)
        if (v.scene==BALL && b?.type!=PLAYGROUND || v.scene==WATER_POT && b?.type!=TUBEWELL ||
            v.scene==TEA && b?.type!=TEASTALL || v.scene==PASSENGER && b?.type!=GHAT ||
            v.scene==WASH && g.tile(x,y)?.type!=TileType.POND) { finish(v); return false }
        v.sceneTime+=dt
        val time=v.sceneTime
        when(v.scene) {
            WALK_SHOP -> change(v,BARGAIN)
            BARGAIN -> if (time>=4f) {
                if (b!=null && b.progress>=1f && VillageShops.shop(b.type)) shop(g,v) else finish(v)
            }
            BAG,BASKET,WATER_HOME,SCHOOL_HOME -> if (time>=1f) finish(v)
            WATER_POT -> if (time>=4f) home(g,v,WATER_HOME)
            RUN -> change(v,BALL)
            BALL -> if (time>=3f) {
                if (b?.type!=PLAYGROUND || !approach(g,v,x,y,1+(g.clockSeconds.toInt()/3)%7)) finish(v)
                else change(v,RUN)
            }
            SHORE -> { v.facing=if (x<v.destX) -1f else 1f; change(v,if (v.job=="জেলে") CAST else WASH) }
            CAST -> if (time>=2.5f) change(v,PULL)
            PULL -> if (time>=2.5f) change(v,CATCH)
            CATCH -> if (time>=1.6f) landFish(g,v,g.tiles[y][x])
            DELIVER -> if (b?.type==FISH_MARKET && b.progress>=1f && g.fishStock>0) {
                g.fishStock--; VillageShops.credit(g,VillageShops.rate(g,b)); change(v,SELL)
            } else finish(v)
            SELL -> if (time>=4f) finish(v)
            FIELD -> change(v,when { g.tiles[y][x].crop>=1f -> HARVEST; g.tiles[y][x].crop<0 -> PLOUGH; else -> TEND })
            PLOUGH -> if (time>=4f) change(v,SOW)
            SOW,TEND -> when {
                g.tiles[y][x].crop>=1f -> change(v,HARVEST)
                time>=8f && v.scene==SOW -> change(v,TEND)
                time>=180f -> finish(v)
                v.scene==TEND && (time/8).toInt() > ((time-dt)/8).toInt() -> {
                    // A resident already tending this plot can maintain it between hired visits.
                    val plot = g.tiles[y][x]
                    if (plot.crop >= 0 && g.workers.none { it.site == v.sceneSite }) {
                        plot.weeds = (plot.weeds-.05f).coerceAtLeast(0f)
                        if (plot.moisture < .8f) plot.moisture += .04f
                        if (plot.compost < .7f) plot.compost += .04f
                    }
                }
            }
            HARVEST -> if (time>=6f || g.tiles[y][x].crop<1f) finish(v)
            TEA,WASH,SUN,PASSENGER -> if (time>=24f) finish(v)
            else -> Unit
        }
        return true
    }
}
