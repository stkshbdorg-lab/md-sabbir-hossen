package com.sabbir.sonargram

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint

/**
 * v1.2: বিশ্ব আঁকে একটাই [DepthEngine] দৃষ্টান্ত (GPT গ্রাফিক্স মডিউল:
 * CharInk/BuildingArt3D/LivingArt/NatureArt/TerrainArt/CharWeather) —
 * প্রতি ফ্রেমে নতুন দৃষ্টান্ত বা allocation নয়। HUD/টুলবার/প্যানেল
 * আগের মতোই MainActivity-তে; এখানে শুধু বিশ্ব।
 *
 * alpha-leak পাহারা (v1.0.2 শিক্ষা): ইঞ্জিনের নিজের Paint আছে এবং
 * CharInk.reset() প্রতিটি attach/detach-এ alpha=255 করে; তবু Renderer-এর
 * ভাগ-করা Paint-ও প্রতি ফ্রেমের শুরু/শেষে resetOpaque() হয়, যাতে
 * বিশ্বের কোনো স্তর HUD-তে alpha ফাঁস করতে না পারে।
 */
object Renderer {
    private val engine = DepthEngine()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var prepared = false
    private var map = -1
    fun release() { engine.ground.release(); map=-1 }
    fun load(context:android.content.Context,g:GameState) {
        val index=Maps.CATALOG.indexOf(g.mapDef())
        if(index==map) return
        release(); map=index
        try {
            val data=Habitat.texture({context.assets.open(it)},index) ?: return
            val opts=android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds=true }
            android.graphics.BitmapFactory.decodeByteArray(data,0,data.size,opts)
            if(opts.outWidth!=512 || opts.outHeight!=512) return
            opts.inJustDecodeBounds=false; opts.inSampleSize=Habitat.SAMPLE
            engine.ground.texture=android.graphics.BitmapFactory.decodeByteArray(data,0,data.size,opts)?.takeIf { it.allocationByteCount<=Habitat.SOIL_BYTES }
        } catch(_:Exception) { release(); map=index } catch(_:OutOfMemoryError) { release(); map=index }
    }

    /** গ্রাফিক্স মান বাধ্য করা: -1 = অটো (settings অনুযায়ী), 0/1/2 = নিম্ন/মাঝারি/উচ্চ। */
    var qualityOverride: Int
        get() = engine.qualityOverride
        set(v) { engine.qualityOverride = v }

    private fun resetOpaque() {
        paint.alpha = 255
        paint.color = Color.WHITE
        paint.colorFilter = null
        paint.shader = null
        paint.style = Paint.Style.FILL
    }

    /** Daylight 0.38..1 — single source of truth in Engine.DayNight (floor ০.৩৮-এর নিচে নয়)। */
    fun daylight(f: Float): Float = DayNight.daylight(f)

    /** প্রথম ফ্রেমের আগে একবার warmup (lazy ডেটা/ক্যাশ); বারবার ডাকলে no-op। */
    fun prepare(g: GameState) {
        if (prepared) return
        prepared = true
        engine.prepare(g)
    }

    fun draw(c: Canvas, g: GameState, camXIn: Float, camYIn: Float, tileIn: Float, w: Int, h: Int, selected: Pair<Int, Int>?) {
        if (w <= 0 || h <= 0) return
        prepare(g)
        resetOpaque()
        try {
            engine.draw(c, g, camXIn, camYIn, tileIn, w, h, selected)
        } finally {
            // DepthEngine নিজে CharInk.reset() করে detach-এ; এটা দ্বিতীয় পাহারা।
            resetOpaque()
        }
    }
}
