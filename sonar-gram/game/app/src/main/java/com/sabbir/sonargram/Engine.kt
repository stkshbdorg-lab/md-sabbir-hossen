package com.sabbir.sonargram

import kotlin.math.*
import kotlin.random.Random

/**
 * A-ইঞ্জিন (v1.0-dev, অংশ ১): এনটিটি, অ্যানিমেশন, কণা, আবহাওয়া ও দিন-রাত।
 *
 * Pure Kotlin — no Android types — so the JVM harness tests every rule here.
 * Android-only rendering (Renderer) and audio output (Sound.kt) consume this
 * layer; they never re-implement its logic. Everything is data-driven:
 * season climate, particle physics and animation poses are tables/formulas,
 * not per-call-site constants.
 */

// ---------------------------------------------------------------- entities

enum class EntityKind { VILLAGER, ANIMAL, BOAT, PARTICLE, GUEST, FLOATER, WORKER }

enum class AnimState(val label: String) {
    IDLE("দাঁড়িয়ে"), WALK("হাঁটছে"), WORK("কাজ করছে"),
    SLEEP("ঘুমাচ্ছে"), GRAZE("ঘাস খাচ্ছে"), ROW("নৌকা বাইছে"),
    PRAY("নামাজ পড়ছে"), EAT("খাচ্ছে"), CHAT("আড্ডা দিচ্ছে")
}

/**
 * One moving thing in the world, whatever it is. Villagers, animals, the
 * boat and particles share this shape so depth-sorting, kinematics and
 * animation treat them uniformly. [refIndex] points back into the owning
 * list (villagers/animals) or is -1 for the boat.
 */
class Entity(
    val id: Int, val kind: EntityKind, val refIndex: Int,
    var x: Float, var y: Float, var vx: Float = 0f, var vy: Float = 0f,
    var facing: Float = 1f, var phase: Float = 0f,
    var anim: AnimState = AnimState.IDLE
) {
    val depth: Float get() = y
    val speed: Float get() = sqrt(vx * vx + vy * vy)
}

object EntitySystem {
    /**
     * Snapshot of every dynamic entity, depth-sorted for the renderer.
     * Particles are excluded by default (they draw as an overlay layer);
     * pass includeParticles for tooling/tests.
     */
    fun collect(g: GameState, includeParticles: Boolean = false): List<Entity> {
        val out = ArrayList<Entity>(g.villagers.size + g.animals.size + 1)
        g.villagers.forEachIndexed { i, v ->
            out.add(Entity(v.id, EntityKind.VILLAGER, i, v.x, v.y, v.vx, v.vy, v.facing, v.phase, v.anim))
        }
        g.workers.forEachIndexed { i,w ->
            out.add(Entity(w.id,EntityKind.WORKER,i,w.x,w.y,w.vx,w.vy,w.facing,w.phase,w.anim))
        }
        g.animals.forEachIndexed { i, a ->
            out.add(Entity(a.id, EntityKind.ANIMAL, i, a.x, a.y, a.vx, a.vy, a.facing, a.phase, a.anim))
        }
        g.guests.forEachIndexed { i, guest ->
            out.add(Entity(guest.id, EntityKind.GUEST, i, guest.x, guest.y,
                guest.vx, guest.vy, guest.facing, guest.phase, guest.anim))
        }
        g.floaters.forEachIndexed { i, f ->
            out.add(Entity(-1000 - i, EntityKind.FLOATER, i, f.x, f.y,
                f.vx, f.vy, 1f, f.seed.toFloat(), AnimState.IDLE))
        }
        val (bx, by) = Simulation.boatPos(g)
        out.add(Entity(0, EntityKind.BOAT, -1, bx, by, g.boatVx, g.boatVy,
            if (-sin(g.boatAngle) >= 0) 1f else -1f, g.elapsed,
            if (g.boatDocked) AnimState.IDLE else AnimState.ROW))
        if (includeParticles) {
            g.particles.forEachAlive { p ->
                out.add(Entity(p.id, EntityKind.PARTICLE, -1, p.x, p.y, p.vx, p.vy, 1f, p.age, AnimState.IDLE))
            }
        }
        out.sortBy { it.depth }
        return out
    }

    /**
     * Derive velocity/facing/animation from actual movement since the last
     * tick. Runs after Simulation moves everyone, so poses always match
     * physics: nobody "walks" while standing still, nobody sleeps mid-path.
     */
    fun updateKinematics(g: GameState, dt: Float) {
        if (dt <= 0f || !dt.isFinite()) return
        val night = DayNight.isNight(g.dayFraction,g.month)
        for (i in 0 until g.villagers.size+g.workers.size) {
            val v = if (i < g.villagers.size) g.villagers[i] else g.workers[i-g.villagers.size]
            v.vx = finiteClamp((v.x - v.prevX) / dt, 0f, -6f, 6f)
            v.vy = finiteClamp((v.y - v.prevY) / dt, 0f, -6f, 6f)
            v.prevX = v.x; v.prevY = v.y
            val sp = sqrt(v.vx * v.vx + v.vy * v.vy)
            if (abs(v.vx) > 0.05f) v.facing = if (v.vx > 0) 1f else -1f
            // B: ভঙ্গি দিনচক্রের কার্যকলাপ থেকে — ঘুম/নামাজ/খাওয়া/আড্ডা/
            // কাজ আলাদা করে বোঝা যায়; হাঁটলে সবসময় WALK।
            v.anim = when {
                sp > 0.08f -> AnimState.WALK
                // v1.2: ঘুম শুধু নিজের ঘর/তাঁবুর টাইলে — রাস্তায় নয়
                v.activity == Activity.SLEEP && V12.atShelter(g, v) -> AnimState.SLEEP
                v.activity == Activity.SLEEP || v.activity == Activity.RETURN_HOME ||
                    v.path.isNotEmpty() -> AnimState.IDLE
                v.activity == Activity.PRAY -> AnimState.PRAY
                v.activity == Activity.EAT -> AnimState.EAT
                v.activity == Activity.SOCIAL || v.activity == Activity.MARKET ->
                    AnimState.CHAT
                v.activity == Activity.WORK || v.activity == Activity.SCHOOL ->
                    AnimState.WORK
                v.activity == Activity.REST || v.activity == Activity.CLINIC ->
                    if (night && V12.atShelter(g,v)) AnimState.SLEEP else AnimState.IDLE
                else -> AnimState.IDLE
            }
            // Phase advances with distance travelled, not wall time, so
            // stride length stays believable at any speed.
            if (v.anim == AnimState.WALK) v.phase += sp * dt * 6.5f
        }
        for (guest in g.guests) {
            guest.vx = finiteClamp((guest.x - guest.prevX) / dt, 0f, -6f, 6f)
            guest.vy = finiteClamp((guest.y - guest.prevY) / dt, 0f, -6f, 6f)
            guest.prevX = guest.x; guest.prevY = guest.y
            val sp = sqrt(guest.vx * guest.vx + guest.vy * guest.vy)
            if (abs(guest.vx) > 0.05f) guest.facing = if (guest.vx > 0) 1f else -1f
            guest.anim = when {
                sp > 0.08f -> AnimState.WALK
                night && V12.insideHome(g,guest) -> AnimState.SLEEP
                night -> AnimState.IDLE // ঘরে ফেরার পথে/অপেক্ষায়, রাস্তায় ঘুম নয়
                else -> AnimState.CHAT
            }
            if (guest.anim == AnimState.WALK) guest.phase += sp * dt * 6.5f
        }
        for (a in g.animals) {
            a.vx = finiteClamp((a.x - a.prevX) / dt, 0f, -6f, 6f)
            a.vy = finiteClamp((a.y - a.prevY) / dt, 0f, -6f, 6f)
            a.prevX = a.x; a.prevY = a.y
            val sp = sqrt(a.vx * a.vx + a.vy * a.vy)
            if (abs(a.vx) > 0.03f) a.facing = if (a.vx > 0) 1f else -1f
            a.anim = when {
                sp > 0.05f -> AnimState.WALK
                // v1.2: রাতে ঘুম শুধু গোয়ালে পৌঁছালে
                night && Simulation.shelterAnimals(g) && Land.sameLot(g,a.x.toInt(),a.y.toInt(),a.homeX,a.homeY) &&
                    g.buildingAt(a.homeX,a.homeY)?.type == BuildingType.BARN -> AnimState.SLEEP
                Simulation.shelterAnimals(g) -> AnimState.IDLE
                else -> AnimState.GRAZE
            }
            if (a.anim == AnimState.WALK) a.phase += sp * dt * 9f
        }
        val (bx, by) = Simulation.boatPos(g)
        g.boatVx = finiteClamp((bx - g.boatPrevX) / dt, 0f, -6f, 6f)
        g.boatVy = finiteClamp((by - g.boatPrevY) / dt, 0f, -6f, 6f)
        g.boatPrevX = bx; g.boatPrevY = by
    }

    private fun nearFarm(g: GameState, v: Villager): Boolean {
        val tx = v.x.toInt(); val ty = v.y.toInt()
        for (dy in -1..1) for (dx in -1..1)
            if (g.tile(tx + dx, ty + dy)?.type == TileType.FARM) return true
        return false
    }
}

// --------------------------------------------------------------- animation

/** Pose offsets in tile-fraction units; the renderer multiplies by size. */
data class Pose(
    val bob: Float,        // vertical bounce, >= 0 up
    val swing: Float,      // leg/lower-body swing, -1..1
    val armSwing: Float,   // arm swing, -1..1 (opposite phase to legs)
    val lean: Float,       // torso lean, radians-ish -0.4..0.4
    val breath: Float,     // chest breathing scale delta
    val headTilt: Float,   // head dip (work/graze/sleep)
    val eyesClosed: Boolean
)

object Animation {
    /**
     * Time-based pose for a state. [phase] is the entity's stride phase
     * (distance-driven); [time] is world elapsed seconds for idle/work
     * cycles. Pure function — same inputs, same pose, on phone and JVM.
     */
    fun pose(state: AnimState, phase: Float, time: Float): Pose {
        val p = finiteClamp(phase, 0f, -1e6f, 1e6f)
        val t = finiteClamp(time, 0f, 0f, 1e6f)
        return when (state) {
            AnimState.WALK -> Pose(
                bob = abs(sin(p)) * 0.06f, swing = sin(p) * 0.9f,
                armSwing = -sin(p) * 0.8f, lean = 0.06f,
                breath = sin(p * 2f) * 0.01f, headTilt = 0f, eyesClosed = false)
            AnimState.WORK -> {
                // Bend-and-rise work cycle (hoe / lift / serve), ~1.6s.
                val c = sin(t * 3.9f + p)
                Pose(bob = (c * 0.5f + 0.5f) * 0.03f, swing = 0.12f,
                    armSwing = c * 1.1f, lean = 0.16f + c * 0.14f,
                    breath = sin(t * 3.9f + p) * 0.015f,
                    headTilt = 0.18f + c * 0.10f, eyesClosed = false)
            }
            AnimState.SLEEP -> Pose(
                bob = 0f, swing = 0f, armSwing = 0.05f,
                lean = 0.22f, breath = sin(t * 1.1f + p) * 0.035f,
                headTilt = 0.38f, eyesClosed = true)
            AnimState.GRAZE -> {
                val c = sin(t * 1.7f + p)
                Pose(bob = 0f, swing = 0f, armSwing = 0f, lean = 0.05f,
                    breath = sin(t * 1.4f + p) * 0.02f,
                    headTilt = 0.45f + c * 0.22f, eyesClosed = false)
            }
            AnimState.ROW -> {
                val c = sin(t * 2.6f + p)
                Pose(bob = abs(c) * 0.04f, swing = 0f, armSwing = c * 1.0f,
                    lean = c * 0.12f, breath = c * 0.01f,
                    headTilt = 0.05f, eyesClosed = false)
            }
            AnimState.PRAY -> {
                // দাঁড়িয়ে নামাজ: মাথা নত, হাত বুকের কাছে, ধীর দোল
                val c = sin(t * 0.9f + p)
                Pose(bob = 0f, swing = 0f, armSwing = 0.18f + c * 0.05f,
                    lean = 0.10f + c * 0.05f, breath = sin(t * 1.2f + p) * 0.02f,
                    headTilt = 0.30f + c * 0.08f, eyesClosed = true)
            }
            AnimState.EAT -> {
                // হাত মুখে ওঠানামা
                val c = sin(t * 3.4f + p)
                Pose(bob = abs(c) * 0.015f, swing = 0.05f,
                    armSwing = 0.55f + c * 0.45f, lean = 0.08f,
                    breath = sin(t * 1.8f + p) * 0.015f,
                    headTilt = 0.14f + c * 0.06f, eyesClosed = false)
            }
            AnimState.CHAT -> {
                // আড্ডা: হাত নেড়ে কথা, হালকা দোল
                val c = sin(t * 2.6f + p)
                Pose(bob = abs(sin(t * 1.9f + p)) * 0.02f, swing = c * 0.14f,
                    armSwing = c * 0.55f, lean = c * 0.05f,
                    breath = sin(t * 2.2f + p) * 0.02f,
                    headTilt = sin(t * 1.5f + p) * 0.07f, eyesClosed = false)
            }
            AnimState.IDLE -> Pose(
                bob = sin(t * 1.8f + p) * 0.012f, swing = sin(t * 0.9f + p) * 0.06f,
                armSwing = sin(t * 1.8f + p) * 0.10f, lean = 0.01f,
                breath = sin(t * 1.8f + p) * 0.02f, headTilt = 0f, eyesClosed = false)
        }
    }
}

// --------------------------------------------------------------- particles

enum class ParticleKind(val label: String) {
    RAIN("বৃষ্টি"), SMOKE("ধোঁয়া"), DUST("ধুলো"), LEAF("পাতা"), SPARK("ফুলঝুরি")
}

/** Per-kind physics: gravity (tiles/s²), drag 1/s, wind grip 0..1, flutter. */
private data class ParticlePhysics(
    val gravity: Float, val drag: Float, val windGrip: Float,
    val flutter: Float, val grow: Float
)

private val PARTICLE_PHYSICS = mapOf(
    ParticleKind.RAIN to ParticlePhysics(14f, 0.4f, 0.55f, 0f, 0f),
    ParticleKind.SMOKE to ParticlePhysics(-0.55f, 0.8f, 0.85f, 0.15f, 0.55f),
    ParticleKind.DUST to ParticlePhysics(0.35f, 1.4f, 0.9f, 0.25f, 0.25f),
    ParticleKind.LEAF to ParticlePhysics(1.1f, 1.8f, 1.0f, 1.6f, 0f),
    ParticleKind.SPARK to ParticlePhysics(3.2f, 1.1f, 0.25f, 0f, -0.4f)
)

class Particle {
    var id = 0; var kind = ParticleKind.DUST
    var x = 0f; var y = 0f; var vx = 0f; var vy = 0f
    var age = 0f; var life = 1f; var size = 0.1f; var seed = 0f
    var alive = false
    val fade: Float get() = if (life <= 0f) 0f else finiteClamp(1f - age / life, 0f, 0f, 1f)
}

/**
 * Fixed-pool particle system: zero allocation after construction, hard cap
 * by quality setting — the A38 never pays for a festival it cannot draw.
 */
class ParticleSystem(val capacity: Int = 450) {
    private val pool = Array(capacity.coerceIn(16, 2000)) { Particle() }
    private var cursor = 0
    private var nextId = 1
    var aliveCount = 0; private set

    fun clear() { for (p in pool) p.alive = false; aliveCount = 0 }

    fun spawn(kind: ParticleKind, x: Float, y: Float, vx: Float, vy: Float,
              life: Float, size: Float, seed: Float = 0f): Particle? {
        // Round-robin slot search: reuse dead slots, else steal the oldest
        // cursor slot (bounded work, never scans the whole pool per spawn).
        var slot: Particle? = null
        for (i in 0 until 24) {
            val cand = pool[(cursor + i) % pool.size]
            if (!cand.alive) { slot = cand; cursor = (cursor + i + 1) % pool.size; break }
        }
        if (slot == null) {
            slot = pool[cursor]; cursor = (cursor + 1) % pool.size
            if (!slot.alive) aliveCount++
        } else aliveCount++
        slot.id = nextId++; slot.kind = kind
        slot.x = finiteClamp(x, 32f, -8f, GameState.W + 8f)
        slot.y = finiteClamp(y, 24f, -8f, GameState.H + 8f)
        slot.vx = finiteClamp(vx, 0f, -30f, 30f)
        slot.vy = finiteClamp(vy, 0f, -30f, 30f)
        slot.age = 0f; slot.life = finiteClamp(life, 1f, 0.05f, 60f)
        slot.size = finiteClamp(size, 0.1f, 0.01f, 2f)
        slot.seed = seed; slot.alive = true
        return slot
    }

    /** Festival sparkle burst (ফুলঝুরি) / generic radial burst. */
    fun burst(kind: ParticleKind, x: Float, y: Float, count: Int, rnd: Random) {
        val n = count.coerceIn(0, 160)
        for (i in 0 until n) {
            val a = rnd.nextFloat() * 6.283f
            val sp = 1.2f + rnd.nextFloat() * 3.4f
            spawn(kind, x, y, cos(a) * sp, sin(a) * sp - 2.2f,
                0.9f + rnd.nextFloat() * 1.4f, 0.05f + rnd.nextFloat() * 0.07f,
                rnd.nextFloat() * 6.283f)
        }
    }

    fun update(dt: Float, windVx: Float, windVy: Float) {
        if (dt <= 0f || !dt.isFinite()) return
        val step = min(dt, 0.1f)
        var alive = 0
        for (p in pool) {
            if (!p.alive) continue
            p.age += step
            if (p.age >= p.life || p.y > GameState.H + 4f || p.y < -6f ||
                p.x < -6f || p.x > GameState.W + 6f) { p.alive = false; continue }
            val phys = PARTICLE_PHYSICS[p.kind] ?: continue
            val dragF = max(0f, 1f - phys.drag * step)
            p.vx = p.vx * dragF + (windVx - p.vx) * phys.windGrip * step
            p.vy = p.vy * dragF + phys.gravity * step +
                (windVy - p.vy) * phys.windGrip * 0.4f * step
            if (phys.flutter > 0f) {
                p.vx += sin(p.age * 6f + p.seed) * phys.flutter * step
                p.vy += cos(p.age * 5.1f + p.seed) * phys.flutter * 0.35f * step
            }
            p.x += p.vx * step; p.y += p.vy * step
            if (phys.grow != 0f) p.size = finiteClamp(p.size + phys.grow * step * 0.12f, p.size, 0.01f, 1.6f)
            if (!p.x.isFinite() || !p.y.isFinite()) { p.alive = false; continue }
            alive++
        }
        aliveCount = alive
    }

    fun forEachAlive(block: (Particle) -> Unit) {
        for (p in pool) if (p.alive) block(p)
    }
    fun countOf(kind: ParticleKind): Int {
        var n = 0; for (p in pool) if (p.alive && p.kind == kind) n++; return n
    }
}

// ------------------------------------------------------------ weather/deep

enum class WeatherKind(val label: String, val rainTarget: Float, val cloudTarget: Float) {
    CLEAR("রোদ", 0f, 0.12f), CLOUDY("মেঘলা", 0.04f, 0.72f),
    RAIN("বৃষ্টি", 0.78f, 0.92f), STORM("ঝড়-বৃষ্টি", 1f, 1f),
    FOG("কুয়াশা", 0.02f, 0.55f), HEAT("গরম হাওয়া", 0f, 0.05f)
}

/** One month of Bengal climate. Weights need not sum to 1. */
data class SeasonClimate(
    val baseTempC: Float, val tempSwingC: Float,
    val clearW: Float, val cloudyW: Float, val rainW: Float,
    val stormW: Float, val fogW: Float, val heatW: Float,
    val windBase: Float // m/s
)

object WeatherSystem {
    // বৈশাখ..চৈত্র. Monsoon (আষাঢ়/শ্রাবণ) dominates rain; পৌষ/মাঘ fog;
    // বৈশাখ/জ্যৈষ্ঠ heat + nor'wester storms (কালবৈশাখী).
    val CLIMATE: List<SeasonClimate> = listOf(
        SeasonClimate(33f, 6f, 5f, 2f, 1.2f, 1.6f, 0f, 2.5f, 3.2f),   // বৈশাখ
        SeasonClimate(34f, 5f, 4f, 2.5f, 2f, 1.8f, 0f, 2f, 3.6f),    // জ্যৈষ্ঠ
        SeasonClimate(30f, 4f, 0.7f, 3f, 6f, 1.6f, 0f, 0f, 4.2f),    // আষাঢ়
        SeasonClimate(30f, 4f, 0.8f, 3f, 6f, 1.2f, 0f, 0f, 4.0f),    // শ্রাবণ
        SeasonClimate(31f, 5f, 2.5f, 3f, 2.6f, 0.7f, 0f, 0.4f, 3.0f),// ভাদ্র
        SeasonClimate(30f, 6f, 4f, 2.5f, 1.2f, 0.4f, 0.3f, 0.2f, 2.4f),// আশ্বিন
        SeasonClimate(27f, 7f, 5.5f, 1.8f, 0.4f, 0.1f, 0.8f, 0f, 1.8f),// কার্তিক
        SeasonClimate(24f, 8f, 5.5f, 1.5f, 0.25f, 0f, 1.4f, 0f, 1.6f), // অগ্রহায়ণ
        SeasonClimate(20f, 8f, 4.5f, 1.6f, 0.2f, 0f, 2.6f, 0f, 1.5f),  // পৌষ
        SeasonClimate(21f, 8f, 5f, 1.5f, 0.25f, 0f, 2f, 0f, 1.7f),     // মাঘ
        SeasonClimate(26f, 7f, 6f, 1.6f, 0.5f, 0.2f, 0.5f, 0.2f, 2.2f),// ফাল্গুন
        SeasonClimate(30f, 7f, 5.5f, 1.8f, 0.7f, 0.6f, 0.1f, 1f, 2.8f) // চৈত্র
    )

    fun climate(month: Int): SeasonClimate = CLIMATE[month.coerceIn(0, 11)]

    fun pickKind(month: Int, rnd: Random): WeatherKind {
        val c = climate(month)
        val weights = listOf(
            WeatherKind.CLEAR to c.clearW, WeatherKind.CLOUDY to c.cloudyW,
            WeatherKind.RAIN to c.rainW, WeatherKind.STORM to c.stormW,
            WeatherKind.FOG to c.fogW, WeatherKind.HEAT to c.heatW)
        val total = weights.sumOf { it.second.toDouble() }.toFloat()
        if (total <= 0f) return WeatherKind.CLEAR
        var roll = rnd.nextFloat() * total
        for ((kind, w) in weights) { roll -= w; if (roll <= 0f) return kind }
        return WeatherKind.CLOUDY
    }

    /** Probability (0..1) of a kind in a month — for UI/tests/next parts. */
    fun probability(month: Int, kind: WeatherKind): Float {
        val c = climate(month)
        val total = c.clearW + c.cloudyW + c.rainW + c.stormW + c.fogW + c.heatW
        val w = when (kind) {
            WeatherKind.CLEAR -> c.clearW; WeatherKind.CLOUDY -> c.cloudyW
            WeatherKind.RAIN -> c.rainW; WeatherKind.STORM -> c.stormW
            WeatherKind.FOG -> c.fogW; WeatherKind.HEAT -> c.heatW
        }
        return if (total <= 0f) 0f else w / total
    }

    /**
     * Advance weather smoothly: kind changes on a timer, but cloud, wind,
     * temperature, humidity and rain all ease toward targets — no popping.
     * Syncs g.rain (legacy field the renderer/economy already read).
     */
    fun update(g: GameState, dt: Float, rnd: Random) {
        val w = g.weather
        w.sanitise()
        if (dt <= 0f || !dt.isFinite()) { g.rain = w.rainIntensity; return }
        w.changeTimer -= dt
        if (w.changeTimer <= 0f) {
            w.kind = pickKind(g.month, rnd)
            w.changeTimer = 90f + rnd.nextFloat() * 90f
        }
        val c = climate(g.month)
        val monsoon = g.month == 2 || g.month == 3
        // Targets
        var cloudT = w.kind.cloudTarget
        if (monsoon) cloudT = max(cloudT, 0.8f)
        var rainT = w.kind.rainTarget
        // Monsoon overcast always drizzles at least a little.
        if (monsoon && w.cloudCover > 0.55f) rainT = max(rainT, 0.52f)
        val windT = finiteClamp(
            c.windBase * (0.7f + w.cloudCover * 0.5f) +
                (if (w.kind == WeatherKind.STORM) 6.5f else 0f) +
                (if (w.kind == WeatherKind.HEAT) 1.8f else 0f), 2f, 0f, 15f)
        val humidityT = finiteClamp(0.35f + w.cloudCover * 0.4f + rainT * 0.35f +
            (if (w.kind == WeatherKind.FOG) 0.25f else 0f), 0.5f, 0.1f, 1f)
        // Diurnal temperature: coolest near dawn (0.25), hottest mid-afternoon.
        val diurnal = sin((g.dayFraction - 0.32f) / 0.5f * PI.toFloat()) * c.tempSwingC * 0.5f
        val tempT = finiteClamp(c.baseTempC + diurnal - w.cloudCover * 2.2f -
            rainT * 2.6f + (if (w.kind == WeatherKind.HEAT) 3.2f else 0f), 28f, 7f, 43f)
        // Ease (rates per second; rain/cloud slow, temperature slower)
        fun ease(cur: Float, target: Float, rate: Float): Float =
            cur + (target - cur) * min(1f, dt * rate)
        w.cloudCover = ease(w.cloudCover, cloudT, 0.05f)
        w.rainIntensity = ease(w.rainIntensity, rainT, 0.06f)
        w.windSpeed = ease(w.windSpeed, windT, 0.08f)
        w.humidity = ease(w.humidity, humidityT, 0.05f)
        w.temperatureC = ease(w.temperatureC, tempT, 0.03f)
        // Wind veers slowly; storms swing it faster. Gusts ride on top.
        val veer = (if (w.kind == WeatherKind.STORM) 0.05f else 0.012f) * dt
        w.windDirRad = wrapAngle(w.windDirRad + sin(g.elapsed * 0.021f + w.seedPhase) * veer)
        w.gust = 0.75f + 0.45f * (0.5f + 0.5f * sin(g.elapsed * 0.9f + w.seedPhase * 3f)) *
            (0.4f + w.windSpeed / 12f)
        g.rain = w.rainIntensity
    }

    /** Wind vector in tiles/sec for particles/trees/crops. */
    fun windVector(g: GameState): Pair<Float, Float> {
        val w = g.weather
        val sp = finiteClamp(w.windSpeed, 2f, 0f, 15f) * finiteClamp(w.gust, 1f, 0.3f, 1.8f) * 0.28f
        return (cos(w.windDirRad) * sp) to (sin(w.windDirRad) * sp * 0.45f)
    }

    fun describeBn(g: GameState): String {
        val w = g.weather
        if (L10n.isEn(g)) {
            val kind = when (w.kind) {
                WeatherKind.CLEAR -> "Sunny"; WeatherKind.CLOUDY -> "Cloudy"
                WeatherKind.RAIN -> "Rain"; WeatherKind.STORM -> "Storm"
                WeatherKind.FOG -> "Fog"; WeatherKind.HEAT -> "Hot wind"
            }
            return "$kind · ${w.temperatureC.roundToInt()}° · wind ${w.windSpeed.roundToInt()}"
        }
        return "${w.kind.label} · ${bn(w.temperatureC.roundToInt())}° · বাতাস ${bn(w.windSpeed.roundToInt())}"
    }
}

// -------------------------------------------------------------- day / night

object DayNight {
    const val DAY_SECONDS = 1440.0
    private val hours = intArrayOf(14,14,13,13,12,12,11,11,10,10,12,12)
    fun dayHours(month: Int) = hours[month.coerceIn(0,11)]
    fun sunrise(month: Int) = 12f - dayHours(month)*.5f
    fun sunset(month: Int) = 12f + dayHours(month)*.5f
    fun sunAngle(fracIn: Float, month: Int = 4): Float =
        ((finiteClamp(fracIn,.35f,0f,1f)*24f-12f)/dayHours(month)).coerceIn(-.5f,.5f)*PI.toFloat()
    fun daylight(fracIn: Float, month: Int = 4): Float =
        .38f + .62f*max(0f,cos(sunAngle(fracIn,month)))
    fun isNight(frac: Float, month: Int = 4): Boolean {
        val h = finiteClamp(frac,.35f,0f,1f)*24f
        return h < sunrise(month) || h >= sunset(month)
    }
    fun twilight(fracIn: Float, month: Int = 4): Float {
        val h = finiteClamp(fracIn,.35f,0f,1f)*24f
        return max(0f,1f-min(abs(h-sunrise(month)),abs(h-sunset(month)))/2f)
    }
    /** Moon phase 0..1 from calendar (rough 30-day cycle), 0.5 = full. */
    fun moonPhase(day: Int, month: Int): Float =
        (((month.coerceIn(0, 11) * 30 + day.coerceIn(1, 30)) % 30) / 30f)
}

// ------------------------------------------------------------------- synth

enum class SoundKind { CLICK, HARVEST, COIN, BUILD, QUEST, SPLASH, ERROR }

/**
 * Offline synth PCM (pure, testable). Sound.kt plays these buffers through
 * AudioTrack; no audio files, no network, a few KB each.
 */
object Synth {
    const val SAMPLE_RATE = 22050

    /** One decaying sine note with a soft attack — never a harsh click. */
    fun tone(freqHz: Float, seconds: Float, volume: Float = 0.5f,
             sampleRate: Int = SAMPLE_RATE): ShortArray {
        val n = (finiteClamp(seconds, 0.1f, 0.01f, 3f) * sampleRate).toInt().coerceAtLeast(1)
        val f = finiteClamp(freqHz, 440f, 40f, 6000f)
        val vol = finiteClamp(volume, 0.5f, 0f, 1f)
        val out = ShortArray(n)
        for (i in 0 until n) {
            val t = i.toFloat() / sampleRate
            val attack = min(1f, t / 0.008f)
            val decay = exp(-3.2f * t / max(0.05f, seconds))
            val s = sin(2f * PI.toFloat() * f * t) * attack * decay * vol
            out[i] = (s * 32767f).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    fun sequence(notes: List<Pair<Float, Float>>, volume: Float = 0.5f): ShortArray {
        val parts = notes.map { (f, d) -> tone(f, d, volume) }
        val out = ShortArray(parts.sumOf { it.size })
        var pos = 0
        for (p in parts) { p.copyInto(out, pos); pos += p.size }
        return out
    }

    fun effect(kind: SoundKind): ShortArray = when (kind) {
        SoundKind.CLICK -> tone(880f, 0.07f, 0.35f)
        SoundKind.HARVEST -> sequence(listOf(523f to 0.11f, 659f to 0.11f, 784f to 0.18f), 0.45f)
        SoundKind.COIN -> sequence(listOf(988f to 0.08f, 1319f to 0.16f), 0.4f)
        SoundKind.BUILD -> sequence(listOf(196f to 0.12f, 262f to 0.12f, 392f to 0.2f), 0.45f)
        SoundKind.QUEST -> sequence(listOf(392f to 0.14f, 523f to 0.14f, 659f to 0.14f, 784f to 0.3f), 0.5f)
        SoundKind.SPLASH -> noise(0.35f, 0.3f, lowpass = 0.25f, seed = 7)
        SoundKind.ERROR -> tone(180f, 0.22f, 0.4f)
    }

    /** Filtered noise: rain bed (lowpass) or splash. Deterministic by seed. */
    fun noise(seconds: Float, volume: Float = 0.4f, lowpass: Float = 0.12f,
              seed: Long = 42L, sampleRate: Int = SAMPLE_RATE): ShortArray {
        val n = (finiteClamp(seconds, 1f, 0.05f, 8f) * sampleRate).toInt().coerceAtLeast(1)
        val rnd = Random(seed)
        val a = finiteClamp(lowpass, 0.12f, 0.01f, 1f)
        val vol = finiteClamp(volume, 0.4f, 0f, 1f)
        val out = ShortArray(n)
        var lp = 0f
        // Fade edges so the loop point does not click.
        val fade = min(n / 8, sampleRate / 4).coerceAtLeast(1)
        for (i in 0 until n) {
            val white = rnd.nextFloat() * 2f - 1f
            lp += a * (white - lp)
            val edge = min(1f, min(i, n - 1 - i).toFloat() / fade)
            out[i] = (lp * vol * edge * 32767f).toInt().coerceIn(-32767, 32767).toShort()
        }
        return out
    }

    /** Sparse bird chirps over silence — a gentle daytime ambient loop. */
    fun birds(seconds: Float = 6f, volume: Float = 0.22f, seed: Long = 99L): ShortArray {
        val n = (finiteClamp(seconds, 6f, 1f, 12f) * SAMPLE_RATE).toInt()
        val out = ShortArray(n)
        val rnd = Random(seed)
        var pos = SAMPLE_RATE / 3
        while (pos < n - SAMPLE_RATE / 2) {
            val base = 2400f + rnd.nextFloat() * 1600f
            val chirpLen = (0.09f + rnd.nextFloat() * 0.08f)
            val m = (chirpLen * SAMPLE_RATE).toInt()
            for (i in 0 until m) {
                if (pos + i >= n) break
                val t = i.toFloat() / SAMPLE_RATE
                val f = base * (1f + 0.35f * sin(t * 55f))
                val env = sin(PI.toFloat() * i / m)
                val s = sin(2f * PI.toFloat() * f * t) * env * volume
                val mixed = out[pos + i].toInt() + (s * 32767f).toInt()
                out[pos + i] = mixed.coerceIn(-32767, 32767).toShort()
            }
            pos += m + (SAMPLE_RATE * (0.5f + rnd.nextFloat() * 1.6f)).toInt()
        }
        return out
    }
}

// ------------------------------------------------------------ engine driver

object Engine {
    private val rnd = Random(System.nanoTime())
    private var smokeAcc = 0f; private var leafAcc = 0f
    private var dustAcc = 0f; private var rainAcc = 0f

    /** Festival sparkles at a world point (মেলা/অর্জন/গল্পের মুহূর্ত). */
    fun festivalBurst(g: GameState, x: Float, y: Float, count: Int = 60) {
        if (g.settings.particleQuality <= 0 && count > 24) {
            g.particles.burst(ParticleKind.SPARK, x, y, 24, rnd); return
        }
        g.particles.burst(ParticleKind.SPARK, x, y, count, rnd)
    }

    /**
     * Per-tick engine work: weather, kinematics, particle emission+physics.
     * Called by Simulation.tick after movement. Emission is budgeted by the
     * particle-quality setting and only spawns inside/near the camera view
     * (g.viewCentre*, updated by the UI) so off-screen weather is free.
     */
    fun tick(g: GameState, dt: Float) {
        WeatherSystem.update(g, dt, rnd)
        EntitySystem.updateKinematics(g, dt)
        val (windVx, windVy) = WeatherSystem.windVector(g)
        val quality = g.settings.particleQuality.coerceIn(0, 2)
        val budget = when (quality) { 0 -> 130; 1 -> 300; else -> 450 }
        val cx = finiteClamp(g.viewCentreX, 32f, 0f, GameState.W.toFloat())
        val cy = finiteClamp(g.viewCentreY, 24f, 0f, GameState.H.toFloat())
        val vw = finiteClamp(g.viewTilesW, 18f, 6f, 64f)
        val vh = finiteClamp(g.viewTilesH, 12f, 6f, 48f)

        // Rain: rate scales with intensity; drops spawn above the view.
        if (g.weather.rainIntensity > 0.06f && g.particles.aliveCount < budget) {
            rainAcc += dt * 260f * g.weather.rainIntensity * (0.4f + quality * 0.3f)
            while (rainAcc >= 1f) {
                rainAcc -= 1f
                if (g.particles.aliveCount >= budget) break
                val x = cx + (rnd.nextFloat() - 0.5f) * vw
                val y = cy - vh * 0.55f + rnd.nextFloat() * vh * 0.3f
                g.particles.spawn(ParticleKind.RAIN, x, y,
                    windVx * 1.4f, 11f + rnd.nextFloat() * 4f,
                    0.55f + rnd.nextFloat() * 0.3f, 0.05f, rnd.nextFloat() * 6.28f)
            }
        } else rainAcc = 0f

        // Cooking smoke from finished houses / tea stalls near the view.
        smokeAcc += dt
        if (smokeAcc > 0.28f) {
            smokeAcc = 0f
            if (g.particles.aliveCount < budget) {
                var sources=0
                for (i in g.buildings.indices) {
                    val b=g.buildings[i]
                    if (b.progress<1f || abs(b.x-cx)>=vw*.7f || abs(b.y-cy)>=vh*.7f) continue
                    if (!(b.type==BuildingType.HOUSE && g.villageDay.cooking ||
                            b.type==BuildingType.TEASTALL && !g.villageDay.lamps)) continue
                    if (++sources>6) break
                    g.particles.spawn(ParticleKind.SMOKE, b.x + 0.78f, b.y + 0.05f,
                        windVx * 0.3f, -0.55f, 2.6f + rnd.nextFloat(), 0.16f,
                        rnd.nextFloat() * 6.28f)
                }
            }
        }

        // Leaves: windy days shake them off trees; more in শরৎ/হেমন্ত.
        val leafRate = when {
            g.weather.windSpeed > 5.5f -> 2.4f
            g.month in 4..7 -> 1.1f
            else -> 0.35f
        } * (0.5f + quality * 0.35f)
        leafAcc += dt * leafRate
        while (leafAcc >= 1f) {
            leafAcc -= 1f
            if (g.particles.aliveCount >= budget) break
            val tx = (cx + (rnd.nextFloat() - 0.5f) * vw).toInt()
            val ty = (cy + (rnd.nextFloat() - 0.5f) * vh).toInt()
            if (g.tile(tx, ty)?.tree == true) {
                g.particles.spawn(ParticleKind.LEAF, tx + 0.5f, ty + 0.1f,
                    windVx * 0.6f, 0.25f, 3.2f + rnd.nextFloat() * 2f, 0.09f,
                    rnd.nextFloat() * 6.28f)
            }
        }

        // Dust: dry, windy days lift it off roads and bare earth.
        if (g.weather.rainIntensity < 0.1f && g.weather.windSpeed > 3.4f) {
            dustAcc += dt * 3.2f * (0.5f + quality * 0.35f)
            while (dustAcc >= 1f) {
                dustAcc -= 1f
                if (g.particles.aliveCount >= budget) break
                val tx = (cx + (rnd.nextFloat() - 0.5f) * vw).toInt()
                val ty = (cy + (rnd.nextFloat() - 0.5f) * vh).toInt()
                val t = g.tile(tx, ty)
                if (t != null && (t.type == TileType.ROAD || t.type == TileType.SAND)) {
                    g.particles.spawn(ParticleKind.DUST, tx + rnd.nextFloat(), ty + 0.8f,
                        windVx * 0.8f, -0.18f, 1.6f + rnd.nextFloat() * 1.4f, 0.14f,
                        rnd.nextFloat() * 6.28f)
                }
            }
        } else dustAcc = 0f

        // মেলার সন্ধ্যায় ফুলঝুরি (বৈশাখ/পৌষ ১৫ তারিখ, বাজার থাকলে)।
        if ((g.month == 0 || g.month == 8) && g.day == 15 &&
            Living.routineHour(g) in 18f..20f && g.countBuilt(BuildingType.MARKET) > 0 &&
            rnd.nextFloat() < dt * 0.55f) {
            val m = g.buildings.first { it.type == BuildingType.MARKET && it.progress >= 1f }
            festivalBurst(g, m.x + 0.5f, m.y - 1.2f, 42)
        }

        g.particles.update(dt, windVx, windVy)
    }
}
