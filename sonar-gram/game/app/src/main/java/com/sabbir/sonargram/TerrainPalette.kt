package com.sabbir.sonargram

import kotlin.math.sqrt

/**
 * ভূমির রঙের পরিচিতি — pure Kotlin (Android নয়), যাতে JVM টেস্টে
 * রাতের রঙের দূরত্ব গাণিতিকভাবে যাচাই করা যায়।
 *
 * শিক্ষা (v0.2.5 রাতের স্ক্রিনশট): গাঢ় নীল অন্ধকার স্তর (alpha ১৩৮)
 * + গাঢ় রাতের প্রান্ত রঙের পার্থক্য মুছে পুরো মানচিত্র এক রঙ করে
 * দিয়েছিল। v1.2 (DepthEngine): দিনের রঙ TerrainArt-এর soil,
 * রাতের রঙ CharLight-এর রাত-tint (mul 0x8498AD + add 0x040814)
 * বসানোর পরের আসল রঙ — টেস্ট তাই আসল রেন্ডারই যাচাই করে।
 * নিয়ম:
 *  - রাতের প্রান্ত চাঁদের আলোয় দেখা রঙ — দিনের চেয়ে গাঢ়, কিন্তু
 *    প্রতিটা ভূমির ছাপ (hue) আলাদা ও যথেষ্ট উজ্জ্বল।
 *  - কুয়াশা-আস্তর হালকা: পরিষ্কার রাতে সর্বোচ্চ alpha ১২।
 *  - টেস্ট: যেকোনো দুই ভূমির রাতের চূড়ান্ত রঙের (প্রান্ত + স্তর)
 *    RGB দূরত্ব >= MIN_NIGHT_DISTANCE। প্যালেট বদলালে টেস্টই ধরবে।
 */
object TerrainPalette {
    // 0xRRGGBB
    private fun rgb(r: Int, g: Int, b: Int) = (r shl 16) or (g shl 8) or b

    /** ভূমি অনুযায়ী (রাতের রঙ, দিনের রঙ)। */
    val TERRAIN: Map<TileType, Pair<Int, Int>> = mapOf(
        TileType.WATER to (rgb(0x08, 0x32, 0x62) to rgb(0x09, 0x48, 0x73)),
        TileType.SAND to (rgb(0x88, 0x8B, 0x75) to rgb(0xFF, 0xDD, 0x90)),
        TileType.GRASS to (rgb(0x4F, 0x7C, 0x49) to rgb(0x91, 0xC3, 0x4F)),
        TileType.FERTILE to (rgb(0x24, 0x52, 0x36) to rgb(0x3F, 0x7D, 0x33)),
        TileType.POND to (rgb(0x0B, 0x7E, 0x7D) to rgb(0x0E, 0xC7, 0x9B)),
        TileType.ROAD to (rgb(0x80, 0x69, 0x53) to rgb(0xF0, 0xA3, 0x5E)),
        TileType.FARM to (rgb(0x63, 0x34, 0x28) to rgb(0xB8, 0x4A, 0x1E))
    )

    /** নদীর ঢালের দুই প্রান্ত (গভীর/হালকা), রাতেও নীলই থাকে। */
    val RIVER_DEEP_NIGHT = rgb(0x08, 0x32, 0x62)
    val RIVER_DEEP_DAY = rgb(0x09, 0x48, 0x73)
    val RIVER_LITE_NIGHT = rgb(0x11, 0x47, 0x79)
    val RIVER_LITE_DAY = rgb(0x1A, 0x6B, 0x96)

    /** রাতের কুয়াশা-আস্তর (CharWeather mist): সর্বোচ্চ alpha ১২। */
    val NIGHT_OVERLAY = rgb(0xC7, 0xE4, 0xED)
    const val NIGHT_OVERLAY_MAX_ALPHA = 12
    /** সন্ধ্যার সোনালি আভা (CharWeather sunset wash) — সেটাও হালকা। */
    val DUSK_OVERLAY = rgb(0xFF, 0xAA, 0x68)
    const val DUSK_OVERLAY_MAX_ALPHA = 56
    /** বৃষ্টিতে mist-এর সীমা (১২ + ২২) — রাত+বৃষ্টি মিলেও রঙ চেনা যাবে। */
    const val RAIN_OVERLAY_MAX_ALPHA = 34

    /** যেকোনো দুই ভূমির রাতের রঙের ন্যূনতম RGB দূরত্ব (টেস্টের সীমা)। */
    const val MIN_NIGHT_DISTANCE = 40.0

    fun mixRgb(a: Int, b: Int, t: Float): Int {
        val tt = finiteClamp(t, 0f, 0f, 1f)
        fun ch(shift: Int): Int {
            val ca = (a shr shift) and 0xFF; val cb = (b shr shift) and 0xFF
            return (ca + (cb - ca) * tt).toInt().coerceIn(0, 255)
        }
        return rgb(ch(16), ch(8), ch(0))
    }

    /** light 0=গভীর রাত .. 1=দুপুর অনুযায়ী ভূমির রঙ (0xRRGGBB)। */
    fun terrainColor(type: TileType, light: Float): Int {
        val (night, day) = TERRAIN[type] ?: TERRAIN.getValue(TileType.GRASS)
        return mixRgb(night, day, light)
    }

    /** অন্ধকার স্তর বসানোর পরের চূড়ান্ত রঙ (alpha 0..255)। */
    fun applyOverlay(base: Int, overlay: Int, alpha: Int): Int =
        mixRgb(base, overlay, alpha.coerceIn(0, 255) / 255f)

    /** গভীর রাতে (light=0, পূর্ণ স্তর) ভূমির চূড়ান্ত রঙ। */
    fun nightColor(type: TileType): Int =
        applyOverlay(terrainColor(type, 0f), NIGHT_OVERLAY, NIGHT_OVERLAY_MAX_ALPHA)

    fun colorDistance(a: Int, b: Int): Double {
        val dr = ((a shr 16) and 0xFF) - ((b shr 16) and 0xFF)
        val dg = ((a shr 8) and 0xFF) - ((b shr 8) and 0xFF)
        val db = (a and 0xFF) - (b and 0xFF)
        return sqrt((dr * dr + dg * dg + db * db).toDouble())
    }

    /** সব ভূমিজোড়ার রাতের দূরত্বের মধ্যে সবচেয়ে ছোটটা (টেস্ট পড়ে)। */
    fun minNightPairDistance(): Double {
        val types = TileType.values().toList()
        var min = Double.MAX_VALUE
        for (i in types.indices) for (j in i + 1 until types.size) {
            val d = colorDistance(nightColor(types[i]), nightColor(types[j]))
            if (d < min) min = d
        }
        return min
    }
}
