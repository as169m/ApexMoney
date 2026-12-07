package com.example.core.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemePreference
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest

private val Context.apexDataStore: DataStore<Preferences> by preferencesDataStore(name = "apexmoney_prefs")

data class UserSettings(
    val onboardingCompleted: Boolean = false,
    val activeWorkspaceId: String = "",
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val languageCode: String = "en",
    val pinHash: String = "",
    val isPinEnabled: Boolean = false,
    val syncServerUrl: String = "https://api.example.com/api/v1/",
    val syncUserEmail: String = "",
    val lastSyncTimeMs: Long = 0L,
    val reminderLeadDays: Int = 3
)

class UserPreferencesStore(private val context: Context) {

    private object Keys {
        val ONBOARDING_COMPLETED = booleanPreferencesKey("onboarding_completed")
        val ACTIVE_WORKSPACE_ID = stringPreferencesKey("active_workspace_id")
        val THEME_PREF = stringPreferencesKey("theme_pref")
        val LANGUAGE = stringPreferencesKey("language_code")
        val PIN_HASH = stringPreferencesKey("pin_hash")
        val PIN_ENABLED = booleanPreferencesKey("pin_enabled")
        val SYNC_SERVER_URL = stringPreferencesKey("sync_server_url")
        val SYNC_USER_EMAIL = stringPreferencesKey("sync_user_email")
        val LAST_SYNC_TIME = stringPreferencesKey("last_sync_time")
    }

    val settingsFlow: Flow<UserSettings> = context.apexDataStore.data.map { prefs ->
        UserSettings(
            onboardingCompleted = prefs[Keys.ONBOARDING_COMPLETED] ?: false,
            activeWorkspaceId = prefs[Keys.ACTIVE_WORKSPACE_ID] ?: "",
            themePreference = runCatching {
                ThemePreference.valueOf(prefs[Keys.THEME_PREF] ?: ThemePreference.SYSTEM.name)
            }.getOrDefault(ThemePreference.SYSTEM),
            languageCode = prefs[Keys.LANGUAGE] ?: "en",
            pinHash = prefs[Keys.PIN_HASH] ?: "",
            isPinEnabled = prefs[Keys.PIN_ENABLED] ?: false,
            syncServerUrl = prefs[Keys.SYNC_SERVER_URL] ?: "https://api.example.com/api/v1/",
            syncUserEmail = prefs[Keys.SYNC_USER_EMAIL] ?: "",
            lastSyncTimeMs = prefs[Keys.LAST_SYNC_TIME]?.toLongOrNull() ?: 0L
        )
    }

    suspend fun setOnboardingCompleted(workspaceId: String) {
        context.apexDataStore.edit {
            it[Keys.ONBOARDING_COMPLETED] = true
            it[Keys.ACTIVE_WORKSPACE_ID] = workspaceId
        }
    }

    suspend fun setActiveWorkspace(workspaceId: String) {
        context.apexDataStore.edit { it[Keys.ACTIVE_WORKSPACE_ID] = workspaceId }
    }

    suspend fun setThemePreference(pref: ThemePreference) {
        context.apexDataStore.edit { it[Keys.THEME_PREF] = pref.name }
    }

    suspend fun setLanguage(code: String) {
        context.apexDataStore.edit { it[Keys.LANGUAGE] = code }
    }

    suspend fun setAppPin(pin: String?) {
        context.apexDataStore.edit {
            if (pin.isNullOrBlank()) {
                it[Keys.PIN_HASH] = ""
                it[Keys.PIN_ENABLED] = false
            } else {
                it[Keys.PIN_HASH] = hashPin(pin)
                it[Keys.PIN_ENABLED] = true
            }
        }
    }

    suspend fun setSyncConfig(serverUrl: String, email: String) {
        context.apexDataStore.edit {
            it[Keys.SYNC_SERVER_URL] = serverUrl
            it[Keys.SYNC_USER_EMAIL] = email
        }
    }

    suspend fun markSyncedNow() {
        context.apexDataStore.edit {
            it[Keys.LAST_SYNC_TIME] = System.currentTimeMillis().toString()
        }
    }

    fun verifyPin(enteredPin: String, storedHash: String): Boolean {
        return storedHash.isNotBlank() && hashPin(enteredPin) == storedHash
    }

    private fun hashPin(pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("apexmoney_salt_v1:$pin".toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
}
