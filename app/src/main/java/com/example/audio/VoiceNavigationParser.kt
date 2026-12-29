package com.example.audio

import com.example.model.AppTab
import com.example.model.StudioTool

sealed interface VoiceNavAction {
    data class OpenTab(val tab: AppTab, val announcement: String) : VoiceNavAction
    data class OpenStudioTool(val tool: StudioTool, val announcement: String) : VoiceNavAction
    data object OpenSettings : VoiceNavAction
    data object NewChat : VoiceNavAction
    data class SetTheme(val dark: Boolean) : VoiceNavAction
}

object VoiceNavigationParser {

    fun parse(rawUtterance: String): VoiceNavAction? {
        val cleaned = rawUtterance
            .lowercase()
            .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleaned.isEmpty()) return null

        val wordCount = cleaned.split(' ').size
        if (wordCount > 6) return null

        // Only treat concise command-style utterances as navigation commands so normal questions aren't hijacked.
        val hasCommandVerb = cleaned.startsWith("open ") ||
            cleaned.startsWith("go to ") ||
            cleaned.startsWith("show ") ||
            cleaned.startsWith("switch to ") ||
            cleaned.startsWith("start ") ||
            cleaned.startsWith("enable ") ||
            cleaned.startsWith("turn on ") ||
            cleaned.endsWith(" kholo") ||
            cleaned.endsWith(" open karo") ||
            cleaned in EXACT_SHORTCUTS

        if (!hasCommandVerb) return null

        return when {
            cleaned in setOf("new chat", "start new chat", "start a new chat", "naya chat", "naya chat kholo") ->
                VoiceNavAction.NewChat
            cleaned in setOf("open settings", "go to settings", "show settings", "settings", "settings kholo") ->
                VoiceNavAction.OpenSettings
            cleaned in setOf("dark mode", "switch to dark mode", "enable dark mode", "turn on dark mode") ->
                VoiceNavAction.SetTheme(dark = true)
            cleaned in setOf("light mode", "switch to light mode", "enable light mode", "turn on light mode") ->
                VoiceNavAction.SetTheme(dark = false)
            cleaned in setOf("open studio", "go to studio", "show studio", "studio", "studio kholo", "open ai studio") ->
                VoiceNavAction.OpenTab(AppTab.STUDIO, "Opening AI Studio.")
            cleaned in setOf("open history", "go to history", "show history", "history", "history kholo") ->
                VoiceNavAction.OpenTab(AppTab.HISTORY, "Opening History.")
            cleaned in setOf("open explore", "go to explore", "show explore", "explore", "explore kholo") ->
                VoiceNavAction.OpenTab(AppTab.EXPLORE, "Opening World Encyclopedia.")
            cleaned in setOf("open chat", "go to chat", "show chat", "chat kholo") ->
                VoiceNavAction.OpenTab(AppTab.CHAT, "Opening Chat.")
            cleaned in setOf("open agent", "open ai agent", "go to agent", "agent mode") ->
                VoiceNavAction.OpenStudioTool(StudioTool.AGENT, "Opening AI Agent.")
            cleaned in setOf("open canvas", "go to canvas", "canvas kholo") ->
                VoiceNavAction.OpenStudioTool(StudioTool.CANVAS, "Opening Canvas Workspace.")
            cleaned in setOf("open camera", "open live camera", "live camera") ->
                VoiceNavAction.OpenStudioTool(StudioTool.CAMERA, "Opening Live Camera AI.")
            cleaned in setOf("open file creator", "open document creator", "create file") ->
                VoiceNavAction.OpenStudioTool(StudioTool.FILE_CREATOR, "Opening File Creator.")
            cleaned in setOf("open assistant", "open personal assistant", "open reminders", "open tasks") ->
                VoiceNavAction.OpenStudioTool(StudioTool.ASSISTANT, "Opening Personal Assistant.")
            cleaned in setOf("open translator", "open translate", "real time translation") ->
                VoiceNavAction.OpenStudioTool(StudioTool.TRANSLATE, "Opening Real-Time Translator.")
            cleaned in setOf("open memory", "open memory manager") ->
                VoiceNavAction.OpenStudioTool(StudioTool.MEMORY_MANAGER, "Opening Memory Manager.")
            cleaned in setOf("open knowledge base") ->
                VoiceNavAction.OpenStudioTool(StudioTool.KNOWLEDGE_BASE, "Opening Knowledge Base.")
            cleaned in setOf("open export center") ->
                VoiceNavAction.OpenStudioTool(StudioTool.EXPORT_CENTER, "Opening Export Center.")
            else -> null
        }
    }

    private val EXACT_SHORTCUTS = setOf(
        "new chat",
        "naya chat",
        "settings",
        "dark mode",
        "light mode",
        "studio",
        "history",
        "explore",
        "agent mode",
        "live camera"
    )
}
