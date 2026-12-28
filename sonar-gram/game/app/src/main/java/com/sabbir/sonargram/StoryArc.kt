package com.sabbir.sonargram

import kotlin.math.*

/**
 * E — গল্প (v1.0-dev, অংশ ৩): ছয় অধ্যায়ের পূর্ণ স্টোরিলাইন।
 *  ১ চরে নামা · ২ মাটি তৈরি · ৩ মানুষ আসছে · ৪ বর্ষা ও ভাঙন ·
 *  ৫ নামকরণ · ৬ স্বীকৃতি
 *
 * সবকিছু ডেটা-চালিত: চরিত্র, অধ্যায়, দৃশ্য, সংলাপ (বাংলা+English),
 * পছন্দ ও সমাপ্তি টেবিলে। দৃশ্য ক্রমানুসারে আসে, প্রতিটার শর্ত
 * (quest/ভবন/জনসংখ্যা/ঋতু) পূরণ হলেই। বড় সিদ্ধান্ত storyChoices-এ
 * রেকর্ড হয় এবং পরের দৃশ্য ও সমাপ্তিতে প্রভাব ফেলে। পুরনো সেভে
 * শর্ত পূরণ থাকা দৃশ্যগুলো একে একে আসবে — গ্রাম অক্ষত।
 */
object StoryArc {

    // ------------------------------------------------------------ চরিত্র

    data class Character(
        val id: String, val name: String,
        val roleBn: String, val roleEn: String, val age: Int,
        val backstoryBn: String, val backstoryEn: String,
        val arcBn: String, val arcEn: String,
        val villagerName: String? // গ্রামে থাকলে তার নাম; বাইরের হলে null
    )

    val CHARACTERS: List<Character> = listOf(
        Character("rahim", "বুড়ো রহিম", "প্রবীণ, সবার মুরব্বি", "Elder, everyone's guardian", 62,
            "তিনবার নদীভাঙনে ঘর হারিয়েছেন। শেষবার ভিটে গেছে, কিন্তু বীজের পুঁটলি আর নামাজের জায়নামাজ বাঁচিয়েছেন। এই চরে তিনি শেষবারের মতো শিকড় গাড়তে চান।",
            "Lost his home to river erosion three times. Last time he saved only a bundle of seed and his prayer mat. On this char he wants to put down roots one final time.",
            "ভয় থেকে আস্থা: বর্ষা পার হলে তিনিই গ্রামের নামের প্রস্তাব দেন।",
            "From fear to trust: after surviving the monsoon, he proposes the village name.", "রহিম"),
        Character("dadi", "দাদি করিমা", "দাদি, বীজের রক্ষক", "Grandmother, keeper of seeds", 55,
            "রহিমের স্ত্রী। পুরনো গ্রামের ধান, সরিষা আর লাউয়ের বীজ যত্নে রেখেছেন — তাঁর কাছে বীজ মানেই স্মৃতি। গল্প বলেন, ওষধি চেনেন।",
            "Rahim's wife. She carefully keeps seed from the old village — rice, mustard, gourd. To her, seed is memory. She tells stories and knows herbal remedies.",
            "বীজের পুঁটলি থেকে গ্রামের প্রথম ফসল; নামকরণে তাঁর কথাই সবার মনে ধরে।",
            "From her seed bundle comes the first harvest; at the naming, her words win every heart.", "করিমা"),
        Character("josim", "জসিম", "জেলে", "Fisherman", 34,
            "নদীই তার জীবন। বাবা জেলে ছিলেন, নৌকা ডুবে মারা গেছেন — তাই পানিকে সে সম্মান করে, ভয়ও পায়। মেয়ে মাহিকে স্কুলে পড়াতে চায়।",
            "The river is his life. His father was a fisherman who drowned, so he respects the water and fears it too. He wants his daughter Mahi in school.",
            "পুকুরের মাছ থেকে গ্রামের আয়; বন্যার রাতে তার নৌকাই ভরসা।",
            "Pond fish become village income; on flood night his boat is everyone's hope.", "জসিম"),
        Character("fatema", "ফাতেমা", "তরুণী কৃষক", "Young farmer", 30,
            "জসিমের স্ত্রী, মাটির কাজে সবার আগে। পুরনো গ্রামে অন্যের জমিতে কাজ করত; এখানে প্রথম নিজের জমি পেয়েছে। হাসিখুশি, কিন্তু হিসেবে পাকা।",
            "Josim's wife, first in every field task. In the old village she worked others' land; here she has her own plot for the first time. Cheerful, but sharp with accounts.",
            "নিজের জমি থেকে সবার জমির পরিকল্পনা; পানির ভাগের সিদ্ধান্তে তার গলা সবচেয়ে জোরালো।",
            "From her own plot to planning everyone's fields; her voice is loudest in the water-sharing decision.", "ফাতেমা"),
        Character("alam", "আলম", "দোকানদার", "Shopkeeper", 28,
            "হাটে দোকান দেওয়ার স্বপ্ন নিয়ে এসেছে। কথা বেশি বলে, মন ভালো। বাইরের ব্যবসায়ীর প্রস্তাবে তারই লোভ আর দ্বিধা সবচেয়ে বেশি।",
            "Came dreaming of a shop in the market. Talks a lot, means well. The outside trader's offer tempts and troubles him most.",
            "হাট বসানো থেকে বাণিজ্যের সিদ্ধান্ত — লোভ বনাম গ্রামের ভালো।",
            "From raising the market to the trade decision — greed versus the village good.", "আলম"),
        Character("nurjahan", "নূরজাহান", "শিক্ষক", "Teacher", 26,
            "শহরে পড়াশোনা করে ফিরে এসেছে। বাবা চেয়েছিলেন শহরে থাকুক; সে বেছে নিয়েছে চরের শিশুদের। স্কুল না থাকলেও গাছতলায় পড়ায়।",
            "Studied in the city and came back. Her father wanted her to stay there; she chose the char's children. Even without a school building, she teaches under a tree.",
            "গাছতলার পাঠ থেকে স্কুলঘর; স্বীকৃতির চিঠি তার হাতেই আসে।",
            "From lessons under a tree to a schoolhouse; the recognition letter arrives through her.", "নূরজাহান"),
        Character("selim", "সেলিম", "মাঝি", "Boatman", 24,
            "নদীর প্রতিটা বাঁক চেনে। বাইরের খবর, নতুন মানুষ, বাণিজ্য — সব তার নৌকায় আসে। রোজিনার প্রতি তার টান গ্রামের সবাই জানে, সে ছাড়া।",
            "Knows every bend of the river. Outside news, new people, trade — all arrive on his boat. Everyone knows his feelings for Rojina, except him.",
            "খবর আনা থেকে বন্যায় উদ্ধার; শেষে গ্রামের ভবিষ্যতের নৌকা তার হাতে।",
            "From bringing news to flood rescue; in the end the village's future boat is in his hands.", "সেলিম"),
        Character("rojina", "রোজিনা", "স্বাস্থ্যকর্মী", "Health worker", 22,
            "মায়ের কাছে ধাত্রীবিদ্যা আর প্রাথমিক চিকিৎসা শিখেছে। অসুখে সবার প্রথম ডাক তাকে। শান্ত, দৃঢ় — বন্যার রাতে তার সিদ্ধান্তই জীবন বাঁচায়।",
            "Learned midwifery and first aid from her mother. Everyone calls her first in illness. Calm and firm — on flood night her decisions save lives.",
            "ঘরে ঘরে সেবা থেকে চিকিৎসা কেন্দ্রের দায়িত্ব।",
            "From door-to-door care to running the clinic.", "রোজিনা"),
        Character("mahi", "মাহি", "শিশু, জসিম-ফাতেমার মেয়ে", "Child, Josim and Fatema's daughter", 9,
            "খালার বাড়িতে ছিল, নৌকায় করে চরে আসে। প্রশ্নের শেষ নেই — 'চরের নাম কী?' তার এই প্রশ্ন থেকেই নামকরণের গল্প শুরু।",
            "Was staying at her aunt's house and arrives by boat. Endless questions — 'What is this char's name?' starts the naming story.",
            "নতুন প্রজন্মের চোখে গ্রাম; স্কুলে প্রথম ছাত্রী।",
            "The village through new-generation eyes; the school's first student.", "মাহি"),
        Character("gofur", "ব্যবসায়ী গফুর", "বাইরের পাইকার", "Outside wholesaler", 48,
            "শহরের বড় পাইকার। মিষ্টি কথা, বড় প্রস্তাব — কিন্তু শর্তে একচেটিয়া কারবার। গ্রামের জন্য সুযোগও, ফাঁদও।",
            "A big city wholesaler. Sweet words, a large offer — but the condition is exclusive trade. An opportunity for the village, and a trap.", 
            "তার প্রস্তাবের জবাবই ঠিক করে গ্রাম কার শর্তে বাঁচবে।",
            "The answer to his offer decides on whose terms the village lives.", null),
        Character("kader", "মহাজন কাদের", "মহাজন", "Moneylender", 52,
            "পাশের গ্রামের মহাজন। ঋণ দেয়, সুদ নেয়, কিন্তু কথা রাখলে সেও কথা রাখে। সুনামই তার কাছে আসল জামানত।",
            "Moneylender from the neighbouring village. Lends and takes interest, but keeps his word if you keep yours. Reputation is his real collateral.",
            "ঋণের হিসাব থেকে গ্রামের সুনামের পরীক্ষা।",
            "From loan accounts to a test of the village's reputation.", null)
    ).map(StoryCast::deepen) + StoryCast.visitors

    fun character(id: String): Character =
        CHARACTERS.firstOrNull { it.id == id } ?: CHARACTERS[0]

    fun villagerOf(g: GameState, c: Character): Villager? =
        c.villagerName?.let { name -> g.villagers.firstOrNull { it.name == name } }

    // ------------------------------------------------------------ অধ্যায়

    data class Chapter(val no: Int, val titleBn: String, val titleEn: String,
                       val summaryBn: String, val summaryEn: String)
    val CHAPTERS: List<Chapter> = listOf(
        Chapter(1, "চরে নামা", "Landing on the Char",
            "নদীতে জেগে ওঠা নতুন চরে কয়েকটা পরিবারের প্রথম বসতি।",
            "A few families settle a newly risen char in the river."),
        Chapter(2, "মাটি তৈরি", "Making the Soil",
            "জমি, বীজ, পানি আর প্রথম হাট — মাটি থেকে জীবিকা।",
            "Land, seed, water and the first market — livelihood from soil."),
        Chapter(3, "মানুষ আসছে", "People Are Coming",
            "নৌকায় খবর, শিশু আর নতুন পরিবার; গ্রাম বড় হচ্ছে।",
            "News, a child and new families by boat; the village grows."),
        Chapter(4, "বর্ষা ও ভাঙন", "Monsoon and Erosion",
            "বর্ষার পানি, ভাঙন আর কঠিন সিদ্ধান্তের রাত।",
            "Monsoon water, erosion and a night of hard decisions."),
        Chapter(5, "নামকরণ", "The Naming",
            "চরের নাম, প্রধানের নাম আর বাইরের ব্যবসায়ীর প্রস্তাব।",
            "The char's name, the leader's name and the trader's offer."),
        Chapter(6, "স্বীকৃতি", "Recognition",
            "বাইরের স্বীকৃতি আর গ্রামের ভবিষ্যৎ বেছে নেওয়া।",
            "Outside recognition and choosing the village's future.")
    )

    // ------------------------------------------------------------ দৃশ্য

    enum class Trigger { ALWAYS, QUEST_AT_LEAST, BUILDING, POP_AT_LEAST,
        MONTH_IS, HAPPINESS_AT_LEAST, TAKA_AT_LEAST }

    data class Option(val id: String, val labelBn: String, val labelEn: String,
                      val resultBn: String, val resultEn: String)

    data class Scene(
        val id: String, val chapter: Int, val speakerId: String,
        val titleBn: String, val titleEn: String,
        val linesBn: String, val linesEn: String,
        val trigger: Trigger = Trigger.ALWAYS, val triggerValue: Int = 0,
        val triggerBuilding: BuildingType? = null,
        val choiceId: String? = null, val options: List<Option> = emptyList()
    )

    val SCENES: List<Scene> = listOf(
        // ---- অধ্যায় ১: চরে নামা ----
        Scene("s1_landing", 1, "rahim", "চরে নামা", "Landing",
            "নৌকা থেকে নামতেই পায়ের নিচে নরম পলি। বুড়ো রহিম মাটি ছুঁয়ে বললেন — 'তিনবার ঘর হারাইছি নদীর কাছে। এইবার নদী নিজেই জমি দিছে। এখানেই থাকুম, প্রধান। আগে মাথা গোঁজার ঠাঁই।'",
            "Stepping off the boat, soft silt underfoot. Old Rahim touched the soil: 'Three times the river took my home. This time the river itself gave land. We stay here, leader. First, a roof.'"),
        Scene("s1_seed", 1, "dadi", "বীজের পুঁটলি", "The Seed Bundle",
            "দাদি করিমা কাপড়ের পুঁটলি খুললেন — ধান, সরিষা, লাউয়ের বীজ। 'পুরনো গ্রামের বীজ, প্রধান। মাটি নতুন, বীজ পুরনো — এইভাবেই গ্রাম হয়। ঘর উঠলেই জমিতে হাত দিমু।'",
            "Grandmother Karima opened her cloth bundle — rice, mustard, gourd seed. 'Seed from the old village, leader. New soil, old seed — that is how a village begins. Once houses rise, we work the land.'"),
        Scene("s1_houses", 1, "fatema", "প্রথম ঘর", "First Houses",
            "ঘর উঠেছে! ফাতেমা হেসে বলল, 'এতদিন অন্যের জমিতে খাটছি, এখন নিজের উঠান। এবার জমি তৈরি করো, প্রধান — বীজ বোনার সময় যাইতেছে।'",
            "Houses are up! Fatema laughed: 'All my life I worked others' land; now my own yard. Make the fields, leader — sowing time is passing.'",
            Trigger.QUEST_AT_LEAST, 1),
        // ---- অধ্যায় ২: মাটি তৈরি ----
        Scene("s2_fields", 2, "josim", "জমি আর পুকুর", "Fields and Pond",
            "জসিম পুকুরের দিকে তাকিয়ে বলল, 'জমিতে ধান, পুকুরে মাছ — দুই দিকেই আয় হইলে বর্ষায় টিকুম। পোনা ছাড়ো, প্রধান, মাছ বড় হইতে সময় লাগে।'",
            "Josim looked at the pond: 'Rice in the fields, fish in the pond — income both ways and we survive the monsoon. Stock fingerlings, leader; fish take time to grow.'",
            Trigger.QUEST_AT_LEAST, 2),
        Scene("s2_water", 2, "fatema", "পানির ভাগ", "Sharing the Water",
            "খরায় পুকুরের পানি কমেছে। ফাতেমা বলল, 'পানি সবার লাগবে — খাওয়ার, জমির, পশুর। ভাগটা ঠিক করো, প্রধান, নইলে ঝগড়া বাঁধবে।' সবার চোখ তোমার দিকে।",
            "Drought has lowered the pond. Fatema said: 'Everyone needs water — drinking, fields, animals. Decide the sharing, leader, or quarrels will start.' All eyes are on you.",
            Trigger.QUEST_AT_LEAST, 3, choiceId = "water_share", options = listOf(
                Option("fair_turns", "পালা করে সবার ভাগ", "Fair turns for all",
                    "পালা ঠিক হলো — সকালে খাওয়ার পানি, দুপুরে জমি, বিকেলে পশু। ঝগড়া থামল, মানুষের মনে ভরসা বাড়ল।",
                    "Turns were set — drinking water in the morning, fields at noon, animals in the evening. Quarrels stopped; trust grew."),
                Option("fields_first", "আগে জমির পানি", "Fields first",
                    "জমিতে পানি গেল, ফসল বাঁচল। কিন্তু খাওয়ার পানির জন্য মেয়েদের দূরে যেতে হলো — মনে ক্ষোভ রইল।",
                    "Water went to the fields and the crop survived. But women had to walk far for drinking water — resentment remained."),
                Option("sell_water", "পানি বেচে আয়", "Sell the water",
                    "পাশের নৌকার লোকের কাছে পানি বেচে টাকা এলো। গ্রামের কেউ কেউ বলল, 'পানি বেচা ঠিক হইল না।'",
                    "Selling water to passing boats brought money. Some villagers said: 'Selling water was not right.'")
            )),
        Scene("s2_market", 2, "alam", "হাট বসেছে", "The Market Opens",
            "আলম দোকানের ছাউনি টাঙিয়ে চিৎকার করল, 'হাট বসছে! এখন ফসল বেচা যাইবো, জিনিস কেনা যাইবো।' দাদি বললেন, 'হাট মানেই গ্রামের প্রাণ, বাবা।'",
            "Alam hung his shop canopy and shouted: 'The market is open! Now we can sell crops and buy goods.' Grandmother said: 'A market is a village's heartbeat, son.'",
            Trigger.BUILDING, triggerBuilding = BuildingType.MARKET),
        Scene("s2_school_dream", 2, "nurjahan", "গাছতলার পাঠ", "Lessons Under a Tree",
            "নূরজাহান গাছতলায় শিশুদের বর্ণমালা শেখাচ্ছে। 'স্কুলঘর না থাকলেও পড়া থামবে না, প্রধান। তবে বৃষ্টি এলে বই ভিজে যায় — একটা ঘর হলে...'",
            "Nurjahan teaches children the alphabet under a tree. 'Without a schoolhouse, learning still goes on, leader. But rain soaks the books — if we had a room...'",
            Trigger.QUEST_AT_LEAST, 4),
        // ---- অধ্যায় ৩: মানুষ আসছে ----
        Scene("s3_news", 3, "selim", "মাঝির খবর", "The Boatman's News",
            "সেলিম নৌকা ভিড়িয়ে বলল, 'ওপারে খবর গেছে — নতুন চরে গ্রাম হইতেছে। দুই-তিন পরিবার আসতে চায়। ঘর আর খাবার থাকলে মানুষ আসবোই, প্রধান।'",
            "Selim docked his boat: 'Word has spread across the river — a village is rising on the new char. Two or three families want to come. With houses and food, people will come, leader.'",
            Trigger.POP_AT_LEAST, 10),
        Scene("s3_mahi", 3, "mahi", "মাহি এলো", "Mahi Arrives",
            "নৌকা থেকে ছোট্ট মাহি নেমে দৌড়ে এলো। 'আব্বা! এইটা আমাদের গ্রাম? নাম কী এই চরের?' জসিম হাসল, ফাতেমার চোখ ভিজে গেল। প্রশ্নটা সবার মনে রয়ে গেল — চরের নাম কী?",
            "Little Mahi ran off the boat. 'Father! Is this our village? What is this char's name?' Josim laughed; Fatema's eyes filled. The question stayed with everyone — what is the char's name?",
            Trigger.POP_AT_LEAST, 12),
        Scene("s3_new_family", 3, "rahim", "নতুন পরিবার", "A New Family",
            "ঘাটে এক পরিবার এসে দাঁড়িয়েছে — ভাঙনে সব হারিয়ে। বুড়ো রহিম বললেন, 'আমরাও একদিন এমনেই আইছিলাম, প্রধান। জায়গা দিমু, নাকি ফিরাইয়া দিমু?'",
            "A family stands at the ghat — they lost everything to erosion. Old Rahim said: 'We came just like this one day, leader. Do we make room, or turn them away?'",
            Trigger.POP_AT_LEAST, 14, choiceId = "new_family", options = listOf(
                Option("welcome", "স্বাগত জানাও, জায়গা দাও", "Welcome them, make room",
                    "পরিবারটা থেকে গেল। খাবারে টান পড়ল, কিন্তু গ্রাম বড় হলো — আর মানুষের মনে জায়গা হলো আরও বড়।",
                    "The family stayed. Food stretched thin, but the village grew — and hearts grew larger still."),
                Option("condition", "শর্তে থাকতে দাও", "Let them stay, with conditions",
                    "কাজের শর্তে থাকতে দেওয়া হলো। পরিবারটা কৃতজ্ঞ, তবে মনে একটু দূরত্ব রয়ে গেল।",
                    "They stayed on condition of work. The family is grateful, though a little distance remains."),
                Option("turn_away", "ফিরিয়ে দাও", "Turn them away",
                    "নৌকা ফিরে গেল। ঘাটে নীরবতা। দাদি শুধু বললেন, 'নদী সব দেখে, বাবা।'",
                    "The boat turned back. Silence at the ghat. Grandmother only said: 'The river sees everything, son.'")
            )),
        Scene("s3_clinic", 3, "rojina", "রোজিনার সেবা", "Rojina's Care",
            "রোজিনা ঘরে ঘরে ওষুধ আর পরামর্শ দিয়ে ফিরছে। 'অসুখে সবাই আমাকেই ডাকে, প্রধান। একটা চিকিৎসা কেন্দ্র হলে ওষুধ রাখা যেত, রোগীও শুতে পারত।'",
            "Rojina returns from house to house with medicine and advice. 'Everyone calls me in illness, leader. A clinic would let us store medicine and rest patients.'",
            Trigger.POP_AT_LEAST, 16),
        // ---- অধ্যায় ৪: বর্ষা ও ভাঙন ----
        Scene("s4_monsoon_comes", 4, "rahim", "বর্ষা আসছে", "The Monsoon Comes",
            "আকাশ কালো, নদীর পানি বাড়ছে। বুড়ো রহিম বললেন, 'আষাঢ় আইতেছে, প্রধান। নিচু জমি ডুববো, কিনারা ভাঙবো। বাঁধ আর নৌকা — দুইটাই লাগবো, টাকা একটার।'",
            "The sky darkens, the river rises. Old Rahim said: 'Asharh is coming, leader. Low land will drown, banks will break. We need both embankment and boat — money covers one.'",
            Trigger.QUEST_AT_LEAST, 9),
        Scene("s4_embank_boat", 4, "selim", "বাঁধ বনাম নৌকা", "Embankment or Boat",
            "সেলিম বলল, 'বাঁধ দিলে জমি বাঁচবো, নৌকা কিনলে মানুষ বাঁচবো আর বাণিজ্য চলবো। দুইটায় অল্প অল্পও হয়। সিদ্ধান্ত তোমার, প্রধান।'",
            "Selim said: 'An embankment saves land; a boat saves people and keeps trade moving. Or a little of both. The decision is yours, leader.'",
            Trigger.QUEST_AT_LEAST, 10, choiceId = "embank_vs_boat", options = listOf(
                Option("embank", "বাঁধ ৳৪০০", "Embankment ৳400",
                    "কিনারা জুড়ে বাঁধ উঠল। বর্ষায় জমি বাঁচল, কিন্তু যাতায়াত কঠিন রয়ে গেল।",
                    "The embankment rose along the bank. Fields survived the monsoon, but travel stayed hard."),
                Option("boat", "নৌকা ৳৪০০", "Boat ৳400",
                    "নতুন নৌকা এলো। বাণিজ্য আর যাতায়াত সহজ হলো, তবে নিচু জমিতে পানি উঠল।",
                    "A new boat arrived. Trade and travel eased, though water entered the low fields."),
                Option("both", "দুটো ৳৩০০", "Both ৳300",
                    "বাঁধও হলো অর্ধেক, পুরনো নৌকাও মেরামত হলো। কোনোটাই পুরো নয়, কিন্তু গ্রাম টিকে গেল।",
                    "Half an embankment, and the old boat repaired. Neither complete, but the village endured."),
                Option("defer", "খরচ স্থগিত", "Skip spending",
                    "এবার মেরামত হলো না। বর্ষার ঝুঁকি রয়েই গেল।",
                    "Repairs will have to wait. The monsoon risk remains.")
            )),
        Scene("s4_flood_night", 4, "rojina", "বন্যার রাত", "Flood Night",
            "রাতে পানি উঠল উঠানে। রোজিনা চিৎকার করল, 'প্রধান! নৌকা একটা, সময় কম। আগে কাদের তুলবো — শিশু-বুড়ো, ফসল-গুদাম, নাকি পশু?'",
            "At night water entered the yards. Rojina shouted: 'Leader! One boat, little time. Whom do we move first — children and elders, crops and store, or animals?'",
            Trigger.MONTH_IS, 2, choiceId = "flood_rescue", options = listOf(
                Option("people_first", "মানুষ আগে · ১৫ মণ", "People · 15 rice",
                    "সবাই নিরাপদে উঁচু জায়গায় উঠল। কিছু ফসল নষ্ট হলো, কিন্তু একটা প্রাণও যায়নি — গ্রাম এটা ভুলবে না।",
                    "Everyone reached high ground safely. Some crops were lost, but not one life — the village will not forget this."),
                Option("crops_first", "ফসল ও গুদাম আগে", "Crops and store first",
                    "ধান বাঁচল, খাবারের চিন্তা কমল। কিন্তু বুড়ো রহিম সারারাত পানিতে দাঁড়িয়ে ছিলেন — মানুষের মনে দাগ রইল।",
                    "The rice was saved and food worry eased. But old Rahim stood in water all night — it left a mark on people's hearts."),
                Option("animals_first", "পশু আগে", "Animals first",
                    "গরু-ছাগল বাঁচল, রোজের আয় টিকল। মানুষ নিজে নিজে উঠল — কেউ কিছু বলল না, তবে চোখে প্রশ্ন ছিল।",
                    "Cattle and goats survived, daily income endured. People climbed up on their own — no one spoke, but questions remained in their eyes.")
            )),
        Scene("s4_after_flood", 4, "dadi", "পানি নামল", "The Water Recedes",
            "পানি নেমেছে, জমিতে পলির স্তর। দাদি মাটি হাতে নিয়ে বললেন, 'নদী নেয়ও, দেয়ও। এই পলিতে এবার ফসল দ্বিগুণ হইবো, দেখিস।'",
            "The water receded, leaving silt on the fields. Grandmother held the soil: 'The river takes, and the river gives. This silt will double the harvest, you will see.'",
            Trigger.QUEST_AT_LEAST, 11),
        // ---- অধ্যায় ৫: নামকরণ ----
        Scene("s5_name_question", 5, "mahi", "নাম কী?", "What Is the Name?",
            "মাহি স্কুলের খাতা দেখাল — 'আমার গ্রামের নাম' রচনায় সে আটকে গেছে। 'প্রধান, আমাদের চরের নামই তো নাই! নাম ছাড়া গ্রাম হয়?' সবাই হেসে উঠল, তারপর চুপ করে গেল — সত্যিই তো।",
            "Mahi showed her school notebook — stuck on the essay 'My Village's Name'. 'Leader, our char has no name! Can a village exist without a name?' Everyone laughed, then fell silent — she was right.",
            Trigger.POP_AT_LEAST, 18),
        Scene("s5_naming", 5, "dadi", "নামকরণ", "The Naming",
            "সন্ধ্যায় সবাই বসল। দাদি বললেন, 'নাম শুধু ডাক না, বাবা — নাম হইলো পরিচয়। চরের নাম আর প্রধানের নাম, দুইটাই আজ ঠিক হোক। তুমি বলো, প্রধান।'",
            "In the evening everyone sat together. Grandmother said: 'A name is not just a call, son — a name is identity. Let both the char's name and the leader's name be settled today. You decide, leader.'",
            Trigger.POP_AT_LEAST, 18, choiceId = "naming", options = listOf(
                Option("own_name", "নিজের দেওয়া নাম রাখি", "Keep the name I gave",
                    "তোমার দেওয়া নামই রইল — চরের নাম আর তোমার নাম, দুটোই তুমি নিজে ঠিক করে দিলে। নাম বদলাতে চাইলে প্রোফাইল থেকে যেকোনো সময় পারবে।",
                    "The name you gave remains — both the char's name and yours, chosen by you. You can change them anytime from the profile."),
                Option("sonar_gram", "নাম হোক: সোনার গ্রাম", "Name it: Sonar Gram",
                    "'সোনার গ্রাম!' মাহি খাতায় বড় করে লিখল। বুড়ো রহিম বললেন, 'সোনা মাটিতে না, মানুষে। নামটা ঠিক আছে।'",
                    "'Sonar Gram — Golden Village!' Mahi wrote it large in her notebook. Old Rahim said: 'The gold is not in the soil, it is in the people. The name is right.'"),
                Option("river_name", "নদীর নামে নাম", "Named after the river",
                    "নদীর নামেই চরের নাম হলো। সেলিম বলল, 'নদী দিছে জমি, নদীর নামেই থাকুক — কৃতজ্ঞতা।'",
                    "The char took the river's name. Selim said: 'The river gave the land; let it carry the river's name — gratitude.'")
            )),
        Scene("s5_merchant", 5, "gofur", "ব্যবসায়ীর প্রস্তাব", "The Trader's Offer",
            "পাইকার গফুর নৌকা ভিড়িয়ে বলল, 'প্রধান, তোমাদের সব ফসল-মাছ আমি কিনুম, ভালো দরে — শর্ত একটাই, অন্য কারো কাছে বেচতে পারবা না। অগ্রিম টাকাও দিমু।' আলমের চোখ চকচক করছে।",
            "Wholesaler Gofur docked and said: 'Leader, I will buy all your crops and fish at a good price — one condition: you sell to no one else. Advance money too.' Alam's eyes are shining.",
            Trigger.POP_AT_LEAST, 18, choiceId = "merchant_offer", options = listOf(
                Option("exclusive", "একচেটিয়া চুক্তি নাও", "Take the exclusive deal",
                    "অগ্রিম টাকা এলো, ঘর-রাস্তা হলো। কিন্তু দর এখন গফুরের হাতে — হাটের দোকানদাররা মুখ চাওয়াচাওয়ি করে।",
                    "Advance money arrived; houses and roads followed. But prices are now in Gofur's hands — market shopkeepers exchange uneasy looks."),
                Option("fair_trade", "ন্যায্য বাণিজ্য, শর্ত ছাড়া", "Fair trade, no exclusivity",
                    "'কিনতে চাইলে হাটের দরে কেনো, সবার মতো।' গফুর হেসে রাজি হলো — সুনাম বাড়ল, দরও ঠিক রইল।",
                    "'Buy at market price, like everyone.' Gofur laughed and agreed — reputation grew, prices stayed fair."),
                Option("refuse", "প্রস্তাব ফিরিয়ে দাও", "Refuse the offer",
                    "গফুর নৌকা ছাড়ল। টাকা এলো না, কিন্তু গ্রামের স্বাধীনতা রইল। আলম দীর্ঘশ্বাস ফেলে বলল, 'হইতো ঠিকই করছো, প্রধান।'",
                    "Gofur's boat left. No money came, but the village kept its freedom. Alam sighed: 'Maybe you did right, leader.'")
            )),
        Scene("s5_teacher_letter", 5, "nurjahan", "শিক্ষকের চিঠি", "The Teacher's Letter",
            "নূরজাহান বলল, 'আমি জেলা শিক্ষা অফিসে আমাদের গ্রামের কথা লিখেছি, প্রধান — স্কুল, শিশু, সব। জবাব এলে গ্রামটা কাগজেও নাম পাবে।'",
            "Nurjahan said: 'I wrote to the district education office about our village, leader — the school, the children, everything. If they reply, the village will have a name on paper too.'",
            Trigger.BUILDING, triggerBuilding = BuildingType.SCHOOL),
        // ---- অধ্যায় ৬: স্বীকৃতি ----
        Scene("s6_recognition", 6, "nurjahan", "স্বীকৃতির চিঠি", "The Recognition Letter",
            "চিঠি এসেছে! জেলা থেকে জানিয়েছে — নতুন চরের গ্রামটি এখন সরকারি তালিকায়, স্কুলের অনুমোদনও মিলেছে। মাহি চিৎকার করল, 'আমাদের গ্রামের নাম কাগজে উঠছে!' বুড়ো রহিম চোখ মুছলেন।",
            "The letter arrived! The district confirms — the new char village is now on the official list, and the school is approved. Mahi shouted: 'Our village's name is on paper!' Old Rahim wiped his eyes.",
            Trigger.QUEST_AT_LEAST, 12),
        Scene("s6_future", 6, "rahim", "গ্রামের ভবিষ্যৎ", "The Village's Future",
            "বুড়ো রহিম বললেন, 'নাম হইলো, স্বীকৃতি হইলো। এখন প্রশ্ন একটাই, প্রধান — এই গ্রাম কোন পথে যাইবো? বাণিজ্যে বড়, প্রকৃতির সঙ্গে আপসে টেকসই, নাকি শহরের দিকে?'",
            "Old Rahim said: 'We have a name, we have recognition. Now one question remains, leader — which path will this village take? Grow through trade, endure in balance with nature, or turn toward the city?'",
            Trigger.QUEST_AT_LEAST, 12, choiceId = "future", options = listOf(
                Option("trade", "বাণিজ্যে সমৃদ্ধ গ্রাম", "A village prosperous through trade",
                    "ঘাট বড় হলো, হাট জমল, নৌকা আসতে লাগল রোজ। টাকা এলো, সঙ্গে এলো বাইরের হাওয়া।",
                    "The ghat grew, the market thrived, boats came daily. Money arrived, and with it the outside wind."),
                Option("nature", "প্রকৃতির সঙ্গে আপস", "In balance with nature",
                    "গাছ লাগানো হলো কিনারা জুড়ে, পুকুর রক্ষা পেল। গ্রাম ধীরে বাড়ল, কিন্তু শিকড় গভীর হলো।",
                    "Trees were planted along the banks, the pond protected. The village grew slowly, but its roots went deep."),
                Option("city", "শহরমুখী গ্রাম", "A village turning to the city",
                    "ছেলেমেয়েরা শহরে পড়তে গেল, টাকা পাঠাতে লাগল। গ্রাম বদলাল — কিছু পেল, কিছু হারাল।",
                    "Children went to study in the city and sent money home. The village changed — gaining some things, losing others.")
            )),
        Scene("s6_ending", 6, "dadi", "সমাপ্তি", "The Ending",
            "দাদি সন্ধ্যায় উঠানে বসে বললেন, 'শূন্য চর থেকে গ্রাম হইলো, বাবা। গল্পটা এখানে শেষ না — প্রতিদিনের জীবনেই গল্প চলবো। তুমি ছিলে প্রধান, তুমিই থাকো।'",
            "In the evening Grandmother sat in the yard: 'From an empty char a village rose, son. The story does not end here — it continues in everyday life. You were the leader; stay the leader.'",
            Trigger.QUEST_AT_LEAST, 12)
    )

    // ------------------------------------------------------------ সমাপ্তি

    data class Ending(val id: String, val titleBn: String, val titleEn: String,
                      val textBn: String, val textEn: String)
    val ENDINGS: List<Ending> = listOf(
        Ending("prosperous", "সমৃদ্ধ গ্রাম", "The Prosperous Village",
            "হাটে ভিড়, ঘাটে নৌকা, ঘরে ঘরে জমা। শূন্য চর এখন এলাকার বাণিজ্যের কেন্দ্র — মানুষ বলে, 'ওই যে সোনার গ্রাম।' বুড়ো রহিমের চোখে তৃপ্তি: এইবার শিকড় টিকেছে।",
            "A crowded market, boats at the ghat, savings in every home. The empty char is now the area's trade centre — people say, 'That is the Golden Village.' Contentment in old Rahim's eyes: this time the roots held."),
        Ending("nature", "প্রকৃতির সঙ্গে আপস", "In Balance with Nature",
            "কিনারায় গাছের সারি, পুকুরে শাপলা, বর্ষায় পানি এলেও গ্রাম জানে কীভাবে টিকতে হয়। নদী আর গ্রাম এখন একে অপরের প্রতিবেশী — কেউ কারো শত্রু নয়।",
            "Rows of trees on the banks, lilies on the pond; when monsoon water comes, the village knows how to endure. River and village are neighbours now — neither is the other's enemy."),
        Ending("city", "শহরমুখী গ্রাম", "The City-Bound Village",
            "স্কুলের ছেলেমেয়েরা শহরে গেছে, টাকা আসে, পাকা রাস্তা হয়েছে। গ্রাম বদলে গেছে — সন্ধ্যায় উঠানে মানুষ কম, কিন্তু প্রতিটা ঘরে আলো জ্বলে। মাহি বলে, 'আমি ফিরে আসব, শিক্ষক হয়ে।'",
            "Schoolchildren have gone to the city, money comes home, the road is paved. The village has changed — fewer people in evening yards, but every home has light. Mahi says: 'I will come back, as a teacher.'")
    ) + StoryThreads.endings

    fun ending(id: String): Ending? = ENDINGS.firstOrNull { it.id == id }

    /** সমাপ্তির হিসাব: পছন্দ + গ্রামের আসল অবস্থা মিলিয়ে। */
    fun endingScores(g: GameState): Map<String, Int> {
        val trees = g.tiles.sumOf { row -> row.count { it.tree } }
        var prosperous = g.taka / 300 + g.population +
            g.countBuilt(BuildingType.MARKET) * 8 +
            g.countBuilt(BuildingType.GHAT) * 8 +
            g.economy.tradeVisits * 2 + Economy.prosperityIndex(g) / 2
        var nature = trees / 2 + g.countBuilt(BuildingType.EMBANK) * 5 +
            min(15, g.fruit) + g.countBuilt(BuildingType.TUBEWELL) * 3 +
            if (g.economy.embankBoostDays > 0) 6 else 0
        var city = g.countBuilt(BuildingType.SCHOOL) * 7 +
            g.countBuilt(BuildingType.CLINIC) * 7 + g.level * 4 +
            g.taka / 500 + g.stats.peakPopulation / 2
        when (g.choiceOf("future")) {
            "trade" -> prosperous += 28
            "nature" -> nature += 28
            "city" -> city += 28
        }
        when (g.choiceOf("merchant_offer")) {
            "exclusive" -> { prosperous += 10; nature -= 4 }
            "fair_trade" -> { prosperous += 5; city += 3 }
            "refuse" -> nature += 6
        }
        when (g.choiceOf("embank_vs_boat")) {
            "embank" -> nature += 8
            "boat" -> prosperous += 8
            "both" -> { nature += 4; prosperous += 4 }
        }
        when (g.choiceOf("water_share")) {
            "fair_turns" -> nature += 6
            "sell_water" -> prosperous += 5
        }
        when (g.choiceOf("flood_rescue")) {
            "people_first" -> nature += 4
            "crops_first" -> prosperous += 4
        }
        return mapOf("prosperous" to prosperous, "nature" to nature, "city" to city)
    }

    fun computeEnding(g: GameState): String {
        if (g.story.endingId.isNotEmpty() && ending(g.story.endingId) != null) return g.story.endingId
        if (g.choiceOf("charter") == "sign") {
            val (a, b) = StoryThreads.votes(g)
            if (a + b == 8) return StoryThreads.proposal(g).id
        }
        val scores = endingScores(g)
        val future = g.choiceOf("future")
        val futureEnding = when (future) {
            "trade" -> "prosperous"; "nature" -> "nature"; "city" -> "city"
            else -> null
        }
        val best = scores.maxByOrNull { it.value }?.key ?: "prosperous"
        // পছন্দের ওজন সবচেয়ে বেশি; তবে গ্রামের অবস্থা একেবারে উল্টো হলে
        // অবস্থাই জেতে (স্কোরের ব্যবধান ২৫-এর বেশি হলে)।
        if (futureEnding != null &&
            (scores[best] ?: 0) - (scores[futureEnding] ?: 0) <= 25) return futureEnding
        return best
    }

    // ------------------------------------------------------------ ইঞ্জিন

    fun triggerMet(g: GameState, scene: Scene): Boolean = g.questIndex >= Story.quests.size || when (scene.trigger) {
        Trigger.ALWAYS -> true
        Trigger.QUEST_AT_LEAST -> g.questIndex >= scene.triggerValue
        Trigger.BUILDING -> scene.triggerBuilding?.let {
            g.countBuilt(it) >= 1 } ?: true
        Trigger.POP_AT_LEAST -> g.population >= scene.triggerValue
        Trigger.MONTH_IS -> g.month == scene.triggerValue
        Trigger.HAPPINESS_AT_LEAST -> g.happiness >= scene.triggerValue
        Trigger.TAKA_AT_LEAST -> g.taka >= scene.triggerValue
    }

    fun nextScene(g: GameState): Scene? =
        SCENES.getOrNull(g.story.sceneIndex.coerceIn(0, SCENES.size))

    fun isComplete(g: GameState): Boolean = g.story.sceneIndex >= SCENES.size

    fun chapterOf(g: GameState): Int =
        g.story.extra?.scene?.chapter?.takeIf { it > 0 } ?: nextScene(g)?.chapter ?: CHAPTERS.size

    /** অধ্যায় অনুযায়ী (শেষ দৃশ্য, মোট দৃশ্য)। */
    fun chapterProgress(g: GameState, chapter: Int): Pair<Int, Int> {
        val scenes = SCENES.withIndex().filter { it.value.chapter == chapter }
        val done = scenes.count { it.index < g.story.sceneIndex }
        val extra = StoryThreads.beats.filter { it.scene.chapter == chapter }
        return (done + extra.count { it.done(g) }) to (scenes.size + extra.size)
    }

    private fun sceneText(g: GameState, scene: Scene): String {
        val en = L10n.isEn(g)
        val title = if (en) scene.titleEn else scene.titleBn
        val lines = if (en) scene.linesEn else scene.linesBn
        if (scene.chapter == 0) return "【$title】\n$lines"
        val chapter = CHAPTERS.getOrNull(scene.chapter - 1)
        val chTitle = if (en) chapter?.titleEn else chapter?.titleBn
        return "【${if (en) "Chapter" else "অধ্যায়"} ${L10n.num(g, scene.chapter)}: $chTitle · $title】\n$lines"
    }

    /**
     * পরের দৃশ্য দেখানো (সংলাপ খালি থাকলে ও শর্ত পূরণ হলে)।
     * Simulation.tick থেকে ডাকা হয়। মূল দৃশ্যের নম্বর সেভের সঙ্গে স্থির থাকে।
     * ফেরত: দৃশ্য দেখানো হলো কি না।
     */
    fun maybePresent(g: GameState): Boolean {
        if (g.dialogue != null || g.story.presentedScene >= 0 || g.story.extra != null) return false
        val page = WorldStory.next(g)
        if (page != null) {
            g.story.extra = page
            g.dialogueWho = StoryCast.name(g, character(page.scene.speakerId))
            g.dialogueKind = 0
            g.dialogue = sceneText(g, page.scene)
            return true
        }
        val idx = g.story.sceneIndex
        val scene = SCENES.getOrNull(idx) ?: return false
        if (!triggerMet(g, scene)) return false
        present(g, idx, scene)
        return true
    }

    private fun present(g: GameState, idx: Int, scene: Scene) {
        g.story.presentedScene = idx
        if (scene.choiceId != null) g.story.pendingChoiceScene = idx
        // দৃশ্যের পার্শ্ব-ঘটনা
        when (scene.id) {
            "s3_mahi" -> spawnMahi(g)
            "s6_ending" -> {
                if (g.story.endingId.isEmpty()) {
                    g.story.endingId = computeEnding(g)
                    g.unlockAchievement("ending_reached")
                    Engine.festivalBurst(g, 32.5f, 23f, 64)
                }
            }
        }
        if (scene.chapter >= 4) g.unlockAchievement("story_half")
        renderDialogue(g,scene)
    }

    // Re-render the active text only. Presenting the scene again could replay rewards.
    private fun renderDialogue(g: GameState, scene: Scene) {
        val speaker = character(scene.speakerId)
        g.dialogueWho = StoryCast.name(g, speaker)
        g.dialogueKind = 0
        g.dialogue = if (scene.id == "s6_ending") {
            val end = ending(g.story.endingId)
            val en = L10n.isEn(g)
            sceneText(g, scene) + "\n\n" +
                (if (en) "【Ending: ${end?.titleEn}】\n${end?.textEn}"
                 else "【সমাপ্তি: ${end?.titleBn}】\n${end?.textBn}")
        } else sceneText(g, scene)
    }

    fun changeLanguage(g: GameState, language: Lang) {
        if (language == g.settings.language) return
        val text = g.dialogue
        val welcome = text == Official.welcome(g)
        val quest = if (text == null) -1 else Story.quests.indices.firstOrNull {
            text == Official.questLine(g,it) || text == Official.questDone(g,it)
        } ?: -1
        val done = quest >= 0 && text == Official.questDone(g,quest)
        g.settings.language = language
        Simulation.refreshNeeds(g)
        if (text == null) return
        if (welcome) {
            g.dialogue = Official.welcome(g)
            g.dialogueWho = if (L10n.isEn(g)) "Old Rahim" else "বুড়ো রহিম"
            return
        }
        val scene = g.story.extra?.scene ?: SCENES.getOrNull(g.story.presentedScene)
        if (scene != null) { renderDialogue(g,scene); return }
        if (quest >= 0) {
            g.dialogue = if (done) Official.questDone(g,quest) else Official.questLine(g,quest)
            g.dialogueWho = Official.questWho(g,quest)
            return
        }
        val local = LocalQuests.chains[g.mapId]?.choice
        for (entry in SCENES.asSequence() + StoryThreads.beats.asSequence().map { it.scene } + listOfNotNull(local)) {
            val option = entry.options.firstOrNull { text == it.resultBn || text == it.resultEn } ?: continue
            g.dialogue = if (L10n.isEn(g)) option.resultEn else option.resultBn
            g.dialogueWho = StoryCast.name(g,character(entry.speakerId))
            return
        }
    }

    /** মাহিকে গ্রামে আনা (জসিম-ফাতেমার পরিবারে), আগে থেকে থাকলে নয়। */
    fun spawnMahi(g: GameState): Villager? {
        g.villagers.firstOrNull { it.name == "মাহি" }?.let { return it }
        val parent = g.villagers.firstOrNull { it.name == "ফাতেমা" }
            ?: g.villagers.firstOrNull { it.name == "জসিম" }
        val fam = parent?.let { g.familyOf(it) } ?: g.families.firstOrNull()
        val home = parent?.let { Living.homeOf(g, it) }
        val mahi = Villager((home?.first ?: 32) + 0.5f, (home?.second ?: 24) + 1.2f,
            "মাহি", 320).apply {
            id = g.nextVillagerId++; age = 9; job = "শিক্ষার্থী"
            health = 96; mood = 88; speed = 0.8f; prevX = x; prevY = y
        }
        Living.walkableNear(g, mahi.x.toInt(), mahi.y.toInt(), mahi.id)?.let {
            mahi.x = it.first + 0.5f; mahi.y = it.second + 0.5f
            mahi.prevX = mahi.x; mahi.prevY = mahi.y
        }
        if (fam != null) {
            mahi.familyId = fam.id
            if (mahi.id !in fam.memberIds) fam.memberIds.add(mahi.id)
            for (mid in fam.memberIds) {
                val m = g.villagerById(mid) ?: continue
                if (m.id == mahi.id) continue
                if (g.relationshipBetween(m.id, mahi.id) == null)
                    g.relationships.add(Relationship(m.id, mahi.id,
                        if (m.age >= 25) RelationKind.PARENT else RelationKind.SIBLING)
                        .apply { affinity = 85 })
            }
        }
        Land.rescue(g,mahi)
        g.villagers.add(mahi)
        g.population = max(g.population, g.villagers.size)
        g.story.flags.add("mahi_arrived")
        return mahi
    }

    /** Both dialogue buttons and tap handling use this lookup. */
    fun pendingChoice(g: GameState): Scene? =
        g.story.extra?.scene?.takeIf { it.choiceId != null } ?: SCENES.getOrNull(g.story.pendingChoiceScene)

    /** Return false until the player commits a choice. */
    fun onDialogueDismissed(g: GameState): Boolean {
        if (pendingChoice(g) != null) return false
        g.story.extra?.let {
            it.read(g)
            g.story.extra = null
            return true
        }
        val idx = g.story.presentedScene
        if (idx >= 0) {
            g.story.presentedScene = -1
            if (idx == g.story.sceneIndex) g.story.sceneIndex++
            if (isComplete(g)) g.story.endingSeen = true
        }
        return true
    }

    /** পছন্দ নেওয়া: রেকর্ড + ফল প্রয়োগ + ফলাফলের সংলাপ। */
    fun choose(g: GameState, optionId: String): String? {
        val idx = g.story.pendingChoiceScene
        val scene = pendingChoice(g) ?: return null
        val option = scene.options.firstOrNull { it.id == optionId } ?: return null
        val choiceId = scene.choiceId ?: return null
        val cost = investmentCost(choiceId,optionId)
        if (cost > g.taka) {
            Simulation.say(g, if (L10n.isEn(g)) "Need $cost taka. You have "+g.taka
                else "টাকা লাগবে "+bn(cost)+", আছে "+bn(g.taka)+"।")
            return null
        }
        if (choiceId == "flood_rescue" && optionId == "people_first" && g.rice < 15) {
            Simulation.say(g, if (L10n.isEn(g)) "Need 15 rice. You have "+g.rice
                else "১৫ মণ ধান লাগবে, আছে "+bn(g.rice)+"।")
            return null
        }
        if (g.recordChoice(choiceId, scene.chapter, optionId)) {
            applyChoiceEffects(g, choiceId, optionId)
            Simulation.gainXpSay(g, 40)
        }
        g.story.extra?.read?.invoke(g)
        g.story.extra = null
        g.story.pendingChoiceScene = -1
        g.story.presentedScene = -1
        if (idx == g.story.sceneIndex) g.story.sceneIndex++
        val en = L10n.isEn(g)
        g.dialogueWho = StoryCast.name(g, character(scene.speakerId))
        g.dialogueKind = 0
        g.dialogue = if (en) option.resultEn else option.resultBn
        return g.dialogue
    }

    internal fun affinity(g: GameState, aName: String, bName: String, delta: Int) {
        val a = g.villagers.firstOrNull { it.name == aName } ?: return
        val b = g.villagers.firstOrNull { it.name == bName } ?: return
        Living.adjustAffinity(g, a.id, b.id, delta)
    }

    internal fun moodAll(g: GameState, delta: Int) {
        for (v in g.villagers) v.mood = (v.mood + delta).coerceIn(5, 100)
        for (fam in g.families)
            fam.happiness = (fam.happiness + delta).coerceIn(5, 100)
    }

    /** প্রতিটা বড় সিদ্ধান্তের বাস্তব ফল — গল্প শুধু লেখা নয়। */
    private fun investmentCost(id: String, option: String) = if (id != "embank_vs_boat") 0 else when (option) {
        "embank", "boat" -> 400
        "both" -> 300
        else -> 0
    }

    fun applyChoiceEffects(g: GameState, choiceId: String, optionId: String) {
        val cash = investmentCost(choiceId,optionId)
        if (cash > g.taka || choiceId == "flood_rescue" && optionId == "people_first" && g.rice < 15) return
        g.taka -= cash
        LocalQuests.chains[g.mapId]?.takeIf { it.key == choiceId }?.route(optionId)?.let {
            it.effect.applyTo(g)
            return
        }
        StoryThreads.decisions[choiceId]?.path(optionId)?.let {
            it.now.applyTo(g)
            return
        }
        when (choiceId to optionId) {
            "water_share" to "fair_turns" -> {
                moodAll(g, 5); affinity(g, "ফাতেমা", "করিমা", 8)
                g.economy.reputation = min(100, g.economy.reputation + 3)
            }
            "water_share" to "fields_first" -> {
                for (row in g.tiles) for (t in row)
                    if (t.type == TileType.FARM) t.fertility =
                        (t.fertility + 0.08f).coerceIn(0f, 1f)
                moodAll(g, -3)
            }
            "water_share" to "sell_water" -> {
                g.works.wallet.credit(250); moodAll(g, -4)
                g.economy.reputation = max(0, g.economy.reputation - 4)
            }
            "new_family" to "welcome" -> {
                spawnNewFamily(g); moodAll(g, 4)
                g.economy.reputation = min(100, g.economy.reputation + 4)
            }
            "new_family" to "condition" -> {
                spawnNewFamily(g); moodAll(g, 1)
            }
            "new_family" to "turn_away" -> {
                moodAll(g, -6)
                g.economy.reputation = max(0, g.economy.reputation - 6)
                affinity(g, "রহিম", "করিমা", -5)
            }
            "embank_vs_boat" to "embank" -> {
                g.economy.embankBoostDays = 60
                for (row in g.tiles) for (t in row)
                    if (t.erosion > 0f) t.erosion = max(0f, t.erosion - 0.3f)
            }
            "embank_vs_boat" to "boat" -> {
                g.economy.boatRepairDays = 60
                g.economy.tradeNextDayAbs = min(
                    if (g.economy.tradeNextDayAbs < 0) g.dayAbs() + 2
                    else g.economy.tradeNextDayAbs, g.dayAbs() + 2)
            }
            "embank_vs_boat" to "both" -> {
                g.economy.embankBoostDays = 30
                g.economy.boatRepairDays = 30
            }
            "flood_rescue" to "people_first" -> {
                g.rice -= 15; moodAll(g, 7)
                affinity(g, "রোজিনা", "সেলিম", 10)
                affinity(g, "রহিম", "করিমা", 6)
                g.economy.reputation = min(100, g.economy.reputation + 5)
            }
            "flood_rescue" to "crops_first" -> {
                g.rice += 20; moodAll(g, -6)
                affinity(g, "রহিম", "করিমা", -6)
            }
            "flood_rescue" to "animals_first" -> {
                g.works.wallet.credit(150); moodAll(g, -2)
            }
            "naming" to "own_name" -> g.story.flags.add("open_rename")
            "naming" to "sonar_gram" -> { g.charName = "সোনার গ্রাম"; moodAll(g, 5) }
            "naming" to "river_name" -> { g.charName = "নদীপাড়ের গ্রাম"; moodAll(g, 3) }
            "merchant_offer" to "exclusive" -> {
                g.works.wallet.credit(1500); g.economy.monopolyDeal = true
                g.economy.reputation = max(0, g.economy.reputation - 5)
                affinity(g, "আলম", "নূরজাহান", -8)
            }
            "merchant_offer" to "fair_trade" -> {
                g.works.wallet.credit(400)
                g.economy.reputation = min(100, g.economy.reputation + 6)
                affinity(g, "আলম", "নূরজাহান", 6)
            }
            "merchant_offer" to "refuse" -> {
                moodAll(g, 2)
                g.economy.reputation = min(100, g.economy.reputation + 2)
            }
            "future" to "trade" -> {
                g.economy.tradeNextDayAbs = g.dayAbs() + 2
                affinity(g, "আলম", "সেলিম", 8)
            }
            "future" to "nature" -> {
                // কিনারায় চারা: খালি ঘাসজমিতে কয়েকটা গাছ
                var planted = 0
                for (row in g.tiles) for (t in row) {
                    if (planted >= 12) break
                    if ((t.type == TileType.GRASS || t.type == TileType.SAND) &&
                        !t.tree && g.buildingAt(t.x, t.y) == null &&
                        (t.x * 7 + t.y * 13) % 11 == 0) {
                        t.tree = true; t.treeGrowth = 0.15f
                        t.treeSeed = (t.x * 31 + t.y * 17) % 10000
                        planted++
                    }
                }
                moodAll(g, 3)
            }
            "future" to "city" -> {
                g.works.wallet.credit(600); g.gainXp(120)
                affinity(g, "নূরজাহান", "মাহি", 10)
            }
        }
    }

    private fun spawnNewFamily(g: GameState) {
        val names = listOf("হারুন", "বিলকিস")
        val fam = Family(g.nextFamilyId++, "হারুন-এর পরিবার")
        names.forEachIndexed { i, name ->
            if (g.villagers.any { it.name == name }) return@forEachIndexed
            val v = Villager(31.5f + i, 25.5f, name, (i * 90 + 40) % 360).apply {
                id = g.nextVillagerId++; age = 32 - i * 3
                familyId = fam.id; prevX = x; prevY = y
            }
            Living.walkableNear(g, v.x.toInt(), v.y.toInt(), v.id)?.let {
                v.x = it.first + 0.5f; v.y = it.second + 0.5f
                v.prevX = v.x; v.prevY = v.y
            }
            fam.memberIds.add(v.id)
            Land.rescue(g,v)
            g.villagers.add(v)
        }
        if (fam.memberIds.isNotEmpty()) {
            if (fam.memberIds.size == 2) g.relationships.add(
                Relationship(fam.memberIds[0], fam.memberIds[1],
                    RelationKind.SPOUSE).apply { affinity = 78 })
            g.families.add(fam)
            g.population = max(g.population, g.villagers.size)
            Living.assignHomes(g); Living.assignJobs(g)
        }
    }

    // ------------------------------------------------------------ জার্নাল

    /** জার্নালের অধ্যায় লাইন: শেষ/চলমান/বাকি। */
    fun journalLines(g: GameState): List<String> {
        val en = L10n.isEn(g)
        val lines = mutableListOf<String>()
        for (ch in CHAPTERS) {
            val (done, total) = chapterProgress(g, ch.no)
            val mark = when {
                done >= total -> "✓"
                chapterOf(g) == ch.no && !isComplete(g) -> "▶"
                else -> "·"
            }
            lines.add("$mark ${if (en) "Chapter" else "অধ্যায়"} ${L10n.num(g, ch.no)}: " +
                "${if (en) ch.titleEn else ch.titleBn} " +
                "(${L10n.num(g, done)}/${L10n.num(g, total)})")
            lines.add("   ${if (en) ch.summaryEn else ch.summaryBn}")
        }
        return lines
    }

    /** নেওয়া সিদ্ধান্তগুলো লেখা আকারে। */
    fun choiceLines(g: GameState): List<String> {
        val en = L10n.isEn(g)
        if (g.storyChoices.isEmpty())
            return listOf(if (en) "No big decisions yet." else "এখনো বড় সিদ্ধান্ত নেওয়া হয়নি।")
        return g.storyChoices.map { rec ->
            val scene = SCENES.firstOrNull { it.choiceId == rec.id }
                ?: StoryThreads.beats.firstOrNull { it.scene.choiceId == rec.id }?.scene
                ?: LocalQuests.chains[g.mapId]?.choice?.takeIf { it.choiceId == rec.id }
            val option = scene?.options?.firstOrNull { it.id == rec.choiceId }
            val title = if (en) scene?.titleEn else scene?.titleBn
            val label = if (en) option?.labelEn else option?.labelBn
            "• ${title ?: rec.id}: ${label ?: rec.choiceId}"
        }
    }

    /** চরিত্রের লাইন: ভূমিকা, পেছনের গল্প, এখনকার অবস্থা। */
    fun characterLines(g: GameState, c: Character): List<String> {
        val en = L10n.isEn(g)
        val v = villagerOf(g, c)
        val status = when {
            c.villagerName == null -> if (en) "Outside the village" else "গ্রামের বাইরের মানুষ"
            v == null -> if (en) "Not in the village yet" else "এখনো গ্রামে আসেনি"
            else -> "${L10n.num(g, v.age)} ${if (en) "years" else "বছর"} · " +
                "${L10n.professionLabel(g, v.job)} · ${L10n.activityLabel(g, v.activity)}"
        }
        return listOf(
            "${StoryCast.name(g, c)} — ${if (en) c.roleEn else c.roleBn}",
            if (v == null) L10n.num(g, c.age) + (if (en) " years · " else " বছর · ") + status else status,
            if (en) c.backstoryEn else c.backstoryBn,
            (if (en) "Arc: " else "বাঁক: ") + (if (en) c.arcEn else c.arcBn)
        )
    }

    /** সমাপ্তির পর্দার পরিসংখ্যান লাইন। */
    fun endingStatsLines(g: GameState): List<String> {
        val en = L10n.isEn(g)
        val end = ending(g.story.endingId)
        val scores = endingScores(g)
        return listOf(
            if (en) "Ending: ${end?.titleEn ?: "—"}" else "সমাপ্তি: ${end?.titleBn ?: "—"}",
            if (en) end?.textEn ?: "" else end?.textBn ?: "",
            (if (en) "Population " else "জনসংখ্যা ") + L10n.num(g, g.population) +
                (if (en) " · Happiness " else " · সুখ ") + L10n.num(g, g.happiness) + "%" +
                (if (en) " · Taka " else " · টাকা ") + g.works.wallet.displayBalance(),
            (if (en) "Prosperity " else "সমৃদ্ধি ") +
                L10n.num(g, Economy.prosperityIndex(g)) +
                (if (en) " · Poverty " else " · দারিদ্র্য ") +
                L10n.num(g, Economy.povertyRate(g)) + "%" +
                (if (en) " · Fund " else " · তহবিল ") + L10n.num(g, g.economy.fund),
            (if (en) "Births " else "জন্ম ") + L10n.num(g, g.stats.births) +
                (if (en) " · Marriages " else " · বিয়ে ") + L10n.num(g, g.stats.marriages) +
                (if (en) " · Trade boats " else " · বাণিজ্য নৌকা ") +
                L10n.num(g, g.economy.tradeVisits),
            StoryThreads.ballot(g),
            (if (en) "Scores — prosperous " else "স্কোর — সমৃদ্ধ ") +
                L10n.num(g, scores["prosperous"] ?: 0) +
                (if (en) ", nature " else ", প্রকৃতি ") + L10n.num(g, scores["nature"] ?: 0) +
                (if (en) ", city " else ", শহর ") + L10n.num(g, scores["city"] ?: 0)
        )
    }
}
