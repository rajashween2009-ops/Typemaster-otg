package com.example.utils

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Lightweight zero-asset synthesized mechanical key click and subtle error tone.
 */
class SoundFeedback {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val sampleRate = 22050

    private val clickPcm: ShortArray by lazy {
        val count = (sampleRate * 0.022).toInt()
        ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 210.0)
            val tone = sin(2 * PI * 980.0 * t) * 0.5 + sin(2 * PI * 2100.0 * t) * 0.35
            (tone * env * Short.MAX_VALUE * 0.28).toInt().toShort()
        }
    }

    private val errorPcm: ShortArray by lazy {
        val count = (sampleRate * 0.085).toInt()
        ShortArray(count) { i ->
            val t = i.toDouble() / sampleRate
            val env = exp(-t * 32.0)
            val tone = sin(2 * PI * 220.0 * t) + 0.3 * sin(2 * PI * 310.0 * t)
            (tone * env * Short.MAX_VALUE * 0.22).toInt().toShort()
        }
    }

    fun playClick() {
        playBuffer(clickPcm)
    }

    fun playError() {
        playBuffer(errorPcm)
    }

    private fun playBuffer(pcm: ShortArray) {
        scope.launch {
            runCatching {
                val track = AudioTrack.Builder()
                    .setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                    )
                    .setAudioFormat(
                        AudioFormat.Builder()
                            .setSampleRate(sampleRate)
                            .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                            .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                            .build()
                    )
                    .setBufferSizeInBytes(pcm.size * 2)
                    .setTransferMode(AudioTrack.MODE_STATIC)
                    .build()
                track.write(pcm, 0, pcm.size)
                track.play()
                Thread.sleep(100)
                track.release()
            }
        }
    }
}
