package com.example.data.translation

import android.util.Log
import com.example.domain.ModelDownloadState
import com.example.domain.SupportedLanguage
import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.common.model.RemoteModelManager
import com.google.mlkit.nl.languageid.LanguageIdentification
import com.google.mlkit.nl.languageid.LanguageIdentificationOptions
import com.google.mlkit.nl.translate.TranslateRemoteModel
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.tasks.await

private const val TAG = "OfflineModelManager"

class OfflineModelManager {
    private val modelManager = RemoteModelManager.getInstance()

    private val _modelStates = MutableStateFlow(
        SupportedLanguage.entries.associateWith { ModelDownloadState.NotDownloaded as ModelDownloadState }
    )
    val modelStates: StateFlow<Map<SupportedLanguage, ModelDownloadState>> = _modelStates.asStateFlow()

    suspend fun refreshDownloadedModels() {
        try {
            val downloaded = modelManager.getDownloadedModels(TranslateRemoteModel::class.java).await()
            val downloadedCodes = downloaded.map { it.language }.toSet()
            _modelStates.update { current ->
                SupportedLanguage.entries.associateWith { lang ->
                    val existing = current[lang]
                    if (existing is ModelDownloadState.Downloading) {
                        existing
                    } else if (downloadedCodes.contains(lang.mlKitCode)) {
                        ModelDownloadState.Downloaded
                    } else {
                        ModelDownloadState.NotDownloaded
                    }
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Error refreshing downloaded ML Kit models", e)
        }
    }

    suspend fun downloadLanguagePack(language: SupportedLanguage) {
        val languagesToEnsure = buildSet {
            add(SupportedLanguage.SPANISH)
            add(language)
        }

        for (lang in languagesToEnsure) {
            _modelStates.update { it + (lang to ModelDownloadState.Downloading) }
            try {
                val model = TranslateRemoteModel.Builder(lang.mlKitCode).build()
                val alreadyDownloaded = modelManager.isModelDownloaded(model).await()
                if (!alreadyDownloaded) {
                    val conditions = DownloadConditions.Builder().build()
                    modelManager.download(model, conditions).await()
                }
                _modelStates.update { it + (lang to ModelDownloadState.Downloaded) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed downloading model for ${lang.displayName}", e)
                _modelStates.update {
                    it + (lang to ModelDownloadState.Error("Error al descargar ${lang.displayName}"))
                }
            }
        }
    }

    suspend fun deleteLanguagePack(language: SupportedLanguage) {
        try {
            val model = TranslateRemoteModel.Builder(language.mlKitCode).build()
            modelManager.deleteDownloadedModel(model).await()
            _modelStates.update { it + (language to ModelDownloadState.NotDownloaded) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed deleting model for ${language.displayName}", e)
            _modelStates.update {
                it + (language to ModelDownloadState.Error("No se pudo eliminar ${language.displayName}"))
            }
        }
    }

    suspend fun arePairModelsDownloaded(
        source: SupportedLanguage,
        target: SupportedLanguage
    ): Boolean {
        return try {
            val srcModel = TranslateRemoteModel.Builder(source.mlKitCode).build()
            val dstModel = TranslateRemoteModel.Builder(target.mlKitCode).build()
            modelManager.isModelDownloaded(srcModel).await() &&
                modelManager.isModelDownloaded(dstModel).await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            false
        }
    }

    suspend fun translateOffline(
        text: String,
        source: SupportedLanguage,
        target: SupportedLanguage
    ): String {
        if (source == target) return text

        val sourceModel = TranslateRemoteModel.Builder(source.mlKitCode).build()
        val targetModel = TranslateRemoteModel.Builder(target.mlKitCode).build()

        val hasSource = modelManager.isModelDownloaded(sourceModel).await()
        val hasTarget = modelManager.isModelDownloaded(targetModel).await()

        if (!hasSource || !hasTarget) {
            val missingNames = buildList {
                if (!hasSource) add(source.displayName)
                if (!hasTarget) add(target.displayName)
            }.joinToString(" y ")
            throw IllegalStateException(
                "Falta descargar el idioma $missingNames para traducir sin conexión. Toca \"Sin conexión\" arriba para descargarlo."
            )
        }

        val options = TranslatorOptions.Builder()
            .setSourceLanguage(source.mlKitCode)
            .setTargetLanguage(target.mlKitCode)
            .build()
        val translator = Translation.getClient(options)
        return try {
            translator.translate(text).await()
        } finally {
            translator.close()
        }
    }

    suspend fun detectLanguageOffline(text: String): SupportedLanguage? {
        val identifier = LanguageIdentification.getClient(
            LanguageIdentificationOptions.Builder()
                .setConfidenceThreshold(0.35f)
                .build()
        )
        return try {
            val candidates = identifier.identifyPossibleLanguages(text).await()
            candidates.firstNotNullOfOrNull { identified ->
                SupportedLanguage.fromCodeOrNull(identified.languageTag)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Offline language identification failed", e)
            null
        } finally {
            identifier.close()
        }
    }
}
