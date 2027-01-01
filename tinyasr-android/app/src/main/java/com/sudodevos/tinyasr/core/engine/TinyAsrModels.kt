package com.sudodevos.tinyasr.core.engine

import kotlinx.serialization.Serializable

@Serializable
data class TimedWord(
    val text: String,
    val start: Double = 0.0,
    val end: Double = 0.0,
    val join: Boolean = false
)

sealed interface TranscriptEvent {
    data class Commit(val words: List<TimedWord>) : TranscriptEvent
    data class Replace(val words: List<TimedWord>) : TranscriptEvent
    data class Partial(val open: List<TimedWord>, val tail: List<TimedWord>) : TranscriptEvent
    data class Eou(val at: Double, val probability: Double) : TranscriptEvent
}

data class ContextBiasConfig(
    val title: String = "",
    val description: String = "",
    val caption: String = "",
    val score: Float = 1.5f
) {
    val isActive: Boolean
        get() = title.isNotBlank() || description.isNotBlank() || caption.isNotBlank()
}

data class EngineSettings(
    val beamWidth: Int = 4,          // 4 = best accuracy, 1 = fastest greedy
    val lowCpu: Boolean = false,
    val threads: Int = 0,            // 0 = auto (pinned big cores)
    val autoDetectLanguage: Boolean = true,
    val contextBias: ContextBiasConfig = ContextBiasConfig()
)

data class LidResult(
    val lang: String,
    val probability: Float
)

fun List<TimedWord>.toDisplayText(): String {
    if (isEmpty()) return ""
    val sb = StringBuilder()
    for (w in this) {
        val t = w.text
        if (t == "\n" || t == "\n\n") {
            sb.append(t)
        } else {
            if (sb.isNotEmpty() && sb.last() != '\n' && !w.join) {
                sb.append(' ')
            }
            sb.append(t)
        }
    }
    return sb.toString().trim()
}
