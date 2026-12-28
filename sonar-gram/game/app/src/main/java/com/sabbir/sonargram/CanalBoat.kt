package com.sabbir.sonargram

import kotlin.math.abs

/** One portable dinghy per village. Cargo stays in the hold, even when a
 * waterway closes and the boat has to be lifted out for a free relaunch. */
class CanalBoat {
    companion object {
        const val PRICE = 450
        const val FEE = 10
        const val LOAD = 5
        private const val W = GameState.W
        private const val N = W*GameState.H
        private val packed = IntArray(0)
    }
    var owned = false; private set
    var payout = 0; private set
    val cargo get() = if (payout>0) LOAD else 0
    internal var route = packed; private set
    var leg = 0; private set
    var progress = 0f; private set
    val sailing get() = route.size>1
    val visible get() = route.isNotEmpty()
    private val from get() = route[leg]
    private val to get() = if (sailing) route[leg+1] else from
    val x get() = if (visible) from%W + .5f + (to%W-from%W)*progress else -1f
    val y get() = if (visible) from/W + .5f + (to/W-from/W)*progress else -1f
    val heading get() = when (to-from) { W -> 90f; -W -> -90f; -1 -> 180f; else -> 0f }
    fun at(tx: Int,ty: Int) = visible && x.toInt()==tx && y.toInt()==ty
    fun freight() = if (cargo>0 && !sailing) 0 else FEE
    fun quote(g: GameState) = if (cargo>0) payout else Economy.currentPrice(g,Good.RICE)*6
    private fun tr(g: GameState,b: String,e: String) = if (L10n.isEn(g)) e else b
    internal fun wet(g: GameState,i: Int): Boolean {
        val type = g.tiles[i/W][i%W].type
        return type==TileType.WATER || type==TileType.POND || g.v12.flowing(g,i)
    }
    private fun port(b: Building?) = b!=null && b.progress>=1f &&
        (b.type==BuildingType.MARKET || b.type==BuildingType.GHAT)
    internal fun landing(g: GameState,i: Int): Boolean {
        val x = i%W; val y = i/W
        return port(g.buildingAt(x-1,y)) || port(g.buildingAt(x+1,y)) ||
            port(g.buildingAt(x,y-1)) || port(g.buildingAt(x,y+1))
    }
    internal fun plan(g: GameState,start: Int): IntArray? {
        val stops = BooleanArray(N); val blocked = BooleanArray(N)
        for (b in g.buildings) {
            b.area.cells(b.x,b.y) { x,y -> if(g.tile(x,y)!=null) blocked[V12.idx(x,y)]=true }
            if (!port(b)) continue
            fun mark(x: Int,y: Int) { if (g.tile(x,y)!=null) stops[V12.idx(x,y)] = true }
            b.area.perimeter(b.x,b.y) { x,y -> mark(x,y) }
        }
        // Raised footbridge decks are fixtures, not water-blocking buildings.
        return waterPath(start,{ !blocked[it] && wet(g,it) },{ it!=start && stops[it] })
    }
    fun error(g: GameState,k: Kit,t: Tile): String? {
        val buy = k==Kit.CANAL_BUY
        val cost = if (buy) PRICE else freight()
        return when {
            buy && owned -> tr(g,"ছোট নৌকা আছে। খালে পণ্য পাঠান।","Already owned. Use Send by canal.")
            !buy && !owned -> tr(g,"আগে ছোট নৌকা কিনুন।","Buy a small boat first.")
            sailing -> tr(g,"ছোট নৌকা পথে আছে। পৌঁছানো পর্যন্ত অপেক্ষা করুন।","Boat in transit. Wait for delivery.")
            !g.v12.flowing(g,V12.idx(t.x,t.y)) || g.buildingAt(t.x,t.y)!=null ->
                tr(g,"নদী বা পুকুরে যুক্ত সচল খালে চাপুন। পলি পরীক্ষা করুন।","Tap a flowing canal connected to a river or pond. Check silt.")
            !buy && cargo==0 && g.rice-Workers.riceReserve(g)<LOAD ->
                tr(g,"খাবার রেখে আরও ৫ একক ধান চাই।","Need 5 rice above the food reserve.")
            g.taka<cost && g.works.wallet.balance()<cost.toBigInteger() ->
                tr(g,"নৌকার জন্য "+bn(cost)+" টাকা লাগবে, আছে "+bn(g.taka)+"।","Need ৳$cost, have ৳${g.taka}.")
            else -> null
        }
    }
    // Called under the catalog's lock, after checking the quote again.
    internal fun dispatch(g: GameState,k: Kit,t: Tile,trip: IntArray?): VillageWorks.Result {
        val start = V12.idx(t.x,t.y)
        val buy = k==Kit.CANAL_BUY
        val path = if (buy) intArrayOf(start) else checkNotNull(trip)
        g.works.wallet.settle()
        g.taka -= if (buy) PRICE else freight()
        if (!buy && cargo==0) {
            payout = quote(g)
            Economy.addStock(g,Good.RICE,-LOAD)
        }
        owned = true; route = path; leg = 0; progress = 0f
        return VillageWorks.Result(true,if (buy) tr(g,"ছোট নৌকা কেনা হয়েছে। পানি থেকে খালে পণ্য পাঠান।",
            "Small boat bought. Choose Send by canal under Water.") else
            tr(g,"৫ ধান রওনা হয়েছে। পৌঁছালে "+bn(payout)+" টাকা।","5 rice shipped. Receive ৳$payout on delivery."))
    }
    private fun pack(g: GameState) {
        route = packed; leg = 0; progress = 0f
        if (cargo>0) Simulation.say(g,tr(g,"জলপথ বন্ধ। ৫ ধান নিরাপদ। সচল খালে বিনা খরচে আবার পাঠান।",
            "Route closed. 5 rice secured. Relaunch on a flowing canal for free."))
    }
    // Also called synchronously on canal removal, including while paused.
    fun checkRoute(g: GameState) {
        if (!visible) return
        for (j in leg..route.lastIndex) {
            val i = route[j]
            if (!wet(g,i) || g.buildingAt(i%W,i/W)!=null) return pack(g)
        }
        if (sailing && !landing(g,route.last())) pack(g)
    }
    fun advance(g: GameState,dt: Float) {
        if (!visible) return
        if (!wet(g,from)) return pack(g)
        if (!sailing) return
        progress += dt * 1.15f
        while (true) {
            if (!wet(g,to)) return pack(g)
            if (progress<1f) return
            progress -= 1f; leg++
            if (leg==route.lastIndex) {
                if (!landing(g,from)) return pack(g)
                val income = payout
                route = intArrayOf(from); leg = 0; progress = 0f; payout = 0
                g.voyages.record(g,-2,true,"gRICE="+LOAD,FEE,income)
                g.works.wallet.credit(income)
                g.economy.businessIncomeMonth += income
                Simulation.say(g,tr(g,"ছোট নৌকায় ৫ ধান বিক্রি হয়েছে। +"+bn(income)+" টাকা।",
                    "Small boat delivered 5 rice. +৳$income."))
                return
            }
        }
    }
    internal fun restore(g: GameState,path: IntArray,index: Int,fraction: Float,income: Int) {
        require(path.size<=N && index in 0..maxOf(0,path.size-2) && fraction>=0f && fraction<1f)
        require(income==0 || income>0 && income%6==0 && RemoteConfig.validRiceQuote(income/6))
        require(if (path.size>1) income>0 else fraction==0f && (path.isEmpty() || income==0))
        val seen = BooleanArray(N)
        for (j in path.indices) {
            val i = path[j]; require(i in 0 until N && !seen[i]); seen[i] = true
            if (j>0) require(abs(i%W-path[j-1]%W)+abs(i/W-path[j-1]/W)==1)
        }
        owned = true; route = path; leg = index; progress = fraction; payout = income
        checkRoute(g)
    }
}
