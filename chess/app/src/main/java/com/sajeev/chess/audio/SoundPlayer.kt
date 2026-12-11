package com.sajeev.chess.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import com.sajeev.chess.ui.theme.SoundSet
import java.io.File
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

/** Plays the synthesised sounds with low latency through a SoundPool. */
class SoundPlayer(context: Context) {
    private val dir = File(context.cacheDir, "sfx_v1")
    private val pool = SoundPool.Builder()
        .setMaxStreams(6)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        ).build()
    private val ids = ConcurrentHashMap<String, Int>()
    private val loaded = ConcurrentHashMap.newKeySet<Int>()
    private val worker = Executors.newSingleThreadExecutor()
    @Volatile private var current: SoundSet? = null

    var enabled = true

    init {
        pool.setOnLoadCompleteListener { _, id, status -> if (status == 0) loaded += id }
    }

    /** Prepares the sounds of a theme in the background. */
    fun use(set: SoundSet) {
        if (current == set) return
        current = set
        worker.execute {
            for (sfx in Sfx.entries) {
                val key = "${set.name}/${sfx.name}"
                if (ids.containsKey(key)) continue
                val f = File(dir, "${set.name.lowercase()}_${sfx.name.lowercase()}.wav")
                if (!f.exists()) {
                    dir.mkdirs()
                    val tmp = File(dir, f.name + ".tmp")
                    tmp.writeBytes(SoundSynth.wav(SoundSynth.generate(set, sfx)))
                    tmp.renameTo(f)
                }
                ids[key] = pool.load(f.absolutePath, 1)
            }
        }
    }

    fun play(sfx: Sfx, volume: Float = 1f) {
        if (!enabled) return
        val set = current ?: return
        val id = ids["${set.name}/${sfx.name}"] ?: return
        if (id in loaded) pool.play(id, volume, volume, 1, 0, 1f)
    }

    /** Plays a sound of a specific theme (used when previewing themes). */
    fun preview(set: SoundSet, sfx: Sfx) {
        use(set)
        worker.execute { Thread.sleep(60); play(sfx) }
    }

    fun release() {
        worker.shutdownNow()
        pool.release()
    }
}
