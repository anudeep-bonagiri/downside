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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import android.content.ContextWrapper
import android.content.pm.PackageManager
import com.pico.spatial.core.container.SpatialViewContent
import com.pico.spatial.core.ecs.ViewCoordinateSpace
import com.pico.spatial.core.ecs.resource.AssetBundle
import com.pico.spatial.core.ecs.event.CollisionEvents
import com.pico.spatial.core.math.Vector3
import com.pico.spatial.tracking.hmd.HMDTrackingProvider
import com.pico.spatial.ui.foundation.content.SpatialView
import com.pico.spatial.ui.foundation.gesture.TargetEntity
import com.pico.spatial.ui.foundation.gesture.detectSpatialTapGesture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

private const val SCAN = "com.picovr.permission.SPATIAL_DATA"
private fun Context.mayScan() = checkSelfPermission(SCAN) == PackageManager.PERMISSION_GRANTED

@Composable
fun Stage() {
    val context = LocalContext.current
    val hmd = remember { HMDTrackingProvider() }
    var game by remember { mutableStateOf<Game?>(null) }
    val words = remember { Words() }
    val scope = rememberCoroutineScope()
    var content by remember { mutableStateOf<SpatialViewContent?>(null) }

    LaunchedEffect(Unit) {
        hmd.start()
        val bundle = withContext(Dispatchers.IO) { AssetBundle.load("asset://editor-asset.bundle") }
        val g = Game(bundle, scope)
        g.sound.load()
        game = g
        if (!context.mayScan()) {
            g.asking()
            val screen = generateSequence(context) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<ComponentActivity>().firstOrNull()
            Log.i(TAG, "ASK ${screen?.javaClass?.simpleName}")
            screen?.activityResultRegistry?.register("scan", ActivityResultContracts.RequestPermission()) { yes -> if (!yes) g.refused() }?.launch(SCAN)
            // Allowed in the box, or later in Settings: either way the scan starts by itself. Started before that, it stays empty for good.
            while (!context.mayScan()) delay(300)
            Log.i(TAG, "ALLOWED")
            g.looking()
        }
        g.room.start()
        var last = -1
        var waited = 0
        while (g.room.size == 0 || g.room.size != last) {
            last = g.room.size
            delay(1200)
            if (g.room.size == 0 && waited++ == 5) g.lostRoom()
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
                g.see(it.position, ahead, words.root.at)
                words.tick(if (g.explaining) "" else g.say, if (g.explaining) "" else g.count, it.position, ahead, dt, g.matters)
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
                    if (i.hasExtra("room")) game?.move(java.io.File(context.filesDir, i.getStringExtra("room")!!)) else if (i.hasExtra("compare")) game?.compare(i.getIntExtra("compare", 3)) else if (i.hasExtra("reveal")) game?.reveal(i.getStringExtra("reveal") ?: "falls") else if (i.hasExtra("cheat")) game?.cheat() else if (i.hasExtra("auto")) game?.let { it.auto = i.getBooleanExtra("auto", false); it.plain = i.getBooleanExtra("plain", false); it.gravity.tempo = i.getFloatExtra("tempo", 1f) } else game?.pinch(pose.position + dir)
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
        initial = { c, _ ->
            content = c
            c.addEntity(words.root)
            c.subscribe(eventType = CollisionEvents.Enter::class.java) { hit ->
                val names = listOf(hit.entityA?.getName(), hit.entityB?.getName())
                if (names.all { it == "Spill" }) game?.clink(hit.position)
else if ("Marble" in names) game?.touched(hit.position, hit.impulse.length())
            }
        }
    )
}
