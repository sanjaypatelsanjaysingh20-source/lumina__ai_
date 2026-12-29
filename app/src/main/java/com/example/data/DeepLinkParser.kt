package com.example.data

import android.content.Intent
import android.net.Uri
import com.example.data.remote.FirestoreSyncRepository

sealed interface LuminaDeepLink {
    data class SharedChat(val token: String) : LuminaDeepLink
    data class AssistantReminder(val taskId: String?) : LuminaDeepLink
}

object DeepLinkParser {
    const val EXTRA_OPEN_ASSISTANT_TASK_ID = "lumina_extra_assistant_task_id"

    fun parseIntent(intent: Intent?): LuminaDeepLink? {
        if (intent == null) return null

        val taskExtra = intent.getStringExtra(EXTRA_OPEN_ASSISTANT_TASK_ID)?.trim()
        if (!taskExtra.isNullOrEmpty()) {
            return LuminaDeepLink.AssistantReminder(taskExtra)
        }

        if (intent.action != Intent.ACTION_VIEW) return null
        return parseUri(intent.data)
    }

    fun parseUri(uri: Uri?): LuminaDeepLink? {
        if (uri == null) return null
        val scheme = uri.scheme?.lowercase()?.trim().orEmpty()
        val host = uri.host?.lowercase()?.trim().orEmpty()

        return when (scheme) {
            "https" -> {
                if (host != "lumina.ai" && host != "www.lumina.ai") return null
                val segments = uri.pathSegments.orEmpty()
                val rawToken = when {
                    segments.size >= 2 && segments[0] == "shared" -> segments[1]
                    segments.size == 1 && segments[0] == "shared" -> uri.getQueryParameter("token").orEmpty()
                    else -> ""
                }.trim()
                if (FirestoreSyncRepository.isValidTokenFormat(rawToken)) {
                    LuminaDeepLink.SharedChat(rawToken)
                } else {
                    null
                }
            }

            "lumina" -> when (host) {
                "shared" -> {
                    val rawToken = uri.pathSegments?.firstOrNull()?.trim()
                        ?: uri.getQueryParameter("token")?.trim().orEmpty()
                    if (FirestoreSyncRepository.isValidTokenFormat(rawToken)) {
                        LuminaDeepLink.SharedChat(rawToken)
                    } else {
                        null
                    }
                }

                "assistant" -> {
                    val taskId = uri.getQueryParameter("taskId")?.trim()?.takeIf { it.isNotEmpty() }
                    LuminaDeepLink.AssistantReminder(taskId)
                }

                else -> null
            }

            else -> null
        }
    }
}
