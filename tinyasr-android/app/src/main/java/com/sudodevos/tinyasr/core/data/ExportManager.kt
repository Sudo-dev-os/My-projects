package com.sudodevos.tinyasr.core.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.sudodevos.tinyasr.core.engine.TimedWord
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.Locale

enum class ExportFormat(val ext: String, val label: String, val mime: String) {
    TXT("txt", "Plain Text", "text/plain"),
    SRT("srt", "SubRip (.srt)", "application/x-subrip"),
    VTT("vtt", "WebVTT (.vtt)", "text/vtt"),
    JSON("json", "JSON Timestamps", "application/json")
}

object ExportManager {
    private val json = Json { prettyPrint = true }

    fun format(transcript: TranscriptEntity, words: List<TimedWord>, format: ExportFormat): String =
        when (format) {
            ExportFormat.TXT -> transcript.text
            ExportFormat.SRT -> buildSrt(words, vtt = false)
            ExportFormat.VTT -> buildSrt(words, vtt = true)
            ExportFormat.JSON -> json.encodeToString(words)
        }

    fun buildSrt(words: List<TimedWord>, vtt: Boolean, maxWordsPerCue: Int = 10, maxDurationSec: Double = 4.5): String {
        val printable = words.filter { it.text != "\n" && it.text != "\n\n" }
        val sb = StringBuilder()
        if (vtt) sb.append("WEBVTT\n\n")
        if (printable.isEmpty()) return sb.toString()

        var cueIndex = 1
        var i = 0
        while (i < printable.size) {
            val startWord = printable[i]
            val cueWords = mutableListOf(startWord)
            var j = i + 1
            while (j < printable.size && cueWords.size < maxWordsPerCue) {
                val next = printable[j]
                if (next.end - startWord.start > maxDurationSec) break
                cueWords += next
                j++
                if (next.text.endsWith(".") || next.text.endsWith("?") || next.text.endsWith("!") || next.text.endsWith("。")) {
                    break
                }
            }
            val endWord = cueWords.last()
            val startStr = formatTimestamp(startWord.start, vtt)
            val endStr = formatTimestamp(maxOf(endWord.end, startWord.start + 0.3), vtt)
            if (!vtt) sb.append(cueIndex++).append('\n')
            sb.append(startStr).append(" --> ").append(endStr).append('\n')
            val line = buildString {
                cueWords.forEach { w ->
                    if (isNotEmpty() && !w.join) append(' ')
                    append(w.text)
                }
            }
            sb.append(line).append("\n\n")
            i = j
        }
        return sb.toString()
    }

    private fun formatTimestamp(seconds: Double, vtt: Boolean): String {
        val totalMs = (seconds.coerceAtLeast(0.0) * 1000.0).toLong()
        val hrs = totalMs / 3_600_000
        val mins = (totalMs % 3_600_000) / 60_000
        val secs = (totalMs % 60_000) / 1000
        val ms = totalMs % 1000
        val sep = if (vtt) '.' else ','
        return String.format(Locale.US, "%02d:%02d:%02d%c%03d", hrs, mins, secs, sep, ms)
    }

    fun shareExport(context: Context, transcript: TranscriptEntity, words: List<TimedWord>, format: ExportFormat) {
        val content = format(transcript, words, format)
        val dir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = transcript.title.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(40).ifBlank { "transcript" }
        val file = File(dir, "$safeName.${format.ext}")
        file.writeText(content)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = format.mime
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, transcript.title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Export ${format.label}"))
    }
}
