package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.SupportedLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "matronavoz_prefs")

data class UserPreferences(
    val isOfflineModeForced: Boolean = false,
    val isAutoDetectEnabled: Boolean = true,
    val isAutoSpeakEnabled: Boolean = true,
    val selectedPatientLanguage: SupportedLanguage = SupportedLanguage.ENGLISH,
    val activeSessionId: Long? = null
)

class SettingsDataStore(private val context: Context) {
    private object Keys {
        val OFFLINE_FORCED = booleanPreferencesKey("offline_mode_forced")
        val AUTO_DETECT = booleanPreferencesKey("auto_detect_language")
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak_translation")
        val PATIENT_LANG = stringPreferencesKey("selected_patient_language")
        val ACTIVE_SESSION_ID = longPreferencesKey("active_session_id")
    }

    val preferencesFlow: Flow<UserPreferences> = context.dataStore.data.map { prefs ->
        val sessionId = prefs[Keys.ACTIVE_SESSION_ID] ?: -1L
        UserPreferences(
            isOfflineModeForced = prefs[Keys.OFFLINE_FORCED] ?: false,
            isAutoDetectEnabled = prefs[Keys.AUTO_DETECT] ?: true,
            isAutoSpeakEnabled = prefs[Keys.AUTO_SPEAK] ?: true,
            selectedPatientLanguage = SupportedLanguage.fromCode(prefs[Keys.PATIENT_LANG]),
            activeSessionId = if (sessionId > 0L) sessionId else null
        )
    }

    suspend fun setOfflineModeForced(forced: Boolean) {
        context.dataStore.edit { it[Keys.OFFLINE_FORCED] = forced }
    }

    suspend fun setAutoDetectEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_DETECT] = enabled }
    }

    suspend fun setAutoSpeakEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun setSelectedPatientLanguage(language: SupportedLanguage) {
        context.dataStore.edit { it[Keys.PATIENT_LANG] = language.code }
    }

    suspend fun setActiveSessionId(sessionId: Long?) {
        context.dataStore.edit {
            if (sessionId != null && sessionId > 0L) {
                it[Keys.ACTIVE_SESSION_ID] = sessionId
            } else {
                it.remove(Keys.ACTIVE_SESSION_ID)
            }
        }
    }
}
