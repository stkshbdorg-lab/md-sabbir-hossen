package com.sabbir.sonargram

import com.sabbir.sonargram.BuildingType.*

/** Fictional 12 x 30 calendar. No system time, real holiday prediction or network. */
object VillageCalendar {
    data class Event(val id: String, val day: Int, val who: String, val friend: String,
                     val title: Words, val story: Words, val joy: Int, val income: Int,
                     val ready: (GameState) -> Boolean) {
        val prefix = "fair.$id."
        // The idle simulation checks the current month every frame. Reuse its key.
        private var recent: Pair<Int, String>? = null
        fun stamp(year: Int): String {
            val cached = recent
            if (cached != null && year == cached.first) return cached.second
            val key = prefix + year
            recent = year to key
            return key
        }
        fun due(g: GameState, start: Int) = g.day >= start && stamp(g.year) !in g.story.flags &&
            (g.day >= minOf(30, start + 4) || ready(g))
    }

    // Month order matches Story.months. Small gatherings can go ahead after four days.
    val months = listOf(
        Event("newyear", 1, "alam", "nurjahan", Words("পহেলা বৈশাখ", "Pohela Boishakh"),
            Words("আলম লাল খাতার প্রথম পাতাটা সাদা রাখল। নূরজাহান বলল, ‘ধার লিখবে না?’ ‘আজ আগে যারা আসে তাদের নাম লিখি। দেনা কালও লেখা যাবে।’",
                "Alam left the first page of his red ledger blank. ‘No debts?’ asked Nurjahan. ‘Let's write down our guests first. Debts can wait till tomorrow.’"), 3, 35) { it.population >= 4 },
        Event("mango", 5, "fatema", "dadi", Words("আমের ভাগ", "Mango day"),
            Words("ঝড়ে পড়া আমের ঝুড়ি নিয়ে ফাতেমা এল। করিমা টক মুখে দিয়ে হেসে ফেললেন। ‘আচারটা তোমার কাছে শিখব। বয়স হলেই কি সব জানা হয়?’",
                "Fatema brought a basket of windfalls. Karima puckered up and laughed. ‘Teach me your pickle recipe. You don't learn everything just by getting old.’"), 2, 25) { it.fruit > 0 },
        Event("rain", 3, "rojina", "josim", Words("প্রথম বর্ষার গান", "Welcoming the rain"),
            Words("টিনে বৃষ্টি। রোজিনা বাটিতে তাল দেয়। জসিমের গলা প্রথমে কাঁপছিল, শেষে তার একার গানেই উঠান ভরে গেল।",
                "Rain on tin. Rojina kept time on a bowl. Josim's voice trembled at first, then filled the yard all on its own."), 3, 15) { it.rain > 0.1f },
        Event("race", 8, "selim", "josim", Words("শ্রাবণের নৌকাবাইচ", "Monsoon boat race"),
            Words("শেষ বাঁকে জসিমের হাত থেকে বৈঠা ফসকে গেল। পাশের নৌকা থেকে সেলিম বাড়িয়ে দিল নিজেরটা। দুই নৌকা একসঙ্গে ফিরতেই তীরে দুবার উঠল জয়ধ্বনি।",
                "Josim lost his oar at the last bend. Selim reached across with his own. As both boats came home together the bank erupted in two great cheers."), 4, 85) { it.countBuilt(GHAT) > 0 },
        Event("raft", 6, "josim", "fatema", Words("ভেলার হাট", "Raft market"),
            Words("কলার ভেলায় সাজানো পেয়ারা। ফাতেমা একটা ভেঙে দেখে জসিম ভেতরে লবণ মরিচও গুঁজে দিয়েছে। সেই ভেলাতেই আজ সবচেয়ে ভিড়।",
                "Guavas on a banana raft. Fatema split one open. Josim had tucked salt and chilli inside. Their raft drew the biggest crowd."), 2, 50) { it.taka >= 200 },
        Event("puja", 10, "nurjahan", "alam", Words("পূজার শিউলি", "Shiuli flowers at Puja"),
            Words("ওপারের পূজামণ্ডপ থেকে ঢাক শোনা যায়। প্রতিমা দেখতে যারা যাবে তাদের পথ আলো করে দিল আলম। নূরজাহানের উঠানে যারা রইল তারা শিউলি গাঁথে, গল্প করে।",
                "Puja drums carried across the river. Alam lit the way for visitors to the pandal. Those who stayed in Nurjahan's yard strung night jasmine and traded stories."), 3, 40) { it.happiness >= 55 },
        Event("cut", 12, "fatema", "rahim", Words("ফসল কাটার উৎসব", "Harvest gathering"),
            Words("প্রথম আঁটি কাঁধে নিতেই ফাতেমা শুনল রহিমের ডাক। ‘আগে কাস্তে রাখো, তোমাদের ছবি আঁকবে ছেলেমেয়েরা।’ রোদে সবাই একটু সোজা হয়ে দাঁড়াল।",
                "As Fatema shouldered the first sheaf, Rahim called out. ‘Put down the sickles. The children want to draw you.’ Everyone stood a little taller in the sun."), 3, 65) { it.harvested >= 2 },
        Event("nobanno", 1, "dadi", "fatema", Words("নবান্নের প্রথম ভাত", "Nobanno, the first rice"),
            Words("নতুন চালের ভাপ ওঠে। করিমা নিজের থালার মাঝখানে গর্ত করে দুধ ঢাললেন। ‘আমার বোন এইভাবে খাইত।’ ফাতেমা পাশে আরেকটা থালা সাজাল।",
                "Steam rose from the new rice. Karima made a well and poured in milk. ‘My sister ate it like this.’ Fatema laid another plate beside hers."), 4, 45) { it.rice >= 10 },
        Event("poush", 15, "alam", "dadi", Words("পৌষ মেলার পিঠা", "Poush fair"),
            Words("করিমার ভাপা পিঠা ফুরিয়ে গেলে আলম মাটির বাঁশি বার করল। প্রথম ফুঁতেই হাঁসগুলো ছুটে এল। মেলার সবচেয়ে বেশি বিক্রি হলো সেই বেসুরো বাঁশি।",
                "When Karima ran out of steamed cakes, Alam tried a clay whistle. One puff brought the ducks running. The tuneless whistles outsold everything else at the fair."), 4, 50) { it.countBuilt(MARKET) > 0 },
        Event("quilt", 7, "rojina", "dadi", Words("কাঁথার আসর", "Quilting circle"),
            Words("পুরনো শাড়ির পাড় দিয়ে রোজিনা কাঁথায় নদী তুলল। করিমা বাঁকটা চিনে বললেন, ‘এইখানে একখানা বাড়ি সেলাই করো তো।’",
                "Rojina stitched a river from an old sari border. Karima recognised a bend. ‘Could you sew a little house just there?’"), 3, 20) { it.countBuilt(HOUSE) > 0 },
        Event("spring", 1, "selim", "rojina", Words("ফাল্গুনের হলুদ", "Spring yellow"),
            Words("রোজিনা সরিষা ফুলের মালা ঝোলাল বৈঠায়। সেলিম শুধাল, ‘আমার ভাগে?’ রোজিনা তার কানের পেছন থেকে একটা পাপড়ি বার করে দিল।",
                "Rojina garlanded the oar with mustard flowers. ‘And me?’ asked Selim. She plucked a single petal from behind his ear."), 3, 30) { it.mustard > 0 },
        Event("last", 26, "rahim", "alam", Words("চৈত্রসংক্রান্তির হাঁড়ি", "The last pot of the year"),
            Words("শেষ হাটে ফাটা হাঁড়িটাও কিনলেন রহিম। আলম অবাক। ‘তলায় ফুটো না থাকলে চারা বাঁচে?’ নতুন বছরের জন্য একমুঠো মাটি ভরলেন তিনি।",
                "At the year's last market Rahim even bought the cracked pot. Alam stared. ‘How else will a seedling drain?’ Rahim filled it with soil for the new year."), 2, 35) { it.population >= 12 }
    )
    val eid = Event("eid", 1, "rahim", "selim", Words("ঈদের সেমাই", "Eid vermicelli"),
        Words("ঈদের নামাজ শেষে রহিম ফিরলেন। সেলিমের খেয়ায় উঠল ঢাকনা দেওয়া বাটি। ‘ওপারে যে যার মতো দিন কাটাক, সেমাই যেন সবার ঘরে পৌঁছায়।’",
            "Rahim returned from Eid prayers. Selim loaded covered bowls onto the ferry. ‘However our neighbours spend the day, let's get some sweet vermicelli to every house.’"), 4, 25) { it.population >= 6 }

    fun eidDay(year: Int) = (52 - (year - 1) * 10).mod(360) // zero based in the game year
    fun next(g: GameState): StoryPage? {
        val day = eidDay(g.year)
        val regular = months[g.month]
        val e = when {
            regular.due(g, regular.day) -> regular
            day / 30 == g.month && eid.due(g, day % 30 + 1) -> eid
            else -> return null
        }
        val year = g.year
        val income = e.income
        val body = Words(e.story.bn + "\nমন +" + bn(e.joy) + " · বিক্রি +" + bn(income) + " টাকা · সম্পর্ক +৪ · টোকেন +" + bn(g.config.festivalTokenReward),
            e.story.en + "\nMood +" + e.joy + " · Sales +" + income + " taka · Bond +4 · Tokens +" + g.config.festivalTokenReward)
        return WorldStory.page(e.id, e.who, e.title, body) { state ->
            val flags = state.story.flags
            if (e.stamp(year) !in flags) {
                // Replace, never accumulate one flag per year.
                flags.removeAll { it.startsWith(e.prefix) }
                flags.add(e.stamp(year))
                state.works.wallet.earnTokens(state.config.festivalTokenReward)
                Change(e.joy, income, Bond(e.who, e.friend, 4)).applyTo(state)
            }
        }
    }

    fun journal(g: GameState): List<String> = buildList {
        val day = eidDay(g.year)
        fun row(m: Int, d: Int, e: Event) {
            val mark = if (e.stamp(g.year) in g.story.flags) "✓ " else if (m == g.month) "▶ " else "· "
            add(mark + L10n.monthLabel(g, m) + " " + L10n.num(g, d) + " — " + e.title.inGame(g))
        }
        months.forEachIndexed { m, e ->
            if (day / 30 == m && day % 30 + 1 < e.day) row(m, day % 30 + 1, eid)
            row(m, e.day, e)
            if (day / 30 == m && day % 30 + 1 >= e.day) row(m, day % 30 + 1, eid)
        }
        add(Words("এগুলো খেলার দিন। বাস্তব ধর্মীয় তারিখ আলাদা।", "These are game days. Actual religious dates vary.").inGame(g))
    }
}
