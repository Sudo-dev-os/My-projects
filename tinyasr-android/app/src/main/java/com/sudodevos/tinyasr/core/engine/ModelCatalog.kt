package com.sudodevos.tinyasr.core.engine

import java.util.Locale

data class ModelPack(
    val id: String,
    val fileName: String,
    val url: String,
    val languages: List<String>,
    val region: String,
    val isCoreComponent: Boolean = false,
    val approxSizeMb: Int = 34
) {
    fun primaryLabel(): String = when (id) {
        "tinylid" -> "TinyLID Language Detector"
        "tinypar" -> "TinyPAR Paragraph Formatter"
        "silero-vad" -> "Silero VAD Voice Detector"
        else -> languages.joinToString(" · ") { ModelCatalog.langDisplayName(it) }
    }
}

object ModelCatalog {
    private const val HF_BASE = "https://huggingface.co/TelegramMessenger/TinyASR/resolve/main/models"

    val coreComponents = listOf(
        ModelPack(
            id = "silero-vad",
            fileName = "silero_vad.onnx",
            url = "$HF_BASE/silero_vad.onnx.gz",
            languages = listOf("silero-vad"),
            region = "Core Engine",
            isCoreComponent = true,
            approxSizeMb = 2
        ),
        ModelPack(
            id = "tinylid",
            fileName = "tinylid.bin",
            url = "$HF_BASE/tinylid.bin.gz",
            languages = listOf("tinylid"),
            region = "Core Engine",
            isCoreComponent = true,
            approxSizeMb = 4
        ),
        ModelPack(
            id = "tinypar",
            fileName = "tinypar.tpar",
            url = "$HF_BASE/tinypar.tpar.gz",
            languages = listOf("tinypar"),
            region = "Core Engine",
            isCoreComponent = true,
            approxSizeMb = 1
        )
    )

    val speechPacks = listOf(
        ModelPack("en-ru-uk", "en-ru-uk.tzf", "$HF_BASE/en-ru-uk.tzf.gz", listOf("en", "ru", "uk"), "Europe & Global", approxSizeMb = 34),
        ModelPack("hi-mr-ur", "hi-mr-ur.tzf", "$HF_BASE/hi-mr-ur.tzf.gz", listOf("hi", "hi-Deva", "mr", "mr-Deva", "ur"), "South Asia", approxSizeMb = 35),
        ModelPack("en-es-it-pt", "en-es-it-pt.tzf", "$HF_BASE/en-es-it-pt.tzf.gz", listOf("es", "it", "pt"), "Europe & Americas", approxSizeMb = 35),
        ModelPack("fr-de", "fr-de.tzf", "$HF_BASE/fr-de.tzf.gz", listOf("fr", "de"), "Europe & Americas", approxSizeMb = 34),
        ModelPack("ta-te-kn-ml", "ta-te-kn-ml.tzf", "$HF_BASE/ta-te-kn-ml.tzf.gz", listOf("ta", "te", "kn", "ml"), "South Asia", approxSizeMb = 35),
        ModelPack("bn", "bn.tzf", "$HF_BASE/bn.tzf.gz", listOf("bn"), "South Asia", approxSizeMb = 32),
        ModelPack("gu-bn-pa-si-or-as", "gu-bn-pa-si-or-as.tzf", "$HF_BASE/gu-bn-pa-si-or-as.tzf.gz", listOf("gu", "pa", "si", "or", "as"), "South Asia", approxSizeMb = 36),
        ModelPack("zh", "zh.tzf", "$HF_BASE/zh.tzf.gz", listOf("zh-Hans", "zh-Hant"), "East Asia", approxSizeMb = 35),
        ModelPack("ja", "ja.tzf", "$HF_BASE/ja.tzf.gz", listOf("ja", "ja-Hira", "ja-Kana"), "East Asia", approxSizeMb = 34),
        ModelPack("ko", "ko.tzf", "$HF_BASE/ko.tzf.gz", listOf("ko"), "East Asia", approxSizeMb = 33),
        ModelPack("yue", "yue.tzf", "$HF_BASE/yue.tzf.gz", listOf("yue"), "East Asia", approxSizeMb = 32),
        ModelPack("ar", "ar.tzf", "$HF_BASE/ar.tzf.gz", listOf("ar", "ar-EG", "ar-Levantine", "ar-Gulf", "ar-IQ", "ar-MA", "ar-DZ", "ar-TN", "ar-LY", "ar-SD", "ar-YE", "ar-MR"), "Middle East & Africa", approxSizeMb = 36),
        ModelPack("fa", "fa.tzf", "$HF_BASE/fa.tzf.gz", listOf("fa"), "Middle East & Africa", approxSizeMb = 32),
        ModelPack("he", "he.tzf", "$HF_BASE/he.tzf.gz", listOf("he"), "Middle East & Africa", approxSizeMb = 32),
        ModelPack("am", "am.tzf", "$HF_BASE/am.tzf.gz", listOf("am"), "Middle East & Africa", approxSizeMb = 31),
        ModelPack("ku", "ku.tzf", "$HF_BASE/ku.tzf.gz", listOf("ku-Kurmanji", "ku-Sorani"), "Middle East & Africa", approxSizeMb = 32),
        ModelPack("pl-cs-sk", "pl-cs-sk.tzf", "$HF_BASE/pl-cs-sk.tzf.gz", listOf("pl", "cs", "sk"), "Europe & Americas", approxSizeMb = 34),
        ModelPack("nl-sv-no-da-is-af", "nl-sv-no-da-is-af.tzf", "$HF_BASE/nl-sv-no-da-is-af.tzf.gz", listOf("nl", "sv", "no-Bokmål", "no-Nynorsk", "da", "is", "af"), "Europe & Americas", approxSizeMb = 36),
        ModelPack("ro-sq", "ro-sq.tzf", "$HF_BASE/ro-sq.tzf.gz", listOf("ro", "sq"), "Europe & Americas", approxSizeMb = 33),
        ModelPack("hu-fi-et", "hu-fi-et.tzf", "$HF_BASE/hu-fi-et.tzf.gz", listOf("hu", "fi", "et"), "Europe & Americas", approxSizeMb = 34),
        ModelPack("el", "el.tzf", "$HF_BASE/el.tzf.gz", listOf("el"), "Europe & Americas", approxSizeMb = 32),
        ModelPack("bg-sr-hr-bs-sl-mk", "bg-sr-hr-bs-sl-mk.tzf", "$HF_BASE/bg-sr-hr-bs-sl-mk.tzf.gz", listOf("bg", "sr", "sr-Latn", "hr", "bs", "sl", "mk"), "Europe & Americas", approxSizeMb = 36),
        ModelPack("be", "be.tzf", "$HF_BASE/be.tzf.gz", listOf("be"), "Europe & Americas", approxSizeMb = 31),
        ModelPack("lt-lv", "lt-lv.tzf", "$HF_BASE/lt-lv.tzf.gz", listOf("lt", "lv"), "Europe & Americas", approxSizeMb = 33),
        ModelPack("id-ms", "id-ms.tzf", "$HF_BASE/id-ms.tzf.gz", listOf("id", "ms"), "Southeast Asia", approxSizeMb = 34),
        ModelPack("vi", "vi.tzf", "$HF_BASE/vi.tzf.gz", listOf("vi"), "Southeast Asia", approxSizeMb = 33),
        ModelPack("th-lo", "th-lo.tzf", "$HF_BASE/th-lo.tzf.gz", listOf("th", "lo"), "Southeast Asia", approxSizeMb = 34),
        ModelPack("my", "my.tzf", "$HF_BASE/my.tzf.gz", listOf("my"), "Southeast Asia", approxSizeMb = 32),
        ModelPack("en-km", "en-km.tzf", "$HF_BASE/en-km.tzf.gz", listOf("km"), "Southeast Asia", approxSizeMb = 32),
        ModelPack("tr-az", "tr-az.tzf", "$HF_BASE/tr-az.tzf.gz", listOf("tr", "az"), "Central Asia & Caucasus", approxSizeMb = 34),
        ModelPack("uz", "uz.tzf", "$HF_BASE/uz.tzf.gz", listOf("uz-Latn", "uz-Latin-Russian", "uz-Cyrl"), "Central Asia & Caucasus", approxSizeMb = 33),
        ModelPack("kk-ky", "kk-ky.tzf", "$HF_BASE/kk-ky.tzf.gz", listOf("kk", "ky"), "Central Asia & Caucasus", approxSizeMb = 33),
        ModelPack("tg", "tg.tzf", "$HF_BASE/tg.tzf.gz", listOf("tg"), "Central Asia & Caucasus", approxSizeMb = 31),
        ModelPack("tk", "tk.tzf", "$HF_BASE/tk.tzf.gz", listOf("tk"), "Central Asia & Caucasus", approxSizeMb = 31),
        ModelPack("mn", "mn.tzf", "$HF_BASE/mn.tzf.gz", listOf("mn"), "Central Asia & Caucasus", approxSizeMb = 31)
    )

    val allPacks = coreComponents + speechPacks

    fun findPackForLanguage(langCode: String): ModelPack? {
        val norm = langCode.lowercase(Locale.ROOT)
        val base = norm.substringBefore('-')
        return speechPacks.firstOrNull { pack ->
            pack.languages.any { it.equals(norm, ignoreCase = true) }
        } ?: speechPacks.firstOrNull { pack ->
            pack.languages.any { it.substringBefore('-').equals(base, ignoreCase = true) }
        }
    }

    fun langDisplayName(code: String): String {
        val parts = code.split('-')
        val base = parts[0]
        val baseName = Locale.forLanguageTag(base).getDisplayLanguage(Locale.ENGLISH)
            .takeIf { it.isNotBlank() && it != base }
            ?: when (base.lowercase(Locale.ROOT)) {
                "yue" -> "Cantonese"
                else -> base.uppercase(Locale.ROOT)
            }
        if (parts.size == 1) return baseName
        val suffix = parts.drop(1).joinToString(" ")
        val prettySuffix = when (suffix) {
            "Hans" -> "Simplified"
            "Hant" -> "Traditional"
            "Cyrl" -> "Cyrillic"
            "Latn" -> "Latin"
            "Deva" -> "Devanagari"
            "Hira" -> "Hiragana"
            "Kana" -> "Katakana"
            else -> suffix
        }
        return "$baseName ($prettySuffix)"
    }
}
