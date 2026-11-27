package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.local.TranslationMessageEntity
import com.example.domain.ClinicalPhrasesCatalog
import com.example.domain.ModelDownloadState
import com.example.domain.SpeakerRole
import com.example.domain.SupportedLanguage
import com.example.ui.ListeningState
import com.example.ui.MatronaUiState
import com.example.ui.theme.MidwifeBubbleBg
import com.example.ui.theme.MidwifeBubbleText
import com.example.ui.theme.OfflineBadgeBg
import com.example.ui.theme.OfflineBadgeText
import com.example.ui.theme.OnlineBadgeBg
import com.example.ui.theme.OnlineBadgeText
import com.example.ui.theme.PatientBubbleBg
import com.example.ui.theme.PatientBubbleText

@Composable
fun TranslatorScreen(
    state: MatronaUiState,
    onSelectPatientLanguage: (SupportedLanguage) -> Unit,
    onToggleAutoDetect: () -> Unit,
    onToggleAutoSpeak: () -> Unit,
    onOpenOfflineSheet: () -> Unit,
    onNewConsultation: () -> Unit,
    onInputTextChange: (String) -> Unit,
    onToggleTextSpeaker: () -> Unit,
    onSubmitTypedMessage: () -> Unit,
    onMicClicked: (SpeakerRole) -> Unit,
    onCancelVoice: () -> Unit,
    onSpeakMessage: (TranslationMessageEntity) -> Unit,
    onShowLargeMessage: (TranslationMessageEntity) -> Unit,
    onStarterPhraseClick: (String) -> Unit,
    onCopyConfirmed: (String) -> Unit,
    onPermissionDeniedMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val listState = rememberLazyListState()

    var pendingVoiceRole by remember { mutableStateOf<SpeakerRole?>(null) }
    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val role = pendingVoiceRole
        pendingVoiceRole = null
        if (granted && role != null) {
            onMicClicked(role)
        } else if (!granted) {
            onPermissionDeniedMessage("Permiso de micrófono denegado. Puedes escribir el mensaje manualmente abajo.")
        }
    }

    fun requestVoiceFor(role: SpeakerRole) {
        if (state.listeningState !is ListeningState.Idle) {
            onMicClicked(role)
            return
        }
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            onMicClicked(role)
        } else {
            pendingVoiceRole = role
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    LaunchedEffect(state.messages.size) {
        if (state.messages.isNotEmpty()) {
            listState.animateScrollToItem(state.messages.size - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 720.dp)
    ) {
        // Top Header Bar
        TranslatorTopBar(
            sessionTitle = state.activeSession?.title ?: "Nueva consulta",
            effectiveOfflineMode = state.effectiveOfflineMode,
            isOfflineForced = state.preferences.isOfflineModeForced,
            hasMessages = state.messages.isNotEmpty(),
            onOpenOfflineSheet = onOpenOfflineSheet,
            onNewConsultation = onNewConsultation
        )

        // Patient Language Selector & Smart Mode Chips
        LanguageAndModeBar(
            selectedLanguage = state.preferences.selectedPatientLanguage,
            modelStates = state.modelStates,
            isAutoDetectEnabled = state.preferences.isAutoDetectEnabled,
            isAutoSpeakEnabled = state.preferences.isAutoSpeakEnabled,
            onSelectLanguage = onSelectPatientLanguage,
            onToggleAutoDetect = onToggleAutoDetect,
            onToggleAutoSpeak = onToggleAutoSpeak
        )

        if (state.isTranslating) {
            LinearProgressIndicator(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp),
                color = MaterialTheme.colorScheme.primary
            )
        } else {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
        }

        // Conversation Feed or Welcome Empty State
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            if (state.messages.isEmpty()) {
                WelcomeEmptyConversation(
                    selectedLanguage = state.preferences.selectedPatientLanguage,
                    onStarterPhraseClick = onStarterPhraseClick
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(state.messages, key = { it.id }) { msg ->
                        TranslationMessageBubble(
                            message = msg,
                            isSpeaking = state.speakingMessageId == msg.id,
                            onSpeakClick = { onSpeakMessage(msg) },
                            onShowLargeClick = { onShowLargeMessage(msg) },
                            onCopyClick = {
                                clipboard.setText(AnnotatedString(msg.translatedText))
                                onCopyConfirmed("Traducción copiada")
                            }
                        )
                    }
                }
            }
        }

        // Bottom Thumb-Zone Control Dock
        BottomControlDock(
            state = state,
            onInputTextChange = onInputTextChange,
            onToggleTextSpeaker = onToggleTextSpeaker,
            onSubmitTypedMessage = onSubmitTypedMessage,
            onMicClicked = ::requestVoiceFor,
            onCancelVoice = onCancelVoice
        )
    }
}

@Composable
private fun TranslatorTopBar(
    sessionTitle: String,
    effectiveOfflineMode: Boolean,
    isOfflineForced: Boolean,
    hasMessages: Boolean,
    onOpenOfflineSheet: () -> Unit,
    onNewConsultation: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 10.dp, top = 10.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
            Text(
                text = "MatronaVoz",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = sessionTitle,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(50),
                color = if (effectiveOfflineMode) OfflineBadgeBg else OnlineBadgeBg,
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable(onClick = onOpenOfflineSheet)
                    .minimumInteractiveComponentSize()
                    .testTag("offline_mode_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (effectiveOfflineMode) Icons.Default.CloudOff else Icons.Default.CloudDone,
                        contentDescription = "Estado sin conexión",
                        modifier = Modifier.size(16.dp),
                        tint = if (effectiveOfflineMode) OfflineBadgeText else OnlineBadgeText
                    )
                    Text(
                        text = when {
                            isOfflineForced -> "Sin conexión"
                            effectiveOfflineMode -> "Modo local"
                            else -> "IA en línea"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = if (effectiveOfflineMode) OfflineBadgeText else OnlineBadgeText
                    )
                }
            }

            if (hasMessages) {
                IconButton(
                    onClick = onNewConsultation,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("new_session_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.AddComment,
                        contentDescription = "Nueva consulta",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun LanguageAndModeBar(
    selectedLanguage: SupportedLanguage,
    modelStates: Map<SupportedLanguage, ModelDownloadState>,
    isAutoDetectEnabled: Boolean,
    isAutoSpeakEnabled: Boolean,
    onSelectLanguage: (SupportedLanguage) -> Unit,
    onToggleAutoDetect: () -> Unit,
    onToggleAutoSpeak: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(SupportedLanguage.patientLanguages) { lang ->
                val isSelected = lang == selectedLanguage
                val isDownloaded = modelStates[lang] == ModelDownloadState.Downloaded &&
                    modelStates[SupportedLanguage.SPANISH] == ModelDownloadState.Downloaded

                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surface
                    },
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.outline
                        }
                    ),
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.small)
                        .clickable { onSelectLanguage(lang) }
                        .minimumInteractiveComponentSize()
                        .testTag("lang_pill_${lang.code}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(text = lang.flagEmoji, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = lang.displayName,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            }
                        )
                        if (isDownloaded) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) {
                                            MaterialTheme.colorScheme.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        }
                                    )
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = isAutoDetectEnabled,
                onClick = onToggleAutoDetect,
                label = { Text("Auto-detectar idioma") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer
                ),
                modifier = Modifier.testTag("toggle_auto_detect")
            )

            FilterChip(
                selected = isAutoSpeakEnabled,
                onClick = onToggleAutoSpeak,
                label = { Text("Voz automática") },
                leadingIcon = {
                    Icon(
                        imageVector = if (isAutoSpeakEnabled) {
                            Icons.Default.VolumeUp
                        } else {
                            Icons.Default.VolumeOff
                        },
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                modifier = Modifier.testTag("toggle_auto_speak")
            )
        }
    }
}

@Composable
private fun WelcomeEmptyConversation(
    selectedLanguage: SupportedLanguage,
    onStarterPhraseClick: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = androidx.compose.ui.graphics.Color.White,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_matronavoz_hero),
                    contentDescription = "MatronaVoz - Comunicación para matronas",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(185.dp)
                        .padding(8.dp)
                )
            }
        }

        item {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "Comunicación al instante en ${selectedLanguage.displayName}",
                    style = MaterialTheme.typography.titleLarge,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Pulsa tu micrófono para hablar en español o el de la paciente/pareja para traducir su respuesta al instante.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        item {
            Text(
                text = "Empieza con un toque:",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
        }

        items(ClinicalPhrasesCatalog.quickStarters) { starter ->
            Card(
                onClick = { onStarterPhraseClick(starter.spanishText) },
                shape = MaterialTheme.shapes.medium,
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("starter_${starter.id}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = starter.spanishText,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier.weight(1f).padding(end = 10.dp)
                    )
                    Icon(
                        imageVector = Icons.Default.RecordVoiceOver,
                        contentDescription = "Traducir y leer",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TranslationMessageBubble(
    message: TranslationMessageEntity,
    isSpeaking: Boolean,
    onSpeakClick: () -> Unit,
    onShowLargeClick: () -> Unit,
    onCopyClick: () -> Unit
) {
    val isMidwife = message.speakerRole == SpeakerRole.MIDWIFE.name
    val sourceLang = SupportedLanguage.fromCode(message.sourceLanguageCode)
    val targetLang = SupportedLanguage.fromCode(message.targetLanguageCode)

    val cardBg = if (isMidwife) MidwifeBubbleBg else PatientBubbleBg
    val cardTextColor = if (isMidwife) MidwifeBubbleText else PatientBubbleText
    val alignment = if (isMidwife) Alignment.End else Alignment.Start

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = alignment
    ) {
        Card(
            shape = RoundedCornerShape(
                topStart = 20.dp,
                topEnd = 20.dp,
                bottomStart = if (isMidwife) 20.dp else 6.dp,
                bottomEnd = if (isMidwife) 6.dp else 20.dp
            ),
            colors = CardDefaults.cardColors(containerColor = cardBg),
            modifier = Modifier.fillMaxWidth(0.93f)
        ) {
            Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Speaker + Language badge row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (isMidwife) "Matrona · ES" else "Paciente / Pareja · ${sourceLang.shortLabel}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = cardTextColor.copy(alpha = 0.85f)
                        )
                        if (!message.detectedLanguageLabel.isNullOrBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "Auto: ${message.detectedLanguageLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = cardTextColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.65f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = if (message.isOfflineTranslation) "Sin conexión" else "${sourceLang.shortLabel} → ${targetLang.shortLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = cardTextColor.copy(alpha = 0.8f),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }

                // Original text
                val sourceDir = if (sourceLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                CompositionLocalProvider(LocalLayoutDirection provides sourceDir) {
                    Text(
                        text = message.originalText,
                        style = MaterialTheme.typography.bodyMedium,
                        color = cardTextColor.copy(alpha = 0.78f),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                HorizontalDivider(color = cardTextColor.copy(alpha = 0.14f))

                // Translated text (prominent & RTL-aware)
                val targetDir = if (targetLang.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr
                CompositionLocalProvider(LocalLayoutDirection provides targetDir) {
                    Text(
                        text = "${targetLang.flagEmoji}  ${message.translatedText}",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = cardTextColor,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (!message.pronunciationHint.isNullOrBlank()) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                        shape = MaterialTheme.shapes.small
                    ) {
                        Text(
                            text = "Cómo suena: ${message.pronunciationHint}",
                            style = MaterialTheme.typography.labelMedium,
                            color = cardTextColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                // Action Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isSpeaking) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onSpeakClick)
                            .minimumInteractiveComponentSize()
                            .testTag("speak_msg_${message.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isSpeaking) Icons.Default.Stop else Icons.Default.VolumeUp,
                                contentDescription = if (isSpeaking) "Detener voz" else "Escuchar traducción",
                                tint = if (isSpeaking) MaterialTheme.colorScheme.onSecondary else cardTextColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isSpeaking) "Detener" else "Escuchar",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (isSpeaking) MaterialTheme.colorScheme.onSecondary else cardTextColor
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onShowLargeClick)
                            .minimumInteractiveComponentSize()
                            .testTag("expand_msg_${message.id}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Fullscreen,
                                contentDescription = "Mostrar en pantalla grande",
                                tint = cardTextColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Mostrar",
                                style = MaterialTheme.typography.labelLarge,
                                color = cardTextColor
                            )
                        }
                    }

                    IconButton(
                        onClick = onCopyClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("copy_msg_${message.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentCopy,
                            contentDescription = "Copiar traducción",
                            tint = cardTextColor.copy(alpha = 0.8f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BottomControlDock(
    state: MatronaUiState,
    onInputTextChange: (String) -> Unit,
    onToggleTextSpeaker: () -> Unit,
    onSubmitTypedMessage: () -> Unit,
    onMicClicked: (SpeakerRole) -> Unit,
    onCancelVoice: () -> Unit
) {
    val isListening = state.listeningState !is ListeningState.Idle
    val patientLang = state.preferences.selectedPatientLanguage

    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        shadowElevation = 6.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Live Listening / Audio Recording Banner
            AnimatedVisibility(visible = isListening) {
                ListeningLiveBanner(
                    listeningState = state.listeningState,
                    patientLang = patientLang,
                    onCancel = onCancelVoice
                )
            }

            // Text Input Composer Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (!state.preferences.isAutoDetectEnabled) {
                    Surface(
                        shape = MaterialTheme.shapes.small,
                        color = if (state.textInputSpeaker == SpeakerRole.MIDWIFE) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer
                        },
                        modifier = Modifier
                            .clip(MaterialTheme.shapes.small)
                            .clickable(onClick = onToggleTextSpeaker)
                            .minimumInteractiveComponentSize()
                            .testTag("toggle_text_speaker")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (state.textInputSpeaker == SpeakerRole.MIDWIFE) {
                                    "ES→${patientLang.shortLabel}"
                                } else {
                                    "${patientLang.shortLabel}→ES"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Icon(
                                imageVector = Icons.Default.SwapHoriz,
                                contentDescription = "Cambiar dirección del texto",
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = state.inputText,
                    onValueChange = onInputTextChange,
                    placeholder = {
                        Text(
                            text = if (state.preferences.isAutoDetectEnabled) {
                                "Escribe en español, ${patientLang.displayName.lowercase()}..."
                            } else if (state.textInputSpeaker == SpeakerRole.MIDWIFE) {
                                "Escribe en español..."
                            } else {
                                "Escribe en ${patientLang.displayName.lowercase()}..."
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    shape = MaterialTheme.shapes.large,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outline
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { onSubmitTypedMessage() }),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("message_input")
                )

                Surface(
                    shape = CircleShape,
                    color = if (state.inputText.isNotBlank() && !state.isTranslating) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    },
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .clickable(enabled = state.inputText.isNotBlank() && !state.isTranslating) {
                            onSubmitTypedMessage()
                        }
                        .testTag("send_message_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Traducir texto",
                            tint = if (state.inputText.isNotBlank() && !state.isTranslating) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }

            // Dual Ergonomic Microphone Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val midwifeActive = when (val ls = state.listeningState) {
                    is ListeningState.ListeningSystem -> ls.speakerRole == SpeakerRole.MIDWIFE
                    is ListeningState.RecordingAudio -> ls.speakerRole == SpeakerRole.MIDWIFE
                    ListeningState.Idle -> false
                }
                val patientActive = when (val ls = state.listeningState) {
                    is ListeningState.ListeningSystem -> ls.speakerRole == SpeakerRole.PATIENT
                    is ListeningState.RecordingAudio -> ls.speakerRole == SpeakerRole.PATIENT
                    ListeningState.Idle -> false
                }

                MicrophoneActionButton(
                    label = if (midwifeActive) "Detener" else "Habla Matrona",
                    subLabel = "Español",
                    isActive = midwifeActive,
                    enabled = !state.isTranslating && !patientActive,
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    onClick = { onMicClicked(SpeakerRole.MIDWIFE) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mic_midwife_button")
                )

                MicrophoneActionButton(
                    label = if (patientActive) "Detener" else "Habla Paciente",
                    subLabel = if (state.preferences.isAutoDetectEnabled) {
                        "Auto · ${patientLang.shortLabel}"
                    } else {
                        patientLang.displayName
                    },
                    isActive = patientActive,
                    enabled = !state.isTranslating && !midwifeActive,
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                    onClick = { onMicClicked(SpeakerRole.PATIENT) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("mic_patient_button")
                )
            }
        }
    }
}

@Composable
private fun MicrophoneActionButton(
    label: String,
    subLabel: String,
    isActive: Boolean,
    enabled: Boolean,
    containerColor: androidx.compose.ui.graphics.Color,
    contentColor: androidx.compose.ui.graphics.Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pulseTransition = rememberInfiniteTransition(label = "micPulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (isActive) 1.03f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(550),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )

    Button(
        onClick = onClick,
        enabled = enabled,
        shape = MaterialTheme.shapes.medium,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (isActive) MaterialTheme.colorScheme.error else containerColor,
            contentColor = contentColor
        ),
        modifier = modifier
            .height(58.dp)
            .scale(pulseScale)
    ) {
        Icon(
            imageVector = if (isActive) Icons.Default.Stop else Icons.Default.Mic,
            contentDescription = null,
            modifier = Modifier.size(22.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Column(horizontalAlignment = Alignment.Start) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = subLabel,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor.copy(alpha = 0.88f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ListeningLiveBanner(
    listeningState: ListeningState,
    patientLang: SupportedLanguage,
    onCancel: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Default.GraphicEq,
                    contentDescription = "Escuchando",
                    tint = MaterialTheme.colorScheme.primary
                )
                Column {
                    val title = when (listeningState) {
                        is ListeningState.ListeningSystem -> if (listeningState.speakerRole == SpeakerRole.MIDWIFE) {
                            "Escuchando a la matrona (Español)..."
                        } else {
                            "Escuchando (${patientLang.displayName})..."
                        }
                        is ListeningState.RecordingAudio ->
                            "Grabando audio... Pulsa Detener al terminar"
                        ListeningState.Idle -> ""
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    if (listeningState is ListeningState.ListeningSystem && listeningState.partialText.isNotBlank()) {
                        Text(
                            text = listeningState.partialText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            TextButton(
                onClick = onCancel,
                modifier = Modifier.testTag("cancel_voice_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Close,
                    contentDescription = "Cancelar escucha",
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Cancelar")
            }
        }
    }
}
