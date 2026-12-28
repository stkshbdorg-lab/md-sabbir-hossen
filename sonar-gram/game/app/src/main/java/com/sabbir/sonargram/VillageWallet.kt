package com.sabbir.sonargram

import kotlin.math.*

import java.math.BigInteger

/** Taka still uses Model's Int. Keep excess promo funds separately, never wrap.
 * Event-only O(number of digits). Store decimal strings without a redemption counter. */
class VillageWallet(private val g: GameState) {
    var tokens: BigInteger = BigInteger.ZERO
        private set
    private var reserve = BigInteger.ZERO
    private val ceiling = BigInteger.valueOf(10_000_000)
    var hudBn = "টোকেন ০"; private set
    var hudEn = "Tokens 0"; private set
    private fun refresh() {
        hudEn = "Tokens $tokens"
        hudBn = "টোকেন "+bnText(tokens.toString())
    }
    internal fun earnTokens(amount: Int) = synchronized(g) {
        require(amount >= 0)
        if (amount == 0) return@synchronized
        tokens += BigInteger.valueOf(amount.toLong())
        refresh()
    }
    fun balance(): BigInteger = synchronized(g) { reserve+BigInteger.valueOf(g.taka.toLong()) }
    fun copyTokensFrom(other: VillageWallet) { tokens = other.tokens; refresh() }
    fun displayBalance() = synchronized(g) {
        if (reserve.signum() == 0) L10n.num(g, g.taka)
        else balance().toString().let { if (L10n.isEn(g)) it else bnText(it) }
    }
    fun credit(amount: Int, record: Boolean = true) = synchronized(g) {
        val cash = g.taka.toLong() + amount
        if (cash > 10_000_000) reserve += BigInteger.valueOf(cash - 10_000_000)
        g.taka = cash.coerceIn(0,10_000_000).toInt()
        if (record) g.stats.recordIncrease(amount)
        g.prevTakaForStats = g.taka
    }
    fun settle() = synchronized(g) {
        if (g.taka > 10_000_000) credit(0)
        if (reserve.signum()>0 && g.taka<5_000_000) {
            val full = balance()
            val amount = full.min(ceiling)
            g.taka = amount.toInt()
            reserve = full-amount
            g.prevTakaForStats = g.taka
        }
    }
    internal fun pay(amount: Int): Boolean = synchronized(g) {
        val cost = BigInteger.valueOf(amount.toLong())
        if (amount<=0 || tokens<cost) false else { tokens -= cost; refresh(); true }
    }
    private fun tr(bn: String,en: String) = if (L10n.isEn(g)) en else bn
    fun redeem(raw: String): Simulation.PromoResult = synchronized(g) {
        val code = PromoCodes.normalise(raw)
        if (code=="SABBIR24") {
            if (g.wood > 1_000_000 - 2000) return@synchronized Simulation.PromoResult(false,
                tr("কাঠের মজুতে ২০০০ জায়গা খালি করে আবার চেষ্টা করুন। কোডটি ব্যবহার হয়নি।",
                    "Make room for 2,000 wood and try again. No reward was spent."))
            g.wood += 2000
            return@synchronized Simulation.PromoResult(true,tr("সফল! ২০০০ কাঠ যোগ হয়েছে।","Success! Added 2,000 wood."))
        }
        if (code=="SABBIR") {
            earnTokens(2222)
            return@synchronized Simulation.PromoResult(true,tr("সফল! ২২২২ টোকেন যোগ হয়েছে।","Success! Added 2,222 tokens."))
        }
        val repeatable = code=="SABBIR74"
        val def = PromoCodes.find(code)
        if (!repeatable && def==null) return@synchronized Simulation.PromoResult(false,
            if (code.isEmpty()) tr("কোড লিখুন।","Enter a code.") else tr("কোডটি ভুল। বানান দেখুন।","Invalid code. Check spelling."))
        if (!repeatable && g.usedPromoCodes.any { PromoCodes.normalise(it)==code })
            return@synchronized Simulation.PromoResult(false,tr("কোডটি আগেই ব্যবহার করেছেন।","Code already used."))
        val amount = def?.taka ?: 9999
        credit(amount)
        if (def!=null) {
            g.usedPromoCodes.add(code)
            Simulation.gainXpSay(g,def.xp)
        }
        Simulation.PromoResult(true,tr("সফল! "+bn(amount)+" টাকা যোগ হয়েছে।","Success! Added $amount taka."),amount)
    }
    internal fun encode() = "$tokens,$reserve"
    internal fun restore(raw: String): Boolean {
        val a = raw.split(',')
        if (a.size!=2 || a.any { it.isEmpty() || it.any { ch -> ch !in '0'..'9' } }) return false
        val count = a[0].toBigIntegerOrNull() ?: return false
        val excess = a[1].toBigIntegerOrNull() ?: return false
        tokens = count; reserve = excess; refresh()
        return true
    }
}
