package com.downside.game

import android.util.Log
import com.pico.spatial.core.ecs.Entity
import com.pico.spatial.core.ecs.ObjectAudioComponent
import com.pico.spatial.core.ecs.audio.AudioPlayerController
import com.pico.spatial.core.ecs.resource.AudioResource
import com.pico.spatial.core.math.Vector3
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Every sound comes from the place that made it. */
class Sound {
    private val names = listOf("tap1", "tap2", "tap3", "clink1", "clink2", "clink3", "ring1", "ring2", "ring3", "flip", "home", "roll")
    private val spots = List(8) { Entity().apply { setName("Sound$it"); components.set(ObjectAudioComponent()) } }
    private val players = HashMap<Pair<Int, String>, AudioPlayerController>()
    private var turn = 0
    private var rolling: AudioPlayerController? = null
    private val roller = Entity().apply { components.set(ObjectAudioComponent()) }
    val root = Entity().apply { setName("Sounds"); spots.forEach(::addChild); addChild(roller) }

    suspend fun load() {
        val files = withContext(Dispatchers.IO) { names.associateWith { AudioResource.load(name = it, path = "asset://audio/$it.wav") } }
        for (i in spots.indices) for (n in names) if (n != "roll") players[i to n] = spots[i].prepareAudio(files.getValue(n))
        rolling = roller.prepareAudio(files.getValue("roll")).apply { setLoop(true); setVolume(0f); play() }
    }

    fun play(name: String, at: Vector3, volume: Float = 1f) {
        val i = turn++ % spots.size
        spots[i].put(at)
        Log.i(TAG, "SOUND $name %.2f".format(volume))
        players[i to name]?.apply { setVolume(volume.coerceIn(0f, 1f)); stop(); play() }
    }

    fun tap(at: Vector3, hard: Float) = play("tap${(1..3).random()}", at, hard)

    fun roll(at: Vector3, amount: Float) {
        roller.put(at)
        rolling?.setVolume(amount.coerceIn(0f, 1f))
    }

    fun quiet() {
        rolling?.pause()
    }
}
