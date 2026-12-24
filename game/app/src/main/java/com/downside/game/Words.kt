package com.downside.game

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import com.pico.spatial.core.ecs.DrawOrderGroupComponent
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ModelEntity
import com.pico.spatial.core.ecs.resource.BlendingMode
import com.pico.spatial.core.ecs.resource.MeshResource
import com.pico.spatial.core.ecs.resource.TextureResource
import com.pico.spatial.core.ecs.resource.UnlitMaterial
import com.pico.spatial.core.math.Quat
import com.pico.spatial.core.math.Vector3
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

private const val W = 2000
private const val H = 300
private const val WIDE = 1.7f
/** How far below the eyes the words sit, 1.5 m away. */
const val WORDS_LOW = 0.50f

/**
 * The few words in the game, drawn onto a plane of our own. A Compose panel is sometimes drawn before
 * the room and then punches a grey box through the night; this one always comes last.
 */
class Words {
    private val look = UnlitMaterial.create(BlendingMode.TRANSPARENT).apply { setDepthWrite(false); setDepthTest(false); setOpacity(0f) }
    private val plane = ModelEntity(MeshResource.createPlane(WIDE, WIDE * H / W), look)
    val root = Entity().apply { setName("Words"); addChild(plane) }
    private val big = pen(84f, 0xFFF5E6C7.toInt())
    private val small = pen(60f, 0xFFFF9A4A.toInt())
    /** A soft dark pool behind the words, so they read over any room. */
    private val back = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0x8C0A0806.toInt(); maskFilter = BlurMaskFilter(34f, BlurMaskFilter.Blur.NORMAL) }
    private var shown = "" to ""
    private var ink = 0f

    init {
        plane.components.set(DrawOrderGroupComponent(ORDER, 9))
    }

    private fun pen(size: Float, color: Int) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
        }

    fun tick(say: String, count: String, eye: Vector3, ahead: Vector3, dt: Float) {
        if (say to count != shown) {
            if (say != shown.first) ink = 0f
            shown = say to count
            val page = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
            Canvas(page).apply {
                val wide = maxOf(big.measureText(say), small.measureText(count))
                if (wide > 0f) drawRoundRect(W / 2f - wide / 2f - 60f, 45f, W / 2f + wide / 2f + 60f, if (count.isEmpty()) 160f else 245f, 58f, 58f, back)
                drawText(say, W / 2f, 128f, big)
                drawText(count, W / 2f, 212f, small)
            }
            look.setBaseColorTexture(TextureResource(page))
        }
        ink = minOf(1f, ink + dt * 2.5f)
        look.setOpacity(ink)

        // Drift after the player's gaze, low and out of the way.
        val flat = Vector3(ahead.x, 0f, ahead.z)
        if (flat.length() < 0.2f) return
        val f = flat.normalize()
        val goal = eye + f * 1.5f + Vector3(0f, -WORDS_LOW, 0f)
        val now = root.at
        val near = if (now == Vector3.ZERO) 1f else minOf(1f, dt * 3f)
        val yaw = atan2(-f.x, -f.z) / 2f
        root.put(now + (goal - now) * near, Quat(0f, sin(yaw), 0f, cos(yaw)))
    }
}
