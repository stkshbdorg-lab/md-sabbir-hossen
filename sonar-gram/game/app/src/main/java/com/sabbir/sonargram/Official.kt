package com.sabbir.sonargram

/**
 * F পলিশ — অফিসিয়াল গেমের স্তর (pure Kotlin, JVM-টেস্টযোগ্য):
 * সংস্করণ, অ্যাভাটার ক্যাটালগ, টিউটোরিয়াল ধাপ, দৈনিক পুরস্কার
 * (আসল তারিখ/epoch-day অনুযায়ী, সম্পূর্ণ অফলাইন), প্রোফাইলের
 * অগ্রগতি, সাহায্য পর্দার লেখা ও quest-এর English রূপ।
 * সব লেখা বাংলা + English জোড়ায়; UI L10n/Official থেকে পড়ে,
 * হার্ডকোড লেখা পর্দায় থাকে না।
 */
object Official {
    const val VERSION_NAME = "1.2.9"
    const val VERSION_CODE = 25
    const val SAVE_SLOT_COUNT = 3

    /** v1.2.3: ক্যামেরা জুমের খাঁটি হিসাব (JVM-টেস্টযোগ্য)। জুমে
     *  আঙুলের নিচের বিশ্ব-বিন্দু স্থির থাকে, তাই ম্যাপ লাফ দেয় না। */
    object CameraMath {
        const val MIN_TILE_PX = 34f
        const val MAX_TILE_PX = 130f
        fun zoomedTilePx(tilePx: Float, factor: Float): Float {
            if (!tilePx.isFinite()) return MIN_TILE_PX
            if (!factor.isFinite() || factor <= 0f)
                return tilePx.coerceIn(MIN_TILE_PX, MAX_TILE_PX)
            return (tilePx * factor).coerceIn(MIN_TILE_PX, MAX_TILE_PX)
        }
        /** ফোকাস বিন্দু (পর্দার px) স্থির রেখে নতুন ক্যামেরা অবস্থান। */
        fun anchoredCam(cam: Float, focusPx: Float, oldTilePx: Float, newTilePx: Float): Float {
            if (!cam.isFinite() || !focusPx.isFinite() ||
                !oldTilePx.isFinite() || !newTilePx.isFinite() ||
                oldTilePx <= 0f || newTilePx <= 0f) return cam
            val world = cam + focusPx / oldTilePx
            return world - focusPx / newTilePx
        }
    }

    // ---------- অ্যাভাটার (কোডে আঁকা; রঙ/টুপি/পোশাকের প্যারামিটার) ----------
    data class AvatarDef(
        val id: Int, val nameBn: String, val nameEn: String,
        val skin: Int, val shirt: Int, val hat: Int, val hatKind: Int
    ) // hatKind: 0 নেই, 1 টুপি, 2 গামছা/পাগড়ি, 3 খড়ের টুপি, 4 ওড়না

    val AVATARS: List<AvatarDef> = listOf(
        AvatarDef(0, "প্রধান", "Chief", 0xFFB07A4F.toInt(), 0xFFF2B705.toInt(), 0xFF1C4A34.toInt(), 1),
        AvatarDef(1, "কৃষক", "Farmer", 0xFF9A683F.toInt(), 0xFF3E7C4F.toInt(), 0xFFE3C878.toInt(), 3),
        AvatarDef(2, "জেলে", "Fisherman", 0xFFA87448.toInt(), 0xFF2E6E8E.toInt(), 0xFFD64545.toInt(), 2),
        AvatarDef(3, "শিক্ষিকা", "Teacher", 0xFFC08A5C.toInt(), 0xFF7A4E9E.toInt(), 0xFFB388D9.toInt(), 4),
        AvatarDef(4, "মাঝি", "Boatman", 0xFF8F5E36.toInt(), 0xFFD97B29.toInt(), 0xFF274E13.toInt(), 2),
        AvatarDef(5, "দোকানদার", "Shopkeeper", 0xFFB57F52.toInt(), 0xFF8E3B46.toInt(), 0xFFF2E3C9.toInt(), 1),
        AvatarDef(6, "ছাত্রী", "Student", 0xFFC99268.toInt(), 0xFF2E8E7A.toInt(), 0xFF2E8E7A.toInt(), 4),
        AvatarDef(7, "বুড়ো রহিম", "Old Rahim", 0xFFA87448.toInt(), 0xFFE8E3D5.toInt(), 0xFFFFFFFF.toInt(), 1)
    )

    fun avatar(id: Int): AvatarDef = AVATARS[id.coerceIn(0, AVATARS.size - 1)]

    // ---------- টিউটোরিয়াল (ধাপে ধাপে, প্রথম খেলায়) ----------
    data class TutorialStep(val titleBn: String, val titleEn: String,
                            val bodyBn: String, val bodyEn: String)

    val TUTORIAL: List<TutorialStep> = listOf(
        TutorialStep("স্বাগতম, প্রধান!", "Welcome, Chief!",
            "নদীর বুকে জেগে ওঠা এই চরটাই তোমার গ্রাম। মানচিত্র আঙুলে টেনে সরাও, দুই আঙুলে জুম করো। ওপরের প্যানেলে টাকা, ধান, মানুষ আর সুখ দেখা যায়।",
            "This char rising from the river is your village. Drag to move the map, pinch with two fingers to zoom. The top panel shows taka, rice, people and happiness."),
        TutorialStep("ঘর বানাও", "Build houses",
            "নিচের বারে প্রথমে ‘বসতি’ ক্যাটাগরি, তারপর বড় ‘ঘর’ বোতাম বেছে সবুজ জমি চিহ্নিত করো। কাজ শুরু করতে 🔨 চাপো। তিনটা ঘর উঠলেই প্রথম লক্ষ্য শেষ। কোন ক্যাটাগরিতে আছো, সেটা সোনালি রঙে বোঝা যাবে।",
            "In the bottom bar pick the Homes category first, then the big House button, and mark green land. Press 🔨 to start building. Three houses finish the first goal. The category you are in is shown in gold."),
        TutorialStep("জমি ও বীজ", "Fields and seed",
            "জমি টুলে ক্ষেত তৈরি করে বীজ বোনো। ফসল পাকলে কাটার টুলে জমি বেছে 🔨 চাপো। শীতে সবজি-সরিষা, বর্ষায় ধান ভালো হয়।",
            "Make fields with the Farm tool, then sow seed. When a crop turns golden, mark it with Harvest and press 🔨. Vegetables and mustard love winter; rice loves the monsoon."),
        TutorialStep("বাজার ও টাকা", "Market and money",
            "বাজার থাকলে বাড়তি ফসল রোজ বিক্রি হয়। বাজার বোতামে দরের ইতিহাস, দোকান, মহাজনের ঋণ, উন্নয়ন তহবিল আর বাণিজ্য নৌকার খবর পাবে।",
            "With a market, surplus crops sell every day. The Market button holds price history, the shop, the moneylender's loans, the development fund and the trade boat."),
        TutorialStep("মানুষের গ্রাম", "A living village",
            "মানুষে ছুঁয়ে পাশের ⓘ চাপলে তার পরিবার, কাজ আর চাহিদা জানবে। বিয়ে, শিশু, অতিথি, নামাজ, আড্ডা — গ্রাম নিজের ছন্দে বাঁচে। চাহিদা মেটালে সুখ বাড়ে।",
            "Tap a person, then ⓘ to learn their family, work and needs. Weddings, babies, guests, prayer and adda — the village lives by its own rhythm. Meeting needs raises happiness."),
        TutorialStep("নদী ও বন্যা", "River and flood",
            "বর্ষায় নিচু জমিতে পানি ওঠে। কিনারায় বাঁধ আর গাছ মাটি ধরে রাখে। পুকুরে পোনা ছাড়লে মাছ হবে; রঙ দেখে জমি চেনা যাবে — গভীর নীল নদী, সবুজাভ নীল পুকুর, বাদামি তৈরি জমি।",
            "In monsoon, water rises over low land. Embankments and trees hold the bank. Stock fingerlings for fish; read the land by colour — deep blue river, green-blue pond, brown prepared field."),
        TutorialStep("গল্প ও লক্ষ্য", "Story and goals",
            "ওপরের মেনু থেকে লক্ষ্য দেখো। গল্প বোতামে ছয় অধ্যায়ের জার্নাল — তোমার সিদ্ধান্ত গ্রামের ভবিষ্যৎ ঠিক করবে।",
            "Open Goal in the top menu. The Story button holds the six-chapter journal — your choices shape the village's future."),
        TutorialStep("সেভ ও মেনু", "Saving and menus",
            "খেলা নিজে নিজে সেভ হয়। ওপরের মেনু থেকে বিরতি নিলে পাবে প্রোফাইল, সেটিংস, সেভ স্লট, মানচিত্র, সাহায্য। প্যানেলের ‘ভাঁজ’ বোতামে সেগুলো লুকিয়ে পুরো মানচিত্র দেখা যায়। প্রতিদিন ঢুকলে দৈনিক পুরস্কারও আছে। ভালো খেলো!",
            "The game saves itself. Choose Pause from the top menu to find profile, settings, save slots, map and help. Each panel's Fold button hides it so the whole map shows. There is a daily reward for coming back. Happy playing!")
    )

    fun welcome(g: GameState): String = if (L10n.isEn(g))
                "Welcome, ${g.playerName}! This char that rose from the river is named ${g.charName}. With a few families we will build the first settlement here — you are our chief."
            else "স্বাগতম, ${g.playerName}! নদীর বুকে জেগে ওঠা এই চরের নাম হলো ${g.charName}। " +
                "কয়েকটা পরিবার নিয়ে আমরা এখানে প্রথম বসতি গড়ব — তুমিই আমাদের প্রধান।"

    fun tutorialStep(g: GameState, index: Int): TutorialStep =
        TUTORIAL[index.coerceIn(0, TUTORIAL.size - 1)]

    /** পরের ধাপ; শেষ ধাপ পেরোলে টিউটোরিয়াল শেষ বলে চিহ্নিত হয়। */
    fun advanceTutorial(g: GameState): Boolean {
        if (g.settings.tutorialStep >= TUTORIAL.size - 1) {
            g.settings.tutorialDone = true
            g.settings.tutorialStep = 0
            return false
        }
        g.settings.tutorialStep++
        return true
    }

    fun skipTutorial(g: GameState) {
        g.settings.tutorialDone = true
        g.settings.tutorialStep = 0
    }

    fun replayTutorial(g: GameState) {
        g.settings.tutorialDone = false
        g.settings.tutorialStep = 0
    }

    // ---------- দৈনিক পুরস্কার (আসল তারিখ, অফলাইন) ----------
    /** ৭ দিনের চক্র: (টাকা, অভিজ্ঞতা)। সপ্তম দিন সবচেয়ে বড়। */
    val DAILY_REWARDS: List<Pair<Int, Int>> = listOf(
        100 to 10, 150 to 10, 200 to 15, 250 to 15,
        300 to 20, 400 to 25, 750 to 40
    )

    val DAILY_TOKENS = listOf(5, 10, 15, 20, 25, 30, 50)
    const val QUEST_TOKENS = 25
    const val BADGE_TOKENS = 10
    const val FESTIVAL_TOKENS = 15
    const val TRADE_TOKENS = 5
    data class DailyResult(val claimed: Boolean, val taka: Int, val xp: Int,
                           val streak: Int, val messageKey: String, val tokens: Int = 0)

    /** আজ পুরস্কার পাওয়া যাবে কি না (epochDay = আসল তারিখের দিন-সংখ্যা)। */
    fun localDay(nowMs: Long, zone: java.util.TimeZone): Long =
        Math.floorDiv(nowMs + zone.getOffset(nowMs), 86_400_000L)

    fun dailyAvailable(g: GameState, epochDay: Long): Boolean =
        epochDay > g.settings.dailyLastClaimDay

    /** চক্রে আজকের জায়গা (0..6) — নেওয়ার আগের streak অনুযায়ী। */
    fun dailyCycleIndex(g: GameState, epochDay: Long): Int {
        val nextStreak = when {
            g.settings.dailyLastClaimDay < 0 -> 1
            epochDay == g.settings.dailyLastClaimDay + 1 -> g.settings.dailyStreak + 1
            epochDay > g.settings.dailyLastClaimDay -> 1
            else -> g.settings.dailyStreak
        }
        return (nextStreak - 1).coerceAtLeast(0) % DAILY_REWARDS.size
    }

    /**
     * পুরস্কার নেওয়া: একই দিনে দ্বিতীয়বার নয়, ঘড়ি পেছালে নয়।
     * গতকাল নিয়ে থাকলে streak বাড়ে, ফাঁক পড়লে ১ থেকে শুরু।
     */
    fun claimDaily(g: GameState, epochDay: Long): DailyResult = synchronized(g) {
        if (!dailyAvailable(g, epochDay))
            return DailyResult(false, 0, 0, g.settings.dailyStreak, "daily_claimed_today")
        val streak = if (epochDay == g.settings.dailyLastClaimDay + 1)
            g.settings.dailyStreak + 1 else 1
        val index = (streak - 1) % DAILY_REWARDS.size
        val (taka, xp) = DAILY_REWARDS[index]
        val tokens = g.config.dailyRewardTokens[index]
        g.works.wallet.earnTokens(tokens)
        g.works.wallet.credit(taka)
        g.gainXp(xp)
        g.settings.dailyLastClaimDay = epochDay
        g.settings.dailyStreak = streak
        g.settings.dailyTotalClaims++
        DailyResult(true, taka, xp, streak, "daily_got", tokens)
    }

    // ---------- প্রোফাইল অগ্রগতি ----------
    /** বর্তমান লেভেলের ভেতরে অগ্রগতি 0..1 (সর্বোচ্চ লেভেলে 1)। */
    fun levelProgress(g: GameState): Float {
        val next = Levels.xpForNext(g.level) ?: return 1f
        val base = Levels.THRESHOLDS.getOrElse(g.level - 1) { 0 }
        if (next <= base) return 1f
        return ((g.xp - base).toFloat() / (next - base)).coerceIn(0f, 1f)
    }

    fun playTimeText(g: GameState): String {
        val mins = (g.stats.playSeconds / 60).toInt()
        return if (mins < 60) L10n.tr(g, "minutes", L10n.num(g, mins))
        else L10n.tr(g, "hours_minutes", L10n.num(g, mins / 60), L10n.num(g, mins % 60))
    }

    // ---------- সাহায্য পর্দা (দুই ভাষায় পূর্ণ) ----------
    fun helpLines(g: GameState): List<String> {
        val tokens = g.config.dailyRewardTokens.joinToString(", ") { L10n.num(g,it) }
        val rewards = if (L10n.isEn(g))
            "• Tokens — daily ["+tokens+"], main quest "+L10n.num(g,g.config.questTokenReward)+
                ", new badge "+L10n.num(g,g.config.achievementTokenReward)+", festival "+L10n.num(g,g.config.festivalTokenReward)+"."
        else "• টোকেন আয় — দৈনিক ["+tokens+"], মূল লক্ষ্য "+L10n.num(g,g.config.questTokenReward)+
                ", নতুন অর্জন "+L10n.num(g,g.config.achievementTokenReward)+", পঞ্জিকার উৎসব "+L10n.num(g,g.config.festivalTokenReward)+"।"
        return (if (L10n.isEn(g)) HELP_EN else HELP_BN).toMutableList().also { it[0] = rewards }
    }

    private val HELP_BN = listOf(
        "• টোকেন আয় — দৈনিক ৫–৫০, মূল লক্ষ্য ২৫, নতুন অর্জন ১০, পঞ্জিকার উৎসব ১৫।",
        "• নিজের বা প্রতিবেশী গ্রামের নৌকা রপ্তানির আয় নিয়ে ফিরলে আরও ৫ টোকেন।",
        "• টুল বেছে জায়গা চিহ্নিত করো। শুধু 🔨 চাপলে কাজ হবে। একই টুল আবার চাপলে বাতিল।",
        "• রাস্তা, খাল বা জমি টেনে আঁকো। দুই আঙুলে মানচিত্র সরাও বা জুম করো।",
        "• বাছাই দিয়ে বস্তু ছুঁয়ে পাশে ⓘ চাপো। ফসল, মাছ ও পশুর জন্য আলাদা টুল বাছো।",
        "• বাজার থাকলে বাড়তি ফসল রোজ বিক্রি হয়; দর মজুদ-ঋতু-মেলা-নৌকায় ওঠানামা করে।",
        "• বাজার বোতাম: দরের ইতিহাস, দোকান (বীজ/সার/জাল), মহাজনের ঋণ, উন্নয়ন তহবিল,",
        "  বাণিজ্য নৌকায় আমদানি-রপ্তানি ও দরদাম, পরিবারের বাজেট ও দারিদ্র্য-সমৃদ্ধি।",
        "• গল্প বোতাম: ছয় অধ্যায়ের জার্নাল — চরিত্র, তোমার সিদ্ধান্ত, গ্রামের সমাপ্তি।",
        "  বড় সিদ্ধান্তে পছন্দ বেছে নিতে হবে; ফল গল্প ও গ্রাম দুটোতেই পড়বে।",
        "• মানুষের দিনচক্র: কাজ, খাওয়া, নামাজ, আড্ডা, ঘুম; বিয়ে, শিশু, অতিথি — গ্রাম জীবন্ত।",
        "• নদীতে স্রোত, বন্যা নিচু থেকে ওঠে, পলিতে উর্বরতা বাড়ে; কিনারা ভাঙে ধীরে —",
        "  বাঁধ ও গাছে মাটি টেকে। চারা টুলে গাছ লাগাও, কাদায় হাঁটা ধীর।",
        "• রঙ: গভীর নীল=নদী · সবুজাভ নীল+শাপলা=পুকুর · হালকা সবুজ=ঘাস · গাঢ় সবুজ=উর্বর",
        "  বাদামি=তৈরি জমি · ফ্যাকাশে=বালুচর। রাতেও প্রতিটা রঙ আলাদা চেনা যাবে।",
        "• বিরতি মেনু: প্রোফাইল, সেটিংস (শব্দ/সংগীত/ভাইব্রেশন/গ্রাফিক্স/ফন্ট/ভাষা),",
        "  সেভ স্লট ও ফাইলে রপ্তানি-আমদানি, মানচিত্র, দৈনিক পুরস্কার, ক্রেডিট।"
    )
    private val HELP_EN = listOf(
        "• Earn 5–50 tokens daily, 25 per main quest, 10 per new badge and 15 per festival.",
        "• Earn 5 tokens when a village boat or a neighbour export returns with sales.",
        "• Pick a tool, mark places and press 🔨 to act. Tap the same tool to deselect it.",
        "• Drag to mark roads, canals or fields. Use two fingers to pan or pinch to zoom.",
        "• Use the Select tool, then ⓘ for details. Harvest, fish and animals have their own tools.",
        "• With a market, surplus sells daily; prices move with stock, season, fairs and boats.",
        "• Market button: price history, shop (seed/fertilizer/net), loans, development fund,",
        "  trade-boat imports/exports and haggling, family budgets and poverty/prosperity.",
        "• Story button: the six-chapter journal — characters, your choices, the village ending.",
        "  Big decisions need a choice; the result shapes both story and village.",
        "• Daily life: work, food, prayer, adda, sleep; weddings, babies, guests — a living village.",
        "• River current, flood rising from low land, silt feeding fertility; banks erode slowly —",
        "  embankments and trees hold the soil. Plant saplings; mud slows walking.",
        "• Colours: deep blue = river · green-blue + lilies = pond · light green = grass ·",
        "  dark green = fertile · brown = prepared field · pale = sandbar. Distinct at night too.",
        "• Pause menu: profile, settings (sound/music/vibration/graphics/font/language),",
        "  save slots and file export/import, map, daily reward, credits."
    )

    // ---------- quest English (শিরোনাম/লক্ষ্য/বক্তা/সংলাপ/সমাপ্তি) ----------
    data class QuestEn(val title: String, val goal: String, val who: String,
                       val line: String, val done: String)

    val QUESTS_EN: List<QuestEn> = listOf(
        QuestEn("Chapter 1: Landing on the char", "Build 3 houses", "Old Rahim",
            "This char is our home now. How long in tents? Raise three houses first, so the children have a roof.",
            "Houses are up! Now for food — prepare fields and sow seed."),
        QuestEn("Chapter 1: Preparing the soil", "Make 4 fields and sow", "Karima",
            "Char soil is soft; rice will do well. Cut the fields and sow, I will water them.",
            "Seed is sown. When the crop ripens, harvest it into the store."),
        QuestEn("Chapter 1: First harvest", "Harvest ripe crops (2 fields)", "Jasim",
            "The rice is ripe! Delay and the birds will take it. Mark the golden field with Harvest and press 🔨.",
            "First harvest is home. Now we need a place to sell — set up a market."),
        QuestEn("Chapter 1: Raising the market", "Build 1 market", "Alam",
            "When boats dock, people will trade. A market brings money, and the village grows.",
            "The market is lively! Now the children need a school, and a house of prayer."),
        QuestEn("Chapter 1: The village's heart", "Build school and mosque", "Fatema",
            "Houses, crops, market — done. A school and a mosque will make this a true village.",
            "Alhamdulillah! The char is a village now. Grow more houses and fields before the monsoon."),
        QuestEn("Chapter 2: Growing the village", "Reach 8 houses and 10 fields", "Old Rahim",
            "New families want to come. More houses and fields, and be ready before the monsoon.",
            "The village is growing. When monsoon comes the water will rise — careful on low fields!"),
        QuestEn("Chapter 2: Pond fish", "Stock fingerlings and catch fish", "Jasim",
            "The pond sits empty. Select fingerlings under Water, mark the pond and press 🔨. When fish grow, catch and sell them.",
            "Fish are up! The pond is another income for the village."),
        QuestEn("Chapter 2: Water and store", "Build tubewell and warehouse", "Karima",
            "River water is making stomachs bad, and there is nowhere to keep rice. We need a tubewell and a warehouse.",
            "Clean water and a store — done. Now think about livestock."),
        QuestEn("Chapter 2: The barn", "Build a barn and buy 3 animals", "Alam",
            "Cows, goats and ducks mean daily income from milk and eggs. Build a barn, then select an animal, mark the barn and press 🔨.",
            "The animals are here! The village now earns every day."),
        QuestEn("Chapter 3: Raise embankments", "Build 2 embankments before monsoon", "Old Rahim",
            "When Asharh comes, low fields will drown. Embankments on the char's edge will save the land around them.",
            "Embankments are up. Even in monsoon the village will stand, InshaAllah."),
        QuestEn("Chapter 3: Ghat and tea", "Build a boat ghat and a tea stall", "Fatema",
            "A ghat on the riverbank brings boatmen and trade. And a tea stall makes the adda lively.",
            "Boats at the ghat, adda at the stall — the char is a true village now!"),
        QuestEn("Chapter 3: Sonar Gram", "Reach population 20 and happiness 70%", "Old Rahim",
            "Let more families come and every need be met — then this char will earn the name Sonar Gram, the Golden Village.",
            "Sonar Gram! This village, raised from an empty char, is now everyone's pride.")
    )

    /** quest অগ্রগতি দুই ভাষায় (সংখ্যা ভাষা অনুযায়ী)। */
    fun questProgress(g: GameState, index: Int): String {
        if (!L10n.isEn(g)) return bnText(Story.questProgress(g, index))
        fun n(v: Int) = v.toString()
        return when (index) {
            0 -> "Houses ${n(g.countBuilt(BuildingType.HOUSE))}/3"
            1 -> "Sown fields ${n(g.sownTiles())}/4"
            2 -> "Harvests ${n(g.harvested)}/2"
            3 -> "Market ${n(g.countBuilt(BuildingType.MARKET))}/1"
            4 -> "School ${n(g.countBuilt(BuildingType.SCHOOL))}/1 · Mosque ${n(g.countBuilt(BuildingType.MOSQUE))}/1"
            5 -> "Houses ${n(g.countBuilt(BuildingType.HOUSE))}/8 · Fields ${n(g.farmTiles().size)}/10"
            6 -> "Fish caught ${n(g.fishHarvested)}/1"
            7 -> "Tubewell ${n(g.countBuilt(BuildingType.TUBEWELL))}/1 · Warehouse ${n(g.countBuilt(BuildingType.WAREHOUSE))}/1"
            8 -> "Barn ${n(g.countBuilt(BuildingType.BARN))}/1 · Animals ${n(g.animals.size)}/3"
            9 -> "Embankments ${n(g.countBuilt(BuildingType.EMBANK))}/2"
            10 -> "Ghat ${n(g.countBuilt(BuildingType.GHAT))}/1 · Tea stall ${n(g.countBuilt(BuildingType.TEASTALL))}/1"
            11 -> "People ${n(g.population)}/20 · Happiness ${n(g.happiness)}%/70%"
            else -> ""
        }
    }

    fun questTitle(g: GameState, index: Int): String =
        if (L10n.isEn(g)) QUESTS_EN.getOrNull(index)?.title
            ?: Story.quests.getOrNull(index)?.title ?: ""
        else Story.quests.getOrNull(index)?.title ?: ""

    fun questGoal(g: GameState, index: Int): String =
        if (L10n.isEn(g)) QUESTS_EN.getOrNull(index)?.goal
            ?: Story.quests.getOrNull(index)?.goal ?: ""
        else Story.quests.getOrNull(index)?.goal ?: ""

    fun questWho(g: GameState, index: Int): String =
        if (L10n.isEn(g)) QUESTS_EN.getOrNull(index)?.who
            ?: Story.quests.getOrNull(index)?.who ?: ""
        else Story.quests.getOrNull(index)?.who ?: ""

    fun questLine(g: GameState, index: Int): String =
        if (L10n.isEn(g)) QUESTS_EN.getOrNull(index)?.line
            ?: Story.quests.getOrNull(index)?.line ?: ""
        else Story.quests.getOrNull(index)?.line ?: ""

    fun questDone(g: GameState, index: Int): String =
        if (L10n.isEn(g)) QUESTS_EN.getOrNull(index)?.done
            ?: Story.quests.getOrNull(index)?.done ?: ""
        else Story.quests.getOrNull(index)?.done ?: ""

    // ---------- টোস্ট বার্তার English রূপ ----------
    // সিমুলেশনের বার্তা বাংলায় তৈরি হয়; English মোডে পরিচিত বাক্যাংশ
    // বদলে দেওয়া হয় (লম্বা বাক্যাংশ আগে), সংখ্যা সাধারণ অঙ্কে আসে।
    // অজানা অংশ বাংলাতেই থাকে — কখনো খালি/ভাঙা বার্তা নয়।
    private val TOAST_EN: List<Pair<String, String>> = listOf(
        "মাঝির নৌকা ঘাটে ভিড়েছে — কেনাবেচা চলছে।" to "The boatman's boat has docked — trading is on.",
        "গুদাম না থাকায় কিছু ধান নষ্ট হচ্ছে। গুদাম বানালে ধান নিরাপদ থাকবে।" to "Without a warehouse some rice is spoiling. Build one to keep rice safe.",
        "বর্ষা আসছে! আষাঢ়ে পানি বাড়বে — নিচু জমিতে বাঁধ দিলে ফসল বাঁচবে।" to "Monsoon is coming! Water will rise in Asharh — embankments on low fields save crops.",
        "তৈরি হয়ে গেছে।" to "is ready.",
        " বাজার থাকলে এগুলো বিক্রি হয়ে টাকা আসত।" to " With a market these would sell for taka.",
        "তোলা হয়েছে" to "harvested",
        "এখনো পাকেনি" to "is not ripe yet",
        "হয়েছে। পাকলে কাটার টুলে জমি চিহ্নিত করে 🔨 চাপুন।" to "done. When ripe, mark with Harvest and press 🔨.",
        "আগে জমি তৈরি করো (জমি টুল দিয়ে ঘাসজমিতে ছোঁও)।" to "Make a field first (Farm tool on grassland).",
        "ফসল তুলে তারপর বীজ বোনো।" to "Harvest first, then sow.",
        "বীজ বোনা হয়েছে (মজুদের প্যাক থেকে, টাকা লাগেনি)।" to "seed sown (from stock pack, no taka spent).",
        "বীজ বোনা হয়েছে।" to "seed sown.",
        "পোনা শুধু পুকুরে ছাড়া যাবে। পুকুরের পানিতে ছোঁও।" to "Fingerlings only go in ponds. Tap pond water.",
        "মাছ বড় হচ্ছে" to "Fish are growing",
        "হয়েছে। বড় হলে মাছ ধরার টুলে পুকুর চিহ্নিত করে 🔨 চাপুন।" to "done. When grown, mark with Catch and press 🔨.",
        "পুকুরে পোনা ছাড়া হয়েছে। মাছ বড় হতে সময় লাগবে।" to "Fingerlings released. Fish need time to grow.",
        " বাজার থাকলে মাছ বিক্রি হয়ে টাকা আসত।" to " With a market the fish would sell for taka.",
        "মাছ ধরা হয়েছে" to "Fish caught",
        "লেভেল বেড়েছে! এখন লেভেল" to "Level up! Now level",
        "— সাহায্য পর্দার ম্যাপ তালিকায় নতুন ম্যাপ খুলতে পারে।" to "— new maps may open in the map list.",
        "প্রোমো কোড খালি — কোডটা লিখে আবার চেষ্টা করো।" to "Promo code is empty — type the code and try again.",
        "এই প্রোমো কোডটা ঠিক নয়। বানান মিলিয়ে আবার চেষ্টা করো।" to "That promo code is not right. Check the spelling and try again.",
        "এই কোডটা আগেই ব্যবহার করা হয়েছে — প্রতিটা কোড একবারই চলবে।" to "This code was already used — each code works once.",
        "প্রোমো সফল!" to "Promo success!",
        "টাকা যোগ হয়েছে।" to "taka added.",
        "টাকা কম:" to "Not enough taka:",
        "টাকা লাগবে, আছে" to "taka needed, you have",
        "টাকা।" to "taka.",
        "মানচিত্রের বাইরে ছুঁয়েছ। চরের ভেতরে ছোঁও।" to "You tapped outside the map. Tap inside the char.",
        "নদীতে রাস্তা হবে না। কিনারে ঘাট বানালে নৌকা ভিড়বে।" to "No roads on the river. Build a ghat on the bank for boats.",
        "ভবনের ওপর রাস্তা নয়। পাশের খালি জায়গায় ছোঁও।" to "No road over a building. Tap empty land beside it.",
        "এখানে গাছ আছে। আগে ভাঙা টুলে গাছ কেটে কাঠ নাও" to "A tree stands here. Cut it with the Demolish tool for wood first",
        "নদীতে জমি হবে না। ডাঙায় ঘাস বা উর্বর মাটিতে ছোঁও।" to "No fields on the river. Tap grass or fertile soil on land.",
        "পুকুরে জমি নয় — পুকুরে পোনা ছাড়লে মাছ হবে।" to "No field in a pond — stock fingerlings for fish.",
        "জমি তৈরি আছে। বীজ বেছে জমি চিহ্নিত করে 🔨 চাপুন।" to "Field is ready. Select seed, mark the field and press 🔨.",
        "জমি তৈরি। এবার বীজ বেছে জমি চিহ্নিত করে 🔨 চাপুন।" to "Field ready. Select seed, mark the field and press 🔨.",
        "এখানে ফসল নেই। সোনালি জ্বলজ্বলে জমিতে ছোঁও।" to "No crop here. Tap a glowing golden field.",
        "জমি খালি। বীজ বেছে জমি চিহ্নিত করে 🔨 চাপুন।" to "Empty field — choose seed, mark the field and press 🔨.",
        "তাঁবু ভাঙা যাবে না, মানুষ থাকে।" to "Tents cannot be demolished; people live there.",
        "ভেঙে ফেলা হয়েছে, কিছু কাঠ ফেরত পেয়েছ।" to "demolished, some wood recovered.",
        "গাছ কেটে" to "Cut the tree for",
        "কাঠ পেয়েছ" to "wood",
        "জমি খালি করা হয়েছে — ফসলটা নষ্ট হয়ে গেল।" to "Field cleared — the crop was lost.",
        "পুকুর ভাঙা যাবে না। মাছ থাকলে ধরে নাও।" to "Ponds cannot be demolished. Catch the fish first.",
        "এখানে ভাঙার কিছু নেই। ভবন, গাছ, রাস্তা বা জমিতে ছোঁও।" to "Nothing to demolish here. Tap a building, tree, road or field.",
        "নদীতে চারা হবে না। ডাঙায় ছোঁও।" to "No saplings on the river. Tap land.",
        "পুকুরে চারা নয়। পাড়ের ঘাসজমিতে লাগাও।" to "No sapling in a pond. Plant on the grassy bank.",
        "রাস্তার ওপর চারা নয়। পাশের খালি জায়গায় লাগাও।" to "No sapling on a road. Plant on empty land beside it.",
        "জমিতে চারা নয়, ফসল হবে। খালি ঘাসজমিতে লাগাও।" to "No sapling in a field. Plant on empty grassland.",
        "পানি জমে আছে — পানি নামলে চারা লাগাও, নইলে পচে যাবে।" to "Water is standing here — plant when it drains, or it will rot.",
        "ঘাট নদীর কিনারে বানাতে হবে — পাশে নদীর পানি থাকা জায়গায় ছোঁও।" to "A ghat must sit on the riverbank — tap land beside river water.",
        "বাঁধ চরের কিনারার বালু বা ঘাসজমিতে দাও।" to "Place embankments on sand or grass at the char's edge.",
        "কাঠ কম:" to "Not enough wood:",
        "কাঠ লাগবে, আছে" to "wood needed, you have",
        "ভাঙা টুলে গাছ কাটলে কাঠ পাবে।" to "Cut trees with the Demolish tool for wood.",
        "বানানো শুরু হয়েছে।" to "construction has started.",
        "গাছ থেকে" to "Picked",
        "ফল পেড়েছ। বাজার থাকলে বিক্রি হবে।" to "fruit from the tree. A market will sell it.",
        "তৈরি হচ্ছে" to "is being built",
        "একটু অপেক্ষা করো।" to "Please wait a little.",
        "তাঁবু — প্রথম বসতির স্মৃতি। ঘর বানালে মানুষ আরামে থাকবে।" to "Tent — memory of the first settlement. Houses give people comfort.",
        "ঘর — খালি আছে, নতুন পরিবার এলে থাকবে।" to "House — empty, ready for a new family.",
        "স্কুল — ছেলেমেয়েরা পড়ে, গ্রামের সুখ বাড়ে।" to "School — children learn, village happiness rises.",
        "মসজিদ — নামাজ ও শান্তির জায়গা, সুখ বাড়ে।" to "Mosque — a place of prayer and peace; happiness rises.",
        "নলকূপ — পরিষ্কার পানি। আশপাশের জমিতে ফসল দ্রুত বাড়ে।" to "Tubewell — clean water. Nearby crops grow faster.",
        "চায়ের দোকান — আড্ডা আর রোজের আয়। মানুষ বাড়লে আয় বাড়ে।" to "Tea stall — adda and daily income. More people, more income.",
        "বাঁধ — আশপাশের নিচু জমি বর্ষার পানি থেকে বাঁচে।" to "Embankment — protects nearby low land from monsoon water.",
        "কেনা হয়েছে!" to "bought!",
        "পেকেছে! কাটার টুলে জমি চিহ্নিত করে 🔨 চাপুন।" to "is ripe! Mark with Harvest and press 🔨.",
        "তৈরি জমি। বীজ বেছে জমি চিহ্নিত করে 🔨 চাপুন।" to "Prepared field. Choose seed, mark the field and press 🔨.",
        "মাটির রাস্তা। মানুষ এ পথে হাঁটে।" to "Dirt road. People walk this way.",
        "উর্বর মাটি — চাষের জন্য সেরা। জমি টুল বেছে ছুঁলে জমি তৈরি হবে।" to "Fertile soil — best for farming. Pick the Farm tool and tap.",
        "ঘাসজমি। ঘর বানাতে ঘর টুল, জমি করতে জমি টুল বেছে ছোঁও।" to "Grassland. House tool for homes, Farm tool for fields.",
        "ধান" to "Rice", "সবজি" to "Vegetables", "সরিষা" to "Mustard",
        "মাছ" to "Fish", "ফল" to "Fruit", "কাঠ" to "Wood",
        "মণ" to "maund", "ঝুড়ি" to "basket", "টাকা" to "taka",
        "ঘর" to "House", "বাজার" to "Market", "স্কুল" to "School",
        "মসজিদ" to "Mosque", "গোয়াল" to "Barn", "নলকূপ" to "Tubewell",
        "গুদাম" to "Warehouse", "ঘাট" to "Ghat", "বাঁধ" to "Embankment",
        "চিকিৎসা কেন্দ্র" to "Clinic", "চায়ের দোকান" to "Tea stall",
        "রাস্তা" to "Road", "জমি" to "Field", "গরু" to "Cow",
        "ছাগল" to "Goat", "হাঁস" to "Duck"
    )

    /** English মোডে টোস্ট বার্তা; বাংলায় হুবহু। */
    fun toastText(g: GameState, message: String): String {
        if (!L10n.isEn(g)) return message
        var out = message
        for ((bn, en) in TOAST_EN) out = out.replace(bn, en)
        // বাংলা অঙ্ক -> সাধারণ অঙ্ক
        val digits = "০১২৩৪৫৬৭৮৯"
        out = out.map { ch ->
            val i = digits.indexOf(ch)
            if (i >= 0) ('0' + i) else ch
        }.joinToString("")
        return out
    }
}
