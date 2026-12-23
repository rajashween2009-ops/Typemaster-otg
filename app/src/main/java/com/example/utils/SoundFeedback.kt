package com.example.utils

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Zero-latency, allocation-free typing sound effects powered by SoundPool.
 * Pre-generates tiny mono 16-bit PCM WAV files once in cacheDir so rapid typing
 * (100+ WPM) never blocks threads or exhausts AudioTrack instances.
 */
class SoundFeedback(context: Context) {
    private val sampleRate = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val soundPool: SoundPool = SoundPool.Builder()
        .setMaxStreams(4)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
        )
        .build()

    @Volatile
    private var clickSoundId: Int = 0

    @Volatile
    private var errorSoundId: Int = 0

    @Volatile
    private var clickLoaded: Boolean = false

    @Volatile
    private var errorLoaded: Boolean = false

    init {
        soundPool.setOnLoadCompleteListener { _, sampleId, status ->
            if (status == 0) {
                if (sampleId == clickSoundId) clickLoaded = true
                if (sampleId == errorSoundId) errorLoaded = true
            }
        }
        val cacheDir = context.applicationContext.cacheDir
        scope.launch {
            runCatching {
                val clickFile = File(cacheDir, "tm_click.wav")
                if (!clickFile.exists() || clickFile.length() == 0L) {
                    clickFile.writeBytes(buildWav(buildClickPcm()))
                }
                clickSoundId = soundPool.load(clickFile.absolutePath, 1)

                val errorFile = File(cacheDir, "tm_error.wav")
                if (!errorFile.exists() || errorFile.length() == 0L) {
                    errorFile.writeBytes(buildWav(buildErrorPcm()))
                }
                errorSoundId = soundPool.load(errorFile.absolutePath, 1)
            }
        }
    }

    fun playClick() {
        val id = clickSoundId
        if (clickLoaded && id != 0) {
            soundPool.play(id, 0.55f, 0.55f, 1, 0, 1.0f)
        }
    }

    fun playError() {
        val id = errorSoundId
        if (errorLoaded && id != 0) {
            soundPool.play(id, 0.45f, 0.45f, 2, 0, 1.0f)
        }
    }

    fun release() {
        scope.cancel()
        runCatching { soundPool.release() }
    }

    private fun buildClickPcm(): ShortArray {
        val count = (sampleRate * 0.018).toInt()
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 250.0)
            val tone = sin(2 * PI * 980.0 * t) * 0.55 + sin(2 * PI * 2150.0 * t) * 0.30
            (tone * env * Short.MAX_VALUE * 0.45).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun buildErrorPcm(): ShortArray {
        val count = (sampleRate * 0.065).toInt()
        return ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 42.0)
            val tone = sin(2 * PI * 210.0 * t) * 0.8 + sin(2 * PI * 295.0 * t) * 0.35
            (tone * env * Short.MAX_VALUE * 0.35).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun buildWav(samples: ShortArray): ByteArray {
        val dataSize = samples.size * 2
        val totalSize = 36 + dataSize
        val out = ByteArrayOutputStream(44 + dataSize)
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        header.put("RIFF".toByteArray(Charsets.US_ASCII))
        header.putInt(totalSize)
        header.put("WAVE".toByteArray(Charsets.US_ASCII))
        header.put("fmt ".toByteArray(Charsets.US_ASCII))
        header.putInt(16) // PCM chunk size
        header.putShort(1) // AudioFormat PCM
        header.putShort(1) // Mono
        header.putInt(sampleRate)
        header.putInt(sampleRate * 2) // Byte rate
        header.putShort(2) // Block align
        header.putShort(16) // Bits per sample
        header.put("data".toByteArray(Charsets.US_ASCII))
        header.putInt(dataSize)
        out.write(header.array())

        val data = ByteBuffer.allocate(dataSize).order(ByteOrder.LITTLE_ENDIAN)
        for (s in samples) {
            data.putShort(s)
        }
        out.write(data.array())
        return out.toByteArray()
    }
}
