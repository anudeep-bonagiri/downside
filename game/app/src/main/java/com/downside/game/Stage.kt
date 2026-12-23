package com.downside.game

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import com.pico.spatial.core.container.SpatialViewContent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ViewCoordinateSpace
import com.pico.spatial.core.ecs.resource.AssetBundle
import com.pico.spatial.core.ecs.resource.PhysicallyBasedMaterial
import com.pico.spatial.core.ecs.resource.ShaderGraphMaterial
import com.pico.spatial.core.math.Color4
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.tracking.hmd.HMDTrackingProvider
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

fun Vector3.s() = "(%.2f,%.2f,%.2f)".format(x, y, z)

class Game(bundle: AssetBundle) {
    val world = Entity().apply { setName("World") }
    val contour = ShaderGraphMaterial.loadFromAssetBundle(bundle, "Looks/Root/Contour")
    val room = Room(contour, ShaderGraphMaterial.loadFromAssetBundle(bundle, "Looks/Root/Depth"))
    val gravity = Gravity(world, room, contour)
    var hero: Entity? = null

    init {
        world.addChild(room.root)
    }

    fun pinch(at: Vector3, eye: Vector3) {
        val dir = (at - eye).normalize()
        val hit = room.cast(eye, dir) ?: return
        var n = hit.normal.normalize()
        if (Vector3.dot(n, dir) > 0f) n = n * -1f
        Log.i(TAG, "PINCH ${hit.position.s()} normal ${n.s()}")
        gravity.turn(n * -1f, hit.position, hero?.at ?: eye)
    }
}

@Composable
fun Stage() {
    val context = LocalContext.current
    val hmd = remember { HMDTrackingProvider() }
    var game by remember { mutableStateOf<Game?>(null) }
    var content by remember { mutableStateOf<SpatialViewContent?>(null) }

    LaunchedEffect(Unit) {
        hmd.start()
        val bundle = withContext(Dispatchers.IO) { AssetBundle.load("asset://editor-asset.bundle") }
        val g = Game(bundle)
        Log.i(TAG, "looks ${g.contour.getParameterNames()}")
        g.room.start()
        game = g
        var last = -1
        while (g.room.size == 0 || g.room.size != last) {
            last = g.room.size
            delay(1200)
        }
        val head = hmd.latestData?.hmdPose
        val eye = head?.position ?: Vector3(0f, 1.6f, 0f)
        val fwd = head?.rotation?.rotateVector(Vector3(0f, 0f, -1f)) ?: Vector3(0f, 0f, -1f)
        g.gravity.settle(eye)
        g.gravity.duskGoal = 0.82f
        val amber =
            PhysicallyBasedMaterial.create().apply { setBaseColor(Color4(1f, 0.42f, 0.03f, 1f)) }
        g.hero = marble(amber, eye + fwd * 1.1f).also { g.world.addChild(it) }
        Log.i(TAG, "READY room ${g.room.size} pieces")
    }

    LaunchedEffect(game) {
        val g = game ?: return@LaunchedEffect
        var last = 0L
        while (true) withFrameNanos { now ->
            val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceIn(0f, 0.1f)
            last = now
            g.gravity.tick(dt)
        }
    }

    LaunchedEffect(game, content) {
        val g = game ?: return@LaunchedEffect
        content?.addEntity(g.world)
    }

    // Test hook, debug builds only: pinch an exact point of the view from the command line.
    DisposableEffect(Unit) {
        val hook =
            object : BroadcastReceiver() {
                override fun onReceive(c: Context, i: Intent) {
                    val pose = hmd.latestData?.hmdPose ?: return
                    val x = i.getFloatExtra("x", 0.5f)
                    val y = i.getFloatExtra("y", 0.5f)
                    val dir = pose.rotation.rotateVector(Vector3((x - .5f) * 1.6f, (.5f - y) * 1.6f, -1f))
                    game?.pinch(pose.position + dir, pose.position)
                }
            }
        if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0)
            context.registerReceiver(hook, IntentFilter("com.downside.PINCH"), Context.RECEIVER_EXPORTED)
        onDispose {
            runCatching { context.unregisterReceiver(hook) }
            game?.room?.stop()
            hmd.stop()
        }
    }

    SpatialView(
        modifier =
            Modifier.pointerInput(Unit) {
                detectSpatialTapGesture(context, TargetEntity.any()) { tap ->
                    val c = content ?: return@detectSpatialTapGesture
                    val p =
                        c.convertPosition(
                            Vector3(tap.position.x, tap.position.y, tap.position.z),
                            ViewCoordinateSpace.Local,
                            c.localSpatialCoordinateSpace
                        )
                    game?.pinch(p, hmd.latestData?.hmdPose?.position ?: Vector3(0f, 1.6f, 0f))
                }
            },
        initial = { c, _ -> content = c }
    )
}
