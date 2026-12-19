package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.AppLanguage
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.afghanNewsDataStore by preferencesDataStore(name = "afghan_news_prefs")

data class UserPreferences(
    val language: AppLanguage = AppLanguage.DARI,
    val lowDataMode: Boolean = false,
    val lastSuccessfulSyncEpoch: Long = 0L,
    val lastSyncFailed: Boolean = false,
    val lastSyncError: String = "",
    val autoRefreshMinutes: Int = 30
)

class PreferencesRepository(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val LOW_DATA_MODE = booleanPreferencesKey("low_data_mode")
        val LAST_SUCCESSFUL_SYNC = longPreferencesKey("last_successful_sync")
        val LAST_SYNC_FAILED = booleanPreferencesKey("last_sync_failed")
        val LAST_SYNC_ERROR = stringPreferencesKey("last_sync_error")
        val AUTO_REFRESH_MINUTES = intPreferencesKey("auto_refresh_minutes")
    }

    val preferences: Flow<UserPreferences> = context.afghanNewsDataStore.data.map { prefs ->
        UserPreferences(
            language = if (prefs[Keys.LANGUAGE] == AppLanguage.PASHTO.code) {
                AppLanguage.PASHTO
            } else {
                AppLanguage.DARI
            },
            lowDataMode = prefs[Keys.LOW_DATA_MODE] ?: false,
            lastSuccessfulSyncEpoch = prefs[Keys.LAST_SUCCESSFUL_SYNC] ?: 0L,
            lastSyncFailed = prefs[Keys.LAST_SYNC_FAILED] ?: false,
            lastSyncError = prefs[Keys.LAST_SYNC_ERROR] ?: "",
            autoRefreshMinutes = prefs[Keys.AUTO_REFRESH_MINUTES] ?: 30
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.afghanNewsDataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setLowDataMode(enabled: Boolean) {
        context.afghanNewsDataStore.edit { it[Keys.LOW_DATA_MODE] = enabled }
    }

    suspend fun setAutoRefreshMinutes(minutes: Int) {
        context.afghanNewsDataStore.edit { it[Keys.AUTO_REFRESH_MINUTES] = minutes.coerceIn(10, 180) }
    }

    suspend fun recordSyncResult(success: Boolean, timestampEpoch: Long, errorMessage: String = "") {
        context.afghanNewsDataStore.edit {
            if (success) {
                it[Keys.LAST_SUCCESSFUL_SYNC] = timestampEpoch
                it[Keys.LAST_SYNC_FAILED] = false
                it[Keys.LAST_SYNC_ERROR] = ""
            } else {
                it[Keys.LAST_SYNC_FAILED] = true
                it[Keys.LAST_SYNC_ERROR] = errorMessage.take(300)
            }
        }
    }
}
