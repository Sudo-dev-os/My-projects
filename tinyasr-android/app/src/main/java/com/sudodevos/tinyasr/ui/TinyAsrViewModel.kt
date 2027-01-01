package com.sudodevos.tinyasr.ui

import android.app.Application
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sudodevos.tinyasr.TinyAsrApp
import com.sudodevos.tinyasr.core.data.TranscriptEntity
import com.sudodevos.tinyasr.core.engine.ContextBiasConfig
import com.sudodevos.tinyasr.core.engine.DownloadState
import com.sudodevos.tinyasr.core.engine.EngineSettings
import com.sudodevos.tinyasr.core.engine.LidResult
import com.sudodevos.tinyasr.core.engine.ModelCatalog
import com.sudodevos.tinyasr.core.engine.ModelPack
import com.sudodevos.tinyasr.core.engine.TimedWord
import com.sudodevos.tinyasr.core.engine.TranscriptEvent
import com.sudodevos.tinyasr.core.engine.toDisplayText
import com.sudodevos.tinyasr.core.media.AudioCaptureEngine
import com.sudodevos.tinyasr.core.media.MediaDecoder
import com.sudodevos.tinyasr.core.media.RecordingForegroundService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LiveUiState(
    val isRecording: Boolean = false,
    val isPaused: Boolean = false,
    val committedWords: List<TimedWord> = emptyList(),
    val partialText: String = "",
    val eouProbability: Double = 0.0,
    val rtfSpeed: Double = 0.0,
    val elapsedSec: Int = 0,
    val amplitudes: List<Float> = List(32) { 0.06f },
    val activeLang: String = "en",
    val detectedLid: LidResult? = null,
    val statusMessage: String = "Ready — 100% On-Device",
    val error: String? = null
)

data class ImportUiState(
    val isProcessing: Boolean = false,
    val fileName: String = "",
    val progress: Float = 0f,
    val decodedSeconds: Float = 0f,
    val totalSeconds: Float = 0f,
    val rtfSpeed: Double = 0.0,
    val previewWords: List<TimedWord> = emptyList(),
    val status: String = "Select or share any audio or video file",
    val error: String? = null,
    val lastSavedTranscriptId: Long? = null
)

class TinyAsrViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as TinyAsrApp
    private val engine = app.engine
    private val repo = app.modelRepository
    private val dao = app.database.transcriptDao()
    private val json = Json { ignoreUnknownKeys = true }

    val modelStates: StateFlow<Map<String, DownloadState>> = repo.states
    val transcripts: StateFlow<List<TranscriptEntity>> = dao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _settings = MutableStateFlow(EngineSettings())
    val settings: StateFlow<EngineSettings> = _settings.asStateFlow()

    private val _live = MutableStateFlow(LiveUiState())
    val live: StateFlow<LiveUiState> = _live.asStateFlow()

    private val _importState = MutableStateFlow(ImportUiState())
    val importState: StateFlow<ImportUiState> = _importState.asStateFlow()

    private val _selectedLanguage = MutableStateFlow("en")
    val selectedLanguage: StateFlow<String> = _selectedLanguage.asStateFlow()

    private val _bigCores = MutableStateFlow(0)
    val bigCores: StateFlow<Int> = _bigCores.asStateFlow()

    private val _engineVersion = MutableStateFlow(0)
    val engineVersion: StateFlow<Int> = _engineVersion.asStateFlow()

    private val _activeTab = MutableStateFlow("live")
    val activeTab: StateFlow<String> = _activeTab.asStateFlow()

    private val _pendingDetailId = MutableStateFlow<Long?>(null)
    val pendingDetailId: StateFlow<Long?> = _pendingDetailId.asStateFlow()

    private val audioCapture = AudioCaptureEngine()
    private var liveJob: Job? = null
    private var videoLiveJob: Job? = null
    private var importJob: Job? = null
    private var timerJob: Job? = null

    init {
        viewModelScope.launch {
            engine.initializeInfo()
            _bigCores.value = engine.bigCoreCount
            _engineVersion.value = engine.engineVersion
        }
    }

    fun setTab(tab: String) {
        _activeTab.value = tab
    }

    fun openTranscriptDetail(id: Long?) {
        _pendingDetailId.value = id
    }

    fun selectLanguage(lang: String) {
        _selectedLanguage.value = lang
        _live.update { it.copy(activeLang = lang) }
    }

    fun updateBeamWidth(beam: Int) {
        _settings.update { it.copy(beamWidth = beam) }
    }

    fun updateLowCpu(lowCpu: Boolean) {
        _settings.update { it.copy(lowCpu = lowCpu) }
    }

    fun updateAutoDetect(enabled: Boolean) {
        _settings.update { it.copy(autoDetectLanguage = enabled) }
    }

    fun updateContextBias(bias: ContextBiasConfig) {
        _settings.update { it.copy(contextBias = bias) }
    }

    fun downloadPack(pack: ModelPack) {
        viewModelScope.launch {
            repo.downloadPack(pack)
        }
    }

    fun downloadCoreBundle() {
        viewModelScope.launch {
            repo.ensureCoreComponents()
        }
    }

    fun deletePack(pack: ModelPack) {
        repo.deletePack(pack)
    }

    fun importLocalModel(uri: Uri) {
        viewModelScope.launch {
            val name = queryFileName(uri) ?: "imported_model.tzf"
            val result = repo.importLocalModel(uri, name)
            _live.update {
                it.copy(
                    statusMessage = if (result.isSuccess) "Imported $name" else "Import failed",
                    error = result.exceptionOrNull()?.message
                )
            }
        }
    }

    private suspend fun ensureReadyForLanguage(lang: String): Result<String> {
        val vad = repo.getVadFile() ?: run {
            repo.downloadPack(ModelCatalog.coreComponents.first { it.id == "silero-vad" })
            repo.getVadFile()
        } ?: return Result.failure(IllegalStateException("Silero VAD missing — download it in Models tab"))

        val para = repo.getParaFile()
        val pack = ModelCatalog.findPackForLanguage(lang)
            ?: return Result.failure(IllegalStateException("No model pack found for language '$lang'"))
        val asrFile = repo.fileFor(pack)
        if (!asrFile.exists()) {
            return Result.failure(IllegalStateException("Download the '${pack.primaryLabel()}' pack in Models tab first"))
        }

        val loaded = engine.ensureModelLoaded(pack.id, asrFile, vad, para, _settings.value.threads)
        return loaded.map { langs ->
            langs.firstOrNull { it.equals(lang, ignoreCase = true) }
                ?: langs.firstOrNull { it.startsWith(lang.substringBefore('-'), ignoreCase = true) }
                ?: langs.first()
        }
    }

    fun startLiveRecording(isVideoMode: Boolean = false) {
        if (_live.value.isRecording) return
        val lang = _selectedLanguage.value
        val outputFile = if (!isVideoMode) {
            File(app.filesDir, "recordings/rec_${System.currentTimeMillis()}.wav")
        } else null

        val targetJob = viewModelScope.launch {
            _live.update {
                it.copy(
                    isRecording = true,
                    isPaused = false,
                    committedWords = emptyList(),
                    partialText = "",
                    eouProbability = 0.0,
                    elapsedSec = 0,
                    error = null,
                    statusMessage = "Loading model..."
                )
            }

            val resolvedLang = ensureReadyForLanguage(lang).getOrElse { err ->
                _live.update {
                    it.copy(isRecording = false, error = err.message, statusMessage = "Model required")
                }
                return@launch
            }

            if (!isVideoMode) RecordingForegroundService.start(app)

            val session = runCatching {
                engine.startSession(resolvedLang, _settings.value)
            }.getOrElse { err ->
                if (!isVideoMode) RecordingForegroundService.stop(app)
                _live.update { it.copy(isRecording = false, error = err.message) }
                return@launch
            }

            _live.update { it.copy(activeLang = resolvedLang, statusMessage = "Listening · $resolvedLang") }
            val startMs = System.currentTimeMillis()
            timerJob?.cancel()
            timerJob = viewModelScope.launch {
                while (_live.value.isRecording) {
                    val sec = ((System.currentTimeMillis() - startMs) / 1000L).toInt()
                    _live.update { it.copy(elapsedSec = sec) }
                    kotlinx.coroutines.delay(500L)
                }
            }

            val committed = mutableListOf<TimedWord>()
            val durationMs = try {
                audioCapture.recordLoop(
                    outputWavFile = outputFile,
                    onAmplitude = { amp ->
                        _live.update { st ->
                            val next = (st.amplitudes.drop(1) + amp)
                            st.copy(amplitudes = next)
                        }
                    },
                    onChunk = { pcm, len ->
                        val (events, rtf) = engine.pushSessionAudio(session, pcm, len)
                        applyEvents(events, committed, rtf)
                    }
                )
            } finally {
                val finalEvents = runCatching { engine.finishSession(session) }.getOrDefault(emptyList())
                applyEvents(finalEvents, committed, _live.value.rtfSpeed)
                timerJob?.cancel()
                if (!isVideoMode) RecordingForegroundService.stop(app)
            }

            val finalText = committed.toDisplayText()
            _live.update {
                it.copy(
                    isRecording = false,
                    isPaused = false,
                    partialText = "",
                    committedWords = committed.toList(),
                    statusMessage = "Saved on-device"
                )
            }

            if (!isVideoMode && finalText.isNotBlank()) {
                val stamp = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date())
                dao.insert(
                    TranscriptEntity(
                        title = "Voice Note · $stamp",
                        text = finalText,
                        wordsJson = json.encodeToString(committed),
                        language = resolvedLang,
                        sourceType = "AUDIO",
                        mediaPath = outputFile?.takeIf { it.exists() }?.absolutePath,
                        durationMs = durationMs,
                        rtfSpeed = _live.value.rtfSpeed.toFloat()
                    )
                )
            }
        }

        if (isVideoMode) videoLiveJob = targetJob else liveJob = targetJob
    }

    fun togglePauseLive() {
        val next = !_live.value.isPaused
        audioCapture.setPaused(next)
        _live.update {
            it.copy(isPaused = next, statusMessage = if (next) "Paused" else "Listening · ${it.activeLang}")
        }
    }

    fun stopLiveRecording() {
        audioCapture.stop()
    }

    fun saveVideoTranscript(videoPath: String, durationMs: Long) {
        viewModelScope.launch {
            val words = _live.value.committedWords
            val text = words.toDisplayText()
            if (text.isNotBlank()) {
                val stamp = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date())
                dao.insert(
                    TranscriptEntity(
                        title = "Video Capture · $stamp",
                        text = text,
                        wordsJson = json.encodeToString(words),
                        language = _live.value.activeLang,
                        sourceType = "VIDEO",
                        mediaPath = videoPath,
                        durationMs = durationMs,
                        rtfSpeed = _live.value.rtfSpeed.toFloat()
                    )
                )
            }
        }
    }

    private fun applyEvents(
        events: List<TranscriptEvent>,
        committed: MutableList<TimedWord>,
        rtf: Double
    ) {
        var partial = _live.value.partialText
        var eou = _live.value.eouProbability
        for (ev in events) {
            when (ev) {
                is TranscriptEvent.Commit -> {
                    committed.addAll(ev.words)
                    partial = ""
                }
                is TranscriptEvent.Replace -> {
                    committed.clear()
                    committed.addAll(ev.words)
                    partial = ""
                }
                is TranscriptEvent.Partial -> {
                    partial = (ev.open + ev.tail).toDisplayText()
                }
                is TranscriptEvent.Eou -> {
                    eou = ev.probability
                }
            }
        }
        _live.update {
            it.copy(
                committedWords = committed.toList(),
                partialText = partial,
                eouProbability = eou,
                rtfSpeed = if (rtf > 0.1) rtf else it.rtfSpeed
            )
        }
    }

    fun transcribeMediaUri(uri: Uri) {
        if (_importState.value.isProcessing) return
        _activeTab.value = "import"

        importJob = viewModelScope.launch {
            val fileName = queryFileName(uri) ?: "Imported Media"
            _importState.value = ImportUiState(
                isProcessing = true,
                fileName = fileName,
                status = "Preparing decoder..."
            )

            val lang = _selectedLanguage.value
            val resolvedLang = ensureReadyForLanguage(lang).getOrElse { err ->
                _importState.update {
                    it.copy(isProcessing = false, error = err.message, status = "Model required")
                }
                return@launch
            }

            // Optional TinyLID auto-detection on first 20 seconds when enabled
            val finalLang = if (_settings.value.autoDetectLanguage && repo.getLidFile() != null) {
                val lidOk = engine.ensureLidLoaded(repo.getLidFile()!!, repo.getVadFile(), _settings.value.threads)
                if (lidOk) {
                    val sampleBuf = ArrayList<Float>(16_000 * 20)
                    runCatching {
                        MediaDecoder.decodeTo16kMono(app, uri) { chunk, len ->
                            if (sampleBuf.size < 16_000 * 20) {
                                val take = minOf(len, 16_000 * 20 - sampleBuf.size)
                                for (i in 0 until take) sampleBuf.add(chunk[i])
                            }
                        }
                    }
                    val candidates = repo.buildLidCandidates(listOf(lang))
                    val detected = if (sampleBuf.size > 16_000) {
                        engine.detectLanguage(sampleBuf.toFloatArray(), candidates)
                    } else null
                    if (detected != null && detected.probability > 0.35f) {
                        ensureReadyForLanguage(detected.lang).getOrDefault(resolvedLang)
                    } else resolvedLang
                } else resolvedLang
            } else resolvedLang

            val fh = runCatching { engine.startFileJob(finalLang, _settings.value) }.getOrElse { err ->
                _importState.update { it.copy(isProcessing = false, error = err.message) }
                return@launch
            }

            val allWords = mutableListOf<TimedWord>()
            val wallStart = System.nanoTime()
            var durationMs = 0L

            try {
                _importState.update { it.copy(status = "Transcribing ($finalLang)...") }
                val summary = MediaDecoder.decodeTo16kMono(
                    context = app,
                    uri = uri,
                    onDurationKnown = { dur ->
                        durationMs = dur
                        _importState.update { it.copy(totalSeconds = dur / 1000f) }
                    },
                    onChunk = { chunk, len ->
                        val (words, prog, posSec) = engine.pushFileAndDrain(fh, chunk, len)
                        if (words.isNotEmpty()) allWords.addAll(words)
                        val wallSec = (System.nanoTime() - wallStart) / 1e9
                        val rtf = if (wallSec > 0.05) posSec / wallSec else 0.0
                        _importState.update {
                            it.copy(
                                progress = if (it.totalSeconds > 0f) (posSec / it.totalSeconds).coerceIn(0f, 0.99f) else prog,
                                decodedSeconds = posSec,
                                rtfSpeed = rtf,
                                previewWords = allWords.toList()
                            )
                        }
                    }
                )
                durationMs = summary.durationMs
                val tail = engine.finishFileAndDrain(fh)
                if (tail.isNotEmpty()) allWords.addAll(tail)

                val text = allWords.toDisplayText()
                val wallSec = (System.nanoTime() - wallStart) / 1e9
                val finalRtf = if (wallSec > 0.05) (durationMs / 1000.0) / wallSec else 0.0

                val savedId = dao.insert(
                    TranscriptEntity(
                        title = fileName.substringBeforeLast('.'),
                        text = text,
                        wordsJson = json.encodeToString(allWords),
                        language = finalLang,
                        sourceType = "IMPORT",
                        mediaPath = uri.toString(),
                        durationMs = durationMs,
                        rtfSpeed = finalRtf.toFloat()
                    )
                )

                _importState.update {
                    it.copy(
                        isProcessing = false,
                        progress = 1f,
                        decodedSeconds = durationMs / 1000f,
                        totalSeconds = durationMs / 1000f,
                        rtfSpeed = finalRtf,
                        previewWords = allWords.toList(),
                        status = "Completed & saved!",
                        lastSavedTranscriptId = savedId
                    )
                }
            } catch (t: Throwable) {
                engine.abortFile(fh)
                _importState.update {
                    it.copy(isProcessing = false, error = t.message ?: "Transcription failed", status = "Failed")
                }
            }
        }
    }

    fun updateTranscriptText(entity: TranscriptEntity, newText: String) {
        viewModelScope.launch {
            dao.update(entity.copy(text = newText))
        }
    }

    fun deleteTranscript(entity: TranscriptEntity) {
        viewModelScope.launch {
            dao.delete(entity)
        }
    }

    fun parseWords(entity: TranscriptEntity): List<TimedWord> =
        runCatching { json.decodeFromString<List<TimedWord>>(entity.wordsJson) }.getOrDefault(emptyList())

    private suspend fun queryFileName(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            app.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
    }

    override fun onCleared() {
        super.onCleared()
        audioCapture.stop()
        viewModelScope.launch { engine.release() }
    }
}
