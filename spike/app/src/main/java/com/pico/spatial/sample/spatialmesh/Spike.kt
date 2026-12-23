package com.pico.spatial.sample.spatialmesh

import android.util.Log
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import com.pico.spatial.core.ecs.AnchorComponent
import com.pico.spatial.core.ecs.AnchorEntity
import com.pico.spatial.core.ecs.anchor.AnchorTarget
import com.pico.spatial.core.ecs.CollisionComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.PhysicsWorldComponent
import com.pico.spatial.core.ecs.RigidBodyComponent
import com.pico.spatial.core.ecs.TransformComponent
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.PhysicallyBasedMaterial
import com.pico.spatial.core.ecs.resource.PhysicsMaterialResource
import com.pico.spatial.core.ecs.resource.ShapeResource
import com.pico.spatial.core.ecs.simulation.CollisionCastHitMode
import com.pico.spatial.core.ecs.simulation.CollisionDetectionMode
import com.pico.spatial.core.ecs.simulation.CollisionFilter
import com.pico.spatial.core.ecs.simulation.CollisionGroup
import com.pico.spatial.core.ecs.simulation.MassProperties
import com.pico.spatial.core.ecs.simulation.RigidBodyMode
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.sample.spatialmesh.manager.GROUP_AMMO
import com.pico.spatial.sample.spatialmesh.manager.GROUP_SPATIAL_MESH
import com.pico.spatial.sample.spatialmesh.manager.MeshScanManager
import com.pico.spatial.tracking.hmd.HMDTrackingProvider
import com.pico.spatial.ui.design.Button
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.core.container.SpatialViewContent
import com.pico.spatial.core.ecs.ViewCoordinateSpace
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import kotlinx.coroutines.delay

// Downside spike. Does gravity really turn, does the marble really land on the room, does a tap reach us?
private const val TAG = "DOWNSIDE"
private const val R = 0.03f
private const val G = 1.6f

private val DIRS =
    listOf(
        "floor" to Vector3(0f, -1f, 0f),
        "right" to Vector3(1f, 0f, 0f),
        "left" to Vector3(-1f, 0f, 0f),
        "back" to Vector3(0f, 0f, -1f),
        "front" to Vector3(0f, 0f, 1f),
        "ceiling" to Vector3(0f, 1f, 0f),
    )

object Spike {
    val world =
        Entity().apply {
            setName("World")
            components.set(PhysicsWorldComponent().apply { gravity = Vector3(0f, -G, 0f) })
        }

    var marble: Entity = Entity()

    private fun newMarble() =
        ModelEntity(
                MeshResource.createSphere(R),
                PhysicallyBasedMaterial.create().apply { setBaseColor(Color4(1f, 0.55f, 0.05f, 1f)) }
            )
            .apply {
                setName("Marble")
                val i = 0.4f * 0.05f * R * R
                components.set(
                    RigidBodyComponent(MassProperties(0.05f, Vector3(i, i, i)), RigidBodyMode.DYNAMIC)
                        .apply { collisionDetectionMode = CollisionDetectionMode.CONTINUOUS }
                )
                components.set(
                    CollisionComponent(
                        collisionShape = listOf(ShapeResource.createSphere(R)),
                        physicsMaterial = PhysicsMaterialResource(0.6f, 0.5f, 0.25f),
                        collisionFilter =
                            CollisionFilter(
                                group = CollisionGroup(GROUP_AMMO),
                                mask = CollisionGroup(GROUP_SPATIAL_MESH)
                            )
                    )
                )
            }

    fun pos(): Vector3 = marble.components[TransformComponent::class.java]!!.position

    // Moving a body that is already simulating is ignored, so drop a fresh marble instead.
    fun place(p: Vector3) {
        marble.destroy()
        marble = newMarble().apply { components[TransformComponent::class.java]!!.position = p }
        world.addChild(marble)
    }

    fun down(d: Vector3) {
        world.components[PhysicsWorldComponent::class.java]!!.gravity = d * G
    }

    fun cast(from: Vector3, dir: Vector3, len: Float = 12f) =
        world.scene
            ?.rayCast(from, dir, len, CollisionCastHitMode.NEAREST, CollisionGroup(GROUP_SPATIAL_MESH), world)
            ?.results
            ?.firstOrNull()
}

private fun Vector3.s() = "(%.2f,%.2f,%.2f)".format(x, y, z)

@Composable
fun SpikeStage() {
    val context = LocalContext.current
    val hmd = remember { HMDTrackingProvider() }
    var content by remember { mutableStateOf<SpatialViewContent?>(null) }
    var line by remember { mutableStateOf("finding the room") }

    fun flipAlong(origin: Vector3, dir: Vector3, how: String) {
        val hit = Spike.cast(origin, dir)
        if (hit == null) {
            Log.i(TAG, "$how MISS from ${origin.s()} dir ${dir.s()}")
            line = "$how: missed the room"
            return
        }
        Log.i(TAG, "$how HIT ${hit.position.s()} normal ${hit.normal.s()} dist %.2f".format(hit.distance))
        val n = if (Vector3.dot(hit.normal, dir) > 0f) hit.normal * -1f else hit.normal
        Spike.down(n.normalize() * -1f)
        line = "$how: down is now ${(n * -1f).s()}"
    }

    val hud = remember {
        AnchorEntity(AnchorTarget.createCameraTarget()).apply {
            components[AnchorComponent::class.java]?.positionOffset = Vector3(0f, -0.2f, -0.8f)
        }
    }

    LaunchedEffect(Unit) {
        MeshScanManager.subscribeMeshAnchorUpdate()
        hmd.start()
        // Wait until the room stops growing.
        var last = -1
        while (true) {
            delay(1500)
            val n = MeshScanManager.count()
            Log.i(TAG, "mesh pieces $n")
            if (n > 0 && n == last) break
            last = n
        }
        val head = hmd.latestData?.hmdPose
        val fwd = head?.rotation?.rotateVector(Vector3(0f, 0f, -1f)) ?: Vector3(0f, 0f, -1f)
        val eye = head?.position ?: Vector3(0f, 1.5f, 0f)
        val start = eye + fwd * 1.0f + Vector3(0f, -0.2f, 0f)
        Log.i(TAG, "head ${eye.s()} forward ${fwd.s()} start ${start.s()}")

        // Self test: turn gravity six ways from the same point and see where the marble comes to rest.
        var pass = 0
        for ((name, d) in DIRS) {
            val hit = Spike.cast(start, d)
            Spike.down(d)
            Spike.place(start)
            line = "self test: $name"
            delay(300)
            val early = Spike.pos()
            var t = 300
            var prev = early
            while (t < 6000) {
                delay(300)
                t += 300
                val p = Spike.pos()
                if ((p - prev).length() < 0.003f && t > 900) break
                prev = p
            }
            val end = Spike.pos()
            val moved = Vector3.dot(end - start, d)
            val want = hit?.let { it.distance - R }
            val gap = want?.let { moved - it }
            // Resting on the room means there is a surface one radius away in the down direction.
            val under = Spike.cast(end, d)?.distance
            val still = (end - prev).length() < 0.003f
            val ok = still && under != null && under < R + 0.015f
            if (ok) pass++
            Log.i(
                TAG,
                "TEST $name expected ${want?.let { "%.2f".format(it) } ?: "no surface"} moved %.2f gap ${gap?.let { "%.3f".format(it) } ?: "-"} end ${end.s()} normal ${hit?.normal?.s()} surface below ${under?.let { "%.3f".format(it) } ?: "none"} still $still ${t}ms ${if (ok) "PASS" else "CHECK"}"
                    .format(moved)
            )
        }
        // A marble that has come to rest: does it wake up when gravity turns, with no push?
        Spike.down(DIRS[0].second)
        Spike.place(start)
        delay(4000)
        val rest = Spike.pos()
        Spike.down(DIRS[2].second)
        delay(1500)
        val woke = (Spike.pos() - rest).length()
        Log.i(TAG, "WAKE moved %.3f m after gravity turned at rest ${if (woke > 0.05f) "PASS" else "NEEDS PUSH"}".format(woke))
        Log.i(TAG, "SELFTEST $pass of ${DIRS.size} landed")
        Spike.down(DIRS[0].second)
        Spike.place(start)
        line = "$pass of ${DIRS.size} landed. Tap a wall."
    }

    SpatialView(
        modifier =
            Modifier.pointerInput(Unit) {
                detectSpatialTapGesture(context, TargetEntity.any()) { tap ->
                    Log.i(TAG, "TAP raw ${tap.position} kind ${tap.interactionKind} on ${tap.targetEntity?.getName()}")
                    val c = content ?: return@detectSpatialTapGesture
                    val p =
                        c.convertPosition(
                            Vector3(tap.position.x, tap.position.y, tap.position.z),
                            ViewCoordinateSpace.Local,
                            c.localSpatialCoordinateSpace
                        )
                    val eye = hmd.latestData?.hmdPose?.position ?: Vector3(0f, 1.5f, 0f)
                    Log.i(TAG, "TAP at ${p.s()} m, head ${eye.s()}")
                    flipAlong(eye, (p - eye).normalize(), "tap")
                }
            },
        initial = { c, attachments ->
            content = c
            Spike.world.addChild(MeshScanManager.root)
            c.addEntity(Spike.world)
            c.addEntity(hud)
            attachments.entity("hud")?.let { hud.addChild(it) }
        },
        attachments = {
            AttachmentPanel(id = "hud") {
                Column {
                    Text(line, color = Color.White, fontSize = 14.sp)
                    Button(
                        onClick = {
                            hmd.latestData?.hmdPose?.let {
                                flipAlong(it.position, it.rotation.rotateVector(Vector3(0f, 0f, -1f)), "look")
                            }
                        }
                    ) {
                        Text("Down is where I look", fontSize = 14.sp)
                    }
                }
            }
        }
    )
}
