package com.sabbir.sonargram

import android.content.Context
import kotlin.math.*

/** The only file depending on the game's model. Do not retain GameState in the renderer. */
object VillageSnapshot {
    fun levels(s: GameSettings, master: Float = .88f, music: Float = .34f, ui: Float = s.sfxVolume,
               musicOn: Boolean = s.ambientOn, prayerOn: Boolean = false) = AudioLevels(
        master,s.sfxVolume,s.ambientVolume,music,ui,!s.soundOn,s.ambientOn,musicOn,prayerOn)

    fun world(g: GameState): AudioWorld {
        val x = g.viewCentreX.safe(32f); val y = g.viewCentreY.safe(24f)
        fun squared(tx: Int, ty: Int): Float {
            val dx = tx+.5f-x; val dy = ty+.5f-y
            return dx*dx+dy*dy
        }
        val nearest = FloatArray(BuildingType.entries.size) { Float.POSITIVE_INFINITY }
        for (b in g.buildings) if (b.progress >= 1f) {
            val id = b.type.ordinal
            nearest[id] = min(nearest[id],squared(b.x,b.y))
        }
        fun distance(type: BuildingType) = sqrt(nearest[type.ordinal])
        var river = Float.POSITIVE_INFINITY
        for (row in g.tiles) for (t in row) if (t.type == TileType.WATER) river = min(river,squared(t.x,t.y))
        var cows = 0; var goats = 0; var ducks = 0
        for (a in g.animals) when (a.kind) {
            AnimalKind.COW -> cows++
            AnimalKind.GOAT -> goats++
            AnimalKind.DUCK -> ducks++
        }
        val bazaar = distance(BuildingType.MARKET)
        val tea = distance(BuildingType.TEASTALL)
        val fair = g.day == 15 && (g.month == 0 || g.month == 8) && bazaar.isFinite()
        return AudioWorld(g.month,g.dayAbs(),g.dayFraction,g.weather.rainIntensity,
            g.weather.windSpeed*g.weather.gust,g.population+g.guests.size,sqrt(river),min(bazaar,tea*1.65f+5f),
            minOf(distance(BuildingType.HOUSE),bazaar,tea,distance(BuildingType.BARN)),
            distance(BuildingType.GHAT),distance(BuildingType.SCHOOL),distance(BuildingType.MOSQUE),
            distance(BuildingType.BARN),cows,goats,ducks,g.boatDocked,fair,
            harvest=g.month == 7,happiness=g.happiness)
    }
    fun action(kind: SoundKind) = when (kind) {
        SoundKind.CLICK -> AudioAction.CLICK
        SoundKind.HARVEST -> AudioAction.HARVEST
        SoundKind.COIN -> AudioAction.COIN
        SoundKind.BUILD -> AudioAction.HAMMER
        SoundKind.QUEST -> AudioAction.QUEST
        SoundKind.SPLASH -> AudioAction.FISH
        SoundKind.ERROR -> AudioAction.ERROR
    }
}

class VillageAudio(context: Context) : AutoCloseable {
    private val player = AudioPlayer({ context.assets.open(it) }) { TrackOutput() }
    private val focus = GameFocus(context,player)
    private var seed = 0L
    private var last: AudioWorld? = null
    private var settings = AudioLevels(mute=true)
    private var level = 0
    private var harvestTotal = 0
    private var harvestUntil = 0L
    private var buildingCount = 0
    val deviceFailures get() = player.failures
    val lastError get() = player.lastError
    fun resume() = focus.resume()
    fun pause() = focus.pause()
    override fun close() { focus.pause(); player.close() }
    fun play(kind: SoundKind) = play(VillageSnapshot.action(kind))
    fun play(action: AudioAction, pan: Float = 0f) = player.play(action,pan)
    fun stopAmbient() {
        settings = settings.copy(ambientOn=false)
        last?.let { player.update(seed,it,settings) }
    }
    /** Call at 1 Hz, on settings changes and with rebind=true after adopting a save. */
    fun update(g: GameState, levels: AudioLevels = VillageSnapshot.levels(g.settings), rebind: Boolean = false) {
        try {
            check(Synth.SAMPLE_RATE == RATE)
            val id = (g.mapId.hashCode().toLong() shl 32) xor (g.charName.hashCode().toLong() and 0xffffffffL)
            val previous = if (rebind || id != seed) null else last
            if (previous == null) harvestUntil = 0L
            val now = System.nanoTime()
            if (previous != null && g.harvested > harvestTotal) harvestUntil = now + 12_000_000_000L
            var current = VillageSnapshot.world(g)
            if (harvestUntil != 0L && now-harvestUntil < 0L) current = current.copy(harvest=true)
            settings = levels; seed = id
            player.update(id,current,levels)
            focus.enable(levels.masterGain() > 0f && (levels.sfx.unit() > 0f || levels.ui.unit() > 0f ||
                levels.musicGain() > 0f || levels.ambientGain() > 0f))
            val complete = g.buildings.count { it.progress >= 1f }
            if (previous != null) {
                if (current.boat != previous.boat) play(if (current.boat) AudioAction.DOCK else AudioAction.DEPART)
                if (current.festival && !previous.festival) play(AudioAction.FESTIVAL_DRUM)
                if (g.level > level) play(AudioAction.LEVEL_UP)
                if (complete > buildingCount) play(AudioAction.TIN)
                if (current.dayAbs != previous.dayAbs && g.month == 1 && g.day == 20) play(AudioAction.FLOOD_WARNING)
            }
            last = current; level = g.level; harvestTotal = g.harvested; buildingCount = complete
        } catch (_: Throwable) {
            // Reset focus as well, so the next valid snapshot can reacquire it.
            focus.enable(false)
        }
    }
}
