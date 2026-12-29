package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.SharedPreferencesMigration
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AiModelMode
import com.example.model.VoiceSpeed
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

const val LEGACY_SHARED_PREFS_NAME = "lumina_prefs"
private const val DATASTORE_NAME = "lumina_settings"

private val Context.luminaSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = DATASTORE_NAME,
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
    produceMigrations = { appContext ->
        listOf(SharedPreferencesMigration(appContext, LEGACY_SHARED_PREFS_NAME))
    }
)

data class LuminaSettingsSnapshot(
    val isDarkTheme: Boolean = true,
    val saveHistoryEnabled: Boolean = true,
    val cloudSyncEnabled: Boolean = true,
    val userName: String = "Lumina Explorer",
    val userBio: String = "",
    val modelMode: AiModelMode = AiModelMode.BALANCED,
    val webSearchEnabled: Boolean = false,
    val memoryEnabled: Boolean = true,
    val voiceSpeed: VoiceSpeed = VoiceSpeed.NORMAL
)

class LuminaPreferencesStore internal constructor(
    private val dataStore: DataStore<Preferences>
) {

    object Keys {
        val IS_DARK_THEME = booleanPreferencesKey("is_dark_theme")
        val SAVE_HISTORY_ENABLED = booleanPreferencesKey("save_history_enabled")
        val CLOUD_SYNC_ENABLED = booleanPreferencesKey("cloud_sync_enabled")
        val USER_NAME = stringPreferencesKey("user_name")
        val USER_BIO = stringPreferencesKey("user_bio")
        val MODEL_MODE = stringPreferencesKey("model_mode")
        val WEB_SEARCH_ENABLED = booleanPreferencesKey("web_search_enabled")
        val AI_MEMORY_ENABLED = booleanPreferencesKey("ai_memory_enabled")
        val VOICE_SPEED = floatPreferencesKey("voice_speed")
    }

    val settingsFlow: Flow<LuminaSettingsSnapshot> = dataStore.data
        .catch { err ->
            if (err is IOException) emit(emptyPreferences()) else throw err
        }
        .map { prefs -> prefs.toSnapshot() }

    suspend fun readSnapshot(): LuminaSettingsSnapshot = settingsFlow.first()

    suspend fun setDarkTheme(enabled: Boolean) {
        dataStore.edit { it[Keys.IS_DARK_THEME] = enabled }
    }

    suspend fun setSaveHistoryEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.SAVE_HISTORY_ENABLED] = enabled }
    }

    suspend fun setCloudSyncEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.CLOUD_SYNC_ENABLED] = enabled }
    }

    suspend fun setUserProfile(name: String, bio: String) {
        dataStore.edit {
            it[Keys.USER_NAME] = name.trim().ifBlank { "Lumina Explorer" }
            it[Keys.USER_BIO] = bio.trim()
        }
    }

    suspend fun setModelMode(mode: AiModelMode) {
        dataStore.edit { it[Keys.MODEL_MODE] = mode.id }
    }

    suspend fun setWebSearchEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.WEB_SEARCH_ENABLED] = enabled }
    }

    suspend fun setMemoryEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.AI_MEMORY_ENABLED] = enabled }
    }

    suspend fun setVoiceSpeed(speed: VoiceSpeed) {
        dataStore.edit { it[Keys.VOICE_SPEED] = speed.rate }
    }

    private fun Preferences.toSnapshot(): LuminaSettingsSnapshot = LuminaSettingsSnapshot(
        isDarkTheme = this[Keys.IS_DARK_THEME] ?: true,
        saveHistoryEnabled = this[Keys.SAVE_HISTORY_ENABLED] ?: true,
        cloudSyncEnabled = this[Keys.CLOUD_SYNC_ENABLED] ?: true,
        userName = this[Keys.USER_NAME]?.takeIf { it.isNotBlank() } ?: "Lumina Explorer",
        userBio = this[Keys.USER_BIO] ?: "",
        modelMode = AiModelMode.fromId(this[Keys.MODEL_MODE] ?: AiModelMode.BALANCED.id),
        webSearchEnabled = this[Keys.WEB_SEARCH_ENABLED] ?: false,
        memoryEnabled = this[Keys.AI_MEMORY_ENABLED] ?: true,
        voiceSpeed = VoiceSpeed.fromRate(this[Keys.VOICE_SPEED] ?: VoiceSpeed.NORMAL.rate)
    )

    companion object {
        @Volatile
        private var INSTANCE: LuminaPreferencesStore? = null

        fun getInstance(context: Context): LuminaPreferencesStore =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: LuminaPreferencesStore(
                    context.applicationContext.luminaSettingsDataStore
                ).also { INSTANCE = it }
            }
    }
}
