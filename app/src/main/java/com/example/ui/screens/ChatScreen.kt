package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.ThumbDown
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.TravelExplore
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.ThumbDown
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.TextButton
import androidx.compose.ui.draw.scale
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import com.example.audio.VoiceNavAction
import com.example.audio.VoiceNavigationParser
import com.example.audio.formatDuration
import com.example.audio.rememberVoiceDictation
import com.example.audio.rememberVoiceModeState
import com.example.audio.rememberVoicePlayer
import com.example.audio.rememberVoiceRecorder
import kotlinx.coroutines.delay
import com.example.data.remote.SharedChatSnapshot
import com.example.model.CustomPersona
import com.example.model.GeminiVoice
import com.example.model.VILLAGE_VOICE_PRESETS
import com.example.model.VillageVoicePreset
import com.example.model.VoiceGender
import com.example.model.VoiceSpeed
import com.example.model.VoiceStyle
import com.example.ui.theme.JetBrainsMonoFontFamily
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.ExportFormat
import com.example.model.AiModelMode
import com.example.model.AiPersona
import com.example.model.ChatMessage
import com.example.model.StreamingState
import com.example.model.WebSource
import com.example.ui.components.AmbientAuroraBackdrop
import com.example.ui.components.ErrorBanner
import com.example.ui.components.FormattedMarkdownText
import com.example.ui.components.LuminaSparkBadge
import com.example.ui.components.ThinkingPulseIndicator
import com.example.ui.components.copyToClipboard
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private data class StarterPrompt(
    val title: String,
    val subtitle: String,
    val prompt: String,
    val icon: ImageVector
)

private val STARTER_PROMPTS = listOf(
    StarterPrompt(
        title = "Explain clearly",
        subtitle = "How neural nets learn",
        prompt = "Explain how neural networks learn using a simple everyday analogy and 3 key takeaways.",
        icon = Icons.Rounded.Lightbulb
    ),
    StarterPrompt(
        title = "Write Kotlin",
        subtitle = "Clean coroutine helper",
        prompt = "Show me a clean, idiomatic Kotlin example of retrying a suspend call with exponential backoff.",
        icon = Icons.Rounded.Code
    ),
    StarterPrompt(
        title = "Plan a weekend",
        subtitle = "Relaxed mini-itinerary",
        prompt = "Create a refreshing two-day weekend plan focused on good food, outdoors, and zero stress.",
        icon = Icons.Rounded.Explore
    ),
    StarterPrompt(
        title = "Polish writing",
        subtitle = "Crisp intro message",
        prompt = "Write a warm, confident 3-sentence message introducing myself to a potential collaborator.",
        icon = Icons.Outlined.EditNote
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(
    messages: List<ChatMessage>,
    streamingState: StreamingState,
    draftPrompt: String,
    selectedPersona: AiPersona,
    selectedModelMode: AiModelMode = AiModelMode.BALANCED,
    webSearchEnabled: Boolean = false,
    pendingBitmap: Bitmap?,
    pendingVideoName: String? = null,
    isDarkTheme: Boolean,
    onDraftChange: (String) -> Unit,
    onSendMessage: (String?, Boolean) -> Unit,
    onSendVoiceText: (String) -> Unit = { onSendMessage(it, true) },
    onSendVoiceMessage: (String, Int, Boolean) -> Unit,
    onStopGeneration: () -> Unit,
    onNewChat: () -> Unit,
    onSelectPersona: (AiPersona) -> Unit,
    onSelectModelMode: (AiModelMode) -> Unit = {},
    onToggleWebSearch: () -> Unit = {},
    onAttachImage: (android.net.Uri) -> Unit,
    onAttachVideo: (android.net.Uri) -> Unit = {},
    onRemoveAttachment: () -> Unit,
    onRemoveVideo: () -> Unit = {},
    onFeedbackMessage: (String, Int) -> Unit = { _, _ -> },
    onRetry: () -> Unit,
    onDismissError: () -> Unit,
    onToggleTheme: () -> Unit,
    selectedVoice: GeminiVoice,
    selectedVoiceStyle: VoiceStyle,
    selectedVoiceSpeed: VoiceSpeed = VoiceSpeed.NORMAL,
    autoSpeakReplies: Boolean,
    replyVoiceToSpoken: Boolean,
    speakingMessageId: String?,
    isSynthesizingVoice: Boolean,
    isUsingLocalTts: Boolean = false,
    previewingVoice: GeminiVoice?,
    previewingPresetId: String?,
    voiceError: String?,
    onSelectVoice: (GeminiVoice) -> Unit,
    onSelectVoiceStyle: (VoiceStyle) -> Unit,
    onSelectVoiceSpeed: (VoiceSpeed) -> Unit = {},
    onSelectVillagePreset: (VillageVoicePreset) -> Unit,
    onPreviewVillagePreset: (VillageVoicePreset) -> Unit,
    onToggleAutoSpeak: (Boolean) -> Unit,
    onToggleReplyVoiceToSpoken: (Boolean) -> Unit,
    onToggleSpeakMessage: (String, String) -> Unit,
    onStopSpeaking: () -> Unit,
    onPreviewVoice: (GeminiVoice) -> Unit,
    onDismissVoiceError: () -> Unit,
    saveHistoryEnabled: Boolean = true,
    isOnline: Boolean = true,
    activeSessionTitle: String? = null,
    customPersonas: List<CustomPersona> = emptyList(),
    selectedCustomPersonaId: String? = null,
    onSelectCustomPersona: (CustomPersona) -> Unit = {},
    onSaveCustomPersona: (String, String, String) -> Unit = { _, _, _ -> },
    onDeleteCustomPersona: (String) -> Unit = {},
    onToggleTempChat: (Boolean) -> Unit = {},
    onCreateShareLink: () -> Unit = {},
    activeShareUrl: String? = null,
    activeShareToken: String? = null,
    isSharingChat: Boolean = false,
    onRevokeShareLink: (String) -> Unit = {},
    onDismissShareLinkDialog: () -> Unit = {},
    sharedChatPreview: SharedChatSnapshot? = null,
    sharedChatError: String? = null,
    isLoadingSharedChat: Boolean = false,
    onOpenSharedLink: (String) -> Unit = {},
    onDismissSharedChatViewer: () -> Unit = {},
    onQuickTranslateMessage: (String) -> Unit = {},
    onVoiceNavigationCommand: (VoiceNavAction) -> Unit = {},
    onExportCurrentChat: (ExportFormat) -> Unit = {},
    onRenameCurrentChat: (String) -> Unit = {},
    onRegenerateLatest: () -> Unit = {},
    onDeleteCurrentChat: () -> Unit = {},
    onDeleteMessage: (String) -> Unit = {},
    onOpenSidebar: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val listState = rememberLazyListState()
    var showPersonaSheet by remember { mutableStateOf(false) }
    var showVoiceSheet by remember { mutableStateOf(false) }
    var showChatMenu by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameDraft by remember { mutableStateOf("") }
    var showDeleteChatDialog by remember { mutableStateOf(false) }
    var showSharedLinkInputDialog by remember { mutableStateOf(false) }
    var inGeminiVoiceMode by remember { mutableStateOf(false) }
    var autoListenEnabled by remember { mutableStateOf(true) }
    var waitingForAutoListenAfterSpeech by remember { mutableStateOf(false) }
    var hadActiveVoiceReply by remember { mutableStateOf(false) }
    var dictatedByMic by remember { mutableStateOf(false) }
    var startedMicFromEmpty by remember { mutableStateOf(false) }

    val isBusy = streamingState is StreamingState.Thinking || streamingState is StreamingState.Streaming

    val voicePlayer = rememberVoicePlayer()
    val stopPlaybackBeforeMic: () -> Unit = {
        val currentPath = voicePlayer.playingPath
        if (currentPath != null) {
            voicePlayer.togglePlay(currentPath)
        }
        onStopSpeaking()
    }
    val voice = rememberVoiceDictation(
        currentText = draftPrompt,
        onBeforeStart = stopPlaybackBeforeMic,
        onFinalResult = { spokenFull ->
            dictatedByMic = true
            if (startedMicFromEmpty && replyVoiceToSpoken && !isBusy && spokenFull.isNotBlank()) {
                dictatedByMic = false
                startedMicFromEmpty = false
                val nav = VoiceNavigationParser.parse(spokenFull)
                if (nav != null) {
                    onDraftChange("")
                    onVoiceNavigationCommand(nav)
                } else {
                    onSendMessage(spokenFull, true)
                }
            }
        },
        onTextResult = { dictated ->
            dictatedByMic = true
            onDraftChange(dictated)
        }
    )
    val recorder = rememberVoiceRecorder(
        onBeforeStart = stopPlaybackBeforeMic,
        onClipReady = { clip ->
            if (inGeminiVoiceMode) {
                waitingForAutoListenAfterSpeech = true
                hadActiveVoiceReply = false
            }
            onSendVoiceMessage(clip.filePath, clip.durationSec, inGeminiVoiceMode)
        }
    )
    val voiceMode = rememberVoiceModeState(
        onBeforeStart = {
            if (voice.isListening) voice.stop()
            if (recorder.isRecording) recorder.cancel()
            stopPlaybackBeforeMic()
        },
        onTranscriptReady = { spokenQuestion ->
            val nav = VoiceNavigationParser.parse(spokenQuestion)
            if (nav != null) {
                waitingForAutoListenAfterSpeech = false
                hadActiveVoiceReply = false
                inGeminiVoiceMode = false
                onVoiceNavigationCommand(nav)
            } else {
                waitingForAutoListenAfterSpeech = true
                hadActiveVoiceReply = false
                onSendVoiceText(spokenQuestion)
            }
        }
    )

    // Seamlessly start listening again once Lumina finishes speaking a reply in Voice Mode
    LaunchedEffect(
        inGeminiVoiceMode,
        autoListenEnabled,
        showVoiceSheet,
        waitingForAutoListenAfterSpeech,
        speakingMessageId,
        isSynthesizingVoice,
        isBusy,
        streamingState
    ) {
        if (!inGeminiVoiceMode || !waitingForAutoListenAfterSpeech) return@LaunchedEffect
        if (streamingState is StreamingState.Error) {
            waitingForAutoListenAfterSpeech = false
            hadActiveVoiceReply = false
            return@LaunchedEffect
        }
        if (speakingMessageId != null || isSynthesizingVoice) {
            hadActiveVoiceReply = true
            return@LaunchedEffect
        }
        if (hadActiveVoiceReply && !isBusy && !showVoiceSheet) {
            waitingForAutoListenAfterSpeech = false
            hadActiveVoiceReply = false
            if (autoListenEnabled) {
                delay(420L)
                if (inGeminiVoiceMode && !showVoiceSheet && !voiceMode.isListening && !recorder.isRecording) {
                    voiceMode.startListening()
                }
            }
        }
    }

    if (inGeminiVoiceMode) {
        BackHandler {
            waitingForAutoListenAfterSpeech = false
            hadActiveVoiceReply = false
            voiceMode.cancel()
            if (recorder.isRecording) recorder.cancel()
            if (isBusy) onStopGeneration()
            onStopSpeaking()
            inGeminiVoiceMode = false
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onAttachImage(uri)
        }
    }
    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onAttachVideo(uri)
        }
    }

    LaunchedEffect(messages.size, (streamingState as? StreamingState.Streaming)?.partialText?.length) {
        val targetIndex = messages.size + (if (isBusy) 1 else 0) - 1
        if (targetIndex >= 0) {
            listState.animateScrollToItem(targetIndex)
        }
    }

    if (showPersonaSheet) {
        ModalBottomSheet(
            onDismissRequest = { showPersonaSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            PersonaPickerContent(
                selectedPersona = selectedPersona,
                selectedModelMode = selectedModelMode,
                customPersonas = customPersonas,
                selectedCustomPersonaId = selectedCustomPersonaId,
                onSelectModelMode = onSelectModelMode,
                onSelect = {
                    onSelectPersona(it)
                    showPersonaSheet = false
                },
                onSelectCustomPersona = {
                    onSelectCustomPersona(it)
                    showPersonaSheet = false
                },
                onSaveCustomPersona = onSaveCustomPersona,
                onDeleteCustomPersona = onDeleteCustomPersona
            )
        }
    }

    if (showVoiceSheet) {
        ModalBottomSheet(
            onDismissRequest = { showVoiceSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ) {
            GeminiVoicePackageSheet(
                selectedVoice = selectedVoice,
                selectedVoiceStyle = selectedVoiceStyle,
                selectedVoiceSpeed = selectedVoiceSpeed,
                autoSpeakReplies = autoSpeakReplies,
                replyVoiceToSpoken = replyVoiceToSpoken,
                previewingVoice = previewingVoice,
                previewingPresetId = previewingPresetId,
                isSynthesizing = isSynthesizingVoice,
                voiceError = voiceError,
                onDismissVoiceError = onDismissVoiceError,
                onToggleAutoSpeak = onToggleAutoSpeak,
                onToggleReplyVoiceToSpoken = onToggleReplyVoiceToSpoken,
                onSelectVoice = onSelectVoice,
                onSelectVoiceStyle = onSelectVoiceStyle,
                onSelectVoiceSpeed = onSelectVoiceSpeed,
                onSelectVillagePreset = onSelectVillagePreset,
                onPreviewVillagePreset = onPreviewVillagePreset,
                onPreviewVoice = onPreviewVoice
            )
        }
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Export Conversation") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Save or share this conversation in your preferred format.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ExportFormat.entries.forEach { format ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    onExportCurrentChat(format)
                                    showExportDialog = false
                                }
                                .testTag("chat_export_${format.extension}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FileDownload,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = format.label,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showExportDialog = false }) {
                    Text(stringResource(R.string.history_cancel))
                }
            }
        )
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.chat_rename_title)) },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it },
                    label = { Text(stringResource(R.string.chat_rename_hint)) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("chat_rename_input")
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val trimmed = renameDraft.trim()
                        if (trimmed.isNotEmpty()) {
                            onRenameCurrentChat(trimmed)
                            showRenameDialog = false
                        }
                    },
                    modifier = Modifier.testTag("chat_rename_confirm")
                ) {
                    Text(stringResource(R.string.chat_rename_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) {
                    Text(stringResource(R.string.history_cancel))
                }
            }
        )
    }

    if (showDeleteChatDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteChatDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text("Delete Conversation?") },
            text = { Text("This deletes the current chat and any attached local media files.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteCurrentChat()
                        showDeleteChatDialog = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(R.string.history_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteChatDialog = false }) {
                    Text(stringResource(R.string.history_cancel))
                }
            }
        )
    }

    if (activeShareUrl != null) {
        ShareLinkResultDialog(
            shareUrl = activeShareUrl,
            shareToken = activeShareToken.orEmpty(),
            onRevoke = {
                val token = activeShareToken.orEmpty()
                if (token.isNotBlank()) onRevokeShareLink(token)
                onDismissShareLinkDialog()
            },
            onDismiss = onDismissShareLinkDialog
        )
    }

    if (showSharedLinkInputDialog || sharedChatPreview != null || sharedChatError != null || isLoadingSharedChat) {
        SharedChatViewerDialog(
            snapshot = sharedChatPreview,
            error = sharedChatError,
            isLoading = isLoadingSharedChat,
            onLoadToken = onOpenSharedLink,
            onDismiss = {
                showSharedLinkInputDialog = false
                onDismissSharedChatViewer()
            }
        )
    }

    AmbientAuroraBackdrop(isDarkTheme = isDarkTheme, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
        ) {
        // Glass Top Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                IconButton(
                    onClick = onOpenSidebar,
                    modifier = Modifier.testTag("sidebar_menu_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Menu,
                        contentDescription = "Open chat history sidebar",
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                LuminaSparkBadge(size = 32.dp)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.chat_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    modifier = Modifier.semantics { heading() }
                )
                Spacer(modifier = Modifier.width(8.dp))
                val activeCustomPersona = remember(customPersonas, selectedCustomPersonaId) {
                    customPersonas.firstOrNull { it.id == selectedCustomPersonaId }
                }
                val activeModeChipLabel = activeCustomPersona?.name ?: selectedPersona.label
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
                    modifier = Modifier
                        .border(
                            1.dp,
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.25f),
                            RoundedCornerShape(20.dp)
                        )
                        .testTag("persona_selector_chip")
                        .clip(RoundedCornerShape(20.dp))
                        .clickable { showPersonaSheet = true }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = activeModeChipLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Choose AI mode",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { showVoiceSheet = true },
                    modifier = Modifier.testTag("gemini_voice_settings_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RecordVoiceOver,
                        contentDescription = stringResource(R.string.gemini_voice_button),
                        tint = if (autoSpeakReplies || replyVoiceToSpoken || speakingMessageId != null) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        }
                    )
                }
                IconButton(
                    onClick = onToggleTheme,
                    modifier = Modifier.testTag("theme_toggle_button")
                ) {
                    Icon(
                        imageVector = if (isDarkTheme) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                        contentDescription = stringResource(R.string.chat_toggle_theme),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onNewChat,
                    modifier = Modifier.testTag("new_chat_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.chat_new_session),
                        tint = MaterialTheme.colorScheme.onBackground
                    )
                }
                Box {
                    IconButton(
                        onClick = { showChatMenu = true },
                        modifier = Modifier.testTag("chat_overflow_menu_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "More chat options",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = showChatMenu,
                        onDismissRequest = { showChatMenu = false }
                    ) {
                        if (messages.isNotEmpty()) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        if (isSharingChat) stringResource(R.string.share_creating_link)
                                        else stringResource(R.string.share_secure_link_menu)
                                    )
                                },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Link, contentDescription = null)
                                },
                                enabled = !isSharingChat,
                                onClick = {
                                    showChatMenu = false
                                    onCreateShareLink()
                                },
                                modifier = Modifier.testTag("chat_menu_share_link")
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.share_open_link_title)) },
                            leadingIcon = {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = null)
                            },
                            onClick = {
                                showChatMenu = false
                                showSharedLinkInputDialog = true
                            },
                            modifier = Modifier.testTag("chat_menu_open_shared_link")
                        )
                        if (messages.isNotEmpty() && saveHistoryEnabled) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.chat_rename)) },
                                leadingIcon = {
                                    Icon(Icons.Outlined.Edit, contentDescription = null)
                                },
                                onClick = {
                                    showChatMenu = false
                                    renameDraft = activeSessionTitle.orEmpty()
                                    showRenameDialog = true
                                },
                                modifier = Modifier.testTag("chat_menu_rename")
                            )
                        }
                        if (messages.isNotEmpty()) {
                            DropdownMenuItem(
                                text = { Text("Export chat") },
                                leadingIcon = {
                                    Icon(Icons.Outlined.FileDownload, contentDescription = null)
                                },
                                onClick = {
                                    showChatMenu = false
                                    showExportDialog = true
                                },
                                modifier = Modifier.testTag("chat_menu_export")
                            )
                            DropdownMenuItem(
                                text = { Text("Delete chat", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    showChatMenu = false
                                    showDeleteChatDialog = true
                                },
                                modifier = Modifier.testTag("chat_menu_delete")
                            )
                        }
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = !isOnline,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite }
                    .testTag("network_offline_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CloudOff,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = stringResource(R.string.network_offline_banner),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = !voiceError.isNullOrBlank(),
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            if (!voiceError.isNullOrBlank()) {
                ErrorBanner(
                    message = voiceError,
                    onDismiss = onDismissVoiceError,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp)
                )
            }
        }

        AnimatedVisibility(
            visible = speakingMessageId != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .testTag("gemini_speaking_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isSynthesizingVoice) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    val activeVoiceLabel = if (selectedVoiceStyle.isVillage) {
                        "${selectedVoice.label} · ${selectedVoiceStyle.label}"
                    } else {
                        selectedVoice.label
                    }
                    Text(
                        text = stringResource(
                            if (isSynthesizingVoice) R.string.gemini_voice_preparing else R.string.gemini_voice_speaking_with,
                            activeVoiceLabel
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onStopSpeaking,
                        modifier = Modifier.testTag("stop_speaking_banner_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Stop,
                            contentDescription = stringResource(R.string.gemini_voice_stop),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // Main Chat Content
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            if (messages.isEmpty() && streamingState is StreamingState.Idle) {
                EmptyChatCanvas(
                    onSelectStarter = { onSendMessage(it, false) },
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 620.dp)
                )
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 720.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(messages, key = { it.id }) { message ->
                        Box(
                            modifier = Modifier.animateItem(
                                fadeInSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                placementSpec = spring(stiffness = Spring.StiffnessMediumLow)
                            )
                        ) {
                            if (message.isUser) {
                                UserMessageBubble(
                                    message = message,
                                    isPlaying = !message.audioPath.isNullOrBlank() &&
                                        voicePlayer.playingPath == message.audioPath,
                                    playbackProgress = if (voicePlayer.playingPath == message.audioPath) {
                                        voicePlayer.progress
                                    } else 0f,
                                    onTogglePlay = { path -> voicePlayer.togglePlay(path) }
                                )
                            } else {
                                val isSpeakingThis = speakingMessageId == message.id
                                val isLatestAssistant = !isBusy && messages.lastOrNull()?.id == message.id
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AssistantMessageBubble(
                                        text = message.text,
                                        sources = message.sources,
                                        feedback = message.feedback,
                                        isStreaming = false,
                                        isSpeaking = isSpeakingThis && !isSynthesizingVoice,
                                        isSynthesizing = isSpeakingThis && isSynthesizingVoice,
                                        onToggleSpeak = { onToggleSpeakMessage(message.id, message.text) },
                                        onFeedback = { score -> onFeedbackMessage(message.id, score) },
                                        onCopy = { copyToClipboard(context, message.text) },
                                        onShare = {
                                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                                putExtra(Intent.EXTRA_TEXT, message.text)
                                                type = "text/plain"
                                            }
                                            context.startActivity(Intent.createChooser(sendIntent, "Share response"))
                                        },
                                        onTranslate = { onQuickTranslateMessage(message.text) },
                                        onRegenerate = if (isLatestAssistant) onRegenerateLatest else null,
                                        onDelete = { onDeleteMessage(message.id) }
                                    )
                                    if (isLatestAssistant && message.followUps.isNotEmpty()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(start = 40.dp)
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            message.followUps.forEachIndexed { idx, suggestion ->
                                                FilterChip(
                                                    selected = false,
                                                    onClick = { onSendMessage(suggestion, false) },
                                                    label = {
                                                        Text(
                                                            text = suggestion,
                                                            style = MaterialTheme.typography.labelMedium,
                                                            maxLines = 1
                                                        )
                                                    },
                                                    modifier = Modifier.testTag("follow_up_chip_$idx")
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    when (streamingState) {
                        StreamingState.Thinking -> {
                            item(key = "streaming_thinking") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    LuminaSparkBadge(size = 28.dp)
                                    Spacer(modifier = Modifier.width(12.dp))
                                    ThinkingPulseIndicator()
                                }
                            }
                        }

                        is StreamingState.Streaming -> {
                            item(key = "streaming_partial") {
                                AssistantMessageBubble(
                                    text = streamingState.partialText,
                                    isStreaming = true,
                                    isSpeaking = false,
                                    isSynthesizing = false,
                                    onToggleSpeak = {},
                                    onCopy = {},
                                    onShare = {}
                                )
                            }
                        }

                        is StreamingState.Error -> {
                            item(key = "streaming_error") {
                                ErrorBanner(
                                    message = streamingState.message,
                                    onRetry = onRetry,
                                    onDismiss = onDismissError
                                )
                            }
                        }

                        StreamingState.Idle -> Unit
                    }
                }
            }
        }

        // Composer Bar
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 720.dp)
            ) {
                // Quick intelligence controls: Live Web Search + Model Speed/Reasoning mode
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = webSearchEnabled,
                        onClick = onToggleWebSearch,
                        label = {
                            Text(
                                text = stringResource(R.string.chat_web_search),
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Language,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("web_search_toggle_button")
                    )

                    val modeIcon = when (selectedModelMode) {
                        AiModelMode.FAST -> Icons.Rounded.Speed
                        AiModelMode.BALANCED -> Icons.Rounded.AutoAwesome
                        AiModelMode.DEEP -> Icons.Rounded.Psychology
                        AiModelMode.AGENT -> Icons.Rounded.SmartToy
                        AiModelMode.RESEARCH -> Icons.Rounded.TravelExplore
                        AiModelMode.LEARNING -> Icons.Rounded.School
                    }
                    FilterChip(
                        selected = selectedModelMode != AiModelMode.BALANCED,
                        onClick = { showPersonaSheet = true },
                        label = {
                            Text(
                                text = selectedModelMode.label,
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = modeIcon,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        trailingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.tertiary
                        ),
                        modifier = Modifier.testTag("model_mode_chip")
                    )

                    FilterChip(
                        selected = pendingVideoName != null,
                        onClick = {
                            videoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        label = {
                            Text(
                                text = stringResource(R.string.chat_attach_video),
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.VideoLibrary,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.secondary
                        ),
                        modifier = Modifier.testTag("attach_video_chip")
                    )

                    FilterChip(
                        selected = !saveHistoryEnabled,
                        onClick = { onToggleTempChat(!saveHistoryEnabled) },
                        label = {
                            Text(
                                text = stringResource(R.string.chat_temp_chat_chip),
                                style = MaterialTheme.typography.labelMedium
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.VisibilityOff,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            selectedLeadingIconColor = MaterialTheme.colorScheme.secondary
                        ),
                        modifier = Modifier
                            .semantics {
                                stateDescription = if (!saveHistoryEnabled) {
                                    "Temporary chat enabled, history not saved"
                                } else {
                                    "Standard saved chat"
                                }
                            }
                            .testTag("temporary_chat_toggle")
                    )

                    if (!saveHistoryEnabled) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                            modifier = Modifier
                                .heightIn(min = 32.dp)
                                .testTag("private_mode_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.VisibilityOff,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Private chat · not saved",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = recorder.isRecording && recorder.isSilentWarning,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                        modifier = Modifier
                            .padding(start = 6.dp, bottom = 8.dp)
                            .testTag("mic_silent_warning_pill")
                    ) {
                        Text(
                            text = stringResource(R.string.voice_no_audio_warning),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                AnimatedVisibility(
                    visible = voice.isListening,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .padding(start = 6.dp, bottom = 8.dp)
                            .testTag("voice_listening_pill")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            val dotScale by animateFloatAsState(
                                targetValue = 0.85f + voice.level * 0.65f,
                                animationSpec = tween(100),
                                label = "mic_level_dot"
                            )
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .scale(dotScale)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary)
                            )
                            Text(
                                text = stringResource(R.string.voice_listening_status),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                AnimatedVisibility(
                    visible = pendingVideoName != null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    if (!pendingVideoName.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            modifier = Modifier
                                .padding(start = 6.dp, bottom = 8.dp)
                                .testTag("pending_video_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.VideoFile,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = pendingVideoName,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 200.dp)
                                )
                                IconButton(
                                    onClick = onRemoveVideo,
                                    modifier = Modifier.testTag("remove_video_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.chat_remove_video),
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = pendingBitmap != null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    if (pendingBitmap != null) {
                        Box(
                            modifier = Modifier
                                .padding(start = 6.dp, bottom = 8.dp)
                                .size(76.dp)
                        ) {
                            Image(
                                bitmap = pendingBitmap.asImageBitmap(),
                                contentDescription = "Selected photo attachment",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(
                                        1.dp,
                                        MaterialTheme.colorScheme.outline,
                                        RoundedCornerShape(14.dp)
                                    )
                            )
                            IconButton(
                                onClick = onRemoveAttachment,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .testTag("remove_attachment_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.chat_remove_photo),
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.78f),
                    tonalElevation = 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            brush = Brush.linearGradient(
                                colors = if (recorder.isRecording) {
                                    listOf(
                                        MaterialTheme.colorScheme.error.copy(alpha = 0.75f),
                                        MaterialTheme.colorScheme.error.copy(alpha = 0.4f)
                                    )
                                } else {
                                    listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f),
                                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    )
                                }
                            ),
                            shape = RoundedCornerShape(28.dp)
                        )
                ) {
                    AnimatedContent(
                        targetState = recorder.isRecording,
                        transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(150)) },
                        label = "composer_recording_swap"
                    ) { isRecordingNow ->
                        if (isRecordingNow) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = recorder.cancel,
                                    modifier = Modifier.testTag("cancel_voice_recording_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = stringResource(R.string.voice_record_cancel),
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.error)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = formatDuration(recorder.elapsedSeconds),
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = JetBrainsMonoFontFamily
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.width(12.dp))

                                Row(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(30.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally)
                                ) {
                                    recorder.amplitudes.takeLast(18).forEach { amp ->
                                        val barHeight = (4f + amp * 22f).dp
                                        Box(
                                            modifier = Modifier
                                                .width(3.dp)
                                                .height(barHeight)
                                                .clip(RoundedCornerShape(2.dp))
                                                .background(MaterialTheme.colorScheme.primary)
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.width(8.dp))
                                IconButton(
                                    onClick = recorder.finishAndSend,
                                    modifier = Modifier.testTag("send_voice_recording_button")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.Send,
                                            contentDescription = stringResource(R.string.voice_record_send),
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            }
                        } else {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 6.dp, end = 6.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.Bottom
                            ) {
                                IconButton(
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier.testTag("attach_photo_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.AddPhotoAlternate,
                                        contentDescription = stringResource(R.string.chat_attach_photo),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                TextField(
                                    value = draftPrompt,
                                    onValueChange = { updated ->
                                        if (updated.isBlank()) dictatedByMic = false
                                        onDraftChange(updated)
                                    },
                                    placeholder = {
                                        Text(
                                            text = stringResource(R.string.chat_input_placeholder),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    maxLines = 4,
                                    keyboardOptions = KeyboardOptions(
                                        capitalization = KeyboardCapitalization.Sentences,
                                        imeAction = ImeAction.Send
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onSend = {
                                            if (!isBusy) {
                                                val spoken = dictatedByMic
                                                dictatedByMic = false
                                                onSendMessage(null, spoken)
                                            }
                                        }
                                    ),
                                    colors = TextFieldDefaults.colors(
                                        focusedContainerColor = Color.Transparent,
                                        unfocusedContainerColor = Color.Transparent,
                                        disabledContainerColor = Color.Transparent,
                                        focusedIndicatorColor = Color.Transparent,
                                        unfocusedIndicatorColor = Color.Transparent,
                                        cursorColor = MaterialTheme.colorScheme.primary
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("chat_input_field")
                                )

                                // Green Voice Mode button (right next to the mic: live speech-to-text + AI spoken reply)
                                IconButton(
                                    onClick = {
                                        if (voice.isListening) voice.stop()
                                        if (recorder.isRecording) recorder.cancel()
                                        waitingForAutoListenAfterSpeech = false
                                        hadActiveVoiceReply = false
                                        inGeminiVoiceMode = true
                                        voiceMode.startListening()
                                    },
                                    enabled = !isBusy,
                                    modifier = Modifier
                                        .padding(bottom = 2.dp)
                                        .testTag("record_voice_button")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.GraphicEq,
                                            contentDescription = stringResource(R.string.gemini_voice_live_button),
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }

                                val micScale by animateFloatAsState(
                                    targetValue = if (voice.isListening) 1.0f + voice.level * 0.18f else 1f,
                                    animationSpec = tween(100),
                                    label = "chat_mic_scale"
                                )
                                IconButton(
                                    onClick = {
                                        if (!voice.isListening) {
                                            startedMicFromEmpty = draftPrompt.isBlank() && pendingBitmap == null
                                        }
                                        voice.toggle()
                                    },
                                    enabled = !isBusy,
                                    modifier = Modifier
                                        .padding(bottom = 2.dp)
                                        .testTag("chat_mic_button")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .scale(micScale)
                                            .clip(CircleShape)
                                            .background(
                                                if (voice.isListening) {
                                                    MaterialTheme.colorScheme.errorContainer
                                                } else {
                                                    Color.Transparent
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (voice.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                            contentDescription = stringResource(
                                                if (voice.isListening) R.string.voice_stop_dictate else R.string.voice_dictate
                                            ),
                                            tint = if (voice.isListening) {
                                                MaterialTheme.colorScheme.onErrorContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(21.dp)
                                        )
                                    }
                                }

                                val canSend = draftPrompt.isNotBlank() || pendingBitmap != null || pendingVideoName != null
                                IconButton(
                                    onClick = {
                                        if (voice.isListening) voice.stop()
                                        if (isBusy) {
                                            onStopGeneration()
                                        } else {
                                            val spoken = dictatedByMic
                                            dictatedByMic = false
                                            onSendMessage(null, spoken)
                                        }
                                    },
                                    enabled = isBusy || canSend,
                                    modifier = Modifier
                                        .padding(bottom = 2.dp)
                                        .testTag(if (isBusy) "stop_button" else "send_button")
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(
                                                when {
                                                    isBusy -> MaterialTheme.colorScheme.errorContainer
                                                    canSend -> MaterialTheme.colorScheme.primary
                                                    else -> MaterialTheme.colorScheme.surfaceContainerHighest
                                                }
                                            ),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = if (isBusy) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.Send,
                                            contentDescription = stringResource(
                                                if (isBusy) R.string.chat_stop else R.string.chat_send
                                            ),
                                            tint = when {
                                                isBusy -> MaterialTheme.colorScheme.onErrorContainer
                                                canSend -> MaterialTheme.colorScheme.onPrimary
                                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }

        AnimatedVisibility(
            visible = inGeminiVoiceMode,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            val latestAssistantText = remember(messages) {
                messages.lastOrNull { !it.isUser }?.text.orEmpty()
            }
            val activeWaveform = if (recorder.isRecording) recorder.amplitudes else voiceMode.waveform
            val activeRms = if (recorder.isRecording) {
                recorder.amplitudes.lastOrNull() ?: 0f
            } else {
                voiceMode.rmsLevel
            }
            VoiceModeOverlay(
                isSpeechListening = voiceMode.isListening,
                isAudioRecordingFallback = recorder.isRecording,
                elapsedSeconds = recorder.elapsedSeconds,
                waveform = activeWaveform,
                rmsLevel = activeRms,
                isSilentWarning = recorder.isSilentWarning,
                partialTranscript = voiceMode.partialTranscript,
                lastTranscript = voiceMode.lastTranscript,
                language = voiceMode.language,
                autoListenEnabled = autoListenEnabled,
                voiceModeError = voiceMode.error,
                streamingState = streamingState,
                speakingMessageId = speakingMessageId,
                isSynthesizingVoice = isSynthesizingVoice,
                isUsingLocalTts = isUsingLocalTts,
                voiceError = voiceError,
                selectedVoice = selectedVoice,
                selectedVoiceStyle = selectedVoiceStyle,
                latestAssistantText = latestAssistantText,
                onSelectLanguage = voiceMode.setLanguage,
                onToggleAutoListen = { autoListenEnabled = !autoListenEnabled },
                onOpenVoicePicker = { showVoiceSheet = true },
                onStartListening = {
                    waitingForAutoListenAfterSpeech = false
                    hadActiveVoiceReply = false
                    voiceMode.startListening()
                },
                onStopAndSend = {
                    voiceMode.stopAndSend()
                },
                onStartAudioFallback = {
                    voiceMode.clearError()
                    voiceMode.cancel()
                    recorder.start()
                },
                onSendAudioFallback = {
                    recorder.finishAndSend()
                },
                onOpenSettings = voiceMode.openAppSettings,
                onStopAll = {
                    waitingForAutoListenAfterSpeech = false
                    hadActiveVoiceReply = false
                    voiceMode.cancel()
                    if (recorder.isRecording) recorder.cancel()
                    if (isBusy) onStopGeneration()
                    onStopSpeaking()
                },
                onDismissError = {
                    voiceMode.clearError()
                    onDismissError()
                    onDismissVoiceError()
                },
                onClose = {
                    waitingForAutoListenAfterSpeech = false
                    hadActiveVoiceReply = false
                    voiceMode.cancel()
                    if (recorder.isRecording) recorder.cancel()
                    if (isBusy) onStopGeneration()
                    onStopSpeaking()
                    inGeminiVoiceMode = false
                }
            )
        }
    }
}

@Composable
private fun EmptyChatCanvas(
    onSelectStarter: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = MaterialTheme.colorScheme.background
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 14.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Atmospheric Hero Art Frame
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(146.dp)
                .clip(RoundedCornerShape(26.dp))
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f)
                        )
                    ),
                    shape = RoundedCornerShape(26.dp)
                )
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_lumina_hero),
                contentDescription = "Lumina glowing prism artwork",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                bgColor.copy(alpha = 0.25f),
                                bgColor.copy(alpha = 0.85f)
                            )
                        )
                    )
            )
            Text(
                text = stringResource(R.string.chat_welcome_headline),
                style = MaterialTheme.typography.headlineLarge,
                color = Color(0xFFF1F5FC),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 18.dp, vertical = 14.dp)
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = stringResource(R.string.chat_welcome_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(18.dp))

        // 2x2 Starter Prompt Grid
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            STARTER_PROMPTS.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    rowItems.forEach { starter ->
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.72f),
                            modifier = Modifier
                                .weight(1f)
                                .border(
                                    width = 1.dp,
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                        )
                                    ),
                                    shape = RoundedCornerShape(20.dp)
                                )
                                .clip(RoundedCornerShape(20.dp))
                                .clickable { onSelectStarter(starter.prompt) }
                                .testTag("starter_card_${starter.title.lowercase().replace(' ', '_')}")
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = starter.icon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Text(
                                    text = starter.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = starter.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun UserMessageBubble(
    message: ChatMessage,
    isPlaying: Boolean,
    playbackProgress: Float,
    onTogglePlay: (String) -> Unit
) {
    val loadedBitmap by produceState<Bitmap?>(initialValue = null, key1 = message.imagePath) {
        value = if (!message.imagePath.isNullOrBlank()) {
            withContext(Dispatchers.IO) {
                val file = File(message.imagePath)
                if (file.exists()) BitmapFactory.decodeFile(message.imagePath) else null
            }
        } else null
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        Column(
            modifier = Modifier.widthIn(max = 310.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (loadedBitmap != null) {
                Image(
                    bitmap = loadedBitmap!!.asImageBitmap(),
                    contentDescription = "Attached user photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(width = 210.dp, height = 160.dp)
                        .clip(RoundedCornerShape(18.dp))
                )
            }
            if (!message.videoPath.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.9f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VideoFile,
                            contentDescription = "Attached video clip",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = File(message.videoPath).name.take(28),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
            if (!message.audioPath.isNullOrBlank()) {
                val sampleBars = remember {
                    listOf(0.32f, 0.58f, 0.85f, 0.45f, 0.72f, 0.96f, 0.50f, 0.78f, 0.40f, 0.90f, 0.62f, 0.44f, 0.70f, 0.36f)
                }
                Surface(
                    shape = RoundedCornerShape(
                        topStart = 22.dp,
                        topEnd = 22.dp,
                        bottomStart = 22.dp,
                        bottomEnd = 6.dp
                    ),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(start = 6.dp, end = 14.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { onTogglePlay(message.audioPath) },
                            modifier = Modifier.testTag("play_voice_message_${message.id}")
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (isPlaying) "Pause voice message" else "Play voice message",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                sampleBars.forEachIndexed { idx, heightRatio ->
                                    val barFraction = idx.toFloat() / sampleBars.size.toFloat()
                                    val active = isPlaying && barFraction <= playbackProgress
                                    Box(
                                        modifier = Modifier
                                            .width(3.dp)
                                            .height((6f + heightRatio * 14f).dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(
                                                if (active) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.45f)
                                                }
                                            )
                                    )
                                }
                            }
                            Text(
                                text = "${stringResource(R.string.voice_message_label)} · ${formatDuration(message.audioDurationSec)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
            }
            if (message.text.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(
                        topStart = 22.dp,
                        topEnd = 22.dp,
                        bottomStart = 22.dp,
                        bottomEnd = 6.dp
                    ),
                    color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.86f),
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(
                            topStart = 22.dp,
                            topEnd = 22.dp,
                            bottomStart = 22.dp,
                            bottomEnd = 6.dp
                        )
                    )
                ) {
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun AssistantMessageBubble(
    text: String,
    sources: List<WebSource> = emptyList(),
    feedback: Int = 0,
    isStreaming: Boolean,
    isSpeaking: Boolean,
    isSynthesizing: Boolean,
    onToggleSpeak: () -> Unit,
    onFeedback: (Int) -> Unit = {},
    onCopy: () -> Unit,
    onShare: () -> Unit,
    onTranslate: (() -> Unit)? = null,
    onRegenerate: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    val context = LocalContext.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (isStreaming) {
                    Modifier.semantics { liveRegion = LiveRegionMode.Polite }
                } else Modifier
            )
            .animateContentSize(animationSpec = spring(stiffness = Spring.StiffnessMediumLow)),
        verticalAlignment = Alignment.Top
    ) {
        LuminaSparkBadge(
            size = 30.dp,
            modifier = Modifier.padding(top = 2.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(
            modifier = Modifier
                .weight(1f)
                .clip(
                    RoundedCornerShape(
                        topStart = 8.dp,
                        topEnd = 22.dp,
                        bottomStart = 22.dp,
                        bottomEnd = 22.dp
                    )
                )
                .background(MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.62f))
                .border(
                    width = 1.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                        )
                    ),
                    shape = RoundedCornerShape(
                        topStart = 8.dp,
                        topEnd = 22.dp,
                        bottomStart = 22.dp,
                        bottomEnd = 22.dp
                    )
                )
                .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
            FormattedMarkdownText(
                content = text,
                textColor = MaterialTheme.colorScheme.onBackground
            )
            if (!isStreaming && sources.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.chat_sources_label).uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    sources.forEachIndexed { idx, source ->
                        val domain = remember(source.uri) {
                            runCatching { Uri.parse(source.uri).host?.removePrefix("www.") }
                                .getOrNull()
                                .orEmpty()
                                .ifBlank { source.title }
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .border(
                                    width = 1.dp,
                                    color = MaterialTheme.colorScheme.outlineVariant,
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    runCatching {
                                        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(source.uri))
                                        context.startActivity(intent)
                                    }
                                }
                                .testTag("source_chip_$idx")
                        ) {
                            Row(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Language,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = domain,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 180.dp)
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = "Open source",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }
                }
            }
            if (!isStreaming) {
                Row(
                    modifier = Modifier.padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onToggleSpeak,
                        modifier = Modifier.testTag("speak_reply_button")
                    ) {
                        when {
                            isSynthesizing -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            isSpeaking -> {
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = stringResource(R.string.gemini_voice_stop),
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            else -> {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                    contentDescription = stringResource(R.string.gemini_voice_listen),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                    IconButton(onClick = onCopy) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = stringResource(R.string.chat_copy),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(onClick = onShare) {
                        Icon(
                            imageVector = Icons.Outlined.Share,
                            contentDescription = stringResource(R.string.chat_share),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (onTranslate != null) {
                        IconButton(
                            onClick = onTranslate,
                            modifier = Modifier.testTag("translate_reply_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Translate,
                                contentDescription = stringResource(R.string.chat_translate_reply),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = { onFeedback(if (feedback == 1) 0 else 1) },
                        modifier = Modifier.testTag("feedback_helpful_button")
                    ) {
                        Icon(
                            imageVector = if (feedback == 1) Icons.Rounded.ThumbUp else Icons.Outlined.ThumbUp,
                            contentDescription = stringResource(R.string.chat_feedback_helpful),
                            tint = if (feedback == 1) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = { onFeedback(if (feedback == -1) 0 else -1) },
                        modifier = Modifier.testTag("feedback_not_helpful_button")
                    ) {
                        Icon(
                            imageVector = if (feedback == -1) Icons.Rounded.ThumbDown else Icons.Outlined.ThumbDown,
                            contentDescription = stringResource(R.string.chat_feedback_not_helpful),
                            tint = if (feedback == -1) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (onRegenerate != null) {
                        IconButton(
                            onClick = onRegenerate,
                            modifier = Modifier.testTag("regenerate_reply_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.chat_regenerate_reply),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    if (onDelete != null) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("delete_reply_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete message",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GeminiVoicePackageSheet(
    selectedVoice: GeminiVoice,
    selectedVoiceStyle: VoiceStyle,
    selectedVoiceSpeed: VoiceSpeed,
    autoSpeakReplies: Boolean,
    replyVoiceToSpoken: Boolean,
    previewingVoice: GeminiVoice?,
    previewingPresetId: String?,
    isSynthesizing: Boolean,
    voiceError: String?,
    onDismissVoiceError: () -> Unit,
    onToggleAutoSpeak: (Boolean) -> Unit,
    onToggleReplyVoiceToSpoken: (Boolean) -> Unit,
    onSelectVoice: (GeminiVoice) -> Unit,
    onSelectVoiceStyle: (VoiceStyle) -> Unit,
    onSelectVoiceSpeed: (VoiceSpeed) -> Unit,
    onSelectVillagePreset: (VillageVoicePreset) -> Unit,
    onPreviewVillagePreset: (VillageVoicePreset) -> Unit,
    onPreviewVoice: (GeminiVoice) -> Unit
) {
    var selectedGender by remember { mutableStateOf<VoiceGender?>(null) }
    var voiceQuery by remember { mutableStateOf("") }

    val femaleCount = remember { GeminiVoice.entries.count { it.gender == VoiceGender.FEMALE } }
    val maleCount = remember { GeminiVoice.entries.count { it.gender == VoiceGender.MALE } }

    val filteredVoices = remember(selectedGender, voiceQuery) {
        val q = voiceQuery.trim().lowercase()
        GeminiVoice.entries.filter { voice ->
            val genderOk = selectedGender == null || voice.gender == selectedGender
            val queryOk = q.isEmpty() ||
                voice.label.lowercase().contains(q) ||
                voice.style.lowercase().contains(q) ||
                voice.gender.label.lowercase().contains(q)
            genderOk && queryOk
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 560.dp),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "header") {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = stringResource(R.string.gemini_voice_sheet_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = stringResource(R.string.gemini_voice_sheet_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (!voiceError.isNullOrBlank()) {
            item(key = "voice_error") {
                ErrorBanner(
                    message = voiceError,
                    onDismiss = onDismissVoiceError,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        item(key = "voice_toggles_card") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.gemini_voice_spoken_reply),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.gemini_voice_spoken_reply_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = replyVoiceToSpoken,
                            onCheckedChange = onToggleReplyVoiceToSpoken,
                            modifier = Modifier.testTag("spoken_voice_reply_switch")
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .height(1.dp)
                            .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.gemini_voice_auto_reply),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.gemini_voice_auto_reply_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Switch(
                            checked = autoSpeakReplies,
                            onCheckedChange = onToggleAutoSpeak,
                            modifier = Modifier.testTag("auto_speak_switch")
                        )
                    }
                }
            }
        }

        item(key = "gaon_presets") {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(18.dp)
                    )
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Groups,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = stringResource(R.string.gemini_voice_gaon_section),
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.gemini_voice_gaon_subtitle),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    VILLAGE_VOICE_PRESETS.forEach { preset ->
                        val isPresetActive = selectedVoice == preset.voice && selectedVoiceStyle == preset.style
                        val isPresetPreviewing = previewingPresetId == preset.id
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isPresetActive) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(
                                    width = if (isPresetActive) 1.5.dp else 1.dp,
                                    color = if (isPresetActive) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outlineVariant
                                    },
                                    shape = RoundedCornerShape(14.dp)
                                )
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectVillagePreset(preset) }
                                .testTag("gaon_preset_${preset.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = preset.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = preset.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = { onPreviewVillagePreset(preset) },
                                    modifier = Modifier.testTag("preview_gaon_${preset.id}")
                                ) {
                                    when {
                                        isPresetPreviewing && isSynthesizing -> {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(18.dp),
                                                strokeWidth = 2.dp,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        isPresetPreviewing -> {
                                            Icon(
                                                imageVector = Icons.Rounded.Stop,
                                                contentDescription = stringResource(R.string.gemini_voice_stop),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        else -> {
                                            Icon(
                                                imageVector = Icons.Rounded.PlayArrow,
                                                contentDescription = stringResource(R.string.gemini_voice_preview),
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        item(key = "style_chips") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.gemini_voice_style_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 2.dp)
                )
                VoiceStyle.entries.forEach { style ->
                    FilterChip(
                        selected = selectedVoiceStyle == style,
                        onClick = { onSelectVoiceStyle(style) },
                        label = { Text(style.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = if (style.isVillage) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                            selectedLabelColor = if (style.isVillage) {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            }
                        ),
                        modifier = Modifier.testTag("voice_style_${style.id}")
                    )
                }
            }
        }

        item(key = "speed_chips") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(R.string.gemini_voice_speed_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(end = 2.dp)
                )
                VoiceSpeed.entries.forEach { speed ->
                    FilterChip(
                        selected = selectedVoiceSpeed == speed,
                        onClick = { onSelectVoiceSpeed(speed) },
                        label = { Text(speed.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer
                        ),
                        modifier = Modifier.testTag("voice_speed_${speed.name.lowercase()}")
                    )
                }
            }
        }

        item(key = "gender_chips") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedGender == null,
                    onClick = { selectedGender = null },
                    label = { Text("All (${GeminiVoice.entries.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier.testTag("voice_filter_all")
                )
                FilterChip(
                    selected = selectedGender == VoiceGender.FEMALE,
                    onClick = { selectedGender = VoiceGender.FEMALE },
                    label = { Text("Female ($femaleCount)") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                    ),
                    modifier = Modifier.testTag("voice_filter_female")
                )
                FilterChip(
                    selected = selectedGender == VoiceGender.MALE,
                    onClick = { selectedGender = VoiceGender.MALE },
                    label = { Text("Male ($maleCount)") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.tertiaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onTertiaryContainer
                    ),
                    modifier = Modifier.testTag("voice_filter_male")
                )
            }
        }

        item(key = "search_bar") {
            OutlinedTextField(
                value = voiceQuery,
                onValueChange = { voiceQuery = it },
                placeholder = { Text(stringResource(R.string.gemini_voice_search_hint)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    if (voiceQuery.isNotEmpty()) {
                        IconButton(onClick = { voiceQuery = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear search",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("voice_search_field")
            )
        }

        items(filteredVoices, key = { it.voiceName }) { voice ->
            val isSelected = voice == selectedVoice
            val isPreviewing = voice == previewingVoice
            val genderBadgeContainer = if (voice.gender == VoiceGender.FEMALE) {
                MaterialTheme.colorScheme.secondaryContainer
            } else {
                MaterialTheme.colorScheme.tertiaryContainer
            }
            val genderBadgeContent = if (voice.gender == VoiceGender.FEMALE) {
                MaterialTheme.colorScheme.onSecondaryContainer
            } else {
                MaterialTheme.colorScheme.onTertiaryContainer
            }

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(18.dp)
                    )
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onSelectVoice(voice) }
                    .testTag("gemini_voice_option_${voice.voiceName.lowercase()}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(
                                if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = null,
                            tint = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = voice.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = genderBadgeContainer
                            ) {
                                Text(
                                    text = voice.gender.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = genderBadgeContent,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = voice.style,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { onPreviewVoice(voice) },
                        modifier = Modifier.testTag("preview_voice_${voice.voiceName.lowercase()}")
                    ) {
                        when {
                            isPreviewing && isSynthesizing -> {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            isPreviewing -> {
                                Icon(
                                    imageVector = Icons.Rounded.Stop,
                                    contentDescription = stringResource(R.string.gemini_voice_stop),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            else -> {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = stringResource(R.string.gemini_voice_preview),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PersonaPickerContent(
    selectedPersona: AiPersona,
    selectedModelMode: AiModelMode,
    customPersonas: List<CustomPersona>,
    selectedCustomPersonaId: String?,
    onSelectModelMode: (AiModelMode) -> Unit,
    onSelect: (AiPersona) -> Unit,
    onSelectCustomPersona: (CustomPersona) -> Unit,
    onSaveCustomPersona: (String, String, String) -> Unit,
    onDeleteCustomPersona: (String) -> Unit
) {
    var showCreateDialog by remember { mutableStateOf(false) }
    var draftName by remember { mutableStateOf("") }
    var draftTagline by remember { mutableStateOf("") }
    var draftPrompt by remember { mutableStateOf("") }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = { showCreateDialog = false },
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
            title = { Text(stringResource(R.string.custom_persona_create_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = draftName,
                        onValueChange = { draftName = it },
                        label = { Text(stringResource(R.string.custom_persona_name_label)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_persona_name_input")
                    )
                    OutlinedTextField(
                        value = draftTagline,
                        onValueChange = { draftTagline = it },
                        label = { Text(stringResource(R.string.custom_persona_tagline_label)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_persona_tagline_input")
                    )
                    OutlinedTextField(
                        value = draftPrompt,
                        onValueChange = { draftPrompt = it },
                        label = { Text(stringResource(R.string.custom_persona_prompt_label)) },
                        minLines = 3,
                        maxLines = 5,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("custom_persona_prompt_input")
                    )
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (draftName.isNotBlank() && draftPrompt.isNotBlank()) {
                            onSaveCustomPersona(draftName, draftTagline, draftPrompt)
                            draftName = ""
                            draftTagline = ""
                            draftPrompt = ""
                            showCreateDialog = false
                        }
                    },
                    modifier = Modifier.testTag("save_custom_persona_button")
                ) {
                    Text(stringResource(R.string.chat_rename_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateDialog = false }) {
                    Text(stringResource(R.string.history_cancel))
                }
            }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
            .padding(bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = stringResource(R.string.chat_model_mode_title),
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = stringResource(R.string.chat_model_mode_subtitle),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(2.dp))
        AiModelMode.entries.forEach { mode ->
            val isModeSelected = mode == selectedModelMode
            val modeIcon = when (mode) {
                AiModelMode.FAST -> Icons.Rounded.Speed
                AiModelMode.BALANCED -> Icons.Rounded.AutoAwesome
                AiModelMode.DEEP -> Icons.Rounded.Psychology
                AiModelMode.AGENT -> Icons.Rounded.SmartToy
                AiModelMode.RESEARCH -> Icons.Rounded.TravelExplore
                AiModelMode.LEARNING -> Icons.Rounded.School
            }
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (isModeSelected) {
                    MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = if (isModeSelected) 1.5.dp else 1.dp,
                        color = if (isModeSelected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(18.dp)
                    )
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onSelectModelMode(mode) }
                    .testTag("model_mode_option_${mode.id}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = modeIcon,
                        contentDescription = null,
                        tint = if (isModeSelected) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = mode.tagline,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isModeSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.tertiary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = "Choose Lumina's mode",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Adjusts tone, reasoning style, and response format.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(2.dp))
        AiPersona.entries.forEach { persona ->
            val isSelected = selectedCustomPersonaId == null && persona == selectedPersona
            val icon = when (persona) {
                AiPersona.ASSISTANT -> Icons.Rounded.AutoAwesome
                AiPersona.CODER -> Icons.Rounded.Code
                AiPersona.WRITER -> Icons.Outlined.EditNote
                AiPersona.TUTOR -> Icons.Rounded.School
                AiPersona.VILLAGE -> Icons.Rounded.Groups
            }
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(18.dp)
                    )
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onSelect(persona) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = persona.label,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = persona.tagline,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.custom_personas_section),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            OutlinedButton(
                onClick = { showCreateDialog = true },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("create_custom_persona_button")
            ) {
                Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(stringResource(R.string.custom_persona_new))
            }
        }
        customPersonas.forEach { custom ->
            val isSelected = selectedCustomPersonaId == custom.id
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(18.dp)
                    )
                    .clip(RoundedCornerShape(18.dp))
                    .clickable { onSelectCustomPersona(custom) }
                    .testTag("custom_persona_card_${custom.id}")
            ) {
                Row(
                    modifier = Modifier.padding(start = 16.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = custom.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = custom.tagline,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isSelected) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = "Selected",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(end = 6.dp)
                        )
                    }
                    IconButton(
                        onClick = { onDeleteCustomPersona(custom.id) },
                        modifier = Modifier.testTag("delete_custom_persona_${custom.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete personality",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ShareLinkResultDialog(
    shareUrl: String,
    shareToken: String,
    onRevoke: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = { Text(stringResource(R.string.share_link_ready_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = stringResource(R.string.share_link_ready_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = shareUrl,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(12.dp)
                            .testTag("share_link_url_text")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { copyToClipboard(context, shareUrl) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("copy_share_link_button")
                    ) {
                        Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.chat_copy))
                    }
                    Button(
                        onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                putExtra(Intent.EXTRA_TEXT, shareUrl)
                                type = "text/plain"
                            }
                            context.startActivity(Intent.createChooser(sendIntent, "Share Lumina Chat"))
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("system_share_link_button")
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.chat_share))
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done")
            }
        },
        dismissButton = {
            if (shareToken.isNotBlank()) {
                TextButton(
                    onClick = onRevoke,
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("revoke_share_link_button")
                ) {
                    Text(stringResource(R.string.share_revoke_link))
                }
            }
        }
    )
}

@Composable
internal fun SharedChatViewerDialog(
    snapshot: SharedChatSnapshot?,
    error: String?,
    isLoading: Boolean,
    onLoadToken: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var linkDraft by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        title = {
            Text(
                text = snapshot?.title ?: stringResource(R.string.share_open_link_title)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
                    .testTag("shared_chat_viewer_dialog"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (snapshot == null) {
                    Text(
                        text = stringResource(R.string.share_open_link_desc),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = linkDraft,
                        onValueChange = { linkDraft = it },
                        label = { Text(stringResource(R.string.share_link_input_hint)) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("shared_link_input")
                    )
                    Button(
                        onClick = { onLoadToken(linkDraft) },
                        enabled = !isLoading && linkDraft.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("load_shared_link_button")
                    ) {
                        Text(if (isLoading) "Loading…" else stringResource(R.string.share_load_button))
                    }
                    if (!error.isNullOrBlank()) {
                        ErrorBanner(message = error, onRetry = { onLoadToken(linkDraft) })
                    }
                } else {
                    Text(
                        text = "Shared by ${snapshot.ownerName} · ${snapshot.personaLabel}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                    snapshot.parsedMessages().forEach { item ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (item.role == "user") {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainer
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = if (item.role == "user") "User" else "Lumina",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                FormattedMarkdownText(content = item.text)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
