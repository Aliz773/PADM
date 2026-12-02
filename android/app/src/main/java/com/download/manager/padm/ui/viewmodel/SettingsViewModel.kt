package com.download.manager.padm.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.download.manager.padm.DownloadApplication
import com.download.manager.padm.data.repository.SettingsRepository
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val repository: SettingsRepository) : ViewModel() {

    val wifiOnly: StateFlow<Boolean> = repository.wifiOnlyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    val autoStart: StateFlow<Boolean> = repository.autoStartFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val defaultThreadCount: StateFlow<Int> = repository.defaultThreadCountFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 4)

    val maxConcurrent: StateFlow<Int> = repository.maxConcurrentFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 3)

    val downloadDirectory: StateFlow<String?> = repository.downloadDirectoryFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    val themeMode: StateFlow<String> = repository.themeModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "SYSTEM")

    val systemDarkMode: StateFlow<Boolean> = repository.systemDarkModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    val adBlockEnabled: StateFlow<Boolean> = repository.adBlockEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), true)

    fun updateWifiOnly(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateWifiOnly(enabled)
            DownloadApplication.instance.downloadEngine.applyWifiOnlyPolicy()
        }
    }

    fun updateAutoStart(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateAutoStart(enabled)
        }
    }

    fun updateDefaultThreadCount(count: Int) {
        viewModelScope.launch {
            repository.updateDefaultThreadCount(count)
        }
    }

    fun updateMaxConcurrent(count: Int) {
        viewModelScope.launch {
            repository.updateMaxConcurrent(count)
            DownloadApplication.instance.downloadEngine.notifySettingsChanged()
        }
    }

    fun updateDownloadDirectory(path: String?) {
        viewModelScope.launch {
            repository.updateDownloadDirectory(path)
        }
    }

    fun updateThemeMode(mode: String) {
        viewModelScope.launch {
            repository.updateThemeMode(mode)
        }
    }

    fun updateSystemDarkMode(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateSystemDarkMode(enabled)
        }
    }

    fun updateAdBlockEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateAdBlockEnabled(enabled)
        }
    }

    val proxyMode: StateFlow<String> = repository.proxyModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "OFF")
    val proxyType: StateFlow<String> = repository.proxyTypeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "HTTP")
    val proxyHost: StateFlow<String> = repository.proxyHostFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")
    val proxyPort: StateFlow<Int> = repository.proxyPortFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 8080)
    val proxyUser: StateFlow<String> = repository.proxyUserFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")
    val proxyPass: StateFlow<String> = repository.proxyPassFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), "")

    fun updateProxySettings(mode: String, type: String, host: String, port: Int, user: String, pass: String) {
        viewModelScope.launch {
            repository.updateProxySettings(mode, type, host, port, user, pass)
        }
    }
}
