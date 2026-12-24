/*
 * The anchor handling here is adapted from PICO's SpatialMesh sample (MeshScanManager.kt),
 * Copyright 2025 - 2026 PICO, Apache License 2.0. Changed: one shared look, pinch input,
 * collision that follows mesh updates, and ray casts for the puzzle.
 */
package com.downside.game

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
                        AnchorUpdate.Event.UPDATED -> load(id, update.anchor.transform)
                        AnchorUpdate.Event.REMOVED -> {
                            loading.remove(id)?.cancel()
                            pieces.remove(id)?.destroy()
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

    private fun load(id: UUID, at: Transform) {
        loading.remove(id)?.cancel()
        loading[id] =
            scope!!.launch {
                val mesh = withContext(Dispatchers.IO) { MeshResource.loadFromMeshAnchor(id) }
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
                            position = root.convertPositionFrom(at.position, null)
                            quaternion = root.convertRotationFrom(at.rotation.toQuat(), null)
                        }
                    }
                piece.addChild(ModelEntity(mesh, depth).apply { setName("Depth"); components.set(DrawOrderGroupComponent(ORDER, 0)) })
                piece.components.set(DrawOrderGroupComponent(ORDER, 1))
                lights[id] = ModelEntity(mesh, light).apply { setName("Light"); components.set(DrawOrderGroupComponent(ORDER, 2)); enabled = lit }.also(piece::addChild)
                pieces.put(id, piece)?.destroy()
                root.addChild(piece)
            }
    }

    private val ball by lazy { ShapeResource.createSphere(HERO * 0.96f).apply { toGlobal() } }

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
