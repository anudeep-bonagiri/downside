package com.downside.game

import com.pico.spatial.core.math.Vector3
import kotlin.math.abs
import kotlin.random.Random

/** One straight fall: turn [down], leave [from], come to rest at [to]. */
class Leg(val from: Vector3, val to: Vector3, val down: Vector3)

class Puzzle(val legs: List<Leg>, val rings: List<Leg>, val startDown: Vector3) {
    val start = legs.first().from
    val cup = legs.last()
    val best = legs.size
    val flips = legs.size + 2
}

/**
 * Builds puzzles out of whatever room it is in. From where the marble rests it asks where each
 * possible "down" would drop it, and keeps going until it finds a place that takes exactly the
 * wanted number of turns. So every puzzle can be solved, and its best answer is known.
 */
class Puzzles(private val room: Room) {
    private val seed = Random(System.nanoTime())

    /** The big flat faces of this room, as directions to fall in. */
    fun ways(eye: Vector3): List<Vector3> {
        val votes = ArrayList<Pair<Vector3, Float>>()
        for (yaw in 0 until 360 step 15) for (pitch in listOf(-90, -50, -25, 0, 25, 50, 90)) {
            val a = Math.toRadians(yaw.toDouble())
            val b = Math.toRadians(pitch.toDouble())
            val d = Vector3((Math.cos(b) * Math.sin(a)).toFloat(), Math.sin(b).toFloat(), (-Math.cos(b) * Math.cos(a)).toFloat())
            val hit = room.cast(eye, d) ?: continue
            var n = hit.normal.normalize()
            if (Vector3.dot(n, d) > 0f) n = n * -1f
            val at = votes.indexOfFirst { Vector3.dot(it.first, n * -1f) > 0.985f }
            if (at < 0) votes.add(n * -1f to 1f) else votes[at] = votes[at].first to votes[at].second + 1f
        }
        return votes.filter { it.second >= 4f }.sortedByDescending { it.second }.take(8).map { it.first }
    }

    /** Where a marble at [p] comes to rest, or null if it would clip an edge or land on a slope. */
    fun fall(p: Vector3, d: Vector3): Vector3? {
        val hit = room.cast(p, d) ?: return null
        if (abs(Vector3.dot(hit.normal.normalize(), d)) < 0.985f) return null
        val side = (if (abs(d.y) < 0.9f) Vector3(0f, 1f, 0f) else Vector3(1f, 0f, 0f)).let { Vector3.cross(it, d).normalize() }
        val other = Vector3.cross(d, side)
        for (o in listOf(side, side * -1f, other, other * -1f)) {
            // The marble has width: its edges must have a clear path and the same floor.
            // Just inside its own radius, so a marble resting in a corner does not probe the wall.
            val edge = room.cast(p + o * (HERO * 0.92f), d) ?: return null
            if (abs(edge.distance - hit.distance) > 0.012f) return null
        }
        return hit.position - d * HERO
    }

    private fun seen(eye: Vector3, p: Vector3): Boolean {
        val to = p - eye
        val hit = room.cast(eye, to.normalize()) ?: return true
        return hit.distance > to.length() - 0.12f
    }

    fun make(from: Vector3, down: Vector3, eye: Vector3, ahead: Vector3, ways: List<Vector3>, turns: Int, rings: Int): Puzzle? {
        class Spot(val at: Vector3, val down: Vector3, val path: List<Leg>)
        val reached = arrayListOf(from)
        var edge = listOf(Spot(from, down, emptyList()))
        for (depth in 1..turns) {
            val next = ArrayList<Spot>()
            for (s in edge) for (d in ways) {
                if (Vector3.dot(d, s.down) > 0.95f) continue
                val to = fall(s.at - s.down * 0.004f, d) ?: continue
                if ((to - s.at).length() < 0.7f || (to - eye).length() > 6f) continue
                if (reached.any { (it - to).length() < 0.25f }) continue
                reached.add(to)
                next.add(Spot(to, d, s.path + Leg(s.at, to, d)))
            }
            edge = next
        }
        // Early cups go where the player is already looking. Later ones can be anywhere in sight.
        val pick =
            edge.filter { seen(eye, it.at) && (it.at - eye).length() > 1f }
                .map { it to Vector3.dot((it.at - eye).normalize(), ahead) * (if (turns < 3) 3f else 1f) + seed.nextFloat() }
                .maxByOrNull { it.second }
                ?.first ?: return null
        val legs = pick.path
        return Puzzle(legs, legs.dropLast(1).filter { seen(eye, (it.from + it.to) * 0.5f) }.takeLast(rings), down)
    }
}
