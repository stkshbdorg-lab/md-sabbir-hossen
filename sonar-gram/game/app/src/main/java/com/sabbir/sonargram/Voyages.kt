package com.sabbir.sonargram

import org.json.JSONArray
import org.json.JSONObject
import java.math.BigInteger

internal fun wareName(g: GameState,w: Ware) = when(w) {
    Ware.MILK -> if (L10n.isEn(g)) "Milk" else "দুধ"
    Ware.EGG -> if (L10n.isEn(g)) "Eggs" else "ডিম"
    else -> L10n.goodLabel(g,Good.valueOf(w.name))
}

/** A receipt never credits the wallet. Exports account for freight, imports
 * account for both freight and purchase. Imported stock is valued separately. */
internal class Voyages {
    data class Receipt(val day:Int,val route:Int,val out:Boolean,val manifest:String,val cost:Int,
                       val revenue:Int,val received:Int,val drop:Int,val lost:Int) {
        val profit get()=revenue-cost
    }
    var pending=""
    var costs=BigInteger.ZERO; private set
    var revenue=BigInteger.ZERO; private set
    var imported=BigInteger.ZERO; private set
    val profit get()=revenue-costs
    val history=mutableListOf<Receipt>()
    fun record(g:GameState,route:Int,out:Boolean,manifest:String,cost:Int,paid:Int,received:Int=0,drop:Int=0,lost:Int=0) {
        val entry=Receipt(g.dayAbs(),route,out,manifest,cost,paid,received,drop,lost)
        if (history.size>=16) history.removeAt(0)
        history.add(entry); costs+=cost.toBigInteger(); revenue+=paid.toBigInteger(); imported+=received.toBigInteger()
    }
    fun manifest(g:GameState,raw:String):String = raw.split(',').joinToString(" · ") { entry ->
        val name=entry.substringBefore('='); val n=entry.substringAfter('=').toInt()
        val title=when(name[0]) {
            'g' -> L10n.goodLabel(g,Good.valueOf(name.drop(1)))
            's' -> L10n.shopLabel(g,ShopItem.valueOf(name.drop(1)))
            'w' -> wareName(g,Ware.valueOf(name.drop(1)))
            'c' -> V12Crop.valueOf(name.drop(1)).let { if (L10n.isEn(g)) it.en else it.bn }
            else -> if (L10n.isEn(g)) "Legacy cargo" else "পুরোনো চালান"
        }
        title+" ×"+L10n.num(g,n)
    }
    fun lines(g:GameState)=buildList {
        fun tr(b:String,e:String)=if (L10n.isEn(g)) e else b
        fun num(i:Number)=if (L10n.isEn(g)) i.toString() else bnText(i.toString())
        fun cash(c:Number,r:Number,p:Number)=tr("খরচ ","Cost ")+num(c)+tr(" · আয় "," · Revenue ")+num(r)+
            tr(" · নগদ লাভ/ক্ষতি "," · Net cash ")+num(p)
        if (pending.isNotEmpty()) add(tr("নদীপথে · ","On river · ")+manifest(g,pending))
        add(tr("নৌবাণিজ্য · মোট টাকা","Boat trade · totals in taka"))
        add(cash(costs,revenue,profit))
        add(tr("আমদানিতে পাওয়া পণ্যের মূল্য ","Import value received ")+num(imported))
        add(tr("নগদ হিসাবে পাঠানো মজুদের মূল্য বাদ যায়নি।","Cash result excludes the value of stock shipped."))
        for (i in history.indices.reversed()) {
            val t=history[i]
            val route=when(t.route) {
                -3 -> tr("ঘাট","Dock")
                -2 -> tr("খাল","Canal")
                -1 -> tr("নদী · জেলা বাজার","River · District market")
                else -> g.life.trade.portName(t.route)
            }
            add(num(t.day)+" · "+route+if(t.out) tr(" · রপ্তানি"," · Export") else tr(" · আমদানি"," · Import"))
            add(manifest(g,t.manifest))
            add(cash(t.cost,t.revenue,t.profit))
            if (!t.out) add(tr("পাওয়া পণ্যের মূল্য ","Stock received worth ")+num(t.received))
            if (t.lost>0) add(tr("পথে নষ্ট হয়েছে ","Units lost in transit ")+num(t.lost))
            if (t.drop>0) add(tr("দরপতন ","Price drop ")+num(t.drop)+"%")
        }
    }
    fun save()=JSONObject().apply {
        put("pending",pending); put("cost",costs.toString()); put("income",revenue.toString()); put("stock",imported.toString())
        val a=JSONArray()
        for (r in history) a.put(JSONArray().put(r.day).put(r.route).put(r.out).put(r.manifest)
            .put(r.cost).put(r.revenue).put(r.received).put(r.drop).put(r.lost))
        put("entries",a)
    }
    fun restore(o:JSONObject) {
        fun amount(key:String):BigInteger {
            val s=o.getString(key); require(s.length in 1..100 && s.all { it in '0'..'9' }); return s.toBigInteger()
        }
        fun cargo(raw:String):String {
            require(raw.length in 1..180)
            for (part in raw.split(',')) {
                require(part.substringAfter('=').toInt() in 0..1000)
                val name=part.substringBefore('=').drop(1)
                when(part.first()) {
                    'g' -> Good.valueOf(name)
                    's' -> ShopItem.valueOf(name)
                    'w' -> Ware.valueOf(name)
                    'c' -> V12Crop.valueOf(name)
                    else -> require(part=="old=0")
                }
            }
            return raw
        }
        pending=o.getString("pending").also { if (it.isNotEmpty()) cargo(it) }
        costs=amount("cost"); revenue=amount("income"); imported=amount("stock")
        val a=o.getJSONArray("entries"); require(a.length()<=16)
        for (i in 0 until a.length()) {
            val r=a.getJSONArray(i)
            val entry=Receipt(r.getInt(0),r.getInt(1),r.getBoolean(2),cargo(r.getString(3)),r.getInt(4),r.getInt(5),r.getInt(6),r.getInt(7),r.optInt(8,0))
            require(entry.route in -3..2 && entry.cost>=0 && entry.revenue>=0 && entry.received>=0 && entry.drop in 0..15 && entry.lost in 0..100)
            history.add(entry)
        }
    }
}
