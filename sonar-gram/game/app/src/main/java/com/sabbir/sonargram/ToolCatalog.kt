package com.sabbir.sonargram

import kotlin.math.*

import com.sabbir.sonargram.VillageWorks.Job
import com.sabbir.sonargram.VillageWorks.Result

enum class Category(val bn: String,val en: String) {
    HOME("বসতি","Homes"),LAND("চাষ","Farms"),WATER("পানি","Water"),ROAD("পথ","Routes"),
    TRADE("বাণিজ্য","Trade"),SERVICE("সেবা","Services"),NATURE("প্রকৃতি","Nature"),
    SUPPLY("উপকরণ","Supplies"),ANIMAL("প্রাণী","Animals")
}
enum class Rule { SITE, BUILD, CLEAR, SOW, RIPE, EMPTY_POND, FISH, SHOP, BARN, SELL, SOIL, DRY, MUD, BANK, SAPLING, FRUIT, GROW, FRY, SICK, CLASS, TRACK, FEST, FIXTURE, SELECT, DEMOLISH, COLLECT, V12 }

/** Prices for SITE, BUILD, SHOP, BARN are resolved from their own data tables. */
enum class Kit(val category: Category,val icon: String,val bn: String,val en: String,val rule: Rule,
               val cash: Int,val wood: Int,val tokens: Int) {
    SELECT(Category.HOME,"👆","বাছাই","Select",Rule.SELECT,0,0,0),
    DEMOLISH(Category.HOME,"🔨","ভাঙা","Demolish",Rule.DEMOLISH,0,0,0),
    TREE(Category.NATURE,"🌱","চারা","Sapling",Rule.SITE,0,0,0),
    REPAIR(Category.WATER,"🛠","বাঁধ সারাই","Repair dam",Rule.SITE,0,0,0),
    LEVEL(Category.LAND,"⛏","সমতল","Grade",Rule.SITE,0,0,0),
    COLLECT(Category.WATER,"🪵","ভাসা বস্তু তোলা","Collect flotsam",Rule.COLLECT,0,0,0),
    POND(Category.WATER,"💧","পুকুর","Dig pond",Rule.SITE,0,0,0),
    BRIDGE(Category.ROAD,"🌉","সেতু","Bridge",Rule.SITE,0,0,0),
    SOLAR(Category.ROAD,"💡","সৌরবাতি","Solar lamp",Rule.SITE,0,0,0),
    IRRIGATE(Category.WATER,"🚿","সেচ","Irrigate",Rule.SITE,0,0,0),
    UPGRADE(Category.HOME,"⬆","উন্নয়ন","Upgrade",Rule.SITE,0,0,0),
    HOUSE(Category.HOME,"🏠","ঘর","House",Rule.BUILD,0,0,0),
    TENT(Category.HOME,"⛺","তাঁবু","Tent",Rule.BUILD,55,6,0),
    MARKET(Category.TRADE,"🧺","বাজার","Market",Rule.BUILD,0,0,0),
    GROCERY(Category.TRADE,"🏪","মুদি দোকান","Grocery shop",Rule.BUILD,0,0,0),
    SCHOOL(Category.SERVICE,"📚","স্কুল","School",Rule.BUILD,0,0,0),
    MOSQUE(Category.SERVICE,"🕌","মসজিদ","Mosque",Rule.BUILD,0,0,0),
    TUBEWELL(Category.WATER,"🚰","নলকূপ","Well",Rule.BUILD,0,0,0),
    WAREHOUSE(Category.TRADE,"📦","গুদাম","Warehouse",Rule.BUILD,0,0,0),
    TEASTALL(Category.TRADE,"☕","চা দোকান","Tea stall",Rule.BUILD,0,0,0),
    FISH_MARKET(Category.TRADE,"🐟","মাছের বাজার","Fish market",Rule.BUILD,0,0,0),
    MEAT_SHOP(Category.TRADE,"🍖","মাংসের দোকান","Meat shop",Rule.BUILD,0,0,0),
    CLOTH_SHOP(Category.TRADE,"👘","কাপড়ের দোকান","Cloth shop",Rule.BUILD,0,0,0),
    PLAYGROUND(Category.SERVICE,"⚽","খেলার মাঠ","Playground",Rule.BUILD,0,0,0),
    GHAT(Category.ROAD,"⚓","ঘাট","Jetty",Rule.BUILD,0,0,0),
    EMBANK(Category.WATER,"🧱","বাঁধ","Dam",Rule.BUILD,0,0,0),
    BARN(Category.HOME,"🛖","গোয়াল","Barn",Rule.BUILD,0,0,0),
    CLINIC(Category.SERVICE,"🏥","চিকিৎসা","Clinic",Rule.BUILD,0,0,0),
    ROAD(Category.ROAD,"🛤","রাস্তা","Road",Rule.CLEAR,10,0,0),
    FARM(Category.LAND,"🚜","জমি","Farmland",Rule.CLEAR,30,0,0),
    RICE(Category.LAND,"🌾","ধান","Rice",Rule.SOW,15,0,0),
    VEG(Category.LAND,"🥬","সবজি","Vegetables",Rule.SOW,20,0,0),
    MUSTARD(Category.LAND,"🌼","সরিষা","Mustard",Rule.SOW,25,0,0),
    HARVEST(Category.LAND,"🧺","ফসল তোলা","Harvest",Rule.RIPE,0,0,0),
    STOCK(Category.WATER,"🐟","পোনা","Stock fish",Rule.EMPTY_POND,60,0,0),
    CATCH(Category.WATER,"🎣","মাছ ধরা","Catch fish",Rule.FISH,0,0,0),
    SEED_RICE(Category.SUPPLY,"🌾","ধান প্যাক","Rice pack",Rule.SHOP,0,0,0),
    SEED_VEG(Category.SUPPLY,"🥬","সবজি প্যাক","Veg pack",Rule.SHOP,0,0,0),
    SEED_MUSTARD(Category.SUPPLY,"🌼","সরিষা প্যাক","Mustard pack",Rule.SHOP,0,0,0),
    FERTILIZER(Category.SUPPLY,"🪴","সার","Fertilizer",Rule.SHOP,0,0,0),
    NET(Category.SUPPLY,"🕸","জাল","Net",Rule.SHOP,0,0,0),
    BOAT_REPAIR(Category.SUPPLY,"🛶","নৌকা কিট","Boat kit",Rule.SHOP,0,0,0),
    SALT(Category.SUPPLY,"🧂","লবণ","Salt",Rule.SHOP,0,0,0),
    CLOTH(Category.SUPPLY,"🧵","কাপড়","Cloth",Rule.SHOP,0,0,0),
    COW(Category.ANIMAL,"🐄","গরু","Cow",Rule.BARN,0,0,0),
    GOAT(Category.ANIMAL,"🐐","ছাগল","Goat",Rule.BARN,0,0,0),
    DUCK(Category.ANIMAL,"🦆","হাঁস","Duck",Rule.BARN,0,0,0),
    SELL_RICE(Category.TRADE,"🌾","ধান বেচা","Sell rice",Rule.SELL,0,0,0),
    SELL_VEG(Category.TRADE,"🥦","সবজি বেচা","Sell veg",Rule.SELL,0,0,0),
    SELL_MUSTARD(Category.TRADE,"🌼","সরিষা বেচা","Sell mustard",Rule.SELL,0,0,0),
    SELL_FISH(Category.TRADE,"🐟","মাছ বেচা","Sell fish",Rule.SELL,0,0,0),
    SELL_WOOD(Category.TRADE,"🪵","কাঠ বেচা","Sell wood",Rule.SELL,0,0,0),
    SELL_FRUIT(Category.TRADE,"🥭","ফল বেচা","Sell fruit",Rule.SELL,0,0,0),
    COMPOST(Category.NATURE,"🍂","জৈব সার","Compost",Rule.SOIL,18,0,0),
    MULCH(Category.NATURE,"🍃","আচ্ছাদন","Mulch",Rule.DRY,6,1,0),
    DRAIN(Category.LAND,"🪣","কাদা শুকানো","Drain",Rule.MUD,12,0,0),
    PROP(Category.NATURE,"🪵","পাড় ঠেকা","Shore props",Rule.BANK,28,5,0),
    PRUNE(Category.NATURE,"✂","গাছ যত্ন","Tend tree",Rule.SAPLING,8,0,0),
    PICK(Category.NATURE,"🥭","ফল পাড়া","Pick fruit",Rule.FRUIT,0,0,0),
    WEED(Category.LAND,"🌿","আগাছা সাফ","Weed",Rule.GROW,9,0,0),
    FEED(Category.ANIMAL,"🐠","মাছের খাবার","Fish feed",Rule.FRY,14,0,0),
    HEAL(Category.SERVICE,"🩺","সেবাশিবির","Care camp",Rule.SICK,50,0,0),
    LESSON(Category.SERVICE,"📖","পাঠচক্র","Tutoring",Rule.CLASS,36,0,0),
    PATH(Category.ROAD,"🪨","সড়ক মেরামত","Resurface",Rule.TRACK,42,3,0),
    LANTERN(Category.HOME,"🏮","উৎসব বাতি","Festive lamp",Rule.FEST,0,0,50),
    REMOVE(Category.ROAD,"🔧","সরঞ্জাম তোলা","Lift fixture",Rule.FIXTURE,0,0,0),
    // ---- v1.2 নতুন ফসল (মৌসুম/দাম/ফলন আলাদা) ----
    JUTE(Category.LAND,"🧶","পাট","Jute",Rule.V12,20,0,0),
    SUGARCANE(Category.LAND,"🎋","আখ","Sugarcane",Rule.V12,35,0,0),
    BANANA(Category.LAND,"🍌","কলা","Banana",Rule.V12,40,0,0),
    ONION(Category.LAND,"🧅","পেঁয়াজ","Onion",Rule.V12,30,0,0),
    CHILLI(Category.LAND,"🌶","মরিচ","Chilli",Rule.V12,28,0,0),
    LENTIL(Category.LAND,"🫘","ডাল","Lentil",Rule.V12,22,0,0),
    SESAME(Category.LAND,"🌰","তিল","Sesame",Rule.V12,18,0,0),
    MAIZE(Category.LAND,"🌽","ভুট্টা","Maize",Rule.V12,24,0,0),
    POTATO(Category.LAND,"🥔","আলু","Potato",Rule.V12,32,0,0),
    // ---- v1.2 নতুন গাছ ----
    MANGO(Category.NATURE,"🥭","আম গাছ","Mango tree",Rule.V12,35,0,0),
    JACKFRUIT(Category.NATURE,"🍈","কাঁঠাল গাছ","Jackfruit tree",Rule.V12,35,0,0),
    COCONUT(Category.NATURE,"🥥","নারকেল গাছ","Coconut tree",Rule.V12,45,0,0),
    BETEL(Category.NATURE,"🌴","সুপারি গাছ","Betel nut tree",Rule.V12,30,0,0),
    BAMBOO(Category.NATURE,"🎍","বাঁশঝাড়","Bamboo",Rule.V12,25,0,0),
    SHIMUL(Category.NATURE,"🌺","শিমুল গাছ","Shimul tree",Rule.V12,25,0,0),
    KRISHNACHURA(Category.NATURE,"🌸","কৃষ্ণচূড়া","Krishnachura",Rule.V12,30,0,0),
    HIJOL(Category.NATURE,"🌳","হিজল গাছ","Hijol tree",Rule.V12,25,0,0),
    TAL(Category.NATURE,"🌴","তাল গাছ","Palmyra tree",Rule.V12,40,0,0),
    // ---- v1.2 খাল/ব্যাংক/সোলার/নৌকা ----
    CANAL(Category.WATER,"🌊","খাল খনন","Dig canal",Rule.V12,100,0,0),
    CANAL_BUY(Category.WATER,"🛶","ছোট নৌকা কেনা","Buy small boat",Rule.V12,CanalBoat.PRICE,0,0),
    CANAL_SEND(Category.WATER,"🌾","খালে পণ্য পাঠান","Send by canal",Rule.V12,CanalBoat.FEE,0,0),
    BANKBLDG(Category.TRADE,"🏦","ব্যাংক","Bank",Rule.BUILD,0,0,0),
    SOLARPLANT(Category.SERVICE,"☀","সোলার প্যানেল","Solar panel",Rule.BUILD,0,0,0),
    BANK_DEPOSIT(Category.TRADE,"💰","ব্যাংকে জমা ৫০০","Deposit 500",Rule.V12,500,0,0),
    BANK_WITHDRAW(Category.TRADE,"💸","ব্যাংক থেকে তোলা ৫০০","Withdraw 500",Rule.V12,0,0,0),
    BANK_BORROW(Category.TRADE,"📝","ব্যাংক ঋণ ১০০০","Bank loan 1000",Rule.V12,0,0,0),
    BANK_REPAY(Category.TRADE,"✅","কিস্তি শোধ","Repay instalment",Rule.V12,0,0,0),
    BOAT_BUY(Category.ROAD,"⛵","বাণিজ্য নৌকা কেনা","Buy trade boat",Rule.V12,1800,0,0),
    BOAT_SEND(Category.ROAD,"🚤","নৌকায় পণ্য পাঠানো","Send boat cargo",Rule.V12,0,0,0),
    // ---- v1.2 নতুন ফসল বিক্রি ----
    SELL_JUTE(Category.TRADE,"🧶","পাট বেচা","Sell jute",Rule.V12,0,0,0),
    SELL_SUGARCANE(Category.TRADE,"🎋","আখ বেচা","Sell sugarcane",Rule.V12,0,0,0),
    SELL_BANANA(Category.TRADE,"🍌","কলা বেচা","Sell banana",Rule.V12,0,0,0),
    SELL_ONION(Category.TRADE,"🧅","পেঁয়াজ বেচা","Sell onion",Rule.V12,0,0,0),
    SELL_CHILLI(Category.TRADE,"🌶","মরিচ বেচা","Sell chilli",Rule.V12,0,0,0),
    SELL_LENTIL(Category.TRADE,"🫘","ডাল বেচা","Sell lentil",Rule.V12,0,0,0),
    SELL_SESAME(Category.TRADE,"🌰","তিল বেচা","Sell sesame",Rule.V12,0,0,0),
    SELL_MAIZE(Category.TRADE,"🌽","ভুট্টা বেচা","Sell maize",Rule.V12,0,0,0),
    SELL_POTATO(Category.TRADE,"🥔","আলু বেচা","Sell potato",Rule.V12,0,0,0),
    FUND_DONATE(Category.TRADE,"🤲","তহবিলে দান ৫০০","Donate 500 to fund",Rule.V12,500,0,0),
    FUND_PROJECT(Category.SERVICE,"🏗","উন্নয়ন প্রকল্প","Development project",Rule.V12,0,0,0),
    TRAIN(Category.SERVICE,"🎓","দক্ষতা প্রশিক্ষণ","Skill training",Rule.V12,0,0,0),
    PREPARE(Category.SERVICE,"🛟","দুর্যোগ প্রস্তুতি","Disaster prep",Rule.V12,0,0,0),
    NEIGHBOR_TRADE(Category.TRADE,"🛶","প্রতিবেশী বাণিজ্য","Neighbour trade",Rule.V12,0,0,0);
    val label = "$icon $bn · $en"
    val english = "$icon $en"
    val bengali = "$icon $bn"
}

/** Allocation only on UI events, not draw. Query O(58), preview O(B+V).
 * Quotes bind to the exact tile, building, tier and price and are single use. */
class ToolCatalog(val works: VillageWorks) {
    private val g = works.g
    private val tools = Kit.values()
    fun search(text: String,category: Category? = null): List<Kit> {
        val found = tools.filter {
            (category==null || category==it.category) && it.label.contains(text.trim(),ignoreCase = true)
        }
        // v1.2.1: খাল খনন পানি ক্যাটাগরির একদম আগে — খুঁজতে হবে না।
        return if (category==Category.WATER)
            found.sortedBy { when(it) { Kit.CANAL -> 0; Kit.CANAL_BUY,Kit.CANAL_SEND -> 1; else -> 2 } } else found
    }
    /** টেনে/বারবার ব্যবহারের টুল: সিলেক্ট থাকবে, প্রতি টাইলে নিশ্চিতকরণ নয়। */
    fun isRepeatable(k: Kit): Boolean = k in REPEATABLE
    companion object {
        // টেনে (drag) প্রয়োগ যেখানে মানায়; বাকি সব টুলও সিলেক্ট থাকবে,
        // শুধু ছুঁয়ে ছুঁয়ে একই কাজ চলবে আনসিলেক্ট না করা পর্যন্ত।
        val REPEATABLE: Set<Kit> = setOf(Kit.ROAD, Kit.FARM, Kit.CANAL,
            Kit.RICE, Kit.VEG, Kit.MUSTARD, Kit.HARVEST, Kit.DEMOLISH, Kit.TREE,
            Kit.JUTE, Kit.SUGARCANE, Kit.BANANA, Kit.ONION, Kit.CHILLI,
            Kit.LENTIL, Kit.SESAME, Kit.MAIZE, Kit.POTATO,
            Kit.MANGO, Kit.JACKFRUIT, Kit.COCONUT, Kit.BETEL, Kit.BAMBOO,
            Kit.SHIMUL, Kit.KRISHNACHURA, Kit.HIJOL, Kit.TAL)
    }
    private fun tr(b: String,e: String) = if (L10n.isEn(g)) e else b
    private fun finished(b: Building?,type: BuildingType) = b?.type==type && b.progress.isFinite() && b.progress>=1f
    private fun market(b: Building?) = finished(b,BuildingType.MARKET)
    private fun good(k: Kit) = Good.valueOf(k.name.removePrefix("SELL_"))
    private fun neighbour(t: Tile): Boolean {
        val x = t.x; val y = t.y
        return g.tile(x-1,y)?.type==TileType.WATER || g.tile(x+1,y)?.type==TileType.WATER ||
            g.tile(x,y-1)?.type==TileType.WATER || g.tile(x,y+1)?.type==TileType.WATER
    }
    private fun error(k: Kit,t: Tile,b: Building?): String? {
        if (k==Kit.CANAL_BUY || k==Kit.CANAL_SEND) return g.canalBoat.error(g,k,t)
        if (V12.idx(t.x,t.y) in g.v12.canals && k != Kit.DEMOLISH && k != Kit.REMOVE && k != Kit.SELECT)
            return tr("এখানে খাল আছে। আগে খাল সরান।","Remove the canal first.")
        val farm = t.type==TileType.FARM
        val pond = t.type==TileType.POND
        val vacant = b==null && works.at(t)==null && V12.idx(t.x,t.y) !in g.v12.canals &&
            !t.flooded && !t.tree && t.crop<0f && t.fish<0f &&
            (t.type==TileType.GRASS || t.type==TileType.SAND || t.type==TileType.FERTILE)
        val problem = when (k.rule) {
            Rule.BUILD,Rule.CLEAR -> when {
                k.rule==Rule.BUILD && works.busy(t.x,t.y) -> tr("মানুষ বা পশু সরে গেলে চেষ্টা করুন।","Wait for occupants to move.")
                !vacant -> tr("খালি শুকনো ডাঙা দরকার।","Pick empty dry land.")
                k==Kit.GHAT && !neighbour(t) -> tr("নদীর ঠিক পাশে ঘাট দিন।","Choose a river bank.")
                k==Kit.BANKBLDG && g.level<2 -> tr("ব্যাংক বানাতে গ্রামের লেভেল ২ লাগবে, এখন লেভেল "+L10n.num(g,g.level)+"।","Village level 2 required for a bank.")
                k==Kit.SOLARPLANT && g.level<3 -> tr("সোলার প্যানেল বসাতে গ্রামের লেভেল ৩ লাগবে, এখন লেভেল "+L10n.num(g,g.level)+"।","Village level 3 required for solar panels.")
                else -> null
            }
            Rule.SOW -> if (farm && t.crop<0f && !t.flooded) null else tr("খালি শুকনো চাষজমি চাই।","Select an empty dry farm.")
            Rule.RIPE -> if (farm && t.crop==1f) Simulation.harvestStorageError(g,t) else tr("পাকা ফসল চাই।","Select a ripe crop.")
            Rule.EMPTY_POND -> if (pond && t.fish<0f) null else tr("খালি পুকুর চাই।","Choose an unstocked pond.")
            Rule.FISH -> if (pond && t.fish==1f) Simulation.harvestStorageError(g,t) else tr("মাছ বড় হলে ধরুন।","Wait for mature fish.")
            Rule.SHOP,Rule.SELL -> when {
                !market(b) -> tr("তৈরি বাজারে চাপুন।","Tap a completed market.")
                k.rule==Rule.SELL && Economy.stockOf(g,good(k))<= (if (k==Kit.SELL_RICE) max(0,g.population) else 0) ->
                    tr("বাড়তি মজুত নেই।","No surplus stock.")
                k.rule==Rule.SELL && Economy.stockOf(g,good(k))>1_000_000 -> tr("আগে মজুত কমান।","Reduce excess stock first.")
                k.rule==Rule.SELL && g.taka>Int.MAX_VALUE-1000 -> tr("আগে কিছু টাকা খরচ করুন।","Spend some cash first.")
                k.rule==Rule.SHOP && g.economy.stock(ShopItem.valueOf(k.name))>=9999 -> tr("মজুত পূর্ণ।","Storage full.")
                else -> null
            }
            Rule.BARN -> when {
                !finished(b,BuildingType.BARN) -> tr("তৈরি গোয়াল চাই।","Select a completed barn.")
                Simulation.barnAnimalCount(g,checkNotNull(b))>=Simulation.barnCapacity(g,checkNotNull(b)) -> tr("গোয়াল পূর্ণ। আপগ্রেড করলে জায়গা বাড়বে।","Barn is full. Upgrade for more room.")
                else -> null
            }
            Rule.SOIL -> if ((farm || vacant) && t.fertility<1f) null else tr("কম উর্বর মাটি চাই।","Choose less fertile soil.")
            Rule.DRY -> if (farm && t.mud<.5f && !t.flooded) null else tr("শুকনো জমি চাই।","Choose a dry farm.")
            Rule.MUD -> if (t.mud>0f && !t.flooded && !pond && t.type!=TileType.WATER) null else tr("পানি নামা কাদা চাই।","Select muddy land after flooding.")
            Rule.BANK -> if (neighbour(t) && t.erosion>0f && b==null && !pond && t.type!=TileType.WATER) null else tr("ক্ষয় হওয়া খালি পাড় চাই।","Select an eroded open bank.")
            Rule.SAPLING -> if (t.tree && t.treeGrowth<1f) null else tr("ছোট চারা চাই।","Select a growing tree.")
            Rule.FRUIT -> when {
                !t.tree || t.fruit<.55f -> tr("পাকা ফল চাই।","Choose ripe fruit.")
                g.fruit>999_997 -> tr("ফল রাখার জায়গা নেই।","Fruit storage full.")
                else -> null
            }
            Rule.GROW -> if (farm && t.crop>=0f && t.crop<1f) null else tr("বাড়ন্ত ফসল চাই।","Choose a growing crop.")
            Rule.FRY -> if (pond && t.fish>=0f && t.fish<1f) null else tr("বাড়ন্ত মাছ চাই।","Select growing fish.")
            Rule.SICK -> if (finished(b,BuildingType.CLINIC) && g.villagers.any { it.sickDays>0 }) null else tr("রোগী ও তৈরি চিকিৎসাকেন্দ্র চাই।","Needs a clinic and sick patients.")
            Rule.CLASS -> if (finished(b,BuildingType.SCHOOL) && g.economy.schoolBoostDays<7) null else tr("স্কুল চাই। পাঠচক্র সাত দিন পর্যন্ত।","Select school with less than 7 boosted days.")
            Rule.TRACK -> if (t.type==TileType.ROAD && g.economy.roadBoostDays<7) null else tr("রাস্তা চাই। সুবিধা সাত দিন পর্যন্ত।","Select road with less than 7 boosted days.")
            Rule.FEST -> if (finished(b,BuildingType.HOUSE) && g.villagers.any { it.mood<100 }) null else tr("তৈরি ঘর চাই, সবার মন পূর্ণ হলে চলবে না।","Choose a house while morale is below maximum.")
            Rule.FIXTURE -> if ((works.at(t)!=null || V12.idx(t.x,t.y) in g.v12.canals) &&
                !works.busy(t.x,t.y)) null else tr("খালি সেতু, বাতি, সেচ বা খাল বাছুন।","Pick an unoccupied bridge, lamp, irrigation fixture or canal.")
            Rule.SITE,Rule.SELECT -> null
            Rule.COLLECT -> Nature.floaterAt(g,t.x,t.y).let { f -> when {
                f==null -> tr("ভাসা কাঠ, ঝুড়ি বা কচুরিপানায় চাপুন।","Select a floating log, basket or water hyacinth.")
                !Nature.fitsFloater(g,f) -> tr("মজুতে জায়গা নেই।","Storage full.")
                else -> null
            } }
            Rule.DEMOLISH -> if (b?.type==BuildingType.TENT) tr("বসবাসের তাঁবু ভাঙা যায় না।","Tents shelter villagers and cannot be removed.")
                else if (!Simulation.canStoreSalvage(g,t,b)) tr("মজুতে কাঠ বা ফল রাখার জায়গা নেই।","Storage full.")
                else if (b!=null || t.tree ||
                t.type==TileType.ROAD || t.type==TileType.FARM ||
                V12.idx(t.x,t.y) in g.v12.canals) null
                else tr("এখানে ভাঙার কিছু নেই। ভবন, গাছ, রাস্তা, জমি বা খালে চাপুন।","Nothing to demolish here.")
            Rule.V12 -> v12Error(k,t,b)
        }
        return problem
    }
    /** v1.2 টুলের ব্যর্থতার বাংলা কারণ (নীরব ব্যর্থতা নয়)। */
    private fun v12Error(k: Kit,t: Tile,b: Building?): String? {
        val crop = V12Crop.values().firstOrNull { it.name==k.name }
        val tree = V12Tree.values().firstOrNull { it.name==k.name }
        if ((tree != null || k == Kit.CANAL) && works.at(t) != null)
            return tr("আগে সরঞ্জাম সরান।","Remove the fixture first.")
        val sellCrop = V12Crop.values().firstOrNull { "SELL_"+it.name==k.name }
        return when {
            crop!=null -> when {
                t.type!=TileType.FARM -> tr("আগে জমি তৈরি করুন, তারপর "+crop.bn+" বীজ বুনুন।","Prepare farmland first.")
                t.crop>=0f -> tr("এখানে ফসল আছে। ফসল তুলে তারপর বীজ বুনুন।","A crop is already growing here.")
                t.flooded -> tr("বন্যার পানি জমে আছে — পানি নামলে বুনুন।","Wait for floodwater to recede.")
                g.taka<g.config.seedCost(crop.seedCost) -> tr("টাকা কম: "+crop.bn+" বীজে "+L10n.num(g,g.config.seedCost(crop.seedCost))+" টাকা লাগবে, আছে "+L10n.num(g,g.taka)+" টাকা।","Not enough taka for seed.")
                else -> null
            }
            tree!=null -> when {
                works.busy(t.x,t.y) -> tr("মানুষ বা পশু সরে গেলে চেষ্টা করুন।","Wait for occupants to move.")
                t.type==TileType.WATER || t.type==TileType.POND ->
                    tr("পানিতে "+tree.bn+" হবে না। পাড়ের ডাঙায় লাগান।","Plant on dry land.")
                t.type==TileType.ROAD -> tr("রাস্তার ওপর গাছ নয়। পাশে লাগান।","Not on a road.")
                t.type==TileType.FARM -> tr("জমিতে গাছ নয়, ফসল হবে। খালি ঘাসজমিতে লাগান।","Not on farmland.")
                t.tree -> tr("এখানে আগেই গাছ আছে।","A tree is already here.")
                b!=null -> tr("ভবনের জায়গায় গাছ নয়।","Not on a building.")
                V12.idx(t.x,t.y) in g.v12.canals -> tr("খালের ওপর গাছ নয় — পাড়ে লাগান।","Plant beside the canal.")
                t.flooded && tree!=V12Tree.HIJOL -> tr("পানি নামলে চারা লাগান, নইলে পচে যাবে।","Wait for water to recede.")
                g.taka<tree.cost -> tr("টাকা কম: "+tree.bn+" চারায় "+L10n.num(g,tree.cost)+" টাকা লাগবে, আছে "+L10n.num(g,g.taka)+" টাকা।","Not enough taka for sapling.")
                else -> null
            }
            sellCrop!=null -> when {
                !market(b) -> tr("তৈরি বাজারে চাপুন — "+sellCrop.bn+" সেখানেই বিক্রি হয়।","Tap a completed market.")
                g.v12.stock(sellCrop)<=0 -> tr("গুদামে "+sellCrop.bn+" নেই। আগে চাষ করে ফসল তুলুন।","No stock to sell.")
                else -> null
            }
            k==Kit.CANAL -> when {
                V12.idx(t.x,t.y) in g.v12.canals -> tr("এখানে আগেই খাল আছে।","Canal already here.")
                t.type==TileType.WATER || t.type==TileType.POND ->
                    tr("নদী/পুকুরের পাড়ের ডাঙা থেকে জমির দিকে খাল কাটুন।","Dig from the bank toward fields.")
                t.type==TileType.ROAD -> tr("রাস্তার ওপর খাল নয়।","No canal over a road.")
                b!=null -> tr("ভবনের জায়গায় খাল নয়।","No canal under a building.")
                t.tree -> tr("গাছ আছে — আগে কেটে কাঠ নিন।","Cut the tree first.")
                t.crop>=0f -> tr("ফসল আছে — তুলে তারপর খাল কাটুন।","Harvest first.")
                t.flooded -> tr("বন্যার পানি নামলে খাল কাটুন।","Wait for floodwater to recede.")
                g.taka<g.config.canalCostPerTile -> tr("টাকা কম: খালের প্রতি টাইলে "+L10n.num(g,g.config.canalCostPerTile)+" টাকা লাগবে, আছে "+L10n.num(g,g.taka)+" টাকা।","Not enough taka: canal tile costs "+g.config.canalCostPerTile+".")
                !V12.canalSource(g,t.x,t.y) -> tr("খাল পানির সঙ্গে যুক্ত হতে হবে — নদী/পুকুরের পাশ থেকে শুরু করে জমির দিকে কাটুন।","Canal must connect to water.")
                else -> null
            }
            k==Kit.BANK_DEPOSIT -> when {
                !finished(b,BuildingType.BANK) -> tr("তৈরি ব্যাংক ভবনে চাপুন।","Tap a completed bank.")
                !V12.hasBank(g) -> tr("আগে ব্যাংক ভবন বানান।","Build a bank first.")
                g.v12.bankSavings>9_999_500 -> tr("সঞ্চয়ের সীমা পেরিয়ে যাবে।","Savings limit exceeded.")
                g.taka<500 -> tr("টাকা কম: জমা দিতে ৫০০ টাকা লাগবে, আছে "+L10n.num(g,g.taka)+" টাকা।","Need 500 taka to deposit.")
                else -> null
            }
            k==Kit.BANK_WITHDRAW -> when {
                !finished(b,BuildingType.BANK) -> tr("তৈরি ব্যাংক ভবনে চাপুন।","Tap a completed bank.")
                !V12.hasBank(g) -> tr("আগে ব্যাংক ভবন বানান।","Build a bank first.")
                g.v12.bankSavings<500 -> tr("সঞ্চয়ে ৫০০ টাকা নেই — জমা আছে "+L10n.num(g,g.v12.bankSavings)+" টাকা।","Savings below 500.")
                else -> null
            }
            k==Kit.BANK_BORROW -> when {
                !finished(b,BuildingType.BANK) -> tr("তৈরি ব্যাংক ভবনে চাপুন।","Tap a completed bank.")
                !V12.hasBank(g) -> tr("আগে ব্যাংক ভবন বানান — ঋণ সেখান থেকেই মিলবে।","Build a bank first.")
                g.v12.bankLoan>0 -> tr("আগের ঋণ বাকি "+L10n.num(g,g.v12.bankLoan)+" টাকা — শোধ হলে নতুন ঋণ।","Previous loan unpaid.")
                else -> null
            }
            k==Kit.BANK_REPAY -> when {
                !finished(b,BuildingType.BANK) -> tr("তৈরি ব্যাংক ভবনে চাপুন।","Tap a completed bank.")
                g.v12.bankLoan<=0 -> tr("ব্যাংকের কোনো ঋণ বাকি নেই।","No bank loan outstanding.")
                g.taka<=0 -> tr("হাতে টাকা নেই — কিস্তি দিতে টাকা লাগবে।","No taka in hand.")
                else -> null
            }
            k==Kit.BOAT_BUY -> when {
                !finished(b,BuildingType.GHAT) -> tr("তৈরি ঘাটে চাপুন — নৌকার কাজ ঘাট থেকেই।","Tap a completed jetty.")
                g.v12.hasBoat -> tr("নিজের বাণিজ্য নৌকা আগেই আছে।","Boat already owned.")
                g.countBuilt(BuildingType.GHAT)==0 -> tr("আগে নদীর কিনারে ঘাট বানান।","Build a jetty first.")
                g.level<2 -> tr("নৌকা কিনতে লেভেল ২ লাগবে, এখন লেভেল "+L10n.num(g,g.level)+"।","Level 2 required.")
                g.taka<1800 -> tr("টাকা কম: নৌকায় ১৮০০ টাকা লাগবে, আছে "+L10n.num(g,g.taka)+" টাকা।","Boat costs 1800 taka.")
                else -> null
            }
            k==Kit.BOAT_SEND -> when {
                !finished(b,BuildingType.GHAT) -> tr("তৈরি ঘাটে চাপুন — নৌকার কাজ ঘাট থেকেই।","Tap a completed jetty.")
                !g.v12.hasBoat -> tr("আগে বাণিজ্য নৌকা কিনুন।","Buy a trade boat first.")
                g.v12.boatDaysLeft>0 -> tr("নৌকা যাত্রায় আছে — ফিরতে "+L10n.num(g,g.v12.boatDaysLeft)+" দিন বাকি।","Boat is away.")
                g.countBuilt(BuildingType.GHAT)==0 -> tr("ঘাট নেই — নৌকা ভেড়ার জায়গা চাই।","No jetty.")
                V12Crop.values().none { g.v12.stock(it)>=5 } &&
                    max(0,g.rice-g.population*2)+g.veg+g.mustard+g.fishStock<10 ->
                    tr("পাঠানোর মতো বাড়তি পণ্য নেই — কমপক্ষে ১০ একক বাড়তি মজুদ চাই।","Not enough surplus goods.")
                else -> null
            }
            k==Kit.FUND_DONATE -> if (g.taka<500)
                tr("টাকা কম: দান করতে ৫০০ টাকা লাগবে, আছে "+L10n.num(g,g.taka)+" টাকা।","Need 500 taka to donate.") else null
            k==Kit.FUND_PROJECT -> V12.nextProject(g).let { project -> when {
                project==null -> tr("সব প্রকল্প চলছে বা শেষ হয়েছে।","All projects are running or done.")
                project.cost>g.economy.fund -> tr("তহবিলে টাকা কম। লাগবে "+bn(project.cost)+" টাকা।","Fund needs "+project.cost+" taka.")
                else -> null
            } }
            k==Kit.TRAIN -> when {
                !g.life.skills.school -> tr("প্রশিক্ষণের জন্য স্কুল লাগবে।","Build a school first.")
                V12.nextCourse(g)==null -> tr("সুস্থ প্রাপ্তবয়স্ক ও পরিবারের ৪৫–৯৫ টাকা সঞ্চয় দরকার।","Need an eligible adult with 45–95 family savings.")
                else -> null
            }
            k==Kit.PREPARE -> when {
                g.life.disaster.alert==null -> tr("এখন দুর্যোগের সতর্কতা নেই।","No disaster alert now.")
                g.life.disaster.steps==7 -> tr("সব প্রস্তুতি নেওয়া হয়েছে।","Preparations complete.")
                g.life.disaster.nextStep()==null -> tr("বাকি ধাপের জন্য ধান, কাঠ বা উঁচু জমি চাই।","Need rice, wood or high ground for remaining steps.")
                else -> null
            }
            k==Kit.NEIGHBOR_TRADE -> with(g.life.trade) {
                val i=exportPort()
                when {
                    g.countBuilt(BuildingType.GHAT)==0 -> tr("ঘাট ছাড়া প্রতিবেশী বাণিজ্য হবে না।","Build a jetty first.")
                    trip!=null -> tr("নৌকা যাত্রায় আছে।","Boat is away.")
                    i==null -> tr("সরবরাহের মজুতে ধান, কাঠ বা ডিম ৩ একক চাই।","Need 3 units of rice, wood or eggs in supply stores.")
                    freight(i)>g.taka -> tr("নৌকা পাঠাতে "+bn(freight(i))+" টাকা লাগবে।","Freight costs "+freight(i)+" taka.")
                    else -> null
                }
            }
            else -> tr("এই টুল এখন চলবে না।","Tool unavailable.")
        }
    }
    private fun v12Dispatch(k: Kit,t: Tile): String {
        V12Crop.values().firstOrNull { it.name==k.name }?.let { return V12.sowV12(g,t,it) }
        V12Tree.values().firstOrNull { it.name==k.name }?.let { return V12.plantTreeV12(g,t,it) }
        V12Crop.values().firstOrNull { "SELL_"+it.name==k.name }?.let { crop ->
            if (g.v12.stock(crop)<=0) return tr("গুদামে "+crop.bn+" নেই।","No stock.")
            val income = Economy.sellCrop(g,crop,1)
            return tr(crop.bn+" বিক্রি হয়েছে: +"+L10n.num(g,income)+" টাকা।",
                crop.en+" sold: +$income taka.")
        }
        return when (k) {
            Kit.CANAL -> V12.digCanal(g,t.x,t.y)
            Kit.BANK_DEPOSIT -> V12.bankDeposit(g,500)
            Kit.BANK_WITHDRAW -> V12.bankWithdraw(g,500)
            Kit.BANK_BORROW -> V12.bankBorrow(g,1000)
            Kit.BANK_REPAY -> V12.bankRepay(g,g.v12.instalmentDue())
            Kit.BOAT_BUY -> V12.buyBoat(g)
            Kit.BOAT_SEND -> V12.sendBoat(g)
            Kit.FUND_DONATE -> V12.fundDonate(g,500)
            Kit.FUND_PROJECT -> V12.fundStartProject(g)
            Kit.TRAIN -> V12.trainVillager(g)
            Kit.PREPARE -> V12.disasterPrepare(g)
            Kit.NEIGHBOR_TRADE -> V12.neighborSail(g)
            else -> tr("ঠিক আছে।","Done.")
        }
    }
    class Quote internal constructor(val kit: Kit,val x: Int,val y: Int,val cash: Int,val wood: Int,
        val tokens: Int,val error: String?,val effect: String,internal val site: VillageWorks.Offer?,
        internal val t: Tile?,internal val b: Building?,internal val kind: TileType?,internal val feature: Job?,
        internal val trip: IntArray?) {
        val title = site?.title ?: kit.label
        internal var used = false
        val alternate get() = tokens>0 && cash>0
    }
    fun preview(k: Kit,x: Int,y: Int): Quote = synchronized(g) {
        val t = g.tile(x,y)
        val b = g.buildingAt(x,y)
        val site = if (k.rule==Rule.SITE) works.preview(Job.valueOf(k.name),x,y) else null
        var problem = if (t==null) tr("মানচিত্রের বাইরে।","Outside map.") else if (site!=null) site.error else error(k,t,b)
        var trip: IntArray? = null
        if (k==Kit.CANAL_SEND && problem==null) {
            trip = g.canalBoat.plan(g,V12.idx(x,y))
            if (trip==null) problem = tr("অন্য জলটাইল দিয়ে তৈরি বাজার বা ঘাটের পাড়ে যাওয়ার পথ নেই।",
                "No water route to another tile beside a finished market or jetty.")
        }
        val build = if (k.rule==Rule.BUILD && k!=Kit.TENT)
            BuildingType.valueOf(if (k==Kit.BANKBLDG) "BANK" else k.name) else null
        val price = when (k.rule) {
            Rule.V12 -> when(k) {
                Kit.CANAL -> g.config.canalCostPerTile
                Kit.CANAL_SEND -> g.canalBoat.freight()
                Kit.BANK_REPAY -> min(g.taka,g.v12.instalmentDue())
                Kit.NEIGHBOR_TRADE -> with(g.life.trade) { exportPort()?.let { freight(it) } ?: 0 }
                else -> V12Crop.entries.firstOrNull { it.name==k.name }?.let { g.config.seedCost(it.seedCost) } ?: k.cash
            }
            Rule.SHOP -> Economy.shopPrice(g,ShopItem.valueOf(k.name))
            Rule.BARN -> AnimalKind.valueOf(k.name).cost
            Rule.SOW -> if (g.economy.stock(Economy.seedPackFor(CropKind.valueOf(k.name)))>0) 0 else g.config.seedCost(k.cash)
            else -> site?.cash ?: build?.cost ?: k.cash
        }
        val effect = site?.effect ?: when (k.rule) {
            Rule.SELL -> tr("এক একক বিক্রি, টাকা +","Sell one unit, taka +")+L10n.num(g,Economy.currentPrice(g,good(k)))
            Rule.SOW -> if (price==0) tr("এক প্যাকের এক তৃতীয়াংশ ব্যবহার।","Uses one third of a seed pack.") else tr("এক জমি বোনা হবে।","Sow one plot.")
            Rule.FIXTURE -> tr("সরঞ্জাম সরবে, মূল্য ফেরত নেই।","Remove fixture without refund.")
            Rule.FEST -> tr("আলো উৎসবে সবার মন +৫।","Light festival, +5 mood for all.")
            Rule.BUILD -> tr("নির্মাণ শুরু হবে।","Start construction.")
            Rule.SHOP -> tr("মজুতে এক প্যাক।","Add one item to inventory.")
            Rule.BARN -> tr("গোয়ালে একটি প্রাণী।","Add one animal to the barn.")
            Rule.V12 -> when {
                k==Kit.CANAL_SEND -> tr("৫ ধান → ৳","5 rice → ৳")+L10n.num(g,g.canalBoat.quote(g))
                k==Kit.CANAL -> tr("পাশের জমিতে সেচ — ফসল দ্রুত, খরায় পানি। প্রতি টাইল "+L10n.num(g,price)+" টাকা।","Irrigates neighbouring fields. $price taka/tile.")
                k==Kit.BANK_DEPOSIT -> tr("সঞ্চয়ে মাসে ১% সুদ।","1% monthly interest on savings.")
                k==Kit.BANK_BORROW -> tr("১০০০ টাকা ঋণ, ৬ মাসিক কিস্তিতে শোধ।","1000 taka loan, 6 instalments.")
                k==Kit.BANK_REPAY -> tr("কিস্তি "+L10n.num(g,price)+" টাকা, ঋণ বাকি "+L10n.num(g,g.v12.bankLoan)+" টাকা।","Instalment due.")
                k==Kit.BOAT_SEND -> {
                    val c=V12.boatCrop(g)
                    val qty=min(30,c?.let { g.v12.stock(it) } ?: V12.boatSurplus(g))
                    L10n.num(g,qty)+" "+tr(c?.bn ?: "পণ্য", c?.en ?: "goods")
                }
                k==Kit.NEIGHBOR_TRADE -> with(g.life.trade) { exportPort()?.let { portName(it)+tr(" · ৩ একক"," · 3 units") } ?: k.label }
                k==Kit.TRAIN -> V12.nextCourse(g)?.let { it.villager.name+" · "+it.job+" · "+tr("পরিবার ৳","Family ৳")+L10n.num(g,it.cost) } ?: k.label
                k==Kit.FUND_PROJECT -> V12.nextProject(g)?.let { it.icon+" · "+tr("তহবিল ৳","Fund ৳")+L10n.num(g,it.cost) } ?: k.label
                k==Kit.PREPARE -> when (g.life.disaster.nextStep()) {
                    1 -> tr("ধান ৫","5 rice")
                    2 -> tr("কাঠ ৬","6 wood")
                    else -> tr("উঁচু জমি","High ground")
                }
                V12Crop.values().any { "SELL_"+it.name==k.name } -> {
                    val c = V12Crop.values().first { "SELL_"+it.name==k.name }
                    tr("এক ঝুড়ি বিক্রি, টাকা +"+L10n.num(g,Economy.cropPrice(g,c))+" (মজুদ "+L10n.num(g,g.v12.stock(c))+")",
                        "Sell one basket for ${Economy.cropPrice(g,c)} taka")
                }
                V12Crop.values().any { it.name==k.name } -> {
                    val c = V12Crop.values().first { it.name==k.name }
                    tr(c.bn+" বোনা হবে।"+if (g.month in c.bestMonths) " এখন সেরা মৌসুম।" else " সেরা মৌসুমে ফলন ভালো।",
                        "Sow ${c.en}.")
                }
                else -> k.label
            }
            else -> k.label
        }
        val wood = if (k==Kit.PREPARE && g.life.disaster.nextStep()==2) 6 else site?.wood ?: build?.wood ?: k.wood
        Quote(k,x,y,price,wood,site?.tokens ?: k.tokens,problem,effect,
            site,t,b,t?.type,t?.let { works.at(it) },trip)
    }
    fun confirm(q: Quote,useTokens: Boolean = q.tokens>0 && q.cash==0): Result = synchronized(g) {
        val k = q.kit
        val now = preview(k,q.x,q.y)
        val t = q.t
        if (q.error!=null) return@synchronized Result(false,q.error)
        if (now.error!=null) return@synchronized Result(false,now.error)
        if (q.used || t==null || t!==now.t || q.b!==now.b || q.kind!=now.kind || q.feature!=now.feature ||
            !q.trip.contentEquals(now.trip) || q.cash!=now.cash || q.wood!=now.wood || q.tokens!=now.tokens || q.effect!=now.effect)
            return@synchronized Result(false,tr("আবার দাম ও জায়গা দেখুন।","Review the site and price again."))
        if (useTokens && q.tokens <= 0) return@synchronized Result(false,tr("এখানে টোকেন চলে না।","Cash only."))
        q.used = true
        if (k==Kit.CANAL_BUY || k==Kit.CANAL_SEND) return@synchronized g.canalBoat.dispatch(g,k,t,now.trip)
        if (k.rule==Rule.V12) {
            // V12 যুক্তি নিজেই খরচ কাটে ও ব্যর্থতায় বাংলা কারণ দেয়;
            // অবস্থা না বদলালে সেটা ব্যর্থতাই (সফল বলে দেখানো নয়)
            fun snapshot() = listOf(g.taka,g.wood,g.rice,g.veg,g.mustard,g.fishStock,
                g.v12.canals.size,g.v12.cropStock.values.sum(),g.v12.bankSavings,
                g.v12.bankLoan,if (g.v12.hasBoat) 1 else 0,g.v12.boatDaysLeft,
                g.economy.fund,g.life.fund.remaining.size,g.life.skills.courses.size,
                g.life.disaster.steps,if (g.life.trade.trip!=null) 1 else 0,
                checkNotNull(t).crop.toBits(),if (t.tree) 1 else 0).joinToString(",")
            val before = snapshot()
            val msg = v12Dispatch(k,checkNotNull(t))
            return@synchronized Result(snapshot()!=before,msg)
        }
        if (k.rule==Rule.COLLECT) {
            val message = Nature.collectFloater(g,q.x,q.y)
            return@synchronized Result(message!=null,message ?: tr("বস্তুটি ভেসে গেছে।","It drifted away."))
        }
        if (k.rule==Rule.SELECT) return@synchronized Result(true,tr("জায়গা বাছা হয়েছে।","Site selected."))
        val shipping = g.canalBoat.sailing
        if (k.rule==Rule.DEMOLISH) {
            val msg = Simulation.applyTool(g,Tool.DEMOLISH,q.x,q.y)
            if (shipping && !g.canalBoat.sailing) return@synchronized Result(true,g.message)
            return@synchronized Result(true,msg ?: tr("ঠিক আছে।","Done."))
        }
        if (q.site!=null) return@synchronized works.confirm(q.site,useTokens)
        if (g.wood<q.wood) return@synchronized Result(false,tr("কাঠ লাগবে "+bn(q.wood)+", আছে "+bn(g.wood)+"।","Need "+q.wood+" wood, have "+g.wood))
        if (q.tokens>0) {
            if (!useTokens || !works.wallet.pay(q.tokens)) return@synchronized Result(false,tr("টোকেন লাগবে "+bn(q.tokens)+", আছে "+bnText(works.wallet.tokens.toString())+"।","Need "+q.tokens+" tokens, have "+works.wallet.tokens))
        } else {
            if (useTokens) return@synchronized Result(false,tr("টাকা দিয়ে কিনুন।","Cash only."))
            works.wallet.settle()
            if (g.taka<q.cash) return@synchronized Result(false,tr("টাকা লাগবে "+bn(q.cash)+", আছে "+bn(g.taka)+"।","Need "+q.cash+" taka, have "+g.taka))
        }
        // Model purchases charge themselves. Custom actions are charged once here.
        when (k.rule) {
            Rule.BUILD -> {
                g.taka -= q.cash; g.wood -= q.wood
                g.buildings.add(Building(BuildingType.valueOf(
                    if (k==Kit.BANKBLDG) "BANK" else k.name),t.x,t.y)
                    .apply { seed = t.x*57+t.y*13 })
            }
            Rule.CLEAR -> Simulation.applyTool(g,Tool.valueOf(k.name),t.x,t.y)
            Rule.SOW -> Simulation.applyTool(g,if (k==Kit.RICE) Tool.SEED else Tool.valueOf(k.name),t.x,t.y)
            Rule.RIPE -> Simulation.applyTool(g,Tool.HARVEST,t.x,t.y)
            Rule.EMPTY_POND,Rule.FISH -> Simulation.applyTool(g,Tool.POND_FISH,t.x,t.y)
            Rule.SHOP -> Economy.buyItem(g,ShopItem.valueOf(k.name))
            Rule.BARN -> Simulation.buyAnimalKind(g,checkNotNull(q.b),AnimalKind.valueOf(k.name))
            Rule.SELL -> {
                val good = good(k)
                val income = Economy.currentPrice(g,good)
                Economy.addStock(g,good,-1); works.wallet.credit(income)
                g.economy.businessIncomeMonth = (g.economy.businessIncomeMonth.toLong()+income).coerceIn(0,Int.MAX_VALUE.toLong()).toInt()
            }
            else -> {
                g.taka -= q.cash; g.wood -= q.wood
                when (k.rule) {
                    Rule.SOIL -> {
                        t.fertility = min(1f,finiteClamp(t.fertility,.45f,0f,1f)+.2f)
                        t.compost = maxOf(t.compost,.85f)
                    }
                    Rule.DRY -> t.mud = .55f
                    Rule.MUD -> t.mud = 0f
                    Rule.BANK -> ErosionPhysics.repair(t)
                    Rule.SAPLING -> t.treeGrowth = min(1f,finiteClamp(t.treeGrowth,0f,0f,1f)+.15f)
                    Rule.FRUIT -> { t.fruit = 0f; g.fruit += 3 }
                    Rule.GROW -> { t.weeds = 0f; t.crop = min(1f,t.crop+.08f) }
                    Rule.FRY -> t.fish = min(1f,t.fish+.1f)
                    Rule.SICK -> for (v in g.villagers) if (v.sickDays>0) { v.sickDays--; v.health = min(100,v.health.coerceIn(0,100)+10) }
                    Rule.CLASS -> g.economy.schoolBoostDays = 7
                    Rule.TRACK -> g.economy.roadBoostDays = 7
                    Rule.FEST -> { for (v in g.villagers) v.mood = min(100,v.mood.coerceIn(0,100)+5)
                        Engine.festivalBurst(g,t.x+.5f,t.y+.5f,20) }
                    Rule.FIXTURE -> if (works.at(t) != null) works.clearSite(t) else V12.removeCanal(g,t.x,t.y)
                    else -> error("Missing tool effect")
                }
            }
        }
        if (shipping && !g.canalBoat.sailing) return@synchronized Result(true,g.message)
        Result(true,tr(k.bn+" সম্পন্ন।",k.en+" complete."))
    }
}
