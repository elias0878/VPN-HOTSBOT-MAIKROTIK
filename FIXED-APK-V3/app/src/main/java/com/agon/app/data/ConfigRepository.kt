package com.agon.app.data

import com.agon.app.model.AdminCredentials
import com.agon.app.model.BlockedClientRecord
import com.agon.app.model.ClientRestriction
import com.agon.app.model.LoginCustomization
import com.agon.app.model.PortalConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID

/** Single in-memory source of truth shared by Compose screens and the HTTP/HTTPS/DNS servers. */
class ConfigRepository(
    private val settingsStore: SettingsStore,
    private val scope: CoroutineScope
) {

    private val _configFlow = MutableStateFlow(PortalConfig())
    val configFlow: StateFlow<PortalConfig> = _configFlow.asStateFlow()

    private val _credentialsFlow = MutableStateFlow(AdminCredentials())
    val credentialsFlow: StateFlow<AdminCredentials> = _credentialsFlow.asStateFlow()

    private val _blockedRecordsFlow = MutableStateFlow<List<BlockedClientRecord>>(emptyList())
    val blockedRecordsFlow: StateFlow<List<BlockedClientRecord>> = _blockedRecordsFlow.asStateFlow()

    val blockedClientsFlow: StateFlow<Set<String>> = MutableStateFlow<Set<String>>(emptySet()).also { target ->
        scope.launch {
            _blockedRecordsFlow.collect { records -> target.value = records.map { it.ip }.toSet() }
        }
    }

    private val _restrictionsFlow = MutableStateFlow<List<ClientRestriction>>(emptyList())
    val restrictionsFlow: StateFlow<List<ClientRestriction>> = _restrictionsFlow.asStateFlow()

    private val _loginCustomizationFlow = MutableStateFlow(LoginCustomization())
    val loginCustomizationFlow: StateFlow<LoginCustomization> = _loginCustomizationFlow.asStateFlow()

    private val _powerSaveFlow = MutableStateFlow(true)
    val powerSaveFlow: StateFlow<Boolean> = _powerSaveFlow.asStateFlow()

    init {
        scope.launch {
            _configFlow.value = settingsStore.getConfigSnapshot()
            _credentialsFlow.value = settingsStore.getCredentialsSnapshot()
            _blockedRecordsFlow.value = settingsStore.getBlockedRecordsSnapshot()
            _restrictionsFlow.value = settingsStore.getRestrictionsSnapshot()
            _loginCustomizationFlow.value = settingsStore.getLoginCustomizationSnapshot()
            _powerSaveFlow.value = settingsStore.getPowerSaveSnapshot()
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

    suspend fun updatePowerSave(enabled: Boolean) {
        _powerSaveFlow.value = enabled
        settingsStore.savePowerSave(enabled)
    }

    suspend fun updateLoginCustomization(custom: LoginCustomization) {
        _loginCustomizationFlow.value = custom
        settingsStore.saveLoginCustomization(custom)
    }

    suspend fun resetLoginCustomization() {
        updateLoginCustomization(LoginCustomization())
    }

    suspend fun blockClient(ip: String, mac: String = "", name: String = "", reason: String = "حظر من قِبل المدير") {
        val key = ip.trim()
        val updated = _blockedRecordsFlow.value.filterNot { it.ip == key } +
            BlockedClientRecord(ip = key, mac = mac, name = name, reason = reason)
        _blockedRecordsFlow.value = updated
        settingsStore.saveBlockedRecords(updated)
    }

    suspend fun unblockClient(ip: String) {
        val key = ip.trim()
        val updated = _blockedRecordsFlow.value.filterNot { it.ip == key }
        _blockedRecordsFlow.value = updated
        settingsStore.saveBlockedRecords(updated)
    }

    suspend fun addRestriction(
        clientKey: String,
        type: com.agon.app.model.RestrictionType,
        target: String,
        note: String = ""
    ): ClientRestriction {
        val clean = ClientRestriction(
            id = UUID.randomUUID().toString().take(8),
            clientKey = clientKey.trim(),
            type = type,
            target = target.trim(),
            note = note.trim()
        )
        val updated = _restrictionsFlow.value + clean
        _restrictionsFlow.value = updated
        settingsStore.saveRestrictions(updated)
        return clean
    }

    suspend fun removeRestriction(id: String) {
        val updated = _restrictionsFlow.value.filterNot { it.id == id }
        _restrictionsFlow.value = updated
        settingsStore.saveRestrictions(updated)
    }

    suspend fun removeRestrictionsForClient(clientKey: String) {
        val updated = _restrictionsFlow.value.filterNot { it.clientKey == clientKey }
        _restrictionsFlow.value = updated
        settingsStore.saveRestrictions(updated)
    }

    suspend fun toggleRestriction(id: String) {
        val updated = _restrictionsFlow.value.map {
            if (it.id == id) it.copy(enabled = !it.enabled) else it
        }
        _restrictionsFlow.value = updated
        settingsStore.saveRestrictions(updated)
    }

    fun restrictionsFor(clientKey: String): List<ClientRestriction> =
        _restrictionsFlow.value.filter { it.enabled && (it.clientKey == clientKey || it.clientKey == "*") }
}
