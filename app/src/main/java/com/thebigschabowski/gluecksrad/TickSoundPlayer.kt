package com.thebigschabowski.gluecksrad

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

/**
 * Self-contained synthesizer for crisp mechanical wheel tick and stop chimes.
 * Generates short PCM buffers once and reuses them via AudioTrack static mode.
 */
class TickSoundPlayer {
    private val sampleRate = 22050
    private val tickTrack: AudioTrack? = buildTrack(createTickPcm())
    private val winTrack: AudioTrack? = buildTrack(createWinPcm())

    fun playTick(volume: Float = 0.85f) {
        replay(tickTrack, volume)
    }

    fun playStop() {
        replay(winTrack, 0.9f)
    }

    fun release() {
        runCatching { tickTrack?.release() }
        runCatching { winTrack?.release() }
    }

    private fun replay(track: AudioTrack?, volume: Float) {
        track ?: return
        runCatching {
            if (track.playState == AudioTrack.PLAYSTATE_PLAYING) {
                track.stop()
            }
            track.reloadStaticData()
            track.setVolume(volume.coerceIn(0f, 1f))
            track.play()
        }
    }

    private fun buildTrack(pcm: ShortArray): AudioTrack? = runCatching {
        val byteSize = pcm.size * 2
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build(),
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(sampleRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build(),
            )
            .setBufferSizeInBytes(byteSize)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(pcm, 0, pcm.size)
        track
    }.getOrNull()

    private fun createTickPcm(): ShortArray {
        val durationMs = 14
        val n = sampleRate * durationMs / 1000
        return ShortArray(n) { i ->
            val t = i.toDouble() / sampleRate
            // Woody mechanical click: fast decaying 920 Hz + 2100 Hz body
            val env = exp(-t * 360.0)
            val s = 0.65 * sin(2.0 * PI * 920.0 * t) + 0.35 * sin(2.0 * PI * 2100.0 * t)
            (s * env * 22000.0).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun createWinPcm(): ShortArray {
        val durationMs = 260
        val n = sampleRate * durationMs / 1000
        return ShortArray(n) { i ->
            val t = i.toDouble() / sampleRate
            // Subtle warm double chime (C5 -> G5)
            val note1 = exp(-t * 14.0) * sin(2.0 * PI * 523.25 * t)
            val t2 = t - 0.085
            val note2 = if (t2 > 0) exp(-t2 * 12.0) * sin(2.0 * PI * 783.99 * t2) else 0.0
            val s = 0.5 * note1 + 0.6 * note2
            (s * 16000.0).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }
}
