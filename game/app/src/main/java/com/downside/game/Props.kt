package com.downside.game

import com.pico.spatial.core.ecs.BoundingBox
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.AssetBundle
import com.pico.spatial.core.ecs.resource.MeshModel
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.PhysicallyBasedMaterial
import com.pico.spatial.core.ecs.resource.ShaderGraphMaterial
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Color3
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** The rotation that takes straight up to [to]. */
fun upTo(to: Vector3): Quat {
    val t = to.normalize()
    if (t.y < -0.9999f) return Quat(1f, 0f, 0f, 0f)
    val w = 1f + t.y
    val n = sqrt(t.z * t.z + t.x * t.x + w * w)
    return Quat(t.z / n, 0f, -t.x / n, w / n)
}

fun Entity.put(at: Vector3? = null, turn: Quat? = null, scale: Float? = null): Entity {
    components[TransformComponent::class.java]!!.let { c ->
        at?.let { c.position = it }
        turn?.let { c.quaternion = it }
        scale?.let { c.scaleVector = Vector3(it, it, it) }
    }
    return this
}

/** The edges of a scanned piece as thin ribbons, a little off the surface. */
fun edges(v: List<Vector3>, idx: List<Int>, wide: Float = 0.0035f): MeshResource {
    val p = ArrayList<Vector3>()
    val n = ArrayList<Vector3>()
    val out = ArrayList<Int>()
    val done = HashSet<Pair<Int, Int>>()
    for (t in idx.indices step 3) {
        val c = listOf(idx[t], idx[t + 1], idx[t + 2])
        val up = Vector3.cross(v[c[1]] - v[c[0]], v[c[2]] - v[c[0]]).let { if (it.length() < 1e-8f) null else it.normalize() } ?: continue
        for (k in 0..2) {
            val a = c[k]
            val b = c[(k + 1) % 3]
            if (!done.add(minOf(a, b) to maxOf(a, b))) continue
            val along = v[b] - v[a]
            if (along.length() < 1e-5f) continue
            val side = Vector3.cross(up, along).normalize() * (wide / 2f)
            val i = p.size
            for (q in listOf(v[a] - side, v[a] + side, v[b] + side, v[b] - side)) { p.add(q + up * 0.004f); n.add(up) }
            out.addAll(listOf(i, i + 2, i + 1, i, i + 3, i + 2, i, i + 1, i + 2, i, i + 2, i + 3))
        }
    }
    val low = Vector3(v.minOf { it.x }, v.minOf { it.y }, v.minOf { it.z })
    val high = Vector3(v.maxOf { it.x }, v.maxOf { it.y }, v.maxOf { it.z })
    return MeshResource.createWithMeshModel(MeshModel(p, out, n), BoundingBox((low + high) * 0.5f, (high - low) * 0.5f + Vector3(0.01f, 0.01f, 0.01f)), "edges")
}

/** Turn a profile of (radius, height) points around the vertical, the way a lathe would. */
fun lathe(profile: List<Pair<Float, Float>>, steps: Int = 56): MeshResource {
    val p = ArrayList<Vector3>()
    val n = ArrayList<Vector3>()
    val idx = ArrayList<Int>()
    for ((i, q) in profile.withIndex()) {
        val a = profile[maxOf(0, i - 1)]
        val b = profile[minOf(profile.size - 1, i + 1)]
        val dr = b.first - a.first
        val dh = b.second - a.second
        val l = sqrt(dr * dr + dh * dh)
        for (k in 0..steps) {
            val t = 2.0 * PI * k / steps
            val c = cos(t).toFloat()
            val s = sin(t).toFloat()
            p.add(Vector3(q.first * c, q.second, q.first * s))
            n.add(Vector3(dh / l * c, -dr / l, dh / l * s))
        }
    }
    val w = steps + 1
    for (i in 0 until profile.size - 1) for (k in 0 until steps) {
        val a = i * w + k
        idx.addAll(listOf(a, a + w, a + 1, a + 1, a + w, a + w + 1))
    }
    val r = profile.maxOf { it.first }
    val h = profile.maxOf { it.second }
    return MeshResource.createWithMeshModel(
        MeshModel(p, idx, n), BoundingBox(Vector3(0f, h / 2, 0f), Vector3(r, h / 2 + 0.01f, r)), "lathe")
}

class Looks(private val bundle: AssetBundle) {
    fun load(name: String) = ShaderGraphMaterial.loadFromAssetBundle(bundle, "Looks/Root/$name")

    /** For looks used by more than one thing over time. Otherwise destroying the first one frees it. */
    fun shared(name: String) = load(name).apply { toGlobal() }

    fun halo(tint: Color3, power: Float) = load("Halo").apply { setParameter("Tint", tint); setParameter("Power", power) }

    fun glass(glass: Color3, ribbon: Color3, r: Float) =
        shared("Marble").apply { setParameter("Glass", glass); setParameter("Ribbon", ribbon); setParameter("Radius", r) }

    /** The five in the tin: amber, cobalt, oxblood, jade, milk. */
    fun tin(r: Float) =
        listOf(
            glass(Color3(0.55f, 0.16f, 0.02f), Color3(1f, 0.62f, 0.16f), r),
            glass(Color3(0.02f, 0.07f, 0.34f), Color3(0.45f, 0.72f, 1f), r),
            glass(Color3(0.30f, 0.015f, 0.02f), Color3(1f, 0.30f, 0.20f), r),
            glass(Color3(0.02f, 0.22f, 0.12f), Color3(0.62f, 0.95f, 0.55f), r),
            glass(Color3(0.55f, 0.53f, 0.48f), Color3(1f, 0.97f, 0.90f), r)
        ).onEach { it.setParameter("Glow", 1.5f) }

    /** The light each of those five gives off. */
    fun glows() =
        listOf(Color3(1f, 0.50f, 0.12f), Color3(0.22f, 0.48f, 1f), Color3(1f, 0.20f, 0.12f), Color3(0.25f, 0.95f, 0.45f), Color3(0.95f, 0.88f, 0.75f))
            .map { halo(it, 0.62f).apply { toGlobal() } }

    val brass =
        PhysicallyBasedMaterial.create().apply {
            setBaseColor(Color4(0.90f, 0.58f, 0.22f, 1f))
            setMetallic(1f)
            setRoughness(0.24f)
            setEmissiveColor(Color4(0.10f, 0.045f, 0.01f, 1f))
        }
}

/** Widest part of the cup in the room, with a little air around it. */
const val CUP_R = 0.071f * HERO / 0.03f + 0.012f

/** A small turned brass cup with a light in it. */
class Cup(looks: Looks) {
    private val brass = looks.brass
    private val light = looks.halo(Color3(1f, 0.56f, 0.18f), 0.4f)
    private val well = UnlitMaterial.create().apply { setBaseColor(Color4(1f, 0.55f, 0.18f, 1f)) }
    private val glow = ModelEntity(MeshResource.createSphere(0.17f), light).put(Vector3(0f, 0.03f, 0f))
    val root =
        Entity().apply {
            setName("Cup")
            addChild(
                ModelEntity(
                    lathe(
                        listOf(
                            0.050f to 0f, 0.054f to 0.004f, 0.050f to 0.010f, 0.056f to 0.022f, 0.064f to 0.036f, 0.068f to 0.050f,
                            0.071f to 0.054f, 0.068f to 0.058f, 0.063f to 0.054f, 0.058f to 0.038f, 0.048f to 0.018f, 0.030f to 0.007f, 0.001f to 0.004f)),
                    brass)
            )
            addChild(ModelEntity(lathe(listOf(0.047f to 0.0165f, 0.0005f to 0.0170f)), well))
            addChild(glow)
        }
    /** Below about 0.2 the cup reads as switched off. */
    var warmth = 0.35f
    private var now = 0f

    fun tick(dt: Float) {
        now += (warmth - now) * minOf(1f, dt * 5f)
        light.setParameter("Power", now)
        val lit = (now / 0.5f).coerceIn(0.10f, 1f)
        well.setBaseColor(Color4(lit, 0.55f * lit, 0.18f * lit, 1f))
        // Unlit, the brass goes dull as well. Bright brass with a dark inside still looked switched on.
        val shine = (now / 0.4f).coerceIn(0.16f, 1f)
        brass.setBaseColor(Color4(0.90f * shine, 0.58f * shine, 0.22f * shine, 1f))
        brass.setRoughness(0.62f - 0.38f * shine)
        brass.setEmissiveColor(Color4(0.10f * shine, 0.045f * shine, 0.01f * shine, 1f))
        glow.put(scale = 0.75f + now * 0.8f)
    }
}

const val RING = 0.30f

/** A round bar bent into a circle. */
private fun hoopMesh(bar: Float = 0.007f): MeshResource =
    lathe((0..14).map { val a = 2.0 * PI * it / 14; (RING + bar * cos(a).toFloat()) to (bar * sin(a).toFloat()) })

/** A thin hoop the marble has to fall through. */
class Ring(looks: Looks, val at: Vector3, along: Vector3, private val parent: Entity) {
    private val line = UnlitMaterial.create().apply { setBaseColor(Color4(1f, 0.88f, 0.66f, 1f)) }
    private val light = looks.halo(Color3(1f, 0.70f, 0.36f), 0.5f)
    private val hoop = ModelEntity(hoopMesh(), line)
    private val glow = ModelEntity(MeshResource.createSphere(RING * 1.4f), light)
    val root = Entity().apply { setName("Ring"); addChild(hoop); addChild(glow) }
    var taken = false
        private set

    private var age = 0f
    private var gone = 0f
    private var flare = 0f

    /** Look at me: for when the marble reached the cup without coming through here. */
    fun call() {
        flare = 1f
    }

    init {
        root.put(at, upTo(along), 0.01f)
        parent.addChild(root)
    }

    fun take() {
        taken = true
    }

    fun tick(dt: Float) {
        age += dt
        if (!taken) {
            val s = minOf(1f, age * 2.5f)
            flare = maxOf(0f, flare - dt * 0.5f)
            val beat = 0.5f + 0.5f * sin(age * 3.4f)
            root.put(scale = s * s * (3f - 2f * s) * (1f + 0.22f * flare * beat))
            light.setParameter("Power", 0.45f + 0.35f * beat + 1.2f * flare)
        } else if (gone < 1f) {
            gone = minOf(1f, gone + dt * 2.2f)
            root.put(scale = 1f + gone * 1.4f)
            light.setParameter("Power", (1f - gone) * 1.1f)
            hoop.put(scale = maxOf(0.001f, 1f - gone * gone))
            if (gone >= 1f) root.enabled = false
        }
    }

    fun remove() = root.destroy()
}

/** While something is new: small lights running along the next fall, to show what is wanted. */
class Hint(looks: Looks, parent: Entity) {
    private val look = looks.halo(Color3(1f, 0.72f, 0.36f), 0.9f)
    private val mesh = MeshResource.createSphere(0.045f)
    private val dots = List(12) { ModelEntity(mesh, look).put(Vector3(0f, -50f, 0f)).also(parent::addChild) }
    private var clock = 0f

    fun tick(dt: Float, from: Vector3?, to: Vector3) {
        clock += dt * 0.45f
        dots.forEachIndexed { i, d ->
            if (from == null) d.put(Vector3(0f, -50f, 0f))
            else {
                val t = (clock + i / dots.size.toFloat()) % 1f
                d.put(from + (to - from) * t, scale = 0.35f + 0.65f * sin(t * PI.toFloat()))
            }
        }
    }
}

/** Where to look and pinch: a small light on the face that should become the floor. */
class Mark(looks: Looks, parent: Entity) {
    private val dot = ModelEntity(MeshResource.createSphere(0.055f), looks.halo(Color3(1f, 0.66f, 0.22f), 1.8f)).put(Vector3(0f, -50f, 0f)).also(parent::addChild)
    private var clock = 0f

    fun tick(dt: Float, at: Vector3?, eye: Vector3, big: Boolean) {
        clock += dt
        if (at == null) dot.put(Vector3(0f, -50f, 0f))
        // The same size in the eye at any distance: a far wall would shrink it to a speck. Amber, so it shows on a white wall.
        else dot.put(at + (eye - at).normalize() * 0.04f, scale = (if (big) 1f else 0.8f) * maxOf(1f, (eye - at).length() / 2.6f) * (1f + 0.3f * sin(clock * 4f)))
    }
}

/** The pinch made visible: a thread of light from the player to the surface. It holds for a breath, then lets go. */
class Thread(looks: Looks, parent: Entity) {
    private val look = looks.halo(Color3(1f, 0.78f, 0.45f), 0f)
    private val line = ModelEntity(lathe(listOf(0.35f to 0f, 1f to 0.5f, 1f to 0.96f, 0.05f to 1f), 10), look).put(Vector3(0f, -50f, 0f)).also(parent::addChild)
    private val head = ModelEntity(MeshResource.createSphere(0.11f), look).put(Vector3(0f, -50f, 0f)).also(parent::addChild)
    private var from = Vector3.ZERO
    private var to = Vector3.ZERO
    private var age = 9f

    fun pull(from: Vector3, to: Vector3) {
        this.from = from
        this.to = to
        age = 0f
    }

    fun tick(dt: Float) {
        if (age > 1f) return
        age += dt
        // A short streak that flies to the surface and lands there, with its light at the front.
        val out = minOf(1f, age / 0.30f)
        val gone = ((age - 0.16f) / 0.22f).coerceIn(0f, 1f)
        val a = from + (to - from) * (0.12f + 0.88f * gone)
        val b = from + (to - from) * (0.12f + 0.88f * out)
        val fade = ((0.95f - age) / 0.6f).coerceIn(0f, 1f)
        head.put(if (fade > 0f) b else Vector3(0f, -50f, 0f), scale = if (out < 1f) 0.6f else 0.6f + 1.6f * (1f - fade))
        look.setParameter("Power", 2.2f * fade)
        val along = b - a
        if (gone >= 1f || along.length() < 0.02f) { line.put(Vector3(0f, -50f, 0f)); return }
        line.put(a, upTo(along.normalize()))
        val w = 0.006f + 0.006f * (1f - out)
        line.components[TransformComponent::class.java]!!.scaleVector = Vector3(w, along.length(), w)
    }
}

/** Short-lived sparks that fall whichever way is down. */
class Sparks(looks: Looks, parent: Entity) {
    private class Spark(val body: Entity) { var at = Vector3.ZERO; var v = Vector3.ZERO; var left = 0f; var life = 1f }

    private val look = looks.halo(Color3(1f, 0.66f, 0.26f), 1.6f)
    private val mesh = MeshResource.createSphere(0.020f)
    private val all = List(72) { Spark(ModelEntity(mesh, look).put(Vector3(0f, -50f, 0f)).also(parent::addChild)) }
    private var turn = 0

    /** [n] sparks from [at], thrown along [way] and spread around it. */
    fun burst(at: Vector3, way: Vector3, n: Int, speed: Float, life: Float) {
        repeat(n) {
            val s = all[turn++ % all.size]
            s.at = at
            s.v = way * (speed * (0.4f + 0.8f * Math.random().toFloat())) + Vector3(any(), any(), any()) * (speed * 0.75f)
            s.life = life * (0.5f + 0.5f * Math.random().toFloat())
            s.left = s.life
        }
    }

    fun tick(dt: Float, down: Vector3) {
        for (s in all) if (s.left > 0f) {
            s.left -= dt
            s.v = s.v * (1f - 0.9f * dt) + down * (1.62f * dt)
            s.at = s.at + s.v * dt
            if (s.left <= 0f) s.body.put(Vector3(0f, -50f, 0f)) else s.body.put(s.at, scale = 0.25f + 0.9f * s.left / s.life)
        }
    }

    private fun any() = (Math.random().toFloat() - 0.5f) * 2f
}

/** Fine dust that always drifts the way down points, so the pull can be seen before anything falls. */
class Dust(looks: Looks, parent: Entity) {
    private val look = looks.halo(Color3(1f, 0.80f, 0.55f), 0.75f)
    private val mesh = lathe(listOf(0.0004f to -0.075f, 0.0030f to -0.045f, 0.0042f to 0f, 0.0030f to 0.045f, 0.0004f to 0.075f), 8)
    private val at = Array(COUNT) { Vector3(spread(), spread(), spread()) }
    private val motes = List(COUNT) { ModelEntity(mesh, look).put(Vector3(0f, -50f, 0f)).also(parent::addChild) }
    private var drift = Vector3.ZERO

    private var power = 0.75f

    /** Loud while the room is turning, then it steps back. */
    fun tick(dt: Float, middle: Vector3, down: Vector3, on: Boolean, loud: Float) {
        power += ((0.16f + 0.62f * loud) - power) * minOf(1f, dt * 2f)
        look.setParameter("Power", power)
        drift = drift + ((if (on) down * 0.55f else Vector3.ZERO) - drift) * minOf(1f, dt * 2.5f)
        val turn = upTo(down * -1f)
        motes.forEachIndexed { i, m ->
            // Each has its own pace. One that leaves the box comes back in on the other side.
            val p = at[i] + drift * (dt * (0.6f + 0.8f * i / COUNT))
            at[i] = Vector3(wrap(p.x - middle.x) + middle.x, wrap(p.y - middle.y) + middle.y, wrap(p.z - middle.z) + middle.z)
            m.put(if (drift.length() < 0.01f && !on) Vector3(0f, -50f, 0f) else at[i], turn)
        }
    }

    private fun spread() = (Math.random().toFloat() - 0.5f) * 2f * HALF
    private fun wrap(v: Float) = v - 2f * HALF * kotlin.math.floor((v + HALF) / (2f * HALF))

    private companion object {
        const val COUNT = 80
        const val HALF = 1.7f
    }
}

/** Light left behind by a falling marble. */
class Trail(looks: Looks, parent: Entity) {
    private val look = looks.halo(Color3(1f, 0.52f, 0.14f), 0.85f)
    private val mesh = MeshResource.createSphere(0.10f)
    private val beads = List(40) { ModelEntity(mesh, look).put(Vector3(0f, -50f, 0f)).also(parent::addChild) }
    private val path = ArrayDeque<Vector3>()

    fun clear() = path.clear()

    fun tick(at: Vector3?) {
        if (at != null && path.isEmpty()) path.addFirst(at)
        else if (at != null && (path.first() - at).length() > 0.036f) {
            // A fast marble covers many beads' worth in one frame, so fill the way in.
            val from = path.first()
            val n = minOf(beads.size, ((at - from).length() / 0.036f).toInt())
            for (i in 1..n) path.addFirst(from + (at - from) * (i / n.toFloat()))
        } else if (path.isNotEmpty()) path.removeLast()
        while (path.size > beads.size) path.removeLast()
        beads.forEachIndexed { i, b -> path.getOrNull(i)?.let { b.put(it, scale = 1f - i / 42f) } ?: b.put(Vector3(0f, -50f, 0f)) }
    }
}

/** What the puzzle search sees: rays grouped by the face they hit, or every fall it tried, the bad ones in red, then only the path it kept. */
class XRay(private val parent: Entity) {
    private class Line(val leg: Leg, val kept: Boolean, val body: Entity, val dot: Entity, val at: Float)

    // Global, because destroying an entity otherwise takes its mesh and paint with it.
    private val mesh = lathe(listOf(1f to 0f, 1f to 1f), 8).apply { toGlobal() }
    private val ball = MeshResource.createSphere(0.035f).apply { toGlobal() }
    private val patch = lathe(listOf(0.16f to 0f, 0.16f to 0.012f, 0f to 0.012f), 24).apply { toGlobal() }
    private fun paint(r: Float, g: Float, b: Float) = UnlitMaterial.create().apply { setBaseColor(Color4(r, g, b, 1f)); toGlobal() }
    private val fine = paint(0.93f, 0.88f, 0.80f)
    private val bad = paint(1f, 0.16f, 0.10f)
    private val best = paint(1f, 0.55f, 0.12f)
    private val faces = listOf(best, paint(0.25f, 0.62f, 1f), paint(0.35f, 0.90f, 0.40f), paint(1f, 0.85f, 0.25f), paint(0.85f, 0.45f, 1f), paint(0.3f, 0.9f, 0.9f))
    private val grey = paint(0.45f, 0.43f, 0.40f)
    private val lines = ArrayList<Line>()
    private class Ray(val leg: Leg, val line: Entity, val spot: Entity, val at: Float)

    private val rays = ArrayList<Ray>()
    private val far = Vector3(0f, -50f, 0f)
    private var age = 99f
    val on
        get() = lines.isNotEmpty() || rays.isNotEmpty()

    fun rays(hits: List<Pair<Leg, Int>>) {
        clear()
        val order = hits.sortedBy { it.first.to.x }
        order.forEachIndexed { i, (leg, face) ->
            val look = if (face < 0) grey else faces[face % faces.size]
            rays.add(Ray(leg, ModelEntity(mesh, look).put(far).also(parent::addChild), ModelEntity(patch, look).put(far).also(parent::addChild), i * 4f / order.size))
        }
        age = 0f
    }

    fun show(falls: List<Pair<Leg, Boolean>>, answer: List<Leg>) {
        clear()
        fun add(leg: Leg, look: UnlitMaterial, kept: Boolean, at: Float) {
            lines.add(Line(leg, kept, ModelEntity(mesh, look).put(far).also(parent::addChild), ModelEntity(ball, look).put(far).also(parent::addChild), at))
        }
        falls.forEachIndexed { i, (leg, ok) -> add(leg, if (ok) fine else bad, false, i * 4f / falls.size) }
        answer.forEachIndexed { i, leg -> add(leg, best, true, 7.2f + i * 0.5f) }
        age = 0f
    }

    fun tick(dt: Float) {
        if (lines.isEmpty() && rays.isEmpty()) return
        age += dt
        if (age > 13f) return clear()
        for (r in rays) {
            val shot = ((age - r.at) / 0.3f).coerceIn(0f, 1f)
            val way = r.leg.to - r.leg.from
            r.line.put(if (shot > 0f) r.leg.from else far, upTo(way.normalize()))
            r.line.components[TransformComponent::class.java]!!.scaleVector = Vector3(0.0015f, way.length() * shot, 0.0015f)
            r.spot.put(if (shot >= 1f) r.leg.to else far, upTo(r.leg.down * -1f))
        }
        for (l in lines) {
            val grown = ((age - l.at) / 0.4f).coerceIn(0f, 1f)
            val gone = if (l.kept) 0f else ((age - 7f) / 0.5f).coerceIn(0f, 1f)
            val way = l.leg.to - l.leg.from
            if (grown <= 0f || gone >= 1f) { l.body.put(far); l.dot.put(far); continue }
            val w = (if (l.kept) 0.016f else 0.005f) * (1f - gone)
            l.body.put(l.leg.from, upTo(way.normalize()))
            l.body.components[TransformComponent::class.java]!!.scaleVector = Vector3(w, way.length() * grown, w)
            l.dot.put(if (grown >= 1f) l.leg.to else far, scale = 1f - gone)
        }
    }

    private fun clear() {
        lines.forEach { it.body.destroy(); it.dot.destroy() }
        lines.clear()
        rays.forEach { it.line.destroy(); it.spot.destroy() }
        rays.clear()
    }
}
