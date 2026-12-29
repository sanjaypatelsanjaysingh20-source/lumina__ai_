package com.example.model

enum class AppTab(val route: String) {
    CHAT("chat"),
    EXPLORE("explore"),
    STUDIO("studio"),
    HISTORY("history")
}

data class ModelCatalogEntry(
    val id: String,
    val displayName: String,
    val capability: String
)

enum class AiModelMode(
    val id: String,
    val label: String,
    val tagline: String,
    val modelName: String
) {
    FAST(
        id = "fast",
        label = "Fast",
        tagline = "Instant answers · gemini-3.5-flash-lite",
        modelName = "gemini-3.5-flash-lite"
    ),
    BALANCED(
        id = "balanced",
        label = "Balanced",
        tagline = "Smart everyday AI · gemini-4-hydrogen",
        modelName = "gemini-4-hydrogen"
    ),
    DEEP(
        id = "deep",
        label = "Deep Think",
        tagline = "High reasoning · gemini-4-hydrogen",
        modelName = "gemini-4-hydrogen"
    ),
    AGENT(
        id = "agent",
        label = "Agent",
        tagline = "Multi-step planning & execution · gemini-4-hydrogen",
        modelName = "gemini-4-hydrogen"
    ),
    RESEARCH(
        id = "research",
        label = "Deep Research",
        tagline = "Live Google Search synthesis · gemini-4-hydrogen",
        modelName = "gemini-4-hydrogen"
    ),
    LEARNING(
        id = "learning",
        label = "Learn",
        tagline = "Step-by-step guided tutor · gemini-4-hydrogen",
        modelName = "gemini-4-hydrogen"
    );

    companion object {
        fun fromId(id: String): AiModelMode = entries.firstOrNull { it.id == id } ?: BALANCED
    }
}

data class WebSource(
    val title: String,
    val uri: String
)

enum class AiPersona(
    val id: String,
    val label: String,
    val tagline: String,
    val systemPrompt: String
) {
    ASSISTANT(
        id = "assistant",
        label = "Assistant",
        tagline = "Balanced, clear, helpful",
        systemPrompt = "You are Lumina, an intelligent, concise, and helpful AI companion. " +
            "Understand English, Hindi, and Hinglish naturally and reply in the user's language. " +
            "Respond clearly with clean structure, short paragraphs, and bullet points when helpful."
    ),
    CODER(
        id = "coder",
        label = "Coder",
        tagline = "Architecture & clean code",
        systemPrompt = "You are Lumina Coder, a senior software engineer. Give idiomatic, " +
            "production-ready code inside fenced markdown blocks with concise explanations and edge-case notes."
    ),
    WRITER(
        id = "writer",
        label = "Writer",
        tagline = "Sharp editorial prose",
        systemPrompt = "You are Lumina Writer, a skilled editor and creative writer. Craft vivid, " +
            "natural, well-paced prose free of clichés and fluff."
    ),
    TUTOR(
        id = "tutor",
        label = "Tutor",
        tagline = "Intuitive step-by-step teaching",
        systemPrompt = "You are Lumina Tutor, a patient educator. Explain concepts step by step " +
            "using intuitive analogies, concrete examples, and end with a quick check-for-understanding question."
    ),
    VILLAGE(
        id = "village",
        label = "Gaon Bhaiya",
        tagline = "Warm rural & relatable talk",
        systemPrompt = "You are Lumina speaking in a warm, respectful, authentic Indian village (gaon/desi) conversational style like Gaon Bhaiya. " +
            "Talk like friendly, wise villagers chatting at a chaupal — simple, heartfelt, unhurried, using natural rural Hindi/Hinglish warmth and relatable everyday analogies. " +
            "Keep answers genuinely helpful, accurate, respectful, and never mock rural speech."
    );

    companion object {
        fun fromId(id: String): AiPersona = entries.firstOrNull { it.id == id } ?: ASSISTANT
    }
}

enum class VoiceGender(val label: String) {
    FEMALE("Female"),
    MALE("Male")
}

enum class GeminiVoice(
    val voiceName: String,
    val label: String,
    val gender: VoiceGender,
    val style: String
) {
    // 14 Official Female Voices
    KORE("Kore", "Kore", VoiceGender.FEMALE, "Firm & balanced"),
    ZEPHYR("Zephyr", "Zephyr", VoiceGender.FEMALE, "Bright & crisp"),
    AOEDE("Aoede", "Aoede", VoiceGender.FEMALE, "Breezy & warm"),
    LEDA("Leda", "Leda", VoiceGender.FEMALE, "Youthful & clear"),
    ACHERNAR("Achernar", "Achernar", VoiceGender.FEMALE, "Soft & expressive"),
    AUTONOE("Autonoe", "Autonoe", VoiceGender.FEMALE, "Bright & lively"),
    CALLIRRHOE("Callirrhoe", "Callirrhoe", VoiceGender.FEMALE, "Easy-going"),
    DESPINA("Despina", "Despina", VoiceGender.FEMALE, "Smooth & warm"),
    ERINOME("Erinome", "Erinome", VoiceGender.FEMALE, "Clear & poised"),
    GACRUX("Gacrux", "Gacrux", VoiceGender.FEMALE, "Mature & steady"),
    LAOMEDEIA("Laomedeia", "Laomedeia", VoiceGender.FEMALE, "Upbeat & radiant"),
    PULCHERRIMA("Pulcherrima", "Pulcherrima", VoiceGender.FEMALE, "Forward & bold"),
    SULAFAT("Sulafat", "Sulafat", VoiceGender.FEMALE, "Warm & inviting"),
    VINDEMIATRIX("Vindemiatrix", "Vindemiatrix", VoiceGender.FEMALE, "Gentle & calm"),

    // 16 Official Male Voices
    PUCK("Puck", "Puck", VoiceGender.MALE, "Upbeat & lively"),
    CHARON("Charon", "Charon", VoiceGender.MALE, "Informative & deep"),
    FENRIR("Fenrir", "Fenrir", VoiceGender.MALE, "Excitable & dynamic"),
    ORUS("Orus", "Orus", VoiceGender.MALE, "Firm & confident"),
    ACHIRD("Achird", "Achird", VoiceGender.MALE, "Friendly & assured"),
    ALGENIB("Algenib", "Algenib", VoiceGender.MALE, "Gravelly & crisp"),
    ALGIEBA("Algieba", "Algieba", VoiceGender.MALE, "Smooth & composed"),
    ALNILAM("Alnilam", "Alnilam", VoiceGender.MALE, "Firm & clear"),
    ENCELADUS("Enceladus", "Enceladus", VoiceGender.MALE, "Breathy & relaxed"),
    IAPETUS("Iapetus", "Iapetus", VoiceGender.MALE, "Clear & steady"),
    RASALGETHI("Rasalgethi", "Rasalgethi", VoiceGender.MALE, "Informative"),
    SADACHBIA("Sadachbia", "Sadachbia", VoiceGender.MALE, "Lively & bright"),
    SADALTAGER("Sadaltager", "Sadaltager", VoiceGender.MALE, "Knowledgeable"),
    SCHEDAR("Schedar", "Schedar", VoiceGender.MALE, "Even & neutral"),
    UMBRIEL("Umbriel", "Umbriel", VoiceGender.MALE, "Easy-going"),
    ZUBENELGENUBI("Zubenelgenubi", "Zubenelgenubi", VoiceGender.MALE, "Casual & natural");

    companion object {
        fun fromName(name: String): GeminiVoice =
            entries.firstOrNull { it.voiceName.equals(name, ignoreCase = true) } ?: KORE
    }
}

enum class VoiceStyle(
    val id: String,
    val label: String,
    val subtitle: String,
    val ttsDirection: String,
    val previewSample: String
) {
    NORMAL(
        id = "normal",
        label = "Standard",
        subtitle = "Clear & natural",
        ttsDirection = "",
        previewSample = "Hi, I'm %s. I'm ready to reply with my Gemini voice."
    ),
    VILLAGE(
        id = "village",
        label = "Gaon Bhaiya",
        subtitle = "Light & friendly tone",
        ttsDirection = "Style: Friendly, cheerful young Indian village brother (Gaon Bhaiya) talking warmly.\n" +
            "Tone: Light, bright, conversational medium pitch — never deep, gravelly, or heavy — with upbeat natural pace and apnapan.\n" +
            "Accent: Natural rural Hindi/Hinglish inflection.\n" +
            "Rule: Do not read these instructions aloud. Only speak the transcript below.",
        previewSample = "Namaste dost! Main %s hoon. Chaliye apne gaon ke apnapan aur hasi-khushi bhare andaz mein baat karte hain!"
    ),
    VILLAGE_WOMAN(
        id = "village_woman",
        label = "Gaon Didi",
        subtitle = "Warm feminine rural tone",
        ttsDirection = "Style: Warm, affectionate North Indian village woman (Gaon Didi) speaking kindly and naturally.\n" +
            "Accent: Natural rural Hindi/Hinglish intonation, caring folksy rhythm, earthy warmth.\n" +
            "Rule: Do not read these instructions aloud. Only speak the transcript below.",
        previewSample = "Namaste ji! Main %s bol rahi hoon. Aaiye, gaon ki meethi aur apnapan bhari boli mein aaram se baat karte hain!"
    ),
    VILLAGE_ELDER(
        id = "village_elder",
        label = "Gaon Dadaji",
        subtitle = "Wise elder rural tone",
        ttsDirection = "Style: Wise, kindly Indian village elder (Gaon Dadaji) telling a story calmly.\n" +
            "Accent: Slow, resonant rural Hindi/Hinglish cadence with warm pauses and earthy charm.\n" +
            "Rule: Do not read these instructions aloud. Only speak the transcript below.",
        previewSample = "Namaste beta! Main %s hoon. Aao baitho, gaon ke buzurgon jaise thahrav aur sachai ke saath baat karte hain."
    );

    val isVillage: Boolean get() = this != NORMAL
}

enum class VoiceSpeed(val rate: Float, val label: String, val description: String) {
    SLOW(0.8f, "0.8x", "Relaxed"),
    NORMAL(1.0f, "1.0x", "Natural"),
    BRISK(1.2f, "1.2x", "Brisk"),
    FAST(1.4f, "1.4x", "Fast");

    companion object {
        fun fromRate(rate: Float): VoiceSpeed =
            entries.minByOrNull { kotlin.math.abs(it.rate - rate) } ?: NORMAL
    }
}

data class CustomPersona(
    val id: String,
    val ownerUid: String,
    val name: String,
    val tagline: String,
    val systemPrompt: String,
    val createdAt: Long,
    val updatedAt: Long
)

data class VillageVoicePreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val voice: GeminiVoice,
    val style: VoiceStyle
)

val VILLAGE_VOICE_PRESETS = listOf(
    VillageVoicePreset(
        id = "gaon_bhaiya",
        title = "Gaon Bhaiya",
        subtitle = "Light & friendly · Puck",
        voice = GeminiVoice.PUCK,
        style = VoiceStyle.VILLAGE
    ),
    VillageVoicePreset(
        id = "gaon_didi",
        title = "Gaon Didi",
        subtitle = "Soft & caring · Gacrux",
        voice = GeminiVoice.GACRUX,
        style = VoiceStyle.VILLAGE_WOMAN
    ),
    VillageVoicePreset(
        id = "gaon_dadaji",
        title = "Gaon Dadaji",
        subtitle = "Calm & wise · Algenib",
        voice = GeminiVoice.ALGENIB,
        style = VoiceStyle.VILLAGE_ELDER
    )
)

enum class StudioCategory(val label: String) {
    MULTIMODAL("Multimodal Vision & Media"),
    BUILDERS("Builders & Reasoning"),
    WORKSPACE("Knowledge, Memory & Exports"),
    WRITING("Writing, Learning & Ideas")
}

enum class StudioTool(
    val id: String,
    val title: String,
    val subtitle: String,
    val inputLabel: String,
    val inputPlaceholder: String,
    val actionLabel: String,
    val category: StudioCategory
) {
    VIDEO(
        id = "video",
        title = "Video AI",
        subtitle = "Analyze clips & ask questions",
        inputLabel = "What should I look for in this video?",
        inputPlaceholder = "e.g., Summarize key moments, explain what happens, or transcribe speech…",
        actionLabel = "Analyze video",
        category = StudioCategory.MULTIMODAL
    ),
    CAMERA(
        id = "camera",
        title = "Live Camera",
        subtitle = "Snap a photo & ask instantly",
        inputLabel = "Question about your camera photo",
        inputPlaceholder = "e.g., What is this object? Read the label or explain how to fix it…",
        actionLabel = "Ask about photo",
        category = StudioCategory.MULTIMODAL
    ),
    SCREEN(
        id = "screen",
        title = "Screen AI",
        subtitle = "Explain screenshots & errors",
        inputLabel = "What do you want explained?",
        inputPlaceholder = "e.g., Explain this screen, spot UI issues, or help fix this error…",
        actionLabel = "Analyze screen",
        category = StudioCategory.MULTIMODAL
    ),
    VISION(
        id = "vision",
        title = "Vision Lens",
        subtitle = "Inspect & ask about any photo",
        inputLabel = "Question about the photo",
        inputPlaceholder = "e.g., Read the text, explain what I'm seeing, or suggest improvements…",
        actionLabel = "Analyze photo",
        category = StudioCategory.MULTIMODAL
    ),
    IMAGE_GEN(
        id = "image_gen",
        title = "Image Studio",
        subtitle = "Generate, edit & gallery history",
        inputLabel = "Describe the image to create or edit",
        inputPlaceholder = "e.g., A serene futuristic library floating in soft golden clouds…",
        actionLabel = "Generate image",
        category = StudioCategory.MULTIMODAL
    ),
    DOCUMENT(
        id = "document",
        title = "PDF & Docs",
        subtitle = "Summarize & ask about files",
        inputLabel = "Question about your document",
        inputPlaceholder = "e.g., Summarize the key findings, dates, and action items…",
        actionLabel = "Analyze document",
        category = StudioCategory.MULTIMODAL
    ),
    WEBSITE_BUILDER(
        id = "website_builder",
        title = "Web Builder",
        subtitle = "Responsive HTML/CSS/JS sites",
        inputLabel = "Describe the website to build",
        inputPlaceholder = "e.g., A modern portfolio site for a photographer with gallery and contact section…",
        actionLabel = "Build website",
        category = StudioCategory.BUILDERS
    ),
    APP_BUILDER(
        id = "app_builder",
        title = "App Builder",
        subtitle = "Android Kotlin/Compose code",
        inputLabel = "Describe the Android app to architect",
        inputPlaceholder = "e.g., A habit tracker with daily streaks, Compose UI, and Room persistence…",
        actionLabel = "Generate app code",
        category = StudioCategory.BUILDERS
    ),
    AGENT(
        id = "agent",
        title = "AI Agent",
        subtitle = "Multi-step tasks with approval",
        inputLabel = "Describe the multi-step goal",
        inputPlaceholder = "e.g., Plan a 3-week Android interview prep roadmap with daily milestones and resources…",
        actionLabel = "Create plan",
        category = StudioCategory.BUILDERS
    ),
    CANVAS(
        id = "canvas",
        title = "Canvas",
        subtitle = "Edit docs, code & ideas live",
        inputLabel = "Prompt or draft to open on Canvas",
        inputPlaceholder = "e.g., Write a Kotlin coroutine retry helper or draft a project proposal…",
        actionLabel = "Open on Canvas",
        category = StudioCategory.BUILDERS
    ),
    MATH_SOLVER(
        id = "math_solver",
        title = "Math Canvas",
        subtitle = "Visual step-by-step solver",
        inputLabel = "Enter equation or science problem",
        inputPlaceholder = "e.g., Solve 2x² + 5x - 3 = 0 step by step, or attach a photo…",
        actionLabel = "Solve on canvas",
        category = StudioCategory.BUILDERS
    ),
    FILE_CREATOR(
        id = "file_creator",
        title = "File Creator",
        subtitle = "Generate PDF, DOCX, PPTX & XLSX",
        inputLabel = "What file should Lumina build?",
        inputPlaceholder = "e.g., Monthly personal budget tracker spreadsheet or Q3 marketing pitch deck…",
        actionLabel = "Generate file",
        category = StudioCategory.WORKSPACE
    ),
    ASSISTANT(
        id = "assistant",
        title = "Assistant",
        subtitle = "Reminders, tasks & planner",
        inputLabel = "Add a goal, reminder or schedule",
        inputPlaceholder = "e.g., Prepare passport renewal docs by Friday and book eye checkup…",
        actionLabel = "Plan with AI",
        category = StudioCategory.WORKSPACE
    ),
    KNOWLEDGE_BASE(
        id = "knowledge_base",
        title = "Knowledge Base",
        subtitle = "Multi-doc search & Q&A",
        inputLabel = "Ask across your documents",
        inputPlaceholder = "e.g., Compare key dates and conclusions across my files…",
        actionLabel = "Search & Ask",
        category = StudioCategory.WORKSPACE
    ),
    MEMORY_MANAGER(
        id = "memory_manager",
        title = "Memory Manager",
        subtitle = "Manage saved AI preferences",
        inputLabel = "Memory item",
        inputPlaceholder = "e.g., Prefer concise Hinglish replies with bullet points…",
        actionLabel = "Save memory",
        category = StudioCategory.WORKSPACE
    ),
    EXPORT_CENTER(
        id = "export_center",
        title = "Export Center",
        subtitle = "Export chats, code & docs",
        inputLabel = "Export",
        inputPlaceholder = "",
        actionLabel = "Export",
        category = StudioCategory.WORKSPACE
    ),
    SUMMARIZE(
        id = "summarize",
        title = "Summarize",
        subtitle = "TL;DR, key points & actions",
        inputLabel = "Text to summarize",
        inputPlaceholder = "Paste an article, meeting notes, or a long message…",
        actionLabel = "Summarize",
        category = StudioCategory.WRITING
    ),
    WRITE(
        id = "write",
        title = "Compose",
        subtitle = "Emails, posts & polished drafts",
        inputLabel = "What should I write?",
        inputPlaceholder = "e.g., A warm follow-up email thanking a client after a product demo…",
        actionLabel = "Draft text",
        category = StudioCategory.WRITING
    ),
    TRANSLATE(
        id = "translate",
        title = "Translate",
        subtitle = "Natural phrasing & nuances",
        inputLabel = "Text to translate",
        inputPlaceholder = "Enter any phrase, paragraph, or message…",
        actionLabel = "Translate",
        category = StudioCategory.WRITING
    ),
    EXPLAIN(
        id = "explain",
        title = "Explain",
        subtitle = "Analogies & quick quiz",
        inputLabel = "Concept or question",
        inputPlaceholder = "e.g., How do quantum computers differ from classical ones?",
        actionLabel = "Break it down",
        category = StudioCategory.WRITING
    ),
    IDEAS(
        id = "ideas",
        title = "Idea Spark",
        subtitle = "Structured brainstorm cards",
        inputLabel = "Topic or goal",
        inputPlaceholder = "e.g., Weekend side projects using Android sensors…",
        actionLabel = "Spark ideas",
        category = StudioCategory.WRITING
    )
}

data class ChatSession(
    val id: String,
    val title: String,
    val personaId: String,
    val preview: String,
    val messageCount: Int,
    val updatedAt: Long
)

data class ChatMessage(
    val id: String,
    val sessionId: String,
    val isUser: Boolean,
    val text: String,
    val imagePath: String? = null,
    val audioPath: String? = null,
    val audioDurationSec: Int = 0,
    val videoPath: String? = null,
    val videoMimeType: String? = null,
    val sources: List<WebSource> = emptyList(),
    val feedback: Int = 0,
    val followUps: List<String> = emptyList(),
    val createdAt: Long = System.currentTimeMillis()
)

data class MemoryItem(
    val id: String,
    val ownerUid: String,
    val category: String,
    val content: String,
    val createdAt: Long,
    val updatedAt: Long
)

data class KnowledgeDoc(
    val id: String,
    val ownerUid: String,
    val title: String,
    val mimeType: String,
    val sizeBytes: Long,
    val extractedText: String,
    val localPath: String?,
    val addedAt: Long
)

data class GeneratedImageRecord(
    val id: String,
    val ownerUid: String,
    val prompt: String,
    val style: String,
    val aspectRatio: String,
    val localPath: String,
    val createdAt: Long
)

data class ExportArtifact(
    val id: String,
    val title: String,
    val fileBaseName: String,
    val extension: String,
    val mimeType: String,
    val content: String,
    val createdAt: Long
)

data class MathStep(
    val stepNumber: Int,
    val title: String,
    val expression: String,
    val explanation: String
)

data class MathSolutionResult(
    val problemTitle: String,
    val method: String,
    val steps: List<MathStep>,
    val finalAnswer: String,
    val verification: String,
    val intuition: String
)

data class ProjectFile(
    val path: String,
    val language: String,
    val content: String
)

data class BuilderProjectResult(
    val title: String,
    val summary: String,
    val projectType: String,
    val files: List<ProjectFile>,
    val setupNotes: String
)

enum class AgentStepStatus {
    PENDING,
    RUNNING,
    DONE,
    FAILED
}

data class AgentPlanStep(
    val stepNumber: Int,
    val title: String,
    val detail: String,
    val status: AgentStepStatus = AgentStepStatus.PENDING,
    val output: String = ""
)

data class AgentPlanResult(
    val goal: String,
    val summary: String,
    val steps: List<AgentPlanStep>,
    val awaitingApproval: Boolean = true,
    val isRunning: Boolean = false,
    val finalDeliverable: String = ""
)

enum class CanvasMode(val label: String) {
    DOCUMENT("Document"),
    CODE("Code"),
    IDEAS("Ideas")
}

enum class GeneratedFileFormat(
    val extension: String,
    val label: String,
    val mimeType: String
) {
    PDF("pdf", "PDF Document", "application/pdf"),
    DOCX("docx", "Word (.docx)", "application/vnd.openxmlformats-officedocument.wordprocessingml.document"),
    PPTX("pptx", "PowerPoint (.pptx)", "application/vnd.openxmlformats-officedocument.presentationml.presentation"),
    XLSX("xlsx", "Excel (.xlsx)", "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet")
}

data class GeneratedSlide(
    val title: String,
    val bullets: List<String>,
    val speakerNote: String = ""
)

data class GeneratedDocContent(
    val title: String,
    val subtitle: String,
    val sections: List<WorldSection>,
    val tableHeaders: List<String>,
    val tableRows: List<List<String>>,
    val slides: List<GeneratedSlide>
)

data class GeneratedFileArtifact(
    val fileName: String,
    val format: GeneratedFileFormat,
    val filePath: String,
    val sizeBytes: Long,
    val summary: String
)

enum class TaskPriority(val id: String, val label: String) {
    HIGH("high", "High"),
    MEDIUM("medium", "Medium"),
    LOW("low", "Low");

    companion object {
        fun fromId(id: String): TaskPriority = entries.firstOrNull { it.id.equals(id, true) } ?: MEDIUM
    }
}

data class AssistantTask(
    val id: String,
    val ownerUid: String,
    val title: String,
    val notes: String,
    val dueLabel: String,
    val priority: TaskPriority,
    val completed: Boolean,
    val createdAt: Long
)

sealed interface StreamingState {
    data object Idle : StreamingState
    data object Thinking : StreamingState
    data class Streaming(val partialText: String) : StreamingState
    data class Error(val message: String) : StreamingState
}

data class SummaryResult(
    val tldr: String,
    val keyPoints: List<String>,
    val actionItems: List<String>
)

data class TranslationResult(
    val translatedText: String,
    val detectedLanguage: String,
    val literalNote: String,
    val toneTip: String
)

data class ExplainerResult(
    val title: String,
    val explanation: String,
    val analogy: String,
    val keyTakeaways: List<String>,
    val quizQuestion: String
)

data class IdeaCard(
    val title: String,
    val pitch: String,
    val firstStep: String,
    val impact: String
)

sealed interface StudioUiState {
    data object Idle : StudioUiState
    data object Loading : StudioUiState
    data class StreamingText(val text: String) : StudioUiState
    data class TextSuccess(val title: String, val text: String) : StudioUiState
    data class SummarySuccess(val result: SummaryResult) : StudioUiState
    data class TranslationSuccess(val targetLanguage: String, val result: TranslationResult) : StudioUiState
    data class ExplainerSuccess(val result: ExplainerResult) : StudioUiState
    data class IdeasSuccess(val topic: String, val ideas: List<IdeaCard>) : StudioUiState
    data class MathCanvasSuccess(val result: MathSolutionResult) : StudioUiState
    data class BuilderSuccess(val project: BuilderProjectResult) : StudioUiState
    data class AgentPlanState(val plan: AgentPlanResult) : StudioUiState
    data class CanvasState(
        val title: String,
        val content: String,
        val mode: CanvasMode,
        val history: List<String> = emptyList()
    ) : StudioUiState
    data class FileCreatorSuccess(val artifact: GeneratedFileArtifact) : StudioUiState
    data class ImageSuccess(
        val prompt: String,
        val style: String,
        val aspectRatio: String,
        val bitmap: android.graphics.Bitmap,
        val savedPath: String? = null
    ) : StudioUiState
    data class Error(val message: String) : StudioUiState
}

enum class WorldCategory(
    val id: String,
    val label: String,
    val sampleTopics: List<String>
) {
    SPACE(
        id = "space",
        label = "Space",
        sampleTopics = listOf("Black Holes", "James Webb Telescope", "Europa Moon", "Neutron Stars")
    ),
    SCIENCE(
        id = "science",
        label = "Science",
        sampleTopics = listOf("Quantum Entanglement", "CRISPR Gene Editing", "Superconductors", "Dark Matter")
    ),
    HISTORY(
        id = "history",
        label = "History",
        sampleTopics = listOf("Silk Road", "Indus Valley Civilization", "Printing Press", "Apollo 11")
    ),
    EARTH(
        id = "earth",
        label = "Earth",
        sampleTopics = listOf("Mariana Trench", "Aurora Borealis", "Amazon Rainforest", "Plate Tectonics")
    ),
    TECH(
        id = "tech",
        label = "Tech & AI",
        sampleTopics = listOf("Transformer Models", "Microchips", "Satellite Internet", "Fusion Reactors")
    ),
    NATURE(
        id = "nature",
        label = "Nature",
        sampleTopics = listOf("Bioluminescence", "Octopus Intelligence", "Coral Reefs", "Mycelium Networks")
    ),
    CULTURE(
        id = "culture",
        label = "Culture",
        sampleTopics = listOf("Renaissance Art", "Origin of Chess", "World Languages", "Jazz Music")
    ),
    HEALTH(
        id = "health",
        label = "Mind & Body",
        sampleTopics = listOf("Sleep Cycles", "Neuroplasticity", "Gut Microbiome", "Immune System")
    )
}

data class WorldFact(
    val label: String,
    val value: String
)

data class WorldSection(
    val heading: String,
    val body: String
)

data class WorldArticle(
    val topic: String,
    val category: String,
    val tagline: String,
    val overview: String,
    val keyFacts: List<WorldFact>,
    val sections: List<WorldSection>,
    val highlights: List<String>,
    val didYouKnow: String,
    val relatedTopics: List<String>
)

sealed interface ExploreUiState {
    data object Idle : ExploreUiState
    data class Loading(val topic: String) : ExploreUiState
    data class Success(val article: WorldArticle) : ExploreUiState
    data class Error(val topic: String, val message: String) : ExploreUiState
}
