package com.example.data.translation

import com.example.data.local.ConversationDao
import com.example.data.local.ConversationSessionEntity
import com.example.data.local.TranslationMessageEntity
import com.example.domain.SpeakerRole
import com.example.domain.SupportedLanguage
import kotlinx.coroutines.CancellationException
import java.io.File

data class ProcessedTranslation(
    val message: TranslationMessageEntity,
    val resolvedPatientLanguage: SupportedLanguage
)

class TranslationRepository(
    private val dao: ConversationDao,
    private val geminiService: GeminiTranslationService,
    private val offlineModelManager: OfflineModelManager,
    private val networkMonitor: NetworkMonitor
) {
    suspend fun translateAndSaveText(
        sessionId: Long,
        rawText: String,
        preferredPatientLanguage: SupportedLanguage,
        speakerHint: SpeakerRole,
        autoDetectLanguage: Boolean,
        forceOfflineMode: Boolean
    ): ProcessedTranslation {
        val trimmed = rawText.trim()
        require(trimmed.isNotEmpty()) { "El texto está vacío." }

        val onlineAvailable = !forceOfflineMode && networkMonitor.checkCurrentConnectivity()

        var sourceLang: SupportedLanguage
        var targetLang: SupportedLanguage
        var translatedText: String
        var detectedLabel: String? = null
        var pronunciationHint: String? = null
        var usedOffline = false

        if (onlineAvailable) {
            try {
                val aiResult = geminiService.translateText(
                    text = trimmed,
                    preferredPatientLanguage = preferredPatientLanguage,
                    speakerHint = speakerHint,
                    autoDetectLanguage = autoDetectLanguage
                )
                sourceLang = if (autoDetectLanguage) {
                    aiResult.detectedLanguage
                } else if (speakerHint == SpeakerRole.MIDWIFE) {
                    SupportedLanguage.SPANISH
                } else {
                    preferredPatientLanguage
                }
                targetLang = if (sourceLang == SupportedLanguage.SPANISH) {
                    preferredPatientLanguage
                } else {
                    SupportedLanguage.SPANISH
                }
                translatedText = aiResult.translatedText
                detectedLabel = if (autoDetectLanguage) aiResult.detectedDialectLabel else null
                pronunciationHint = aiResult.pronunciationHint
                usedOffline = false
            } catch (e: CancellationException) {
                throw e
            } catch (onlineError: Exception) {
                // Automatic seamless fallback to downloaded offline ML Kit models when network fails
                val offlineFallback = tryTranslateOffline(
                    text = trimmed,
                    preferredPatientLanguage = preferredPatientLanguage,
                    speakerHint = speakerHint,
                    autoDetectLanguage = autoDetectLanguage
                )
                if (offlineFallback != null) {
                    sourceLang = offlineFallback.first
                    targetLang = offlineFallback.second
                    translatedText = offlineFallback.third
                    detectedLabel = if (autoDetectLanguage) sourceLang.displayName else null
                    usedOffline = true
                } else {
                    throw onlineError
                }
            }
        } else {
            val offlineResult = translateStrictlyOffline(
                text = trimmed,
                preferredPatientLanguage = preferredPatientLanguage,
                speakerHint = speakerHint,
                autoDetectLanguage = autoDetectLanguage
            )
            sourceLang = offlineResult.first
            targetLang = offlineResult.second
            translatedText = offlineResult.third
            detectedLabel = if (autoDetectLanguage) sourceLang.displayName else null
            usedOffline = true
        }

        val resolvedRole = if (sourceLang == SupportedLanguage.SPANISH) {
            SpeakerRole.MIDWIFE
        } else {
            SpeakerRole.PATIENT
        }
        val resolvedPatientLang = if (sourceLang != SupportedLanguage.SPANISH) {
            sourceLang
        } else if (targetLang != SupportedLanguage.SPANISH) {
            targetLang
        } else {
            preferredPatientLanguage
        }

        val savedMessage = persistMessage(
            sessionId = sessionId,
            speakerRole = resolvedRole,
            sourceLang = sourceLang,
            targetLang = targetLang,
            detectedLabel = detectedLabel,
            originalText = trimmed,
            translatedText = translatedText,
            pronunciationHint = pronunciationHint,
            isOffline = usedOffline
        )

        return ProcessedTranslation(
            message = savedMessage,
            resolvedPatientLanguage = resolvedPatientLang
        )
    }

    suspend fun transcribeAndTranslateAudio(
        sessionId: Long,
        audioFile: File,
        preferredPatientLanguage: SupportedLanguage,
        speakerHint: SpeakerRole,
        autoDetectLanguage: Boolean
    ): ProcessedTranslation {
        val aiResult = geminiService.transcribeAndTranslateAudio(
            audioFile = audioFile,
            preferredPatientLanguage = preferredPatientLanguage,
            speakerHint = speakerHint,
            autoDetectLanguage = autoDetectLanguage
        )

        val sourceLang = if (autoDetectLanguage) {
            aiResult.detectedLanguage
        } else if (speakerHint == SpeakerRole.MIDWIFE) {
            SupportedLanguage.SPANISH
        } else {
            preferredPatientLanguage
        }
        val targetLang = if (sourceLang == SupportedLanguage.SPANISH) {
            preferredPatientLanguage
        } else {
            SupportedLanguage.SPANISH
        }
        val resolvedRole = if (sourceLang == SupportedLanguage.SPANISH) {
            SpeakerRole.MIDWIFE
        } else {
            SpeakerRole.PATIENT
        }
        val resolvedPatientLang = if (sourceLang != SupportedLanguage.SPANISH) {
            sourceLang
        } else if (targetLang != SupportedLanguage.SPANISH) {
            targetLang
        } else {
            preferredPatientLanguage
        }

        val savedMessage = persistMessage(
            sessionId = sessionId,
            speakerRole = resolvedRole,
            sourceLang = sourceLang,
            targetLang = targetLang,
            detectedLabel = if (autoDetectLanguage) aiResult.detectedDialectLabel else null,
            originalText = aiResult.transcribedText,
            translatedText = aiResult.translatedText,
            pronunciationHint = aiResult.pronunciationHint,
            isOffline = false
        )

        return ProcessedTranslation(
            message = savedMessage,
            resolvedPatientLanguage = resolvedPatientLang
        )
    }

    private suspend fun tryTranslateOffline(
        text: String,
        preferredPatientLanguage: SupportedLanguage,
        speakerHint: SpeakerRole,
        autoDetectLanguage: Boolean
    ): Triple<SupportedLanguage, SupportedLanguage, String>? {
        return try {
            translateStrictlyOffline(text, preferredPatientLanguage, speakerHint, autoDetectLanguage)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        }
    }

    private suspend fun translateStrictlyOffline(
        text: String,
        preferredPatientLanguage: SupportedLanguage,
        speakerHint: SpeakerRole,
        autoDetectLanguage: Boolean
    ): Triple<SupportedLanguage, SupportedLanguage, String> {
        val detectedSource = if (autoDetectLanguage) {
            offlineModelManager.detectLanguageOffline(text)
        } else {
            null
        }

        val sourceLang = detectedSource ?: if (speakerHint == SpeakerRole.MIDWIFE) {
            SupportedLanguage.SPANISH
        } else {
            preferredPatientLanguage
        }

        val targetLang = if (sourceLang == SupportedLanguage.SPANISH) {
            preferredPatientLanguage
        } else {
            SupportedLanguage.SPANISH
        }

        val translated = offlineModelManager.translateOffline(
            text = text,
            source = sourceLang,
            target = targetLang
        )
        return Triple(sourceLang, targetLang, translated)
    }

    private suspend fun persistMessage(
        sessionId: Long,
        speakerRole: SpeakerRole,
        sourceLang: SupportedLanguage,
        targetLang: SupportedLanguage,
        detectedLabel: String?,
        originalText: String,
        translatedText: String,
        pronunciationHint: String?,
        isOffline: Boolean
    ): TranslationMessageEntity {
        val now = System.currentTimeMillis()
        val entity = TranslationMessageEntity(
            sessionId = sessionId,
            speakerRole = speakerRole.name,
            sourceLanguageCode = sourceLang.code,
            targetLanguageCode = targetLang.code,
            detectedLanguageLabel = detectedLabel,
            originalText = originalText,
            translatedText = translatedText,
            pronunciationHint = pronunciationHint,
            isOfflineTranslation = isOffline,
            timestamp = now
        )
        val insertedId = dao.insertMessage(entity)
        val saved = entity.copy(id = insertedId)

        val existingSession = dao.getSessionById(sessionId)
        if (existingSession != null) {
            val patientLang = if (sourceLang != SupportedLanguage.SPANISH) sourceLang else targetLang
            val updatedTitle = if (existingSession.messageCount == 0 && existingSession.title.startsWith("Consulta")) {
                "Consulta · ${patientLang.displayName}"
            } else {
                existingSession.title
            }
            dao.updateSession(
                existingSession.copy(
                    title = updatedTitle,
                    patientLanguageCode = patientLang.code,
                    updatedAt = now,
                    lastMessagePreview = "$originalText → $translatedText",
                    messageCount = existingSession.messageCount + 1
                )
            )
        }

        return saved
    }

    suspend fun createNewSession(patientLanguage: SupportedLanguage, customTitle: String? = null): Long {
        val now = System.currentTimeMillis()
        val session = ConversationSessionEntity(
            title = customTitle?.takeIf { it.isNotBlank() } ?: "Consulta · ${patientLanguage.displayName}",
            patientLanguageCode = patientLanguage.code,
            createdAt = now,
            updatedAt = now
        )
        return dao.insertSession(session)
    }
}
