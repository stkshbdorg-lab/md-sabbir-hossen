package com.sabbir.sonargram

import kotlin.math.abs

/** v1.1 inspect panel data: tap any prepared object -> description.
 *  Pure logic (JVM-tested), bilingual, allocation only on tap. */
data class InspectInfo(
    val title: String,
    val lines: List<String>,
    val canUpgrade: Boolean = false,
    val upgradeCash: Int = 0,
    val upgradeTokens: Int = 0,
    val canRepair: Boolean = false,
    val repairCash: Int = 0,
    val lifeStory: LifeStories.Book? = null
)

object Inspector {
    private fun tr(g: GameState, bn: String, en: String) = if (L10n.isEn(g)) en else bn
    private fun num(g: GameState, n: Int) = L10n.num(g, n)

    fun worker(g: GameState, w: Worker): InspectInfo {
        val days = num(g,g.dayAbs()-w.hiredDay+1)
        val wage = num(g,w.wage); val skill = num(g,w.skill)
        return InspectInfo(w.displayName(g)+" · "+w.role.label(g),listOf(
            tr(g,"দৈনিক মজুরি $wage টাকা · চাকরির দিন $days","Wage $wage taka/day · Employment day $days"),
            tr(g,"দক্ষতা $skill/১০ · কাজের গতি +","Skill $skill/10 · Work speed +")+num(g,((w.workSpeed-1f)*100f+.5f).toInt())+"%",
            tr(g,"লেভেল "+num(g,w.level)+" · অভিজ্ঞতা "+num(g,w.xp)+" · পরের লেভেলে "+num(g,w.nextLevelXp),
                "Level "+num(g,w.level)+" · XP "+num(g,w.xp)+" · Next level in "+num(g,w.nextLevelXp)+" XP"),
            w.role.duty(g), w.status(g)), lifeStory=LifeStories.person(g,w))
    }

    fun canalBoat(g: GameState): InspectInfo {
        val boat = g.canalBoat
        val path = boat.route
        fun xy(i: Int) = "("+num(g,i%GameState.W)+", "+num(g,i/GameState.W)+")"
        val route = when {
            boat.sailing -> xy(path.first())+" → "+xy(path.last())
            boat.visible -> tr(g,"নোঙর করা আছে ","Moored at ")+xy(path.first())
            else -> tr(g,"তীরে তোলা আছে","Stored ashore")
        }
        val rate = num(g,boat.quote(g))
        return InspectInfo(tr(g,"🛶 ছোট নৌকা","🛶 Small boat"),listOf(
            if (boat.sailing) tr(g,"বাজার বা ঘাটের পথে","Sailing to market or jetty")
            else tr(g,"পানি → খালে পণ্য পাঠান। সচল খাল বাছুন।","Water → Send by canal. Pick a flowing canal."),
            route,
            if (boat.cargo>0) tr(g,"পণ্য ৫ ধান। পৌঁছালে $rate টাকা।","Cargo 5 rice. Delivery pays ৳$rate.")
            else tr(g,"খালি। ৫ বাড়তি ধান পাঠালে $rate টাকা।","Empty. Send 5 surplus rice for ৳$rate."),
            tr(g,"ভাড়া ১০ টাকা। পথ বন্ধ হলে একই চালান আবার পাঠানো বিনামূল্যে।",
                "Freight ৳10. Resend interrupted cargo for free.")))
    }

    // v1.2: English মোডে পেশা/অবস্থা/প্রাণীর নামও English (আগে বাংলা থেকে যেত)।
    fun resident(g:GameState,v:Villager):InspectInfo {
            val fam = g.familyOf(v)
            return InspectInfo("🧑 ${v.name}", listOf(
                tr(g, "ধরন: গ্রামবাসী · ${v.job}", "Type: villager · ${L10n.professionLabel(g, v.job)}"),
                tr(g, "বয়স ${num(g, v.age)} · মন ${num(g, v.mood)}% · স্বাস্থ্য ${num(g, v.health)}%",
                    "Age ${num(g, v.age)} · mood ${num(g, v.mood)}% · health ${num(g, v.health)}%"),
                if (v.scene!=Scene.NONE) tr(g,v.scene.bn,v.scene.en)
                else if (v.path.isNotEmpty() && v.activity != Activity.RETURN_HOME) tr(g,"গন্তব্যে যাচ্ছে।","Walking to destination.")
                else if (v.sickDays > 0) tr(g, "অবস্থা: অসুস্থ (${num(g, v.sickDays)} দিন বাকি)",
                    "State: sick (${num(g, v.sickDays)} days left)")
                else tr(g, "অবস্থা: ${v.activity.label}", "State: ${L10n.activityLabel(g, v.activity)}"),
                if (fam != null) tr(g, "পরিবার: ${fam.name} · জমা ${num(g, fam.savings)} টাকা",
                    "Family: ${fam.name} · savings ${num(g, fam.savings)} taka")
                else tr(g, "পরিবার: নেই", "Family: none")
            ),lifeStory=LifeStories.person(g,v))
    }
    fun describe(g: GameState, x: Int, y: Int): InspectInfo? {
        val t = g.tile(x, y) ?: return null
        g.workers.firstOrNull { it.x.toInt()==x && it.y.toInt()==y }?.let { return worker(g,it) }
        if (g.canalBoat.at(x,y)) return canalBoat(g)
        // Boat first (it floats over water tiles)
        val (bx, by) = Simulation.boatPos(g)
        if (t.type==TileType.WATER && g.works.at(t)==null && abs(bx - (x + 0.5f)) < 1.2f && abs(by - (y + 0.5f)) < 1.2f) {
            return InspectInfo(
                tr(g, "🛶 মাঝির নৌকা", "🛶 Boatman's boat"),
                listOf(
                    tr(g, "ধরন: বাণিজ্য নৌকা", "Type: trade boat"),
                    if (g.boatDocked) tr(g, "অবস্থা: ঘাটে ভিড়েছে, কেনাবেচা চলছে", "State: docked, trading")
                    else tr(g, "অবস্থা: নদীতে চলছে", "State: sailing the river"),
                    tr(g, "প্রভাব: ঘাট থাকলে রোজ বাণিজ্যে আয় ও অতিথি আসে",
                        "Effect: with a jetty, daily trade income and guests")
                ))
        }
        // Villager / guest
        val v = g.villagers.firstOrNull { it.x.toInt() == x && it.y.toInt() == y }
        if (v != null) {
            return resident(g,v)
        }
        val guest = g.guests.firstOrNull { it.x.toInt() == x && it.y.toInt() == y }
        if (guest != null && guest.haatSlot>=0) return InspectInfo(Haat.description(g,guest.haatSlot),listOf(Haat.banner(g)),lifeStory=LifeStories.person(g,guest))
        if (guest != null) return InspectInfo("🧳 ${guest.name}", listOf(
            tr(g, "ধরন: অতিথি (${guest.kind.label})",
                "Type: guest (${if (guest.kind == GuestKind.TRADER) "trader" else "relative"})"),
            tr(g, "অবস্থা: গ্রামে বেড়াচ্ছে", "State: visiting the village")),lifeStory=LifeStories.person(g,guest))
        // Animal
        val a = g.animals.firstOrNull { it.x.toInt() == x && it.y.toInt() == y }
        if (a != null) return InspectInfo(
            when (a.kind) { AnimalKind.COW -> "🐄"; AnimalKind.GOAT -> "🐐"; AnimalKind.DUCK -> "🦆" } +
                " " + tr(g, a.kind.label, L10n.animalLabel(g, a.kind)),
            listOf(
                tr(g, "ধরন: পশু · বয়স ${num(g, a.ageDays)} দিন", "Type: animal · age ${num(g, a.ageDays)} days"),
                tr(g, "আয়: রোজ প্রায় ${num(g, a.kind.dailyIncome)} টাকা",
                    "Income: about ${num(g, a.kind.dailyIncome)} taka/day"),
                tr(g, "ঘর: গোয়াল (${num(g, a.homeX)}, ${num(g, a.homeY)})",
                    "Home: barn (${num(g, a.homeX)}, ${num(g, a.homeY)})")))
        // Building (with upgrade level + next cost + repair)
        val b = g.buildingAt(x, y)
        if (b != null) {
            val level = g.works.level(b)
            val plan = g.works.plan(b.type)
            val lines = mutableListOf<String>()
            if (b.type == BuildingType.MARKET) lines += Haat.banner(g)
            if (VillageShops.special(b.type) || b.type==BuildingType.PLAYGROUND) lines += VillageShops.detail(g,b)
            if (b.type == BuildingType.GROCERY) {
                lines += tr(g,"হাটে প্রতি খোলা পথে আরও ২ টাকা।","Haat bonus of ৳2 per open entrance.")
                val income = num(g,g.works.groceryIncome(level))
                lines += tr(g,"তৈরি হলে দৈনিক $income টাকা। মজুরি পাওয়া বাজারকর্মীর বোনাস ১২ টাকা।",
                    "Daily rate when complete ৳$income. A paid market worker adds ৳12 at a working market.")
            }
            if (b.type == BuildingType.BARN) {
                val count = num(g,Simulation.barnAnimalCount(g,b))
                val capacity = num(g,Simulation.barnCapacity(g,b))
                lines += tr(g,"পশু $count/$capacity · প্রাণী টুলে কিনুন","Animals $count/$capacity · use Animals to buy")
            }
            lines += if (b.progress < 1f)
                tr(g, "অবস্থা: তৈরি হচ্ছে (${num(g, (b.progress * 100).toInt())}%)",
                    "State: under construction (${num(g, (b.progress * 100).toInt())}%)")
            else tr(g, "অবস্থা: তৈরি · বয়স ${num(g, g.works.age(b))} দিন",
                "State: complete · age ${num(g, g.works.age(b))} days")
            lines += tr(g, "আপগ্রেড স্তর: ${num(g, level)}/${num(g, 3)}",
                "Upgrade level: ${num(g, level)}/${num(g, 3)}")
            fun benefit(from: Int, to: Int): String {
                val delta = if (b.type==BuildingType.GROCERY) g.config.groceryIncome(to)-g.config.groceryIncome(from)
                    else plan.bonus*(to-from)
                return (if (delta>=0) "+" else "")+num(g,delta)
            }
            if (level > 1) lines += tr(g,
                "সুবিধা: ${benefit(1,level)} ${plan.bn}",
                "Benefit: ${benefit(1,level)} ${plan.en}")
            val up = g.works.preview(VillageWorks.Job.UPGRADE, x, y)
            val canUp = up.error == null
            if (canUp) {
                // দুই লাইনে ভাগ — এক লাইনে লম্বা হয়ে কাটবে না (দুই ভাষাতেই)।
                lines += tr(g,
                    "পরের আপগ্রেড: ${num(g, up.cash)} টাকা + ${num(g, up.wood)} কাঠ",
                    "Next upgrade: ${num(g, up.cash)} taka + ${num(g, up.wood)} wood")
                lines += tr(g,
                    "অথবা ${num(g, up.tokens)} টোকেন + কাঠ · সুবিধা ${benefit(level,level+1)} ${plan.bn}",
                    "Or ${num(g, up.tokens)} tokens + wood · benefit ${benefit(level,level+1)} ${plan.en}")
            }
            else if (level >= 3) lines += tr(g, "সর্বোচ্চ স্তরে আছে।", "Already at maximum level.")
            else up.error?.let { lines += it }
            val rep = if (b.type == BuildingType.EMBANK)
                g.works.preview(VillageWorks.Job.REPAIR, x, y) else null
            if (rep != null && rep.error == null)
                lines += tr(g, "মেরামত: ${num(g, rep.cash)} টাকা + ${num(g, rep.wood)} কাঠ",
                    "Repair: ${num(g, rep.cash)} taka + ${num(g, rep.wood)} wood")
            return InspectInfo("🏠 " + L10n.buildingLabel(g, b.type), lines,
                canUpgrade = canUp, upgradeCash = up.cash, upgradeTokens = up.tokens,
                canRepair = rep != null && rep.error == null, repairCash = rep?.cash ?: 0)
        }
        val i = V12.idx(x,y)
        if (i in g.v12.canals && g.works.at(t)!=VillageWorks.Job.BRIDGE) return InspectInfo(tr(g,"🌊 সেচের খাল","🌊 Irrigation canal"),listOf(
            tr(g,"পলি ${num(g,g.v12.canalSilt[i] ?: 0)}%","Silt ${g.v12.canalSilt[i] ?: 0}%"),
            if (g.v12.flowing(g,i)) tr(g,"পাশের জমিতে সেচ চলছে।","Irrigating nearby fields.")
            else tr(g,"সংযোগ বা পলির বাধা দেখুন। খাল তুলে আবার কাটুন।","Check the supply. Re-dig blocked sections.")))
        when (g.works.at(t)) {
            VillageWorks.Job.BRIDGE -> return InspectInfo(tr(g,"🌉 সেতু","🌉 Bridge"),listOf(
                tr(g,"স্রোত না থামিয়ে দুই পাড়ে হাঁটার পথ।","A foot crossing that leaves the current flowing.")))
            VillageWorks.Job.SOLAR -> return InspectInfo(tr(g,"💡 সৌরবাতি","💡 Solar lamp"),listOf(
                tr(g,"সূর্য ডুবলে পথ আলোকিত করে।","Lights the path after sunset.")))
            else -> Unit
        }
        val species = g.v12.tileTree[i]
        val crop = g.v12.tileCrop[i]
        // Fixture (bridge/solar/irrigation)
        g.works.at(t)?.takeUnless { it == VillageWorks.Job.IRRIGATE }?.let { job ->
            return InspectInfo("🔧 " + tr(g, job.bn, job.en), listOf(
                tr(g, "ধরন: সরঞ্জাম", "Type: fixture"),
                tr(g, "অবস্থা: চালু আছে", "State: working")))
        }
        // Tree
        if (t.tree) return InspectInfo("🌳 " + tr(g, Nature.treeStageLabel(t), when {
            t.treeGrowth < 0.25f -> "Young sapling"; t.treeGrowth < 0.55f -> "Growing tree"
            t.treeGrowth < 0.85f -> "Medium tree"; else -> "Big tree"
        }), listOf(
            tr(g, "${species?.bn ?: "গাছ"} · বড় হয়েছে ${num(g, (t.treeGrowth * 100).toInt())}%",
                "${species?.en ?: "Tree"} · grown ${num(g, (t.treeGrowth * 100).toInt())}%"),
            tr(g, "ফল: ${num(g, (t.fruit * 100).toInt())}% পেকেছে · কাটলে ${num(g, Nature.woodFromTree(t))} কাঠ",
                "Fruit: ${num(g, (t.fruit * 100).toInt())}% ripe · ${num(g, Nature.woodFromTree(t))} wood if cut"),
            tr(g, "প্রভাব: ছায়া, পাড়ের মাটি ধরে, ফল দেয়", "Effect: shade, holds the bank, bears fruit")))
        // Crop / farm
        if (t.type == TileType.FARM) return InspectInfo(
            "🌾 " + tr(g, "চাষজমি", "Farmland"), listOf(
                if (t.crop < 0f) tr(g, "অবস্থা: খালি জমি, বীজ বোনা যায়", "State: empty, ready to sow")
                else tr(g, "ফসল: ${crop?.bn ?: t.cropKind.label} · বেড়েছে ${num(g, (t.crop * 100).toInt())}%",
                    "Crop: ${crop?.en ?: L10n.cropLabel(g, t.cropKind)} · grown ${num(g, (t.crop * 100).toInt())}%"),
                tr(g, "উর্বরতা ${num(g, (t.fertility * 100).toInt())}% · কাদা ${num(g, (t.mud * 100).toInt())}%",
                    "Fertility ${num(g, (t.fertility * 100).toInt())}% · mud ${num(g, (t.mud * 100).toInt())}%"),
                tr(g,"আগাছা "+num(g,(t.weeds*100).toInt())+"% · পানি "+num(g,(t.moisture*100).toInt())+"% · সার "+num(g,(t.compost*100).toInt())+"%",
                    "Weeds "+num(g,(t.weeds*100).toInt())+"% · Moisture "+num(g,(t.moisture*100).toInt())+"% · Compost "+num(g,(t.compost*100).toInt())+"%"),
                if (t.crop >= 1f) tr(g, "পেকেছে। ফসল তোলা বেছে 🔨 চাপুন।", "Ripe. Select Harvest and press 🔨.")
                else if (V12.canalIrrigated(g,t)) tr(g,"সেচ চলছে।","Irrigated.")
                else tr(g, "বিক্রির দর বাজারে ওঠানামা করে।", "Sale price moves with the market.")))
        // Pond
        if (t.type == TileType.POND) return InspectInfo(
            "🐟 " + tr(g, "পুকুর", "Pond"), listOf(
                if (t.fish < 0f) tr(g, "অবস্থা: খালি, পোনা ছাড়া যায়", "State: empty, can stock fry")
                else tr(g, "মাছ বেড়েছে ${num(g, (t.fish * 100).toInt())}%",
                    "Fish grown ${num(g, (t.fish * 100).toInt())}%"),
                tr(g, "পানির মাত্রা ${num(g, (g.pondLevel * 100).toInt())}%",
                    "Water level ${num(g, (g.pondLevel * 100).toInt())}%"),
                tr(g, "প্রভাব: মাছ বিক্রিতে আয়", "Effect: income from fish sales")))
        // Road / land / water
        val name = when (t.type) {
            TileType.ROAD -> tr(g, "🛤 রাস্তা (স্তর ${num(g, g.works.roadLevel(t))})",
                "🛤 Road (level ${num(g, g.works.roadLevel(t))})")
            TileType.WATER -> tr(g, "🌊 নদী", "🌊 River")
            TileType.SAND -> tr(g, "🏖 বালুচর", "🏖 Sandbar")
            TileType.FERTILE -> tr(g, "🌱 উর্বর মাটি", "🌱 Fertile soil")
            else -> tr(g, "🌿 ঘাসজমি", "🌿 Grassland")
        }
        val lines = mutableListOf<String>()
        if (t.flooded) lines += tr(g, "অবস্থা: বন্যার পানি জমেছে", "State: flooded")
        if (t.erosion > 0.05f) lines += tr(g,
            "পাড় ভাঙছে ${num(g, (t.erosion * 100).toInt())}% — বাঁধ/গাছে মাটি ধরো",
            "Bank eroding ${num(g, (t.erosion * 100).toInt())}% — dam or trees hold it")
        if (t.type != TileType.WATER) lines += tr(g,
            "উর্বরতা ${num(g, (t.fertility * 100).toInt())}% · উচ্চতা ${num(g, (t.height * 10).toInt())}",
            "Fertility ${num(g, (t.fertility * 100).toInt())}% · height ${num(g, (t.height * 10).toInt())}")
        if (lines.isEmpty()) lines += tr(g, "খালি জায়গা — টুল বেছে বানানো যায়।",
            "Empty spot — pick a tool to build.")
        val up = if (t.type == TileType.ROAD)
            g.works.preview(VillageWorks.Job.UPGRADE, x, y) else null
        if (up != null && up.error == null) lines += tr(g,
            "পরের আপগ্রেড: ${num(g, up.cash)} টাকা অথবা ${num(g, up.tokens)} টোকেন + ${num(g, up.wood)} কাঠ",
            "Next upgrade: ${num(g, up.cash)} taka or ${num(g, up.tokens)} tokens, plus ${num(g, up.wood)} wood")
        return InspectInfo(name, lines, canUpgrade = up != null && up.error == null,
            upgradeCash = up?.cash ?: 0, upgradeTokens = up?.tokens ?: 0)
    }
}
