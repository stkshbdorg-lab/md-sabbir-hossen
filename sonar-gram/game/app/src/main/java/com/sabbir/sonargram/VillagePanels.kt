package com.sabbir.sonargram

import kotlin.math.*

import android.graphics.Canvas
import android.graphics.Paint

/**
 * v1.2 নিচের বার: ক্যাটাগরি ট্যাব (বড় আইকন + স্পষ্ট নাম, বর্তমানটা সোনালি)
 * ও তার নিচে মোটা টুল কার্ড। প্রতিটা ছোঁয়ার জায়গা কমপক্ষে ~৪৮dp
 * (96×unit, যেখানে 1dp = 2×unit), বোতামের মাঝে ফাঁক, চিকন-লম্বা নয়।
 * ডান পাশের রহস্যময় হ্যান্ডল-সারি বাদ: ভাঁজ বোতাম বারের ভেতরেই,
 * ভাঁজ হলে নামসহ চিপ থাকে। Layout ও hit-test একই জ্যামিতি ব্যবহার করে।
 * UI thread only. লেখা/তালিকা তৈরি হয় শুধু ট্যাপে, প্রতি ফ্রেমে নয়।
 */
class VillagePanels(private val works: VillageWorks) {
    private val g = works.g
    private val fold = works.panels
    private val catalog = ToolCatalog(works)
    private val groups = Category.values()
    private val catIcons = arrayOf("🏠", "🌾", "💧", "🛤", "🧺", "🏫", "🌳", "🎒", "🐄")
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { textAlign = Paint.Align.CENTER }
    private val ink = 0xF0123E35.toInt()
    private val cardBg = 0xFF1C4A34.toInt()
    private val accent = 0xFFFFD26A.toInt()
    private val cream = 0xFFFFF5D5.toInt()
    private var unit = 1f
    private var width = 0f
    private var height = 0f
    private var group = 0
    private var page = 0
    private var query = ""
    private var list = catalog.search(query, groups[group])
    private var selected: Kit? = null
    // টুল কার্ডের জ্যামিতি
    private var slots = 1; private var cardW = 0f; private var startX = 0f
    private var arrows = false
    private val en get() = L10n.isEn(g)
    private val open get() = fold.interactive(FoldPanels.Part.TOOLS)
    val toolsVisible get() = open
    private val fs get() = finiteClamp(g.settings.fontScale, 1f, 0.85f, 1.3f)

    companion object {
        // সব মাপ unit-এ (1dp = 2 unit): 96 unit = 48dp ছোঁয়ার জায়গা।
        const val M = 10f; const val GAP = 8f; const val PAD = 8f
        const val CAT_H = 96f; const val TOOL_H = 96f; const val SEL_H = 96f
        const val CHIP_H = 96f; const val FOLD_W = 132f; const val ARROW_W = 96f
        const val BAR_H = PAD + CAT_H + GAP + TOOL_H + PAD
    }

    /** নিচে UI কতটা জায়গা নিচ্ছে (px) — সংলাপ/বিবরণ তার ওপরে বসবে। */
    fun reservedBottomPx(u: Float): Float {
        val uu = finiteClamp(u, 1f, .1f, 8f)
        return when {
            fold.mapOnly || fold.hidden(FoldPanels.Part.TOOLS) -> (CHIP_H + 24f) * uu
            selected != null -> (BAR_H + GAP + SEL_H) * uu
            else -> BAR_H * uu
        }
    }

    private fun barTop() = height - BAR_H * unit
    private fun catY() = barTop() + PAD * unit
    private fun toolY() = catY() + (CAT_H + GAP) * unit
    private fun availW() = max(80f * unit, width - 2f * M * unit)
    private fun foldBtnX() = width - M * unit - FOLD_W * unit
    private fun tabW(): Float {
        val tabsW = availW() - FOLD_W * unit - GAP * unit
        return max(60f * unit, (tabsW - (groups.size - 1) * GAP * unit) / groups.size)
    }
    private fun chipRectW() = min(availW(), 340f * unit)

    private fun box(c: Canvas, x: Float, y: Float, w: Float, h: Float,
                    fill: Int, stroke: Int = 0) {
        p.style = Paint.Style.FILL; p.color = fill
        c.drawRoundRect(x, y, x + w, y + h, 16f * unit, 16f * unit, p)
        if (stroke != 0) {
            p.style = Paint.Style.STROKE; p.strokeWidth = 3.5f * unit; p.color = stroke
            c.drawRoundRect(x, y, x + w, y + h, 16f * unit, 16f * unit, p)
            p.style = Paint.Style.FILL
        }
    }

    /** মাঝখানে লেখা; জায়গা কম হলে ফন্ট ছোট হয়, কিন্তু পড়ার নিচে নামে না। */
    private fun centerText(c: Canvas, s: String, cx: Float, cy: Float, size: Float,
                           color: Int, bold: Boolean = false, maxW: Float = 0f,
                           minSize: Float = 17f) {
        if (s.isEmpty()) return
        p.typeface = if (bold) android.graphics.Typeface.DEFAULT_BOLD
                     else android.graphics.Typeface.DEFAULT
        var sz = size
        p.textSize = sz * unit * fs
        if (maxW > 0f) while (sz > minSize && p.measureText(s) > maxW) {
            sz -= 1f; p.textSize = sz * unit * fs
        }
        if (maxW > 0 && p.measureText(s) > maxW) p.textSize *= maxW / p.measureText(s)
        p.color = color; p.textAlign = Paint.Align.CENTER
        c.drawText(s, cx, cy, p)
    }

    fun search(text: String) {
        query = text.trim()
        list = catalog.search(query, if (query.isEmpty()) groups[group] else null)
        page = 0 // v1.2.1: ক্যাটাগরি বদলালেও টুল সিলেক্ট থাকবে
    }
    private var payTokens = false
    fun select(kit: Kit?, tokens: Boolean = false) {
        selected = kit
        payTokens = tokens && kit == Kit.UPGRADE
        if (kit != null) fold.show(FoldPanels.Part.TOOLS)
    }
    fun cancel() = select(null)
    private var cachedFreight = -1
    private var cachedPayout = -1
    private var cachedEnglish = false
    private var shippingLabel = ""
    fun costAt(x: Int,y: Int): String {
        // Fixed cargo and freight. Route planning runs only on hammer press.
        if (selected==Kit.CANAL_SEND) {
            val fee = g.canalBoat.freight(); val payout = g.canalBoat.quote(g)
            if (fee!=cachedFreight || payout!=cachedPayout || en!=cachedEnglish) {
                cachedFreight=fee; cachedPayout=payout; cachedEnglish=en
                shippingLabel="৳"+L10n.num(g,fee)+" 🌾"+L10n.num(g,CanalBoat.LOAD)+"→৳"+L10n.num(g,payout)
            }
            return shippingLabel
        }
        if (selected==Kit.CANAL_BUY) return if (en) "৳450" else "৳৪৫০"
        val q = catalog.preview(selected ?: return "", x, y)
        when (q.kit) {
            Kit.FUND_PROJECT, Kit.TRAIN -> return q.effect.substringAfterLast(" · ")
            Kit.BOAT_SEND, Kit.PREPARE -> return if (q.error==null) q.effect else ""
            else -> Unit
        }
        val price = if (payTokens || q.tokens>0 && q.cash==0) "🪙"+L10n.num(g,q.tokens)
            else if (q.cash>0) "৳"+L10n.num(g,q.cash) else ""
        return price + if (q.wood>0) " 🪵"+L10n.num(g,q.wood) else ""
    }
    fun selectedKit(): Kit? = selected
    internal fun toggleMark(marks: BuildMarks, tile: Pair<Int,Int>) {
        if (!toolsVisible || selected == null || selected == Kit.SELECT || g.tile(tile.first,tile.second)==null) return
        marks.toggle(tile)
    }

    var ghostProblem:String?=null
        private set
    private val reserved=IntArray(GameState.W*GameState.H)
    private var pass=0
    internal fun drawMarks(c:Canvas, marks:BuildMarks, camX:Float, camY:Float, tilePx:Float) {
        ghostProblem=null
        val kit=selected ?: return
        if(kit==Kit.SELECT || !toolsVisible || marks.tiles.isEmpty()) return
        val shape=kit.footprint
        pass++
        for ((tx,ty) in marks.tiles) {
            var error=if(kit==Kit.CANAL_SEND) null else catalog.preview(kit,tx,ty).error
            if(error==null) shape.cells(tx,ty) { x,y ->
                if(g.tile(x,y)!=null && reserved[V12.idx(x,y)]==pass)
                    error=g.words("দুই চিহ্ন একই জমিতে।","Plans overlap.")
            }
            if(ghostProblem==null) ghostProblem=error
            val ok=error==null
            val edge=tilePx-4f
            shape.cells(tx,ty) { x,y ->
                if(ok && g.tile(x,y)!=null) reserved[V12.idx(x,y)]=pass
                val sx=(x-camX)*tilePx; val sy=(y-camY)*tilePx
                if(sx >= -tilePx && sy >= -tilePx && sx <= width && sy <= height) {
                    box(c,sx+2f,sy+2f,edge,edge,if(ok) 0x7835DF80 else 0x78FF3935,
                        if(ok) 0xFF68FF92.toInt() else 0xFFFF534D.toInt())
                    if(x==tx && y==ty) centerText(c,kit.icon,sx+tilePx*.5f,sy+tilePx*.68f,
                        (tilePx/unit*.5f).coerceIn(18f,40f),0xFFFFFFFF.toInt(),true,edge)
                }
            }
        }
    }

    fun isRepeatableSelected(): Boolean = selected?.let { catalog.isRepeatable(it) } == true
    /** Only the hammer dispatches marked tiles. */
    fun paintAt(x: Int, y: Int): Pair<Boolean, String> = synchronized(g) {
        val k = selected
        if (k == null || k == Kit.SELECT || !toolsVisible)
            return@synchronized false to if (en) "Select a tool first." else "আগে টুল বাছুন।"
        val q = catalog.preview(k,x,y)
        val r = if (payTokens) catalog.confirm(q,true) else catalog.confirm(q)
        r.success to r.message
    }

    /** টুল কার্ডের সারির জ্যামিতি: কার্ড মোটা থাকবে, লম্বা-চিকন হবে না। */
    private fun layoutTools() {
        val avail = availW(); val gap = GAP * unit; val minCard = 150f * unit
        val fit = ((avail + gap) / (minCard + gap)).toInt().coerceAtLeast(1)
        if (list.size <= fit) {
            arrows = false
            slots = max(1, list.size)
            cardW = min(216f * unit, (avail - (slots - 1) * gap) / slots)
            startX = (width - (slots * cardW + (slots - 1) * gap)) / 2f
        } else {
            arrows = true
            val inner = avail - 2f * ARROW_W * unit - 2f * gap
            slots = ((inner + gap) / (minCard + gap)).toInt().coerceIn(1, list.size)
            cardW = (inner - (slots - 1) * gap) / slots
            startX = M * unit + ARROW_W * unit + gap
        }
        val pages = max(1, (list.size + slots - 1) / slots)
        page = page.coerceIn(0, pages - 1)
    }
    private fun pages(): Int { layoutTools(); return max(1, (list.size + slots - 1) / slots) }

    fun draw(c: Canvas, u: Float, dtReal: Float, handlesOnly: Boolean = false) {
        width = c.width.toFloat(); height = c.height.toFloat()
        if (width <= 0 || height <= 0) return
        unit = finiteClamp(u, 1f, .1f, 8f)
        fold.advance(dtReal)
        if (fold.mapOnly) { drawChip(c, right = true,
            label = if (en) "▣ Bring panels back" else "▣ প্যানেল ফেরাও"); return }
        val a = fold.shown(FoldPanels.Part.TOOLS)
        if (fold.hidden(FoldPanels.Part.TOOLS)) {
            if (a > 0f && !handlesOnly) { // ভাঁজের স্লাইড
                c.save(); c.translate(0f, (1f - a) * BAR_H * unit); drawBar(c); c.restore()
            } else drawChip(c, right = false,
                label = FoldPanels.unfoldLabel(FoldPanels.Part.TOOLS, en) +
                    if (en) " · open" else " · খোলো")
            return
        }
        if (handlesOnly) return
        c.save()
        if (a < 1f) c.translate(0f, (1f - a) * BAR_H * unit)
        drawSelectedChip(c); drawBar(c)
        c.restore()
    }

    private fun drawChip(c: Canvas, right: Boolean, label: String) {
        val w = chipRectW(); val h = CHIP_H * unit
        val x = if (right) width - M * unit - w else M * unit
        val y = height - M * unit - h
        box(c, x, y, w, h, accent, 0xFFFFFFFF.toInt())
        centerText(c, label, x + w / 2f, y + h * 0.62f, 28f, ink, true, w - 16f * unit)
    }

    private fun selectedWidth() = min(480f * unit, availW() - 440f * unit)

    private fun drawSelectedChip(c: Canvas) {
        val k = selected ?: return
        val label = (Seeds.forKit(k)?.let { it.hint(g)+" · " } ?: "") + (if (payTokens) "🪙 " else "") + if (en) "${k.icon} ${k.en} · Cancel ×" else "${k.icon} ${k.bn} · বাতিল ×"
        val w = selectedWidth(); val h = SEL_H * unit
        val x = M * unit; val y = barTop() - GAP * unit - h
        box(c, x, y, w, h, accent, 0xFFFFFFFF.toInt())
        centerText(c, label, x + w / 2f, y + h * 0.63f, 27f, ink, true, w - 20f * unit)
    }

    private fun drawBar(c: Canvas) {
        val top = barTop()
        p.style = Paint.Style.FILL; p.color = ink
        c.drawRect(0f, top, width, height + 24f * unit, p)
        p.color = accent; c.drawRect(0f, top, width, top + 3f * unit, p)
        // --- ক্যাটাগরি সারি ---
        val cy = catY(); val ch = CAT_H * unit; val gap = GAP * unit
        if (query.isNotEmpty()) {
            val w = availW() - FOLD_W * unit - gap
            box(c, M * unit, cy, w, ch, accent, 0xFFFFFFFF.toInt())
            centerText(c, if (en) "🔍 Results: $query · Cancel ×" else "🔍 ফলাফল: $query · বাতিল ×",
                M * unit + w / 2f, cy + ch * 0.62f, 28f, ink, true, w - 20f * unit)
        } else {
            val tw = tabW()
            for (i in groups.indices) {
                val x = M * unit + i * (tw + gap)
                val active = i == group
                box(c, x, cy, tw, ch, if (active) accent else cardBg,
                    if (active) 0xFFFFFFFF.toInt() else 0)
                centerText(c, catIcons[i], x + tw / 2f, cy + CAT_H * unit * 0.44f, 32f,
                    if (active) ink else cream)
                centerText(c, if (en) groups[i].en else groups[i].bn,
                    x + tw / 2f, cy + CAT_H * unit * 0.86f, 24f,
                    if (active) ink else cream, true, tw - 8f * unit)
                if (active) { // বর্তমান ক্যাটাগরির নিচে স্পষ্ট দাগ
                    p.color = 0xFF7A4A12.toInt()
                    c.drawRoundRect(x + tw * 0.22f, cy + ch - 9f * unit,
                        x + tw * 0.78f, cy + ch - 3f * unit, 3f * unit, 3f * unit, p)
                }
            }
        }
        // ভাঁজ বোতাম (নামসহ)
        val fx = foldBtnX()
        box(c, fx, cy, FOLD_W * unit, ch, cardBg, accent)
        centerText(c, "▾", fx + FOLD_W * unit / 2f, cy + CAT_H * unit * 0.44f, 30f, accent, true)
        centerText(c, if (en) "Fold" else "ভাঁজ", fx + FOLD_W * unit / 2f,
            cy + CAT_H * unit * 0.86f, 24f, cream, true, FOLD_W * unit - 10f * unit)
        // --- টুল কার্ডের সারি ---
        layoutTools()
        val ty = toolY(); val th = TOOL_H * unit
        if (list.isEmpty()) {
            box(c, M * unit, ty, availW(), th, cardBg)
            centerText(c, if (en) "No matches" else "কিছু পাওয়া যায়নি",
                width / 2f, ty + th * 0.6f, 28f, cream, true, availW() - 20f * unit)
            return
        }
        if (arrows) {
            val pg = pages()
            drawArrow(c, M * unit, ty, "‹", if (en) "Prev" else "আগের", pg)
            drawArrow(c, width - M * unit - ARROW_W * unit, ty, "›",
                if (en) "Next" else "পরের", pg)
        }
        for (i in 0 until slots) {
            val k = list.getOrNull(page * slots + i) ?: continue
            val x = startX + i * (cardW + gap)
            val active = k == selected
            box(c, x, ty, cardW, th, if (active) accent else cardBg,
                if (active) 0xFFFFFFFF.toInt() else 0)
            Seeds.forKit(k)?.let { seed -> centerText(c,seed.hint(g).take(1),x+cardW*.17f,ty+th*.4f,27f,if(active) ink else accent,true) }
            centerText(c, k.icon, x + cardW / 2f, ty + TOOL_H * unit * 0.48f, 40f,
                if (active) ink else cream)
            centerText(c, if (en) k.en else k.bn, x + cardW / 2f, ty + TOOL_H * unit * 0.88f,
                24f, if (active) ink else cream, true, cardW - 10f * unit)
        }
    }

    private fun drawArrow(c: Canvas, x: Float, ty: Float, glyph: String,
                          label: String, pg: Int) {
        val w = ARROW_W * unit; val th = TOOL_H * unit
        box(c, x, ty, w, th, cardBg, accent)
        centerText(c, glyph, x + w / 2f, ty + TOOL_H * unit * 0.48f, 42f, accent, true)
        centerText(c, "$label ${L10n.num(g, page + 1)}/${L10n.num(g, pg)}",
            x + w / 2f, ty + TOOL_H * unit * 0.88f, 21f, cream, true, w - 8f * unit, 16f)
    }

    /** Consume before the map. Save after a consumed tap, outside the lock. */
    fun tap(x: Float, y: Float, handlesOnly: Boolean = false): Boolean = synchronized(g) {
        if (!x.isFinite() || !y.isFinite() || width <= 0 || height <= 0 ||
            x < 0 || x >= width || y < 0 || y >= height) return@synchronized false
        val chipH = CHIP_H * unit; val chipY = height - M * unit - chipH
        if (fold.mapOnly) {
            val w = chipRectW()
            if (x >= width - M * unit - w && y >= chipY) { fold.toggleAll(); return@synchronized true }
            return@synchronized false
        }
        if (fold.hidden(FoldPanels.Part.TOOLS)) {
            if (x < M * unit + chipRectW() && y >= chipY) {
                fold.show(FoldPanels.Part.TOOLS); return@synchronized true
            }
            return@synchronized false
        }
        if (handlesOnly) return@synchronized false
        if (!open) return@synchronized y >= barTop() - GAP * unit - SEL_H * unit
        // বাছাই চিপে ছুঁলে বাতিল
        if (selected != null) {
            val w = selectedWidth()
            val cyTop = barTop() - GAP * unit - SEL_H * unit
            if (x < M * unit + w && y >= cyTop && y < barTop() - GAP * unit) {
                cancel(); return@synchronized true
            }
        }
        if (y < barTop()) return@synchronized false
        val gap = GAP * unit
        if (y < catY() + CAT_H * unit) {
            when {
                x >= foldBtnX() -> { fold.hide(FoldPanels.Part.TOOLS) }
                query.isNotEmpty() -> search("")
                else -> {
                    val tw = tabW()
                    val i = ((x - M * unit) / (tw + gap)).toInt()
                    if (i in groups.indices && x < M * unit + i * (tw + gap) + tw &&
                        i != group) {
                        group = i; search("")
                    } // একই ক্যাটাগরিতে আবার ছুঁলে বাছাই/পেজ মুছবে না
                }
            }
            return@synchronized true
        }
        if (y >= toolY() && y < toolY() + TOOL_H * unit) {
            layoutTools()
            if (arrows && x < M * unit + ARROW_W * unit) {
                page = (page - 1 + pages()) % pages()
            } else if (arrows && x >= width - M * unit - ARROW_W * unit) {
                page = (page + 1) % pages()
            } else if (x >= startX) {
                val i = ((x - startX) / (cardW + gap)).toInt()
                if (i in 0 until slots && x < startX + i * (cardW + gap) + cardW) {
                    val k = list.getOrNull(page * slots + i)
                    if (k != null) select(if (selected == k) null else k)
                }
            }
            return@synchronized true
        }
        true // বারের ফাঁক/প্যাডিং: মানচিত্রে ছোঁয়া যাবে না
    }
}
