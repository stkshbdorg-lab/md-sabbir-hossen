package com.sabbir.sonargram

import kotlin.math.*
import kotlin.random.Random

object Simulation {
    private val rnd = Random(System.nanoTime())

    fun canStoreSalvage(g: GameState, t: Tile, b: Building?): Boolean {
        if (b != null) return g.wood <= 1_000_000 - b.type.wood / 2
        if (!t.tree) return true
        val (wood, fruit) = V12.treeCutYield(g,t)
        return g.wood <= 1_000_000 - wood && g.fruit <= 1_000_000 - fruit
    }

    fun tick(g: GameState, dtRealIn: Float) {
        // Batch advances (tests and long frames) use the same bounded steps as regular ticks.
        if (dtRealIn.isFinite() && dtRealIn > 5f) {
            var left = min(dtRealIn,DayNight.DAY_SECONDS.toFloat())
            while (left > 0f) { tick(g,min(5f,left)); left -= 5f }
            return
        }
        // Sanitise state first: one bad number from a save (or a NaN dt)
        // must never poison the whole frame.
        g.month = g.month.coerceIn(0, 11); g.day = g.day.coerceIn(1, 30)
        g.elapsed = finiteClamp(g.elapsed, 0f, 0f, 1_000_000f)
        g.rain = finiteClamp(g.rain, 0f, 0f, 1f)
        g.waterLevel = finiteClamp(g.waterLevel, 0f, 0f, 2f)
        g.boatAngle = wrapAngle(g.boatAngle)
        g.happiness = g.happiness.coerceIn(0, 100)
        g.questIndex = g.questIndex.coerceIn(0, Story.quests.size)
        if (g.messageTime > 0) g.messageTime -= finiteClamp(dtRealIn, 0f, 0f, 5f)
        if (g.speed == 0) return
        val dtReal = finiteClamp(dtRealIn, 0f, 0f, 5f)
        g.works.wallet.settle()
        val dt = dtReal * g.speed.coerceIn(1, 3)
        g.elapsed += dt
        // প্রোফাইল পরিসংখ্যান: খেলার সময়, মোট আয়, সর্বোচ্চ জনসংখ্যা
        // ভগ্নাংশ জমিয়ে গোনা: dtReal.toLong() ছোট ফ্রেমে সবসময় ০ হতো,
        // ফলে প্রোফাইলের খেলার সময় বাড়তই না।
        g.playSecondAccum += dtReal
        while (g.playSecondAccum >= 1f) { g.playSecondAccum -= 1f; g.stats.playSeconds++ }
        if (g.prevTakaForStats >= 0 && g.taka > g.prevTakaForStats)
            g.stats.recordIncrease(g.taka - g.prevTakaForStats)
        g.prevTakaForStats = g.taka
        if (g.population > g.stats.peakPopulation) g.stats.peakPopulation = g.population
        // One real second = one village minute at 1×.
        var dailyNotice: String? = null
        g.clockSeconds += dtReal.toDouble() * g.speed.coerceIn(1,3)
        if (g.clockSeconds >= DayNight.DAY_SECONDS) {
            g.clockSeconds -= DayNight.DAY_SECONDS; g.day++
            if (g.day > 30) {
                g.day = 1; g.month++
                if (g.month > 11) { g.month = 0; g.year++ }
            }
            dailyNotice = Workers.payroll(g)
            daily(g)
            if (dailyNotice==null && Haat.today(g)) dailyNotice = Haat.notice(g)
        }
        // Deep weather (Engine): season-weighted kind, cloud, wind,
        // temperature, humidity; syncs g.rain. Water level follows rain +
        // monsoon, low land floods first.
        val monsoon = g.month == 2 || g.month == 3
        val targetWater = finiteClamp(
            ((if (monsoon) 0.55f else 0.08f) + g.weather.rainIntensity * 0.45f) *
                g.mapDef().floodRisk, 0.1f, 0f, 1.35f)
        g.waterLevel += (targetWater - g.waterLevel) * dt * 0.02f
        // C: উচ্চতা+spill-path অনুযায়ী বন্যা (নিচু আগে), কাদা, পুকুরের পানি।
        // spill-height শুধু ভূমি বদলালে হিসাব হয় — প্রতি ফ্রেমে সস্তা।
        Nature.updateFlood(g)
        Nature.updateMud(g, dt)
        Nature.updatePond(g, dt)
        // v1.1 GPT physics: shallow-water flow + wind/mud (fixed pools,
        // no per-frame allocation; both self-throttle to 5/20 Hz).
        // Cap physics dt: at 60fps dt~0.016 (full rate); big test/speed
        // steps must not run thousands of water steps in one frame.
        val physDt = min(dt, 0.05f)
        g.waterPhysics.advance(physDt, publishFlood = false)
        g.weatherPhysics.advance(physDt)
        // Construction
        for (b in g.buildings) if (b.progress < 1f) {
            b.progress = min(1f, b.progress + dt / 18f)
            if (b.progress >= 1f) onBuildingDone(g, b)
        }
        // Crop growth by kind: season, water/tubewell proximity, flooding.
        // BUG FIXED (v0.2.4, phone report): the condition used to be
        // `crop in 0f..0.999f`, so growth STOPPED just past 99% while ripe
        // requires crop >= 1f — crops were stuck at 99% forever and could
        // never be harvested. Grow while crop < 1f and snap exactly to 1f.
        for (row in g.tiles) for (t in row) {
            if (t.type == TileType.FARM && t.crop >= 0f && t.crop < 1f) {
                FieldCare.advance(g,t,dt)
                val v12crop = g.v12.tileCrop[V12.idx(t.x, t.y)]
                val intrinsicRate = if (v12crop != null)
                    dt / v12crop.growSec * V12.cropGrowthFactor(g, t, v12crop)
                else dt / t.cropKind.growSec * Nature.cropGrowthFactor(g, t)
                val growth = t.crop + intrinsicRate * g.config.cropGrowMultiplier * FieldCare.factor(t) / FieldCare.GROWTH_SLOWDOWN
                t.crop = if (intrinsicRate > 0f && growth >= .99999f) 1f else growth
            }
            // Fish grow in stocked ponds (same 99% trap fixed as crops);
            // পুকুরের পানি ও ঋতু অনুযায়ী গতি বদলায়।
            if (t.type == TileType.POND && t.fish >= 0f && t.fish < 1f) {
                t.fish = min(1f, t.fish + dt / 120f * Nature.fishGrowthFactor(g))
            }
        }
        g.villageDay.update(g)
        updateVillagers(g, dt)
        updateGuests(g, dt)
        updateAnimals(g, dt)
        Workers.tick(g, dt)
        g.riverBoat.advance(g, dt)
        g.canalBoat.advance(g, dt)
        Nature.updateFloaters(g, dt, rnd)
        // A-engine: weather + kinematics/animation state + particles.
        Engine.tick(g, dt)
        checkQuest(g)
        // E: গল্পের পরের দৃশ্য (শর্ত পূরণ ও সংলাপ খালি থাকলে)
        StoryArc.maybePresent(g)
        if (dailyNotice != null) say(g,dailyNotice)
    }

    fun seasonFactor(month: Int, kind: CropKind): Float = when (kind) {
        CropKind.RICE -> when (month) { 8, 9 -> 0.55f; 2, 3 -> 1.15f; else -> 1f }
        CropKind.VEG -> when (month) { 8, 9 -> 1.35f; 2, 3 -> 0.6f; else -> 1f }
        CropKind.MUSTARD -> when (month) { 7, 8, 9 -> 1.35f; 2, 3 -> 0.5f; else -> 0.85f }
    }

    fun nearBuilding(g: GameState, x: Int, y: Int, type: BuildingType, radius: Int): Boolean =
        g.buildings.any { it.type == type && it.progress >= 1f &&
            abs(it.x - x) <= radius && abs(it.y - y) <= radius }

    /** A finished embankment keeps flood water off tiles within radius 4. */
    fun embankProtected(g: GameState, x: Int, y: Int): Boolean =
        g.buildings.any { b ->
            b.type == BuildingType.EMBANK && b.progress >= 1f &&
                max(abs(b.x-x),abs(b.y-y)) <= (if (g.economy.embankBoostDays > 0) 6 else 4) + g.works.level(b)-1
        }

    fun boatPos(g: GameState) = g.riverBoat.position(g)

    fun shelterAnimals(g: GameState): Boolean {
        val hour = Living.hourOf(g)
        return hour >= DayNight.sunset(g.month) || hour < DayNight.sunrise(g.month) || g.weather.rainIntensity > .05f ||
            g.weather.kind == WeatherKind.RAIN || g.weather.kind == WeatherKind.STORM
    }

    private fun updateAnimals(g: GameState, dt: Float) {
        val shelterTime = shelterAnimals(g)
        for (a in g.animals) {
            if (!Land.rescue(g,a)) continue
            if (!a.tx.isFinite() || !a.ty.isFinite()) { a.tx = a.x; a.ty = a.y; a.path.clear() }
            val sx = a.x.toInt(); val sy = a.y.toInt()
            if (shelterTime != a.returning) {
                a.path.clear(); a.wait = 0f; a.returning = shelterTime
            }
            if (a.wait > 0f) { a.wait -= dt; continue }
            if (a.path.isEmpty()) {
                if (shelterTime) {
                    a.tx = a.homeX + .5f; a.ty = a.homeY + .5f
                    if (sx == a.homeX && sy == a.homeY || Land.sameLot(g,sx,sy,a.homeX,a.homeY)) continue
                    a.path = V12.pathHome(g,sx,sy,a.homeX,a.homeY)
                } else {
                    // Respect an existing grazing destination before choosing a new one.
                    for (tries in 0..8) {
                        val nx = if (tries==0) a.tx.toInt() else a.homeX + rnd.nextInt(-3,4)
                        val ny = if (tries==0) a.ty.toInt() else a.homeY + rnd.nextInt(-3,4)
                        if (nx==sx && ny==sy) continue
                        if (!walkable(g,nx,ny)) continue
                        if (tries in 1..5 && a.kind!=AnimalKind.DUCK) {
                            val ground=g.tiles[ny][nx]
                            if (ground.type!=TileType.GRASS && ground.type!=TileType.FERTILE || Land.water(g,ground)) continue
                        }
                        a.path = findPath(g,sx,sy,nx,ny)
                        if (a.path.isNotEmpty()) { a.tx = nx+.5f; a.ty = ny+.5f; break }
                    }
                }
                if (a.path.isEmpty()) { a.wait = 1f; continue }
            }
            val (nx,ny) = a.path.first()
            val next = g.tile(nx,ny)
            if (abs(nx-sx)+abs(ny-sy)>1 || !Land.safe(g,next) || !walkable(g,nx,ny) && !(shelterTime && a.path.size==1 && Land.sameLot(g,nx,ny,a.homeX,a.homeY))) {
                a.path.clear(); continue
            }
            val dx = nx + .5f - a.x; val dy = ny + .5f - a.y
            val len = hypot(dx,dy)
            val step = (if (a.kind == AnimalKind.DUCK) .55f else .4f) *
                (if (shelterTime) 1.8f else 1f) * dt * Nature.walkSpeedFactor(next)
            if (len <= step) {
                a.x = nx+.5f; a.y = ny+.5f; a.path.removeAt(0)
                if (!shelterTime && a.path.isEmpty()) a.wait = 1f + rnd.nextFloat()*4f
            } else { a.x += dx/len*step; a.y += dy/len*step }
        }
    }

    /** D: সরবরাহ-চাহিদার দর (মজুদ/ঋতু/মেলা/নৌকা) — Economy.priceFor। */
    fun updatePrices(g: GameState) = Economy.updatePrices(g)

    /** চাহিদা-সুখ (Living): খাবার/পানি/ঘর/শিক্ষা/চিকিৎসা/বিনোদন। */
    fun refreshNeeds(g: GameState) = Living.refreshNeeds(g)

    internal fun tradingDay(g:GameState):Pair<Int,Int> {
        updatePrices(g)
        // Food consumption
        val eat = max(1, g.population / 4)
        g.rice = max(0, g.rice - eat)
        // Rice spoils in bulk without a warehouse
        if (g.rice > 150 && g.countBuilt(BuildingType.WAREHOUSE) == 0) {
            g.rice -= 3
            if (g.day % 5 == 0) say(g, "গুদাম না থাকায় কিছু ধান নষ্ট হচ্ছে। গুদাম বানালে ধান নিরাপদ থাকবে।")
        }
        VillageShops.daily(g)
        val beforeSales=g.works.wallet.balance()
        // Market sells surplus at today's prices (warehouse doubles throughput)
        if (g.countBuilt(BuildingType.MARKET) > 0) {
            val cap = (1 + g.countBuilt(BuildingType.WAREHOUSE) +
                g.works.extra(BuildingType.WAREHOUSE)) * (if (Haat.today(g)) 2 else 1) // গুদাম আপগ্রেডে বিক্রি বাড়ে
            var sales = 0
            val staffed = g.workers.any { it.role == WorkerRole.MARKET }
            val riceFloor = if (staffed) Workers.riceReserve(g) else 30
            val keep = if (staffed) 4 else 0
            if (g.rice > riceFloor) { val s = min(g.rice - riceFloor, 12 * cap); g.rice -= s; sales += s * g.ricePrice }
            if (g.veg > keep) { val s = min(g.veg-keep, 10 * cap); g.veg -= s; sales += s * g.vegPrice }
            if (g.mustard > keep) { val s = min(g.mustard-keep, 8 * cap); g.mustard -= s; sales += s * g.mustardPrice }
            val fishFloor=if (g.countBuilt(BuildingType.FISH_MARKET)>0) 4 else keep
            if (g.fishStock > fishFloor) { val s = min(g.fishStock-fishFloor, 6 * cap); g.fishStock -= s; sales += s * g.fishPrice }
            if (g.fruit > keep) { val s = min(g.fruit-keep, 8 * cap); g.fruit -= s; sales += s * Economy.currentPrice(g, Good.FRUIT) }
            g.works.wallet.credit(sales)
            g.economy.businessIncomeMonth += sales // করের ভিত্তি (D)
        }
        val salesIncome=(g.works.wallet.balance()-beforeSales).toInt()
        var farmIncome=0
        // Daily incomes: animals (milk/eggs), tea stall, ghat trade
        val animalIncome = (g.animals.sumOf { if (it.collectedDay == g.dayAbs()-1) 0 else it.kind.dailyIncome } *
            Nature.animalIncomeFactor(g)).roundToInt()
        if (animalIncome > 0) {
            val full = g.countBuilt(BuildingType.MARKET) > 0 || g.countBuilt(BuildingType.TEASTALL) > 0
            farmIncome=if (full) animalIncome else animalIncome / 2
            g.works.wallet.credit(farmIncome)
        }
        val shops = g.countBuilt(BuildingType.GROCERY)
        if (shops > 0) {
            // A lower remote tier must also take effect. Positive bonuses retain
            // their original payment time with other upgrades below.
            val income = shops * g.works.groceryBase() + min(0,g.works.extra(BuildingType.GROCERY))
            g.works.wallet.credit(income)
            g.economy.businessIncomeMonth += income
        }
        if (g.countBuilt(BuildingType.TEASTALL) > 0) {
            val tea = min(60, g.population * 2) + Haat.footfall(g)
            g.works.wallet.credit(tea); g.economy.businessIncomeMonth += tea
        }
        if (g.countBuilt(BuildingType.GHAT) > 0) {
            val ghatIncome = 35 + if (g.economy.boatRepairDays > 0) 20 else 0
            g.works.wallet.credit(ghatIncome); g.economy.businessIncomeMonth += ghatIncome
        }
        return salesIncome to farmIncome
    }

    private fun daily(g: GameState) {
        tradingDay(g)
        // New family arrives if houses and food allow (ghat makes arrival likelier)
        val houses = g.countBuilt(BuildingType.HOUSE)
        val arrivalChance = if (g.countBuilt(BuildingType.GHAT) > 0) 0.8f else 0.6f
        if (houses * 4 + g.works.extra(BuildingType.HOUSE) > g.population && Living.hasRoom(g) &&
            g.rice > 15 && rnd.nextFloat() < arrivalChance) {
            val names = listOf("হাসান","শারমিন","ইমরান","তানিয়া","রফিক","মর্জিনা","কামাল","সুমি","নাজমুল","হালিমা")
            val n = names[rnd.nextInt(names.size)]
            val newcomer = Villager(64.5f, 48.5f, n, rnd.nextInt(360)).apply {
                id = g.nextVillagerId++; age = 22 + rnd.nextInt(25)
                prevX = x; prevY = y
            }
            val fam = Family(g.nextFamilyId++, "$n-এর পরিবার")
            fam.memberIds.add(newcomer.id); newcomer.familyId = fam.id
            g.families.add(fam)
            Land.rescue(g,newcomer)
            g.villagers.add(newcomer)
            g.population = g.villagers.size
            say(g, "নতুন পরিবার এসেছে: $n-এর পরিবার চরে বসতি গড়তে চায়।")
        }
        for (a in g.animals) a.ageDays++
        // Loan interest lands on the 1st of each month; overdue is named.
        if (g.day == 1) for (loan in g.activeLoans()) {
            loan.balance = (loan.balance + loan.balance.toLong() * loan.interestPctPerMonth / 100).coerceIn(0,10_000_000).toInt()
        }
        // মেয়াদ-পেরোনো ঋণের পরিণতি Economy.overdueDaily-তে (সুনাম/মন)
        // B: দিনচক্রের আয়/স্বাস্থ্য/সম্পর্ক/অতিথি/জীবনচক্র; C: গাছ/ভাঙন/পুকুর।
        // events() সবার শেষে, যাতে বর্ষা-সতর্কতা/মেলার খবর চাপা না পড়ে।
        Living.dailyLife(g, rnd)
        Nature.dailyNature(g, rnd)
        // Nature.dailyNature already advances shoreline erosion once.
        val upgradeIncome = g.works.dailyIncome()
        if (upgradeIncome > 0) { g.works.wallet.credit(upgradeIncome); g.economy.businessIncomeMonth += upgradeIncome }
        Economy.dailyEconomy(g, rnd) // D: নৌকা/ঋণ/কর/সাহায্য
        V12.daily(g) // v1.2: নতুন ফসলের দর/বিক্রি, খালের পলি, ব্যাংক, সোলার, নৌকা
        g.life.daily() // GPT sim: প্রকল্প/দুর্যোগ/দক্ষতা/সরবরাহ/বাণিজ্য
        refreshNeeds(g)
        checkAchievements(g)
        events(g)
    }

    private fun assignJobs(g: GameState) = Living.assignJobs(g)

    private fun events(g: GameState) {
        // Flood warning before monsoon
        if (g.month == 1 && g.day == 20) {
            say(g, "বর্ষা আসছে! আষাঢ়ে পানি বাড়বে — নিচু জমিতে বাঁধ দিলে ফসল বাঁচবে।")
        }
        // Village fair in বৈশাখ and পৌষ
        if ((g.month == 0 || g.month == 8) && g.day == 15 && g.countBuilt(BuildingType.MARKET) > 0) {
            val income = 200 + g.population * 5
            g.works.wallet.credit(income); g.economy.businessIncomeMonth += income
            if (g.dialogue == null) {
                g.dialogue = "আজ গ্রামে মেলা! হাটে ভিড়, নাগরদোলা আর জিলাপির গন্ধ। মেলা থেকে ${bnDigits(income)} টাকা আয় হয়েছে।"
                g.dialogueWho = "মেলা"; g.dialogueKind = 0
            } else say(g, "আজ গ্রামে মেলা! আয় ${bnDigits(income)} টাকা।")
        }
        // অতিথি এখন Living.guestDaily-তে: নৌকায় এসে থাকে, খায়, উপহার দেয়।
    }

    private fun onBuildingDone(g: GameState, b: Building) {
        val label = L10n.buildingLabel(g,b.type)
        say(g, if (L10n.isEn(g)) "$label completed." else "$label তৈরি হয়ে গেছে।")
        gainXpSay(g, 14)
        g.stats.buildingsBuilt++
        if (b.type == BuildingType.EMBANK) g.terrainDirty = true
        if (b.type == BuildingType.HOUSE) g.population = g.villagers.size
        g.works.completed(b) // v1.1: register tier/age for upgrades
        Living.assignHomes(g); Living.assignJobs(g); refreshNeeds(g)
    }

    fun say(g: GameState, msg: String) { g.message = msg; g.messageTime = 4.5f }

    private fun checkQuest(g: GameState) {
        if (g.questIndex < Story.quests.size && Story.questDone(g, g.questIndex)) {
            if (g.story.nextCompletion < 0) g.story.nextCompletion = g.questIndex
            g.questIndex++
            g.works.wallet.earnTokens(g.config.questTokenReward)
            g.works.wallet.credit(150)
            gainXpSay(g, 110)
        }
        val index = g.story.nextCompletion
        if (index >= 0 && g.dialogue == null) {
            g.dialogue = Official.questDone(g, index)
            g.dialogueWho = Official.questWho(g, index)
            g.dialogueKind = 1
            g.story.nextCompletion = if (index + 1 < g.questIndex) index + 1 else -1
        }
    }

    fun nearWater(g: GameState, x: Int, y: Int): Boolean {
        for (dy in -2..2) for (dx in -2..2) {
            val t = g.tile(x + dx, y + dy) ?: continue
            if (t.type == TileType.POND || t.type == TileType.WATER) return true
        }
        return false
    }

    fun walkable(g: GameState, x: Int, y: Int) = Land.walkable(g,g.tile(x,y))

    fun findPath(g: GameState, sx: Int, sy: Int, tx: Int, ty: Int) = g.routes.path(sx,sy,tx,ty)

    /**
     * B: দিনচক্র অনুযায়ী চলাচল। কার্যকলাপ বদলালেই নতুন গন্তব্যে পথ;
     * পৌঁছে অপেক্ষা/আড্ডায় ঘোরাঘুরি। গতি: সুখ, বয়স, অসুস্থতা, কাদা,
     * বন্যার পানি — সব মিলিয়ে। বৃষ্টিতে ছাতা (renderer দেখায়)।
     */
    private fun updateVillagers(g: GameState, dt: Float) {
        for (v in g.villagers) {
            if (!Land.rescue(g,v)) continue
            if (!v.speed.isFinite() || v.speed <= 0f) v.speed = 1f
            val scheduled = Living.scheduleActivity(g, v)
            if (VillageScenes.advance(g,v,scheduled,dt)) continue
            val homeActs = scheduled == Activity.SLEEP || scheduled == Activity.SHELTER ||
                scheduled == Activity.EAT || scheduled == Activity.HOME || scheduled == Activity.REST
            if (!homeActs) v.reliefHome = null
            val home = if (homeActs) V12.shelterTile(g,v) else null
            if (v.activityKey != scheduled.name || home != null &&
                (home.first != v.destX || home.second != v.destY)) {
                v.activityKey = scheduled.name
                val dest = home ?: Living.destinationFor(g,v,scheduled)
                v.destX = dest?.first ?: -1; v.destY = dest?.second ?: -1
                v.path.clear()
                if (dest != null) {
                    val sx = v.x.toInt(); val sy = v.y.toInt()
                    v.path = if (homeActs) V12.pathHome(g,sx,sy,dest.first,dest.second)
                        else findPath(g,sx,sy,dest.first,dest.second)
                    if (homeActs && v.path.isEmpty() && !V12.atShelter(g,v)) {
                        v.reliefHome = V12.reachableShelter(g,v)
                        v.reliefHome?.let { (x,y) ->
                            v.destX = x; v.destY = y; v.path = V12.pathHome(g,sx,sy,x,y)
                        }
                    }
                }
                v.wait = min(v.wait, .4f)
            }
            v.activity = if (homeActs && !V12.atShelter(g,v)) Activity.RETURN_HOME else scheduled
            v.umbrella = g.weather.rainIntensity > .25f && v.age >= 6 && !V12.insideHome(g,v)
            movePerson(g, v, dt, isGuest = false)
        }
    }

    private val guestKeys = Array(13) { "guest-$it" }
    private fun updateGuests(g: GameState, dt: Float) {
        if (g.dayAbs()%7==0) Haat.arrivals(g)
        val h = Living.routineHour(g)
        val hBlock = (h / 2f).toInt()
        val guestNight = h >= 21.5f || h < 6.5f
        for (i in g.guests.lastIndex downTo 0) {
            val guest = g.guests[i]
            if (!Land.rescue(g,guest)) continue
            if (guest.haatSlot>=0) { Haat.move(g,guest,dt); continue }
            val key = if (guestNight) { if (guest.leaving) "leave" else "sleep" }
                else if (guest.leaving) "depart" else guestKeys[hBlock]
            if (key != guest.activityKey) {
                guest.activityKey = key
                val dest = Living.guestDestination(g, guest)
                if (dest != null) {
                    guest.destX = dest.first; guest.destY = dest.second
                    val db = g.buildingAt(dest.first, dest.second)
                    guest.path = if (db != null && (db.type == BuildingType.HOUSE ||
                            db.type == BuildingType.TENT))
                        V12.pathHome(g, guest.x.toInt(), guest.y.toInt(),
                            dest.first, dest.second)
                    else findPath(g, guest.x.toInt(), guest.y.toInt(),
                        dest.first, dest.second)
                }
            }
            movePerson(g, guest, dt, isGuest = true)
            // ঘাটে পৌঁছে বিদায়
            if (guest.leaving && guest.path.isEmpty() && guest.wait <= 0f) {
                val dx = guest.x - (guest.destX + 0.5f)
                val dy = guest.y - (guest.destY + 0.5f)
                if (dx * dx + dy * dy < 2.6f) Living.guestDepart(g, guest, rnd)
                else {
                    // পথ আটকে গেলে অতিথি চিরদিন আটকে থাকবে না: আবার পথ
                    // খোঁজা, তাও না হলে নৌকা এসে নিয়ে যায়।
                    val dest = Living.guestDestination(g, guest)
                    val retry = if (dest != null) findPath(g, guest.x.toInt(),
                        guest.y.toInt(), dest.first, dest.second) else mutableListOf()
                    if (retry.isEmpty()) Living.guestDepart(g, guest, rnd)
                    else guest.path = retry
                }
            }
        }
    }

    /** একজনের হাঁটা: পথ ধরে, ভিড় এড়িয়ে, মাটির অবস্থা অনুযায়ী গতিতে। */
    private fun movePerson(g: GameState, v: Villager, dt: Float, isGuest: Boolean) {
        if (v.wait > 0) { v.wait -= dt; return }
        if (v.path.isEmpty()) {
            // পৌঁছেছে: কার্যকলাপ অনুযায়ী অপেক্ষা; আড্ডা/কাজ/খেলায় মাঝে
            // মাঝে আশপাশে সরে যায় (জীবন্ত ভাব, কিন্তু পথ খোঁজা সীমিত)।
            val act = if (isGuest) Activity.SOCIAL else v.activity
            v.wait = when (act) {
                Activity.RETURN_HOME -> 0.2f
                Activity.SLEEP -> 6f + rnd.nextFloat() * 6f
                Activity.WORK, Activity.SCHOOL, Activity.PRAY -> 3f + rnd.nextFloat() * 5f
                Activity.SOCIAL, Activity.PLAY, Activity.MARKET -> 2f + rnd.nextFloat() * 4f
                else -> 3f + rnd.nextFloat() * 5f
            }
            if (!isGuest && (act==Activity.SOCIAL || act==Activity.PLAY || act==Activity.MARKET || act==Activity.WORK) && rnd.nextFloat() < 0.45f &&
                v.destX >= 0) {
                val near = Living.walkableNear(g,
                    v.destX + rnd.nextInt(-2, 3), v.destY + rnd.nextInt(-2, 3),
                    v.id + rnd.nextInt(97))
                if (near != null && (near.first != v.x.toInt() || near.second != v.y.toInt()))
                    v.path = findPath(g, v.x.toInt(), v.y.toInt(), near.first, near.second)
            }
            return
        }
        followPath(g,v,dt)
    }

    internal fun followPath(g: GameState, v: Villager, dt: Float) {
        val (nx, ny) = v.path.first()
        val tx = nx + 0.5f; val ty = ny + 0.5f
        var dx = tx - v.x; var dy = ty - v.y
        val sx = v.x.toInt(); val sy = v.y.toInt()
        if (abs(nx-sx)+abs(ny-sy)>1 || !Land.safe(g,g.tile(nx,ny)) ||
            !walkable(g,nx,ny) && !(v.path.size==1 && V12.homeAt(g,nx,ny))) {
            v.path.clear(); v.activityKey = ""; return
        }
        // Do not let repulsion cancel the final approach to a shared waypoint.
        val distance = hypot(dx,dy)
        if (distance > .32f) for (i in g.villagers.indices) {
            val o = g.villagers[i]
            if (o === v) continue
            val ox = v.x - o.x; val oy = v.y - o.y
            val d2 = ox * ox + oy * oy
            if (d2 in 0.0001f..0.09f) { dx += ox * 0.6f; dy += oy * 0.6f }
        }
        val len = sqrt(dx * dx + dy * dy)
        if (len < 0.08f) { v.x = tx; v.y = ty; v.path.removeAt(0) }
        else {
            var ground = Nature.walkSpeedFactor(g.tile(v.x.toInt(), v.y.toInt()))
            val curTile = g.tile(v.x.toInt(), v.y.toInt())
            if (curTile != null && curTile.type == TileType.ROAD)
                ground *= 1f + (g.works.roadLevel(curTile) - 1) * 0.05f // রাস্তা আপগ্রেড
            if (g.economy.roadBoostDays > 0) ground = max(ground, 0.92f) // মেরামত রাস্তা
            val sp = v.speed * Living.speedFactor(v) * ground * dt
            val x = v.x + dx / len * min(sp,len); val y = v.y + dy / len * min(sp,len)
            // Repulsion can steer sideways, even past a bank on a long frame.
            // Restrict the whole segment to the two adjacent, validated tiles.
            if (x >= .5f && x <= GameState.W-.5f && y >= .5f && y <= GameState.H-.5f &&
                x.toInt() in min(sx,nx)..max(sx,nx) && y.toInt() in min(sy,ny)..max(sy,ny)) {
                v.x = x; v.y = y
            } else {
                val fraction = min(1f,sp/distance)
                v.x += (tx-v.x)*fraction; v.y += (ty-v.y)*fraction
            }
        }
    }

    private fun bnDigits(n: Int): String = bn(n)

    internal fun cropYield(g: GameState,t: Tile): Int {
        val crop = g.v12.tileCrop[V12.idx(t.x,t.y)]
        var amt = ((crop?.yieldAmt ?: t.cropKind.yieldAmt) * g.mapDef().yieldBonus).toInt().coerceAtLeast(1)
        val nearby = nearWater(g,t.x,t.y)
        if (V12.canalIrrigated(g,t) || crop == null && (nearby || nearBuilding(g,t.x,t.y,BuildingType.TUBEWELL,3)))
            amt = amt * 13 / 10
        else if (nearby) amt = amt * 11 / 10
        if (t.fertility > .75f) amt = amt * 6 / 5
        val rate=crop?.seasonFactor(g.month) ?: seasonFactor(g.month,t.cropKind)
        return (amt*Seeds.multiplier(rate)).roundToInt().coerceAtLeast(1)
    }

    private fun fishYield(g: GameState) = (5f + 4f * g.pondLevel).roundToInt().coerceIn(4,12) +
        if (g.economy.netUses > 0) 4 else 0

    internal fun harvestStorageError(g: GameState,t: Tile): String? {
        val fish = t.type == TileType.POND
        val crop = g.v12.tileCrop[V12.idx(t.x,t.y)]
        val stock = when {
            fish -> g.fishStock
            crop != null -> g.v12.stock(crop)
            else -> Economy.stockOf(g,Good.valueOf(t.cropKind.name))
        }
        val needed = if (fish) fishYield(g) else cropYield(g,t)
        if (stock <= 1_000_000-needed) return null
        return if (L10n.isEn(g)) "Make room for $needed units first." else "আগে গুদামে "+bn(needed)+" একক জায়গা খালি করুন।"
    }

    private fun harvest(g: GameState, t: Tile, x: Int, y: Int): String {
        g.v12.tileCrop[V12.idx(x, y)]?.let { return V12.harvestV12(g, t, it) }
        harvestStorageError(g,t)?.let { return it }
        val kind = t.cropKind
        val amt = cropYield(g,t)
        gainXpSay(g, 6)
        when (kind) {
            CropKind.RICE -> g.rice += amt
            CropKind.VEG -> g.veg += amt
            CropKind.MUSTARD -> g.mustard += amt
        }
        g.harvested++; t.crop = -1f
        val unit = if (kind == CropKind.RICE) "মণ" else "ঝুড়ি"
        val sellHint = if (kind != CropKind.RICE && g.countBuilt(BuildingType.MARKET) == 0)
            " বাজার থাকলে এগুলো বিক্রি হয়ে টাকা আসত।" else ""
        return "${kind.label} তোলা হয়েছে: +${bnDigits(amt)} $unit।$sellHint"
    }

    private fun unripeMsg(g: GameState, t: Tile): String {
        val label = g.v12.tileCrop[V12.idx(t.x, t.y)]?.bn ?: t.cropKind.label
        return "$label এখনো পাকেনি — ${bnDigits(growthPercent(t.crop))}% হয়েছে। " +
            "পাকলে কাটার টুলে জমি চিহ্নিত করে 🔨 চাপুন।"
    }

    private fun sow(g: GameState, t: Tile, kind: CropKind): String {
        if (V12.idx(t.x,t.y) in g.v12.canals) return "খালের ওপর বীজ বোনা যাবে না।"
        if (t.type != TileType.FARM) return "আগে জমি তৈরি করো (জমি টুল দিয়ে ঘাসজমিতে ছোঁও)।"
        if (t.crop >= 0f) return "এখানে ${g.v12.tileCrop[V12.idx(t.x, t.y)]?.bn ?: t.cropKind.label} আছে (${bnDigits(growthPercent(t.crop))}%)। ফসল তুলে তারপর বীজ বোনো।"
        if (t.flooded) return "পানি নামলে বীজ বুনুন।"
        if (Economy.consumeSeedPack(g, kind)) {
            FieldCare.sow(t); t.cropKind = kind; g.v12.tileCrop.remove(V12.idx(t.x, t.y))
            return "${kind.label} বীজ বোনা হয়েছে (মজুদের প্যাক থেকে, টাকা লাগেনি)।"
        }
        val seedCost = g.config.seedCost(kind.seedCost)
        if (g.taka < seedCost) return "টাকা কম: ${kind.label} বীজ কিনতে ${bnDigits(seedCost)} টাকা লাগবে, আছে ${bnDigits(g.taka)} টাকা। দোকান থেকে বীজের প্যাক কিনলে সস্তা পড়ে।"
        g.taka -= seedCost; FieldCare.sow(t); t.cropKind = kind
        g.v12.tileCrop.remove(V12.idx(t.x, t.y))
        return "${kind.label} বীজ বোনা হয়েছে।"
    }

    private fun stockFish(g: GameState, t: Tile): String {
        if (t.type != TileType.POND) return "পোনা শুধু পুকুরে ছাড়া যাবে। পুকুরের পানিতে ছোঁও।"
        if (t.fish >= 1f) return harvestFish(g, t)
        if (t.fish >= 0f) return "মাছ বড় হচ্ছে — ${bnDigits(growthPercent(t.fish))}% হয়েছে। বড় হলে মাছ ধরার টুলে পুকুর চিহ্নিত করে 🔨 চাপুন।"
        if (g.taka < 60) return "টাকা কম: পোনা কিনতে ৬০ টাকা লাগবে, আছে ${bnDigits(g.taka)} টাকা।"
        g.taka -= 60; t.fish = 0f
        return "পুকুরে পোনা ছাড়া হয়েছে। মাছ বড় হতে সময় লাগবে।"
    }

    private fun harvestFish(g: GameState, t: Tile): String {
        // পুকুরের পানি অনুযায়ী মাছের পরিমাণ (স্বাভাবিক মাত্রায় ৮ ঝুড়ি)
        harvestStorageError(g,t)?.let { return it }
        val amt = fishYield(g)
        if (g.economy.netUses > 0) {
            g.economy.netUses--
            if (g.economy.netUses%12==0) g.economy.addStock(ShopItem.NET,-1)
        } // জালে বেশি মাছ
        g.fishStock += amt; g.fishHarvested++; t.fish = -1f
        val hint = if (g.countBuilt(BuildingType.MARKET) == 0) " বাজার থাকলে মাছ বিক্রি হয়ে টাকা আসত।" else ""
        return "মাছ ধরা হয়েছে: +${bnDigits(amt)} ঝুড়ি মাছ।$hint"
    }

    // ---- level / promo / maps ----
    fun gainXpSay(g: GameState, amount: Int) {
        val newLevel = g.gainXp(amount)
        if (newLevel > 0) {
            say(g, "লেভেল বেড়েছে! এখন লেভেল ${bnDigits(newLevel)} — সাহায্য পর্দার ম্যাপ তালিকায় নতুন ম্যাপ খুলতে পারে।")
            Engine.festivalBurst(g, 64.5f, 46f, 48)
        }
    }

    data class PromoResult(val success: Boolean, val message: String, val taka: Int = 0)

    /** SABBIR74 +9999 taka, SABBIR +2222 tokens and SABBIR24 +2000 wood are
     *  unlimited; the 8 old codes stay once-ever. Case-insensitive.
     *  VillageWallet keeps overflow taka in a reserve so Int never wraps. */
    fun redeemPromo(g: GameState, raw: String): PromoResult =
        g.works.wallet.redeem(raw)

    data class MapResult(val success: Boolean, val message: String)

    /**
     * Buy a map with taka if the level allows. The new village is created
     * fresh (its own families/quests) and parked in otherVillages; the
     * current village is untouched. Buying does not auto-switch.
     */
    fun buyMap(g: GameState, mapId: String): MapResult {
        val def = Maps.CATALOG.firstOrNull { it.id == mapId }
            ?: return MapResult(false, "এই ম্যাপটা পাওয়া যাচ্ছে না।")
        if (mapId in g.ownedMaps) return MapResult(false, "${def.name} আগেই তোমার আছে — তালিকা থেকে সেখানে যাও।")
        if (g.level < def.requiredLevel)
            return MapResult(false, "${def.name} কিনতে লেভেল ${bnDigits(def.requiredLevel)} লাগবে, তুমি এখন লেভেল ${bnDigits(g.level)}। ঘর-ফসল-লক্ষ্যে এগোলেই লেভেল বাড়বে।")
        if (g.taka < def.price)
            return MapResult(false, "টাকা কম: ${def.name} কিনতে ${bnDigits(def.price)} টাকা লাগবে, আছে ${bnDigits(g.taka)} টাকা।")
        g.taka -= def.price
        g.ownedMaps.add(mapId)
        val village = GameState().apply { applyConfig(g.config) }
        village.mapId = mapId
        village.charName = def.name; village.playerName = g.playerName
        village.generate()
        village.settings.language = g.settings.language
        village.dialogue = if (L10n.isEn(g)) "Welcome to " + L10n.mapName(g,def) + ". " + L10n.mapDesc(g,def) + " Your previous village is safe." else "নতুন জায়গা: ${def.name}। ${def.desc} এখানেও তাঁবু থেকে শুরু — আগের গ্রামটা যেমন ছিল তেমনই আছে।"
        village.dialogueWho = if (L10n.isEn(g)) "Old Rahim" else "বুড়ো রহিম"; village.dialogueKind = 0
        g.otherVillages[mapId] = village
        return MapResult(true, if (L10n.isEn(g)) L10n.mapName(g,def) + " purchased. Select it to travel." else "${def.name} কেনা হয়েছে! ম্যাপ তালিকা থেকে সেখানে যেতে পারবে।")
    }

    /**
     * Switch the active village. Player meta (level/xp/promo/owned maps)
     * and the village registry move with the player; each village keeps
     * its own buildings, people, money and quests. Returns the village
     * to play now, or null with [lastMapError] set.
     */
    var lastMapError: String = ""
    fun switchMap(g: GameState, mapId: String): GameState? {
        if (mapId == g.mapId) { lastMapError = "তুমি এখন ${g.mapDef().name}-এই আছো।"; return null }
        if (mapId !in g.ownedMaps) {
            lastMapError = "${Maps.byId(mapId).name} এখনো কেনা হয়নি। আগে কিনতে হবে।"
            return null
        }
        if (mapId in g.brokenVillages) {
            // Audit blocker 3: never replace a broken village with a
            // fresh one silently — its raw data is preserved in the save.
            lastMapError = "${Maps.byId(mapId).name}-এর গ্রামের তথ্য পড়া যাচ্ছে না। " +
                "তথ্য মুছে ফেলা হয়নি, সেভে সংরক্ষিত আছে — তাই সেখানে নতুন গ্রাম বসানো হয়নি।"
            return null
        }
        val target = g.otherVillages[mapId] ?: run {
            // Owned but never created (e.g. restored meta): create fresh.
            val v = GameState(); v.mapId = mapId
            v.charName = Maps.byId(mapId).name; v.playerName = g.playerName
            v.generate(); v
        }
        // Park current village, carry meta + registry to the target.
        val registry = g.otherVillages
        registry[g.mapId] = g
        registry.remove(mapId)
        target.otherVillages.clear(); target.otherVillages.putAll(registry)
        target.brokenVillages.clear(); target.brokenVillages.putAll(g.brokenVillages)
        target.level = g.level; target.xp = g.xp
        target.usedPromoCodes.clear(); target.usedPromoCodes.addAll(g.usedPromoCodes)
        target.ownedMaps.clear(); target.ownedMaps.addAll(g.ownedMaps)
        target.playerName = g.playerName
        target.applyConfig(g.config)
        // v1.1 meta carries across maps: tokens, fold state, language.
        target.works.wallet.copyTokensFrom(g.works.wallet)
        target.works.panels.restore(g.works.panels.mask)
        StoryArc.changeLanguage(target,g.settings.language)
        target.settings.soundOn = g.settings.soundOn
        target.settings.ambientOn = g.settings.ambientOn
        target.settings.particleQuality = g.settings.particleQuality
        target.settings.sfxVolume = g.settings.sfxVolume
        target.settings.ambientVolume = g.settings.ambientVolume
        target.settings.vibrationOn = g.settings.vibrationOn
        target.settings.showWeatherHud = g.settings.showWeatherHud
        target.settings.fontScale = g.settings.fontScale
        target.settings.avatarId = g.settings.avatarId
        target.settings.tutorialDone = g.settings.tutorialDone
        target.settings.tutorialStep = g.settings.tutorialStep
        target.settings.dailyLastClaimDay = g.settings.dailyLastClaimDay
        target.settings.dailyStreak = g.settings.dailyStreak
        target.settings.dailyTotalClaims = g.settings.dailyTotalClaims
        g.otherVillages.clear()
        lastMapError = ""
        return target
    }

    // ---- loans (v4 space; UI in a later part, logic ready + tested) ----
    /** Take a loan: cash in hand now, balance + monthly interest later. */
    fun takeLoan(g: GameState, lender: String, amount: Int, months: Int = 3,
                 interestPctPerMonth: Int = 10): Loan? {
        if (amount <= 0 || amount > 1_000_000) return null
        val dueTotal = g.month + months.coerceIn(1, 24)
        val loan = Loan(g.nextLoanId++, cleanName(lender, 40).ifEmpty { "মহাজন" }, amount, amount).apply {
            this.interestPctPerMonth = interestPctPerMonth.coerceIn(0, 100)
            takenYear = g.year; takenMonth = g.month; takenDay = g.day
            dueYear = g.year + dueTotal / 12; dueMonth = dueTotal % 12; dueDay = g.day
        }
        g.loans.add(loan); g.works.wallet.credit(amount)
        return loan
    }

    /** Repay up to [amount]; returns taka actually paid (0 if none). */
    fun repayLoan(g: GameState, loanId: Int, amount: Int): Int {
        val loan = g.loans.firstOrNull { it.id == loanId && it.active } ?: return 0
        val pay = minOf(amount, loan.balance, g.taka).coerceAtLeast(0)
        if (pay <= 0) return 0
        g.taka -= pay; loan.balance -= pay
        if (loan.balance <= 0) { loan.balance = 0; loan.active = false }
        return pay
    }

    /** Silent achievement checks (sparkle burst, no toast spam). */
    fun checkAchievements(g: GameState) {
        fun unlock(id: String) {
            if (g.unlockAchievement(id)) Engine.festivalBurst(g, 64.5f, 46f, 36)
        }
        if (g.countBuilt(BuildingType.HOUSE) >= 1) unlock("first_house")
        if (g.harvested >= 1) unlock("first_harvest")
        if (g.countBuilt(BuildingType.MARKET) >= 1) unlock("market_open")
        if (g.countBuilt(BuildingType.SCHOOL) >= 1 &&
            g.countBuilt(BuildingType.MOSQUE) >= 1) unlock("school_mosque")
        if (g.population >= 20) unlock("pop_20")
        if (g.fishHarvested >= 1) unlock("fish_first")
        if (g.countBuilt(BuildingType.BARN) >= 1) unlock("barn_first")
        if (g.countBuilt(BuildingType.EMBANK) >= 1) unlock("embank_first")
        if (g.countBuilt(BuildingType.GHAT) >= 1) unlock("ghat_first")
        if (g.countBuilt(BuildingType.CLINIC) >= 1) unlock("clinic_first")
        if (g.taka >= 5000) unlock("rich_5000")
        if (g.month == 4 && g.day == 1) unlock("monsoon_survive")
        if (g.questIndex >= Story.quests.size) unlock("sonar_gram")
        g.achievement("pop_20")?.progress = g.population
        g.achievement("rich_5000")?.progress = g.taka
    }

    // ---- player actions ----
    // UX rule: no silent failure. Every tap either does the obvious next
    // action (SELECT) or explains in Bengali why not and what to do instead.
    fun applyTool(g: GameState, tool: Tool, x: Int, y: Int): String? {
        val t = g.tile(x, y) ?: return "মানচিত্রের বাইরে ছুঁয়েছ। চরের ভেতরে ছোঁও।"
        if (g.works.at(t) != null && tool in listOf(Tool.ROAD,Tool.FARM,Tool.PLANT_TREE))
            return "আগে সরঞ্জাম সরান।"
        when (tool) {
            Tool.SELECT -> return selectTap(g, t, x, y)
            Tool.HOUSE, Tool.MARKET, Tool.SCHOOL, Tool.MOSQUE, Tool.BARN,
            Tool.TUBEWELL, Tool.WAREHOUSE, Tool.TEASTALL, Tool.GHAT, Tool.EMBANK,
            Tool.CLINIC ->
                return placeBuilding(g, BuildingType.valueOf(tool.name), t, x, y)
            Tool.ROAD -> {
                if (V12.idx(x, y) in g.v12.canals) return "খালের ওপর রাস্তা নয়। ভাঙা টুলে খাল তুলে তারপর রাস্তা করুন।"
                if (t.type == TileType.WATER) return "নদীতে রাস্তা হবে না। কিনারে ঘাট বানালে নৌকা ভিড়বে।"
                if (t.type == TileType.POND) return "পুকুরে রাস্তা হবে না।"
                if (t.type == TileType.ROAD) return "এখানে আগেই রাস্তা আছে।"
                if (t.type == TileType.FARM) return if (t.crop >= 0f)
                    "জমিতে ${t.cropKind.label} আছে — রাস্তা করলে ফসল নষ্ট হবে। আগে ফসল তোলো, নয়তো ভাঙা টুলে জমি খালি করো।"
                    else "এটা তৈরি জমি। রাস্তা চাইলে আগে ভাঙা টুলে জমি খালি করো।"
                if (g.buildingAt(x, y) != null) return "ভবনের ওপর রাস্তা নয়। পাশের খালি জায়গায় ছোঁও।"
                if (t.tree) return "এখানে গাছ আছে। আগে ভাঙা টুলে গাছ কেটে কাঠ নাও, তারপর রাস্তা করো।"
                if (g.taka < 10) return "টাকা কম: রাস্তা করতে ১০ টাকা লাগবে, আছে ${bnDigits(g.taka)} টাকা।"
                g.taka -= 10; t.type = TileType.ROAD; t.crop = -1f
                return null // visible success; toast on every road tile would spam
            }
            Tool.FARM -> {
                if (V12.idx(x, y) in g.v12.canals) return "খালের জায়গায় জমি নয় — খালের পাশের জমিতেই সেচ পৌঁছায়।"
                if (t.type == TileType.WATER) return "নদীতে জমি হবে না। ডাঙায় ঘাস বা উর্বর মাটিতে ছোঁও।"
                if (t.type == TileType.POND) return "পুকুরে জমি নয় — পুকুরে পোনা ছাড়লে মাছ হবে।"
                if (t.type == TileType.ROAD) return "রাস্তার ওপর জমি নয়। পাশের ঘাসজমিতে ছোঁও।"
                if (t.type == TileType.FARM) return if (t.crop >= 0f)
                    "এখানে আগেই জমি আছে, ${t.cropKind.label} বড় হচ্ছে (${bnDigits(growthPercent(t.crop))}%)।"
                    else "জমি তৈরি আছে। বীজ বেছে জমি চিহ্নিত করে 🔨 চাপুন।"
                if (g.buildingAt(x, y) != null) return "ভবনের জায়গায় জমি নয়। খালি ঘাসজমিতে ছোঁও।"
                if (t.tree) return "এখানে গাছ আছে। আগে ভাঙা টুলে গাছ কেটে কাঠ নাও।"
                if (g.taka < 30) return "টাকা কম: জমি তৈরি করতে ৩০ টাকা লাগবে, আছে ${bnDigits(g.taka)} টাকা।"
                g.taka -= 30; t.type = TileType.FARM; t.crop = -1f
                return "জমি তৈরি। এবার বীজ বেছে জমি চিহ্নিত করে 🔨 চাপুন।"
            }
            Tool.SEED -> return sow(g, t, CropKind.RICE)
            Tool.VEG -> return sow(g, t, CropKind.VEG)
            Tool.MUSTARD -> return sow(g, t, CropKind.MUSTARD)
            Tool.POND_FISH -> return stockFish(g, t)
            Tool.PLANT_TREE -> return plantTree(g, t, x, y)
            Tool.HARVEST -> {
                if (t.type == TileType.POND) return if (t.fish >= 1f) harvestFish(g,t) else "বড় মাছ নেই। পোনা ছাড়তে পোনা টুল নিন।"
                if (t.type != TileType.FARM) return "এখানে ফসল নেই। সোনালি জ্বলজ্বলে জমিতে ছোঁও।"
                if (t.crop < 0f) return "জমি খালি। বীজ বেছে জমি চিহ্নিত করে 🔨 চাপুন।"
                if (t.crop < 1f) return unripeMsg(g, t)
                return harvest(g, t, x, y)
            }
            Tool.DEMOLISH -> {
                if (V12.removeCanal(g, x, y))
                    return "খাল তুলে ফেলা হয়েছে। আবার কাটলে পলি সাফ অবস্থা থেকে শুরু হবে।"
                val b = g.buildingAt(x, y)
                if (!canStoreSalvage(g,t,b)) return "মজুতে কাঠ বা ফল রাখার জায়গা নেই।"
                if (b != null) {
                    if (b.type == BuildingType.TENT) return "তাঁবু ভাঙা যাবে না, মানুষ থাকে। ঘর বানালে তাঁবু এমনিতেই কম গুরুত্বপূর্ণ হবে।"
                    g.buildings.remove(b); g.works.clearSite(g.tiles[b.y][b.x]); g.wood += b.type.wood / 2
                    if (b.type == BuildingType.EMBANK) g.terrainDirty = true
                    if (b.type==BuildingType.MARKET || b.type==BuildingType.GHAT) g.canalBoat.checkRoute(g)
                    Living.assignHomes(g); Living.assignJobs(g)
                    if (b.type == BuildingType.BARN) {
                        val gone = g.animals.count { it.homeX == b.x && it.homeY == b.y }
                        g.animals.removeAll { it.homeX == b.x && it.homeY == b.y }
                        return "গোয়াল ভেঙে ফেলা হয়েছে${if (gone > 0) ", ${bnDigits(gone)}টি পশু ছাড়া পেয়ে চলে গেছে" else ""}। কিছু কাঠ ফেরত পেয়েছ।"
                    }
                    return "${b.type.label} ভেঙে ফেলা হয়েছে, কিছু কাঠ ফেরত পেয়েছ।"
                }
                if (t.tree) {
                    val speciesName = g.v12.tileTree[V12.idx(x, y)]?.bn
                    val (woodAmt, fruitAmt) = V12.treeCutYield(g, t)
                    g.v12.tileTree.remove(V12.idx(x,y))
                    t.tree = false; t.treeGrowth = 0f; t.fruit = 0f
                    g.wood += woodAmt; g.fruit += fruitAmt; g.stats.treesCut++
                    return "${speciesName ?: "গাছ"} কেটে ${bnDigits(woodAmt)} কাঠ পেয়েছ" +
                        if (fruitAmt > 0) ", সঙ্গে ${bnDigits(fruitAmt)} ফল।" else "।"
                }
                if (t.type == TileType.ROAD || t.type == TileType.FARM) {
                    val hadCrop = t.type == TileType.FARM && t.crop >= 0f
                    g.works.clearSite(t)
                    t.type = TileType.GRASS; t.crop = -1f
                    g.v12.tileCrop.remove(V12.idx(x, y))
                    return if (hadCrop) "জমি খালি করা হয়েছে — ফসলটা নষ্ট হয়ে গেল।" else "জায়গা খালি করা হয়েছে।"
                }
                if (t.type == TileType.POND) return "পুকুর ভাঙা যাবে না। মাছ থাকলে ধরে নাও।"
                if (t.type == TileType.WATER) return "নদী ভাঙা যাবে না!"
                return "এখানে ভাঙার কিছু নেই। ভবন, গাছ, রাস্তা, জমি বা খালে ছোঁও।"
            }
        }
    }

    /** চারা রোপণ: খালি ঘাস/উর্বর/বালু জমিতে, ১৫ টাকা। */
    private fun plantTree(g: GameState, t: Tile, x: Int, y: Int): String {
        if (t.type == TileType.WATER) return "নদীতে চারা হবে না। ডাঙায় ছোঁও।"
        if (t.type == TileType.POND) return "পুকুরে চারা নয়। পাড়ের ঘাসজমিতে লাগাও।"
        if (t.type == TileType.ROAD) return "রাস্তার ওপর চারা নয়। পাশের খালি জায়গায় লাগাও।"
        if (t.type == TileType.FARM) return "জমিতে চারা নয়, ফসল হবে। খালি ঘাসজমিতে লাগাও।"
        if (t.tree) return "এখানে আগেই গাছ আছে (${Nature.treeStageLabel(t)})।"
        if (g.buildingAt(x, y) != null) return "ভবনের জায়গায় চারা নয়। খালি জায়গায় লাগাও।"
        if (V12.idx(x, y) in g.v12.canals) return "খালের ওপর চারা নয় — পাড়ে লাগালে মাটি ধরবে।"
        if (t.flooded) return "পানি জমে আছে — পানি নামলে চারা লাগাও, নইলে পচে যাবে।"
        if (g.taka < 15) return "টাকা কম: চারা কিনতে ১৫ টাকা লাগবে, আছে ${bnDigits(g.taka)} টাকা।"
        g.taka -= 15
        t.tree = true; t.treeGrowth = 0.08f; t.fruit = 0f
        g.v12.tileTree.remove(V12.idx(x, y))
        t.treeSeed = (x * 131 + y * 57 + g.day * 7) % 10000
        g.stats.treesPlanted++
        g.unlockAchievement("plant_tree")
        return L10n.tr(g, "plant_tree")
    }

    private fun placeBuilding(g: GameState, type: BuildingType, t: Tile, x: Int, y: Int): String {
        if (V12.idx(x, y) in g.v12.canals) return "খালের ওপর ${type.label} নয়। ভাঙা টুলে খাল তুলুন বা পাশে বানান।"
        if (type == BuildingType.BANK && g.level < 2)
            return "ব্যাংক বানাতে গ্রামের লেভেল ২ লাগবে, এখন লেভেল ${bnDigits(g.level)}।"
        if (type == BuildingType.SOLARPLANT && g.level < 3)
            return "সোলার প্যানেল বসাতে গ্রামের লেভেল ৩ লাগবে, এখন লেভেল ${bnDigits(g.level)}।"
        if (t.type == TileType.WATER) return "নদীতে ${type.label} বানানো যাবে না। ডাঙায় ছোঁও।"
        if (t.type == TileType.POND) return "পুকুরে ${type.label} নয়। পুকুরে পোনা ছাড়লে মাছ হবে।"
        if (t.type == TileType.ROAD) return "রাস্তার ওপর ${type.label} নয়। পাশের খালি জায়গায় ছোঁও।"
        if (t.type == TileType.FARM) return "জমির ওপর ${type.label} নয়। আগে ফসল তোলো, নয়তো ভাঙা টুলে জমি খালি করো।"
        val existing = g.buildingAt(x, y)
        if (existing != null) return "এখানে আগেই ${existing.type.label} আছে। খালি জায়গায় ছোঁও।"
        if (t.tree) return "এখানে গাছ আছে। আগে ভাঙা টুলে গাছ কেটে কাঠ নাও, তারপর ${type.label} বানাও।"
        if (type == BuildingType.GHAT) {
            val nearWaterTile = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1).any { (dx, dy) ->
                g.tile(x + dx, y + dy)?.type == TileType.WATER
            }
            if (!nearWaterTile) return "ঘাট নদীর কিনারে বানাতে হবে — পাশে নদীর পানি থাকা জায়গায় ছোঁও।"
        }
        if (type == BuildingType.EMBANK && t.type != TileType.SAND && t.type != TileType.GRASS && t.type != TileType.FERTILE)
            return "বাঁধ চরের কিনারার বালু বা ঘাসজমিতে দাও।"
        Footprint.of(type).problem(g,x,y)?.let { return it }
        if (g.taka < type.cost) return "টাকা কম: ${type.label} বানাতে ${bnDigits(type.cost)} টাকা লাগবে, আছে ${bnDigits(g.taka)} টাকা। ফসল/মাছ বেচলে টাকা আসবে।"
        if (g.wood < type.wood) return "কাঠ কম: ${type.label}-এর জন্য ${bnDigits(type.wood)} কাঠ লাগবে, আছে ${bnDigits(g.wood)}। ভাঙা টুলে গাছ কাটলে কাঠ পাবে।"
        g.taka -= type.cost; g.wood -= type.wood
        g.buildings.add(Building(type, x, y).apply { seed = x * 57 + y * 13 })
        return "${type.label} বানানো শুরু হয়েছে।"
    }

    /** SELECT tap: do the obvious next action, else explain clearly. */
    private fun selectTap(g: GameState, t: Tile, x: Int, y: Int): String? {
        // Ripe crop / ripe fish: harvest directly
        if (t.type == TileType.FARM && t.crop >= 1f) return harvest(g, t, x, y)
        if (t.type == TileType.FARM && t.crop >= 0f) return unripeMsg(g, t)
        if (t.type == TileType.FARM) return sow(g, t, CropKind.RICE) +
            " সবজি/সরিষা চাইলে আরো পাতার টুল বেছে বোনো।"
        if (t.type == TileType.POND) return stockFish(g, t)
        // মানুষে ট্যাপ: পরিবার-সম্পর্ক-চাহিদাসহ পুরো পরিচিতি (সংলাপ বাক্সে)
        val v = g.villagers.firstOrNull { it.x.toInt() == x && it.y.toInt() == y }
        if (v != null) {
            refreshNeeds(g)
            g.dialogue = Living.personInfo(g, v)
            g.dialogueWho = v.name; g.dialogueKind = 0
            return null
        }
        val guest = g.guests.firstOrNull { it.x.toInt() == x && it.y.toInt() == y }
        if (guest != null) {
            g.dialogue = Living.guestInfo(g, guest)
            g.dialogueWho = guest.name; g.dialogueKind = 0
            return null
        }
        // ভাসা কাঠ/ঝুড়ি/কচুরিপানা তোলা
        Nature.collectFloater(g, x, y)?.let { return it }
        // গাছে পাকা ফল থাকলে পাড়া
        if (t.tree && t.fruit >= 0.55f) {
            val species = g.v12.tileTree[V12.idx(x, y)]
            val amt = (species?.fruitYield ?: 3) + (t.fruit * 4).toInt()
            t.fruit = 0.15f; g.fruit += amt
            return "${species?.bn ?: "গাছ"} থেকে ${bnDigits(amt)} ফল পেড়েছ। বাজার থাকলে বিক্রি হবে।"
        }
        val b = g.buildingAt(x, y)
        if (b != null) return buildingInfo(g, b)
        return describe(g, x, y)
    }

    private fun buildingInfo(g: GameState, b: Building): String {
        if (b.progress < 1f) return "${b.type.label} তৈরি হচ্ছে (${bnDigits((b.progress * 100).toInt())}%)। একটু অপেক্ষা করো।"
        return when (b.type) {
            BuildingType.TENT -> "তাঁবু — প্রথম বসতির স্মৃতি। ঘর বানালে মানুষ আরামে থাকবে।"
            BuildingType.HOUSE -> {
                val fam = g.families.firstOrNull { it.homeX == b.x && it.homeY == b.y }
                if (fam == null) "ঘর — খালি আছে, নতুন পরিবার এলে থাকবে।"
                else {
                    val members = fam.memberIds.mapNotNull { g.villagerById(it) }
                    "ঘর — ${fam.name} থাকে (${members.joinToString(", ") { it.name }})। " +
                        "জমা ${bnDigits(fam.savings)} টাকা, সুখ ${bnDigits(fam.happiness)}%।"
                }
            }
            BuildingType.CLINIC -> {
                val sick = g.villagers.count { it.sickDays > 0 }
                "চিকিৎসা কেন্দ্র — অসুস্থরা এখানে সেরে ওঠে, রোগের ঝুঁকি কমে। " +
                    if (sick > 0) "এখন ${bnDigits(sick)} জন অসুস্থ।" else "এখন সবাই সুস্থ।"
            }
            BuildingType.MARKET -> "বাজার — আজকের দর: ধান ${bnDigits(g.ricePrice)} টাকা/মণ, সবজি ${bnDigits(g.vegPrice)}, " +
                "সরিষা ${bnDigits(g.mustardPrice)}, মাছ ${bnDigits(g.fishPrice)} টাকা/ঝুড়ি। বাড়তি ফসল রোজ বিক্রি হয়।"
            BuildingType.SCHOOL -> "স্কুল — ছেলেমেয়েরা পড়ে, গ্রামের সুখ বাড়ে।"
            BuildingType.MOSQUE -> "মসজিদ — নামাজ ও শান্তির জায়গা, সুখ বাড়ে।"
            BuildingType.TUBEWELL -> "নলকূপ — পরিষ্কার পানি। আশপাশের জমিতে ফসল দ্রুত বাড়ে।"
            BuildingType.WAREHOUSE -> "গুদাম — ধান নিরাপদ থাকে, বাজারে দ্বিগুণ বিক্রি হয়। ধান আছে ${bnDigits(g.rice)} মণ।"
            BuildingType.FISH_MARKET, BuildingType.CLOTH_SHOP, BuildingType.MEAT_SHOP,
            BuildingType.PLAYGROUND -> VillageShops.detail(g,b)
            BuildingType.GROCERY -> "মুদি দোকান — দৈনিক আয় দোকানের স্তর, হাট ও বাজারকর্মীর ওপর নির্ভর করে।"
            BuildingType.TEASTALL -> "চায়ের দোকান — আড্ডা আর রোজের আয়। মানুষ বাড়লে আয় বাড়ে।"
            BuildingType.GHAT -> if (g.boatDocked) "ঘাট — মাঝির নৌকা ভিড়েছে, কেনাবেচা চলছে। রোজ বাণিজ্যে আয় হয়।"
                else "ঘাট — মাঝির নৌকা আসছে। ঘাট থাকলে রোজ বাণিজ্যে আয় হয়, অতিথিও আসে।"
            BuildingType.EMBANK -> "বাঁধ — আশপাশের নিচু জমি বর্ষার পানি থেকে বাঁচে।"
            BuildingType.BARN -> {
                val mine = barnAnimalCount(g, b)
                "গোয়াল — ${bnDigits(mine)}/${bnDigits(barnCapacity(g, b))}টি পশু আছে। " +
                    "গোয়ালে ছুঁলেই কেনার প্যানেল খুলবে: গরু, ছাগল বা হাঁস বেছে কিনতে পারবে।"
            }
            BuildingType.ROAD -> "মাটির রাস্তা।"
            BuildingType.BANK -> "ব্যাংক — সঞ্চয় ${bnDigits(g.v12.bankSavings)} টাকা (মাসে ১% সুদ)" +
                if (g.v12.bankLoan > 0) ", ঋণ বাকি ${bnDigits(g.v12.bankLoan)} টাকা, মাসিক কিস্তি ${bnDigits(g.v12.instalmentDue())} টাকা।"
                else "। টুল থেকে জমা/তোলা/ঋণ নেওয়া যাবে।"
            BuildingType.SOLARPLANT -> "সোলার প্যানেল — বিদ্যুৎ সরবরাহ ${bnDigits((V12.powerLevel(g) * 100).toInt())}%। " +
                "রাতে আলো, দোকানে আয় আর সুখ বাড়ে; মেঘলা দিনে কমে।"
        }
    }

    const val BARN_CAPACITY = 6
    /** গোয়াল আপগ্রেডে ধারণক্ষমতা বাড়ে (স্তরপ্রতি +৩)। */
    fun barnCapacity(g: GameState, barn: Building): Int =
        BARN_CAPACITY + (g.works.level(barn) - 1) * 3
    fun barnAnimalCount(g: GameState, barn: Building): Int =
        g.animals.count { it.homeX == barn.x && it.homeY == barn.y }

    /** Buy one chosen animal kind (cowshed panel, v1.0.2). No rotation,
     *  no surprise purchase: the player picks cow/goat/duck. */
    fun buyAnimalKind(g: GameState, barn: Building, kind: AnimalKind): String {
        if (barn.type != BuildingType.BARN || g.buildingAt(barn.x,barn.y) !== barn) return "তৈরি গোয়াল বাছুন।"
        val mine = barnAnimalCount(g, barn)
        if (barn.progress < 1f) return "গোয়াল তৈরি হচ্ছে (${bnDigits((barn.progress * 100).toInt())}%)। তৈরি হলে পশু কেনা যাবে।"
        if (mine >= barnCapacity(g, barn)) return "গোয়াল ভরে গেছে (${bnDigits(mine)}টি পশু)। আরেকটা গোয়াল বানালে বা আপগ্রেড করলে আরো পশু রাখা যাবে।"
        if (g.taka < kind.cost) return "টাকা কম: ${kind.label} কিনতে ${bnDigits(kind.cost)} টাকা লাগবে, আছে ${bnDigits(g.taka)} টাকা। গোয়ালে এখন ${bnDigits(mine)}টি পশু আছে।"
        g.taka -= kind.cost
        val nextAnimalId = (g.animals.maxOfOrNull { it.id } ?: 0) + 1
        g.animals.add(Animal(kind, barn.x + 0.5f, barn.y + 0.5f, barn.x, barn.y).apply {
            id = nextAnimalId; prevX = x; prevY = y
        })
        Land.rescue(g,g.animals.last())
        val income = g.animals.sumOf { it.kind.dailyIncome }
        return "${kind.label} কেনা হয়েছে! পশু থেকে রোজ প্রায় ${bnDigits(income)} টাকা আয় হবে (বাজার/চা দোকান থাকলে পুরোটা)।"
    }

    private fun describe(g: GameState, x: Int, y: Int): String {
        val t = g.tile(x, y) ?: return ""
        val groundNote = when {
            t.flooded -> " বন্যার পানি জমেছে (${bnDigits((t.floodDepth * 100).toInt())} সেমি-মাপের গভীরতা)।"
            t.mud > 0.55f -> " কাদা হয়ে আছে, হাঁটা ধীর।"
            t.erosion > 0.5f -> " কিনারা ভাঙছে — বাঁধ বা গাছে মাটি ধরো।"
            t.fertility > 0.78f && t.type != TileType.WATER -> " পলিতে খুব উর্বর মাটি।"
            else -> ""
        }
        if (V12.idx(x, y) in g.v12.canals) return "সেচের খাল — পলি ${bnDigits(g.v12.canalSilt[V12.idx(x, y)] ?: 0)}%। " +
            if ((g.v12.canalSilt[V12.idx(x, y)] ?: 0) >= 80)
                "পলিতে সেচ বন্ধ — ভাঙা টুলে তুলে আবার কাটলে প্রবাহ ফিরবে।"
            else "পাশের জমিতে সেচ পৌঁছাচ্ছে, ফসল দ্রুত বাড়ছে।"
        return when {
            t.tree -> "${g.v12.tileTree[V12.idx(x, y)]?.bn ?: "গাছ"} — ${Nature.treeStageLabel(t)} (${bnDigits((t.treeGrowth * 100).toInt())}% বড় হয়েছে)" +
                (if (t.fruit >= 0.55f) ", ফল পেকেছে — ছুঁলেই পাড়া যাবে।"
                 else if (Nature.fruitSeason(g.month) && t.treeGrowth >= 0.75f) ", ফল ধরছে।"
                 else "।") +
                " কাঠ পেতে ভাঙা টুলে ছোঁও — এখন ${bnDigits(Nature.woodFromTree(t))} কাঠ মিলবে।"
            t.type == TileType.WATER -> "নদী — স্রোত বইছে (বর্ষায় জোর বাড়ে, নৌকা ও ভাসা বস্তু স্রোতে চলে)। কিনারে ঘাট বানালে মাঝির নৌকা ভিড়বে।"
            t.type == TileType.POND -> "পুকুর। ছুঁলেই পোনা ছাড়া যাবে, মাছ বড় হলে ধরে বেচা যাবে।"
            t.type == TileType.FARM -> when {
                t.crop < 0f -> "তৈরি জমি। বীজ বেছে জমি চিহ্নিত করে 🔨 চাপুন।"
                t.crop < 1f -> unripeMsg(g, t)
                else -> "${g.v12.tileCrop[V12.idx(x, y)]?.bn ?: t.cropKind.label} পেকেছে! কাটার টুলে জমি চিহ্নিত করে 🔨 চাপুন।"
            }
            t.type == TileType.ROAD -> "মাটির রাস্তা। মানুষ এ পথে হাঁটে।"
            t.type == TileType.SAND -> "বালুচর — নিচু জমি, বর্ষায় ডুবতে পারে। এখানে বাঁধ দিলে আশপাশ বাঁচবে।"
            t.type == TileType.FERTILE -> "উর্বর মাটি — চাষের জন্য সেরা। জমি টুল বেছে ছুঁলে জমি তৈরি হবে।"
            else -> "ঘাসজমি। ঘর বানাতে ঘর টুল, জমি করতে জমি টুল বেছে ছোঁও।"
        } + groundNote
    }
}
