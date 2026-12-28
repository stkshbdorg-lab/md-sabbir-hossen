package com.sabbir.sonargram

import com.sabbir.sonargram.LocalQuests.Goal.*
import com.sabbir.sonargram.LocalQuests.Task
import java.io.File
import java.util.zip.GZIPInputStream

private fun GameState.reopen128() = checkNotNull(SaveManager.parseForTest(SaveManager.serialize(this)))

// Exercise the two boat transactions through the game economy. For the remaining
// goals, supply completed buildings and cumulative counters like the simulation.
private fun satisfy128(g: GameState, t: Task) {
    fun build(kind: BuildingType) {
        while (g.countBuilt(kind) < t.target) {
            val tile = g.tiles.asSequence().flatMap { it.asSequence() }.first {
                it.type == TileType.GRASS && !it.tree && g.buildingAt(it.x, it.y) == null
            }
            g.buildings.add(Building(kind, tile.x, tile.y).apply { progress = 1f })
        }
    }
    when (t.goal) {
        STALL -> build(BuildingType.MARKET)
        WALL -> build(BuildingType.EMBANK)
        DOCK -> build(BuildingType.GHAT)
        WELL -> build(BuildingType.TUBEWELL)
        STORE -> build(BuildingType.WAREHOUSE)
        CLASS -> build(BuildingType.SCHOOL)
        TEA -> build(BuildingType.TEASTALL)
        HEALTH -> build(BuildingType.CLINIC)
        HOUSEHOLD -> build(BuildingType.HOUSE)
        TREE -> g.stats.treesPlanted = t.target
        FISH -> g.fishHarvested = t.target
        CROP -> g.harvested = t.target
        EXPORT -> { g.economy.tradeDockedDays = 1; Economy.sellExport(g, Good.RICE, 1) }
        IMPORT -> { g.economy.tradeDockedDays = 1; Economy.buyImport(g, ShopItem.SALT) }
    }
    require(g.questIndex == 0 && t.met(g)) { t.id }
}

private fun bilingual128(w: Words) = w.bn.any { it in 'অ'..'হ' } && w.en.any { it in 'a'..'z' } &&
    w.en.none { it in 'ঀ'..'৿' } && w.bn != w.en

private fun balances128(g: GameState, change: Change = Change()) = listOf(
    g.works.wallet.balance() + change.sales.toBigInteger(), g.works.wallet.tokens + change.tokens.toBigInteger(),
    g.rice + change.rice, minOf(100, g.happiness + change.mood),
    minOf(100, g.economy.reputation + change.reputation),
    maxOf(g.economy.boatRepairDays, change.boat), maxOf(g.economy.embankBoostDays, change.bank),
    g.economy.businessIncomeMonth + change.sales
)

private fun route128(chain: LocalQuests.Chain, path: LocalQuests.Route) {
    val name = "v128 " + chain.map + "/" + path.id
    var g = GameState().apply {
        mapId = chain.map; generate(); month = 1; day = 1; dialogue = null
        settings.language = Lang.BN
    }
    fun dismiss() { require(StoryArc.onDialogueDismissed(g)); g.dialogue = null }
    fun page(id: String): StoryPage {
        require(StoryArc.maybePresent(g)) { "$name missing $id" }
        val p = requireNotNull(g.story.extra)
        require(p.scene.id == id && p.scene.speakerId == chain.speaker) { "$name expected $id got " + p.scene.id }
        return p
    }
    require(StoryArc.maybePresent(g) && g.story.presentedScene == 0)
    dismiss()
    fun chapter(t: Task) {
        require(LocalQuests.current(g) == t && t.announced !in g.story.flags)
        val ask = page(t.announced)
        require(t.announced !in g.story.flags && t.line.inGame(g) in g.dialogue.orEmpty())
        require(t.progress(g) in WorldStory.journal(g) && t.progress(g) in g.dialogue.orEmpty())
        require(ask.scene.titleEn.startsWith("Chapter ") && ask.scene.titleBn.startsWith("অধ্যায় "))
        dismiss()
        require(!t.met(g) && LocalQuests.next(g) == null) { "$name ${t.id} skipped gate" }
        satisfy128(g, t)
        val done = page(t.flag)
        require(t.done.inGame(g) in g.dialogue.orEmpty() && t.flag !in g.story.flags)
        dismiss()
        val once = balances128(g)
        done.read(g)
        require(t.flag in g.story.flags && once == balances128(g))
    }
    chain.opening.forEach(::chapter)
    page(chain.key)
    check("$name blocks dismiss and unknown choice", !StoryArc.onDialogueDismissed(g) &&
        StoryArc.choose(g, "missing") == null && !g.hasChoice(chain.key))
    g = g.reopen128() // choice on screen but no commitment yet
    page(chain.key)
    require(chain.question.bn in g.dialogue.orEmpty())
    StoryArc.changeLanguage(g, Lang.EN)
    require(chain.question.en in g.dialogue.orEmpty())
    val expected = balances128(g, path.effect)
    val xp = g.xp
    val result = StoryArc.choose(g, path.id)
    check("$name exact effect, dialogue, XP and single commitment", result == path.option.resultEn &&
        StoryArc.choose(g, path.id) == null && balances128(g) == expected && g.xp == xp + 40 &&
        g.choiceOf(chain.key) == path.id && g.storyChoices.size == 1)
    StoryArc.changeLanguage(g, Lang.BN)
    require(g.dialogue == path.option.resultBn && StoryArc.choiceLines(g).any { path.label.bn in it })
    dismiss()
    g = g.reopen128()
    check("$name picked chapter survives reload", g.choiceOf(chain.key) == path.id &&
        LocalQuests.current(g) == path.task && g.story.sceneIndex == 1 && StoryThreads.votes(g) == (0 to 0))
    StoryArc.changeLanguage(g, Lang.EN)
    chapter(path.task)
    chain.closing.forEach(::chapter)
    page(chain.finished)
    require(chain.finished !in g.story.flags && path.epilogue.en in g.dialogue.orEmpty())
    g = g.reopen128() // closing the app before reading must leave the prize available
    val before = balances128(g)
    val prize = balances128(g, chain.prize)
    val ending = page(chain.finished)
    require(balances128(g) == before && g.works.wallet.tokens.signum() == 0)
    dismiss()
    ending.read(g)
    check("$name six objectives, exact one-time ending reward, main story unchanged",
        chain.chapters(g).all { it.flag in g.story.flags && it.announced in g.story.flags } &&
        chain.finished in g.story.flags && balances128(g) == prize && g.story.endingId.isEmpty() && g.story.sceneIndex == 1)
    g = g.reopen128()
    val other = if (path == chain.first) chain.second else chain.first
    check("$name saved bilingual journal contains only the chosen route", LocalQuests.next(g) == null &&
        g.works.wallet.tokens.toInt() == chain.prize.tokens && Lang.entries.all { lang ->
            StoryArc.changeLanguage(g, lang)
            val journal = WorldStory.journal(g).joinToString("\n")
            chain.title.inGame(g) in journal && path.result.inGame(g) in journal && path.epilogue.inGame(g) in journal &&
                other.epilogue.inGame(g) !in journal && other.task.line.inGame(g) !in journal &&
                chain.chapters(g).all { it.line.inGame(g) in journal && it.done.inGame(g) in journal } &&
                StoryArc.choiceLines(g).any { path.label.inGame(g) in it }
        })
}

private fun migration128() {
    // Generated using the unmodified 1.2.7 classes, LocalQuests.next/read and SaveManager.serialize.
    val raw = GZIPInputStream(File("tools/test/fixtures/map-stories-1.2.7.json.gz").inputStream()).bufferedReader().use { it.readText() }
    var village = checkNotNull(SaveManager.parseForTest(raw))
    check("v128 opens 1.2.7 five-village save", village.otherVillages.size == 4 && village.brokenVillages.isEmpty() &&
        village.story.sceneIndex == 4 && village.choiceOf("water_share") == "fair_turns" && LocalQuests.current(village)?.id == "char_heel")
    val old = mapOf(
        "nodi_par" to (listOf("nodi_rope", "nodi_bend", "nodi_float") to 6),
        "bil_par" to (listOf("bil_leaf", "bil_stem", "bil_nursery") to 3),
        "lobon_char" to (listOf("salt_mark", "salt_roof", "salt_crop") to 5),
        "haor_par" to (listOf("haor_rice", "haor_class", "haor_dock") to 2))
    for ((map, state) in old) {
        village = checkNotNull(Simulation.switchMap(village, map))
        val flags = state.first.flatMap { listOf("ask.$it", "won.$it") }
        val seen = flags.take(state.second).toSet()
        val expected = flags.getOrNull(state.second) ?: "local.nodi_par"
        val money = village.works.wallet.balance()
        check("v128 $map keeps legacy flags and resumes without replay", village.story.flags == seen &&
            LocalQuests.next(village)?.scene?.id == expected && village.works.wallet.balance() == money)
        if (map == "nodi_par") {
            village.day = 1; village.month = 1
            require(StoryArc.maybePresent(village) && StoryArc.choose(village, "loft") != null)
            require(village.works.wallet.balance() == money + 155.toBigInteger())
        }
    }
    village = checkNotNull(Simulation.switchMap(village.reopen128(), "nodi_par"))
    check("v128 parked village retains choice after second save", LocalQuests.current(village)?.id == "nodi_loft" &&
        village.otherVillages.values.none { it.hasChoice("local.nodi_par") } &&
        village.otherVillages.getValue("sonar_char").choiceOf("water_share") == "fair_turns")
}

// A village with a finished main arc can have lost its buildings to erosion.
// The permanent main milestones must still take it all the way to the new ending.
private fun catchUp128(c: LocalQuests.Chain) {
    val g = GameState().apply {
        mapId = c.map; generate(); month = 1; day = 1; dialogue = null
        questIndex = Story.quests.size; story.sceneIndex = StoryArc.SCENES.size
        story.endingId = "crossings"; story.endingSeen = true
        StoryThreads.beats.forEach { story.flags.add(it.flag) }
        (VillageCalendar.months + VillageCalendar.eid).forEach { story.flags.add(it.stamp(year)) }
    }
    repeat(14) {
        require(StoryArc.maybePresent(g))
        val choice = StoryArc.pendingChoice(g)
        if (choice != null) {
            require(choice.choiceId == c.key && StoryArc.choose(g,c.second.id) != null)
        }
        require(StoryArc.onDialogueDismissed(g))
        g.dialogue = null
    }
    val saved = g.reopen128()
    check("v128 " + c.map + " completed main save catches up with flags and main ending intact",
        c.finished in saved.story.flags && saved.story.flags == g.story.flags && saved.story.endingSeen &&
            saved.story.endingId == "crossings" && saved.choiceOf(c.key) == c.second.id && !StoryArc.maybePresent(saved))
}

fun v128Tests() {
    val stories = LocalQuests.chains.values
    check("v128 exact catalog, distinct narrators and titles", stories.size == 9 &&
        LocalQuests.chains.keys == Maps.CATALOG.map { it.id }.toSet() && stories.map { it.speaker }.distinct().size == 9 &&
        stories.map { it.title }.distinct().size == 9 && stories.all { StoryArc.character(it.speaker).id == it.speaker })
    val ids = mutableSetOf<String>()
    for (c in stories) {
        val paths = listOf(c.first, c.second)
        val tasks = c.opening + paths.map { it.task } + c.closing
        check("v128 ${c.map} bilingual chapters, goals, choices and endings", c.size == 6 && c.prize.tokens > 0 &&
            listOf(c.title, c.decision, c.question).all(::bilingual128) && c.first.effect != c.second.effect &&
            c.first.task.goal != c.second.task.goal && c.first.ending != c.second.ending && c.first.id != c.second.id &&
            paths.all { listOf(it.label, it.result, it.ending, it.epilogue).all(::bilingual128) &&
                it.epilogue.en.length > 100 && it.epilogue.bn.length > 100 } && tasks.all { t ->
                ids.add(t.id) && t.announced.length <= 40 && t.target > 0 && t.fallback in 1..Story.quests.size &&
                    listOf(t.title,t.line,t.done,t.goal.label).all(::bilingual128)
            })
        paths.forEach { route128(c, it) }
        catchUp128(c)
    }
    migration128()
}
