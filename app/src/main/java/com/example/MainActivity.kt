package com.example

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ai.GeminiAiService
import com.example.ai.configureAppCheck
import com.example.audio.GeminiVoicePlayer
import com.example.auth.attemptAutoSignIn
import com.example.auth.signOutUser
import com.example.data.ChatRepository
import com.example.data.DeepLinkParser
import com.example.data.LuminaDeepLink
import com.example.data.LuminaPreferencesStore
import com.example.data.NetworkStatusObserver
import com.example.data.WorkspaceRepository
import com.example.data.local.AppDatabase
import com.example.data.remote.CloudMediaStorageRepository
import com.example.data.remote.FirestoreSyncRepository
import com.example.model.AppTab
import com.example.ui.components.AmbientAuroraBackdrop
import com.example.ui.components.LuminaSidebarDrawer
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.FuturisticSplashScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SharedChatViewerDialog
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.LuminaTheme
import com.example.viewmodel.LuminaViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private var pendingIntentState by mutableStateOf<Intent?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingIntentState = intent
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before UI, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)
        pendingIntentState = intent

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        val preferencesStore = LuminaPreferencesStore.getInstance(applicationContext)

        setContent {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val credentialManager = remember(context) { CredentialManager.create(context) }

            val storedSettings by preferencesStore.settingsFlow.collectAsStateWithLifecycle(
                initialValue = com.example.data.LuminaSettingsSnapshot()
            )
            var isDarkThemePref by remember { mutableStateOf(true) }
            LaunchedEffect(storedSettings.isDarkTheme) {
                isDarkThemePref = storedSettings.isDarkTheme
            }
            var showSplash by remember { mutableStateOf(true) }
            var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
            var isGuestMode by rememberSaveable { mutableStateOf(false) }

            DisposableEffect(Unit) {
                val listener = FirebaseAuth.AuthStateListener { auth ->
                    currentUser = auth.currentUser
                    if (auth.currentUser != null) {
                        isGuestMode = false
                    }
                }
                Firebase.auth.addAuthStateListener(listener)
                onDispose { Firebase.auth.removeAuthStateListener(listener) }
            }

            LaunchedEffect(Unit) {
                attemptAutoSignIn(
                    context = context,
                    credentialManager = credentialManager,
                    scope = scope,
                    onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                    onUnauthenticated = { currentUser = Firebase.auth.currentUser }
                )
            }

            LaunchedEffect(isDarkThemePref, showSplash) {
                val forceDark = showSplash || isDarkThemePref
                enableEdgeToEdge(
                    statusBarStyle = if (forceDark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (forceDark) {
                        SystemBarStyle.dark(Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    }
                )
            }

            LuminaTheme(darkTheme = isDarkThemePref) {
                Crossfade(
                    targetState = showSplash,
                    animationSpec = tween(durationMillis = 420),
                    label = "splash_transition"
                ) { displayingSplash ->
                    if (displayingSplash) {
                        FuturisticSplashScreen(onFinished = { showSplash = false })
                    } else {
                        val signedInUser = currentUser
                        val activeUid = signedInUser?.uid ?: if (isGuestMode) "guest_local_user" else null
                        if (activeUid == null) {
                            AuthScreen(
                                isDarkTheme = isDarkThemePref,
                                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                                onContinueAsGuest = { isGuestMode = true }
                            )
                        } else {
                            key(activeUid) {
                                val factory = remember(activeUid) {
                                    val database = AppDatabase.getInstance(applicationContext)
                                    val repository = ChatRepository(database.chatDao())
                                    val workspaceRepository = WorkspaceRepository(database.workspaceDao())
                                    val aiService = GeminiAiService()
                                    val voicePlayer = GeminiVoicePlayer(applicationContext)
                                    val syncRepository = if (signedInUser != null) FirestoreSyncRepository(applicationContext) else null
                                    val mediaStorageRepo = if (signedInUser != null) CloudMediaStorageRepository() else null
                                    LuminaViewModel.Factory(
                                        repository = repository,
                                        aiService = aiService,
                                        voicePlayer = voicePlayer,
                                        prefs = null,
                                        syncRepository = syncRepository,
                                        appContext = applicationContext,
                                        workspaceRepository = workspaceRepository,
                                        ownerUid = activeUid,
                                        preferencesStore = preferencesStore,
                                        mediaStorageRepository = mediaStorageRepo
                                    )
                                }
                                val viewModel: LuminaViewModel = viewModel(
                                    key = activeUid,
                                    factory = factory
                                )
                                val vmDarkTheme by viewModel.isDarkTheme.collectAsStateWithLifecycle()
                                LaunchedEffect(vmDarkTheme) {
                                    isDarkThemePref = vmDarkTheme
                                }
                                val activeIntent = pendingIntentState
                                LaunchedEffect(activeUid, activeIntent) {
                                    val deepLink = DeepLinkParser.parseIntent(activeIntent)
                                    if (deepLink != null) {
                                        viewModel.handleDeepLink(deepLink)
                                        pendingIntentState = null
                                    }
                                }
                                LuminaAppShell(
                                    viewModel = viewModel,
                                    isDarkTheme = vmDarkTheme,
                                    userEmail = signedInUser?.email.orEmpty(),
                                    isGuestMode = signedInUser == null,
                                    onSignOut = {
                                        if (signedInUser != null) {
                                            signOutUser(
                                                credentialManager = credentialManager,
                                                scope = scope,
                                                onBeforeSignOut = { viewModel.cleanupBeforeSignOut() },
                                                onSignOutComplete = { currentUser = null }
                                            )
                                        } else {
                                            scope.launch {
                                                viewModel.cleanupBeforeSignOut()
                                                isGuestMode = false
                                            }
                                        }
                                    }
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
private fun LuminaAppShell(
    viewModel: LuminaViewModel,
    isDarkTheme: Boolean,
    userEmail: String,
    isGuestMode: Boolean,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val drawerScope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val selectedTab by viewModel.selectedTab.collectAsStateWithLifecycle()
    val showSettings by viewModel.showSettings.collectAsStateWithLifecycle()
    val userName by viewModel.userName.collectAsStateWithLifecycle()
    val userBio by viewModel.userBio.collectAsStateWithLifecycle()
    val activeSessionId by viewModel.activeSessionId.collectAsStateWithLifecycle()
    val saveHistoryEnabled by viewModel.saveHistoryEnabled.collectAsStateWithLifecycle()
    val cloudSyncEnabled by viewModel.cloudSyncEnabled.collectAsStateWithLifecycle()
    val mediaCacheBytes by viewModel.mediaCacheBytes.collectAsStateWithLifecycle()
    val isOnline by remember(context) {
        NetworkStatusObserver.observeIsOnline(context)
    }.collectAsStateWithLifecycle(initialValue = NetworkStatusObserver.isCurrentlyOnline(context))
    val statusToast by viewModel.statusToast.collectAsStateWithLifecycle()

    val messages by viewModel.activeMessages.collectAsStateWithLifecycle()
    val streamingState by viewModel.streamingState.collectAsStateWithLifecycle()
    val draftPrompt by viewModel.draftPrompt.collectAsStateWithLifecycle()
    val selectedPersona by viewModel.selectedPersona.collectAsStateWithLifecycle()
    val selectedModelMode by viewModel.selectedModelMode.collectAsStateWithLifecycle()
    val webSearchEnabled by viewModel.webSearchEnabled.collectAsStateWithLifecycle()
    val pendingBitmap by viewModel.pendingAttachmentBitmap.collectAsStateWithLifecycle()
    val pendingVideoName by viewModel.pendingVideoName.collectAsStateWithLifecycle()
    val sessions by viewModel.filteredSessions.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()

    val activeStudioTool by viewModel.activeStudioTool.collectAsStateWithLifecycle()
    val studioInput by viewModel.studioInput.collectAsStateWithLifecycle()
    val studioOptionPrimary by viewModel.studioOptionPrimary.collectAsStateWithLifecycle()
    val studioOptionSecondary by viewModel.studioOptionSecondary.collectAsStateWithLifecycle()
    val studioBitmap by viewModel.studioBitmap.collectAsStateWithLifecycle()
    val studioDocumentName by viewModel.studioDocumentName.collectAsStateWithLifecycle()
    val studioDocumentMime by viewModel.studioDocumentMime.collectAsStateWithLifecycle()
    val studioDocumentSizeBytes by viewModel.studioDocumentSizeBytes.collectAsStateWithLifecycle()
    val studioVideoName by viewModel.studioVideoName.collectAsStateWithLifecycle()
    val studioVideoMime by viewModel.studioVideoMime.collectAsStateWithLifecycle()
    val studioVideoSizeBytes by viewModel.studioVideoSizeBytes.collectAsStateWithLifecycle()
    val generatedImages by viewModel.generatedImages.collectAsStateWithLifecycle()
    val knowledgeDocs by viewModel.knowledgeDocs.collectAsStateWithLifecycle()
    val kbSearchQuery by viewModel.kbSearchQuery.collectAsStateWithLifecycle()
    val kbSelectedDocIds by viewModel.kbSelectedDocIds.collectAsStateWithLifecycle()
    val kbQuestion by viewModel.kbQuestion.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val memoryEnabled by viewModel.memoryEnabled.collectAsStateWithLifecycle()
    val exportArtifacts by viewModel.exportArtifacts.collectAsStateWithLifecycle()
    val studioUiState by viewModel.studioUiState.collectAsStateWithLifecycle()
    val selectedVoice by viewModel.selectedVoice.collectAsStateWithLifecycle()
    val selectedVoiceStyle by viewModel.selectedVoiceStyle.collectAsStateWithLifecycle()
    val autoSpeakReplies by viewModel.autoSpeakReplies.collectAsStateWithLifecycle()
    val replyVoiceToSpoken by viewModel.replyVoiceToSpoken.collectAsStateWithLifecycle()
    val speakingMessageId by viewModel.speakingMessageId.collectAsStateWithLifecycle()
    val isSynthesizingVoice by viewModel.isSynthesizingVoice.collectAsStateWithLifecycle()
    val isUsingLocalTts by viewModel.isUsingLocalTts.collectAsStateWithLifecycle()
    val previewingVoice by viewModel.previewingVoice.collectAsStateWithLifecycle()
    val previewingPresetId by viewModel.previewingPresetId.collectAsStateWithLifecycle()
    val voiceError by viewModel.voiceError.collectAsStateWithLifecycle()
    val exploreQuery by viewModel.exploreQuery.collectAsStateWithLifecycle()
    val selectedWorldCategory by viewModel.selectedWorldCategory.collectAsStateWithLifecycle()
    val exploreUiState by viewModel.exploreUiState.collectAsStateWithLifecycle()

    val selectedVoiceSpeed by viewModel.selectedVoiceSpeed.collectAsStateWithLifecycle()
    val customPersonas by viewModel.customPersonas.collectAsStateWithLifecycle()
    val selectedCustomPersonaId by viewModel.selectedCustomPersonaId.collectAsStateWithLifecycle()
    val assistantTasks by viewModel.assistantTasks.collectAsStateWithLifecycle()
    val liveCameraAutoScan by viewModel.liveCameraAutoScan.collectAsStateWithLifecycle()
    val activeShareUrl by viewModel.activeShareUrl.collectAsStateWithLifecycle()
    val activeShareToken by viewModel.activeShareToken.collectAsStateWithLifecycle()
    val isSharingChat by viewModel.isSharingChat.collectAsStateWithLifecycle()
    val sharedChatPreview by viewModel.sharedChatPreview.collectAsStateWithLifecycle()
    val sharedChatError by viewModel.sharedChatError.collectAsStateWithLifecycle()
    val isLoadingSharedChat by viewModel.isLoadingSharedChat.collectAsStateWithLifecycle()
    var showHistorySharedLinkDialog by remember { mutableStateOf(false) }

    if (showHistorySharedLinkDialog) {
        SharedChatViewerDialog(
            snapshot = sharedChatPreview,
            error = sharedChatError,
            isLoading = isLoadingSharedChat,
            onLoadToken = viewModel::openSharedChatLink,
            onDismiss = {
                showHistorySharedLinkDialog = false
                viewModel.dismissSharedChatViewer()
            }
        )
    }

    LaunchedEffect(statusToast) {
        val msg = statusToast
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearStatusToast()
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = !showSettings,
        drawerContent = {
            LuminaSidebarDrawer(
                sessions = sessions,
                activeSessionId = activeSessionId,
                selectedTab = selectedTab,
                isDarkTheme = isDarkTheme,
                selectedModelMode = selectedModelMode,
                userName = userName,
                userBio = userBio,
                userEmail = userEmail.ifBlank { if (isGuestMode) stringResource(R.string.auth_guest_badge) else "" },
                onNewChat = viewModel::startNewChat,
                onOpenSession = viewModel::openSession,
                onDeleteSession = viewModel::deleteSession,
                onRenameSession = viewModel::renameSession,
                onSelectTab = viewModel::selectTab,
                onOpenSettings = viewModel::openSettings,
                onToggleTheme = viewModel::toggleTheme,
                onCloseDrawer = { drawerScope.launch { drawerState.close() } }
            )
        }
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 840.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useNavRail && !showSettings) {
                        Box {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.94f),
                                tonalElevation = 0.dp,
                                windowInsets = WindowInsets.navigationBars
                            ) {
                                AppTab.entries.forEach { tab ->
                                    val selected = selectedTab == tab
                                    val (labelRes, selectedIcon, unselectedIcon) = tabMeta(tab)
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { viewModel.selectTab(tab) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) selectedIcon else unselectedIcon,
                                                contentDescription = stringResource(labelRes)
                                            )
                                        },
                                        label = { Text(stringResource(labelRes)) },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier.testTag("nav_${tab.route}")
                                    )
                                }
                            }
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .consumeWindowInsets(innerPadding)
                ) {
                    if (useNavRail && !showSettings) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                        ) {
                            AppTab.entries.forEach { tab ->
                                val selected = selectedTab == tab
                                val (labelRes, selectedIcon, unselectedIcon) = tabMeta(tab)
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) selectedIcon else unselectedIcon,
                                            contentDescription = stringResource(labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(labelRes)) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag("nav_${tab.route}")
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        if (showSettings) {
                            AmbientAuroraBackdrop(isDarkTheme = isDarkTheme) {
                                SettingsScreen(
                                    isDarkTheme = isDarkTheme,
                                    userName = userName,
                                    userBio = userBio,
                                    userEmail = userEmail,
                                    isGuestMode = isGuestMode,
                                    selectedModelMode = selectedModelMode,
                                    webSearchEnabled = webSearchEnabled,
                                    autoSpeakReplies = autoSpeakReplies,
                                    replyVoiceToSpoken = replyVoiceToSpoken,
                                    saveHistoryEnabled = saveHistoryEnabled,
                                    cloudSyncEnabled = cloudSyncEnabled,
                                    mediaCacheBytes = mediaCacheBytes,
                                    savedChatsCount = sessions.size,
                                    onBack = viewModel::closeSettings,
                                    onToggleTheme = viewModel::toggleTheme,
                                    onUpdateProfile = viewModel::updateUserProfile,
                                    onSelectModelMode = viewModel::selectModelMode,
                                    onToggleWebSearch = viewModel::toggleWebSearch,
                                    onToggleAutoSpeak = viewModel::setAutoSpeakReplies,
                                    onToggleReplyVoiceToSpoken = viewModel::setReplyVoiceToSpoken,
                                    onToggleSaveHistory = viewModel::setSaveHistoryEnabled,
                                    onToggleCloudSync = viewModel::setCloudSyncEnabled,
                                    onExportAll = { format -> viewModel.exportAllChats(context, format) },
                                    onClearMediaCache = viewModel::clearMediaCache,
                                    onOpenMemoryManager = viewModel::openMemoryManagerShortcut,
                                    onOpenExportCenter = viewModel::openExportCenterShortcut,
                                    onClearAllHistory = viewModel::clearAllHistory,
                                    onDeleteCloudData = viewModel::deleteCloudAccountData,
                                    onSignOut = onSignOut
                                )
                            }
                        } else {
                            when (selectedTab) {
                                AppTab.CHAT -> {
                                    ChatScreen(
                                        messages = messages,
                                        streamingState = streamingState,
                                        draftPrompt = draftPrompt,
                                        selectedPersona = selectedPersona,
                                        selectedModelMode = selectedModelMode,
                                        webSearchEnabled = webSearchEnabled,
                                        pendingBitmap = pendingBitmap,
                                        pendingVideoName = pendingVideoName,
                                        isDarkTheme = isDarkTheme,
                                        onDraftChange = viewModel::updateDraftPrompt,
                                        onSendMessage = viewModel::sendMessage,
                                        onSendVoiceText = viewModel::sendVoiceModeMessage,
                                        onSendVoiceMessage = viewModel::sendVoiceMessage,
                                        onStopGeneration = viewModel::stopGeneration,
                                        onNewChat = viewModel::startNewChat,
                                        onSelectPersona = viewModel::selectPersona,
                                        onSelectModelMode = viewModel::selectModelMode,
                                        onToggleWebSearch = viewModel::toggleWebSearch,
                                        onAttachImage = { uri -> viewModel.attachChatImage(context, uri) },
                                        onAttachVideo = { uri -> viewModel.attachChatVideo(context, uri) },
                                        onRemoveAttachment = viewModel::clearPendingAttachment,
                                        onRemoveVideo = viewModel::clearPendingVideo,
                                        onFeedbackMessage = viewModel::setMessageFeedback,
                                        onRetry = viewModel::retryLastChat,
                                        onDismissError = viewModel::dismissChatError,
                                        onToggleTheme = viewModel::toggleTheme,
                                        selectedVoice = selectedVoice,
                                        selectedVoiceStyle = selectedVoiceStyle,
                                        selectedVoiceSpeed = selectedVoiceSpeed,
                                        autoSpeakReplies = autoSpeakReplies,
                                        replyVoiceToSpoken = replyVoiceToSpoken,
                                        speakingMessageId = speakingMessageId,
                                        isSynthesizingVoice = isSynthesizingVoice,
                                        isUsingLocalTts = isUsingLocalTts,
                                        previewingVoice = previewingVoice,
                                        previewingPresetId = previewingPresetId,
                                        voiceError = voiceError,
                                        onSelectVoice = viewModel::selectGeminiVoice,
                                        onSelectVoiceStyle = viewModel::selectVoiceStyle,
                                        onSelectVoiceSpeed = viewModel::selectVoiceSpeed,
                                        onSelectVillagePreset = viewModel::selectVillagePreset,
                                        onPreviewVillagePreset = viewModel::previewVillagePreset,
                                        onToggleAutoSpeak = viewModel::setAutoSpeakReplies,
                                        onToggleReplyVoiceToSpoken = viewModel::setReplyVoiceToSpoken,
                                        onToggleSpeakMessage = viewModel::toggleSpeakMessage,
                                        onStopSpeaking = viewModel::stopSpeaking,
                                        onPreviewVoice = viewModel::previewGeminiVoice,
                                        onDismissVoiceError = viewModel::dismissVoiceError,
                                        saveHistoryEnabled = saveHistoryEnabled,
                                        isOnline = isOnline,
                                        activeSessionTitle = sessions.firstOrNull { it.id == activeSessionId }?.title,
                                        customPersonas = customPersonas,
                                        selectedCustomPersonaId = selectedCustomPersonaId,
                                        onSelectCustomPersona = viewModel::selectCustomPersona,
                                        onSaveCustomPersona = viewModel::saveCustomPersona,
                                        onDeleteCustomPersona = viewModel::deleteCustomPersona,
                                        onToggleTempChat = viewModel::toggleTemporaryChat,
                                        onCreateShareLink = viewModel::createCurrentChatShareLink,
                                        activeShareUrl = activeShareUrl,
                                        activeShareToken = activeShareToken,
                                        isSharingChat = isSharingChat,
                                        onRevokeShareLink = viewModel::revokeShareLink,
                                        onDismissShareLinkDialog = viewModel::dismissShareLinkDialog,
                                        sharedChatPreview = sharedChatPreview,
                                        sharedChatError = sharedChatError,
                                        isLoadingSharedChat = isLoadingSharedChat,
                                        onOpenSharedLink = viewModel::openSharedChatLink,
                                        onDismissSharedChatViewer = viewModel::dismissSharedChatViewer,
                                        onQuickTranslateMessage = viewModel::quickTranslateMessage,
                                        onVoiceNavigationCommand = viewModel::handleVoiceNavigationCommand,
                                        onExportCurrentChat = { format -> viewModel.exportCurrentChat(context, format) },
                                        onRenameCurrentChat = viewModel::renameCurrentSession,
                                        onRegenerateLatest = viewModel::regenerateLatestResponse,
                                        onDeleteCurrentChat = viewModel::deleteCurrentSession,
                                        onDeleteMessage = viewModel::deleteMessage,
                                        onOpenSidebar = { drawerScope.launch { drawerState.open() } },
                                        onOpenSettings = viewModel::openSettings
                                    )
                                }

                                AppTab.EXPLORE -> {
                                    ExploreScreen(
                                        query = exploreQuery,
                                        selectedCategory = selectedWorldCategory,
                                        uiState = exploreUiState,
                                        speakingMessageId = speakingMessageId,
                                        isSynthesizingVoice = isSynthesizingVoice,
                                        onQueryChange = viewModel::updateExploreQuery,
                                        onSelectCategory = viewModel::selectWorldCategory,
                                        onSearchTopic = viewModel::searchWorldTopic,
                                        onSurpriseMe = viewModel::surpriseWorldTopic,
                                        onBack = viewModel::popExploreBack,
                                        onSpeakArticle = viewModel::speakWorldArticle,
                                        onAskInChat = viewModel::askWorldArticleInChat
                                    )
                                }

                                AppTab.STUDIO -> {
                                    StudioScreen(
                                        activeTool = activeStudioTool,
                                        input = studioInput,
                                        optionPrimary = studioOptionPrimary,
                                        optionSecondary = studioOptionSecondary,
                                        studioBitmap = studioBitmap,
                                        documentName = studioDocumentName,
                                        documentMime = studioDocumentMime,
                                        documentSizeBytes = studioDocumentSizeBytes,
                                        videoName = studioVideoName,
                                        videoMime = studioVideoMime,
                                        videoSizeBytes = studioVideoSizeBytes,
                                        generatedImages = generatedImages,
                                        knowledgeDocs = knowledgeDocs,
                                        kbSearchQuery = kbSearchQuery,
                                        kbSelectedDocIds = kbSelectedDocIds,
                                        kbQuestion = kbQuestion,
                                        memories = memories,
                                        memoryEnabled = memoryEnabled,
                                        exportArtifacts = exportArtifacts,
                                        savedChatsCount = sessions.size,
                                        mediaCacheBytes = mediaCacheBytes,
                                        liveCameraAutoScan = liveCameraAutoScan,
                                        assistantTasks = assistantTasks,
                                        speakingMessageId = speakingMessageId,
                                        isSynthesizingVoice = isSynthesizingVoice,
                                        uiState = studioUiState,
                                        onOpenTool = viewModel::openStudioTool,
                                        onCloseTool = viewModel::closeStudioTool,
                                        onInputChange = viewModel::updateStudioInput,
                                        onOptionPrimaryChange = viewModel::updateStudioOptionPrimary,
                                        onOptionSecondaryChange = viewModel::updateStudioOptionSecondary,
                                        onToggleLiveCameraAutoScan = viewModel::setLiveCameraAutoScan,
                                        onAnalyzeLiveCameraFrame = viewModel::analyzeLiveCameraFrame,
                                        onApproveAgentPlan = viewModel::approveAndRunAgentPlan,
                                        onCancelAgentPlan = viewModel::cancelAgentPlan,
                                        onCanvasUpdateContent = viewModel::updateCanvasContent,
                                        onCanvasChangeMode = viewModel::changeCanvasMode,
                                        onCanvasTransform = viewModel::transformCanvas,
                                        onCanvasUndo = viewModel::undoCanvas,
                                        onCanvasNewDraft = viewModel::resetStudioWorkspaceToIdle,
                                        onAddAssistantTask = viewModel::addAssistantTask,
                                        onAddAssistantTaskWithNotification = { title, notes, due, prio, notify ->
                                            viewModel.addAssistantTask(title, notes, due, prio, notify)
                                        },
                                        onToggleAssistantTask = viewModel::toggleAssistantTask,
                                        onDeleteAssistantTask = viewModel::deleteAssistantTask,
                                        onClearCompletedAssistantTasks = viewModel::clearCompletedAssistantTasks,
                                        onPlanAssistantTasksWithAi = viewModel::planAssistantTasksWithAi,
                                        onSpeakText = viewModel::toggleSpeakMessage,
                                        onAttachImage = { uri -> viewModel.attachStudioImage(context, uri) },
                                        onSetBitmap = viewModel::setStudioBitmap,
                                        onClearImage = viewModel::clearStudioBitmap,
                                        onAttachDocument = { uri -> viewModel.attachStudioDocument(context, uri) },
                                        onClearDocument = viewModel::clearStudioDocument,
                                        onAttachVideo = { uri -> viewModel.attachStudioVideo(context, uri) },
                                        onClearVideo = viewModel::clearStudioVideo,
                                        onSaveImageToGallery = { bitmap -> viewModel.saveGeneratedImageToGallery(context, bitmap) },
                                        onCacheImage = { bitmap -> viewModel.cacheGeneratedImage(context, bitmap) },
                                        onUseHistoryImageAsRef = viewModel::useHistoryImageAsReference,
                                        onRegenerateHistoryImage = viewModel::regenerateHistoryImage,
                                        onSaveHistoryImageToGallery = { record -> viewModel.saveHistoryImageToGallery(context, record) },
                                        onDeleteHistoryImage = viewModel::deleteHistoryImage,
                                        onAddKbDocuments = { uris -> viewModel.addKnowledgeDocuments(context, uris) },
                                        onKbSearchChange = viewModel::updateKbSearchQuery,
                                        onToggleKbDocSelection = viewModel::toggleKbDocSelection,
                                        onDeleteKbDoc = viewModel::deleteKnowledgeDoc,
                                        onKbQuestionChange = viewModel::updateKbQuestion,
                                        onAskKnowledgeBase = viewModel::askKnowledgeBase,
                                        onToggleMemoryEnabled = viewModel::setMemoryEnabled,
                                        onSaveMemory = viewModel::saveMemory,
                                        onDeleteMemory = viewModel::deleteMemory,
                                        onClearAllMemories = viewModel::clearAllMemories,
                                        onExportAllChats = { format -> viewModel.exportAllChats(context, format) },
                                        onClearMediaCache = viewModel::clearMediaCache,
                                        onRunTool = viewModel::runActiveStudioTool,
                                        onContinueInChat = viewModel::continueStudioResultInChat
                                    )
                                }

                                AppTab.HISTORY -> {
                                    HistoryScreen(
                                        sessions = sessions,
                                        searchQuery = searchQuery,
                                        onSearchChange = viewModel::updateSearchQuery,
                                        onOpenSession = viewModel::openSession,
                                        onDeleteSession = viewModel::deleteSession,
                                        onClearAll = viewModel::clearAllHistory,
                                        onStartChat = viewModel::startNewChat,
                                        onRenameSession = viewModel::renameSession,
                                        onExportSession = { session, format -> viewModel.exportSession(context, session, format) },
                                        onExportAll = { format -> viewModel.exportAllChats(context, format) },
                                        onOpenSharedLinkClick = { showHistorySharedLinkDialog = true }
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

private fun tabMeta(tab: AppTab) = when (tab) {
    AppTab.CHAT -> Triple(R.string.nav_chat, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome)
    AppTab.EXPLORE -> Triple(R.string.nav_explore, Icons.Rounded.Public, Icons.Outlined.Public)
    AppTab.STUDIO -> Triple(R.string.nav_studio, Icons.Rounded.GridView, Icons.Outlined.GridView)
    AppTab.HISTORY -> Triple(R.string.nav_history, Icons.Rounded.History, Icons.Outlined.History)
}
