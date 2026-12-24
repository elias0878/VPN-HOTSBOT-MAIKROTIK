package com.agon.app.data

import com.agon.app.model.AdminCredentials
import com.agon.app.model.PortalConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Single in-memory source of truth for the portal configuration, admin credentials and
 * blocked clients. Shared by the Compose screens and the embedded HTTP/HTTPS server.
 */
class ConfigRepository(
    private val settingsStore: SettingsStore,
    private val scope: CoroutineScope
) {

    private val _configFlow = MutableStateFlow(PortalConfig())
    val configFlow: StateFlow<PortalConfig> = _configFlow.asStateFlow()

    private val _credentialsFlow = MutableStateFlow(AdminCredentials())
    val credentialsFlow: StateFlow<AdminCredentials> = _credentialsFlow.asStateFlow()

    private val _blockedClientsFlow = MutableStateFlow<Set<String>>(emptySet())
    val blockedClientsFlow: StateFlow<Set<String>> = _blockedClientsFlow.asStateFlow()

    init {
        scope.launch {
            _configFlow.value = settingsStore.getConfigSnapshot()
            _credentialsFlow.value = settingsStore.getCredentialsSnapshot()
            _blockedClientsFlow.value = settingsStore.getBlockedClientsSnapshot()
        }
    }

    suspend fun updateConfig(config: PortalConfig) {
        _configFlow.value = config
        settingsStore.saveConfig(config)
    }

    suspend fun updateCredentials(credentials: AdminCredentials) {
        _credentialsFlow.value = credentials
        settingsStore.saveCredentials(credentials)
    }

    suspend fun updateBlockedClients(blocked: Set<String>) {
        _blockedClientsFlow.value = blocked
        settingsStore.saveBlockedClients(blocked)
    }

    suspend fun blockClient(ip: String) {
        updateBlockedClients(_blockedClientsFlow.value + ip.trim())
    }

    suspend fun unblockClient(ip: String) {
        updateBlockedClients(_blockedClientsFlow.value - ip.trim())
    }
}
