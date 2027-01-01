package com.downside.game

import com.pico.spatial.core.math.Vector3
import kotlin.math.abs
import kotlin.random.Random
import kotlinx.coroutines.yield

/** One straight fall: turn [down], leave [from], come to rest at [to]. */
class Leg(val from: Vector3, val to: Vector3, val down: Vector3)

/** How far around a landing must be flat: what we would like, and what will do. */
const val WIDE_PATCH = 0.135f
const val PATCH = 0.100f

/** The ball the search pushes through the room. A little bigger than the marble: a smaller one passes edges the real marble clips. */
const val PROBE = HERO * 1.03f

/** Two normals this close, within about 20 degrees, belong to the same face of a rough scan. */
const val ROUGH = 0.94f

/** A fall starts this far off every surface the marble rests against, in the search and in the game alike. */
const val OFF_WALL = 0.010f

/** The same for a rough wall, where a bump would stop a marble that hugs it. Only when the smaller step finds no full puzzle. */
const val OFF_ROUGH = 0.030f

/** The most often a player who plans nothing may win a puzzle that is meant to be worked out. */
const val LUCK = 0.25f

/** A puzzle that is [hard] is one to work out: nothing shows the way on the first try, and there is one turn to spare, not two. */
class Puzzle(val legs: List<Leg>, val rings: List<Leg>, val startDown: Vector3, val off: Float = OFF_WALL, val hard: Boolean = false) {
    val start = legs.first().from
    val cup = legs.last()
    val best = legs.size
    val flips = legs.size + if (hard) 1 else 2
}

/** How near the way from [a] to [b] comes to [c]. */
fun near(a: Vector3, b: Vector3, c: Vector3): Float {
    val ab = b - a
    val l = Vector3.dot(ab, ab)
    val t = if (l < 1e-9f) 0f else (Vector3.dot(c - a, ab) / l).coerceIn(0f, 1f)
    return (a + ab * t - c).length()
}

/**
 * Builds puzzles out of whatever room it is in. From where the marble rests it asks where each
 * possible "down" would drop it, and keeps going until it finds a place that takes exactly the
 * wanted number of turns. So every puzzle can be solved, and its best answer is known.
 */
class Puzzles(private val room: Room) {
    private val seed = Random(System.nanoTime())
    var patch = WIDE_PATCH
    var off = OFF_WALL

    /** Places where the marble did not do what the search said: it rolled away, or came down somewhere else. Not used again. */
    val shaky = ArrayList<Vector3>()

    private fun holds(p: Vector3) = shaky.none { (it - p).length() < 0.35f }

    /** 168 rays from the player's head: where each one hit, and which way a marble would fall to rest there. */
    fun rays(eye: Vector3): List<Pair<Vector3, Vector3>> =
        (0 until 360 step 15).flatMap { yaw -> listOf(-90, -50, -25, 0, 25, 50, 90).map { yaw to it } }.mapNotNull { (yaw, pitch) ->
            val a = Math.toRadians(yaw.toDouble())
            val b = Math.toRadians(pitch.toDouble())
            val d = Vector3((Math.cos(b) * Math.sin(a)).toFloat(), Math.sin(b).toFloat(), (-Math.cos(b) * Math.cos(a)).toFloat())
            val hit = room.cast(eye, d) ?: return@mapNotNull null
            val n = hit.normal.normalize()
            hit.position to if (Vector3.dot(n, d) > 0f) n else n * -1f
        }

    /**
     * The big flat faces of this room, as directions to fall in: the rays grouped by the normal they hit.
     * A real scan is rough, and one triangle can lean ten degrees out of its wall. So each face is the average of every
     * ray that roughly agrees with it, floors and ceilings take true gravity, and walls stand upright.
     */
    fun ways(eye: Vector3): List<Vector3> {
        val all = rays(eye).map { it.second }
        val faces = all.map { seed ->
            var d = seed
            repeat(4) { d = all.filter { Vector3.dot(it, d) > ROUGH }.fold(Vector3.ZERO) { sum, n -> sum + n }.normalize() }
            d = if (d.y > 0.95f) Vector3(0f, 1f, 0f) else if (d.y < -0.95f) Vector3(0f, -1f, 0f) else if (abs(d.y) < 0.2f) Vector3(d.x, 0f, d.z).normalize() else d
            d to all.count { Vector3.dot(it, d) > ROUGH }
        }.filter { it.second >= 4 }.sortedByDescending { it.second }
        val out = ArrayList<Vector3>()
        // The floor is always one of them, however much furniture hides it. Every puzzle starts from it.
        val floor = Vector3(0f, -1f, 0f)
        if (faces.none { it.first.y < -0.95f } && room.cast(eye, floor) != null) out.add(floor)
        for ((d, _) in faces) if (out.none { Vector3.dot(it, d) > 0.9f }) out.add(d)
        return out.take(8)
    }

    /** Where a marble at [p] comes to rest, or null if it would clip an edge or land on a slope. */
    fun fall(p: Vector3, d: Vector3): Vector3? {
        val hit = room.cast(p, d) ?: return null
        // One rough triangle may lean. Whether the place is flat is settled by the patch around it, below.
        if (abs(Vector3.dot(hit.normal.normalize(), d)) < ROUGH) return null
        // Push a whole ball along the path: thin things like leaves slip between rays.
        val ball = room.sweep(p, d) ?: return null
        if (abs(ball - (hit.distance - PROBE)) > 0.013f) return null
        val side = (if (abs(d.y) < 0.9f) Vector3(0f, 1f, 0f) else Vector3(1f, 0f, 0f)).let { Vector3.cross(it, d).normalize() }
        val other = Vector3.cross(d, side)
        for (o in listOf(side, side * -1f, other, other * -1f)) {
            // It needs a flat patch to stop on, not the rim of a picture frame. Walls beside it are fine.
            val land = hit.position - d * HERO
            val beside = room.cast(land, o)?.distance ?: 9f
            if (beside > patch) {
                val wide = room.cast(land + o * patch, d) ?: return null
                if (abs(wide.distance - HERO) > 0.015f) return null
            }
        }
        return hit.position - d * HERO
    }

    /** [p] eased off every flat face it touches, so the path the search checks is the one the marble takes. */
    fun loose(p: Vector3, ways: List<Vector3>, off: Float = this.off): Vector3 {
        var at = p
        for (w in ways) {
            val tight = HERO + off - (room.cast(p, w, 0.2f)?.distance ?: continue)
            if (tight > 0f) at -= w * minOf(tight, 2f * off)
        }
        return at
    }

    private fun seen(eye: Vector3, p: Vector3): Boolean {
        val to = p - eye
        val hit = room.cast(eye, to.normalize()) ?: return true
        return hit.distance > to.length() - 0.12f
    }

    /** The ways the search may turn the room. Null means any of them. */
    var moves: List<Vector3>? = null

    /**
     * For each way to fall, the spots in view that turn the room that way when pinched.
     * A spot counts only when the spots all around it turn the room the same way, so a gaze a few degrees off still works.
     */
    fun open(eye: Vector3, ahead: Vector3, ways: List<Vector3>): Map<Vector3, List<Vector3>> {
        val right = Vector3.cross(ahead, Vector3(0f, 1f, 0f)).normalize()
        val up = Vector3.cross(right, ahead)
        val n = 21
        val at = arrayOfNulls<Vector3>(n * n)
        val way = IntArray(n * n) { -1 }
        val near = IntArray(n * n) { -1 }
        for (j in 0 until n) for (i in 0 until n) {
            val d = (ahead + right * ((i - n / 2) * 0.072f) + up * ((j - n / 2) * 0.072f)).normalize()
            val hit = room.cast(eye, d) ?: continue
            val into = hit.normal.normalize().let { if (Vector3.dot(it, d) > 0f) it else it * -1f }
            at[j * n + i] = hit.position
            way[j * n + i] = ways.indexOfFirst { Vector3.dot(it, into) > 0.97f }
            near[j * n + i] = ways.indices.maxByOrNull { Vector3.dot(ways[it], into) }?.takeIf { Vector3.dot(ways[it], into) > 0.8f } ?: -1
        }
        fun agree(way: IntArray): HashMap<Vector3, ArrayList<Vector3>> {
            val out = HashMap<Vector3, ArrayList<Vector3>>()
            for (j in 1 until n - 1) for (i in 1 until n - 1) {
                val w = way[j * n + i]
                if (w < 0) continue
                if ((-1..1).any { b -> (-1..1).any { a -> way[(j + b) * n + i + a] != w } }) continue
                out.getOrPut(ways[w]) { ArrayList() }.add(at[j * n + i]!!)
            }
            return out
        }
        // Flat spots first. On a rough scan a face may have none, and then a spot counts when a pinch there is read as that face.
        val out = agree(way)
        for ((w, spots) in agree(near)) if ((out[w]?.size ?: 0) < 3) out[w] = spots
        return out
    }

    /** The spot to look at for one fall: near where the marble will land, and not behind anything in [keep] or the words. */
    fun look(eye: Vector3, spots: List<Vector3>, leg: Leg, keep: List<Vector3>, words: Vector3): Vector3? {
        val goal = leg.to + leg.down * HERO
        val free = spots.filter { s ->
            val d = (s - eye).normalize()
            Vector3.dot(d, words) < 0.955f && keep.none { c ->
                val t = Vector3.dot(c - eye, d)
                t > 0f && (eye + d * t - c).length() < 0.22f
            }
        }
        val near = free.ifEmpty { spots }.sortedBy { (it - goal).length() }
        return near.firstOrNull { solid(eye, it, leg.down) } ?: near.firstOrNull()
    }

    /** True when a ring of close rays around [spot] all meet the same face. A leaf or a lamp cord in front of a wall fails this. */
    private fun solid(eye: Vector3, spot: Vector3, down: Vector3): Boolean {
        val d = (spot - eye).normalize()
        val right = Vector3.cross(d, Vector3(0f, 1f, 0f)).normalize()
        val up = Vector3.cross(right, d)
        val far = (spot - eye).length()
        for (r in listOf(0.012f, 0.024f, 0.036f, 0.05f)) for (k in 0 until 8) {
            val a = k * 0.785f + r * 20f
            val ray = (d + right * (r * kotlin.math.cos(a)) + up * (r * kotlin.math.sin(a))).normalize()
            val hit = room.cast(eye, ray) ?: return false
            val into = hit.normal.normalize().let { if (Vector3.dot(it, ray) > 0f) it else it * -1f }
            if (Vector3.dot(into, down) < 0.97f || abs(hit.distance - far) > 0.25f + far * 0.1f) return false
        }
        return true
    }

    private class Spot(val at: Vector3, val down: Vector3, val path: List<Leg>)

    /**
     * The rule as first written, kept to measure against: only a cup, on the farthest surface from the player that the
     * marble can reach in one or two turns. No ring, no minimum number of turns, nothing about furniture.
     */
    fun farthest(eye: Vector3, ahead: Vector3, down: Vector3, ways: List<Vector3>): Puzzle? {
        moves = null
        patch = PATCH
        off = OFF_WALL
        for (let in starts(eye, ahead, down)) {
            val from = fall(let, down) ?: continue
            val all = (1..2).flatMap { reach(from, down, eye, ways, it, 13f) }.filter { seen(eye, it.at) }
            return Puzzle(all.maxByOrNull { (it.at - eye).length() }?.path ?: continue, emptyList(), down)
        }
        return null
    }

    /** True when the obvious move wins: one pinch, straight at the surface the cup is on. Counts the cup's pull and any ring on the way. */
    fun obvious(p: Puzzle, ways: List<Vector3>): Boolean {
        val d = p.cup.down
        if (Vector3.dot(d, p.startDown) > 0.98f) return false
        val from = loose(p.start, ways, p.off)
        val to = from + d * (room.sweep(from, d) ?: return false)
        return (to - p.cup.to).length() < CATCH && p.rings.all { r ->
            val at = (r.from + r.to) * 0.5f
            val t = Vector3.dot(at - from, d).coerceIn(0f, (to - from).length())
            (from + d * t - at).length() < RING
        }
    }

    /**
     * Where a marble let go at [from] may stop: where a whole ball first touches something and, when its middle is clear of
     * that edge, where it gets to if it slips past. Real marbles do both. The farthest is last.
     */
    fun ends(from: Vector3, d: Vector3): List<Vector3> {
        val ball = room.sweep(from, d) ?: 0f
        val middle = (room.cast(from, d)?.distance ?: 0f) - HERO
        return listOf(from + d * ball) + if (middle > ball + 0.03f) listOf(from + d * middle) else emptyList()
    }

    /**
     * How often a player who plans nothing wins [p] before the turns run out. It pinches the face that carries the marble
     * through a ring it still needs; if none does, the face the cup is on; if the marble is on that one, any other in [faces].
     */
    fun luck(p: Puzzle, ways: List<Vector3>, faces: List<Vector3>): Float {
        val hoops = p.rings.map { (it.from + it.to) * 0.5f }
        val all = (1 shl hoops.size) - 1
        val known = HashMap<String, Float>()
        fun go(at: Vector3, down: Vector3, got: Int, left: Int): Float {
            if (left == 0) return 0f
            return known.getOrPut("${at.s()}${down.s()}$got $left") {
                val from = loose(at, ways, p.off)
                val can = faces.filter { Vector3.dot(it, down) < 0.95f }
                val ends = can.map { ends(from, it) }
                val gets = ends.map { e -> hoops.indices.filter { got shr it and 1 == 0 && near(from, e.last(), hoops[it]) < RING }.sumOf { 1 shl it } }
                val most = can.indices.maxByOrNull { gets[it].countOneBits() } ?: return@getOrPut 0f
                val cup = can.indexOfFirst { Vector3.dot(it, p.cup.down) > 0.95f }
                val moves = if (gets[most] != 0) listOf(most) else if (cup >= 0) listOf(cup) else can.indices.toList()
                moves.map { i ->
                    // Where the marble may stop or may slip past, take the one that is luckier for the player.
                    ends[i].maxOf { end ->
                        val now = got or hoops.indices.filter { near(from, end, hoops[it]) < RING }.sumOf { 1 shl it }
                        if (now == all && i == cup && (end - p.cup.to).length() < CATCH) 1f else go(end, can[i], now, left - 1)
                    }
                }.average().toFloat()
            }
        }
        return go(p.start, p.startDown, 0, p.flips)
    }

    /** The puzzle [find] liked best among those it had to turn down because no planning wins them too often. */
    var spare: Pair<Vector3, Puzzle>? = null
    /** How often no planning wins [spare]. */
    var least = 1f

    /** Every place the marble can reach in exactly [turns] falls, and in no fewer square ones. */
    private fun reach(from: Vector3, down: Vector3, eye: Vector3, ways: List<Vector3>, turns: Int, far: Float): List<Spot> {
        val reached = arrayListOf(from)
        var edge = listOf(Spot(from, down, emptyList()))
        repeat(turns) {
            val next = ArrayList<Spot>()
            for (s in edge) {
              val off = loose(s.at, ways)
              for (d in moves ?: ways) {
                if (Vector3.dot(d, s.down) > 0.95f) continue
                val to = fall(off, d) ?: continue
                if ((to - s.at).length() < 0.7f || (to - eye).length() > far || (to - eye).length() < 0.6f) continue
                if (reached.any { (it - to).length() < 0.25f }) continue
                reached.add(to)
                next.add(Spot(to, d, s.path + Leg(s.at, to, d)))
              }
            }
            edge = next
        }
        return edge
    }

    /** Every fall the search tries from one place, and whether the marble would land cleanly. For the x-ray view. */
    fun falls(from: Vector3, down: Vector3, ways: List<Vector3>, turns: Int = 2): List<Pair<Leg, Boolean>> {
        val out = ArrayList<Pair<Leg, Boolean>>()
        var edge = listOf(from to down)
        repeat(turns) {
            val next = ArrayList<Pair<Vector3, Vector3>>()
            for ((p, was) in edge) for (d in ways) {
                if (abs(Vector3.dot(d, was)) > 0.95f) continue
                val up = loose(p, ways)
                val to = fall(up, d)
                val end = to ?: up + d * ((room.sweep(up, d) ?: continue))
                if ((end - p).length() < 0.4f) continue
                out.add(Leg(p, end, d) to (to != null))
                if (to != null) next.add(to to d)
            }
            edge = next
        }
        return out
    }

    /** For the log when a room gives nothing: what the falls look like from here. */
    fun why(eye: Vector3, ahead: Vector3, down: Vector3, ways: List<Vector3>): String {
        val s = starts(eye, ahead, down)
        val far = ways.joinToString { "%.1f".format(room.cast(eye, it)?.distance ?: -1f) }
        val from = s.firstOrNull()?.let { fall(it, down) } ?: return "0 starts, walls at $far, floor below start ${room.cast(eye + ahead * 2f, down)?.let { it.distance to it.normal.s() }}"
        return "${s.size} starts, walls at $far, first ${from.s()} falls " + ways.joinToString { w ->
            val ray = room.cast(from, w)
            "${w.s()} ray ${ray?.distance} normal ${ray?.normal?.s()} ball ${room.sweep(from - down * OFF_WALL, w)} lands ${fall(from - down * OFF_WALL, w)?.s()}"
        }
    }

    /** Places in front of the player where a marble can be let go and lands cleanly. */
    fun starts(eye: Vector3, ahead: Vector3, down: Vector3): List<Vector3> {
        val f = Vector3(ahead.x, 0f, ahead.z).normalize()
        val side = Vector3(-f.z, 0f, f.x)
        val out = ArrayList<Vector3>()
        for (far in listOf(1.3f, 1.7f, 2.1f, 2.5f, 2.9f, 3.3f, 3.7f)) for (x in listOf(-0.55f, -0.4f, -0.25f, -0.1f, 0f, 0.1f, 0.25f, 0.4f, 0.55f)) {
            // Never quite the same place twice, so every try asks about a new bit of the room.
            val away = far + (seed.nextFloat() - 0.5f) * 0.36f
            val p = eye + f * away + side * ((x + (seed.nextFloat() - 0.5f) * 0.13f) * away) - Vector3(0f, 0.1f, 0f)
            if (seen(eye, p) && fall(p, down) != null) out.add(p)
        }
        return out.shuffled(seed).take(48)
    }

    /** Within about 40 degrees of where the player is facing, or 33 when asked to be [strict]. */
    private fun framed(eye: Vector3, ahead: Vector3, p: Vector3, strict: Boolean = false) = Vector3.dot((p - eye).normalize(), ahead) > if (strict) 0.84f else 0.77f

    /** 1 inside the middle of the view, falling to 0 at its edge. */
    private fun shown(eye: Vector3, ahead: Vector3, p: Vector3): Float =
        ((Vector3.dot((p - eye).normalize(), ahead) - 0.80f) / 0.14f).coerceIn(0f, 1f)

    /** The best puzzle over many starting places: exact number of turns, everything where it can be seen. */
    suspend fun find(eye: Vector3, ahead: Vector3, down: Vector3, ways: List<Vector3>, turns: Int, rings: Int, avoid: List<Leg>, far: Float, inView: Int, fresh: Boolean, hard: List<Vector3>? = null, last: List<Vector3> = emptyList()): Pair<Vector3, Puzzle>? {
        var best: Pair<Vector3, Puzzle>? = null
        var top = -99f
        least = 1f
        spare = null
        val words = (Vector3(ahead.x, 0f, ahead.z).normalize() * 1.5f - Vector3(0f, WORDS_LOW, 0f)).normalize()
        for (let in starts(eye, ahead, down)) {
            yield()
            val from = fall(let, down)?.takeIf(::holds) ?: continue
            for (s in reach(from, down, eye, ways, turns, far)) {
                if (!s.path.all { holds(it.to) }) continue
                if (!seen(eye, s.at)) continue
                if (fresh && avoid.take(2).any { (it.to - s.at).length() < 0.8f && (it.from - from).length() < 0.6f && Vector3.dot(it.down, s.path.first().down) > 0.95f }) continue
                if (inView >= 1 && !framed(eye, ahead, s.at) || inView >= 2 && !framed(eye, ahead, from)) continue
                if (inView >= 3 && !(framed(eye, ahead, s.at, true) && framed(eye, ahead, from, true))) continue
                // In a lesson the rings mark the way. In a puzzle to work out the first fall has none, so the first turn has to be found.
                val hoops = (if (hard != null && turns > 1) s.path.drop(1) else s.path.dropLast(1)).filter { seen(eye, (it.from + it.to) * 0.5f) }.takeLast(rings)
                var score = 4f * shown(eye, ahead, s.at) + 2f * shown(eye, ahead, from) + seed.nextFloat() * 0.5f
                for (h in hoops) score += shown(eye, ahead, (h.from + h.to) * 0.5f) * 1.5f
                score += hoops.size
                // Best of all: the obvious move, straight at the cup's own wall, runs into the furniture.
                if (turns > 1) room.cast(loose(from, ways), s.down)?.let { hit ->
                    if (Vector3.dot(s.at - hit.position, s.down) > 0.5f && room.furniture(from, s.down) != null) score += 3f
                }
                // Nothing that matters may hide behind the words.
                for (p in listOf(s.at, from)) if (Vector3.dot((p - eye).normalize(), words) > 0.955f) score -= 6f
                // The very first fall should be the grandest: long, and right in front of the player.
                if (avoid.isEmpty()) score += 1.2f * minOf(3f, (s.at - from).length()) + 14f * (Vector3.dot((s.at - eye).normalize(), ahead) + Vector3.dot((from - eye).normalize(), ahead) - 1.8f)
                // Not the same puzzle again: a new cup matters most, then a new start, then a new first move.
                for ((n, old) in avoid.withIndex()) {
                    val fresh = 1f - n * 0.2f
                    if ((old.to - s.at).length() < 0.8f) score -= 2.6f * fresh
                    if ((old.from - from).length() < 0.6f) score -= 1.2f * fresh
                    if (Vector3.dot(old.down, s.path.first().down) > 0.95f) score -= 0.8f * fresh
                }
                // The answer that won the last puzzle should not win this one.
                if (s.path.size == last.size && s.path.indices.all { Vector3.dot(s.path[it].down, last[it]) > 0.95f }) score -= 6f
                if (score > top) {
                    val p = Puzzle(s.path, hoops, down, off, hard != null)
                    if (hard != null && turns > 1) {
                        val luck = if (hoops.isEmpty()) 1f else luck(p, ways, hard)
                        if (spare == null || luck < least) {
                            least = luck
                            spare = let to p
                        }
                        if (luck > LUCK) continue
                    }
                    top = score
                    best = let to p
                }
            }
        }
        return best
    }
}
