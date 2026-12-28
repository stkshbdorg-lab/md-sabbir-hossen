package com.sabbir.sonargram

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

/** Android passes the remaining pointers after a pointer-up. The first two
 * drive the camera. Re-anchor whenever membership changes, even with 3 fingers. */
internal class GameTouch(private val output: Output) {
    enum class Mode { BUTTON, PAN, PAINT, SCROLL }
    interface Output {
        fun tap(x: Float, y: Float)
        fun stroke(x: Float, y: Float)
        fun finishStroke(cancel: Boolean)
        fun scroll(dy: Float)
        fun camera(x: Float, y: Float, dx: Float, dy: Float, scale: Float)
    }
    private var mode: Mode? = null
    private var x0 = 0f; private var y0 = 0f
    private var lastX = 0f; private var lastY = 0f
    private var slop = 0f; private var span = 0f
    private var moved = false; private var multi = false
    private var world = false

    fun down(x: Float, y: Float, start: Mode, threshold: Float, allowCamera: Boolean) {
        cancel()
        mode = start; slop = threshold; world = allowCamera
        x0 = x; y0 = y; lastX = x; lastY = y
        moved = false; multi = false
    }
    fun pointers(x: Float, y: Float, x2: Float = x, y2: Float = y, changed: Boolean = true) {
        if (mode == null) return
        if (mode == Mode.PAINT && moved) output.finishStroke(true)
        mode = if (world) Mode.PAN else Mode.BUTTON
        val cx = (x+x2)/2; val cy = (y+y2)/2
        val distance = hypot(x-x2,y-y2)
        if (world && multi && !changed) {
            val factor = if (span > 0 && distance > 0) distance/span else 1f
            output.camera(lastX,lastY,cx-lastX,cy-lastY,factor)
        }
        span = distance; lastX = cx; lastY = cy; moved = true; multi = true
    }
    fun move(x: Float, y: Float) {
        val active = mode ?: return
        if (!moved) {
            if (hypot(x-x0,y-y0) <= slop) return
            moved = true
            if (active == Mode.PAINT) output.stroke(x0,y0)
        }
        when (active) {
            Mode.PAINT -> output.stroke(x,y)
            Mode.PAN -> output.camera(lastX,lastY,x-lastX,y-lastY,1f)
            Mode.SCROLL -> output.scroll(y-lastY)
            Mode.BUTTON -> Unit
        }
        lastX = x; lastY = y
    }
    fun up(x: Float, y: Float, duration: Long, sameTarget: Boolean) {
        val active = mode ?: return
        if (x != lastX || y != lastY) move(x,y)
        mode = null
        if (!moved && sameTarget && duration in 0L until 800L) output.tap(x0,y0)
        else if (active == Mode.PAINT && moved) output.finishStroke(false)
    }
    fun cancel() {
        if (mode == Mode.PAINT && moved) output.finishStroke(true)
        mode = null
    }
}

/** Only provisional marks are rolled back by a pinch or CANCEL. */
internal class BuildMarks {
    val tiles = linkedSetOf<Pair<Int,Int>>()
    private val stroke = mutableListOf<Pair<Int,Int>>()
    private var last: Pair<Int,Int>? = null
    fun clear() { tiles.clear(); finish(false) }
    fun toggle(tile: Pair<Int,Int>) { if (!tiles.add(tile)) tiles.remove(tile) }
    fun finish(cancel: Boolean) {
        if (cancel) for (p in stroke) tiles.remove(p)
        stroke.clear(); last = null
    }
    fun line(to: Pair<Int,Int>?, connected: Boolean) {
        val from = last ?: to
        last = to
        if (to == null || from == null) return
        val dx = to.first - from.first; val dy = to.second - from.second
        val steps = max(1,max(abs(dx),abs(dy)))
        var prevX = from.first
        for (i in 0..steps) {
            val x = from.first + dx*i/steps; val y = from.second + dy*i/steps
            if (connected && x != prevX && dy != 0) add(prevX to y)
            add(x to y); prevX = x
        }
    }
    data class Result(val done: Int, val failure: String, val message: String)
    fun build(kit: Kit, apply: (Int, Int) -> Pair<Boolean,String>): Result {
        var done = 0; var message = ""; var failure: String
        // Only canals have a dependency on other tiles in the same stroke.
        // Alternate direction so reverse drags need at most two passes.
        var pending = tiles.toList()
        do {
            val before = done
            failure = ""
            for ((x,y) in pending) {
                val (ok, reason) = apply(x,y)
                if (ok) { tiles.remove(x to y); done++; message = reason }
                else if (failure.isEmpty()) failure = reason
            }
            if (kit != Kit.CANAL || tiles.isEmpty() || done == before) break
            pending = tiles.toList().asReversed()
        } while (true)
        return Result(done,failure,message)
    }
    private fun add(p: Pair<Int,Int>) { if (tiles.add(p)) stroke.add(p) }
}
