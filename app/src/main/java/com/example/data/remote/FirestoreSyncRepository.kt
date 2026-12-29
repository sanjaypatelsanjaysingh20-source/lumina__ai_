package com.example.data.remote

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.example.R
import com.example.model.AiModelMode
import com.example.model.ChatMessage
import com.example.model.ChatSession
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType(val value: String) {
    CREATE("create"),
    UPDATE("update"),
    DELETE("delete"),
    LIST("list"),
    GET("get"),
    WRITE("write"),
}

fun handleFirestoreError(exception: Throwable, operationType: OperationType, path: String?): String {
    val causes = generateSequence(exception) { it.cause }
    val rootError = causes.firstOrNull { it is FirebaseFirestoreException }
        ?: causes.firstOrNull { it !is CancellationException }
        ?: exception

    val currentUser = try {
        FirebaseAuth.getInstance().currentUser
    } catch (_: Exception) {
        null
    }

    val providerInfoList = currentUser?.providerData?.map { provider ->
        JSONObject().apply {
            put("providerId", provider.providerId)
            put("email", provider.email)
        }
    } ?: emptyList()

    val authInfoJson = JSONObject().apply {
        put("userId", currentUser?.uid)
        put("email", currentUser?.email)
        put("emailVerified", currentUser?.isEmailVerified)
        put("tenantId", currentUser?.tenantId)
        put("providerInfo", JSONArray(providerInfoList))
    }

    val errorInfoJson = JSONObject().apply {
        put("error", rootError.message ?: rootError.toString())
        put("operationType", operationType.value)
        put("path", path)
        put("authInfo", authInfoJson)
    }

    val jsonString = errorInfoJson.toString()
    Log.e("FirestoreError", "Firestore Error: $jsonString")
    return jsonString
}

@Keep
@IgnoreExtraProperties
data class RemoteUserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Lumina Explorer",
    val bio: String = "",
    val modelMode: String = AiModelMode.BALANCED.id,
    val webSearchEnabled: Boolean = false,
    val cloudSyncEnabled: Boolean = true,
    val saveHistoryEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RemoteSession(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "New Chat",
    val personaId: String = "assistant",
    val preview: String = "",
    val messageCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RemoteMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sessionId: String = "",
    val role: String = "user",
    val text: String = "",
    val hasAttachment: Boolean = false,
    val attachmentType: String? = null,
    val mediaStoragePath: String? = null,
    val mediaMimeType: String? = null,
    val sourceTitles: List<String> = emptyList(),
    val sourceUrls: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class SharedChatMessageItem(
    val role: String,
    val text: String
)

@Keep
@IgnoreExtraProperties
data class SharedChatSnapshot(
    @DocumentId val id: String = "",
    val shareId: String = "",
    val ownerUid: String = "",
    val ownerName: String = "Lumina Explorer",
    val title: String = "Shared Chat",
    val personaLabel: String = "Assistant",
    val messagesJson: String = "[]",
    val messageCount: Long = 0L,
    @get:com.google.firebase.firestore.PropertyName("isActive")
    @com.google.firebase.firestore.PropertyName("isActive")
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedMessages(): List<SharedChatMessageItem> = runCatching {
        val arr = JSONArray(messagesJson)
        (0 until arr.length()).mapNotNull { idx ->
            val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
            SharedChatMessageItem(
                role = obj.optString("role", "assistant"),
                text = obj.optString("text", "")
            )
        }
    }.getOrDefault(emptyList())
}

class FirestoreSyncRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in with Google before accessing cloud storage.")
        }
        return uid
    }

    private fun sanitizeId(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128).ifBlank { "default" }

    fun observeProfile(): Flow<RemoteUserProfile?> = flow {
        val uid = requireUserId()
        val docRef = db.collection("users").document(uid)
        val path = docRef.path
        emitAll(
            docRef.snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(RemoteUserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == uid) {
                        handleFirestoreError(firestoreError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveProfile(
        displayName: String,
        bio: String,
        modelMode: AiModelMode,
        webSearchEnabled: Boolean,
        cloudSyncEnabled: Boolean,
        saveHistoryEnabled: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            docPath = docRef.path
            val safeName = displayName.trim().take(50).ifBlank { "Lumina Explorer" }
            val safeBio = bio.trim().take(120)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "bio" to safeBio,
                    "modelMode" to modelMode.id,
                    "webSearchEnabled" to webSearchEnabled,
                    "cloudSyncEnabled" to cloudSyncEnabled,
                    "saveHistoryEnabled" to saveHistoryEnabled,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                docRef.update(
                    mapOf(
                        "displayName" to safeName,
                        "bio" to safeBio,
                        "modelMode" to modelMode.id,
                        "webSearchEnabled" to webSearchEnabled,
                        "cloudSyncEnabled" to cloudSyncEnabled,
                        "saveHistoryEnabled" to saveHistoryEnabled,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun syncSessionAndMessage(
        session: ChatSession,
        message: ChatMessage,
        mediaStoragePath: String? = null,
        mediaMimeType: String? = null
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions"
        return try {
            val uid = requireUserId()
            val safeSessionId = sanitizeId(session.id)
            val safeMessageId = sanitizeId(message.id)
            val sessionRef = db.collection("users").document(uid).collection("sessions").document(safeSessionId)
            val messageRef = sessionRef.collection("messages").document(safeMessageId)
            docPath = sessionRef.path

            val safeTitle = session.title.trim().take(120).ifBlank { "New Chat" }
            val safePersona = session.personaId.trim().take(32).ifBlank { "assistant" }
            val safePreview = session.preview.trim().take(200)
            val safeCount = session.messageCount.coerceIn(0, 100_000)

            val sessionSnap = sessionRef.get().await()
            if (!sessionSnap.exists()) {
                sessionRef.set(
                    mapOf(
                        "userId" to uid,
                        "title" to safeTitle,
                        "personaId" to safePersona,
                        "preview" to safePreview,
                        "messageCount" to safeCount,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                sessionRef.update(
                    mapOf(
                        "title" to safeTitle,
                        "personaId" to safePersona,
                        "preview" to safePreview,
                        "messageCount" to safeCount,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            docPath = messageRef.path
            val attachmentType = when {
                !message.imagePath.isNullOrBlank() -> "image"
                !message.audioPath.isNullOrBlank() -> "audio"
                !message.videoPath.isNullOrBlank() -> "video"
                else -> null
            }
            val boundedSources = message.sources.take(6)
            val messagePayload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "sessionId" to safeSessionId,
                "role" to if (message.isUser) "user" else "assistant",
                "text" to message.text.take(32_000),
                "hasAttachment" to (attachmentType != null),
                "attachmentType" to attachmentType,
                "mediaStoragePath" to mediaStoragePath?.takeIf { it.isNotBlank() }?.take(500),
                "mediaMimeType" to mediaMimeType?.takeIf { it.isNotBlank() }?.take(100),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (boundedSources.isNotEmpty()) {
                messagePayload["sourceTitles"] = boundedSources.map { it.title.take(240) }
                messagePayload["sourceUrls"] = boundedSources.map { it.uri.take(2000) }
            }
            messageRef.set(messagePayload.filterValues { it != null }).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMessageMediaMetadata(
        sessionId: String,
        messageId: String,
        mediaStoragePath: String,
        mediaMimeType: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions/$sessionId/messages/$messageId"
        return try {
            val uid = requireUserId()
            val msgRef = db.collection("users").document(uid)
                .collection("sessions").document(sanitizeId(sessionId))
                .collection("messages").document(sanitizeId(messageId))
            docPath = msgRef.path
            msgRef.update(
                mapOf(
                    "mediaStoragePath" to mediaStoragePath.take(500),
                    "mediaMimeType" to mediaMimeType.take(100),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteRemoteSession(sessionId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions/$sessionId"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeId(sessionId)
            val sessionRef = db.collection("users").document(uid).collection("sessions").document(safeId)
            docPath = sessionRef.path
            val messagesSnap = sessionRef.collection("messages").get().await()
            val chunks = messagesSnap.documents.chunked(400)
            for (chunk in chunks) {
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            sessionRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun renameRemoteSession(sessionId: String, newTitle: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions/$sessionId"
        return try {
            val uid = requireUserId()
            val safeId = sanitizeId(sessionId)
            val safeTitle = newTitle.trim().take(120)
            if (safeTitle.isEmpty()) return Result.success(Unit)
            val sessionRef = db.collection("users").document(uid).collection("sessions").document(safeId)
            docPath = sessionRef.path
            sessionRef.update(
                mapOf(
                    "title" to safeTitle,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteRemoteMessage(sessionId: String, messageId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/sessions/$sessionId/messages/$messageId"
        return try {
            val uid = requireUserId()
            val msgRef = db.collection("users").document(uid)
                .collection("sessions").document(sanitizeId(sessionId))
                .collection("messages").document(sanitizeId(messageId))
            docPath = msgRef.path
            msgRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAllRemoteData(deleteProfileToo: Boolean = false): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            val sessionsSnap = userRef.collection("sessions").get().await()
            for (sessionDoc in sessionsSnap.documents) {
                docPath = sessionDoc.reference.path
                val msgSnap = sessionDoc.reference.collection("messages").get().await()
                for (chunk in msgSnap.documents.chunked(400)) {
                    val batch = db.batch()
                    chunk.forEach { batch.delete(it.reference) }
                    batch.commit().await()
                }
                sessionDoc.reference.delete().await()
            }
            if (deleteProfileToo) {
                docPath = userRef.path
                userRef.delete().await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createSharedChatLink(
        ownerName: String,
        title: String,
        personaLabel: String,
        messages: List<ChatMessage>
    ): Result<String> {
        var docPath = "shared_chats/new"
        return try {
            val uid = requireUserId()
            if (messages.isEmpty()) {
                return Result.failure(IllegalArgumentException("Cannot share an empty conversation."))
            }
            // Generate unguessable 128-bit UUID token (36 chars) matching isValidShareToken (>=20 && <=64).
            val shareId = java.util.UUID.randomUUID().toString()
            val docRef = db.collection("shared_chats").document(shareId)
            docPath = docRef.path

            val boundedMessages = messages.takeLast(500)
            val jsonArray = JSONArray()
            var totalChars = 2
            var includedCount = 0
            for (msg in boundedMessages) {
                val obj = JSONObject().apply {
                    put("role", if (msg.isUser) "user" else "assistant")
                    put("text", msg.text.take(4000))
                }
                val encoded = obj.toString()
                if (totalChars + encoded.length + 2 > 58_000) break
                jsonArray.put(obj)
                totalChars += encoded.length + 2
                includedCount++
            }
            val safeJson = jsonArray.toString()
            if (includedCount == 0 || safeJson.length < 2) {
                return Result.failure(IllegalArgumentException("Conversation has no shareable text."))
            }

            val payload = mapOf(
                "shareId" to shareId,
                "ownerUid" to uid,
                "ownerName" to ownerName.trim().take(60).ifBlank { "Lumina Explorer" },
                "title" to title.trim().take(120).ifBlank { "Shared Conversation" },
                "personaLabel" to personaLabel.trim().take(40).ifBlank { "Assistant" },
                "messagesJson" to safeJson,
                "messageCount" to includedCount,
                "isActive" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(shareId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun revokeSharedChatLink(shareId: String): Result<Unit> {
        val cleanToken = extractShareToken(shareId)
        var docPath = "shared_chats/$cleanToken"
        return try {
            requireUserId()
            if (!isValidTokenFormat(cleanToken)) {
                return Result.failure(IllegalArgumentException("Invalid share link token."))
            }
            val docRef = db.collection("shared_chats").document(cleanToken)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "isActive" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun fetchSharedChatByToken(rawInput: String): Result<SharedChatSnapshot> {
        val token = extractShareToken(rawInput)
        var docPath = "shared_chats/$token"
        return try {
            requireUserId()
            if (!isValidTokenFormat(token)) {
                return Result.failure(IllegalArgumentException("Invalid share link or token format."))
            }
            val docRef = db.collection("shared_chats").document(token)
            docPath = docRef.path
            val snap = docRef.get().await()
            if (!snap.exists()) {
                return Result.failure(IllegalStateException("Shared chat not found or expired."))
            }
            val parsed = snap.toObject(
                SharedChatSnapshot::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.failure(IllegalStateException("Shared chat could not be parsed."))
            if (!parsed.active) {
                return Result.failure(IllegalStateException("This shared chat link was revoked by its owner."))
            }
            Result.success(parsed)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    companion object {
        const val SHARE_LINK_PREFIX = "https://lumina.ai/shared/"

        fun formatShareLink(token: String): String = "$SHARE_LINK_PREFIX$token"

        fun extractShareToken(raw: String): String {
            val trimmed = raw.trim()
            return trimmed
                .substringAfter("/shared/", trimmed)
                .substringBefore('?')
                .substringBefore('#')
                .trim()
        }

        fun isValidTokenFormat(token: String): Boolean =
            token.length in 20..64 && token.matches(Regex("^[a-zA-Z0-9\\-]+$"))
    }
}
