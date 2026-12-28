package com.sabbir.sonargram

import kotlin.math.*

/** Daily close. Six goods × ~65 ops + guest checks, up to six new v4
 * PricePoints/day. Reading a quote never advances the filter. */
object MarketBrain {
    private val goods = Good.values()
    internal fun limit(good: Good,p: Int) = p.coerceIn(ceil(.45*good.basePrice).toInt(),
        floor(2.2*good.basePrice).toInt())
    // withheld = units held out of today's domestic supply, indexed by Good.ordinal in RAM only.
    fun target(g: GameState,good: Good,withheld: Int = 0): Int {
        val total = max(0,Economy.stockOf(g,good))
        val available = total-withheld.coerceIn(0,total)
        val demand = 14f+1.1f*g.population.coerceIn(0,100000)
        val pressure = sqrt(demand/(available+.42f*demand))
        val season = Economy.seasonPriceFactor(good,g.month.coerceIn(0,11))
        val scarcity = if (available<.25f*demand) 1.16f else 1f
        return limit(good,(good.basePrice*season*Economy.demandFactor(g,good)*pressure*scarcity).roundToInt())
    }
    /** v1.2 নতুন ফসলের আজকের দর (V12.daily বসায়)। */
    fun quoteV12(g: GameState,crop: V12Crop): Int = Economy.cropPrice(g,crop)
    fun quote(g: GameState,good: Good): Int = Economy.currentPrice(g,good)

    fun close(g: GameState,withheld: IntArray? = null) {
        for (good in goods) {
            val list = g.economy.priceHistory.getOrPut(good) { mutableListOf() }
            val last = list.lastOrNull()
            if (last?.dayAbs==g.dayAbs()) last.price = limit(good,last.price)
            else {
                val old = limit(good,last?.price ?: good.basePrice)
                val goal = target(g,good,withheld?.getOrNull(good.ordinal) ?: 0)
                val diff = goal-old
                val change = min(max(1,old/7),ceil(abs(diff)*.32).toInt())
                list.add(PricePoint(g.dayAbs(),limit(good,old+diff.sign*change)))
            }
            while (list.size>30) list.removeAt(0)
        }
        g.ricePrice = quote(g,Good.RICE)
        g.vegPrice = quote(g,Good.VEG)
        g.mustardPrice = quote(g,Good.MUSTARD)
        g.fishPrice = quote(g,Good.FISH)
    }
    enum class Deal { ABSENT, LIMIT, BETTER, REFUSED, LEAVING }
    fun haggle(g: GameState,roll: Float): Deal {
        val e = g.economy
        if (e.tradeDockedDays<=0) return Deal.ABSENT
        e.tradeHaggle = e.tradeHaggle.coerceIn(0,2)
        e.tradeFactorPct = e.tradeFactorPct.coerceIn(78,120)
        if (e.tradeHaggle>=2) return Deal.LIMIT
        val chance = .35f+e.reputation.coerceIn(0,100)/200f-.15f*e.tradeHaggle
        e.tradeHaggle++
        val r = finiteClamp(roll,1f,0f,1f)
        if (r<chance) {
            e.tradeFactorPct = max(78,e.tradeFactorPct-6)
            return Deal.BETTER
        }
        if (r>chance+.6f*(1f-chance) && e.tradeDockedDays>1) {
            e.tradeDockedDays = 1
            return Deal.LEAVING
        }
        return Deal.REFUSED
    }
    fun exportPrice(g: GameState,good: Good) = limit(good,
        (quote(g,good)*1.12f*(200-g.economy.tradeFactorPct.coerceIn(78,120))/100f).roundToInt())
    fun importPrice(g: GameState,item: ShopItem) = max(5,
        (item.basePrice*.82f*g.economy.tradeFactorPct.coerceIn(78,120)/100f * (if (Haat.today(g)) .9f else 1f)).roundToInt())
}
