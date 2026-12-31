/*
 * The anchor handling here is adapted from PICO's SpatialMesh sample (MeshScanManager.kt),
 * Copyright 2025 - 2026 PICO, Apache License 2.0. Changed: one shared look, pinch input,
 * collision that follows mesh updates, and ray casts for the puzzle.
 */
package com.downside.game

import com.pico.spatial.core.ecs.ModelComponent
import com.pico.spatial.core.ecs.BoundingBox
import com.pico.spatial.core.ecs.resource.MeshModel
import kotlinx.coroutines.delay
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import android.util.Log
import com.pico.spatial.core.ecs.CollisionComponent
import com.pico.spatial.core.ecs.DrawOrderGroup
import com.pico.spatial.core.ecs.DrawOrderGroupComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.InteractableComponent
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.Material
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.ecs.simulation.CollisionCastHitMode
import com.pico.spatial.core.ecs.simulation.CollisionCastResult
import com.pico.spatial.core.ecs.simulation.CollisionFilter
import com.pico.spatial.core.ecs.simulation.CollisionGroup
import com.pico.spatial.core.lifecycle.Cancellable
import com.pico.spatial.core.math.Transform
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.sense.base.AnchorUpdate
import com.pico.spatial.sense.mesh.MeshAnchor
import com.pico.spatial.sense.mesh.MeshTrackingManager
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

const val MARBLE_GROUP = 2u
const val ROOM_GROUP = 4u

private val FURNITURE = mapOf(
    "BED" to "bed", "TABLE" to "table", "SOFA" to "sofa", "CHAIR" to "chair", "CABINET" to "cabinet", "PLANT" to "plant", "SCREEN" to "screen",
    "LAMP" to "lamp", "CURTAIN" to "curtain", "WALL_ART" to "picture", "REFRIGERATOR" to "fridge", "WASHING_MACHINE" to "washing machine")

/** The real room: one entity per scanned piece, all drawn with the same look and all solid. */
/** The room is drawn first, then the words over it, however near a surface is. */
val ORDER: DrawOrderGroup by lazy { DrawOrderGroup.create() }

class Room(private val look: Material, private val depth: Material, private val light: Material) {
    val root = Entity().apply { setName("Room") }
    private val pieces = HashMap<UUID, Entity>()
    private val loading = HashMap<UUID, Job>()
    private val lights = HashMap<UUID, Entity>()
    private var scope: CoroutineScope? = null

    /** The layer the tin's light falls on. Off costs nothing. */
    var lit = false
        set(on) {
            if (field == on) return
            field = on
            lights.values.forEach { it.enabled = on }
        }

    /** The scan as it came from the headset, and its triangles drawn as lines. Only made when asked for, for the video. */
    private val scans = HashMap<UUID, MeshAnchor>()
    private val wires = ArrayList<Entity>()
    private val wire by lazy { UnlitMaterial.create().apply { setBaseColor(Color4(0.96f, 0.90f, 0.78f, 1f)); toGlobal() } }
    var wired = false
        set(on) {
            field = on
            wires.forEach { runCatching { it.destroy() } }
            wires.clear()
            if (on) for ((id, a) in scans) pieces[id]?.let { piece ->
                wires.add(ModelEntity(edges(a.vertices, a.indices), wire).apply { setName("Wire"); components.set(DrawOrderGroupComponent(ORDER, 3)) }.also(piece::addChild))
            }
        }
    val triangles
        get() = scans.values.sumOf { it.indices.size / 3 }
    private var subscription: Cancellable? = null

    val size
        get() = pieces.size

    fun start() {
        scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
        MeshTrackingManager.start()
        subscription =
            MeshTrackingManager.subscribeAnchorUpdate { update ->
                scope?.launch {
                    val id = update.anchor.anchorUUID
                    when (update.event) {
                        AnchorUpdate.Event.ADDED,
                        AnchorUpdate.Event.UPDATED -> load(id, update.anchor)
                        AnchorUpdate.Event.REMOVED -> {
                            loading.remove(id)?.cancel()
                            Log.i(TAG, "REMOVED $id")
                            pieces.remove(id)?.destroy()
                            scans.remove(id)
                        }
                        else -> {}
                    }
                }
            }
    }

    fun stop() {
        subscription?.cancel()
        scope?.cancel()
        loading.clear()
        pieces.values.forEach { it.destroy() }
        pieces.clear()
        MeshTrackingManager.stop()
    }

    /** The furniture a fall from [p] would run into first, in the player's words, or null if that is a wall or unknown. */
    fun furniture(p: Vector3, dir: Vector3): String? = cast(p, dir)?.let { FURNITURE[name(it.entity)] }

    /** What the headset thinks a scanned piece is: BED, TABLE, WALL and so on. */
    fun name(piece: Entity?): String? = pieces.entries.firstOrNull { it.value == piece }?.let { scans[it.key]?.semantics?.firstOrNull()?.name }

    /** Test hook: every triangle in stage space, nine numbers each, for measuring outside the game. */
    fun dump(file: java.io.File) = file.bufferedWriter().use { out ->
        for ((id, a) in scans) {
            val piece = pieces[id] ?: continue
            val v = a.vertices.map { root.convertPositionFrom(it, piece) }
            for (t in a.indices.indices step 3) out.appendLine("${id.toString().takeLast(4)} " + (0..2).joinToString(" ") { k -> v[a.indices[t + k]].let { "${it.x} ${it.y} ${it.z}" } })
        }
    }

    /** Test hook: the headset scans every piece again, all at once. */
    fun rescan() = scans.toList().forEach { (id, a) -> load(id, a) }

    private fun load(id: UUID, anchor: MeshAnchor) {
        val at = anchor.transform
        loading.remove(id)?.cancel()
        loading[id] =
            scope!!.launch {
                val mesh = withContext(Dispatchers.IO) { MeshResource.loadFromMeshAnchor(id) }
                val piece = solid(id, mesh, root.convertPositionFrom(at.position, null), root.convertRotationFrom(at.rotation.toQuat(), null))
                scans[id] = anchor
                if (id in pieces) Log.i(TAG, "RESCAN $id")
                // The new wall goes in before the old one goes out, and the old one stays a moment longer. Otherwise
                // there is no wall for a few frames: a marble can leave, or the search can plan a path through it.
                root.addChild(piece)
                val old = pieces.put(id, piece)
                if (old != null) {
                    old.components.remove(ModelComponent::class.java)
                    old.getChildren().toList().forEach { it.destroy() }
                    // On its own, so the next rescan of this piece cannot cancel it and leave a wall nobody sees.
                    scope?.launch {
                        delay(250)
                        old.destroy()
                    }
                }
            }
    }

    /** One scanned piece: drawn with the shared look, solid for the marble, and something a pinch can land on. */
    private fun solid(id: UUID, mesh: MeshResource, at: Vector3, turn: Quat): Entity {
        val piece =
            ModelEntity(mesh, look).apply {
                setName("Room_${id.toString().take(8)}")
                components.set(InteractableComponent())
                components.set(
                    CollisionComponent(
                        collisionShape = listOf(ShapeResource.createStaticMesh(mesh)),
                        physicsMaterial = PhysicsMaterialResource(0.5f, 0.4f, 0.3f),
                        collisionFilter =
                            CollisionFilter(CollisionGroup(ROOM_GROUP), CollisionGroup(MARBLE_GROUP))
                    )
                )
                components[TransformComponent::class.java]?.apply {
                    position = at
                    quaternion = turn
                }
            }
        piece.addChild(ModelEntity(mesh, depth).apply { setName("Depth"); components.set(DrawOrderGroupComponent(ORDER, 0)) })
        piece.components.set(DrawOrderGroupComponent(ORDER, 1))
        lights[id] = ModelEntity(mesh, light).apply { setName("Light"); components.set(DrawOrderGroupComponent(ORDER, 2)); enabled = lit }.also(piece::addChild)
        return piece
    }

    /** Test hook: a room scanned somewhere else takes the place of this one. game/rooms.py writes the file. */
    suspend fun swap(file: java.io.File) {
        subscription?.cancel()
        loading.values.forEach { it.cancel() }
        loading.clear()
        val old = pieces.values.toList()
        pieces.clear()
        scans.clear()
        lights.clear()
        val parts = withContext(Dispatchers.IO) {
            java.io.DataInputStream(file.inputStream().buffered(1 shl 16)).use { f ->
                val v = { List(f.readInt()) { Vector3(f.readFloat(), f.readFloat(), f.readFloat()) } }
                List(f.readInt()) { MeshModel(v(), List(f.readInt()) { f.readInt() }, v()) to (v()) }
            }
        }
        for ((model, box) in parts) {
            val id = UUID.randomUUID()
            val mesh = MeshResource.createWithMeshModel(model, BoundingBox(box[0], box[1]), "scan")
            pieces[id] = solid(id, mesh, Vector3.ZERO, Quat(0f, 0f, 0f, 1f)).also(root::addChild)
        }
        old.forEach { it.destroy() }
    }

    private val ball by lazy { ShapeResource.createSphere(PROBE).apply { toGlobal() } }

    /** How far a marble at [from] can travel along [dir] before anything stops it. */
    fun sweep(from: Vector3, dir: Vector3, length: Float = 12f): Float? =
        root.scene?.convexCast(ball, from, Quat(0f, 0f, 0f, 1f), dir, length, CollisionCastHitMode.NEAREST, CollisionGroup(ROOM_GROUP), root)
            ?.results?.firstOrNull()?.distance

    /** First surface along a ray, in stage space. */
    fun cast(from: Vector3, dir: Vector3, length: Float = 15f): CollisionCastResult? =
        root.scene
            ?.rayCast(from, dir, length, CollisionCastHitMode.NEAREST, CollisionGroup(ROOM_GROUP), root)
            ?.results
            ?.firstOrNull()
}
