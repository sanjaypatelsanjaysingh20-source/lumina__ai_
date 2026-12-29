package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "Auth"

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun resolveWebClientId(context: Context): String {
    return try {
        context.getString(R.string.default_web_client_id)
    } catch (e: Exception) {
        Log.e(TAG, "Missing default_web_client_id string resource", e)
        ""
    }
}

/**
 * Silent auto-sign-in on app launch. Only signs in if the user previously authorized this app
 * on this device, avoiding popups or interruptions on cold start.
 */
fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return
    }
    val clientId = resolveWebClientId(context).takeIf { it.isNotBlank() } ?: run {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    scope.launch {
        try {
            val credential = credentialManager.getCredential(activity, request).credential
            if (credential is CustomCredential && credential.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

/**
 * Interactive Google Sign-In invoked when the user explicitly clicks the Sign In button.
 *
 * ROOT CAUSE FIX:
 * On devices where the app has not been previously authorized, [GetSignInWithGoogleOption] can default
 * to showing "Add a Google account" in certain Google Play Services versions instead of listing the
 * accounts already on the device. Tapping "Add a Google account" causes Android's AccountManager to
 * detect the account already exists and cancel the operation (resulting in an apparent freeze).
 *
 * FIX:
 * We invoke [GetGoogleIdOption] with [filterByAuthorizedAccounts = false] and [autoSelectEnabled = false].
 * This instructs Google Play Services to enumerate and display ALL Google accounts already present
 * on the device so the user can select their account.
 * If that fails or produces no credentials, we gracefully fall back to [GetSignInWithGoogleOption].
 */
fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    onAuthCancelled: () -> Unit
) {
    val activity = context.findActivity() ?: run {
        onAuthError("Unable to launch Google Sign-In without an Activity context.")
        return
    }
    val clientId = resolveWebClientId(context).takeIf { it.isNotBlank() } ?: run {
        onAuthError("Google Sign-In configuration missing. Please check your network and configuration.")
        return
    }

    scope.launch {
        try {
            val credResult = try {
                // Step 1: Request account picker with ALL accounts on device (unfiltered)
                val openAccountPickerOption = GetGoogleIdOption.Builder()
                    .setServerClientId(clientId)
                    .setFilterByAuthorizedAccounts(false)
                    .setAutoSelectEnabled(false)
                    .build()

                val accountPickerRequest = GetCredentialRequest.Builder()
                    .addCredentialOption(openAccountPickerOption)
                    .build()

                credentialManager.getCredential(activity, accountPickerRequest).credential
            } catch (e: GetCredentialCancellationException) {
                throw e
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Unfiltered GetGoogleIdOption did not resolve, falling back to GetSignInWithGoogleOption: ${e.message}")
                // Step 2: Fallback to GetSignInWithGoogleOption in an isolated request
                val explicitSignInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
                val explicitRequest = GetCredentialRequest.Builder()
                    .addCredentialOption(explicitSignInOption)
                    .build()
                credentialManager.getCredential(activity, explicitRequest).credential
            }

            if (credResult is CustomCredential && credResult.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(credResult.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                Log.i(TAG, "Google Sign-In succeeded for user UID: ${Firebase.auth.currentUser?.uid}")
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential format returned by Google Sign-In.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In flow was cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed", e)
            val friendlyMsg = formatAuthException(e)
            onAuthError(friendlyMsg)
        }
    }
}

private fun formatAuthException(e: Exception): String {
    val message = e.message.orEmpty()
    return when {
        message.contains("16", ignoreCase = true) || message.contains("cancelled", ignoreCase = true) ->
            "Google account selection was cancelled. Please tap your account to continue."
        message.contains("10", ignoreCase = true) || message.contains("developer_error", ignoreCase = true) ->
            "Google Play Services configuration error. Please ensure the app debug certificate is registered."
        message.contains("network", ignoreCase = true) ->
            "Network timeout while connecting to Google. Please check your internet connection."
        else -> e.localizedMessage?.takeIf { it.isNotBlank() } ?: "Google Sign-In failed. Please try again."
    }
}

fun signOutUser(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onBeforeSignOut: suspend () -> Unit = {},
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                onBeforeSignOut()
            } catch (e: Exception) {
                Log.w(TAG, "Pre-sign-out cleanup warning: ${e.message}")
            }
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
