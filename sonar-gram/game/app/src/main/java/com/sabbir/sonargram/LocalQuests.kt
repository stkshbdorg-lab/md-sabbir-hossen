package com.sabbir.sonargram

import com.sabbir.sonargram.BuildingType.*

/** Independent, village-local chains. Each fallback is a permanent main quest milestone. */
object LocalQuests {
    enum class Goal(val label: Words, val amount: (GameState) -> Int) {
        STALL(Words("বাজার বানাও", "Build a market"), { it.countBuilt(MARKET) }),
        WALL(Words("বাঁধ বানাও", "Build embankments"), { it.countBuilt(EMBANK) }),
        DOCK(Words("ঘাট বানাও", "Build a landing"), { it.countBuilt(GHAT) }),
        FISH(Words("পোনা ছেড়ে মাছ তোলো", "Stock a pond and harvest fish"), { it.fishHarvested }),
        CROP(Words("পাকা ফসল তোলো", "Harvest ripe fields"), { it.harvested }),
        WELL(Words("নলকূপ বসাও", "Install a tubewell"), { it.countBuilt(TUBEWELL) }),
        STORE(Words("গুদাম বানাও", "Build a warehouse"), { it.countBuilt(WAREHOUSE) }),
        HOUSEHOLD(Words("ঘর বানাও", "Build houses"), { it.countBuilt(HOUSE) }),
        TREE(Words("চারা লাগাও", "Plant saplings"), { it.stats.treesPlanted }),
        TEA(Words("চায়ের দোকান বানাও", "Build a tea stall"), { it.countBuilt(TEASTALL) }),
        HEALTH(Words("চিকিৎসা কেন্দ্র বানাও", "Build a clinic"), { it.countBuilt(CLINIC) }),
        EXPORT(Words("নৌকায় পণ্য বেচো", "Sell cargo by boat"), { it.voyages.revenue.signum() }),
        IMPORT(Words("নৌকায় পণ্য কেনো", "Buy goods by boat"), { it.voyages.imported.signum() }),
        CLASS(Words("স্কুল বানাও", "Build a school"), { it.countBuilt(SCHOOL) })
    }

    data class Task(val id: String, val goal: Goal, val target: Int, val fallback: Int,
                    val title: Words, val line: Words, val done: Words, val change: Change) {
        val announced = "ask.$id"
        val flag = "won.$id"
        fun met(g: GameState) = goal.amount(g) >= target || g.questIndex >= fallback
        fun progress(g: GameState, en: Boolean = L10n.isEn(g)): String {
            fun n(i: Int) = if (en) i.toString() else bn(i)
            val count = n(minOf(goal.amount(g), target)) + "/" + n(target)
            val alt = n(minOf(g.questIndex, fallback)) + "/" + n(fallback)
            return (if (en) goal.label.en else goal.label.bn) + " " + count + (if (en) " or finish main goals " else " অথবা মূল লক্ষ্য শেষ করো ") + alt
        }
    }
    // Keep the original twelve tasks, including their saved identifiers.
    private val originals = mapOf(
        "nodi_par" to listOf(
            Task("nodi_rope", Goal.STALL, 1, 4, Words("দড়ির এপাশে হাট", "Market behind the line"),
                Words("বীণা বাটখারাটা নামালেন পাড় বেয়ে। ‘গত হাটে এখানে পাট শুকিয়েছে। আজ এক হাত জল। বেচাকেনার জায়গা পিছিয়ে নিই।’",
                    "Bina lowered a weight over the bank. ‘Last market day we dried jute here. Now there's a foot of water. Let's move trade inland.’"),
                Words("হাটের দড়িটা টানতেই পাটের প্রথম গাঁট খুলল আলম। শুকনো পাটের দামও ভালো।",
                    "Once the line was secure, Alam opened the first bale. Dry jute fetched a good price."), Change(sales = 75)),
            Task("nodi_bend", Goal.WALL, 2, 10, Words("দুই বাঁকে পাহারা", "Watch both bends"),
                Words("‘উজানে মাটি চাপা দিলেই তো ভাটির বাঁকটা খাবে। দুই মাথা দেখার লোক চাই।’ বীণা দড়িতে দুটো গিঁট দিলেন।",
                    "‘Save the upper bank and the river might bite downstream. Watch both ends.’ Bina tied two knots in the line."),
                Words("দুই মাথার মাপ মিলল। ভাঙা কিনারার মাল রাতের আগেই সরে গেল।",
                    "The measurements agreed. The last goods came off the crumbling bank before nightfall."), Change(bank = 24, reputation = 2)),
            Task("nodi_float", Goal.DOCK, 1, 11, Words("চলন্ত আড়ত", "The travelling depot"),
                Words("‘বাবার আড়ত সরাতে পারিনি। এবার আড়তটাই নৌকায় তুলব। কোথায় ভিড়বে বলো?’",
                    "‘I couldn't move Father's depot. This time the depot itself goes aboard. Where can we tie up?’"),
                Words("প্রথম চালানের বস্তায় বীণা লিখলেন ঠিকানা। নদীপাড়, যেখানে আজ দড়ি বাঁধা।",
                    "Bina marked the first sack with an address. Riverside, wherever the rope is tied today."), Change(sales = 125, boat = 18))
        ),
        "bil_par" to listOf(
            Task("bil_leaf", Goal.FISH, 1, 7, Words("পাতার নিচে", "Under the lilies"),
                Words("ময়না জসিমের জালটা তুলে ধরলেন। ‘শাপলার তলায় সব পোনা। পুকুরে মাছ বড় করি, ততদিন এই কোণ ছাড়ো।’",
                    "Moyna lifted Josim's net. ‘It's all fry under these lilies. Raise fish in a pond and give this corner a rest.’"),
                Words("প্রথম ঝুড়ি উঠতেই জসিম বিলের মুখ থেকে জাল সরাল। ময়না নিজে জালটা শুকোতে দিলেন।",
                    "With the first basket ashore, Josim took his net off the inlet. Moyna hung it up to dry."), Change(mood = 2, sales = 40)),
            Task("bil_stem", Goal.STALL, 1, 8, Words("এক আঁটি শাপলা", "A bundle of stems"),
                Words("‘ফুল রেখে ডাঁটা বেচলে চলবে কদিন? মাছ আর শাপলা আলাদা দরে উঠুক।’ আলমকে ডাকলেন ময়না।",
                    "‘Stems alone won't feed us for long. Give fish and lilies their own prices.’ Moyna called Alam over."),
                Words("শাপলার আঁটির সঙ্গে ছোট মাছের ঝুড়ি। দুটোই নিল হাটের প্রথম ক্রেতা।",
                    "Lily stems beside a basket of small fish. The first shopper took both."), Change(sales = 90, bond = Bond("alam", "josim", 7))),
            Task("bil_nursery", Goal.FISH, 3, 10, Words("জালহীন সকাল", "A morning without nets"),
                Words("‘সব মিলিয়ে তিনবার পুকুর থেকে তুলতে পারলে এক সকাল বিলে জাল ফেলতে হবে না।’ ময়না পাতায় তিনটা ফুটো করলেন।",
                    "‘If the ponds yield three baskets in all, the wetland gets a whole morning without nets.’ Moyna pierced a leaf three times."),
                Words("ফাঁকা জালে শিশির। শাপলা পাতার নিচে রুপোলি ঝিলিক দেখে ভাইকে ডাকলেন ময়না।",
                    "Dew hung on an empty net. Moyna called her brother over to see the silver flicker under the leaves."), Change(reputation = 5, mood = 4))
        ),
        "lobon_char" to listOf(
            Task("salt_mark", Goal.WELL, 1, 8, Words("কলসিতে সাদা দাগ", "A white ring"),
                Words("শ্যামল কলসির গা দেখালেন। ‘লবণ শুকিয়ে আছে। নলকূপ বসিয়ে নমুনা পাঠাই। ফল না আসা পর্যন্ত মিঠা পানি আনবে খেয়া।’",
                    "Shyamol pointed at the salt crust. ‘Let's sink a well and send a sample. Until the results come, the ferry brings fresh water.’"),
                Words("নমুনা গেল। রোজিনা খেয়ার কলসিতে নীল দাগ দিল, যাতে সেচের পানির সঙ্গে গুলিয়ে না যায়।",
                    "The sample went off. Rojina marked the ferry pitchers blue to keep them apart from irrigation water."), Change(boat = 12, mood = 2)),
            Task("salt_roof", Goal.STORE, 1, 9, Words("টিনের চালে বৃষ্টি", "Rain on tin"),
                Words("‘মা টিনের কিনার ভাঁজ করে দিতেন। বড় ছাদ পেলে এক পশলা বৃষ্টিতেই কত পানি ধরা যায়!’ শ্যামল নালা মাপলেন।",
                    "‘Mother folded the edge of the tin. Think how much rain one big roof could catch!’ Shyamol measured a gutter."),
                Words("ঢাকনা দেওয়া পাত্রে বৃষ্টির পানি জমল। ফাতেমা বীজতলার পালা লিখে রাখল।",
                    "Rain filled the covered tanks. Fatema wrote out a watering rota for the seedbeds."), Change(bond = Bond("fatema", "rojina", 8), rice = 8)),
            Task("salt_crop", Goal.CROP, 6, 11, Words("নোনার পাশে সবুজ", "Green beside the salt"),
                Words("‘মিঠা পানির ভাগে অল্প অল্প করে ফলাও। ছয় জমির ফসল গুনে তবে পাশের পাড়ায় নালা বসাব।’",
                    "‘Use each turn of fresh water on a small plot. After six harvests we'll fit gutters for the neighbours.’"),
                Words("প্রথম নালার মাপটা নিয়ে পাশের পাড়ায় গেলেন শ্যামল। এবার তাঁর মাকে কলসি বয়ে যেতে হবে না।",
                    "Shyamol took his gutter pattern next door. His mother could finally put her pitcher down."), Change(rice = 12, reputation = 5))
        ),
        "haor_par" to listOf(
            Task("haor_rice", Goal.CROP, 4, 6, Words("পানির আগে ধান", "Rice before the water"),
                Words("তুলি বইয়ের নৌকা খালি করল। ‘পানি উঠলে এই মাঠেই বৈঠা পড়বে। আগে কাটা ধান ঘরে নিই।’",
                    "Tuli emptied the library boat. ‘Soon we'll be rowing across this field. Let's get the rice home first.’"),
                Words("ধান নামিয়ে নৌকা ঝাড়ল সবাই। পাতার ফাঁকে একটা শিষ পেয়ে তুলি বইয়ে রেখে দিল।",
                    "They swept the hull after unloading. Tuli pressed a stray ear of rice between the pages."), Change(rice = 10)),
            Task("haor_class", Goal.CLASS, 1, 8, Words("ভাসমান হাজিরা", "A floating register"),
                Words("‘স্কুলের খাতাটা নৌকায় চাই। বর্ষায় বাড়ি বাড়ি গিয়ে হাজিরা নেব।’ তুলি একখানা শুকনো বাক্স খুলল।",
                    "‘Lend me the school register. I'll take attendance door to door in the rains.’ Tuli opened a dry box."),
                Words("শুকনো বাক্সে খাতা আর চক। ধান কাটার দলের দুজনও পড়তে নাম লেখাল।",
                    "Chalk and register went into the box. Two of the harvest hands signed up for lessons too."), Change(mood = 3, reputation = 2)),
            Task("haor_dock", Goal.DOCK, 1, 11, Words("বর্ষার পাঠঘাট", "A monsoon classroom"),
                Words("‘বাতাস উঠলে মাঝহাওরে পড়া চলে না। গ্রামে বাঁধা নৌকাতেই ক্লাস বসাই।’ তুলি লম্বা দড়ি চাইল।",
                    "‘When the wind rises, we can't hold class out on the haor. Let's tie up in the village.’ Tuli asked for a long rope."),
                Words("ঘাটে বাঁধা নৌকায় প্রথম পাঠ। তুলি বই খুলতেই ধানের শিষটা পড়ল ঠিক পুরনো মাঠের ছবির ওপর।",
                    "First lesson aboard. Tuli opened her book and the ear of rice fell right on a picture of the old fields."), Change(boat = 24, mood = 4))
        )
    )

    // A choice changes the next playable chapter as well as the last page.
    data class Route(val id: String, val label: Words, val result: Words, val effect: Change,
                     val task: Task, val ending: Words, val epilogue: Words) {
        val option = StoryArc.Option(id, label.bn, label.en,
            result.bn + "\n" + reward(effect, false), result.en + "\n" + reward(effect, true))
    }

    class Chain(val map: String, val speaker: String, val title: Words, val opening: List<Task>,
                val decision: Words, val question: Words, val first: Route, val second: Route,
                val closing: List<Task>, val prize: Change) {
        val key = "local.$map"
        val finished = "end.$map"
        val size = opening.size + 1 + closing.size
        val choice = StoryArc.Scene(key, 0, speaker, decision.bn, decision.en,
            question.bn, question.en, choiceId = key, options = listOf(first.option, second.option))
        fun route(id: String?) = when (id) {
            first.id -> first
            second.id -> second
            else -> null
        }
        fun picked(g: GameState) = route(g.choiceOf(key))
        private val left = opening + first.task + closing
        private val right = opening + second.task + closing
        fun chapters(g: GameState) = when (picked(g)) {
            first -> left
            second -> right
            else -> opening // Never show the unchosen chapter.
        }
        fun heading(t: Task, index: Int, en: Boolean) = if (en)
            "Chapter $index/$size · " + t.title.en else "অধ্যায় " + bn(index) + "/" + bn(size) + " · " + t.title.bn
    }

    private fun reward(c: Change, en: Boolean) = buildList {
        fun show(b: String, e: String, n: Int) {
            if (n > 0) add(if (en) "$e +$n" else b + " +" + bn(n))
        }
        show("টাকা", "Taka", c.sales)
        show("টোকেন", "Tokens", c.tokens)
        show("সুনাম", "Reputation", c.reputation)
        show("মন", "Mood", c.mood)
        show("ধান", "Rice", c.rice)
        show("সম্পর্ক", "Bond", c.bond?.delta ?: 0)
        if (c.boat > 0) add(if (en) "Boat repair ≥ " + c.boat + " days" else "নৌকা মেরামত অন্তত " + bn(c.boat) + " দিন")
        if (c.bank > 0) add(if (en) "Bank protection ≥ " + c.bank + " days" else "বাঁধের সুরক্ষা অন্তত " + bn(c.bank) + " দিন")
    }.joinToString(" · ")

    val chains = MapStories.all(originals).associateBy { it.map }
    fun current(g: GameState) = chains[g.mapId]?.chapters(g)?.firstOrNull { it.flag !in g.story.flags }

    fun next(g: GameState): StoryPage? {
        val chain = chains[g.mapId] ?: return null
        if (chain.finished in g.story.flags) return null
        val task = current(g)
        if (task == null) {
            val route = chain.picked(g) ?: return StoryPage(chain.choice) { /* recorded by StoryArc.choose */ }
            val title = Words("সমাপ্তি · " + route.ending.bn, "Ending · " + route.ending.en)
            val body = Words(route.epilogue.bn + "\n" + reward(chain.prize, false),
                route.epilogue.en + "\n" + reward(chain.prize, true))
            return WorldStory.page(chain.finished, chain.speaker, title, body) {
                if (it.story.flags.add(chain.finished)) chain.prize.applyTo(it)
            }
        }
        val ask = task.announced !in g.story.flags
        if (!ask && !task.met(g)) return null
        val n = chain.chapters(g).indexOf(task) + 1
        val title = Words(chain.heading(task, n, false), chain.heading(task, n, true))
        if (ask) {
            val body = Words(task.line.bn + "\n" + task.progress(g, false), task.line.en + "\n" + task.progress(g, true))
            return WorldStory.page(task.announced, chain.speaker, title, body) { it.story.flags.add(task.announced) }
        }
        val body = Words(task.done.bn + "\n" + reward(task.change, false), task.done.en + "\n" + reward(task.change, true))
        return WorldStory.page(task.flag, chain.speaker, title, body) {
            if (it.story.flags.add(task.flag)) task.change.applyTo(it)
        }
    }

    /** Current objective first. History is reconstructed from saved flags and the actual route. */
    fun journal(g: GameState): List<String> = buildList {
        val c = chains[g.mapId] ?: return@buildList
        val en = L10n.isEn(g)
        val route = c.picked(g)
        val tasks = c.chapters(g)
        val t = current(g)
        val ended = c.finished in g.story.flags
        add(c.title.inGame(g) + " · " + StoryCast.name(g, StoryArc.character(c.speaker)))
        if (t != null) {
            add("▶ " + c.heading(t, tasks.indexOf(t) + 1, en))
            add(t.progress(g))
            add(t.line.inGame(g))
        } else if (route == null) {
            val progress = L10n.num(g, tasks.size) + "/" + L10n.num(g, c.size)
            add((if (en) "▶ Chapters completed " else "▶ সম্পন্ন অধ্যায় ") + progress + " · " + c.decision.inGame(g))
            add(c.question.inGame(g))
            add(if (en) "Choose in the village dialogue." else "গ্রামের সংলাপে সিদ্ধান্ত নাও।")
        } else if (!ended) {
            add(if (en) "▶ Read the ending in the village dialogue." else "▶ গ্রামের সংলাপে সমাপ্তি পড়ো।")
        } else {
            add((if (en) "✓ Ending · " else "✓ সমাপ্তি · ") + route.ending.inGame(g))
            add(route.epilogue.inGame(g))
            add(reward(c.prize, en))
        }
        for ((i, chapter) in tasks.withIndex()) {
            if (i == c.opening.size && route != null) {
                add("✓ " + c.decision.inGame(g) + " → " + route.label.inGame(g))
                add(c.question.inGame(g))
                add(if (en) route.option.resultEn else route.option.resultBn)
            }
            if (chapter.flag !in g.story.flags) break
            add("✓ " + c.heading(chapter, i + 1, en))
            add(chapter.line.inGame(g))
            add(chapter.done.inGame(g))
            add(reward(chapter.change, en))
        }
    }
}
