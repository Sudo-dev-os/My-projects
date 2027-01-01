package com.sudodevos.tinyasr.core.engine

import android.util.Log
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.util.concurrent.Executors

/**
 * High-performance single-thread-affine wrapper over TinyASR's Rust native engine.
 * All inference executes on a dedicated high-priority thread pinned to the device's big cores.
 */
class TinyAsrEngine {
    private val tag = "TinyAsrEngine"
    private val json = Json { ignoreUnknownKeys = true }

    private val inferenceDispatcher = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "TinyASR-BigCore").apply {
            priority = Thread.MAX_PRIORITY
            isDaemon = true
        }
    }.asCoroutineDispatcher()

    @Volatile private var loadedPackId: String? = null
    @Volatile private var modelsHandle: Long = 0L
    @Volatile private var lidHandle: Long = 0L
    @Volatile var loadedLanguages: List<String> = emptyList()
        private set
    @Volatile var bigCoreCount: Int = 0
        private set
    @Volatile var engineVersion: Int = 0
        private set

    suspend fun initializeInfo() = withContext(inferenceDispatcher) {
        try {
            engineVersion = TinyAsrNative.nativeVersion()
            bigCoreCount = TinyAsrNative.nativePinToBigCores()
        } catch (t: Throwable) {
            Log.e(tag, "Native library init failed", t)
        }
    }

    suspend fun ensureModelLoaded(
        packId: String,
        asrFile: File,
        vadFile: File,
        paraFile: File?,
        threads: Int = 0
    ): Result<List<String>> = withContext(inferenceDispatcher) {
        runCatching {
            if (loadedPackId == packId && modelsHandle != 0L) {
                return@runCatching loadedLanguages
            }
            if (modelsHandle != 0L) {
                TinyAsrNative.nativeFreeModels(modelsHandle)
                modelsHandle = 0L
                loadedPackId = null
                loadedLanguages = emptyList()
            }
            val handle = TinyAsrNative.nativeLoadModels(
                asrFile.absolutePath,
                vadFile.absolutePath,
                paraFile?.takeIf { it.exists() }?.absolutePath,
                threads
            )
            check(handle != 0L) { "nativeLoadModels returned 0" }
            modelsHandle = handle
            loadedPackId = packId
            loadedLanguages = TinyAsrNative.nativeGetLanguages(handle).toList()
            loadedLanguages
        }
    }

    suspend fun ensureLidLoaded(lidFile: File, vadFile: File?, threads: Int = 0): Boolean =
        withContext(inferenceDispatcher) {
            if (lidHandle != 0L) return@withContext true
            if (!lidFile.exists()) return@withContext false
            lidHandle = TinyAsrNative.nativeLidLoad(
                lidFile.absolutePath,
                vadFile?.takeIf { it.exists() }?.absolutePath,
                threads
            )
            lidHandle != 0L
        }

    suspend fun detectLanguage(pcm16k: FloatArray, candidates: List<String>): LidResult? =
        withContext(inferenceDispatcher) {
            if (lidHandle == 0L || pcm16k.isEmpty()) return@withContext null
            val csv = if (candidates.isEmpty()) null else candidates.joinToString(",")
            val raw = TinyAsrNative.nativeLidDetect(lidHandle, pcm16k, pcm16k.size, csv)
            if (raw.isBlank()) return@withContext null
            runCatching {
                val obj = json.parseToJsonElement(raw).jsonObject
                val lang = obj["lang"]?.jsonPrimitive?.content ?: return@runCatching null
                val p = obj["p"]?.jsonPrimitive?.floatOrNull ?: 0f
                LidResult(lang, p)
            }.getOrNull()
        }

    suspend fun startSession(lang: String, settings: EngineSettings): Long =
        withContext(inferenceDispatcher) {
            check(modelsHandle != 0L) { "No speech model loaded" }
            val session = TinyAsrNative.nativeSessionNew(
                modelsHandle,
                lang,
                settings.beamWidth,
                settings.lowCpu
            )
            check(session != 0L) { "Failed to start live session for $lang" }
            if (settings.contextBias.isActive) {
                TinyAsrNative.nativeSessionSetContext(
                    session,
                    settings.contextBias.title.ifBlank { null },
                    settings.contextBias.description.ifBlank { null },
                    settings.contextBias.caption.ifBlank { null },
                    settings.contextBias.score
                )
            }
            session
        }

    suspend fun pushSessionAudio(session: Long, pcm: FloatArray, length: Int = pcm.size): Pair<List<TranscriptEvent>, Double> =
        withContext(inferenceDispatcher) {
            val t0 = System.nanoTime()
            val raw = TinyAsrNative.nativeSessionPush(session, pcm, length)
            val elapsedSec = (System.nanoTime() - t0) / 1e9
            val audioSec = length / 16000.0
            val rtf = if (elapsedSec > 1e-6) audioSec / elapsedSec else 0.0
            parseSessionEvents(raw) to rtf
        }

    suspend fun finishSession(session: Long): List<TranscriptEvent> =
        withContext(inferenceDispatcher) {
            val raw = TinyAsrNative.nativeSessionFinish(session)
            TinyAsrNative.nativeSessionFree(session)
            parseSessionEvents(raw)
        }

    suspend fun abortSession(session: Long) = withContext(inferenceDispatcher) {
        if (session != 0L) {
            TinyAsrNative.nativeSessionFree(session)
        }
    }

    suspend fun startFileJob(lang: String, settings: EngineSettings): Long =
        withContext(inferenceDispatcher) {
            check(modelsHandle != 0L) { "No speech model loaded" }
            val fh = TinyAsrNative.nativeFileNew(modelsHandle, lang, settings.beamWidth)
            check(fh != 0L) { "Failed to start file transcription for $lang" }
            if (settings.contextBias.isActive) {
                TinyAsrNative.nativeFileSetContext(
                    fh,
                    settings.contextBias.title.ifBlank { null },
                    settings.contextBias.description.ifBlank { null },
                    settings.contextBias.caption.ifBlank { null },
                    settings.contextBias.score
                )
            }
            fh
        }

    suspend fun pushFileAndDrain(
        fh: Long,
        pcm: FloatArray,
        length: Int
    ): Triple<List<TimedWord>, Float, Float> = withContext(inferenceDispatcher) {
        TinyAsrNative.nativeFilePush(fh, pcm, length)
        val out = mutableListOf<TimedWord>()
        while (true) {
            val piece = TinyAsrNative.nativeFileNext(fh) ?: break
            out += parseWordArray(piece)
        }
        Triple(out, TinyAsrNative.nativeFileProgress(fh), TinyAsrNative.nativeFilePosition(fh))
    }

    suspend fun finishFileAndDrain(fh: Long): List<TimedWord> = withContext(inferenceDispatcher) {
        TinyAsrNative.nativeFileFinish(fh)
        val out = mutableListOf<TimedWord>()
        while (true) {
            val piece = TinyAsrNative.nativeFileNext(fh) ?: break
            out += parseWordArray(piece)
        }
        TinyAsrNative.nativeFileFree(fh)
        out
    }

    suspend fun abortFile(fh: Long) = withContext(inferenceDispatcher) {
        if (fh != 0L) TinyAsrNative.nativeFileFree(fh)
    }

    suspend fun release() = withContext(inferenceDispatcher) {
        if (modelsHandle != 0L) {
            TinyAsrNative.nativeFreeModels(modelsHandle)
            modelsHandle = 0L
        }
        if (lidHandle != 0L) {
            TinyAsrNative.nativeLidFree(lidHandle)
            lidHandle = 0L
        }
        loadedPackId = null
        loadedLanguages = emptyList()
    }

    companion object {
        private val parserJson = Json { ignoreUnknownKeys = true }

        fun parseSessionEvents(raw: String): List<TranscriptEvent> {
            if (raw.isBlank() || raw == "[]") return emptyList()
            val result = mutableListOf<TranscriptEvent>()
            runCatching {
                val arr = parserJson.parseToJsonElement(raw).jsonArray
                for (el in arr) {
                    val obj = el.jsonObject
                    when (obj["type"]?.jsonPrimitive?.content) {
                        "commit" -> {
                            val words = obj["words"]?.jsonArray?.let(::parseWordElements) ?: emptyList()
                            if (words.isNotEmpty()) result += TranscriptEvent.Commit(words)
                        }
                        "replace" -> {
                            val words = obj["words"]?.jsonArray?.let(::parseWordElements) ?: emptyList()
                            result += TranscriptEvent.Replace(words)
                        }
                        "partial" -> {
                            val open = obj["open"]?.jsonArray?.let(::parseWordElements) ?: emptyList()
                            val tail = obj["tail"]?.jsonArray?.let(::parseWordElements) ?: emptyList()
                            result += TranscriptEvent.Partial(open, tail)
                        }
                        "eou" -> {
                            val at = obj["at"]?.jsonPrimitive?.doubleOrNull ?: 0.0
                            val p = obj["p"]?.jsonPrimitive?.doubleOrNull ?: 0.0
                            result += TranscriptEvent.Eou(at, p)
                        }
                    }
                }
            }
            return result
        }

        fun parseWordArray(raw: String): List<TimedWord> {
            if (raw.isBlank() || raw == "[]") return emptyList()
            return runCatching {
                parseWordElements(parserJson.parseToJsonElement(raw).jsonArray)
            }.getOrDefault(emptyList())
        }

        private fun parseWordElements(arr: JsonArray): List<TimedWord> {
            val out = ArrayList<TimedWord>(arr.size)
            for (item in arr) {
                val obj = item as? JsonObject ?: continue
                val text = obj["text"]?.jsonPrimitive?.content ?: continue
                val start = obj["start"]?.jsonPrimitive?.doubleOrNull ?: 0.0
                val end = obj["end"]?.jsonPrimitive?.doubleOrNull ?: start
                val join = obj["join"]?.jsonPrimitive?.booleanOrNull ?: false
                out += TimedWord(text = text, start = start, end = end, join = join)
            }
            return out
        }
    }
}
