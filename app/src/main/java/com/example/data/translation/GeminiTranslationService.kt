package com.example.data.translation

import android.util.Log
import com.example.domain.SpeakerRole
import com.example.domain.SupportedLanguage
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.File

private const val TAG = "GeminiTranslationSvc"

data class AiTranslationResult(
    val detectedLanguage: SupportedLanguage,
    val detectedDialectLabel: String,
    val translatedText: String,
    val pronunciationHint: String?
)

data class AiAudioTranslationResult(
    val transcribedText: String,
    val detectedLanguage: SupportedLanguage,
    val detectedDialectLabel: String,
    val translatedText: String,
    val pronunciationHint: String?
)

class GeminiTranslationService {
    private val textTranslationSchema = Schema.obj(
        properties = mapOf(
            "detectedLanguageCode" to Schema.enumeration(
                values = listOf("es", "en", "fr", "ar"),
                description = "Detected source language code: es (Spanish), en (English), fr (French), ar (Arabic or Moroccan Darija)"
            ),
            "detectedDialectLabel" to Schema.string(
                description = "Short Spanish label of the detected language/dialect, e.g. 'Español', 'Inglés', 'Francés', 'Árabe', or 'Marroquí (Darija)'"
            ),
            "translatedText" to Schema.string(
                description = "Natural, respectful, clinically accurate translation in the target language"
            ),
            "pronunciationHint" to Schema.string(
                description = "Simple Spanish phonetic guide ONLY when the target language is Arabic/Moroccan; otherwise empty string",
                nullable = true
            )
        ),
        optionalProperties = listOf("pronunciationHint")
    )

    private val audioTranslationSchema = Schema.obj(
        properties = mapOf(
            "transcribedText" to Schema.string(
                description = "Exact transcription of what was spoken in the audio"
            ),
            "detectedLanguageCode" to Schema.enumeration(
                values = listOf("es", "en", "fr", "ar"),
                description = "Detected spoken language code: es (Spanish), en (English), fr (French), ar (Arabic or Moroccan Darija)"
            ),
            "detectedDialectLabel" to Schema.string(
                description = "Short Spanish label of the detected language/dialect, e.g. 'Español', 'Inglés', 'Francés', 'Árabe', or 'Marroquí (Darija)'"
            ),
            "translatedText" to Schema.string(
                description = "Natural, respectful, clinically accurate translation in the target language"
            ),
            "pronunciationHint" to Schema.string(
                description = "Simple Spanish phonetic guide ONLY when the target language is Arabic/Moroccan; otherwise empty string",
                nullable = true
            )
        ),
        optionalProperties = listOf("pronunciationHint")
    )

    private val textModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = textTranslationSchema
                temperature = 0.2f
            }
        )
    }

    private val audioModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.8-flash",
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = audioTranslationSchema
                temperature = 0.2f
            }
        )
    }

    suspend fun translateText(
        text: String,
        preferredPatientLanguage: SupportedLanguage,
        speakerHint: SpeakerRole?,
        autoDetectLanguage: Boolean
    ): AiTranslationResult {
        val prompt = buildTextPrompt(
            text = text,
            preferredPatientLanguage = preferredPatientLanguage,
            speakerHint = speakerHint,
            autoDetectLanguage = autoDetectLanguage
        )

        return try {
            val response = withTimeout(45_000L) {
                textModel.generateContent(prompt)
            }
            val rawJson = response.text
                ?: throw IllegalStateException("El servicio de traducción devolvió una respuesta vacía.")
            val json = JSONObject(rawJson)
            val detectedLang = SupportedLanguage.fromCode(json.getString("detectedLanguageCode"))
            val dialectLabel = json.optString("detectedDialectLabel", detectedLang.displayName)
            val translatedText = json.getString("translatedText").trim()
            val pronunciation = json.optString("pronunciationHint", "").trim().ifBlank { null }

            AiTranslationResult(
                detectedLanguage = detectedLang,
                detectedDialectLabel = dialectLabel,
                translatedText = translatedText,
                pronunciationHint = pronunciation
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini translation timed out", e)
            throw IllegalStateException("La traducción tardó demasiado. Inténtalo de nuevo.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini translation failed", e)
            throw e
        }
    }

    suspend fun transcribeAndTranslateAudio(
        audioFile: File,
        preferredPatientLanguage: SupportedLanguage,
        speakerHint: SpeakerRole?,
        autoDetectLanguage: Boolean
    ): AiAudioTranslationResult {
        val bytes = audioFile.readBytes()
        val prompt = buildAudioPrompt(
            preferredPatientLanguage = preferredPatientLanguage,
            speakerHint = speakerHint,
            autoDetectLanguage = autoDetectLanguage
        )

        return try {
            val response = withTimeout(45_000L) {
                audioModel.generateContent(
                    content {
                        inlineData(bytes, "audio/mp4")
                        text(prompt)
                    }
                )
            }
            val rawJson = response.text
                ?: throw IllegalStateException("No se pudo procesar el audio.")
            val json = JSONObject(rawJson)
            val transcribed = json.getString("transcribedText").trim()
            val detectedLang = SupportedLanguage.fromCode(json.getString("detectedLanguageCode"))
            val dialectLabel = json.optString("detectedDialectLabel", detectedLang.displayName)
            val translatedText = json.getString("translatedText").trim()
            val pronunciation = json.optString("pronunciationHint", "").trim().ifBlank { null }

            AiAudioTranslationResult(
                transcribedText = transcribed,
                detectedLanguage = detectedLang,
                detectedDialectLabel = dialectLabel,
                translatedText = translatedText,
                pronunciationHint = pronunciation
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Gemini audio translation timed out", e)
            throw IllegalStateException("El audio tardó demasiado en procesarse.")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Gemini audio translation failed", e)
            throw e
        }
    }

    private fun buildTextPrompt(
        text: String,
        preferredPatientLanguage: SupportedLanguage,
        speakerHint: SpeakerRole?,
        autoDetectLanguage: Boolean
    ): String {
        val directionInstruction = when {
            autoDetectLanguage -> {
                "Detect automatically if the input is in Spanish (es), English (en), French (fr), or Arabic/Moroccan Darija (ar). " +
                    "If the detected language is Spanish (es), translate it into ${preferredPatientLanguage.displayName} (${preferredPatientLanguage.code}). " +
                    "If the detected language is English, French, or Arabic/Moroccan Darija, translate it into natural, clear clinical Spanish (es)."
            }
            speakerHint == SpeakerRole.MIDWIFE -> {
                "The speaker is the Spanish-speaking midwife. The source language is Spanish (es). " +
                    "Translate it into ${preferredPatientLanguage.displayName} (${preferredPatientLanguage.code})."
            }
            else -> {
                "The speaker is the patient or her partner speaking ${preferredPatientLanguage.displayName} (${preferredPatientLanguage.code}, including Moroccan Darija if Arabic). " +
                    "Translate it into clear, empathetic Spanish (es) for the midwife."
            }
        }

        return """
            You are a specialized medical & midwifery interpreter assisting a Spanish midwife in a hospital maternity ward.
            She communicates with expectant mothers and their husbands who speak English, French, or Arabic (often Moroccan Darija).

            Rules:
            - $directionInstruction
            - Keep obstetric/maternity terms accurate, warm, respectful, and easy to understand for patients under stress.
            - If translating INTO Arabic/Moroccan (${SupportedLanguage.ARABIC_MOROCCAN.code}), provide clear Arabic script (understood by Moroccan speakers; you may choose clear Darija/simple Arabic phrasing) in translatedText, and include a brief Spanish-readable phonetic pronunciation hint in pronunciationHint. For all other target languages, set pronunciationHint to "".
            - Only output the structured JSON matching the schema.

            Text to translate:
            "$text"
        """.trimIndent()
    }

    private fun buildAudioPrompt(
        preferredPatientLanguage: SupportedLanguage,
        speakerHint: SpeakerRole?,
        autoDetectLanguage: Boolean
    ): String {
        val directionInstruction = when {
            autoDetectLanguage -> {
                "Listen carefully and detect whether the person is speaking Spanish (es), English (en), French (fr), or Arabic/Moroccan Darija (ar). " +
                    "If Spanish, translate into ${preferredPatientLanguage.displayName} (${preferredPatientLanguage.code}). " +
                    "If English, French, or Arabic/Moroccan Darija, translate into Spanish (es)."
            }
            speakerHint == SpeakerRole.MIDWIFE -> {
                "The midwife is speaking Spanish (es). Transcribe accurately and translate into ${preferredPatientLanguage.displayName} (${preferredPatientLanguage.code})."
            }
            else -> {
                "The patient or husband is speaking ${preferredPatientLanguage.displayName} (${preferredPatientLanguage.code}, possibly Moroccan Darija if Arabic). Transcribe accurately and translate into Spanish (es)."
            }
        }

        return """
            You are a specialized medical & midwifery voice interpreter in a Spanish hospital maternity ward.
            $directionInstruction
            If translating INTO Arabic/Moroccan, include a concise Spanish-readable phonetic hint in pronunciationHint, otherwise "".
            Return only JSON matching the schema.
        """.trimIndent()
    }
}
