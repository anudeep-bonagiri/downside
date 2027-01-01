package com.downside.game

import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pico.spatial.core.ecs.DrawOrderGroupComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.PhysicsForceComponent
import com.pico.spatial.core.ecs.PhysicsVelocityComponent
import com.pico.spatial.core.ecs.RigidBodyComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.AssetBundle
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.math.Color3
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

fun Vector3.s() = "(%.2f,%.2f,%.2f)".format(x, y, z)

/** Turns and rings for each puzzle. After the last one it stays at the hardest. */
private val STEPS = listOf(1 to 0, 2 to 1, 2 to 1, 3 to 2, 3 to 2, 4 to 3)
private const val POUR_EVERY = 3
private const val POUR_COUNT = 50
private const val FREE_TIME = 16f
/** How many of the tin light the room for real. The shader has a place for each. */
private const val LAMPS = 15
private const val DUSK = 0.40f
/** How long to look for a puzzle that has to be worked out, in nanoseconds. */
private const val SEARCH_TIME = 4_000_000_000L

class Game(bundle: AssetBundle, private val scope: CoroutineScope) {
    val world = Entity().apply { setName("World") }
    private val looks = Looks(bundle)
    private val contour = looks.shared("Contour")
    private val light = looks.shared("Spill")
    private var shine = 0f
    val room = Room(contour, looks.shared("Depth"), light)
    val gravity = Gravity(world, room, contour)
    val sound = Sound()
    private val puzzles = Puzzles(room)
    private val cup = Cup(looks)
    private val trail = Trail(looks, world)
    private val hint = Hint(looks, world)
    private val mark = Mark(looks, world)
    /** One spot to look at for each planned turn, or null where the room shows none. */
    private var aims = listOf<Vector3?>()
    private var aimEye = Vector3.ZERO
    private var aimAhead = Vector3.ZERO
    private var aimAge = 0f
    private var wordsWay = Vector3(0f, -1f, 0f)
    private val dust = Dust(looks, world)
    private val heroLook = looks.glass(Color3(0.55f, 0.16f, 0.02f), Color3(1f, 0.62f, 0.16f), HERO)
    private val tin by lazy { looks.tin(POUR_R) }
    private val glows by lazy { looks.glows() }
    private val glowBall by lazy { MeshResource.createSphere(POUR_R * 2.4f).apply { toGlobal() } }
    private val thread = Thread(looks, world)
    private val sparks = Sparks(looks, world)
    private val xray by lazy { XRay(world) }
    private var loud = 1f
    private var joy = 9f

    private var ways = emptyList<Vector3>()
    private var hero: Entity? = null
    private var puzzle: Puzzle? = null
    private val rings = ArrayList<Ring>()
    private val spill = ArrayList<Entity>()
    private var level = 0
    /** The player has solved a puzzle with a ring in it, so the rule needs no more explaining. */
    private var ringed = false
    /** The player has solved a puzzle that started without a light. */
    private var alone = false
    /** The last few puzzles, each as start, cup and first move. */
    private val recent = ArrayDeque<Leg>()
    /** The answer to the last puzzle, as the ways the room was turned. */
    private var lastWay = emptyList<Vector3>()
    private var letGo = Vector3.ZERO
    private var pulling = false
    private var sinceTurn = 0f
    private var cupAt = Vector3.ZERO
    private var free = false
    private var landed = false
    private var slow = 0f

    /** The hero touched the room at [at]. Only what is under it counts as landing, not the wall it is leaving. */
    fun touched(at: Vector3, impulse: Float) {
        val h = hero ?: return
        val hard = impulse / h.mass
        if (hard > 0.12f && quietFor <= 0f) {
            sound.tap(at, minOf(1f, 0.1f + hard * 0.3f))
            quietFor = 0.09f
        }
        if (landed || gravity.turning && !gravity.pulling || Vector3.dot(at - h.at, gravity.down) < HERO * 0.6f) return
        // Glass on a floor would roll for metres. Here it settles, so a plan holds.
        landed = true
        if (used > 0 && puzzle != null) tell()
        h.components[RigidBodyComponent::class.java]?.let { it.linearDamping = 3.5f * gravity.tempo }
        if (auto) Log.i(TAG, "LAND ${h.at.s()} hit %.2f m/s".format(hard))
    }

    private fun falling(v: Vector3) = Vector3.dot(v, gravity.down)
    private var flips = 0
    private var used = 0
    private var wait = -1f
    private var after: (() -> Unit)? = null
    private var last = Vector3.ZERO
    private var speed = Vector3.ZERO
    private var still = 0f
    private var quietFor = 0f
    private var pouring = 0f
    private var eye = Vector3(0f, 1.6f, 0f)
    private var ahead = Vector3(0f, 0f, -1f)

    /** Test hook: play the known answer. */
    var auto = false

    /**
     * Test hook, with [auto]: from the third puzzle on, the first try is made by a player who plans nothing. See game/measure.py.
     * It pinches the light if one is lit. If not, the face that carries the marble through a ring it still needs.
     * If there is none, the face the cup is on. If the marble is already on that one, any other face in view.
     */
    var plain = false
    /** How often the player has run out of turns on this puzzle. */
    private var tries = 0
    /** The faces with a spot in view to pinch. */
    private var faces = emptyList<Vector3>()
    /** The spot that is lit right now, if any. */
    private var lit: Vector3? = null
    private val guessing
        get() = auto && plain && level >= 3 && tries == 0

    private fun guess(p: Vector3, z: Puzzle) {
        if (flips == 0) return
        val from = puzzles.loose(p, ways, z.off)
        val can = faces.filter { Vector3.dot(it, gravity.down) < 0.95f }
        fun end(d: Vector3) = puzzles.ends(from, d).last()
        val rung = can.maxByOrNull { d -> rings.count { !it.taken && near(from, end(d), it.at) < RING } }?.takeIf { d -> rings.any { !it.taken && near(from, end(d), it.at) < RING } }
        val (why, d) = when {
            lit != null -> "light" to z.legs[used].down
            rung != null -> "ring" to rung
            Vector3.dot(z.cup.down, gravity.down) < 0.95f -> "cup" to z.cup.down
            else -> "any" to (can.randomOrNull() ?: return)
        }
        Log.i(TAG, "GUESS level $level turn ${used + 1} $why ${d.s()} from ${from.s()} to ${end(d).s()}")
        turn(d, end(d) + d * HERO)
    }

    var say by mutableStateOf("Looking at your room")
        private set
    var count by mutableStateOf("")
        private set

    init {
        gravity.onLetGo = { wake() }
        world.addChild(room.root)
        world.addChild(cup.root)
        world.addChild(sound.root)
        cup.root.enabled = false
    }

    fun see(eye: Vector3, ahead: Vector3, words: Vector3) {
        contour.setParameter("Eye", eye)
        wordsWay = (words - eye).normalize()
        contour.setParameter("WordsWay", wordsWay)
        this.eye = eye
        this.ahead = ahead
    }

    fun begin() {
        ways = puzzles.ways(eye)
        Log.i(TAG, "READY room ${room.size} pieces, ways ${ways.joinToString { it.s() }}")
        gravity.settle(eye)
        gravity.duskGoal = DUSK
        later(2.2f) { next() }
        say = ""
        count = ""
    }

    /** Nothing scanned after a few seconds. Say what to do rather than wait in the dark. */
    fun lostRoom() {
        say = "I can't see a room yet"
        count = "Emulator: restart it. Headset: scan your room"
    }

    private fun later(t: Float, what: () -> Unit) {
        wait = t
        after = what
    }

    /** True while every turn so far was the planned one, made with the marble at rest where the plan had it. */
    private var onPlan = true

    private var astray = 0f
    private var inside = Vector3.ZERO
    private var throws = 0
    private var throwIn = 0f
    private val corner = Vector3(3.18f, 3.42f, -4.45f)

    /** The marble's last few places, for the log when something goes wrong. */
    private val steps = ArrayDeque<String>()

    /** How often the marble had to be brought back since the last turn. */
    private var outs = 0

    /**
     * The marble got out of the room. Once may be bad luck. If it happens again there is a crack in the scan right there, and it
     * would fall out for ever, so this time it stays where it last had ground, until the next turn.
     */
    private fun rescue(at: Vector3) = drop(at, held = ++outs > 1).also { if (outs == 2) Log.i(TAG, "CRACK level $level turn $used at ${at.s()}") }

    private fun drop(at: Vector3, held: Boolean = false) {
        put(at, null, Vector3.ZERO, held)
        last = at
        speed = Vector3.ZERO
        still = 0f
        trail.clear()
    }

    private fun put(at: Vector3, turn: Quat?, v: Vector3, held: Boolean = false) {
        val old = hero
        landed = false
        hero =
            marble(heroLook, at, held = held).also {
                turn?.let { q -> it.put(turn = q) }
                if (v.length() > 0.05f) it.components.set(PhysicsVelocityComponent(v, Vector3.ZERO))
                it.addChild(ModelEntity(MeshResource.createSphere(HERO * 3.0f), looks.halo(Color3(1f, 0.52f, 0.16f), 0.55f)))
                world.addChild(it)
            }
        old?.destroy()
        contour.setParameter("LampOn", 1f)
    }

    /**
     * A marble that has come to rest is asleep in the physics engine, and a change of gravity does not
     * always wake it. A new body always falls, so swap in an identical one as the new pull starts.
     */
    private fun wake() {
        val h = hero ?: return
        // It starts a hair off what it touches, like the path the search checked, so no thin edge knocks it aside.
        val from = puzzles.loose(h.at, ways, puzzle?.off ?: OFF_WALL)
        put(from, h.components[TransformComponent::class.java]!!.quaternion, speed)
        last = from
        for (i in spill.indices) {
            val old = spill[i]
            val q = old.components[TransformComponent::class.java]!!.quaternion
            spill[i] = bright(i, old.at).also { it.put(turn = q); world.addChild(it) }
            old.destroy()
        }
    }

    /** Every puzzle starts from the real floor, so the room comes back to itself first. */
    private fun next() {
        free = false
        count = ""
        gravity.duskGoal = DUSK
        val floor = ways.firstOrNull { it.y < -0.95f } ?: ways.first()
        if (Vector3.dot(floor, gravity.down) > 0.98f) {
            clearSpill()
            return pick()
        }
        val under = room.cast(eye, floor)?.position ?: (eye + floor)
        sound.play("flip", under, 0.6f)
        gravity.turn(floor, under, eye)
        later(2.6f) {
            clearSpill()
            pick()
        }
    }

    private fun pick() {
        val (turns, hoops) = STEPS[minOf(level, STEPS.size - 1)]
        scope.launch {
            val began = System.nanoTime()
            // Only turns the player can make from here: each needs a face in view to pinch. Any turn at all is the last resort.
            val open = puzzles.open(eye, ahead, ways)
            Log.i(TAG, "OPEN ${ways.joinToString { "${it.s()} ${open[it]?.size ?: 0}" }}")
            val found = search(turns, hoops, open, ringed)
            val (let, p) = found ?: run {
                Log.i(TAG, "NO PUZZLE down ${gravity.down.s()} ${puzzles.why(eye, ahead, gravity.down, ways)}")
                say = "Turn to face more of the room"
                later(2f) { next() }
                return@launch
            }
            level++
            tries = 0
            faces = ways.filter { w -> !open[w].isNullOrEmpty() || p.legs.any { Vector3.dot(it.down, w) > 0.98f } }
            recent.addFirst(Leg(p.start, p.cup.to, p.legs.first().down))
            while (recent.size > 4) recent.removeLast()
            lastWay = p.legs.map { it.down }
            letGo = let
            drop(let)
            lay(p)
            aim(p, open)
            Log.i(TAG, "LEVEL $level best ${p.best} rings ${p.rings.size} ${if (p.hard) "luck %.2f ".format(puzzles.luck(p, ways, faces)) else ""}let go ${let.s()} rests ${p.start.s()} cup ${p.cup.to.s()} answer ${p.legs.joinToString { it.down.s() }} via ${p.legs.joinToString { it.to.s() }} found in ${(System.nanoTime() - began) / 1000000} ms" + if (aims.all { it != null }) " look ${aims.joinToString { it!!.s() }}" else "")
            tell()
        }
    }

    /** The puzzle for a step: this many turns and rings, or the nearest thing this room can give. */
    private suspend fun search(turns: Int, hoops: Int, open: Map<Vector3, List<Vector3>>, hard: Boolean): Pair<Vector3, Puzzle>? {
        var found: Pair<Vector3, Puzzle>? = null
        // A puzzle to work out is one that no planning rarely wins. If the room has none in a few seconds, the best of the others will do.
        val can = ways.filter { !open[it].isNullOrEmpty() }.ifEmpty { ways }
        var spare: Pair<Vector3, Puzzle>? = null
        var least = 1f
        val began = System.nanoTime()
        // Near first. A hall or a courtyard has nothing near, so then look further.
        // And in view first: a cup behind the player is a puzzle nobody asked for.
        // The right length with cup and marble in view, then only the cup in view, then shorter, then anything.
        // Roomy landings first, tight ones before giving up a turn: a puzzle without its ring is a lesser puzzle.
        val wishes = listOf(turns to 3, turns to 2, turns to 1) + (turns - 1 downTo 1).flatMap { listOf(it to 2, it to 1) } + (turns downTo 1).map { it to 0 }
        val tries = listOf(6f, 13f).flatMap { far ->
            wishes.groupBy { it.first }.toSortedMap(reverseOrder()).values.flatMap { w -> w.flatMap { listOf(Triple(far, WIDE_PATCH, it), Triple(far, PATCH, it)) } }
        }
        // Something new at full length first. Only when the room has nothing new may one of the last two come back.
        // Every pass tries other starting places, so a puzzle to work out gets three before a lesser one will do.
        val seen = ways.filter { !open[it].isNullOrEmpty() }
        val passes = if (hard) listOf(seen, seen, seen, null) else listOf(seen, null)
        for ((pass, moves) in passes.withIndex()) {
            puzzles.moves = moves
            val full = tries.filter { it.third.first == turns && it.third.second >= 2 }
            val order = full.map { Triple(true, OFF_WALL, it) } + full.map { Triple(false, OFF_WALL, it) } + full.map { Triple(true, OFF_ROUGH, it) } + full.map { Triple(false, OFF_ROUGH, it) } +
                listOf(OFF_WALL, OFF_ROUGH).flatMap { off -> tries.filter { it.third.first == turns && it.third.second < 2 }.map { Triple(false, off, it) } } +
                (turns - 1 downTo 1).flatMap { n -> listOf(OFF_WALL, OFF_ROUGH).flatMap { off -> tries.filter { it.third.first == n }.map { Triple(false, off, it) } } }
            for ((fresh, off, a) in order) {
                val (far, patch, wish) = a
                puzzles.off = off
                val (t, view) = wish
                puzzles.patch = patch
                val late = System.nanoTime() - began > SEARCH_TIME
                if (spare != null && late) return spare
                if (t == 1 && hard && !late && (pass < 2 || spare != null)) continue
                found = puzzles.find(eye, ahead, gravity.down, ways, t, hoops, recent, far, view, fresh, can.takeIf { hard }, lastWay)
                if (found != null) break
                puzzles.spare?.let { if (spare == null || puzzles.least < least) { spare = it; least = puzzles.least } }
            }
            if (found != null) break
        }
        return found ?: spare
    }

    /** Test hook, for game/measure.py: the first six puzzles, [rounds] times over, under the first rule and the rule now. How many does the obvious pinch win? */
    fun compare(rounds: Int) = scope.launch {
        val kept = recent.toList()
        val way = lastWay
        val open = puzzles.open(eye, ahead, ways)
        val won = intArrayOf(0, 0)
        val of = intArrayOf(0, 0)
        repeat(rounds) { r ->
            recent.clear()
            for ((i, s) in STEPS.withIndex()) {
                val first = puzzles.farthest(eye, ahead, gravity.down, ways)
                val now = search(s.first, s.second, open, i >= 2)?.second
                lastWay = now?.legs?.map { it.down } ?: emptyList()
                for ((k, p) in listOf(first, now).withIndex()) if (p != null) {
                    of[k]++
                    val easy = puzzles.obvious(p, ways)
                    if (easy) won[k]++
                    Log.i(TAG, "TRY ${if (k == 0) "first" else "now"} round $r puzzle ${i + 1} turns ${p.best} rings ${p.rings.size} obvious $easy")
                }
                now?.let { recent.addFirst(Leg(it.start, it.cup.to, it.legs.first().down)) }
                while (recent.size > 4) recent.removeLast()
            }
        }
        recent.clear()
        recent.addAll(kept)
        lastWay = way
        Log.i(TAG, "OBVIOUS first ${won[0]} of ${of[0]} now ${won[1]} of ${of[1]}")
    }

    /** Test hook: play in a room scanned somewhere else. */
    fun move(file: java.io.File) {
        wait = -1f
        after = null
        puzzle = null
        rings.forEach { it.remove() }
        rings.clear()
        hero?.destroy()
        hero = null
        cup.root.enabled = false
        level = 0
        recent.clear()
        puzzles.shaky.clear()
        scope.launch {
            room.swap(file)
            // The physics engine takes the new walls in on its next few frames.
            kotlinx.coroutines.delay(600)
            begin()
        }
    }

    /** Choose the spot to look at for every turn of [p], from where the player is now. */
    private fun aim(p: Puzzle, open: Map<Vector3, List<Vector3>> = puzzles.open(eye, ahead, ways)) {
        val keep = listOf(p.start, cupAt) + p.legs.map { it.to } + p.rings.map { (it.from + it.to) * 0.5f }
        aims = p.legs.map { leg -> puzzles.look(eye, open[leg.down] ?: emptyList(), leg, keep, wordsWay) }
        aimEye = eye
        aimAhead = ahead
        aimAge = 0f
    }

    private fun lay(p: Puzzle) {
        puzzle = p
        flips = p.flips
        used = 0
        outs = 0
        onPlan = true
        rings.forEach { it.remove() }
        rings.clear()
        for (r in p.rings) rings.add(Ring(looks, (r.from + r.to) * 0.5f, r.down, world))
        if (auto || rings.isNotEmpty()) Log.i(TAG, "RINGS ${rings.joinToString { it.at.s() + " drawn at " + it.root.at.s() }}")
        cupAt = clear(p.cup)
        cup.root.put(cupAt + p.cup.down * HERO, upTo(p.cup.down * -1f), HERO / 0.03f)
        cup.root.enabled = true
        cup.warmth = if (rings.isEmpty()) 0.55f else 0.03f
        contour.setParameter("Beacon", cupAt - p.cup.down * 0.05f)
        contour.setParameter("BeaconOn", if (rings.isEmpty()) 1f else 0.12f)
        still = 0f
        tell()
    }

    /** The cup is wider than the marble, so stand it clear of any wall the marble is touching. */
    private fun clear(leg: Leg): Vector3 {
        var at = leg.to
        val side = (if (abs(leg.down.y) < 0.9f) Vector3(0f, 1f, 0f) else Vector3(1f, 0f, 0f)).let { Vector3.cross(it, leg.down).normalize() }
        val other = Vector3.cross(leg.down, side)
        for (o in listOf(side, side * -1f, other, other * -1f)) {
            val gap = room.cast(at, o)?.distance ?: continue
            if (gap < CUP_R) at -= o * (CUP_R - gap)
        }
        return at
    }

    /** Where to turn to find [p], or null when it is already in view. */
    private fun away(p: Vector3): String? {
        val to = (p - eye).normalize()
        if (Vector3.dot(to, ahead) > 0.76f) return null
        val flat = Vector3(ahead.x, 0f, ahead.z).normalize()
        val right = to.x * -flat.z + to.z * flat.x
        return when {
            abs(to.y) > 0.75f -> if (to.y > 0) "above you" else "at your feet"
            Vector3.dot(to, flat) < -0.6f -> "behind you"
            right > 0 -> "to your right"
            else -> "to your left"
        }
    }

    private val teaching
        get() = level == 1 || rings.isNotEmpty() && !ringed

    private fun tell() {
        val left = rings.count { !it.taken }
        val away = away(cupAt)
        val helped = puzzle?.hard == true && tries > 0 && used == 0 && aims.firstOrNull() != null
        say =
            when {
                away != null && used == 0 -> "The cup is $away"
                level == 1 && used == 0 -> "Get the marble into the cup"
                left > 0 && !ringed -> "Drop it through the ring to light the cup"
                left == 0 && rings.isNotEmpty() && !ringed -> "The cup is lit. Drop it in"
                puzzle?.hard == true && tries == 0 && used == 0 && !alone -> "No light this time. Which way first?"
                helped && tries == 1 -> "The first turn is lit now"
                helped -> "${minOf(tries, puzzle!!.best)} turns are lit now"
                left > 0 -> if (left == 1) "One ring, then the cup" else "$left rings, then the cup"
                else -> "Now the cup"
            }
        count = if (teaching && used == 0 && away == null) "Look at the ${if (aims.firstOrNull() != null) "light on the " else ""}${face(puzzle?.legs?.first()?.down)} and pinch" else if (flips == 1) "1 turn left" else "$flips turns left"
    }

    /** The player pinched a surface at [at]. */
    fun pinch(at: Vector3) {
        if (auto) return
        val dir = (at - eye).normalize()
        val hit = room.cast(eye, dir) ?: return
        var n = hit.normal.normalize()
        if (Vector3.dot(n, dir) > 0f) n = n * -1f
        Log.i(TAG, "PINCH at ${hit.position.s()} facing ${n.s()} from ${eye.s()}")
        turn(n * -1f, hit.position)
    }

    private fun turn(raw: Vector3, touch: Vector3) {
        // Walls are never scanned perfectly flat. Close to a true face means that face.
        // In a puzzle a slanted thing, a leaf or a cushion, means the big face behind it. With the fifty marbles anything goes.
        val to = ways.firstOrNull { Vector3.dot(it, raw) > 0.97f } ?: ways.takeIf { !free }?.maxByOrNull { Vector3.dot(it, raw) }?.takeIf { Vector3.dot(it, raw) > 0.8f } ?: raw
        if (gravity.turning) return
        if (Vector3.dot(to, gravity.down) > 0.98f) return
        if (free && pouring == 0f) {
            // The toy: a room full of marbles and no limit.
            sound.play("flip", touch, 0.9f)
            gravity.turn(to, touch, eye)
            show(touch)
            say = now(to)
            wait = maxOf(wait, 7f)
            Log.i(TAG, "SLOSH to ${to.s()} with ${spill.size}")
            return
        }
        if (puzzle == null || wait >= 0f) return
        if (flips == 0) return sound.tap(touch, 0.3f)
        puzzle?.legs?.getOrNull(used).let { leg -> if (leg == null || Vector3.dot(to, leg.down) < 0.97f || (hero!!.at - leg.from).length() > 0.15f) onPlan = false }
        flips--
        sinceTurn = 0f
        outs = 0
        used++
        still = 0f
        sound.play("flip", touch, 0.9f)
        gravity.turn(to, touch, hero?.at ?: eye)
        show(touch)
        Log.i(TAG, "TURN $used to ${to.s()} at ${touch.s()} marble ${hero?.at?.s()}")
        tell()
        if (level == 1) say = now(to)
    }

    private fun again() {
        val p = puzzle ?: return
        say = if (rings.any { !it.taken }) "The ring comes first. From the top." else "Out of turns. From the top."
        tries++
        count = ""
        Log.i(TAG, "AGAIN level $level marble ${hero?.at?.s()} cup ${cupAt.s()} rings ${rings.map { it.taken }}")
        later(1.4f) {
            val d = p.startDown
            if (Vector3.dot(d, gravity.down) < 0.98f) gravity.turn(d, p.start, p.start)
            drop(letGo)
            lay(p)
        }
    }

    /** The player did what the plan says and the room did not. Nobody can win that one, so here is another. */
    private fun unfair(at: Vector3, why: String) {
        Log.i(TAG, "UNFAIR level $level turn $used $why, marble ${hero?.at?.s()} planned ${at.s()}")
        puzzles.shaky.add(at)
        puzzle = null
        say = "The room won that one. Here is another"
        count = ""
        later(1.8f) {
            level--
            next()
        }
    }

    private fun home() {
        val p = puzzle ?: return
        puzzle = null
        if (rings.isNotEmpty()) ringed = true
        if (p.hard) alone = true
        cup.warmth = 1.5f
        hero?.components?.set(PhysicsForceComponent(Vector3.ZERO, Vector3.ZERO))
        pulling = false
        contour.setParameter("BeaconOn", 0f)
        joy = 0f
        sparks.burst(cupAt - p.cup.down * 0.1f, p.cup.down * -1f, 48, 1.5f, 2.2f)
        sound.play("home", p.cup.to, 1f)
        say = if (p.hard && tries == 0) "First try. In the cup, in $used ${if (used == 1) "turn" else "turns"}" else if (used <= p.best) "In the cup, in $used ${if (used == 1) "turn" else "turns"}" else "In the cup. It can be done in ${p.best}."
        count = ""
        Log.i(TAG, "HOME level $level used $used best ${p.best} try ${tries + 1}")
        if (level % POUR_EVERY == 0) {
            later(1.8f) {
                // Back to the real floor first, so the shower falls in front of the player and not behind.
                val floor = ways.firstOrNull { it.y < -0.95f } ?: gravity.down
                if (Vector3.dot(floor, gravity.down) < 0.98f) {
                    val under = room.cast(eye, floor)?.position ?: (eye + floor)
                    sound.play("flip", under, 0.8f)
                    gravity.turn(floor, under, eye)
                }
                cup.root.enabled = false
                say = "Three done. Here are fifty marbles."
                gravity.duskGoal = 0.56f
                pouring = 0.01f
                free = true
                later(FREE_TIME) { next() }
            }
        } else later(2.8f) { next() }
    }

    /** One of the tin, carrying its own light. */
    private fun bright(i: Int, at: Vector3, push: Vector3 = Vector3.ZERO) =
        marble(tin[i % tin.size], at, POUR_R, true, push).also { it.addChild(ModelEntity(glowBall, glows[i % glows.size]).apply { components.set(DrawOrderGroupComponent(ORDER, 3)) }) }

    /** The light starts low in front of the player, about where a hand rests. */
    private fun show(touch: Vector3) {
        val f = Vector3(ahead.x, 0f, ahead.z).normalize()
        thread.pull(eye + f * 0.55f + Vector3(-f.z, 0f, f.x) * 0.22f - Vector3(0f, 0.42f, 0f), touch)
        sparks.burst(touch, (eye - touch).normalize(), 22, 0.75f, 0.9f)
    }

    private fun dice() = (Math.random().toFloat() - 0.5f) * 1.8f

    private fun clearSpill() {
        spill.forEach { it.destroy() }
        spill.clear()
    }

    /** The reward: the whole tin, poured in from the far side of the room. */
    private fun pour(dt: Float) {
        if (pouring <= 0f || gravity.turning && !gravity.pulling) return
        pouring += dt
        val due = minOf(POUR_COUNT, (pouring * 22f).toInt())
        val up = gravity.down * -1f
        // A wide shower across the middle of what the player can see, let go well above whatever is down.
        val flat = Vector3(ahead.x, 0f, ahead.z).normalize()
        val across = Vector3(-flat.z, 0f, flat.x)
        while (spill.size < due) {
            val i = spill.size
            val at = eye + flat * (2.0f + 1.7f * ((i * 0.754f) % 1f)) + across * (((i * 0.618f) % 1f - 0.5f) * 2.4f)
            val room = room.cast(at, up)?.distance ?: 2f
            val from = at + up * (minOf(room - 0.1f, 1.6f) * (0.55f + 0.45f * ((i * 0.37f) % 1f)))
            val push = across * dice() + flat * dice() + up * dice()
            spill.add(bright(i, from, push).also { world.addChild(it) })
        }
        if (spill.size >= POUR_COUNT) {
            pouring = 0f
            say = "No goal now. Just play."
            count = "Pinch any surface to tip the room"
            Log.i(TAG, "POURED ${spill.size}")
        }
    }

    fun clink(at: Vector3) {
        if (quietFor > 0f) return
        quietFor = 0.05f
        sound.play("clink${(1..3).random()}", at, 0.12f + 0.2f * Math.random().toFloat())
    }

    fun tick(real: Float) {
        if (real <= 0f) return
        val dt = real * gravity.tempo
        gravity.tick(dt)
        sinceTurn += dt
        cup.tick(dt)
        rings.forEach { it.tick(dt) }
        quietFor -= dt
        pour(dt)
        if (ways.isNotEmpty()) dust.tick(dt, eye + ahead * 2.4f, gravity.down, gravity.pulling && gravity.drawn, loud)
        thread.tick(dt)
        xray.tick(dt)
        sparks.tick(dt, gravity.down)
        // The lines speak while the room turns, then step back and leave the marble the stage.
        val goal = if (gravity.turning) 1.15f else if (free) 0.15f else 0.45f
        loud += (goal - loud) * minOf(1f, dt * (if (goal > loud) 6f else 1.4f))
        shine += ((if (free) 1f else 0f) - shine) * minOf(1f, dt * 2f)
        room.lit = spill.isNotEmpty()
        if (room.lit) {
            light.setParameter("On", shine)
            for (i in 0 until LAMPS) light.setParameter("Tin$i", spill.getOrNull(i)?.at ?: Vector3(0f, -50f, 0f))
        }
        contour.setParameter("Loud", loud)
        joy += dt
        contour.setParameter("Joy", joy * 3.2f)
        contour.setParameter("JoyOn", (1f - joy / 2.4f).coerceIn(0f, 1f))
        if (wait >= 0f) {
            wait -= dt
            if (wait < 0f) after?.also { after = null }?.invoke()
        }
        if (throws > 0 && !gravity.turning) {
            throwIn -= real
            if (throwIn < 0f) {
                hero?.let { Log.i(TAG, "THROW $throws ended ${it.at.s()}") }
                throwIn = 0.33f
                throws--
                val r = { (Math.random().toFloat() - 0.5f) }
                val from = corner - Vector3(0.7f, 0f, 0f) + Vector3(0f, r() * 0.02f, r() * 0.02f)
                put(from, null, Vector3(12f + r() * 10f, r() * 3f, r() * 3f))
                last = from
            }
        }
        val h = hero ?: return
        val p = h.at
        if (auto) {
            steps.addLast("${p.s()} %.0fms".format(real * 1000))
            if (steps.size > 14) steps.removeFirst()
        }
        // Continuous collision still lets a hard hit into a corner through now and then. Nothing real crosses a wall,
        // so if the marble's centre did since the last frame, it goes back to the side it came from.
        val step = p - last
        if (step.length() > 0.0005f) room.cast(last, step.normalize(), step.length())?.let { wall ->
            val n = wall.normal.normalize().let { if (Vector3.dot(it, step) > 0f) it * -1f else it }
            Log.i(TAG, "HELD level $level turn $used at ${wall.position.s()} by ${n.s()} after ${steps.joinToString(" | ")}")
            rescue(wall.position + n * HERO)
            return
        }
        // Nothing under it means it is outside the room, whatever let it out. Put it back where it last had ground.
        if (outs > 1) astray = 0f else if (gravity.turning && !gravity.pulling || room.cast(p, gravity.down) != null) { astray = 0f; inside = p } else astray += real
        if (astray > 0.4f) {
            Log.i(TAG, "OUT level $level turn $used at ${p.s()} back to ${inside.s()} after ${steps.joinToString(" | ")}")
            astray = 0f
            rescue(inside - gravity.down * 0.02f)
            return
        }
        contour.setParameter("Lamp", p)
        val v = (p - last) / dt
        val smooth = speed * 0.5f + v * 0.5f
        speed = smooth
        val fast = speed.length()
        sound.roll(p, if (fast > 0.04f && abs(falling(speed)) < 0.05f) minOf(0.5f, fast * 0.8f) else 0f)
        trail.tick(if (fast > 0.35f) p else null)

        if (used > 0) for (r in rings) if (!r.taken && near(last, p, r.at) < RING) {
            r.take()
            sparks.burst(r.at, gravity.down, 14, 0.9f, 0.9f)
            val got = rings.count { it.taken }
            sound.play("ring${minOf(3, got)}", r.at, 0.9f)
            // The light goes from the ring to the cup, so one is seen to switch on the other.
            thread.pull(r.at, cupAt)
            if (got == rings.size) {
                cup.warmth = 0.7f
                contour.setParameter("BeaconOn", 1f)
            }
            Log.i(TAG, "RING $got of ${rings.size}")
            tell()
        }
        last = p

        if (auto && free && pouring == 0f && !gravity.turning && wait < FREE_TIME - 7f && wait > 6.5f)
            ways.filter { Vector3.dot(it, gravity.down) < 0.9f && (Vector3.dot(it, ahead) > 0.7f || abs(it.y) > 0.9f) }.maxByOrNull { it.y - 0.5f * it.z * ahead.z }?.let { turn(it, room.cast(eye + ahead * 1.6f, it)?.position ?: (eye + it * 2f)) }
        val leg = puzzle?.legs?.getOrNull(used)
        val ready = leg != null && !gravity.turning && fast < 0.05f && (p - leg.from).length() < 0.25f
        hint.tick(dt, if (teaching && ready) p else null, leg?.to ?: cupAt)
        // The player may have moved since the spots were chosen. Choose again from where they are now.
        aimAge += dt
        if (ready && aimAge > 0.5f && ((eye - aimEye).length() > 0.15f || Vector3.dot(ahead, aimAhead) < 0.985f)) puzzle?.let { aim(it) }
        // The lessons light every turn. After them nothing is lit at first, and every lost try lights one turn more.
        lit = if (ready && wait < 0f && (puzzle?.hard != true || used < tries)) aims.getOrNull(used) else null
        mark.tick(dt, lit, eye, teaching)
        val z = puzzle ?: return
        if (wait >= 0f) return
        still = if (fast < 0.02f && !gravity.turning) still + dt else 0f
        // A near miss is a hit: once the rings are done the cup draws the marble in.
        val miss = cupAt - p
        val flat = miss - gravity.down * Vector3.dot(miss, gravity.down)
        val drawn = rings.all { it.taken } && miss.length() < CATCH && Vector3.dot(gravity.down, z.cup.down) > 0.95f
        val side = speed - gravity.down * falling(speed)
        // A damped spring: it eases the marble in and cannot fling it past.
        val t = gravity.tempo
        // The force holds for a whole frame, so after a long frame it is softened: too stiff, and it throws the marble instead.
        val stiff = minOf(14f * t * t, 0.25f / (real * real))
        val damp = minOf(7.5f * t, 0.5f / real)
        val ease = flat * stiff - side * damp
        val most = 4f * t * t
        val pull = if (drawn) ease * (h.mass * minOf(1f, most / maxOf(ease.length(), 0.001f))) else Vector3.ZERO
        if (drawn || pulling) h.components.set(PhysicsForceComponent(pull, Vector3.ZERO))
        // No wall is perfectly square, and a perfect ball would creep along it for ever. Real glass stops.
        slow = if (landed && !drawn && speed.length() < 0.08f * t && gap(p) < 0.012f) slow + dt * t else 0f
        if (landed) h.components[RigidBodyComponent::class.java]?.let { b ->
            // A wall that leans a little throws the marble sideways as it lands. That is braked harder, or it rolls off the plan.
            val want = (if (slow > 0.12f) 60f else if (!drawn && side.length() > 0.35f * t) 9f else 3.5f) * t
            if (b.linearDamping != want) b.linearDamping = want
        }
        pulling = drawn
        if (still > 0.4f && still - dt <= 0.4f) z.legs.getOrNull(used - 1)?.let { Log.i(TAG, "REST ${p.s()} planned ${it.to.s()} off %.3f gap %.3f".format((p - it.to).length(), gap(p))) }
        if (onPlan && used > 0 && still > 0.4f) z.legs.getOrNull(used - 1)?.let { if ((p - it.to).length() > 0.25f) return unfair(it.to, "rested %.2f off".format((p - it.to).length())) }
        if (still > 0.4f && still - dt <= 0.4f && rings.any { !it.taken } && (p - cupAt).length() < 0.35f) {
            say = "The cup is dark. Through the ring first"
            rings.filter { !it.taken }.forEach { it.call() }
            Log.i(TAG, "DARK cup reached with ${rings.count { !it.taken }} rings left")
        }
        // The headset knows what it scanned, so a fall that goes wrong says what got in the way.
        if (used > 0 && still > 0.3f && still - dt <= 0.3f && z.legs.none { (it.to - p).length() < 0.35f }) room.furniture(p, gravity.down)?.let {
            say = "The $it is in the way. Go around"
            Log.i(TAG, "BLOCKED by $it at ${p.s()}")
        }
        val lost = (p - eye).length() > 14f
        if (used == 0 && still > 0.5f && (p - z.start).length() > 0.12f) {
            // It did not settle where the plan says. Quietly pick another puzzle.
            Log.i(TAG, "SKIP level $level rested ${p.s()} planned ${z.start.s()}")
            puzzles.shaky.add(z.start)
            puzzle = null
            level--
            next()
            return
        }
        if (rings.all { it.taken } && ((p - cupAt).length() < 0.05f && fast < 0.5f || still > 0.5f && (p - cupAt).length() < 0.25f) && Vector3.dot(gravity.down, z.cup.down) > 0.95f) home()
        else if (onPlan && used == z.best && still > 0.8f) unfair(z.cup.to, "the plan was done and the cup is empty")
        else if (lost || flips == 0 && !gravity.turning && (still > 0.7f || sinceTurn > 9f)) again()
        else if (guessing && still > 0.5f) guess(p, z)
        else if (auto && still > 0.5f) z.legs.getOrNull(used)?.let { turn(it.down, it.to + it.down * HERO) } ?: again()
    }

    private fun now(to: Vector3) = face(to).let { if (it == "floor") "Back to the floor" else "The $it is the floor now" }

    /** What the player would call the surface that way. */
    private fun face(down: Vector3?) = (down?.y ?: 0f).let { if (it > 0.7f) "ceiling" else if (it < -0.7f) "floor" else "wall" }

    /** Air between the marble and what is under it. */
    private fun gap(p: Vector3) = (room.cast(p, gravity.down)?.distance ?: 9f) - HERO

    /** What the words must not cover. */
    val matters: List<Vector3>
        get() = puzzle?.let { p -> listOf(p.start, cupAt) + rings.filter { !it.taken }.map { it.at } } ?: emptyList()

    /** True while the debug view is up, so the game's own words can wait. */
    val explaining
        get() = xray.on || room.wired

    /** Debug view for the video: the rays that found the flat faces, or the falls the search tried and the path it kept. */
    fun reveal(what: String) {
        if (what == "rescan") return room.rescan()
        if (what == "inway") {
            for (let in puzzles.starts(eye, ahead, gravity.down).take(40)) {
                val from = puzzles.fall(let, gravity.down) ?: continue
                val off = puzzles.loose(from, ways)
                Log.i(TAG, "WAY from ${from.s()} " + ways.filter { abs(Vector3.dot(it, gravity.down)) < 0.5f }.joinToString(" ") { d ->
                    val hit = room.cast(off, d)
                    "| ${d.s()} ${room.name(hit?.entity)} %.2f clean ${puzzles.fall(off, d) != null}".format(hit?.distance ?: -1f)
                })
            }
            return
        }
        if (what.startsWith("/")) return room.dump(java.io.File(what)).also { Log.i(TAG, "DUMPED") }
        if (what == "throws") {
            // Test hook: throw the marble at the far corner of the ceiling again and again.
            val side = ways.first { it.x > 0.9f }
            gravity.turn(side, eye + side, eye)
            puzzle = null
            auto = true
            throws = 130
            return
        }
        room.wired = what == "mesh"
        if (what == "mesh") {
            Log.i(TAG, "MESH ${room.size} pieces, ${room.triangles} triangles")
            return
        }
        val z = puzzle ?: return
        if (what == "rays") {
            val hits = puzzles.rays(eye).map { (at, d) -> Leg(eye - Vector3(0f, 0.3f, 0f), at, d) to ways.indexOfFirst { Vector3.dot(it, d) > 0.985f } }
            Log.i(TAG, "RAYS ${hits.size} hits, ${ways.size} faces")
            return xray.rays(hits)
        }
        // The search starts from many places in front of the player. Show the falls from two dozen of them.
        val others = puzzles.starts(eye, ahead, z.startDown).take(24).mapNotNull { puzzles.fall(it, z.startDown) }
        val all = (others.flatMap { puzzles.falls(it, z.startDown, ways, 1) } + puzzles.falls(z.start, z.startDown, ways)).shuffled()
        Log.i(TAG, "XRAY ${all.size} falls, ${all.count { !it.second }} thrown out")
        xray.show(all, z.legs)
    }

    /** Test hook: put the marble in the cup without going through any ring. */
    fun cheat() {
        val z = puzzle ?: return
        onPlan = false
        used++
        flips--
        gravity.turn(z.cup.down, z.cup.to, z.cup.to)
        later(2f) { drop(cupAt - z.cup.down * 0.3f) }
    }

    fun stop() {
        room.stop()
        sound.quiet()
    }
}

/** How near the cup counts as nearly there. */
const val CATCH = 0.45f
const val POUR_R = 0.062f
