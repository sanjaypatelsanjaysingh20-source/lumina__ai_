package com.example.viewmodel

import android.content.ContentValues
import android.content.Context
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.AiErrorHandler
import com.example.ai.GeminiAiService
import com.example.ai.analyzeScreenStream
import com.example.ai.analyzeVideoStream
import com.example.ai.buildAndroidAppProject
import com.example.ai.buildWebsiteProject
import com.example.ai.executeAgentStep
import com.example.ai.generateAgentPlan
import com.example.ai.generateCanvasDraft
import com.example.ai.generateFollowUps
import com.example.ai.generateStructuredFileContent
import com.example.ai.planAssistantTasks
import com.example.ai.queryKnowledgeBaseStream
import com.example.ai.solveMathCanvas
import com.example.ai.synthesizeAgentDeliverable
import com.example.ai.transformCanvasContent
import com.example.audio.GeminiVoicePlayer
import com.example.audio.VoiceNavAction
import com.example.audio.VoiceNavigationParser
import com.example.data.ChatRepository
import com.example.data.ConversationExporter
import com.example.data.DeepLinkParser
import com.example.data.ExportFormat
import com.example.data.ImageUtils
import com.example.data.LuminaDeepLink
import com.example.data.LuminaPreferencesStore
import com.example.data.OfficeFileGenerator
import com.example.data.WorkspaceRepository
import com.example.data.remote.CloudMediaStorageRepository
import com.example.data.remote.FirestoreSyncRepository
import com.example.data.remote.SharedChatSnapshot
import com.example.notifications.ReminderScheduler
import com.example.model.AgentStepStatus
import com.example.model.AiModelMode
import com.example.model.AiPersona
import com.example.model.AppTab
import com.example.model.AssistantTask
import com.example.model.CanvasMode
import com.example.model.ChatMessage
import com.example.model.ChatSession
import com.example.model.CustomPersona
import com.example.model.ExploreUiState
import com.example.model.ExportArtifact
import com.example.model.GeminiVoice
import com.example.model.GeneratedFileFormat
import com.example.model.GeneratedImageRecord
import com.example.model.KnowledgeDoc
import com.example.model.MemoryItem
import com.example.model.StreamingState
import com.example.model.StudioTool
import com.example.model.StudioUiState
import com.example.model.TaskPriority
import com.example.model.VILLAGE_VOICE_PRESETS
import com.example.model.VillageVoicePreset
import com.example.model.VoiceGender
import com.example.model.VoiceSpeed
import com.example.model.VoiceStyle
import com.example.model.WorldArticle
import com.example.model.WorldCategory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

private const val TAG = "LuminaViewModel"

private val VOICE_INTENT_REGEX = Regex(
    """\b(reply|respond|answer|speak|say|read|talk|tell me|bol|bolo|jawab)\b.{0,30}\b(voice|aloud|out loud|audio|gemini voice|tts|awaj|aawaj|awaaz)\b|\b(voice reply|with voice|in voice|read aloud|gemini voice|her voice|his voice|female voice|male voice|girl voice|boy voice|woman voice|man voice|lady voice|ladki ki awaj|ladke ki awaj|bol kar|awaj mein|gaon|gwaon|gaav|dehati|gramin|village voice|desi voice|desi vibe|desi soul|folk sage|desi folk)\b""",
    RegexOption.IGNORE_CASE
)

private val FEMALE_VOICE_REQUEST_REGEX = Regex(
    """\b(her voice|female voice|girl voice|woman voice|lady voice|she voice|feminine voice|ladki ki awaj|ladki ki awaaz|mahila ki awaj|girl ki awaj|female awaj|gaon ki didi|gaon didi|didi|chachi|dadi|dadiji|bhabhi|aurat ki awaj|desi soul)\b""",
    RegexOption.IGNORE_CASE
)

private val MALE_VOICE_REQUEST_REGEX = Regex(
    """\b(his voice|male voice|boy voice|man voice|gentleman voice|he voice|masculine voice|ladke ki awaj|ladke ki awaaz|purush ki awaj|boy ki awaj|male awaj|bhaiya|dadaji|dada|tau|tauji|chacha|baba|kaka|desi vibe|folk sage)\b""",
    RegexOption.IGNORE_CASE
)

private val VILLAGE_VOICE_REQUEST_REGEX = Regex(
    """\b(gaon|gwaon|gaav|gaw|gao|gao bhaiya|gaon bhaiya|village|villager|villagers|desi|dehati|dehat|gramin|rural|chaupal|kasba|kisan|sarpanch|bhojpuri|awadhi|haryanvi|bihari|purvanchali|bundeli|gaon ke log|gwaon ke log|gaav ke log|desi vibe|desi soul|folk sage|desi folk)\b""",
    RegexOption.IGNORE_CASE
)

private val VILLAGE_ELDER_REQUEST_REGEX = Regex(
    """\b(dadaji|dada|tau|tauji|bujurg|elder|baba|old man|buddhe|chachaji|kaka|folk sage)\b""",
    RegexOption.IGNORE_CASE
)

private val NORMAL_VOICE_REQUEST_REGEX = Regex(
    """\b(normal voice|standard voice|default voice|regular voice|city voice|shaher ki awaj|normal awaj|seedhi awaj|normal style)\b""",
    RegexOption.IGNORE_CASE
)

private val VILLAGE_CHAT_STYLE_HINT =
    "Respond in a warm, respectful, authentic Indian village (gaon/desi) conversational style — simple, heartfelt, friendly Hindi/Hinglish phrasing like wise neighbors chatting at a village chaupal. Keep facts accurate and helpful, and never mock rural speech."

private data class FailedChatRequest(
    val sessionId: String,
    val persona: AiPersona,
    val text: String,
    val bitmap: Bitmap?,
    val imagePath: String?,
    val audioPath: String?,
    val audioDurationSec: Int,
    val videoPath: String? = null,
    val videoMimeType: String? = null,
    val videoBytes: ByteArray? = null,
    val isSpokenInput: Boolean,
    val forceVoiceReply: Boolean,
    val userMessageAlreadySaved: Boolean
)

class LuminaViewModel(
    private val repository: ChatRepository,
    private val aiService: GeminiAiService,
    private val voicePlayer: GeminiVoicePlayer,
    private val prefs: SharedPreferences? = null,
    private val syncRepository: FirestoreSyncRepository? = null,
    private val appContext: Context? = null,
    private val workspaceRepository: WorkspaceRepository? = null,
    private val ownerUid: String = "local_user",
    private val preferencesStore: LuminaPreferencesStore? = null,
    private val mediaStorageRepository: CloudMediaStorageRepository? = null
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(AppTab.CHAT)
    val selectedTab: StateFlow<AppTab> = _selectedTab.asStateFlow()

    private val _showSettings = MutableStateFlow(false)
    val showSettings: StateFlow<Boolean> = _showSettings.asStateFlow()

    private val _isDarkTheme = MutableStateFlow(prefs?.getBoolean("is_dark_theme", true) ?: true)
    val isDarkTheme: StateFlow<Boolean> = _isDarkTheme.asStateFlow()

    private val _saveHistoryEnabled = MutableStateFlow(prefs?.getBoolean("save_history_enabled", true) ?: true)
    val saveHistoryEnabled: StateFlow<Boolean> = _saveHistoryEnabled.asStateFlow()

    private val _cloudSyncEnabled = MutableStateFlow(prefs?.getBoolean("cloud_sync_enabled", true) ?: true)
    val cloudSyncEnabled: StateFlow<Boolean> = _cloudSyncEnabled.asStateFlow()

    private val _mediaCacheBytes = MutableStateFlow(0L)
    val mediaCacheBytes: StateFlow<Long> = _mediaCacheBytes.asStateFlow()

    private val _statusToast = MutableStateFlow<String?>(null)
    val statusToast: StateFlow<String?> = _statusToast.asStateFlow()

    private val _privateMessages = MutableStateFlow<List<ChatMessage>>(emptyList())

    private val _userName = MutableStateFlow(prefs?.getString("user_name", "Lumina Explorer") ?: "Lumina Explorer")
    val userName: StateFlow<String> = _userName.asStateFlow()

    private val _userBio = MutableStateFlow(prefs?.getString("user_bio", "") ?: "")
    val userBio: StateFlow<String> = _userBio.asStateFlow()

    private val _activeSessionId = MutableStateFlow<String?>(null)
    val activeSessionId: StateFlow<String?> = _activeSessionId.asStateFlow()

    private val _selectedPersona = MutableStateFlow(AiPersona.ASSISTANT)
    val selectedPersona: StateFlow<AiPersona> = _selectedPersona.asStateFlow()

    private val _selectedModelMode = MutableStateFlow(
        AiModelMode.fromId(prefs?.getString("model_mode", AiModelMode.BALANCED.id) ?: AiModelMode.BALANCED.id)
    )
    val selectedModelMode: StateFlow<AiModelMode> = _selectedModelMode.asStateFlow()

    private val _webSearchEnabled = MutableStateFlow(prefs?.getBoolean("web_search_enabled", false) ?: false)
    val webSearchEnabled: StateFlow<Boolean> = _webSearchEnabled.asStateFlow()

    private val _draftPrompt = MutableStateFlow("")
    val draftPrompt: StateFlow<String> = _draftPrompt.asStateFlow()

    private val _pendingAttachmentPath = MutableStateFlow<String?>(null)
    val pendingAttachmentPath: StateFlow<String?> = _pendingAttachmentPath.asStateFlow()

    private val _pendingAttachmentBitmap = MutableStateFlow<Bitmap?>(null)
    val pendingAttachmentBitmap: StateFlow<Bitmap?> = _pendingAttachmentBitmap.asStateFlow()

    private val _pendingVideoName = MutableStateFlow<String?>(null)
    val pendingVideoName: StateFlow<String?> = _pendingVideoName.asStateFlow()
    private var pendingVideoPath: String? = null
    private var pendingVideoMime: String? = null
    private var pendingVideoBytes: ByteArray? = null

    private val _streamingState = MutableStateFlow<StreamingState>(StreamingState.Idle)
    val streamingState: StateFlow<StreamingState> = _streamingState.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _memoryEnabled = MutableStateFlow(prefs?.getBoolean("ai_memory_enabled", true) ?: true)
    val memoryEnabled: StateFlow<Boolean> = _memoryEnabled.asStateFlow()

    val memories: StateFlow<List<MemoryItem>> = (workspaceRepository?.observeMemories(ownerUid) ?: flowOf(emptyList()))
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val generatedImages: StateFlow<List<GeneratedImageRecord>> =
        (workspaceRepository?.observeGeneratedImages(ownerUid) ?: flowOf(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _kbSearchQuery = MutableStateFlow("")
    val kbSearchQuery: StateFlow<String> = _kbSearchQuery.asStateFlow()

    private val _kbSelectedDocIds = MutableStateFlow<Set<String>>(emptySet())
    val kbSelectedDocIds: StateFlow<Set<String>> = _kbSelectedDocIds.asStateFlow()

    private val _kbQuestion = MutableStateFlow("")
    val kbQuestion: StateFlow<String> = _kbQuestion.asStateFlow()

    val knowledgeDocs: StateFlow<List<KnowledgeDoc>> = combine(
        workspaceRepository?.observeKnowledgeDocs(ownerUid) ?: flowOf(emptyList()),
        _kbSearchQuery
    ) { docs, query ->
        if (query.isBlank()) docs
        else KnowledgeSearchEngine.searchDocuments(docs, query).map { it.doc }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _exportArtifacts = MutableStateFlow<List<ExportArtifact>>(emptyList())
    val exportArtifacts: StateFlow<List<ExportArtifact>> = _exportArtifacts.asStateFlow()

    // Studio State
    private val _activeStudioTool = MutableStateFlow<StudioTool?>(null)
    val activeStudioTool: StateFlow<StudioTool?> = _activeStudioTool.asStateFlow()

    private val _studioInput = MutableStateFlow("")
    val studioInput: StateFlow<String> = _studioInput.asStateFlow()

    private val _studioOptionPrimary = MutableStateFlow("Professional")
    val studioOptionPrimary: StateFlow<String> = _studioOptionPrimary.asStateFlow()

    private val _studioOptionSecondary = MutableStateFlow("Medium")
    val studioOptionSecondary: StateFlow<String> = _studioOptionSecondary.asStateFlow()

    private val _studioBitmap = MutableStateFlow<Bitmap?>(null)
    val studioBitmap: StateFlow<Bitmap?> = _studioBitmap.asStateFlow()

    private val _studioDocumentName = MutableStateFlow<String?>(null)
    val studioDocumentName: StateFlow<String?> = _studioDocumentName.asStateFlow()

    private val _studioDocumentMime = MutableStateFlow<String?>(null)
    val studioDocumentMime: StateFlow<String?> = _studioDocumentMime.asStateFlow()

    private val _studioDocumentSizeBytes = MutableStateFlow(0L)
    val studioDocumentSizeBytes: StateFlow<Long> = _studioDocumentSizeBytes.asStateFlow()

    private var studioDocumentBytes: ByteArray? = null

    private val _studioVideoName = MutableStateFlow<String?>(null)
    val studioVideoName: StateFlow<String?> = _studioVideoName.asStateFlow()

    private val _studioVideoMime = MutableStateFlow<String?>(null)
    val studioVideoMime: StateFlow<String?> = _studioVideoMime.asStateFlow()

    private val _studioVideoSizeBytes = MutableStateFlow(0L)
    val studioVideoSizeBytes: StateFlow<Long> = _studioVideoSizeBytes.asStateFlow()

    private var studioVideoBytes: ByteArray? = null

    private val _studioUiState = MutableStateFlow<StudioUiState>(StudioUiState.Idle)
    val studioUiState: StateFlow<StudioUiState> = _studioUiState.asStateFlow()

    // World Encyclopedia (Explore) State
    private val _exploreQuery = MutableStateFlow("")
    val exploreQuery: StateFlow<String> = _exploreQuery.asStateFlow()

    private val _selectedWorldCategory = MutableStateFlow(WorldCategory.SPACE)
    val selectedWorldCategory: StateFlow<WorldCategory> = _selectedWorldCategory.asStateFlow()

    private val _exploreUiState = MutableStateFlow<ExploreUiState>(ExploreUiState.Idle)
    val exploreUiState: StateFlow<ExploreUiState> = _exploreUiState.asStateFlow()

    private val exploreBackStack = mutableListOf<ExploreUiState>()

    // Gemini Voice Package State
    private val _selectedVoice = MutableStateFlow(GeminiVoice.KORE)
    val selectedVoice: StateFlow<GeminiVoice> = _selectedVoice.asStateFlow()

    private val _selectedVoiceStyle = MutableStateFlow(VoiceStyle.NORMAL)
    val selectedVoiceStyle: StateFlow<VoiceStyle> = _selectedVoiceStyle.asStateFlow()

    private val _autoSpeakReplies = MutableStateFlow(false)
    val autoSpeakReplies: StateFlow<Boolean> = _autoSpeakReplies.asStateFlow()

    private val _replyVoiceToSpoken = MutableStateFlow(true)
    val replyVoiceToSpoken: StateFlow<Boolean> = _replyVoiceToSpoken.asStateFlow()

    private val _speakingMessageId = MutableStateFlow<String?>(null)
    val speakingMessageId: StateFlow<String?> = _speakingMessageId.asStateFlow()

    private val _isSynthesizingVoice = MutableStateFlow(false)
    val isSynthesizingVoice: StateFlow<Boolean> = _isSynthesizingVoice.asStateFlow()

    private val _isUsingLocalTts = MutableStateFlow(false)
    val isUsingLocalTts: StateFlow<Boolean> = _isUsingLocalTts.asStateFlow()

    private val _previewingVoice = MutableStateFlow<GeminiVoice?>(null)
    val previewingVoice: StateFlow<GeminiVoice?> = _previewingVoice.asStateFlow()

    private val _previewingPresetId = MutableStateFlow<String?>(null)
    val previewingPresetId: StateFlow<String?> = _previewingPresetId.asStateFlow()

    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    private val _selectedVoiceSpeed = MutableStateFlow(
        VoiceSpeed.fromRate(prefs?.getFloat("voice_speed", 1.0f) ?: 1.0f)
    )
    val selectedVoiceSpeed: StateFlow<VoiceSpeed> = _selectedVoiceSpeed.asStateFlow()

    val customPersonas: StateFlow<List<CustomPersona>> =
        (workspaceRepository?.observeCustomPersonas(ownerUid) ?: flowOf(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _selectedCustomPersonaId = MutableStateFlow<String?>(null)
    val selectedCustomPersonaId: StateFlow<String?> = _selectedCustomPersonaId.asStateFlow()
    private var selectedCustomPersonaPromptCache: String? = null

    val assistantTasks: StateFlow<List<AssistantTask>> =
        (workspaceRepository?.observeAssistantTasks(ownerUid) ?: flowOf(emptyList()))
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _liveCameraAutoScan = MutableStateFlow(false)
    val liveCameraAutoScan: StateFlow<Boolean> = _liveCameraAutoScan.asStateFlow()

    private val _activeShareUrl = MutableStateFlow<String?>(null)
    val activeShareUrl: StateFlow<String?> = _activeShareUrl.asStateFlow()

    private val _activeShareToken = MutableStateFlow<String?>(null)
    val activeShareToken: StateFlow<String?> = _activeShareToken.asStateFlow()

    private val _isSharingChat = MutableStateFlow(false)
    val isSharingChat: StateFlow<Boolean> = _isSharingChat.asStateFlow()

    private val _sharedChatPreview = MutableStateFlow<SharedChatSnapshot?>(null)
    val sharedChatPreview: StateFlow<SharedChatSnapshot?> = _sharedChatPreview.asStateFlow()

    private val _sharedChatError = MutableStateFlow<String?>(null)
    val sharedChatError: StateFlow<String?> = _sharedChatError.asStateFlow()

    private val _isLoadingSharedChat = MutableStateFlow(false)
    val isLoadingSharedChat: StateFlow<Boolean> = _isLoadingSharedChat.asStateFlow()

    private var lastFailedRequest: FailedChatRequest? = null
    private var activeChatJob: Job? = null
    private var activeStudioJob: Job? = null
    private var activeVoiceJob: Job? = null
    private var activeExploreJob: Job? = null

    init {
        refreshMediaCacheSize()
        if (preferencesStore != null) {
            viewModelScope.launch {
                runCatching { preferencesStore.readSnapshot() }.onSuccess { snap ->
                    _isDarkTheme.value = snap.isDarkTheme
                    _saveHistoryEnabled.value = snap.saveHistoryEnabled
                    _cloudSyncEnabled.value = snap.cloudSyncEnabled
                    _userName.value = snap.userName
                    _userBio.value = snap.userBio
                    _selectedModelMode.value = snap.modelMode
                    _webSearchEnabled.value = snap.webSearchEnabled
                    _memoryEnabled.value = snap.memoryEnabled
                    _selectedVoiceSpeed.value = snap.voiceSpeed
                }
            }
        }
        if (syncRepository != null) {
            viewModelScope.launch {
                try {
                    syncRepository.observeProfile().collect { remote ->
                        if (remote != null) {
                            _userName.value = remote.displayName
                            _userBio.value = remote.bio
                            _selectedModelMode.value = AiModelMode.fromId(remote.modelMode)
                            _webSearchEnabled.value = remote.webSearchEnabled
                            _cloudSyncEnabled.value = remote.cloudSyncEnabled
                            _saveHistoryEnabled.value = remote.saveHistoryEnabled
                            if (preferencesStore != null) {
                                preferencesStore.setUserProfile(remote.displayName, remote.bio)
                                preferencesStore.setModelMode(AiModelMode.fromId(remote.modelMode))
                                preferencesStore.setWebSearchEnabled(remote.webSearchEnabled)
                                preferencesStore.setCloudSyncEnabled(remote.cloudSyncEnabled)
                                preferencesStore.setSaveHistoryEnabled(remote.saveHistoryEnabled)
                            } else {
                                prefs?.edit()
                                    ?.putString("user_name", remote.displayName)
                                    ?.putString("user_bio", remote.bio)
                                    ?.putString("model_mode", remote.modelMode)
                                    ?.putBoolean("web_search_enabled", remote.webSearchEnabled)
                                    ?.putBoolean("cloud_sync_enabled", remote.cloudSyncEnabled)
                                    ?.putBoolean("save_history_enabled", remote.saveHistoryEnabled)
                                    ?.apply()
                            }
                        }
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Profile sync observer paused: ${e.message}")
                }
            }
        }
    }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val activeMessages: StateFlow<List<ChatMessage>> = combine(
        _saveHistoryEnabled,
        _activeSessionId
    ) { saveHistory, id -> saveHistory to id }
        .flatMapLatest { (saveHistory, id) ->
            when {
                !saveHistory && (id == null || _privateMessages.value.any { it.sessionId == id }) -> _privateMessages
                id == null -> flowOf(emptyList())
                else -> repository.observeMessages(id)
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val filteredSessions: StateFlow<List<ChatSession>> = combine(
        repository.sessions,
        _searchQuery
    ) { sessions, query -> sessions to query }
        .flatMapLatest { (sessions, query) ->
            if (query.isBlank()) {
                flowOf(sessions)
            } else {
                kotlinx.coroutines.flow.flow {
                    val q = query.trim().lowercase()
                    val matchingMsgSessions = runCatching {
                        repository.searchSessionIdsByMessageContent(q)
                    }.getOrDefault(emptySet())
                    emit(
                        sessions.filter {
                            it.title.lowercase().contains(q) ||
                                it.preview.lowercase().contains(q) ||
                                matchingMsgSessions.contains(it.id)
                        }
                    )
                }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun selectTab(tab: AppTab) {
        _showSettings.value = false
        _selectedTab.value = tab
    }

    fun openSettings() {
        refreshMediaCacheSize()
        _showSettings.value = true
    }

    fun closeSettings() {
        _showSettings.value = false
    }

    fun clearStatusToast() {
        _statusToast.value = null
    }

    fun toggleTheme() {
        val next = !_isDarkTheme.value
        _isDarkTheme.value = next
        if (preferencesStore != null) {
            viewModelScope.launch { preferencesStore.setDarkTheme(next) }
        } else {
            prefs?.edit()?.putBoolean("is_dark_theme", next)?.apply()
        }
    }

    fun setSaveHistoryEnabled(enabled: Boolean) {
        _saveHistoryEnabled.value = enabled
        if (preferencesStore != null) {
            viewModelScope.launch { preferencesStore.setSaveHistoryEnabled(enabled) }
        } else {
            prefs?.edit()?.putBoolean("save_history_enabled", enabled)?.apply()
        }
        if (!enabled) {
            _privateMessages.value = emptyList()
            _activeSessionId.value = null
        }
        pushProfileToCloud()
    }

    fun setCloudSyncEnabled(enabled: Boolean) {
        _cloudSyncEnabled.value = enabled
        if (preferencesStore != null) {
            viewModelScope.launch { preferencesStore.setCloudSyncEnabled(enabled) }
        } else {
            prefs?.edit()?.putBoolean("cloud_sync_enabled", enabled)?.apply()
        }
        pushProfileToCloud()
    }

    fun refreshMediaCacheSize() {
        val ctx = appContext ?: return
        viewModelScope.launch(Dispatchers.IO) {
            _mediaCacheBytes.value = repository.calculateMediaCacheBytes(ctx)
        }
    }

    fun clearMediaCache() {
        val ctx = appContext ?: return
        viewModelScope.launch {
            repository.clearGeneratedAndTempMedia(ctx)
            voicePlayer.clearCache()
            _mediaCacheBytes.value = repository.calculateMediaCacheBytes(ctx)
            _statusToast.value = "Cached media cleared."
        }
    }

    fun deleteCloudAccountData() {
        viewModelScope.launch {
            if (syncRepository == null) {
                _statusToast.value = "Cloud sync is not active."
                return@launch
            }
            val result = syncRepository.deleteAllRemoteData(deleteProfileToo = true)
            mediaStorageRepository?.deleteAllRemoteMedia()
            if (result.isSuccess) {
                _statusToast.value = "Cloud profile, synced chats, and media erased."
            } else {
                _statusToast.value = "Couldn't erase cloud data right now. Please retry."
            }
        }
    }

    private fun pushProfileToCloud() {
        val sync = syncRepository ?: return
        viewModelScope.launch {
            sync.saveProfile(
                displayName = _userName.value,
                bio = _userBio.value,
                modelMode = _selectedModelMode.value,
                webSearchEnabled = _webSearchEnabled.value,
                cloudSyncEnabled = _cloudSyncEnabled.value,
                saveHistoryEnabled = _saveHistoryEnabled.value
            )
        }
    }

    fun updateUserProfile(name: String, bio: String) {
        val cleanName = name.trim().ifBlank { "Lumina Explorer" }
        val cleanBio = bio.trim()
        _userName.value = cleanName
        _userBio.value = cleanBio
        if (preferencesStore != null) {
            viewModelScope.launch { preferencesStore.setUserProfile(cleanName, cleanBio) }
        } else {
            prefs?.edit()
                ?.putString("user_name", cleanName)
                ?.putString("user_bio", cleanBio)
                ?.apply()
        }
        pushProfileToCloud()
    }

    fun updateDraftPrompt(value: String) {
        _draftPrompt.value = value
    }

    fun updateSearchQuery(value: String) {
        _searchQuery.value = value
    }

    fun selectModelMode(mode: AiModelMode) {
        _selectedModelMode.value = mode
        if (preferencesStore != null) {
            viewModelScope.launch { preferencesStore.setModelMode(mode) }
        } else {
            prefs?.edit()?.putString("model_mode", mode.id)?.apply()
        }
        pushProfileToCloud()
    }

    fun toggleWebSearch() {
        val next = !_webSearchEnabled.value
        _webSearchEnabled.value = next
        if (preferencesStore != null) {
            viewModelScope.launch { preferencesStore.setWebSearchEnabled(next) }
        } else {
            prefs?.edit()?.putBoolean("web_search_enabled", next)?.apply()
        }
        pushProfileToCloud()
    }

    fun selectPersona(persona: AiPersona) {
        _selectedCustomPersonaId.value = null
        selectedCustomPersonaPromptCache = null
        _selectedPersona.value = persona
        if (persona == AiPersona.VILLAGE && !_selectedVoiceStyle.value.isVillage) {
            _selectedVoice.value = GeminiVoice.PUCK
            _selectedVoiceStyle.value = VoiceStyle.VILLAGE
        }
        val sessionId = _activeSessionId.value
        if (sessionId != null) {
            viewModelScope.launch {
                repository.updateSessionPersona(sessionId, persona)
            }
        }
    }

    fun selectCustomPersona(persona: CustomPersona) {
        _selectedCustomPersonaId.value = persona.id
        selectedCustomPersonaPromptCache = persona.systemPrompt
        _selectedPersona.value = AiPersona.ASSISTANT
        _statusToast.value = "Personality set to ${persona.name}."
    }

    fun saveCustomPersona(name: String, tagline: String, systemPrompt: String) {
        val cleanName = name.trim()
        val cleanPrompt = systemPrompt.trim()
        if (cleanName.isEmpty() || cleanPrompt.isEmpty()) return
        val ws = workspaceRepository ?: return
        viewModelScope.launch {
            val saved = ws.saveCustomPersona(
                ownerUid = ownerUid,
                name = cleanName,
                tagline = tagline,
                systemPrompt = cleanPrompt
            )
            _selectedCustomPersonaId.value = saved.id
            selectedCustomPersonaPromptCache = saved.systemPrompt
            _selectedPersona.value = AiPersona.ASSISTANT
            _statusToast.value = "Saved & activated ${saved.name}."
        }
    }

    fun deleteCustomPersona(id: String) {
        val ws = workspaceRepository ?: return
        if (_selectedCustomPersonaId.value == id) {
            _selectedCustomPersonaId.value = null
            selectedCustomPersonaPromptCache = null
        }
        viewModelScope.launch {
            ws.deleteCustomPersona(ownerUid, id)
        }
    }

    fun toggleTemporaryChat(enablePrivate: Boolean) {
        setSaveHistoryEnabled(!enablePrivate)
        _statusToast.value = if (enablePrivate) {
            "Temporary Chat enabled — messages won't be saved."
        } else {
            "History saving enabled."
        }
    }

    fun startNewChat() {
        activeChatJob?.cancel()
        _showSettings.value = false
        _activeSessionId.value = null
        _privateMessages.value = emptyList()
        _streamingState.value = StreamingState.Idle
        _draftPrompt.value = ""
        clearPendingAttachment()
        lastFailedRequest = null
        _selectedTab.value = AppTab.CHAT
    }

    fun openSession(session: ChatSession) {
        activeChatJob?.cancel()
        _showSettings.value = false
        _privateMessages.value = emptyList()
        _activeSessionId.value = session.id
        _selectedPersona.value = AiPersona.fromId(session.personaId)
        _streamingState.value = StreamingState.Idle
        clearPendingAttachment()
        lastFailedRequest = null
        _selectedTab.value = AppTab.CHAT
    }

    fun renameSession(sessionId: String, newTitle: String) {
        val clean = newTitle.trim().take(120)
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val updated = repository.renameSession(sessionId, clean)
            if (updated != null && _cloudSyncEnabled.value) {
                syncRepository?.renameRemoteSession(sessionId, clean)
            }
            _statusToast.value = "Renamed conversation."
        }
    }

    fun renameCurrentSession(newTitle: String) {
        val id = _activeSessionId.value ?: return
        renameSession(id, newTitle)
    }

    fun deleteSession(sessionId: String) {
        viewModelScope.launch {
            repository.deleteSession(sessionId)
            if (_cloudSyncEnabled.value) {
                syncRepository?.deleteRemoteSession(sessionId)
                mediaStorageRepository?.deleteRemoteSessionMedia(sessionId)
            }
            if (_activeSessionId.value == sessionId) {
                _activeSessionId.value = null
                _privateMessages.value = emptyList()
                _streamingState.value = StreamingState.Idle
                lastFailedRequest = null
            }
        }
    }

    fun deleteCurrentSession() {
        val id = _activeSessionId.value
        if (id != null) {
            if (_privateMessages.value.isNotEmpty() && !_saveHistoryEnabled.value) {
                _privateMessages.value = emptyList()
                _activeSessionId.value = null
                _streamingState.value = StreamingState.Idle
            } else {
                deleteSession(id)
            }
        } else {
            startNewChat()
        }
    }

    fun deleteMessage(messageId: String) {
        val sessionId = _activeSessionId.value ?: return
        if (!_saveHistoryEnabled.value && _privateMessages.value.any { it.id == messageId }) {
            _privateMessages.value = _privateMessages.value.filterNot { it.id == messageId }
            return
        }
        viewModelScope.launch {
            repository.deleteMessage(sessionId, messageId)
            if (_cloudSyncEnabled.value) {
                syncRepository?.deleteRemoteMessage(sessionId, messageId)
                mediaStorageRepository?.deleteRemoteMessageMedia(sessionId, messageId)
            }
            if (repository.getSessionOnce(sessionId) == null && _activeSessionId.value == sessionId) {
                _activeSessionId.value = null
            }
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.clearAllSessions(appContext)
            if (_cloudSyncEnabled.value) {
                syncRepository?.deleteAllRemoteData(deleteProfileToo = false)
                mediaStorageRepository?.deleteAllRemoteMedia()
            }
            _activeSessionId.value = null
            _privateMessages.value = emptyList()
            _streamingState.value = StreamingState.Idle
            lastFailedRequest = null
            refreshMediaCacheSize()
            _statusToast.value = "All chat history deleted."
        }
    }

    fun exportSession(context: Context, session: ChatSession, format: ExportFormat) {
        viewModelScope.launch {
            val msgs = repository.getMessagesOnce(session.id)
            val content = ConversationExporter.formatSingleSession(session, msgs, format)
            val ok = ConversationExporter.writeExportAndShare(context, "lumina_${session.title}", content, format)
            _statusToast.value = if (ok) "Export ready to share." else "Couldn't export conversation."
        }
    }

    fun exportCurrentChat(context: Context, format: ExportFormat) {
        val id = _activeSessionId.value ?: return
        viewModelScope.launch {
            if (!_saveHistoryEnabled.value && _privateMessages.value.isNotEmpty()) {
                val tempSession = ChatSession(
                    id = id,
                    title = "Private Chat",
                    personaId = _selectedPersona.value.id,
                    preview = _privateMessages.value.lastOrNull()?.text.orEmpty(),
                    messageCount = _privateMessages.value.size,
                    updatedAt = System.currentTimeMillis()
                )
                val content = ConversationExporter.formatSingleSession(tempSession, _privateMessages.value, format)
                ConversationExporter.writeExportAndShare(context, "lumina_private_chat", content, format)
            } else {
                val session = repository.getSessionOnce(id) ?: return@launch
                val msgs = repository.getMessagesOnce(id)
                val content = ConversationExporter.formatSingleSession(session, msgs, format)
                ConversationExporter.writeExportAndShare(context, "lumina_${session.title}", content, format)
            }
        }
    }

    fun exportAllChats(context: Context, format: ExportFormat) {
        viewModelScope.launch {
            val all = repository.getAllSessionsWithMessages()
            if (all.isEmpty()) {
                _statusToast.value = "No saved conversations to export."
                return@launch
            }
            val content = ConversationExporter.formatMultipleSessions(all, format)
            val ok = ConversationExporter.writeExportAndShare(context, "lumina_all_chats", content, format)
            _statusToast.value = if (ok) "Exported ${all.size} conversation(s)." else "Couldn't export chats."
        }
    }

    fun attachChatImage(context: Context, uri: Uri) {
        viewModelScope.launch {
            val loaded = ImageUtils.loadAndSaveFromUri(context, uri)
            if (loaded != null) {
                _pendingAttachmentPath.value = loaded.first
                _pendingAttachmentBitmap.value = loaded.second
            } else {
                _streamingState.value = StreamingState.Error("Couldn't load that image. Please try another photo.")
            }
        }
    }

    fun attachChatVideo(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                val loaded = MediaFileHelper.loadVideoFromUri(context, uri, saveCopyDir = "videos")
                _pendingVideoName.value = loaded.displayName
                pendingVideoPath = loaded.savedPath
                pendingVideoMime = loaded.mimeType
                pendingVideoBytes = loaded.bytes
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _streamingState.value = StreamingState.Error(
                    e.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "Couldn't attach that video. Please choose a clip under 19 MB."
                )
            }
        }
    }

    fun clearPendingAttachment() {
        _pendingAttachmentPath.value = null
        _pendingAttachmentBitmap.value = null
    }

    fun clearPendingVideo() {
        _pendingVideoName.value = null
        pendingVideoPath = null
        pendingVideoMime = null
        pendingVideoBytes = null
    }

    fun setMessageFeedback(messageId: String, score: Int) {
        if (!_saveHistoryEnabled.value) {
            _privateMessages.value = _privateMessages.value.map {
                if (it.id == messageId) it.copy(feedback = score) else it
            }
            return
        }
        viewModelScope.launch {
            repository.updateMessageFeedback(messageId, score)
        }
    }

    fun stopGeneration() {
        activeChatJob?.cancel()
        activeChatJob = null
        val current = _streamingState.value
        if (current is StreamingState.Streaming && current.partialText.isNotBlank()) {
            val sessionId = _activeSessionId.value
            val persona = _selectedPersona.value
            if (sessionId != null) {
                if (_saveHistoryEnabled.value) {
                    viewModelScope.launch {
                        val (savedSession, savedMsg) = repository.saveMessageAndUpdateSession(
                            sessionId = sessionId,
                            persona = persona,
                            isUser = false,
                            text = current.partialText
                        )
                        if (_cloudSyncEnabled.value) {
                            syncRepository?.syncSessionAndMessage(savedSession, savedMsg)
                        }
                    }
                } else {
                    _privateMessages.value = _privateMessages.value + ChatMessage(
                        id = UUID.randomUUID().toString(),
                        sessionId = sessionId,
                        isUser = false,
                        text = current.partialText,
                        createdAt = System.currentTimeMillis()
                    )
                }
            }
        }
        _streamingState.value = StreamingState.Idle
    }

    fun sendVoiceModeMessage(text: String) {
        sendMessage(overrideText = text, isSpokenInput = true, forceVoiceReply = true)
    }

    fun sendMessage(
        overrideText: String? = null,
        isSpokenInput: Boolean = false,
        forceVoiceReply: Boolean = false
    ) {
        val textToSend = (overrideText ?: _draftPrompt.value).trim()
        val bitmapToSend = _pendingAttachmentBitmap.value
        val imagePathToSave = _pendingAttachmentPath.value
        val videoBytesToSend = pendingVideoBytes
        val videoPathToSave = pendingVideoPath
        val videoMimeToSend = pendingVideoMime

        if (textToSend.isEmpty() && bitmapToSend == null && videoBytesToSend == null) return
        if (isSpokenInput && bitmapToSend == null && videoBytesToSend == null) {
            val nav = VoiceNavigationParser.parse(textToSend)
            if (nav != null) {
                _draftPrompt.value = ""
                handleVoiceNavigationCommand(nav)
                return
            }
        }
        if (_streamingState.value is StreamingState.Thinking || _streamingState.value is StreamingState.Streaming) {
            return
        }

        val sessionId = _activeSessionId.value ?: UUID.randomUUID().toString().also {
            _activeSessionId.value = it
        }
        val persona = _selectedPersona.value

        _draftPrompt.value = ""
        clearPendingAttachment()
        clearPendingVideo()

        val request = FailedChatRequest(
            sessionId = sessionId,
            persona = persona,
            text = textToSend,
            bitmap = bitmapToSend,
            imagePath = imagePathToSave,
            audioPath = null,
            audioDurationSec = 0,
            videoPath = videoPathToSave,
            videoMimeType = videoMimeToSend,
            videoBytes = videoBytesToSend,
            isSpokenInput = isSpokenInput,
            forceVoiceReply = forceVoiceReply,
            userMessageAlreadySaved = false
        )
        executeChatRequest(request)
    }

    private fun executeChatRequest(request: FailedChatRequest) {
        lastFailedRequest = request
        _streamingState.value = StreamingState.Thinking

        activeChatJob = viewModelScope.launch {
            var userSaved = request.userMessageAlreadySaved
            try {
                val saveHistory = _saveHistoryEnabled.value
                val priorHistory = if (saveHistory) {
                    repository.getRecentMessagesOnce(request.sessionId, limit = 24)
                } else {
                    _privateMessages.value.takeLast(24)
                }

                if (!userSaved) {
                    if (saveHistory) {
                        val (savedSession, savedMsg) = repository.saveMessageAndUpdateSession(
                            sessionId = request.sessionId,
                            persona = request.persona,
                            isUser = true,
                            text = request.text,
                            imagePath = request.imagePath,
                            videoPath = request.videoPath,
                            videoMimeType = request.videoMimeType
                        )
                        if (_cloudSyncEnabled.value) {
                            launchCloudSyncForMessage(savedSession, savedMsg)
                        }
                    } else {
                        _privateMessages.value = _privateMessages.value + ChatMessage(
                            id = UUID.randomUUID().toString(),
                            sessionId = request.sessionId,
                            isUser = true,
                            text = request.text,
                            imagePath = request.imagePath,
                            videoPath = request.videoPath,
                            videoMimeType = request.videoMimeType,
                            createdAt = System.currentTimeMillis()
                        )
                    }
                    userSaved = true
                    lastFailedRequest = request.copy(userMessageAlreadySaved = true)
                }

                val useVillageTextStyle = request.persona != AiPersona.VILLAGE &&
                    (VILLAGE_VOICE_REQUEST_REGEX.containsMatchIn(request.text) || _selectedVoiceStyle.value.isVillage)
                val styleHint = buildString {
                    if (useVillageTextStyle) {
                        append(VILLAGE_CHAT_STYLE_HINT)
                    }
                    if (request.forceVoiceReply) {
                        if (isNotEmpty()) append("\n\n")
                        append("The user asked via live Voice Mode. Reply clearly, naturally, and concisely in the same language (Hindi, English, or Hinglish) so it sounds great spoken aloud.")
                    }
                }

                val activeMemories = if (_memoryEnabled.value) {
                    workspaceRepository?.getMemoriesOnce(ownerUid).orEmpty()
                } else emptyList()

                val activeCustomPrompt = _selectedCustomPersonaId.value?.let { cid ->
                    customPersonas.value.firstOrNull { it.id == cid }?.systemPrompt ?: selectedCustomPersonaPromptCache
                }

                var lastEmitAt = 0L
                val replyResult = aiService.streamChatReply(
                    persona = request.persona,
                    history = priorHistory,
                    userText = request.text,
                    attachedBitmap = request.bitmap,
                    attachedVideoBytes = request.videoBytes,
                    videoMimeType = request.videoMimeType ?: "video/mp4",
                    memoryItems = activeMemories,
                    modelMode = _selectedModelMode.value,
                    enableWebSearch = _webSearchEnabled.value,
                    extraStyleInstruction = styleHint,
                    customSystemPrompt = activeCustomPrompt,
                    onChunk = { partial ->
                        val now = System.currentTimeMillis()
                        if (lastEmitAt == 0L || now - lastEmitAt >= 40L) {
                            lastEmitAt = now
                            _streamingState.value = StreamingState.Streaming(partial)
                        }
                    }
                )
                val fullReply = replyResult.text

                if (fullReply.isNotBlank()) {
                    val replyId: String
                    if (saveHistory) {
                        val (savedSession, savedReply) = repository.saveMessageAndUpdateSession(
                            sessionId = request.sessionId,
                            persona = request.persona,
                            isUser = false,
                            text = fullReply,
                            sources = replyResult.sources
                        )
                        replyId = savedReply.id
                        if (_cloudSyncEnabled.value) {
                            launch { syncRepository?.syncSessionAndMessage(savedSession, savedReply) }
                        }
                    } else {
                        replyId = UUID.randomUUID().toString()
                        _privateMessages.value = _privateMessages.value + ChatMessage(
                            id = replyId,
                            sessionId = request.sessionId,
                            isUser = false,
                            text = fullReply,
                            sources = replyResult.sources,
                            createdAt = System.currentTimeMillis()
                        )
                    }
                    _streamingState.value = StreamingState.Idle
                    lastFailedRequest = null

                    // Generate intelligent follow-up suggestions asynchronously without blocking reply delivery.
                    viewModelScope.launch {
                        val suggestions = aiService.generateFollowUps(request.text, fullReply)
                        if (suggestions.isNotEmpty()) {
                            if (saveHistory) {
                                repository.updateMessageFollowUps(replyId, suggestions)
                            } else {
                                _privateMessages.value = _privateMessages.value.map {
                                    if (it.id == replyId) it.copy(followUps = suggestions) else it
                                }
                            }
                        }
                    }

                    if (request.forceVoiceReply || shouldSpeakForPrompt(request.text, request.isSpokenInput)) {
                        val (targetVoice, targetStyle) = resolveRequestedVoiceAndStyle(request.text)
                        if (targetVoice != _selectedVoice.value) {
                            _selectedVoice.value = targetVoice
                        }
                        if (targetStyle != _selectedVoiceStyle.value) {
                            _selectedVoiceStyle.value = targetStyle
                        }
                        speakMessage(replyId, fullReply)
                    }
                } else {
                    _streamingState.value = StreamingState.Error("Gemini returned an empty response. Please tap Retry.")
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    Log.e(TAG, "Chat request timed out", e)
                    _streamingState.value = StreamingState.Error(AiErrorHandler.toFriendlyError(e).userMessage)
                } else {
                    throw e
                }
            } catch (e: Exception) {
                Log.e(TAG, "Chat generation failed", e)
                _streamingState.value = StreamingState.Error(AiErrorHandler.toFriendlyError(e).userMessage)
            }
        }
    }

    fun sendVoiceMessage(audioPath: String, durationSec: Int, forceVoiceReply: Boolean = false) {
        if (_streamingState.value is StreamingState.Thinking || _streamingState.value is StreamingState.Streaming) {
            return
        }

        val caption = _draftPrompt.value.trim()
        val bitmapToSend = _pendingAttachmentBitmap.value
        val imagePathToSave = _pendingAttachmentPath.value

        val sessionId = _activeSessionId.value ?: UUID.randomUUID().toString().also {
            _activeSessionId.value = it
        }
        val persona = _selectedPersona.value

        _draftPrompt.value = ""
        clearPendingAttachment()

        val request = FailedChatRequest(
            sessionId = sessionId,
            persona = persona,
            text = caption,
            bitmap = bitmapToSend,
            imagePath = imagePathToSave,
            audioPath = audioPath,
            audioDurationSec = durationSec,
            isSpokenInput = true,
            forceVoiceReply = forceVoiceReply,
            userMessageAlreadySaved = false
        )
        executeVoiceChatRequest(request)
    }

    private fun executeVoiceChatRequest(request: FailedChatRequest) {
        lastFailedRequest = request
        _streamingState.value = StreamingState.Thinking

        activeChatJob = viewModelScope.launch {
            var userSaved = request.userMessageAlreadySaved
            try {
                val audioPath = request.audioPath ?: run {
                    _streamingState.value = StreamingState.Error("Recorded audio file could not be read.")
                    return@launch
                }
                val audioBytes = withContext(Dispatchers.IO) {
                    val file = File(audioPath)
                    if (!file.exists()) return@withContext null
                    if (file.length() > 19L * 1024L * 1024L) {
                        throw IllegalArgumentException("Voice recording exceeds the 20 MB limit.")
                    }
                    file.readBytes()
                }
                if (audioBytes == null || audioBytes.isEmpty()) {
                    _streamingState.value = StreamingState.Error("Recorded audio file could not be read.")
                    return@launch
                }

                val saveHistory = _saveHistoryEnabled.value
                val priorHistory = if (saveHistory) {
                    repository.getRecentMessagesOnce(request.sessionId, limit = 24)
                } else {
                    _privateMessages.value.takeLast(24)
                }

                if (!userSaved) {
                    if (saveHistory) {
                        val (savedSession, savedMsg) = repository.saveMessageAndUpdateSession(
                            sessionId = request.sessionId,
                            persona = request.persona,
                            isUser = true,
                            text = request.text,
                            imagePath = request.imagePath,
                            audioPath = audioPath,
                            audioDurationSec = request.audioDurationSec
                        )
                        if (_cloudSyncEnabled.value) {
                            launchCloudSyncForMessage(savedSession, savedMsg)
                        }
                    } else {
                        _privateMessages.value = _privateMessages.value + ChatMessage(
                            id = UUID.randomUUID().toString(),
                            sessionId = request.sessionId,
                            isUser = true,
                            text = request.text,
                            imagePath = request.imagePath,
                            audioPath = audioPath,
                            audioDurationSec = request.audioDurationSec,
                            createdAt = System.currentTimeMillis()
                        )
                    }
                    userSaved = true
                    lastFailedRequest = request.copy(userMessageAlreadySaved = true)
                }

                val useVillageTextStyle = request.persona != AiPersona.VILLAGE &&
                    (VILLAGE_VOICE_REQUEST_REGEX.containsMatchIn(request.text) || _selectedVoiceStyle.value.isVillage)
                val voiceStyleHint = if (useVillageTextStyle) VILLAGE_CHAT_STYLE_HINT else ""

                val activeCustomPrompt = _selectedCustomPersonaId.value?.let { cid ->
                    customPersonas.value.firstOrNull { it.id == cid }?.systemPrompt ?: selectedCustomPersonaPromptCache
                }

                var lastEmitAt = 0L
                val replyResult = aiService.streamChatReply(
                    persona = request.persona,
                    history = priorHistory,
                    userText = request.text,
                    attachedBitmap = request.bitmap,
                    attachedAudioBytes = audioBytes,
                    audioMimeType = "audio/mp4",
                    modelMode = _selectedModelMode.value,
                    enableWebSearch = _webSearchEnabled.value,
                    extraStyleInstruction = voiceStyleHint,
                    customSystemPrompt = activeCustomPrompt,
                    onChunk = { partial ->
                        val now = System.currentTimeMillis()
                        if (lastEmitAt == 0L || now - lastEmitAt >= 40L) {
                            lastEmitAt = now
                            _streamingState.value = StreamingState.Streaming(partial)
                        }
                    }
                )
                val fullReply = replyResult.text

                if (fullReply.isNotBlank()) {
                    val replyId: String
                    if (saveHistory) {
                        val (savedSession, savedReply) = repository.saveMessageAndUpdateSession(
                            sessionId = request.sessionId,
                            persona = request.persona,
                            isUser = false,
                            text = fullReply,
                            sources = replyResult.sources
                        )
                        replyId = savedReply.id
                        if (_cloudSyncEnabled.value) {
                            launch { syncRepository?.syncSessionAndMessage(savedSession, savedReply) }
                        }
                    } else {
                        replyId = UUID.randomUUID().toString()
                        _privateMessages.value = _privateMessages.value + ChatMessage(
                            id = replyId,
                            sessionId = request.sessionId,
                            isUser = false,
                            text = fullReply,
                            sources = replyResult.sources,
                            createdAt = System.currentTimeMillis()
                        )
                    }
                    _streamingState.value = StreamingState.Idle
                    lastFailedRequest = null
                    if (request.forceVoiceReply || shouldSpeakForPrompt(request.text, isSpokenInput = true)) {
                        val (targetVoice, targetStyle) = resolveRequestedVoiceAndStyle(request.text)
                        if (targetVoice != _selectedVoice.value) {
                            _selectedVoice.value = targetVoice
                        }
                        if (targetStyle != _selectedVoiceStyle.value) {
                            _selectedVoiceStyle.value = targetStyle
                        }
                        speakMessage(replyId, fullReply)
                    }
                } else {
                    _streamingState.value = StreamingState.Error("Gemini returned an empty response. Please tap Retry.")
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    Log.e(TAG, "Voice chat request timed out", e)
                    _streamingState.value = StreamingState.Error(AiErrorHandler.toFriendlyError(e).userMessage)
                } else {
                    throw e
                }
            } catch (e: Exception) {
                Log.e(TAG, "Voice chat generation failed", e)
                _streamingState.value = StreamingState.Error(AiErrorHandler.toFriendlyError(e).userMessage)
            }
        }
    }

    fun retryLastChat() {
        val failed = lastFailedRequest ?: run {
            _streamingState.value = StreamingState.Idle
            return
        }
        _streamingState.value = StreamingState.Idle
        if (failed.audioPath != null) {
            executeVoiceChatRequest(failed)
        } else {
            executeChatRequest(failed)
        }
    }

    fun regenerateLatestResponse() {
        if (_streamingState.value is StreamingState.Thinking || _streamingState.value is StreamingState.Streaming) {
            return
        }
        val sessionId = _activeSessionId.value ?: return
        viewModelScope.launch {
            val saveHistory = _saveHistoryEnabled.value
            val currentMessages = if (saveHistory) {
                repository.getMessagesOnce(sessionId)
            } else {
                _privateMessages.value.filter { it.sessionId == sessionId }
            }
            val lastAssistantIdx = currentMessages.indexOfLast { !it.isUser }
            val lastUserMsg = if (lastAssistantIdx > 0) {
                currentMessages.subList(0, lastAssistantIdx).lastOrNull { it.isUser }
            } else {
                currentMessages.lastOrNull { it.isUser }
            } ?: return@launch

            val lastAssistant = if (lastAssistantIdx >= 0) currentMessages[lastAssistantIdx] else null
            if (lastAssistant != null) {
                if (saveHistory) {
                    repository.deleteMessage(sessionId, lastAssistant.id)
                    if (_cloudSyncEnabled.value) {
                        syncRepository?.deleteRemoteMessage(sessionId, lastAssistant.id)
                    }
                } else {
                    _privateMessages.value = _privateMessages.value.filterNot { it.id == lastAssistant.id }
                }
            }

            val restoredBitmap = withContext(Dispatchers.IO) {
                lastUserMsg.imagePath?.let { path ->
                    runCatching { android.graphics.BitmapFactory.decodeFile(path) }.getOrNull()
                }
            }
            val restoredVideoBytes = withContext(Dispatchers.IO) {
                lastUserMsg.videoPath?.let { path ->
                    runCatching { File(path).takeIf { it.exists() }?.readBytes() }.getOrNull()
                }
            }

            val request = FailedChatRequest(
                sessionId = sessionId,
                persona = _selectedPersona.value,
                text = lastUserMsg.text,
                bitmap = restoredBitmap,
                imagePath = lastUserMsg.imagePath,
                audioPath = lastUserMsg.audioPath,
                audioDurationSec = lastUserMsg.audioDurationSec,
                videoPath = lastUserMsg.videoPath,
                videoMimeType = lastUserMsg.videoMimeType,
                videoBytes = restoredVideoBytes,
                isSpokenInput = lastUserMsg.audioPath != null,
                forceVoiceReply = false,
                userMessageAlreadySaved = true
            )
            if (request.audioPath != null) {
                executeVoiceChatRequest(request)
            } else {
                executeChatRequest(request)
            }
        }
    }

    fun dismissChatError() {
        if (_streamingState.value is StreamingState.Error) {
            _streamingState.value = StreamingState.Idle
        }
    }

    // Studio Operations
    fun openStudioTool(tool: StudioTool) {
        activeStudioJob?.cancel()
        _liveCameraAutoScan.value = false
        val previous = _activeStudioTool.value
        _activeStudioTool.value = tool
        _studioInput.value = ""
        _studioUiState.value = StudioUiState.Idle
        if (previous != tool) {
            _studioBitmap.value = null
            if (tool != StudioTool.DOCUMENT) clearStudioDocument()
            if (tool != StudioTool.VIDEO) clearStudioVideo()
        }
        when (tool) {
            StudioTool.WRITE -> {
                _studioOptionPrimary.value = "Professional"
                _studioOptionSecondary.value = "Medium"
            }
            StudioTool.TRANSLATE -> {
                _studioOptionPrimary.value = "Spanish"
                _studioOptionSecondary.value = "Auto-detect"
            }
            StudioTool.EXPLAIN -> {
                _studioOptionPrimary.value = "Simple (ELI5)"
                _studioOptionSecondary.value = ""
            }
            StudioTool.IMAGE_GEN -> {
                _studioOptionPrimary.value = "Realistic"
                _studioOptionSecondary.value = "1:1"
            }
            StudioTool.WEBSITE_BUILDER -> {
                _studioOptionPrimary.value = "Modern Dark Glass"
                _studioOptionSecondary.value = ""
            }
            StudioTool.APP_BUILDER -> {
                _studioOptionPrimary.value = "MVVM + Compose"
                _studioOptionSecondary.value = ""
            }
            StudioTool.FILE_CREATOR -> {
                _studioOptionPrimary.value = GeneratedFileFormat.PDF.extension
                _studioOptionSecondary.value = ""
            }
            else -> {
                _studioOptionPrimary.value = ""
                _studioOptionSecondary.value = ""
            }
        }
    }

    fun openMemoryManagerShortcut() {
        _showSettings.value = false
        _selectedTab.value = AppTab.STUDIO
        openStudioTool(StudioTool.MEMORY_MANAGER)
    }

    fun openExportCenterShortcut() {
        refreshMediaCacheSize()
        _showSettings.value = false
        _selectedTab.value = AppTab.STUDIO
        openStudioTool(StudioTool.EXPORT_CENTER)
    }

    fun closeStudioTool() {
        activeStudioJob?.cancel()
        _liveCameraAutoScan.value = false
        _activeStudioTool.value = null
        _studioUiState.value = StudioUiState.Idle
    }

    fun updateStudioInput(value: String) {
        _studioInput.value = value
    }

    fun updateStudioOptionPrimary(value: String) {
        _studioOptionPrimary.value = value
    }

    fun updateStudioOptionSecondary(value: String) {
        _studioOptionSecondary.value = value
    }

    fun setStudioBitmap(bitmap: Bitmap) {
        _studioBitmap.value = bitmap
        if (_studioUiState.value is StudioUiState.Error) {
            _studioUiState.value = StudioUiState.Idle
        }
    }

    fun attachStudioImage(context: Context, uri: Uri) {
        viewModelScope.launch {
            val loaded = ImageUtils.loadAndSaveFromUri(context, uri)
            if (loaded != null) {
                _studioBitmap.value = loaded.second
            } else {
                _studioUiState.value = StudioUiState.Error("Couldn't read that photo. Please try another.")
            }
        }
    }

    fun clearStudioBitmap() {
        _studioBitmap.value = null
    }

    fun attachStudioVideo(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                val loaded = MediaFileHelper.loadVideoFromUri(context, uri, saveCopyDir = null)
                studioVideoBytes = loaded.bytes
                _studioVideoName.value = loaded.displayName
                _studioVideoMime.value = loaded.mimeType
                _studioVideoSizeBytes.value = loaded.bytes.size.toLong()
                if (_studioUiState.value is StudioUiState.Error) {
                    _studioUiState.value = StudioUiState.Idle
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _studioUiState.value = StudioUiState.Error(
                    e.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "Couldn't load that video. Please try a clip under 19 MB."
                )
            }
        }
    }

    fun clearStudioVideo() {
        studioVideoBytes = null
        _studioVideoName.value = null
        _studioVideoMime.value = null
        _studioVideoSizeBytes.value = 0L
    }

    fun clearStudioDocument() {
        studioDocumentBytes = null
        _studioDocumentName.value = null
        _studioDocumentMime.value = null
        _studioDocumentSizeBytes.value = 0L
    }

    fun attachStudioDocument(context: Context, uri: Uri) {
        viewModelScope.launch {
            try {
                val maxBytes = 19L * 1024L * 1024L
                val result = withContext(Dispatchers.IO) {
                    val resolver = context.contentResolver
                    var displayName = "document.pdf"
                    var declaredSize = -1L
                    resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                            if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                                displayName = cursor.getString(nameIdx)
                            }
                            val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                            if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                                declaredSize = cursor.getLong(sizeIdx)
                            }
                        }
                    }
                    if (declaredSize > maxBytes) {
                        throw IllegalArgumentException("Document exceeds the 19 MB limit.")
                    }
                    val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                        ?: throw IllegalStateException("Unable to read selected document.")
                    if (bytes.isEmpty()) {
                        throw IllegalStateException("Selected document is empty.")
                    }
                    if (bytes.size.toLong() > maxBytes) {
                        throw IllegalArgumentException("Document exceeds the 19 MB limit.")
                    }
                    val mime = resolver.getType(uri)?.takeIf { it.isNotBlank() } ?: guessDocumentMime(displayName)
                    Triple(displayName, mime, bytes)
                }
                studioDocumentBytes = result.third
                _studioDocumentName.value = result.first
                _studioDocumentMime.value = result.second
                _studioDocumentSizeBytes.value = result.third.size.toLong()
                if (_studioUiState.value is StudioUiState.Error) {
                    _studioUiState.value = StudioUiState.Idle
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Failed to attach studio document", e)
                _studioUiState.value = StudioUiState.Error(
                    e.localizedMessage?.takeIf { it.isNotBlank() }
                        ?: "Couldn't read that file. Please try a PDF, TXT, CSV, or JSON file under 19 MB."
                )
            }
        }
    }

    private fun guessDocumentMime(name: String): String = MediaFileHelper.guessDocumentMime(name)

    suspend fun saveGeneratedImageToGallery(context: Context, bitmap: Bitmap): Boolean =
        withContext(Dispatchers.IO) {
            try {
                val fileName = "Lumina_${System.currentTimeMillis()}.png"
                val contentValues = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/Lumina")
                        put(MediaStore.Images.Media.IS_PENDING, 1)
                    }
                }
                val resolver = context.contentResolver
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
                    ?: return@withContext false
                resolver.openOutputStream(uri)?.use { stream ->
                    if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)) {
                        throw IllegalStateException("Failed to encode PNG.")
                    }
                } ?: return@withContext false
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val doneValues = ContentValues().apply {
                        put(MediaStore.Images.Media.IS_PENDING, 0)
                    }
                    resolver.update(uri, doneValues, null, null)
                }
                true
            } catch (e: Exception) {
                Log.e(TAG, "Failed saving generated image to gallery", e)
                false
            }
        }

    fun runActiveStudioTool() {
        val tool = _activeStudioTool.value ?: return
        val input = _studioInput.value.trim()
        val bitmap = _studioBitmap.value
        val docBytes = studioDocumentBytes

        when (tool) {
            StudioTool.VIDEO -> if (studioVideoBytes == null) {
                _studioUiState.value = StudioUiState.Error("Choose a video clip (under 19 MB) first.")
                return
            }
            StudioTool.CAMERA -> if (bitmap == null) {
                _studioUiState.value = StudioUiState.Error("Capture a photo with the camera first.")
                return
            }
            StudioTool.SCREEN -> if (bitmap == null) {
                _studioUiState.value = StudioUiState.Error("Select a screenshot first.")
                return
            }
            StudioTool.VISION -> if (bitmap == null) {
                _studioUiState.value = StudioUiState.Error("Choose a photo first so Lumina can inspect it.")
                return
            }
            StudioTool.DOCUMENT -> if (docBytes == null) {
                _studioUiState.value = StudioUiState.Error("Select a PDF or text document first.")
                return
            }
            StudioTool.MATH_SOLVER -> if (input.isEmpty() && bitmap == null) {
                _studioUiState.value = StudioUiState.Error("Type a problem or attach a photo of it.")
                return
            }
            else -> if (input.isEmpty()) {
                _studioUiState.value = StudioUiState.Error("Enter some text to get started.")
                return
            }
        }

        activeStudioJob?.cancel()
        _studioUiState.value = StudioUiState.Loading

        activeStudioJob = viewModelScope.launch {
            try {
                when (tool) {
                    StudioTool.VIDEO -> {
                        val vBytes = studioVideoBytes!!
                        val vMime = _studioVideoMime.value ?: "video/mp4"
                        val text = aiService.analyzeVideoStream(vBytes, vMime, input) { partial ->
                            _studioUiState.value = StudioUiState.StreamingText(partial)
                        }
                        if (text.isNotBlank()) {
                            _studioUiState.value = StudioUiState.TextSuccess("Video Analysis", text)
                            recordExportArtifact("Video Analysis", "lumina_video_analysis", "md", "text/markdown", text)
                        } else {
                            _studioUiState.value = StudioUiState.Error("No video analysis returned. Please retry.")
                        }
                    }
                    StudioTool.CAMERA -> {
                        val text = aiService.analyzeImageStream(bitmap!!, input) { partial ->
                            _studioUiState.value = StudioUiState.StreamingText(partial)
                        }
                        if (text.isNotBlank()) {
                            _studioUiState.value = StudioUiState.TextSuccess("Live Camera Analysis", text)
                            recordExportArtifact("Camera Analysis", "lumina_camera_analysis", "md", "text/markdown", text)
                        } else {
                            _studioUiState.value = StudioUiState.Error("No analysis returned. Please retry.")
                        }
                    }
                    StudioTool.SCREEN -> {
                        val text = aiService.analyzeScreenStream(bitmap!!, input) { partial ->
                            _studioUiState.value = StudioUiState.StreamingText(partial)
                        }
                        if (text.isNotBlank()) {
                            _studioUiState.value = StudioUiState.TextSuccess("Screen Explanation", text)
                            recordExportArtifact("Screen Explanation", "lumina_screen_analysis", "md", "text/markdown", text)
                        } else {
                            _studioUiState.value = StudioUiState.Error("No screen analysis returned. Please retry.")
                        }
                    }
                    StudioTool.WEBSITE_BUILDER -> {
                        val style = _studioOptionPrimary.value.ifBlank { "Modern Dark Glass" }
                        val project = aiService.buildWebsiteProject(input, style)
                        _studioUiState.value = StudioUiState.BuilderSuccess(project)
                        val htmlFile = project.files.firstOrNull { it.path.endsWith(".html", true) }
                        if (htmlFile != null) {
                            recordExportArtifact(project.title, project.title, "html", "text/html", htmlFile.content)
                        }
                    }
                    StudioTool.APP_BUILDER -> {
                        val arch = _studioOptionPrimary.value.ifBlank { "MVVM + Compose" }
                        val project = aiService.buildAndroidAppProject(input, arch)
                        _studioUiState.value = StudioUiState.BuilderSuccess(project)
                        val bundle = project.files.joinToString("\n\n") { "// ===== ${it.path} =====\n${it.content}" }
                        recordExportArtifact(project.title, project.title, "md", "text/markdown", bundle)
                    }
                    StudioTool.SUMMARIZE -> {
                        val result = aiService.summarize(input)
                        _studioUiState.value = StudioUiState.SummarySuccess(result)
                    }
                    StudioTool.TRANSLATE -> {
                        val lang = _studioOptionPrimary.value.ifBlank { "Spanish" }
                        val source = _studioOptionSecondary.value.takeIf { it.isNotBlank() && it != "Auto-detect" }
                        val result = aiService.translate(input, lang, sourceLanguage = source)
                        _studioUiState.value = StudioUiState.TranslationSuccess(lang, result)
                    }
                    StudioTool.EXPLAIN -> {
                        val level = _studioOptionPrimary.value.ifBlank { "Simple (ELI5)" }
                        val result = aiService.explain(input, level)
                        _studioUiState.value = StudioUiState.ExplainerSuccess(result)
                    }
                    StudioTool.IDEAS -> {
                        val cards = aiService.generateIdeas(input)
                        _studioUiState.value = StudioUiState.IdeasSuccess(input, cards)
                    }
                    StudioTool.WRITE -> {
                        val tone = _studioOptionPrimary.value.ifBlank { "Professional" }
                        val length = _studioOptionSecondary.value.ifBlank { "Medium" }
                        val text = aiService.draftStream(input, tone, length) { partial ->
                            _studioUiState.value = StudioUiState.StreamingText(partial)
                        }
                        if (text.isNotBlank()) {
                            _studioUiState.value = StudioUiState.TextSuccess("$tone Draft", text)
                            recordExportArtifact("$tone Draft", "lumina_draft", "md", "text/markdown", text)
                        } else {
                            _studioUiState.value = StudioUiState.Error("Draft came back empty. Please retry.")
                        }
                    }
                    StudioTool.VISION -> {
                        val text = aiService.analyzeImageStream(bitmap!!, input) { partial ->
                            _studioUiState.value = StudioUiState.StreamingText(partial)
                        }
                        if (text.isNotBlank()) {
                            _studioUiState.value = StudioUiState.TextSuccess("Vision Analysis", text)
                        } else {
                            _studioUiState.value = StudioUiState.Error("No visual analysis returned. Please retry.")
                        }
                    }
                    StudioTool.IMAGE_GEN -> {
                        val style = _studioOptionPrimary.value.ifBlank { "Realistic" }
                        val ratio = _studioOptionSecondary.value.ifBlank { "1:1" }
                        val generated = aiService.generateImage(
                            prompt = input,
                            style = style,
                            aspectRatioLabel = ratio,
                            referenceBitmap = bitmap
                        )
                        val cachedFile = appContext?.let { cacheGeneratedImage(it, generated) }
                        if (cachedFile != null) {
                            workspaceRepository?.saveGeneratedImageRecord(
                                ownerUid = ownerUid,
                                prompt = input,
                                style = style,
                                aspectRatio = ratio,
                                localPath = cachedFile.absolutePath
                            )
                            refreshMediaCacheSize()
                        }
                        _studioUiState.value = StudioUiState.ImageSuccess(
                            prompt = input,
                            style = style,
                            aspectRatio = ratio,
                            bitmap = generated,
                            savedPath = cachedFile?.absolutePath
                        )
                    }
                    StudioTool.DOCUMENT -> {
                        val docName = _studioDocumentName.value ?: "document.pdf"
                        val docMime = _studioDocumentMime.value ?: "application/pdf"
                        val text = aiService.analyzeDocumentStream(
                            documentBytes = docBytes!!,
                            mimeType = docMime,
                            fileName = docName,
                            prompt = input
                        ) { partial ->
                            _studioUiState.value = StudioUiState.StreamingText(partial)
                        }
                        if (text.isNotBlank()) {
                            _studioUiState.value = StudioUiState.TextSuccess("Document Analysis", text)
                            recordExportArtifact("Doc: $docName", "lumina_doc_analysis", "md", "text/markdown", text)
                        } else {
                            _studioUiState.value = StudioUiState.Error("No analysis returned for this document. Please retry.")
                        }
                    }
                    StudioTool.MATH_SOLVER -> {
                        val canvasResult = runCatching {
                            aiService.solveMathCanvas(input, bitmap)
                        }.getOrNull()
                        if (canvasResult != null && canvasResult.steps.isNotEmpty()) {
                            _studioUiState.value = StudioUiState.MathCanvasSuccess(canvasResult)
                            val md = buildString {
                                appendLine("# ${canvasResult.problemTitle}")
                                appendLine("Method: ${canvasResult.method}\n")
                                canvasResult.steps.forEach {
                                    appendLine("## Step ${it.stepNumber}: ${it.title}")
                                    if (it.expression.isNotBlank()) appendLine("`${it.expression}`")
                                    appendLine(it.explanation)
                                    appendLine()
                                }
                                appendLine("**Final Answer:** ${canvasResult.finalAnswer}")
                            }
                            recordExportArtifact(canvasResult.problemTitle, "lumina_math_solution", "md", "text/markdown", md)
                        } else {
                            val text = aiService.solveMathScienceStream(input, bitmap) { partial ->
                                _studioUiState.value = StudioUiState.StreamingText(partial)
                            }
                            if (text.isNotBlank()) {
                                _studioUiState.value = StudioUiState.TextSuccess("Step-by-Step Solution", text)
                            } else {
                                _studioUiState.value = StudioUiState.Error("No solution returned. Please retry.")
                            }
                        }
                    }
                    StudioTool.AGENT -> {
                        val plan = aiService.generateAgentPlan(input)
                        _studioUiState.value = StudioUiState.AgentPlanState(plan)
                    }
                    StudioTool.CANVAS -> {
                        val currentMode = (_studioUiState.value as? StudioUiState.CanvasState)?.mode ?: CanvasMode.DOCUMENT
                        val (title, content) = aiService.generateCanvasDraft(input, currentMode)
                        _studioUiState.value = StudioUiState.CanvasState(
                            title = title,
                            content = content,
                            mode = currentMode
                        )
                    }
                    StudioTool.FILE_CREATOR -> {
                        val ctx = appContext ?: throw IllegalStateException("Application context unavailable.")
                        val format = GeneratedFileFormat.entries.firstOrNull {
                            it.extension.equals(_studioOptionPrimary.value, ignoreCase = true)
                        } ?: GeneratedFileFormat.PDF
                        val docContent = aiService.generateStructuredFileContent(input, format)
                        val artifact = OfficeFileGenerator.generateFile(ctx, docContent, format)
                        _studioUiState.value = StudioUiState.FileCreatorSuccess(artifact)
                    }
                    else -> Unit
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    Log.e(TAG, "Studio tool timed out: ${tool.id}", e)
                    _studioUiState.value = StudioUiState.Error(AiErrorHandler.toFriendlyError(e).userMessage)
                } else {
                    throw e
                }
            } catch (e: Exception) {
                Log.e(TAG, "Studio tool failed: ${tool.id}", e)
                val friendly = AiErrorHandler.toFriendlyError(
                    error = e,
                    isImageGeneration = tool == StudioTool.IMAGE_GEN
                ).userMessage
                _studioUiState.value = StudioUiState.Error(friendly)
            }
        }
    }

    fun setLiveCameraAutoScan(enabled: Boolean) {
        _liveCameraAutoScan.value = enabled
    }

    fun analyzeLiveCameraFrame(bitmap: Bitmap) {
        if (!_liveCameraAutoScan.value) return
        if (activeStudioJob?.isActive == true) return
        _studioBitmap.value = bitmap
        val prompt = _studioInput.value.trim().ifBlank {
            "Describe what is currently visible in the camera view concisely and helpfully."
        }
        activeStudioJob = viewModelScope.launch {
            try {
                val text = aiService.analyzeImageStream(bitmap, prompt) { partial ->
                    _studioUiState.value = StudioUiState.StreamingText(partial)
                }
                if (text.isNotBlank()) {
                    _studioUiState.value = StudioUiState.TextSuccess("Live Camera Scan", text)
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    _studioUiState.value = StudioUiState.Error(AiErrorHandler.toFriendlyError(e).userMessage)
                } else throw e
            } catch (e: Exception) {
                _studioUiState.value = StudioUiState.Error(AiErrorHandler.toFriendlyError(e).userMessage)
            }
        }
    }

    fun approveAndRunAgentPlan() {
        val current = (_studioUiState.value as? StudioUiState.AgentPlanState)?.plan ?: return
        if (current.isRunning) return
        activeStudioJob?.cancel()
        activeStudioJob = viewModelScope.launch {
            var workingPlan = current.copy(awaitingApproval = false, isRunning = true)
            _studioUiState.value = StudioUiState.AgentPlanState(workingPlan)
            val contextBuffer = StringBuilder()

            try {
                for (index in workingPlan.steps.indices) {
                    val step = workingPlan.steps[index]
                    val runningSteps = workingPlan.steps.toMutableList()
                    runningSteps[index] = step.copy(status = AgentStepStatus.RUNNING)
                    workingPlan = workingPlan.copy(steps = runningSteps)
                    _studioUiState.value = StudioUiState.AgentPlanState(workingPlan)

                    val stepResult = runCatching {
                        aiService.executeAgentStep(workingPlan.goal, step, contextBuffer.toString())
                    }
                    val updatedSteps = workingPlan.steps.toMutableList()
                    stepResult.onSuccess { output ->
                        updatedSteps[index] = step.copy(status = AgentStepStatus.DONE, output = output)
                        contextBuffer.appendLine("## Step ${step.stepNumber}: ${step.title}")
                        contextBuffer.appendLine(output)
                        contextBuffer.appendLine()
                    }.onFailure { err ->
                        updatedSteps[index] = step.copy(
                            status = AgentStepStatus.FAILED,
                            output = AiErrorHandler.toFriendlyError(err).userMessage
                        )
                    }
                    workingPlan = workingPlan.copy(steps = updatedSteps)
                    _studioUiState.value = StudioUiState.AgentPlanState(workingPlan)
                }

                val deliverable = if (contextBuffer.isNotBlank()) {
                    runCatching {
                        aiService.synthesizeAgentDeliverable(workingPlan.goal, contextBuffer.toString())
                    }.getOrElse { contextBuffer.toString().trim() }
                } else ""

                workingPlan = workingPlan.copy(isRunning = false, finalDeliverable = deliverable)
                _studioUiState.value = StudioUiState.AgentPlanState(workingPlan)
                if (deliverable.isNotBlank()) {
                    recordExportArtifact("Agent: ${workingPlan.goal}", "lumina_agent_deliverable", "md", "text/markdown", deliverable)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _studioUiState.value = StudioUiState.Error(AiErrorHandler.toFriendlyError(e).userMessage)
            }
        }
    }

    fun cancelAgentPlan() {
        activeStudioJob?.cancel()
        _studioUiState.value = StudioUiState.Idle
    }

    fun updateCanvasContent(newContent: String, pushHistory: Boolean = false) {
        val current = _studioUiState.value as? StudioUiState.CanvasState
        if (current == null) {
            _studioUiState.value = StudioUiState.CanvasState(
                title = "Untitled Document",
                content = newContent,
                mode = CanvasMode.DOCUMENT
            )
            return
        }
        val nextHistory = if (pushHistory && current.content != newContent) {
            (current.history + current.content).takeLast(12)
        } else {
            current.history
        }
        _studioUiState.value = current.copy(content = newContent, history = nextHistory)
    }

    fun changeCanvasMode(mode: CanvasMode) {
        val current = _studioUiState.value as? StudioUiState.CanvasState ?: return
        _studioUiState.value = current.copy(mode = mode)
    }

    fun transformCanvas(instruction: String) {
        val current = _studioUiState.value as? StudioUiState.CanvasState ?: return
        val cleanInstruction = instruction.trim()
        if (cleanInstruction.isEmpty() || current.content.isBlank()) return
        activeStudioJob?.cancel()
        val snapshot = current
        _studioUiState.value = StudioUiState.Loading
        activeStudioJob = viewModelScope.launch {
            try {
                val updated = aiService.transformCanvasContent(snapshot.content, cleanInstruction, snapshot.mode)
                _studioUiState.value = snapshot.copy(
                    content = updated,
                    history = (snapshot.history + snapshot.content).takeLast(12)
                )
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    _studioUiState.value = snapshot
                    _statusToast.value = AiErrorHandler.toFriendlyError(e).userMessage
                } else throw e
            } catch (e: Exception) {
                _studioUiState.value = snapshot
                _statusToast.value = AiErrorHandler.toFriendlyError(e).userMessage
            }
        }
    }

    fun undoCanvas() {
        val current = _studioUiState.value as? StudioUiState.CanvasState ?: return
        val previous = current.history.lastOrNull() ?: return
        _studioUiState.value = current.copy(
            content = previous,
            history = current.history.dropLast(1)
        )
    }

    fun resetStudioWorkspaceToIdle() {
        activeStudioJob?.cancel()
        _studioUiState.value = StudioUiState.Idle
    }

    fun addAssistantTask(
        title: String,
        notes: String,
        dueLabel: String,
        priority: TaskPriority,
        scheduleNotification: Boolean = true
    ) {
        val ws = workspaceRepository ?: return
        val clean = title.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val saved = ws.saveAssistantTask(
                ownerUid = ownerUid,
                title = clean,
                notes = notes,
                dueLabel = dueLabel,
                priority = priority
            )
            val scheduled = if (scheduleNotification && appContext != null) {
                ReminderScheduler.scheduleReminder(appContext, saved)
            } else {
                false
            }
            _statusToast.value = if (scheduled) {
                "Reminder & notification scheduled."
            } else {
                "Reminder added."
            }
        }
    }

    fun toggleAssistantTask(id: String, completed: Boolean) {
        val ws = workspaceRepository ?: return
        viewModelScope.launch {
            ws.setAssistantTaskCompleted(ownerUid, id, completed)
            appContext?.let { ctx ->
                if (completed) {
                    ReminderScheduler.cancelReminder(ctx, id)
                } else {
                    val task = assistantTasks.value.firstOrNull { it.id == id }
                    if (task != null) {
                        ReminderScheduler.scheduleReminder(ctx, task.copy(completed = false))
                    }
                }
            }
        }
    }

    fun deleteAssistantTask(id: String) {
        val ws = workspaceRepository ?: return
        viewModelScope.launch {
            ws.deleteAssistantTask(ownerUid, id)
            appContext?.let { ReminderScheduler.cancelReminder(it, id) }
        }
    }

    fun clearCompletedAssistantTasks() {
        val ws = workspaceRepository ?: return
        val completedIds = assistantTasks.value.filter { it.completed }.map { it.id }
        viewModelScope.launch {
            ws.clearCompletedAssistantTasks(ownerUid)
            appContext?.let { ctx ->
                completedIds.forEach { id -> ReminderScheduler.cancelReminder(ctx, id) }
            }
        }
    }

    fun planAssistantTasksWithAi() {
        val ws = workspaceRepository ?: return
        val goal = _studioInput.value.trim()
        if (goal.isEmpty()) {
            _studioUiState.value = StudioUiState.Error("Enter a goal or schedule request first.")
            return
        }
        activeStudioJob?.cancel()
        _studioUiState.value = StudioUiState.Loading
        activeStudioJob = viewModelScope.launch {
            try {
                val planned = aiService.planAssistantTasks(goal)
                planned.forEach { draft ->
                    val saved = ws.saveAssistantTask(
                        ownerUid = ownerUid,
                        title = draft.title,
                        notes = draft.notes,
                        dueLabel = draft.dueLabel,
                        priority = TaskPriority.fromId(draft.priorityId)
                    )
                    appContext?.let { ReminderScheduler.scheduleReminder(it, saved) }
                }
                _studioInput.value = ""
                _studioUiState.value = StudioUiState.Idle
                _statusToast.value = "Added ${planned.size} planned task(s) with reminders."
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    _studioUiState.value = StudioUiState.Error(AiErrorHandler.toFriendlyError(e).userMessage)
                } else throw e
            } catch (e: Exception) {
                _studioUiState.value = StudioUiState.Error(AiErrorHandler.toFriendlyError(e).userMessage)
            }
        }
    }

    fun quickTranslateMessage(text: String) {
        if (text.isBlank()) return
        _selectedTab.value = AppTab.STUDIO
        openStudioTool(StudioTool.TRANSLATE)
        _studioInput.value = text.take(4000)
        runActiveStudioTool()
    }

    fun createCurrentChatShareLink() {
        val sync = syncRepository ?: run {
            _statusToast.value = "Sign in with Google to create secure share links."
            return
        }
        val currentMsgs = activeMessages.value
        if (currentMsgs.isEmpty()) {
            _statusToast.value = "Send a message before sharing this chat."
            return
        }
        if (_isSharingChat.value) return
        _isSharingChat.value = true
        viewModelScope.launch {
            val sessionTitle = _activeSessionId.value?.let { id ->
                repository.getSessionOnce(id)?.title
            } ?: "Shared Conversation"
            val customName = _selectedCustomPersonaId.value?.let { cid ->
                customPersonas.value.firstOrNull { it.id == cid }?.name
            }
            val result = sync.createSharedChatLink(
                ownerName = _userName.value,
                title = sessionTitle,
                personaLabel = customName ?: _selectedPersona.value.label,
                messages = currentMsgs
            )
            _isSharingChat.value = false
            result.onSuccess { token ->
                _activeShareToken.value = token
                _activeShareUrl.value = FirestoreSyncRepository.formatShareLink(token)
            }.onFailure { err ->
                _statusToast.value = err.localizedMessage ?: "Couldn't create secure share link."
            }
        }
    }

    fun revokeShareLink(token: String) {
        val sync = syncRepository ?: return
        viewModelScope.launch {
            val res = sync.revokeSharedChatLink(token)
            res.onSuccess {
                _activeShareToken.value = null
                _activeShareUrl.value = null
                _statusToast.value = "Share link revoked."
            }.onFailure { err ->
                _statusToast.value = err.localizedMessage ?: "Couldn't revoke share link."
            }
        }
    }

    fun dismissShareLinkDialog() {
        _activeShareToken.value = null
        _activeShareUrl.value = null
    }

    fun openSharedChatLink(rawInput: String) {
        val sync = syncRepository ?: run {
            _sharedChatError.value = "Sign in with Google to load shared conversations."
            return
        }
        _isLoadingSharedChat.value = true
        _sharedChatError.value = null
        viewModelScope.launch {
            val res = sync.fetchSharedChatByToken(rawInput)
            _isLoadingSharedChat.value = false
            res.onSuccess { snap ->
                _sharedChatPreview.value = snap
                _sharedChatError.value = null
            }.onFailure { err ->
                _sharedChatPreview.value = null
                _sharedChatError.value = err.localizedMessage ?: "Could not load shared conversation."
            }
        }
    }

    fun handleDeepLink(deepLink: LuminaDeepLink) {
        when (deepLink) {
            is LuminaDeepLink.SharedChat -> {
                _showSettings.value = false
                _selectedTab.value = AppTab.CHAT
                openSharedChatLink(deepLink.token)
            }
            is LuminaDeepLink.AssistantReminder -> {
                _showSettings.value = false
                _selectedTab.value = AppTab.STUDIO
                openStudioTool(StudioTool.ASSISTANT)
            }
        }
    }

    fun dismissSharedChatViewer() {
        _sharedChatPreview.value = null
        _sharedChatError.value = null
    }

    fun handleVoiceNavigationCommand(action: VoiceNavAction) {
        val announcement = when (action) {
            is VoiceNavAction.OpenTab -> {
                _showSettings.value = false
                _selectedTab.value = action.tab
                action.announcement
            }
            is VoiceNavAction.OpenStudioTool -> {
                _showSettings.value = false
                _selectedTab.value = AppTab.STUDIO
                openStudioTool(action.tool)
                action.announcement
            }
            VoiceNavAction.OpenSettings -> {
                openSettings()
                "Opening Settings."
            }
            VoiceNavAction.NewChat -> {
                startNewChat()
                "Started a new chat."
            }
            is VoiceNavAction.SetTheme -> {
                if (_isDarkTheme.value != action.dark) {
                    toggleTheme()
                }
                if (action.dark) "Dark mode enabled." else "Light mode enabled."
            }
        }
        _statusToast.value = announcement
        voicePlayer.speakWithLocalTts(
            text = announcement,
            style = _selectedVoiceStyle.value,
            speed = _selectedVoiceSpeed.value.rate,
            onComplete = {},
            onError = {}
        )
    }

    private fun recordExportArtifact(
        title: String,
        fileBaseName: String,
        extension: String,
        mimeType: String,
        content: String
    ) {
        val item = ExportArtifact(
            id = UUID.randomUUID().toString(),
            title = title.take(48),
            fileBaseName = fileBaseName,
            extension = extension,
            mimeType = mimeType,
            content = content,
            createdAt = System.currentTimeMillis()
        )
        _exportArtifacts.value = (listOf(item) + _exportArtifacts.value).take(20)
    }

    // Memory Manager operations
    fun setMemoryEnabled(enabled: Boolean) {
        _memoryEnabled.value = enabled
        if (preferencesStore != null) {
            viewModelScope.launch { preferencesStore.setMemoryEnabled(enabled) }
        } else {
            prefs?.edit()?.putBoolean("ai_memory_enabled", enabled)?.apply()
        }
    }

    fun saveMemory(category: String, content: String, existing: MemoryItem? = null) {
        val ws = workspaceRepository ?: return
        viewModelScope.launch {
            ws.saveMemory(
                ownerUid = ownerUid,
                category = category,
                content = content,
                existingId = existing?.id,
                existingCreatedAt = existing?.createdAt
            )
            _statusToast.value = if (existing == null) "Memory saved." else "Memory updated."
        }
    }

    fun deleteMemory(id: String) {
        val ws = workspaceRepository ?: return
        viewModelScope.launch {
            ws.deleteMemory(ownerUid, id)
        }
    }

    fun clearAllMemories() {
        val ws = workspaceRepository ?: return
        viewModelScope.launch {
            ws.clearMemories(ownerUid)
            _statusToast.value = "All AI memories cleared."
        }
    }

    // Knowledge Base operations
    fun updateKbSearchQuery(query: String) {
        _kbSearchQuery.value = query
    }

    fun updateKbQuestion(question: String) {
        _kbQuestion.value = question
    }

    fun toggleKbDocSelection(docId: String) {
        val current = _kbSelectedDocIds.value
        _kbSelectedDocIds.value = if (docId in current) current - docId else current + docId
    }

    fun addKnowledgeDocuments(context: Context, uris: List<Uri>) {
        val ws = workspaceRepository ?: return
        viewModelScope.launch {
            var added = 0
            var ocrCount = 0
            uris.forEach { uri ->
                runCatching {
                    val loaded = MediaFileHelper.loadDocumentFromUri(context, uri, saveCopyDir = "knowledge_docs")
                    val (text, usedOcr) = MediaFileHelper.extractReadableTextWithOcrFallback(
                        bytes = loaded.bytes,
                        mimeType = loaded.mimeType,
                        fileName = loaded.displayName,
                        context = context
                    )
                    if (usedOcr) ocrCount++
                    val doc = ws.addKnowledgeDoc(
                        ownerUid = ownerUid,
                        title = loaded.displayName,
                        mimeType = loaded.mimeType,
                        sizeBytes = loaded.bytes.size.toLong(),
                        extractedText = text,
                        localPath = loaded.savedPath
                    )
                    _kbSelectedDocIds.value = _kbSelectedDocIds.value + doc.id
                    added++
                }.onFailure { err ->
                    if (err is CancellationException) throw err
                    Log.w(TAG, "Failed adding KB doc: ${err.message}")
                    _statusToast.value = err.localizedMessage ?: "Couldn't add a document."
                }
            }
            if (added > 0) {
                _statusToast.value = if (ocrCount > 0) {
                    "Indexed $added document(s) ($ocrCount via OCR)."
                } else {
                    "Added $added document(s) to Knowledge Base."
                }
            }
        }
    }

    fun deleteKnowledgeDoc(docId: String) {
        val ws = workspaceRepository ?: return
        viewModelScope.launch {
            ws.deleteKnowledgeDoc(ownerUid, docId)
            _kbSelectedDocIds.value = _kbSelectedDocIds.value - docId
        }
    }

    fun askKnowledgeBase() {
        val ws = workspaceRepository ?: return
        val q = _kbQuestion.value.trim()
        if (q.isEmpty()) return
        activeStudioJob?.cancel()
        _studioUiState.value = StudioUiState.Loading
        activeStudioJob = viewModelScope.launch {
            try {
                val allDocs = ws.getKnowledgeDocsOnce(ownerUid)
                val selected = _kbSelectedDocIds.value
                val targetDocs = if (selected.isNotEmpty()) {
                    allDocs.filter { it.id in selected }
                } else {
                    allDocs
                }
                if (targetDocs.isEmpty()) {
                    _studioUiState.value = StudioUiState.Error("Upload or select at least one document first.")
                    return@launch
                }
                // Attach up to 3 selected PDFs inline (within cumulative 18 MB limit) alongside ranked multi-PDF text/OCR chunks.
                val inlinePdfList = withContext(Dispatchers.IO) {
                    val collected = mutableListOf<Pair<String, ByteArray>>()
                    var totalBytes = 0L
                    val maxTotalInline = 18L * 1024L * 1024L
                    targetDocs.filter {
                        (it.mimeType.equals("application/pdf", ignoreCase = true) ||
                            it.title.endsWith(".pdf", ignoreCase = true)) && !it.localPath.isNullOrBlank()
                    }.take(3).forEach { pdfDoc ->
                        val f = File(pdfDoc.localPath!!)
                        if (f.exists() && f.length() in 1L..MAX_INLINE_MEDIA_BYTES && totalBytes + f.length() <= maxTotalInline) {
                            val bytes = runCatching { f.readBytes() }.getOrNull()
                            if (bytes != null && bytes.isNotEmpty()) {
                                collected.add(pdfDoc.title to bytes)
                                totalBytes += bytes.size.toLong()
                            }
                        }
                    }
                    collected
                }
                val answer = aiService.queryKnowledgeBaseStream(
                    docs = targetDocs,
                    query = q,
                    inlinePdfs = inlinePdfList
                ) { partial ->
                    _studioUiState.value = StudioUiState.StreamingText(partial)
                }
                if (answer.isNotBlank()) {
                    _studioUiState.value = StudioUiState.TextSuccess("Knowledge Base Answer", answer)
                    recordExportArtifact("KB: $q", "lumina_kb_answer", "md", "text/markdown", answer)
                } else {
                    _studioUiState.value = StudioUiState.Error("No answer returned from documents. Please retry.")
                }
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    _studioUiState.value = StudioUiState.Error(AiErrorHandler.toFriendlyError(e).userMessage)
                } else throw e
            } catch (e: Exception) {
                _studioUiState.value = StudioUiState.Error(AiErrorHandler.toFriendlyError(e).userMessage)
            }
        }
    }

    // Image Studio Gallery History Actions
    fun useHistoryImageAsReference(record: GeneratedImageRecord) {
        viewModelScope.launch(Dispatchers.IO) {
            val bmp = runCatching {
                val f = File(record.localPath)
                if (f.exists()) android.graphics.BitmapFactory.decodeFile(f.absolutePath) else null
            }.getOrNull()
            if (bmp != null) {
                _studioBitmap.value = bmp
                _studioInput.value = record.prompt
                _studioOptionPrimary.value = record.style
                _studioOptionSecondary.value = record.aspectRatio
                _statusToast.value = "Loaded image as reference for editing."
            } else {
                _statusToast.value = "Saved image file was removed."
            }
        }
    }

    fun regenerateHistoryImage(record: GeneratedImageRecord) {
        _studioInput.value = record.prompt
        _studioOptionPrimary.value = record.style
        _studioOptionSecondary.value = record.aspectRatio
        runActiveStudioTool()
    }

    fun saveHistoryImageToGallery(context: Context, record: GeneratedImageRecord) {
        viewModelScope.launch {
            val bmp = withContext(Dispatchers.IO) {
                runCatching {
                    val f = File(record.localPath)
                    if (f.exists()) android.graphics.BitmapFactory.decodeFile(f.absolutePath) else null
                }.getOrNull()
            }
            if (bmp == null) {
                _statusToast.value = "Saved image file could not be read."
                return@launch
            }
            val ok = saveGeneratedImageToGallery(context, bmp)
            _statusToast.value = if (ok) "Saved to Pictures/Lumina." else "Could not save image."
        }
    }

    fun deleteHistoryImage(record: GeneratedImageRecord) {
        val ws = workspaceRepository ?: return
        viewModelScope.launch {
            ws.deleteGeneratedImage(ownerUid, record.id)
            refreshMediaCacheSize()
        }
    }

    fun cacheGeneratedImage(context: Context, bitmap: Bitmap): File? = try {
        val dir = File(context.filesDir, "generated_images").apply { mkdirs() }
        val file = File(dir, "lumina_${System.currentTimeMillis()}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        file
    } catch (e: Exception) {
        Log.e(TAG, "Could not cache generated image", e)
        null
    }

    fun continueStudioResultInChat(userContext: String, assistantSummary: String) {
        viewModelScope.launch {
            val newSessionId = UUID.randomUUID().toString()
            val persona = AiPersona.ASSISTANT
            repository.saveMessageAndUpdateSession(
                sessionId = newSessionId,
                persona = persona,
                isUser = true,
                text = userContext
            )
            repository.saveMessageAndUpdateSession(
                sessionId = newSessionId,
                persona = persona,
                isUser = false,
                text = assistantSummary
            )
            _activeStudioTool.value = null
            _studioUiState.value = StudioUiState.Idle
            _activeSessionId.value = newSessionId
            _selectedPersona.value = persona
            _selectedTab.value = AppTab.CHAT
        }
    }

    // Google Gemini Voice Package Operations
    private fun findNamedVoice(prompt: String): GeminiVoice? {
        val lower = prompt.lowercase()
        return GeminiVoice.entries.firstOrNull { voice ->
            Regex("""\b${Regex.escape(voice.voiceName.lowercase())}\b""").containsMatchIn(lower)
        }
    }

    private fun shouldSpeakForPrompt(prompt: String, isSpokenInput: Boolean = false): Boolean {
        if (_autoSpeakReplies.value) return true
        if (isSpokenInput && _replyVoiceToSpoken.value) return true
        if (VOICE_INTENT_REGEX.containsMatchIn(prompt)) return true
        if (FEMALE_VOICE_REQUEST_REGEX.containsMatchIn(prompt)) return true
        if (MALE_VOICE_REQUEST_REGEX.containsMatchIn(prompt)) return true
        if (VILLAGE_VOICE_REQUEST_REGEX.containsMatchIn(prompt)) return true
        if (NORMAL_VOICE_REQUEST_REGEX.containsMatchIn(prompt)) return true
        if (findNamedVoice(prompt) != null) return true
        return false
    }

    private fun resolveRequestedVoiceAndStyle(prompt: String): Pair<GeminiVoice, VoiceStyle> {
        val namedVoice = findNamedVoice(prompt)
        val asksNormal = NORMAL_VOICE_REQUEST_REGEX.containsMatchIn(prompt)
        val asksVillage = !asksNormal && (VILLAGE_VOICE_REQUEST_REGEX.containsMatchIn(prompt) ||
            _selectedPersona.value == AiPersona.VILLAGE)
        val asksFemale = FEMALE_VOICE_REQUEST_REGEX.containsMatchIn(prompt)
        val asksMale = MALE_VOICE_REQUEST_REGEX.containsMatchIn(prompt)
        val asksElder = VILLAGE_ELDER_REQUEST_REGEX.containsMatchIn(prompt)

        val resolvedStyle = when {
            asksNormal -> VoiceStyle.NORMAL
            asksVillage && asksFemale -> VoiceStyle.VILLAGE_WOMAN
            asksVillage && asksElder -> VoiceStyle.VILLAGE_ELDER
            asksVillage -> VoiceStyle.VILLAGE
            asksFemale && _selectedVoiceStyle.value.isVillage -> VoiceStyle.VILLAGE_WOMAN
            asksMale && asksElder -> VoiceStyle.VILLAGE_ELDER
            asksMale && _selectedVoiceStyle.value.isVillage -> VoiceStyle.VILLAGE
            else -> _selectedVoiceStyle.value
        }

        val resolvedVoice = when {
            namedVoice != null -> namedVoice
            resolvedStyle == VoiceStyle.VILLAGE_WOMAN -> {
                if (_selectedVoice.value.gender == VoiceGender.FEMALE) _selectedVoice.value else GeminiVoice.GACRUX
            }
            resolvedStyle == VoiceStyle.VILLAGE_ELDER -> GeminiVoice.ALGENIB
            resolvedStyle == VoiceStyle.VILLAGE && !asksFemale -> {
                if (_selectedVoice.value.gender == VoiceGender.MALE) _selectedVoice.value else GeminiVoice.PUCK
            }
            asksFemale -> {
                if (_selectedVoice.value.gender == VoiceGender.FEMALE) _selectedVoice.value else GeminiVoice.AOEDE
            }
            asksMale -> {
                if (_selectedVoice.value.gender == VoiceGender.MALE) _selectedVoice.value else GeminiVoice.CHARON
            }
            else -> _selectedVoice.value
        }

        return resolvedVoice to resolvedStyle
    }

    fun selectGeminiVoice(voice: GeminiVoice) {
        _selectedVoice.value = voice
        _voiceError.value = null
    }

    fun selectVoiceStyle(style: VoiceStyle) {
        _selectedVoiceStyle.value = style
        _voiceError.value = null
    }

    fun selectVoiceSpeed(speed: VoiceSpeed) {
        _selectedVoiceSpeed.value = speed
        if (preferencesStore != null) {
            viewModelScope.launch { preferencesStore.setVoiceSpeed(speed) }
        } else {
            prefs?.edit()?.putFloat("voice_speed", speed.rate)?.apply()
        }
        _voiceError.value = null
    }

    fun selectVillagePreset(preset: VillageVoicePreset) {
        _selectedVoice.value = preset.voice
        _selectedVoiceStyle.value = preset.style
        _voiceError.value = null
    }

    fun previewVillagePreset(preset: VillageVoicePreset) {
        if (_previewingPresetId.value == preset.id) {
            stopSpeaking()
            return
        }
        stopSpeaking()
        _selectedVoice.value = preset.voice
        _selectedVoiceStyle.value = preset.style
        _previewingPresetId.value = preset.id
        _voiceError.value = null

        val cacheKey = "preset_v5_${preset.id}_${preset.voice.voiceName}"
        val cached = voicePlayer.findCachedFile(cacheKey)
        if (cached != null) {
            voicePlayer.playFile(
                file = cached,
                speed = _selectedVoiceSpeed.value.rate,
                onComplete = { _previewingPresetId.value = null },
                onError = { err ->
                    _previewingPresetId.value = null
                    _voiceError.value = err
                }
            )
            return
        }

        _isSynthesizingVoice.value = true
        activeVoiceJob = viewModelScope.launch {
            try {
                val sample = preset.style.previewSample.format(preset.title)
                val audio = aiService.synthesizeSpeech(sample, preset.voice, preset.style)
                val file = voicePlayer.saveToCache(cacheKey, audio)
                _isSynthesizingVoice.value = false
                voicePlayer.playFile(
                    file = file,
                    speed = _selectedVoiceSpeed.value.rate,
                    onComplete = { _previewingPresetId.value = null },
                    onError = { err ->
                        _previewingPresetId.value = null
                        _voiceError.value = err
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Village preset preview failed for ${preset.id}", e)
                _isSynthesizingVoice.value = false
                _previewingPresetId.value = null
                _voiceError.value = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Could not preview ${preset.title} right now."
            }
        }
    }

    fun setAutoSpeakReplies(enabled: Boolean) {
        _autoSpeakReplies.value = enabled
        if (!enabled && !_replyVoiceToSpoken.value) {
            stopSpeaking()
        }
    }

    fun setReplyVoiceToSpoken(enabled: Boolean) {
        _replyVoiceToSpoken.value = enabled
        if (!enabled && !_autoSpeakReplies.value) {
            stopSpeaking()
        }
    }

    fun dismissVoiceError() {
        _voiceError.value = null
    }

    fun stopSpeaking() {
        activeVoiceJob?.cancel()
        activeVoiceJob = null
        voicePlayer.stop()
        _speakingMessageId.value = null
        _previewingVoice.value = null
        _previewingPresetId.value = null
        _isSynthesizingVoice.value = false
        _isUsingLocalTts.value = false
    }

    fun toggleSpeakMessage(messageId: String, text: String) {
        if (_speakingMessageId.value == messageId && (_isSynthesizingVoice.value || (_previewingVoice.value == null && _previewingPresetId.value == null))) {
            stopSpeaking()
            return
        }
        speakMessage(messageId, text)
    }

    private fun speakMessage(messageId: String, text: String) {
        stopSpeaking()
        val voice = _selectedVoice.value
        val style = if (_selectedPersona.value == AiPersona.VILLAGE && _selectedVoiceStyle.value == VoiceStyle.NORMAL) {
            VoiceStyle.VILLAGE
        } else {
            _selectedVoiceStyle.value
        }
        val cacheKey = "msg_v4_${messageId}_${voice.voiceName}_${style.id}"
        _speakingMessageId.value = messageId
        _voiceError.value = null

        val cached = voicePlayer.findCachedFile(cacheKey)
        if (cached != null) {
            voicePlayer.playFile(
                file = cached,
                speed = _selectedVoiceSpeed.value.rate,
                onComplete = {
                    _speakingMessageId.value = null
                    _isUsingLocalTts.value = false
                },
                onError = { _ ->
                    fallbackToLocalTts(messageId, text, style)
                }
            )
            return
        }

        _isSynthesizingVoice.value = true
        activeVoiceJob = viewModelScope.launch {
            try {
                val audio = aiService.synthesizeSpeech(text, voice, style)
                val file = voicePlayer.saveToCache(cacheKey, audio)
                _isSynthesizingVoice.value = false
                _isUsingLocalTts.value = false
                voicePlayer.playFile(
                    file = file,
                    speed = _selectedVoiceSpeed.value.rate,
                    onComplete = {
                        _speakingMessageId.value = null
                        _isUsingLocalTts.value = false
                    },
                    onError = { _ ->
                        fallbackToLocalTts(messageId, text, style)
                    }
                )
            } catch (e: TimeoutCancellationException) {
                Log.w(TAG, "Gemini voice synthesis timed out; falling back to device TTS", e)
                fallbackToLocalTts(messageId, text, style)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Gemini voice synthesis failed; falling back to device TTS", e)
                fallbackToLocalTts(messageId, text, style)
            }
        }
    }

    private fun fallbackToLocalTts(messageId: String, text: String, style: VoiceStyle) {
        _isSynthesizingVoice.value = false
        _isUsingLocalTts.value = true
        _speakingMessageId.value = messageId
        voicePlayer.speakWithLocalTts(
            text = text,
            style = style,
            speed = _selectedVoiceSpeed.value.rate,
            onStart = {
                _speakingMessageId.value = messageId
                _isUsingLocalTts.value = true
            },
            onComplete = {
                _speakingMessageId.value = null
                _isUsingLocalTts.value = false
            },
            onError = { err ->
                _speakingMessageId.value = null
                _isUsingLocalTts.value = false
                _voiceError.value = err
            }
        )
    }

    fun previewGeminiVoice(voice: GeminiVoice) {
        if (_previewingVoice.value == voice) {
            stopSpeaking()
            return
        }
        stopSpeaking()
        val style = _selectedVoiceStyle.value
        _selectedVoice.value = voice
        _previewingVoice.value = voice
        _voiceError.value = null

        val cacheKey = "preview_v5_${voice.voiceName}_${style.id}"
        val cached = voicePlayer.findCachedFile(cacheKey)
        if (cached != null) {
            voicePlayer.playFile(
                file = cached,
                speed = _selectedVoiceSpeed.value.rate,
                onComplete = { _previewingVoice.value = null },
                onError = { err ->
                    _previewingVoice.value = null
                    _voiceError.value = err
                }
            )
            return
        }

        _isSynthesizingVoice.value = true
        activeVoiceJob = viewModelScope.launch {
            try {
                val sample = style.previewSample.format(voice.label)
                val audio = aiService.synthesizeSpeech(sample, voice, style)
                val file = voicePlayer.saveToCache(cacheKey, audio)
                _isSynthesizingVoice.value = false
                voicePlayer.playFile(
                    file = file,
                    speed = _selectedVoiceSpeed.value.rate,
                    onComplete = { _previewingVoice.value = null },
                    onError = { err ->
                        _previewingVoice.value = null
                        _voiceError.value = err
                    }
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Voice preview failed for ${voice.voiceName}", e)
                _isSynthesizingVoice.value = false
                _previewingVoice.value = null
                _voiceError.value = e.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: "Could not preview ${voice.label} right now."
            }
        }
    }

    // World Encyclopedia (Explore) Operations
    fun updateExploreQuery(value: String) {
        _exploreQuery.value = value
    }

    fun selectWorldCategory(category: WorldCategory) {
        _selectedWorldCategory.value = category
    }

    fun surpriseWorldTopic() {
        val allTopics = WorldCategory.entries.flatMap { it.sampleTopics }
        val currentTitle = (_exploreUiState.value as? ExploreUiState.Success)?.article?.topic
        val pick = allTopics.filterNot { it.equals(currentTitle, ignoreCase = true) }.random()
        searchWorldTopic(pick)
    }

    fun searchWorldTopic(rawTopic: String) {
        val topic = rawTopic.trim()
        if (topic.isEmpty()) return

        val previous = _exploreUiState.value
        if (previous is ExploreUiState.Success) {
            exploreBackStack.add(previous)
            if (exploreBackStack.size > 10) {
                exploreBackStack.removeAt(0)
            }
        }

        activeExploreJob?.cancel()
        _exploreQuery.value = topic
        _exploreUiState.value = ExploreUiState.Loading(topic)

        activeExploreJob = viewModelScope.launch {
            try {
                val article = aiService.exploreWorldTopic(topic)
                _exploreUiState.value = ExploreUiState.Success(article)
            } catch (e: CancellationException) {
                if (e is TimeoutCancellationException) {
                    Log.e(TAG, "World topic lookup timed out: $topic", e)
                    _exploreUiState.value = ExploreUiState.Error(topic, AiErrorHandler.toFriendlyError(e).userMessage)
                } else {
                    throw e
                }
            } catch (e: Exception) {
                Log.e(TAG, "World topic lookup failed: $topic", e)
                _exploreUiState.value = ExploreUiState.Error(topic, AiErrorHandler.toFriendlyError(e).userMessage)
            }
        }
    }

    fun popExploreBack() {
        activeExploreJob?.cancel()
        stopSpeaking()
        if (exploreBackStack.isNotEmpty()) {
            _exploreUiState.value = exploreBackStack.removeAt(exploreBackStack.lastIndex)
        } else {
            _exploreUiState.value = ExploreUiState.Idle
        }
    }

    fun speakWorldArticle(article: WorldArticle) {
        val id = "world_${article.topic.lowercase().replace(' ', '_')}"
        val narration = buildString {
            append(article.topic)
            append(". ")
            append(article.overview)
            append(" Did you know? ")
            append(article.didYouKnow)
        }
        toggleSpeakMessage(id, narration)
    }

    fun askWorldArticleInChat(article: WorldArticle) {
        val assistantSummary = buildString {
            appendLine("## ${article.topic}")
            appendLine("*${article.tagline}*")
            appendLine()
            appendLine(article.overview)
            appendLine()
            appendLine("**Did you know?** ${article.didYouKnow}")
        }
        continueStudioResultInChat("Tell me about ${article.topic}", assistantSummary)
    }

    fun cleanupBeforeSignOut() {
        activeChatJob?.cancel()
        activeStudioJob?.cancel()
        activeVoiceJob?.cancel()
        activeExploreJob?.cancel()
        stopSpeaking()
        _liveCameraAutoScan.value = false
        _selectedCustomPersonaId.value = null
        selectedCustomPersonaPromptCache = null
        _activeShareUrl.value = null
        _activeShareToken.value = null
        _sharedChatPreview.value = null
        _sharedChatError.value = null
        studioDocumentBytes = null
        studioVideoBytes = null
        pendingVideoBytes = null
        exploreBackStack.clear()
        _privateMessages.value = emptyList()
    }

    override fun onCleared() {
        super.onCleared()
        cleanupBeforeSignOut()
        voicePlayer.release()
    }

    private fun launchCloudSyncForMessage(savedSession: ChatSession, savedMsg: ChatMessage) {
        if (!_cloudSyncEnabled.value) return
        val sync = syncRepository ?: return
        viewModelScope.launch {
            sync.syncSessionAndMessage(savedSession, savedMsg)
            val storage = mediaStorageRepository ?: return@launch
            val mediaTarget = when {
                !savedMsg.imagePath.isNullOrBlank() -> Triple(savedMsg.imagePath, "image", null as String?)
                !savedMsg.audioPath.isNullOrBlank() -> Triple(savedMsg.audioPath, "audio", "audio/mp4")
                !savedMsg.videoPath.isNullOrBlank() -> Triple(savedMsg.videoPath, "video", savedMsg.videoMimeType)
                else -> null
            } ?: return@launch
            val uploaded = storage.uploadMessageMedia(
                sessionId = savedSession.id,
                messageId = savedMsg.id,
                localPath = mediaTarget.first,
                mediaKind = mediaTarget.second,
                explicitMimeType = mediaTarget.third
            ).getOrNull() ?: return@launch
            sync.updateMessageMediaMetadata(
                sessionId = savedSession.id,
                messageId = savedMsg.id,
                mediaStoragePath = uploaded.storagePath,
                mediaMimeType = uploaded.mimeType
            )
        }
    }

    class Factory(
        private val repository: ChatRepository,
        private val aiService: GeminiAiService,
        private val voicePlayer: GeminiVoicePlayer,
        private val prefs: SharedPreferences? = null,
        private val syncRepository: FirestoreSyncRepository? = null,
        private val appContext: Context? = null,
        private val workspaceRepository: WorkspaceRepository? = null,
        private val ownerUid: String = "local_user",
        private val preferencesStore: LuminaPreferencesStore? = null,
        private val mediaStorageRepository: CloudMediaStorageRepository? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(LuminaViewModel::class.java)) {
                return LuminaViewModel(
                    repository = repository,
                    aiService = aiService,
                    voicePlayer = voicePlayer,
                    prefs = prefs,
                    syncRepository = syncRepository,
                    appContext = appContext,
                    workspaceRepository = workspaceRepository,
                    ownerUid = ownerUid,
                    preferencesStore = preferencesStore,
                    mediaStorageRepository = mediaStorageRepository
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}
