package com.sabbir.sonargram

import com.sabbir.sonargram.StoryArc.Scene
import com.sabbir.sonargram.StoryArc.Option
import com.sabbir.sonargram.StoryArc.Trigger
import com.sabbir.sonargram.StoryArc.Trigger.*
import com.sabbir.sonargram.BuildingType.*

/** Each path has an immediate effect and a line and effect paid on a later page. */
object StoryThreads {
    data class Path(val option: Option, val now: Change, val later: Words, val payoff: Change)
    data class Decision(val key: String, val home: Path, val river: Path) {
        fun path(id: String?) = when (id) {
            home.option.id -> home
            river.option.id -> river
            else -> null
        }
    }
    private fun path(id: String, bn: String, en: String, result: Words, now: Change,
                     echo: Words, payoff: Change) =
        Path(Option(id, bn, en, result.bn, result.en), now, echo, payoff)

    val decisions = listOf(
        Decision("seed_care",
            path("courtyard", "উঠানে বীজঘর", "A seed room",
                Words("করিমা উঠানের মাঝখানে হাঁড়িটা রাখলেন। চাবি রইল ফাতেমার কাছে।",
                    "Karima set the jar in the courtyard and handed Fatema the key."),
                Change(bond = Bond("dadi", "fatema", 6)),
                Words("চাবি ফেরত দিতে এসে ফাতেমা দেখল, হাঁড়ির গায়ে দাদি তার নামও লিখেছেন।",
                    "When Fatema returned the key, she found her own name on Karima's jar."), Change(rice = 6)),
            path("boats", "দুই নৌকায় ভাগ", "Split the seed",
                Words("দুই মাঝি দুই আঁটি নিল। এক নৌকা ডুবলেও অন্যটায় বীজ থাকবে।",
                    "Two boatmen took a bundle each. If one boat sank, the other would still carry seed."),
                Change(boat = 5),
                Words("ওপার থেকে এক আঁটি লাল ধান এল বদলে। দাদি বললেন, ‘বীজেরও কুটুম আছে রে!’",
                    "Red rice came back in exchange. ‘Even seeds have kin across the river!’ Karima laughed."), Change(reputation = 3))),
        Decision("weighing",
            path("bench", "সবার পাল্লা", "Public scales",
                Words("আলম মুখ ভার করে পাল্লাটা বারান্দায় আনল। আজ থেকে যে কেউ মাপ মিলিয়ে নেবে।",
                    "Alam carried the scales outside with a scowl. Anyone could check the weight now."),
                Change(bond = Bond("alam", "fatema", -4)),
                Words("ফাতেমা নিজেই ভুলটা ধরল। পাল্লা ঠিকই ছিল, বস্তার ওজন বাদ যায়নি। দুজন মিলে আবার মাপল।",
                    "Fatema spotted it herself. The scales were fine. They'd forgotten the sack. Together they weighed it again."),
                Change(bond = Bond("alam", "fatema", 12), reputation = 2)),
            path("jetty", "নৌকায় মাপ", "Weigh on board",
                Words("নৌকাতেই ওজন হলো। রোদে সবজি নেতিয়ে পড়ার আগেই চালান ছাড়ল।",
                    "They weighed the vegetables aboard and shipped them before they wilted in the heat."), Change(sales = 55),
                Words("নৌকা দুললে কাঁটাও দোলে। সেলিম পাটাতন বেঁধে দিল, আলম তাকে প্রথম মজুরি দিল।",
                    "The needle swayed with the hull. Selim braced the deck and earned his first pay from Alam."),
                Change(bond = Bond("alam", "selim", 8), boat = 8))),
        Decision("letters",
            path("lamp", "রাতের আসর", "Night classes",
                Words("দিনের কাজ সেরে বড়রাও শিখবে। নূরজাহান নিজের বাতিটা নিয়ে এল।",
                    "Adults could come after work. Nurjahan brought her own lamp."), Change(mood = 2),
                Words("রহিমের প্রথম সইটা এত বড় হলো যে মাহি নিচে আর জায়গাই পেল না। দুজনের কী হাসি!",
                    "Rahim's first signature was so big there was no room for Mahi's. They laughed until they cried."),
                Change(bond = Bond("rahim", "mahi", 9))),
            path("post", "নৌকায় চিঠি", "A postal boat",
                Words("সেলিমের হাতে প্রতি হাটবারে এক গোছা চিঠি যাবে। ফেরার পথে সে পড়া নিয়ে আসবে।",
                    "Selim will carry letters each market day and bring lessons on his way back."), Change(boat = 7),
                Words("খালার চিঠি নিজেই পড়ল মাহি। সেলিমকে শুধাল, ‘একটা চুমু খামে ঢোকে?’",
                    "Mahi read her aunt's letter by herself. ‘Can you fit a kiss in an envelope?’ she asked Selim."),
                Change(bond = Bond("selim", "mahi", 9), reputation = 2))),
        Decision("night_shift",
            path("relay", "পাড়ায় পালা", "Neighbour shifts",
                Words("দুজন করে রাত জাগবে। রোজিনা নিজের নামের পাশ থেকে পরপর তিনটা দাগ মুছল।",
                    "Neighbours took paired shifts. Rojina rubbed out three marks in a row beside her name."),
                Change(mood = 3),
                Words("প্রথম ছুটির রাতে ঘুম এল না রোজিনার। সেলিম বলল, ‘তবে বসি। কথা না হোক, পাশে তো থাকি।’",
                    "On her first night off Rojina couldn't sleep. ‘Let's sit, then,’ said Selim. ‘We needn't talk.’"),
                Change(bond = Bond("selim", "rojina", 10))),
            path("ferry", "রাতের খেয়া", "Night ferry",
                Words("সেলিম রাতের খেয়া নিল। রোজিনা বলল, ‘আমার ছুটি হলো, তোমার হলো কই?’",
                    "Selim took the night ferry. ‘I get a night off,’ Rojina said, ‘but when do you?’"),
                Change(boat = 14, bond = Bond("selim", "rojina", -5)),
                Words("জসিম এক রাত হাল ধরতেই সেলিম ফিরল ভোরের আগে। রোজিনা চায়ের কাপ দুটো পাশাপাশি রাখল।",
                    "Josim took the tiller for a night. Selim got home before dawn. Rojina set two cups side by side."),
                Change(bond = Bond("selim", "rojina", 12), mood = 1))),
        Decision("signal",
            path("bell", "উঠানের ঘণ্টা", "A courtyard bell",
                Words("হাঁড়ির তলায় লোহা ঠুকে তিনবার ডাক। বাড়ি বাড়ি সবাই সুরটা চিনে নিল।",
                    "Three blows on an iron pot. Every household learned the sound."), Change(bank = 12),
                Words("বৃষ্টিতে গলা ডুবেছিল। সেই তিনটে ঠং শুনে শেষ উঠানেও সাড়া এল।",
                    "Rain drowned their voices. Three sharp clangs brought an answer from the last yard."), Change(mood = 3)),
            path("lantern", "ঘাটে লণ্ঠন", "Landing lights",
                Words("প্রতি বাঁকে একখানা আলো। জসিম সলতে ছেঁটে নিল, হাত একবারও কাঁপল না।",
                    "One light at every bend. Josim trimmed the wicks with a steady hand."), Change(boat = 12),
                Words("শেষ আলোটা নিভে গিয়েছিল। মাহির আঁকা দ্বিতীয় পথ ধরে নৌকা ফিরল।",
                    "The last light went out. Mahi's second route brought the boat home."),
                Change(bond = Bond("josim", "mahi", 11), reputation = 2))),
        Decision("address",
            path("yard", "উঠানের নামে", "By courtyard",
                Words("যে উঠানে যে থাকে তার নাম ধরে ডাক পড়বে। ফাতেমা নিজের নামটা দুবার পড়ল।",
                    "Each yard would bear the name of someone who lived there. Fatema read hers twice."), Change(mood = 2),
                Words("ফাতেমার উঠান লিখেই চিঠি এল। খামের ভেতরে একমুঠো শুকনো লাউয়ের বীজ।",
                    "A letter found its way to ‘Fatema's yard’. Inside was a handful of dried gourd seeds."), Change(rice = 5)),
            path("bend", "নদীর বাঁক ধরে", "By river bend",
                Words("ঘাট থেকে বাঁক গুনে ঠিকানা। সেলিম পরের নৌকাতেই খসড়া পাঠাল।",
                    "Count the bends from the landing, Selim suggested. He sent a sketch on the very next boat."), Change(reputation = 2),
                Words("তৃতীয় বাঁকের চা খুঁজে পেল দূরের মাঝিরা। সন্ধ্যার আগেই কেটলি খালি।",
                    "Boatmen from afar found the tea at the third bend. The kettle was empty by dusk."), Change(sales = 70))),
        Decision("receipts",
            path("wall", "হাটের দেয়ালে", "Market board",
                Words("দেয়ালে শুধু পণ্যের দর। কার কত ধার তা কারও চোখে পড়বে না।",
                    "Only prices went up on the wall. Personal debts stayed private."), Change(reputation = 3),
                Words("নূরজাহান এক ঘর ফাঁকা রেখেছিল। আলম তাতে লিখল, ‘ভুল দেখলে আমায় ডাকবেন।’",
                    "Nurjahan left one square blank. Alam filled it in. ‘If you spot a mistake, come and get me.’"),
                Change(bond = Bond("alam", "nurjahan", 12))),
            path("copy", "দুই ঘাটে নকল", "Two copies",
                Words("এক কপি যায় নৌকায়, আরেকটা থাকে ডাঙায়। ভিজলে বদলে নেওয়া যাবে।",
                    "One copy afloat and one ashore. If a page got soaked, there'd be another."), Change(boat = 9),
                Words("ঘাটের ভেজা রসিদ মিলিয়ে আলম এক বস্তার দাম ফেরত পেল। ধন্যবাদটা সে নিজেই লিখল।",
                    "With a spare receipt, Alam recovered payment for a whole sack. He wrote the thank-you note himself."),
                Change(sales = 85, bond = Bond("alam", "nurjahan", 5)))),
        Decision("witness",
            path("circle", "উঠানে শুনানি", "Local hearing",
                Words("দুজন সাক্ষী বসলেন। কাদের নিজের খাতা সবার শেষে খুললেন।",
                    "Two neighbours sat as witnesses. Kader was the last to open his book."), Change(mood = 2),
                Words("একই তারিখ দুবার। কাদের নিজ হাতে দ্বিতীয় দাগ কাটলেন। ‘মায়ের সময় কেউ এভাবে বসেনি।’",
                    "The same date twice. Kader crossed out the second entry himself. ‘No one sat down like this for my mother.’"),
                Change(reputation = 4)),
            path("courier", "ওপারে খোঁজ", "Send a courier",
                Words("পুরনো আড়তের সাক্ষী খুঁজতে খেয়া গেল। কাদেরের চোখ বারবার নদীতে।",
                    "The ferry went to find a witness at the old depot. Kader kept looking out at the river."), Change(boat = 7),
                Words("ওপার থেকে মায়ের সই চেনা একজন এলেন। কাদের খাতাটা তাঁর দিকে এগিয়ে দিলেন।",
                    "Someone who knew his mother's signature came across. Kader pushed the ledger over to her."),
                Change(reputation = 2, mood = 2))),
        Decision("charter",
            path("sign", "সনদে সই", "Sign the charter",
                Words("আটটি সিদ্ধান্ত গুনে গ্রামের সনদে সই পড়ল। মাহি কলম গুটিয়ে রাখল।",
                    "They counted eight decisions and signed the charter. Mahi put the pen away."), Change(reputation = 4),
                Words("সইয়ের নিচে মাহি জায়গা রাখল। ‘যারা কাল আসবে, তারাও তো লিখবে।’",
                    "Mahi left space below the signatures. ‘People who come tomorrow will want to write too.’"), Change(mood = 3)),
            path("open", "আগের পথেই", "Keep our course",
                Words("সনদটা খসড়াই থাকল। ভবিষ্যৎ নিয়ে আগের সিদ্ধান্ত আর গ্রামের অবস্থাই পথ দেখাবে।",
                    "The charter stayed a draft. The village would follow its earlier plans as far as circumstances allowed."), Change(mood = 2),
                Words("খসড়ার উল্টো পিঠে মাহি এঁকে দিল আগামী হাটবারের পথ।",
                    "On the back of the draft Mahi drew the route to next week's market."), Change(boat = 6)))
    ).associateBy { it.key }

    data class Beat(val after: String, val scene: Scene, val echo: String?, val change: Change) {
        val flag = "side." + scene.id
        val cursor by lazy { StoryArc.SCENES.indexOfFirst { it.id == after }.also { require(it >= 0) } + 1 }
        fun done(g: GameState) = flag in g.story.flags || (scene.choiceId != null && g.hasChoice(scene.choiceId))
    }

    private fun beat(after: String, id: String, who: String, title: Words, text: Words,
                     gate: Trigger, value: Int = 0, building: BuildingType? = null,
                     choice: String? = null, echo: String? = null, change: Change = Change()): Beat {
        val decision = choice?.let(decisions::getValue)
        return Beat(after, Scene(id, after[1].digitToInt(), who, title.bn, title.en, text.bn, text.en,
            gate, value, building, choice, decision?.let { listOf(it.home.option, it.river.option) } ?: emptyList()),
            echo, change)
    }

    val beats = listOf(
        beat("s1_landing", "notch", "rahim", Words("এক হাত ওপরে", "One hand higher"),
            Words("রহিম খুঁটিতে ছুরি বসালেন। ‘ছেলেটার শেষ দাগ এইখানে ছিল।’ করিমা আঙুল দিয়ে এক হাত দেখালেন। ‘এতদিনে আরেকটু বাড়ছে গো।’",
                "Rahim nicked a post. ‘My boy came up to here.’ Karima held her hand a little higher. ‘He'll have grown some by now.’"),
            POP_AT_LEAST, 8, change = Change(bond = Bond("rahim", "dadi", 4))),
        beat("s1_seed", "red_thread", "dadi", Words("লাল সুতোর গিঁট", "The red knot"),
            Words("বোনের লাউয়ের শেষ কটা বীজ। করিমা বললেন, ‘এক হাঁড়িতে রাখলে চোখের সামনে থাকে। ভাঙন ধরলে সবই তো যাবে। কই রাখি, প্রধান?’",
                "The last gourd seeds from her sister. ‘One jar and I can watch them,’ Karima said. ‘But one slip of the bank could take them all. Where shall they go?’"),
            BUILDING, building = HOUSE, choice = "seed_care"),
        beat("s1_houses", "first_share", "fatema", Words("ঘরের প্রথম ভাগ", "The first share"),
            Words("ফাতেমা নতুন ঘরের দুয়ারে এক থালা চাল রাখল। ‘বীজ যারা আগলায়, তাদের ভাতের ভাগ আগে।’",
                "Fatema set rice by her new door. ‘First share goes to the seed keepers.’"), QUEST_AT_LEAST, 1, echo = "seed_care"),
        beat("s1_houses", "two_taps", "selim", Words("দুই টোকা", "Two taps"),
            Words("বৈঠায় টুক টুক। রোজিনা ওষুধের ঝোলা নামাল। ‘আমারে ডাকলা?’ সেলিমের কানে মায়ের সেই পুরনো ডাক। মুখে বলল, ‘দড়িটা দিবা?’",
                "Tap, tap went the oar. Rojina put her bag down. ‘Calling me?’ Selim heard his mother's old signal in his ears. ‘Pass the rope?’ was all he said."),
            HAPPINESS_AT_LEAST, 55, change = Change(bond = Bond("selim", "rojina", 3))),

        beat("s2_fields", "mesh", "josim", Words("ফাঁকা ঘর", "An empty square"),
            Words("বাবার জালে একটা ঘর খোলা রাখে জসিম। ফাতেমা বলে, ‘পোনা বেরোবার পথ?’ জসিম মাথা নাড়ে। ‘আব্বা এই পর্যন্ত বুনছিলেন।’",
                "Josim leaves one square open in his father's net. ‘So the fry can get out?’ asks Fatema. He shakes his head. ‘It's where Father stopped weaving.’"),
            MONTH_IS, 1, change = Change(bond = Bond("josim", "fatema", 5))),
        beat("s2_water", "pitcher", "fatema", Words("কলসির তলায়", "Under the pitcher"),
            Words("কলসির তলায় ভেজা গোল দাগ। ফাতেমা কাঠি দিয়ে তার পাশে আরেকটা দাগ কাটল। ‘পানির দাম লিখলাম। এবার হাঁটার সময়টাও লিখি।’",
                "The pitcher left a damp ring. Fatema scratched another beside it. ‘We've counted the cost of water. Let's count the walk as well.’"),
            BUILDING, building = TUBEWELL, echo = "water_share"),
        beat("s2_market", "scales", "alam", Words("আধ সের কম", "Half a seer short"),
            Words("ফাতেমার আঁচলে এক গিঁট বেশি। আলম বলল, ‘আমারে চোর ভাবলা?’ ফাতেমা বলল, ‘তোমারে বন্ধু ভাবি বলেই বললাম। মাপটা কোথায় হবে বলো।’",
                "One knot too many in Fatema's sari. ‘You think I'm a thief?’ Alam asked. ‘I'm telling you because you're a friend. Where shall we weigh the goods?’"),
            TAKA_AT_LEAST, 400, choice = "weighing"),
        beat("s2_school_dream", "pen", "nurjahan", Words("মায়ের কলম", "Mother's pen"),
            Words("মায়ের প্রথম সইটা দেখাল নূরজাহান। ‘দিনে সবার কাজ। বাতি জ্বেলে একসঙ্গে বসি, নাকি খেয়ায় খেয়ায় পাঠ পাঠাই?’",
                "Nurjahan showed them her mother's first signature. ‘Everyone works by day. Shall we meet by lamplight or send lessons on the ferry?’"),
            QUEST_AT_LEAST, 5, choice = "letters"),

        beat("s3_news", "balance", "alam", Words("পাল্লা থামলে", "When the scales settle"),
            Words("খবরের সঙ্গে নতুন খদ্দেরও এল। আলম ফাতেমাকে ডাকল। ‘তোমার গিঁটের হিসাবটা আজ আমাকেও শিখাও।’",
                "The news brought new customers. Alam called Fatema over. ‘Teach me how you keep count with those knots.’"),
            POP_AT_LEAST, 11, echo = "weighing"),
        beat("s3_mahi", "second_route", "mahi", Words("ফেরার দুটো পথ", "Two ways home"),
            Words("মাহির খাতায় বাড়ি ফেরার দুটো পথ। ‘বৃষ্টিতে একটা মুছে যায়, আপা।’ নূরজাহান পাতাটা সবার জন্য তুলে রাখল।",
                "Mahi drew two ways home. ‘The rain washes one away, Miss.’ Nurjahan saved the page for the whole class."),
            BUILDING, building = SCHOOL, echo = "letters"),
        beat("s3_new_family", "mat", "rahim", Words("পাটির কিনারা", "The edge of the mat"),
            Words("রহিম আর করিমা দুই প্রান্ত ধরে পাটি গুটোচ্ছেন। মাঝপথে দুজনেই থামলেন। ‘ওদের কথাটা কালও মনে রাখব তো?’",
                "Rahim and Karima rolled the mat from opposite ends. Halfway in, both stopped. ‘Will we still think of that family tomorrow?’"),
            HAPPINESS_AT_LEAST, 65, echo = "new_family", change = Change(bond = Bond("rahim", "dadi", 6))),
        beat("s3_clinic", "blank_column", "rojina", Words("ছুটির ঘর", "A night off"),
            Words("সেলিমের নৌকা ফিরে গেছে। রোজিনার ভাত ঠান্ডা। ‘ডাক পড়লে যাবই। কিন্তু সব রাত কি আমার একার?’ খাতায় ফাঁকা ঘরটা দেখাল সে।",
                "Selim's boat had gone back. Rojina's rice was cold. ‘Of course I'll answer a call. But every night, on my own?’ She pointed to the empty column."),
            BUILDING, building = CLINIC, choice = "night_shift"),

        beat("s4_monsoon_comes", "cup", "selim", Words("চায়ের সর", "Skin on the tea"),
            Words("চায়ের ওপর সর জমেছে। রোজিনা বলল, ‘বৈঠায় দুই টোকার মানে আমি জানি।’ সেলিম এবার দড়ি চাইল না।",
                "A skin had formed on the tea. ‘I know what two taps mean,’ said Rojina. This time Selim didn't ask for rope."),
            MONTH_IS, 2, echo = "night_shift"),
        beat("s4_embank_boat", "warning", "josim", Words("ঝড়ে কী শোনা যায়", "Above the storm"),
            Words("জসিম বাবার জাল গুটিয়ে রাখল। ‘সেই রাতে কারও ডাক শুনিনি। এবার দূরের বাড়ি পর্যন্ত খবর পৌঁছাব কী করে?’",
                "Josim folded his father's net. ‘That night I never heard a call. How will we warn the farthest houses this time?’"),
            BUILDING, building = EMBANK, choice = "signal", echo = "embank_vs_boat"),
        beat("s4_flood_night", "count", "mahi", Words("হাজিরা", "Roll call"),
            Words("মাহি নাম ধরে ডাকছে। জসিম ‘আছি’ বলে মেয়ের পাশে দাঁড়াল। খাতার ভেজা কোণটা সে দুহাতে ধরে রইল।",
                "Mahi called the roll. ‘Here,’ said Josim, standing beside her. He held the wet corner of her book in both hands."),
            POP_AT_LEAST, 18, echo = "signal"),
        beat("s4_after_flood", "stitch", "dadi", Words("শেষ ফোঁড়", "The last stitch"),
            Words("করিমা ভেজা পাটিতে সেলাই টানলেন। রহিম আলোটা ধরলেন কাছে। দুজনের ছায়া আবার এক জায়গায় এসে পড়ল।",
                "Karima stitched the sodden mat. Rahim brought the light closer. Their shadows met again."),
            HAPPINESS_AT_LEAST, 70, echo = "flood_rescue", change = Change(bond = Bond("rahim", "dadi", 9))),

        beat("s5_name_question", "envelope", "mahi", Words("খামের পিঠে", "On the envelope"),
            Words("‘নাম তো হবে। কিন্তু খালা চিঠি দিলে ঘর চিনবে কী করে?’ মাহি খালি খামটা বাড়িয়ে ধরল।",
                "‘We'll have a name. But how will a letter from Auntie find our house?’ Mahi held out an empty envelope."),
            TAKA_AT_LEAST, 300, choice = "address"),
        beat("s5_naming", "first_mail", "fatema", Words("প্রথম ডাক", "First delivery"),
            Words("ডাক এল। খাম ছিঁড়ল না মাহি। ফাতেমা সাবধানে আঠা ছাড়াল, যাতে নতুন নামটা অক্ষত থাকে।",
                "The mail came. Mahi refused to tear the envelope. Fatema eased the flap loose to keep the new name whole."),
            POP_AT_LEAST, 20, echo = "address"),
        beat("s5_merchant", "carbon", "alam", Words("ধোঁয়ার গন্ধ", "The smell of smoke"),
            Words("আলমের মনে পড়ল বাবার পোড়া খাতা। নূরজাহান বলল, ‘দরটা একখানা কাগজে থাকলেই তো বিপদ। কেমন করে রাখি?’",
                "Alam remembered the smoke from his father's ledger. ‘One slip of paper is a risk,’ Nurjahan said. ‘How shall we keep a record of prices?’"),
            BUILDING, building = MARKET, choice = "receipts", echo = "merchant_offer"),
        beat("s5_teacher_letter", "reply", "nurjahan", Words("চিঠির ভাঁজে", "In the fold"),
            Words("জেলার চিঠি ভাঁজ করতে করতে নূরজাহান শুনল, আলম পেছন থেকে বলছে, ‘কাল তোমার সঙ্গে পড়তে বসব।’",
                "As Nurjahan folded the district letter, she heard Alam behind her. ‘I'll join your class tomorrow.’"),
            HAPPINESS_AT_LEAST, 72, echo = "receipts"),

        beat("s6_recognition", "old_debt", "kader", Words("মায়ের রসিদ", "Mother's receipt"),
            Words("স্বীকৃতির সিল দেখে কাদের পুরনো এক নকল বার করলেন। ‘মা দুবার দিয়েছিল। আমার খাতাতেও যদি এমন থাকে? বিচারে কে বসবে?’",
                "Seeing the official seal, Kader brought out an old copy. ‘Mother paid twice. What if I've done that to someone? Who should look into it?’"),
            QUEST_AT_LEAST, 12, choice = "witness", echo = "naming"),
        beat("s6_recognition", "signature", "kader", Words("কাটা দাগ", "Crossed out"),
            Words("মায়ের খাতাটাই আগে মেলানো হলো। কাদের নিজের কলমটা নূরজাহানকে দিলেন। ‘এবার আমাকে পড়া ধরো।’",
                "They checked his mother's account first. Kader handed Nurjahan his pen. ‘Now you can test my reading.’"),
            BUILDING, building = SCHOOL, echo = "witness"),
        beat("s6_future", "vote", "rahim", Words("আটটি দাগ", "Eight marks"),
            Words("আটটি কাজের পাশে আটটি দাগ। রহিম বললেন, ‘যেদিকে বেশি দাগ, সেই সনদে সই করলেই সে পথে যাব। সমান হলে শেষ কাজটা ধরব।’",
                "Eight marks for eight decisions. ‘Sign and we take the path with more marks,’ said Rahim. ‘If they're even, the last one decides.’"),
            HAPPINESS_AT_LEAST, 75, choice = "charter", echo = "future"),
        beat("s6_future", "answer", "rojina", Words("সাড়া", "An answer"),
            Words("সেলিম ঘাটে বসে। ওপাশ থেকে বৈঠায় দুই টোকা। আজ রোজিনাই আগে ডেকেছে। খাতায় ছুটির ঘরে দুজনের নাম।",
                "Selim sat on the landing. Two taps on an oar. This time Rojina called first. Two names shared the day off in her ledger."),
            MONTH_IS, 10, echo = "charter", change = Change(bond = Bond("selim", "rojina", 8)))
    )

    // These are responses to the original seven choices, including older save records.
    val replies = mapOf(
        "water_share" to mapOf(
            "fair_turns" to Words("পালার তালিকায় আজ জসিমের নামও উঠল।", "Josim put his name on the water rota today."),
            "fields_first" to Words("দূরের পথটা আজ চাষিরাও হাঁটল।", "Today the farmers took the long walk too."),
            "sell_water" to Words("পানি বেচার খাতায় খালি কলসিরও হিসাব উঠল।", "The water sales book now counts empty pitchers too.")),
        "new_family" to mapOf(
            "welcome" to Words("বিলকিস এসে বাকি পাটিটা গুটিয়ে দিল।", "Bilkis came over and finished rolling the mat."),
            "condition" to Words("হারুন আজ কাজের হিসাব ছাড়াও চা খেতে বসল।", "Harun stayed for tea after they tallied his hours."),
            "turn_away" to Words("ফিরিয়ে দেওয়া নৌকার খোঁজ নিতে গেল চিরকুট।", "A note went out asking after the boat they'd sent away.")),
        "embank_vs_boat" to mapOf(
            "defer" to Words("মেরামতের টাকা জোটেনি। খেয়ায় আজ বাড়তি পাহারা।", "Repairs had to wait. The ferry has an extra lookout today."),
            "embank" to Words("বাঁধের আড়ালে নৌকা দেখা যায় না।", "The bank hides boats from view."),
            "boat" to Words("নতুন নৌকায় ডাক পৌঁছানো চাই।", "The new boat needs a signal from shore."),
            "both" to Words("আধা বাঁধের ফাঁকেই পুরনো নৌকা।", "The old boat waits in the gap in the unfinished bank.")),
        "flood_rescue" to mapOf(
            "people_first" to Words("ভেজা ধানের গন্ধেও আজ সবাইকে পাশে পাওয়ার স্বস্তি।", "Even with the smell of spoilt grain, there's relief in having everyone here."),
            "crops_first" to Words("রহিমের ঠান্ডা পা মুছিয়ে দিতে দিতে করিমা বললেন, ‘ধান তো শুকনো রইল।’", "Drying Rahim's cold feet, Karima murmured, ‘At least the rice stayed dry.’"),
            "animals_first" to Words("বাছুরটাকে ছুঁয়ে রহিম বললেন, ‘আমাদেরও ভয় লেগেছিল।’", "Rahim stroked the calf. ‘We were scared too.’")),
        "naming" to mapOf(
            "own_name" to Words("সিলে প্রধানের বেছে দেওয়া নাম।", "The seal bears the chief's chosen name."),
            "sonar_gram" to Words("সোনার গ্রাম এখন কালো কালিতে।", "There it was in black ink, Sonar Gram."),
            "river_name" to Words("নদীর নাম আজ কাগজে বাঁধা।", "The river's name is on paper at last.")),
        "merchant_offer" to mapOf(
            "exclusive" to Words("গফুরই একা ক্রেতা। প্রতিটি দর মনে রাখা চাই।", "With Gofur the sole buyer, every price matters."),
            "fair_trade" to Words("গফুর নিজেই হাটের দর জিজ্ঞেস করলেন।", "Gofur himself asked for the market rate."),
            "refuse" to Words("গফুর চলে গেলেন। এবার নিজেরাই দর লিখবে।", "Gofur left. They'll set their own prices now.")),
        "future" to mapOf(
            "trade" to Words("হাটের নকশাও সভায় এসেছে।", "Plans for the market are on the table."),
            "nature" to Words("চারাগুলো রইল সভার পাশে।", "The saplings stand beside the meeting."),
            "city" to Words("শহরের প্রথম চিঠিটাও পড়া হলো।", "They read the first letter from the city aloud."))
    )

    val endings = listOf(
        StoryArc.Ending("courtyards", "উঠানের সমিতি", "The Courtyard Cooperative",
            "প্রথম সভায় বড় চেয়ারটা খালি। যে উঠানে সভা হয়, সে বাড়ির মানুষ পাটি পাতে। বীজ, পালা আর দেনার হিসাব পড়ে শোনায় একেক দিন একেকজন। রহিমের পুরনো খুঁটিতে আজ মাহির উচ্চতার দাগ।",
            "The big chair sits empty. Each host spreads a mat, and a different voice reads out the seed, shift and credit ledgers every week. Mahi's height now marks Rahim's old post."),
        StoryArc.Ending("crossings", "দুই পাড়ের গ্রাম", "A Village on Both Banks",
            "ঠিকানা একখানা, ঘাট দুটো। ভোরের খেয়ায় পড়া যায়, সন্ধ্যার খেয়ায় ফেরে চিঠি। এক পাড় ভাঙলে অন্য পাড়ে আগে থেকেই চাবি রাখা। মাহি মানচিত্রের মাঝখানে নদীটা গাঢ় করে আঁকে।",
            "One address, two landings. Lessons go out at dawn and letters return at dusk. If one bank gives way, a key already waits across the water. Mahi inks the river down the middle of her map.")
    )

    fun votes(g: GameState): Pair<Int, Int> {
        var home = 0
        var river = 0
        for (d in decisions.values) if (d.key != "charter") {
            when (g.choiceOf(d.key)) {
                d.home.option.id -> home++
                d.river.option.id -> river++
            }
        }
        return home to river
    }

    fun proposal(g: GameState): StoryArc.Ending {
        val (home, river) = votes(g)
        return if (home > river || (home == river && g.choiceOf("witness") == "circle")) endings[0] else endings[1]
    }

    fun ballot(g: GameState, en: Boolean = L10n.isEn(g)): String {
        val (a, b) = votes(g)
        val end = proposal(g)
        val decided = a + b == 8
        return if (en) "Courtyards $a · Crossings $b" + (if (decided) " → " + end.titleEn else "")
            else "উঠান "+bn(a)+" · খেয়া "+bn(b) + (if (decided) " → " + end.titleBn else "")
    }

    fun next(g: GameState): StoryPage? {
        val story = g.story
        while (story.threadCursor < beats.size && beats[story.threadCursor].done(g)) story.threadCursor++
        val b = beats.getOrNull(story.threadCursor) ?: return null
        if (g.story.sceneIndex < b.cursor) return null
        val main = StoryArc.nextScene(g)
        // A missed condition is waived at the next ready main scene or on catch-up.
        if (g.story.sceneIndex == b.cursor && !StoryArc.triggerMet(g, b.scene) &&
            main != null && !StoryArc.triggerMet(g, main)) return null
        val key = b.echo
        val pick = key?.let(g::choiceOf)
        val path = decisions[key]?.path(pick)
        val reply = path?.later ?: replies[key]?.get(pick)
        val s = b.scene
        val voting = s.choiceId == "charter"
        val closed = g.story.endingId.isNotEmpty()
        fun text(en: Boolean) = buildString {
            if (reply != null) appendLine(if (en) reply.en else reply.bn)
            append(if (en) s.linesEn else s.linesBn)
            if (voting) {
                appendLine()
                append(ballot(g, en))
                if (closed) append(if (en) " (The saved ending stays.)" else " (আগের সমাপ্তি অক্ষত থাকবে।)")
            }
        }
        val scene = if (reply == null && !voting) s else s.copy(linesBn = text(false), linesEn = text(true))
        return StoryPage(scene) { state ->
            if (state.story.flags.add(b.flag)) {
                b.change.applyTo(state)
                path?.payoff?.applyTo(state)
            }
        }
    }
}
