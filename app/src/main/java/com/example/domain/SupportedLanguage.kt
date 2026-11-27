package com.example.domain

import com.google.mlkit.nl.translate.TranslateLanguage

enum class SupportedLanguage(
    val code: String,
    val speechLocale: String,
    val ttsLocaleTag: String,
    val mlKitCode: String,
    val displayName: String,
    val nativeName: String,
    val shortLabel: String,
    val flagEmoji: String,
    val isRtl: Boolean = false
) {
    SPANISH(
        code = "es",
        speechLocale = "es-ES",
        ttsLocaleTag = "es-ES",
        mlKitCode = TranslateLanguage.SPANISH,
        displayName = "Español",
        nativeName = "Español",
        shortLabel = "ES",
        flagEmoji = "🇪🇸",
        isRtl = false
    ),
    ENGLISH(
        code = "en",
        speechLocale = "en-GB",
        ttsLocaleTag = "en-GB",
        mlKitCode = TranslateLanguage.ENGLISH,
        displayName = "Inglés",
        nativeName = "English",
        shortLabel = "EN",
        flagEmoji = "🇬🇧",
        isRtl = false
    ),
    FRENCH(
        code = "fr",
        speechLocale = "fr-FR",
        ttsLocaleTag = "fr-FR",
        mlKitCode = TranslateLanguage.FRENCH,
        displayName = "Francés",
        nativeName = "Français",
        shortLabel = "FR",
        flagEmoji = "🇫🇷",
        isRtl = false
    ),
    ARABIC_MOROCCAN(
        code = "ar",
        speechLocale = "ar-MA",
        ttsLocaleTag = "ar-SA",
        mlKitCode = TranslateLanguage.ARABIC,
        displayName = "Árabe / Marroquí",
        nativeName = "العربية / الدارجة",
        shortLabel = "AR",
        flagEmoji = "🇲🇦",
        isRtl = true
    );

    companion object {
        val patientLanguages: List<SupportedLanguage> = listOf(ENGLISH, FRENCH, ARABIC_MOROCCAN)

        fun fromCode(code: String?): SupportedLanguage {
            val normalized = code?.trim()?.lowercase()?.substringBefore("-")?.substringBefore("_")
            return entries.firstOrNull { it.code == normalized } ?: ENGLISH
        }

        fun fromCodeOrNull(code: String?): SupportedLanguage? {
            val normalized = code?.trim()?.lowercase()?.substringBefore("-")?.substringBefore("_")
            return when (normalized) {
                "es" -> SPANISH
                "en" -> ENGLISH
                "fr" -> FRENCH
                "ar", "ary" -> ARABIC_MOROCCAN
                else -> null
            }
        }
    }
}

enum class SpeakerRole {
    MIDWIFE,
    PATIENT
}

sealed interface ModelDownloadState {
    data object NotDownloaded : ModelDownloadState
    data object Downloading : ModelDownloadState
    data object Downloaded : ModelDownloadState
    data class Error(val message: String) : ModelDownloadState
}
