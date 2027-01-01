package com.sudodevos.tinyasr.core.engine

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedInputStream
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import java.util.zip.GZIPInputStream

sealed interface DownloadState {
    data object Idle : DownloadState
    data class Downloading(val progress: Float, val bytesRead: Long) : DownloadState
    data object Ready : DownloadState
    data class Error(val message: String) : DownloadState
}

class ModelRepository(private val context: Context) {
    private val modelsDir = File(context.filesDir, "models").apply { mkdirs() }
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val _states = MutableStateFlow<Map<String, DownloadState>>(emptyMap())
    val states: StateFlow<Map<String, DownloadState>> = _states.asStateFlow()

    init {
        refreshInstalledStates()
    }

    fun refreshInstalledStates() {
        val map = mutableMapOf<String, DownloadState>()
        for (pack in ModelCatalog.allPacks) {
            val f = fileFor(pack)
            map[pack.id] = if (f.exists() && f.length() > 1024L) DownloadState.Ready else DownloadState.Idle
        }
        _states.value = map
    }

    fun fileFor(pack: ModelPack): File = File(modelsDir, pack.fileName)
    fun fileById(id: String): File? = ModelCatalog.allPacks.firstOrNull { it.id == id }?.let(::fileFor)

    fun isInstalled(packId: String): Boolean = _states.value[packId] is DownloadState.Ready

    fun getDownloadedSpeechPacks(): List<ModelPack> =
        ModelCatalog.speechPacks.filter { fileFor(it).exists() && fileFor(it).length() > 1024L }

    fun getCustomImportedModels(): List<File> =
        modelsDir.listFiles()?.filter { it.name.endsWith(".tzf") && ModelCatalog.speechPacks.none { p -> p.fileName == it.name } }
            ?: emptyList()

    fun getVadFile(): File? = fileById("silero-vad")?.takeIf { it.exists() && it.length() > 1024L }
    fun getLidFile(): File? = fileById("tinylid")?.takeIf { it.exists() && it.length() > 1024L }
    fun getParaFile(): File? = fileById("tinypar")?.takeIf { it.exists() && it.length() > 1024L }

    fun buildLidCandidates(preferred: List<String> = emptyList()): List<String> {
        val downloadedLangs = getDownloadedSpeechPacks().flatMap { it.languages }.distinct()
        val seen = linkedSetOf<String>()
        for (c in preferred) {
            if (downloadedLangs.contains(c)) seen.add(c)
        }
        for (c in downloadedLangs) {
            // Keep one variant per base language except Kurdish (tinylid distinguishes Sorani/Kurmanji)
            if (c.startsWith("ku-")) {
                seen.add("ku")
            } else {
                val base = c.substringBefore('-')
                if (seen.none { it.substringBefore('-') == base }) {
                    seen.add(c)
                }
            }
        }
        return seen.toList()
    }

    suspend fun downloadPack(pack: ModelPack): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            _states.update { it + (pack.id to DownloadState.Downloading(0f, 0L)) }
            val target = fileFor(pack)
            val tmp = File(modelsDir, "${pack.fileName}.tmp")

            val req = Request.Builder().url(pack.url).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code} downloading ${pack.id}")
                val body = resp.body ?: error("Empty response body")
                val total = body.contentLength()
                val rawStream = BufferedInputStream(body.byteStream(), 32 * 1024)
                val input = if (pack.url.endsWith(".gz")) GZIPInputStream(rawStream, 32 * 1024) else rawStream

                var bytesOut = 0L
                var lastEmit = 0L
                val buf = ByteArray(32 * 1024)
                input.use { stream ->
                    FileOutputStream(tmp).use { out ->
                        while (true) {
                            val r = stream.read(buf)
                            if (r <= 0) break
                            out.write(buf, 0, r)
                            bytesOut += r
                            val now = System.currentTimeMillis()
                            if (now - lastEmit > 120L) {
                                lastEmit = now
                                val estTotal = if (total > 0) (total * 1.35f) else (pack.approxSizeMb * 1024f * 1024f * 1.25f)
                                val p = (bytesOut / estTotal).coerceIn(0f, 0.98f)
                                _states.update { it + (pack.id to DownloadState.Downloading(p, bytesOut)) }
                            }
                        }
                    }
                }
            }
            if (target.exists()) target.delete()
            check(tmp.renameTo(target)) { "Failed to finalize ${target.name}" }
            _states.update { it + (pack.id to DownloadState.Ready) }
            target
        }.onFailure { err ->
            _states.update { it + (pack.id to DownloadState.Error(err.message ?: "Download failed")) }
        }
    }

    suspend fun ensureCoreComponents(): Boolean = withContext(Dispatchers.IO) {
        var ok = true
        for (core in ModelCatalog.coreComponents) {
            if (!isInstalled(core.id)) {
                ok = downloadPack(core).isSuccess && ok
            }
        }
        ok
    }

    suspend fun importLocalModel(uri: Uri, suggestedName: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val isGz = suggestedName.endsWith(".gz", ignoreCase = true)
            val cleanBase = suggestedName
                .removeSuffix(".gz")
                .removeSuffix(".GZ")
                .let { if (it.endsWith(".tzf", ignoreCase = true)) it else "$it.tzf" }
            val dest = File(modelsDir, cleanBase)
            val tmp = File(modelsDir, "$cleanBase.tmp")

            val raw = context.contentResolver.openInputStream(uri) ?: error("Cannot open selected file")
            val buffered = BufferedInputStream(raw, 32 * 1024)
            val input = if (isGz) GZIPInputStream(buffered, 32 * 1024) else buffered
            input.use { stream ->
                FileOutputStream(tmp).use { out ->
                    stream.copyTo(out, 32 * 1024)
                }
            }
            if (dest.exists()) dest.delete()
            check(tmp.renameTo(dest)) { "Failed to move imported model" }
            refreshInstalledStates()
            dest
        }
    }

    fun deletePack(pack: ModelPack) {
        val f = fileFor(pack)
        if (f.exists()) f.delete()
        _states.update { it + (pack.id to DownloadState.Idle) }
    }
}
