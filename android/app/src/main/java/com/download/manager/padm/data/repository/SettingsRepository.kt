package com.download.manager.padm.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

class SettingsRepository(private val context: Context) {

    private object PreferencesKeys {
        val WIFI_ONLY = booleanPreferencesKey("wifi_only")
        val AUTO_START = booleanPreferencesKey("auto_start")
        val DEFAULT_THREAD_COUNT = intPreferencesKey("default_thread_count")
        val MAX_CONCURRENT = intPreferencesKey("max_concurrent_downloads")
        
        val PROXY_MODE = stringPreferencesKey("proxy_mode")
        val PROXY_TYPE = stringPreferencesKey("proxy_type")
        val PROXY_HOST = stringPreferencesKey("proxy_host")
        val PROXY_PORT = intPreferencesKey("proxy_port")
        val PROXY_USER = stringPreferencesKey("proxy_user")
        val PROXY_PASS = stringPreferencesKey("proxy_pass")

        val DOWNLOAD_DIRECTORY = stringPreferencesKey("download_directory")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val SYSTEM_DARK_MODE = booleanPreferencesKey("system_dark_mode")
        val AD_BLOCK_ENABLED = booleanPreferencesKey("ad_block_enabled")
    }

    val wifiOnlyFlow: Flow<Boolean> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }.map { it[PreferencesKeys.WIFI_ONLY] ?: false }

    val autoStartFlow: Flow<Boolean> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }.map { it[PreferencesKeys.AUTO_START] ?: true }

    val defaultThreadCountFlow: Flow<Int> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }.map { it[PreferencesKeys.DEFAULT_THREAD_COUNT] ?: 4 }

    val maxConcurrentFlow: Flow<Int> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }.map { it[PreferencesKeys.MAX_CONCURRENT] ?: 3 }

    val proxyModeFlow: Flow<String> = context.dataStore.data.map { it[PreferencesKeys.PROXY_MODE] ?: "OFF" }
    val proxyTypeFlow: Flow<String> = context.dataStore.data.map { it[PreferencesKeys.PROXY_TYPE] ?: "HTTP" }
    val proxyHostFlow: Flow<String> = context.dataStore.data.map { it[PreferencesKeys.PROXY_HOST] ?: "" }
    val proxyPortFlow: Flow<Int> = context.dataStore.data.map { it[PreferencesKeys.PROXY_PORT] ?: 8080 }
    val proxyUserFlow: Flow<String> = context.dataStore.data.map { it[PreferencesKeys.PROXY_USER] ?: "" }
    val proxyPassFlow: Flow<String> = context.dataStore.data.map { it[PreferencesKeys.PROXY_PASS] ?: "" }

    val downloadDirectoryFlow: Flow<String?> = context.dataStore.data.map { it[PreferencesKeys.DOWNLOAD_DIRECTORY] }
    
    val themeModeFlow: Flow<String> = context.dataStore.data.map { it[PreferencesKeys.THEME_MODE] ?: "SYSTEM" }
    val systemDarkModeFlow: Flow<Boolean> = context.dataStore.data.map { it[PreferencesKeys.SYSTEM_DARK_MODE] ?: true }
    val adBlockEnabledFlow: Flow<Boolean> = context.dataStore.data
        .catch { exception ->
            if (exception is IOException) emit(emptyPreferences()) else throw exception
        }
        .map { it[PreferencesKeys.AD_BLOCK_ENABLED] ?: true }

    suspend fun updateWifiOnly(wifiOnly: Boolean) {
        context.dataStore.edit { it[PreferencesKeys.WIFI_ONLY] = wifiOnly }
    }

    suspend fun updateAutoStart(autoStart: Boolean) {
        context.dataStore.edit { it[PreferencesKeys.AUTO_START] = autoStart }
    }

    suspend fun updateDefaultThreadCount(count: Int) {
        context.dataStore.edit { it[PreferencesKeys.DEFAULT_THREAD_COUNT] = count }
    }

    suspend fun updateMaxConcurrent(count: Int) {
        context.dataStore.edit { it[PreferencesKeys.MAX_CONCURRENT] = count.coerceIn(1, 10) }
    }

    suspend fun updateProxySettings(mode: String, type: String, host: String, port: Int, user: String, pass: String) {
        context.dataStore.edit { prefs ->
            prefs[PreferencesKeys.PROXY_MODE] = mode
            prefs[PreferencesKeys.PROXY_TYPE] = type
            prefs[PreferencesKeys.PROXY_HOST] = host
            prefs[PreferencesKeys.PROXY_PORT] = port
            prefs[PreferencesKeys.PROXY_USER] = user
            prefs[PreferencesKeys.PROXY_PASS] = pass
        }
    }

    suspend fun updateDownloadDirectory(path: String?) {
        context.dataStore.edit { prefs ->
            if (path == null) prefs.remove(PreferencesKeys.DOWNLOAD_DIRECTORY)
            else prefs[PreferencesKeys.DOWNLOAD_DIRECTORY] = path
        }
    }

    suspend fun updateThemeMode(mode: String) {
        context.dataStore.edit { it[PreferencesKeys.THEME_MODE] = mode }
    }

    suspend fun updateSystemDarkMode(enabled: Boolean) {
        context.dataStore.edit { it[PreferencesKeys.SYSTEM_DARK_MODE] = enabled }
    }

    suspend fun updateAdBlockEnabled(enabled: Boolean) {
        context.dataStore.edit { it[PreferencesKeys.AD_BLOCK_ENABLED] = enabled }
    }
}
