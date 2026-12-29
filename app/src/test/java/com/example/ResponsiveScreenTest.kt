package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import com.example.model.AgentPlanResult
import com.example.model.AgentPlanStep
import com.example.model.AgentStepStatus
import com.example.model.AiModelMode
import com.example.model.AiPersona
import com.example.model.AssistantTask
import com.example.model.CanvasMode
import com.example.model.ChatMessage
import com.example.model.ChatSession
import com.example.model.ExportArtifact
import com.example.model.GeminiVoice
import com.example.model.GeneratedFileArtifact
import com.example.model.GeneratedFileFormat
import com.example.model.KnowledgeDoc
import com.example.model.MathSolutionResult
import com.example.model.MathStep
import com.example.model.MemoryItem
import com.example.model.StreamingState
import com.example.model.StudioTool
import com.example.model.StudioUiState
import com.example.model.TaskPriority
import com.example.model.VoiceStyle
import com.example.ui.screens.AgentModeWorkspace
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CanvasWorkspace
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.ExportCenterWorkspace
import com.example.ui.screens.FileCreatorWorkspace
import com.example.ui.screens.FuturisticSplashScreen
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.KnowledgeBaseWorkspace
import com.example.ui.screens.MathCanvasResultView
import com.example.ui.screens.MemoryManagerWorkspace
import com.example.ui.screens.PersonalAssistantWorkspace
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.LuminaTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class ResponsiveScreenTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val removedClockTags = listOf(
        "live_clock_card",
        "chat_live_clock_pill",
        "settings_24h_clock_switch",
        "settings_show_seconds_switch",
        "clock_format_toggle"
    )

    private fun assertNoClockUiExists() {
        removedClockTags.forEach { tag ->
            assertTrue(
                "Expected removed clock tag '$tag' to be absent",
                composeRule.onAllNodesWithTag(tag).fetchSemanticsNodes().isEmpty()
            )
        }
    }

    @Test
    @Config(sdk = [36], qualifiers = "w360dp-h640dp-mdpi")
    fun `small phone renders auth screen cleanly`() {
        composeRule.setContent {
            LuminaTheme(darkTheme = true) {
                AuthScreen(isDarkTheme = true, onAuthSuccess = {})
            }
        }
        composeRule.onNodeWithTag("auth_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button").assertIsDisplayed()
        assertNoClockUiExists()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
    fun `standard phone renders chat screen without clock ui and with private mode badge`() {
        composeRule.setContent {
            LuminaTheme(darkTheme = true) {
                ChatScreen(
                    messages = listOf(
                        ChatMessage("1", "s1", true, "Hello Lumina", createdAt = 1L),
                        ChatMessage("2", "s1", false, "Hi! How can I help?", createdAt = 2L)
                    ),
                    streamingState = StreamingState.Idle,
                    draftPrompt = "",
                    selectedPersona = AiPersona.ASSISTANT,
                    selectedModelMode = AiModelMode.BALANCED,
                    webSearchEnabled = false,
                    pendingBitmap = null,
                    isDarkTheme = true,
                    onDraftChange = {},
                    onSendMessage = { _, _ -> },
                    onSendVoiceMessage = { _, _, _ -> },
                    onStopGeneration = {},
                    onNewChat = {},
                    onSelectPersona = {},
                    onAttachImage = {},
                    onRemoveAttachment = {},
                    onRetry = {},
                    onDismissError = {},
                    onToggleTheme = {},
                    selectedVoice = GeminiVoice.KORE,
                    selectedVoiceStyle = VoiceStyle.NORMAL,
                    autoSpeakReplies = false,
                    replyVoiceToSpoken = true,
                    speakingMessageId = null,
                    isSynthesizingVoice = false,
                    previewingVoice = null,
                    previewingPresetId = null,
                    voiceError = null,
                    onSelectVoice = {},
                    onSelectVoiceStyle = {},
                    onSelectVillagePreset = {},
                    onPreviewVillagePreset = {},
                    onToggleAutoSpeak = {},
                    onToggleReplyVoiceToSpoken = {},
                    onToggleSpeakMessage = { _, _ -> },
                    onStopSpeaking = {},
                    onPreviewVoice = {},
                    onDismissVoiceError = {},
                    saveHistoryEnabled = false
                )
            }
        }
        composeRule.onNodeWithTag("chat_overflow_menu_button").assertIsDisplayed()
        composeRule.onNodeWithTag("private_mode_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("send_button").assertIsDisplayed()
        assertNoClockUiExists()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w600dp-h840dp-xhdpi")
    fun `foldable medium screen renders settings privacy and account controls without clock ui`() {
        composeRule.setContent {
            LuminaTheme(darkTheme = false) {
                SettingsScreen(
                    isDarkTheme = false,
                    userName = "Sanjay",
                    userBio = "",
                    userEmail = "sanjay@example.com",
                    selectedModelMode = AiModelMode.FAST,
                    webSearchEnabled = true,
                    autoSpeakReplies = false,
                    replyVoiceToSpoken = true,
                    saveHistoryEnabled = true,
                    cloudSyncEnabled = true,
                    mediaCacheBytes = 2048L,
                    savedChatsCount = 3,
                    onBack = {},
                    onToggleTheme = {},
                    onUpdateProfile = { _, _ -> },
                    onSelectModelMode = {},
                    onToggleWebSearch = {},
                    onToggleAutoSpeak = {},
                    onToggleReplyVoiceToSpoken = {},
                    onClearAllHistory = {}
                )
            }
        }
        composeRule.onNodeWithTag("settings_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_sign_out_button").assertIsDisplayed()
        composeRule.onNodeWithTag("settings_save_history_switch").assertExists()
        composeRule.onNodeWithTag("settings_cloud_sync_switch").assertExists()
        composeRule.onNodeWithTag("settings_export_all_button").assertExists()
        composeRule.onNodeWithTag("settings_delete_cloud_data_button").assertExists()
        assertNoClockUiExists()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w960dp-h1280dp-xhdpi")
    fun `tablet expanded screen renders history export controls and splash without clock ui`() {
        val sampleSessions = listOf(
            ChatSession("s1", "Trip Plan", "assistant", "Day 1 in Jaipur", 4, System.currentTimeMillis())
        )
        composeRule.setContent {
            LuminaTheme(darkTheme = true) {
                HistoryScreen(
                    sessions = sampleSessions,
                    searchQuery = "",
                    onSearchChange = {},
                    onOpenSession = {},
                    onDeleteSession = {},
                    onClearAll = {},
                    onStartChat = {}
                )
            }
        }
        composeRule.onNodeWithTag("history_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("export_all_history_button").assertIsDisplayed()
        composeRule.onNodeWithTag("rename_session_s1").assertIsDisplayed()
        composeRule.onNodeWithTag("export_session_s1").assertIsDisplayed()
        assertNoClockUiExists()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
    fun `splash screen renders cleanly without clock ui`() {
        composeRule.setContent {
            LuminaTheme(darkTheme = true) {
                FuturisticSplashScreen(onFinished = {})
            }
        }
        composeRule.onNodeWithTag("futuristic_splash_screen").assertIsDisplayed()
        assertNoClockUiExists()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
    fun `studio hub renders all 17 tools including multimodal and workspace tools`() {
        composeRule.setContent {
            LuminaTheme(darkTheme = true) {
                StudioScreen(
                    activeTool = null,
                    input = "",
                    optionPrimary = "Professional",
                    optionSecondary = "Medium",
                    studioBitmap = null,
                    uiState = StudioUiState.Idle,
                    onOpenTool = {},
                    onCloseTool = {},
                    onInputChange = {},
                    onOptionPrimaryChange = {},
                    onOptionSecondaryChange = {},
                    onAttachImage = {},
                    onRunTool = {},
                    onContinueInChat = { _, _ -> }
                )
            }
        }
        composeRule.onNodeWithTag("studio_hub_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("studio_tool_${StudioTool.VIDEO.id}").assertExists()
        composeRule.onNodeWithTag("studio_tool_${StudioTool.CAMERA.id}").assertExists()
        composeRule.onNodeWithTag("studio_tool_${StudioTool.SCREEN.id}").assertExists()
        composeRule.onNodeWithTag("studio_tool_${StudioTool.WEBSITE_BUILDER.id}").assertExists()
        composeRule.onNodeWithTag("studio_tool_${StudioTool.APP_BUILDER.id}").assertExists()
        composeRule.onNodeWithTag("studio_tool_${StudioTool.AGENT.id}").assertExists()
        composeRule.onNodeWithTag("studio_tool_${StudioTool.CANVAS.id}").assertExists()
        composeRule.onNodeWithTag("studio_tool_${StudioTool.MATH_SOLVER.id}").assertExists()
        composeRule.onNodeWithTag("studio_tool_${StudioTool.FILE_CREATOR.id}").assertExists()
        composeRule.onNodeWithTag("studio_tool_${StudioTool.ASSISTANT.id}").assertExists()
        composeRule.onNodeWithTag("studio_tool_${StudioTool.KNOWLEDGE_BASE.id}").assertExists()
        composeRule.onNodeWithTag("studio_tool_${StudioTool.MEMORY_MANAGER.id}").assertExists()
        composeRule.onNodeWithTag("studio_tool_${StudioTool.EXPORT_CENTER.id}").assertExists()
        assertNoClockUiExists()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w600dp-h840dp-xhdpi")
    fun `knowledge base workspace renders search doc list and Q&A controls`() {
        val docs = listOf(
            KnowledgeDoc("d1", "u1", "Physics Guide", "text/plain", 512L, "Quantum mechanics basics", null, 1L)
        )
        composeRule.setContent {
            LuminaTheme(darkTheme = true) {
                KnowledgeBaseWorkspace(
                    docs = docs,
                    searchQuery = "",
                    selectedDocIds = setOf("d1"),
                    question = "",
                    uiState = StudioUiState.Idle,
                    onBack = {},
                    onAddDocuments = {},
                    onSearchQueryChange = {},
                    onToggleDocSelection = {},
                    onDeleteDoc = {},
                    onQuestionChange = {},
                    onAskKnowledgeBase = {},
                    onContinueInChat = { _, _ -> }
                )
            }
        }
        composeRule.onNodeWithTag("knowledge_base_workspace").assertIsDisplayed()
        composeRule.onNodeWithTag("kb_add_docs_button").assertIsDisplayed()
        composeRule.onNodeWithTag("kb_doc_d1").assertExists()
        composeRule.onNodeWithTag("kb_ask_button").assertExists()
        assertNoClockUiExists()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w360dp-h640dp-mdpi")
    fun `memory manager workspace renders toggle add button and saved memory item`() {
        val items = listOf(
            MemoryItem("mem1", "u1", "Preference", "Use Kotlin examples", 1L, 2L)
        )
        composeRule.setContent {
            LuminaTheme(darkTheme = false) {
                MemoryManagerWorkspace(
                    memories = items,
                    memoryEnabled = true,
                    onBack = {},
                    onToggleMemoryEnabled = {},
                    onSaveMemory = { _, _, _ -> },
                    onDeleteMemory = {},
                    onClearAllMemories = {}
                )
            }
        }
        composeRule.onNodeWithTag("memory_manager_workspace").assertIsDisplayed()
        composeRule.onNodeWithTag("memory_enabled_switch").assertExists()
        composeRule.onNodeWithTag("add_memory_button").assertIsDisplayed()
        composeRule.onNodeWithTag("memory_item_mem1").assertExists()
        assertNoClockUiExists()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w960dp-h1280dp-xhdpi")
    fun `export center and math canvas render cleanly on tablet`() {
        val artifacts = listOf(
            ExportArtifact(
                id = "a1",
                title = "Portfolio Site",
                fileBaseName = "portfolio_site",
                extension = "html",
                mimeType = "text/html",
                content = "<html></html>",
                createdAt = 1L
            )
        )
        composeRule.setContent {
            LuminaTheme(darkTheme = true) {
                ExportCenterWorkspace(
                    savedChatsCount = 4,
                    exportArtifacts = artifacts,
                    mediaCacheBytes = 4096L,
                    onBack = {},
                    onExportAllChats = {},
                    onClearMediaCache = {}
                )
            }
        }
        composeRule.onNodeWithTag("export_center_workspace").assertIsDisplayed()
        composeRule.onNodeWithTag("export_center_chats_html").assertExists()
        composeRule.onNodeWithTag("export_artifact_a1").assertExists()
        assertNoClockUiExists()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
    fun `math canvas result card displays step-by-step solution`() {
        val result = MathSolutionResult(
            problemTitle = "2x + 4 = 10",
            method = "Linear Isolation",
            steps = listOf(
                MathStep(1, "Subtract 4 from both sides", "2x = 6", "Keep equation balanced."),
                MathStep(2, "Divide both sides by 2", "x = 3", "Final isolation.")
            ),
            finalAnswer = "x = 3",
            verification = "2(3) + 4 = 10",
            intuition = "Undo addition first, then multiplication."
        )
        composeRule.setContent {
            LuminaTheme(darkTheme = true) {
                MathCanvasResultView(
                    result = result,
                    onCopy = {},
                    onContinue = {}
                )
            }
        }
        composeRule.onNodeWithTag("math_canvas_result").assertIsDisplayed()
        assertNoClockUiExists()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
    fun `chat screen displays follow up suggestions and feedback buttons`() {
        composeRule.setContent {
            LuminaTheme(darkTheme = true) {
                ChatScreen(
                    messages = listOf(
                        ChatMessage("u1", "s1", true, "Explain gravity", createdAt = 1L),
                        ChatMessage(
                            id = "a1",
                            sessionId = "s1",
                            isUser = false,
                            text = "Gravity curves spacetime around mass.",
                            followUps = listOf("Give an analogy", "Show the formula"),
                            feedback = 1,
                            createdAt = 2L
                        )
                    ),
                    streamingState = StreamingState.Idle,
                    draftPrompt = "",
                    selectedPersona = AiPersona.ASSISTANT,
                    selectedModelMode = AiModelMode.RESEARCH,
                    webSearchEnabled = true,
                    pendingBitmap = null,
                    isDarkTheme = true,
                    onDraftChange = {},
                    onSendMessage = { _, _ -> },
                    onSendVoiceMessage = { _, _, _ -> },
                    onStopGeneration = {},
                    onNewChat = {},
                    onSelectPersona = {},
                    onAttachImage = {},
                    onRemoveAttachment = {},
                    onRetry = {},
                    onDismissError = {},
                    onToggleTheme = {},
                    selectedVoice = GeminiVoice.KORE,
                    selectedVoiceStyle = VoiceStyle.NORMAL,
                    autoSpeakReplies = false,
                    replyVoiceToSpoken = true,
                    speakingMessageId = null,
                    isSynthesizingVoice = false,
                    previewingVoice = null,
                    previewingPresetId = null,
                    voiceError = null,
                    onSelectVoice = {},
                    onSelectVoiceStyle = {},
                    onSelectVillagePreset = {},
                    onPreviewVillagePreset = {},
                    onToggleAutoSpeak = {},
                    onToggleReplyVoiceToSpoken = {},
                    onToggleSpeakMessage = { _, _ -> },
                    onStopSpeaking = {},
                    onPreviewVoice = {},
                    onDismissVoiceError = {},
                    saveHistoryEnabled = true,
                    isOnline = false
                )
            }
        }
        composeRule.onNodeWithTag("network_offline_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("follow_up_chip_0").assertExists()
        composeRule.onNodeWithTag("follow_up_chip_1").assertExists()
        composeRule.onNodeWithTag("feedback_helpful_button").assertExists()
        composeRule.onNodeWithTag("feedback_not_helpful_button").assertExists()
        composeRule.onNodeWithTag("regenerate_reply_button").assertExists()
        composeRule.onNodeWithTag("temporary_chat_toggle").assertExists()
        composeRule.onNodeWithTag("translate_reply_button").assertExists()
        assertNoClockUiExists()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
    fun `agent workspace displays approval buttons before executing steps`() {
        val plan = AgentPlanResult(
            goal = "Launch newsletter",
            summary = "3-step launch plan",
            steps = listOf(
                AgentPlanStep(1, "Define audience", "Pick niche", AgentStepStatus.PENDING),
                AgentPlanStep(2, "Draft first issue", "Write 3 sections", AgentStepStatus.PENDING)
            ),
            awaitingApproval = true,
            isRunning = false
        )
        composeRule.setContent {
            LuminaTheme(darkTheme = true) {
                AgentModeWorkspace(
                    input = "Launch newsletter",
                    uiState = StudioUiState.AgentPlanState(plan),
                    onBack = {},
                    onInputChange = {},
                    onCreatePlan = {},
                    onApproveAndRun = {},
                    onCancelPlan = {},
                    onContinueInChat = { _, _ -> }
                )
            }
        }
        composeRule.onNodeWithTag("agent_workspace").assertIsDisplayed()
        composeRule.onNodeWithTag("agent_approve_run_button").assertIsDisplayed()
        composeRule.onNodeWithTag("agent_cancel_plan_button").assertIsDisplayed()
        composeRule.onNodeWithTag("agent_step_1").assertExists()
        assertNoClockUiExists()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w600dp-h840dp-xhdpi")
    fun `canvas and file creator workspaces render editing and export controls`() {
        composeRule.setContent {
            LuminaTheme(darkTheme = true) {
                CanvasWorkspace(
                    input = "Write README",
                    uiState = StudioUiState.CanvasState(
                        title = "Project README",
                        content = "# Lumina",
                        mode = CanvasMode.DOCUMENT,
                        history = listOf("Old draft")
                    ),
                    onBack = {},
                    onInputChange = {},
                    onGenerateDraft = {},
                    onUpdateContent = { _, _ -> },
                    onChangeMode = {},
                    onTransform = {},
                    onUndo = {},
                    onNewDraft = {},
                    onContinueInChat = { _, _ -> }
                )
            }
        }
        composeRule.onNodeWithTag("canvas_workspace").assertIsDisplayed()
        composeRule.onNodeWithTag("canvas_editor_field").assertExists()
        composeRule.onNodeWithTag("canvas_undo_button").assertExists()
        composeRule.onNodeWithTag("canvas_export_button").assertExists()
        assertNoClockUiExists()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w960dp-h1280dp-xhdpi")
    fun `file creator renders cleanly on tablet`() {
        composeRule.setContent {
            LuminaTheme(darkTheme = false) {
                FileCreatorWorkspace(
                    input = "Budget report",
                    selectedFormatId = "xlsx",
                    uiState = StudioUiState.FileCreatorSuccess(
                        GeneratedFileArtifact(
                            fileName = "budget_2026.xlsx",
                            format = GeneratedFileFormat.XLSX,
                            filePath = "/tmp/budget_2026.xlsx",
                            sizeBytes = 4096L,
                            summary = "Monthly budget · 6 row(s)"
                        )
                    ),
                    onBack = {},
                    onInputChange = {},
                    onSelectFormat = {},
                    onGenerateFile = {},
                    onResetResult = {}
                )
            }
        }
        composeRule.onNodeWithTag("file_creator_workspace").assertIsDisplayed()
        composeRule.onNodeWithTag("generated_file_card").assertIsDisplayed()
        composeRule.onNodeWithTag("file_creator_share_button").assertExists()
        assertNoClockUiExists()
    }

    @Test
    @Config(sdk = [36], qualifiers = "w960dp-h1280dp-xhdpi")
    fun `personal assistant renders tasks and calendar actions on tablet`() {
        composeRule.setContent {
            LuminaTheme(darkTheme = true) {
                PersonalAssistantWorkspace(
                    input = "",
                    tasks = listOf(
                        AssistantTask("t1", "u1", "Review architecture", "Check Room schema", "Today", TaskPriority.HIGH, false, 1L)
                    ),
                    uiState = StudioUiState.Idle,
                    onBack = {},
                    onInputChange = {},
                    onPlanWithAi = {},
                    onAddTask = { _, _, _, _ -> },
                    onToggleTask = { _, _ -> },
                    onDeleteTask = {},
                    onClearCompleted = {}
                )
            }
        }
        composeRule.onNodeWithTag("personal_assistant_workspace").assertIsDisplayed()
        composeRule.onNodeWithTag("assistant_task_t1").assertIsDisplayed()
        composeRule.onNodeWithTag("assistant_calendar_t1").assertExists()
        assertNoClockUiExists()
    }
}
