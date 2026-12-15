package com.spacedeck.app.data.settings

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.dataStore by preferencesDataStore(name = "spacedeck_settings")

data class AppSettings(
    val darkTheme: Boolean = true,
    val maxLiveWebViews: Int = 4,           // 2..8
    val defaultUa: String = "default",      // default | desktop | custom:<string>
    val appLockEnabled: Boolean = false,
    val lockPinHash: String? = null,
    val backupCookies: Boolean = false,      // opt-in for cookie export
    val homeUrl: String = "https://duckduckgo.com"
)

@Singleton
class SettingsRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    companion object {
        val KEY_DARK = booleanPreferencesKey("dark_theme")
        val KEY_MAX_LIVE = intPreferencesKey("max_live_webviews")
        val KEY_DEFAULT_UA = stringPreferencesKey("default_ua")
        val KEY_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val KEY_LOCK_PIN = stringPreferencesKey("lock_pin_hash")
        val KEY_BACKUP_COOKIES = booleanPreferencesKey("backup_cookies")
        val KEY_HOME_URL = stringPreferencesKey("home_url")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { p ->
        AppSettings(
            darkTheme = p[KEY_DARK] ?: true,
            maxLiveWebViews = (p[KEY_MAX_LIVE] ?: 4).coerceIn(2, 8),
            defaultUa = p[KEY_DEFAULT_UA] ?: "default",
            appLockEnabled = p[KEY_LOCK_ENABLED] ?: false,
            lockPinHash = p[KEY_LOCK_PIN],
            backupCookies = p[KEY_BACKUP_COOKIES] ?: false,
            homeUrl = p[KEY_HOME_URL] ?: "https://duckduckgo.com"
        )
    }

    suspend fun setDarkTheme(v: Boolean) = context.dataStore.edit { it[KEY_DARK] = v }
    suspend fun setMaxLiveWebViews(v: Int) = context.dataStore.edit { it[KEY_MAX_LIVE] = v.coerceIn(2, 8) }
    suspend fun setDefaultUa(v: String) = context.dataStore.edit { it[KEY_DEFAULT_UA] = v }
    suspend fun setAppLockEnabled(v: Boolean) = context.dataStore.edit { it[KEY_LOCK_ENABLED] = v }
    suspend fun setLockPinHash(v: String?) = context.dataStore.edit {
        if (v == null) it.remove(KEY_LOCK_PIN) else it[KEY_LOCK_PIN] = v
    }
    suspend fun setBackupCookies(v: Boolean) = context.dataStore.edit { it[KEY_BACKUP_COOKIES] = v }
    suspend fun setHomeUrl(v: String) = context.dataStore.edit { it[KEY_HOME_URL] = v }
}
