package com.sabbir.sonargram

/**
 * ভাষা-ভিত্তি (সাব্বিরের নির্দেশ, অংশ ২-এ ভিত্তি, পলিশ অংশে পুরো UI):
 * ডেটা-চালিত অনুবাদ টেবিল বাংলা/English। নতুন লেখা যোগ করলে এখানে
 * দুই ভাষাতেই দিতে হবে; টেবিলে না থাকলে বাংলা মূল লেখাই ফিরে আসে
 * (কখনো খালি/ভাঙা লেখা নয়)। পছন্দ GameSettings.language-এ সেভ হয়।
 * {0}, {1} জায়গায় মান বসে। সংখ্যা বাংলায় বাংলা অঙ্কে, English-এ সাধারণ।
 */
enum class Lang(val label: String) { BN("বাংলা"), EN("English") }

object L10n {
    // key -> (বাংলা, English)
    private val TABLE: Map<String, Pair<String, String>> = mapOf(
        // ---- সাধারণ UI ----
        "promo_code" to ("প্রোমো কোড" to "Promo code"),
        "maps_level" to ("ম্যাপ ও লেভেল" to "Maps & Level"),
        "help_title" to ("কীভাবে খেলবে" to "How to play"),
        "level" to ("লেভেল {0}" to "Level {0}"),
        "taka" to ("টাকা {0}" to "Taka {0}"),
        "population" to ("মানুষ {0}" to "People {0}"),
        "happiness" to ("সুখ {0}%" to "Happiness {0}%"),
        "close" to ("বন্ধ করো" to "Close"),
        "settings" to ("সেটিংস" to "Settings"),
        "language" to ("ভাষা" to "Language"),
        "profile" to ("প্রোফাইল" to "Profile"),
        "achievements" to ("অর্জন" to "Achievements"),
        "statistics" to ("পরিসংখ্যান" to "Statistics"),
        // ---- চাহিদা ----
        "need_food" to ("খাবার" to "Food"),
        "need_water" to ("পানি" to "Water"),
        "need_housing" to ("ঘর" to "Housing"),
        "need_education" to ("শিক্ষা" to "Education"),
        "need_health" to ("চিকিৎসা" to "Healthcare"),
        "need_fun" to ("বিনোদন" to "Entertainment"),
        "complaint_food" to ("গুদামে ধান কম — খাবারের চিন্তা!" to
            "Rice is low in the store — food worry!"),
        "complaint_housing" to ("ঘর কম, মানুষ গাদাগাদি করে থাকে।" to
            "Too few houses, people are crowded."),
        "complaint_water" to ("পরিষ্কার পানির নলকূপ দরকার।" to
            "A tubewell for clean water is needed."),
        "complaint_sick" to ("{0} জন অসুস্থ — চিকিৎসা কেন্দ্র দরকার।" to
            "{0} people are sick — a clinic is needed."),
        "complaint_school" to ("ছেলেমেয়েদের স্কুল দরকার।" to
            "The children need a school."),
        "complaint_market" to ("কেনাবেচার বাজার নেই।" to "There is no market."),
        "complaint_mosque" to ("নামাজের জন্য মসজিদ দরকার।" to
            "A mosque is needed for prayer."),
        "complaint_tea" to ("আড্ডার চায়ের দোকান হলে ভালো হতো।" to
            "A tea stall for adda would be lovely."),
        "complaint_clinic" to ("গ্রাম বড় হয়েছে — চিকিৎসা কেন্দ্র দরকার।" to
            "The village has grown — a clinic is needed."),
        // ---- জীবন্ত গ্রাম ঘটনা ----
        "marriage" to ("বিয়ে হয়েছে! {0} ও {1} নতুন সংসার শুরু করেছে। গ্রামে আনন্দের হাওয়া।" to
            "A wedding! {0} and {1} have started a new household. Joy in the village."),
        "birth" to ("{0}-এ নতুন শিশু এসেছে — নাম রাখা হয়েছে {1}। মা-শিশু দুজনেই ভালো আছে।" to
            "A baby has arrived in {0} — named {1}. Mother and baby are well."),
        "expecting" to ("{0}-এ নতুন অতিথি আসার খবর — সবাই খুশি।" to
            "News of a new arrival in {0} — everyone is happy."),
        "death" to ("{0} ({1} বছর) শান্তিতে চলে গেছেন। গ্রামে শোকের ছায়া — সবাই তাঁর জন্য দোয়া করছে।" to
            "{0} ({1} years) has passed away peacefully. The village mourns and prays for them."),
        "guest_relative" to ("নৌকায় অতিথি এসেছেন: {0}, {1}-এর বাড়িতে উঠেছেন। খবর: {2}" to
            "A guest arrived by boat: {0}, staying at {1}. News: {2}"),
        "guest_trader_buy" to ("{0} নৌকায় এসেছেন — বাড়তি ধান ভালো দরে কিনে নিয়েছেন।" to
            "{0} arrived by boat and bought surplus rice at a good price."),
        "guest_trader" to ("{0} নৌকায় এসেছেন — হাটে কেনাবেচা করে গ্রামে টাকা রেখে যাবেন।" to
            "{0} arrived by boat — trading at the market will bring money to the village."),
        "guest_leave_relative" to ("{0} বিদায় নিলেন — আতিথেয়তায় খুশি হয়ে উপহার রেখে গেছেন।" to
            "{0} has left — happy with the hospitality, they left a gift."),
        "guest_leave_trader" to ("{0} নৌকায় উঠলেন — কেনাবেচায় গ্রামের আয় হয়েছে।" to
            "{0} boarded the boat — the village earned from the trade."),
        "sick_clinic" to ("{0} অসুস্থ — চিকিৎসা কেন্দ্রে বিশ্রাম নিচ্ছে।" to
            "{0} is sick — resting at the clinic."),
        "sick_no_clinic" to ("{0} অসুস্থ হয়ে পড়েছে — চিকিৎসা কেন্দ্র থাকলে তাড়াতাড়ি সারত।" to
            "{0} has fallen sick — a clinic would help them recover faster."),
        "reconcile" to ("{0} ও {1}-এর মনোমালিন্য মিটে গেছে — চায়ের দোকানে আবার আড্ডা।" to
            "{0} and {1} have made peace — adda together again at the tea stall."),
        // ---- প্রকৃতি ----
        "erosion_warn" to ("সতর্কতা: {0}-এর পাশের কিনারা ভাঙছে! বাঁধ বা গাছ লাগালে মাটি টিকবে।" to
            "Warning: the bank beside the {0} is eroding! An embankment or trees will hold the soil."),
        "erosion_sand" to ("নদী কিনারা কেটে বালুচর বানিয়েছে — বাঁধ/গাছে মাটি ধরা যাবে।" to
            "The river cut the bank into a sandbar — embankments and trees can hold it."),
        "erosion_water" to ("চরের এক টুকরো জমি নদীতে মিশে গেছে। কিনারায় বাঁধ দিলে বাকিটা টিকবে।" to
            "A piece of the char has merged into the river. An embankment can save the rest."),
        "accretion" to ("পলি জমে চরের কিনারায় নতুন বালুচর জেগেছে!" to
            "Silt has raised a new sandbar at the edge of the char!"),
        "pond_escape" to ("পুকুর উপচে কিছু মাছ নদীতে পালিয়েছে! পাড় উঁচু থাকলে এমন হতো না।" to
            "The pond overflowed and some fish escaped to the river!"),
        "pond_low" to ("খরায় পুকুরের পানি কমে গেছে — মাছ ধীরে বাড়ছে।" to
            "Drought has lowered the pond — fish are growing slowly."),
        "flood_houses" to ("বন্যার পানি {0}টি ঘরের উঠানে উঠেছে — বাঁধ দিলে পানি আটকাবে।" to
            "Flood water is in the yards of {0} houses — an embankment will hold it back."),
        "animal_baby" to ("গোয়ালে {0}-এর বাচ্চা হয়েছে! গ্রামে আনন্দ।" to
            "A baby {0} was born in the barn! Joy in the village."),
        "plant_tree" to ("চারা লাগানো হয়েছে। বর্ষায় তাড়াতাড়ি বাড়বে, বড় হলে ফল ও কাঠ মিলবে।" to
            "Sapling planted. It will grow fast in the monsoon; fruit and wood when mature."),
        // ---- মানুষের পরিচিতি ----
        "person_age_job" to ("{0} · {1} বছর · {2} · এখন {3}" to
            "{0} · {1} years · {2} · now {3}"),
        "family_savings" to ("{0} · জমা {1} টাকা · পরিবারের সুখ {2}%" to
            "{0} · savings {1} taka · family happiness {2}%"),
        "mood_health" to ("মন {0}% · শরীর {1}" to "Mood {0}% · health {1}"),
        "health_good" to ("ভালো" to "good"),
        "health_weak" to ("দুর্বল" to "weak"),
        "health_sick" to ("অসুস্থ (আরো {0} দিন বিশ্রাম)" to "sick ({0} more days of rest)"),
        "top_need" to ("চাহিদা: {0}।" to "Need: {0}."),
        // ---- D: অর্থনীতি/সমাজ ----
        "economy" to ("বাজার ও অর্থনীতি" to "Market & Economy"),
        "journal" to ("গল্পের জার্নাল" to "Story Journal"),
        "tab_prices" to ("দর" to "Prices"),
        "tab_shop" to ("দোকান" to "Shop"),
        "tab_loan" to ("ঋণ" to "Loans"),
        "tab_fund" to ("তহবিল" to "Fund"),
        "tab_trade" to ("নৌকা" to "Boat"),
        "tab_families" to ("পরিবার" to "Families"),
        "tab_map_story" to ("ম্যাপের গল্প" to "Map story"),
        "tab_chapters" to ("অধ্যায়" to "Chapters"),
        "tab_characters" to ("চরিত্র" to "Characters"),
        "tab_choices" to ("সিদ্ধান্ত" to "Choices"),
        "tab_ending" to ("সমাপ্তি" to "Ending"),
        "reputation" to ("সুনাম {0}" to "Reputation {0}"),
        "prosperity" to ("সমৃদ্ধি {0}" to "Prosperity {0}"),
        "poverty" to ("দারিদ্র্য {0}%" to "Poverty {0}%"),
        "stock" to ("মজুদ {0}" to "Stock {0}"),
        "history" to ("ইতিহাস" to "History"),
        "other_maps" to ("অন্য ম্যাপে" to "Other maps"),
        "buy" to ("কেনো" to "Buy"),
        "sell" to ("বেচো" to "Sell"),
        "use" to ("ব্যবহার" to "Use"),
        "haggle" to ("দরদাম" to "Haggle"),
        "wait" to ("অপেক্ষা" to "Wait"),
        "repay" to ("শোধ" to "Repay"),
        "extend" to ("মেয়াদ বাড়াও" to "Extend"),
        "donate" to ("দান" to "Donate"),
        "tax_rate" to ("করের হার {0}%" to "Tax rate {0}%"),
        "help_toggle_on" to ("সাহায্য/যাকাত: চালু" to "Help/Zakat: on"),
        "help_toggle_off" to ("সাহায্য/যাকাত: বন্ধ (ঐচ্ছিক)" to "Help/Zakat: off (optional)"),
        "give_help" to ("সাহায্য দাও" to "Give help"),
        "shop_no_money" to ("টাকা কম: {0} টাকা লাগবে, আছে {1} টাকা।" to
            "Not enough money: need {0} taka, have {1}."),
        "shop_bought" to ("{0} কেনা হয়েছে ({1}টি)। মজুদে এখন {2}টি।" to
            "Bought {0} x{1}. Stock now {2}."),
        "shop_empty" to ("মজুদে {0} নেই। দোকান বা বাণিজ্য নৌকা থেকে কেনো।" to
            "No {0} in stock. Buy from the shop or trade boat."),
        "fertilizer_no_crop" to ("বোনা জমি নেই — আগে বীজ বোনো, তারপর সার দাও।" to
            "No sown fields — sow first, then fertilize."),
        "fertilizer_used" to ("{0}টি জমিতে সার দেওয়া হয়েছে — উর্বরতা ও বৃদ্ধি বাড়বে।" to
            "Fertilizer applied to {0} fields — fertility and growth up."),
        "boat_repaired" to ("নৌকা মেরামত হয়েছে — বাণিজ্য নৌকা দ্রুত আসবে, ঘাটের আয় বাড়বে।" to
            "Boat repaired — trade boats come sooner, ghat income up."),
        "household_used" to ("{0} পরিবারগুলোতে বিতরণ করা হয়েছে — সবাই খুশি।" to
            "{0} distributed to families — everyone is pleased."),
        "net_info" to ("জাল আছে — মাছ ধরলে বেশি ওঠে। বাকি ব্যবহার {0} বার।" to
            "You have a net — fish catches are bigger. {0} uses left."),
        "seed_pack_info" to ("{0} মজুদে {1}টি — বীজ বোনার সময় টাকার বদলে খরচ হবে।" to
            "{0}: {1} in stock — used instead of taka when sowing."),
        "loan_too_many" to ("আগেই ৩টি ঋণ চলছে — আগে কিছু শোধ করো, মহাজন আর দেবে না।" to
            "Three loans already running — repay some first."),
        "loan_failed" to ("ঋণ নেওয়া যায়নি।" to "The loan could not be taken."),
        "loan_taken" to ("ঋণ নেওয়া হয়েছে: {0} টাকা, মাসে {1}% সুদ, মেয়াদ {2} মাস। শেষে মোট শোধ প্রায় {3} টাকা।" to
            "Loan taken: {0} taka, {1}% monthly interest, {2} months. Total repay about {3} taka."),
        "loan_none" to ("এই ঋণটা আর নেই।" to "That loan no longer exists."),
        "loan_no_money" to ("শোধ করার মতো টাকা হাতে নেই। ফসল/মাছ বেচলে টাকা আসবে।" to
            "No money in hand to repay. Sell crops or fish first."),
        "loan_cleared" to ("{0}-এর ঋণ পুরো শোধ! শেষ কিস্তি {1} টাকা। সুনাম বাড়ল।" to
            "Loan from {0} fully repaid! Final payment {1} taka. Reputation up."),
        "loan_repaid" to ("{0} টাকা শোধ হয়েছে, বাকি {1} টাকা।" to
            "Repaid {0} taka, {1} remaining."),
        "loan_extend_no_money" to ("মেয়াদ বাড়াতে ফি {0} টাকা লাগবে, আছে {1} টাকা।" to
            "Extension fee is {0} taka, you have {1}."),
        "loan_extended" to ("মেয়াদ বেড়েছে (ফি {0} টাকা) — নতুন মেয়াদ {1} {2}।" to
            "Term extended (fee {0} taka) — new due date {1} {2}."),
        "loan_overdue" to ("{0}-এর ঋণের মেয়াদ পেরিয়েছে — বাকি {1} টাকা। সুনাম ও মন খারাপ হচ্ছে; শোধ বা মেয়াদ বাড়াও।" to
            "Loan from {0} is overdue — {1} taka left. Reputation and mood suffer; repay or extend."),
        "tax_collected" to ("কর আদায় হয়েছে {0} টাকা — উন্নয়ন তহবিলে এখন {1} টাকা।" to
            "Tax collected {0} taka — development fund now {1} taka."),
        "fund_unknown" to ("এই কাজটা পাওয়া যাচ্ছে না।" to "That project is not available."),
        "fund_no_money" to ("তহবিলে টাকা কম: {0}-তে {1} টাকা লাগবে, আছে {2} টাকা।" to
            "Fund too low: {0} needs {1} taka, fund has {2}."),
        "fund_spent" to ("{0} হয়েছে ({1} টাকা)। তহবিলে বাকি {2} টাকা।" to
            "{0} done ({1} taka). Fund remaining {2} taka."),
        "fund_donated" to ("তহবিলে {0} টাকা দান হয়েছে — এখন মোট {1} টাকা।" to
            "Donated {0} taka to the fund — total now {1} taka."),
        "trade_arrived" to ("বাণিজ্য নৌকা ঘাটে ভিড়েছে! আমদানি (বীজ/সার/লবণ/কাপড়) কেনা আর রপ্তানি (ধান/মাছ/ফল) বেচা যাবে। বাজার পর্দার নৌকা পাতায় যাও।" to
            "The trade boat has docked! Buy imports (seed/fertilizer/salt/cloth) and sell exports (rice/fish/fruit). Open the Boat tab."),
        "trade_left" to ("বাণিজ্য নৌকা ছেড়ে গেছে — আবার আসবে কয়েক দিনে।" to
            "The trade boat has left — it will return in a few days."),
        "trade_absent" to ("বাণিজ্য নৌকা এখন ঘাটে নেই। এলে খবর পাবে।" to
            "The trade boat is not docked now. You will hear when it comes."),
        "trade_bought" to ("নৌকা থেকে {0} কেনা হয়েছে ({1}টি, {2} টাকা)।" to
            "Bought {0} x{1} from the boat for {2} taka."),
        "market_sold" to ("বাজারে {0} বিক্রি হয়েছে ({1} একক, {2} টাকা)।" to
            "Sold {1} units of {0} at the market for {2} taka."),
        "trade_sold" to ("নৌকায় {0} বেচা হয়েছে ({1} একক, {2} টাকা)।" to
            "Sold {0} x{1} to the boat for {2} taka."),
        "trade_nothing" to ("বেচার মতো {0} মজুদে নেই (খাবারের মজুদ রেখে বেচা হয়)।" to
            "No {0} to sell (food reserve is kept)."),
        "trade_haggle_max" to ("আর দরদাম চলবে না — নৌকার মাঝি বিরক্ত।" to
            "No more haggling — the boatman is annoyed."),
        "trade_haggle_ok" to ("দরদামে কাজ হয়েছে! আমদানি সস্তা, রপ্তানির দর ভালো।" to
            "Haggling worked! Imports cheaper, export prices better."),
        "trade_haggle_leave" to ("দরদামে মাঝি রেগে গেছে — নৌকা আজই ছাড়বে।" to
            "The boatman is angry at the haggling — the boat leaves today."),
        "trade_haggle_no" to ("মাঝি দর কমাতে রাজি হলো না।" to
            "The boatman would not lower prices."),
        "help_none_poor" to ("এখন দরিদ্র পরিবার নেই — সাহায্যের দরকার পড়েনি।" to
            "No poor families right now — help is not needed."),
        "help_given_msg" to ("{0} টাকা সাহায্য {1}টি পরিবারে বিতরণ হয়েছে।" to
            "{0} taka of help distributed to {1} families."),
        "help_monthly" to ("সমৃদ্ধ পরিবারগুলো সাহায্য তহবিলে {0} টাকা দিয়েছে, দরিদ্রদের মধ্যে বিতরণ হয়েছে।" to
            "Prosperous families gave {0} taka, distributed to the poor."),
        // ---- F: অফিসিয়াল পর্দা (মেনু/প্রোফাইল/সেটিংস/স্লট/টিউটোরিয়াল) ----
        "game_title" to ("সোনার গ্রাম" to "Sonar Gram"),
        "game_subtitle" to ("নতুন চরে গ্রাম গড়ার গল্প" to "Building a village on a new char"),
        "continue_game" to ("চালিয়ে যাও ▸" to "Continue ▸"),
        "new_game" to ("নতুন খেলা" to "New game"),
        "new_game_confirm" to ("নিশ্চিত? আবার চাপো — পুরনো গ্রাম ব্যাকআপে থাকবে" to
            "Sure? Tap again — the old village stays in backup"),
        "pause" to ("বিরতি" to "Paused"),
        "resume" to ("ফিরে যাও ▸" to "Resume ▸"),
        "main_menu" to ("প্রধান মেনু" to "Main menu"),
        "help" to ("সাহায্য" to "Help"),
        "credits" to ("ক্রেডিট" to "Credits"),
        "version" to ("সংস্করণ {0} ({1})" to "Version {0} ({1})"),
        "save_slots" to ("সেভ স্লট" to "Save slots"),
        "slot" to ("স্লট {0}" to "Slot {0}"),
        "slot_empty" to ("খালি" to "Empty"),
        "slot_save" to ("সেভ রাখো" to "Save here"),
        "slot_load" to ("লোড করো" to "Load"),
        "slot_load_confirm" to ("নিশ্চিত? আবার চাপো" to "Sure? Tap again"),
        "slot_saved" to ("স্লট {0}-এ সেভ রাখা হয়েছে।" to "Saved to slot {0}."),
        "slot_loaded" to ("স্লট {0} থেকে গ্রাম লোড হয়েছে।" to "Village loaded from slot {0}."),
        "slot_failed" to ("স্লটটা পড়া যায়নি — বর্তমান গ্রামে হাত দেওয়া হয়নি।" to
            "That slot could not be read — your current village is untouched."),
        "export_save" to ("সেভ রপ্তানি (ফাইল)" to "Export save (file)"),
        "import_save" to ("সেভ আমদানি (ফাইল)" to "Import save (file)"),
        "share_save" to ("সেভ শেয়ার করো" to "Share save"),
        "export_done" to ("সেভ ফাইলে রপ্তানি হয়েছে।" to "Save exported to file."),
        "import_done" to ("সেভ আমদানি হয়েছে — গ্রাম ফিরে এসেছে।" to
            "Save imported — your village is back."),
        "import_failed" to ("ওই ফাইলটা সোনার গ্রামের সেভ নয় — বর্তমান গ্রাম নিরাপদ আছে।" to
            "That file is not a Sonar Gram save — your current village is safe."),
        "sound" to ("শব্দ" to "Sound"),
        "music" to ("সংগীত ও আবহ" to "Music & ambience"),
        "vibration" to ("ভাইব্রেশন" to "Vibration"),
        "graphics" to ("গ্রাফিক্স মান" to "Graphics quality"),
        "font_size" to ("ফন্ট আকার" to "Font size"),
        "weather_hud" to ("আবহাওয়ার তথ্য" to "Weather info"),
        "on" to ("চালু" to "On"),
        "off" to ("বন্ধ" to "Off"),
        "quality_low" to ("কম (দ্রুত)" to "Low (fast)"),
        "quality_mid" to ("মাঝারি" to "Medium"),
        "quality_high" to ("বেশি (সুন্দর)" to "High (pretty)"),
        "font_small" to ("ছোট" to "Small"),
        "font_normal" to ("সাধারণ" to "Normal"),
        "font_large" to ("বড়" to "Large"),
        "font_xlarge" to ("খুব বড়" to "Extra large"),
        "tutorial" to ("টিউটোরিয়াল" to "Tutorial"),
        "tutorial_replay" to ("টিউটোরিয়াল আবার দেখো" to "Replay tutorial"),
        "next" to ("পরের ▸" to "Next ▸"),
        "back" to ("◂ আগের" to "◂ Back"),
        "skip" to ("বাদ দাও" to "Skip"),
        "start_playing" to ("খেলা শুরু করো ▸" to "Start playing ▸"),
        "step_of" to ("ধাপ {0}/{1}" to "Step {0}/{1}"),
        "daily_reward" to ("দৈনিক পুরস্কার" to "Daily reward"),
        "daily_claim" to ("পুরস্কার নাও ▸" to "Claim reward ▸"),
        "daily_claimed_today" to ("আজকের পুরস্কার নেওয়া হয়েছে — কাল আবার এসো।" to
            "Today's reward is claimed — come back tomorrow."),
        "daily_streak" to ("টানা {0} দিন" to "{0}-day streak"),
        "daily_got" to ("দৈনিক পুরস্কার +{3} টোকেন, +{0} টাকা, +{1} অভিজ্ঞতা (টানা {2} দিন)!" to
            "Daily reward +{3} tokens, +{0} taka, +{1} XP ({2}-day streak)!"),
        "day_n" to ("দিন {0}" to "Day {0}"),
        "player_name" to ("খেলোয়াড়" to "Player"),
        "char_name" to ("চরের নাম" to "Char name"),
        "rename" to ("নাম বদলাও" to "Rename"),
        "avatar" to ("অ্যাভাটার বাছাই" to "Choose avatar"),
        "experience" to ("অভিজ্ঞতা {0}/{1}" to "Experience {0}/{1}"),
        "level_max" to ("লেভেল {0} (সর্বোচ্চ)" to "Level {0} (max)"),
        "stat_playtime" to ("খেলার সময়" to "Play time"),
        "stat_earned" to ("মোট আয়" to "Total earned"),
        "stat_peak_pop" to ("সর্বোচ্চ জনসংখ্যা" to "Peak population"),
        "stat_buildings" to ("ভবন বানানো" to "Buildings built"),
        "stat_harvests" to ("ফসল তোলা" to "Harvests"),
        "stat_births" to ("শিশুর জন্ম" to "Births"),
        "stat_marriages" to ("বিয়ে" to "Marriages"),
        "stat_guests" to ("অতিথি আপ্যায়ন" to "Guests hosted"),
        "stat_trees" to ("চারা লাগানো" to "Trees planted"),
        "minutes" to ("{0} মিনিট" to "{0} min"),
        "hours_minutes" to ("{0} ঘণ্টা {1} মিনিট" to "{0}h {1}m"),
        "unlocked" to ("খোলা" to "Unlocked"),
        "locked" to ("বন্ধ" to "Locked"),
        "chief" to ("প্রধান" to "Chief"),
        "tool" to ("টুল: {0}" to "Tool: {0}"),
        "more_tools" to ("আরো ▸" to "More ▸"),
        "prev_tools" to ("◂ আগের" to "◂ Back"),
        "story_btn" to ("গল্প" to "Story"),
        "market_btn" to ("বাজার" to "Market"),
        "map_btn" to ("মানচিত্র" to "Map"),
        "goal" to ("লক্ষ্য: {0}" to "Goal: {0}"),
        "progress" to ("অগ্রগতি: {0}" to "Progress: {0}"),
        "need_label" to ("চাহিদা: {0}" to "Need: {0}"),
        "tap_to_continue" to ("ছুঁয়ে এগিয়ে যাও ▸" to "Tap to continue ▸"),
        "friday" to ("শুক্রবার" to "Friday"),
        "here_now" to ("এখানেই আছো" to "You are here"),
        "travel" to ("যাও ▸" to "Travel ▸"),
        "need_level" to ("লেভেল {0} লাগবে" to "Needs level {0}"),
        "buy_for" to ("কেনো {0} টাকা" to "Buy {0} taka"),
        "minimap" to ("ছোট মানচিত্র (তোমার চর)" to "Minimap (your char)"),
        "save_now" to ("এখনই সেভ করো" to "Save now"),
        "saved_msg" to ("সেভ হয়ে গেছে।" to "Saved."),
        "restore_backup" to ("ব্যাকআপ ফেরত আনো" to "Restore backup"),
        "restore_confirm" to ("নিশ্চিত? আবার চাপো — ব্যাকআপ ফিরবে" to
            "Sure? Tap again — backup will return"),
        "fresh_start" to ("নতুন গ্রাম শুরু করো" to "Start a fresh village"),
        "fresh_confirm" to ("নিশ্চিত? আবার চাপো — নতুন গ্রাম" to
            "Sure? Tap again — fresh village"),
        "save_blocked" to ("সেভ আটকে আছে: সিদ্ধান্ত না নেওয়া পর্যন্ত নতুন কিছু সেভ হবে না, পুরনো গ্রাম নিরাপদ।" to
            "Saving is paused: nothing new will save until you decide; your old village is safe."),
        "promo_hint" to ("কোডে টাকা, টোকেন বা কাঠ পাওয়া যায়।" to
            "Enter a code to add taka, tokens or wood."),
        "promo_redeem" to ("কোড চালু করো ▸" to "Redeem code ▸"),
        "cancel" to ("বাদ দাও" to "Cancel"),
        "entry_title" to ("নতুন চর" to "A New Char"),
        "entry_sub" to ("নদীতে জেগে ওঠা চরটার নাম দাও, আর নিজের নামটাও বলো।" to
            "Name the char that rose from the river, and tell us your name."),
        "entry_char_hint" to ("যেমন: সোনার চর (খালি রাখলে এটাই হবে)" to
            "e.g. Sonar Char (empty keeps this)"),
        "entry_player" to ("তোমার নাম" to "Your name"),
        "entry_player_hint" to ("তোমার নিজের নাম (খালি রাখলে: প্রধান)" to
            "Your own name (empty: Chief)"),
        "entry_enter" to ("চরে ঢুকো ▸" to "Enter the char ▸"),
        "credits_dev" to ("তৈরি ও নকশা: MD Sabbir Hossen (সাব্বির হোসেন), সাতক্ষীরা" to
            "Created & designed by MD Sabbir Hossen, Satkhira"),
        "credits_code" to ("প্রোগ্রামিং: Epos (Muse) — Kotlin, কাস্টম Canvas ইঞ্জিন, সম্পূর্ণ অফলাইন" to
            "Programming: Epos (Muse) — Kotlin, custom Canvas engine, fully offline"),
        "credits_thanks" to ("ধন্যবাদ: চরের সব মানুষকে — বুড়ো রহিম থেকে ছোট্ট মাহি পর্যন্ত।" to
            "Thanks to everyone on the char — from old Rahim to little Mahi."),
        "credits_note" to ("কোনো বিজ্ঞাপন নেই, ইন্টারনেট লাগে না। তোমার গ্রাম তোমার ফোনেই থাকে।" to
            "No ads, no internet needed. Your village stays on your phone.")
    )

    private val ACTIVITY_EN: Map<Activity, String> = mapOf(
        Activity.SLEEP to "sleeping", Activity.WORK to "working",
        Activity.EAT to "eating", Activity.SOCIAL to "in adda",
        Activity.MARKET to "shopping at the market", Activity.PRAY to "praying",
        Activity.SCHOOL to "at school", Activity.HOME to "at home",
        Activity.SHELTER to "sheltering from rain", Activity.PLAY to "playing",
        Activity.REST to "resting", Activity.CLINIC to "at the clinic", Activity.RETURN_HOME to "returning home"
    )
    private val PROFESSION_EN: Map<String, String> = mapOf(
        "গৃহিণী" to "Homemaker", "ছাত্র" to "Student", "ছাত্রী" to "Student",
        "কৃষক" to "Farmer", "জেলে" to "Fisherman", "দোকানদার" to "Shopkeeper",
        "কামার" to "Blacksmith", "ছুতার" to "Carpenter", "শিক্ষক" to "Teacher",
        "ইমাম" to "Imam", "মাঝি" to "Boatman", "চা-ওয়ালা" to "Tea seller",
        "পশুপালক" to "Herder", "চিকিৎসক" to "Health worker",
        "শিক্ষার্থী" to "Student", "শিশু" to "Child", "অবসর" to "Retired"
    )
    private val BUILDING_EN: Map<BuildingType, String> = mapOf(
        BuildingType.HOUSE to "House", BuildingType.ROAD to "Road",
        BuildingType.MARKET to "Market", BuildingType.SCHOOL to "School",
        BuildingType.MOSQUE to "Mosque", BuildingType.TENT to "Tent",
        BuildingType.TUBEWELL to "Tubewell", BuildingType.WAREHOUSE to "Warehouse",
        BuildingType.TEASTALL to "Tea stall", BuildingType.GHAT to "Boat ghat",
        BuildingType.EMBANK to "Embankment", BuildingType.BARN to "Barn",
        BuildingType.CLINIC to "Clinic", BuildingType.BANK to "Bank",
        BuildingType.SOLARPLANT to "Solar plant", BuildingType.GROCERY to "Grocery shop",
        BuildingType.FISH_MARKET to "Fish market", BuildingType.MEAT_SHOP to "Meat shop",
        BuildingType.CLOTH_SHOP to "Cloth shop", BuildingType.PLAYGROUND to "Playground"
    )
    private val TOOL_EN: Map<Tool, String> = mapOf(
        Tool.SELECT to "Select", Tool.HOUSE to "House", Tool.ROAD to "Road",
        Tool.MARKET to "Market", Tool.SCHOOL to "School", Tool.MOSQUE to "Mosque",
        Tool.FARM to "Farm", Tool.SEED to "Rice seed", Tool.HARVEST to "Harvest",
        Tool.DEMOLISH to "Demolish", Tool.VEG to "Vegetables",
        Tool.MUSTARD to "Mustard", Tool.POND_FISH to "Fingerlings",
        Tool.BARN to "Barn", Tool.TUBEWELL to "Tubewell",
        Tool.WAREHOUSE to "Warehouse", Tool.TEASTALL to "Tea stall",
        Tool.GHAT to "Ghat", Tool.EMBANK to "Embankment",
        Tool.CLINIC to "Clinic", Tool.PLANT_TREE to "Sapling"
    )

    fun lang(g: GameState): Lang = g.settings.language
    fun isEn(g: GameState): Boolean = lang(g) == Lang.EN

    /** সংখ্যা: বাংলায় বাংলা অঙ্ক, English-এ সাধারণ অঙ্ক। */
    fun num(g: GameState, n: Long) = if (isEn(g)) n.toString() else bnText(n.toString())
    fun num(g: GameState, n: Int): String = if (isEn(g)) n.toString() else bn(n)

    fun tr(g: GameState, key: String, vararg args: Any): String {
        val pair = TABLE[key] ?: return key
        var s = if (isEn(g)) pair.second else pair.first
        args.forEachIndexed { i, a -> s = s.replace("{$i}", a.toString()) }
        return s
    }

    fun hasKey(key: String): Boolean = TABLE.containsKey(key)
    fun keys(): Set<String> = TABLE.keys

    fun activityLabel(g: GameState, act: Activity): String =
        if (isEn(g)) ACTIVITY_EN[act] ?: act.label else act.label
    fun professionLabel(g: GameState, job: String): String =
        if (isEn(g)) PROFESSION_EN[job] ?: job else job
    fun buildingLabel(g: GameState, type: BuildingType): String =
        if (isEn(g)) BUILDING_EN[type] ?: type.label else type.label
    /** Toolbar icons (v1.0.2 regression fix): emoji on every tool. */
    private val TOOL_ICON: Map<Tool, String> = mapOf(
        Tool.SELECT to "👆", Tool.HOUSE to "🏠", Tool.ROAD to "🛣️",
        Tool.MARKET to "🧺", Tool.SCHOOL to "🏫", Tool.MOSQUE to "🕌",
        Tool.FARM to "🚜", Tool.SEED to "🌱", Tool.HARVEST to "🌾",
        Tool.DEMOLISH to "🔨", Tool.VEG to "🥬", Tool.MUSTARD to "🌼",
        Tool.POND_FISH to "🐟", Tool.BARN to "🐄", Tool.TUBEWELL to "🚰",
        Tool.WAREHOUSE to "📦", Tool.TEASTALL to "🍵", Tool.GHAT to "⛵",
        Tool.EMBANK to "🧱", Tool.CLINIC to "🏥", Tool.PLANT_TREE to "🌳"
    )
    fun toolIcon(tool: Tool): String = TOOL_ICON[tool] ?: "•"
    /** Emoji + label; Bengali mode shows Bengali over English (two
     *  lines, as before the regression), English mode emoji + English. */
    fun toolLabel(g: GameState, tool: Tool): String {
        val en = TOOL_EN[tool] ?: tool.label
        return if (isEn(g)) "${toolIcon(tool)} $en"
        else "${toolIcon(tool)} ${tool.label}\n$en"
    }

    // ---- F: নামের টেবিল (মাস/ঋতু/সময়/পণ্য/দোকান/অর্জন/ম্যাপ) ----
    private val MONTH_EN = listOf("Boishakh", "Joishtho", "Asharh", "Srabon",
        "Bhadro", "Ashwin", "Kartik", "Ogrohayon", "Poush", "Magh", "Falgun", "Choitro")
    private val SEASON_EN = listOf("Summer", "Summer", "Monsoon", "Monsoon",
        "Autumn", "Autumn", "Late autumn", "Late autumn", "Winter", "Winter",
        "Spring", "Spring")
    fun monthLabel(g: GameState, month: Int): String =
        if (isEn(g)) MONTH_EN.getOrElse(month) { "" }
        else Story.months.getOrElse(month) { "" }
    fun seasonLabel(g: GameState, month: Int): String =
        if (isEn(g)) SEASON_EN.getOrElse(month) { "" }
        else Story.seasons.getOrElse(month) { "" }
    /** দিনের ভাগের নাম (ভোর/সকাল/…) দুই ভাষায়। */
    fun clockLabel(g: GameState, dayFraction: Float): String {
        val idx = when {
            DayNight.isNight(dayFraction,g.month) -> 5
            dayFraction*24 < DayNight.sunrise(g.month)+1 -> 0
            dayFraction*24 >= DayNight.sunset(g.month)-1 -> 4
            dayFraction < .45f -> 1
            dayFraction < .62f -> 2
            else -> 3
        }
        return if (isEn(g)) listOf("Dawn", "Morning", "Midday", "Afternoon",
            "Evening", "Night")[idx]
        else listOf("ভোর", "সকাল", "দুপুর", "বিকেল", "সন্ধ্যা", "রাত")[idx]
    }
    private val GOOD_EN: Map<Good, Pair<String, String>> = mapOf(
        Good.RICE to ("Rice" to "maund"), Good.VEG to ("Vegetables" to "basket"),
        Good.MUSTARD to ("Mustard" to "basket"), Good.FISH to ("Fish" to "basket"),
        Good.FRUIT to ("Fruit" to "basket"), Good.WOOD to ("Wood" to "bundle")
    )
    fun goodLabel(g: GameState, good: Good): String =
        if (isEn(g)) GOOD_EN[good]?.first ?: good.label else good.label
    fun goodUnit(g: GameState, good: Good): String =
        if (isEn(g)) GOOD_EN[good]?.second ?: good.unit else good.unit
    private val SHOP_EN: Map<ShopItem, Pair<String, String>> = mapOf(
        ShopItem.SEED_RICE to ("Rice seed pack" to "Seed for 3 fields; used instead of taka when sowing"),
        ShopItem.SEED_VEG to ("Vegetable seed pack" to "Vegetable seed for 3 fields"),
        ShopItem.SEED_MUSTARD to ("Mustard seed pack" to "Mustard seed for 3 fields"),
        ShopItem.FERTILIZER to ("Fertilizer" to "Apply to all sown fields: fertility and growth up"),
        ShopItem.NET to ("Fishing net" to "Bigger fish catches; wears out with use"),
        ShopItem.BOAT_REPAIR to ("Boat repair" to "Trade boats come sooner, ghat income up"),
        ShopItem.SALT to ("Salt" to "Household essential; families are pleased to have it"),
        ShopItem.CLOTH to ("Cloth" to "Clothing for families; happiness up")
    )
    fun shopLabel(g: GameState, item: ShopItem): String =
        if (isEn(g)) SHOP_EN[item]?.first ?: item.label else item.label
    fun shopDesc(g: GameState, item: ShopItem): String =
        if (isEn(g)) SHOP_EN[item]?.second ?: item.desc else item.desc
    private val ACHIEVEMENT_EN: Map<String, String> = mapOf(
        "first_house" to "First house", "first_harvest" to "First harvest",
        "market_open" to "Market opened", "school_mosque" to "School & mosque",
        "pop_20" to "Village of twenty", "fish_first" to "First fish",
        "barn_first" to "Barn built", "embank_first" to "Embankment raised",
        "ghat_first" to "Boat at the ghat", "rich_5000" to "Five thousand taka",
        "monsoon_survive" to "Through the monsoon", "sonar_gram" to "Sonar Gram",
        "first_baby" to "First baby on the char", "first_marriage" to "First wedding",
        "guest_welcome" to "Guest welcomed", "plant_tree" to "Sapling planted",
        "clinic_first" to "Clinic built", "first_loan" to "Moneylender's loan",
        "debt_free" to "Debt free", "fund_first" to "Development fund",
        "trade_first" to "Trade boat", "help_given" to "Helping hand",
        "story_half" to "Halfway through the story",
        "ending_reached" to "The village's future"
    )
    fun achievementLabel(g: GameState, a: Achievement): String =
        if (isEn(g)) ACHIEVEMENT_EN[a.id] ?: a.label else a.label
    fun achievementEn(id: String): String? = ACHIEVEMENT_EN[id]
    private val MAP_EN: Map<String, Pair<String, String>> = mapOf(
        "sonar_char" to ("Sonar Char" to "A new char in the river — the starting village, everything moderate."),
        "nodi_par" to ("Riverside Village" to "Fertile silt, bigger harvests — but more flood risk in monsoon."),
        "bil_par" to ("Bil-side" to "Big ponds and wetlands, kingdom of fish. Less land, more water."),
        "lobon_char" to ("Salty Char" to "A char near the sea — salt slows crops, but land is cheap and wide."),
        "dweep_char" to ("Island Char" to "A small flood-prone island with strong fishing and boat trade."),
        "bon_par" to ("Forest Edge" to "Plentiful timber and less flooding. Clear trees to make fields."),
        "pahari_par" to ("Hillside" to "Small, less fertile plots on high land above most floods."),
        "mohona" to ("Estuary" to "Rich silt and busy trade, with a risk of salt and floods."),
        "haor_par" to ("Haor-side" to "Edge of a vast haor — water in monsoon, golden crops in winter. For the experienced.")
    )
    fun mapName(g: GameState, def: MapDef): String =
        if (isEn(g)) MAP_EN[def.id]?.first ?: def.name else def.name
    fun mapDesc(g: GameState, def: MapDef): String =
        if (isEn(g)) MAP_EN[def.id]?.second ?: def.desc else def.desc
    fun cropLabel(g: GameState, kind: CropKind): String =
        if (!isEn(g)) kind.label else when (kind) {
            CropKind.RICE -> "Rice"; CropKind.VEG -> "Vegetables"
            CropKind.MUSTARD -> "Mustard"
        }
    fun fundLabel(g: GameState, id: String, fallback: String): String =
        if (!isEn(g)) fallback else when (id) {
            "road" -> "Road repair"; "embank" -> "Embankment repair"
            "school" -> "School repair"; "clinic" -> "Clinic supplies"
            else -> fallback
        }
    fun fundDesc(g: GameState, id: String, fallback: String): String =
        if (!isEn(g)) fallback else when (id) {
            "road" -> "Easier walking in mud, happier people (30 days)"
            "embank" -> "Stronger embankment protection, less erosion (45 days)"
            "school" -> "Better learning environment, education up (45 days)"
            "clinic" -> "Medicine and equipment, healthcare up (45 days)"
            else -> fallback
        }
    fun animalLabel(g: GameState, kind: AnimalKind): String =
        if (!isEn(g)) kind.label else when (kind) {
            AnimalKind.COW -> "Cow"; AnimalKind.GOAT -> "Goat"
            AnimalKind.DUCK -> "Duck"
        }
}
