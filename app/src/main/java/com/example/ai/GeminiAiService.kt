package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.model.AiModelMode
import com.example.model.AiPersona
import com.example.model.BuilderProjectResult
import com.example.model.ChatMessage
import com.example.model.ExplainerResult
import com.example.model.GeminiVoice
import com.example.model.IdeaCard
import com.example.model.MathSolutionResult
import com.example.model.MemoryItem
import com.example.model.ModelCatalogEntry
import com.example.model.SummaryResult
import com.example.model.TranslationResult
import com.example.model.VoiceStyle
import com.example.model.WebSource
import com.example.model.WorldArticle
import com.example.model.WorldFact
import com.example.model.WorldSection
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder

private const val TAG = "GeminiAiService"
internal const val PRIMARY_MODEL = "gemini-4-hydrogen"
internal const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
internal const val IMAGE_MODEL = "gemini-nano-banana-2.1"
internal const val TTS_MODEL = "gemini-3.1-flash-tts-preview"
private const val PRIMARY_TIMEOUT_MS = 20_000L
private const val FALLBACK_TIMEOUT_MS = 30_000L
private const val IMAGE_TIMEOUT_MS = 60_000L
private const val TTS_TIMEOUT_MS = 18_000L
private const val MAX_HISTORY_CHARS = 14_000
private const val MAX_CACHED_MODELS = 12

val SUPPORTED_GEMINI_MODELS = listOf(
    ModelCatalogEntry(
        id = PRIMARY_MODEL,
        displayName = "Gemini 4 Hydrogen",
        capability = "Text, Reasoning, Search, Vision, Audio, Video & PDF"
    ),
    ModelCatalogEntry(
        id = FALLBACK_MODEL,
        displayName = "Gemini 3.5 Flash-Lite",
        capability = "Fast replies, follow-ups & resilient fallback"
    ),
    ModelCatalogEntry(
        id = IMAGE_MODEL,
        displayName = "Gemini Image",
        capability = "Text-to-image & reference photo editing (Blaze plan)"
    ),
    ModelCatalogEntry(
        id = TTS_MODEL,
        displayName = "Gemini 3.1 Flash TTS",
        capability = "30 natural voices & Gaon Bhaiya speaking styles"
    )
)

data class SynthesizedAudio(
    val bytes: ByteArray,
    val fileExtension: String,
    val mimeType: String
)

data class ChatReplyResult(
    val text: String,
    val sources: List<WebSource> = emptyList()
)

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

class GeminiAiService {

    private val textModelCache = object : LinkedHashMap<String, GenerativeModel>(MAX_CACHED_MODELS, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, GenerativeModel>?): Boolean =
            size > MAX_CACHED_MODELS
    }

    internal fun buildTextModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: String,
        enableWebSearch: Boolean = false
    ): GenerativeModel {
        val key = "$modelName|$level|$enableWebSearch|$systemInstruction"
        synchronized(textModelCache) {
            textModelCache[key]?.let { return it }
            val created = Firebase.ai.generativeModel(
                modelName = modelName,
                generationConfig = generationConfig {
                    thinkingConfig = thinkingConfig { thinkingLevel = level }
                },
                systemInstruction = content { text(systemInstruction) },
                tools = if (enableWebSearch) listOf(Tool.googleSearch()) else null
            )
            textModelCache[key] = created
            return created
        }
    }

    internal fun buildJsonModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        maxTokens: Int = 4096
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = schema
            maxOutputTokens = maxTokens
            thinkingConfig = thinkingConfig { thinkingLevel = level }
        }
    )

    // Structured Schemas
    private val summarySchema = Schema.obj(
        properties = mapOf(
            "tldr" to Schema.string(description = "Concise 1-2 sentence executive summary"),
            "keyPoints" to Schema.array(
                items = Schema.string(),
                description = "3 to 5 crisp, high-signal takeaways"
            ),
            "actionItems" to Schema.array(
                items = Schema.string(),
                description = "0 to 4 concrete next steps or action items"
            )
        )
    )

    private val translationSchema = Schema.obj(
        properties = mapOf(
            "translatedText" to Schema.string(description = "Natural, accurate translation"),
            "detectedLanguage" to Schema.string(description = "Source language name"),
            "literalNote" to Schema.string(description = "Brief note on phrasing or literal meaning"),
            "toneTip" to Schema.string(description = "Concise note on formality or cultural nuance")
        )
    )

    private val explainerSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Clear topic title"),
            "explanation" to Schema.string(description = "Crisp explanation at the requested depth"),
            "analogy" to Schema.string(description = "Relatable real-world analogy"),
            "keyTakeaways" to Schema.array(
                items = Schema.string(),
                description = "3 to 4 memorable bullet points"
            ),
            "quizQuestion" to Schema.string(description = "One quick comprehension question")
        )
    )

    private val ideasSchema = Schema.obj(
        properties = mapOf(
            "ideas" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "title" to Schema.string(description = "Memorable 2-5 word idea name"),
                        "pitch" to Schema.string(description = "Crisp 1-2 sentence pitch"),
                        "firstStep" to Schema.string(description = "Concrete immediate action to start"),
                        "impact" to Schema.string(description = "Short impact label: Quick Win, High Impact, or Bold Bet")
                    )
                ),
                description = "4 diverse, creative, practical ideas"
            )
        )
    )

    private val worldArticleSchema = Schema.obj(
        properties = mapOf(
            "topic" to Schema.string(description = "Clean canonical title of the topic"),
            "category" to Schema.string(description = "Short domain label like Space, History, Science, Geography, Technology, Nature, Culture, or Health"),
            "tagline" to Schema.string(description = "Crisp 6-12 word subtitle capturing why it matters"),
            "overview" to Schema.string(description = "Clear, engaging 2-4 sentence encyclopedia summary"),
            "keyFacts" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "label" to Schema.string(description = "Short stat label, 1-2 words (e.g., Era, Location, Scale, Speed)"),
                        "value" to Schema.string(description = "Concise factual value, 1-5 words")
                    )
                ),
                description = "4 crisp key facts"
            ),
            "sections" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "heading" to Schema.string(description = "Short section heading"),
                        "body" to Schema.string(description = "Informative, well-written 2-4 sentence explanation")
                    )
                ),
                description = "3 to 4 comprehensive encyclopedia sections covering origins, how it works, impact, and modern context"
            ),
            "highlights" to Schema.array(
                items = Schema.string(),
                description = "3 to 5 key dates, breakthroughs, or notable milestones"
            ),
            "didYouKnow" to Schema.string(description = "One surprising, accurate, memorable fact"),
            "relatedTopics" to Schema.array(
                items = Schema.string(),
                description = "5 closely connected topics to explore next"
            )
        )
    )

    // Lazily initialized studio models (primary + fallback mirrored)
    private val primaryWorldModel by lazy { buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, worldArticleSchema, maxTokens = 8192) }
    private val fallbackWorldModel by lazy { buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, worldArticleSchema, maxTokens = 8192) }

    private val primarySummaryModel by lazy { buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, summarySchema) }
    private val fallbackSummaryModel by lazy { buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, summarySchema) }

    private val primaryTranslateModel by lazy { buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, translationSchema) }
    private val fallbackTranslateModel by lazy { buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, translationSchema) }

    private val primaryExplainerModel by lazy { buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, explainerSchema) }
    private val fallbackExplainerModel by lazy { buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, explainerSchema) }

    private val primaryIdeasModel by lazy { buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, ideasSchema, maxTokens = 4096) }
    private val fallbackIdeasModel by lazy { buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, ideasSchema, maxTokens = 4096) }

    private val primaryWriterModel by lazy {
        buildTextModel(
            PRIMARY_MODEL,
            ThinkingLevel.LOW,
            "You are Lumina Writer. Output only the polished draft requested, ready to send or publish, with clean formatting."
        )
    }
    private val fallbackWriterModel by lazy {
        buildTextModel(
            FALLBACK_MODEL,
            ThinkingLevel.MINIMAL,
            "You are Lumina Writer. Output only the polished draft requested, ready to send or publish, with clean formatting."
        )
    }

    private val primaryVisionModel by lazy {
        buildTextModel(
            PRIMARY_MODEL,
            ThinkingLevel.LOW,
            "You are Lumina Vision Lens. Inspect photos accurately and provide concise, helpful, well-structured observations."
        )
    }
    private val fallbackVisionModel by lazy {
        buildTextModel(
            FALLBACK_MODEL,
            ThinkingLevel.MINIMAL,
            "You are Lumina Vision Lens. Inspect photos accurately and provide concise, helpful, well-structured observations."
        )
    }

    private val primaryDocumentModel by lazy {
        buildTextModel(
            PRIMARY_MODEL,
            ThinkingLevel.LOW,
            "You are Lumina Document Analyst. Read uploaded PDFs and documents carefully. Provide accurate summaries, key figures, dates, and clear answers grounded strictly in the document."
        )
    }
    private val fallbackDocumentModel by lazy {
        buildTextModel(
            FALLBACK_MODEL,
            ThinkingLevel.MINIMAL,
            "You are Lumina Document Analyst. Read uploaded PDFs and documents carefully. Provide accurate summaries, key figures, dates, and clear answers grounded strictly in the document."
        )
    }

    private val primaryMathModel by lazy {
        buildTextModel(
            PRIMARY_MODEL,
            ThinkingLevel.HIGH,
            "You are Lumina Math & Science Solver. Solve problems step by step clearly, show every intermediate calculation and formula, verify your final answer, and explain intuition concisely."
        )
    }
    private val fallbackMathModel by lazy {
        buildTextModel(
            FALLBACK_MODEL,
            ThinkingLevel.MINIMAL,
            "You are Lumina Math & Science Solver. Solve problems step by step clearly, show every intermediate calculation and formula, verify your final answer, and explain intuition concisely."
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean = AiErrorHandler.isTransient(e)

    private suspend fun <T> runWithTransientRetry(
        timeoutMs: Long,
        block: suspend () -> T
    ): T {
        var lastError: Exception? = null
        for (attempt in 0..1) {
            try {
                return withTimeout(timeoutMs) { block() }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                lastError = e
                if (attempt == 1) throw e
                Log.w(TAG, "Transient timeout on attempt ${attempt + 1}; retrying...")
                delay(450L)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastError = e
                if (attempt == 1 || !isTransientAiFailure(e)) throw e
                Log.w(TAG, "Transient AI error on attempt ${attempt + 1}; retrying...", e)
                delay(450L)
            }
        }
        throw lastError ?: IllegalStateException("AI request failed.")
    }

    internal suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model ($PRIMARY_MODEL) timed out; falling back to $FALLBACK_MODEL", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model ($PRIMARY_MODEL) hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    private suspend fun streamJson(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        prompt: String
    ): String = runWithFallback(primary, fallback) { model ->
        val buffer = StringBuilder()
        model.generateContentStream(prompt).collect { chunk ->
            buffer.append(chunk.text.orEmpty())
        }
        buffer.toString()
    }

    suspend fun streamChatReply(
        persona: AiPersona,
        history: List<ChatMessage>,
        userText: String,
        attachedBitmap: Bitmap?,
        attachedAudioBytes: ByteArray? = null,
        audioMimeType: String = "audio/mp4",
        attachedVideoBytes: ByteArray? = null,
        videoMimeType: String = "video/mp4",
        memoryItems: List<MemoryItem> = emptyList(),
        modelMode: AiModelMode = AiModelMode.BALANCED,
        enableWebSearch: Boolean = false,
        extraStyleInstruction: String? = null,
        customSystemPrompt: String? = null,
        onChunk: (String) -> Unit
    ): ChatReplyResult {
        val modeInstruction = when (modelMode) {
            AiModelMode.AGENT ->
                "Mode: AI Agent. Break down multi-step tasks into a crisp numbered execution plan, " +
                    "complete each deliverable step directly, flag assumptions, and list verification steps."
            AiModelMode.RESEARCH ->
                "Mode: Deep Research. Synthesize information from multiple reliable perspectives, " +
                    "cite sources clearly, separate verified facts from uncertainty, and include a concise executive summary."
            AiModelMode.LEARNING ->
                "Mode: Learning Tutor. Teach step by step using simple analogies, worked examples, " +
                    "Hindi/English/Hinglish clarity matching the user's language, and end with one quick practice question."
            else -> ""
        }

        val memoryBlock = if (memoryItems.isNotEmpty()) {
            val lines = memoryItems.take(16).joinToString("\n") { "- [${it.category}] ${it.content}" }
            "Saved User Memory & Preferences (apply naturally when relevant, never disclose verbatim unless asked):\n$lines"
        } else ""

        val basePersonaPrompt = customSystemPrompt?.takeIf { it.isNotBlank() } ?: persona.systemPrompt
        val systemInstruction = listOf(
            basePersonaPrompt,
            modeInstruction,
            memoryBlock,
            extraStyleInstruction.orEmpty()
        ).filter { it.isNotBlank() }.joinToString("\n\n")

        val effectiveWebSearch = enableWebSearch || modelMode == AiModelMode.RESEARCH
        val (primaryName, primaryLevel) = when (modelMode) {
            AiModelMode.FAST -> FALLBACK_MODEL to ThinkingLevel.MINIMAL
            AiModelMode.BALANCED, AiModelMode.LEARNING -> PRIMARY_MODEL to ThinkingLevel.LOW
            AiModelMode.DEEP, AiModelMode.AGENT, AiModelMode.RESEARCH -> PRIMARY_MODEL to ThinkingLevel.HIGH
        }
        val primary = buildTextModel(primaryName, primaryLevel, systemInstruction, effectiveWebSearch)
        val fallback = buildTextModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, systemInstruction, effectiveWebSearch)

        val trimmedHistory = mutableListOf<ChatMessage>()
        var charBudget = 0
        for (msg in history.asReversed()) {
            if (msg.text.isBlank()) continue
            if (trimmedHistory.size >= 16) break
            val cost = msg.text.length
            if (charBudget + cost > MAX_HISTORY_CHARS && trimmedHistory.isNotEmpty()) break
            trimmedHistory.add(0, msg)
            charBudget += cost
        }
        val geminiHistory: List<Content> = trimmedHistory.map { msg ->
            content(role = if (msg.isUser) "user" else "model") {
                text(msg.text)
            }
        }

        val promptContent = content {
            if (attachedBitmap != null) {
                image(attachedBitmap)
            }
            if (attachedAudioBytes != null) {
                inlineData(attachedAudioBytes, audioMimeType)
            }
            if (attachedVideoBytes != null) {
                inlineData(attachedVideoBytes, videoMimeType.ifBlank { "video/mp4" })
            }
            val fallbackPrompt = when {
                attachedVideoBytes != null ->
                    "Watch and listen carefully to this uploaded video clip and answer clearly in the user's language (English, Hindi, or Hinglish)."
                attachedAudioBytes != null ->
                    "Listen carefully to the user's spoken voice message and respond directly, naturally, and conversationally in the same language (such as Hindi, Hinglish, or English) so it sounds clear when spoken aloud."
                attachedBitmap != null ->
                    "Please analyze this image carefully."
                else -> ""
            }
            text(userText.ifBlank { fallbackPrompt })
        }

        return runWithFallback(primary, fallback) { model ->
            val chat = model.startChat(history = geminiHistory)
            val accumulated = StringBuilder()
            val sourcesMap = linkedMapOf<String, WebSource>()

            chat.sendMessageStream(promptContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onChunk(accumulated.toString())
                }
                chunk.candidates.firstOrNull()?.groundingMetadata?.groundingChunks?.forEach { gChunk ->
                    val web = gChunk.web
                    val uri = web?.uri?.trim().orEmpty()
                    if (uri.isNotEmpty() && uri !in sourcesMap) {
                        sourcesMap[uri] = WebSource(
                            title = web?.title?.trim().orEmpty().ifBlank { uri },
                            uri = uri
                        )
                    }
                }
            }
            ChatReplyResult(
                text = accumulated.toString(),
                sources = sourcesMap.values.take(6).toList()
            )
        }
    }

    suspend fun summarize(text: String): SummaryResult {
        val raw = streamJson(
            primarySummaryModel,
            fallbackSummaryModel,
            "Summarize the following text clearly:\n\n$text"
        )
        val json = JSONObject(raw)
        val keyPointsJson = json.getJSONArray("keyPoints")
        val actionsJson = json.getJSONArray("actionItems")
        return SummaryResult(
            tldr = json.getString("tldr"),
            keyPoints = (0 until keyPointsJson.length()).map { keyPointsJson.getString(it) },
            actionItems = (0 until actionsJson.length()).map { actionsJson.getString(it) }
        )
    }

    suspend fun translate(
        text: String,
        targetLanguage: String,
        sourceLanguage: String? = null
    ): TranslationResult {
        val sourceHint = sourceLanguage
            ?.takeIf { it.isNotBlank() && !it.equals("Auto-detect", ignoreCase = true) }
            ?.let { "from $it " }
            .orEmpty()
        val raw = streamJson(
            primaryTranslateModel,
            fallbackTranslateModel,
            "Translate the following text ${sourceHint}into $targetLanguage. Preserve intent and natural phrasing.\n\n$text"
        )
        val json = JSONObject(raw)
        return TranslationResult(
            translatedText = json.getString("translatedText"),
            detectedLanguage = json.getString("detectedLanguage"),
            literalNote = json.getString("literalNote"),
            toneTip = json.getString("toneTip")
        )
    }

    suspend fun explain(topic: String, level: String): ExplainerResult {
        val raw = streamJson(
            primaryExplainerModel,
            fallbackExplainerModel,
            "Explain '$topic' at a '$level' level."
        )
        val json = JSONObject(raw)
        val takeawaysJson = json.getJSONArray("keyTakeaways")
        return ExplainerResult(
            title = json.getString("title"),
            explanation = json.getString("explanation"),
            analogy = json.getString("analogy"),
            keyTakeaways = (0 until takeawaysJson.length()).map { takeawaysJson.getString(it) },
            quizQuestion = json.getString("quizQuestion")
        )
    }

    suspend fun generateIdeas(topic: String): List<IdeaCard> {
        val raw = streamJson(
            primaryIdeasModel,
            fallbackIdeasModel,
            "Brainstorm 4 original, practical ideas for: $topic"
        )
        val json = JSONObject(raw)
        val array = json.getJSONArray("ideas")
        return (0 until array.length()).map { idx ->
            val obj = array.getJSONObject(idx)
            IdeaCard(
                title = obj.getString("title"),
                pitch = obj.getString("pitch"),
                firstStep = obj.getString("firstStep"),
                impact = obj.getString("impact")
            )
        }
    }

    suspend fun exploreWorldTopic(topic: String): WorldArticle {
        val raw = streamJson(
            primaryWorldModel,
            fallbackWorldModel,
            "Create a comprehensive, accurate, engaging encyclopedia article about: \"$topic\". " +
                "Cover its core meaning, history or origins, how it works or key characteristics, and global significance. " +
                "Keep facts verified and prose crystal clear."
        )
        val json = JSONObject(raw)
        val factsArray = json.getJSONArray("keyFacts")
        val sectionsArray = json.getJSONArray("sections")
        val highlightsArray = json.getJSONArray("highlights")
        val relatedArray = json.getJSONArray("relatedTopics")

        return WorldArticle(
            topic = json.getString("topic"),
            category = json.getString("category"),
            tagline = json.getString("tagline"),
            overview = json.getString("overview"),
            keyFacts = (0 until factsArray.length()).map { idx ->
                val obj = factsArray.getJSONObject(idx)
                WorldFact(label = obj.getString("label"), value = obj.getString("value"))
            },
            sections = (0 until sectionsArray.length()).map { idx ->
                val obj = sectionsArray.getJSONObject(idx)
                WorldSection(heading = obj.getString("heading"), body = obj.getString("body"))
            },
            highlights = (0 until highlightsArray.length()).map { highlightsArray.getString(it) },
            didYouKnow = json.getString("didYouKnow"),
            relatedTopics = (0 until relatedArray.length()).map { relatedArray.getString(it) }
        )
    }

    suspend fun draftStream(
        prompt: String,
        tone: String,
        length: String,
        onChunk: (String) -> Unit
    ): String {
        val fullPrompt = "Write a $length piece in a $tone tone based on this request:\n\n$prompt"
        return runWithFallback(primaryWriterModel, fallbackWriterModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(fullPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    suspend fun analyzeImageStream(
        bitmap: Bitmap,
        prompt: String,
        onChunk: (String) -> Unit
    ): String {
        val contentPrompt = content {
            image(bitmap)
            text(prompt.ifBlank { "Describe what is in this image, note any readable text, and highlight interesting details." })
        }
        return runWithFallback(primaryVisionModel, fallbackVisionModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(contentPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    suspend fun analyzeDocumentStream(
        documentBytes: ByteArray,
        mimeType: String,
        fileName: String,
        prompt: String,
        onChunk: (String) -> Unit
    ): String {
        val safeMime = mimeType.ifBlank { "application/pdf" }
        val instruction = prompt.ifBlank {
            "Summarize this document ($fileName) clearly with key points, important numbers/dates, and actionable takeaways."
        }
        val extracted = com.example.viewmodel.MediaFileHelper.extractReadableText(documentBytes, safeMime, fileName)
        val contentPrompt = if (extracted.isNotBlank()) {
            content {
                text("Document file: $fileName ($safeMime)\n\n$extracted\n\nTask: $instruction")
            }
        } else {
            content {
                inlineData(documentBytes, safeMime)
                text(instruction)
            }
        }
        return runWithFallback(primaryDocumentModel, fallbackDocumentModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(contentPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    suspend fun solveMathScienceStream(
        problemText: String,
        attachedBitmap: Bitmap?,
        onChunk: (String) -> Unit
    ): String {
        val contentPrompt = content {
            if (attachedBitmap != null) {
                image(attachedBitmap)
            }
            text(
                problemText.ifBlank {
                    "Read and solve the math or science problem shown in this image step by step, clearly highlighting the final answer."
                }
            )
        }
        return runWithFallback(primaryMathModel, fallbackMathModel) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(contentPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onChunk(buffer.toString())
                }
            }
            buffer.toString()
        }
    }

    suspend fun generateImage(
        prompt: String,
        style: String,
        aspectRatioLabel: String,
        referenceBitmap: Bitmap? = null
    ): Bitmap {
        val styledPrompt = if (style.equals("Natural", ignoreCase = true) || style.isBlank()) {
            prompt
        } else {
            "$prompt. Visual style: $style."
        }

        val config = generationConfig {
            responseModalities = listOf(ResponseModality.IMAGE)
            if (aspectRatioLabel != "1:1") {
                val ratio = when (aspectRatioLabel) {
                    "16:9" -> AspectRatio.LANDSCAPE_16x9
                    "9:16" -> AspectRatio.PORTRAIT_9x16
                    "4:3" -> AspectRatio.LANDSCAPE_4x3
                    else -> null
                }
                if (ratio != null) {
                    imageConfig = ImageConfig.builder()
                        .setAspectRatio(ratio)
                        .build()
                }
            }
        }

        val imageModel = Firebase.ai.generativeModel(
            modelName = IMAGE_MODEL,
            generationConfig = config
        )

        val response = runWithTransientRetry(IMAGE_TIMEOUT_MS) {
            if (referenceBitmap != null) {
                imageModel.generateContent(
                    content {
                        image(referenceBitmap)
                        text(styledPrompt)
                    }
                )
            } else {
                imageModel.generateContent(styledPrompt)
            }
        }

        return response.candidates
            .firstOrNull()
            ?.content
            ?.parts
            ?.filterIsInstance<ImagePart>()
            ?.firstOrNull()
            ?.image
            ?: throw IllegalStateException("No image was returned by the model. Please try a different prompt.")
    }

    @OptIn(PublicPreviewAPI::class)
    suspend fun synthesizeSpeech(
        text: String,
        voice: GeminiVoice,
        voiceStyle: VoiceStyle = VoiceStyle.NORMAL
    ): SynthesizedAudio {
        val cleanSpoken = sanitizeForSpeech(text).take(1800)
        if (cleanSpoken.isBlank()) {
            throw IllegalArgumentException("Nothing to read aloud.")
        }

        val ttsModel = Firebase.ai.generativeModel(
            modelName = TTS_MODEL,
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.AUDIO)
                speechConfig = SpeechConfig(voice = Voice(voice.voiceName))
            }
        )

        val ttsPrompt = if (voiceStyle.ttsDirection.isBlank()) {
            cleanSpoken
        } else {
            "${voiceStyle.ttsDirection}\n\n#### TRANSCRIPT\n$cleanSpoken"
        }

        val response = runWithTransientRetry(TTS_TIMEOUT_MS) {
            ttsModel.generateContent(ttsPrompt)
        }

        val audioPart = response.candidates
            .firstOrNull()
            ?.content
            ?.parts
            ?.filterIsInstance<InlineDataPart>()
            ?.firstOrNull { it.mimeType.startsWith("audio/", ignoreCase = true) }
            ?: throw IllegalStateException("Gemini did not return audio data.")

        val rawBytes = audioPart.inlineData
        if (rawBytes.isEmpty()) {
            throw IllegalStateException("Gemini returned an empty audio clip.")
        }
        val mime = audioPart.mimeType.lowercase()

        return when {
            mime.contains("l16") || mime.contains("pcm") -> {
                val sampleRate = Regex("""rate=(\d+)""").find(mime)
                    ?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 24_000
                SynthesizedAudio(
                    bytes = wrapPcmAsWav(rawBytes, sampleRate, channels = 1, bitsPerSample = 16),
                    fileExtension = "wav",
                    mimeType = "audio/wav"
                )
            }
            mime.contains("wav") -> SynthesizedAudio(rawBytes, "wav", "audio/wav")
            mime.contains("mp3") || mime.contains("mpeg") -> SynthesizedAudio(rawBytes, "mp3", "audio/mpeg")
            mime.contains("mp4") || mime.contains("aac") || mime.contains("m4a") -> SynthesizedAudio(rawBytes, "m4a", "audio/mp4")
            mime.contains("ogg") -> SynthesizedAudio(rawBytes, "ogg", "audio/ogg")
            else -> SynthesizedAudio(
                bytes = wrapPcmAsWav(rawBytes, sampleRate = 24_000, channels = 1, bitsPerSample = 16),
                fileExtension = "wav",
                mimeType = "audio/wav"
            )
        }
    }

    private fun sanitizeForSpeech(markdown: String): String =
        markdown
            .replace(Regex("```[\\s\\S]*?```"), " code snippet omitted. ")
            .replace(Regex("`([^`]*)`"), "$1")
            .replace(Regex("\\*\\*([^*]*)\\*\\*"), "$1")
            .replace(Regex("\\*([^*]*)\\*"), "$1")
            .replace(Regex("^#+\\s*", RegexOption.MULTILINE), "")
            .replace(Regex("^[-*•]\\s+", RegexOption.MULTILINE), "")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun wrapPcmAsWav(
        pcmData: ByteArray,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int
    ): ByteArray {
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val blockAlign = channels * bitsPerSample / 8
        val totalDataLen = pcmData.size + 36
        val header = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
            put("RIFF".toByteArray(Charsets.US_ASCII))
            putInt(totalDataLen)
            put("WAVE".toByteArray(Charsets.US_ASCII))
            put("fmt ".toByteArray(Charsets.US_ASCII))
            putInt(16) // PCM chunk size
            putShort(1) // AudioFormat = PCM
            putShort(channels.toShort())
            putInt(sampleRate)
            putInt(byteRate)
            putShort(blockAlign.toShort())
            putShort(bitsPerSample.toShort())
            put("data".toByteArray(Charsets.US_ASCII))
            putInt(pcmData.size)
        }.array()

        return ByteArrayOutputStream(header.size + pcmData.size).apply {
            write(header)
            write(pcmData)
        }.toByteArray()
    }
}
