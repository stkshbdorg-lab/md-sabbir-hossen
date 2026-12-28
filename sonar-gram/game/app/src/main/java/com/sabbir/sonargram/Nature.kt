package com.sabbir.sonargram

import kotlin.math.*
import kotlin.random.Random

/**
 * C — পানি/প্রকৃতি ফিজিক্স (v1.0-dev, অংশ ২): নদীর স্রোত, উচ্চতা অনুযায়ী
 * বন্যার বিস্তার, কিনারা ভাঙন/গড়ন, বৃষ্টি-কাদা, গাছের বৃদ্ধি, ঋতুচক্রের
 * প্রভাব ফসল/মাছ/পশুতে।
 *
 * Pure Kotlin — JVM হারনেসে প্রতিটি নিয়ম পরীক্ষা হয়। মূল ধারণা:
 *  - স্রোত: চরের চারপাশে ঘূর্ণি-প্রবাহ + ভাটির টান; বর্ষায় জোর বাড়ে।
 *  - বন্যা: প্রতিটি টাইলের "spill height" = নদী থেকে পানি আসতে সবচেয়ে
 *    নিচু পথের সর্বোচ্চ বাধা (minimax)। পানির মাত্রা তা ছাড়ালেই টাইল
 *    ডোবে — তাই নিচু থেকে উঁচুতে ধাপে ধাপে, বাঁধ বাধা বাড়িয়ে বাঁচায়।
 *  - ভাঙন: একদিনে ধ্বংস নয়; erosion 0..1 ধীরে বাড়ে, ভবন থাকলে থামে
 *    ও সতর্কতা যায়। উল্টো দিকে পলি জমে নতুন চর গড়ে।
 */
object Nature {

    // ------------------------------------------------------------ নদীর স্রোত

    /**
     * (x,y) বিন্দুতে স্রোতের বেগ (টাইল/সেকেন্ড)। দিক: চরকে ঘিরে ঘড়ির
     * কাঁটার দিকে + পূর্ব-দক্ষিণে ভাটির টান; গতি: বর্ষা/পানির মাত্রা/
     * কিনারা থেকে দূরত্ব অনুযায়ী। ডাঙায় শূন্যের কাছাকাছি।
     */
    fun currentAt(g: GameState, x: Float, y: Float): Pair<Float, Float> {
        val cx = GameState.W / 2f; val cy = GameState.H / 2f
        val rx = x - cx; val ry = y - cy
        val dist = sqrt(rx * rx + ry * ry).coerceAtLeast(0.001f)
        // ঘড়ির কাঁটার দিকে স্পর্শক (উত্তর পাড়ে পূর্বমুখী, দক্ষিণে পশ্চিমমুখী)
        var tx = ry / dist; var ty = -rx / dist
        // ভাটির টান: পূর্ব-দক্ষিণে
        tx += 0.55f; ty += 0.22f
        val tl = sqrt(tx * tx + ty * ty).coerceAtLeast(0.001f)
        tx /= tl; ty /= tl
        val monsoon = g.month == 2 || g.month == 3
        var speed = 0.22f + g.waterLevel * 0.55f
        if (monsoon) speed *= 1.75f
        if (g.weather.kind == WeatherKind.STORM) speed *= 1.3f
        // কিনারার কাছে ধীর, মাঝনদীতে জোর (দূরত্ব অনুযায়ী)
        val shoreFactor = finiteClamp((dist - 13f) / 12f, 0.4f, 0.25f, 1f)
        speed *= shoreFactor
        // বাতাসের সামান্য টান
        val (windVx, windVy) = WeatherSystem.windVector(g)
        return (tx * speed + windVx * 0.05f) to (ty * speed + windVy * 0.05f)
    }

    fun currentSpeed(g: GameState, x: Float, y: Float): Float {
        val (vx, vy) = currentAt(g, x, y)
        return sqrt(vx * vx + vy * vy)
    }

    /**
     * নৌকার কৌণিক গতি স্রোতের প্রভাবে: স্রোতের দিকে গেলে দ্রুত,
     * উজানে গেলে ধীর। চিহ্ন ধনাত্মক = ঘড়ির কাঁটার দিকে এগোনো।
     */
    fun boatAngularSpeed(g: GameState): Float {
        val (bx, by) = Simulation.boatPos(g)
        val (cvx, cvy) = currentAt(g, bx, by)
        // নৌকার চলার দিক (উপবৃত্তের স্পর্শক)
        val a = g.boatAngle
        var dx = -sin(a) * 28f; var dy = cos(a) * 20.5f
        val dl = sqrt(dx * dx + dy * dy).coerceAtLeast(0.001f)
        dx /= dl; dy /= dl
        val along = cvx * dx + cvy * dy // স্রোত কতটা সাহায্য/বাধা দিচ্ছে
        return 0.045f + along * 0.035f
    }

    // ------------------------------------------------------------ ভাসমান বস্তু

    private fun spawnFloater(g: GameState, rnd: Random) {
        if (g.floaters.size >= 22) return
        // উজান (পশ্চিম/উত্তর) কিনারা থেকে ভেসে আসে
        val kind = when (rnd.nextInt(10)) {
            in 0..5 -> FloaterKind.KACHURIPANA
            in 6..8 -> FloaterKind.LOG
            else -> FloaterKind.BASKET
        }
        val x = 2f + rnd.nextFloat() * 10f
        val y = 4f + rnd.nextFloat() * (GameState.H - 8f)
        if (g.tile(x.toInt(), y.toInt())?.type != TileType.WATER) return
        g.floaters.add(Floater(kind, x, y, rnd.nextInt(10000)))
    }

    /** স্রোতে ভাসা: বেগ স্রোতের দিকে টানে, কিনারায় আটকে যায় (beached)। */
    fun updateFloaters(g: GameState, dt: Float, rnd: Random) {
        val monsoon = g.month == 2 || g.month == 3
        val spawnChance = dt * if (monsoon) 0.10f else 0.035f
        if (rnd.nextFloat() < spawnChance) spawnFloater(g, rnd)
        for (i in g.floaters.lastIndex downTo 0) {
            val f=g.floaters[i]
            f.age += dt
            val tile = g.tile(f.x.toInt(), f.y.toInt())
            if (tile == null || f.age > 900f) { g.floaters.remove(f); continue }
            if (tile.type != TileType.WATER && tile.type != TileType.POND) {
                f.beached = true
                f.vx = 0f; f.vy = 0f
                if (f.age > 240f) g.floaters.remove(f) // পচে/মিশে যায়
                continue
            }
            f.beached = false
            val (cvx, cvy) = currentAt(g, f.x, f.y)
            val grip = if (f.kind == FloaterKind.KACHURIPANA) 0.92f else 0.75f
            val k = min(1f, dt * 0.8f)
            f.vx += (cvx * grip - f.vx) * k
            f.vy += (cvy * grip - f.vy) * k
            f.x += f.vx * dt; f.y += f.vy * dt
            if (f.x < 0.3f || f.x > GameState.W - 0.3f ||
                f.y < 0.3f || f.y > GameState.H - 0.3f) g.floaters.remove(f)
        }
    }

    fun floaterAt(g: GameState, x: Int, y: Int) = g.floaters.firstOrNull {
        abs(it.x - (x + 0.5f)) < 1.1f && abs(it.y - (y + 0.5f)) < 1.1f
    }
    fun fitsFloater(g: GameState, f: Floater) = when (f.kind) {
        FloaterKind.LOG -> g.wood <= 999_994
        FloaterKind.BASKET -> g.fruit <= 999_997
        FloaterKind.KACHURIPANA -> g.wood < 1_000_000
    }

    fun collectFloater(g: GameState, x: Int, y: Int): String? {
        val f = floaterAt(g,x,y) ?: return null
        if (!fitsFloater(g,f)) return null
        g.floaters.remove(f)
        return when (f.kind) {
            FloaterKind.LOG -> { g.wood += 6; "ভাসা কাঠ তুলেছ — +${bn(6)} কাঠ।" }
            FloaterKind.BASKET -> {
                g.fruit += 3
                "ভাসা ঝুড়িতে ফল ছিল — +${bn(3)} ফল। কার ঝুড়ি কে জানে!"
            }
            FloaterKind.KACHURIPANA -> {
                g.wood += 1
                "কচুরিপানা সরিয়েছ — নিচে মাছের ঝাঁক ছিল, পুকুরের পোনা খুশি হবে।"
            }
        }
    }

    // ------------------------------------------------------------ বন্যা

    /**
     * Spill height হিসাব (Dijkstra minimax): নদীর টাইল থেকে প্রতিটি
     * টাইলে পৌঁছাতে সবচেয়ে নিচু পথের সর্বোচ্চ কার্যকর উচ্চতা।
     * বাঁধ আশপাশের কার্যকর উচ্চতা বাড়িয়ে দেয়। শুধু ভূমি বদলালে
     * (terrainDirty) আবার হিসাব হয় — প্রতি ফ্রেমে নয়।
     */
    fun computeSpillHeights(g: GameState) {
        val embanks = g.buildings.filter {
            it.type == BuildingType.EMBANK && it.progress >= 1f
        }
        fun effHeight(t: Tile): Float {
            val i = V12.idx(t.x,t.y)
            var h = if (g.v12.flowing(g,i)) min(t.height, .12f + (g.v12.canalSilt[i] ?: 0)*.004f) else t.height
            if (t.type == TileType.WATER || t.type == TileType.POND) return -1f
            for (e in embanks) {
                val d = max(abs(e.x - t.x), abs(e.y - t.y))
                if (d <= 4) h += 0.62f * (1f - d / 5f) * (1f + .15f * (g.works.level(e)-1))
            }
            if (g.buildingAt(t.x, t.y)?.type == BuildingType.EMBANK) h += 0.5f
            return h
        }
        // সহজ অগ্রাধিকার-সারি: উচ্চতা অনুযায়ী বালতি (3072 টাইল, মাঝে মাঝে)
        val dist = FloatArray(GameState.W * GameState.H) { 99f }
        fun idx(x: Int, y: Int) = y * GameState.W + x
        val queue = java.util.PriorityQueue<Pair<Float, Int>>(compareBy { it.first })
        for (y in 0 until GameState.H) for (x in 0 until GameState.W) {
            val t = g.tiles[y][x]
            if (t.type == TileType.WATER) {
                dist[idx(x, y)] = -1f
                if(g.tile(x-1,y)?.type?.let { it!=TileType.WATER }==true || g.tile(x+1,y)?.type?.let { it!=TileType.WATER }==true ||
                    g.tile(x,y-1)?.type?.let { it!=TileType.WATER }==true || g.tile(x,y+1)?.type?.let { it!=TileType.WATER }==true)
                    queue.add(-1f to idx(x, y))
            }
        }
        val dirs = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
        while (queue.isNotEmpty()) {
            val (d, i) = queue.remove()
            if (d > dist[i] + 0.0001f) continue
            val x = i % GameState.W; val y = i / GameState.W
            for ((dx, dy) in dirs) {
                val nx = x + dx; val ny = y + dy
                if (nx !in 0 until GameState.W || ny !in 0 until GameState.H) continue
                val nt = g.tiles[ny][nx]
                if (dist[idx(nx,ny)]<=d+.0001f) continue
                val nd = max(d, effHeight(nt))
                if (nd < dist[idx(nx, ny)] - 0.0001f) {
                    dist[idx(nx, ny)] = nd
                    queue.add(nd to idx(nx, ny))
                }
            }
        }
        // Topology stage. Only cells reachable below maximum water level can change on a tick.
        g.floodCells.clear()
        for(row in g.tiles) for(t in row) {
            t.spillHeight=dist[idx(t.x,t.y)]

            if(t.flooded || t.wasFlooded || t.floodDepth!=0f || t.type!=TileType.WATER && t.spillHeight<=1.8f) g.floodCells.add(t)
        }
        g.terrainDirty = false
    }

    /**
     * পানির মাত্রা অনুযায়ী বন্যা: মাত্রা বাড়লে নিচু টাইল আগে, তারপর
     * ক্রমে উঁচু। পানি নামলে কাদা থাকে ও পলিতে উর্বরতা বাড়ে।
     */
    fun updateFlood(g: GameState) {
        if (g.terrainDirty) computeSpillHeights(g)
        val level = g.waterLevel * 0.9f
        for(i in g.floodCells.indices) {
            val t=g.floodCells[i]
            val floodable = t.type == TileType.GRASS || t.type == TileType.FERTILE ||
                t.type == TileType.FARM || t.type == TileType.SAND ||
                t.type == TileType.ROAD
            val barrier = max(t.height, t.spillHeight)
            val depth = if (floodable) level - barrier else 0f
            val nowFlooded = floodable && level > 0.03f && depth > 0.02f
            if (t.wasFlooded && !nowFlooded) {
                // পানি নেমেছে: কাদা + পলির উর্বরতা
                t.mud = 1f
                t.fertility = min(1f, t.fertility + 0.16f)
            }
            if (nowFlooded) t.mud = max(t.mud, 0.85f)
            t.flooded = nowFlooded
            t.wasFlooded = nowFlooded
            t.floodDepth = if (nowFlooded) finiteClamp(depth, 0f, 0f, 2f) else 0f
        }
    }

    fun floodedCount(g: GameState): Int =
        g.tiles.sumOf { row -> row.count { it.flooded } }

    /** ভবনের টাইল ডুবেছে কি না (সতর্কতার জন্য)। */
    fun buildingFlooded(g: GameState, b: Building): Boolean {
        b.area.cells(b.x,b.y) { x,y -> if(g.tile(x,y)?.flooded==true) return true }
        return false
    }

    // ------------------------------------------------------------ কাদা

    /**
     * বৃষ্টিতে কাদা, রোদে শুকনো। রাস্তা সবচেয়ে তাড়াতাড়ি কাদা হয়,
     * বালুচর কম। শুকানোর গতি তাপমাত্রা/আর্দ্রতা/ঋতু অনুযায়ী।
     */
    fun updateMud(g: GameState, dt: Float) {
        val rain = g.weather.rainIntensity
        val dryRate = dt * 0.006f *
            (0.5f + max(0f, g.weather.temperatureC - 18f) / 22f) *
            (1.15f - g.weather.humidity * 0.7f) *
            (if (g.month == 2 || g.month == 3) 0.45f else 1f)
        for (row in g.tiles) for (t in row) {
            if (t.type == TileType.WATER || t.type == TileType.POND) continue
            if (t.flooded) { t.mud = max(t.mud, 0.9f); continue }
            val absorb = when (t.type) {
                TileType.ROAD -> 0.020f
                TileType.FARM -> 0.014f
                TileType.GRASS, TileType.FERTILE -> 0.010f
                TileType.SAND -> 0.005f
                else -> 0.008f
            }
            t.mud = finiteClamp(
                t.mud + rain * absorb * dt * 10f - dryRate * (1f - rain),
                0f, 0f, 1f)
        }
    }

    /** টাইলে হাঁটার গতির গুণক: শুকনো রাস্তা দ্রুত, কাদা/বন্যা ধীর। */
    fun walkSpeedFactor(t: Tile?): Float {
        if (t == null) return 1f
        var f = when (t.type) {
            TileType.ROAD -> 1.18f
            TileType.SAND -> 0.88f
            TileType.FARM -> 0.92f
            else -> 1f
        }
        f *= 1f - t.mud * (if (t.type == TileType.ROAD) 0.52f else 0.38f)
        if (t.flooded) f *= max(0.35f, 0.72f - t.floodDepth * 0.35f)
        return finiteClamp(f, 1f, 0.25f, 1.3f)
    }

    /** পাথফাইন্ডিং খরচ: মানুষ শুকনো রাস্তা পছন্দ করে, কাদা-বন্যা এড়ায়। */
    fun pathCost(t: Tile): Int {
        var c = when (t.type) {
            TileType.ROAD -> 1
            TileType.GRASS, TileType.FERTILE -> 3
            TileType.SAND -> 4
            TileType.FARM -> 5
            else -> 6
        }
        if (t.mud > 0.55f) c += 4 else if (t.mud > 0.3f) c += 2
        if (t.flooded) c += 8
        return c
    }

    // ------------------------------------------------------------ পুকুর ও মাছ

    /** পুকুরের পানি: বৃষ্টিতে বাড়ে, গরমে কমে; উপচে পড়লে মাছ পালাতে পারে। */
    fun updatePond(g: GameState, dt: Float) {
        val rain = g.weather.rainIntensity
        val evap = 0.0016f * (0.6f + max(0f, g.weather.temperatureC - 24f) / 18f) *
            (if (g.month == 8 || g.month == 9) 0.7f else 1f)
        g.pondLevel = finiteClamp(
            g.pondLevel + (rain * 0.010f - evap) * dt * .25f,
            0.75f, 0.05f, 1.3f)
    }

    /** মাছ বাড়ার গুণক: পুকুরের পানি ও ঋতু (বর্ষায় প্রজনন, শীতে ধীর)। */
    fun fishGrowthFactor(g: GameState): Float {
        var f = when {
            g.pondLevel < 0.3f -> 0.35f
            g.pondLevel < 0.55f -> 0.7f
            g.pondLevel <= 1.05f -> 1.1f
            else -> 0.9f
        }
        f *= when (g.month) { 2, 3 -> 1.45f; 8, 9 -> 0.55f; else -> 1f }
        return f
    }

    /** রোজ পুকুরের হিসাব: উপচে পড়লে কিছু মাছ নদীতে পালায়। */
    fun pondDaily(g: GameState, rnd: Random) {
        if (g.pondLevel > 1.12f) {
            var escaped = 0
            for (row in g.tiles) for (t in row) {
                if (t.type == TileType.POND && t.fish > 0.3f &&
                    rnd.nextFloat() < 0.30f) {
                    t.fish = max(0f, t.fish - 0.45f); escaped++
                }
            }
            if (escaped > 0)
                Simulation.say(g, L10n.tr(g, "pond_escape"))
        }
        if (g.pondLevel < 0.28f &&
            g.tiles.any { row -> row.any { it.type == TileType.POND && it.fish >= 0f } })
            Simulation.say(g, L10n.tr(g, "pond_low"))
    }

    // ------------------------------------------------------------ ফসল/পশু ঋতু

    /**
     * ফসল বাড়ার পূর্ণ গুণক: ঋতু × উর্বরতা × পানি × বন্যার গভীরতা।
     * অল্প পানিতে আমন ধান খুশি, গভীর পানিতে সব ফসল কষ্ট পায়।
     */
    fun cropGrowthFactor(g: GameState, t: Tile): Float {
        var f = Simulation.seasonFactor(g.month, t.cropKind)
        f *= 0.82f + t.fertility * 0.42f
        f *= 1f - g.mapDef().salinity * 0.45f
        if (V12.canalIrrigated(g, t)) f *= 1.35f // v1.2 সেচের খাল
        else if (Simulation.nearWater(g, t.x, t.y)) f *= 1.30f
        if (Simulation.nearBuilding(g, t.x, t.y, BuildingType.TUBEWELL, 3)) f *= 1.28f
        if (t.flooded) {
            f *= when {
                t.cropKind == CropKind.RICE && t.floodDepth < 0.30f -> 1.12f
                t.floodDepth < 0.30f -> 0.45f
                t.floodDepth < 0.65f -> 0.18f
                else -> 0.05f
            }
        }
        // কাদা ভেজা মাটি ফসলের জন্য ভালো, শুকনো খরা খারাপ
        if (g.weather.rainIntensity < 0.05f && g.month in 8..9 &&
            !Simulation.nearWater(g, t.x, t.y) &&
            !V12.canalIrrigated(g, t)) f *= 0.8f // খালের সেচ থাকলে খরা নয়
        return finiteClamp(f, 1f, 0.15f, 3f)
    }

    /** পশুর আয়ের ঋতু-গুণক: বসন্তে দুধ-ডিম বেশি, বর্ষায় ঘাস ভেজা কষ্ট। */
    fun animalIncomeFactor(g: GameState): Float = when (g.month) {
        10, 11 -> 1.25f  // বসন্ত
        2, 3 -> 0.78f    // বর্ষা
        8, 9 -> 0.88f    // শীত (হাঁসের ডিম কম)
        0, 1 -> 0.92f    // গ্রীষ্মের গরম
        else -> 1f
    }

    /** বসন্তে পশুর বাচ্চা: একই জাতের জোড়া থাকলে, গোয়ালে জায়গা থাকলে। */
    fun animalBreeding(g: GameState, rnd: Random) {
        if (g.month !in 10..11 && g.month != 4) return
        val barns = g.buildings.filter {
            it.type == BuildingType.BARN && it.progress >= 1f
        }
        for (barn in barns) {
            val mine = g.animals.filter { it.homeX == barn.x && it.homeY == barn.y }
            if (mine.size >= Simulation.barnCapacity(g, barn) || mine.size < 2) continue
            val kind = mine.groupBy { it.kind }.entries
                .firstOrNull { it.value.size >= 2 }?.key ?: continue
            if (rnd.nextFloat() < 0.30f) {
                val baby = Animal(kind, barn.x + 0.5f, barn.y + 0.5f, barn.x, barn.y)
                    .apply {
                        id = (g.animals.maxOfOrNull { it.id } ?: 0) + 1
                        prevX = x; prevY = y; ageDays = 0
                    }
                Land.rescue(g,baby)
                g.animals.add(baby)
                Simulation.say(g, L10n.tr(g, "animal_baby", kind.label))
                return
            }
        }
    }

    // ------------------------------------------------------------ গাছ

    /** গাছ বাড়ার গুণক: বর্ষা/বসন্তে দ্রুত, শীতে ধীর; পানি-উর্বরতা সাহায্য করে। */
    fun treeGrowthRate(g: GameState, t: Tile): Float {
        var rate = 0.0035f // রোজের ভিত্তি (চারা->বড় গাছ ~৩ মাস)
        rate *= when (g.month) {
            2, 3 -> 1.7f; 10, 11 -> 1.45f; 8, 9 -> 0.45f; else -> 1f
        }
        rate *= 0.7f + t.fertility * 0.6f
        if (Simulation.nearWater(g, t.x, t.y)) rate *= 1.3f
        if (t.flooded && t.floodDepth > 0.5f) rate *= 0.4f
        return rate
    }

    fun fruitSeason(month: Int): Boolean = month in 1..4 // জ্যৈষ্ঠ-ভাদ্র ফলের মৌসুম

    /** রোজ গাছের বৃদ্ধি ও ফল ধরা। */
    fun treesDaily(g: GameState) {
        for (row in g.tiles) for (t in row) {
            if (!t.tree) continue
            val species = g.v12.tileTree[V12.idx(t.x, t.y)] // v1.2 প্রজাতি
            if (t.treeGrowth < 1f)
                t.treeGrowth = min(1f, t.treeGrowth +
                    treeGrowthRate(g, t) * (species?.growthFactor ?: 1f))
            val fruiting = if (species != null) g.month in species.fruitMonths
                else fruitSeason(g.month)
            if (t.treeGrowth >= 0.75f && fruiting && (species == null || species.fruitYield > 0))
                t.fruit = min(1f, t.fruit + 0.05f)
            else if (!fruiting)
                t.fruit = max(0f, t.fruit - 0.04f)
        }
    }

    /** গাছ কাটলে কাঠ: আকার অনুযায়ী (পূর্ণ গাছ ২৫, চারা অল্প)। */
    fun woodFromTree(t: Tile): Int =
        (4f + 21f * finiteClamp(t.treeGrowth, 1f, 0f, 1f)).roundToInt()

    fun treeStageLabel(t: Tile): String = when {
        t.treeGrowth < 0.25f -> "ছোট চারা"
        t.treeGrowth < 0.55f -> "বাড়ন্ত গাছ"
        t.treeGrowth < 0.85f -> "মাঝারি গাছ"
        else -> "বড় গাছ"
    }

    // ------------------------------------------------------------ ভাঙন/গড়ন

    /** A single daily shoreline pass. Report the exact stage reached. */
    fun erosionDaily(g: GameState, rnd: Random): Int {
        val physics = g.erosionPhysics
        physics.daily(rnd)
        var count = 0
        physics.lost?.let {
            count++
            Simulation.say(g,L10n.tr(g,if (it.type == TileType.SAND) "erosion_sand" else "erosion_water"))
        }
        if (physics.formed != null) {
            count++
            Simulation.say(g,L10n.tr(g,"accretion"))
        }
        return count
    }

    // ------------------------------------------------------------ দৈনিক প্রকৃতি

    fun dailyNature(g: GameState, rnd: Random) {
        treesDaily(g)
        pondDaily(g, rnd)
        erosionDaily(g, rnd)
        if (g.day == 1) animalBreeding(g, rnd)
        // বন্যার সতর্কতা: ঘর ডুবলে জানাও
        val floodedHouses = g.buildings.count {
            it.type == BuildingType.HOUSE && it.progress >= 1f && buildingFlooded(g, it)
        }
        if (floodedHouses > 0 && g.day % 3 == 0)
            Simulation.say(g, L10n.tr(g, "flood_houses", L10n.num(g, floodedHouses)))
    }
}
