package com.example.ui

import android.app.Application
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.SpeechInputController
import com.example.audio.TtsSpeakerController
import com.example.data.local.AppDatabase
import com.example.data.local.ConversationSessionEntity
import com.example.data.local.SettingsDataStore
import com.example.data.local.TranslationMessageEntity
import com.example.data.local.UserPreferences
import com.example.data.translation.GeminiTranslationService
import com.example.data.translation.NetworkMonitor
import com.example.data.translation.OfflineModelManager
import com.example.data.translation.TranslationRepository
import com.example.domain.ModelDownloadState
import com.example.domain.SpeakerRole
import com.example.domain.SupportedLanguage
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "MainViewModel"

sealed interface ListeningState {
    data object Idle : ListeningState
    data class ListeningSystem(
        val speakerRole: SpeakerRole,
        val partialText: String = ""
    ) : ListeningState

    data class RecordingAudio(
        val speakerRole: SpeakerRole
    ) : ListeningState
}

enum class MainTab {
    TRANSLATE,
    PHRASES,
    HISTORY
}

data class MatronaUiState(
    val currentTab: MainTab = MainTab.TRANSLATE,
    val preferences: UserPreferences = UserPreferences(),
    val isNetworkOnline: Boolean = true,
    val activeSession: ConversationSessionEntity? = null,
    val messages: List<TranslationMessageEntity> = emptyList(),
    val sessions: List<ConversationSessionEntity> = emptyList(),
    val historySearchQuery: String = "",
    val modelStates: Map<SupportedLanguage, ModelDownloadState> = emptyMap(),
    val isTranslating: Boolean = false,
    val listeningState: ListeningState = ListeningState.Idle,
    val speakingMessageId: Long? = null,
    val inputText: String = "",
    val textInputSpeaker: SpeakerRole = SpeakerRole.MIDWIFE,
    val showLargeMessage: TranslationMessageEntity? = null,
    val isOfflineSheetOpen: Boolean = false,
    val renameSessionTarget: ConversationSessionEntity? = null,
    val errorMessage: String? = null,
    val infoMessage: String? = null
) {
    val effectiveOfflineMode: Boolean
        get() = preferences.isOfflineModeForced || !isNetworkOnline
}

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val database = AppDatabase.getInstance(application)
    private val dao = database.conversationDao()
    private val settingsStore = SettingsDataStore(application)
    private val networkMonitor = NetworkMonitor(application)
    private val offlineModelManager = OfflineModelManager()
    private val geminiService = GeminiTranslationService()
    private val repository = TranslationRepository(
        dao = dao,
        geminiService = geminiService,
        offlineModelManager = offlineModelManager,
        networkMonitor = networkMonitor
    )
    private val speechController = SpeechInputController(application)
    private val ttsController = TtsSpeakerController(application)

    private val _currentTab = MutableStateFlow(MainTab.TRANSLATE)
    private val _historySearchQuery = MutableStateFlow("")
    private val _isTranslating = MutableStateFlow(false)
    private val _listeningState = MutableStateFlow<ListeningState>(ListeningState.Idle)
    private val _inputText = MutableStateFlow("")
    private val _textInputSpeaker = MutableStateFlow(SpeakerRole.MIDWIFE)
    private val _showLargeMessage = MutableStateFlow<TranslationMessageEntity?>(null)
    private val _isOfflineSheetOpen = MutableStateFlow(false)
    private val _renameSessionTarget = MutableStateFlow<ConversationSessionEntity?>(null)
    private val _errorMessage = MutableStateFlow<String?>(null)
    private val _infoMessage = MutableStateFlow<String?>(null)

    private val preferencesFlow = settingsStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserPreferences())

    private val activeMessagesFlow = preferencesFlow.flatMapLatest { prefs ->
        val sessionId = prefs.activeSessionId
        if (sessionId != null) dao.observeMessagesForSession(sessionId) else flowOf(emptyList())
    }

    private val filteredSessionsFlow = _historySearchQuery.flatMapLatest { query ->
        if (query.isBlank()) dao.observeAllSessions() else dao.searchSessions(query.trim())
    }

    private val activeSessionFlow = combine(
        preferencesFlow,
        dao.observeAllSessions()
    ) { prefs, allSessions ->
        prefs.activeSessionId?.let { id -> allSessions.firstOrNull { it.id == id } }
    }

    private val baseDataFlow = combine(
        preferencesFlow,
        networkMonitor.isOnline,
        activeSessionFlow,
        activeMessagesFlow,
        filteredSessionsFlow
    ) { prefs, online, activeSession, messages, sessions ->
        BaseDataSlice(prefs, online, activeSession, messages, sessions)
    }

    private val interactionStateFlow = combine(
        _currentTab,
        _isTranslating,
        _listeningState,
        ttsController.speakingMessageId,
        offlineModelManager.modelStates
    ) { tab, translating, listening, speakingId, models ->
        InteractionSlice(tab, translating, listening, speakingId, models)
    }

    private val dialogStateFlow = combine(
        _inputText,
        _textInputSpeaker,
        _showLargeMessage,
        _isOfflineSheetOpen,
        _renameSessionTarget
    ) { text, speaker, largeMsg, offlineSheet, renameTarget ->
        DialogSlice(text, speaker, largeMsg, offlineSheet, renameTarget)
    }

    val uiState: StateFlow<MatronaUiState> = combine(
        baseDataFlow,
        interactionStateFlow,
        dialogStateFlow,
        _historySearchQuery,
        combine(_errorMessage, _infoMessage) { err, info -> err to info }
    ) { base, interaction, dialog, searchQuery, (err, info) ->
        MatronaUiState(
            currentTab = interaction.tab,
            preferences = base.prefs,
            isNetworkOnline = base.online,
            activeSession = base.activeSession,
            messages = base.messages,
            sessions = base.sessions,
            historySearchQuery = searchQuery,
            modelStates = interaction.models,
            isTranslating = interaction.isTranslating,
            listeningState = interaction.listeningState,
            speakingMessageId = interaction.speakingMessageId,
            inputText = dialog.inputText,
            textInputSpeaker = dialog.textInputSpeaker,
            showLargeMessage = dialog.showLargeMessage,
            isOfflineSheetOpen = dialog.isOfflineSheetOpen,
            renameSessionTarget = dialog.renameSessionTarget,
            errorMessage = err,
            infoMessage = info
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), MatronaUiState())

    init {
        viewModelScope.launch {
            offlineModelManager.refreshDownloadedModels()
        }
    }

    fun selectTab(tab: MainTab) {
        _currentTab.value = tab
    }

    fun selectPatientLanguage(language: SupportedLanguage) {
        viewModelScope.launch {
            settingsStore.setSelectedPatientLanguage(language)
        }
    }

    fun toggleOfflineModeForced(forced: Boolean) {
        viewModelScope.launch {
            settingsStore.setOfflineModeForced(forced)
        }
    }

    fun toggleAutoDetectLanguage() {
        viewModelScope.launch {
            settingsStore.setAutoDetectEnabled(!preferencesFlow.value.isAutoDetectEnabled)
        }
    }

    fun toggleAutoSpeak() {
        viewModelScope.launch {
            val next = !preferencesFlow.value.isAutoSpeakEnabled
            settingsStore.setAutoSpeakEnabled(next)
            if (!next) ttsController.stop()
        }
    }

    fun updateInputText(text: String) {
        _inputText.value = text
    }

    fun setTextInputSpeaker(role: SpeakerRole) {
        _textInputSpeaker.value = role
    }

    fun updateHistorySearchQuery(query: String) {
        _historySearchQuery.value = query
    }

    fun setOfflineSheetOpen(open: Boolean) {
        _isOfflineSheetOpen.value = open
        if (open) {
            viewModelScope.launch {
                offlineModelManager.refreshDownloadedModels()
            }
        }
    }

    fun setShowLargeMessage(message: TranslationMessageEntity?) {
        _showLargeMessage.value = message
    }

    fun setRenameSessionTarget(session: ConversationSessionEntity?) {
        _renameSessionTarget.value = session
    }

    fun clearError() {
        _errorMessage.value = null
    }

    fun clearInfo() {
        _infoMessage.value = null
    }

    fun showInfo(message: String) {
        _infoMessage.value = message
    }

    fun startNewConsultation() {
        ttsController.stop()
        speechController.stopAll()
        _listeningState.value = ListeningState.Idle
        viewModelScope.launch {
            settingsStore.setActiveSessionId(null)
            _currentTab.value = MainTab.TRANSLATE
        }
    }

    fun openSession(session: ConversationSessionEntity) {
        ttsController.stop()
        viewModelScope.launch {
            settingsStore.setActiveSessionId(session.id)
            settingsStore.setSelectedPatientLanguage(
                SupportedLanguage.fromCode(session.patientLanguageCode)
            )
            _currentTab.value = MainTab.TRANSLATE
        }
    }

    fun renameSession(session: ConversationSessionEntity, newTitle: String) {
        val cleaned = newTitle.trim()
        if (cleaned.isEmpty()) return
        viewModelScope.launch {
            dao.updateSession(session.copy(title = cleaned))
            _renameSessionTarget.value = null
        }
    }

    fun deleteSession(sessionId: Long) {
        viewModelScope.launch {
            dao.deleteSessionById(sessionId)
            if (preferencesFlow.value.activeSessionId == sessionId) {
                settingsStore.setActiveSessionId(null)
            }
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            dao.clearAllSessions()
            settingsStore.setActiveSessionId(null)
            _infoMessage.value = "Historial borrado."
        }
    }

    fun downloadLanguagePack(language: SupportedLanguage) {
        viewModelScope.launch {
            offlineModelManager.downloadLanguagePack(language)
        }
    }

    fun deleteLanguagePack(language: SupportedLanguage) {
        viewModelScope.launch {
            offlineModelManager.deleteLanguagePack(language)
        }
    }

    fun submitTypedMessage() {
        val text = _inputText.value.trim()
        if (text.isEmpty() || _isTranslating.value) return
        _inputText.value = ""
        translateTextInternal(text = text, speakerHint = _textInputSpeaker.value)
    }

    fun translateQuickPhrase(spanishPhrase: String) {
        if (_isTranslating.value) return
        _currentTab.value = MainTab.TRANSLATE
        translateTextInternal(
            text = spanishPhrase,
            speakerHint = SpeakerRole.MIDWIFE,
            forceMidwifeDirection = true
        )
    }

    fun onMicrophoneClicked(speakerRole: SpeakerRole) {
        val current = _listeningState.value
        when (current) {
            is ListeningState.ListeningSystem -> {
                speechController.stopListening()
                _listeningState.value = ListeningState.Idle
                return
            }
            is ListeningState.RecordingAudio -> {
                val audioFile = speechController.stopAudioRecordingAndGetFile()
                _listeningState.value = ListeningState.Idle
                if (audioFile != null) {
                    processRecordedAudio(audioFile, current.speakerRole)
                } else {
                    _errorMessage.value = "No se grabó suficiente audio. Inténtalo de nuevo."
                }
                return
            }
            ListeningState.Idle -> {
                if (_isTranslating.value) return
                ttsController.stop()
                startVoiceCapture(speakerRole)
            }
        }
    }

    fun cancelVoiceCapture() {
        speechController.stopAll()
        _listeningState.value = ListeningState.Idle
    }

    private fun startVoiceCapture(speakerRole: SpeakerRole) {
        val prefs = preferencesFlow.value
        val offline = prefs.isOfflineModeForced || !networkMonitor.checkCurrentConnectivity()
        val localeTag = if (speakerRole == SpeakerRole.MIDWIFE) {
            SupportedLanguage.SPANISH.speechLocale
        } else {
            prefs.selectedPatientLanguage.speechLocale
        }

        if (speechController.isSpeechRecognizerAvailable()) {
            _listeningState.value = ListeningState.ListeningSystem(speakerRole = speakerRole)
            speechController.startSpeechRecognizer(
                localeTag = localeTag,
                autoDetectLanguage = prefs.isAutoDetectEnabled,
                onReady = {},
                onPartialResult = { partial ->
                    _listeningState.update { state ->
                        if (state is ListeningState.ListeningSystem) {
                            state.copy(partialText = partial)
                        } else {
                            state
                        }
                    }
                },
                onFinalResult = { spokenText ->
                    _listeningState.value = ListeningState.Idle
                    translateTextInternal(text = spokenText, speakerHint = speakerRole)
                },
                onError = { message, canFallback ->
                    _listeningState.value = ListeningState.Idle
                    if (canFallback && !offline) {
                        startAudioFallback(speakerRole)
                    } else {
                        _errorMessage.value = message
                    }
                }
            )
        } else if (!offline) {
            startAudioFallback(speakerRole)
        } else {
            _errorMessage.value =
                "El dictado por voz sin conexión no está disponible en este teléfono. Puedes escribir el mensaje abajo."
        }
    }

    private fun startAudioFallback(speakerRole: SpeakerRole) {
        val started = speechController.startAudioRecording()
        if (started) {
            _listeningState.value = ListeningState.RecordingAudio(speakerRole)
        } else {
            _errorMessage.value = "No se pudo abrir el micrófono para grabar audio."
        }
    }

    private fun processRecordedAudio(audioFile: java.io.File, speakerHint: SpeakerRole) {
        viewModelScope.launch {
            _isTranslating.value = true
            try {
                val prefs = preferencesFlow.value
                val sessionId = ensureActiveSessionId(prefs.selectedPatientLanguage)
                val result = repository.transcribeAndTranslateAudio(
                    sessionId = sessionId,
                    audioFile = audioFile,
                    preferredPatientLanguage = prefs.selectedPatientLanguage,
                    speakerHint = speakerHint,
                    autoDetectLanguage = prefs.isAutoDetectEnabled
                )
                handleTranslationSuccess(result.message, result.resolvedPatientLanguage, prefs)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Audio translation failed", e)
                _errorMessage.value = e.localizedMessage ?: "Error al traducir el audio."
            } finally {
                audioFile.delete()
                _isTranslating.value = false
            }
        }
    }

    private fun translateTextInternal(
        text: String,
        speakerHint: SpeakerRole,
        forceMidwifeDirection: Boolean = false
    ) {
        viewModelScope.launch {
            _isTranslating.value = true
            try {
                val prefs = preferencesFlow.value
                val sessionId = ensureActiveSessionId(prefs.selectedPatientLanguage)
                val autoDetect = if (forceMidwifeDirection) false else prefs.isAutoDetectEnabled
                val result = repository.translateAndSaveText(
                    sessionId = sessionId,
                    rawText = text,
                    preferredPatientLanguage = prefs.selectedPatientLanguage,
                    speakerHint = speakerHint,
                    autoDetectLanguage = autoDetect,
                    forceOfflineMode = prefs.isOfflineModeForced
                )
                handleTranslationSuccess(result.message, result.resolvedPatientLanguage, prefs)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Text translation failed", e)
                _errorMessage.value = e.localizedMessage ?: "No se pudo traducir el mensaje."
            } finally {
                _isTranslating.value = false
            }
        }
    }

    private suspend fun ensureActiveSessionId(patientLanguage: SupportedLanguage): Long {
        val currentId = preferencesFlow.value.activeSessionId
        if (currentId != null && dao.getSessionById(currentId) != null) {
            return currentId
        }
        val newId = repository.createNewSession(patientLanguage)
        settingsStore.setActiveSessionId(newId)
        return newId
    }

    private suspend fun handleTranslationSuccess(
        message: TranslationMessageEntity,
        resolvedPatientLanguage: SupportedLanguage,
        prefs: UserPreferences
    ) {
        if (prefs.isAutoDetectEnabled && resolvedPatientLanguage != prefs.selectedPatientLanguage) {
            settingsStore.setSelectedPatientLanguage(resolvedPatientLanguage)
        }
        if (prefs.isAutoSpeakEnabled) {
            val targetLang = SupportedLanguage.fromCode(message.targetLanguageCode)
            ttsController.speak(message.id, message.translatedText, targetLang)
        }
    }

    fun speakMessage(message: TranslationMessageEntity) {
        if (ttsController.speakingMessageId.value == message.id) {
            ttsController.stop()
        } else {
            val targetLang = SupportedLanguage.fromCode(message.targetLanguageCode)
            val started = ttsController.speak(message.id, message.translatedText, targetLang)
            if (!started) {
                _errorMessage.value =
                    "La síntesis de voz para ${targetLang.displayName} no está instalada en este dispositivo."
            }
        }
    }

    fun stopSpeaking() {
        ttsController.stop()
    }

    override fun onCleared() {
        super.onCleared()
        speechController.stopAll()
        ttsController.shutdown()
        networkMonitor.unregister()
    }

    private data class BaseDataSlice(
        val prefs: UserPreferences,
        val online: Boolean,
        val activeSession: ConversationSessionEntity?,
        val messages: List<TranslationMessageEntity>,
        val sessions: List<ConversationSessionEntity>
    )

    private data class InteractionSlice(
        val tab: MainTab,
        val isTranslating: Boolean,
        val listeningState: ListeningState,
        val speakingMessageId: Long?,
        val models: Map<SupportedLanguage, ModelDownloadState>
    )

    private data class DialogSlice(
        val inputText: String,
        val textInputSpeaker: SpeakerRole,
        val showLargeMessage: TranslationMessageEntity?,
        val isOfflineSheetOpen: Boolean,
        val renameSessionTarget: ConversationSessionEntity?
    )
}
