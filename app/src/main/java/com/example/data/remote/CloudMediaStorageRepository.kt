package com.example.data.remote

import android.net.Uri
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.storage.FirebaseStorage
import com.google.firebase.storage.storage
import com.google.firebase.storage.storageMetadata
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.io.File

private const val TAG = "CloudMediaStorage"
private const val MAX_CLOUD_MEDIA_BYTES = 24L * 1024L * 1024L

data class UploadedMediaRef(
    val storagePath: String,
    val mimeType: String,
    val sizeBytes: Long
)

class CloudMediaStorageRepository(
    private val storage: FirebaseStorage = Firebase.storage,
    private val auth: FirebaseAuth = Firebase.auth
) {

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User must be signed in before syncing media.")
        }
        return uid
    }

    suspend fun uploadMessageMedia(
        sessionId: String,
        messageId: String,
        localPath: String,
        mediaKind: String,
        explicitMimeType: String? = null
    ): Result<UploadedMediaRef> = try {
        val uid = requireUserId()
        val file = File(localPath)
        if (!file.exists() || !file.isFile) {
            throw IllegalArgumentException("Local media file does not exist.")
        }
        val size = file.length()
        if (size <= 0L || size > MAX_CLOUD_MEDIA_BYTES) {
            throw IllegalArgumentException("Media size out of range for cloud sync.")
        }

        val mime = resolveMimeType(file.name, mediaKind, explicitMimeType)
        val storagePath = buildStoragePath(uid, sessionId, messageId, mediaKind, file.name, mime)
        val ref = storage.reference.child(storagePath)
        val metadata = storageMetadata {
            contentType = mime
            setCustomMetadata("mediaKind", mediaKind)
        }
        ref.putFile(Uri.fromFile(file), metadata).await()
        Result.success(
            UploadedMediaRef(
                storagePath = storagePath,
                mimeType = mime,
                sizeBytes = size
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Cloud media upload skipped/failed for $mediaKind: ${e.message}")
        Result.failure(e)
    }

    suspend fun downloadMessageMediaIfMissing(
        storagePath: String,
        destFile: File
    ): Result<File> = try {
        val uid = requireUserId()
        if (!isOwnedMediaPath(uid, storagePath)) {
            throw SecurityException("Refusing to download media outside user namespace.")
        }
        if (destFile.exists() && destFile.length() > 0L) {
            Result.success(destFile)
        } else {
            destFile.parentFile?.mkdirs()
            storage.reference.child(storagePath).getFile(destFile).await()
            Result.success(destFile)
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Cloud media download failed: ${e.message}")
        Result.failure(e)
    }

    suspend fun deleteRemoteSessionMedia(sessionId: String): Result<Unit> = try {
        val uid = requireUserId()
        val prefix = "users/${sanitizeId(uid)}/media/${sanitizeId(sessionId)}"
        deletePrefix(prefix)
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Failed deleting session cloud media: ${e.message}")
        Result.failure(e)
    }

    suspend fun deleteRemoteMessageMedia(sessionId: String, messageId: String): Result<Unit> = try {
        val uid = requireUserId()
        val safeSession = sanitizeId(sessionId)
        val safeMsg = sanitizeId(messageId)
        val list = storage.reference.child("users/${sanitizeId(uid)}/media/$safeSession").listAll().await()
        list.items.filter { it.name.startsWith("${safeMsg}.") }.forEach { item ->
            runCatching { item.delete().await() }
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Failed deleting message cloud media: ${e.message}")
        Result.failure(e)
    }

    suspend fun deleteAllRemoteMedia(): Result<Unit> = try {
        val uid = requireUserId()
        deletePrefix("users/${sanitizeId(uid)}/media")
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.w(TAG, "Failed deleting all user cloud media: ${e.message}")
        Result.failure(e)
    }

    private suspend fun deletePrefix(prefix: String) {
        val listResult = storage.reference.child(prefix).listAll().await()
        for (item in listResult.items) {
            runCatching { item.delete().await() }
        }
        for (folder in listResult.prefixes) {
            deletePrefix(folder.path.removePrefix("/"))
        }
    }

    companion object {
        fun sanitizeId(raw: String): String =
            raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128).ifBlank { "default" }

        fun isOwnedMediaPath(uid: String, storagePath: String): Boolean {
            if (uid.isBlank()) return false
            val expectedPrefix = "users/${sanitizeId(uid)}/media/"
            return storagePath.startsWith(expectedPrefix) && !storagePath.contains("..")
        }

        fun buildStoragePath(
            uid: String,
            sessionId: String,
            messageId: String,
            mediaKind: String,
            originalFileName: String,
            mimeType: String
        ): String {
            val safeUid = sanitizeId(uid)
            val safeSession = sanitizeId(sessionId)
            val safeMessage = sanitizeId(messageId)
            val ext = originalFileName.substringAfterLast('.', "")
                .lowercase()
                .replace(Regex("[^a-z0-9]"), "")
                .take(8)
                .ifBlank {
                    when {
                        mimeType.startsWith("image/") -> "jpg"
                        mimeType.startsWith("audio/") -> "m4a"
                        mimeType.startsWith("video/") -> "mp4"
                        else -> when (mediaKind) {
                            "image" -> "jpg"
                            "audio" -> "m4a"
                            else -> "mp4"
                        }
                    }
                }
            return "users/$safeUid/media/$safeSession/${safeMessage}.$ext"
        }

        fun resolveMimeType(fileName: String, mediaKind: String, explicitMime: String?): String {
            if (!explicitMime.isNullOrBlank() &&
                (explicitMime.startsWith("image/") || explicitMime.startsWith("audio/") || explicitMime.startsWith("video/"))
            ) {
                return explicitMime
            }
            val ext = fileName.substringAfterLast('.', "").lowercase()
            return when (mediaKind) {
                "image" -> when (ext) {
                    "png" -> "image/png"
                    "webp" -> "image/webp"
                    else -> "image/jpeg"
                }
                "audio" -> when (ext) {
                    "wav" -> "audio/wav"
                    "mp3" -> "audio/mpeg"
                    "ogg" -> "audio/ogg"
                    else -> "audio/mp4"
                }
                else -> when (ext) {
                    "mov" -> "video/quicktime"
                    "webm" -> "video/webm"
                    "3gp" -> "video/3gpp"
                    else -> "video/mp4"
                }
            }
        }
    }
}
