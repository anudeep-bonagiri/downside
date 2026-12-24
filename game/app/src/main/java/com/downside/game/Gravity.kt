package com.downside.game

import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.PhysicsWorldComponent
import com.pico.spatial.core.ecs.resource.ShaderGraphMaterial
import com.pico.spatial.core.math.Vector3

/** Slow enough for the eye to follow, about the pull on the Moon. */
const val PULL = 1.62f
private const val BREATH = 0.35f
private const val SWEEP_TIME = 2.3f
private const val TURN_DUSK = 0.68f

/** Which way is down, and the sweep of height lines that shows it changing. */
class Gravity(private val world: Entity, private val room: Room, private val look: ShaderGraphMaterial) {
    var down = Vector3(0f, -1f, 0f)
        private set

    private var next: Vector3? = null
    private var clock = 0f
    private var reach = 10f
    var dusk = 0f
        private set

    var duskGoal = 0f

    /** 1 for people. Tests run faster: pull grows with the square, so the paths keep their shape. */
    var tempo = 1f

    /** Called at the instant the new pull starts. */
    var onLetGo: () -> Unit = {}
    val turning
        get() = next != null

    /** False only during the held breath. */
    val pulling
        get() = next == null || clock >= BREATH

    init {
        world.components.set(PhysicsWorldComponent().apply { gravity = down * PULL })
        look.setParameter("Front", 100f)
        look.setParameter("Dusk", 0f)
        look.setParameter("Ink", 0f)
        look.setParameter("OldInk", 0f)
        look.setParameter("NewInk", 0f)
    }

    /** Heights are measured from the surface that will be the ground, seen from [from]. */
    private fun ground(d: Vector3, from: Vector3): Float {
        val hit = room.cast(from, d) ?: return -Vector3.dot(from, d)
        return -Vector3.dot(hit.position, d)
    }

    fun settle(from: Vector3) {
        val g = ground(down, from)
        for (n in listOf("Old", "New")) {
            look.setParameter("${n}Down", down)
            look.setParameter("${n}Ground", g)
        }
    }

    /** False until the first pinch: the player's own hand draws the lines on the room. */
    var drawn = false
        private set
    private var mark = 0f
    private var origin = Vector3.ZERO

    fun turn(to: Vector3, touch: Vector3, from: Vector3) {
        if (turning) return
        look.setParameter("OldInk", if (drawn) 1f else 0f)
        look.setParameter("NewInk", 1f)
        drawn = true
        mark = 1f
        look.setParameter("OldDown", down)
        look.setParameter("OldGround", ground(down, from))
        look.setParameter("NewDown", to)
        look.setParameter("NewGround", ground(to, from))
        look.setParameter("OldOrigin", origin)
        origin = touch
        look.setParameter("Origin", touch)
        look.setParameter("Front", 0f)
        next = to
        clock = 0f
        reach = (touch - from).length() + 7f
        world.components[PhysicsWorldComponent::class.java]!!.gravity = Vector3.ZERO
    }

    fun tick(dt: Float) {
        // The room dims while it turns, so the height lines speak, then the light comes back.
        val goal = if (turning) maxOf(duskGoal, TURN_DUSK) else duskGoal
        dusk += (goal - dusk) * minOf(1f, dt * (if (turning) 5f else 1.1f))
        look.setParameter("Dusk", dusk)
        look.setParameter("Ink", minOf(1f, dusk * 2f))
        mark = maxOf(0.30f, mark - dt * 0.35f)
        look.setParameter("Mark", if (drawn) mark else 0f)
        val to = next ?: return
        val before = clock
        clock += dt
        if (before < BREATH && clock >= BREATH) {
            down = to
            world.components[PhysicsWorldComponent::class.java]!!.gravity = to * (PULL * tempo * tempo)
            onLetGo()
        }
        val t = clock / SWEEP_TIME
        // A small bloom under the finger during the held breath, then the wave runs.
        val held = minOf(1f, clock / BREATH) * 0.18f
        val run = maxOf(0f, (clock - BREATH) / (SWEEP_TIME - BREATH))
        look.setParameter("Front", held + run * run * (3f - 2f * run) * reach)
        if (t >= 1f) {
            look.setParameter("Front", 100f)
            next = null
        }
    }
}
