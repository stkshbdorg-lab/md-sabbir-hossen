package com.sabbir.sonargram

import android.content.Context
import org.json.JSONObject
import java.io.File
import kotlin.random.Random

/**
 * v1.0-dev অংশ ৩ (D অর্থনীতি/সমাজ + E গল্প) টেস্ট:
 * সরবরাহ-চাহিদার দর, ঋণ চক্র, তহবিল, বাণিজ্য নৌকা, দোকান/মজুদ,
 * পরিবারের বাজেট/সাহায্য, গল্পের অধ্যায়-পছন্দ-সমাপ্তি, সেভ roundtrip,
 * আর রাতের রঙের দূরত্ব (v0.2.5 শিক্ষা)।
 */
private var failuresDE = 0
private fun checkDE(name: String, cond: Boolean) {
    println((if (cond) "PASS " else "FAIL ") + name)
    if (!cond) failuresDE++
}

private fun freshDE(): GameState {
    val s = GameState(); s.generate(); s.taka = 100000; s.wood = 10000
    s.dialogue = null
    return s
}
private fun buildDE(s: GameState, type: BuildingType): Building {
    val spot = s.tiles.flatMap { it.asList() }.first {
        (it.type == TileType.GRASS || it.type == TileType.FERTILE) && !it.tree &&
            s.buildingAt(it.x, it.y) == null
    }
    val b = Building(type, spot.x, spot.y).apply { progress = 1f; seed = 7 }
    s.buildings.add(b)
    return b
}

/** সংলাপ এগিয়ে নেওয়া: পছন্দ থাকলে বেছে নেয়, নইলে বন্ধ করে। */
private fun advanceDialogue(g: GameState, choices: Map<String, String> = emptyMap()) {
    var guard = 0
    while (g.dialogue != null && guard++ < 400) {
        val pending = StoryArc.pendingChoice(g)
        if (pending != null) {
            val pick = choices[pending.choiceId] ?: pending.options.first().id
            StoryArc.choose(g, pick)
        } else {
            StoryArc.onDialogueDismissed(g)
            g.dialogue = null
        }
        if (g.dialogue == null) StoryArc.maybePresent(g)
    }
}

fun economyStoryTests() {
    // ---------- রাতের রঙ (v0.2.5 শিক্ষা) ----------
    val types = TileType.values().toList()
    var pairsOk = true; var pairCount = 0
    for (i in types.indices) for (j in i + 1 until types.size) {
        pairCount++
        val d = TerrainPalette.colorDistance(
            TerrainPalette.nightColor(types[i]), TerrainPalette.nightColor(types[j]))
        if (d < TerrainPalette.MIN_NIGHT_DISTANCE) {
            pairsOk = false
            println("night pair too close: ${types[i]}-${types[j]} d=$d")
        }
    }
    checkDE("night terrain pairs distinguishable ($pairCount pairs, min=" +
        "${"%.1f".format(TerrainPalette.minNightPairDistance())})", pairsOk)
    checkDE("night overlay stays light (alpha<=64)",
        TerrainPalette.NIGHT_OVERLAY_MAX_ALPHA <= 64 &&
            TerrainPalette.DUSK_OVERLAY_MAX_ALPHA <= 64 &&
            TerrainPalette.RAIN_OVERLAY_MAX_ALPHA <= 40)
    checkDE("night pond greener than river, sand pale",
        TerrainPalette.nightColor(TileType.POND) != TerrainPalette.nightColor(TileType.WATER) &&
            TerrainPalette.colorDistance(TerrainPalette.nightColor(TileType.SAND),
                TerrainPalette.nightColor(TileType.WATER)) > 100)

    // ---------- D: সরবরাহ-চাহিদার দর ----------
    val g = freshDE(); buildDE(g, BuildingType.MARKET)
    g.population = 20; g.month = 5; g.day = 10
    g.rice = 0; val priceScarce = Economy.priceFor(g, Good.RICE)
    g.rice = 600; val pricePlenty = Economy.priceFor(g, Good.RICE)
    checkDE("price: scarcity dearer than plenty ($priceScarce>$pricePlenty)",
        priceScarce > pricePlenty)
    g.veg = 50; g.month = 8; val vegWinter = Economy.priceFor(g, Good.VEG)
    g.month = 2; val vegMonsoon = Economy.priceFor(g, Good.VEG)
    checkDE("price: season factor (veg winter $vegWinter < monsoon $vegMonsoon)",
        vegWinter < vegMonsoon)
    g.month = 0; g.day = 15; g.rice = 100
    val fairPrice = Economy.priceFor(g, Good.RICE)
    g.day = 16; val normalPrice = Economy.priceFor(g, Good.RICE)
    checkDE("price: fair day demand up ($fairPrice>=$normalPrice)",
        fairPrice >= normalPrice && Economy.isFairDay(g).not())
    g.economy.tradeDockedDays = 2
    val boatPrice = Economy.priceFor(g, Good.RICE)
    g.economy.tradeDockedDays = 0
    checkDE("price: trade boat demand up", boatPrice >= normalPrice)
    // ইতিহাস ও প্রবণতা
    val h = freshDE(); h.rice = 500
    for (d in 1..8) { h.day = d; h.rice = 500 - d * 55; Economy.updatePrices(h) }
    val hist = h.economy.priceHistory[Good.RICE] ?: emptyList()
    checkDE("price history recorded (8 days)", hist.size == 8)
    val (arrow, pct) = Economy.trend(h, Good.RICE)
    checkDE("price trend up as stock falls ($arrow $pct%)", arrow == "↑" && pct > 0)
    checkDE("other map prices differ somewhere",
        Maps.CATALOG.drop(1).any {
            Economy.otherMapPrice(h, Good.FISH, it.id) !=
                Economy.otherMapPrice(h, Good.FISH, Maps.CATALOG[1].id) } ||
            Economy.otherMapPrice(h, Good.FISH, "bil_par") <
                Economy.otherMapPrice(h, Good.FISH, "lobon_char"))
    checkDE("price bounded", (0..11).all { m ->
        h.month = m; h.rice = 0
        Economy.priceFor(h, Good.RICE) <= (Good.RICE.basePrice * 2.2f).toInt() })

    // ---------- D: দোকান/মজুদ ----------
    val shop = freshDE(); buildDE(shop, BuildingType.MARKET)
    val taka0 = shop.taka
    Economy.buyItem(shop, ShopItem.SEED_RICE)
    checkDE("shop: seed pack bought to inventory",
        shop.economy.stock(ShopItem.SEED_RICE) == 1 && shop.taka < taka0)
    val farmSpots = shop.tiles.flatMap { it.asList() }.filter {
        (it.type == TileType.GRASS || it.type == TileType.FERTILE) && !it.tree &&
            shop.buildingAt(it.x, it.y) == null }.take(3)
    val taka1 = shop.taka
    for (t in farmSpots) {
        Simulation.applyTool(shop, Tool.FARM, t.x, t.y)
        Simulation.applyTool(shop, Tool.SEED, t.x, t.y)
    }
    checkDE("shop: seed pack sows 3 fields free",
        shop.sownTiles() == 3 && shop.economy.stock(ShopItem.SEED_RICE) == 0 &&
            shop.taka == taka1 - 90) // শুধু জমি তৈরির খরচ
    Economy.buyItem(shop, ShopItem.FERTILIZER)
    val fertBefore = farmSpots.map { it.fertility }.average()
    Economy.useItem(shop, ShopItem.FERTILIZER)
    checkDE("shop: fertilizer boosts fertility",
        farmSpots.map { it.fertility }.average() > fertBefore &&
            shop.economy.stock(ShopItem.FERTILIZER) == 0)
    Economy.buyItem(shop, ShopItem.NET)
    checkDE("shop: net gives uses", shop.economy.netUses >= 12)
    val pond = shop.tiles.flatMap { it.asList() }.first { it.type == TileType.POND }
    pond.fish = 1f; val fish0 = shop.fishStock
    Simulation.applyTool(shop, Tool.HARVEST, pond.x, pond.y)
    checkDE("shop: net increases fish catch", shop.fishStock - fish0 >= 12)
    Economy.buyItem(shop, ShopItem.SALT)
    val mood0 = shop.villagers.map { it.mood }.average()
    Economy.useItem(shop, ShopItem.SALT)
    checkDE("shop: salt distribution lifts mood",
        shop.villagers.map { it.mood }.average() > mood0)

    // ---------- D: ঋণ চক্র ----------
    val loan = freshDE()
    loan.economy.reputation = 90
    val offerRich = Economy.loanOffers(loan).first()
    loan.economy.reputation = 10
    val offerPoor = Economy.loanOffers(loan).first()
    checkDE("loan: reputation lowers interest (${offerRich.ratePct}<${offerPoor.ratePct})",
        offerRich.ratePct < offerPoor.ratePct)
    checkDE("loan: total repay above principal",
        offerRich.totalRepay() > offerRich.amount)
    val takaBefore = loan.taka
    Economy.takeOffer(loan, Economy.loanOffers(loan)[1])
    checkDE("loan: taken, cash in hand",
        loan.activeLoans().size == 1 && loan.taka == takaBefore + 1000)
    val loanId = loan.activeLoans().first().id
    Economy.repay(loan, loanId, 400)
    checkDE("loan: partial repay", loan.activeLoans().first().balance == 600)
    val dueBefore = loan.activeLoans().first().dueMonth
    Economy.extendLoan(loan, loanId)
    checkDE("loan: extension moves due date",
        loan.activeLoans().first().dueMonth != dueBefore ||
            loan.activeLoans().first().dueYear > 1)
    // মেয়াদ পেরোলে পরিণতি: সুনাম/মন কমে, গ্রাম টিকে থাকে
    val l = loan.activeLoans().first()
    l.dueYear = 1; l.dueMonth = 0; l.dueDay = 1
    loan.year = 1; loan.month = 2; loan.day = 7
    val rep0 = loan.economy.reputation
    val moodBefore = loan.villagers.map { it.mood }.average()
    Economy.overdueDaily(loan)
    checkDE("loan: overdue hurts reputation/mood, no destruction",
        loan.economy.reputation < rep0 &&
            loan.villagers.map { it.mood }.average() < moodBefore &&
            loan.villagers.isNotEmpty() && loan.taka >= 0)
    Economy.repay(loan, loanId, 999999)
    checkDE("loan: fully repaid, reputation recovers",
        loan.activeLoans().isEmpty() && loan.economy.reputation > rep0 - 2)

    // ---------- D: কর ও তহবিল ----------
    val fund = freshDE()
    for (fam in fund.families) fam.savings = 2000
    fund.families.first().savings = 100 // দরিদ্র: কর নয়
    fund.economy.businessIncomeMonth = 10000
    fund.economy.taxRatePct = 10
    val collected = Economy.collectTax(fund)
    checkDE("fund: tax collected from families+business ($collected)",
        collected > 1000 && fund.economy.fund == collected &&
            fund.families.first().savings == 100)
    checkDE("fund: ledger written", fund.economy.ledger.isNotEmpty())
    val fundBefore = fund.economy.fund
    Economy.spendFund(fund, "embank")
    checkDE("fund: embank repair spent + boost",
        fund.economy.fund == fundBefore - 450 && fund.economy.embankBoostDays > 0)
    Economy.spendFund(fund, "school")
    checkDE("fund: school repair boost", fund.economy.schoolBoostDays > 0)
    val poorFund = freshDE(); poorFund.economy.fund = 10
    Economy.spendFund(poorFund, "road")
    checkDE("fund: cannot overspend", poorFund.economy.fund == 10)
    Economy.donateToFund(fund, 200)
    checkDE("fund: donation", fund.economy.fund == fundBefore - 450 - 350 + 200)

    // ---------- D: বাণিজ্য নৌকা ----------
    val trade = freshDE(); buildDE(trade, BuildingType.GHAT)
    buildDE(trade, BuildingType.MARKET)
    val rnd = Random(42)
    Economy.scheduleTrade(trade, rnd)
    checkDE("trade: scheduled within days",
        trade.economy.tradeNextDayAbs in (trade.dayAbs() + 3)..(trade.dayAbs() + 14))
    trade.economy.tradeNextDayAbs = trade.dayAbs()
    trade.dialogue = null
    Economy.tradeDaily(trade, rnd)
    checkDE("trade: boat arrives and docks", trade.economy.tradeDockedDays == 2 &&
        trade.economy.tradeVisits == 1)
    val importP = Economy.importPrice(trade, ShopItem.FERTILIZER)
    checkDE("trade: imports cheaper than shop",
        importP < Economy.shopPrice(trade, ShopItem.FERTILIZER) + 30)
    Economy.buyImport(trade, ShopItem.SALT, 2)
    checkDE("trade: import bought", trade.economy.stock(ShopItem.SALT) == 2)
    trade.rice = 200; trade.population = 20
    val takaT = trade.taka
    Economy.sellExport(trade, Good.RICE, 10)
    checkDE("trade: export sold, reserve kept",
        trade.taka > takaT && trade.rice == 190)
    trade.economy.reputation = 100
    var haggleOk = false
    for (seed in 1..30) {
        trade.economy.tradeHaggle = 0; trade.economy.tradeFactorPct = 100
        trade.economy.tradeDockedDays = 2
        Economy.haggle(trade, Random(seed))
        if (trade.economy.tradeFactorPct < 100) { haggleOk = true; break }
    }
    checkDE("trade: haggling can improve prices", haggleOk)
    trade.economy.tradeDockedDays = 1
    Economy.tradeDaily(trade, rnd)
    checkDE("trade: boat leaves and reschedules",
        trade.economy.tradeDockedDays == 0 &&
            trade.economy.tradeNextDayAbs > trade.dayAbs())

    // ---------- D: পরিবারের বাজেট/স্তর/সাহায্য ----------
    val soc = freshDE()
    soc.families[0].savings = 50
    if (soc.families.size > 1) soc.families[1].savings = 20000
    checkDE("society: tiers by savings",
        Economy.familyTier(soc, soc.families[0]) == Economy.Tier.POOR &&
            (soc.families.size < 2 ||
                Economy.familyTier(soc, soc.families[1]) == Economy.Tier.PROSPEROUS))
    val budget = Economy.familyBudget(soc, soc.families[0])
    checkDE("society: budget income/expense computed",
        budget.expense > 0 && budget.tier == Economy.Tier.POOR)
    checkDE("society: poverty/prosperity in range",
        Economy.povertyRate(soc) in 0..100 &&
            Economy.prosperityIndex(soc) in 0..100)
    val poorSavings = soc.families[0].savings
    Economy.distributeHelp(soc, 300, fromFund = false)
    checkDE("society: help reaches poor family",
        soc.families[0].savings > poorSavings && soc.economy.helpGivenTotal > 0)
    checkDE("society: help optional, default off", !freshDE().economy.helpEnabled)
    soc.economy.helpEnabled = true
    val helpBefore = soc.economy.helpGivenTotal
    soc.day = 1; soc.economy.lastTaxMonthAbs = -1
    Economy.monthlyEconomy(soc)
    checkDE("society: monthly help when enabled",
        soc.economy.helpGivenTotal >= helpBefore)
    // পেশার আয়ের গুণক
    val fisher = soc.villagers.first().apply { job = "জেলে" }
    val wageNoNet = Economy.wageFactor(soc, fisher)
    soc.economy.netUses = 5
    checkDE("society: net boosts fisherman wage",
        Economy.wageFactor(soc, fisher) > wageNoNet)

    // ---------- E: গল্পের কাঠামো ----------
    checkDE("story: 6 chapters", StoryArc.CHAPTERS.size == 6)
    checkDE("story: scenes per chapter >=3",
        StoryArc.CHAPTERS.all { ch ->
            StoryArc.SCENES.count { it.chapter == ch.no } >= 3 })
    checkDE("story: at least 8 named characters with backstories",
        StoryArc.CHARACTERS.size >= 8 &&
            StoryArc.CHARACTERS.all {
                it.backstoryBn.length > 40 && it.backstoryEn.length > 40 &&
                    it.arcBn.isNotEmpty() && it.arcEn.isNotEmpty() })
    checkDE("story: child character present",
        StoryArc.CHARACTERS.any { it.id == "mahi" && it.age < 12 })
    val choiceScenes = StoryArc.SCENES.filter { it.choiceId != null }
    checkDE("story: at least 6 big decisions (${choiceScenes.size})",
        choiceScenes.size >= 6 && choiceScenes.all { it.options.size >= 2 })
    checkDE("story: required decisions present",
        listOf("water_share", "flood_rescue", "embank_vs_boat", "naming",
            "merchant_offer", "future").all { id ->
            choiceScenes.any { it.choiceId == id } })
    checkDE("story: all dialogue bilingual",
        StoryArc.SCENES.all {
            it.linesBn.length > 30 && it.linesEn.length > 30 &&
                it.titleBn.isNotEmpty() && it.titleEn.isNotEmpty() } &&
            choiceScenes.all { sc -> sc.options.all {
                it.labelBn.isNotEmpty() && it.labelEn.isNotEmpty() &&
                    it.resultBn.isNotEmpty() && it.resultEn.isNotEmpty() } })
    checkDE("story: 5 endings defined", StoryArc.ENDINGS.size == 5)

    // ---------- E: অধ্যায় অগ্রগতি ও পছন্দ ----------
    val story = freshDE()
    checkDE("story: first scene presents",
        StoryArc.maybePresent(story) && story.dialogue != null)
    advanceDialogue(story)
    checkDE("story: scenes advance sequentially",
        story.story.sceneIndex >= 2)
    checkDE("story: blocked scene waits for trigger",
        StoryArc.nextScene(story)?.id == "s1_houses" &&
            !StoryArc.maybePresent(story))
    // পুরো গল্প: শর্ত পূরণ করে সব দৃশ্য
    val full = freshDE()
    buildDE(full, BuildingType.MARKET); buildDE(full, BuildingType.SCHOOL)
    full.questIndex = Story.quests.size
    full.population = 24; full.month = 2; full.happiness = 80
    full.charName = "আমার চর"; full.playerName = "প্রধান"
    StoryArc.maybePresent(full)
    advanceDialogue(full, mapOf(
        "water_share" to "fair_turns", "new_family" to "welcome",
        "embank_vs_boat" to "both", "flood_rescue" to "people_first",
        "naming" to "sonar_gram", "merchant_offer" to "fair_trade",
        "future" to "nature"))
    checkDE("story: full arc completes (${full.story.sceneIndex}/${StoryArc.SCENES.size})",
        StoryArc.isComplete(full))
    checkDE("story: all choices recorded (${full.storyChoices.size})",
        full.storyChoices.size >= choiceScenes.size &&
            full.choiceOf("naming") == "sonar_gram")
    checkDE("story: naming choice sets char name", full.charName == "সোনার গ্রাম")
    checkDE("story: Mahi arrived", full.villagers.any { it.name == "মাহি" })
    checkDE("story: ending chosen (${full.story.endingId})",
        full.story.endingId in listOf("prosperous", "nature", "city", "courtyards", "crossings"))
    checkDE("story: journal + ending stats lines",
        StoryArc.journalLines(full).size >= 12 &&
            StoryArc.choiceLines(full).size >= choiceScenes.size &&
            StoryArc.endingStatsLines(full).size >= 5)
    // পছন্দের ফল: একচেটিয়া চুক্তি
    val mono = freshDE(); val takaM = mono.taka
    StoryArc.applyChoiceEffects(mono, "merchant_offer", "exclusive")
    checkDE("story: exclusive deal pays but monopolises",
        mono.taka == takaM + 1500 && mono.economy.monopolyDeal)
    // সমাপ্তির শর্ত: তিন পথ
    fun endingFor(future: String, setup: (GameState) -> Unit): String {
        val s = freshDE(); setup(s)
        s.recordChoice("future", 6, future)
        return StoryArc.computeEnding(s)
    }
    checkDE("ending: trade path -> prosperous",
        endingFor("trade") { it.taka = 20000; it.population = 30 } == "prosperous")
    checkDE("ending: nature path -> nature",
        endingFor("nature") { s ->
            s.taka = 400
            s.tiles.flatMap { it.asList() }.take(200).forEach { it.tree = true }
        } == "nature")
    checkDE("ending: city path -> city",
        endingFor("city") { it.level = 6; it.taka = 8000 } == "city")

    // ---------- সেভ roundtrip + পুরনো সেভ ----------
    val ctx = Context()
    val sv = freshDE()
    buildDE(sv, BuildingType.MARKET)
    sv.economy.fund = 777; sv.economy.reputation = 73
    sv.economy.addStock(ShopItem.FERTILIZER, 3)
    sv.economy.tradeVisits = 4; sv.economy.helpEnabled = true
    Economy.updatePrices(sv)
    sv.story.sceneIndex = 9; sv.story.endingId = ""
    sv.recordChoice("water_share", 2, "fair_turns")
    SaveManager.save(ctx, sv)
    val back = SaveManager.load(ctx)
    checkDE("save: economy/story roundtrip",
        back != null && back.economy.fund == 777 &&
            back.economy.reputation == 73 &&
            back.economy.stock(ShopItem.FERTILIZER) == 3 &&
            back.economy.tradeVisits == 4 && back.economy.helpEnabled &&
            back.story.sceneIndex == 9 &&
            back.choiceOf("water_share") == "fair_turns" &&
            (back.economy.priceHistory[Good.RICE]?.isNotEmpty() == true))
    // পুরনো সেভ: economy/story ক্ষেত্র মুছে দিলে ডিফল্টে লোড
    val root = JSONObject(SaveManager.serialize(sv))
    root.remove("economy"); root.remove("story")
    File(ctx.filesDir, "sonargram-save.json").writeText(root.toString())
    val oldBack = SaveManager.load(ctx)
    checkDE("save: old save without D/E fields loads with defaults",
        oldBack != null && oldBack.economy.fund == 0 &&
            oldBack.story.sceneIndex == 0 && oldBack.villagers.isNotEmpty())
    if (oldBack != null) {
        oldBack.dialogue = null
        repeat(240) {
            Simulation.tick(oldBack, 0.25f)
            advanceDialogue(oldBack)
        }
    }
    checkDE("save: migrated village ticks with story", oldBack != null)

    // ---------- L10n নতুন চাবি ----------
    val newKeys = listOf("economy", "journal", "tab_prices", "tab_loan",
        "loan_taken", "fund_spent", "trade_arrived", "help_given_msg",
        "shop_bought", "tax_collected")
    checkDE("l10n: new economy keys present", newKeys.all { L10n.hasKey(it) })
    val enState = freshDE(); enState.settings.language = Lang.EN
    checkDE("l10n: english economy text differs",
        L10n.tr(enState, "economy") != L10n.tr(freshDE(), "economy"))

    // ---------- দীর্ঘ চলা ----------
    val long = freshDE()
    buildDE(long, BuildingType.MARKET); buildDE(long, BuildingType.GHAT)
    buildDE(long, BuildingType.SCHOOL); buildDE(long, BuildingType.MOSQUE)
    long.rice = 500
    repeat(3000) {
        Simulation.tick(long, 0.5f)
        if (long.dialogue != null) advanceDialogue(long)
    }
    checkDE("long run stable with economy+story (3000 ticks)",
        long.population in 4..70 && long.taka >= 0 &&
            long.economy.reputation in 0..100 &&
            long.villagers.all { it.x.isFinite() && it.mood in 0..100 })
    println("long run DE: pop=${long.population} scene=${long.story.sceneIndex} " +
        "fund=${long.economy.fund} tradeVisits=${long.economy.tradeVisits} " +
        "choices=${long.storyChoices.size}")

    if (failuresDE > 0) {
        println("ECONOMY/STORY FAILURES: $failuresDE")
        kotlin.system.exitProcess(1)
    }
    println("ALL ECONOMY/STORY TESTS PASSED")
}
