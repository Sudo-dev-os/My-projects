package com.sudodevos.tinyasr

import com.sudodevos.tinyasr.core.data.ExportManager
import com.sudodevos.tinyasr.core.engine.ModelCatalog
import com.sudodevos.tinyasr.core.engine.TimedWord
import com.sudodevos.tinyasr.core.engine.TinyAsrEngine
import com.sudodevos.tinyasr.core.engine.TranscriptEvent
import com.sudodevos.tinyasr.core.engine.toDisplayText
import com.sudodevos.tinyasr.core.media.MediaDecoder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TinyAsrUnitTest {

    @Test
    fun parsesStreamingSessionEvents() {
        val sample = """
            [
              {"type":"commit","words":[{"text":"Hello","start":0.1,"end":0.4},{"text":"world.","start":0.45,"end":0.8}]},
              {"type":"partial","open":[{"text":"How","start":1.0,"end":1.2}],"tail":[{"text":"are","start":1.2,"end":1.4}]},
              {"type":"eou","at":1.5,"p":0.92}
            ]
        """.trimIndent()

        val events = TinyAsrEngine.parseSessionEvents(sample)
        assertEquals(3, events.size)
        val commit = events[0] as TranscriptEvent.Commit
        assertEquals("Hello world.", commit.words.toDisplayText())
        val partial = events[1] as TranscriptEvent.Partial
        assertEquals("How are", (partial.open + partial.tail).toDisplayText())
        val eou = events[2] as TranscriptEvent.Eou
        assertEquals(0.92, eou.probability, 1e-4)
    }

    @Test
    fun formatsSrtAndVttTimestampsAccurately() {
        val words = listOf(
            TimedWord("Testing", 0.5, 1.0),
            TimedWord("TinyASR.", 1.1, 1.8),
            TimedWord("Next", 2.0, 2.3),
            TimedWord("line.", 2.4, 2.9)
        )
        val srt = ExportManager.buildSrt(words, vtt = false)
        assertTrue(srt.contains("00:00:00,500 --> 00:00:01,800"))
        assertTrue(srt.contains("Testing TinyASR."))

        val vtt = ExportManager.buildSrt(words, vtt = true)
        assertTrue(vtt.startsWith("WEBVTT"))
        assertTrue(vtt.contains("00:00:00.500 --> 00:00:01.800"))
    }

    @Test
    fun findsModelPacksForLanguages() {
        assertEquals("en-ru-uk", ModelCatalog.findPackForLanguage("en")?.id)
        assertEquals("hi-mr-ur", ModelCatalog.findPackForLanguage("hi")?.id)
        assertEquals("zh", ModelCatalog.findPackForLanguage("zh-Hans")?.id)
        assertNotNull(ModelCatalog.findPackForLanguage("ar-EG"))
    }

    @Test
    fun resamples48kTo16kCorrectly() {
        val input = FloatArray(4800) { i -> (i / 4800f) }
        val res = MediaDecoder.resampleLinear(input, 48_000, 16_000)
        assertTrue("Expected ~1600 samples, got ${res.samples.size}", res.samples.size in 1590..1610)
    }
}
