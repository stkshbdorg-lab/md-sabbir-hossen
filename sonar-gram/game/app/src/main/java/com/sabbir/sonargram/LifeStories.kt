package com.sabbir.sonargram

/** Biographical text is independent of the plot journal. A dated family event
 * only unlocks the corresponding chapter once it exists in this village. */
object LifeStories {
    enum class Stage(val bn: String, val en: String) {
        CHILDHOOD("জন্ম ও শৈশব","Birth and childhood"), YOUTH("বেড়ে ওঠা","Growing up"),
        WORK("কাজ","Working life"), MARRIAGE("বিয়ে","Marriage"),
        CHILDREN("সন্তান","Children"), ELDER("বৃদ্ধ বয়স","Later years"), MEMORY("স্মৃতি","In memory"), PORTRAIT("কাহিনির পরিচয়","Story portrait")
    }
    data class Part(val stage: Stage, val text: String)
    data class Book(val title: String, val parts: List<Part>)
    data class Memory(val id: Int, val name: String, val age: Int, val spouse: String?, val children: List<String>)
    private data class Profile(val en: String, val chapters: List<Words>)
    private fun profile(en: String, vararg lines: String): Profile {
        val chapters = lines.map { line -> val (bn, english) = line.split('|'); Words(bn,english) }
        require(chapters.size == 6)
        return Profile(en, chapters)
    }
    private fun Words.localized(g: GameState) = if (L10n.isEn(g)) en else bn
    private fun name(g: GameState, bn: String): String = if (L10n.isEn(g))
        primary[bn]?.en ?: supporting[bn]?.first ?: bn.removePrefix("হাট:") else bn.removePrefix("হাট:")

    private fun family(g: GameState, v: Villager): Memory {
        val partner = Living.spouseOf(g,v)?.name ?: g.relationships.firstOrNull {
            it.kind == RelationKind.SPOUSE && (it.aId == v.id || it.bId == v.id)
        }?.let { r -> g.lifeMemories.firstOrNull { it.id == if (r.aId == v.id) r.bId else r.aId }?.name }
        val children = g.relationships.filter { it.kind == RelationKind.PARENT && it.aId == v.id }.mapNotNull { r ->
            g.villagerById(r.bId)?.name ?: g.lifeMemories.firstOrNull { it.id == r.bId }?.name
        }
        return Memory(v.id,v.name,v.age,partner,children)
    }

    fun remember(g: GameState, v: Villager) {
        if (g.lifeMemories.size >= 256) g.lifeMemories.removeAt(0)
        g.lifeMemories.add(family(g,v))
    }

    fun person(g: GameState, v: Villager): Book {
        val record = if (v is Guest || v is Worker) Memory(v.id,v.name,v.age,null,emptyList()) else family(g,v)
        val key = if (v is Guest && v.haatSlot >= 0) "হাট:${v.name}" else v.name
        return book(g,record,title = if (v is Worker) v.displayName(g) else name(g,key),key = key, preview = v is Worker || v is Guest)
    }
    fun cast(g: GameState, c: StoryArc.Character): Book {
        val key = c.villagerName ?: c.name
        return g.villagers.firstOrNull { it.name == c.villagerName }?.let { person(g,it) }
            ?: g.lifeMemories.lastOrNull { it.name == c.villagerName }?.let { memorial(g,it) }
            ?: book(g,Memory(0,key,c.age,null,emptyList()),title=StoryCast.name(g,c),preview=true)
    }
    fun memorial(g: GameState, m: Memory): Book = book(g,m,true)

    private fun book(g: GameState, m: Memory, dead: Boolean = false, title: String = name(g,m.name), key: String = m.name, preview: Boolean = false): Book {
        val en = L10n.isEn(g)
        val story = primary[key] ?: secondary(key)
        val parts = mutableListOf<Part>()
        fun add(stage: Stage, tail: String = "") {
            val p = story.chapters[stage.ordinal].localized(g)
            parts.add(Part(stage,if (tail.isEmpty()) p else "$p\n\n$tail"))
        }
        add(Stage.CHILDHOOD)
        if (m.age >= 12) add(Stage.YOUTH)
        if (m.age >= 18) add(Stage.WORK)
        m.spouse?.let { partner ->
            val spouse = name(g,partner)
            add(Stage.MARRIAGE, if (en) "Spouse recorded in the village journal: $spouse." else "গ্রামের খাতায় জীবনসঙ্গীর নাম $spouse।")
        }
        if (m.children.isNotEmpty()) {
            val children = m.children.joinToString(if (en) ", " else " ও ") { name(g,it) }
            add(Stage.CHILDREN, if (en) "The family welcomed $children." else "পরিবারে এসেছে $children।")
        }
        if (m.age >= 60) add(Stage.ELDER)
        if (preview) {
            for (stage in Stage.entries.take(6)) if (parts.none { it.stage == stage }) {
                val label = if (en) "Possible future" else "আগামী দিনের সম্ভাবনা"
                parts.add(Part(stage,"$label\n" + story.chapters[stage.ordinal].localized(g)))
            }
            parts.sortBy { it.stage.ordinal }
        }
        if (dead) parts.add(Part(Stage.MEMORY, if (en) "$title died at age ${m.age}. The village keeps these pages for the people who remember."
            else "$title ${bn(m.age)} বছর বয়সে মারা গেছেন। যাঁরা তাঁকে মনে রাখেন, তাঁদের জন্য গ্রাম এই পাতাগুলো রেখে দিয়েছে।"))
        return Book(title,parts)
    }

    data class Entry(val title: String, val open: () -> Book)
    fun entries(g: GameState): List<Entry> = buildList {
        for (c in StoryArc.CHARACTERS) add(Entry(StoryCast.name(g,c)) { cast(g,c) })
        val castNames = StoryArc.CHARACTERS.mapNotNull { it.villagerName }.toSet()
        for (v in g.villagers.filter { it.name !in castNames } + g.workers + g.guests) {
            val title = if (v is Worker) v.displayName(g) else name(g,if(v is Guest && v.haatSlot >= 0) "হাট:${v.name}" else v.name)
            add(Entry(title) { person(g,v) })
        }
        for (m in g.lifeMemories) add(Entry(name(g,m.name)) { memorial(g,m) })
    }

    private val primary = mapOf(
        "রহিম" to profile("Old Rahim",
            "রহিমের জন্মের রাতে উঠানে নৌকা বাঁধা ছিল। জল নেমে গেলে দরজার চৌকাঠে দাগ দেখে বাবা বলতেন, নদীর উচ্চতা মনে রাখতে হয়। রহিম নিজের মাপটাও তার পাশে কাটত, যত দিন না দুটো দাগ মুখোমুখি হলো।|A boat was tied in the yard the night Rahim was born. After the water fell, his father kept the high mark on the doorpost. Rahim carved his own growing height beside it until the two marks met.",
            "প্রথম ভাঙনে সে বাঁশের বেড়া বাঁচাতে গিয়ে দেরি করেছিল। এক বৃদ্ধা ডাক দিলে বেড়া ভাসিয়ে তার হাত ধরল। পরের বার পাড়ে ফাটল দেখে সবার আগে সে নৌকা আনতে গেল।|During the first collapse he wasted time trying to save the bamboo fence. When an old woman called, he let it drift and took her hand. The next time cracks opened, he went for the boat first.",
            "নতুন চরে ঘর তুলতে এসে সে নিজের খুঁটি ফেরত খুলল। জমি উঁচু ছিল, কিন্তু অসুস্থ লোকের নৌকা ওঠার পথ আটকে যেত। বেড়া পিছিয়ে দিয়ে বাকিদেরও ঘাটের পথ খোলা রাখতে বলল।|On the new char he pulled up his own stakes. The site was high, but his fence would block the boat that carried sick people. He moved the fence back and asked the others to leave a way to the landing.",
            "ঘর বাঁধার পর সে বুঝল কোন স্মৃতি নেবে তা একা ঠিক করতে পারে না। একখানা সিন্দুক দুজনে খালি করল। অর্ধেক জায়গা রইল বীজের জন্য, অর্ধেক রইল চিঠি আর কাপড়ের জন্য।|Once they had a household, he learned that he could not decide alone what to carry. They emptied a trunk together. Half went to seed, the rest to letters and clothes.",
            "বাড়ির ছোটদের উচ্চতার দাগ এবার ভেতরের চৌকাঠে কাটল। যে দাগটা আর মাপার লোক নেই, সেটাও ঘষে মুছল না। ডাক পড়লে ছোটদের পুরনো আর নতুন দুই ভিটার কথাই বলত।|He put the children's height marks on the inside doorpost this time. He left one mark even after there was no one to measure against it. When asked, he told the children about both homesteads.",
            "শেষ ভাঙনে চৌকাঠটি চলে গেল। এখন কারও ঘর উঠলে দাগ কাটার আগে রহিম জিজ্ঞেস করেন, পানির চিহ্ন কোথায় রাখবে? তাঁর হাতে ছুরি কাঁপে, তাই প্রথম আঁচড়টা দেন ঘরের কনিষ্ঠ মানুষটি।|The last collapse took the post. When a house goes up now, Rahim asks where its people will keep the flood mark. His knife hand shakes, so the youngest person in the house makes the first notch."),
        "করিমা" to profile("Grandmother Karima",
            "করিমা জন্মেছিল লাউয়ের মাচার নিচে ছায়া পড়া এক ঘরে। বোন শুকনো বীজ কানের কাছে নেড়ে শব্দ শুনিয়েছিল। সেরা বীজ বলতে চকচকে দানা বুঝত সে, যতক্ষণ না সেই ঝকঝকে দানাগুলোই পচে গেল।|Karima was born in a room shaded by a gourd trellis. Her sister shook dry seeds beside her ear. Karima thought the shiny ones were best until those very seeds rotted.",
            "দুই বর্ষা ধরে সে এক মুঠো বীজ মাটির ভাঁড়ে, আরেক মুঠো শুকনো কাপড়ে রাখল। অঙ্কুর বের হলে দুই ঢিবি গুনে খাতায় লিখল। বোনের দেওয়া শেষ লাউয়ের বীজে তারপর লাল সুতো বাঁধল।|For two monsoons she stored one handful in a clay pot and another in dry cloth. When they sprouted she counted both beds. Then she tied red thread around the seeds of the last gourd her sister gave her.",
            "চরে প্রথম বীজ ধার চাইতে এলে করিমার হাত থেমে গেল। শেষে শর্ত দিলেন, ফলনের সেরা দুটো দানা ফেরত দরকার, বাকিটা ধার নয়। খারাপ ফলন হলে কী হবে, সেটাও আগে ঠিক করলেন।|When someone first asked to borrow seed on the char, Karima's hand stopped. She asked for two good seeds from the harvest and called the rest a gift. She agreed in advance what they would do if the crop failed.",
            "নতুন সংসারের প্রথম হাঁড়ির চাল শেষ হলে তিনি বীজের পুঁটলি আলাদা করে রাখলেন। সঙ্গীর সঙ্গে ঠিক করলেন, ক্ষুধার দিনে পুঁটলি খোলার আগে দুজনেই প্রতিবেশীর দরজায় যাবেন।|When the new household ran out of rice, she put the seed bundle aside. She and her partner agreed to ask their neighbours together before opening it on a hungry day.",
            "শিশুদের হাতে বীজ দিতে গিয়ে করিমা তাদের জমি নিজে বেছে দেননি। একদল রোদে আর একদল ছায়ায় বুনল। যে জমিতে কিছুই উঠল না, তার গল্পও নবান্নের খাতায় জায়গা পেল।|When Karima handed seed to the children she let them choose the ground. Some sowed in sun and others in shade. Even the bed where nothing came up earned a page in the harvest book.",
            "দানা ধরার শক্তি কমে এলে তিনি ভাঁড়ে রং দিয়ে চিহ্ন করলেন। কখন কোনটা খুলতে হবে তা মুখে মুখে শেখান। লাল সুতোর গিঁটটা এখন অন্য কেউ খোলে, করিমা পাশে বসে দেখেন।|When her grip weakened she marked the pots in colour and taught their season aloud. Someone else unties the red thread now. Karima sits close enough to watch."),
        "জসিম" to profile("Josim",
            "জসিমের জন্মের খবর ঘাটে পৌঁছেছিল ভোরের মাছের ঝুড়ির সঙ্গে। চোখ খুলে দড়ির গিঁট চেনার আগেই সে বুঝত, নৌকা ফিরলে বাবা বাঁশের খুঁটিতে কীভাবে একবার ঠোকেন।|News of Josim's birth reached the landing with the morning fish baskets. Before he knew a single knot he knew the tap his father made on the bamboo post when the boat came in.",
            "বাবার নৌকা ডোবার পর জালটা সে শুকাতে দেয়নি। তলার সুতো পচে যাওয়ায় যখন প্রথম বড় মাছ পালাল, সে নতুন সুতো ঢোকাল। বাবার জিনিস অক্ষত রাখতে গিয়ে তার ব্যবহার হারাতে চায়নি।|After his father's boat sank, Josim left the rescued net folded wet. When a rotten strand cost him his first big fish, he threaded in new cord. Preserving his father's net meant keeping it useful.",
            "বর্ষায় সে দিনের ধরা কমিয়ে ঘাটে নৌকা রাখল। এক রাতে পুকুরের জাল ফেলে স্রোতে আটকে থাকা দুইজনকে নামাল। পরদিন খালি মাছের ঝুড়ির তলায় প্রতিবেশীরা চাল রেখে গিয়েছিল।|In the monsoon he cut his catch short and kept the boat by the landing. One night he abandoned the pond net to bring two stranded people ashore. Next morning the neighbours had left rice in his empty fish basket.",
            "সংসারের প্রথম বাজেটে জাল কেনার টাকা বেশি রেখেছিল জসিম। তার সঙ্গী খরার দিনের হিসাব বার করলে সে নিজের অঙ্ক কাটল। বাকি টাকা দুজনের কাজের ঝুঁকি বুঝে ভাগ হলো।|Josim put too much aside for nets in their first household budget. When his partner showed him the dry-season figures, he crossed out his own sum. They divided the rest by the risks in both their trades.",
            "ছোট হাতটি যখন গিঁট শেখার জন্য এগিয়ে এল, জসিম একবার আবার কথা ঘোরাল। পরের দিন শুকনো উঠানে দড়ি পেতে শেখাল, যাতে ডাঙাতেই ভুল করার সুযোগ থাকে। স্কুলের বইয়ের পাশে দড়িটা রইল।|When a small hand reached for the knot lesson, Josim changed the subject one more time. The next day he laid out rope in the dry yard where mistakes were safe. The rope stayed beside the schoolbooks.",
            "বৈঠা অন্য হাতে দিয়ে জসিম ঘাটের শব্দ শোনেন। ফেরার ঠোকা না শুনলে তিনি একা নৌকা ছাড়েন না। দুজন তরুণকে নিয়ে আগে খবর পাঠান, তারপর জোয়ার দেখে বের হন।|Josim listens at the landing now that someone else takes the oar. A missing return tap used to send him straight onto the river. Now he sends word, finds two strong hands and waits for the tide."),
        "ফাতেমা" to profile("Fatema",
            "ধান মাপার কাঁসার বাটি ছিল ফাতেমার দোলনার পাশেই। ছোটবেলায় সে কুঁড়া আর চাল আলাদা করে বাটিতে তুলত। একদিন খেয়াল করল, হাতের চাপ বদলালেই এক বাটির ওজন বদলে যায়।|The brass rice measure sat beside Fatema's cradle. As a child she filled it with bran and then with grain. One day she noticed how a different pressure of the hand changed the weight of the same bowl.",
            "মজুরির ধান আধ সের কম পাওয়ার দিন সে চুপ করে ফিরেছিল। পরের কাটায় নিজের মাপ নিয়ে মাঠে গেল। যে মেয়ে পাশে দাঁড়িয়ে ভয় পাচ্ছিল, তার বস্তাটিও মেপে দিল।|When her wages came half a seer short she went home in silence. At the next harvest she brought her own measure. She checked the bag of the girl standing nervously beside her too.",
            "প্রথম নিজের জমি পেয়ে সে পাশের খেতের পানি আটকে দিতে পারত। বদলে আইলে বসে সূর্য ডোবার আগে সবার পালা লিখল। তার নিজের পালা শেষ হলে সে-ই প্রথম বাঁশের ছিপি খুলে দিল।|On her first plot she could have kept the water from the next field. Instead she took down everyone's turn on the bund before sunset. When her own turn ended she was first to pull the bamboo plug.",
            "বিয়ের পরে ফাতেমা বলেছিল মাছের দর আর ধানের দর আলাদা পাতায় থাকবে, খাবারের চাল থাকবে এক হাঁড়িতে। ঝড়ের দিন কার আয় বেশি তা নিয়ে আর প্রশ্ন করতে হয়নি।|Fatema said fish and rice could have separate ledger pages after the wedding, but food would go into one pot. On storm days it saved them from asking whose earnings counted for more.",
            "পড়ার খাতা ভিজে যাওয়ার পর সে চুলার আঁচে পাতা শুকিয়েছিল। অঙ্কে অর্ধেক সেরের হিসাব দেখিয়ে বলল, আগের ভুলটা তুমি ধরতে পারলে আমার কাজটাও এগোবে।|When the schoolbook got wet she dried the pages near the stove. She put half a seer into a sum and said that catching her old mistake would help her in the field too.",
            "হাঁটু ব্যথায় আইলে নামা কমেছে। পানি ছাড়ার হিসাবটি এখন বড় হরফে লেখা হয়। নতুন কেউ ভুল পালায় খুললে ফাতেমা চেঁচান না, দাগের পাশে তার নাম লিখে পরের পালাটা একসঙ্গে দেখেন।|Bad knees keep her off the bund. The water schedule goes up in large writing now. When a newcomer opens the gate at the wrong time, Fatema writes their name beside the mark and watches the next turn with them."),
        "আলম" to profile("Alam",
            "আলমের দোলনা ঝুলত দোকানের চালের বস্তার ওপর। হাঁটতে শিখে তেল আর গুড়ের দাম গুলিয়ে প্রথম খদ্দেরকে বেশি ফেরত দিল। বাবা ভুলটা ঢাকেননি, দুজন মিলে আবার গুনলেন।|Alam's cradle hung above rice sacks in the shop. Once he could walk he confused the prices of oil and molasses and gave his first customer too much change. His father counted it over with him in full view.",
            "বাকির খাতা পোড়ার ধোঁয়া উঠতে দেখে সে ভাবল নগদ ছাড়া আর কিছু ধরবে না। পরে পাশের বাড়ির বৃদ্ধা গুড় কিনতে এসে অর্ধেক দাম দিতে পারলেন। আলম দেয়ালে চক দিয়ে তাঁর নাম লিখল, কত দিন সময় আছে তাও লিখল।|When their credit book burned, Alam vowed to deal only in cash. Then an elderly neighbour came with half the money for molasses. He chalked her name on the wall and wrote down the time they had agreed.",
            "বাইরের পাইকারের অগ্রিমে দোকান ভরে যেত। আলম কাগজে একচেটিয়া কারবারের লাইনটি পড়ে দাম বলার আগে থামল। সেদিন সে খাতা খুলে রাখল যাতে বিক্রেতারাও সব শর্ত পড়তে পারেন।|An outside wholesaler's advance could fill the shop. Alam stopped before naming a price when he reached the line about exclusive trade. He left the whole agreement open for the sellers to read.",
            "সংসারে মজুতের চাবি ভাগ করার দিন সে একটা বাড়তি চাবি বানিয়েছিল। সঙ্গী বললেন ওজনের তালিকাটিও বাইরে ঝুলবে। সেই তালিকাই দোকানের প্রথম স্থায়ী সাইন হয়ে গেল।|He had an extra key cut when they divided the household stores. His partner insisted that the list of weights go up outside too. It became the shop's first permanent sign.",
            "ছোটরা দোকান সাজাতে গিয়ে দামি কৌটো সামনে রেখেছিল। আলম প্রথমে বাধা দিল, তারপর তাদের সঙ্গে দিনভর দেখে লিখল, কোন জিনিস খুঁজতে লোকে বারবার ফিরে আসে। পরদিন চাল আর লবণ হাতের কাছে গেল।|The children displayed the expensive jars out front. Alam began to object, then spent a day with them logging what people came back to find. Next morning rice and salt were within reach.",
            "চোখে কম দেখেন বলে আলম খাতা কানে শুনে মেলান। সপ্তাহে একদিন ঋণীরা এসে নিজেদের এন্ট্রি পড়েন। ভুল ধরা পড়লে খাতায় কাটাকুটি থেকে যায়, সেই দাগের জন্যই তিনি নতুন খাতা কেনেন না।|Alam checks his ledger by ear now that his eyesight is poor. Once a week customers with credit read their own entries. Corrections stay crossed out in plain view; he won't buy a fresh book to hide them."),
        "নূরজাহান" to profile("Nurjahan",
            "নূরজাহানের জন্মের নাম লেখা হয়েছিল ধানের বস্তার উল্টো পিঠে। মা টিপসই দিলে সে বর্ণের পাশে গোল ছাপ এঁকে মানে জিজ্ঞেস করত। সন্ধ্যায় দুজন মিলেই কুপির আলোয় ওই কাগজ ধরতেন।|Nurjahan's birth name was written on the back of a rice sack. When her mother signed with her thumb, she drew round marks beside the letters and asked what they meant. They held the scrap up to the lamp together.",
            "শহরে পড়ার খরচ তোলার জন্য সে সেলাই করত। ছুটি শেষে ফেরার সময় চাকরির আবেদনটা ব্যাগেই রেখেছিল। প্রথম বেতন থেকে মাকে যে কলমটা দিল, পরের চিঠিতে সেই কলমের সই এল।|She sewed to pay for her studies in town. On her last trip back she left a city job application in her bag. She gave her mother a pen from her first pay and saw its signature on the next letter.",
            "গাছতলার পাঠে বর্ষায় মাটি ভিজে গেলে নূরজাহান উপস্থিতির খাতা হাতে করে গ্রামের উঁচু উঠানগুলোয় গেল। যে ছেলেটি নৌকা চালায়, তার ফেরার সময় ধরে পরদিনের পাঠ বসাল।|When rain flooded the lessons under the tree, Nurjahan carried the attendance book around the higher courtyards. She scheduled the next lesson around the boy who had to bring the ferry home.",
            "বিয়ের পরে সন্ধ্যার পড়া নিয়ে বাড়িতে আপত্তি উঠেছিল। দুজনে সপ্তাহের দিন ভাগ করে কাজের খাতা রান্নাঘরে রাখল। পড়ার সময়ে কে হাঁড়ি নামাবে, তা তখন আগে থেকেই জানা থাকত।|After the wedding, evening lessons caused an argument at home. They divided the duties by day and left the schedule in the kitchen. Whoever would take the pot off the fire knew it in advance.",
            "নিজের সন্তান ভুল বানানে গাছের নাম লিখে আনলে নূরজাহান শুধু লাল দাগ দেননি। গাছের নিচে নিয়ে পাতার নাম শুনলেন, তারপর একসঙ্গে বানান মিলিয়ে স্কুলের বাগানে নতুন ফলক বসালেন।|When her child misspelled a tree's name she didn't just mark it red. They stood under the tree and listened to what people called it. Then they checked the spelling and hung a new sign in the school garden.",
            "তিনি অবসর নেওয়ার দিন শিশুরা মায়ের সই করা পুরনো চিঠিখানি বের করল। নূরজাহান তাদের বললেন, যার লেখা ধীর, পাঠে তার জন্য সময় রেখে দেবে। চিঠিটি তারা পাঠঘরের দরজায় টাঙাল।|On the day she retired, the children brought out her mother's signed letter. Make time in your lessons for anyone who writes slowly, she told them. They pinned the letter by the classroom door."),
        "সেলিম" to profile("Selim",
            "ভাঙা গলুই ঘরে এনে তার পাশে সেলিমের দোলনা বেঁধেছিলেন মা। ঘাটে ঘুমিয়ে পড়লে বৈঠায় দুবার ঠুকে ডাকতেন। সেলিম একদিন জল থেকে উত্তর শুনে বুঝল পাশের ডিঙির মাঝিও একইভাবে বাড়ি ডাকেন।|Selim's mother tied his cradle beside an old prow brought ashore. When he fell asleep at the landing she tapped twice on the oar. Once the next dinghy answered. Another boatman called his family home the same way.",
            "প্রথম একা খেয়ায় সে সোজা জল দেখে পথ ধরেছিল। মা তীরের বাঁশ বাঁকতে দেখিয়ে বললেন স্রোত তলায় কেমন বইছে। পরের বার সেলিম দেরি মেনে বাঁক ধরে গেল।|On his first solo ferry trip he aimed for what looked like straight water. His mother pointed to the bent bamboo along the shore and explained what was moving underneath. Next time he took the bend and accepted the delay.",
            "বর্ষায় নৌকায় উঠে কে আগে যাবে তা নিয়ে ঝগড়া হলে সেলিম খবরের বস্তা নামিয়ে বসার জায়গা বাড়াল। ফিরতি নৌকায় সে চিঠিগুলো তুলল, আর ঘাটে দেরির কারণ নিজেই জানাল।|When people argued over places in the monsoon ferry, Selim put the mail sacks ashore to make more room. He took the letters on the return trip and explained the delay at the landing himself.",
            "সংসারের রাতে দূরের খেয়ার ডাক এলে সে দরজা থেকে ফেরত এল। দুজনে ঘাটে দিনের শেষ নৌকার সময় ঝুলিয়ে দিল। জরুরি ডাকের জন্য দুই ঠোকা রেখে বাকি ডাকগুলো ভোর পর্যন্ত অপেক্ষা করত।|One night he came back from the door when the far landing called. They posted a time for the last ferry. Two taps stayed the emergency signal, while ordinary calls waited until dawn.",
            "সেলিম শিশুর হাতে বৈঠা দেওয়ার আগে ঘাটে লোক গুনতে বসাল। যে দিন ও নিজে থেকে ফেরার পথে আবার গুনল, সে ডিঙির মুখ ঘুরিয়ে দিয়ে বলল এবার কলসির পাশ দিয়ে ধীরে চালাও।|Selim had the child count people on the landing before touching an oar. The day they remembered to count again on the way home, he turned the dinghy round and let them steer slowly past the water jars.",
            "হাতের জোর কমলে সেলিম রাতে ঘাটের বাতি রাখতেন। নতুন মাঝি সময় ভুল করলে তিনি ফিরতি জোয়ারের হিসাব কাঠে চক দিয়ে আঁকতেন। একদিন তাঁর বলা বাঁক ছাপিয়ে নতুন চর উঠল, দুজনে নকশাটি বদলালেন।|When his grip weakened Selim tended the landing lamp. If a new boatman misread the time he chalked the return tide on a plank. A sandbar once rose over the bend he remembered, and they revised the map together."),
        "রোজিনা" to profile("Rojina",
            "রোজিনার জন্মের পর মা হাঁড়িতে পানি গরম করতে বলেছিলেন, আর বারান্দার সবাই প্রথমবার নির্দেশ শুনলেন। ছোট্ট রোজিনা সেই হাঁড়ির পাশে তোয়ালে ভাঁজ করে রাখত, এমনকি কারও অসুখ না থাকলেও।|After Rojina was born, her mother called for hot water and everyone on the veranda obeyed. Little Rojina folded towels beside that pot even when nobody was sick.",
            "মায়ের সঙ্গে প্রথম দূরের বাড়ি গিয়ে সে প্রশ্ন করতে লজ্জা পেয়েছিল। রোগিণী নিজেই বললেন, কোথায় ব্যথা আগে জিজ্ঞেস করো। রোজিনা পরের দিন থেকে খাতায় নিজের অনুমানের আগে রোগীর কথা লিখত।|On her first long visit with her mother she was afraid to ask questions. The patient spoke up and told her to ask where it hurt first. Rojina began writing patients' words above her own guesses.",
            "জল উঠলে সে শোবার ঘরের বদলে উঁচু ঘাটে পরিষ্কার কাপড় রাখল। কাউকে একা রেখে যাওয়ার আগে পাশের লোকটির নাম খাতায় লিখত। যত রোগী তত বিছানা জোটেনি বলে সে খালি চালাঘরের মালিককে ডেকে আনল।|As the water rose she put clean cloth on the high landing instead of in the bedrooms. Before leaving a patient she wrote down who would stay. When they ran out of beds she found the owner of an empty shed.",
            "বিয়ের পর রোজিনার রাতের ডাকের খাতায় ছুটির ঘর খালিই থাকত। সঙ্গীর সঙ্গে কথা বলে সে পড়শি দুইজনকে পালা শেখাল। সেই প্রথম তাদের সংসারে একটা রাত আগাম নির্ধারিত হলো।|The days-off column stayed empty after her wedding. After talking it over with her partner she trained two neighbours to take shifts. For the first time their household could count on an evening in advance.",
            "সন্তান জ্বরের রাতে সে নিজের মাপ একবার ভুল পড়েছিল। পাশের মানুষটিকে খাতা দেখতে দিল। পরে কাজে গিয়েও অসুস্থ শিশুর বাড়িতে আরেকজনের পড়া মিলিয়ে নেওয়ার অভ্যাস চালু করল।|On the night her child had a fever she misread a measurement. She gave someone else the notebook to check. Back at work she made it a habit to get a second reading at children's bedsides.",
            "আগের মতো দীর্ঘ পথ হাঁটতে পারেন না বলে উঠানের সামনে বসেন রোজিনা। শিক্ষানবিশেরা রাতের খাতা এনে পড়ে শোনায়। কোথায় ছুটির ঘর ফাঁকা দেখে তিনি জিজ্ঞেস করেন, ওই রাত তোমার পাশে কে থাকবে?|Rojina sits in the courtyard now that long walks are hard. Apprentices bring the night ledger and read it aloud. Whenever the days-off column is blank she asks who will stand beside them that night."),
        "মাহি" to profile("Mahi",
            "খালার উঠানে মাহি বাড়ি ফেরার রাস্তা কাঠি দিয়ে আঁকত। বৃষ্টিতে নদী মুছে গেলে সে কাঁদেনি, শুকনো বারান্দায় দ্বিতীয় পথ আঁকল। নৌকা চরে ভিড়লে প্রথম জানতে চাইল এই জায়গার নাম কী।|Mahi drew routes home with a stick in her aunt's yard. When rain washed away the river she drew a second route on the dry veranda. When her boat reached the char she asked its name before anything else.",
            "বড় হতে হতে মাহির মানচিত্রে স্কুলের পাশের কাঁঠালগাছ আর ডুবে যাওয়া হাঁটার পথ আলাদা চিহ্ন পেল। বন্ধুর দাদু নকশা পড়তে পারেন না দেখে সে প্রতিটি বাঁকে গাছের ছবি আঁকল।|As Mahi grew, the jackfruit tree by the school and the footpath that went under water got separate marks on her map. When a friend's grandfather couldn't read it she drew a tree at every turn.",
            "কাজের প্রথম জরিপে সে শুধু দ্রুত পথ লিখেছিল। বর্ষার দিন হাঁটতে কষ্ট হয় এমন একজনকে সঙ্গে নিয়ে আবার গেল। তারপর থেকে প্রতিটি পথে কোথায় বসা যায়, তারও দাগ দিল।|On her first surveying job she marked only the quickest route. During the rains she walked it again with someone who tired easily. Afterwards every route had marks for places to sit down.",
            "সংসারের ঠিকানা আঁকতে বসে দুজনে বুঝল তাদের বাড়ি বলতে দুই রকম জায়গা মনে পড়ে। মাহি কাগজ উল্টে সঙ্গীর নকশা রাখল। খামে দুটো নকশাই ভাঁজ করে পাঠানো হলো।|Drawing their household's address made them realize each pictured a different home. Mahi turned the sheet over for her partner's map. They folded both maps into the envelope.",
            "সন্তান যখন কাগজে ভুল জায়গায় ঘাট আঁকল, মাহি কাটেনি। দুজনে সেখানে গিয়ে দেখল শীতে সত্যিই নৌকা ওঠে। নতুন সংস্করণে দুই ঋতুর জন্য আলাদা ঘাট রইল।|When her child drew the landing in the wrong place, Mahi left it alone. They walked there and found that boats really did land there in winter. The next edition showed two seasonal landings.",
            "হাতের রেখা কাঁপলেও মাহি নকশায় নদীর পথ দাগান। তরুণদের মানচিত্রের পেছনে তারিখ দিতে বলেন। বদলে যাওয়া চরকে ভুল বলার আগে আগের বছরের ভাঁজটা খুলে দেখেন।|Mahi still traces the river even when the line shakes. She tells young surveyors to date the back of every drawing. Before calling a changed shoreline an error she unfolds last year's map."),
        "ব্যবসায়ী গফুর" to profile("Gofur",
            "গফুরের শৈশব কেটেছে আড়তের বরফগলা পানির পাশে। একদিন দেরি করে ঝুড়ি সরিয়ে সে দেখল পচা মাছও ভালো মাছের মতোই ভারী। বাড়িতে ফিরেই দুই ধরনের ক্ষতি আলাদা করে গুনল।|Gofur grew up beside meltwater running out of the depot. When he moved a basket too late he found that spoiled fish weighed as much as fresh. At home he counted those two kinds of loss separately.",
            "নিজের প্রথম চালান ঘাটে আটকে পচেছিল। তখন সে খালি নৌকা ভরে ফেরানোর প্রতিজ্ঞা করল। নবীন মাঝি লিখিত সময় চাইলে গফুর প্রথমে হাসল, পরে নিজের ক্ষতি মনে করে লিখে দিল।|His first shipment spoiled while waiting at the landing. He swore to keep his boats full. When a young boatman asked for the schedule in writing he laughed, remembered his loss, and wrote it down.",
            "চরের জন্য যে দাম নিয়ে গফুর এসেছিল, তার সঙ্গে বাঁধা ছিল একচেটিয়া শর্ত। খাতা ঘুরিয়ে ধরে সে দেখল কেন চাষিরা দামের বদলে বের হওয়ার পথ জিজ্ঞেস করছে। পরের দরপত্রে ফেরার শর্তটাও যোগ করল।|Gofur brought the char a handsome price tied to an exclusive deal. Once he turned the book round he saw why farmers asked about the way out instead of the price. His next offer included a way to leave.",
            "সংসারে বাজারের ক্ষতিকে খাবারের ঘাটতি দিয়ে ঢাকতে গিয়েছিল গফুর। সঙ্গী দুটো খাতা পাশাপাশি খুলে দিলে সে নিজের হাতেই সেই লেনদেন কাটল। জরুরির চালের দর আর বাকিতে ধরা হলো না।|Gofur tried to cover a trading loss with the household food budget. His partner opened both ledgers side by side and he struck out the transaction himself. Emergency rice stayed out of the credit column.",
            "শিশু দাঁড়িপাল্লায় কাঁচা মাছ আর শুকনো মাছ তুলে আপন মনে দাম বলছিল। গফুর ওজন থামিয়ে তাকে ফেরত নেওয়া পণ্য দেখাল। পোড়া লটের জন্য কার মজুরি কাটবে, সে সিদ্ধান্ত সবাই মিলে লিখল।|A child at the scales named prices for raw fish and dried fish. Gofur stopped the weighing to show them the returned goods. They worked out together whose pay would cover a spoiled lot.",
            "গফুর এখন ঘাটে বসে খালি নৌকা গোনেন। কোনো নৌকা ফাঁকা দেখে আর তাড়াহুড়ো করে মাল চাপান না। মাঝির কাছে জোয়ারের খবর শুনে পরের চালানের তালিকায় খালি ঘরও রাখেন।|Gofur counts empty boats from a seat at the landing now. He no longer rushes to fill every hold. He listens to the boatman about the tide and leaves an empty line in the next shipment ledger."),
        "মহাজন কাদের" to profile("Kader",
            "কাদেরের মা বন্যায় রসিদ হারিয়ে একই ধার দুবার শোধ করেছিলেন। কাদের তখন শুকনো দেয়ালে তারিখ লিখে রাখত। মা তাকে শিখিয়েছিলেন যে দেয়ালের দাগটাও সাক্ষী ছাড়া একদিন হারিয়ে যায়।|Kader's mother paid a debt twice after a flood took her receipt. He began putting dates on a dry wall. She told him the mark on the wall could disappear too if nobody else had seen it.",
            "বড় হওয়ার সময় সে হাটে দুটো নকল করার কাজ নিল। প্রথম ভুলে অঙ্ক বড় হয়ে গেলে নিজের মজুরি থেকে দিল। তারপর প্রতিটি পাতায় ধারগ্রহীতার কপির জন্য জায়গা রাখল।|As a young man he copied market accounts in duplicate. When his first error inflated a bill he paid the difference from his own wages. Thereafter every page left space for the borrower's copy.",
            "এক পরিবার সময়মতো শোধ করতে এলে কাদেরের খাতায় অতিরিক্ত টাকা উঠেছিল। তাদের রসিদ মিলিয়ে সে ভুল ধরতে পেরেও কিছুক্ষণ চুপ ছিল। শেষে বাজারের সাক্ষীর সামনে নিজের যোগফল কাটল।|When a family came to pay on time he found an extra amount in his ledger. Their receipt showed the error, and he stayed quiet for an awkward moment. Then he corrected his sum in front of the market witness.",
            "নতুন সংসারের প্রথম হাঁস কেনার টাকা ধারখাতায় তুলতে গিয়েছিলেন কাদের। সঙ্গী বলে দিলেন ওই হাঁস একসঙ্গে পোষা হবে। তাঁরা হিসাব আলাদা করে সঞ্চয় কবে খুলবেন তা পাশের পাতায় লিখে রাখলেন।|Kader nearly entered their first duck into the loan ledger. His partner pointed out that they would be keeping it together. They split the accounts and set down a date to open their household savings instead.",
            "সন্তান খাতায় ভুল ধরিয়ে দিলে কাদের প্রথমে পুরনো খাতা ফেরত নিতে চাইলেন। পরে তাকেই বাজারের সামনে অঙ্কটা পড়তে দিলেন। পরের মাস থেকে ছেলে-মেয়েদের জন্যও বিনা খরচে হিসাব শেখানোর বিকেল রাখলেন।|When a child found a mistake, Kader's first instinct was to take the ledger away. Instead he let them read the sum aloud at the market. The next month he set aside an afternoon to teach accounts free to local children.",
            "চোখের ছানি পড়ার পর তিনি কাগজের বদলে কণ্ঠে হিসাব শোনেন। রসিদ লেখার আগে ধারগ্রহীতাকেই অঙ্ক বলতে বলেন। দেয়ালে যে দাগ ছিল তার গল্পটি তরুণ লেখকেরা এখন প্রথম দিন শোনেন।|After cataracts made paper difficult, Kader checked the accounts by ear. He asks the borrower to say the amount before a receipt is written. Young clerks hear the story of the wall mark on their first day."),
    )

    private val supporting by lazy { LifeStoryProfiles.all }
    private fun secondary(key: String) = supporting[key]?.let { Profile(it.first,it.second) } ?: unknown
    internal fun registeredNames(): Set<String> = primary.keys + supporting.keys
    internal fun chapters(g: GameState, key: String): List<String> =
        (primary[key] ?: secondary(key)).chapters.map { it.localized(g) }

    private val unknown = profile("Villager",
        "এই গ্রামের খাতায় তাঁর জন্মের দিন নেই। পুরনো ভিটার কথা উঠলে তিনি নদীর ওপারটি দেখান।|The village journal has no record of the birth date. Asked about the old home, this resident points across the river.",
        "বর্ষা শেষে নিচের পথ ছেড়ে উঁচু আইল ধরে স্কুলে যাওয়া শিখেছিলেন। একদিন পাড়ার ছোটদেরও সঙ্গে নিলেন।|After the rains, the high bund became the way to school. One day the younger neighbours were invited along.",
        "কাজ শেষে প্রথম বিকেলের মজুরি থেকে তিনি এক মুঠো বীজ সরিয়ে রাখলেন। সেটি পরের মৌসুমে বোনার কথা ছিল।|The first afternoon's work paid for a handful of seed, put away until the next sowing.",
        "দুজনের সংসার হলে উঠানে দ্বিতীয় পিড়ি উঠল। ঝড়ের দিন চুলা কোথায় সরবে, তাঁরা একসঙ্গে ঠিক করলেন।|A second stool appeared in the yard. Together they chose where the stove should move in a storm.",
        "ছোট হাতটি প্রথম হাটের থলে ধরেছিল। ফেরার সময় সে নিজেই চাল মেপে রান্নাঘরে রাখল।|A small hand carried the market bag for the first time. At home the child measured out the rice and put it away.",
        "শেষ বর্ষার খবর নিতে তিনি দূরে যান না। গ্রামের লোকেরাই বিকেলে পিড়ি পেতে নদীর কথা বলতে আসে।|There is no need to go far for news of the latest monsoon. Neighbours bring their stools over and talk about the river.")
}
