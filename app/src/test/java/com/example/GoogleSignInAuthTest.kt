package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.auth.resolveWebClientId
import com.example.model.AiModelMode
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.LuminaTheme
import org.json.JSONObject
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import java.io.File

@RunWith(AndroidJUnit4::class)
@Config(sdk = [36], qualifiers = "w412dp-h915dp-xxhdpi")
class GoogleSignInAuthTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun `web client id resolves to valid google oauth web client format`() {
        val resolvedId = resolveWebClientId(context)
        assertNotNull(resolvedId)
        assertTrue(
            "Client ID must match Google Web Client ID pattern: $resolvedId",
            resolvedId.endsWith(".apps.googleusercontent.com")
        )
        assertTrue(resolvedId.startsWith("695740236414"))
    }

    @Test
    fun `google-services json contains matching package and debug sha1 certificate`() {
        val fileCandidates = listOf(
            File("google-services.json"),
            File("app/google-services.json"),
            File("../app/google-services.json")
        )
        val file = fileCandidates.firstOrNull { it.exists() }
        assertNotNull("google-services.json must exist in build or app directory", file)
        val json = JSONObject(file!!.readText())
        val clients = json.getJSONArray("client")

        var foundMatch = false
        val expectedPackage = "com.aistudio.luminaai.qvtxkp"
        val expectedSha1Lower = "a48efd88d9c941b66bda45fe0b9ac278d84e00f5"

        for (i in 0 until clients.length()) {
            val c = clients.getJSONObject(i)
            val pkg = c.getJSONObject("client_info")
                .getJSONObject("android_client_info")
                .getString("package_name")

            if (pkg == expectedPackage) {
                val oauthList = c.getJSONArray("oauth_client")
                for (j in 0 until oauthList.length()) {
                    val oauth = oauthList.getJSONObject(j)
                    if (oauth.has("android_info")) {
                        val cert = oauth.getJSONObject("android_info").getString("certificate_hash")
                        if (cert.equals(expectedSha1Lower, ignoreCase = true)) {
                            foundMatch = true
                        }
                    }
                }
            }
        }

        assertTrue("Expected package $expectedPackage with SHA1 $expectedSha1Lower in google-services.json", foundMatch)
    }

    @Test
    fun `auth screen renders google sign in and feature highlights cleanly`() {
        composeRule.setContent {
            LuminaTheme(darkTheme = true) {
                AuthScreen(
                    isDarkTheme = true,
                    onAuthSuccess = {}
                )
            }
        }

        // Verify primary Google Sign-In and Guest Mode buttons are prominently displayed
        composeRule.onNodeWithTag("auth_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("continue_as_guest_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `auth screen continue as guest button triggers guest callback`() {
        var enteredGuest = false
        composeRule.setContent {
            LuminaTheme(darkTheme = true) {
                AuthScreen(
                    isDarkTheme = true,
                    onAuthSuccess = {},
                    onContinueAsGuest = { enteredGuest = true }
                )
            }
        }

        assertFalse(enteredGuest)
        composeRule.onNodeWithTag("continue_as_guest_button").performScrollTo().performClick()
        assertTrue(enteredGuest)
    }

    @Test
    fun `settings screen shows guest mode status and disables cloud sync controls`() {
        composeRule.setContent {
            LuminaTheme(darkTheme = true) {
                SettingsScreen(
                    isDarkTheme = true,
                    userName = "Guest",
                    userBio = "",
                    userEmail = "",
                    isGuestMode = true,
                    selectedModelMode = AiModelMode.BALANCED,
                    webSearchEnabled = false,
                    autoSpeakReplies = false,
                    replyVoiceToSpoken = true,
                    saveHistoryEnabled = true,
                    cloudSyncEnabled = true,
                    savedChatsCount = 0,
                    onBack = {},
                    onToggleTheme = {},
                    onUpdateProfile = { _, _ -> },
                    onSelectModelMode = {},
                    onToggleWebSearch = {},
                    onToggleAutoSpeak = {},
                    onToggleReplyVoiceToSpoken = {},
                    onClearAllHistory = {}
                )
            }
        }

        composeRule.onNodeWithText("Guest Mode (Local Storage)").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("settings_cloud_sync_switch").performScrollTo().assertIsNotEnabled()
        composeRule.onNodeWithTag("settings_delete_cloud_data_button").performScrollTo().assertIsNotEnabled()
    }
}
