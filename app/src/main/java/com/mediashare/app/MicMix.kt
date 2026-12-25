package com.mediashare.app

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import com.pedro.encoder.input.audio.CustomAudioEffect

// Menambahkan suara mikrofon ke suara game (PCM 16-bit stereo 44100)
class MicMix : CustomAudioEffect() {
    @Volatile var muted = false
    private var record: AudioRecord? = null

    @SuppressLint("MissingPermission")
    fun start() {
        val size = AudioRecord.getMinBufferSize(44100, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT)
        record = AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION, 44100,
            AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, maxOf(size * 2, 16384))
            .also { it.startRecording() }
    }

    @Synchronized
    override fun process(pcmBuffer: ByteArray): ByteArray {
        val mic = ShortArray(pcmBuffer.size / 4)
        val count = record?.read(mic, 0, mic.size, AudioRecord.READ_NON_BLOCKING) ?: 0
        if (muted) return pcmBuffer
        for (i in 0 until maxOf(count, 0)) {
            for (channel in 0..1) {
                val at = i * 4 + channel * 2
                val game = ((pcmBuffer[at + 1].toInt() shl 8) or (pcmBuffer[at].toInt() and 255)).toShort()
                val mixed = (game + mic[i]).coerceIn(-32768, 32767)
                pcmBuffer[at] = mixed.toByte()
                pcmBuffer[at + 1] = (mixed shr 8).toByte()
            }
        }
        return pcmBuffer
    }

    @Synchronized
    fun release() {
        record?.release()
        record = null
    }
}
