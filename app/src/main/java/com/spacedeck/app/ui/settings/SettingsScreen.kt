package com.spacedeck.app.ui.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.spacedeck.app.data.settings.AppSettings
import com.spacedeck.app.data.settings.SettingsRepository
import com.spacedeck.app.lock.LockGate
import com.spacedeck.app.session.ProxyHandler
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepo: SettingsRepository
) : ViewModel() {
    val settings: StateFlow<AppSettings> = settingsRepo.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    init {
        // Mirror lock state into the static gate used on Activity resume.
        viewModelScope.launch {
            settingsRepo.settings.collect {
                LockGate.enabled = it.appLockEnabled
                LockGate.pinHash = it.lockPinHash
            }
        }
    }

    fun setDark(v: Boolean) = viewModelScope.launch { settingsRepo.setDarkTheme(v) }
    fun setMaxLive(v: Int) = viewModelScope.launch { settingsRepo.setMaxLiveWebViews(v) }
    fun setAppLock(v: Boolean) = viewModelScope.launch { settingsRepo.setAppLockEnabled(v) }
    fun setPin(pin: String?) = viewModelScope.launch {
        settingsRepo.setLockPinHash(pin?.let { LockGate.hashPin(it) })
    }
    fun setHomeUrl(v: String) = viewModelScope.launch { settingsRepo.setHomeUrl(v) }
    fun setBackupCookies(v: Boolean) = viewModelScope.launch { settingsRepo.setBackupCookies(v) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val s by viewModel.settings.collectAsState()
    var pinField by remember { mutableStateOf("") }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { padding ->
        LazyColumn(Modifier.padding(padding).fillMaxSize()) {
            item {
                SettingSwitch("Dark theme", s.darkTheme, viewModel::setDark)
                SettingSwitch(
                    "App lock (PIN + biometric)", s.appLockEnabled, viewModel::setAppLock
                )
                if (s.appLockEnabled) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = pinField,
                            onValueChange = { pinField = it },
                            label = { Text("New PIN") },
                            modifier = Modifier.weight(1f)
                        )
                        Button(onClick = { viewModel.setPin(pinField); pinField = "" }) {
                            Text("Set")
                        }
                    }
                }
                Text(
                    "Max live WebViews: ${s.maxLiveWebViews}",
                    Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyMedium
                )
                Slider(
                    value = s.maxLiveWebViews.toFloat(),
                    onValueChange = { viewModel.setMaxLive(it.toInt()) },
                    valueRange = 2f..8f,
                    steps = 5,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
                var homeUrl by remember(s.homeUrl) { mutableStateOf(s.homeUrl) }
                OutlinedTextField(
                    value = homeUrl,
                    onValueChange = { homeUrl = it },
                    label = { Text("Home / new-tab URL") },
                    modifier = Modifier.fillMaxWidth().padding(16.dp)
                )
                Button(
                    onClick = { viewModel.setHomeUrl(homeUrl) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) { Text("Save URL") }
                SettingSwitch(
                    "Include cookies in backup", s.backupCookies, viewModel::setBackupCookies
                )
                if (!ProxyHandler.supported) {
                    Text(
                        "Per-Space proxy is not supported on this device (Android System WebView too old).",
                        Modifier.padding(16.dp),
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
    ) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
