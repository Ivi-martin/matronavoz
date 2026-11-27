package com.example.audio

import android.content.Context
import android.content.Intent
import android.media.MediaRecorder
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import java.io.File

private const val TAG = "SpeechInputController"

class SpeechInputController(private val context: Context) {
    private var speechRecognizer: SpeechRecognizer? = null
    private var mediaRecorder: MediaRecorder? = null
    private var activeRecordingFile: File? = null
    private var isUsingAudioFallback = false

    fun isSpeechRecognizerAvailable(): Boolean {
        return try {
            SpeechRecognizer.isRecognitionAvailable(context)
        } catch (_: Exception) {
            false
        }
    }

    fun startSpeechRecognizer(
        localeTag: String,
        autoDetectLanguage: Boolean,
        onReady: () -> Unit,
        onPartialResult: (String) -> Unit,
        onFinalResult: (String) -> Unit,
        onError: (message: String, canUseAudioFallback: Boolean) -> Unit
    ) {
        stopAll()
        isUsingAudioFallback = false

        if (!isSpeechRecognizerAvailable()) {
            onError(
                "El dictado del sistema no está disponible en este dispositivo.",
                true
            )
            return
        }

        try {
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            speechRecognizer = recognizer

            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    onReady()
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {}

                override fun onError(error: Int) {
                    val (msg, fallback) = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH ->
                            "No se ha reconocido voz. Inténtalo hablando más cerca." to false
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                            "No se detectó audio. Pulsa de nuevo para hablar." to false
                        SpeechRecognizer.ERROR_AUDIO ->
                            "Error al capturar audio del micrófono." to true
                        SpeechRecognizer.ERROR_NETWORK,
                        SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Sin conexión para el reconocimiento de voz del sistema." to false
                        SpeechRecognizer.ERROR_CLIENT,
                        SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
                        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED,
                        SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE ->
                            "El servicio de voz del sistema no soporta este idioma sin conexión." to true
                        else -> "No se pudo completar la escucha (código $error)." to true
                    }
                    cleanupRecognizer()
                    onError(msg, fallback)
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val text = matches?.firstOrNull()?.trim().orEmpty()
                    cleanupRecognizer()
                    if (text.isNotEmpty()) {
                        onFinalResult(text)
                    } else {
                        onError("No se escuchó ninguna frase.", false)
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        ?.trim()
                        .orEmpty()
                    if (partial.isNotEmpty()) {
                        onPartialResult(partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                if (autoDetectLanguage && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    putExtra(RecognizerIntent.EXTRA_ENABLE_LANGUAGE_DETECTION, true)
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_DETECTION_ALLOWED_LANGUAGES,
                        arrayListOf("es-ES", "en-GB", "en-US", "fr-FR", "ar-MA", "ar-SA")
                    )
                }
            }
            recognizer.startListening(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start SpeechRecognizer", e)
            cleanupRecognizer()
            onError("No se pudo iniciar el micrófono.", true)
        }
    }

    fun startAudioRecording(): Boolean {
        stopAll()
        return try {
            val outFile = File(context.cacheDir, "voice_turn_${System.currentTimeMillis()}.m4a")
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioEncodingBitRate(64_000)
                setAudioSamplingRate(16_000)
                setOutputFile(outFile.absolutePath)
                prepare()
                start()
            }
            mediaRecorder = recorder
            activeRecordingFile = outFile
            isUsingAudioFallback = true
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start MediaRecorder", e)
            cleanupRecorder(deleteFile = true)
            false
        }
    }

    fun stopAudioRecordingAndGetFile(): File? {
        val file = activeRecordingFile
        try {
            mediaRecorder?.stop()
        } catch (e: Exception) {
            Log.w(TAG, "MediaRecorder stop warning", e)
        } finally {
            cleanupRecorder(deleteFile = false)
        }
        return if (file != null && file.exists() && file.length() > 0L) file else null
    }

    fun stopListening() {
        if (isUsingAudioFallback) {
            cleanupRecorder(deleteFile = true)
        } else {
            try {
                speechRecognizer?.stopListening()
            } catch (_: Exception) {
                cleanupRecognizer()
            }
        }
    }

    fun stopAll() {
        cleanupRecognizer()
        cleanupRecorder(deleteFile = true)
        isUsingAudioFallback = false
    }

    private fun cleanupRecognizer() {
        try {
            speechRecognizer?.cancel()
            speechRecognizer?.destroy()
        } catch (_: Exception) {
        } finally {
            speechRecognizer = null
        }
    }

    private fun cleanupRecorder(deleteFile: Boolean) {
        try {
            mediaRecorder?.release()
        } catch (_: Exception) {
        } finally {
            mediaRecorder = null
        }
        if (deleteFile) {
            activeRecordingFile?.delete()
        }
        activeRecordingFile = null
    }
}
