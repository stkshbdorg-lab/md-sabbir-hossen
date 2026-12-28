package com.sabbir.sonargram

import com.sabbir.sonargram.StoryArc.Scene

data class Words(val bn: String, val en: String) {
    fun inGame(g: GameState) = if (L10n.isEn(g)) en else bn
}

data class Bond(val a: String, val b: String, val delta: Int)

data class Change(val mood: Int = 0, val sales: Int = 0, val bond: Bond? = null,
                  val rice: Int = 0, val reputation: Int = 0, val boat: Int = 0, val bank: Int = 0,
                  val tokens: Int = 0) {
    fun applyTo(g: GameState) {
        if (tokens > 0) g.works.wallet.earnTokens(tokens)
        if (mood != 0) {
            StoryArc.moodAll(g, mood)
            g.happiness = (g.happiness + mood).coerceIn(5, 100)
        }
        if (sales > 0) {
            g.works.wallet.credit(sales)
            g.economy.businessIncomeMonth += sales
        }
        bond?.let {
            val a = StoryArc.character(it.a).villagerName ?: return@let
            val b = StoryArc.character(it.b).villagerName ?: return@let
            StoryArc.affinity(g, a, b, it.delta)
        }
        g.rice += rice
        val e = g.economy
        e.reputation = (e.reputation + reputation).coerceIn(0, 100)
        e.boatRepairDays = maxOf(e.boatRepairDays, boat)
        e.embankBoostDays = maxOf(e.embankBoostDays, bank)
    }
}

/** Only a live dialogue holds a Page. Commit once on acknowledgement, never on presentation. */
class StoryPage(val scene: Scene, val read: (GameState) -> Unit)

object WorldStory {
    fun page(id: String, speaker: String, title: Words, line: Words, read: (GameState) -> Unit) =
        StoryPage(Scene(id, 0, speaker, title.bn, title.en, line.bn, line.en), read)

    fun next(g: GameState): StoryPage? {
        if (g.story.sceneIndex == 0) return null // keep the landing first
        return VillageCalendar.next(g) ?: LocalQuests.next(g) ?: StoryThreads.next(g)
    }

    fun journal(g: GameState): List<String> = buildList {
        val en = L10n.isEn(g)
        add(L10n.mapName(g, g.mapDef()))
        addAll(LocalQuests.journal(g))
        add(if (en) "Village calendar · year " + g.year else "গ্রামের পঞ্জিকা · বছর " + L10n.num(g, g.year))
        addAll(VillageCalendar.journal(g))
    }
}
