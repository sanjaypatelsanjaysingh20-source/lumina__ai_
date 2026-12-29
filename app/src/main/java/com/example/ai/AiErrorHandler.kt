package com.example.ai

import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import kotlinx.coroutines.TimeoutCancellationException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

data class FriendlyAiError(
    val userMessage: String,
    val isRetryable: Boolean
)

object AiErrorHandler {
    private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
    private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
    private val TRANSIENT_PHRASES = listOf(
        "unavailable",
        "overloaded",
        "high demand",
        "resource exhausted",
        "resource_exhausted",
        "quota",
        "rate limit",
        "too many requests",
        "deadline exceeded",
        "temporarily"
    )

    fun isTransient(error: Throwable): Boolean {
        if (error is TimeoutCancellationException ||
            error is RequestTimeoutException ||
            error is QuotaExceededException ||
            error is SocketTimeoutException ||
            error is UnknownHostException ||
            error is IOException
        ) {
            return true
        }
        val msg = error.message.orEmpty().lowercase()
        if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
            return false
        }
        if (error is ServerException) {
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return TRANSIENT_PHRASES.any { it in msg }
    }

    fun toFriendlyError(
        error: Throwable,
        isImageGeneration: Boolean = false
    ): FriendlyAiError {
        val raw = error.message.orEmpty().trim()
        val lower = raw.lowercase()
        return when {
            error is TimeoutCancellationException || error is RequestTimeoutException || error is SocketTimeoutException ->
                FriendlyAiError(
                    userMessage = "Request timed out. The server took too long to respond — tap Retry to try again.",
                    isRetryable = true
                )
            error is UnknownHostException ->
                FriendlyAiError(
                    userMessage = "You appear to be offline. Check your internet connection and tap Retry.",
                    isRetryable = true
                )
            error is IOException ->
                FriendlyAiError(
                    userMessage = "Network connection was interrupted. Please check your connection and tap Retry.",
                    isRetryable = true
                )
            "app check" in lower ->
                FriendlyAiError(
                    userMessage = "Security verification (App Check) failed. Please update or restart the app and try again.",
                    isRetryable = false
                )
            isImageGeneration && ("billing" in lower || "plan" in lower || "403" in lower || "quota" in lower || "429" in lower) ->
                FriendlyAiError(
                    userMessage = "AI image generation requires an active Firebase Blaze billing plan or available quota.",
                    isRetryable = false
                )
            error is QuotaExceededException || "429" in lower || "quota" in lower || "rate limit" in lower ->
                FriendlyAiError(
                    userMessage = "Too many requests right now (rate limit reached). Wait a moment and tap Retry.",
                    isRetryable = true
                )
            "401" in lower || "403" in lower || "permission" in lower || "unauthorized" in lower ->
                FriendlyAiError(
                    userMessage = "Access denied. Please sign out and sign back in with your Google account.",
                    isRetryable = false
                )
            "400" in lower || "invalid" in lower ->
                FriendlyAiError(
                    userMessage = "That request could not be processed. Please adjust your prompt or attachment and try again.",
                    isRetryable = false
                )
            "503" in lower || "504" in lower || "overloaded" in lower || "unavailable" in lower || "high demand" in lower ->
                FriendlyAiError(
                    userMessage = "The AI service is temporarily busy. Tap Retry in a few seconds.",
                    isRetryable = true
                )
            error is IllegalArgumentException && raw.isNotBlank() ->
                FriendlyAiError(userMessage = raw, isRetryable = false)
            raw.isNotBlank() && raw.length <= 160 && "exception" !in lower ->
                FriendlyAiError(userMessage = raw, isRetryable = true)
            else ->
                FriendlyAiError(
                    userMessage = "Couldn't complete the request right now. Please tap Retry.",
                    isRetryable = true
                )
        }
    }
}
