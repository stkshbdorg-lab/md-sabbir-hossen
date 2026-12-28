package com.sabbir.sonargram

import kotlin.math.*
import kotlin.random.Random

/**
 * D — অর্থনীতি/সমাজ (v1.0-dev, অংশ ৩): সরবরাহ-চাহিদার বাজার দর,
 * ঋণ, কর/উন্নয়ন তহবিল, বাণিজ্য নৌকা, দোকান/মজুদ, পরিবারের বাজেট,
 * দারিদ্র্য-সমৃদ্ধি ও ঐচ্ছিক সাহায্য/যাকাত ব্যবস্থা।
 *
 * Pure Kotlin — JVM টেস্টে প্রতিটা নিয়ম যাচাই হয়। সব তালিকা
 * (পণ্য, দোকানের জিনিস, তহবিলের কাজ, ঋণের প্রস্তাব) ডেটা-চালিত।
 * নীতি: ঋণে ব্যর্থ হলে সম্পর্ক/সুখে ধাক্কা, কিন্তু হঠাৎ ধ্বংস নয়;
 * সাহায্য/যাকাত সম্পূর্ণ ঐচ্ছিক (ডিফল্ট বন্ধ)।
 */
object Economy {

    // ------------------------------------------------------------ মজুদ

    fun stockOf(g: GameState, good: Good): Int = when (good) {
        Good.RICE -> g.rice; Good.VEG -> g.veg; Good.MUSTARD -> g.mustard
        Good.FISH -> g.fishStock; Good.FRUIT -> g.fruit; Good.WOOD -> g.wood
    }

    fun addStock(g: GameState, good: Good, delta: Int) {
        val total = (stockOf(g,good).toLong()+delta).coerceIn(0,1_000_000).toInt()
        when (good) {
            Good.RICE -> g.rice = total
            Good.VEG -> g.veg = total
            Good.MUSTARD -> g.mustard = total
            Good.FISH -> g.fishStock = total
            Good.FRUIT -> g.fruit = total
            Good.WOOD -> g.wood = total
        }
    }

    private fun invalidAmount(g: GameState) = if (L10n.isEn(g)) "Enter a positive amount." else "শূন্যের চেয়ে বেশি পরিমাণ দিন।"

    // ------------------------------------------------- সরবরাহ-চাহিদার দর

    /** ঋতুতে পণ্যের জোগান: ফসলের মৌসুমে সস্তা, অফ-মৌসুমে দামি। */
    fun seasonPriceFactor(good: Good, month: Int): Float = when (good) {
        Good.RICE -> when (month) { 7, 8 -> 0.82f; 2, 3 -> 1.22f; 0, 1 -> 1.08f; else -> 1f }
        Good.VEG -> when (month) { 8, 9 -> 0.72f; 2, 3 -> 1.35f; else -> 1f }
        Good.MUSTARD -> when (month) { 9, 10 -> 0.85f; 2, 3 -> 1.18f; else -> 1f }
        Good.FISH -> when (month) { 2, 3 -> 0.78f; 8, 9 -> 1.25f; else -> 1f }
        Good.FRUIT -> when (month) { 1, 2 -> 0.75f; 8, 9 -> 1.3f; else -> 1f }
        Good.WOOD -> when (month) { 2, 3 -> 1.2f; 8, 9 -> 0.9f; else -> 1f }
    }

    fun isFairDay(g: GameState): Boolean = Haat.today(g) ||
        (g.month == 0 || g.month == 8) && g.day == 15 &&
            g.countBuilt(BuildingType.MARKET) > 0

    /** আজকের চাহিদার চাপ: মানুষ, মেলা, অতিথি-ব্যবসায়ী, বাণিজ্য নৌকা। */
    fun demandFactor(g: GameState, good: Good): Float {
        var f = 1f
        if (isFairDay(g)) f *= 1.25f
        if (g.guests.any { it.kind == GuestKind.TRADER && it.haatSlot<0 }) f *= 1.08f
        if (g.economy.tradeDockedDays > 0) f *= 1.10f // নৌকা কিনতে এসেছে
        if (g.economy.monopolyDeal) f *= 0.85f // একচেটিয়া চুক্তিতে দর কম
        if (good == Good.RICE && g.rice < g.population) f *= 1.15f // খাবারের টান
        return f
    }

    /**
     * দর = ভিত্তি × ঋতু × চাহিদা × মজুদের চাপ।
     * মজুদ চাহিদার তুলনায় কম হলে দর বাড়ে, গুদাম ভরা থাকলে কমে।
     * সীমা: ভিত্তির ৪৫%..২২০% — দর কখনো পাগল হয় না।
     */
    fun priceFor(g: GameState, good: Good): Int {
        val demand = max(8f, g.population * 1.1f + 14f)
        val stock = stockOf(g, good).toFloat()
        val stockPressure = (demand / (stock + demand * 0.6f)).pow(0.55f)
        // দিনের ছোট ওঠানামা (শেখা যায় এমন ছন্দ, আগের মতোই)
        val wave = 1f + 0.12f * sin(g.day * 0.9f + g.month * 1.7f + good.ordinal * 1.3f)
        val raw = good.basePrice * seasonPriceFactor(good, g.month) *
            demandFactor(g, good) * stockPressure * wave
        return MarketBrain.limit(good,raw.roundToInt())
    }

    /** অন্য ম্যাপের দর (তুলনার জন্য): ম্যাপের চরিত্র + সপ্তাহ অনুযায়ী। */
    fun otherMapPrice(g: GameState, good: Good, mapId: String): Int {
        val def = Maps.byId(mapId)
        val seed = (mapId.hashCode() * 31 + good.ordinal * 17 + g.dayAbs() / 7 * 13)
        val spread = 0.85f + ((seed % 41 + 41) % 41) / 100f // 0.85..1.25
        val local = when {
            mapId == "bil_par" && good == Good.FISH -> 0.72f
            mapId == "lobon_char" && good == Good.RICE -> 1.3f
            mapId == "nodi_par" && good == Good.RICE -> 0.85f
            mapId == "haor_par" && good == Good.FISH -> 0.8f
            mapId == "dweep_char" && good == Good.FISH -> 0.7f
            mapId == "bon_par" && good == Good.WOOD -> 0.65f
            mapId == "pahari_par" && good == Good.RICE -> 1.25f
            mapId == "mohona" && good == Good.RICE -> 0.8f
            else -> 1f
        }
        return max(3, (good.basePrice * seasonPriceFactor(good, g.month) *
            spread * local * (2f - def.yieldBonus) ).roundToInt())
    }

    /** রোজের দর বসানো + ইতিহাসে লেখা (শেষ ৩০ দিন)। */
    fun updatePrices(g: GameState) {
        val today = g.dayAbs()
        for (good in Good.values()) {
            val list = g.economy.priceHistory.getOrPut(good) { mutableListOf() }
            val last = list.lastOrNull()
            if (last != null && last.dayAbs == today) last.price = MarketBrain.limit(good,last.price)
            else list.add(PricePoint(today,priceFor(g,good)))
            while (list.size > 30) list.removeAt(0)
        }
        syncPrices(g)
    }

    internal fun syncPrices(g: GameState) {
        g.ricePrice = currentPrice(g,Good.RICE)
        g.vegPrice = currentPrice(g,Good.VEG)
        g.mustardPrice = currentPrice(g,Good.MUSTARD)
        g.fishPrice = currentPrice(g,Good.FISH)
    }

    private fun cropQuote(g: GameState, good: Good, price: Int) = when (good) {
        Good.RICE, Good.VEG, Good.MUSTARD -> g.config.cropPrice(price)
        else -> price
    }

    fun currentPrice(g: GameState, good: Good): Int {
        val price = g.economy.priceHistory[good]?.lastOrNull()?.takeIf { it.dayAbs == g.dayAbs() }
            ?.let { MarketBrain.limit(good,it.price) } ?: priceFor(g,good)
        return cropQuote(g,good,price)
    }

    fun cropPrice(g: GameState,crop: V12Crop) = g.config.cropPrice(g.v12.price(crop))

    /** প্রবণতা: শেষ ৩ দিনের গড় বনাম তার আগের ৩ দিন। (তীর, শতাংশ) */
    fun trend(g: GameState, good: Good): Pair<String, Int> {
        val list = g.economy.priceHistory[good] ?: return "→" to 0
        if (list.size < 4) return "→" to 0
        val recent = list.takeLast(3).map { it.price }.average()
        val before = list.dropLast(3).takeLast(3).map { it.price }.average()
        if (before <= 0) return "→" to 0
        val pct = ((recent - before) / before * 100).roundToInt()
        val arrow = when { pct >= 4 -> "↑"; pct <= -4 -> "↓"; else -> "→" }
        return arrow to pct
    }

    /** দরের ছোট ইতিহাস লেখা আকারে (পর্দায় দেখানোর জন্য)। */
    fun historyLine(g: GameState, good: Good, days: Int = 10): String {
        val list = g.economy.priceHistory[good] ?: return ""
        return list.takeLast(days).joinToString(" ") { L10n.num(g, cropQuote(g,good,it.price)) }
    }

    internal fun sellCrop(g: GameState, crop: V12Crop, qty: Int): Int {
        if (qty !in 1..500 || g.v12.stock(crop) < qty || g.countBuilt(BuildingType.MARKET)==0) return 0
        g.v12.cropStock[crop] = g.v12.stock(crop)-qty
        val income = cropPrice(g,crop)*qty
        g.works.wallet.credit(income)
        g.economy.businessIncomeMonth += income
        return income
    }

    /** হাটে নিজে বেচা (রোজের স্বয়ংক্রিয় বিক্রির বাইরে)। */
    fun sellAtMarket(g: GameState, good: Good, qty: Int): String {
        if (qty <= 0) return invalidAmount(g)
        if (g.countBuilt(BuildingType.MARKET) == 0)
            return L10n.tr(g, "complaint_market")
        val reserve = if (good == Good.RICE) g.population else 0
        val n = min(qty.coerceIn(1, 500), max(0, stockOf(g, good) - reserve))
        if (n <= 0) return L10n.tr(g, "trade_nothing", L10n.goodLabel(g,good))
        val income = n * currentPrice(g, good)
        addStock(g, good, -n); g.works.wallet.credit(income)
        g.economy.businessIncomeMonth += income
        return L10n.tr(g, "market_sold", L10n.goodLabel(g,good), L10n.num(g, n),
            L10n.num(g, income))
    }

    // ------------------------------------------------------------ দোকান

    /** আমদানির দর: নৌকা ঘাটে থাকলে সস্তা, একচেটিয়া চুক্তিতে দামি। */
    fun shopPrice(g: GameState, item: ShopItem): Int {
        var f = 1f
        if (Haat.today(g)) f *= .90f
        if (g.economy.tradeDockedDays > 0) f *= 0.85f
        if (g.economy.monopolyDeal) f *= 1.15f
        if (g.countBuilt(BuildingType.MARKET) == 0) f *= 1.2f // হাট ছাড়া ফেরিওয়ালা দামি
        if (item == ShopItem.FERTILIZER && (g.month == 2 || g.month == 3)) f *= 1.15f
        val price = max(5, (item.basePrice * f).roundToInt())
        return when (item) {
            ShopItem.SEED_RICE, ShopItem.SEED_VEG, ShopItem.SEED_MUSTARD -> g.config.seedCost(price)
            else -> price
        }
    }

    fun buyItem(g: GameState, item: ShopItem, qty: Int = 1): String {
        if (qty <= 0) return invalidAmount(g)
        val n = qty.coerceIn(1, 20)
        if (g.economy.stock(item)>9999-n) return if (L10n.isEn(g)) "Storage full. Use some stock first."
            else "মজুত পূর্ণ। আগে কিছু জিনিস ব্যবহার করুন।"
        val price = shopPrice(g, item) * n
        if (g.taka < price) return L10n.tr(g, "shop_no_money",
            L10n.num(g, price), L10n.num(g, g.taka))
        g.taka -= price
        g.economy.addStock(item, n)
        if (item == ShopItem.NET) g.economy.netUses += 12 * n
        return L10n.tr(g, "shop_bought", L10n.shopLabel(g,item), L10n.num(g, n),
            L10n.num(g, g.economy.stock(item)))
    }

    fun seedPackFor(kind: CropKind): ShopItem = when (kind) {
        CropKind.RICE -> ShopItem.SEED_RICE
        CropKind.VEG -> ShopItem.SEED_VEG
        CropKind.MUSTARD -> ShopItem.SEED_MUSTARD
    }

    /** বীজের প্যাক থাকলে বোনায় টাকা লাগে না (প্যাকের ১/৩ খরচ)। */
    fun consumeSeedPack(g: GameState, kind: CropKind): Boolean {
        val item = seedPackFor(kind)
        // প্যাক = ৩ জমি: মজুদে ভগ্নাংশ রাখা হয় না, তাই প্রতি ৩ বোনায় ১ প্যাক
        // — সহজ হিসাব: প্যাক থাকলে বোনা ফ্রি, ৩ বার পর প্যাক শেষ (flags-এ গোনা)
        if (g.economy.stock(item) <= 0) return false
        val used = (g.economy.seedUses[item] ?: 0) + 1
        if (used >= 3) { g.economy.addStock(item, -1); g.economy.seedUses[item] = 0 }
        else g.economy.seedUses[item] = used
        return true
    }

    /** মজুদের জিনিস ব্যবহার: সার, নৌকা মেরামত, লবণ/কাপড় বিতরণ। */
    fun useItem(g: GameState, item: ShopItem): String {
        if (g.economy.stock(item) <= 0)
            return L10n.tr(g, "shop_empty", L10n.shopLabel(g,item))
        return when (item) {
            ShopItem.FERTILIZER -> {
                val sown = g.tiles.flatMap { it.asList() }
                    .filter { it.type == TileType.FARM && it.crop >= 0f }
                if (sown.isEmpty()) return L10n.tr(g, "fertilizer_no_crop")
                g.economy.addStock(item, -1)
                for (t in sown) {
                    t.fertility = (t.fertility + 0.15f).coerceIn(0f, 1f)
                    if (t.crop < 1f) t.crop = min(1f, t.crop + 0.08f)
                }
                L10n.tr(g, "fertilizer_used", L10n.num(g, sown.size))
            }
            ShopItem.BOAT_REPAIR -> {
                g.economy.addStock(item, -1)
                g.economy.boatRepairDays = 45
                if (g.economy.tradeDockedDays == 0 && g.economy.tradeNextDayAbs > g.dayAbs())
                    g.economy.tradeNextDayAbs =
                        max(g.dayAbs() + 1, g.economy.tradeNextDayAbs - 2)
                L10n.tr(g, "boat_repaired")
            }
            ShopItem.SALT, ShopItem.CLOTH -> {
                g.economy.addStock(item, -1)
                for (fam in g.families) fam.happiness = min(100, fam.happiness + 4)
                for (v in g.villagers) v.mood = min(100, v.mood + 3)
                L10n.tr(g, "household_used", L10n.shopLabel(g,item))
            }
            ShopItem.NET -> L10n.tr(g, "net_info", L10n.num(g, g.economy.netUses))
            else -> L10n.tr(g, "seed_pack_info", L10n.shopLabel(g,item),
                L10n.num(g, g.economy.stock(item)))
        }
    }

    // ------------------------------------------------------------ ঋণ

    data class LoanOffer(val amount: Int, val months: Int, val ratePct: Int) {
        /** মেয়াদ শেষে মোট শোধ (মাসিক সুদসহ, আনুমানিক)। */
        fun totalRepay(): Int {
            var bal = amount.toDouble()
            repeat(months) { bal += bal * ratePct / 100.0 }
            return bal.roundToInt()
        }
    }

    /** মহাজনের প্রস্তাব: সুনাম বেশি হলে সুদ কম, ঋণ থাকলে বেশি। */
    fun loanOffers(g: GameState): List<LoanOffer> {
        val base = (12 - g.economy.reputation / 12 +
            if (g.totalDebt() > 0) 3 else 0).coerceIn(4, 18)
        return listOf(
            LoanOffer(500, 3, base),
            LoanOffer(1000, 4, (base + 1).coerceAtMost(18)),
            LoanOffer(2000, 6, (base + 2).coerceAtMost(18)),
            LoanOffer(4000, 8, (base + 3).coerceAtMost(18))
        )
    }

    fun takeOffer(g: GameState, offer: LoanOffer, lender: String = "মহাজন কাদের"): String {
        if (g.activeLoans().size >= 3)
            return L10n.tr(g, "loan_too_many")
        if (offer !in loanOffers(g)) return L10n.tr(g, "loan_failed")
        Simulation.takeLoan(g, lender, offer.amount,
            offer.months, offer.ratePct)
            ?: return L10n.tr(g, "loan_failed")
        g.unlockAchievement("first_loan")
        return L10n.tr(g, "loan_taken", L10n.num(g, offer.amount),
            L10n.num(g, offer.ratePct), L10n.num(g, offer.months),
            L10n.num(g, offer.totalRepay()))
    }

    fun repay(g: GameState, loanId: Int, amount: Int): String {
        val loan = g.loans.firstOrNull { it.id == loanId && it.active }
            ?: return L10n.tr(g, "loan_none")
        if (g.taka <= 0) return L10n.tr(g, "loan_no_money")
        val paid = Simulation.repayLoan(g, loanId, amount)
        if (paid <= 0) return L10n.tr(g, "loan_no_money")
        if (!loan.active) {
            g.economy.reputation = min(100, g.economy.reputation + 4)
            if (g.activeLoans().isEmpty()) g.unlockAchievement("debt_free")
            return L10n.tr(g, "loan_cleared", loan.lender, L10n.num(g, paid))
        }
        return L10n.tr(g, "loan_repaid", L10n.num(g, paid),
            L10n.num(g, loan.balance))
    }

    /** মেয়াদ বাড়ানো: বাকির ৫% ফি, আরো ২ মাস, সুনামে ছোট ধাক্কা। */
    fun extendLoan(g: GameState, loanId: Int): String {
        val loan = g.loans.firstOrNull { it.id == loanId && it.active }
            ?: return L10n.tr(g, "loan_none")
        val fee = max(10, loan.balance * 5 / 100)
        if (g.taka < fee) return L10n.tr(g, "loan_extend_no_money",
            L10n.num(g, fee), L10n.num(g, g.taka))
        g.taka -= fee
        val dueTotal = loan.dueMonth + 2
        loan.dueYear += dueTotal / 12; loan.dueMonth = dueTotal % 12
        g.economy.reputation = max(0, g.economy.reputation - 3)
        return L10n.tr(g, "loan_extended", L10n.num(g, fee),
            Story.months.getOrElse(loan.dueMonth) { "" }, L10n.num(g, loan.dueYear))
    }

    /**
     * মেয়াদ পেরোলে পরিণতি — সাপ্তাহিক: সুনাম ও মন খারাপ, মহাজনের
     * সঙ্গে সম্পর্কের টান। গ্রাম ধ্বংস হয় না, কেউ ঘর হারায় না।
     */
    fun overdueDaily(g: GameState) {
        val overdue = g.activeLoans().filter { it.isOverdue(g.year, g.month, g.day) }
        if (overdue.isEmpty() || g.day % 7 != 0) return
        g.economy.reputation = max(0, g.economy.reputation - 2)
        for (v in g.villagers) v.mood = max(5, v.mood - 2)
        for (fam in g.families) fam.happiness = max(5, fam.happiness - 3)
        val loan = overdue.first()
        Simulation.say(g, L10n.tr(g, "loan_overdue", loan.lender,
            L10n.num(g, loan.balance)))
    }

    // ------------------------------------------------- কর ও উন্নয়ন তহবিল

    data class FundProject(val id: String, val label: String, val cost: Int,
                           val desc: String)
    val FUND_PROJECTS: List<FundProject> = listOf(
        FundProject("road", "রাস্তা মেরামত", 300, "কাদায় হাঁটা সহজ, মানুষের মন ভালো (৩০ দিন)"),
        FundProject("embank", "বাঁধ মেরামত", 450, "বাঁধের সুরক্ষা বাড়ে, ভাঙন কমে (৪৫ দিন)"),
        FundProject("school", "স্কুল মেরামত", 350, "পড়ার পরিবেশ ভালো, শিক্ষার চাহিদা বাড়ে (৪৫ দিন)"),
        FundProject("clinic", "চিকিৎসা সরঞ্জাম", 300, "ওষুধ-সরঞ্জাম, স্বাস্থ্যের চাহিদা বাড়ে (৪৫ দিন)")
    )

    private fun addLedger(g: GameState, label: String, amount: Int) {
        g.economy.ledger.add(LedgerEntry(g.dayAbs(), label, amount))
        while (g.economy.ledger.size > 24) g.economy.ledger.removeAt(0)
    }

    /**
     * মাসিক কর: পরিবারের জমার (৩০০ টাকার ওপরের অংশ) ও ব্যবসা-আয়ের
     * নির্দিষ্ট শতাংশ উন্নয়ন তহবিলে। দরিদ্র পরিবারের কাছ থেকে নয়।
     */
    fun collectTax(g: GameState): Int {
        val rate = g.economy.taxRatePct
        if (rate <= 0) { g.economy.businessIncomeMonth = 0; return 0 }
        val room = max(0,10_000_000 - g.economy.fund)
        var total = 0
        for (fam in g.families) {
            val taxable = max(0, fam.savings - 300)
            val due = min(room-total, taxable * rate / 100)
            if (due > 0) { fam.savings -= due; total += due }
        }
        g.works.wallet.settle()
        val bizDue = minOf(room-total, g.taka,
            (g.economy.businessIncomeMonth.toLong()*rate/100).coerceIn(0,10_000_000).toInt())
        g.taka -= bizDue
        total += bizDue
        g.economy.businessIncomeMonth = 0
        if (total > 0) {
            g.economy.fund += total
            addLedger(g, "কর আদায় (${rate}%)", total)
            g.unlockAchievement("fund_first")
            Simulation.say(g, L10n.tr(g, "tax_collected",
                L10n.num(g, total), L10n.num(g, g.economy.fund)))
        }
        return total
    }

    fun spendFund(g: GameState, projectId: String): String {
        val p = FUND_PROJECTS.firstOrNull { it.id == projectId }
            ?: return L10n.tr(g, "fund_unknown")
        if (g.economy.fund < p.cost) return L10n.tr(g, "fund_no_money",
            p.label, L10n.num(g, p.cost), L10n.num(g, g.economy.fund))
        g.economy.fund -= p.cost
        addLedger(g, p.label, -p.cost)
        when (p.id) {
            "road" -> {
                g.economy.roadBoostDays = 30
                for (row in g.tiles) for (t in row)
                    if (t.type == TileType.ROAD) t.mud = min(t.mud, 0.15f)
            }
            "embank" -> {
                g.economy.embankBoostDays = 45
                for (row in g.tiles) for (t in row)
                    if (t.erosion > 0f) t.erosion = max(0f, t.erosion - 0.25f)
            }
            "school" -> g.economy.schoolBoostDays = 45
            "clinic" -> g.economy.clinicBoostDays = 45
        }
        for (v in g.villagers) v.mood = min(100, v.mood + 2)
        return L10n.tr(g, "fund_spent", p.label, L10n.num(g, p.cost),
            L10n.num(g, g.economy.fund))
    }

    /** নিজের টাকা থেকে তহবিলে দান (ঐচ্ছিক)। */
    fun donateToFund(g: GameState, amount: Int): String {
        if (amount <= 0) return invalidAmount(g)
        val n = amount.coerceIn(1, 100_000)
        if (g.taka < n) return L10n.tr(g, "shop_no_money",
            L10n.num(g, n), L10n.num(g, g.taka))
        if (g.economy.fund > 10_000_000-n) return if (L10n.isEn(g)) "Fund limit exceeded." else "তহবিলের সীমা পেরিয়ে যাবে।"
        g.taka -= n; g.economy.fund += n
        addLedger(g, "প্রধানের দান", n)
        g.unlockAchievement("fund_first")
        return L10n.tr(g, "fund_donated", L10n.num(g, n),
            L10n.num(g, g.economy.fund))
    }

    // ------------------------------------------------------------ বাণিজ্য নৌকা

    /** পরের নৌকার দিন ঠিক করা: ঘাট থাকলে ৬-৯ দিনে, না থাকলে দেরিতে। */
    fun scheduleTrade(g: GameState, rnd: Random) {
        val base = if (g.countBuilt(BuildingType.GHAT) > 0) 6 else 11
        var wait = base + rnd.nextInt(4)
        if (g.economy.boatRepairDays > 0) wait = max(3, wait - 2)
        g.economy.tradeNextDayAbs = g.dayAbs() + wait
    }

    fun tradeDaily(g: GameState, rnd: Random) {
        val e = g.economy
        val haatBoat = Haat.today(g) && g.countBuilt(BuildingType.GHAT)>0
        if (e.tradeDockedDays > 0) {
            if (haatBoat && e.tradeDockedDays==1) return
            e.tradeDockedDays--
            if (e.tradeDockedDays == 0) {
                Simulation.say(g, L10n.tr(g, "trade_left"))
                scheduleTrade(g, rnd)
            }
            return
        }
        if (haatBoat) e.tradeNextDayAbs = g.dayAbs()
        if (e.tradeNextDayAbs < 0) { scheduleTrade(g, rnd); return }
        if (g.dayAbs() >= e.tradeNextDayAbs) {
            e.tradeDockedDays = 2
            e.tradeHaggle = 0
            e.tradeFactorPct = 92 + rnd.nextInt(17) // ৯২..১০৮%
            e.tradeVisits++
            g.unlockAchievement("trade_first")
            val msg = L10n.tr(g, "trade_arrived")
            if (g.dialogue == null) {
                g.dialogue = msg; g.dialogueWho = "বাণিজ্য নৌকা"; g.dialogueKind = 0
            } else Simulation.say(g, msg)
        }
    }

    /** আমদানির দাম নৌকায় (বীজ/সার/লবণ/কাপড়)। */
    fun importPrice(g: GameState, item: ShopItem): Int =
        MarketBrain.importPrice(g,item)

    /** রপ্তানির দাম নৌকায় (ধান/মাছ/ফল/সরিষা/সবজি)। */
    fun exportPrice(g: GameState, good: Good): Int =
        MarketBrain.exportPrice(g,good)

    fun buyImport(g: GameState, item: ShopItem, qty: Int = 1): String {
        if (qty <= 0) return invalidAmount(g)
        if (g.economy.tradeDockedDays <= 0) return L10n.tr(g, "trade_absent")
        val n = qty.coerceIn(1, 20)
        if (g.economy.stock(item)>9999-n) return if (L10n.isEn(g)) "Storage full. Use some stock first."
            else "মজুত পূর্ণ। আগে কিছু জিনিস ব্যবহার করুন।"
        val price = importPrice(g, item) * n
        if (g.taka < price) return L10n.tr(g, "shop_no_money",
            L10n.num(g, price), L10n.num(g, g.taka))
        g.taka -= price; g.economy.addStock(item, n)
        g.voyages.record(g,-3,false,"s"+item.name+"="+n,price,0,shopPrice(g,item)*n)
        if (item == ShopItem.NET) g.economy.netUses += 12 * n
        return L10n.tr(g, "trade_bought", L10n.shopLabel(g,item), L10n.num(g, n),
            L10n.num(g, price))
    }

    fun sellExport(g: GameState, good: Good, qty: Int): String {
        if (qty <= 0) return invalidAmount(g)
        if (g.economy.tradeDockedDays <= 0) return L10n.tr(g, "trade_absent")
        // ধান বেচলে খাবারের মজুদ রাখা: জনসংখ্যার সমান রেখে বেচা
        val reserve = if (good == Good.RICE) g.population else 0
        val sellable = max(0, stockOf(g, good) - reserve)
        val n = min(qty.coerceIn(1, 500), sellable)
        if (n <= 0) return L10n.tr(g, "trade_nothing", L10n.goodLabel(g,good))
        val income = n * exportPrice(g, good)
        addStock(g, good, -n); g.works.wallet.credit(income)
        g.economy.businessIncomeMonth += income
        g.voyages.record(g,-3,true,"g"+good.name+"="+n,0,income)
        return L10n.tr(g, "trade_sold", L10n.goodLabel(g,good), L10n.num(g, n),
            L10n.num(g, income))
    }

    /**
     * দরদাম: সুনাম অনুযায়ী সফল হলে আমদানি সস্তা ও রপ্তানি দামি হয়।
     * ব্যর্থ হলে নৌকা তাড়াতাড়ি ছাড়তে পারে — অপেক্ষার সিদ্ধান্ত খেলোয়াড়ের।
     */
    fun haggle(g: GameState, rnd: Random): String {
        val e = g.economy
        if (e.tradeDockedDays <= 0) return L10n.tr(g, "trade_absent")
        if (e.tradeHaggle >= 2) return L10n.tr(g, "trade_haggle_max")
        val chance = 0.35f + e.reputation / 200f - e.tradeHaggle * 0.15f
        return if (rnd.nextFloat() < chance) {
            e.tradeHaggle++
            e.tradeFactorPct = max(78, e.tradeFactorPct - 6)
            L10n.tr(g, "trade_haggle_ok")
        } else {
            e.tradeHaggle++
            if (rnd.nextFloat() < 0.4f && e.tradeDockedDays > 1) {
                e.tradeDockedDays = 1
                L10n.tr(g, "trade_haggle_leave")
            } else L10n.tr(g, "trade_haggle_no")
        }
    }

    // ------------------------------------------- পরিবারের বাজেট ও স্তর

    enum class Tier(val label: String) {
        POOR("দরিদ্র"), LOWER_MIDDLE("নিম্ন-মধ্যবিত্ত"),
        MIDDLE("মধ্যবিত্ত"), PROSPEROUS("সমৃদ্ধ")
    }

    /** মাথাপিছু জমা অনুযায়ী পরিবারের স্তর। */
    fun familyTier(g: GameState, fam: Family): Tier {
        val members = max(1, fam.memberIds.size)
        val per = fam.savings / members
        return when {
            per < 120 -> Tier.POOR
            per < 450 -> Tier.LOWER_MIDDLE
            per < 1200 -> Tier.MIDDLE
            else -> Tier.PROSPEROUS
        }
    }

    /** পরিবারের মাসিক আয়-ব্যয়ের হিসাব (পর্দা ও টেস্টের জন্য)। */
    data class Budget(val income: Int, val expense: Int, val tier: Tier)
    fun familyBudget(g: GameState, fam: Family): Budget {
        var income = 0
        for (mid in fam.memberIds) {
            val v = g.villagerById(mid) ?: continue
            val prof = Professions.byName(v.job)
            income += (prof.dailyWage * 30 *
                Professions.seasonWageFactor(v.job, g.month) *
                wageFactor(g, v)).roundToInt()
        }
        val expense = fam.memberIds.size * 95 +
            if (g.economy.stock(ShopItem.SALT) > 0) 0 else 25
        return Budget(income, expense, familyTier(g, fam))
    }

    /** দারিদ্র্যের হার: দরিদ্র পরিবারের শতাংশ। */
    fun povertyRate(g: GameState): Int {
        if (g.families.isEmpty()) return 0
        val poor = g.families.count { familyTier(g, it) == Tier.POOR }
        return poor * 100 / g.families.size
    }

    /** সমৃদ্ধির সূচক ০..১০০: জমা, সুখ, ভবন, তহবিল, ঋণের বোঝা। */
    fun prosperityIndex(g: GameState): Int {
        val avgSavings = if (g.families.isEmpty()) 0
            else g.families.sumOf { it.savings } / g.families.size
        var s = min(30, avgSavings / 40) + g.happiness * 3 / 10 +
            min(20, g.buildings.count { it.progress >= 1f } * 2) +
            min(10, g.economy.fund / 150) + min(10, g.taka / 400)
        s -= min(20, g.totalDebt() / 150)
        s -= povertyRate(g) / 5
        return s.coerceIn(0, 100)
    }

    /**
     * পেশার আয়ের গভীর গুণক: বাজার দর (কৃষক/জেলে/দোকানদার), জাল
     * (জেলে), নৌকা মেরামত (মাঝি), তহবিলের মেরামত, সুনাম।
     */
    fun wageFactor(g: GameState, v: Villager): Float {
        var f = 0.9f + g.economy.reputation / 500f // 0.9..1.1
        when (v.job) {
            "কৃষক" -> f *= 0.8f + currentPrice(g, Good.RICE).toFloat() /
                Good.RICE.basePrice * 0.2f
            "জেলে" -> {
                f *= 0.8f + currentPrice(g, Good.FISH).toFloat() /
                    Good.FISH.basePrice * 0.2f
                if (g.economy.netUses > 0) f *= 1.18f
            }
            "দোকানদার", "কামার", "চা-ওয়ালা" ->
                if (isFairDay(g)) f *= 1.3f
            "মাঝি" -> if (g.economy.boatRepairDays > 0) f *= 1.2f
            "শিক্ষক" -> if (g.economy.schoolBoostDays > 0) f *= 1.12f
            "চিকিৎসক" -> if (g.economy.clinicBoostDays > 0) f *= 1.12f
        }
        if (g.economy.roadBoostDays > 0) f *= 1.05f
        return finiteClamp(f, 1f, 0.5f, 1.8f)
    }

    // ------------------------------------------------- সাহায্য/যাকাত (ঐচ্ছিক)

    /**
     * সাহায্য বিতরণ: সবচেয়ে দরিদ্র পরিবারগুলোতে ভাগ করে দেওয়া।
     * উৎস খেলোয়াড়ের টাকা বা তহবিল — ডাকার সিদ্ধান্ত সবসময় ঐচ্ছিক।
     */
    fun distributeHelp(g: GameState, amount: Int, fromFund: Boolean): String {
        if (amount <= 0) return invalidAmount(g)
        val n = amount.coerceIn(1, 100_000)
        if (fromFund) {
            if (g.economy.fund < n) return L10n.tr(g, "fund_no_money",
                "সাহায্য", L10n.num(g, n), L10n.num(g, g.economy.fund))
        } else if (g.taka < n) return L10n.tr(g, "shop_no_money",
            L10n.num(g, n), L10n.num(g, g.taka))
        val poor = g.families.sortedBy { it.savings }
            .filter { familyTier(g, it) == Tier.POOR ||
                familyTier(g, it) == Tier.LOWER_MIDDLE }
        if (poor.isEmpty()) return L10n.tr(g, "help_none_poor")
        if (fromFund) { g.economy.fund -= n; addLedger(g, "সাহায্য বিতরণ", -n) }
        else g.taka -= n
        var given = 0
        for ((i,fam) in poor.withIndex()) {
            val give = n / poor.size + if (i < n % poor.size) 1 else 0
            if (give <= 0) break
            fam.savings += give; given += give
            fam.happiness = min(100, fam.happiness + 6)
        }
        g.economy.helpGivenTotal += given
        g.economy.reputation = min(100, g.economy.reputation + 2)
        g.unlockAchievement("help_given")
        return L10n.tr(g, "help_given_msg", L10n.num(g, given),
            L10n.num(g, min(n,poor.size)))
    }

    /** ঐচ্ছিক ব্যবস্থা চালু থাকলে সমৃদ্ধ পরিবার মাসে ছোট অংশ দেয়। */
    private fun monthlyHelp(g: GameState) {
        if (!g.economy.helpEnabled) return
        val poor = g.families.filter { familyTier(g, it) == Tier.POOR }
        val limit = if (poor.isEmpty()) max(0,10_000_000-g.economy.fund) else Int.MAX_VALUE
        var pool = 0
        for (fam in g.families) {
            if (familyTier(g, fam) == Tier.PROSPEROUS) {
                val give = min(limit-pool,fam.savings * 2 / 100)
                fam.savings -= give; pool += give
            }
        }
        if (pool <= 0) return
        if (poor.isEmpty()) { g.economy.fund += pool; return }
        for ((i,fam) in poor.withIndex()) {
            val share = pool / poor.size + if (i < pool % poor.size) 1 else 0
            if (share == 0) break
            fam.savings += share
            fam.happiness = min(100, fam.happiness + 4)
        }
        g.economy.helpGivenTotal += pool
        Simulation.say(g, L10n.tr(g, "help_monthly", L10n.num(g, pool)))
    }

    // ------------------------------------------------------------ দৈনিক/মাসিক

    /** মাসের শুরুতে: কর, পরিবারের খরচ, ঐচ্ছিক সাহায্য, লবণ-কাপড় খরচ। */
    fun monthlyEconomy(g: GameState) {
        if (g.economy.lastTaxMonthAbs == g.monthAbs()) return
        g.economy.lastTaxMonthAbs = g.monthAbs()
        collectTax(g)
        // পরিবারের মাসিক খরচ জমা থেকে (খাবার/ঘরের খরচ)
        for (fam in g.families) {
            val expense = fam.memberIds.size * 55
            val pay = min(expense, fam.savings)
            fam.savings -= pay
            if (pay < expense / 2 && g.rice <= g.population)
                fam.happiness = max(5, fam.happiness - 4)
        }
        // লবণ/কাপড়ের মজুদ ধীরে খরচ হয়, থাকলে সুখ বাড়ে
        if (g.economy.stock(ShopItem.SALT) > 0 && g.population >= 10) {
            g.economy.addStock(ShopItem.SALT, -1)
            for (fam in g.families) fam.happiness = min(100, fam.happiness + 1)
        }
        if (g.economy.stock(ShopItem.CLOTH) > 0 && g.population >= 16) {
            g.economy.addStock(ShopItem.CLOTH, -1)
            for (fam in g.families) fam.happiness = min(100, fam.happiness + 2)
        }
        monthlyHelp(g)
        // সুনাম ধীরে স্বাভাবিকের দিকে ফেরে
        g.economy.reputation += (60 - g.economy.reputation).coerceIn(-1, 1)
    }

    /** রোজের অর্থনীতি: নৌকা, ঋণের পরিণতি, সুফলের দিন গোনা। */
    fun dailyEconomy(g: GameState, rnd: Random) {
        tradeDaily(g, rnd)
        overdueDaily(g)
        val e = g.economy
        if (e.roadBoostDays > 0) e.roadBoostDays--
        if (e.embankBoostDays > 0) e.embankBoostDays--
        if (e.schoolBoostDays > 0) e.schoolBoostDays--
        if (e.clinicBoostDays > 0) e.clinicBoostDays--
        if (e.boatRepairDays > 0) e.boatRepairDays--
        if (g.day == 1) monthlyEconomy(g)
    }
}
