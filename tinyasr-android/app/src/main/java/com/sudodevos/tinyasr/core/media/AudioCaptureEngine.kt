package com.sudodevos.tinyasr.core.media

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sqrt

/**
 * Low-latency 16 kHz mono PCM16 AudioRecord capture that simultaneously emits normalized FloatArray
 * chunks for TinyASR, computes live waveform amplitude, and optionally writes a playable WAV file.
 */
class AudioCaptureEngine {
    companion object {
        const val SAMPLE_RATE = 16_000
        const val CHUNK_SAMPLES = 3_200 // 200 ms per chunk for crisp live streaming
    }

    @Volatile private var stopped = false
    @Volatile private var paused = false

    fun setPaused(value: Boolean) {
        paused = value
    }

    fun stop() {
        stopped = true
    }

    @SuppressLint("MissingPermission")
    suspend fun recordLoop(
        outputWavFile: File?,
        onAmplitude: (Float) -> Unit,
        onChunk: suspend (FloatArray, Int) -> Unit
    ): Long = withContext(Dispatchers.IO) {
        stopped = false
        paused = false

        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT
        ).coerceAtLeast(CHUNK_SAMPLES * 4)

        val recorder = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf
        )
        check(recorder.state == AudioRecord.STATE_INITIALIZED) { "AudioRecord failed to initialize" }

        var wavOut: FileOutputStream? = null
        var totalPcmBytes = 0L
        try {
            if (outputWavFile != null) {
                outputWavFile.parentFile?.mkdirs()
                wavOut = FileOutputStream(outputWavFile)
                wavOut.write(ByteArray(44)) // placeholder WAV header
            }

            val shortBuf = ShortArray(CHUNK_SAMPLES)
            val floatBuf = FloatArray(CHUNK_SAMPLES)
            val byteBuf = ByteArray(CHUNK_SAMPLES * 2)

            recorder.startRecording()
            while (isActive && !stopped) {
                val read = recorder.read(shortBuf, 0, shortBuf.size)
                if (read <= 0) continue
                if (paused) {
                    onAmplitude(0f)
                    continue
                }

                var sumSq = 0.0
                for (i in 0 until read) {
                    val s = shortBuf[i]
                    val f = s / 32768f
                    floatBuf[i] = f
                    sumSq += f * f
                    byteBuf[i * 2] = (s.toInt() and 0xFF).toByte()
                    byteBuf[i * 2 + 1] = ((s.toInt() shr 8) and 0xFF).toByte()
                }
                val rms = sqrt(sumSq / read).toFloat().coerceIn(0f, 1f)
                onAmplitude((rms * 4.5f).coerceIn(0f, 1f))

                if (wavOut != null) {
                    wavOut.write(byteBuf, 0, read * 2)
                    totalPcmBytes += read * 2L
                }

                onChunk(floatBuf, read)
            }
        } finally {
            runCatching { recorder.stop() }
            runCatching { recorder.release() }
            runCatching { wavOut?.close() }
            if (outputWavFile != null && totalPcmBytes > 0) {
                runCatching { writeWavHeader(outputWavFile, totalPcmBytes, SAMPLE_RATE, 1, 16) }
            }
        }

        // Return recorded duration in ms
        (totalPcmBytes / 2L) * 1000L / SAMPLE_RATE
    }

    private fun writeWavHeader(file: File, pcmDataLen: Long, sampleRate: Int, channels: Int, bitsPerSample: Int) {
        val totalDataLen = pcmDataLen + 36L
        val byteRate = (sampleRate * channels * bitsPerSample / 8).toLong()
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray())
            putInt(totalDataLen.toInt())
            put("WAVE".toByteArray())
            put("fmt ".toByteArray())
            putInt(16) // PCM chunk size
            putShort(1) // PCM format
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate.toInt())
            putShort((channels * bitsPerSample / 8).toShort())
            putShort(bitsPerSample.toShort())
            put("data".toByteArray())
            putInt(pcmDataLen.toInt())
        }.array()
        RandomAccessFile(file, "rw").use { raf ->
            raf.seek(0)
            raf.write(header)
        }
    }
}
