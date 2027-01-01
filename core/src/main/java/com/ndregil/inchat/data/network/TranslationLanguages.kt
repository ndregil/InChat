package com.ndregil.inchat.data.network

import java.util.Locale

data class TranslationLanguage(
    val code: String,
    val displayName: String,
    val nativeName: String
)

object TranslationLanguages {
    val SUPPORTED_LANGUAGES = listOf(
        TranslationLanguage("id", "Bahasa Indonesia", "Indonesia"),
        TranslationLanguage("en", "Inggris", "English"),
        TranslationLanguage("es", "Spanyol", "Español"),
        TranslationLanguage("fr", "Prancis", "Français"),
        TranslationLanguage("de", "Jerman", "Deutsch"),
        TranslationLanguage("ar", "Arab", "العربية"),
        TranslationLanguage("ja", "Jepang", "日本語"),
        TranslationLanguage("ko", "Korea", "한국어"),
        TranslationLanguage("zh", "China (Mandarin)", "中文"),
        TranslationLanguage("ru", "Rusia", "Русский"),
        TranslationLanguage("jv", "Jawa", "Basa Jawa"),
        TranslationLanguage("su", "Sunda", "Basa Sunda"),
        TranslationLanguage("ms", "Melayu", "Bahasa Melayu"),
        TranslationLanguage("pt", "Portugis", "Português"),
        TranslationLanguage("it", "Italia", "Italiano"),
        TranslationLanguage("nl", "Belanda", "Nederlands"),
        TranslationLanguage("tr", "Turki", "Türkçe"),
        TranslationLanguage("vi", "Vietnam", "Tiếng Việt"),
        TranslationLanguage("th", "Thailand", "ไทย"),
        TranslationLanguage("hi", "Hindi", "हिन्दी"),
        TranslationLanguage("bn", "Bengali", "বাংলা"),
        TranslationLanguage("ur", "Urdu", "اردو"),
        TranslationLanguage("fa", "Persia", "فارسی"),
        TranslationLanguage("pl", "Polandia", "Polski"),
        TranslationLanguage("uk", "Ukraina", "Українська"),
        TranslationLanguage("tl", "Filipino (Tagalog)", "Tagalog"),
        TranslationLanguage("ta", "Tamil", "தமிழ்"),
        TranslationLanguage("te", "Telugu", "తెలుగు"),
        TranslationLanguage("sv", "Swedia", "Svenska"),
        TranslationLanguage("no", "Norwegia", "Norsk"),
        TranslationLanguage("da", "Denmark", "Dansk"),
        TranslationLanguage("fi", "Finlandia", "Suomi"),
        TranslationLanguage("el", "Yunani", "Ελληνικά"),
        TranslationLanguage("cs", "Ceko", "Čeština"),
        TranslationLanguage("ro", "Rumania", "Română"),
        TranslationLanguage("hu", "Hongaria", "Magyar"),
        TranslationLanguage("he", "Ibrani", "עברית"),
        TranslationLanguage("my", "Myanmar (Burma)", "မြန်မာ"),
        TranslationLanguage("km", "Khmer", "ខ្មែរ"),
        TranslationLanguage("lo", "Lao", "ລາວ"),
        TranslationLanguage("ne", "Nepal", "नेपाली"),
        TranslationLanguage("si", "Sinhala", "සිංහල"),
        TranslationLanguage("sw", "Swahili", "Kiswahili"),
        TranslationLanguage("af", "Afrikaans", "Afrikaans"),
        TranslationLanguage("ca", "Katalan", "Català"),
        TranslationLanguage("hr", "Kroasia", "Hrvatski"),
        TranslationLanguage("sr", "Serbia", "Српски"),
        TranslationLanguage("sk", "Slovakia", "Slovenčina"),
        TranslationLanguage("bg", "Bulgaria", "Български"),
        TranslationLanguage("zh-TW", "China (Tradisional)", "繁體中文")
    )

    fun getDefaultSystemLanguageCode(): String {
        val raw = Locale.getDefault().language.lowercase(Locale.ROOT)
        val lang = when (raw) {
            "in" -> "id"
            "iw" -> "he"
            "ji" -> "yi"
            else -> raw
        }
        return if (SUPPORTED_LANGUAGES.any { it.code.equals(lang, ignoreCase = true) }) lang else "id"
    }

    fun getLanguageName(code: String): String {
        val clean = code.trim()
        return SUPPORTED_LANGUAGES.find { it.code.equals(clean, ignoreCase = true) }?.displayName
            ?: SUPPORTED_LANGUAGES.find { normalizeBaseLangCode(it.code) == normalizeBaseLangCode(clean) }?.displayName
            ?: clean.uppercase(Locale.ROOT)
    }

    fun normalizeBaseLangCode(code: String): String {
        val base = code.trim().lowercase(Locale.ROOT).substringBefore("-").substringBefore("_")
        return when (base) {
            "in" -> "id"
            "iw" -> "he"
            "ji" -> "yi"
            else -> base
        }
    }
}
