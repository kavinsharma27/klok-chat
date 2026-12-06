package com.klokchat.api.core.audio

import android.annotation.SuppressLint
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.media.audiofx.AcousticEchoCanceler
import android.util.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Bidirectional PCM audio engine for Gemini 4 Live:
 * - Captures 16 kHz mono PCM16 mic input with Acoustic Echo Cancellation.
 * - Plays back 24 kHz mono PCM16 assistant voice audio via AudioTrack.
 */
class LiveAudioEngine {
    private var audioRecord: AudioRecord? = null
    private var audioTrack: AudioTrack? = null
    private var echoCanceler: AcousticEchoCanceler? = null
    private var captureJob: Job? = null

    @SuppressLint("MissingPermission")
    fun startCapture(scope: CoroutineScope, onBase64Chunk: (String) -> Unit) {
        stop()
        val inputRate = 16_000
        val minInBuf = AudioRecord.getMinBufferSize(
            inputRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(3200)

        val record = AudioRecord(
            MediaRecorder.AudioSource.VOICE_COMMUNICATION,
            inputRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minInBuf
        )
        if (AcousticEchoCanceler.isAvailable()) {
            echoCanceler = AcousticEchoCanceler.create(record.audioSessionId)?.apply { enabled = true }
        }
        record.startRecording()
        audioRecord = record

        val outputRate = 24_000
        val minOutBuf = AudioTrack.getMinBufferSize(
            outputRate,
            AudioFormat.CHANNEL_OUT_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(4800)

        audioTrack = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(outputRate)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(minOutBuf)
            .setTransferMode(AudioTrack.MODE_STREAM)
            .build()
            .apply { play() }

        captureJob = scope.launch(Dispatchers.IO) {
            val buffer = ByteArray(minInBuf)
            while (isActive) {
                val read = record.read(buffer, 0, buffer.size)
                if (read > 0) {
                    val encoded = Base64.encodeToString(buffer.copyOf(read), Base64.NO_WRAP)
                    onBase64Chunk(encoded)
                }
            }
        }
    }

    fun playPcmBase64(pcmBase64: String) {
        val bytes = runCatching { Base64.decode(pcmBase64, Base64.DEFAULT) }.getOrNull() ?: return
        runCatching { audioTrack?.write(bytes, 0, bytes.size) }
    }

    fun stop() {
        captureJob?.cancel()
        captureJob = null
        runCatching { echoCanceler?.release() }
        echoCanceler = null
        runCatching {
            audioRecord?.stop()
            audioRecord?.release()
        }
        audioRecord = null
        runCatching {
            audioTrack?.stop()
            audioTrack?.release()
        }
        audioTrack = null
    }
}
