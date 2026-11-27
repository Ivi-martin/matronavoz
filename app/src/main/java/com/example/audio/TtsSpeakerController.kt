package com.example.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.domain.SupportedLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

private const val TAG = "TtsSpeakerController"

class TtsSpeakerController(context: Context) {
    private var tts: TextToSpeech? = null

    private val _isReady = MutableStateFlow(false)
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val _speakingMessageId = MutableStateFlow<Long?>(null)
    val speakingMessageId: StateFlow<Long?> = _speakingMessageId.asStateFlow()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                _isReady.value = true
                tts?.setSpeechRate(0.94f)
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) {
                        _speakingMessageId.value = null
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _speakingMessageId.value = null
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        _speakingMessageId.value = null
                    }
                })
            } else {
                Log.w(TAG, "TextToSpeech initialization failed with status=$status")
                _isReady.value = false
            }
        }
    }

    fun speak(messageId: Long, text: String, language: SupportedLanguage): Boolean {
        val engine = tts ?: return false
        if (!_isReady.value || text.isBlank()) return false

        val locale = selectBestLocale(engine, language)
        engine.language = locale
        _speakingMessageId.value = messageId

        val result = engine.speak(
            text,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "msg_$messageId"
        )
        if (result != TextToSpeech.SUCCESS) {
            _speakingMessageId.value = null
            return false
        }
        return true
    }

    fun stop() {
        try {
            tts?.stop()
        } catch (_: Exception) {
        } finally {
            _speakingMessageId.value = null
        }
    }

    fun shutdown() {
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        } finally {
            tts = null
            _isReady.value = false
            _speakingMessageId.value = null
        }
    }

    private fun selectBestLocale(engine: TextToSpeech, language: SupportedLanguage): Locale {
        val candidates = when (language) {
            SupportedLanguage.SPANISH -> listOf(Locale("es", "ES"), Locale("es"))
            SupportedLanguage.ENGLISH -> listOf(Locale.UK, Locale.US, Locale.ENGLISH)
            SupportedLanguage.FRENCH -> listOf(Locale.FRANCE, Locale.FRENCH)
            SupportedLanguage.ARABIC_MOROCCAN -> listOf(
                Locale("ar", "MA"),
                Locale("ar", "SA"),
                Locale("ar")
            )
        }
        for (candidate in candidates) {
            val availability = engine.isLanguageAvailable(candidate)
            if (availability >= TextToSpeech.LANG_AVAILABLE) {
                return candidate
            }
        }
        return Locale.forLanguageTag(language.ttsLocaleTag)
    }
}
