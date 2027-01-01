package com.sudodevos.tinyasr.core.media

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteOrder

/**
 * Decodes any Android-supported audio or video container (MP4, MKV, MOV, WebM, MP3, M4A, AAC, OGG, FLAC, WAV)
 * into bounded 16 kHz mono FloatArray chunks using hardware-accelerated MediaExtractor + MediaCodec.
 */
object MediaDecoder {
    const val TARGET_SAMPLE_RATE = 16_000

    data class DecodeSummary(
        val durationMs: Long,
        val totalSamples16k: Long
    )

    suspend fun decodeTo16kMono(
        context: Context,
        uri: Uri,
        onDurationKnown: (Long) -> Unit = {},
        onChunk: suspend (FloatArray, Int) -> Unit
    ): DecodeSummary = withContext(Dispatchers.IO) {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        try {
            extractor.setDataSource(context, uri, null)
            var audioTrackIndex = -1
            var inputFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    inputFormat = fmt
                    break
                }
            }
            check(audioTrackIndex >= 0 && inputFormat != null) { "No audio track found in selected file" }

            extractor.selectTrack(audioTrackIndex)
            val mime = inputFormat.getString(MediaFormat.KEY_MIME)!!
            val durationUs = if (inputFormat.containsKey(MediaFormat.KEY_DURATION)) {
                inputFormat.getLong(MediaFormat.KEY_DURATION)
            } else 0L
            onDurationKnown(durationUs / 1000L)

            var srcRate = if (inputFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else TARGET_SAMPLE_RATE
            var srcChannels = if (inputFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else 1

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(inputFormat, null, null, 0)
            codec.start()

            val bufferInfo = MediaCodec.BufferInfo()
            var inputEos = false
            var outputEos = false
            var totalSamples = 0L
            var resamplerPos = 0.0
            val outAccum = FloatArray(16_000) // emit 1-second chunks
            var outLen = 0

            while (!outputEos) {
                if (!inputEos) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx)!!
                        val sampleSize = extractor.readSampleData(inBuf, 0)
                        if (sampleSize < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputEos = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sampleSize, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val fmt = codec.outputFormat
                        if (fmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            srcRate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (fmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            srcChannels = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                        }
                    }
                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            val shortBuf = outBuf.order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            val totalShorts = shortBuf.remaining()
                            val frameCount = totalShorts / srcChannels.coerceAtLeast(1)

                            if (frameCount > 0) {
                                val mono = FloatArray(frameCount)
                                for (f in 0 until frameCount) {
                                    var sum = 0f
                                    for (c in 0 until srcChannels) {
                                        sum += shortBuf.get(f * srcChannels + c) / 32768f
                                    }
                                    mono[f] = sum / srcChannels
                                }

                                val resampled = resampleLinear(mono, srcRate, TARGET_SAMPLE_RATE, resamplerPos)
                                resamplerPos = resampled.nextOffset
                                for (s in resampled.samples) {
                                    outAccum[outLen++] = s
                                    totalSamples++
                                    if (outLen == outAccum.size) {
                                        onChunk(outAccum.copyOf(outLen), outLen)
                                        outLen = 0
                                    }
                                }
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputEos = true
                        }
                    }
                }
            }

            if (outLen > 0) {
                onChunk(outAccum.copyOf(outLen), outLen)
            }

            DecodeSummary(
                durationMs = if (durationUs > 0) durationUs / 1000L else totalSamples * 1000L / TARGET_SAMPLE_RATE,
                totalSamples16k = totalSamples
            )
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    data class ResampleResult(val samples: FloatArray, val nextOffset: Double)

    fun resampleLinear(
        input: FloatArray,
        srcRate: Int,
        dstRate: Int,
        startOffset: Double = 0.0
    ): ResampleResult {
        if (input.isEmpty() || srcRate <= 0 || dstRate <= 0) {
            return ResampleResult(FloatArray(0), 0.0)
        }
        if (srcRate == dstRate) {
            return ResampleResult(input, 0.0)
        }
        val ratio = srcRate.toDouble() / dstRate.toDouble()
        val estSize = ((input.size - startOffset) / ratio).toInt().coerceAtLeast(0) + 1
        val out = FloatArray(estSize)
        var pos = startOffset
        var n = 0
        while (pos < input.size - 1 && n < out.size) {
            val i0 = pos.toInt()
            val frac = (pos - i0).toFloat()
            out[n++] = input[i0] * (1f - frac) + input[i0 + 1] * frac
            pos += ratio
        }
        val nextOffset = (pos - input.size).coerceAtLeast(0.0)
        return ResampleResult(out.copyOf(n), nextOffset)
    }
}
