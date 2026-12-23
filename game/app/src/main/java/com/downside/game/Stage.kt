package com.downside.game

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.util.Log
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pico.spatial.core.container.SpatialViewContent
import com.pico.spatial.core.ecs.DrawOrderGroupComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ViewCoordinateSpace
import com.pico.spatial.core.ecs.resource.AssetBundle
import com.pico.spatial.core.ecs.event.CollisionEvents
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.tracking.hmd.HMDTrackingProvider
import com.pico.spatial.ui.design.Text
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun Stage() {
    val context = LocalContext.current
    val hmd = remember { HMDTrackingProvider() }
    var game by remember { mutableStateOf<Game?>(null) }
    val hud = remember { Entity().apply { setName("Hud") } }
    val scope = rememberCoroutineScope()
    var content by remember { mutableStateOf<SpatialViewContent?>(null) }

    LaunchedEffect(Unit) {
        hmd.start()
        val bundle = withContext(Dispatchers.IO) { AssetBundle.load("asset://editor-asset.bundle") }
        val g = Game(bundle, scope)
        g.sound.load()
        g.room.start()
        game = g
        var last = -1
        while (g.room.size == 0 || g.room.size != last) {
            last = g.room.size
            delay(1200)
        }
        g.begin()
    }

    LaunchedEffect(game) {
        val g = game ?: return@LaunchedEffect
        var last = 0L
        var frames = 0
        var since = 0f
        while (true) withFrameNanos { now ->
            val dt = if (last == 0L) 0f else ((now - last) / 1e9f).coerceIn(0f, 0.1f)
            last = now
            hmd.latestData?.hmdPose?.let {
                val ahead = it.rotation.rotateVector(Vector3(0f, 0f, -1f))
                g.see(it.position, ahead)
                follow(hud, it.position, ahead, dt)
            }
            g.tick(dt)
            frames++
            since += dt
            if (since > 5f) {
                Log.i(TAG, "FPS %.0f".format(frames / since))
                frames = 0
                since = 0f
            }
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
                    if (i.hasExtra("auto")) game?.let { it.auto = i.getBooleanExtra("auto", false); it.gravity.tempo = i.getFloatExtra("tempo", 1f) } else game?.pinch(pose.position + dir)
                }
            }
        if (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0)
            context.registerReceiver(hook, IntentFilter("com.downside.PINCH"), Context.RECEIVER_EXPORTED)
        onDispose {
            runCatching { context.unregisterReceiver(hook) }
            game?.stop()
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
                    game?.pinch(p)
                }
            },
        initial = { c, attachments ->
            content = c
            c.addEntity(hud)
            attachments.entity("words")?.let {
                it.components.set(DrawOrderGroupComponent(ORDER, 9))
                hud.addChild(it)
            }
            c.subscribe(eventType = CollisionEvents.Enter::class.java) { hit ->
                val names = listOf(hit.entityA?.getName(), hit.entityB?.getName())
                if (names.all { it == "Spill" }) game?.clink(hit.position)
else if ("Marble" in names) game?.touched(hit.position, hit.impulse.length())
            }
        },
        attachments = { AttachmentPanel(id = "words") { game?.let { Words(it.say, it.count) } } }
    )
}

@Composable
private fun Words(say: String, count: String) {
    Column(Modifier.size(900.dp, 150.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(say, color = Color(0xFFF5E6C7), fontSize = 44.sp)
        if (count.isNotEmpty()) Text(count, color = Color(0xFFFF9A4A), fontSize = 34.sp)
    }
}

/** The words drift after the player's gaze, low and out of the way. */
private fun follow(hud: Entity, eye: Vector3, ahead: Vector3, dt: Float) {
    val flat = Vector3(ahead.x, 0f, ahead.z)
    if (flat.length() < 0.2f) return
    val f = flat.normalize()
    val goal = eye + f * 1.5f + Vector3(0f, -0.52f, 0f)
    val now = hud.at
    val near = if (now == Vector3.ZERO) 1f else minOf(1f, dt * 3f)
    val yaw = kotlin.math.atan2(-f.x, -f.z) / 2f
    hud.put(now + (goal - now) * near, Quat(0f, kotlin.math.sin(yaw), 0f, kotlin.math.cos(yaw)))
}
