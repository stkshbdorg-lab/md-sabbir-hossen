package com.sabbir.sonargram

import kotlin.math.PI

/**
 * Pure-Kotlin guards and crash formatting (no Android types), so the JVM
 * test harness can prove the paths that used to crash only on the phone.
 */

/** Bengali digits for an Int. Only ASCII digits are converted. */
fun bn(n: Int): String = bnText(n.toString())

/**
 * Convert ASCII digits in [s] to Bengali digits.
 *
 * BUG FIXED (v0.2.2): the old version tested `c.isDigit()`, which is also
 * true for Bengali digits (০-৯). Quest-progress strings already contain
 * Bengali digits ("ঘর ২/৩"), so `c - '0'` produced a huge index into the
 * 10-character digit string and threw StringIndexOutOfBoundsException on
 * every frame the quest panel was drawn — on the phone only, because the
 * JVM tests never compiled MainActivity. Only '0'..'9' may be converted.
 */
fun bnText(s: String): String {
    val digits = "০১২৩৪৫৬৭৮৯"
    val out = StringBuilder(s.length)
    for (c in s) out.append(if (c in '0'..'9') digits[c - '0'] else c)
    return out.toString()
}

/** [v] if finite, else [fallback]; always clamped into [min]..[max]. */
fun finiteClamp(v: Float, fallback: Float, min: Float, max: Float): Float {
    val safe = if (v.isNaN() || v.isInfinite()) fallback else v
    return safe.coerceIn(min, max)
}

/** Wrap an angle into -PI..PI even if it is huge or non-finite. */
fun wrapAngle(v: Float): Float {
    if (v.isNaN() || v.isInfinite()) return 0.6f
    val twoPi = (2.0 * PI).toFloat()
    var a = v % twoPi
    if (a > PI) a -= twoPi
    if (a < -PI) a += twoPi
    return a
}

object CrashInfo {
    /** One-line summary: "ClassName: message". */
    fun summary(e: Throwable): String {
        val msg = (e.message ?: "").replace('\n', ' ').trim()
        return if (msg.isEmpty()) e.javaClass.name else "${e.javaClass.name}: $msg"
    }

    /**
     * Screenshot-readable crash detail: exception class, message, and the
     * first [maxFrames] stack frames (plus the cause chain's head). Lines
     * are truncated so they fit a phone screenshot.
     */
    fun detailLines(e: Throwable, maxFrames: Int = 8, maxLine: Int = 118): List<String> {
        // take(negative) throws — a diagnostics helper must never crash.
        val frames = maxFrames.coerceIn(0, 64)
        val lineCap = maxLine.coerceIn(8, 512)
        val lines = mutableListOf<String>()
        lines.add(summary(e))
        for (frame in e.stackTrace.take(frames)) {
            lines.add("  at ${frame.className}.${frame.methodName}(${frame.fileName ?: "?"}:${frame.lineNumber})")
        }
        var cause = e.cause
        var depth = 0
        while (cause != null && depth < 2) {
            lines.add("Caused by: ${summary(cause)}")
            cause.stackTrace.firstOrNull()?.let { f ->
                lines.add("  at ${f.className}.${f.methodName}(${f.fileName ?: "?"}:${f.lineNumber})")
            }
            cause = cause.cause
            depth++
        }
        return lines.map { truncateSafe(it, lineCap) }
    }

    /** First [maxLines] non-blank lines of a saved crash.log, truncated. */
    fun logLines(logText: String, maxLines: Int = 9, maxLine: Int = 118): List<String> =
        logText.lineSequence()
            .map { it.trimEnd() }
            .filter { it.isNotBlank() }
            .take(maxLines.coerceIn(0, 64))
            .map { truncateSafe(it, maxLine.coerceIn(8, 512)) }
            .toList()
}

/**
 * Truncate to at most [max] UTF-16 units without splitting a surrogate pair
 * or a Bengali combining sequence (virama/conjunct marks stay with their
 * base). Audit v0.2.3: every substring/truncation in the game goes through
 * here so Unicode text can never break or render as half a glyph.
 */
fun truncateSafe(s: String, max: Int): String {
    if (max <= 0) return ""
    if (max == 1) return if (s.isEmpty()) s else "…"
    if (s.length <= max) return s
    var end = max - 1
    // Never split a surrogate pair.
    if (end > 0 && s[end - 1].isHighSurrogate()) end--
    // Never leave a dangling combining mark / virama at the cut: back off
    // while the last kept char is a combining mark, or the next char is one
    // (Bengali vowel signs U+09BE..U+09CC, virama U+09CD, nukta, ZWJ/ZWNJ).
    fun isMark(ch: Char): Boolean {
        val t = Character.getType(ch)
        return t == Character.NON_SPACING_MARK.toInt() ||
            t == Character.COMBINING_SPACING_MARK.toInt() ||
            ch == '\u200C' || ch == '\u200D'
    }
    while (end > 0 && (isMark(s[end - 1]) || (end < s.length && isMark(s[end])))) end--
    if (end <= 0) return "…"
    return s.substring(0, end) + "…"
}

/** Take at most [max] chars, Unicode-safe (no ellipsis). */
fun takeSafe(s: String, max: Int): String = when {
    max <= 0 -> ""
    s.length <= max -> s
    else -> truncateSafe(s, max + 1).removeSuffix("…")
}

/** Display percent for 0..1 growth: 100 only when truly ripe (>= 1f),
 *  never a rounded-up 100 while harvest is still refused (v0.2.4). */
fun growthPercent(v: Float): Int = when {
    v.isNaN() || v <= 0f -> 0
    v >= 1f -> 100
    else -> (v * 100f).toInt().coerceIn(0, 99)
}

/** Clean a player/char name: strip control chars/newlines, trim, cap length
 *  Unicode-safely. Empty result means "use the default proposal". */
fun cleanName(s: String, max: Int = 24): String {
    val noControl = s.map { if (it.isISOControl()) ' ' else it }.joinToString("")
    val collapsed = noControl.trim().replace(Regex("\\s+"), " ")
    return takeSafe(collapsed, max).trim()
}
