package com.example.data

import android.content.Context
import com.example.data.local.ChatDao
import com.example.data.local.MessageEntity
import com.example.data.local.SessionEntity
import com.example.model.AiPersona
import com.example.model.ChatMessage
import com.example.model.ChatSession
import com.example.model.WebSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

class ChatRepository(private val chatDao: ChatDao) {

    val sessions: Flow<List<ChatSession>> = chatDao.observeSessions().map { list ->
        list.map { it.toDomain() }
    }

    fun observeMessages(sessionId: String): Flow<List<ChatMessage>> =
        chatDao.observeMessages(sessionId).map { list ->
            list.map { it.toDomain() }
        }

    suspend fun getMessagesOnce(sessionId: String): List<ChatMessage> =
        chatDao.getMessagesOnce(sessionId).map { it.toDomain() }

    suspend fun getRecentMessagesOnce(sessionId: String, limit: Int = 24): List<ChatMessage> =
        chatDao.getRecentMessagesOnce(sessionId, limit).map { it.toDomain() }

    suspend fun getSessionOnce(sessionId: String): ChatSession? =
        chatDao.getSessionOnce(sessionId)?.toDomain()

    suspend fun searchSessionIdsByMessageContent(query: String): Set<String> =
        if (query.isBlank()) emptySet()
        else chatDao.searchSessionIdsByMessageText(query.trim()).toSet()

    suspend fun getAllSessionsWithMessages(): List<Pair<ChatSession, List<ChatMessage>>> =
        withContext(Dispatchers.IO) {
            chatDao.getAllSessionsOnce().map { sessionEntity ->
                val messages = chatDao.getMessagesOnce(sessionEntity.id).map { it.toDomain() }
                sessionEntity.toDomain() to messages
            }
        }

    suspend fun saveMessageAndUpdateSession(
        sessionId: String,
        persona: AiPersona,
        isUser: Boolean,
        text: String,
        imagePath: String? = null,
        audioPath: String? = null,
        audioDurationSec: Int = 0,
        videoPath: String? = null,
        videoMimeType: String? = null,
        sources: List<WebSource> = emptyList(),
        feedback: Int = 0,
        followUps: List<String> = emptyList()
    ): Pair<ChatSession, ChatMessage> {
        val now = System.currentTimeMillis()
        val message = ChatMessage(
            id = UUID.randomUUID().toString(),
            sessionId = sessionId,
            isUser = isUser,
            text = text,
            imagePath = imagePath,
            audioPath = audioPath,
            audioDurationSec = audioDurationSec,
            videoPath = videoPath,
            videoMimeType = videoMimeType,
            sources = sources,
            feedback = feedback,
            followUps = followUps,
            createdAt = now
        )

        val existing = chatDao.getSessionOnce(sessionId)
        val hasAudio = audioPath != null
        val hasVideo = videoPath != null
        val title = existing?.title ?: buildSessionTitle(text, imagePath != null, hasAudio, hasVideo)
        val preview = text.replace("\n", " ").trim().take(90)
            .ifBlank {
                when {
                    hasVideo -> "Video analysis"
                    hasAudio -> "Voice message"
                    imagePath != null -> "Photo attachment"
                    else -> "Conversation"
                }
            }
        val newCount = (existing?.messageCount ?: 0) + 1

        val sessionEntity = SessionEntity(
            id = sessionId,
            title = title,
            personaId = persona.id,
            preview = preview,
            messageCount = newCount,
            updatedAt = now
        )
        chatDao.upsertSession(sessionEntity)
        chatDao.insertMessage(
            MessageEntity(
                id = message.id,
                sessionId = message.sessionId,
                isUser = message.isUser,
                text = message.text,
                imagePath = message.imagePath,
                audioPath = message.audioPath,
                audioDurationSec = message.audioDurationSec,
                videoPath = message.videoPath,
                videoMimeType = message.videoMimeType,
                sourcesJson = encodeSources(sources),
                feedback = message.feedback,
                followUpsJson = encodeStringList(followUps),
                createdAt = message.createdAt
            )
        )
        return sessionEntity.toDomain() to message
    }

    suspend fun updateMessageFeedback(messageId: String, feedback: Int) {
        chatDao.updateMessageFeedback(messageId, feedback)
    }

    suspend fun updateMessageFollowUps(messageId: String, followUps: List<String>) {
        chatDao.updateMessageFollowUps(messageId, encodeStringList(followUps))
    }

    suspend fun updateSessionPersona(sessionId: String, persona: AiPersona) {
        val existing = chatDao.getSessionOnce(sessionId) ?: return
        chatDao.upsertSession(existing.copy(personaId = persona.id))
    }

    suspend fun renameSession(sessionId: String, newTitle: String): ChatSession? {
        val clean = newTitle.trim().take(120)
        if (clean.isEmpty()) return null
        val existing = chatDao.getSessionOnce(sessionId) ?: return null
        val updated = existing.copy(title = clean, updatedAt = System.currentTimeMillis())
        chatDao.upsertSession(updated)
        return updated.toDomain()
    }

    suspend fun deleteMessage(sessionId: String, messageId: String) = withContext(Dispatchers.IO) {
        val msg = chatDao.getMessageById(messageId)
        if (msg != null) {
            ImageUtils.deleteAttachmentQuietly(msg.imagePath)
            ImageUtils.deleteAttachmentQuietly(msg.audioPath)
            ImageUtils.deleteAttachmentQuietly(msg.videoPath)
            chatDao.deleteMessageById(messageId)
        }
        val remaining = chatDao.getMessagesOnce(sessionId)
        val session = chatDao.getSessionOnce(sessionId) ?: return@withContext
        if (remaining.isEmpty()) {
            chatDao.deleteSessionById(sessionId)
        } else {
            val last = remaining.last()
            val preview = last.text.replace("\n", " ").trim().take(90)
                .ifBlank {
                    when {
                        last.videoPath != null -> "Video analysis"
                        last.audioPath != null -> "Voice message"
                        last.imagePath != null -> "Photo attachment"
                        else -> "Conversation"
                    }
                }
            chatDao.upsertSession(
                session.copy(
                    messageCount = remaining.size,
                    preview = preview,
                    updatedAt = last.createdAt
                )
            )
        }
    }

    suspend fun deleteSession(sessionId: String) = withContext(Dispatchers.IO) {
        val messages = chatDao.getMessagesOnce(sessionId)
        messages.forEach {
            ImageUtils.deleteAttachmentQuietly(it.imagePath)
            ImageUtils.deleteAttachmentQuietly(it.audioPath)
            ImageUtils.deleteAttachmentQuietly(it.videoPath)
        }
        chatDao.deleteSessionById(sessionId)
    }

    suspend fun clearAllSessions(appContext: Context? = null) = withContext(Dispatchers.IO) {
        val mediaPaths = chatDao.getAllMediaPaths()
        mediaPaths.forEach { tuple ->
            ImageUtils.deleteAttachmentQuietly(tuple.imagePath)
            ImageUtils.deleteAttachmentQuietly(tuple.audioPath)
            ImageUtils.deleteAttachmentQuietly(tuple.videoPath)
        }
        chatDao.clearAllSessions()
        if (appContext != null) {
            clearDirectoryFiles(File(appContext.filesDir, "attachments"))
            clearDirectoryFiles(File(appContext.filesDir, "videos"))
        }
    }

    fun calculateMediaCacheBytes(context: Context): Long {
        val dirs = listOf(
            File(context.filesDir, "generated_images"),
            File(context.filesDir, "gemini_voices"),
            File(context.cacheDir, "exports"),
            File(context.filesDir, "videos")
        )
        return dirs.sumOf { dir ->
            try {
                dir.listFiles()?.sumOf { it.length() } ?: 0L
            } catch (_: Exception) {
                0L
            }
        }
    }

    suspend fun clearGeneratedAndTempMedia(context: Context) = withContext(Dispatchers.IO) {
        clearDirectoryFiles(File(context.filesDir, "generated_images"))
        clearDirectoryFiles(File(context.cacheDir, "exports"))
    }

    private fun clearDirectoryFiles(dir: File) {
        try {
            if (dir.exists()) {
                dir.listFiles()?.forEach { it.delete() }
            }
        } catch (_: Exception) {
        }
    }

    private fun buildSessionTitle(
        firstPrompt: String,
        hasImage: Boolean,
        hasAudio: Boolean,
        hasVideo: Boolean
    ): String {
        val cleaned = firstPrompt.replace("\n", " ").trim()
        if (cleaned.isEmpty()) {
            return when {
                hasVideo -> "Video Chat"
                hasAudio -> "Voice Chat"
                hasImage -> "Photo Analysis"
                else -> "New Chat"
            }
        }
        return if (cleaned.length <= 42) cleaned else cleaned.take(40).trimEnd() + "…"
    }

    private fun SessionEntity.toDomain(): ChatSession = ChatSession(
        id = id,
        title = title,
        personaId = personaId,
        preview = preview,
        messageCount = messageCount,
        updatedAt = updatedAt
    )

    private fun MessageEntity.toDomain(): ChatMessage = ChatMessage(
        id = id,
        sessionId = sessionId,
        isUser = isUser,
        text = text,
        imagePath = imagePath,
        audioPath = audioPath,
        audioDurationSec = audioDurationSec,
        videoPath = videoPath,
        videoMimeType = videoMimeType,
        sources = decodeSources(sourcesJson),
        feedback = feedback,
        followUps = decodeStringList(followUpsJson),
        createdAt = createdAt
    )

    private fun encodeSources(sources: List<WebSource>): String? {
        if (sources.isEmpty()) return null
        val arr = JSONArray()
        sources.forEach { src ->
            arr.put(JSONObject().apply {
                put("title", src.title)
                put("uri", src.uri)
            })
        }
        return arr.toString()
    }

    private fun decodeSources(raw: String?): List<WebSource> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val uri = obj.optString("uri").trim()
                if (uri.isEmpty()) null else WebSource(
                    title = obj.optString("title").ifBlank { uri },
                    uri = uri
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeStringList(items: List<String>): String? {
        val clean = items.map { it.trim() }.filter { it.isNotEmpty() }
        if (clean.isEmpty()) return null
        val arr = JSONArray()
        clean.forEach { arr.put(it) }
        return arr.toString()
    }

    private fun decodeStringList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                arr.optString(idx).trim().takeIf { it.isNotEmpty() }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
