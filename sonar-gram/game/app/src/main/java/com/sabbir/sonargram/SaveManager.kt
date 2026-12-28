package com.sabbir.sonargram

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.Executors

object SaveManager {
    // Bound streams from document providers before decoding or parsing them.
    const val MAX_IMPORT_BYTES = 16 * 1024 * 1024
    fun readImport(input: java.io.InputStream): String? {
        val buffer = ByteArray(16384)
        val bytes = java.io.ByteArrayOutputStream()
        while (true) {
            val count = input.read(buffer)
            if (count == -1) return bytes.toString("UTF-8")
            if (count <= 0 || count > MAX_IMPORT_BYTES - bytes.size()) return null
            bytes.write(buffer,0,count)
        }
    }
    private fun file(ctx: Context) = File(ctx.filesDir, "sonargram-save.json")

    /** Set when the previous save could not be read and was backed up instead
     *  of crashing. The UI shows a Bengali explanation and starts fresh. */
    var lastLoadRecovered: Boolean = false
        private set
    var lastLoadError: String = ""
        private set

    // Background writer: JSON serialisation + disk I/O never block the UI
    // thread (audit v0.2.3 #6). Requests coalesce: if a write is already
    // queued, the newest state is what gets written.
    private val writer = Executors.newSingleThreadExecutor { r ->
        Thread(r, "sonargram-save").apply { isDaemon = true }
    }
    /** v1.0.2 (audit blocker 2): EVERY save-file write — async writer,
     *  onPause sync flush, restore, slot load, import — serialises on
     *  this lock, so two writers can never interleave on the tmp file
     *  or the rename. Tmp names are also per-thread as a second guard. */
    private val lastRolling=mutableMapOf<File,Long>()
    private val fileWriteLock = Any()
    private data class Request(val dir: File, val game: GameState, val order: Long, val language: Lang)
    private val sequence = java.util.concurrent.atomic.AtomicLong()
    private var committed = 0L // fileWriteLock protects this and every replacement
    // Recovery belongs to the affected directory, including in-flight requests.
    private val recoveryDirs = mutableSetOf<File>()
    private val writeLock = Any()
    private var pending: Request? = null
    private var writing = false
    @Volatile var writeFailed = false
        private set

    internal fun awaitWriterForTest() { writer.submit {}.get(20, java.util.concurrent.TimeUnit.SECONDS) }

    fun saveAsync(ctx: Context, g: GameState) {
        synchronized(writeLock) {
            pending = Request(ctx.filesDir, g, sequence.incrementAndGet(), g.settings.language)
            if (writing) return
            writing = true
        }
        writer.execute {
            while (true) {
                val request = synchronized(writeLock) {
                    val next = pending ?: run { writing = false; return@execute }
                    pending = null
                    next
                }
                commit(request)
            }
        }
    }

    fun save(ctx: Context, g: GameState): Boolean =
        commit(Request(ctx.filesDir, g, sequence.incrementAndGet(), g.settings.language))

    private fun commit(request: Request): Boolean = try {
        // Never wait for a live game monitor while holding the file lock.
        val text = serializeVillage(request.game, includeMeta = true, language = request.language)
        synchronized(fileWriteLock) {
            check(request.dir !in recoveryDirs) { "Save awaits recovery" }
            if (request.order > committed) {
                writeAtomicLocked(request.dir, text, true)
                committed = request.order
                writeFailed = false
            }
        }
        true
    } catch (e: Exception) {
        synchronized(fileWriteLock) { if (request.order > committed) writeFailed = true }
        false
    }

    /** Rename within one directory. A failed rename must leave the old file intact. */
    private fun replace(target: File, bytes: ByteArray) {
        val dir = requireNotNull(target.parentFile)
        dir.mkdirs()
        val tmp = File.createTempFile(target.name, ".tmp", dir)
        try {
            FileOutputStream(tmp).use { out -> out.write(bytes); out.fd.sync() }
            check(tmp.renameTo(target)) { "Could not replace "+target.name }
        } finally { tmp.delete() }
    }

    private fun writeAtomicLocked(dir: File, text: String, updateRollingBackup: Boolean) {
        val target = File(dir, "sonargram-save.json")
        val bytes = text.toByteArray(Charsets.UTF_8)
        if (updateRollingBackup && target.exists()) {
            val previous = target.readBytes()
            if (previous.contentEquals(bytes)) return
            val rolling=File(dir,"sonargram-save.json.bak")
            if(rolling.isFile && rolling.lastModified()!=lastRolling[rolling]) {
                val data=rolling.readBytes()
                if(runCatching { parse(String(data,Charsets.UTF_8)) }.isFailure)
                    replace(File(dir,"sonargram-save.bak-"+System.currentTimeMillis()+"-damaged.json"),data)
            }
            replace(rolling,previous); lastRolling[rolling]=rolling.lastModified()
        }
        replace(target, bytes)
    }

    /** One transaction for import, slot load and restore. A queued snapshot from
     * before this change cannot land afterwards, even if still serialising. */
    private fun install(ctx: Context, text: String) = synchronized(fileWriteLock) {
        if (file(ctx).exists()) check(backupCurrent(ctx)) { "Backup failed" }
        writeAtomicLocked(ctx.filesDir, text, false)
        committed = sequence.incrementAndGet()
        recoveryDirs.remove(ctx.filesDir)
        lastLoadRecovered = false; lastLoadError = ""; writeFailed = false
    }

    /**
     * Serialise state to JSON (v4). Enums are stored by NAME (since v3),
     * never ordinal, so reordering an enum can never corrupt an old
     * village. v4 adds: year, villager id/family/age/mood/job, families,
     * relationships, loans, story choices, achievements, settings and
     * deep weather. Transient engine state (particles, velocities) is
     * deliberately not saved — it is re-derived on the first tick.
     */
    internal fun snapshot(g:GameState)=serializeVillage(g,false)
    internal fun projection(g:GameState)=parseVillage(snapshot(g),false).apply { applyConfig(g.config) }
    fun serialize(g: GameState): String = serializeVillage(g, includeMeta = true)

    private fun serializeVillage(g: GameState, includeMeta: Boolean, language: Lang? = null): String = synchronized(g) {
        if (includeMeta && g.taka > 10_000_000) g.works.wallet.credit(0)
        val root = JSONObject()
        root.put("version", 4)
        root.put("mapW", GameState.W); root.put("mapH", GameState.H)
        root.put("taka", g.taka); root.put("rice", g.rice); root.put("wood", g.wood)
        root.put("veg", g.veg); root.put("mustard", g.mustard); root.put("fishStock", g.fishStock)
        root.put("fruit", g.fruit); root.put("pondLevel", g.pondLevel.toDouble())
        root.put("day", g.day); root.put("month", g.month); root.put("dayFraction", g.clockSeconds / DayNight.DAY_SECONDS)
        root.put("questIndex", g.questIndex); root.put("harvested", g.harvested)
        root.put("fishHarvested", g.fishHarvested); root.put("boatAngle", g.boatAngle.toDouble())
        if (g.riverBoat.x.isFinite() && g.riverBoat.y.isFinite()) {
            root.put("boatX",g.riverBoat.x.toDouble()); root.put("boatY",g.riverBoat.y.toDouble())
        }
        root.put("charName", cleanName(g.charName)); root.put("playerName", cleanName(g.playerName))
        root.put("year", g.year)
        root.put("nextVillagerId", g.nextVillagerId)
        root.put("nextFamilyId", g.nextFamilyId)
        root.put("nextLoanId", g.nextLoanId)
        if (!includeMeta) root.put("fineTiles", FineGrid.pack(g)) else {
        val tiles = JSONArray()
        for (row in g.tiles) for (t in row) {
            val o = JSONObject()
            o.put("t", t.type.name); if(t.crop != -1f) o.put("c", t.crop)
            o.put("ck", t.cropKind.name); if(t.fish != -1f) o.put("fish", t.fish)
            if(t.tree) o.put("tree", true); if(t.treeSeed!=0) o.put("seed", t.treeSeed); o.put("h", t.height)
            // C: কাদা/উর্বরতা/ভাঙন/গাছের বৃদ্ধি/ফল (optional, পুরনো সেভে নেই)
            if (t.type == TileType.FARM) {
                o.put("weeds",t.weeds.toDouble()); o.put("moisture",t.moisture.toDouble()); o.put("compost",t.compost.toDouble())
            }
            if(t.mud!=0f) o.put("mud", t.mud); o.put("fert", t.fertility)
            if(t.erosion!=0f) o.put("ero", t.erosion); if(t.treeGrowth!=1f) o.put("tg", t.treeGrowth)
            if(t.fruit!=0f) o.put("tfruit", t.fruit)
            tiles.put(o)
        }
        root.put("tiles", tiles)
        }
        val bs = JSONArray()
        for (b in g.buildings) {
            val o = JSONObject()
            o.put("type", b.type.name); o.put("x", b.x); o.put("y", b.y)
            if(b.legacy) o.put("legacyLot",true)
            o.put("p", b.progress.toDouble()); o.put("seed", b.seed); bs.put(o)
        }
        root.put("buildings", bs)
        val vs = JSONArray()
        for (v in g.villagers) {
            val o = JSONObject()
            o.put("x", v.x.toDouble()); o.put("y", v.y.toDouble())
            o.put("name", v.name); o.put("hue", v.hue)
            o.put("id", v.id); o.put("familyId", v.familyId)
            o.put("age", v.age); o.put("ageMonths",v.ageMonths); o.put("mood", v.mood); o.put("job", v.job)
            o.put("health", v.health); o.put("sickDays", v.sickDays)
            o.put("expecting", v.expectingMonths)
            if (v.lastCatch>=0) o.put("netDay",v.lastCatch)
            if (v.lastPurchase>=0) o.put("shopDay",v.lastPurchase)
            vs.put(o)
        }
        root.put("villagers", vs)
        if (g.lifeMemories.isNotEmpty()) root.put("lifeMemories", JSONArray().also { memories ->
            for (m in g.lifeMemories) memories.put(JSONObject().apply {
                put("id",m.id); put("name",m.name); put("age",m.age)
                if (m.spouse != null) put("spouse",m.spouse)
                put("children",JSONArray(m.children.take(128)))
            })
        })
        val ans = JSONArray()
        for (a in g.animals) {
            val o = JSONObject()
            o.put("kind", a.kind.name); o.put("x", a.x.toDouble()); o.put("y", a.y.toDouble())
            o.put("hx", a.homeX); o.put("hy", a.homeY)
            o.put("collectedDay",a.collectedDay)
            o.put("id", a.id); o.put("ageDays", a.ageDays); ans.put(o)
        }
        root.put("animals", ans)
        val workers = JSONArray()
        for (w in g.workers) workers.put(JSONObject().apply {
            put("role",w.role.name); put("name",w.name)
            put("serial",w.serial); put("nameSlot",w.nameSlot); put("xp",w.xp)
            put("wage",w.role.wage) // Legacy field, independent of device settings.
            if (w.targetAnimal != null) put("animal",g.animals.indexOf(w.targetAnimal))
            put("x",w.x.toDouble()); put("y",w.y.toDouble())
            put("hired",w.hiredDay); put("lastPay",w.lastPayDay); put("unpaid",w.unpaid)
            put("skill",w.skill); put("worked",w.worked); put("supplies",w.suppliesUsed)
            put("task",w.task.name); put("site",w.site); put("effort",w.effort.toDouble())
            put("destX",w.destX); put("destY",w.destY)
        })
        root.put("workers",workers); root.put("nextWorkerSerial",g.nextWorkerSerial)
        root.put("voyages",g.voyages.save())
        with(g.canalBoat) {
            if (owned) root.put("canalBoat",JSONObject().apply {
                val path = JSONArray()
                for (i in route) path.put(i)
                put("route",path); put("leg",leg); put("progress",progress.toDouble())
                put("cargo",cargo); put("payout",payout)
            })
        }
        val guests = JSONArray()
        for (guest in g.guests) {
            if (guest.haatSlot>=0) continue // Day visitors return from their clock slots.
            val o = JSONObject()
            o.put("x", guest.x.toDouble()); o.put("y", guest.y.toDouble())
            o.put("name", guest.name); o.put("hue", guest.hue)
            o.put("kind", guest.kind.name); o.put("daysLeft", guest.daysLeft)
            o.put("hostFamilyId", guest.hostFamilyId); o.put("age", guest.age)
            o.put("leaving", guest.leaving)
            guests.put(o)
        }
        root.put("guests", guests)
        val floaters = JSONArray()
        for (f in g.floaters) {
            val o = JSONObject()
            o.put("kind", f.kind.name); o.put("x", f.x.toDouble()); o.put("y", f.y.toDouble())
            o.put("seed", f.seed)
            floaters.put(o)
        }
        root.put("floaters", floaters)
        val stats = JSONObject()
        stats.put("playSeconds", g.stats.playSeconds)
        stats.put("totalEarned", g.stats.totalEarned)
        stats.put("peakPopulation", g.stats.peakPopulation)
        stats.put("births", g.stats.births); stats.put("marriages", g.stats.marriages)
        stats.put("deaths", g.stats.deaths); stats.put("guestsHosted", g.stats.guestsHosted)
        stats.put("treesPlanted", g.stats.treesPlanted); stats.put("treesCut", g.stats.treesCut)
        stats.put("buildingsBuilt", g.stats.buildingsBuilt)
        root.put("stats", stats)
        // ---- v4 systems ----
        val fams = JSONArray()
        for (f in g.families) {
            val o = JSONObject()
            o.put("id", f.id); o.put("name", cleanName(f.name, 40))
            o.put("homeX", f.homeX); o.put("homeY", f.homeY)
            o.put("happiness", f.happiness); o.put("savings", f.savings)
            o.put("griefDays", f.griefDays)
            val members = JSONArray(); for (m in f.memberIds) members.put(m)
            o.put("members", members); fams.put(o)
        }
        root.put("families", fams)
        val rels = JSONArray()
        for (r in g.relationships) {
            val o = JSONObject()
            o.put("a", r.aId); o.put("b", r.bId)
            o.put("kind", r.kind.name); o.put("affinity", r.affinity)
            rels.put(o)
        }
        root.put("relationships", rels)
        val loans = JSONArray()
        for (l in g.loans) {
            val o = JSONObject()
            o.put("id", l.id); o.put("lender", cleanName(l.lender, 40))
            o.put("principal", l.principal); o.put("balance", l.balance)
            o.put("interestPct", l.interestPctPerMonth)
            o.put("takenYear", l.takenYear); o.put("takenMonth", l.takenMonth); o.put("takenDay", l.takenDay)
            o.put("dueYear", l.dueYear); o.put("dueMonth", l.dueMonth); o.put("dueDay", l.dueDay)
            o.put("active", l.active); loans.put(o)
        }
        root.put("loans", loans)
        val choices = JSONArray()
        for (ch in g.storyChoices) {
            val o = JSONObject()
            o.put("id", ch.id); o.put("chapter", ch.chapter); o.put("choiceId", ch.choiceId)
            o.put("year", ch.year); o.put("month", ch.month); o.put("day", ch.day)
            choices.put(o)
        }
        root.put("storyChoices", choices)
        val achs = JSONArray()
        for (a in g.achievements) {
            val o = JSONObject()
            o.put("id", a.id); o.put("unlocked", a.unlocked); o.put("progress", a.progress)
            o.put("uy", a.unlockedYear); o.put("um", a.unlockedMonth); o.put("ud", a.unlockedDay)
            achs.put(o)
        }
        root.put("achievements", achs)
        val st = JSONObject()
        st.put("soundOn", g.settings.soundOn); st.put("ambientOn", g.settings.ambientOn)
        st.put("sfxVolume", g.settings.sfxVolume.toDouble())
        st.put("ambientVolume", g.settings.ambientVolume.toDouble())
        st.put("particleQuality", g.settings.particleQuality)
        st.put("showWeatherHud", g.settings.showWeatherHud)
        st.put("language", (language ?: g.settings.language).name)
        st.put("avatarId", g.settings.avatarId)
        st.put("vibrationOn", g.settings.vibrationOn)
        st.put("fontScale", g.settings.fontScale.toDouble())
        // F পলিশ (optional): টিউটোরিয়াল + দৈনিক পুরস্কার
        st.put("tutorialDone", g.settings.tutorialDone)
        st.put("tutorialStep", g.settings.tutorialStep)
        st.put("dailyLastClaimDay", g.settings.dailyLastClaimDay)
        st.put("dailyStreak", g.settings.dailyStreak)
        st.put("dailyTotalClaims", g.settings.dailyTotalClaims)
        root.put("settings", st)
        val w = JSONObject()
        w.put("kind", g.weather.kind.name)
        w.put("cloudCover", g.weather.cloudCover.toDouble())
        w.put("rainIntensity", g.weather.rainIntensity.toDouble())
        w.put("windDirRad", g.weather.windDirRad.toDouble())
        w.put("windSpeed", g.weather.windSpeed.toDouble())
        w.put("temperatureC", g.weather.temperatureC.toDouble())
        w.put("humidity", g.weather.humidity.toDouble())
        w.put("changeTimer", g.weather.changeTimer.toDouble())
        root.put("weather", w)
        // ---- D/E (অংশ ৩, optional): অর্থনীতি ও গল্পের অবস্থা ----
        val eco = JSONObject()
        eco.put("reputation", g.economy.reputation)
        eco.put("fund", g.economy.fund)
        eco.put("taxRatePct", g.economy.taxRatePct)
        eco.put("helpEnabled", g.economy.helpEnabled)
        eco.put("helpGivenTotal", g.economy.helpGivenTotal)
        eco.put("businessIncomeMonth", g.economy.businessIncomeMonth)
        eco.put("lastTaxMonthAbs", g.economy.lastTaxMonthAbs)
        eco.put("roadBoostDays", g.economy.roadBoostDays)
        eco.put("embankBoostDays", g.economy.embankBoostDays)
        eco.put("schoolBoostDays", g.economy.schoolBoostDays)
        eco.put("clinicBoostDays", g.economy.clinicBoostDays)
        eco.put("tradeNextDayAbs", g.economy.tradeNextDayAbs)
        eco.put("tradeDockedDays", g.economy.tradeDockedDays)
        eco.put("tradeHaggle", g.economy.tradeHaggle)
        eco.put("tradeFactorPct", g.economy.tradeFactorPct)
        eco.put("tradeVisits", g.economy.tradeVisits)
        eco.put("boatRepairDays", g.economy.boatRepairDays)
        eco.put("netUses", g.economy.netUses)
        eco.put("monopolyDeal", g.economy.monopolyDeal)
        val inv = JSONObject()
        for ((item, n) in g.economy.inventory) if (n > 0) inv.put(item.name, n)
        eco.put("inventory", inv)
        val seedUses = JSONObject()
        for ((item, n) in g.economy.seedUses) if (n > 0) seedUses.put(item.name, n)
        eco.put("seedUses", seedUses)
        val hist = JSONObject()
        for ((good, list) in g.economy.priceHistory) {
            val arr = JSONArray()
            for (pt in list.takeLast(30)) {
                val o = JSONObject(); o.put("d", pt.dayAbs); o.put("p", pt.price)
                arr.put(o)
            }
            hist.put(good.name, arr)
        }
        eco.put("priceHistory", hist)
        val ledger = JSONArray()
        for (e in g.economy.ledger.takeLast(24)) {
            val o = JSONObject()
            o.put("d", e.dayAbs); o.put("label", cleanName(e.label, 40))
            o.put("amount", e.amount); ledger.put(o)
        }
        eco.put("ledger", ledger)
        root.put("economy", eco)
        val storyObj = JSONObject()
        storyObj.put("sceneIndex", g.story.sceneIndex)
        storyObj.put("nextCompletion", g.story.nextCompletion)
        storyObj.put("endingId", g.story.endingId)
        storyObj.put("endingSeen", g.story.endingSeen)
        val flags = JSONArray(); for (f in g.story.flags) flags.put(f)
        storyObj.put("flags", flags)
        root.put("story", storyObj)
        // Player meta + multi-map registry (v4): the active village is
        // this root; every other owned village nests under "maps" with
        // its own full save, so switching maps can never mix villages.
        root.put("worksV11", g.works.encode()) // v1.1 tiers/fixtures/tokens/fold
        // v1.2 optional ব্লক: পুরনো সেভে নেই -> ডিফল্ট; enum নামভিত্তিক
        val v12 = JSONObject()
        val cs = JSONObject(); for ((c, n) in g.v12.cropStock) if (n > 0) cs.put(c.name, n)
        v12.put("cropStock", cs)
        val cp = JSONObject(); for ((c, n) in g.v12.cropPrices) cp.put(c.name, n)
        v12.put("cropPrices", cp)
        val tc = JSONObject(); for ((i, c) in g.v12.tileCrop) tc.put(i.toString(), c.name)
        v12.put("tileCrop", tc)
        val tt = JSONObject(); for ((i, c) in g.v12.tileTree) tt.put(i.toString(), c.name)
        v12.put("tileTree", tt)
        val canals = JSONArray(); for (i in g.v12.canals) canals.put(i)
        v12.put("canals", canals)
        val silt = JSONObject(); for ((i, n) in g.v12.canalSilt) silt.put(i.toString(), n)
        v12.put("canalSilt", silt)
        v12.put("bankSavings", g.v12.bankSavings); v12.put("bankLoan", g.v12.bankLoan)
        v12.put("bankInstalment", g.v12.bankInstalment)
        v12.put("bankPrepaid", g.v12.bankPrepaid)
        v12.put("bankDueDayAbs", g.v12.bankDueDayAbs); v12.put("bankMissed", g.v12.bankMissed)
        v12.put("hasBoat", g.v12.hasBoat); v12.put("boatDaysLeft", g.v12.boatDaysLeft)
        v12.put("boatPendingIncome", g.v12.boatPendingIncome); v12.put("boatTrips", g.v12.boatTrips)
        v12.put("lastDailyAbs", g.v12.lastDailyAbs)
        root.put("v12", v12)
        root.put("sim1", SimSave.encode(g)) // GPT sim, optional
        root.put("mapId", g.mapId)
        root.put("level", g.level); root.put("xp", g.xp)
        val used = JSONArray(); for (c in g.usedPromoCodes) used.put(c)
        root.put("usedPromoCodes", used)
        val owned = JSONArray(); for (m in g.ownedMaps) owned.put(m)
        root.put("ownedMaps", owned)
        if (includeMeta && g.otherVillages.isNotEmpty()) {
            val maps = JSONObject()
            for ((id, village) in g.otherVillages) {
                if (id == g.mapId) continue
                maps.put(id, JSONObject(serializeVillage(village, includeMeta = false)))
            }
            root.put("maps", maps)
        }
        // Audit blocker 3: broken inactive villages ride along verbatim.
        if (includeMeta && g.brokenVillages.isNotEmpty()) {
            val broken = JSONObject()
            for ((id, raw) in g.brokenVillages) {
                if (id == g.mapId || id in g.otherVillages) continue
                broken.put(id, raw)
            }
            if (broken.length() > 0) root.put("brokenMaps", broken)
        }
        root.toString()
    }

    private val tileTypes=TileType.entries.associateBy { it.name }
    private val cropKinds=CropKind.entries.associateBy { it.name }
    /** Read an enum stored either by name (v3+) or ordinal (v1/v2 saves). */
    private inline fun <reified T : Enum<T>> enumValue(v: Any?, default: T): T {
        val values = enumValues<T>()
        return when (v) {
            is String -> values.firstOrNull { it.name.equals(v, ignoreCase = true) } ?: default
            is Number -> values[v.toInt().coerceIn(0, values.size - 1)]
            else -> default
        }
    }

    /** All restorable backups, newest first. Corrupt-save copies
     *  (sonargram-save.corrupt-*) are deliberately NOT listed (H1-ক). */
    fun listBackups(ctx: Context): List<File> {
        val dir = ctx.filesDir
        val files = dir.listFiles()?.filter {
            it.isFile && (it.name.startsWith("sonargram-save.bak-") ||
                it.name == "sonargram-save.json.bak")
        } ?: emptyList()
        return files.sortedByDescending { it.lastModified() }
    }

    data class Backup(val file:File,val changed:Long,val crc:String,val village:String,val map:String,
        val date:Int,val people:Int,val money:String,val buildings:Int,val valid:Boolean)
    fun previews(ctx:Context):List<Backup> = listBackups(ctx).map { f ->
        try {
            val raw=f.readBytes(); val s=parse(String(raw,Charsets.UTF_8))
            Backup(f,f.lastModified(),Wire.crc(raw),s.charName,s.mapId,s.dayAbs(),s.population,s.works.wallet.balance().toString(),s.buildings.size,true)
        } catch(_:Throwable) { Backup(f,f.lastModified(),"","","",0,0,"",0,false) }
    }
    fun restoreChosen(ctx:Context,b:Backup,current:GameState?):GameState? {
        if(!b.valid) return null
        val now=current?.let { serialize(it).toByteArray() }
        return synchronized(fileWriteLock) {
            runCatching {
                require(b.file in listBackups(ctx))
                val raw=b.file.readBytes(); require(Wire.crc(raw)==b.crc)
                val text=String(raw,Charsets.UTF_8); val s=parse(text)
                if(now!=null) replace(File(ctx.filesDir,"sonargram-save.bak-"+System.currentTimeMillis()+"-current.json"),now)
                install(ctx,text); s
            }.getOrNull()
        }
    }
    fun hasBackup(ctx: Context): Boolean = listBackups(ctx).isNotEmpty()

    /**
     * Keep only the newest [keep] pre-restore copies (v1.0-dev note fix):
     * every restore used to leave one more sonargram-save.bak-*-pre-restore
     * file behind forever. The rolling .bak and corrupt copies are NOT
     * touched here — corrupt evidence stays, good backup stays.
     */
    fun prunePreRestoreCopies(ctx: Context, keep: Int = 2) {
        try {
            val copies = ctx.filesDir.listFiles()?.filter {
                it.isFile && it.name.startsWith("sonargram-save.bak-") &&
                    it.name.contains("-pre-restore")
            }?.sortedByDescending { it.lastModified() } ?: return
            for (old in copies.filter { runCatching { parse(it.readText()) }.isSuccess }.drop(keep.coerceIn(0, 20))) {
                try { old.delete() } catch (e: Throwable) { /* best effort */ }
            }
        } catch (e: Throwable) { /* cleanup must never break restore/load */ }
    }

    /**
     * Restore the newest VALID backup (H1-ক, v0.2.4). Backups are tried
     * newest-to-oldest; a corrupt newest backup (e.g. a pre-restore copy of
     * an already-corrupt save) must not block reaching the good rolling
     * .bak behind it. Each candidate is fully parsed/validated FIRST; only
     * then is the current save backed up and replaced. If every backup is
     * invalid, the current save is untouched and null is returned.
     */
    fun restoreLatestBackup(ctx: Context): GameState? = synchronized(fileWriteLock) {
        val candidates = listBackups(ctx)
        if (candidates.isEmpty()) return null
        var lastError = ""
        for (bak in candidates) {
            try {
                val text = bak.readText()
                val state = parse(text) // validate before touching anything
                try { install(ctx, text) } catch (e: Exception) {
                    lastLoadError = "ব্যাকআপটি পড়া গেছে, কিন্তু সেভ লেখা যায়নি।"
                    return null
                }
                return state
            } catch (e: Throwable) {
                lastError = e.javaClass.simpleName + ": " + (e.message ?: "")
                // fall through to the next-older backup
            }
        }
        lastLoadError = lastError
        null
    }

    // ---------- F: সেভ স্লট (৩টি) + রপ্তানি/আমদানি ----------
    // স্লট ফাইল মূল সেভের পাশেই থাকে; মূল অটো-সেভের পথ বদলায় না,
    // তাই পুরনো সেভ ও ব্যাকআপ-নিরাপত্তা হুবহু অক্ষত।
    private fun slotFile(ctx: Context, slot: Int) =
        File(ctx.filesDir, "sonargram-slot${slot.coerceIn(1, Official.SAVE_SLOT_COUNT)}.json")

    data class SlotInfo(val slot: Int, val exists: Boolean, val charName: String,
                        val playerName: String, val level: Int, val taka: Int,
                        val day: Int, val month: Int, val year: Int,
                        val savedAtMs: Long, val fullTaka: String = taka.toString())

    /** স্লটের সারসংক্ষেপ (পুরো গ্রাম না খুলেই; নষ্ট ফাইলে exists=false)। */
    fun slotInfo(ctx: Context, slot: Int): SlotInfo {
        val f = slotFile(ctx, slot)
        if (!f.exists()) return SlotInfo(slot, false, "", "", 1, 0, 1, 0, 1, 0L)
        return try {
            val root = JSONObject(f.readText())
            val cash = root.optInt("taka", 0)
            val reserve = root.optString("worksV11", "").split('|',limit=4).getOrNull(2)
                ?.substringAfter(',')?.toBigIntegerOrNull() ?: java.math.BigInteger.ZERO
            SlotInfo(slot, true,
                cleanName(root.optString("charName", "")),
                cleanName(root.optString("playerName", "")),
                root.optInt("level", 1).coerceIn(1, 99),
                cash,
                root.optInt("day", 1).coerceIn(1, 30),
                root.optInt("month", 0).coerceIn(0, 11),
                root.optInt("year", 1).coerceIn(1, 999),
                f.lastModified(), (reserve + cash.toBigInteger()).toString())
        } catch (e: Throwable) {
            SlotInfo(slot, false, "", "", 1, 0, 1, 0, 1, 0L)
        }
    }

    fun slotExists(ctx: Context,slot: Int) = slot in 1..Official.SAVE_SLOT_COUNT && slotFile(ctx,slot).exists()

    fun saveToSlot(ctx: Context, g: GameState, slot: Int): Boolean = try {
        require(slot in 1..Official.SAVE_SLOT_COUNT)
        val bytes = serialize(g).toByteArray(Charsets.UTF_8)
        synchronized(fileWriteLock) { replace(slotFile(ctx,slot), bytes) }
        true
    } catch (e: Exception) { false }

    /**
     * স্লট লোড: আগে পুরোপুরি parse/যাচাই, তারপর বর্তমান সেভের ব্যাকআপ
     * রেখে মূল সেভ বদলানো হয়। নষ্ট স্লটে বর্তমান গ্রামে হাত পড়ে না।
     */
    fun loadSlot(ctx: Context, slot: Int): GameState? {
        if (slot !in 1..Official.SAVE_SLOT_COUNT) return null
        val f = slotFile(ctx, slot)
        if (!f.exists()) return null
        return try {
            val text = f.readText()
            val state = parse(text) // validate first
            install(ctx, text)
            state
        } catch (e: Throwable) {
            lastLoadError = e.javaClass.simpleName + ": " + (e.message ?: "")
            null
        }
    }

    /** বর্তমান মূল সেভের তারিখসহ ব্যাকআপ কপি (নতুন খেলা/লোড/আমদানির আগে)। */
    fun backupCurrent(ctx: Context): Boolean = synchronized(fileWriteLock) {
        try {
            val current = file(ctx)
            if (current.exists()) {
                val name = "sonargram-save.bak-" + System.currentTimeMillis() + "-" +
                    sequence.incrementAndGet() + "-pre-restore.json"
                replace(File(ctx.filesDir, name), current.readBytes())
                prunePreRestoreCopies(ctx, keep = 2)
            }
            true
        } catch (e: Exception) { false }
    }

    /** রপ্তানির লেখা: মূল সেভের হুবহু JSON (ফাইল/শেয়ারে যাবে)। */
    fun startFresh(ctx: Context, g: GameState): Boolean = try {
        install(ctx, serialize(g))
        true
    } catch (e: Exception) { false }

    fun exportText(g: GameState): String = serialize(g)

    /**
     * আমদানি: লেখা আগে parse/যাচাই; বৈধ হলেই বর্তমান সেভের ব্যাকআপ
     * রেখে বদলানো হয়। ভুল/নষ্ট ফাইলে বর্তমান গ্রাম সম্পূর্ণ নিরাপদ।
     */
    fun importText(ctx: Context, text: String): GameState? {
        if (text.length > MAX_IMPORT_BYTES || text.toByteArray(Charsets.UTF_8).size > MAX_IMPORT_BYTES) return null
        return try {
            val state = parse(text)
            install(ctx, text)
            state
        } catch (e: Throwable) {
            lastLoadError = e.javaClass.simpleName + ": " + (e.message ?: "")
            null
        }
    }

    private fun finite(v: Double, fallback: Float): Float =
        if (v.isNaN() || v.isInfinite()) fallback else v.toFloat()

    /**
     * Load the save, migrating an old smaller-map save onto the big char.
     * NEVER throws: any unreadable/corrupt save is copied to
     * sonargram-save.corrupt-<time>.json (original kept, H1; the distinct
     * name keeps it out of the restorable-backup list, H1-ক), [lastLoadRecovered]
     * is set, and null is returned; the UI must not autosave over the old
     * save until the player chooses restore or fresh start.
     * Every value read from disk is range-checked, because a single bad
     * number (month, quest index, tile ordinal, NaN position) must not be
     * able to crash the first frame.
     */
    fun load(ctx: Context): GameState? = synchronized(fileWriteLock) {
        lastLoadRecovered = false; lastLoadError = ""
        val f = file(ctx)
        if (!f.exists()) {
            lastLoadRecovered = hasBackup(ctx)
            if (lastLoadRecovered) recoveryDirs.add(ctx.filesDir) else recoveryDirs.remove(ctx.filesDir)
            if (lastLoadRecovered) lastLoadError = "মূল সেভ নেই। ব্যাকআপ থেকে গ্রাম ফেরানো যাবে।"
            return null
        }
        try {
            parse(f.readText()).also { recoveryDirs.remove(ctx.filesDir) }
        } catch (e: Throwable) {
            recoveryDirs.add(ctx.filesDir)
            lastLoadRecovered = true
            lastLoadError = e.javaClass.simpleName + ": " + (e.message ?: "")
            try {
                // H1: copy FIRST and keep the original file untouched.
                // Recovery must never destroy the only copy of a village;
                // the UI blocks autosave until the player explicitly
                // restores a backup or confirms a fresh start.
                // H1-ক (v0.2.4): the copy is named .corrupt-<time>, NOT
                // .bak-<time> — as a "backup" it became the newest backup
                // and restore kept hitting the corrupt copy instead of the
                // good rolling .bak behind it.
                var bak = File(ctx.filesDir, "sonargram-save.corrupt-" + System.currentTimeMillis() + ".json")
                var n = 1
                while (bak.exists()) {
                    bak = File(ctx.filesDir, "sonargram-save.corrupt-" + System.currentTimeMillis() + "-" + (n++) + ".json")
                }
                f.copyTo(bak, overwrite = false)
            } catch (ignored: Throwable) { /* backup is best-effort */ }
            null
        }
    }

    private fun parse(text: String): GameState = parseVillage(text, topLevel = true)
    /** Test hook: parse a save string, null on failure. */
    fun parseForTest(text: String): GameState? = try { parse(text) } catch (e: Throwable) { null }

    // A field omitted by a legacy writer can use its old default. A damaged
    // balance in an existing record must leave the file available for recovery.
    private fun JSONObject.savedInt(key: String, default: Int): Int {
        if (!has(key)) return default
        val value = get(key)
        return if (value is Double && value.toInt().toDouble() == value) value.toInt()
            else value.toString().toInt()
    }

    // Reject malformed records at village scope. The existing loader then
    // protects the active file or retains the inactive village in brokenMaps.
    private fun readWorkers(g: GameState, data: JSONArray) {
        require(data.length() <= Workers.CAP)
        for (i in 0 until data.length()) {
            val o = data.getJSONObject(i)
            fun number(key: String) = (o.get(key) as Number).toDouble()
            fun int(key: String, range: IntRange): Int {
                val n = number(key)
                require(n.toInt().toDouble()==n && n.toInt() in range)
                return n.toInt()
            }
            val role = WorkerRole.valueOf(o.getString("role"))
            val legacy = !o.has("serial")
            val slot = if (legacy) 0 else int("nameSlot",0 until Workers.MAX_PER_ROLE)
            val serial = if (legacy) role.ordinal+1 else int("serial",1..Int.MAX_VALUE-20002)
            require(g.workers.none { it.serial == serial || it.role == role && it.nameSlot == slot })
            require(o.getString("name")==Workers.name(role,slot).first && number("wage")==role.wage.toDouble())
            val x = number("x").toFloat(); val y = number("y").toFloat()
            require(x in .5f..GameState.W-.5f && y in .5f..GameState.H-.5f)
            val w = Worker(role,x,y,int("hired",1..g.dayAbs()),slot,serial)
            w.lastPayDay = int("lastPay",w.hiredDay..g.dayAbs())
            w.unpaid = int("unpaid",0..1); w.skill = int("skill",1..Workers.MAX_SKILL)
            w.xp = if (legacy) (w.skill-1)*Workers.XP_PER_LEVEL else int("xp",0..Workers.MAX_XP)
            w.worked = o.get("worked") as Boolean
            w.suppliesUsed = int("supplies",0..w.dailyLimit)
            w.task = WorkerTask.valueOf(o.getString("task"))
            w.site = int("site",-1 until GameState.W*GameState.H)
            w.destX = int("destX",-1 until GameState.W); w.destY = int("destY",-1 until GameState.H)
            w.effort = number("effort").toFloat()
            require(w.effort in 0f..4f && (w.unpaid>0)==(w.task==WorkerTask.UNPAID))
            val active = when (w.task) {
                WorkerTask.HARVEST, WorkerTask.SOW, WorkerTask.WEED, WorkerTask.WATER, WorkerTask.FERTILIZE -> WorkerRole.FIELD
                WorkerTask.MILK, WorkerTask.EGGS -> WorkerRole.FARM
                WorkerTask.CATCH, WorkerTask.STOCK -> WorkerRole.FISH
                WorkerTask.CUT -> WorkerRole.WOOD
                WorkerTask.SELL -> WorkerRole.MARKET
                else -> null
            }
            if (active == null) require(w.site == -1 && w.effort == 0f)
            else {
                require(active == role && w.site >= 0 && g.tile(w.destX,w.destY)!=null)
                require(w.task==WorkerTask.SELL && g.buildingAt(w.site%GameState.W,w.site/GameState.W)?.distance(w.destX,w.destY)==1 || kotlin.math.abs(w.destX-w.site%GameState.W)+kotlin.math.abs(w.destY-w.site/GameState.W)<=1)
                if (x.toInt()!=w.destX || y.toInt()!=w.destY) {
                    w.path = Simulation.findPath(g,x.toInt(),y.toInt(),w.destX,w.destY)
                    if (w.path.isEmpty()) w.stop(WorkerTask.BLOCKED)
                }
            }
            if (w.site >= 0 && active == WorkerRole.FARM) {
                val duck = w.task == WorkerTask.EGGS
                w.targetAnimal = if (o.has("animal")) g.animals.getOrNull(int("animal",-1 until g.animals.size)) else
                    g.animals.firstOrNull { (it.kind == AnimalKind.DUCK) == duck && V12.idx(it.x.toInt(),it.y.toInt()) == w.site }
                if (w.targetAnimal?.let { (it.kind == AnimalKind.DUCK) == duck && it.collectedDay != g.dayAbs() } != true ||
                    g.workers.any { it.targetAnimal === w.targetAnimal }) w.stop()
            } else if (w.task != WorkerTask.SELL && w.site >= 0 && g.workers.any { it.site == w.site && it.targetAnimal == null }) w.stop()
            g.workers.add(w)
            g.nextWorkerSerial = maxOf(g.nextWorkerSerial,serial+1)
        }
    }

    private fun parseVillage(text:String,topLevel:Boolean)=parseObject(JSONObject(text),topLevel)
    private fun parseObject(root:JSONObject,topLevel:Boolean):GameState {
        require(root.optInt("version",1) in 1..4) { "Unsupported save version" }
        // Missing optional blocks are legacy saves. Present but unreadable blocks
        // must not be overwritten by a subsequent autosave with default values.
        for (key in listOf("v12","economy","story","settings","weather","stats"))
            require(!root.has(key) || root.optJSONObject(key) != null) { "Invalid $key" }
        for (key in listOf("buildings","animals","families","loans","relationships","storyChoices",
                "usedPromoCodes","ownedMaps","guests","achievements","floaters"))
            require(!root.has(key) || root.optJSONArray(key) != null) { "Invalid $key" }
        val g = GameState()
        val savedCash = root.savedInt("taka",1500).coerceAtLeast(0)
        g.taka = minOf(savedCash,10_000_000)
        g.rice = root.optInt("rice", 40).coerceIn(0, 1_000_000)
        g.wood = root.optInt("wood", 120).coerceIn(0, 1_000_000)
        g.veg = root.optInt("veg", 0).coerceIn(0, 1_000_000)
        g.mustard = root.optInt("mustard", 0).coerceIn(0, 1_000_000)
        g.fishStock = root.optInt("fishStock", 0).coerceIn(0, 1_000_000)
        g.fruit = root.optInt("fruit", 0).coerceIn(0, 1_000_000)
        g.pondLevel = finite(root.optDouble("pondLevel", 0.75), 0.75f).coerceIn(0f, 1.3f)
        g.day = root.optInt("day", 1).coerceIn(1, 30)
        g.month = root.optInt("month", 0).coerceIn(0, 11)
        g.clockSeconds = (root.optDouble("dayFraction",0.32).takeIf { it.isFinite() } ?: 0.32)
            .coerceIn(0.0,0.9999999999999999) * DayNight.DAY_SECONDS
        g.questIndex = root.optInt("questIndex", 0).coerceIn(0, Story.quests.size)
        g.harvested = root.optInt("harvested", 0).coerceIn(0, 1_000_000)
        g.fishHarvested = root.optInt("fishHarvested", 0).coerceIn(0, 1_000_000)
        g.boatAngle = wrapAngle(finite(root.optDouble("boatAngle", 0.6), 0.6f))
        // Names (v0.2.4): old saves have none -> empty -> entry screen asks,
        // village untouched. Hostile/long names are cleaned on load.
        g.charName = cleanName(root.optString("charName", ""))
        g.playerName = cleanName(root.optString("playerName", ""))
        // v4 (absent in v3 and older -> defaults, village untouched)
        g.year = root.optInt("year", 1).coerceIn(1, 999)
        g.nextVillagerId = root.optInt("nextVillagerId", 1).coerceIn(1, 1_000_000)
        g.nextFamilyId = root.optInt("nextFamilyId", 1).coerceIn(1, 1_000_000)
        g.nextLoanId = root.optInt("nextLoanId", 1).coerceIn(1, 1_000_000)
        val tiles = if(root.has("fineTiles")) JSONArray() else root.getJSONArray("tiles")
        val saveW = root.optInt("mapW", GameState.OLD_W)
        val saveH = root.optInt("mapH", GameState.OLD_H)
        var offsetX = 0; var offsetY = 0
        val coarse=saveW==64 && saveH==48
        if(root.has("fineTiles")) {
            require(saveW==GameState.W && saveH==GameState.H && !root.has("tiles"))
            FineGrid.unpack(g,root.getString("fineTiles"))
        } else if (coarse || saveW == GameState.W && saveH == GameState.H) {
            if(coarse) { FineGrid.migrate(root,saveW,saveH); g.migrated=true }
            require(tiles.length() == saveW * saveH) { "Incomplete map" }
            var i = 0
            for (row in g.tiles) for (t in row) {
                if(coarse && (t.x%2!=0 || t.y%2!=0)) continue
                val o = tiles.getJSONObject(i++)
                require(!o.isNull("t")) { "Missing terrain" }
                t.type = tileTypes[o.opt("t") as? String] ?: enumValue(o.opt("t"), TileType.WATER)
                t.crop = finite(o.optDouble("c", -1.0), -1f).coerceIn(-1f, 1f)
                t.cropKind = cropKinds[o.opt("ck") as? String] ?: enumValue(o.opt("ck"), CropKind.RICE)
                t.weeds = finite(o.optDouble("weeds",0.0),0f).coerceIn(0f,1f)
                t.moisture = finite(o.optDouble("moisture",.65),.65f).coerceIn(0f,1f)
                t.compost = finite(o.optDouble("compost",.3),.3f).coerceIn(0f,1f)
                t.fish = finite(o.optDouble("fish", -1.0), -1f).coerceIn(-1f, 1f)
                t.tree = o.optBoolean("tree", false); t.treeSeed = o.optInt("seed", 0)
                t.height = finite(o.optDouble("h", 0.0), 0f).coerceIn(-64f, 64f)
                // C ক্ষেত্র: পুরনো সেভে না থাকলে ধরন অনুযায়ী ডিফল্ট
                t.mud = finite(o.optDouble("mud", 0.0), 0f).coerceIn(0f, 1f)
                t.fertility = finite(o.optDouble("fert",
                    when (t.type) { TileType.FERTILE -> 0.82; TileType.GRASS -> 0.5
                        TileType.SAND -> 0.25; else -> 0.4 }), 0.45f).coerceIn(0f, 1f)
                t.erosion = finite(o.optDouble("ero", 0.0), 0f).coerceIn(0f, 1.2f)
                t.treeGrowth = finite(o.optDouble("tg", 1.0), 1f).coerceIn(0f, 1f)
                t.fruit = finite(o.optDouble("tfruit", 0.0), 0f).coerceIn(0f, 1f)
                if(coarse) FineGrid.expand(g,t)
            }
        } else {
            // Old smaller-map save: centre the old village on the bigger char,
            // new land grows around it. Nothing is silently discarded.
            val ow = if (saveW in 8..128) saveW else GameState.OLD_W
            require(tiles.length() >= ow * 8 && tiles.length() % ow == 0) {
                "tile count ${tiles.length()} does not fit map width $ow"
            }
            val oh = tiles.length() / ow
            if (root.has("mapH")) require(oh == saveH) { "Incomplete legacy map" }
            require(oh in 8..128) { "old map height $oh out of range" }
            val old = ArrayList<GameState.OldTile>(tiles.length())
            for (j in 0 until tiles.length()) {
                val o = tiles.getJSONObject(j)
                old.add(GameState.OldTile(
                    enumValue(o.opt("t"), TileType.WATER),
                    finite(o.optDouble("c", -1.0), -1f).coerceIn(-1f, 1f),
                    o.optBoolean("tree", false), o.optInt("seed", 0),
                    finite(o.optDouble("h", 0.0), 0f).coerceIn(-5f, 30f)
                ))
            }
            g.loadOldMap(ow, oh, old)
            if(ow<=64 && oh<=48) FineGrid.migrate(root,ow,oh)
            else { offsetX=(GameState.W-ow)/2; offsetY=(GameState.H-oh)/2 }
        }
        val bs = root.optJSONArray("buildings") ?: JSONArray()
        for (j in 0 until bs.length()) {
            val o = bs.getJSONObject(j)
            val bx = o.optInt("x", -1) + offsetX
            val by = o.optInt("y", -1) + offsetY
            if (bx !in 0 until GameState.W || by !in 0 until GameState.H) continue
            if (g.buildingAt(bx, by)?.let { it.x==bx && it.y==by }==true) continue
            // A named type in a tier record can disambiguate an unknown building enum.
            val rawType = o.opt("type")
            val type = if (rawType is String && BuildingType.values().none { it.name.equals(rawType,true) }) {
                val prefix = "|" + V12.idx(bx,by) + ","
                val recovered = root.optString("worksV11","").substringAfter(prefix,"").substringBefore(',')
                enumValue(recovered,BuildingType.HOUSE)
            } else enumValue(rawType,BuildingType.HOUSE)
            g.buildings.add(Building(type, bx, by,g.migrated || o.optBoolean("legacyLot",false)).apply {
                progress = finite(o.optDouble("p", 1.0), 1f).coerceIn(0f, 1f)
                seed = o.optInt("seed", 0)
            })
        }
        val vs = root.optJSONArray("villagers") ?: JSONArray()
        require(vs.length() <= GameState.W * GameState.H) { "Invalid resident count" }
        for (j in 0 until vs.length()) {
            val o = vs.getJSONObject(j)
            val vx = (finite(o.optDouble("x", 32.5), 32.5f) + offsetX).coerceIn(0.5f, GameState.W - 0.5f)
            val vy = (finite(o.optDouble("y", 24.5), 24.5f) + offsetY).coerceIn(0.5f, GameState.H - 0.5f)
            val hue = ((o.optInt("hue", 120) % 360) + 360) % 360
            g.villagers.add(Villager(vx, vy, takeSafe(o.optString("name", "গ্রামবাসী"), 40).ifEmpty { "গ্রামবাসী" }, hue).apply {
                id = o.optInt("id", 0).coerceIn(0, 1_000_000)
                familyId = o.optInt("familyId", -1).coerceIn(-1, 1_000_000)
                age = o.optInt("age", 30).coerceIn(0, 120)
                ageMonths = o.optInt("ageMonths",0).coerceIn(0,11)
                mood = o.optInt("mood", 60).coerceIn(0, 100)
                job = takeSafe(o.optString("job", "কৃষক"), 24).ifEmpty { "কৃষক" }
                health = o.optInt("health", 90).coerceIn(0, 100)
                sickDays = o.optInt("sickDays", 0).coerceIn(0, 60)
                expectingMonths = o.optInt("expecting", 0).coerceIn(0, 12)
                lastCatch=o.savedInt("netDay",-1); lastPurchase=o.savedInt("shopDay",-1)
                prevX = x; prevY = y
            })
        }
        if (root.has("lifeMemories")) {
            val records = root.getJSONArray("lifeMemories")
            require(records.length() <= 256)
            for (i in 0 until records.length()) {
                val m = records.getJSONObject(i)
                val id = m.savedInt("id",-1); val age = m.savedInt("age",-1)
                require(id in 0..1_000_000 && age in 0..120)
                val children = m.getJSONArray("children")
                require(children.length() <= 128)
                g.lifeMemories.add(LifeStories.Memory(id,takeSafe(m.getString("name"),40),age,
                    if (m.has("spouse")) takeSafe(m.getString("spouse"),40) else null,
                    (0 until children.length()).map { takeSafe(children.getString(it),40) }))
            }
        }
        val ans = root.optJSONArray("animals")
        require(ans == null || ans.length() <= GameState.W * GameState.H * 12) { "Invalid livestock count" }
        if (ans != null) for (j in 0 until ans.length()) {
            val o = ans.getJSONObject(j)
            val kind = enumValue(o.opt("kind"), AnimalKind.DUCK)
            val ax = (finite(o.optDouble("x", 32.5), 32.5f) + offsetX).coerceIn(0.5f, GameState.W - 0.5f)
            val ay = (finite(o.optDouble("y", 24.5), 24.5f) + offsetY).coerceIn(0.5f, GameState.H - 0.5f)
            val hx = (o.optInt("hx", 32) + offsetX).coerceIn(0, GameState.W - 1)
            val hy = (o.optInt("hy", 24) + offsetY).coerceIn(0, GameState.H - 1)
            g.animals.add(Animal(kind, ax, ay, hx, hy).apply {
                id = o.optInt("id", 0).coerceIn(0, 1_000_000)
                collectedDay = o.savedInt("collectedDay",-1)
                require(collectedDay in -1..g.dayAbs())
                ageDays = o.optInt("ageDays", 0).coerceIn(0, 100_000)
                prevX = x; prevY = y
            })
        }
        val guestArr = root.optJSONArray("guests")
        if (guestArr != null) for (j in 0 until minOf(guestArr.length(), 10)) {
            val o = guestArr.optJSONObject(j) ?: continue
            val gx = finite(o.optDouble("x", 32.5), 32.5f).coerceIn(0.5f, GameState.W - 0.5f)
            val gy = finite(o.optDouble("y", 24.5), 24.5f).coerceIn(0.5f, GameState.H - 0.5f)
            g.guests.add(Guest(gx, gy,
                takeSafe(o.optString("name", "অতিথি"), 40).ifEmpty { "অতিথি" },
                ((o.optInt("hue", 200) % 360) + 360) % 360,
                enumValue(o.opt("kind"), GuestKind.RELATIVE),
                o.optInt("daysLeft", 2).coerceIn(0, 14),
                o.optInt("hostFamilyId", -1)).apply {
                id = -100 - j
                age = o.optInt("age", 35).coerceIn(16, 90)
                leaving = o.optBoolean("leaving", false)
                job = kind.label; prevX = x; prevY = y
            })
        }
        val floaterArr = root.optJSONArray("floaters")
        if (floaterArr != null) for (j in 0 until minOf(floaterArr.length(), 40)) {
            val o = floaterArr.optJSONObject(j) ?: continue
            g.floaters.add(Floater(enumValue(o.opt("kind"), FloaterKind.KACHURIPANA),
                finite(o.optDouble("x", 4.0), 4f).coerceIn(0f, GameState.W.toFloat()),
                finite(o.optDouble("y", 4.0), 4f).coerceIn(0f, GameState.H.toFloat()),
                o.optInt("seed", 0)))
        }
        val statsObj = root.optJSONObject("stats")
        if (statsObj != null) {
            g.stats.playSeconds = statsObj.optLong("playSeconds", 0)
            g.stats.totalEarned = statsObj.optLong("totalEarned", 0)
            g.stats.peakPopulation = statsObj.optInt("peakPopulation", 0)
            g.stats.births = statsObj.optInt("births", 0)
            g.stats.marriages = statsObj.optInt("marriages", 0)
            g.stats.deaths = statsObj.optInt("deaths", 0)
            g.stats.guestsHosted = statsObj.optInt("guestsHosted", 0)
            g.stats.treesPlanted = statsObj.optInt("treesPlanted", 0)
            g.stats.treesCut = statsObj.optInt("treesCut", 0)
            g.stats.buildingsBuilt = statsObj.optInt("buildingsBuilt", 0)
            g.stats.sanitise()
        }
        g.terrainDirty = true // spill-height প্রথম টিকে হিসাব হবে
        parseV4Systems(root, g)
        if (g.villagers.isEmpty()) {
            // A village with nobody in it is a broken save, not a game.
            throw IllegalStateException("save has no villagers")
        }
        g.population = g.villagers.size
        g.started = true
        // v3 -> v4 migration: any system the old save lacked gets safe
        // defaults here (families from founders, achievement catalogue,
        // settings/weather defaults). Existing v4 data is kept as-is.
        g.ensureDefaultSystems()
        // Bridges can span a canal overlay, so parse canals before fixtures.
        parseV12(root,g)
        // v1.1 optional block: old saves lack it -> tokens 0, tier 1, panels open.
        if (root.has("worksV11")) require(g.works.restore(root.getString("worksV11"))) { "Invalid upgrades or wallet" }
        if (savedCash > g.taka) g.works.wallet.credit(savedCash-g.taka, record = false)
        if (root.has("boatX") && root.has("boatY")) {
            val bx = root.optDouble("boatX",-1.0).toFloat()
            val by = root.optDouble("boatY",-1.0).toFloat()
            if (bx >= 0 && by >= 0 && g.tile(bx.toInt(),by.toInt())?.type==TileType.WATER) {
                g.riverBoat.x = bx; g.riverBoat.y = by
                g.boatDocked = g.buildings.any { it.type==BuildingType.GHAT && it.progress>=1f &&
                    it.distance(bx.toInt(),by.toInt())==1 }
            }
        }
        if (root.has("voyages")) g.voyages.restore(root.getJSONObject("voyages"))
        if (root.has("workers")) readWorkers(g,root.getJSONArray("workers"))
        if (root.has("nextWorkerSerial")) {
            val serial = root.savedInt("nextWorkerSerial",g.nextWorkerSerial)
            require(serial in g.nextWorkerSerial..Int.MAX_VALUE-20001)
            g.nextWorkerSerial = serial
        }
        if (root.has("canalBoat")) {
            val boat = root.getJSONObject("canalBoat")
            val path = boat.getJSONArray("route")
            require(path.length() <= GameState.W*GameState.H)
            var route=IntArray(path.length()) { path.get(it).toString().toInt() }
            if(g.migrated && route.size>1 && route.last() in 0 until GameState.W*GameState.H && !g.canalBoat.landing(g,route.last())) {
                // On a north/west bank the old landing is now two cells away.
                val end=route.last()
                for(next in intArrayOf(end+1,end+GameState.W)) if(next !in route && g.canalBoat.wet(g,next) && g.canalBoat.landing(g,next)) {
                    route+=next; break
                }
            }
            g.canalBoat.restore(g,route,
                boat.savedInt("leg",-1),boat.getDouble("progress").toFloat(),boat.savedInt("payout",-1))
            require(boat.savedInt("cargo",-1)==g.canalBoat.cargo)
        }
        Land.rescueAll(g,keepPosition=true)
        if (root.has("sim1")) {
            val raw = root.getString("sim1")
            require(raw.isNotEmpty() && SimSave.decode(g,raw)) { "Invalid simulation data" }
        }
        if (topLevel) {
            // Inactive villages: each parses as its own full save; a
            // broken one never blocks the active village — but since
            // v1.0.2 (audit blocker 3) its raw JSON is preserved in
            // brokenVillages and re-saved, never silently deleted, and
            // the player is told. Switching there is refused (Simulation).
            require(!root.has("maps") || root.optJSONObject("maps") != null) { "Unreadable map registry" }
            require(!root.has("brokenMaps") || root.optJSONObject("brokenMaps") != null) { "Unreadable backup registry" }
            val broken = root.optJSONObject("brokenMaps")
            if (broken != null) {
                val keys = broken.keys()
                while (keys.hasNext()) {
                    val id = keys.next()
                    val raw = broken.optString(id, "")
                    if (id == g.mapId) continue
                    g.brokenVillages[id] = raw
                    g.ownedMaps.add(id)
                }
            }
            val maps = root.optJSONObject("maps")
            if (maps != null) {
                val keys = maps.keys()
                while (keys.hasNext()) {
                    val id = keys.next()
                    if (id == g.mapId) continue
                    val raw = maps.opt(id)
                    try {
                        require(maps.optJSONObject(id) != null && Maps.CATALOG.any { it.id == id })
                        val village = parseObject(raw as JSONObject, topLevel = false)
                        village.mapId = id
                        g.otherVillages[id] = village
                        g.brokenVillages.remove(id)
                        g.ownedMaps.add(id)
                    } catch (e: Throwable) {
                        g.brokenVillages[id] = raw.toString()
                        g.ownedMaps.add(id)
                    }
                }
            }
            for (id in g.brokenVillages.keys) {
                g.loadWarnings.add(
                    "${Maps.byId(id).name}-এর গ্রামের তথ্য পড়া যাচ্ছে না। " +
                    "তথ্য মুছে ফেলা হয়নি — সেভে সংরক্ষিত আছে, আর সেখানে নতুন গ্রাম বসানো হবে না।")
            }
        }
        return g
    }

    /**
     * Read the v4 systems if present. Every array is optional and every
     * value range-checked/capped: a hostile or half-written v4 block must
     * degrade to defaults, never crash or bloat memory. Unknown enum
     * names fall back like tile/building names always have.
     */
    private fun parseV4Systems(root: JSONObject, g: GameState) {
        val fams = root.optJSONArray("families")
        require(fams == null || fams.length() <= GameState.W * GameState.H) { "Invalid household count" }
        if (fams != null) for (j in 0 until fams.length()) {
            val o = fams.getJSONObject(j)
            val id = o.optInt("id", 0)
            if (id <= 0 || g.families.any { it.id == id }) continue
            val fam = Family(id, cleanName(o.optString("name", "পরিবার"), 40).ifEmpty { "পরিবার" })
            fam.homeX = o.optInt("homeX", -1).coerceIn(-1, GameState.W - 1)
            fam.homeY = o.optInt("homeY", -1).coerceIn(-1, GameState.H - 1)
            fam.happiness = o.optInt("happiness", 60).coerceIn(0, 100)
            fam.savings = o.savedInt("savings", 0).coerceIn(0, 10_000_000)
            fam.griefDays = o.optInt("griefDays", 0).coerceIn(0, 60)
            val members = o.optJSONArray("members")
            if (members != null) for (k in 0 until minOf(members.length(), 50)) {
                val mid = members.optInt(k, 0)
                if (mid > 0 && mid !in fam.memberIds) fam.memberIds.add(mid)
            }
            g.families.add(fam)
        }
        val rels = root.optJSONArray("relationships")
        if (rels != null) for (j in 0 until minOf(rels.length(), 1000)) {
            val o = rels.optJSONObject(j) ?: continue
            val a = o.optInt("a", 0); val b = o.optInt("b", 0)
            if (a <= 0 || b <= 0 || a == b) continue
            if (g.relationshipBetween(a, b) != null) continue
            g.relationships.add(Relationship(a, b,
                enumValue(o.opt("kind"), RelationKind.FRIEND)).apply {
                affinity = o.optInt("affinity", 50).coerceIn(-100, 100)
            })
        }
        val loans = root.optJSONArray("loans")
        val loanIds = hashSetOf<Int>()
        if (loans != null) for (j in 0 until loans.length()) {
            val o = loans.getJSONObject(j)
            val id = o.optInt("id", 0)
            if (id <= 0 || !loanIds.add(id)) continue
            val principal = o.savedInt("principal", 0).coerceIn(0, 10_000_000)
            g.loans.add(Loan(id, cleanName(o.optString("lender", "মহাজন"), 40).ifEmpty { "মহাজন" },
                principal, o.savedInt("balance", principal).coerceIn(0, 20_000_000)).apply {
                interestPctPerMonth = o.optInt("interestPct", 10).coerceIn(0, 100)
                takenYear = o.optInt("takenYear", 1).coerceIn(1, 999)
                takenMonth = o.optInt("takenMonth", 0).coerceIn(0, 11)
                takenDay = o.optInt("takenDay", 1).coerceIn(1, 30)
                dueYear = o.optInt("dueYear", takenYear).coerceIn(1, 999)
                dueMonth = o.optInt("dueMonth", 3).coerceIn(0, 11)
                dueDay = o.optInt("dueDay", 1).coerceIn(1, 30)
                active = o.optBoolean("active", balance > 0)
            })
        }
        val choices = root.optJSONArray("storyChoices")
        if (choices != null) for (j in 0 until minOf(choices.length(), 500)) {
            val o = choices.optJSONObject(j) ?: continue
            val id = takeSafe(o.optString("id", ""), 64)
            if (id.isEmpty() || g.hasChoice(id)) continue
            g.storyChoices.add(StoryChoiceRecord(id,
                o.optInt("chapter", 0).coerceIn(0, 99),
                takeSafe(o.optString("choiceId", ""), 64)).apply {
                year = o.optInt("year", 1).coerceIn(1, 999)
                month = o.optInt("month", 0).coerceIn(0, 11)
                day = o.optInt("day", 1).coerceIn(1, 30)
            })
        }
        val achs = root.optJSONArray("achievements")
        if (achs != null) for (j in 0 until minOf(achs.length(), 200)) {
            val o = achs.optJSONObject(j) ?: continue
            val id = takeSafe(o.optString("id", ""), 64)
            if (id.isEmpty() || g.achievements.any { it.id == id }) continue
            val label = Achievements.CATALOG.firstOrNull { it.first == id }?.second ?: id
            g.achievements.add(Achievement(id, label).apply {
                unlocked = o.optBoolean("unlocked", false)
                progress = o.optInt("progress", 0).coerceIn(0, 1_000_000)
                unlockedYear = o.optInt("uy", 0).coerceIn(0, 999)
                unlockedMonth = o.optInt("um", 0).coerceIn(0, 11)
                unlockedDay = o.optInt("ud", 0).coerceIn(0, 30)
            })
        }
        val st = root.optJSONObject("settings")
        if (st != null) {
            g.settings.soundOn = st.optBoolean("soundOn", true)
            g.settings.ambientOn = st.optBoolean("ambientOn", true)
            g.settings.sfxVolume = finite(st.optDouble("sfxVolume", 0.8), 0.8f)
            g.settings.ambientVolume = finite(st.optDouble("ambientVolume", 0.5), 0.5f)
            g.settings.particleQuality = st.optInt("particleQuality", 1)
            g.settings.showWeatherHud = st.optBoolean("showWeatherHud", true)
            g.settings.language = enumValue(st.opt("language"), Lang.BN)
            g.settings.avatarId = st.optInt("avatarId", 0)
            g.settings.vibrationOn = st.optBoolean("vibrationOn", true)
            g.settings.fontScale = finite(st.optDouble("fontScale", 1.0), 1f)
            g.settings.tutorialDone = st.optBoolean("tutorialDone", false)
            g.settings.tutorialStep = st.optInt("tutorialStep", 0)
            g.settings.dailyLastClaimDay = st.optLong("dailyLastClaimDay", -1L)
            g.settings.dailyStreak = st.optInt("dailyStreak", 0)
            g.settings.dailyTotalClaims = st.optInt("dailyTotalClaims", 0)
            g.settings.sanitise()
        }
        val w = root.optJSONObject("weather")
        if (w != null) {
            g.weather.kind = enumValue(w.opt("kind"), WeatherKind.CLOUDY)
            g.weather.cloudCover = finite(w.optDouble("cloudCover", 0.4), 0.4f)
            g.weather.rainIntensity = finite(w.optDouble("rainIntensity", 0.0), 0f)
            g.weather.windDirRad = finite(w.optDouble("windDirRad", 0.6), 0.6f)
            g.weather.windSpeed = finite(w.optDouble("windSpeed", 2.5), 2.5f)
            g.weather.temperatureC = finite(w.optDouble("temperatureC", 29.0), 29f)
            g.weather.humidity = finite(w.optDouble("humidity", 0.6), 0.6f)
            g.weather.changeTimer = finite(w.optDouble("changeTimer", 30.0), 30f)
            g.weather.sanitise()
        }
        // Player meta (absent in older saves -> starter defaults)
        val savedMapId = takeSafe(root.optString("mapId", Maps.CATALOG[0].id), 40)
        g.mapId = if (Maps.CATALOG.any { it.id == savedMapId }) savedMapId else Maps.CATALOG[0].id
        g.xp = root.optInt("xp", 0).coerceIn(0, 10_000_000)
        g.level = maxOf(root.optInt("level", 1).coerceIn(1, 99), Levels.levelFor(g.xp))
        val used = root.optJSONArray("usedPromoCodes")
        if (used != null) for (j in 0 until minOf(used.length(), 200)) {
            val c = PromoCodes.normalise(used.optString(j, ""))
            if (c.isNotEmpty()) g.usedPromoCodes.add(c)
        }
        // v0.2.5/v0.2.6 সেভে ব্যবহৃত কোডের তালিকা ছিল "promo" নামে —
        // আপগ্রেডে সেই তালিকা হারালে একই কোড আবার চলত, তাই দুটোই পড়া হয়।
        val legacyUsed = root.optJSONArray("promo")
        if (legacyUsed != null) for (j in 0 until minOf(legacyUsed.length(), 200)) {
            val c = PromoCodes.normalise(legacyUsed.optString(j, ""))
            if (c.isNotEmpty()) g.usedPromoCodes.add(c)
        }
        val owned = root.optJSONArray("ownedMaps")
        if (owned != null) for (j in 0 until minOf(owned.length(), 50)) {
            val m = takeSafe(owned.optString(j, ""), 40)
            if (Maps.CATALOG.any { it.id == m }) g.ownedMaps.add(m)
        }
        g.ownedMaps.add(g.mapId)
        parseEconomyStory(root, g)
    }

    /**
     * D/E অবস্থা (অংশ ৩): পুরনো সেভে না থাকলে ডিফল্ট — গ্রাম অক্ষত।
     * প্রতিটা মান range-check করা; অজানা enum নাম উপেক্ষা করা হয়।
     */
    private fun parseEconomyStory(root: JSONObject, g: GameState) {
        val eco = root.optJSONObject("economy")
        if (eco != null) {
            val e = g.economy
            e.reputation = eco.optInt("reputation", 60)
            e.fund = eco.savedInt("fund", 0)
            e.taxRatePct = eco.optInt("taxRatePct", 5)
            e.helpEnabled = eco.optBoolean("helpEnabled", false)
            e.helpGivenTotal = eco.optInt("helpGivenTotal", 0)
            e.businessIncomeMonth = eco.optInt("businessIncomeMonth", 0)
            e.lastTaxMonthAbs = eco.optInt("lastTaxMonthAbs", -1).coerceIn(-1, 100_000)
            e.roadBoostDays = eco.optInt("roadBoostDays", 0)
            e.embankBoostDays = eco.optInt("embankBoostDays", 0)
            e.schoolBoostDays = eco.optInt("schoolBoostDays", 0)
            e.clinicBoostDays = eco.optInt("clinicBoostDays", 0)
            e.tradeNextDayAbs = eco.optInt("tradeNextDayAbs", -1).coerceIn(-1, 1_000_000)
            e.tradeDockedDays = eco.optInt("tradeDockedDays", 0)
            e.tradeHaggle = eco.optInt("tradeHaggle", 0)
            e.tradeFactorPct = eco.optInt("tradeFactorPct", 100)
            e.tradeVisits = eco.optInt("tradeVisits", 0).coerceIn(0, 100_000)
            e.boatRepairDays = eco.optInt("boatRepairDays", 0)
            e.netUses = eco.optInt("netUses", 0)
            e.monopolyDeal = eco.optBoolean("monopolyDeal", false)
            val inv = eco.optJSONObject("inventory")
            if (inv != null) for (item in ShopItem.values()) {
                val n = inv.optInt(item.name, 0)
                if (n > 0) e.inventory[item] = n
            }
            val seedUses = eco.optJSONObject("seedUses")
            if (seedUses != null) for (item in ShopItem.values()) {
                val n = seedUses.optInt(item.name, 0)
                if (n > 0) e.seedUses[item] = n.coerceIn(0, 2)
            }
            val hist = eco.optJSONObject("priceHistory")
            if (hist != null) for (good in Good.values()) {
                val arr = hist.optJSONArray(good.name) ?: continue
                val list = mutableListOf<PricePoint>()
                for (j in 0 until minOf(arr.length(), 30)) {
                    val o = arr.optJSONObject(j) ?: continue
                    list.add(PricePoint(
                        o.optInt("d", 0).coerceIn(0, 1_000_000),
                        o.optInt("p", good.basePrice).coerceIn(1, 100_000)))
                }
                if (list.isNotEmpty()) e.priceHistory[good] = list
            }
            val ledger = eco.optJSONArray("ledger")
            if (ledger != null) for (j in 0 until minOf(ledger.length(), 24)) {
                val o = ledger.optJSONObject(j) ?: continue
                e.ledger.add(LedgerEntry(
                    o.optInt("d", 0).coerceIn(0, 1_000_000),
                    cleanName(o.optString("label", ""), 40),
                    o.optInt("amount", 0).coerceIn(-10_000_000, 10_000_000)))
            }
            e.sanitise()
        }
        val storyObj = root.optJSONObject("story")
        if (storyObj != null) {
            g.story.sceneIndex = storyObj.optInt("sceneIndex", 0)
                .coerceIn(0, StoryArc.SCENES.size)
            g.story.nextCompletion = storyObj.optInt("nextCompletion", -1).takeIf { it in 0 until g.questIndex } ?: -1
            g.story.endingId = takeSafe(storyObj.optString("endingId", ""), 20)
            g.story.endingSeen = storyObj.optBoolean("endingSeen", false)
            val flags = storyObj.optJSONArray("flags")
            if (flags != null) for (j in 0 until minOf(flags.length(), 100)) {
                val f = takeSafe(flags.optString(j, ""), 40)
                if (f.isNotEmpty()) g.story.flags.add(f)
            }
            g.story.sanitise()
            g.story.sceneIndex = g.story.sceneIndex.coerceIn(0, StoryArc.SCENES.size)
        }
    }

    /** v1.2 ব্লক পড়া: প্রতিটা মান range-check, অচেনা enum নাম বাদ। */
    private fun parseV12(root: JSONObject, g: GameState) {
        val o = root.optJSONObject("v12") ?: return
        for (key in listOf("cropStock","cropPrices","tileCrop","tileTree","canalSilt"))
            require(!o.has(key) || o.optJSONObject(key) != null) { "Invalid $key" }
        require(!o.has("canals") || o.optJSONArray("canals") != null) { "Invalid canals" }
        val cs = o.optJSONObject("cropStock")
        if (cs != null) for (c in V12Crop.values()) {
            val n = cs.optInt(c.name, 0)
            if (n > 0) g.v12.cropStock[c] = n.coerceIn(0, 1_000_000)
        }
        val cp = o.optJSONObject("cropPrices")
        if (cp != null) for (c in V12Crop.values()) {
            val n = cp.optInt(c.name, 0)
            if (n > 0) g.v12.cropPrices[c] = n
        }
        fun tileMap(obj: JSONObject?, put: (Int, String) -> Unit) {
            if (obj == null) return
            val keys = obj.keys(); var count = 0
            while (keys.hasNext() && count < GameState.W * GameState.H) {
                val k = keys.next(); count++
                val i = k.toIntOrNull() ?: continue
                if (i in 0 until GameState.W * GameState.H) put(i, obj.optString(k, ""))
            }
        }
        tileMap(o.optJSONObject("tileCrop")) { i, name ->
            V12Crop.values().firstOrNull { it.name == name }?.let { g.v12.tileCrop[i] = it }
        }
        tileMap(o.optJSONObject("tileTree")) { i, name ->
            V12Tree.values().firstOrNull { it.name == name }?.let { g.v12.tileTree[i] = it }
        }
        val canals = o.optJSONArray("canals")
        if (canals != null) for (j in 0 until minOf(canals.length(), GameState.W * GameState.H)) {
            val i = canals.optInt(j, -1)
            if (i in 0 until GameState.W * GameState.H) g.v12.canals.add(i)
        }
        tileMap(o.optJSONObject("canalSilt")) { i, v ->
            v.toIntOrNull()?.let { g.v12.canalSilt[i] = it.coerceIn(0, 100) }
        }
        g.v12.bankSavings = o.savedInt("bankSavings", 0).coerceIn(0, 10_000_000)
        g.v12.bankLoan = o.savedInt("bankLoan", 0).coerceIn(0, 10_000_000)
        g.v12.bankInstalment = o.savedInt("bankInstalment", 0).coerceIn(0, 1_000_000)
        g.v12.bankPrepaid = o.savedInt("bankPrepaid", 0)
        g.v12.bankDueDayAbs = o.savedInt("bankDueDayAbs", -1).coerceIn(-1, 1_000_000)
        g.v12.bankMissed = o.optInt("bankMissed", 0).coerceIn(0, 99)
        g.v12.hasBoat = o.optBoolean("hasBoat", false)
        g.v12.boatDaysLeft = o.optInt("boatDaysLeft", 0).coerceIn(0, 30)
        g.v12.boatPendingIncome = o.savedInt("boatPendingIncome", 0).coerceIn(0, 1_000_000)
        g.v12.boatTrips = o.optInt("boatTrips", 0).coerceIn(0, 1_000_000)
        g.v12.lastDailyAbs = o.optInt("lastDailyAbs", -1).coerceIn(-1, 1_000_000)
        g.v12.sanitise(g)
    }

    fun clear(ctx: Context) = synchronized(fileWriteLock) {
        committed = sequence.incrementAndGet()
        file(ctx).delete()
    }
}
