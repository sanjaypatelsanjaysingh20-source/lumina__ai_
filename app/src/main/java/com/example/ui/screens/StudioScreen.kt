package com.example.ui.screens

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Chat
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.automirrored.rounded.NoteAdd
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Draw
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Quiz
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ScreenshotMonitor
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material.icons.rounded.Web
import androidx.compose.runtime.rememberCoroutineScope
import androidx.core.content.FileProvider
import com.example.audio.rememberVoiceDictation
import com.example.data.ExportFormat
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AssistantTask
import com.example.model.CanvasMode
import com.example.model.ExplainerResult
import com.example.model.ExportArtifact
import com.example.model.GeneratedFileFormat
import com.example.model.GeneratedImageRecord
import com.example.model.IdeaCard
import com.example.model.KnowledgeDoc
import com.example.model.MemoryItem
import com.example.model.StudioCategory
import com.example.model.StudioTool
import com.example.model.StudioUiState
import com.example.model.SummaryResult
import com.example.model.TaskPriority
import com.example.model.TranslationResult
import com.example.ui.components.ErrorBanner
import com.example.ui.components.FormattedMarkdownText
import com.example.ui.components.ThinkingPulseIndicator
import com.example.ui.components.copyToClipboard

private val WRITER_TONES = listOf("Professional", "Warm", "Bold", "Concise", "Playful")
private val WRITER_LENGTHS = listOf("Short", "Medium", "Detailed")
private val TRANSLATE_LANGUAGES = listOf("English", "Spanish", "French", "Hindi", "Japanese", "German", "Portuguese", "Arabic", "Korean", "Mandarin")
private val TRANSLATE_SOURCE_LANGUAGES = listOf("Auto-detect") + TRANSLATE_LANGUAGES
private val EXPLAIN_LEVELS = listOf("Simple (ELI5)", "High School", "College", "Expert")
private val IMAGE_STYLES = listOf("Realistic", "Cinematic", "3D Render", "Anime", "Digital Art", "Natural")
private val IMAGE_RATIOS = listOf("1:1", "16:9", "9:16", "4:3")
private val WEBSITE_STYLES = listOf("Modern Dark Glass", "Minimal Light", "Vibrant SaaS", "Portfolio Editorial")
private val APP_ARCH_OPTIONS = listOf("MVVM + Compose", "Clean Architecture", "Offline-First Room")
private val DOCUMENT_MIME_TYPES = arrayOf(
    "application/pdf",
    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
    "text/plain",
    "text/csv",
    "application/json",
    "text/markdown"
)

@Composable
fun StudioScreen(
    activeTool: StudioTool?,
    input: String,
    optionPrimary: String,
    optionSecondary: String,
    studioBitmap: Bitmap?,
    documentName: String? = null,
    documentMime: String? = null,
    documentSizeBytes: Long = 0L,
    videoName: String? = null,
    videoMime: String? = null,
    videoSizeBytes: Long = 0L,
    generatedImages: List<GeneratedImageRecord> = emptyList(),
    knowledgeDocs: List<KnowledgeDoc> = emptyList(),
    kbSearchQuery: String = "",
    kbSelectedDocIds: Set<String> = emptySet(),
    kbQuestion: String = "",
    memories: List<MemoryItem> = emptyList(),
    memoryEnabled: Boolean = true,
    exportArtifacts: List<ExportArtifact> = emptyList(),
    savedChatsCount: Int = 0,
    mediaCacheBytes: Long = 0L,
    liveCameraAutoScan: Boolean = false,
    assistantTasks: List<AssistantTask> = emptyList(),
    speakingMessageId: String? = null,
    isSynthesizingVoice: Boolean = false,
    uiState: StudioUiState,
    onOpenTool: (StudioTool) -> Unit,
    onCloseTool: () -> Unit,
    onInputChange: (String) -> Unit,
    onOptionPrimaryChange: (String) -> Unit,
    onOptionSecondaryChange: (String) -> Unit,
    onToggleLiveCameraAutoScan: (Boolean) -> Unit = {},
    onAnalyzeLiveCameraFrame: (Bitmap) -> Unit = {},
    onApproveAgentPlan: () -> Unit = {},
    onCancelAgentPlan: () -> Unit = {},
    onCanvasUpdateContent: (String, Boolean) -> Unit = { _, _ -> },
    onCanvasChangeMode: (CanvasMode) -> Unit = {},
    onCanvasTransform: (String) -> Unit = {},
    onCanvasUndo: () -> Unit = {},
    onCanvasNewDraft: () -> Unit = {},
    onAddAssistantTask: (String, String, String, TaskPriority) -> Unit = { _, _, _, _ -> },
    onAddAssistantTaskWithNotification: ((String, String, String, TaskPriority, Boolean) -> Unit)? = null,
    onToggleAssistantTask: (String, Boolean) -> Unit = { _, _ -> },
    onDeleteAssistantTask: (String) -> Unit = {},
    onClearCompletedAssistantTasks: () -> Unit = {},
    onPlanAssistantTasksWithAi: () -> Unit = {},
    onSpeakText: (String, String) -> Unit = { _, _ -> },
    onAttachImage: (Uri) -> Unit,
    onSetBitmap: (Bitmap) -> Unit = {},
    onClearImage: () -> Unit = {},
    onAttachDocument: (Uri) -> Unit = {},
    onClearDocument: () -> Unit = {},
    onAttachVideo: (Uri) -> Unit = {},
    onClearVideo: () -> Unit = {},
    onSaveImageToGallery: suspend (Bitmap) -> Boolean = { false },
    onCacheImage: (Bitmap) -> File? = { null },
    onUseHistoryImageAsRef: (GeneratedImageRecord) -> Unit = {},
    onRegenerateHistoryImage: (GeneratedImageRecord) -> Unit = {},
    onSaveHistoryImageToGallery: (GeneratedImageRecord) -> Unit = {},
    onDeleteHistoryImage: (GeneratedImageRecord) -> Unit = {},
    onAddKbDocuments: (List<Uri>) -> Unit = {},
    onKbSearchChange: (String) -> Unit = {},
    onToggleKbDocSelection: (String) -> Unit = {},
    onDeleteKbDoc: (String) -> Unit = {},
    onKbQuestionChange: (String) -> Unit = {},
    onAskKnowledgeBase: () -> Unit = {},
    onToggleMemoryEnabled: (Boolean) -> Unit = {},
    onSaveMemory: (String, String, MemoryItem?) -> Unit = { _, _, _ -> },
    onDeleteMemory: (String) -> Unit = {},
    onClearAllMemories: () -> Unit = {},
    onExportAllChats: (ExportFormat) -> Unit = {},
    onClearMediaCache: () -> Unit = {},
    onRunTool: () -> Unit,
    onContinueInChat: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    when (activeTool) {
        null -> StudioHubGrid(
            onOpenTool = onOpenTool,
            modifier = modifier
        )
        StudioTool.AGENT -> AgentModeWorkspace(
            input = input,
            uiState = uiState,
            onBack = onCloseTool,
            onInputChange = onInputChange,
            onCreatePlan = onRunTool,
            onApproveAndRun = onApproveAgentPlan,
            onCancelPlan = onCancelAgentPlan,
            onContinueInChat = onContinueInChat,
            modifier = modifier
        )
        StudioTool.CANVAS -> CanvasWorkspace(
            input = input,
            uiState = uiState,
            onBack = onCloseTool,
            onInputChange = onInputChange,
            onGenerateDraft = onRunTool,
            onUpdateContent = onCanvasUpdateContent,
            onChangeMode = onCanvasChangeMode,
            onTransform = onCanvasTransform,
            onUndo = onCanvasUndo,
            onNewDraft = onCanvasNewDraft,
            onContinueInChat = onContinueInChat,
            modifier = modifier
        )
        StudioTool.FILE_CREATOR -> FileCreatorWorkspace(
            input = input,
            selectedFormatId = optionPrimary.ifBlank { GeneratedFileFormat.PDF.extension },
            uiState = uiState,
            onBack = onCloseTool,
            onInputChange = onInputChange,
            onSelectFormat = { fmt -> onOptionPrimaryChange(fmt.extension) },
            onGenerateFile = onRunTool,
            onResetResult = onCanvasNewDraft,
            modifier = modifier
        )
        StudioTool.ASSISTANT -> PersonalAssistantWorkspace(
            input = input,
            tasks = assistantTasks,
            uiState = uiState,
            onBack = onCloseTool,
            onInputChange = onInputChange,
            onPlanWithAi = onPlanAssistantTasksWithAi,
            onAddTask = onAddAssistantTask,
            onToggleTask = onToggleAssistantTask,
            onDeleteTask = onDeleteAssistantTask,
            onClearCompleted = onClearCompletedAssistantTasks,
            modifier = modifier,
            onAddTaskWithNotification = onAddAssistantTaskWithNotification
        )
        StudioTool.KNOWLEDGE_BASE -> KnowledgeBaseWorkspace(
            docs = knowledgeDocs,
            searchQuery = kbSearchQuery,
            selectedDocIds = kbSelectedDocIds,
            question = kbQuestion,
            uiState = uiState,
            onBack = onCloseTool,
            onAddDocuments = onAddKbDocuments,
            onSearchQueryChange = onKbSearchChange,
            onToggleDocSelection = onToggleKbDocSelection,
            onDeleteDoc = onDeleteKbDoc,
            onQuestionChange = onKbQuestionChange,
            onAskKnowledgeBase = onAskKnowledgeBase,
            onContinueInChat = onContinueInChat,
            modifier = modifier
        )
        StudioTool.MEMORY_MANAGER -> MemoryManagerWorkspace(
            memories = memories,
            memoryEnabled = memoryEnabled,
            onBack = onCloseTool,
            onToggleMemoryEnabled = onToggleMemoryEnabled,
            onSaveMemory = onSaveMemory,
            onDeleteMemory = onDeleteMemory,
            onClearAllMemories = onClearAllMemories,
            modifier = modifier
        )
        StudioTool.EXPORT_CENTER -> ExportCenterWorkspace(
            savedChatsCount = savedChatsCount,
            exportArtifacts = exportArtifacts,
            mediaCacheBytes = mediaCacheBytes,
            onBack = onCloseTool,
            onExportAllChats = onExportAllChats,
            onClearMediaCache = onClearMediaCache,
            modifier = modifier
        )
        else -> {
            BackHandler(onBack = onCloseTool)
            StudioToolWorkspace(
                tool = activeTool,
                input = input,
                optionPrimary = optionPrimary,
                optionSecondary = optionSecondary,
                studioBitmap = studioBitmap,
                documentName = documentName,
                documentMime = documentMime,
                documentSizeBytes = documentSizeBytes,
                videoName = videoName,
                videoMime = videoMime,
                videoSizeBytes = videoSizeBytes,
                generatedImages = generatedImages,
                liveCameraAutoScan = liveCameraAutoScan,
                speakingMessageId = speakingMessageId,
                isSynthesizingVoice = isSynthesizingVoice,
                uiState = uiState,
                onBack = onCloseTool,
                onInputChange = onInputChange,
                onOptionPrimaryChange = onOptionPrimaryChange,
                onOptionSecondaryChange = onOptionSecondaryChange,
                onToggleLiveCameraAutoScan = onToggleLiveCameraAutoScan,
                onAnalyzeLiveCameraFrame = onAnalyzeLiveCameraFrame,
                onSpeakText = onSpeakText,
                onAttachImage = onAttachImage,
                onSetBitmap = onSetBitmap,
                onClearImage = onClearImage,
                onAttachDocument = onAttachDocument,
                onClearDocument = onClearDocument,
                onAttachVideo = onAttachVideo,
                onClearVideo = onClearVideo,
                onSaveImageToGallery = onSaveImageToGallery,
                onCacheImage = onCacheImage,
                onUseHistoryImageAsRef = onUseHistoryImageAsRef,
                onRegenerateHistoryImage = onRegenerateHistoryImage,
                onSaveHistoryImageToGallery = onSaveHistoryImageToGallery,
                onDeleteHistoryImage = onDeleteHistoryImage,
                onRunTool = onRunTool,
                onContinueInChat = onContinueInChat,
                modifier = modifier
            )
        }
    }
}

@Composable
private fun StudioHubGrid(
    onOpenTool: (StudioTool) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .testTag("studio_hub_screen"),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Text(
                text = stringResource(R.string.studio_title),
                style = MaterialTheme.typography.headlineLarge,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { heading() }
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.studio_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(18.dp))

            StudioCategory.entries.forEach { category ->
                val tools = StudioTool.entries.filter { it.category == category }
                if (tools.isNotEmpty()) {
                    Text(
                        text = category.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(start = 4.dp, bottom = 10.dp, top = 6.dp)
                    )
                    tools.chunked(2).forEach { rowTools ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            rowTools.forEach { tool ->
                                StudioToolTile(
                                    tool = tool,
                                    onClick = { onOpenTool(tool) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                            if (rowTools.size == 1) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                        Spacer(modifier = Modifier.height(14.dp))
                    }
                }
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun StudioToolTile(
    tool: StudioTool,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (icon, tint, containerTint) = when (tool) {
        StudioTool.VIDEO -> Triple(Icons.Rounded.VideoLibrary, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
        StudioTool.CAMERA -> Triple(Icons.Rounded.CameraAlt, MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.secondaryContainer)
        StudioTool.SCREEN -> Triple(Icons.Rounded.ScreenshotMonitor, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.tertiaryContainer)
        StudioTool.VISION -> Triple(Icons.Rounded.ImageSearch, MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.secondaryContainer)
        StudioTool.IMAGE_GEN -> Triple(Icons.Rounded.Palette, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
        StudioTool.DOCUMENT -> Triple(Icons.Rounded.Description, MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.secondaryContainer)
        StudioTool.WEBSITE_BUILDER -> Triple(Icons.Rounded.Web, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
        StudioTool.APP_BUILDER -> Triple(Icons.Rounded.PhoneAndroid, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.tertiaryContainer)
        StudioTool.AGENT -> Triple(Icons.Rounded.SmartToy, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
        StudioTool.CANVAS -> Triple(Icons.Rounded.Draw, MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.secondaryContainer)
        StudioTool.MATH_SOLVER -> Triple(Icons.Rounded.Calculate, MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.secondaryContainer)
        StudioTool.FILE_CREATOR -> Triple(Icons.AutoMirrored.Rounded.NoteAdd, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
        StudioTool.ASSISTANT -> Triple(Icons.AutoMirrored.Rounded.EventNote, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.tertiaryContainer)
        StudioTool.KNOWLEDGE_BASE -> Triple(Icons.Rounded.FolderCopy, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
        StudioTool.MEMORY_MANAGER -> Triple(Icons.Rounded.Memory, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.tertiaryContainer)
        StudioTool.EXPORT_CENTER -> Triple(Icons.Rounded.FileDownload, MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.secondaryContainer)
        StudioTool.SUMMARIZE -> Triple(Icons.Rounded.Summarize, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
        StudioTool.WRITE -> Triple(Icons.Rounded.EditNote, MaterialTheme.colorScheme.secondary, MaterialTheme.colorScheme.secondaryContainer)
        StudioTool.TRANSLATE -> Triple(Icons.Rounded.Translate, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.tertiaryContainer)
        StudioTool.EXPLAIN -> Triple(Icons.Rounded.School, MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.primaryContainer)
        StudioTool.IDEAS -> Triple(Icons.Rounded.Bolt, MaterialTheme.colorScheme.tertiary, MaterialTheme.colorScheme.tertiaryContainer)
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(24.dp)
            )
            .clip(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .testTag("studio_tool_${tool.id}")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(containerTint),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = tint,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = tool.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = tool.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    minLines = 2,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun StudioToolWorkspace(
    tool: StudioTool,
    input: String,
    optionPrimary: String,
    optionSecondary: String,
    studioBitmap: Bitmap?,
    documentName: String?,
    documentMime: String?,
    documentSizeBytes: Long,
    videoName: String?,
    videoMime: String?,
    videoSizeBytes: Long,
    generatedImages: List<GeneratedImageRecord>,
    liveCameraAutoScan: Boolean,
    speakingMessageId: String?,
    isSynthesizingVoice: Boolean,
    uiState: StudioUiState,
    onBack: () -> Unit,
    onInputChange: (String) -> Unit,
    onOptionPrimaryChange: (String) -> Unit,
    onOptionSecondaryChange: (String) -> Unit,
    onToggleLiveCameraAutoScan: (Boolean) -> Unit,
    onAnalyzeLiveCameraFrame: (Bitmap) -> Unit,
    onSpeakText: (String, String) -> Unit,
    onAttachImage: (Uri) -> Unit,
    onSetBitmap: (Bitmap) -> Unit,
    onClearImage: () -> Unit,
    onAttachDocument: (Uri) -> Unit,
    onClearDocument: () -> Unit,
    onAttachVideo: (Uri) -> Unit,
    onClearVideo: () -> Unit,
    onSaveImageToGallery: suspend (Bitmap) -> Boolean,
    onCacheImage: (Bitmap) -> File?,
    onUseHistoryImageAsRef: (GeneratedImageRecord) -> Unit,
    onRegenerateHistoryImage: (GeneratedImageRecord) -> Unit,
    onSaveHistoryImageToGallery: (GeneratedImageRecord) -> Unit,
    onDeleteHistoryImage: (GeneratedImageRecord) -> Unit,
    onRunTool: () -> Unit,
    onContinueInChat: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val voice = rememberVoiceDictation(
        currentText = input,
        onTextResult = onInputChange
    )
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) onAttachImage(uri)
    }
    val documentPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) onAttachDocument(uri)
    }

    val isLoading = uiState is StudioUiState.Loading

    Column(
        modifier = modifier
            .fillMaxSize()
            .imePadding()
    ) {
        // Workspace Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("studio_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.studio_back),
                    tint = MaterialTheme.colorScheme.onBackground
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Column {
                Text(
                    text = tool.title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.semantics { heading() }
                )
                Text(
                    text = tool.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 720.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Video Picker Card (Video AI)
                if (tool == StudioTool.VIDEO) {
                    VideoPickerCard(
                        videoName = videoName,
                        videoMime = videoMime,
                        videoSizeBytes = videoSizeBytes,
                        onAttachVideo = onAttachVideo,
                        onClearVideo = onClearVideo
                    )
                }

                // Live Camera Card (Camera AI)
                if (tool == StudioTool.CAMERA) {
                    LiveCameraCard(
                        capturedBitmap = studioBitmap,
                        liveScanEnabled = liveCameraAutoScan,
                        onToggleLiveScan = onToggleLiveCameraAutoScan,
                        onLiveFrameAnalyze = onAnalyzeLiveCameraFrame,
                        onCaptured = onSetBitmap,
                        onClear = onClearImage
                    )
                }

                // Screen Understanding Card
                if (tool == StudioTool.SCREEN) {
                    ScreenUnderstandingCard(
                        screenshotBitmap = studioBitmap,
                        onAttachScreenshot = onAttachImage,
                        onQuickPrompt = { quick -> onInputChange(quick) }
                    )
                }

                // Document Picker Card (PDF, TXT, CSV, JSON, MD)
                if (tool == StudioTool.DOCUMENT) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(
                                width = 1.dp,
                                color = if (documentName != null) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant
                                },
                                shape = RoundedCornerShape(22.dp)
                            )
                            .clip(RoundedCornerShape(22.dp))
                            .clickable { documentPicker.launch(DOCUMENT_MIME_TYPES) }
                            .testTag("studio_pick_document_card")
                    ) {
                        if (documentName != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MaterialTheme.colorScheme.secondaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Description,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.secondary
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = documentName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val sizeLabel = rememberFileSize(documentSizeBytes)
                                    val typeLabel = documentMime?.substringAfterLast('/')?.uppercase().orEmpty()
                                    Text(
                                        text = listOf(typeLabel, sizeLabel).filter { it.isNotBlank() }.joinToString(" · "),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(
                                    onClick = onClearDocument,
                                    modifier = Modifier.testTag("studio_clear_document_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.studio_remove_file),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(22.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.UploadFile,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(34.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = stringResource(R.string.studio_pick_document),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = stringResource(R.string.studio_document_hint),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Photo Picker Card (Vision required; optional for Image Studio editing & Math Solver)
                if (tool == StudioTool.VISION || tool == StudioTool.IMAGE_GEN || tool == StudioTool.MATH_SOLVER) {
                    val isOptionalPhoto = tool != StudioTool.VISION
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(if (studioBitmap != null) 210.dp else if (isOptionalPhoto) 118.dp else 148.dp)
                            .border(
                                width = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant,
                                shape = RoundedCornerShape(22.dp)
                            )
                            .clip(RoundedCornerShape(22.dp))
                            .clickable {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            .testTag("studio_pick_photo_card")
                    ) {
                        if (studioBitmap != null) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                Image(
                                    bitmap = studioBitmap.asImageBitmap(),
                                    contentDescription = "Selected photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                                if (isOptionalPhoto) {
                                    IconButton(
                                        onClick = onClearImage,
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp)
                                            .testTag("studio_clear_photo_button")
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Close,
                                                contentDescription = stringResource(R.string.studio_remove_file),
                                                tint = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.studio_change_image),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.AddPhotoAlternate,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(if (isOptionalPhoto) 28.dp else 34.dp)
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = stringResource(
                                        when (tool) {
                                            StudioTool.IMAGE_GEN -> R.string.studio_pick_reference_image
                                            StudioTool.MATH_SOLVER -> R.string.studio_pick_math_image
                                            else -> R.string.studio_pick_image
                                        }
                                    ),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (!isOptionalPhoto) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = stringResource(R.string.studio_no_image),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else if (tool == StudioTool.IMAGE_GEN) {
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = stringResource(R.string.studio_image_edit_hint),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                // Contextual Options Chips
                when (tool) {
                    StudioTool.WRITE -> {
                        OptionChipRow("Tone", WRITER_TONES, optionPrimary, onOptionPrimaryChange)
                        OptionChipRow("Length", WRITER_LENGTHS, optionSecondary, onOptionSecondaryChange)
                    }
                    StudioTool.TRANSLATE -> {
                        val sourceLang = optionSecondary.ifBlank { "Auto-detect" }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "From: $sourceLang  →  To: $optionPrimary",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            IconButton(
                                onClick = {
                                    if (sourceLang != "Auto-detect") {
                                        val prevTarget = optionPrimary
                                        onOptionPrimaryChange(sourceLang)
                                        onOptionSecondaryChange(prevTarget)
                                    } else {
                                        val prevTarget = optionPrimary
                                        onOptionPrimaryChange("English")
                                        onOptionSecondaryChange(prevTarget)
                                    }
                                },
                                modifier = Modifier.testTag("translator_swap_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SwapHoriz,
                                    contentDescription = stringResource(R.string.translator_swap_languages),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        OptionChipRow("Source language", TRANSLATE_SOURCE_LANGUAGES, sourceLang, onOptionSecondaryChange)
                        OptionChipRow("Target language", TRANSLATE_LANGUAGES, optionPrimary, onOptionPrimaryChange)
                    }
                    StudioTool.EXPLAIN -> {
                        OptionChipRow("Depth", EXPLAIN_LEVELS, optionPrimary, onOptionPrimaryChange)
                    }
                    StudioTool.IMAGE_GEN -> {
                        OptionChipRow("Style", IMAGE_STYLES, optionPrimary, onOptionPrimaryChange)
                        OptionChipRow("Aspect ratio", IMAGE_RATIOS, optionSecondary, onOptionSecondaryChange)
                    }
                    StudioTool.WEBSITE_BUILDER -> {
                        OptionChipRow("Design style", WEBSITE_STYLES, optionPrimary, onOptionPrimaryChange)
                    }
                    StudioTool.APP_BUILDER -> {
                        OptionChipRow("Architecture", APP_ARCH_OPTIONS, optionPrimary, onOptionPrimaryChange)
                    }
                    else -> Unit
                }

                // Input Field
                OutlinedTextField(
                    value = input,
                    onValueChange = onInputChange,
                    label = { Text(tool.inputLabel) },
                    placeholder = { Text(tool.inputPlaceholder) },
                    minLines = if (tool == StudioTool.VISION || tool == StudioTool.DOCUMENT) 2 else 4,
                    maxLines = 8,
                    shape = RoundedCornerShape(20.dp),
                    trailingIcon = {
                        IconButton(
                            onClick = { voice.toggle() },
                            enabled = !isLoading,
                            modifier = Modifier.testTag("studio_mic_button")
                        ) {
                            Icon(
                                imageVector = if (voice.isListening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                                contentDescription = stringResource(
                                    if (voice.isListening) R.string.voice_stop_dictate else R.string.voice_dictate
                                ),
                                tint = if (voice.isListening) {
                                    MaterialTheme.colorScheme.error
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            )
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_input_field")
                )

                Button(
                    onClick = {
                        if (voice.isListening) voice.stop()
                        onRunTool()
                    },
                    enabled = !isLoading,
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("studio_generate_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isLoading) stringResource(R.string.studio_generating) else tool.actionLabel,
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                // Result States
                when (uiState) {
                    StudioUiState.Idle -> Unit

                    StudioUiState.Loading -> {
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Box(modifier = Modifier.padding(24.dp)) {
                                ThinkingPulseIndicator(
                                    label = stringResource(
                                        if (tool == StudioTool.IMAGE_GEN) R.string.studio_generating_image
                                        else R.string.studio_generating
                                    )
                                )
                            }
                        }
                    }

                    is StudioUiState.StreamingText -> {
                        ResultCardContainer(title = "Live Draft") {
                            FormattedMarkdownText(content = uiState.text)
                        }
                    }

                    is StudioUiState.ImageSuccess -> {
                        ResultCardContainer(title = "${uiState.style} · ${uiState.aspectRatio}") {
                            Image(
                                bitmap = uiState.bitmap.asImageBitmap(),
                                contentDescription = uiState.prompt,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 420.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .border(
                                        width = 1.dp,
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                        shape = RoundedCornerShape(18.dp)
                                    )
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = uiState.prompt,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        val cached = onCacheImage(uiState.bitmap)
                                        if (cached != null) {
                                            runCatching {
                                                val uri = FileProvider.getUriForFile(
                                                    context,
                                                    "${context.packageName}.fileprovider",
                                                    cached
                                                )
                                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "image/png"
                                                    putExtra(Intent.EXTRA_STREAM, uri)
                                                    putExtra(Intent.EXTRA_TEXT, uiState.prompt)
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                context.startActivity(Intent.createChooser(shareIntent, "Share generated image"))
                                            }.onFailure {
                                                Toast.makeText(context, "Unable to share image.", Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("studio_share_image_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.studio_share_image))
                                }
                                val savedGalleryMsg = stringResource(R.string.studio_saved_gallery)
                                val saveFailedMsg = stringResource(R.string.studio_save_failed)
                                Button(
                                    onClick = {
                                        scope.launch {
                                            val saved = onSaveImageToGallery(uiState.bitmap)
                                            Toast.makeText(
                                                context,
                                                if (saved) savedGalleryMsg else saveFailedMsg,
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    modifier = Modifier
                                        .weight(1.3f)
                                        .testTag("studio_save_gallery_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Download,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.studio_save_gallery))
                                }
                            }
                        }
                    }

                    is StudioUiState.TextSuccess -> {
                        ResultCardContainer(title = uiState.title) {
                            FormattedMarkdownText(content = uiState.text)
                            Spacer(modifier = Modifier.height(14.dp))
                            ResultActionRow(
                                onCopy = { copyToClipboard(context, uiState.text) },
                                onContinue = {
                                    val userCtx = when (tool) {
                                        StudioTool.VISION -> "Analyze photo: ${input.ifBlank { "General inspection" }}"
                                        StudioTool.DOCUMENT -> "Analyze document (${documentName ?: "file"}): ${input.ifBlank { "Summary" }}"
                                        StudioTool.MATH_SOLVER -> "Solve: ${input.ifBlank { "Attached problem photo" }}"
                                        else -> "${tool.title}: $input"
                                    }
                                    onContinueInChat(userCtx, uiState.text)
                                }
                            )
                        }
                    }

                    is StudioUiState.SummarySuccess -> {
                        SummaryResultView(
                            result = uiState.result,
                            onCopy = {
                                val flat = buildString {
                                    appendLine("TL;DR: ${uiState.result.tldr}")
                                    appendLine("\nKey Points:")
                                    uiState.result.keyPoints.forEach { appendLine("- $it") }
                                    if (uiState.result.actionItems.isNotEmpty()) {
                                        appendLine("\nAction Items:")
                                        uiState.result.actionItems.forEach { appendLine("- $it") }
                                    }
                                }
                                copyToClipboard(context, flat)
                            },
                            onContinue = {
                                val flat = "**TL;DR:** ${uiState.result.tldr}\n\n" +
                                    uiState.result.keyPoints.joinToString("\n") { "- $it" }
                                onContinueInChat("Summarize this text:\n$input", flat)
                            }
                        )
                    }

                    is StudioUiState.TranslationSuccess -> {
                        val translationSpeechId = "translation_result"
                        val isSpeakingThis = speakingMessageId == translationSpeechId
                        TranslationResultView(
                            targetLanguage = uiState.targetLanguage,
                            result = uiState.result,
                            isSpeaking = isSpeakingThis && !isSynthesizingVoice,
                            isSynthesizing = isSpeakingThis && isSynthesizingVoice,
                            onSpeak = {
                                onSpeakText(translationSpeechId, uiState.result.translatedText)
                            },
                            onCopy = { copyToClipboard(context, uiState.result.translatedText) },
                            onContinue = {
                                onContinueInChat(
                                    "Translate to ${uiState.targetLanguage}: $input",
                                    "${uiState.result.translatedText}\n\n*Note:* ${uiState.result.toneTip}"
                                )
                            }
                        )
                    }

                    is StudioUiState.ExplainerSuccess -> {
                        ExplainerResultView(
                            result = uiState.result,
                            onCopy = {
                                val flat = "${uiState.result.title}\n\n${uiState.result.explanation}\n\nAnalogy: ${uiState.result.analogy}"
                                copyToClipboard(context, flat)
                            },
                            onContinue = {
                                val flat = "## ${uiState.result.title}\n${uiState.result.explanation}\n\n**Analogy:** ${uiState.result.analogy}\n\n**Quick check:** ${uiState.result.quizQuestion}"
                                onContinueInChat("Explain: $input", flat)
                            }
                        )
                    }

                    is StudioUiState.IdeasSuccess -> {
                        IdeasResultView(
                            topic = uiState.topic,
                            ideas = uiState.ideas,
                            onCopy = {
                                val flat = uiState.ideas.joinToString("\n\n") {
                                    "${it.title} (${it.impact})\n${it.pitch}\nFirst step: ${it.firstStep}"
                                }
                                copyToClipboard(context, flat)
                            },
                            onContinue = {
                                val flat = uiState.ideas.joinToString("\n\n") {
                                    "### ${it.title} — *${it.impact}*\n${it.pitch}\n- **First step:** ${it.firstStep}"
                                }
                                onContinueInChat("Brainstorm ideas for: ${uiState.topic}", flat)
                            }
                        )
                    }

                    is StudioUiState.MathCanvasSuccess -> {
                        MathCanvasResultView(
                            result = uiState.result,
                            onCopy = {
                                val flat = buildString {
                                    appendLine(uiState.result.problemTitle)
                                    appendLine("Method: ${uiState.result.method}\n")
                                    uiState.result.steps.forEach {
                                        appendLine("Step ${it.stepNumber}: ${it.title}")
                                        if (it.expression.isNotBlank()) appendLine(it.expression)
                                        appendLine(it.explanation)
                                        appendLine()
                                    }
                                    appendLine("Final Answer: ${uiState.result.finalAnswer}")
                                }
                                copyToClipboard(context, flat)
                            },
                            onContinue = {
                                val md = buildString {
                                    appendLine("## ${uiState.result.problemTitle}")
                                    appendLine("*Method: ${uiState.result.method}*\n")
                                    uiState.result.steps.forEach {
                                        appendLine("**Step ${it.stepNumber}: ${it.title}**")
                                        if (it.expression.isNotBlank()) appendLine("`${it.expression}`")
                                        appendLine(it.explanation)
                                        appendLine()
                                    }
                                    appendLine("**Final Answer:** `${uiState.result.finalAnswer}`")
                                }
                                onContinueInChat("Math Canvas: ${input.ifBlank { uiState.result.problemTitle }}", md)
                            }
                        )
                    }

                    is StudioUiState.BuilderSuccess -> {
                        BuilderResultView(
                            project = uiState.project,
                            onContinueInChat = {
                                val md = buildString {
                                    appendLine("## ${uiState.project.title}")
                                    appendLine(uiState.project.summary)
                                    uiState.project.files.forEach { f ->
                                        appendLine("\n### `${f.path}`\n```${f.language}\n${f.content.take(2500)}\n```")
                                    }
                                }
                                onContinueInChat("${tool.title}: $input", md)
                            }
                        )
                    }

                    is StudioUiState.Error -> {
                        ErrorBanner(
                            message = uiState.message,
                            onRetry = onRunTool
                        )
                    }

                    is StudioUiState.AgentPlanState,
                    is StudioUiState.CanvasState,
                    is StudioUiState.FileCreatorSuccess -> Unit
                }

                if (tool == StudioTool.IMAGE_GEN) {
                    Text(
                        text = stringResource(R.string.studio_image_billing_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ImageHistoryGallerySection(
                        records = generatedImages,
                        onUseAsReference = onUseHistoryImageAsRef,
                        onRegenerate = onRegenerateHistoryImage,
                        onSaveToGallery = onSaveHistoryImageToGallery,
                        onDelete = onDeleteHistoryImage
                    )
                }

                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

private fun rememberFileSize(bytes: Long): String = when {
    bytes <= 0L -> ""
    bytes < 1024L -> "$bytes B"
    bytes < 1024L * 1024L -> String.format(Locale.US, "%.1f KB", bytes / 1024.0)
    else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
}

@Composable
private fun OptionChipRow(
    label: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                FilterChip(
                    selected = isSelected,
                    onClick = { onSelect(option) },
                    label = { Text(option) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                )
            }
        }
    }
}

@Composable
private fun ResultCardContainer(
    title: String,
    accentColor: Color = MaterialTheme.colorScheme.primary,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(24.dp)
            )
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(accentColor)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = title.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = accentColor
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            content()
        }
    }
}

@Composable
private fun SummaryResultView(
    result: SummaryResult,
    onCopy: () -> Unit,
    onContinue: () -> Unit
) {
    ResultCardContainer(title = "TL;DR Summary") {
        Text(
            text = result.tldr,
            style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = "Key Takeaways",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(8.dp))
        result.keyPoints.forEach { point ->
            BulletLine(point, Icons.Rounded.CheckCircleOutline, MaterialTheme.colorScheme.primary)
        }
        if (result.actionItems.isNotEmpty()) {
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Next Steps",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.tertiary
            )
            Spacer(modifier = Modifier.height(8.dp))
            result.actionItems.forEach { action ->
                BulletLine(action, Icons.Rounded.Bolt, MaterialTheme.colorScheme.tertiary)
            }
        }
        Spacer(modifier = Modifier.height(16.dp))
        ResultActionRow(onCopy = onCopy, onContinue = onContinue)
    }
}

@Composable
private fun TranslationResultView(
    targetLanguage: String,
    result: TranslationResult,
    isSpeaking: Boolean,
    isSynthesizing: Boolean,
    onSpeak: () -> Unit,
    onCopy: () -> Unit,
    onContinue: () -> Unit
) {
    ResultCardContainer(
        title = "${result.detectedLanguage} → $targetLanguage",
        accentColor = MaterialTheme.colorScheme.tertiary
    ) {
        Text(
            text = result.translatedText,
            style = MaterialTheme.typography.headlineSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = onSpeak,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("translator_speak_button")
        ) {
            if (isSynthesizing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp
                )
            } else {
                Icon(
                    imageVector = if (isSpeaking) Icons.Rounded.Stop else Icons.AutoMirrored.Rounded.VolumeUp,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                if (isSpeaking) stringResource(R.string.gemini_voice_stop)
                else stringResource(R.string.translator_speak_aloud)
            )
        }
        Spacer(modifier = Modifier.height(14.dp))
        NoteBox(label = "Phrasing note", text = result.literalNote)
        Spacer(modifier = Modifier.height(8.dp))
        NoteBox(label = "Tone & nuance", text = result.toneTip)
        Spacer(modifier = Modifier.height(16.dp))
        ResultActionRow(onCopy = onCopy, onContinue = onContinue)
    }
}

@Composable
private fun ExplainerResultView(
    result: ExplainerResult,
    onCopy: () -> Unit,
    onContinue: () -> Unit
) {
    ResultCardContainer(title = result.title) {
        Text(
            text = result.explanation,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.height(14.dp))
        NoteBox(label = "Analogy", text = result.analogy, icon = Icons.Rounded.Lightbulb)
        Spacer(modifier = Modifier.height(14.dp))
        result.keyTakeaways.forEach { item ->
            BulletLine(item, Icons.Rounded.CheckCircleOutline, MaterialTheme.colorScheme.primary)
        }
        Spacer(modifier = Modifier.height(12.dp))
        NoteBox(label = "Quick Check", text = result.quizQuestion, icon = Icons.Rounded.Quiz)
        Spacer(modifier = Modifier.height(16.dp))
        ResultActionRow(onCopy = onCopy, onContinue = onContinue)
    }
}

@Composable
private fun IdeasResultView(
    topic: String,
    ideas: List<IdeaCard>,
    onCopy: () -> Unit,
    onContinue: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ideas.forEach { idea ->
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        width = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        shape = RoundedCornerShape(22.dp)
                    )
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = idea.title,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.tertiaryContainer
                        ) {
                            Text(
                                text = idea.impact,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Text(
                        text = idea.pitch,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "First step: ${idea.firstStep}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
        ResultActionRow(onCopy = onCopy, onContinue = onContinue)
    }
}

@Composable
private fun BulletLine(text: String, icon: ImageVector, color: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = color,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(18.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun NoteBox(label: String, text: String, icon: ImageVector? = null) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier
                        .padding(top = 2.dp, end = 10.dp)
                        .size(18.dp)
                )
            }
            Column {
                Text(
                    text = label.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = text,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

@Composable
private fun ResultActionRow(
    onCopy: () -> Unit,
    onContinue: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        OutlinedButton(
            onClick = onCopy,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = Icons.Outlined.ContentCopy,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.chat_copy))
        }
        Button(
            onClick = onContinue,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            ),
            modifier = Modifier.weight(1.3f)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.Chat,
                contentDescription = null,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(stringResource(R.string.studio_continue_chat))
        }
    }
}
