package com.sabbir.sonargram

/** Rates are in simulated seconds. Moisture and nutrients carry into the next sowing. */
internal object FieldCare {
    const val GROWTH_SLOWDOWN = 1.4f

    fun sow(t: Tile) { t.crop = 0f; t.weeds *= .5f }

    fun advance(g: GameState, t: Tile, dt: Float) {
        if (t.flooded) { t.moisture = 1f; return }
        val wet = g.weather.rainIntensity > .2f || V12.canalIrrigated(g,t)
        t.moisture = (t.moisture + dt * if (wet) .003f else -.0028f).coerceIn(0f,1f)
        t.weeds = (t.weeds + dt * .004f).coerceAtMost(1f)
        t.compost = (t.compost - dt * .00125f).coerceAtLeast(0f)
    }

    fun factor(t: Tile) = (1f - .16f*t.weeds) * (.93f + .12f*t.moisture + .13f*t.compost)

    fun needed(t: Tile): WorkerTask? = if (t.type != TileType.FARM || t.flooded || t.crop !in 0f..<1f) null else when {
        t.moisture < .34f -> WorkerTask.WATER
        t.weeds > .42f -> WorkerTask.WEED
        t.compost < .20f -> WorkerTask.FERTILIZE
        else -> null
    }

    fun perform(t: Tile, task: WorkerTask): Boolean {
        if (needed(t) != task) return false
        when (task) {
            WorkerTask.WATER -> t.moisture = .86f
            WorkerTask.WEED -> t.weeds = .04f
            WorkerTask.FERTILIZE -> t.compost = .85f
            else -> return false
        }
        return true
    }
}
