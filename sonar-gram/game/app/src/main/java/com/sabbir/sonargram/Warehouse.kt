package com.sabbir.sonargram

import java.math.BigDecimal
import java.math.RoundingMode

/** Built once when opening the paused panel. Prices come from the actual seller
 * for each inventory. A shipment already debited is a contract, not saleable stock. */
internal class Warehouse(g: GameState) {
    enum class Source { VILLAGE, CROP, SHOP, STORE, STALL, TRANSIT }
    inner class Row(val source: Source, val product: Enum<*>, val name: String,
              val quantity: BigDecimal, val price: Int, val detail: String) {
        val value = quantity * price.toBigDecimal()
        val qtyText = number(quantity)
        val priceText = number(price.toBigDecimal())
        val valueText = number(value)
    }
    private val en = L10n.isEn(g)
    private fun tr(bn: String,english: String) = if (en) english else bn
    private fun ware(g: GameState,w: Ware) = when (w) {
        Ware.MILK -> tr("দুধ","Milk")
        Ware.EGG -> tr("ডিম","Eggs")
        else -> L10n.goodLabel(g,Good.valueOf(w.name))
    }
    fun number(n: BigDecimal): String {
        val rounded = n.setScale(4,RoundingMode.HALF_UP).stripTrailingZeros()
        val text = (if (rounded.compareTo(n)==0) "" else "≈") + rounded.toPlainString()
        return if (en) text else bnText(text)
    }
    val rows = buildList {
        val docked = g.economy.tradeDockedDays>0
        for (good in Good.entries) {
            val export = if (docked) tr(" · রপ্তানি ৳"," · Export ৳")+L10n.num(g,Economy.exportPrice(g,good)) else ""
            add(Row(Source.VILLAGE,good,L10n.goodLabel(g,good),Economy.stockOf(g,good).toBigDecimal(),
                Economy.currentPrice(g,good),L10n.goodUnit(g,good)+export))
        }
        for (c in V12Crop.entries) add(Row(Source.CROP,c,tr(c.bn,c.en),g.v12.stock(c).toBigDecimal(),
            MarketBrain.quoteV12(g,c),tr("ফসল · ঝুড়ি","Crop · basket")))
        for (item in ShopItem.entries) {
            val imports = if (docked) tr(" · আমদানি ৳"," · Import ৳")+L10n.num(g,Economy.importPrice(g,item)) else ""
            add(Row(Source.SHOP,item,L10n.shopLabel(g,item),g.economy.stock(item).toBigDecimal(),
                Economy.shopPrice(g,item),tr("দোকান","Shop")+imports))
        }
        val chain = g.life.chain
        for (w in Ware.entries) {
            val lot = chain.lots.getValue(w)
            val price = chain.market.price(w)
            val name = ware(g,w)
            add(Row(Source.STORE,w,name,BigDecimal.valueOf(lot.store),price,tr("সরবরাহ · গুদাম","Supply · store")))
            add(Row(Source.STALL,w,name,BigDecimal.valueOf(lot.stall),price,tr("সরবরাহ · স্টল","Supply · stall")))
            add(Row(Source.TRANSIT,w,name,BigDecimal.valueOf(lot.transit),price,tr("সরবরাহ · পথে","Supply · in transit")))
        }
    }
    val total = rows.fold(BigDecimal.ZERO) { sum,r -> sum+r.value }
    val totalText = number(total)
    val tradeLines=g.voyages.lines(g)
    val contracts = buildList {
        val boat = g.canalBoat
        if (boat.cargo>0) add(tr("খালে ধান ","Canal rice ")+L10n.num(g,boat.cargo)+" · ৳"+L10n.num(g,boat.quote(g)))
        if (g.v12.boatDaysLeft>0) add(tr("বাণিজ্য নৌকার পাওনা ৳","Trade boat due ৳")+L10n.num(g,g.v12.boatPendingIncome))
        val trade = g.life.trade
        trade.trip?.let { t ->
            val item = trade.cargo(t.port,t.export,t.local)
            val label = if (t.export) tr("রপ্তানি ","Export ") else tr("আমদানি ","Import ")
            add(label+ware(g,item)+" · "+L10n.num(g,t.qty)+" × ৳"+L10n.num(g,t.price))
        }
    }
}
