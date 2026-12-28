package com.sabbir.sonargram

import kotlin.math.*

/**
 * v1.2: প্রতিটা প্যানেল ভাঁজ/খোলা যায়, অবস্থা সেভে থাকে (mask)।
 * O(6) per real frame, no allocations. Persist target bits, never a half slide.
 * ACTIONS/OVERLAY বিট পুরনো সেভের জন্য রাখা — ওগুলোর আলাদা বোতাম নেই,
 * ‘সব ভাঁজ’ (ALL) দিয়েই সব প্যানেল একসঙ্গে লুকায়।
 */
class FoldPanels {
    enum class Part { TOOLS, HUD, QUEST, ACTIONS, DIALOG, OVERLAY }
    companion object {
        const val ALL = 64; const val MAX_MASK = 127
        /** ভাঁজ-চিপের স্পষ্ট নাম (আইকন-শুধু বোতাম নয়)। */
        fun label(part: Part, en: Boolean): String = when (part) {
            Part.TOOLS -> if (en) "⚒ Tools" else "⚒ টুল"
            Part.HUD -> if (en) "ℹ Info" else "ℹ তথ্য"
            Part.QUEST -> if (en) "🎯 Goal" else "🎯 লক্ষ্য"
            Part.ACTIONS -> if (en) "▣ Buttons" else "▣ বোতাম"
            Part.DIALOG -> if (en) "▤ Details" else "▤ বিবরণ"
            Part.OVERLAY -> if (en) "▣ Panels" else "▣ প্যানেল"
        }
        fun foldLabel(en: Boolean) = if (en) "Fold ▾" else "ভাঁজ ▾"
        fun unfoldLabel(part: Part, en: Boolean) = label(part, en) + " ▴"
    }
    private val parts = Part.values()
    private val fraction = FloatArray(parts.size) { 1f }
    var mask = 0; private set
    val mapOnly get() = mask and ALL != 0
    fun hidden(part: Part) = mapOnly || mask and (1 shl part.ordinal) != 0
    /** নিজে ভাঁজ করা আছে কি না (mapOnly ছাড়া) — চিপ দেখানোর সিদ্ধান্তে। */
    fun folded(part: Part) = mask and (1 shl part.ordinal) != 0
    fun toggle(part: Part) {
        mask = if (mapOnly) mask and ALL.inv() and (1 shl part.ordinal).inv()
            else mask xor (1 shl part.ordinal)
    }
    /** প্যানেল খোলো (mapOnly থাকলে সেটাও ছাড়ে, যাতে চিপে ছুঁলেই দেখা যায়)। */
    fun show(part: Part) { mask = mask and ALL.inv() and (1 shl part.ordinal).inv() }
    fun hide(part: Part) { mask = mask or (1 shl part.ordinal) }
    fun toggleAll() { mask = mask xor ALL }
    fun restore(saved: Int) {
        mask = saved and MAX_MASK
        for (p in parts) fraction[p.ordinal] = if (hidden(p)) 0f else 1f
    }
    fun advance(realSeconds: Float) {
        val delta = finiteClamp(realSeconds, 0f, 0f, .1f) * 5f
        for (p in parts) {
            val i = p.ordinal
            fraction[i] = (fraction[i] + if (hidden(p)) -delta else delta).coerceIn(0f, 1f)
        }
    }
    fun shown(p: Part): Float {
        val f = fraction[p.ordinal]
        return f * f * (3f - 2f * f)
    }
    fun interactive(p: Part) = !hidden(p) && fraction[p.ordinal] == 1f
}
