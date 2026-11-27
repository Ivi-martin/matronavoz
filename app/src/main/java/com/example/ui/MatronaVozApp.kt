package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import com.example.R
import com.example.domain.SpeakerRole
import com.example.domain.SupportedLanguage
import com.example.ui.components.FullScreenShowDialog
import com.example.ui.components.OfflineModelsSheet
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.PhrasesScreen
import com.example.ui.screens.TranslatorScreen

@Composable
fun MatronaVozApp(viewModel: MainViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.errorMessage) {
        val err = state.errorMessage
        if (!err.isNullOrBlank()) {
            snackbarHostState.showSnackbar(err)
            viewModel.clearError()
        }
    }

    LaunchedEffect(state.infoMessage) {
        val info = state.infoMessage
        if (!info.isNullOrBlank()) {
            snackbarHostState.showSnackbar(info)
            viewModel.clearInfo()
        }
    }

    var showStartPage by rememberSaveable { mutableStateOf(true) }

    if (!showStartPage && state.currentTab != MainTab.TRANSLATE) {
        BackHandler {
            viewModel.selectTab(MainTab.TRANSLATE)
        }
    }

    AnimatedContent(
        targetState = showStartPage,
        label = "startPageTransition"
    ) { isStart ->
        if (isStart) {
            StartHomeScreen(
                selectedLanguage = state.preferences.selectedPatientLanguage,
                onSelectLanguageAndEnter = { lang ->
                    viewModel.selectPatientLanguage(lang)
                    showStartPage = false
                },
                onEnterTranslator = {
                    showStartPage = false
                }
            )
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 680.dp

        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                    ) {
                        if (!useNavigationRail) {
                            MatronaBottomBar(
                                currentTab = state.currentTab,
                                onSelectTab = viewModel::selectTab
                            )
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
                            )
                        }
                        IviMocaFooter()
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail) {
                    MatronaNavigationRail(
                        currentTab = state.currentTab,
                        onSelectTab = viewModel::selectTab
                    )
                }

                androidx.compose.foundation.layout.Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    when (state.currentTab) {
                        MainTab.TRANSLATE -> TranslatorScreen(
                            state = state,
                            onSelectPatientLanguage = viewModel::selectPatientLanguage,
                            onToggleAutoDetect = viewModel::toggleAutoDetectLanguage,
                            onToggleAutoSpeak = viewModel::toggleAutoSpeak,
                            onOpenOfflineSheet = { viewModel.setOfflineSheetOpen(true) },
                            onNewConsultation = viewModel::startNewConsultation,
                            onInputTextChange = viewModel::updateInputText,
                            onToggleTextSpeaker = {
                                val next = if (state.textInputSpeaker == SpeakerRole.MIDWIFE) {
                                    SpeakerRole.PATIENT
                                } else {
                                    SpeakerRole.MIDWIFE
                                }
                                viewModel.setTextInputSpeaker(next)
                            },
                            onSubmitTypedMessage = viewModel::submitTypedMessage,
                            onMicClicked = viewModel::onMicrophoneClicked,
                            onCancelVoice = viewModel::cancelVoiceCapture,
                            onSpeakMessage = viewModel::speakMessage,
                            onShowLargeMessage = viewModel::setShowLargeMessage,
                            onStarterPhraseClick = viewModel::translateQuickPhrase,
                            onCopyConfirmed = viewModel::showInfo,
                            onPermissionDeniedMessage = viewModel::showInfo
                        )

                        MainTab.PHRASES -> PhrasesScreen(
                            selectedPatientLanguage = state.preferences.selectedPatientLanguage,
                            isTranslating = state.isTranslating,
                            onSelectLanguage = viewModel::selectPatientLanguage,
                            onPhraseClick = { phrase ->
                                viewModel.translateQuickPhrase(phrase.spanishText)
                            }
                        )

                        MainTab.HISTORY -> HistoryScreen(
                            sessions = state.sessions,
                            activeSessionId = state.activeSession?.id,
                            searchQuery = state.historySearchQuery,
                            onSearchQueryChange = viewModel::updateHistorySearchQuery,
                            onOpenSession = viewModel::openSession,
                            onNewConsultation = viewModel::startNewConsultation,
                            onRequestRenameSession = viewModel::setRenameSessionTarget,
                            onDeleteSession = viewModel::deleteSession,
                            onClearAll = viewModel::clearAllHistory
                        )
                    }
                }
            }
        }
    }
        }
    }

    if (state.isOfflineSheetOpen) {
        OfflineModelsSheet(
            isNetworkOnline = state.isNetworkOnline,
            isOfflineModeForced = state.preferences.isOfflineModeForced,
            modelStates = state.modelStates,
            onToggleOfflineForced = viewModel::toggleOfflineModeForced,
            onDownloadLanguage = viewModel::downloadLanguagePack,
            onDeleteLanguage = viewModel::deleteLanguagePack,
            onDismiss = { viewModel.setOfflineSheetOpen(false) }
        )
    }

    state.showLargeMessage?.let { largeMsg ->
        FullScreenShowDialog(
            message = largeMsg,
            isSpeaking = state.speakingMessageId == largeMsg.id,
            onSpeakToggle = { viewModel.speakMessage(largeMsg) },
            onDismiss = { viewModel.setShowLargeMessage(null) }
        )
    }

    state.renameSessionTarget?.let { target ->
        var editedTitle by remember(target.id) { mutableStateOf(target.title) }
        AlertDialog(
            onDismissRequest = { viewModel.setRenameSessionTarget(null) },
            title = { Text("Nombrar consulta") },
            text = {
                OutlinedTextField(
                    value = editedTitle,
                    onValueChange = { editedTitle = it },
                    label = { Text("Ej. Paritorio 2 · Mañana") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_session_input")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.renameSession(target, editedTitle) },
                    modifier = Modifier.testTag("rename_session_confirm")
                ) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.setRenameSessionTarget(null) }) {
                    Text("Cancelar")
                }
            }
        )
    }
}

@Composable
private fun MatronaBottomBar(
    currentTab: MainTab,
    onSelectTab: (MainTab) -> Unit
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        windowInsets = WindowInsets(0, 0, 0, 0)
    ) {
        NavigationBarItem(
            selected = currentTab == MainTab.TRANSLATE,
            onClick = { onSelectTab(MainTab.TRANSLATE) },
            icon = {
                Icon(
                    imageVector = if (currentTab == MainTab.TRANSLATE) {
                        Icons.Filled.RecordVoiceOver
                    } else {
                        Icons.Outlined.RecordVoiceOver
                    },
                    contentDescription = "Traducir"
                )
            },
            label = { Text("Traducir") },
            modifier = Modifier.testTag("nav_translate")
        )
        NavigationBarItem(
            selected = currentTab == MainTab.PHRASES,
            onClick = { onSelectTab(MainTab.PHRASES) },
            icon = {
                Icon(
                    imageVector = if (currentTab == MainTab.PHRASES) {
                        Icons.Filled.ChatBubble
                    } else {
                        Icons.Outlined.ChatBubbleOutline
                    },
                    contentDescription = "Frases rápidas"
                )
            },
            label = { Text("Frases") },
            modifier = Modifier.testTag("nav_phrases")
        )
        NavigationBarItem(
            selected = currentTab == MainTab.HISTORY,
            onClick = { onSelectTab(MainTab.HISTORY) },
            icon = {
                Icon(
                    imageVector = if (currentTab == MainTab.HISTORY) {
                        Icons.Filled.History
                    } else {
                        Icons.Outlined.History
                    },
                    contentDescription = "Historial"
                )
            },
            label = { Text("Historial") },
            modifier = Modifier.testTag("nav_history")
        )
    }
}

@Composable
private fun MatronaNavigationRail(
    currentTab: MainTab,
    onSelectTab: (MainTab) -> Unit
) {
    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
        NavigationRailItem(
            selected = currentTab == MainTab.TRANSLATE,
            onClick = { onSelectTab(MainTab.TRANSLATE) },
            icon = {
                Icon(
                    imageVector = if (currentTab == MainTab.TRANSLATE) {
                        Icons.Filled.RecordVoiceOver
                    } else {
                        Icons.Outlined.RecordVoiceOver
                    },
                    contentDescription = "Traducir"
                )
            },
            label = { Text("Traducir") }
        )
        NavigationRailItem(
            selected = currentTab == MainTab.PHRASES,
            onClick = { onSelectTab(MainTab.PHRASES) },
            icon = {
                Icon(
                    imageVector = if (currentTab == MainTab.PHRASES) {
                        Icons.Filled.ChatBubble
                    } else {
                        Icons.Outlined.ChatBubbleOutline
                    },
                    contentDescription = "Frases"
                )
            },
            label = { Text("Frases") }
        )
        NavigationRailItem(
            selected = currentTab == MainTab.HISTORY,
            onClick = { onSelectTab(MainTab.HISTORY) },
            icon = {
                Icon(
                    imageVector = if (currentTab == MainTab.HISTORY) {
                        Icons.Filled.History
                    } else {
                        Icons.Outlined.History
                    },
                    contentDescription = "Historial"
                )
            },
            label = { Text("Historial") }
        )
    }
}

@Composable
private fun IviMocaFooter() {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
            .testTag("ivimoca_footer"),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            color = Color(0xFFF0F1F4),
            shape = RoundedCornerShape(8.dp)
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_footer_ivimoca),
                contentDescription = "IviMoca",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .height(20.dp)
            )
        }
    }
}

@Composable
private fun StartHomeScreen(
    selectedLanguage: SupportedLanguage,
    onSelectLanguageAndEnter: (SupportedLanguage) -> Unit,
    onEnterTranslator: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .widthIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_matronavoz_hero),
                    contentDescription = "MatronaVoz - Traductor clínico para matronas",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(270.dp)
                )

                Spacer(modifier = Modifier.height(12.dp))

                Text(
                    text = "Intérprete instantáneo para consulta y paritorio",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(24.dp))

                Text(
                    text = "Elige el idioma de la paciente o acompañante:",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SupportedLanguage.patientLanguages.forEach { lang ->
                        val isSelected = lang == selectedLanguage
                        Surface(
                            onClick = { onSelectLanguageAndEnter(lang) },
                            shape = MaterialTheme.shapes.medium,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.background
                            },
                            border = BorderStroke(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.outline
                                }
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("start_lang_${lang.code}")
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 12.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = lang.flagEmoji,
                                    style = MaterialTheme.typography.headlineSmall
                                )
                                Text(
                                    text = lang.shortLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Button(
                    onClick = onEnterTranslator,
                    shape = MaterialTheme.shapes.large,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .testTag("start_enter_button")
                ) {
                    Text(
                        text = "Entrar al traductor",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            IviMocaFooter()
        }
    }
}
