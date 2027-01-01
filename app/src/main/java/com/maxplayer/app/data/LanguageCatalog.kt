package com.maxplayer.app.data

import java.util.Locale

data class LanguageOption(
    val code: String,
    val label: String
)

object LanguageCatalog {

    const val AUTO_CODE = "auto"
    const val NO_PREFERENCE_CODE = ""

    /**
     * App / General language options matching "Select Language" dialog.
     * The first dynamic entry "Auto (<System Language>)" is prepended at runtime.
     */
    val appLanguages: List<LanguageOption> = listOf(
        LanguageOption("en", "English"),
        LanguageOption("de", "Deutsch"),
        LanguageOption("es", "Español"),
        LanguageOption("fr", "Français"),
        LanguageOption("id", "Indonesia"),
        LanguageOption("pt", "Português"),
        LanguageOption("ru", "Русский"),
        LanguageOption("ar", "العربية"),
        LanguageOption("cs", "Čeština"),
        LanguageOption("it", "Italiano"),
        LanguageOption("ja", "日本語"),
        LanguageOption("ko", "한국어"),
        LanguageOption("pl", "Polski"),
        LanguageOption("zh-CN", "简体中文"),
        LanguageOption("zh-TW", "繁體中文"),
        LanguageOption("el", "Ελληνικά"),
        LanguageOption("fa", "فارسی"),
        LanguageOption("hi", "हिन्दी"),
        LanguageOption("hu", "Magyar"),
        LanguageOption("nl", "Nederlands"),
        LanguageOption("th", "ไทย"),
        LanguageOption("tr", "Türkçe"),
        LanguageOption("uk", "Українська"),
        LanguageOption("sv", "Svenska"),
        LanguageOption("ms", "Bahasa Melayu"),
        LanguageOption("vi", "Tiếng Việt"),
        LanguageOption("da", "Dansk"),
        LanguageOption("ro", "Română"),
        LanguageOption("sk", "Slovenčina"),
        LanguageOption("fi", "Suomi"),
        LanguageOption("bn", "বাংলা"),
        LanguageOption("kn", "ಕನ್ನಡ"),
        LanguageOption("mr", "मराठी"),
        LanguageOption("ml", "മലയാളം"),
        LanguageOption("ta", "தமிழ்"),
        LanguageOption("te", "తెలుగు"),
        LanguageOption("pa", "ਪੰਜਾਬੀ"),
        LanguageOption("ur", "اُردُو")
    )

    /**
     * Audio & Subtitle preferred language options matching
     * "Preferred audio language" and "Preferred subtitle language" dialogs.
     */
    val mediaLanguages: List<LanguageOption> = listOf(
        LanguageOption(NO_PREFERENCE_CODE, "No language preference"),
        LanguageOption("en", "English"),
        LanguageOption("de", "Deutsch"),
        LanguageOption("es", "Español"),
        LanguageOption("fr", "Français"),
        LanguageOption("id", "Indonesia"),
        LanguageOption("pt", "Português"),
        LanguageOption("ru", "Русский"),
        LanguageOption("ar", "العربية"),
        LanguageOption("cs", "Čeština"),
        LanguageOption("it", "Italiano"),
        LanguageOption("ja", "日本語"),
        LanguageOption("ko", "한국어"),
        LanguageOption("pl", "Polski"),
        LanguageOption("zh", "中文"),
        LanguageOption("el", "Ελληνικά"),
        LanguageOption("fa", "فارسی"),
        LanguageOption("hi", "हिन्दी"),
        LanguageOption("hu", "Magyar"),
        LanguageOption("nl", "Nederlands"),
        LanguageOption("th", "ไทย"),
        LanguageOption("tr", "Türkçe"),
        LanguageOption("uk", "Українська"),
        LanguageOption("sv", "Svenska"),
        LanguageOption("ms", "Bahasa Melayu"),
        LanguageOption("vi", "Tiếng Việt"),
        LanguageOption("da", "Dansk"),
        LanguageOption("ro", "Română"),
        LanguageOption("sk", "Slovenčina"),
        LanguageOption("fi", "Suomi"),
        LanguageOption("fil", "Filipino"),
        LanguageOption("kn", "ಕನ್ನಡ"),
        LanguageOption("mr", "मराठी"),
        LanguageOption("ml", "മലയാളം"),
        LanguageOption("ta", "தமிழ்"),
        LanguageOption("te", "తెలుగు"),
        LanguageOption("pa", "ਪੰਜਾਬੀ"),
        LanguageOption("ur", "اُردُو")
    )

    fun normalizeMediaLangCode(rawCode: String): String {
        val code = rawCode.trim().lowercase(Locale.US)
        if (code.isEmpty() || code == AUTO_CODE) return ""
        return when {
            code.startsWith("zh") -> "zh"
            code == "in" -> "id"
            code == "tl" -> "fil"
            code == "iw" -> "he"
            code.contains("-") -> code.substringBefore("-")
            code.contains("_") -> code.substringBefore("_")
            else -> code
        }
    }

    fun getSystemLanguageCode(): String {
        val sys = Locale.getDefault()
        val lang = sys.language.lowercase(Locale.US)
        if (lang == "zh") {
            val country = sys.country.uppercase(Locale.US)
            return if (country == "TW" || country == "HK" || country == "MO") "zh-TW" else "zh-CN"
        }
        return if (lang == "in") "id" else lang.ifBlank { "en" }
    }

    fun getSystemLanguageLabel(): String {
        val sysCode = getSystemLanguageCode()
        appLanguages.firstOrNull { it.code.equals(sysCode, ignoreCase = true) }?.let { return it.label }
        val display = Locale.getDefault().getDisplayLanguage(Locale.ENGLISH)
        return display.replaceFirstChar { it.uppercase() }.ifBlank { "English" }
    }

    fun getAppLanguageOptions(): List<LanguageOption> {
        val autoLabel = "Auto (${getSystemLanguageLabel()})"
        return listOf(LanguageOption(AUTO_CODE, autoLabel)) + appLanguages
    }

    fun getAppLanguageDisplayLabel(code: String): String {
        if (code == AUTO_CODE || code.isBlank()) {
            return "Auto (${getSystemLanguageLabel()})"
        }
        return appLanguages.firstOrNull { it.code.equals(code, ignoreCase = true) }?.label
            ?: Locale.forLanguageTag(code).getDisplayLanguage(Locale.ENGLISH).ifBlank { code }
    }

    fun getMediaLanguageDisplayLabel(code: String): String {
        val normalized = normalizeMediaLangCode(code)
        if (normalized.isEmpty()) return "No language preference"
        return mediaLanguages.firstOrNull { it.code.equals(normalized, ignoreCase = true) }?.label
            ?: appLanguages.firstOrNull { normalizeMediaLangCode(it.code) == normalized }?.label
            ?: Locale.forLanguageTag(normalized).getDisplayLanguage(Locale.ENGLISH).ifBlank { normalized }
    }

    /**
     * Resolves General language to a matching media language code (from mediaLanguages),
     * falling back to No language preference if not listed.
     */
    fun resolveGeneralToMediaCode(appLanguage: String): String {
        val raw = if (appLanguage == AUTO_CODE || appLanguage.isBlank()) {
            getSystemLanguageCode()
        } else {
            appLanguage
        }
        val normalized = normalizeMediaLangCode(raw)
        return if (mediaLanguages.any { it.code == normalized }) normalized else NO_PREFERENCE_CODE
    }

    private val ISO_639_2_ALIASES: Map<String, List<String>> = mapOf(
        "en" to listOf("en", "eng"),
        "de" to listOf("de", "deu", "ger"),
        "es" to listOf("es", "spa"),
        "fr" to listOf("fr", "fra", "fre"),
        "id" to listOf("id", "ind", "in"),
        "pt" to listOf("pt", "por"),
        "ru" to listOf("ru", "rus"),
        "ar" to listOf("ar", "ara"),
        "cs" to listOf("cs", "ces", "cze"),
        "it" to listOf("it", "ita"),
        "ja" to listOf("ja", "jpn"),
        "ko" to listOf("ko", "kor"),
        "pl" to listOf("pl", "pol"),
        "zh" to listOf("zh", "zho", "chi"),
        "el" to listOf("el", "ell", "gre"),
        "fa" to listOf("fa", "fas", "per"),
        "hi" to listOf("hi", "hin"),
        "hu" to listOf("hu", "hun"),
        "nl" to listOf("nl", "nld", "dut"),
        "th" to listOf("th", "tha"),
        "tr" to listOf("tr", "tur"),
        "uk" to listOf("uk", "ukr"),
        "sv" to listOf("sv", "swe"),
        "ms" to listOf("ms", "msa", "may"),
        "vi" to listOf("vi", "vie"),
        "da" to listOf("da", "dan"),
        "ro" to listOf("ro", "ron", "rum"),
        "sk" to listOf("sk", "slk", "slo"),
        "fi" to listOf("fi", "fin"),
        "fil" to listOf("fil", "tl", "tgl"),
        "bn" to listOf("bn", "ben"),
        "kn" to listOf("kn", "kan"),
        "mr" to listOf("mr", "mar"),
        "ml" to listOf("ml", "mal"),
        "ta" to listOf("ta", "tam"),
        "te" to listOf("te", "tel"),
        "pa" to listOf("pa", "pan"),
        "ur" to listOf("ur", "urd")
    )

    fun expandMediaLanguageCodes(code: String): Array<String> {
        val norm = normalizeMediaLangCode(code)
        if (norm.isEmpty()) return emptyArray()
        return (ISO_639_2_ALIASES[norm] ?: listOf(norm)).toTypedArray()
    }
}
