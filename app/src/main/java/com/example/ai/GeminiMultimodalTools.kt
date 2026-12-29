package com.example.ai

import android.graphics.Bitmap
import com.example.model.BuilderProjectResult
import com.example.model.KnowledgeDoc
import com.example.model.MathSolutionResult
import com.example.model.MathStep
import com.example.model.ProjectFile
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import org.json.JSONArray
import org.json.JSONObject

private val followUpSchema = Schema.obj(
    properties = mapOf(
        "suggestions" to Schema.array(
            items = Schema.string(),
            description = "3 short, natural, actionable follow-up questions (max 8 words each) in the same language as the conversation."
        )
    )
)

private val mathCanvasSchema = Schema.obj(
    properties = mapOf(
        "problemTitle" to Schema.string(description = "Short title describing the math or science problem"),
        "method" to Schema.string(description = "Technique used, e.g., Quadratic Formula, Substitution, Newton's Second Law"),
        "steps" to Schema.array(
            items = Schema.obj(
                properties = mapOf(
                    "stepNumber" to Schema.integer(description = "1-based step index"),
                    "title" to Schema.string(description = "Concise step heading"),
                    "expression" to Schema.string(description = "Equation, substitution, or calculation for this step"),
                    "explanation" to Schema.string(description = "Clear 1-2 sentence explanation")
                )
            ),
            description = "Ordered step-by-step derivation"
        ),
        "finalAnswer" to Schema.string(description = "Exact, verified final answer"),
        "verification" to Schema.string(description = "Quick sanity check plugging back in or checking units"),
        "intuition" to Schema.string(description = "Brief conceptual intuition or tip to remember")
    )
)

private val builderProjectSchema = Schema.obj(
    properties = mapOf(
        "title" to Schema.string(description = "Project name"),
        "summary" to Schema.string(description = "1-2 sentence summary of what was built"),
        "files" to Schema.array(
            items = Schema.obj(
                properties = mapOf(
                    "path" to Schema.string(description = "Relative file path like index.html or app/src/main/java/MainScreen.kt"),
                    "language" to Schema.string(description = "Short language tag: html, css, js, kotlin, xml, gradle"),
                    "content" to Schema.string(description = "Complete, clean, working source code for this file")
                )
            ),
            description = "Generated project files"
        ),
        "setupNotes" to Schema.string(description = "Short instructions on running or customizing the generated code")
    )
)

suspend fun GeminiAiService.generateFollowUps(
    userPrompt: String,
    assistantReply: String
): List<String> = runCatching {
    val model = buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, followUpSchema, maxTokens = 512)
    val prompt = "User asked: ${userPrompt.take(400)}\nAssistant replied: ${assistantReply.take(700)}\n\n" +
        "Suggest 3 short, genuinely useful follow-up prompts the user might tap next."
    val buffer = StringBuilder()
    model.generateContentStream(prompt).collect { chunk ->
        buffer.append(chunk.text.orEmpty())
    }
    val json = JSONObject(buffer.toString())
    val arr = json.optJSONArray("suggestions") ?: JSONArray()
    (0 until arr.length())
        .map { arr.optString(it).trim() }
        .filter { it.isNotBlank() && it.length <= 68 }
        .take(3)
}.getOrDefault(emptyList())

suspend fun GeminiAiService.analyzeVideoStream(
    videoBytes: ByteArray,
    mimeType: String,
    prompt: String,
    onChunk: (String) -> Unit
): String {
    val safeMime = mimeType.ifBlank { "video/mp4" }
    val model = buildTextModel(
        PRIMARY_MODEL,
        ThinkingLevel.LOW,
        "You are Lumina Video Analyst. Carefully inspect the uploaded video's visual frames and audio track. " +
            "Describe what happens chronologically with clear timestamps when evident, note any spoken dialogue or visible text, and answer directly."
    )
    val fallback = buildTextModel(
        FALLBACK_MODEL,
        ThinkingLevel.MINIMAL,
        "You are Lumina Video Analyst. Carefully analyze the uploaded video clip and answer clearly."
    )
    val request = content {
        inlineData(videoBytes, safeMime)
        text(
            prompt.ifBlank {
                "Summarize this video clearly, list key scenes or events in order, and note any important speech or text shown."
            }
        )
    }
    return runWithFallback(model, fallback) { m ->
        val buffer = StringBuilder()
        m.generateContentStream(request).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
                onChunk(buffer.toString())
            }
        }
        buffer.toString()
    }
}

suspend fun GeminiAiService.analyzeScreenStream(
    screenshot: Bitmap,
    prompt: String,
    onChunk: (String) -> Unit
): String {
    val model = buildTextModel(
        PRIMARY_MODEL,
        ThinkingLevel.LOW,
        "You are Lumina Screen Assistant. Analyze screenshots clearly: identify the app/page, summarize visible text and UI elements, diagnose any error messages, and suggest concrete next steps."
    )
    val fallback = buildTextModel(
        FALLBACK_MODEL,
        ThinkingLevel.MINIMAL,
        "You are Lumina Screen Assistant. Explain what is shown on the screenshot clearly and suggest next steps."
    )
    val request = content {
        image(screenshot)
        text(
            prompt.ifBlank {
                "Explain everything important on this screen, highlight any errors or issues, and suggest what I should do next."
            }
        )
    }
    return runWithFallback(model, fallback) { m ->
        val buffer = StringBuilder()
        m.generateContentStream(request).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
                onChunk(buffer.toString())
            }
        }
        buffer.toString()
    }
}

suspend fun GeminiAiService.solveMathCanvas(
    problemText: String,
    attachedBitmap: Bitmap?
): MathSolutionResult {
    val primary = buildJsonModel(PRIMARY_MODEL, ThinkingLevel.HIGH, mathCanvasSchema, maxTokens = 8192)
    val fallback = buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, mathCanvasSchema, maxTokens = 8192)
    val request = content {
        if (attachedBitmap != null) {
            image(attachedBitmap)
        }
        text(
            "Solve this math or science problem step by step and verify your answer. " +
                problemText.ifBlank { "Read the equation or problem shown in the attached photo." }
        )
    }
    val raw = runWithFallback(primary, fallback) { model ->
        val buffer = StringBuilder()
        model.generateContentStream(request).collect { chunk ->
            buffer.append(chunk.text.orEmpty())
        }
        buffer.toString()
    }
    val json = JSONObject(raw)
    val stepsArr = json.optJSONArray("steps") ?: JSONArray()
    val steps = (0 until stepsArr.length()).mapNotNull { idx ->
        val obj = stepsArr.optJSONObject(idx) ?: return@mapNotNull null
        MathStep(
            stepNumber = obj.optInt("stepNumber", idx + 1),
            title = obj.optString("title").ifBlank { "Step ${idx + 1}" },
            expression = obj.optString("expression"),
            explanation = obj.optString("explanation")
        )
    }
    return MathSolutionResult(
        problemTitle = json.optString("problemTitle").ifBlank { "Solution" },
        method = json.optString("method").ifBlank { "Step-by-step derivation" },
        steps = steps,
        finalAnswer = json.optString("finalAnswer").ifBlank { "See derivation above" },
        verification = json.optString("verification"),
        intuition = json.optString("intuition")
    )
}

suspend fun GeminiAiService.buildWebsiteProject(
    prompt: String,
    styleOption: String
): BuilderProjectResult {
    val primary = buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, builderProjectSchema, maxTokens = 8192)
    val fallback = buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, builderProjectSchema, maxTokens = 8192)
    val instruction = "Build a complete, responsive, visually polished single-page website as one self-contained 'index.html' file " +
        "(with inline <style> CSS and minimal clean <script> JS — no external broken URLs or CDNs). " +
        "Visual style: $styleOption. Use semantic HTML5, responsive flexbox/grid, mobile-friendly typography, and strong contrast.\n\n" +
        "User prompt: $prompt"

    val raw = runWithFallback(primary, fallback) { model ->
        val buffer = StringBuilder()
        model.generateContentStream(instruction).collect { chunk ->
            buffer.append(chunk.text.orEmpty())
        }
        buffer.toString()
    }
    return parseBuilderProject(raw, projectType = "website")
}

suspend fun GeminiAiService.buildAndroidAppProject(
    prompt: String,
    architectureOption: String
): BuilderProjectResult {
    val primary = buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, builderProjectSchema, maxTokens = 8192)
    val fallback = buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, builderProjectSchema, maxTokens = 8192)
    val instruction = "Generate a clean, idiomatic Android Kotlin + Jetpack Compose + Material 3 mini project skeleton for this idea. " +
        "Architecture style: $architectureOption. Include 3 to 5 focused files (e.g., Models.kt, ViewModel.kt, MainScreen.kt, Theme.kt or Repository.kt). " +
        "Use real AndroidX/Compose APIs with no pseudocode placeholders.\n\n" +
        "App description: $prompt"

    val raw = runWithFallback(primary, fallback) { model ->
        val buffer = StringBuilder()
        model.generateContentStream(instruction).collect { chunk ->
            buffer.append(chunk.text.orEmpty())
        }
        buffer.toString()
    }
    return parseBuilderProject(raw, projectType = "android")
}

private fun parseBuilderProject(raw: String, projectType: String): BuilderProjectResult {
    val json = JSONObject(raw)
    val arr = json.optJSONArray("files") ?: JSONArray()
    val files = (0 until arr.length()).mapNotNull { idx ->
        val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
        val content = obj.optString("content")
        if (content.isBlank()) null else ProjectFile(
            path = obj.optString("path").ifBlank { if (projectType == "website") "index.html" else "File${idx + 1}.kt" },
            language = obj.optString("language").ifBlank { if (projectType == "website") "html" else "kotlin" },
            content = content
        )
    }
    if (files.isEmpty()) {
        throw IllegalStateException("No project files were returned. Please refine your prompt and retry.")
    }
    return BuilderProjectResult(
        title = json.optString("title").ifBlank { if (projectType == "website") "Generated Website" else "Android App Project" },
        summary = json.optString("summary"),
        projectType = projectType,
        files = files,
        setupNotes = json.optString("setupNotes")
    )
}

suspend fun GeminiAiService.queryKnowledgeBaseStream(
    docs: List<KnowledgeDoc>,
    query: String,
    inlinePdfBytes: ByteArray? = null,
    inlinePdfTitle: String? = null,
    inlinePdfs: List<Pair<String, ByteArray>> = emptyList(),
    onChunk: (String) -> Unit
): String {
    val primary = buildTextModel(
        PRIMARY_MODEL,
        ThinkingLevel.LOW,
        "You are Lumina Knowledge Base Analyst. Answer strictly using the provided documents. " +
            "Compare across multiple documents when relevant, always cite document titles (and page numbers if shown), and clearly state if the answer is not found."
    )
    val fallback = buildTextModel(
        FALLBACK_MODEL,
        ThinkingLevel.MINIMAL,
        "You are Lumina Knowledge Base Analyst. Answer concisely using only the provided document excerpts and cite document titles."
    )

    val contextualDocs = com.example.viewmodel.KnowledgeSearchEngine.buildMultiDocContext(
        docs = docs,
        query = query,
        maxTotalChars = 24_000
    )
    val textBundle = buildString {
        appendLine("Uploaded Knowledge Base Documents (${docs.size}):")
        contextualDocs.forEachIndexed { idx, (doc, excerpt) ->
            if (excerpt.isNotBlank()) {
                appendLine("\n### Document ${idx + 1}: ${doc.title} (${doc.mimeType})")
                appendLine(excerpt)
            } else {
                appendLine("\n### Document ${idx + 1}: ${doc.title} (${doc.mimeType}) — attached binary file")
            }
        }
        appendLine("\nUser Question: $query")
    }

    val pdfAttachments = buildList {
        if (inlinePdfs.isNotEmpty()) {
            addAll(inlinePdfs)
        } else if (inlinePdfBytes != null && inlinePdfBytes.isNotEmpty()) {
            add((inlinePdfTitle ?: "document.pdf") to inlinePdfBytes)
        }
    }

    val request = content {
        pdfAttachments.forEachIndexed { idx, (title, pdfBytes) ->
            if (pdfBytes.isNotEmpty()) {
                inlineData(pdfBytes, "application/pdf")
                text("Attached PDF ${idx + 1}: $title")
            }
        }
        text(textBundle)
    }
    return runWithFallback(primary, fallback) { m ->
        val buffer = StringBuilder()
        m.generateContentStream(request).collect { chunk ->
            val delta = chunk.text
            if (!delta.isNullOrEmpty()) {
                buffer.append(delta)
                onChunk(buffer.toString())
            }
        }
        buffer.toString()
    }
}

private val agentPlanSchema = Schema.obj(
    properties = mapOf(
        "summary" to Schema.string(description = "1-2 sentence overview of the execution plan"),
        "steps" to Schema.array(
            items = Schema.obj(
                properties = mapOf(
                    "stepNumber" to Schema.integer(description = "1-based step index"),
                    "title" to Schema.string(description = "Short action title (3-7 words)"),
                    "detail" to Schema.string(description = "What this step will produce or verify")
                )
            ),
            description = "3 to 5 clear ordered steps requiring user approval before execution"
        )
    )
)

private val generatedFileSchema = Schema.obj(
    properties = mapOf(
        "title" to Schema.string(description = "Document, presentation, or spreadsheet title"),
        "subtitle" to Schema.string(description = "Concise 1-line subtitle or executive summary"),
        "sections" to Schema.array(
            items = Schema.obj(
                properties = mapOf(
                    "heading" to Schema.string(description = "Section heading"),
                    "body" to Schema.string(description = "Detailed well-structured section content")
                )
            ),
            description = "3 to 5 structured sections"
        ),
        "tableHeaders" to Schema.array(
            items = Schema.string(),
            description = "Column headers for spreadsheet or data table"
        ),
        "tableRows" to Schema.array(
            items = Schema.array(items = Schema.string()),
            description = "Data rows matching tableHeaders"
        ),
        "slides" to Schema.array(
            items = Schema.obj(
                properties = mapOf(
                    "title" to Schema.string(description = "Slide title"),
                    "bullets" to Schema.array(items = Schema.string(), description = "3 to 5 crisp slide bullets"),
                    "speakerNote" to Schema.string(description = "Brief presenter note")
                )
            ),
            description = "4 to 6 presentation slides"
        )
    )
)

private val assistantPlannerSchema = Schema.obj(
    properties = mapOf(
        "tasks" to Schema.array(
            items = Schema.obj(
                properties = mapOf(
                    "title" to Schema.string(description = "Actionable task title (max 10 words)"),
                    "notes" to Schema.string(description = "Brief helpful tip or sub-steps"),
                    "dueLabel" to Schema.string(description = "Suggested timeframe e.g. Today, Tomorrow 9 AM, This Week"),
                    "priority" to Schema.string(description = "high, medium, or low")
                )
            ),
            description = "2 to 5 organized tasks and reminders"
        )
    )
)

suspend fun GeminiAiService.generateAgentPlan(goal: String): com.example.model.AgentPlanResult {
    val primary = buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, agentPlanSchema, maxTokens = 4096)
    val fallback = buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, agentPlanSchema, maxTokens = 4096)
    val prompt = "Create a concrete 3 to 5 step execution plan to accomplish this goal:\n\n$goal"
    val raw = runWithFallback(primary, fallback) { m ->
        val buffer = StringBuilder()
        m.generateContentStream(prompt).collect { chunk -> buffer.append(chunk.text.orEmpty()) }
        buffer.toString()
    }
    val json = JSONObject(raw)
    val arr = json.optJSONArray("steps") ?: JSONArray()
    val steps = (0 until arr.length()).mapNotNull { idx ->
        val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
        com.example.model.AgentPlanStep(
            stepNumber = obj.optInt("stepNumber", idx + 1),
            title = obj.optString("title").ifBlank { "Step ${idx + 1}" },
            detail = obj.optString("detail")
        )
    }
    if (steps.isEmpty()) throw IllegalStateException("Could not create an execution plan. Please refine your goal.")
    return com.example.model.AgentPlanResult(
        goal = goal,
        summary = json.optString("summary").ifBlank { "Approved step-by-step plan ready to execute." },
        steps = steps,
        awaitingApproval = true,
        isRunning = false
    )
}

suspend fun GeminiAiService.executeAgentStep(
    goal: String,
    step: com.example.model.AgentPlanStep,
    priorOutputs: String
): String {
    val primary = buildTextModel(
        PRIMARY_MODEL,
        ThinkingLevel.LOW,
        "You are Lumina Autonomous Agent executing one approved step at a time. Produce concrete, actionable output for the current step without repeating earlier steps."
    )
    val fallback = buildTextModel(
        FALLBACK_MODEL,
        ThinkingLevel.MINIMAL,
        "You are Lumina Agent executing one approved step clearly and concisely."
    )
    val prompt = buildString {
        appendLine("Overall Goal: $goal")
        if (priorOutputs.isNotBlank()) {
            appendLine("\nCompleted Steps Context:\n${priorOutputs.take(4000)}")
        }
        appendLine("\nExecute Step ${step.stepNumber}: ${step.title}")
        appendLine("Instructions: ${step.detail}")
    }
    return runWithFallback(primary, fallback) { m ->
        val buffer = StringBuilder()
        m.generateContentStream(prompt).collect { chunk ->
            buffer.append(chunk.text.orEmpty())
        }
        buffer.toString().trim()
    }
}

suspend fun GeminiAiService.synthesizeAgentDeliverable(
    goal: String,
    stepOutputs: String
): String {
    val primary = buildTextModel(
        PRIMARY_MODEL,
        ThinkingLevel.LOW,
        "Synthesize the completed agent steps into a polished final deliverable with clear headings and next actions."
    )
    val fallback = buildTextModel(
        FALLBACK_MODEL,
        ThinkingLevel.MINIMAL,
        "Summarize the completed agent work into a clean final deliverable."
    )
    val prompt = "Goal: $goal\n\nStep Results:\n${stepOutputs.take(8000)}\n\nWrite a crisp final deliverable combining all results."
    return runWithFallback(primary, fallback) { m ->
        val buffer = StringBuilder()
        m.generateContentStream(prompt).collect { chunk -> buffer.append(chunk.text.orEmpty()) }
        buffer.toString().trim()
    }
}

suspend fun GeminiAiService.generateCanvasDraft(
    prompt: String,
    mode: com.example.model.CanvasMode
): Pair<String, String> {
    val modeHint = when (mode) {
        com.example.model.CanvasMode.DOCUMENT -> "Write a clean, well-structured Markdown document ready for editing."
        com.example.model.CanvasMode.CODE -> "Write clean, idiomatic, runnable source code with brief helpful comments. Return plain code or clean Markdown."
        com.example.model.CanvasMode.IDEAS -> "Organize clear brainstorm sections with headings, pros/cons, and immediate next steps."
    }
    val primary = buildTextModel(PRIMARY_MODEL, ThinkingLevel.LOW, "You are Lumina Canvas Co-Editor. $modeHint")
    val fallback = buildTextModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, "You are Lumina Canvas Co-Editor. $modeHint")
    val content = runWithFallback(primary, fallback) { m ->
        val buffer = StringBuilder()
        m.generateContentStream(prompt).collect { chunk -> buffer.append(chunk.text.orEmpty()) }
        buffer.toString().trim()
    }
    val title = prompt.lines().firstOrNull()?.take(48)?.ifBlank { "Untitled ${mode.label}" } ?: "Untitled ${mode.label}"
    return title to content
}

suspend fun GeminiAiService.transformCanvasContent(
    currentContent: String,
    instruction: String,
    mode: com.example.model.CanvasMode
): String {
    val primary = buildTextModel(
        PRIMARY_MODEL,
        ThinkingLevel.LOW,
        "You are editing a ${mode.label} inside Lumina Canvas. Output ONLY the updated ${mode.label} text cleanly—no preamble or meta commentary."
    )
    val fallback = buildTextModel(
        FALLBACK_MODEL,
        ThinkingLevel.MINIMAL,
        "Apply the requested edit and return ONLY the updated ${mode.label} content."
    )
    val prompt = "Requested edit: $instruction\n\nCurrent ${mode.label}:\n$currentContent"
    return runWithFallback(primary, fallback) { m ->
        val buffer = StringBuilder()
        m.generateContentStream(prompt).collect { chunk -> buffer.append(chunk.text.orEmpty()) }
        buffer.toString().trim()
    }
}

suspend fun GeminiAiService.generateStructuredFileContent(
    topic: String,
    format: com.example.model.GeneratedFileFormat
): com.example.model.GeneratedDocContent {
    val primary = buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, generatedFileSchema, maxTokens = 8192)
    val fallback = buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, generatedFileSchema, maxTokens = 8192)
    val formatGuidance = when (format) {
        com.example.model.GeneratedFileFormat.PDF,
        com.example.model.GeneratedFileFormat.DOCX ->
            "Focus on comprehensive, structured sections with clear headings, paragraphs, and an optional summary table."
        com.example.model.GeneratedFileFormat.PPTX ->
            "Focus on 5 to 6 engaging presentation slides with crisp bullet points and speaker notes."
        com.example.model.GeneratedFileFormat.XLSX ->
            "Focus on realistic, clean tabular data in tableHeaders and tableRows (at least 6 rows) plus concise summary sections."
    }
    val prompt = "Generate rich structured content for a ${format.label} on:\n$topic\n\n$formatGuidance"
    val raw = runWithFallback(primary, fallback) { m ->
        val buffer = StringBuilder()
        m.generateContentStream(prompt).collect { chunk -> buffer.append(chunk.text.orEmpty()) }
        buffer.toString()
    }
    val json = JSONObject(raw)
    val sectionsArr = json.optJSONArray("sections") ?: JSONArray()
    val sections = (0 until sectionsArr.length()).mapNotNull { i ->
        val o = sectionsArr.optJSONObject(i) ?: return@mapNotNull null
        com.example.model.WorldSection(
            heading = o.optString("heading").ifBlank { "Section ${i + 1}" },
            body = o.optString("body")
        )
    }
    val headersArr = json.optJSONArray("tableHeaders") ?: JSONArray()
    val headers = (0 until headersArr.length()).map { headersArr.optString(it) }.filter { it.isNotBlank() }
    val rowsArr = json.optJSONArray("tableRows") ?: JSONArray()
    val rows = (0 until rowsArr.length()).mapNotNull { r ->
        val row = rowsArr.optJSONArray(r) ?: return@mapNotNull null
        (0 until row.length()).map { c -> row.optString(c) }
    }
    val slidesArr = json.optJSONArray("slides") ?: JSONArray()
    val slides = (0 until slidesArr.length()).mapNotNull { s ->
        val o = slidesArr.optJSONObject(s) ?: return@mapNotNull null
        val bArr = o.optJSONArray("bullets") ?: JSONArray()
        val bullets = (0 until bArr.length()).map { bArr.optString(it) }.filter { it.isNotBlank() }
        com.example.model.GeneratedSlide(
            title = o.optString("title").ifBlank { "Slide ${s + 1}" },
            bullets = bullets,
            speakerNote = o.optString("speakerNote")
        )
    }
    return com.example.model.GeneratedDocContent(
        title = json.optString("title").ifBlank { topic.take(48).ifBlank { "Lumina Document" } },
        subtitle = json.optString("subtitle"),
        sections = sections,
        tableHeaders = headers,
        tableRows = rows,
        slides = slides
    )
}

data class PlannedTaskDraft(
    val title: String,
    val notes: String,
    val dueLabel: String,
    val priorityId: String
)

suspend fun GeminiAiService.planAssistantTasks(goalInput: String): List<PlannedTaskDraft> {
    val primary = buildJsonModel(PRIMARY_MODEL, ThinkingLevel.LOW, assistantPlannerSchema, maxTokens = 4096)
    val fallback = buildJsonModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, assistantPlannerSchema, maxTokens = 4096)
    val prompt = "Turn this goal or reminder request into a practical organized checklist of 2 to 5 actionable tasks:\n\n$goalInput"
    val raw = runWithFallback(primary, fallback) { m ->
        val buffer = StringBuilder()
        m.generateContentStream(prompt).collect { chunk -> buffer.append(chunk.text.orEmpty()) }
        buffer.toString()
    }
    val json = JSONObject(raw)
    val arr = json.optJSONArray("tasks") ?: JSONArray()
    return (0 until arr.length()).mapNotNull { idx ->
        val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
        val title = obj.optString("title").trim()
        if (title.isBlank()) null else PlannedTaskDraft(
            title = title,
            notes = obj.optString("notes").trim(),
            dueLabel = obj.optString("dueLabel").ifBlank { "Today" },
            priorityId = obj.optString("priority").ifBlank { "medium" }
        )
    }
}

