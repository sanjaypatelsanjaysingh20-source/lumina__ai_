package com.example.data

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.model.ChatMessage
import com.example.model.ChatSession
import com.example.model.ExportArtifact
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ExportFormat(val extension: String, val mimeType: String, val label: String) {
    MARKDOWN("md", "text/markdown", "Markdown (.md)"),
    JSON("json", "application/json", "JSON (.json)"),
    TEXT("txt", "text/plain", "Plain Text (.txt)"),
    HTML("html", "text/html", "Website HTML (.html)")
}

object ConversationExporter {

    private fun formatIsoTimestamp(millis: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
        return sdf.format(Date(millis))
    }

    fun formatSingleSession(
        session: ChatSession,
        messages: List<ChatMessage>,
        format: ExportFormat
    ): String = formatMultipleSessions(listOf(session to messages), format)

    fun formatMultipleSessions(
        sessionsWithMessages: List<Pair<ChatSession, List<ChatMessage>>>,
        format: ExportFormat
    ): String = when (format) {
        ExportFormat.MARKDOWN -> buildMarkdown(sessionsWithMessages)
        ExportFormat.TEXT -> buildPlainText(sessionsWithMessages)
        ExportFormat.JSON -> buildJson(sessionsWithMessages)
        ExportFormat.HTML -> buildHtmlDocument(sessionsWithMessages)
    }

    private fun buildMarkdown(items: List<Pair<ChatSession, List<ChatMessage>>>): String = buildString {
        appendLine("# Lumina AI Conversation Export")
        appendLine()
        appendLine("_Exported: ${formatIsoTimestamp(System.currentTimeMillis())} · ${items.size} conversation(s)_")
        appendLine()
        items.forEachIndexed { idx, (session, messages) ->
            if (idx > 0) appendLine("\n---\n")
            appendLine("## ${session.title}")
            appendLine("Persona: `${session.personaId}` · Messages: ${messages.size}")
            appendLine()
            messages.forEach { msg ->
                val speaker = if (msg.isUser) "**You**" else "**Lumina AI**"
                appendLine("$speaker _(${formatIsoTimestamp(msg.createdAt)})_")
                if (msg.text.isNotBlank()) {
                    appendLine()
                    appendLine(msg.text.trim())
                }
                if (msg.imagePath != null) appendLine("\n_[Photo attached locally]_")
                if (msg.audioPath != null) appendLine("\n_[Voice note: ${msg.audioDurationSec}s]_")
                if (msg.videoPath != null) appendLine("\n_[Video clip attached locally]_")
                if (msg.feedback != 0) {
                    appendLine("\n_Feedback: ${if (msg.feedback > 0) "Helpful" else "Not helpful"}_")
                }
                if (msg.sources.isNotEmpty()) {
                    appendLine()
                    appendLine("Sources:")
                    msg.sources.forEach { src ->
                        appendLine("- [${src.title}](${src.uri})")
                    }
                }
                appendLine()
            }
        }
    }.trimEnd() + "\n"

    private fun buildPlainText(items: List<Pair<ChatSession, List<ChatMessage>>>): String = buildString {
        appendLine("Lumina AI Conversation Export")
        appendLine("Exported: ${formatIsoTimestamp(System.currentTimeMillis())} (${items.size} conversation(s))")
        appendLine("=".repeat(48))
        items.forEach { (session, messages) ->
            appendLine()
            appendLine("Conversation: ${session.title}")
            appendLine("Persona: ${session.personaId} | Messages: ${messages.size}")
            appendLine("-".repeat(48))
            messages.forEach { msg ->
                val speaker = if (msg.isUser) "You" else "Lumina AI"
                appendLine("[$speaker · ${formatIsoTimestamp(msg.createdAt)}]")
                if (msg.text.isNotBlank()) appendLine(msg.text.trim())
                if (msg.imagePath != null) appendLine("[Photo attached locally]")
                if (msg.audioPath != null) appendLine("[Voice note: ${msg.audioDurationSec}s]")
                if (msg.videoPath != null) appendLine("[Video clip attached locally]")
                if (msg.sources.isNotEmpty()) {
                    appendLine("Sources:")
                    msg.sources.forEach { appendLine("  - ${it.title}: ${it.uri}") }
                }
                appendLine()
            }
        }
    }.trimEnd() + "\n"

    private fun buildJson(items: List<Pair<ChatSession, List<ChatMessage>>>): String {
        val root = JSONObject().apply {
            put("app", "Lumina AI")
            put("exportedAt", System.currentTimeMillis())
            put("conversationCount", items.size)
            val sessionsArr = JSONArray()
            items.forEach { (session, messages) ->
                val sessionObj = JSONObject().apply {
                    put("id", session.id)
                    put("title", session.title)
                    put("personaId", session.personaId)
                    put("updatedAt", session.updatedAt)
                    val msgsArr = JSONArray()
                    messages.forEach { msg ->
                        msgsArr.put(JSONObject().apply {
                            put("id", msg.id)
                            put("role", if (msg.isUser) "user" else "assistant")
                            put("text", msg.text)
                            put("createdAt", msg.createdAt)
                            put("hasImage", msg.imagePath != null)
                            put("hasAudio", msg.audioPath != null)
                            put("hasVideo", msg.videoPath != null)
                            if (msg.feedback != 0) put("feedback", msg.feedback)
                            if (msg.sources.isNotEmpty()) {
                                val srcArr = JSONArray()
                                msg.sources.forEach { src ->
                                    srcArr.put(JSONObject().apply {
                                        put("title", src.title)
                                        put("uri", src.uri)
                                    })
                                }
                                put("sources", srcArr)
                            }
                        })
                    }
                    put("messages", msgsArr)
                }
                sessionsArr.put(sessionObj)
            }
            put("conversations", sessionsArr)
        }
        return root.toString(2)
    }

    private fun escapeHtml(raw: String): String =
        raw.replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

    private fun buildHtmlDocument(items: List<Pair<ChatSession, List<ChatMessage>>>): String = buildString {
        appendLine("<!DOCTYPE html>")
        appendLine("<html lang=\"en\"><head><meta charset=\"utf-8\">")
        appendLine("<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">")
        appendLine("<title>Lumina AI Export</title>")
        appendLine("<style>body{font-family:system-ui,sans-serif;max-width:760px;margin:0 auto;padding:24px;background:#0d111a;color:#e6edf7;line-height:1.6}h1,h2{color:#7cd4ff}.msg{padding:14px;border-radius:14px;margin:10px 0;background:#161d2b;border:1px solid #283349}.user{background:#1b2c3a}.meta{font-size:12px;color:#8ea0b8;margin-bottom:6px}pre{white-space:pre-wrap;font-family:inherit;margin:0}</style>")
        appendLine("</head><body>")
        appendLine("<h1>Lumina AI Conversation Export</h1>")
        appendLine("<p class=\"meta\">Exported: ${escapeHtml(formatIsoTimestamp(System.currentTimeMillis()))} · ${items.size} conversation(s)</p>")
        items.forEach { (session, messages) ->
            appendLine("<h2>${escapeHtml(session.title)}</h2>")
            messages.forEach { msg ->
                val cls = if (msg.isUser) "msg user" else "msg"
                val who = if (msg.isUser) "You" else "Lumina AI"
                appendLine("<div class=\"$cls\"><div class=\"meta\">$who · ${escapeHtml(formatIsoTimestamp(msg.createdAt))}</div>")
                if (!msg.imagePath.isNullOrBlank()) {
                    appendLine("<div class=\"meta\">[Photo attached locally]</div>")
                }
                if (!msg.videoPath.isNullOrBlank()) {
                    appendLine("<div class=\"meta\">[Video attached locally]</div>")
                }
                if (!msg.audioPath.isNullOrBlank()) {
                    appendLine("<div class=\"meta\">[Voice message: ${msg.audioDurationSec}s]</div>")
                }
                appendLine("<pre>${escapeHtml(msg.text)}</pre>")
                if (msg.sources.isNotEmpty()) {
                    appendLine("<div class=\"meta\">Sources: ")
                    appendLine(msg.sources.joinToString(" · ") { src ->
                        escapeHtml("${src.title} (${src.uri})")
                    })
                    appendLine("</div>")
                }
                if (!msg.isUser && msg.feedback != 0) {
                    val label = if (msg.feedback > 0) "Helpful" else "Not helpful"
                    appendLine("<div class=\"meta\">Feedback: $label</div>")
                }
                appendLine("</div>")
            }
        }
        appendLine("</body></html>")
    }

    fun writeArtifactAndShare(
        context: Context,
        artifact: ExportArtifact
    ): Boolean = writeRawAndShare(
        context = context,
        fileBaseName = artifact.fileBaseName,
        content = artifact.content,
        extension = artifact.extension,
        mimeType = artifact.mimeType,
        chooserTitle = "Export ${artifact.title}"
    )

    fun writeExportAndShare(
        context: Context,
        fileBaseName: String,
        content: String,
        format: ExportFormat
    ): Boolean = writeRawAndShare(
        context = context,
        fileBaseName = fileBaseName,
        content = content,
        extension = format.extension,
        mimeType = format.mimeType,
        chooserTitle = "Export conversation"
    )

    fun writeRawAndShare(
        context: Context,
        fileBaseName: String,
        content: String,
        extension: String,
        mimeType: String,
        chooserTitle: String
    ): Boolean = try {
        val safeName = fileBaseName.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(40).ifBlank { "lumina_export" }
        val safeExt = extension.replace(Regex("[^a-zA-Z0-9]"), "").ifBlank { "txt" }
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        exportDir.listFiles()?.filter { System.currentTimeMillis() - it.lastModified() > 24 * 60 * 60 * 1000L }
            ?.forEach { it.delete() }
        val outFile = File(exportDir, "${safeName}.${safeExt}")
        outFile.writeText(content, Charsets.UTF_8)

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            outFile
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Lumina AI Export")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, chooserTitle))
        true
    } catch (_: Exception) {
        false
    }
}
