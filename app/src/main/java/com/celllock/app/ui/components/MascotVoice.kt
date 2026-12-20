package com.celllock.app.ui.components

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.SystemClock
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.sin
import kotlin.random.Random

/**
 * Animal-Crossing-style "babble" voice for the mascot.
 *
 * Five short vowel blips (a/e/i/o/u) are synthesised once with simple formants, written to
 * the cache dir as WAV and loaded into a [SoundPool]. Every letter the mascot "says" plays
 * the matching vowel sped up (chipmunk pitch) with a small per-letter variation.
 * Plays on the media stream, like a game, and can be muted from Settings.
 */
object MascotVoice {

    private const val PREFS = "live_now_prefs"
    private const val KEY_ENABLED = "mascot_voice_enabled"
    private const val SAMPLE_RATE = 22_050
    private const val MIN_GAP_MS = 42L

    // F1, F2, F3 per vowel (Hz)
    private val formants = arrayOf(
        floatArrayOf(760f, 1180f, 2450f), // a
        floatArrayOf(520f, 1850f, 2500f), // e
        floatArrayOf(360f, 2150f, 2850f), // i
        floatArrayOf(560f, 880f, 2400f),  // o
        floatArrayOf(420f, 980f, 2250f)   // u
    )

    private var soundPool: SoundPool? = null
    private val soundIds = IntArray(5)
    private var loadedCount = 0
    private var lastPlayAt = 0L

    /** Texts already "spoken" in this process — shown instantly instead of re-typing. */
    private val spokenTexts = HashSet<String>()

    @Synchronized
    fun warmUp(context: Context) {
        if (soundPool != null) return
        val appContext = context.applicationContext
        val pool = SoundPool.Builder()
            .setMaxStreams(4)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .build()
        pool.setOnLoadCompleteListener { _, _, status -> if (status == 0) loadedCount++ }
        soundPool = pool
        runCatching {
            val dir = File(appContext.cacheDir, "mascot_voice").apply { mkdirs() }
            formants.forEachIndexed { index, f ->
                val file = File(dir, "blip_v2_$index.wav")
                if (!file.exists() || file.length() < 100) writeWav(file, synthesizeBlip(f))
                soundIds[index] = pool.load(file.absolutePath, 1)
            }
        }
    }

    fun isEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, true)

    fun setEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, enabled)
            .apply()
    }

    @Synchronized
    fun wasSpoken(text: String): Boolean = text in spokenTexts

    @Synchronized
    fun markSpoken(text: String) {
        if (spokenTexts.size > 200) spokenTexts.clear()
        spokenTexts += text
    }

    /** Plays one babble syllable for [char]. Cheap; safe to call for every typed letter. */
    fun babble(context: Context, char: Char) {
        if (!char.isLetterOrDigit()) return
        val pool = soundPool ?: run { warmUp(context); return }
        if (loadedCount < soundIds.size) return
        if (!isEnabled(context)) return
        val now = SystemClock.uptimeMillis()
        if (now - lastPlayAt < MIN_GAP_MS) return
        lastPlayAt = now

        val lower = char.lowercaseChar()
        val vowelIndex = when (lower) {
            'a', 'á' -> 0
            'e', 'é' -> 1
            'i', 'í', 'y' -> 2
            'o', 'ó' -> 3
            'u', 'ú', 'ü' -> 4
            else -> (lower.code * 7) % 5
        }
        val rate = (1.42f + ((lower.code * 13) % 9) * 0.05f + (Random.nextFloat() - 0.5f) * 0.08f)
            .coerceIn(0.5f, 2f)
        pool.play(soundIds[vowelIndex], 0.55f, 0.55f, 1, 0, rate)
    }

    // ---------------------------------------------------------------------
    // Synthesis
    // ---------------------------------------------------------------------

    private fun synthesizeBlip(f: FloatArray): ShortArray {
        val durationSec = 0.078f
        val n = (SAMPLE_RATE * durationSec).toInt()
        val out = FloatArray(n)
        val f0Start = 230f
        val f0End = 205f
        val harmonics = 24
        val bandwidth = 170f
        var phase = 0.0
        var peak = 0f

        for (i in 0 until n) {
            val t = i.toFloat() / n
            val f0 = f0Start + (f0End - f0Start) * t
            phase += 2.0 * PI * f0 / SAMPLE_RATE
            var sample = 0f
            for (k in 1..harmonics) {
                val freq = k * f0
                var amp = 0.12f / k // gentle spectral tilt
                f.forEachIndexed { j, formant ->
                    val gain = if (j == 0) 1f else if (j == 1) 0.7f else 0.25f
                    val d = (freq - formant) / bandwidth
                    amp += gain * exp(-d * d)
                }
                sample += amp * sin(k * phase).toFloat()
            }
            val attack = (i / (SAMPLE_RATE * 0.006f)).coerceAtMost(1f)
            val release = if (t > 0.55f) exp(-(t - 0.55f) * 9f) else 1f
            sample *= attack * release
            out[i] = sample
            peak = max(peak, kotlin.math.abs(sample))
        }

        val scale = if (peak > 0f) 0.62f / peak else 0f
        return ShortArray(n) { (out[it] * scale * Short.MAX_VALUE).toInt().toShort() }
    }

    private fun writeWav(file: File, pcm: ShortArray) {
        val dataBytes = pcm.size * 2
        val buffer = ByteBuffer.allocate(44 + dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        buffer.put("RIFF".toByteArray())
        buffer.putInt(36 + dataBytes)
        buffer.put("WAVE".toByteArray())
        buffer.put("fmt ".toByteArray())
        buffer.putInt(16)
        buffer.putShort(1) // PCM
        buffer.putShort(1) // mono
        buffer.putInt(SAMPLE_RATE)
        buffer.putInt(SAMPLE_RATE * 2)
        buffer.putShort(2)
        buffer.putShort(16)
        buffer.put("data".toByteArray())
        buffer.putInt(dataBytes)
        pcm.forEach { buffer.putShort(it) }
        FileOutputStream(file).use { it.write(buffer.array()) }
    }
}
