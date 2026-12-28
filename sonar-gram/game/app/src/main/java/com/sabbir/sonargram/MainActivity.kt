package com.sabbir.sonargram

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.graphics.*
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.ScrollView
import kotlin.math.*

class MainActivity : Activity() {
    private lateinit var gameView: GameView
    private lateinit var entryPanel: ScrollView
    private lateinit var promoPanel: ScrollView
    private lateinit var promoInput: EditText
    private lateinit var charInput: EditText
    private lateinit var playerInput: EditText
    private var entryFirstTime = true
    private val entryLabels = mutableListOf<TextView>()
    private val promoLabels = mutableListOf<TextView>()
    private lateinit var entryButton: Button
    private lateinit var promoButton: Button
    private lateinit var promoCancel: Button

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        installCrashLogger()
        gameView = GameView(this)
        gameView.onLifeStoryRequest = ::showLifeStory
        gameView.onRenameRequest = { showEntry(firstTime = false) }
        gameView.onPromoRequest = {
            refreshPromoTexts()
            promoInput.setText(""); promoPanel.visibility = View.VISIBLE
            promoInput.requestFocus()
        }
        gameView.onExportRequest = {
            try {
                val intent = Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "application/json"
                    putExtra(Intent.EXTRA_TITLE, "sonar-gram-save.json")
                }
                startActivityForResult(intent, REQ_EXPORT)
            } catch (e: Throwable) { gameView.onExportResult(false) }
        }
        gameView.onImportRequest = {
            try {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "*/*"
                }
                startActivityForResult(intent, REQ_IMPORT)
            } catch (e: Throwable) { gameView.onImportText(null) }
        }
        val root = FrameLayout(this)
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false)
            root.setBackgroundColor(0xFF073B39.toInt())
            root.setOnApplyWindowInsetsListener { view, insets ->
                val safe = insets.getInsets(android.view.WindowInsets.Type.systemBars() or
                    android.view.WindowInsets.Type.displayCutout() or android.view.WindowInsets.Type.ime())
                view.setPadding(safe.left, safe.top, safe.right, safe.bottom)
                insets
            }
        }
        root.addView(gameView)
        entryPanel = form(buildEntryPanel())
        root.addView(entryPanel)
        promoPanel = form(buildPromoPanel())
        promoPanel.visibility = View.GONE
        root.addView(promoPanel)
        setContentView(root)
        if (Build.VERSION.SDK_INT >= 33) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT
            ) { if (!handleGameBack()) finishAfterTransition() }
        }
        // Entry screen (v0.2.4): first launch, or an old save without
        // names, asks for the char's name and the player's own name.
        // The village itself is untouched either way.
        if (gameView.needsNames()) showEntry(firstTime = true)
        else entryPanel.visibility = View.GONE
    }

    private fun showLifeStory(book: LifeStories.Book, english: Boolean) {
        val dp = resources.displayMetrics.density
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            val padding = (20 * dp).toInt()
            setPadding(padding, padding, padding, padding)
        }
        for (part in book.parts) {
            column.addView(TextView(this).apply {
                text = if (english) part.stage.en else part.stage.bn
                textSize = 19f
                setTypeface(typeface, Typeface.BOLD)
            })
            column.addView(TextView(this).apply {
                text = part.text
                textSize = 17f
                setTextIsSelectable(true)
                setPadding(0, (6 * dp).toInt(), 0, (20 * dp).toInt())
            })
        }
        AlertDialog.Builder(this).setTitle(book.title).setView(form(column))
            .setPositiveButton(if (english) "Close" else "বন্ধ", null).show()
    }

    private fun form(content: LinearLayout) = ScrollView(this).apply {
        isFillViewport = true
        isClickable = true
        addView(content, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT))
    }

    private fun showEntry(firstTime: Boolean) {
        entryFirstTime = firstTime
        refreshEntryTexts()
        charInput.setText(gameView.currentCharName().ifEmpty { "সোনার চর" })
        playerInput.setText(gameView.currentPlayerName())
        entryPanel.visibility = View.VISIBLE
        charInput.requestFocus()
    }

    /** Bengali name-entry panel over the game: char name + player name.
     *  Empty fields fall back to the default proposals. */
    private fun buildEntryPanel(): LinearLayout {
        val density = resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()
        val panel = LinearLayout(this).apply {
            isClickable = true
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(36), dp(24), dp(36), dp(24))
            setBackgroundColor(0xF20E2A1F.toInt())
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        fun label(text: String, size: Float, color: Int, bold: Boolean = false) =
            TextView(this).apply {
                this.text = text; textSize = size; setTextColor(color)
                gravity = Gravity.CENTER
                if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            }.also { entryLabels.add(it) }
        fun input(hint: String) = EditText(this).apply {
            this.hint = hint
            setHintTextColor(0xFF9DB8A8.toInt()); setTextColor(0xFFFFFFFF.toInt())
            textSize = 20f; gravity = Gravity.CENTER
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            setSingleLine(true)
            setPadding(dp(16), dp(10), dp(16), dp(10))
            layoutParams = LinearLayout.LayoutParams(min(dp(420), (resources.displayMetrics.widthPixels-dp(72)).coerceAtLeast(dp(160))), LinearLayout.LayoutParams.WRAP_CONTENT)
                .apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(6); bottomMargin = dp(14) }
        }
        panel.addView(android.widget.ImageView(this).apply {
            setImageResource(resources.getIdentifier("sg_seal", "drawable", packageName))
            layoutParams = LinearLayout.LayoutParams(dp(64),dp(64))
        })
        panel.addView(label("নতুন চর", 28f, 0xFFFFD166.toInt(), bold = true))
        panel.addView(label("নদীতে জেগে ওঠা চরটার নাম দাও, আর নিজের নামটাও বলো।", 17f, 0xFFE8F3EA.toInt()))
        panel.addView(label("চরের নাম", 16f, 0xFFBFE3C8.toInt(), bold = true))
        charInput = input("যেমন: সোনার চর (খালি রাখলে এটাই হবে)")
        panel.addView(charInput)
        panel.addView(label("তোমার নাম", 16f, 0xFFBFE3C8.toInt(), bold = true))
        playerInput = input("তোমার নিজের নাম (খালি রাখলে: প্রধান)")
        panel.addView(playerInput)
        val enter = Button(this).apply {
            text = "চরে ঢুকো ▸"; textSize = 20f
            setTextColor(0xFF1F2A14.toInt()); setBackgroundColor(0xFFF2B705.toInt())
            layoutParams = LinearLayout.LayoutParams(dp(300), LinearLayout.LayoutParams.WRAP_CONTENT)
                .apply { gravity = Gravity.CENTER_HORIZONTAL }
            setOnClickListener {
                gameView.applyNames(charInput.text.toString(), playerInput.text.toString(), entryFirstTime)
                entryPanel.visibility = View.GONE
            }
        }
        entryButton = enter
        panel.addView(enter)
        return panel
    }

    private fun refreshEntryTexts() {
        if (entryLabels.size >= 4) {
            entryLabels[0].text = gameView.tr("game_title")
            entryLabels[1].text = gameView.tr("entry_sub")
            entryLabels[2].text = gameView.tr("char_name")
            entryLabels[3].text = gameView.tr("entry_player")
        }
        if (::charInput.isInitialized) charInput.hint = gameView.tr("entry_char_hint")
        if (::playerInput.isInitialized) playerInput.hint = gameView.tr("entry_player_hint")
        if (::entryButton.isInitialized) entryButton.text = gameView.tr("entry_enter")
    }

    private fun refreshPromoTexts() {
        if (promoLabels.size >= 2) {
            promoLabels[0].text = gameView.tr("promo_code")
            promoLabels[1].text = gameView.tr("promo_hint")
        }
        if (::promoButton.isInitialized) promoButton.text = gameView.tr("promo_redeem")
        if (::promoCancel.isInitialized) promoCancel.text = gameView.tr("cancel")
    }
    /** Promo-code entry: one code, clear Bengali result either way. */
    private fun buildPromoPanel(): LinearLayout {
        val density = resources.displayMetrics.density
        fun dp(v: Int) = (v * density).toInt()
        val panel = LinearLayout(this).apply {
            isClickable = true
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(dp(36), dp(24), dp(36), dp(24))
            setBackgroundColor(0xF20E2A1F.toInt())
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT)
        }
        fun label(text: String, size: Float, color: Int, bold: Boolean = false) =
            TextView(this).apply {
                this.text = text; textSize = size; setTextColor(color)
                gravity = Gravity.CENTER
                if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            }.also { promoLabels.add(it) }
        panel.addView(label("প্রোমো কোড", 32f, 0xFFFFD166.toInt(), bold = true))
        panel.addView(label("কোডে টাকা, টোকেন বা কাঠ পাওয়া যায়।", 17f, 0xFFE8F3EA.toInt()))
        promoInput = EditText(this).apply {
            hint = "যেমন: SONAR500"
            setHintTextColor(0xFF9DB8A8.toInt()); setTextColor(0xFFFFFFFF.toInt())
            textSize = 22f; gravity = Gravity.CENTER
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
            setSingleLine(true); setPadding(dp(16), dp(10), dp(16), dp(10))
            layoutParams = LinearLayout.LayoutParams(min(dp(420), (resources.displayMetrics.widthPixels-dp(72)).coerceAtLeast(dp(160))), LinearLayout.LayoutParams.WRAP_CONTENT)
                .apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(12); bottomMargin = dp(14) }
        }
        panel.addView(promoInput)
        val redeem = Button(this).apply {
            text = "কোড চালু করো ▸"; textSize = 20f
            setTextColor(0xFF1F2A14.toInt()); setBackgroundColor(0xFFF2B705.toInt())
            layoutParams = LinearLayout.LayoutParams(dp(300), LinearLayout.LayoutParams.WRAP_CONTENT)
                .apply { gravity = Gravity.CENTER_HORIZONTAL }
            setOnClickListener {
                promoPanel.visibility = View.GONE
                gameView.redeemPromo(promoInput.text.toString())
            }
        }
        promoButton = redeem
        panel.addView(redeem)
        val cancel = Button(this).apply {
            text = "বাদ দাও"; textSize = 17f
            setTextColor(0xFFE8F3EA.toInt()); setBackgroundColor(0xFF1C4A34.toInt())
            layoutParams = LinearLayout.LayoutParams(dp(200), LinearLayout.LayoutParams.WRAP_CONTENT)
                .apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(10) }
            setOnClickListener { promoPanel.visibility = View.GONE }
        }
        promoCancel = cancel
        panel.addView(cancel)
        return panel
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri: Uri? = data?.data
        if (resultCode != RESULT_OK || uri == null) {
            if (requestCode == REQ_EXPORT) gameView.onExportResult(false)
            return
        }
        when (requestCode) {
            VillageDesk.IMPORT -> gameView.visitFile(uri)
            REQ_EXPORT -> {
                val ok = try {
                    contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(gameView.exportSaveText().toByteArray(Charsets.UTF_8))
                    } != null
                } catch (e: Throwable) { false }
                gameView.onExportResult(ok)
            }
            REQ_IMPORT -> {
                val text = try {
                    contentResolver.openInputStream(uri)?.use { input ->
                        SaveManager.readImport(input)
                    }
                } catch (e: Throwable) { null }
                gameView.onImportText(text)
            }
        }
    }

    private fun handleGameBack(): Boolean {
        if (promoPanel.visibility == View.VISIBLE) { promoPanel.visibility = View.GONE; return true }
        if (entryPanel.visibility == View.VISIBLE && !entryFirstTime) { entryPanel.visibility = View.GONE; return true }
        return entryPanel.visibility != View.VISIBLE && gameView.onBack()
    }

    @Suppress("DEPRECATION", "OVERRIDE_DEPRECATION")
    override fun onBackPressed() {
        if (!handleGameBack()) super.onBackPressed()
    }

    companion object {
        private const val REQ_EXPORT = 4101
        private const val REQ_IMPORT = 4102
    }

    override fun onResume() {
        super.onResume()
        if (::gameView.isInitialized) gameView.resumeAudio()
    }

    override fun onPause() {
        super.onPause()
        SoundEngine.stopAmbient()
        if (::gameView.isInitialized) { gameView.pauseAudio(); gameView.saveNow() }
    }

    override fun onDestroy() {
        if (::gameView.isInitialized) gameView.closeAudio()
        super.onDestroy()
    }

    /** If anything ever crashes, leave a stack trace in filesDir/crash.log
     *  so the next launch can explain itself instead of dying silently. */
    private fun installCrashLogger() {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            try {
                val sw = java.io.StringWriter()
                error.printStackTrace(java.io.PrintWriter(sw))
                java.io.File(filesDir, "crash.log").writeText(sw.toString())
            } catch (ignored: Throwable) { /* logging must not mask the crash */ }
            previous?.uncaughtException(thread, error)
        }
    }
}

class GameView(ctx: Context) : View(ctx) {
    private var g: GameState = SaveManager.load(ctx) ?: GameState().apply {
        generate()
        val q = Story.quests[0]
        dialogue = q.line; dialogueWho = q.who
    }
    var onLifeStoryRequest: ((LifeStories.Book,Boolean) -> Unit)? = null
    private var deviceConfig = RemoteConfig.DEFAULT
    private var configReady = false
    private var configNoticeShown = false
    private var configNoticeUntil = 0L
    private var configNotice = ""
    private var workerTab = 0
    private val villageAudio = VillageAudio(ctx)
    private var crashRecoveries = 0
    private var frozen = false
    /** Real exception detail for the safety screen / next-launch dialogue,
     *  so a screenshot shows the cause instead of a generic message. */
    private var crashDetail: List<String> = emptyList()
    private var camX = 42f; private var camY = 36f
    private var tilePx = 38f
    private var centered=false
    private fun centre() {
        camX=GameState.W/2f-width/(2f*tilePx); camY=GameState.H/2f-height/(2f*tilePx)
        clampCam(); centered=width>0
    }
    private var residentId:Int?=null
    private var guestMap:GameState?=null
    private var priorCamera=FloatArray(3)
    private var conditions=VillageConditions()
    private var showConditions=false
    private var deskBusy=false
    private var rows=emptyList<Scores.Entry>()
    private val records=ctx.getSharedPreferences("village-records",Context.MODE_PRIVATE)
    private var best=records.getLong("best",0L)
    private fun trackBest() {
        val current=Scores.points(g)
        if(current>best && !saveBlocked) { best=current; records.edit().putLong("best",best).apply() }
    }
    private fun desk():VillageDesk {
        trackBest()
        return VillageDesk(context as Activity,g,saveBlocked,showConditions,{
            showConditions=!showConditions; screen=UiScreen.NONE; invalidate()
        },{ state ->
            adoptState(state); saveBlocked=false; screen=UiScreen.NONE; queueSave(); invalidate()
        },{ state ->
            priorCamera=floatArrayOf(camX,camY,tilePx); guestMap=state; gestures.cancel()
            tilePx=38f; centre(); villageAudio.pause(); invalidate()
        },::queueSave,{ deskBusy=it },rows,best)
    }
    fun visitFile(uri:Uri) { desk().read {
        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { reader ->
            val buf=CharArray(4096); val data=StringBuilder()
            while(true) { val len=reader.read(buf); if(len<0) break; require(data.length+len<=Visits.LIMIT); data.append(buf,0,len) }
            data.toString()
        }
    } }
    private fun leaveVisit() {
        guestMap=null; camX=priorCamera[0]; camY=priorCamera[1]; tilePx=priorCamera[2]
        lastTime=System.nanoTime(); Renderer.release(); resumeAudio(); invalidate()
    }
    private var panels = VillagePanels(g.works) // v1.1 category tools + fold handles
    private var inspectingBoat = false
    private var inspectedWorker: Worker? = null
    private var inspectTile: Pair<Int, Int>? = null // v1.1 tap-to-inspect
    private var inspectExpanded = false // v1.2.1: বিবরণ শুধু চাইলে খুলবে
    private var showTopMenu = false // v1.2.2: ওপরের সব বোতাম এক মেনুতে
    private var showQuestPanel = false // লক্ষ্য প্যানেল মেনু থেকে খুলবে
    // v1.2.2 Minecraft-ধাঁচের বিল্ড: ছুঁলে/টানলে শুধু ভূত-চিহ্ন, তৈরি
    // হবে শুধু 🔨 বিল্ড বোতাম চাপলে — অযাচিত হাতে কিছু তৈরি নয়।
    private val marks = BuildMarks()
    private val ghostTiles get() = marks.tiles
    private var hasDialogueRect = false
    private var pageText: String? = null
    private var dialogueLine = 0
    private var nextLine = 0
    private var selected: Pair<Int, Int>? = null
    private var lastTime = System.nanoTime()
    private var lastDt = 0.016f
    private var saveTimer = 0f
    private var ambientTimer = 2f
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val resourceHud = ResourceHud()
    // Buttons and scratch rects are pooled/reused (v0.2.4): drawUi runs
    // every frame and must not allocate a fresh RectF/Btn set each time.
    private class Btn {
        val rect = RectF(); var label = ""; var action: () -> Unit = {}; var active = false
    }
    private val btnPool = mutableListOf<Btn>()
    private var btnCount = 0
    private fun newBtn(l: Float, t: Float, r: Float, b: Float, label: String,
                       action: () -> Unit, active: Boolean = false): Btn {
        val btn = if (btnCount < btnPool.size) btnPool[btnCount] else Btn().also { btnPool.add(it) }
        btnCount++
        btn.rect.set(l, t, r, b); btn.label = label; btn.action = action; btn.active = active
        return btn
    }
    private val buttons = mutableListOf<Btn>()
    private val tmpRect = RectF()
    private val tmpRect2 = RectF()
    private val helpRect = RectF()
    private val dialogueRectObj = RectF()
    private var showHelp = false
    // H1 (audit v0.2.3): when the save could not be read, autosave is
    // BLOCKED until the player explicitly restores a backup or confirms a
    // fresh start. Recovery never overwrites the old village.
    private var saveBlocked = SaveManager.lastLoadRecovered
    /** Set by the Activity: opens the name-entry panel (help -> rename). */
    var onRenameRequest: (() -> Unit)? = null
    var onPromoRequest: (() -> Unit)? = null
    private var showMaps = false
    private var mapListScroll = 0f // v1.2.1: ম্যাপ তালিকার স্ক্রল
    private var mapListTop = 0f; private var mapListBottom = 0f
    private var mapListContentH = 0f; private var mapListLeft = 0f
    private val mapButtons = mutableListOf<Btn>()
    // D/E পর্দা: বাজার-অর্থনীতি ও গল্পের জার্নাল
    private lateinit var warehouse: Warehouse
    private var contentScroll = 0f
    private var contentLimit = 0f
    private val contentRect = RectF()
    private var contentBtnStart = 0
    private var showEconomy = false
    private var ecoTab = 0
    private var showJournal = false
    private var journalTab = 0
    private val overlayButtons = mutableListOf<Btn>()
    // F পলিশ: অফিসিয়াল পর্দা (প্রধান/বিরতি/প্রোফাইল/সেটিংস/স্লট/…)
    enum class UiScreen { NONE, MAIN, PAUSE, PROFILE, SETTINGS, SLOTS, TUTORIAL, DAILY, CREDITS, WORKERS, WAREHOUSE }
    private var screen: UiScreen = UiScreen.MAIN
    private var screenReturn: UiScreen = UiScreen.PAUSE
    private var profileTab = 0 // v1.2: 0 প্রোফাইল, 1 অর্জন (পড়া যায় এমন বড় লেখা)
    private var topUiBottomPx = 0f // ওপরের UI-র নিচের সীমা (টোস্ট তার নিচে বসে)
    private val inspectRectObj = RectF()
    private var inspectRectShown = false
    private var confirmNewGame = false
    private var confirmLoadSlot = -1
    private var confirmSaveSlot = -1
    private val slotSummaries = mutableMapOf<Int,SaveManager.SlotInfo>()
    private var dailyCheckedThisLaunch = false
    var onExportRequest: (() -> Unit)? = null
    var onImportRequest: (() -> Unit)? = null

    fun tr(key: String, vararg args: Any): String = L10n.tr(g, key, *args)
    private fun en(): Boolean = L10n.isEn(g)
    private fun num(n: Int): String = L10n.num(g, n)
    private fun epochDayToday(): Long = Official.localDay(System.currentTimeMillis(), java.util.TimeZone.getDefault())

    fun exportSaveText(): String = synchronized(g) { SaveManager.exportText(g) }

    fun onExportResult(ok: Boolean) {
        if (ok) { Simulation.say(g, tr("export_done")); SoundEngine.coin() }
        else Simulation.say(g, if (en()) "Export cancelled or failed." else "রপ্তানি বাতিল হয়েছে বা ফাইল লেখা যায়নি।")
        invalidate()
    }

    fun onImportText(text: String?) {
        if (text == null) {
            Simulation.say(g, tr("import_failed")); SoundEngine.error(); invalidate(); return
        }
        if (!saveBlocked && !SaveManager.save(context,g)) { showSaveError(); return }
        val imported = SaveManager.importText(context, text)
        if (imported == null) {
            Simulation.say(g, tr("import_failed")); SoundEngine.error()
        } else {
            adoptState(imported)
            saveBlocked = false
            screen = UiScreen.NONE
            Simulation.say(g, tr("import_done")); SoundEngine.quest()
            queueSave()
        }
        invalidate()
    }

    /** নতুন GameState গ্রহণ (স্লট লোড/আমদানি/ব্যাকআপ): সব বাঁধন হালনাগাদ। */
    private fun adoptState(state: GameState) {
        g = state
        g.applyConfig(deviceConfig)
        panels = VillagePanels(g.works)
        SoundEngine.bind(g.settings)
        refreshAudio(rebind = true)
        g.villagers.forEachIndexed { i, v -> v.wait = i * 0.35f; v.prevX = v.x; v.prevY = v.y }
        selected = null; marks.clear()
        inspectingBoat = false; inspectedWorker = null; inspectTile = null; inspectExpanded = false; inspectRectShown = false
        showTopMenu = false; showQuestPanel = false; confirmAction = null
        centre(); residentId=null; conditions=VillageConditions()
        showHelp = false; showMaps = false; showEconomy = false; showJournal = false
        Simulation.updatePrices(g); Simulation.refreshNeeds(g)
    }

    fun onBack(): Boolean {
        if(guestMap!=null) { leaveVisit(); return true }
        gestures.cancel(); confirmLoadSlot = -1; confirmNewGame = false
        when {
            screen == UiScreen.TUTORIAL -> { Official.skipTutorial(g); screen = UiScreen.NONE; queueSave() }
            screen != UiScreen.NONE && screen != UiScreen.MAIN && screen != UiScreen.PAUSE -> screen = screenReturn
            screen == UiScreen.MAIN -> return false
            screen == UiScreen.PAUSE -> screen = UiScreen.NONE
            showHelp -> { showHelp = false; confirmAction = null }
            showMaps -> showMaps = false
            showEconomy -> showEconomy = false
            showJournal -> showJournal = false
            showTopMenu -> showTopMenu = false
            inspectTile != null -> { inspectTile = null; inspectExpanded = false }
            ghostTiles.isNotEmpty() -> marks.clear()
            panels.selectedKit() != null -> panels.cancel()
            else -> { screenReturn = UiScreen.PAUSE; screen = UiScreen.PAUSE }
        }
        invalidate(); return true
    }

    private fun vibrateTap() {
        if (!g.settings.vibrationOn) return
        try {
            val vib = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
            if (Build.VERSION.SDK_INT >= 26)
                vib.vibrate(VibrationEffect.createOneShot(18L, VibrationEffect.DEFAULT_AMPLITUDE))
            else @Suppress("DEPRECATION") vib.vibrate(18L)
        } catch (e: Throwable) { /* ভাইব্রেশন best-effort */ }
    }

    /** প্রধান মেনু থেকে খেলায় ঢোকা: টিউটোরিয়াল/দৈনিক পুরস্কার ধারাবাহিকভাবে। */
    private fun enterGame() {
        screenReturn = UiScreen.NONE
        screen = UiScreen.NONE
        if (!g.settings.tutorialDone) { screen = UiScreen.TUTORIAL; return }
        if (!dailyCheckedThisLaunch) {
            dailyCheckedThisLaunch = true
            if (Official.dailyAvailable(g, epochDayToday())) screen = UiScreen.DAILY
        }
    }

    private fun startNewGame() {
        // পুরনো গ্রাম আগে ব্যাকআপে, তারপর নতুন চর; সেটিংস/ভাষা/নাম থাকে।
        if (!saveBlocked && !SaveManager.save(context,g)) {
            Simulation.say(g,if (en()) "Backup failed. Village unchanged." else "ব্যাকআপ করা যায়নি। গ্রাম বদলায়নি।")
            return
        }
        val old = g
        val fresh = GameState()
        fresh.generate()
        fresh.charName = old.charName; fresh.playerName = old.playerName
        fresh.settings.language = old.settings.language
        fresh.settings.ambientVolume = old.settings.ambientVolume; fresh.settings.sfxVolume = old.settings.sfxVolume
        fresh.settings.soundOn = old.settings.soundOn
        fresh.settings.ambientOn = old.settings.ambientOn
        fresh.settings.vibrationOn = old.settings.vibrationOn
        fresh.settings.fontScale = old.settings.fontScale
        fresh.settings.particleQuality = old.settings.particleQuality
        fresh.settings.avatarId = old.settings.avatarId
        fresh.settings.showWeatherHud = old.settings.showWeatherHud
        fresh.settings.dailyLastClaimDay = old.settings.dailyLastClaimDay
        fresh.settings.dailyStreak = old.settings.dailyStreak
        fresh.settings.dailyTotalClaims = old.settings.dailyTotalClaims
        fresh.dialogue = Official.questLine(fresh, 0)
        fresh.dialogueWho = Official.questWho(fresh, 0); fresh.dialogueKind = 0
        if (!SaveManager.startFresh(context,fresh)) { showSaveError(); return }
        adoptState(fresh)
        saveBlocked = false; confirmNewGame = false
        dailyCheckedThisLaunch = true
        screen = if (g.settings.tutorialDone) UiScreen.NONE else UiScreen.TUTORIAL
        queueSave()
    }

    fun redeemPromo(raw: String) {
        val result = synchronized(g) { Simulation.redeemPromo(g, raw) }
        Simulation.say(g, result.message)
        if (result.success) SoundEngine.coin() else SoundEngine.error()
        if (result.success) queueSave()
        invalidate()
    }
    fun needsNames(): Boolean = !g.namesChosen
    fun currentCharName(): String = g.charName
    fun currentPlayerName(): String = g.playerName

    /** Apply entry-screen names (v0.2.4): cleaned, length-capped, empty
     *  falls back to the default proposals, persisted in the save. */
    fun applyNames(charRaw: String, playerRaw: String, firstTime: Boolean) {
        g.charName = cleanName(charRaw).ifEmpty { if (en()) "Sonar Char" else "সোনার চর" }
        g.playerName = cleanName(playerRaw).ifEmpty { tr("chief") }
        if (saveBlocked) {
            // Recovery decision still pending: keep the recovery dialogue,
            // names live in memory and save once the player decides.
            Simulation.say(g, if (en())
                "Names set: ${g.charName} · ${g.playerName}. They will save once you decide about the save."
            else "নাম ঠিক হলো: ${g.charName} · ${g.playerName}। সেভের সিদ্ধান্ত নিলেই নাম দুটোও সেভ হবে।")
        } else if (firstTime) {
            g.dialogue = Official.welcome(g)
            g.dialogueWho = if (en()) "Old Rahim" else "বুড়ো রহিম"; g.dialogueKind = 0
            screen = UiScreen.MAIN
            queueSave()
        } else {
            Simulation.say(g, if (en())
                "Names changed: the char is now ${g.charName}, chief ${g.playerName}."
            else "নাম বদলে গেল: চর এখন ${g.charName}, প্রধান ${g.playerName}।")
            queueSave()
        }
        invalidate()
    }
    private var confirmAction: String? = null // "restore" | "fresh"
    private var lastTapX = 0f; private var lastTapY = 0f
    private val helpButtons = mutableListOf<Btn>()
    // dp-based UI scale: layout constants were tuned at density 2.0.
    private val u: Float get() {
        val base = (resources.displayMetrics.density / 2f).coerceIn(.5f,1.7f)
        if (width<=0 || height<=0) return base
        val overlay = screen != UiScreen.NONE || showHelp || showMaps || showEconomy || showJournal
        return minOf(base,height/(if (overlay) 860f else 710f),width/1160f)
    }

    init {
        isFocusable = true
        val configDir = ctx.filesDir
        Thread({
            val offline=Scores.refresh(configDir,Scores.DEFAULT) { null }
            post { rows=offline }
            val cached = RemoteConfig.loadCached(configDir)
            post { applyDeviceConfig(cached) }
            val latest = RemoteConfig.refresh(configDir)
            post { configReady = true; applyDeviceConfig(latest) }
            val board=Scores.refresh(configDir,latest.leaderboardUrl)
            post { rows=board }
        }, "sonargram-config").start()
        SoundEngine.bind(g.settings)
        // Stagger first pathfinding so the first frame is not a BFS stampede.
        g.villagers.forEachIndexed { i, v -> v.wait = i * 0.35f }
        if (SaveManager.lastLoadRecovered) {
            g.dialogue = "আগের সেভটা পড়া যায়নি (${SaveManager.lastLoadError})। তোমার পুরনো গ্রাম মুছে ফেলা হয়নি — " +
                "সেভ আর ব্যাকআপ দুটোই রাখা আছে, আর তুমি সিদ্ধান্ত না নেওয়া পর্যন্ত নতুন কিছু সেভ হবে না। " +
                "মেনুর সাহায্যে গিয়ে \"ব্যাকআপ ফেরত আনো\" চাপলে পুরনো গ্রাম ফিরবে; চাইলে সেখান থেকেই নতুন গ্রামও শুরু করতে পারো।"
            g.dialogueWho = "বুড়ো রহিম"; g.dialogueKind = 0
        } else if (g.migrated) {
            g.dialogue = "নদীতে পলি পড়ে চরটা অনেক বড় হয়েছে! তোমার পুরনো গ্রাম মাঝখানে ঠিকঠাক আছে, " +
                "চারপাশে নতুন জমি। নতুন ফিচারও এসেছে — নিচের টুলবারে পোনা, গোয়াল, নলকূপ, ঘাট, বাঁধ সব পাবে।"
            g.dialogueWho = "বুড়ো রহিম"; g.dialogueKind = 0
            g.migrated = false
            queueSave()
        }
        // Audit blocker 3: a broken inactive village is preserved, and
        // the player is told plainly instead of it vanishing silently.
        if (g.loadWarnings.isNotEmpty() && !SaveManager.lastLoadRecovered) {
            g.dialogue = g.loadWarnings.joinToString("\n")
            g.dialogueWho = "বুড়ো রহিম"; g.dialogueKind = 0
        }
        // If the previous launch crashed, say so plainly (and keep the log
        // file for diagnosis) instead of pretending nothing happened.
        try {
            val log = java.io.File(ctx.filesDir, "crash.log")
            if (log.exists()) {
                val lines = CrashInfo.logLines(log.readText())
                if (lines.isNotEmpty()) {
                    crashDetail = lines
                    // Always show it: previously this was skipped whenever a
                    // quest/migration dialogue was already set, so the cause
                    // never reached the screen. Quest text stays one tap away
                    // on the quest panel.
                    g.dialogue = "আগেরবার গেমে সমস্যা হয়েছিল। কারণ:\n" + lines.joinToString("\n")
                    g.dialogueWho = "সমস্যার বিবরণ (স্ক্রিনশট নাও)"; g.dialogueKind = 0
                }
                log.renameTo(java.io.File(ctx.filesDir, "crash-last.log"))
            }
        } catch (ignored: Throwable) { /* notice is best-effort */ }
        Simulation.updatePrices(g); Simulation.refreshNeeds(g)
    }

    // v1.2 VillageAudio: SoundEngine.village বাঁধা, Activity জীবনচক্রে resume/pause/close।
    private fun refreshAudio(rebind: Boolean = false) =
        villageAudio.update(g, VillageSnapshot.levels(g.settings).let { if(screen==UiScreen.MAIN) it.copy(ambientOn=false,musicOn=false) else it }, rebind)
    fun resumeAudio() {
        if(guestMap!=null) return
        SoundEngine.village = villageAudio
        SoundEngine.bind(g.settings)
        refreshAudio()
        villageAudio.resume()
    }
    fun pauseAudio() = villageAudio.pause()
    fun closeAudio() {
        Renderer.release()
        if (SoundEngine.village === villageAudio) SoundEngine.village = null
        villageAudio.close()
    }

    /** Background save (taps/autosave). Blocked during save recovery (H1). */
    fun queueSave() { if (guestMap==null && !deskBusy && !saveBlocked && !frozen) SaveManager.saveAsync(context, g) }
    /** Synchronous flush on pause/close so nothing is lost. */
    fun saveNow() {
        if (guestMap==null && !deskBusy && !saveBlocked && !frozen && !SaveManager.save(context,g)) showSaveError()
    }
    private fun showSaveError() = Simulation.say(g,if (en()) "Save failed. Check free space or export a copy."
        else "সেভ করা যায়নি। খালি জায়গা দেখুন বা সেভ রপ্তানি করুন।")

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (frozen) {
            // Second failure after a recovery: stop the loop and show the
            // REAL exception (class, message, first stack frames) so one
            // screenshot identifies the cause. Drawing here is deliberately
            // minimal and guarded — it must never throw itself.
            try {
                paint.shader = null
                paint.style = Paint.Style.FILL; paint.color = 0xFF0E2A1F.toInt()
                canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
                val w = max(1, width).toFloat(); val h = max(1, height).toFloat()
                text(canvas, "গেমে একটা সমস্যা হয়েছে। অ্যাপটা বন্ধ করে আবার খোলো — সেভ নিরাপদ আছে।",
                    w / 2f, 64f * u, 28f, Color.WHITE, true, Paint.Align.CENTER)
                text(canvas, "নিচের লেখাটার স্ক্রিনশট নাও — এটাই আসল কারণ:",
                    w / 2f, 108f * u, 24f, 0xFFFFD166.toInt(), false, Paint.Align.CENTER)
                paint.typeface = Typeface.MONOSPACE
                val detail = crashDetail.ifEmpty { listOf("(কারণ লেখা যায়নি)") }
                val font = min(21f, max(13f, w / 78f))
                var ly = 156f * u
                for (line in detail) {
                    if (ly > h - 24f * u) break
                    text(canvas, line, 28f * u, ly, font, 0xFFFFE9B8.toInt())
                    ly += font * 1.5f * u
                }
                paint.typeface = Typeface.DEFAULT
            } catch (ignored: Throwable) { /* safety screen must not throw */ }
            return
        }
        if (width <= 0 || height <= 0) { postInvalidateOnAnimation(); return }
        try {
            val now = System.nanoTime()
            if(!centered) centre()
            guestMap?.let { view ->
                try {
                    Renderer.load(context,view); Renderer.draw(canvas,view,camX,camY,tilePx,width,height,null)
                    panel(canvas,10f*u,10f*u,550f*u,98f*u,0xef114632.toInt())
                    text(canvas,g.words("← ফিরে যান · শুধু দেখার গ্রাম","← Return · Read-only visit"),28f*u,66f*u,28f,Color.WHITE,true)
                } catch(e:Exception) { leaveVisit(); Simulation.say(g,g.words("গ্রাম দেখা যায়নি।","Unable to show village.")) }
                return
            }
            val previousFrame = lastTime
            val dt = finiteClamp((now - lastTime) / 1e9f, 0.016f, 0f, 0.5f)
            lastDt = dt
            lastTime = now
            // Tell the engine where the camera looks (particle budget)
            // and keep the ambient bed following weather/daylight.
            g.viewCentreX = camX + width / (2f * tilePx)
            g.viewCentreY = camY + height / (2f * tilePx)
            g.viewTilesW = width / tilePx; g.viewTilesH = height / tilePx
            val overlayOpen = screen != UiScreen.NONE || showHelp || showMaps ||
                showEconomy || showJournal
            if (!overlayOpen && g.speed != 0) synchronized(g) {
                // Preserve elapsed time on slower phones without a single oversized physics step.
                val steps = max(1,ceil(dt/.10f).toInt())
                repeat(steps) { Simulation.tick(g,dt/steps) }
            }
            else g.messageTime = max(0f,g.messageTime - finiteClamp((now-previousFrame)/1e9f,dt,0f,1f))
            ambientTimer += dt
            if (ambientTimer > 1f) {
                ambientTimer = 0f; trackBest()
                refreshAudio()
                SoundEngine.updateAmbient(g.weather.rainIntensity, DayNight.daylight(g.dayFraction,g.month))
            }
            saveTimer += dt
            if (saveTimer > 12f) { saveTimer = 0f; if (SaveManager.writeFailed) showSaveError(); queueSave() }
            if(screen==UiScreen.MAIN) Renderer.release() else Renderer.load(context,g)
            if (screen != UiScreen.MAIN) Renderer.draw(canvas, g, camX, camY, tilePx, width, height, selected)
            if(!overlayOpen) {
                conditions.draw(canvas,g,camX,camY,tilePx,showConditions)
                val fair=Festivals.today(g)
                if(showConditions || fair!=null) {
                    val label=if(showConditions) g.words("বেগুনি ভিড় · সবুজ/খয়েরি পলি % · লাল বন্ধ  প পলি / শু শুকনো / বাঁ বাঁধ / ঘা ঘাট নেই","Purple crowd · Teal/brown silt % · Red blocked  S silt / D dry / B barrier / P no port")
                        else fair!!.name.inGame(g)+g.words(" ★ বিরতি → গ্রাম খাতা → উৎসবপঞ্জি"," ★ Pause → Village desk → Festivals")
                    panel(canvas,100*u,118*u,width-100*u,161*u,0xe1122a28.toInt())
                    text(canvas,label,width/2f,147*u,fitSize(label,width-230*u,23f,14f),Color.WHITE,true,Paint.Align.CENTER)
                }
            }
            drawUi(canvas)
        } catch (e: Throwable) {
            crashDetail = CrashInfo.detailLines(e)
            // Safety net: a bad state must never take the whole app down.
            // Log it, back the save up, and restart from a fresh village.
            try {
                val sw = java.io.StringWriter()
                e.printStackTrace(java.io.PrintWriter(sw))
                java.io.File(context.filesDir, "crash.log").writeText(sw.toString())
            } catch (ignored: Throwable) { /* best effort */ }
            // H1: freeze with the real cause. NEVER replace the village or
            // save over the old save from a crash path — the player's save
            // stays exactly as it was; reopening the app retries cleanly,
            // and the help screen can restore a backup if needed.
            crashRecoveries++
            frozen = true
            postInvalidateOnAnimation()
            return
        }
        // Paused: animations are frozen anyway — redraw at 4fps instead of
        // burning battery at 60fps (audit v0.2.3 #3). Touch invalidates.
        if ((g.speed == 0 || screen != UiScreen.NONE || showHelp || showMaps || showEconomy || showJournal)) postInvalidateDelayed(250)
        else postInvalidateOnAnimation()
    }

    private fun text(c: Canvas, s: String, x: Float, y: Float, size: Float, color: Int, bold: Boolean = false, align: Paint.Align = Paint.Align.LEFT) {
        if (s.isEmpty() || !x.isFinite() || !y.isFinite()) return
        paint.style = Paint.Style.FILL; paint.color = color
        paint.textSize = finiteClamp(size * u * g.settings.fontScale, 20f, 8f, 140f)
        paint.typeface = if (bold) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        paint.textAlign = align
        c.drawText(s, x, y, paint)
        paint.textAlign = Paint.Align.LEFT
    }
    private fun panel(c: Canvas, l: Float, t: Float, r: Float, b: Float, fill: Int, radius: Float = 18f) {
        if (!l.isFinite() || !t.isFinite() || !r.isFinite() || !b.isFinite()) return
        tmpRect.set(min(l, r), min(t, b), max(l, r), max(t, b))
        val rad = finiteClamp(radius * u, 12f, 0f, 96f)
        paint.style = Paint.Style.FILL; paint.color = fill
        c.drawRoundRect(tmpRect, rad, rad, paint)
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 1.6f * u
        paint.color = Color.argb(90, 255, 209, 102)
        c.drawRoundRect(tmpRect, rad, rad, paint)
        paint.style = Paint.Style.FILL
    }
    private fun panel(c: Canvas, r: RectF, fill: Int, radius: Float = 18f) =
        panel(c, r.left, r.top, r.right, r.bottom, fill, radius)

    /** লেখা বোতামের ভেতরে ধরাতে ফন্ট মাপ কমায় — দুই ভাষাতেই কাটে না। */
    private fun fitSize(label: String, maxW: Float, base: Float,
                        minSize: Float = 12f): Float {
        if (label.isEmpty() || maxW <= 0) return base
        paint.typeface = Typeface.DEFAULT_BOLD
        var size = base
        paint.textSize = size * u * g.settings.fontScale
        while (size > minSize && paint.measureText(label) > maxW) {
            size -= 1f
            paint.textSize = size * u * g.settings.fontScale
        }
        return if (paint.measureText(label) > maxW) size * maxW / paint.measureText(label) else size
    }

    /** Draw each button and register the same rectangle for taps. */
    private fun menuBtn(c: Canvas, x: Float, y: Float, w: Float, h: Float,
                        label: String, action: () -> Unit,
                        primary: Boolean = false, active: Boolean = false) {
        val btn = newBtn(x, y, x + w, y + h, label, { vibrateTap(); action() }, active)
        panel(c, btn.rect, when {
            primary || active -> 0xFFF2B705.toInt()
            else -> Color.argb(235, 28, 74, 52)
        }, 16f)
        text(c, label, btn.rect.centerX(), btn.rect.centerY() + 8f * u,
            fitSize(label, w - 20f * u, 23f),
            if (primary || active) 0xFF1F2A14.toInt() else Color.WHITE,
            true, Paint.Align.CENTER)
        overlayButtons.add(btn)
    }

    private fun screenPanel(c: Canvas, wDp: Float = 860f): RectF {
        val hw = min(wDp * u, width - 32f * u)
        val r = RectF(width / 2f - hw / 2, 56f * u, width / 2f + hw / 2, height - 40f * u)
        panel(c, r, Color.argb(248, 12, 40, 28), 24f)
        return r
    }

    private fun drawAvatar(c: Canvas, cx: Float, cy: Float, radius: Float, avatarId: Int) {
        val a = Official.avatar(avatarId)
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(255, 28, 94, 60)
        c.drawCircle(cx, cy, radius, paint)
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 3f * u
        paint.color = 0xFFFFD166.toInt(); c.drawCircle(cx, cy, radius, paint)
        paint.style = Paint.Style.FILL
        // কাঁধ/পোশাক
        paint.color = a.shirt
        tmpRect2.set(cx - radius * 0.62f, cy + radius * 0.28f, cx + radius * 0.62f, cy + radius * 0.98f)
        c.drawRoundRect(tmpRect2, radius * 0.4f, radius * 0.4f, paint)
        // মুখ
        paint.color = a.skin
        c.drawCircle(cx, cy - radius * 0.12f, radius * 0.42f, paint)
        // চোখ ও হাসি
        paint.color = 0xFF2A1A10.toInt()
        c.drawCircle(cx - radius * 0.15f, cy - radius * 0.16f, radius * 0.045f, paint)
        c.drawCircle(cx + radius * 0.15f, cy - radius * 0.16f, radius * 0.045f, paint)
        paint.style = Paint.Style.STROKE; paint.strokeWidth = radius * 0.05f
        tmpRect2.set(cx - radius * 0.16f, cy - radius * 0.10f, cx + radius * 0.16f, cy + radius * 0.14f)
        c.drawArc(tmpRect2, 15f, 150f, false, paint)
        paint.style = Paint.Style.FILL; paint.color = a.hat
        when (a.hatKind) {
            1 -> { // টুপি
                tmpRect2.set(cx - radius * 0.44f, cy - radius * 0.62f, cx + radius * 0.44f, cy - radius * 0.30f)
                c.drawRoundRect(tmpRect2, radius * 0.3f, radius * 0.3f, paint)
            }
            2 -> { // গামছা/পাগড়ি
                tmpRect2.set(cx - radius * 0.46f, cy - radius * 0.58f, cx + radius * 0.46f, cy - radius * 0.34f)
                c.drawRoundRect(tmpRect2, radius * 0.24f, radius * 0.24f, paint)
                paint.color = 0xFFFFFFFF.toInt()
                c.drawCircle(cx + radius * 0.30f, cy - radius * 0.46f, radius * 0.09f, paint)
            }
            3 -> { // খড়ের টুপি
                tmpRect2.set(cx - radius * 0.72f, cy - radius * 0.48f, cx + radius * 0.72f, cy - radius * 0.30f)
                c.drawOval(tmpRect2, paint)
                tmpRect2.set(cx - radius * 0.36f, cy - radius * 0.70f, cx + radius * 0.36f, cy - radius * 0.38f)
                c.drawRoundRect(tmpRect2, radius * 0.3f, radius * 0.3f, paint)
            }
            4 -> { // ওড়না
                paint.style = Paint.Style.STROKE; paint.strokeWidth = radius * 0.20f
                tmpRect2.set(cx - radius * 0.50f, cy - radius * 0.62f, cx + radius * 0.50f, cy + radius * 0.38f)
                c.drawArc(tmpRect2, 180f, 180f, false, paint)
                paint.style = Paint.Style.FILL
            }
        }
    }

    /** v1.2.2: খাল পর্দায় আঁকা — আগে কাটা হলেও দেখা যেত না,
     *  তাই মনে হতো লজিক কাজ করছে না। যুক্ত টাইলে একটানা পানির ধারা। */
    private fun drawUi(c: Canvas) {
        // All layout constants are in design units tuned at density 2.0;
        // every coordinate is multiplied by u (dp scale, v0.2.4) so the UI
        // keeps its proportions on any density. Buttons/RectFs are pooled.
        btnCount = 0
        buttons.clear(); helpButtons.clear(); mapButtons.clear(); overlayButtons.clear()
        if (screen == UiScreen.MAIN) {
            topUiBottomPx = 0f
            drawMainMenu(c)
            drawToast(c)
            return
        }
        val ink = Color.argb(215, 10, 38, 28)
        val gold = 0xFFFFD166.toInt()
        val mapOnly = g.works.panels.mapOnly
        val hudFolded = g.works.panels.hidden(FoldPanels.Part.HUD)
        inspectRectShown = false
        // ---- v1.2 HUD: বাঁয়ে নাম/তারিখ, ডানে সম্পদের চিপ, শেষে নামসহ ভাঁজ বোতাম।
        // ঠাসাঠাসি এক লাইনের বদলে চিপে ভাগ করা, লেখা কাটে না।
        var belowHudY = 10f * u
        if (!mapOnly && hudFolded) {
            buttons.add(newBtn(10f * u, 10f * u, 340f * u, 74f * u,
                FoldPanels.unfoldLabel(FoldPanels.Part.HUD, en()) +
                    if (en()) " · buttons" else " · বোতাম",
                { g.works.panels.show(FoldPanels.Part.HUD); queueSave() }))
            belowHudY = 82f * u
        } else if (!mapOnly) {
            val hudH = 96f * u
            panel(c, 10f * u, 10f * u, width - 10f * u, 10f * u + hudH, ink)
            val month = g.month.coerceIn(0, Story.months.size - 1)
            val leftW = min(600f * u, width * 0.38f)
            val charName = takeSafe(g.charName.ifEmpty { tr("game_title") }, 20)
            text(c, charName, 24f * u, 40f * u,
                fitSize(charName, leftW - 20f * u, 30f, 18f), gold, true)
            val weatherHud = if (g.settings.showWeatherHud) " · ${WeatherSystem.describeBn(g)}" else ""
            val fridayMark = when {
                Haat.today(g) -> if (en()) " · Haat" else " · হাট"
                Living.isFriday(g) -> " · " + tr("friday")
                else -> ""
            }
            val minute = g.clockSeconds.toInt()
            val time = num(minute/60)+":"+(if (minute%60<10) num(0) else "")+num(minute%60)
            val dateLine = "${num(g.day)} ${L10n.monthLabel(g, month)} · " +
                "${L10n.seasonLabel(g, month)} · $time ${L10n.clockLabel(g, g.dayFraction)}$fridayMark$weatherHud"
            text(c, dateLine, 24f * u, 68f * u,
                fitSize(dateLine, leftW - 20f * u, 21f, 15f), Color.WHITE)
            val chiefLine = "${tr("chief")}: ${takeSafe(g.playerName.ifEmpty { tr("chief") }, 16)}" +
                " · ${tr("level", num(g.level))}"
            text(c, chiefLine, 24f * u, 94f * u,
                fitSize(chiefLine, leftW - 20f * u, 20f, 15f), 0xFFBFE3C8.toInt())
            val foldW = 148f * u
            val chipsX = 18f * u + leftW
            val chipsW = width - 10f * u - foldW - 12f * u - chipsX
            resourceHud.draw(c,g,u,chipsX,chipsW)
            // HUD-তে ছুঁলে আজকের বাজার দর (ভাঁজ বোতামের জায়গা বাদে)
            buttons.add(newBtn(10f * u, 10f * u, width - 10f * u - foldW, 10f * u + hudH, "", {
                val (arrow, pct) = Economy.trend(g, Good.RICE)
                Simulation.say(g, if (en())
                    "Today's prices: rice ${num(g.ricePrice)} taka/maund $arrow${num(pct)}% · vegetables ${num(g.vegPrice)} · mustard ${num(g.mustardPrice)} · fish ${num(g.fishPrice)} taka/basket. Details in the Market button."
                else "আজকের বাজার দর: ধান ${num(g.ricePrice)} টাকা/মণ $arrow${num(pct)}% · সবজি ${num(g.vegPrice)} · সরিষা ${num(g.mustardPrice)} · মাছ ${num(g.fishPrice)} টাকা/ঝুড়ি। বিস্তারিত বাজার বোতামে।")
            }))
            belowHudY = 10f * u + hudH + 10f * u
        }
        // ---- v1.2.2: ওপরে একটাই মেনু বোতাম; বিরতি/মানচিত্র/প্রোমো/
        // সাহায্য/গতি/লক্ষ্য/বাজার/গল্প সব মেনুর ভিতরে, পর্দা ফাঁকা। ----
        val questW = min(470f * u, width * 0.42f)
        var leftBottomY = belowHudY
        if (!mapOnly && !showTopMenu && g.dialogue == null && showQuestPanel && g.questIndex in Story.quests.indices) {
            val hasComplaint = g.complaint.isNotEmpty()
            val goalLines = layoutLines(tr("goal", Official.questGoal(g, g.questIndex)),
                questW - 32f * u, 23f, maxLines = 2)
            val needLines = if (hasComplaint) layoutLines(tr("need_label", g.complaint),
                questW - 32f * u, 22f, maxLines = 2) else emptyList()
            val panelH = (52f + goalLines.size * 32f + 34f +
                needLines.size * 30f + 14f) * u
            panel(c, 10f * u, belowHudY, 10f * u + questW, belowHudY + panelH,
                Color.argb(215, 16, 52, 38))
            buttons.add(newBtn(10f * u + questW - 128f * u, belowHudY + 8f * u,
                10f * u + questW - 8f * u, belowHudY + 72f * u,
                FoldPanels.foldLabel(en()),
                { showQuestPanel = false }))
            val title = Official.questTitle(g, g.questIndex)
            text(c, title, 26f * u, belowHudY + 40f * u,
                fitSize(title, questW - 156f * u, 25f, 17f), gold, true)
            var qy = belowHudY + 76f * u
            for (ln in goalLines) {
                text(c, ln, 26f * u, qy, 23f, Color.WHITE); qy += 32f * u
            }
            text(c, tr("progress", Official.questProgress(g, g.questIndex)),
                26f * u, qy, 23f, 0xFFBFE3C8.toInt()); qy += 34f * u
            for (ln in needLines) {
                text(c, ln, 26f * u, qy, 22f, 0xFFFFD9A0.toInt()); qy += 30f * u
            }
            buttons.add(newBtn(10f * u, belowHudY, 10f * u + questW, belowHudY + panelH, "", {
                if (g.dialogue == null) {
                    g.dialogue = Official.questLine(g, g.questIndex)
                    g.dialogueWho = Official.questWho(g, g.questIndex); g.dialogueKind = 0
                }
            }))
            leftBottomY = belowHudY + panelH
        }
        var rightBottomY = belowHudY
        if (!mapOnly) {
            val menuW = 148f * u; val menuH = 96f * u
            val menuX = width - 10f * u - menuW
            buttons.add(newBtn(menuX, 10f*u, menuX + menuW, 10f*u + menuH,
                "☰\n" + if (en()) "Menu" else "মেনু",
                { showTopMenu = !showTopMenu }, showTopMenu))
            rightBottomY = 10f*u + menuH
            if (showTopMenu) {
                buttons.subList(0, buttons.lastIndex).clear()
                val speedLabel = when (g.speed) {
                    0 -> if (en()) "⏸\nSpeed: stopped" else "⏸\nগতি: থামা"
                    3 -> if (en()) "⏩\nSpeed 3×" else "⏩\nগতি ৩×"
                    else -> if (en()) "▶\nSpeed 1×" else "▶\nগতি ১×"
                }
                val items: List<Pair<String, () -> Unit>> = listOf(
                    ("🎯\n" + if (en()) "Goal" else "লক্ষ্য") to {
                        showQuestPanel = !showQuestPanel; showTopMenu = false
                        if (g.questIndex !in Story.quests.indices) Simulation.say(g,
                            if (en()) "All goals complete." else "সব লক্ষ্য পূরণ হয়েছে।") },
                    ("☰\n" + tr("pause")) to {
                        showTopMenu = false
                        screenReturn = UiScreen.PAUSE; screen = UiScreen.PAUSE },
                    ("🗺\n" + tr("map_btn")) to { showTopMenu = false; showMaps = true },
                    ("🎟\n" + if (en()) "Promo" else "প্রোমো") to {
                        showTopMenu = false; onPromoRequest?.invoke() },
                    ("❓\n" + if (en()) "Help" else "সাহায্য") to {
                        showTopMenu = false; showHelp = !showHelp },
                    speedLabel to {
                        g.speed = when (g.speed) { 0 -> 1; 1 -> 3; else -> 0 } },
                    ("🧺\n" + tr("market_btn")) to {
                        showTopMenu = false
                        contentScroll = 0f; showEconomy = true; showJournal = false; showHelp = false },
                    ("📖\n" + tr("story_btn")) to {
                        showTopMenu = false
                        contentScroll = 0f; showJournal = true; showEconomy = false; showHelp = false },
                    ("🧑\n" + if (en()) "Workers" else "কর্মী") to {
                        showTopMenu = false; screenReturn = UiScreen.NONE; screen = UiScreen.WORKERS },
                    ("📦\n" + if (en()) "Warehouse" else "গুদাম") to {
                        showTopMenu = false; contentScroll = 0f
                        warehouse = Warehouse(g)
                        screenReturn = UiScreen.NONE; screen = UiScreen.WAREHOUSE },
                    ("👁\n" + if (en()) "Fold all" else "সব ভাঁজ") to {
                        showTopMenu = false; g.works.panels.toggleAll(); queueSave() }
                )
                val cols = 6
                val dropW = min(1140f * u, width - 20f * u)
                val dropX = width - 10f * u - dropW
                val dropY = rightBottomY + 8f * u
                val cellW = (dropW - 24f * u - (cols - 1) * 10f * u) / cols
                val cellH = 96f * u
                val rows = (items.size + cols - 1) / cols
                val dropH = 24f * u + rows * cellH + (rows - 1) * 10f * u
                panel(c, dropX, dropY, dropX + dropW, dropY + dropH,
                    Color.argb(242, 12, 44, 32))
                items.forEachIndexed { i, (label, action) ->
                    val cx = dropX + 12f * u + (i % cols) * (cellW + 10f * u)
                    val cy = dropY + 12f * u + (i / cols) * (cellH + 10f * u)
                    val active = (i == 0 && showQuestPanel) || (i == 5 && g.speed > 0)
                    buttons.add(newBtn(cx, cy, cx + cellW, cy + cellH, label, action, active))
                }
                rightBottomY = dropY + dropH
            }
        }
        topUiBottomPx = max(leftBottomY, rightBottomY)
        // v1.1: category toolbar = VillagePanels (drawn at end of drawUi)
        // draw buttons (selected tool: raised bright-gold, thick white rim, dark bold label, dot)
        for (b in buttons) {
            if (b.label.isEmpty()) continue // invisible tap area (HUD / quest panel)
            tmpRect.set(b.rect.left + 3f * u, b.rect.top + 6f * u,
                b.rect.right - 3f * u, b.rect.bottom - 6f * u)
            if (b.active) tmpRect.top -= 7f * u
            paint.style = Paint.Style.FILL
            if (b.active) { // soft shadow so the selected tool visibly lifts
                paint.color = Color.argb(110, 0, 0, 0)
                tmpRect2.set(tmpRect.left, tmpRect.top + 5f * u, tmpRect.right, tmpRect.bottom + 5f * u)
                c.drawRoundRect(tmpRect2, 14f * u, 14f * u, paint)
            }
            paint.color = if (b.active) 0xFFF2B705.toInt() else Color.argb(232, 28, 74, 52)
            c.drawRoundRect(tmpRect, 14f * u, 14f * u, paint)
            if (b.active) {
                paint.style = Paint.Style.STROKE; paint.strokeWidth = 3.6f * u; paint.color = Color.WHITE
                c.drawRoundRect(tmpRect, 14f * u, 14f * u, paint)
                paint.strokeWidth = 1.6f * u; paint.color = 0xFF8A5A00.toInt()
                tmpRect2.set(tmpRect.left + 3.5f * u, tmpRect.top + 3.5f * u,
                    tmpRect.right - 3.5f * u, tmpRect.bottom - 3.5f * u)
                c.drawRoundRect(tmpRect2, 11f * u, 11f * u, paint)
                paint.style = Paint.Style.FILL; paint.color = 0xFF7A4A12.toInt()
                c.drawCircle(tmpRect.centerX(), tmpRect.bottom - 9f * u, 3.6f * u, paint)
            }
            // v1.2: দুই লাইনের বোতামে ওপরে বড় আইকন, নিচে স্পষ্ট নাম।
            val labelLines = b.label.split("\n")
            if (labelLines.size > 1) {
                val col = if (b.active) 0xFF1F2A14.toInt() else 0xFFE8F3EA.toInt()
                text(c, labelLines[0], tmpRect.centerX(), tmpRect.centerY() - 4f * u,
                    fitSize(labelLines[0], tmpRect.width() - 8f * u, 34f, 20f), col, true, Paint.Align.CENTER)
                text(c, labelLines[1], tmpRect.centerX(), tmpRect.centerY() + 28f * u,
                    fitSize(labelLines[1], tmpRect.width() - 8f * u, 25f, 16f), col, true, Paint.Align.CENTER)
            } else {
                text(c, b.label, tmpRect.centerX(), tmpRect.centerY() + (if (b.active) 6f else 9f) * u,
                    fitSize(b.label, tmpRect.width() - 10f * u, 26f, 16f),
                    if (b.active) 0xFF1F2A14.toInt() else 0xFFE8F3EA.toInt(), true, Paint.Align.CENTER)
            }
        }
        // dialogue box (only taps inside the box advance it; toolbar/map stay usable)
        val dialogueText = g.dialogue.takeIf { worldOpen() && !mapOnly }
        hasDialogueRect = dialogueText != null
        if (g.dialogue == null) pageText = null
        if (dialogueText != null) {
            val choiceScene = StoryArc.pendingChoice(g) // পার্শ্বসিদ্ধান্তসহ
            // v1.2: সংলাপ বাক্স নতুন বড় বারের ওপরে বসে, বার ঢাকে না।
            val boxBottom = height - panels.reservedBottomPx(u) - 12f * u
            if (dialogueText != pageText) { pageText = dialogueText; dialogueLine = 0 }
            val dlgSize = 22f
            val lineH = dlgSize * 1.42f * u * g.settings.fontScale
            val lines = layoutLines(dialogueText,width-226f*u,dlgSize,80)
            val footer = if (choiceScene == null) 52f*u else 128f*u
            val available = max(1, ((boxBottom-180f*u-footer)/lineH).toInt()).coerceAtMost(6)
            val page = lines.drop(dialogueLine).take(available)
            nextLine = (dialogueLine+page.size).takeIf { it < lines.size } ?: 0
            val choices = choiceScene != null && nextLine == 0
            val boxH = 60f*u + page.size*lineH + if (choices) footer else 52f*u
            dialogueRectObj.set(48f*u,boxBottom-boxH,width-122f*u,boxBottom)
            val r = dialogueRectObj
            panel(c,r,Color.argb(238,14,42,30),22f)
            text(c,g.dialogueWho,r.left+28f*u,r.top+40f*u,25f,gold,true)
            page.forEachIndexed { i,line ->
                text(c,line,r.left+28f*u,r.top+48f*u+(i+1)*lineH,dlgSize,Color.WHITE)
            }
            if (choiceScene != null && choices) {
                // E: বড় সিদ্ধান্তের বোতাম — পছন্দ না নিলে দৃশ্য এগোয় না
                val opts = choiceScene.options
                val bw2 = (r.width() - 56f * u - (opts.size - 1) * 14f * u) / opts.size
                opts.forEachIndexed { i, opt ->
                    val label = if (L10n.isEn(g)) opt.labelEn else opt.labelBn
                    val btn = newBtn(r.left + 28f * u + i * (bw2 + 14f * u),
                        r.bottom - 112f * u, r.left + 28f * u + (i + 1) * bw2 + i * 14f * u,
                        r.bottom - 20f * u, label, {
                            val chosen = synchronized(g) { StoryArc.choose(g, opt.id) }
                            if (chosen == null) SoundEngine.error() else {
                                SoundEngine.quest()
                                if (g.story.flags.remove("open_rename")) onRenameRequest?.invoke()
                                queueSave()
                            }
                        })
                    panel(c, btn.rect, 0xFFF2B705.toInt(), 16f)
                    text(c, label, btn.rect.centerX(), btn.rect.centerY() + 9f * u,
                        fitSize(label, bw2 - 20f * u, 25f, 16f),
                        0xFF1F2A14.toInt(), true, Paint.Align.CENTER)
                    overlayButtons.add(btn)
                }
            } else {
                text(c, tr("tap_to_continue"), r.right - 28f * u, r.bottom - 22f * u, 21f,
                    0xFFBFE3C8.toInt(), false, Paint.Align.RIGHT)
            }
        }
        if (showHelp) {
            val hw = min(920f * u, width - 32f * u)
            helpRect.set(width / 2f - hw / 2, 56f * u, width / 2f + hw / 2, height - 40f * u)
            val r = helpRect
            panel(c, r, Color.argb(248, 12, 40, 28), 22f)
            text(c, tr("help_title"), r.left + 30f * u, r.top + 50f * u, 30f, gold, true)
            val lines = Official.helpLines(g)
            val lineH = min(27f, (r.height() / u - 300f) / lines.size).coerceAtLeast(20f)
            lines.forEachIndexed { i, ln ->
                wrapText(c, ln, r.left + 30f * u, r.top + (86f + i * lineH) * u,
                    r.width() - 60f * u, 20f, Color.WHITE, maxLines = 1)
            }
            val profY = r.top + (86f + lines.size * lineH + 8f) * u
            wrapText(c, "${tr("profile")}: ${takeSafe(g.playerName.ifEmpty { tr("chief") }, 14)} · " +
                "${tr("level", num(g.level))} · ${tr("stat_playtime")} ${Official.playTimeText(g)} · " +
                "${tr("stat_earned")} ${L10n.num(g,g.stats.totalEarned)} · " +
                "${tr("achievements")} ${num(g.achievements.count { it.unlocked })}/${num(g.achievements.size)}",
                r.left + 30f * u, profY, r.width() - 60f * u, 20f, 0xFFBFE3C8.toInt(), maxLines = 1)
            val bw3 = (r.width() - 84f * u) / 4f
            val by3 = r.bottom - 150f * u
            menuBtn(c, r.left + 30f * u, by3, bw3, 56f * u, tr("maps_level"), {
                showHelp = false; showMaps = true
            })
            menuBtn(c, r.left + 42f * u + bw3, by3, bw3, 56f * u, tr("profile"), {
                showHelp = false; screenReturn = UiScreen.PAUSE; screen = UiScreen.PROFILE
            })
            menuBtn(c, r.left + 54f * u + bw3 * 2, by3, bw3, 56f * u, tr("settings"), {
                showHelp = false; screenReturn = UiScreen.PAUSE; screen = UiScreen.SETTINGS
            })
            menuBtn(c, r.left + 66f * u + bw3 * 3, by3, bw3, 56f * u, tr("tutorial"), {
                showHelp = false; Official.replayTutorial(g); screen = UiScreen.TUTORIAL; queueSave()
            })
            val by = r.bottom - 80f * u
            if (SaveManager.hasBackup(context)) {
                val label = if (confirmAction == "restore") tr("restore_confirm")
                            else tr("restore_backup")
                menuBtn(c, r.left + 30f * u, by, 410f * u, 56f * u, label, { onRestoreTap() })
            }
            if (saveBlocked) {
                val label = if (confirmAction == "fresh") tr("fresh_confirm")
                            else tr("fresh_start")
                menuBtn(c, r.right - 440f * u, by, 410f * u, 56f * u, label, { onFreshTap() })
                text(c, tr("save_blocked"), r.centerX(), by - 154f * u, 20f,
                    0xFFFFD166.toInt(), true, Paint.Align.CENTER)
            }
            menuBtn(c, r.right - 190f * u, r.top + 12f * u, 160f * u, 56f * u, tr("close"), {
                showHelp = false; confirmAction = null
            })
        }
        if (showMaps) drawMaps(c)
        if (showEconomy) drawEconomy(c)
        if (showJournal) drawJournal(c)
        if (worldOpen()) {
            panels.draw(c, u, lastDt)
            drawGhostAndBuild(c)
            drawZoomButtons(c)
            if (dialogueText == null) drawInspect(c)
        }
        if (screen != UiScreen.NONE) drawOfficialScreen(c)
        if (!showTopMenu) drawToast(c)
        drawConfigNotice(c)
    }

    private fun applyDeviceConfig(value: RemoteConfig) {
        deviceConfig = value
        g.applyConfig(value)
        invalidate()
    }

    private fun drawConfigNotice(c: Canvas) {
        val now = android.os.SystemClock.uptimeMillis()
        if (configReady && !configNoticeShown && g.namesChosen && worldOpen()) {
            configNotice = deviceConfig.announcement(en())
            if (configNotice.isNotEmpty()) {
                configNoticeShown = true
                configNoticeUntil = now + 9000L
            }
        }
        if (now >= configNoticeUntil || !worldOpen()) return
        val w = min(width * .44f, 520f * u)
        val lines = layoutLines(configNotice,w-28f*u,21f,maxLines=8)
        val step = 27f*u*g.settings.fontScale
        val top = topUiBottomPx + 12f*u + if (g.messageTime>0 && g.message.isNotEmpty()) 116f*u else 0f
        panel(c,12f*u,top,12f*u+w,top+18f*u+step*lines.size,Color.argb(230,12,44,32))
        lines.forEachIndexed { i,line -> text(c,line,26f*u,top+step*(i+1),21f,Color.WHITE) }
    }

    private fun drawToast(c: Canvas) {
        // toast message: box height follows the wrapped text (v0.2.4) —
        // one line gets a slim box, three lines a tall one, never clipped.
        if (g.messageTime > 0 && g.message.isNotEmpty()) {
            // v1.2.3: নোটিফিকেশন মাঝখানে নয়, বাঁ পাশে ছোট করে —
            // লেখার মাপ অনুযায়ী, খেলার মাঝখান ঢাকে না।
            val maxTw = min(width * 0.44f, 560f * u)
            val lines = layoutLines(Official.toastText(g, g.message), maxTw - 36f * u, 22f, maxLines = 3)
            paint.textSize = 22f * u * g.settings.fontScale
            paint.typeface = Typeface.DEFAULT
            val textW = lines.maxOfOrNull { paint.measureText(it) } ?: 0f
            val tw = min(maxTw, textW + 36f * u)
            val lineH = 22f * 1.35f * u * g.settings.fontScale
            val boxH = lines.size * lineH + 18f * u
            val left = 12f * u
            val top = if (worldOpen()) topUiBottomPx + 10f*u else 8f*u
            panel(c, left, top, left + tw, top + boxH, Color.argb(225, 12, 44, 32))
            lines.forEachIndexed { i, ln ->
                text(c, ln, left + 18f * u, top + 30f * u + i * lineH, 22f, Color.WHITE)
            }
        }
    }


    /** v1.2.3: ফোকাস বিন্দু স্থির রেখে জুম — পিঞ্চ ও +/− বোতাম দুটোই
     *  এই পথে যায়, টুল/ভূত-চিহ্ন থাকলেও জুম হারায় না। */
    private fun zoomBy(factor: Float, focusX: Float, focusY: Float, dx: Float = 0f, dy: Float = 0f) {
        val old = finiteClamp(tilePx, 64f, 34f, 130f)
        val newPx = Official.CameraMath.zoomedTilePx(old, factor)
        camX = Official.CameraMath.anchoredCam(camX, focusX, old, newPx) - dx / newPx
        camY = Official.CameraMath.anchoredCam(camY, focusY, old, newPx) - dy / newPx
        tilePx = newPx
        clampCam()
    }

    /** v1.2.3: ডান পাশে +/− জুম বোতাম — পিঞ্চ না জানলেও জুম পাওয়া যাবে। */
    private fun drawZoomButtons(c: Canvas) {
        val bw = 96f * u; val bh = 96f * u; val gap = 10f * u
        val bx = width - 12f * u - bw
        val by = 116f * u
        for ((i, label) in listOf("＋", "－").withIndex()) {
            val top = by + i * (bh + gap)
            panel(c, bx, top, bx + bw, top + bh, Color.argb(220, 28, 74, 52), 14f)
            text(c, label, bx + bw / 2f, top + bh * 0.68f, 36f, Color.WHITE,
                true, Paint.Align.CENTER)
            val factor = if (i == 0) 1.3f else 1f / 1.3f
            buttons.add(newBtn(bx, top, bx + bw, top + bh, "",
                { zoomBy(factor, width / 2f, height / 2f) }))
        }
    }

    /** v1.2.2: ভূত-চিহ্ন (জায়গা দেখানো) + Minecraft-ধাঁচের বিল্ড বোতাম।
     *  তৈরি হবে শুধু বোতাম চাপলে; টুল সিলেক্টই থাকবে। */
    private fun drawGhostAndBuild(c: Canvas) {
        val kit = panels.selectedKit()
        if (kit == null || kit == Kit.SELECT || !panels.toolsVisible) return
        tilePx = finiteClamp(tilePx, 64f, 34f, 130f)
        val clip = c.save()
        c.clipRect(0f,116f*u,width.toFloat(),if (hasDialogueRect) dialogueRectObj.top else height-panels.reservedBottomPx(u))
        panels.drawMarks(c,marks,camX,camY,tilePx)
        c.restoreToCount(clip)
        // বিল্ড বোতাম: ডান পাশে, টুল বারের ওপরে বড় করে।
        val bw = 310f * u; val bh = VillagePanels.SEL_H * u
        val bx = width - 12f * u - bw
        val by = height - panels.reservedBottomPx(u)
        val ready = ghostTiles.isNotEmpty()
        panel(c, bx, by, bx + bw, by + bh,
            if (ready) 0xFFF2B705.toInt() else Color.argb(200, 40, 70, 54), 16f)
        if(ready && (panels.ghostProblem!=null || kit.rule==Rule.BUILD)) {
            val f=kit.footprint; val count=ghostTiles.size
            val q=ghostTiles.first().let { ToolCatalog(g.works).preview(kit,it.first,it.second) }
            val hint=num(f.w)+"×"+num(f.h)+" · ৳"+num(count*q.cash)+" · 🪵"+num(count*q.wood)+"  "+panels.ghostProblem.orEmpty()
            panel(c,130*u,by-50*u,width-130*u,by-3*u,if(panels.ghostProblem==null) 0xee105436.toInt() else 0xee8d2026.toInt())
            text(c,hint,width/2f,by-17*u,fitSize(hint,width-290*u,24f,13f),Color.WHITE,true,Paint.Align.CENTER)
        }
        val price = when {
            ghostTiles.size == 1 -> ghostTiles.first().let { " " + panels.costAt(it.first,it.second) }
            ready && (kit == Kit.ROAD || kit == Kit.FARM || kit == Kit.CANAL) -> " · ৳" + num(ghostTiles.size * (if (kit == Kit.CANAL) g.config.canalCostPerTile else kit.cash))
            else -> ""
        }
        val label = if (ready)
            if (en()) "🔨 Build (${num(ghostTiles.size)})$price"
            else "🔨 তৈরি করো (${num(ghostTiles.size)})$price"
        else if (en()) "🔨 Pick a place" else "🔨 জায়গা বাছুন"
        text(c, label, bx + bw / 2f, by + bh * 0.63f,
            fitSize(label, bw - 20f * u, 28f, 17f),
            if (ready) 0xFF1F2A14.toInt() else 0xFFB9C9BE.toInt(), true,
            Paint.Align.CENTER)
        buttons.add(newBtn(bx, by, bx + bw, by + bh, "", {
            if (ghostTiles.isEmpty()) {
                Simulation.say(g, if (en()) "Mark a place on the map first." else "আগে মানচিত্রে জায়গা চিহ্নিত করুন।")
            } else {
                val (done,firstError,message) = synchronized(g) {
                    marks.build(kit) { x,y -> panels.paintAt(x,y) }
                }
                when {
                    done == 1 && firstError.isEmpty() -> Simulation.say(g,message)
                    done > 0 && firstError.isEmpty() -> Simulation.say(g,
                        if (en()) "${kit.en}: ${num(done)} built. Tool stays selected."
                        else "${kit.bn}: ${num(done)}টি তৈরি হয়েছে। টুল সিলেক্টই আছে।")
                    done > 0 -> Simulation.say(g,
                        (if (en()) "${num(done)} built. " else "${num(done)}টি হয়েছে। ") + firstError)
                    else -> Simulation.say(g, firstError)
                }
                if (done > 0) SoundEngine.build() else SoundEngine.error()
                queueSave()
            }
        }))
        if (ready) { // ভূত-চিহ্ন মোছার ছোট বোতাম
            val cw = 96f * u
            panel(c, bx - cw - 10f * u, by, bx - 10f * u, by + bh,
                Color.argb(220, 28, 74, 52), 14f)
            text(c, "✕", bx - cw / 2f - 10f * u, by + bh * 0.64f, 30f,
                Color.WHITE, true, Paint.Align.CENTER)
            buttons.add(newBtn(bx - cw - 10f * u, by, bx - 10f * u, by + bh, "",
                { marks.clear() }))
        }
    }

    /** v1.2: ছোঁয়া বস্তুর বিবরণ প্যানেল — লেখা মোড়ানো (কাটে না), নামসহ
     *  ভাঁজ/বন্ধ বোতাম, ভাঁজ হলে নামের চিপ, আপগ্রেড/মেরামতের বড় বোতাম। */
    private fun drawInspect(c: Canvas) {
        val tile = inspectTile
        val worker = inspectedWorker
        if (worker != null && worker !in g.workers) {
            inspectedWorker = null; inspectTile = null; selected = null; return
        }
        inspectRectShown = false
        if (tile == null || g.works.panels.mapOnly) return
        val bottom = height - panels.reservedBottomPx(u) - 12f * u
        if (g.works.panels.hidden(FoldPanels.Part.DIALOG)) {
            // ভাঁজ অবস্থায় চিপ — ছুঁলেই বিবরণ ফিরবে। (বোতাম-আঁকার লুপের পরে
            // যোগ হয় বলে চেহারা এখানেই আঁকা হয়।)
            val label = FoldPanels.unfoldLabel(FoldPanels.Part.DIALOG, en())
            panel(c, 12f * u, bottom - 84f * u, 312f * u, bottom, 0xFFF2B705.toInt(), 16f)
            text(c, label, 162f * u, bottom - 32f * u,
                fitSize(label, 280f * u, 26f, 16f), 0xFF1F2A14.toInt(), true,
                Paint.Align.CENTER)
            buttons.add(newBtn(12f * u, bottom - 84f * u, 312f * u, bottom, "",
                { g.works.panels.show(FoldPanels.Part.DIALOG); queueSave() }))
            return
        }
        if (!inspectExpanded) {
            // v1.2.2: বিবরণ পাশে ছোট ⓘ বোতামে — ছুঁলেই বড় লেখা নয়।
            val bw = 96f * u; val bh = 96f * u
            val by = bottom - bh
            val bx = width - (if (by < 328f*u) 118f else 12f) * u - bw
            inspectRectObj.set(bx, by, bx + bw, bottom)
            inspectRectShown = true
            panel(c, bx, by, bx + bw, bottom, 0xFFF2B705.toInt(), 14f)
            text(c, "ⓘ", bx + bw / 2f, by + 52f * u, 38f, 0xFF1F2A14.toInt(),
                true, Paint.Align.CENTER)
            val infoLabel = if (en()) "Info" else "বিবরণ"
            text(c, infoLabel, bx + bw / 2f, by + 81f * u,
                fitSize(infoLabel, bw - 10f * u, 21f, 14f), 0xFF1F2A14.toInt(),
                true, Paint.Align.CENTER)
            buttons.add(newBtn(bx, by, bx + bw, bottom, "",
                { inspectExpanded = true }))
            return
        }
        val person=residentId?.let { g.villagerById(it) }
        val info = if (worker != null) Inspector.worker(g,worker)
            else if(person!=null) Inspector.resident(g,person)
            else if (inspectingBoat) Inspector.canalBoat(g)
            else Inspector.describe(g, tile.first, tile.second) ?: return
        val w = min(width - 240f * u, 780f * u)
        // প্রতিটা লাইন প্রয়োজনে দুই লাইনে মোড়ানো; উচ্চতা সেই অনুযায়ী।
        val wrapped = info.lines.map { layoutLines(it, w - 52f * u, 23f, maxLines = 2) }
        val lineCount = wrapped.sumOf { it.size }
        val hasButtons = info.canUpgrade || info.canRepair || info.lifeStory != null
        val fixed = (88f + if (hasButtons) 112f else 18f) * u
        val spacing = min(34f*u,(bottom - 110f*u - fixed)/max(1,lineCount)).coerceAtLeast(14f*u)
        val bodySize = min(23f,spacing/(1.28f*u*g.settings.fontScale))
        val h = fixed + lineCount*spacing
        val r = RectF((width - w) / 2f, bottom - h, (width + w) / 2f, bottom)
        inspectRectObj.set(r); inspectRectShown = true
        panel(c, r, Color.argb(242, 14, 42, 30), 20f)
        text(c, info.title, r.left + 26f * u, r.top + 48f * u,
            fitSize(info.title, w - 340f * u, 29f, 18f), 0xFFFFD166.toInt(), true)
        // নামসহ ভাঁজ ও বন্ধ বোতাম (চেহারা এখানেই, ছোঁয়ার এলাকা buttons-এ)
        val foldLabel = FoldPanels.foldLabel(en())
        panel(c, r.right - 304f * u, r.top + 10f * u, r.right - 164f * u,
            r.top + 82f * u, Color.argb(235, 28, 74, 52), 14f)
        text(c, foldLabel, r.right - 234f * u, r.top + 56f * u,
            fitSize(foldLabel, 124f * u, 25f, 16f), Color.WHITE, true, Paint.Align.CENTER)
        buttons.add(newBtn(r.right - 304f * u, r.top + 10f * u,
            r.right - 164f * u, r.top + 82f * u, "", {
                g.works.panels.hide(FoldPanels.Part.DIALOG); queueSave()
            }))
        val closeLabel = if (en()) "Close ×" else "বন্ধ ×"
        panel(c, r.right - 152f * u, r.top + 10f * u, r.right - 12f * u,
            r.top + 82f * u, Color.argb(235, 28, 74, 52), 14f)
        text(c, closeLabel, r.right - 82f * u, r.top + 56f * u,
            fitSize(closeLabel, 124f * u, 25f, 16f), Color.WHITE, true, Paint.Align.CENTER)
        buttons.add(newBtn(r.right - 152f * u, r.top + 10f * u,
            r.right - 12f * u, r.top + 82f * u, "", { inspectTile = null; inspectExpanded = false }))
        var y = r.top + 82f*u + spacing*.82f
        for (lines in wrapped) for (ln in lines) {
            text(c, ln, r.left + 26f * u, y, bodySize, Color.WHITE)
            y += spacing
        }
        if (hasButtons) {
            val by = r.bottom - 108f * u
            val labels = mutableListOf<Pair<String, () -> Unit>>()
            info.lifeStory?.let { story -> labels += (if (en()) "Life story" else "জীবনকথা") to {
                onLifeStoryRequest?.invoke(story,en())
            } }
            if(worker==null && person!=null) labels+=g.words("পরিবারবৃক্ষ","Family tree") to {
                screen=UiScreen.PAUSE; desk().families(person.id)
            }
            fun stage(kit: Kit,tokens: Boolean = false) {
                panels.select(kit,tokens)
                marks.clear(); marks.toggle(tile)
                inspectTile = null; inspectExpanded = false; selected = null
            }
            if (info.canUpgrade) {
                labels += (if (en()) "⬆ Upgrade ৳${num(info.upgradeCash)}"
                           else "⬆ আপগ্রেড ৳${num(info.upgradeCash)}") to {
                    stage(Kit.UPGRADE,false)
                }
                if (info.upgradeTokens > 0) labels +=
                    (if (en()) "🪙 Tokens ${num(info.upgradeTokens)}"
                     else "🪙 টোকেন ${num(info.upgradeTokens)}") to {
                        stage(Kit.UPGRADE,true)
                    }
            }
            if (info.canRepair) labels +=
                (if (en()) "🛠 Repair ৳${num(info.repairCash)}"
                 else "🛠 মেরামত ৳${num(info.repairCash)}") to {
                    stage(Kit.REPAIR,false)
                }
            val bw = (w - 52f * u - (labels.size - 1) * 14f * u) / labels.size
            labels.forEachIndexed { i, (label, action) ->
                val bx = r.left + 26f * u + i * (bw + 14f * u)
                panel(c, bx, by, bx + bw, by + 92f * u, 0xFFF2B705.toInt(), 14f)
                text(c, label, bx + bw / 2f, by + 58f * u,
                    fitSize(label, bw - 18f * u, 25f, 16f),
                    0xFF1F2A14.toInt(), true, Paint.Align.CENTER)
                buttons.add(newBtn(bx, by, bx + bw, by + 92f * u, "", action))
            }
        }
    }

    // ---------- F: অফিসিয়াল পর্দা ----------
    private fun drawOfficialScreen(c: Canvas) {
        // পেছনে হালকা অন্ধকার স্তর — গ্রাম দেখা যায়, পর্দা স্পষ্ট থাকে
        paint.style = Paint.Style.FILL; paint.color = Color.argb(120, 4, 20, 14)
        c.drawRect(0f, 0f, width.toFloat(), height.toFloat(), paint)
        when (screen) {
            UiScreen.MAIN -> drawMainMenu(c)
            UiScreen.PAUSE -> drawPauseMenu(c)
            UiScreen.WORKERS -> drawWorkers(c)
            UiScreen.WAREHOUSE -> drawWarehouse(c)
            UiScreen.PROFILE -> drawProfile(c)
            UiScreen.SETTINGS -> drawSettings(c)
            UiScreen.SLOTS -> drawSlots(c)
            UiScreen.TUTORIAL -> drawTutorial(c)
            UiScreen.DAILY -> drawDaily(c)
            UiScreen.CREDITS -> drawCredits(c)
            UiScreen.NONE -> {}
        }
    }

    private fun drawWarehouse(c: Canvas) {
        overlayButtons.clear()
        val r = screenPanel(c,1100f)
        val gold = 0xFFFFD166.toInt()
        val mint = 0xFFBFE3C8.toInt()
        val x = r.left+32f*u; val w = r.width()-70f*u
        fun cell(label: String, at: Float, y: Float, span: Float, color: Int, size: Float, right: Boolean=false) {
            text(c,label,x+at*w,y,fitSize(label,w*span,size),color,true,
                if (right) Paint.Align.RIGHT else Paint.Align.LEFT)
        }
        val title = if (en()) "Warehouse · Total ৳" else "গুদাম · মোট মূল্য ৳"
        cell(title+warehouse.totalText,0f,r.top+45f*u,1f,gold,30f)
        cell(if (en()) "Product" else "পণ্য",0f,r.top+89f*u,.36f,mint,21f)
        cell(if (en()) "Stock" else "মজুদ",.58f,r.top+89f*u,.21f,mint,21f,true)
        cell(if (en()) "Unit ৳" else "দর ৳",.74f,r.top+89f*u,.15f,mint,21f,true)
        cell(if (en()) "Value ৳" else "মূল্য ৳",1f,r.top+89f*u,.24f,mint,21f,true)
        var y = beginContent(c,r,r.top+106f*u)
        val step = 78f*u
        for (i in warehouse.rows.indices) {
            if (y+step>contentRect.top && y<contentRect.bottom) {
                val row = warehouse.rows[i]
                if (i%2==0) panel(c,x-10f*u,y,x+w+10f*u,y+step,0xFF184737.toInt(),8f)
                cell(row.name,0f,y+31f*u,.36f,Color.WHITE,22f)
                cell(row.detail,0f,y+62f*u,.36f,mint,18f)
                cell(row.qtyText,.58f,y+48f*u,.21f,Color.WHITE,23f,true)
                cell(row.priceText,.74f,y+48f*u,.15f,mint,23f,true)
                cell(row.valueText,1f,y+48f*u,.24f,gold,23f,true)
            }
            y += step
        }
        if (warehouse.contracts.isNotEmpty()) {
            cell(if (en()) "Boat contracts outside stock" else "মজুদের বাইরে নৌকার চালান",0f,y+38f*u,1f,gold,22f)
            y += 52f*u
            for (s in warehouse.contracts) { cell(s,0f,y+32f*u,1f,Color.WHITE,22f); y+=48f*u }
        }
        for (i in warehouse.tradeLines.indices) {
            cell(warehouse.tradeLines[i],0f,y+32f*u,1f,if (i==0) gold else mint,22f); y+=48f*u
        }
        endContent(c,y+8f*u)
        overlayClose(c,r) { screen = UiScreen.NONE }
    }

    private fun drawWorkers(c: Canvas) {
        overlayButtons.clear()
        val r = screenPanel(c,1120f)
        val left = r.left+28f*u
        val gold = 0xFFFFD166.toInt()
        fun line(label: String,x: Float,y: Float,w: Float,color: Int=Color.WHITE,size: Float=23f) {
            text(c,label,x,y,fitSize(label,w*u,size),color,true)
        }
        val role = WorkerRole.entries[workerTab]
        val roster = g.workers.filter { it.role == role }
        val cap = Workers.capacity(g)
        line((if (en()) "Workers · daily wages ৳" else "কর্মী · দৈনিক মোট মজুরি ৳")+
            num(Workers.dailyWages(g)),left,r.top+60f*u,560f,gold,32f)
        line("৳ "+g.works.wallet.displayBalance(),left+575f*u,r.top+60f*u,240f,gold)
        menuBtn(c,r.right-200f*u,r.top+10f*u,174f*u,76f*u,tr("close"),{ screen=screenReturn })
        val names = if (en()) listOf("Fields","Livestock","Market","Fish","Wood")
            else listOf("খেত","খামার","বাজার","মাছ","কাঠ")
        val tabW = (r.width()-56f*u)/names.size
        for (i in names.indices) {
            val count = g.workers.count { it.role == WorkerRole.entries[i] }
            menuBtn(c,left+i*tabW,r.top+94f*u,tabW-5f*u,66f*u,
                names[i]+" "+num(count)+"/"+num(cap),{ workerTab=i; contentScroll=0f },primary=i==workerTab)
        }
        line(role.label(g)+" · "+num(roster.size)+"/"+num(cap)+" · "+
            (if (en()) "New wage ৳" else "নতুন কর্মীর মজুরি ৳")+num(g.config.wage(role)),left,r.top+205f*u,780f,gold)
        line(role.duty(g),left,r.top+243f*u,790f)
        if (roster.size < cap) menuBtn(c,r.right-210f*u,r.top+169f*u,182f*u,74f*u,
            if(en()) "Hire" else "নিয়োগ",{
                val result = Workers.hire(g,role); Simulation.say(g,result.message)
                if (result.success) queueSave()
            },primary=true)
        var y = beginContent(c,r,r.top+259f*u)
        if (roster.isEmpty()) line(if(en()) "No one hired for this role yet." else "এই পদে এখনো কেউ নেই।",left,y+42f*u,790f)
        for (w in roster) {
            panel(c,r.left+19f*u,y,r.right-23f*u,y+106f*u,0xFF173F33.toInt(),14f)
            line(w.displayName(g)+" · ৳"+num(w.wage)+" · "+w.status(g),left+8f*u,y+29f*u,627f,
                if(w.unpaid>0) 0xFFFFAC88.toInt() else gold)
            line((if(en()) "Level " else "লেভেল ")+num(w.level)+
                (if(en()) " · Skill " else " · দক্ষতা ")+num(w.skill)+"/"+num(Workers.MAX_SKILL)+
                (if(en()) " · XP " else " · অভিজ্ঞতা ")+num(w.xp),left+8f*u,y+60f*u,627f)
            line(if(w.nextLevelXp==0) { if(en()) "Maximum level" else "সর্বোচ্চ লেভেল" } else
                (if(en()) "XP to next level: " else "পরের লেভেলে অভিজ্ঞতা বাকি ")+num(w.nextLevelXp),left+8f*u,y+88f*u,627f)
            menuBtn(c,r.right-425f*u,y+11f*u,180f*u,84f*u,if(en()) "Details ⓘ" else "বিবরণ ⓘ",{
                screen=UiScreen.NONE
                camX=w.x-width/(2f*tilePx); camY=w.y-height*.42f/tilePx; clampCam()
                inspectingBoat=false; inspectedWorker=w; inspectTile=w.x.toInt() to w.y.toInt(); inspectExpanded=true
                g.works.panels.show(FoldPanels.Part.DIALOG)
            })
            menuBtn(c,r.right-226f*u,y+11f*u,187f*u,84f*u,if(en()) "Dismiss" else "ছাঁটাই",{
                val result=Workers.fire(g,w); Simulation.say(g,result.message)
                if(result.success) queueSave()
            })
            y += 114f*u
        }
        endContent(c,y+10f*u)
        line(if (en()) "Build houses for 5–10 per role. First wage now. Two unpaid days end the contract."
            else "বাড়ি বানালে প্রতি পদে ৫–১০ জন। প্রথম মজুরি এখনই। টানা দুই দিন বাকি হলে কর্মী চলে যাবেন।",
            left,r.bottom-34f*u,1050f,gold,21f)
    }

    private fun menuColumn(c: Canvas, r: RectF, items: List<Pair<String, () -> Unit>>,
                           primaryFirst: Boolean = true) {
        val bw = min(460f * u, r.width() - 80f * u)
        val bh = 58f * u; val gap = 12f * u
        var y = r.centerY() - (items.size * bh + (items.size - 1) * gap) / 2 + 40f * u
        items.forEachIndexed { i, (label, action) ->
            menuBtn(c, r.centerX() - bw / 2, y, bw, bh, label, action,
                primary = primaryFirst && i == 0)
            y += bh + gap
        }
    }

    private val menuSeal by lazy {
        val id = resources.getIdentifier("sg_seal", "drawable", context.packageName)
        if (id != 0) context.getDrawable(id) else context.packageManager.getApplicationIcon(context.applicationInfo)
    }
    private val menuPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var menuHeight = 0

    private fun drawMainMenu(c: Canvas) {
        if (menuHeight != height) {
            menuHeight = height
            menuPaint.shader = LinearGradient(0f,0f,0f,height.toFloat(),
                0xFF052E34.toInt(),0xFF14614D.toInt(), Shader.TileMode.CLAMP)
        }
        c.drawRect(0f,0f,width.toFloat(),height.toFloat(),menuPaint)
        val unit = minOf(width/1160f, height/860f)
        val mid = height*.5f
        val cx = width*.5f - 286f*unit
        val radius = 181f*unit
        paint.style = Paint.Style.FILL
        paint.color = 0xFF104E43.toInt()
        c.drawOval(-width*.36f,height*.80f,width*1.5f,height*1.45f,paint)
        paint.color = 0xFF093F3A.toInt()
        c.drawOval(width*.12f,height*.88f,width*1.5f,height*1.35f,paint)
        menuSeal?.apply {
            val cy = mid - 124f*unit
            setBounds((cx-radius).roundToInt(),(cy-radius).roundToInt(),(cx+radius).roundToInt(),(cy+radius).roundToInt())
            draw(c)
        }
        fun caption(label: String, y: Float, size: Float, color: Int, bold: Boolean=false) {
            val font = fitSize(label,532f*unit,size*unit/(u*g.settings.fontScale))
            text(c,label,cx,mid+y*unit,font,color,bold,Paint.Align.CENTER)
        }
        caption(tr("game_title"),139f,64f,0xFFFFDF85.toInt(),true)
        caption(if (en()) "সোনার গ্রাম" else "SONAR GRAM",194f,32f,0xFFFFF3D5.toInt(),true)
        caption(tr("game_subtitle"),250f,25f,0xFFCCEDDC.toInt())
        caption(tr("version",Official.VERSION_NAME,num(Official.VERSION_CODE)),316f,20f,0xFFA8D9C6.toInt())
        val bw = 452f * unit
        val bx = width*.5f + 68f*unit
        val profile = takeSafe(g.charName,20)+"  ·  "+tr("level",num(g.level))
        text(c,profile,bx+bw/2,mid-279f*unit,fitSize(profile,bw,27f*unit/u),Color.WHITE,true,Paint.Align.CENTER)
        val items = mutableListOf<Pair<String, () -> Unit>>(
            tr("continue_game") to { confirmNewGame = false; enterGame() },
            (if (confirmNewGame) tr("new_game_confirm") else tr("new_game")) to {
                if (confirmNewGame) startNewGame() else confirmNewGame = true
            },
            tr("profile") to { screenReturn = UiScreen.MAIN; screen = UiScreen.PROFILE },
            tr("settings") to { screenReturn = UiScreen.MAIN; screen = UiScreen.SETTINGS },
            tr("help") to { screen = UiScreen.NONE; showHelp = true },
            tr("credits") to { screenReturn = UiScreen.MAIN; screen = UiScreen.CREDITS }
        )
        items.forEachIndexed { i, (label, action) ->
            menuBtn(c,bx,mid+(-232f + i*94f)*unit,bw,78f*unit,label,action,primary=i==0)
        }
    }

    private fun drawPauseMenu(c: Canvas) {
        val r = screenPanel(c, 640f)
        text(c, tr("pause"), r.centerX(), r.top + 64f * u, 36f, 0xFFFFD166.toInt(),
            true, Paint.Align.CENTER)
        text(c, "${takeSafe(g.charName.ifEmpty { tr("game_title") }, 20)} · " +
            "${num(g.day)} ${L10n.monthLabel(g, g.month)} · ${tr("level", num(g.level))}",
            r.centerX(), r.top + 100f * u, 21f, Color.WHITE, false, Paint.Align.CENTER)
        menuColumn(c, r, listOf(
            tr("resume") to { screen = UiScreen.NONE },
            g.words("গ্রাম খাতা","Village desk") to { desk().open() },
            tr("profile") to { screenReturn = UiScreen.PAUSE; screen = UiScreen.PROFILE },
            tr("settings") to { screenReturn = UiScreen.PAUSE; screen = UiScreen.SETTINGS },
            tr("save_slots") to { slotSummaries.clear(); confirmSaveSlot = -1; confirmLoadSlot = -1; screenReturn = UiScreen.PAUSE; screen = UiScreen.SLOTS },
            tr("map_btn") to { screen = UiScreen.NONE; showMaps = true },
            tr("daily_reward") to { screenReturn = UiScreen.PAUSE; screen = UiScreen.DAILY },
            tr("help") to { screen = UiScreen.NONE; showHelp = true },
            tr("main_menu") to { saveNow(); confirmNewGame = false; screen = UiScreen.MAIN }
        ))
    }

    private fun drawProfile(c: Canvas) {
        // v1.2: দুই ট্যাব — প্রোফাইল (পরিচয়, অ্যাভাটার বাছাই, ভাষা, পরিসংখ্যান)
        // ও অর্জন (পুরো প্যানেল জুড়ে বড় লেখা)। অ্যাভাটারের সারি নিজের ব্যান্ডে,
        // নামের ওপর ওঠে না; অর্জনের লেখা ছোট করে কাটা হয় না।
        val r = screenPanel(c, 1180f)
        val gold = 0xFFFFD166.toInt()
        // শিরোনাম, ট্যাব ও বন্ধ এক সারিতে — জায়গা বাঁচে, বোতাম বড় থাকে।
        text(c, tr("profile"), r.left + 32f * u, r.top + 62f * u, 34f, gold, true)
        val tabY = r.top + 16f * u
        val tabX = r.left + 230f * u
        val tabW = (r.right - 292f * u - 14f * u - tabX - 14f * u) / 2f
        val achCount = "${num(g.achievements.count { it.unlocked })}/${num(g.achievements.size)}"
        menuBtn(c, tabX, tabY, tabW, 84f * u,
            if (en()) "👤 Profile" else "👤 প্রোফাইল",
            { profileTab = 0 }, active = profileTab == 0)
        menuBtn(c, tabX + tabW + 14f * u, tabY, tabW, 84f * u,
            "★ ${tr("achievements")} $achCount",
            { profileTab = 1 }, active = profileTab == 1)
        menuBtn(c, r.right - 292f * u, tabY, 260f * u, 84f * u,
            if (en()) "Close ×" else "বন্ধ ×", { screen = screenReturn })
        val contentY = tabY + 104f * u // r.top + 120
        if (profileTab == 1) {
            // অর্জন: কলাম সংখ্যা উচ্চতা অনুযায়ী, সারি কখনো প্যানেল ছাড়ায় না।
            val availH = r.bottom - contentY - 24f * u
            var cols = 3
            var rows = (g.achievements.size + cols - 1) / cols
            if (availH / max(1, rows) < 46f * u && g.achievements.size > 12) {
                cols = 4; rows = (g.achievements.size + cols - 1) / cols
            }
            val rowH = availH / max(1, rows)
            val colW = (r.width() - 64f * u - (cols - 1) * 28f * u) / cols
            val font = min(27f, rowH / u * 0.52f).coerceAtLeast(18f)
            g.achievements.forEachIndexed { i, a ->
                val x = r.left + 32f * u + (i % cols) * (colW + 28f * u)
                val y = contentY + (i / cols) * rowH + rowH * 0.66f
                val mark = if (a.unlocked) "★" else "☆"
                val state = if (a.unlocked) tr("unlocked") else tr("locked")
                val label = "$mark ${L10n.achievementLabel(g, a)}"
                text(c, label, x, y,
                    fitSize(label, colW - 92f * u, font, 17f),
                    if (a.unlocked) 0xFFFFE9B8.toInt() else 0xFF8FA89A.toInt(), a.unlocked)
                text(c, state, x + colW, y, min(21f, font),
                    if (a.unlocked) 0xFFBFE3C8.toInt() else 0xFF8FA89A.toInt(),
                    false, Paint.Align.RIGHT)
            }
            return
        }
        // ---- পরিচয় ব্যান্ড: বড় অ্যাভাটার বাঁয়ে, নাম মাঝে, বোতাম ডানে ----
        val idY = contentY
        drawAvatar(c, r.left + 108f * u, idY + 76f * u, 70f * u, g.settings.avatarId)
        val av = Official.avatar(g.settings.avatarId)
        text(c, if (en()) av.nameEn else av.nameBn, r.left + 108f * u,
            idY + 176f * u, 21f, 0xFFBFE3C8.toInt(), true, Paint.Align.CENTER)
        val nameX = r.left + 212f * u
        val btnW = 330f * u
        val nameW = r.right - 32f * u - btnW - 24f * u - nameX
        val playerLine = "${tr("player_name")}: ${takeSafe(g.playerName.ifEmpty { tr("chief") }, 20)}"
        text(c, playerLine, nameX, idY + 44f * u,
            fitSize(playerLine, nameW, 29f, 18f), Color.WHITE, true)
        val charLine = "${tr("char_name")}: ${takeSafe(g.charName.ifEmpty { tr("game_title") }, 20)}"
        text(c, charLine, nameX, idY + 86f * u,
            fitSize(charLine, nameW, 26f, 18f), Color.WHITE)
        val nextXp = Levels.xpForNext(g.level)
        val levelLine = if (nextXp != null) "${tr("level", num(g.level))} · " +
                tr("experience", num(g.xp), num(nextXp))
            else tr("level_max", num(g.level))
        text(c, levelLine, nameX, idY + 126f * u,
            fitSize(levelLine, nameW, 24f, 17f), 0xFFFFE9B8.toInt())
        // অভিজ্ঞতার বার (নামের কলামের ভেতরেই)
        val barL = nameX; val barR = nameX + nameW
        panel(c, barL, idY + 142f * u, barR, idY + 166f * u,
            Color.argb(220, 18, 58, 40), 10f)
        val fillW = (barR - barL) * Official.levelProgress(g)
        if (fillW > 8f * u) panel(c, barL, idY + 142f * u, barL + fillW,
            idY + 166f * u, 0xFFF2B705.toInt(), 10f)
        // নাম বদল + প্রোফাইলেই ভাষা বদল (সঙ্গে সঙ্গে পুরো UI বদলায়)
        menuBtn(c, r.right - 32f * u - btnW, idY, btnW, 84f * u,
            "✏ " + tr("rename"), { onRenameRequest?.invoke() })
        menuBtn(c, r.right - 32f * u - btnW, idY + 98f * u, btnW, 84f * u,
            if (en()) "🌐 Switch language: বাংলা" else "🌐 ভাষা বদলাও: English", {
                g.works.switchLanguage()
                SoundEngine.click(); queueSave()
            })
        // ---- অ্যাভাটার বাছাই: নিজের ব্যান্ড, নামসহ, বড় ছোঁয়ার ঘর ----
        val avY = idY + 206f * u
        text(c, tr("avatar"), r.left + 32f * u, avY + 30f * u, 25f,
            0xFFBFE3C8.toInt(), true)
        val cellW = (r.width() - 64f * u) / Official.AVATARS.size
        val cellH = min(124f * u, r.bottom - (avY + 44f * u) - 150f * u)
            .coerceAtLeast(96f * u)
        Official.AVATARS.forEachIndexed { i, def ->
            val cx = r.left + 32f * u + cellW * i + cellW / 2f
            val cy = avY + 44f * u + cellH * 0.38f
            val avR = min(42f * u, cellH * 0.34f)
            if (def.id == g.settings.avatarId) {
                panel(c, cx - cellW / 2f + 4f * u, avY + 44f * u,
                    cx + cellW / 2f - 4f * u, avY + 44f * u + cellH,
                    Color.argb(90, 242, 183, 5), 16f)
            }
            drawAvatar(c, cx, cy, avR, def.id)
            if (def.id == g.settings.avatarId) {
                paint.style = Paint.Style.STROKE; paint.strokeWidth = 4f * u
                paint.color = Color.WHITE; c.drawCircle(cx, cy, avR + 4f * u, paint)
                paint.style = Paint.Style.FILL
            }
            val nm = if (en()) def.nameEn else def.nameBn
            text(c, nm, cx, avY + 44f * u + cellH - 12f * u,
                fitSize(nm, cellW - 10f * u, 21f, 15f),
                if (def.id == g.settings.avatarId) gold else 0xFFBFE3C8.toInt(),
                def.id == g.settings.avatarId, Paint.Align.CENTER)
            val btn = newBtn(cx - cellW / 2f, avY + 44f * u,
                cx + cellW / 2f, avY + 44f * u + cellH,
                "", { g.settings.avatarId = def.id; SoundEngine.click(); queueSave() })
            overlayButtons.add(btn)
        }
        // ---- পরিসংখ্যান: ৪ কলাম × ২ সারি, মোড়ানো লেখা ----
        val statY = avY + 44f * u + cellH + 18f * u
        text(c, tr("statistics"), r.left + 32f * u, statY + 26f * u, 25f, gold, true)
        val stats = listOf(
            tr("stat_playtime") to Official.playTimeText(g),
            tr("stat_earned") to L10n.num(g,g.stats.totalEarned),
            tr("stat_peak_pop") to num(g.stats.peakPopulation),
            tr("stat_buildings") to num(g.stats.buildingsBuilt),
            tr("stat_harvests") to num(g.harvested),
            tr("stat_births") to num(g.stats.births),
            tr("stat_marriages") to num(g.stats.marriages),
            tr("stat_guests") to num(g.stats.guestsHosted)
        )
        val statColW = (r.width() - 64f * u - 3 * 24f * u) / 4f
        val statAvailH = r.bottom - (statY + 40f * u) - 16f * u
        val statRowH = (statAvailH / 2f).coerceAtLeast(30f * u)
        stats.forEachIndexed { i, (label, value) ->
            val x = r.left + 32f * u + (i % 4) * (statColW + 24f * u)
            val y = statY + 40f * u + (i / 4) * statRowH + statRowH * 0.62f
            val s = "$label: $value"
            text(c, s, x, y, fitSize(s, statColW, 22f, 16f), Color.WHITE)
        }
    }

    private fun settingRow(c: Canvas, r: RectF, y: Float, label: String,
                           value: String, action: () -> Unit): Float {
        text(c, label, r.left + 40f * u, y + 38f * u, 24f, Color.WHITE, true)
        menuBtn(c, r.right - 300f * u, y, 260f * u, 56f * u, value, action)
        return y + 68f * u
    }

    private fun drawSettings(c: Canvas) {
        val r = screenPanel(c, 820f)
        text(c, tr("settings"), r.left + 30f * u, r.top + 56f * u, 34f,
            0xFFFFD166.toInt(), true)
        var y = r.top + 86f * u
        y = settingRow(c, r, y, tr("language"), g.settings.language.label) {
            g.works.switchLanguage()
            SoundEngine.click(); queueSave()
        }
        y = settingRow(c, r, y, tr("sound"),
            if (g.settings.soundOn) tr("on") else tr("off")) {
            g.settings.soundOn = !g.settings.soundOn
            if (g.settings.soundOn) SoundEngine.click()
            queueSave()
        }
        y = settingRow(c, r, y, tr("music"),
            if (g.settings.ambientOn) tr("on") else tr("off")) {
            g.settings.ambientOn = !g.settings.ambientOn
            if (!g.settings.ambientOn) SoundEngine.stopAmbient()
            SoundEngine.click(); queueSave()
        }
        y = settingRow(c, r, y, tr("vibration"),
            if (g.settings.vibrationOn) tr("on") else tr("off")) {
            g.settings.vibrationOn = !g.settings.vibrationOn
            vibrateTap(); queueSave()
        }
        y = settingRow(c, r, y, tr("graphics"), when (g.settings.particleQuality) {
            0 -> tr("quality_low"); 2 -> tr("quality_high"); else -> tr("quality_mid")
        }) {
            g.settings.particleQuality = (g.settings.particleQuality + 1) % 3
            SoundEngine.click(); queueSave()
        }
        y = settingRow(c, r, y, tr("font_size"), when {
            g.settings.fontScale < 0.95f -> tr("font_small")
            g.settings.fontScale < 1.08f -> tr("font_normal")
            g.settings.fontScale < 1.22f -> tr("font_large")
            else -> tr("font_xlarge")
        }) {
            g.settings.fontScale = when {
                g.settings.fontScale < 0.95f -> 1f
                g.settings.fontScale < 1.08f -> 1.15f
                g.settings.fontScale < 1.22f -> 1.3f
                else -> 0.9f
            }
            SoundEngine.click(); queueSave()
        }
        y = settingRow(c, r, y, tr("weather_hud"),
            if (g.settings.showWeatherHud) tr("on") else tr("off")) {
            g.settings.showWeatherHud = !g.settings.showWeatherHud
            SoundEngine.click(); queueSave()
        }
        settingRow(c, r, y, tr("tutorial"), tr("tutorial_replay")) {
            Official.replayTutorial(g); screen = UiScreen.TUTORIAL; queueSave()
        }
        menuBtn(c, r.centerX() - 130f * u, r.bottom - 80f * u, 260f * u, 56f * u,
            tr("close"), { screen = screenReturn })
    }

    private fun drawSlots(c: Canvas) {
        val r = screenPanel(c, 920f)
        text(c, tr("save_slots"), r.left + 30f * u, r.top + 56f * u, 34f,
            0xFFFFD166.toInt(), true)
        text(c, if (en()) "Autosave always runs. Slots are extra copies; export keeps a file you own."
            else "অটো-সেভ সবসময় চলে। স্লট বাড়তি কপি; রপ্তানিতে নিজের ফাইল নিজের কাছে থাকে।",
            r.left + 30f * u, r.top + 92f * u, 20f, 0xFFBFE3C8.toInt())
        var y = r.top + 116f * u
        for (slot in 1..Official.SAVE_SLOT_COUNT) {
            val info = slotSummaries.getOrPut(slot) { SaveManager.slotInfo(context,slot) }
            panel(c, r.left + 24f * u, y, r.right - 24f * u, y + 92f * u,
                Color.argb(220, 18, 58, 40), 16f)
            text(c, tr("slot", num(slot)), r.left + 44f * u, y + 38f * u, 24f,
                0xFFFFD166.toInt(), true)
            val sub = if (!info.exists && SaveManager.slotExists(context,slot)) {
                if (en()) "Unreadable slot. Save again to replace it." else "স্লট পড়া যায়নি। আবার সেভ করলে বদলাবে।"
            } else if (!info.exists) tr("slot_empty") else
                "${info.charName} · ${info.playerName} · ${tr("level", num(info.level))} · " +
                "${num(info.day)} ${L10n.monthLabel(g, info.month)} · ${tr("taka", if (en()) info.fullTaka else bnText(info.fullTaka))}"
            wrapText(c, sub, r.left + 44f * u, y + 72f * u,
                r.width() - 470f * u, 20f, Color.WHITE, maxLines = 1)
            menuBtn(c, r.right - 430f * u, y + 18f * u, 190f * u, 56f * u,
                if (confirmSaveSlot == slot) (if (en()) "Replace?" else "বদলাবেন?") else tr("slot_save"), {
                    confirmLoadSlot = -1
                    if (SaveManager.slotExists(context,slot) && confirmSaveSlot != slot) {
                        confirmSaveSlot = slot; return@menuBtn
                    }
                    confirmSaveSlot = -1
                    if (SaveManager.saveToSlot(context, g, slot)) {
                        slotSummaries.remove(slot)
                        Simulation.say(g, tr("slot_saved", num(slot))); SoundEngine.coin()
                    } else { Simulation.say(g, tr("slot_failed")); SoundEngine.error() }
                    confirmLoadSlot = -1
                })
            if (info.exists) {
                val label = if (confirmLoadSlot == slot) tr("slot_load_confirm")
                            else tr("slot_load")
                menuBtn(c, r.right - 228f * u, y + 18f * u, 190f * u, 56f * u, label, {
                    confirmSaveSlot = -1
                    if (confirmLoadSlot != slot) { confirmLoadSlot = slot; return@menuBtn }
                    confirmLoadSlot = -1
                    if (!saveBlocked && !SaveManager.save(context,g)) { showSaveError(); return@menuBtn }
                    val loaded = SaveManager.loadSlot(context, slot)
                    if (loaded == null) {
                        Simulation.say(g, tr("slot_failed")); SoundEngine.error()
                    } else {
                        adoptState(loaded); saveBlocked = false
                        screen = UiScreen.NONE
                        Simulation.say(g, tr("slot_loaded", num(slot)))
                        SoundEngine.quest(); queueSave()
                    }
                })
            }
            y += 106f * u
        }
        val bw = (r.width() - 84f * u) / 2f
        menuBtn(c, r.left + 30f * u, y + 8f * u, bw, 58f * u, tr("export_save"), {
            onExportRequest?.invoke()
        })
        menuBtn(c, r.left + 54f * u + bw, y + 8f * u, bw, 58f * u, tr("import_save"), {
            onImportRequest?.invoke()
        })
        menuBtn(c, r.centerX() - 130f * u, r.bottom - 80f * u, 260f * u, 56f * u,
            tr("close"), { confirmLoadSlot = -1; screen = screenReturn })
    }

    private fun drawTutorial(c: Canvas) {
        val step = Official.tutorialStep(g, g.settings.tutorialStep)
        val hw = min(880f * u, width - 48f * u)
        val r = RectF(width / 2f - hw / 2, height - 330f * u,
            width / 2f + hw / 2, height - 36f * u)
        panel(c, r, Color.argb(250, 12, 40, 28), 24f)
        text(c, tr("step_of", num(g.settings.tutorialStep + 1),
            num(Official.TUTORIAL.size)),
            r.right - 30f * u, r.top + 44f * u, 20f, 0xFFBFE3C8.toInt(), true,
            Paint.Align.RIGHT)
        text(c, if (en()) step.titleEn else step.titleBn,
            r.left + 30f * u, r.top + 50f * u, 30f, 0xFFFFD166.toInt(), true)
        wrapText(c, if (en()) step.bodyEn else step.bodyBn,
            r.left + 30f * u, r.top + 94f * u, r.width() - 60f * u, 23f,
            Color.WHITE, maxLines = 4)
        // ধাপের বিন্দু
        val dotY = r.bottom - 96f * u
        Official.TUTORIAL.indices.forEach { i ->
            paint.style = Paint.Style.FILL
            paint.color = if (i == g.settings.tutorialStep) 0xFFF2B705.toInt()
                else Color.argb(160, 180, 210, 190)
            c.drawCircle(r.centerX() + (i - (Official.TUTORIAL.size - 1) / 2f) * 26f * u,
                dotY, 7f * u, paint)
        }
        val last = g.settings.tutorialStep >= Official.TUTORIAL.size - 1
        if (g.settings.tutorialStep > 0)
            menuBtn(c, r.left + 30f * u, r.bottom - 76f * u, 180f * u, 56f * u,
                tr("back"), { g.settings.tutorialStep--; queueSave() })
        menuBtn(c, r.centerX() - 110f * u, r.bottom - 76f * u, 220f * u, 56f * u,
            tr("skip"), {
                Official.skipTutorial(g); screen = UiScreen.NONE; queueSave()
                if (!dailyCheckedThisLaunch) {
                    dailyCheckedThisLaunch = true
                    if (Official.dailyAvailable(g, epochDayToday())) { screenReturn = UiScreen.NONE; screen = UiScreen.DAILY }
                }
            })
        menuBtn(c, r.right - 290f * u, r.bottom - 76f * u, 260f * u, 56f * u,
            if (last) tr("start_playing") else tr("next"), {
                val more = Official.advanceTutorial(g)
                queueSave()
                if (!more) {
                    screen = UiScreen.NONE
                    if (!dailyCheckedThisLaunch) {
                        dailyCheckedThisLaunch = true
                        if (Official.dailyAvailable(g, epochDayToday())) { screenReturn = UiScreen.NONE; screen = UiScreen.DAILY }
                    }
                }
            }, primary = true)
    }

    private fun drawDaily(c: Canvas) {
        val r = screenPanel(c, 820f)
        text(c, tr("daily_reward"), r.centerX(), r.top + 70f * u, 36f,
            0xFFFFD166.toInt(), true, Paint.Align.CENTER)
        val today = epochDayToday()
        val available = Official.dailyAvailable(g, today)
        val cycle = Official.dailyCycleIndex(g, today)
        text(c, tr("daily_streak", num(g.settings.dailyStreak)),
            r.centerX(), r.top + 112f * u, 23f, Color.WHITE, false, Paint.Align.CENTER)
        val cellW = (r.width() - 60f * u - 6 * 12f * u) / 7f
        val cellY = r.top + 150f * u
        Official.DAILY_REWARDS.forEachIndexed { i, (taka, xp) ->
            val x = r.left + 30f * u + i * (cellW + 12f * u)
            val isToday = available && i == cycle
            val done = !available && i == cycle
            panel(c, x, cellY, x + cellW, cellY + 150f * u, when {
                isToday -> 0xFFF2B705.toInt()
                done -> Color.argb(235, 28, 94, 60)
                else -> Color.argb(220, 18, 58, 40)
            }, 16f)
            val ink = if (isToday) 0xFF1F2A14.toInt() else Color.WHITE
            text(c, tr("day_n", num(i + 1)), x + cellW / 2, cellY + 36f * u, 19f,
                ink, true, Paint.Align.CENTER)
            text(c, "🪙+" + num(g.config.dailyRewardTokens[i]), x + cellW / 2, cellY + 78f * u, 22f, ink, true,
                Paint.Align.CENTER)
            text(c, "৳" + num(taka), x + cellW / 2, cellY + 116f * u, 22f, ink, true,
                Paint.Align.CENTER)
            text(c, "+${num(xp)} XP", x + cellW / 2, cellY + 140f * u, 17f, ink,
                false, Paint.Align.CENTER)
            if (done) text(c, "✓", x + cellW - 18f * u, cellY + 32f * u, 24f,
                0xFFFFD166.toInt(), true, Paint.Align.CENTER)
        }
        wrapText(c, if (en())
            "Earn tokens daily, plus 25 per quest, 10 per badge, 15 per festival and 5 per returning export."
        else "রোজ টোকেন নাও। মূল লক্ষ্য পূরণে ২৫, অর্জনে ১০, উৎসবে ১৫ আর নৌকা বিক্রির টাকা নিয়ে ফিরলে ৫ টোকেন।",
            r.left + 40f * u, cellY + 196f * u, r.width() - 80f * u, 21f,
            0xFFBFE3C8.toInt(), maxLines = 2)
        if (available) {
            menuBtn(c, r.centerX() - 190f * u, r.bottom - 170f * u, 380f * u, 62f * u,
                tr("daily_claim"), {
                    val res = synchronized(g) { Official.claimDaily(g, epochDayToday()) }
                    if (res.claimed) {
                        Simulation.say(g, tr("daily_got", num(res.taka),
                            num(res.xp), num(res.streak), num(res.tokens)))
                        SoundEngine.coin(); queueSave()
                    }
                }, primary = true)
        } else {
            text(c, tr("daily_claimed_today"), r.centerX(), r.bottom - 138f * u,
                23f, 0xFFFFE9B8.toInt(), true, Paint.Align.CENTER)
        }
        menuBtn(c, r.centerX() - 130f * u, r.bottom - 88f * u, 260f * u, 56f * u,
            tr("close"), { screen = if (screenReturn == UiScreen.DAILY) UiScreen.NONE else screenReturn })
    }

    private fun drawCredits(c: Canvas) {
        val r = screenPanel(c, 820f)
        drawAvatar(c, r.centerX(), r.top + 100f * u, 54f * u, g.settings.avatarId)
        text(c, tr("game_title"), r.centerX(), r.top + 206f * u, 40f,
            0xFFFFD166.toInt(), true, Paint.Align.CENTER)
        text(c, tr("version", Official.VERSION_NAME, num(Official.VERSION_CODE)),
            r.centerX(), r.top + 244f * u, 22f, 0xFFBFE3C8.toInt(), false,
            Paint.Align.CENTER)
        val lines = listOf(tr("credits_dev"), tr("credits_code"),
            tr("credits_thanks"), tr("credits_note"))
        var y = r.top + 306f * u
        for (line in lines) {
            wrapText(c, line, r.left + 50f * u, y, r.width() - 100f * u, 22f,
                Color.WHITE, maxLines = 2)
            y += 76f * u
        }
        val policy = if (en()) "Privacy policy" else "গোপনীয়তা নীতি"
        menuBtn(c, r.centerX() - 316f*u, r.bottom - 104f*u, 344f*u, 76f*u, policy, {
            val path = if (en()) "privacy-en.txt" else "privacy-bn.txt"
            val content = try {
                context.assets.open(path).bufferedReader().use { it.readText() }
            } catch (_: java.io.IOException) { tr("credits_note") }
            android.app.AlertDialog.Builder(context).setTitle(policy).setMessage(content)
                .setPositiveButton(tr("close"),null).show()
        })
        menuBtn(c, r.centerX() + 56f*u, r.bottom - 104f*u, 260f*u, 76f*u,
            tr("close"), { screen = screenReturn })
    }

    /** সারি-ভিত্তিক পর্দার সাহায্য: লেখা বামে, বোতাম ডানে। */
    private fun overlayRow(c: Canvas, r: RectF, y: Float, label: String,
                           sub: String = "", btnLabel: String? = null,
                           action: (() -> Unit)? = null,
                           btn2Label: String? = null,
                           action2: (() -> Unit)? = null): Float {
        val space = r.width() - (60f + (if (btnLabel == null) 0 else 162) + (if (btn2Label == null) 0 else 162))*u
        text(c, label, r.left + 30f * u, y + 30f * u, fitSize(label,space,22f), Color.WHITE, true)
        if (sub.isNotEmpty()) text(c, sub, r.left + 30f * u, y + 58f * u, fitSize(sub,space,19f),
            0xFFBFE3C8.toInt())
        var bx = r.right - 30f * u
        if (btnLabel != null && action != null) {
            val w2 = 150f * u
            val btn = newBtn(bx - w2, y + 4f * u, bx, y + 92f * u, btnLabel, {
                synchronized(g) { action() }
                queueSave()
            })
            panel(c, btn.rect, Color.argb(230, 28, 94, 60), 14f)
            text(c, btnLabel, btn.rect.centerX(), btn.rect.centerY() + 8f * u,
                20f, Color.WHITE, true, Paint.Align.CENTER)
            overlayButtons.add(btn)
            bx -= w2 + 12f * u
        }
        if (btn2Label != null && action2 != null) {
            val w2 = 150f * u
            val btn = newBtn(bx - w2, y + 4f * u, bx, y + 92f * u, btn2Label, {
                synchronized(g) { action2() }; queueSave()
            })
            panel(c, btn.rect, Color.argb(230, 28, 74, 52), 14f)
            text(c, btn2Label, btn.rect.centerX(), btn.rect.centerY() + 8f * u,
                20f, Color.WHITE, true, Paint.Align.CENTER)
            overlayButtons.add(btn)
        }
        return y + (if (btnLabel != null) 100f else if (sub.isEmpty()) 52f else 70f) * u
    }

    private fun overlayTabs(c: Canvas, r: RectF, labels: List<String>,
                            current: Int, onPick: (Int) -> Unit): Float {
        val bw2 = (r.width() - 48f * u - (labels.size - 1) * 10f * u) / labels.size
        labels.forEachIndexed { i, label ->
            val btn = newBtn(r.left + 24f * u + i * (bw2 + 10f * u), r.top + 100f * u,
                r.left + 24f * u + (i + 1) * bw2 + i * 10f * u, r.top + 148f * u,
                label, { contentScroll = 0f; onPick(i); SoundEngine.click() }, i == current)
            panel(c, btn.rect, if (i == current) 0xFFF2B705.toInt()
                else Color.argb(215, 18, 58, 40), 14f)
            text(c, label, btn.rect.centerX(), btn.rect.centerY() + 8f * u,
                fitSize(label, bw2 - 8f * u, 21f, 13f),
                if (i == current) 0xFF1F2A14.toInt() else Color.WHITE, true,
                Paint.Align.CENTER)
            overlayButtons.add(btn)
        }
        return r.top + 162f * u
    }

    private fun beginContent(c: Canvas,r: RectF,y: Float): Float {
        contentRect.set(r.left+16f*u,y,r.right-16f*u,r.bottom-84f*u)
        contentBtnStart = overlayButtons.size
        c.save(); c.clipRect(contentRect)
        return y - contentScroll
    }

    private fun endContent(c: Canvas,bottom: Float) {
        c.restore()
        for (i in contentBtnStart until overlayButtons.size) {
            val rect = overlayButtons[i].rect
            if (!rect.intersect(contentRect)) rect.setEmpty()
        }
        contentLimit = max(0f,bottom+contentScroll-contentRect.bottom)
        contentScroll = contentScroll.coerceIn(0f,contentLimit)
        if (contentLimit > 0f) {
            val h = contentRect.height()
            val thumb = max(30f*u,h*h/(h+contentLimit))
            val y = contentRect.top + (h-thumb)*contentScroll/contentLimit
            panel(c,contentRect.right-5f*u,y,contentRect.right,y+thumb,0xFFFFD166.toInt())
        }
    }

    private fun overlayClose(c: Canvas, r: RectF, close: () -> Unit) {
        val btn = newBtn(r.centerX() - 110f * u, r.bottom - 72f * u,
            r.centerX() + 110f * u, r.bottom - 18f * u, L10n.tr(g, "close"), close)
        panel(c, btn.rect, Color.argb(230, 28, 74, 52), 14f)
        text(c, L10n.tr(g, "close"), btn.rect.centerX(),
            btn.rect.centerY() + 8f * u, 22f, Color.WHITE, true, Paint.Align.CENTER)
        overlayButtons.add(btn)
    }

    /** D: বাজার ও অর্থনীতির পর্দা — দর/দোকান/ঋণ/তহবিল/নৌকা/পরিবার। */
    private fun drawEconomy(c: Canvas) {
        val hw = min(980f * u, width - 32f * u)
        val r = RectF(width / 2f - hw / 2, 70f * u, width / 2f + hw / 2, height - 96f * u)
        panel(c, r, Color.argb(246, 12, 40, 28), 22f)
        text(c, L10n.tr(g, "economy"), r.left + 30f * u, r.top + 46f * u, 30f,
            0xFFFFD166.toInt(), true)
        text(c, "${L10n.tr(g, "taka", g.works.wallet.displayBalance())} · " +
            "${L10n.tr(g, "reputation", L10n.num(g, g.economy.reputation))} · " +
            "${L10n.tr(g, "prosperity", L10n.num(g, Economy.prosperityIndex(g)))} · " +
            "${L10n.tr(g, "poverty", L10n.num(g, Economy.povertyRate(g)))} · " +
            (if (en()) "Fund ${num(g.economy.fund)} · Debt ${num(g.totalDebt())}" else "তহবিল ${num(g.economy.fund)} · ঋণ ${num(g.totalDebt())}"),
            r.left + 30f * u, r.top + 82f * u, 21f, Color.WHITE)
        var y = overlayTabs(c, r, listOf("tab_prices", "tab_shop", "tab_loan",
            "tab_fund", "tab_trade", "tab_families").map { L10n.tr(g, it) },
            ecoTab) { ecoTab = it }
        y = beginContent(c,r,y)
        if (ecoTab==0 || ecoTab==1 || ecoTab==4) {
            val banner = Haat.banner(g)
            text(c,banner,r.left+30f*u,y+29f*u,fitSize(banner,r.width()-70f*u,22f),0xFFFFD166.toInt(),true)
            y += 48f*u
        }
        when (ecoTab) {
            0 -> for (good in Good.values()) {
                val (arrow, pct) = Economy.trend(g, good)
                val others = Maps.CATALOG.filter { it.id != g.mapId }.take(2)
                    .joinToString(" · ") { "${L10n.mapName(g,it)} ${L10n.num(g, Economy.otherMapPrice(g, good, it.id))}" }
                y = overlayRow(c, r, y,
                    "${L10n.goodLabel(g, good)} ${num(Economy.currentPrice(g, good))} ${if (en()) "taka" else "টাকা"}/${L10n.goodUnit(g, good)} $arrow${num(pct)}%",
                    "${L10n.tr(g, "stock", L10n.num(g, Economy.stockOf(g, good)))} · " +
                        "${L10n.tr(g, "history")}: ${Economy.historyLine(g, good)} · " +
                        "${L10n.tr(g, "other_maps")}: $others",
                    if (Economy.stockOf(g, good) > 5) "${tr("sell")} ${num(5)}" else null,
                    { Simulation.say(g, Economy.sellAtMarket(g, good, 5)) })

            }
            1 -> for (item in ShopItem.values()) {
                y = overlayRow(c, r, y,
                    "${L10n.shopLabel(g, item)} — ${num(Economy.shopPrice(g, item))} ${if (en()) "taka" else "টাকা"} · " +
                        L10n.tr(g, "stock", L10n.num(g, g.economy.stock(item))),
                    L10n.shopDesc(g, item),
                    L10n.tr(g, "buy"), { Simulation.say(g, Economy.buyItem(g, item)) },
                    L10n.tr(g, "use"), { Simulation.say(g, Economy.useItem(g, item)) })

            }
            2 -> {
                for (offer in Economy.loanOffers(g)) {
                    y = overlayRow(c, r, y,
                        if (en()) "${num(offer.amount)} taka · ${num(offer.ratePct)}%/month · ${num(offer.months)} months" else "${num(offer.amount)} টাকা · মাসে ${num(offer.ratePct)}% সুদ · ${num(offer.months)} মাস",
                        if (en()) "Total repay about ${num(offer.totalRepay())} taka" else "মোট শোধ প্রায় ${num(offer.totalRepay())} টাকা",
                        L10n.tr(g, "buy").replace("কেনো", "নাও").replace("Buy", "Take"),
                        { Simulation.say(g, Economy.takeOffer(g, offer)) })
                }
                for (loan in g.activeLoans()) {
                    val overdue = loan.isOverdue(g.year, g.month, g.day)
                    y = overlayRow(c, r, y,
                        (if (en()) "${loan.lender}: ${num(loan.balance)} taka left" else "${loan.lender}: বাকি ${num(loan.balance)} টাকা") +
                            if (overdue) (if (en()) " (overdue!)" else " (মেয়াদ পেরিয়েছে!)") else "",
                        if (en()) "Due: ${L10n.monthLabel(g, loan.dueMonth)} ${num(loan.dueYear)} · ${num(loan.interestPctPerMonth)}%/month" else "মেয়াদ: ${L10n.monthLabel(g, loan.dueMonth)} ${num(loan.dueYear)} · মাসে ${num(loan.interestPctPerMonth)}% সুদ",
                        "${tr("repay")} ${num(100)}",
                        { Simulation.say(g, Economy.repay(g, loan.id, 100)) },
                        L10n.tr(g, "extend"),
                        { Simulation.say(g, Economy.extendLoan(g, loan.id)) })

                }
            }
            3 -> {
                y = overlayRow(c, r, y,
                    if (en()) "Development fund: ${num(g.economy.fund)} taka" else "উন্নয়ন তহবিল: ${num(g.economy.fund)} টাকা",
                    if (en()) "Tax comes monthly from family and business income; never from poor families." else "কর পরিবার ও ব্যবসার আয় থেকে মাসে একবার; দরিদ্র পরিবার থেকে নয়।",
                    L10n.tr(g, "tax_rate", L10n.num(g, g.economy.taxRatePct)),
                    {
                        g.economy.taxRatePct = when (g.economy.taxRatePct) {
                            0 -> 5; 5 -> 10; else -> 0 }
                        Simulation.say(g, L10n.tr(g, "tax_rate",
                            L10n.num(g, g.economy.taxRatePct)))
                    },
                    "${tr("donate")} ${num(200)}",
                    { Simulation.say(g, Economy.donateToFund(g, 200)) })
                for (p in Economy.FUND_PROJECTS) {
                    y = overlayRow(c, r, y, "${L10n.fundLabel(g, p.id, p.label)} — ${num(p.cost)} ${if (en()) "taka" else "টাকা"}",
                        L10n.fundDesc(g, p.id, p.desc), tr("use"),
                        { Simulation.say(g, Economy.spendFund(g, p.id)) })
                }
                y = overlayRow(c, r, y,
                    if (g.economy.helpEnabled) L10n.tr(g, "help_toggle_on")
                    else L10n.tr(g, "help_toggle_off"),
                    if (en()) "When on, prosperous families give a small monthly share to the poor. Fully optional." else "চালু থাকলে সমৃদ্ধ পরিবার মাসে ছোট অংশ দরিদ্রদের দেয়। সম্পূর্ণ ঐচ্ছিক।",
                    if (g.economy.helpEnabled) tr("off") else tr("on"),
                    {
                        g.economy.helpEnabled = !g.economy.helpEnabled
                        Simulation.say(g, if (g.economy.helpEnabled)
                            L10n.tr(g, "help_toggle_on") else L10n.tr(g, "help_toggle_off"))
                    },
                    "${tr("give_help")} ${num(200)}",
                    { Simulation.say(g, Economy.distributeHelp(g, 200, fromFund = false)) })
                val ledgerLines = g.economy.ledger.takeLast(4)
                for (e in ledgerLines) {
                    text(c, "${if (en()) "Ledger" else "হিসাব"}: ${e.label} ${if (e.amount >= 0) "+" else ""}${num(e.amount)}",
                        r.left + 30f * u, y + 24f * u, 19f, 0xFFBFE3C8.toInt())
                    y += 30f * u
                }
            }
            4 -> {
                val docked = g.economy.tradeDockedDays > 0
                val status = if (docked)
                    if (en()) "Boat docked — ${num(g.economy.tradeDockedDays)} more days" else "নৌকা ঘাটে আছে — আরো ${num(g.economy.tradeDockedDays)} দিন"
                else {
                    val wait = max(0, g.economy.tradeNextDayAbs - g.dayAbs())
                    if (en()) "Boat in about ${num(wait)} days (sooner with a ghat)" else "নৌকা আসবে প্রায় ${num(wait)} দিনে (ঘাট থাকলে তাড়াতাড়ি)"
                }
                y = overlayRow(c, r, y, status,
                    if (en()) "Import shop items · Export crops, fish, fruit and wood" else "দোকানের পণ্য আমদানি · ধান, সবজি, সরিষা, মাছ, ফল ও কাঠ রপ্তানি",
                    if (docked) L10n.tr(g, "haggle") else null,
                    { Simulation.say(g, Economy.haggle(g, kotlin.random.Random.Default)) },
                    if (docked) L10n.tr(g, "wait") else null,
                    { showEconomy = false })
                val trade=g.life.trade
                y=overlayRow(c,r,y,if(en()) "Neighbour trade · 3 units from the supply store" else "প্রতিবেশী বাণিজ্য · সরবরাহ গুদামের ৩ একক",
                    if(en()) "Risk "+num(trade.risk())+"% of losing half (rounded up). Price drop up to 15%. Receipts in Warehouse."
                    else "৩টির মধ্যে ২টি হারানোর ঝুঁকি "+num(trade.risk())+"%, দর কমতে পারে ১৫%। হিসাব গুদামে।")
                y=overlayRow(c,r,y,if (en()) "One agreement · auto export on days 5 and 20" else "একটি চুক্তি · ৫ ও ২০ তারিখে স্বয়ংক্রিয় রপ্তানি",
                    if (en()) "+8 points on primary export, −8 on import. Freight per trip." else "মূল রপ্তানিতে +৮, আমদানিতে −৮ শতাংশ পয়েন্ট। ভাড়া প্রতি যাত্রায়।")
                for (i in trade.ports.indices) {
                    val p=trade.ports[i]; val active=trade.contract==i
                    val fee=trade.freight(i)
                    y=overlayRow(c,r,y,trade.portName(i)+(if(en()) " · Freight ৳" else " · ভাড়া ৳")+num(fee),
                        wareName(g,p.buys)+(if(en()) " · Sell at ৳" else " · বিক্রিদর ৳")+num(trade.quote(i,true)),
                        if(en()) "Export" else "রপ্তানি",{ Simulation.say(g,trade.order(i,true)) },
                        if(active) { if(en()) "Cancel" else "বাতিল" } else if(en()) "Sign" else "চুক্তি",{ Simulation.say(g,trade.agreement(i)) })
                    val buy=trade.quote(i,false)
                    y=overlayRow(c,r,y,wareName(g,p.sells)+(if(en()) " · Buy/sell ৳" else " · ক্রয়/বিক্রয় ৳")+num(buy)+"/"+num(trade.quote(i,true,true)),
                        (if(en()) "Import total ৳" else "আমদানি মোট ৳")+num(3*buy+fee),
                        if(en()) "Import" else "আমদানি",{ Simulation.say(g,trade.order(i,false)) },
                        if(en()) "Export" else "রপ্তানি",{ Simulation.say(g,trade.order(i,true,true)) })
                }
                if (docked) {
                    for (item in ShopItem.entries) {
                        y = overlayRow(c, r, y,
                            "${L10n.shopLabel(g, item)} — ${num(Economy.importPrice(g, item))} ${if (en()) "taka" else "টাকা"}",
                            "", L10n.tr(g, "buy"),
                            { Simulation.say(g, Economy.buyImport(g, item)) })
                    }
                    for (good in Good.entries) {
                        y = overlayRow(c, r, y,
                            "${L10n.goodLabel(g, good)} — ${num(Economy.exportPrice(g, good))} ${if (en()) "taka" else "টাকা"}/${L10n.goodUnit(g, good)} · " +
                                L10n.tr(g, "stock", L10n.num(g, Economy.stockOf(g, good))),
                            "", "${tr("sell")} ${num(5)}",
                            { Simulation.say(g, Economy.sellExport(g, good, 5)) })

                    }
                }
            }
            else -> {
                for (fam in g.families) {
                    val b = Economy.familyBudget(g, fam)
                    y = overlayRow(c, r, y,
                        "${fam.name} — ${if (en()) when (b.tier) { Economy.Tier.POOR -> "Poor"; Economy.Tier.LOWER_MIDDLE -> "Lower-middle"; Economy.Tier.MIDDLE -> "Middle"; Economy.Tier.PROSPEROUS -> "Prosperous" } else b.tier.label} · ${if (en()) "savings" else "জমা"} ${num(fam.savings)} ${if (en()) "taka" else "টাকা"}",
                        if (en()) "Income ~${num(b.income)}/mo · expense ~${num(b.expense)} · happy ${num(fam.happiness)}% · members ${num(fam.memberIds.size)}" else "মাসিক আয় প্রায় ${num(b.income)} · খরচ প্রায় ${num(b.expense)} · সুখ ${num(fam.happiness)}% · সদস্য ${num(fam.memberIds.size)}")

                }
                text(c, if (en()) "Total help given: ${num(g.economy.helpGivenTotal)} taka" else "সাহায্য মোট দেওয়া হয়েছে: ${num(g.economy.helpGivenTotal)} টাকা",
                    r.left + 30f * u, y + 28f * u, 20f, 0xFFBFE3C8.toInt())
            }
        }
        endContent(c,y+36f*u)
        overlayClose(c, r) { showEconomy = false }
    }

    /** E: গল্পের জার্নাল — অধ্যায়, চরিত্র, সিদ্ধান্ত, সমাপ্তি। */
    private fun drawJournal(c: Canvas) {
        val hw = min(980f * u, width - 32f * u)
        val r = RectF(width / 2f - hw / 2, 70f * u, width / 2f + hw / 2, height - 96f * u)
        panel(c, r, Color.argb(246, 12, 40, 28), 22f)
        text(c, L10n.tr(g, "journal"), r.left + 30f * u, r.top + 46f * u, 30f,
            0xFFFFD166.toInt(), true)
        val ch = StoryArc.chapterOf(g)
        if (journalTab == 4) {
            text(c, L10n.mapName(g, g.mapDef()), r.left + 30f * u, r.top + 82f * u, 21f, Color.WHITE)
        } else text(c, "${takeSafe(g.charName.ifEmpty { "সোনার গ্রাম" }, 20)} · " +
            "${if (en()) "Chapter" else "অধ্যায়"} ${num(ch)}/${num(6)} · " +
            "${if (en()) "Scene" else "দৃশ্য"} ${num(min(g.story.sceneIndex, StoryArc.SCENES.size))}/${num(StoryArc.SCENES.size)}",
            r.left + 30f * u, r.top + 82f * u, 21f, Color.WHITE)
        var y = overlayTabs(c, r, listOf("tab_chapters", "tab_characters",
            "tab_choices", "tab_ending", "tab_map_story").map { L10n.tr(g, it) },
            journalTab) { journalTab = it }
        y = beginContent(c,r,y)
        fun paragraph(value: String, heading: Boolean = false) {
            val size = if (heading) 23f else 21f
            val step = size * 1.5f * u * g.settings.fontScale
            for (line in layoutLines(value, r.width() - 68f * u, size, 80)) {
                y += step
                text(c, line, r.left + 30f * u, y, size, if (heading) 0xFFFFD166.toInt() else Color.WHITE)
            }
            y += 12f * u
        }
        when (journalTab) {
            4 -> for ((i, line) in WorldStory.journal(g).withIndex()) {
                paragraph(line, i < 2 || line.startsWith("▶") || line.startsWith("✓"))
            }
            0 -> {
                for (line in StoryArc.journalLines(g)) {
                    text(c, line, r.left + 30f * u, y + 26f * u, 21f, Color.WHITE)
                    y += 34f * u
                }
                y += 8f * u
                val q = Story.quests.getOrNull(g.questIndex)
                text(c, if (q != null) "${if (en()) "Current goal" else "চলমান লক্ষ্য"}: ${Official.questTitle(g, g.questIndex)} — ${Official.questGoal(g, g.questIndex)} (${Official.questProgress(g, g.questIndex)})"
                    else if (en()) "All goals done — the village stands on its own." else "সব লক্ষ্য শেষ — গ্রাম এখন নিজের পায়ে।",
                    r.left + 30f * u, y + 26f * u, 21f, 0xFFFFD166.toInt(), true)
                y += 36f * u
                text(c, "${if (en()) "Goals done" else "শেষ লক্ষ্য"}: ${num(min(g.questIndex, Story.quests.size))}/${num(Story.quests.size)}",
                    r.left + 30f * u, y + 26f * u, 20f, 0xFFBFE3C8.toInt())
            }
            1 -> {
                val entries = LifeStories.entries(g)
                for ((i,entry) in entries.withIndex()) {
                    if (y+100f*u <= contentRect.top || y >= contentRect.bottom) { y+=100f*u; continue }
                    val actor = StoryArc.CHARACTERS.getOrNull(i)
                    val role = actor?.let { if(en()) it.roleEn else it.roleBn }.orEmpty()
                    y = overlayRow(c,r,y,entry.title,role,if(en()) "Read" else "পড়ুন",{
                        val book = entry.open()
                        val details = actor?.let { StoryArc.characterLines(g,it).drop(1).dropLast(1).joinToString("\n\n") }.orEmpty()
                        if (details.isEmpty()) onLifeStoryRequest?.invoke(book,en())
                        else onLifeStoryRequest?.invoke(book.copy(parts=book.parts+LifeStories.Part(LifeStories.Stage.PORTRAIT,details)),en())
                    })
                }
            }
            2 -> for (line in StoryArc.choiceLines(g)) paragraph(line)
            else -> {
                if (g.story.endingId.isEmpty()) {
                    wrapText(c, if (en()) "Finish all six chapters to see how your choices and the village shape the ending." else "সমাপ্তি এখনো আসেনি — ছয় অধ্যায়ের গল্প শেষ হলে গ্রামের ভবিষ্যৎ এখানে দেখা যাবে। তোমার সিদ্ধান্ত, সনদে ভোট ও গ্রামের অবস্থা মিলে পাঁচটি সমাপ্তির একটি ঠিক হবে।",
                        r.left + 30f * u, y + 34f * u, r.width() - 60f * u, 22f,
                        Color.WHITE, maxLines = 5)
                } else {
                    for (line in StoryArc.endingStatsLines(g)) {
                        wrapText(c, line, r.left + 30f * u, y + 30f * u,
                            r.width() - 60f * u, 21f, Color.WHITE, maxLines = 3)
                        y += 78f * u
                    }
                }
            }
        }
        endContent(c,y+144f*u)
        overlayClose(c, r) { showJournal = false }
    }

    /** মানচিত্র পর্দা: বাঁয়ে মিনিম্যাপ (ক্যামেরা বাক্সসহ), ডানে ম্যাপ বাছাই। */
    private fun drawMaps(c: Canvas) {
        mapButtons.clear()
        val hw = min(1360f * u, width - 32f * u)
        val r = RectF(width / 2f - hw / 2, 56f * u, width / 2f + hw / 2, height - 40f * u)
        panel(c, r, Color.argb(248, 12, 40, 28), 22f)
        text(c, tr("maps_level"), r.left + 30f * u, r.top + 50f * u, 30f,
            0xFFFFD166.toInt(), true)
        val nextXp = Levels.xpForNext(g.level)
        val xpLine = if (nextXp != null)
            "${tr("level", num(g.level))} · ${tr("experience", num(g.xp), num(nextXp))} · ${tr("taka", g.works.wallet.displayBalance())}"
        else "${tr("level_max", num(g.level))} · ${tr("taka", g.works.wallet.displayBalance())}"
        text(c, xpLine, r.left + 30f * u, r.top + 88f * u, 22f, Color.WHITE)
        // --- মিনিম্যাপ: পুরো চর ছোট করে, ভূমির রঙ TerrainPalette থেকে ---
        val mmL = r.left + 30f * u; val mmT = r.top + 140f * u
        val mmW = minOf(400f * u, r.width() * 0.33f, (r.height() - 260f*u).coerceAtLeast(60f*u))
        val mmH = mmW * GameState.H / GameState.W
        text(c, tr("minimap"), mmL, mmT - 14f * u, 20f, 0xFFBFE3C8.toInt(), true)
        panel(c, mmL - 6f * u, mmT - 6f * u, mmL + mmW + 6f * u, mmT + mmH + 6f * u,
            Color.argb(235, 8, 30, 22), 14f)
        val cellW = mmW / GameState.W; val cellH = mmH / GameState.H
        paint.style = Paint.Style.FILL
        for (yy in 0 until GameState.H) for (xx in 0 until GameState.W) {
            val t = g.tiles[yy][xx]
            paint.color = (0xFF shl 24) or TerrainPalette.terrainColor(t.type, 1f)
            c.drawRect(mmL + xx * cellW, mmT + yy * cellH,
                mmL + (xx + 1) * cellW + 0.5f, mmT + (yy + 1) * cellH + 0.5f, paint)
        }
        // ভবন সোনালি বিন্দু, ক্যামেরা সাদা বাক্স
        paint.color = 0xFFFFD166.toInt()
        for (b in g.buildings) c.drawCircle(mmL + (b.x + 0.5f) * cellW,
            mmT + (b.y + 0.5f) * cellH, max(2f, cellW * 0.32f), paint)
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 2.4f * u
        paint.color = Color.WHITE
        val viewW = width / tilePx; val viewH = height / tilePx
        tmpRect.set(mmL + camX * cellW, mmT + camY * cellH,
            mmL + (camX + viewW) * cellW, mmT + (camY + viewH) * cellH)
        c.drawRect(tmpRect, paint)
        paint.style = Paint.Style.FILL
        // মিনিম্যাপে ছুঁলে ক্যামেরা সেখানে যায়
        val mmBtn = newBtn(mmL, mmT, mmL + mmW, mmT + mmH, "", {})
        mapButtons.add(mmBtn)
        // --- ম্যাপ তালিকা (ডান দিকে, স্ক্রলযোগ্য; বন্ধ বোতাম আলাদা নিচে) ---
        val listL = mmL + mmW + 36f * u
        val listTop = r.top + 116f * u
        val listBottom = r.bottom - 92f * u // বন্ধ বোতামের জায়গা ছেড়ে
        val rowH = 108f * u; val rowGap = 10f * u
        val contentH = Maps.CATALOG.size * (rowH + rowGap) - rowGap
        val maxScroll = max(0f, contentH - (listBottom - listTop))
        mapListScroll = mapListScroll.coerceIn(0f, maxScroll)
        mapListTop = listTop; mapListBottom = listBottom
        mapListContentH = contentH; mapListLeft = listL
        c.save()
        c.clipRect(listL - 6f * u, listTop - 4f * u, r.right - 18f * u, listBottom + 4f * u)
        var y = listTop - mapListScroll
        for (def in Maps.CATALOG) {
            if (y + rowH >= listTop && y <= listBottom) {
                val owned = def.id in g.ownedMaps
                val active = def.id == g.mapId
                panel(c, listL, y, r.right - 24f * u, y + rowH,
                    if (active) Color.argb(235, 28, 94, 60) else Color.argb(215, 18, 58, 40), 16f)
                text(c, L10n.mapName(g, def), listL + 20f * u, y + 34f * u, 23f,
                    0xFFFFD166.toInt(), true)
                wrapText(c, L10n.mapDesc(g, def), listL + 20f * u, y + 64f * u,
                    r.right - listL - 290f * u, 18f, Color.WHITE, maxLines = 2)
                val actionLabel = when {
                    active -> tr("here_now")
                    owned -> tr("travel")
                    g.level < def.requiredLevel -> tr("need_level", num(def.requiredLevel))
                    else -> tr("buy_for", num(def.price))
                }
                // ছোঁয়ার এলাকা দৃশ্যমান অংশেই সীমাবদ্ধ
                val btn = newBtn(r.right - 268f * u, max(y + 12f * u, listTop),
                    r.right - 40f * u, min(y + rowH - 12f * u, listBottom),
                    actionLabel, { onMapTap(def.id) }, active)
                panel(c, r.right - 268f * u, y + 12f * u, r.right - 40f * u,
                    y + rowH - 12f * u,
                    if (active) 0xFFF2B705.toInt() else Color.argb(230, 28, 74, 52), 14f)
                text(c, actionLabel, r.right - 154f * u, y + rowH / 2f + 8f * u,
                    fitSize(actionLabel, 212f * u, 21f),
                    if (active) 0xFF1F2A14.toInt() else Color.WHITE, true, Paint.Align.CENTER)
                mapButtons.add(btn)
            }
            y += rowH + rowGap
        }
        c.restore()
        if (maxScroll > 0f) { // স্ক্রলবার: আরো ম্যাপ আছে বোঝা যাবে
            val trackH = listBottom - listTop
            val thumbH = max(48f * u, trackH * trackH / contentH)
            val thumbY = listTop + (trackH - thumbH) * (mapListScroll / maxScroll)
            paint.style = Paint.Style.FILL; paint.color = Color.argb(90, 255, 255, 255)
            c.drawRoundRect(r.right - 16f * u, listTop, r.right - 10f * u, listBottom,
                3f * u, 3f * u, paint)
            paint.color = 0xFFFFD166.toInt()
            c.drawRoundRect(r.right - 16f * u, thumbY, r.right - 10f * u, thumbY + thumbH,
                3f * u, 3f * u, paint)
            text(c, if (en()) "↕ scroll" else "↕ টেনে দেখুন", listL + 4f * u,
                listBottom + 34f * u, 18f, 0xFFBFE3C8.toInt(), true)
        }
        val closeBtn = newBtn(r.right - 300f * u, r.bottom - 76f * u,
            r.right - 28f * u, r.bottom - 12f * u, tr("close"), { showMaps = false })
        panel(c, closeBtn.rect, Color.argb(230, 28, 74, 52), 14f)
        text(c, tr("close"), closeBtn.rect.centerX(), closeBtn.rect.centerY() + 8f * u,
            22f, Color.WHITE, true, Paint.Align.CENTER)
        mapButtons.add(closeBtn)
        // মিনিম্যাপ ট্যাপের অ্যাকশন (অবস্থান জানা থাকায় এখানে বসে)
        mmBtn.action = {
            // handleTap অবস্থান দেয় না; শেষ ট্যাপের জায়গা থেকে ক্যামেরা সরাই
            val fx = ((lastTapX - mmL) / mmW).coerceIn(0f, 1f)
            val fy = ((lastTapY - mmT) / mmH).coerceIn(0f, 1f)
            camX = fx * GameState.W - width / (2f * tilePx)
            camY = fy * GameState.H - height / (2f * tilePx)
            clampCam(); showMaps = false
        }
    }

    private fun onMapTap(mapId: String) {
        if (mapId == g.mapId) { Simulation.say(g, if (en()) "You are already in ${L10n.mapName(g, g.mapDef())}." else "তুমি এখন ${g.mapDef().name}-এই আছো।"); return }
        if (mapId !in g.ownedMaps) {
            val result = synchronized(g) { Simulation.buyMap(g, mapId) }
            Simulation.say(g, result.message)
            if (result.success) { SoundEngine.coin(); queueSave() } else SoundEngine.error()
            return
        }
        // Flush before parking the old world. A pending writer may still hold
        // its reference, which is about to lose the active map registry.
        if (!saveBlocked && !SaveManager.save(context,g)) { showSaveError(); return }
        val target = synchronized(g) { Simulation.switchMap(g, mapId) }
        if (target == null) {
            Simulation.say(g, Simulation.lastMapError); SoundEngine.error(); return
        }
        adoptState(target)
        Simulation.say(g, if (en()) "You have arrived in ${L10n.mapName(g, g.mapDef())}. Your previous village is safe in its own save." else "${g.mapDef().name}-এ এসেছ। আগের গ্রামটা আলাদা সেভে নিরাপদ আছে।")
        SoundEngine.quest()
        queueSave()
    }

    /** Word-wrap [s] to at most [maxLines] lines fitting [maxW] px at [size]. */
    private fun layoutLines(s: String, maxW: Float, size: Float, maxLines: Int = 6): List<String> {
        val safeSize = finiteClamp(size, 22f, 8f, 64f)
        val safeMaxW = finiteClamp(maxW, 300f, 40f, 100000f)
        val cap = maxLines.coerceIn(1, 80)
        paint.textSize = safeSize * u * g.settings.fontScale; paint.typeface = Typeface.DEFAULT
        val out = mutableListOf<String>()
        // Explicit newlines (crash detail) are honoured line by line; long
        // lines wrap by word and are clipped Unicode-safely at the cap.
        for (para in s.split("\n")) {
            var line = ""
            for (w in para.split(" ")) {
                val test = if (line.isEmpty()) w else "$line $w"
                if (paint.measureText(test) > safeMaxW && line.isNotEmpty()) {
                    out.add(truncateSafe(line, 220))
                    if (out.size >= cap) return out
                    line = w
                } else line = test
            }
            if (line.isNotEmpty()) {
                out.add(truncateSafe(line, 220))
                if (out.size >= cap) return out
            }
        }
        return out.ifEmpty { listOf("") }
    }

    private fun wrapText(c: Canvas, s: String, x: Float, y: Float, maxW: Float, size: Float, color: Int, maxLines: Int = 6) {
        val safeSize = finiteClamp(size, 22f, 8f, 64f)
        val lines = layoutLines(s, maxW, safeSize, maxLines)
        var ly = y
        for (ln in lines) {
            text(c, ln, x, ly, safeSize, color)
            ly += safeSize * u * 1.45f
        }
    }

    /** পর্দার বিন্দু থেকে টাইল; মানচিত্রের বাইরে হলে null। */
    private fun tileAt(x: Float, y: Float): Pair<Int, Int>? {
        tilePx = finiteClamp(tilePx, 64f, 34f, 130f)
        val tx = floor(camX + x / tilePx).toInt()
        val ty = floor(camY + y / tilePx).toInt()
        return if (tx in 0 until GameState.W && ty in 0 until GameState.H) tx to ty else null
    }
    private fun worldOpen() = screen == UiScreen.NONE && !showHelp && !showMaps &&
        !showEconomy && !showJournal && !showTopMenu

    // Use the same hit boxes at press and release. A map drag can never end
    // as a hammer tap, including when Android coalesces the last MOVE.
    private fun hit(x: Float, y: Float): Int {
        val list = when {
            showMaps -> mapButtons
            !worldOpen() && !showTopMenu -> overlayButtons
            else -> buttons
        }
        for (i in list.indices) if (list[i].rect.contains(x,y)) return i
        if (hasDialogueRect && dialogueRectObj.contains(x,y)) return -2
        if (inspectRectShown && inspectRectObj.contains(x,y)) return -3
        if (y >= height - panels.reservedBottomPx(u)) return -4
        return -1
    }
    private var pressed = -1
    private val gestures = GameTouch(object : GameTouch.Output {
        override fun tap(x: Float, y: Float) {
            if(guestMap==null) handleTap(x,y) else if(x<=550*u && y<=98*u) leaveVisit()
        }
        override fun stroke(x: Float, y: Float) {
            val tile = if (worldOpen() && hit(x,y) == -1) tileAt(x,y) else null
            val kit = panels.selectedKit()
            marks.line(tile,kit == Kit.CANAL || kit == Kit.ROAD)
        }
        override fun finishStroke(cancel: Boolean) { marks.finish(cancel) }
        override fun scroll(dy: Float) {
            if (showEconomy || showJournal || screen==UiScreen.WAREHOUSE || screen==UiScreen.WORKERS) {
                contentScroll = (contentScroll - dy).coerceIn(0f,contentLimit); return
            }
            mapListScroll = (mapListScroll - dy).coerceIn(0f,
                max(0f,mapListContentH - (mapListBottom - mapListTop)))
        }
        override fun camera(x: Float,y: Float,dx: Float,dy: Float,scale: Float) {
            if (guestMap!=null || worldOpen()) zoomBy(scale,x,y,dx,dy)
        }
    })

    override fun onTouchEvent(e: MotionEvent): Boolean {
        if (frozen || width <= 0 || height <= 0) return true
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if(guestMap!=null) { gestures.down(e.x,e.y,GameTouch.Mode.PAN,14f*u,true); return true }
                pressed = hit(e.x,e.y)
                val mode = when {
                    (showEconomy || showJournal || screen==UiScreen.WAREHOUSE || screen==UiScreen.WORKERS) && contentRect.contains(e.x,e.y) -> GameTouch.Mode.SCROLL
                    showMaps && e.x >= mapListLeft && e.y in mapListTop..mapListBottom -> GameTouch.Mode.SCROLL
                    !worldOpen() || pressed != -1 -> GameTouch.Mode.BUTTON
                    panels.toolsVisible && panels.isRepeatableSelected() -> GameTouch.Mode.PAINT
                    else -> GameTouch.Mode.PAN
                }
                gestures.down(e.x,e.y,mode,14f*u,worldOpen())
            }
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_MOVE -> {
                val skip = if (e.actionMasked == MotionEvent.ACTION_POINTER_UP) e.actionIndex else -1
                val a = if (skip == 0) 1 else 0
                val b = if (skip == a+1) a+2 else a+1
                if (b < e.pointerCount) gestures.pointers(e.getX(a),e.getY(a),e.getX(b),e.getY(b),
                    changed = e.actionMasked != MotionEvent.ACTION_MOVE)
                else if (skip >= 0) gestures.pointers(e.getX(a),e.getY(a))
                else gestures.move(e.x,e.y)
            }
            MotionEvent.ACTION_UP -> gestures.up(e.x,e.y,e.eventTime-e.downTime,guestMap!=null || pressed == hit(e.x,e.y))
            MotionEvent.ACTION_CANCEL -> gestures.cancel()
        }
        invalidate()
        return true
    }

    private fun clampCam() {
        tilePx = finiteClamp(tilePx, 64f, 34f, 130f)
        camX = finiteClamp(camX, 18f, -4f, max(-4f, GameState.W - width / tilePx + 4f))
        camY = finiteClamp(camY, 15f, -3f, max(-3f, GameState.H - height / tilePx + 3f))
    }
    private fun onRestoreTap() { desk().backups() }

    private fun onFreshTap() {
        if (confirmAction != "fresh") {
            confirmAction = "fresh"
            Simulation.say(g, "নতুন গ্রাম শুরু করলে এই পর্দার গ্রামটাই সেভ হবে। পুরনো সেভের ব্যাকআপ ফাইল থেকে যাবে। নিশ্চিত হলে আবার চাপো।")
            return
        }
        confirmAction = null
        if (!SaveManager.startFresh(context,g)) { showSaveError(); return }
        saveBlocked = false
        showHelp = false
        Simulation.say(g, "নতুন গ্রাম শুরু হলো। পুরনো ব্যাকআপ চাইলে মেনুর সাহায্য পর্দা থেকে ফেরত আনতে পারবে।")
    }

    private fun handleTap(x: Float, y: Float) {
        lastTapX = x; lastTapY = y
        if (screen != UiScreen.NONE) {
            for (b in overlayButtons) if (b.rect.contains(x, y)) {
                SoundEngine.click(); b.action(); return
            }
            return
        }
        if (showEconomy || showJournal) {
            for (b in overlayButtons) if (b.rect.contains(x, y)) {
                SoundEngine.click(); b.action(); return
            }
            return
        }
        if (showMaps) {
            for (b in mapButtons) if (b.rect.contains(x, y)) { b.action(); return }
            return
        }
        if (showHelp) {
            for (b in overlayButtons) if (b.rect.contains(x, y)) {
                SoundEngine.click(); b.action(); return
            }
            for (b in helpButtons) if (b.rect.contains(x, y)) { b.action(); return }
            return
        }
        if (showTopMenu) {
            buttons.firstOrNull { it.rect.contains(x,y) }?.let { it.action(); return }
            showTopMenu = false; return
        }
        if (hasDialogueRect && dialogueRectObj.contains(x,y) && nextLine > 0) {
            dialogueLine = nextLine; return
        }
        // পছন্দের বোতাম সবার আগে (সংলাপ বাক্সের ভেতরে)
        if (StoryArc.pendingChoice(g) != null) {
            for (b in overlayButtons) if (b.rect.contains(x, y)) {
                SoundEngine.click(); b.action(); return
            }
            if (hasDialogueRect && dialogueRectObj.contains(x, y)) return
        }
        // Dialogue advances only when its own box is tapped — never swallows toolbar taps.
        if (g.dialogue != null && hasDialogueRect && dialogueRectObj.contains(x, y)) {
            // E: গল্পের দৃশ্য শেষ করা (পছন্দ বাকি থাকলে বন্ধ হয় না)
            if (!StoryArc.onDialogueDismissed(g)) return
            if (g.dialogueKind == 1 && g.questIndex in Story.quests.indices) {
                g.dialogue = Official.questLine(g, g.questIndex)
                g.dialogueWho = Official.questWho(g, g.questIndex); g.dialogueKind = 0
            } else g.dialogue = null
            queueSave()
            return
        }
        val before = panels.selectedKit()
        if (panels.tap(x, y)) {
            if (panels.selectedKit() != before) {
                when (panels.selectedKit()) {
                    Kit.CANAL_BUY -> Simulation.say(g,if (en()) "Mark a flowing canal. Small boat ৳450."
                        else "সচল খালে চিহ্ন দিন। ছোট নৌকা ৪৫০ টাকা।")
                    Kit.CANAL_SEND -> Simulation.say(g,if (g.canalBoat.cargo>0 && !g.canalBoat.sailing) {
                        if (en()) "Mark a flowing canal to resume your delivery for free." else "সচল খালে চিহ্ন দিন। আগের চালানে আবার ভাড়া লাগবে না।"
                    } else if (en()) "Mark a canal linked to a market or jetty. 5 spare rice, ৳10 freight."
                        else "বাজার বা ঘাটে যুক্ত খালে চিহ্ন দিন। ৫ বাড়তি ধান, ভাড়া ১০ টাকা।")
                    Kit.BRIDGE -> Simulation.say(g,if (en()) "Mark water between opposite dry banks. ৳${g.config.bridgeCostTaka} and ${g.config.bridgeCostWood} wood."
                        else "মুখোমুখি দুই শুকনো পাড়ের মাঝে চিহ্ন দিন। ${num(g.config.bridgeCostTaka)} টাকা ও ${num(g.config.bridgeCostWood)} কাঠ।")
                    else -> Unit
                }
                marks.clear()
                inspectTile = null; inspectExpanded = false; selected = null
            }
            SoundEngine.click(); queueSave(); return
        }
        for (b in buttons) if (b.rect.contains(x, y)) { SoundEngine.click(); b.action(); return }
        if (inspectRectShown && inspectRectObj.contains(x, y)) return
        if (g.works.panels.mapOnly || y >= height - panels.reservedBottomPx(u)) return
        val tile = tileAt(x,y) ?: return
        val kit = panels.selectedKit()
        if (kit != null && kit != Kit.SELECT) {
            if (!panels.toolsVisible) return
            panels.toggleMark(marks,tile)
            selected = null
        } else {
            inspectedWorker = g.workers.firstOrNull { it.x.toInt()==tile.first && it.y.toInt()==tile.second }
            residentId=g.villagers.firstOrNull { it.x.toInt()==tile.first && it.y.toInt()==tile.second }?.id
            inspectingBoat = inspectedWorker==null && g.canalBoat.at(tile.first,tile.second)
            selected = tile; inspectTile = tile; inspectExpanded = false
            g.works.panels.show(FoldPanels.Part.DIALOG)
        }
        SoundEngine.click()
    }
}
