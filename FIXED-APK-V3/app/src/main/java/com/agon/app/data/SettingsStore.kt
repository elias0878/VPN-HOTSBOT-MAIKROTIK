package com.agon.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.agon.app.model.AdminCredentials
import com.agon.app.model.BlockedClientRecord
import com.agon.app.model.ClientRestriction
import com.agon.app.model.LoginCustomization
import com.agon.app.model.PortalConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

private val Context.portalSettingsDataStore by preferencesDataStore(name = "portal_settings")
private val storeJson = Json { ignoreUnknownKeys = true; encodeDefaults = true }

class SettingsStore(private val context: Context) {

    private object Keys {
        val PORTAL_TITLE = stringPreferencesKey("portal_title")
        val COMPANY_NAME = stringPreferencesKey("company_name")
        val WELCOME_MSG = stringPreferencesKey("welcome_message")
        val SUPPORT_CONTACT = stringPreferencesKey("support_contact")
        val SERVER_PORT = intPreferencesKey("server_port")
        val GATEWAY_IP = stringPreferencesKey("gateway_ip")
        val HOTSPOT_IFACE = stringPreferencesKey("hotspot_interface")
        val ENABLE_DNSMASQ = booleanPreferencesKey("enable_dnsmasq")
        val ENABLE_TC = booleanPreferencesKey("enable_tc")
        val ENABLE_AUTODROP = booleanPreferencesKey("enable_autodrop")
        val SESSION_CHECK_SECS = intPreferencesKey("session_check_secs")
        val SIMULATE_DEMO = booleanPreferencesKey("simulate_demo")
        val POWER_SAVE = booleanPreferencesKey("power_save_mode")
        val ADMIN_USERNAME = stringPreferencesKey("admin_username")
        val ADMIN_PASSWORD = stringPreferencesKey("admin_password")
        val BLOCKED_RECORDS = stringPreferencesKey("blocked_client_records")
        val RESTRICTIONS = stringPreferencesKey("client_restrictions_json")
        val LOGIN_CUSTOM = stringPreferencesKey("login_customization_json")
    }

    val configFlow: Flow<PortalConfig> = context.portalSettingsDataStore.data.map { prefs ->
        val defaults = PortalConfig()
        PortalConfig(
            portalTitle = prefs[Keys.PORTAL_TITLE] ?: defaults.portalTitle,
            companyName = prefs[Keys.COMPANY_NAME] ?: defaults.companyName,
            welcomeMessage = prefs[Keys.WELCOME_MSG] ?: defaults.welcomeMessage,
            supportContact = prefs[Keys.SUPPORT_CONTACT] ?: defaults.supportContact,
            serverPort = (prefs[Keys.SERVER_PORT] ?: defaults.serverPort).coerceIn(1, 65535),
            gatewayIp = prefs[Keys.GATEWAY_IP] ?: defaults.gatewayIp,
            hotspotInterface = prefs[Keys.HOTSPOT_IFACE] ?: defaults.hotspotInterface,
            upstreamInterface = defaults.upstreamInterface,
            enableDnsmasqSpoofing = prefs[Keys.ENABLE_DNSMASQ] ?: defaults.enableDnsmasqSpoofing,
            enableTcThrottling = prefs[Keys.ENABLE_TC] ?: defaults.enableTcThrottling,
            enableAutoDropUnauth = prefs[Keys.ENABLE_AUTODROP] ?: defaults.enableAutoDropUnauth,
            sessionCheckIntervalSeconds = (prefs[Keys.SESSION_CHECK_SECS] ?: defaults.sessionCheckIntervalSeconds).coerceIn(3, 300),
            simulateTrafficInDemo = prefs[Keys.SIMULATE_DEMO] ?: defaults.simulateTrafficInDemo
        )
    }

    suspend fun saveConfig(config: PortalConfig) {
        context.portalSettingsDataStore.edit { prefs ->
            prefs[Keys.PORTAL_TITLE] = config.portalTitle
            prefs[Keys.COMPANY_NAME] = config.companyName
            prefs[Keys.WELCOME_MSG] = config.welcomeMessage
            prefs[Keys.SUPPORT_CONTACT] = config.supportContact
            prefs[Keys.SERVER_PORT] = config.serverPort.coerceIn(1, 65535)
            prefs[Keys.GATEWAY_IP] = config.gatewayIp
            prefs[Keys.HOTSPOT_IFACE] = config.hotspotInterface
            prefs[Keys.ENABLE_DNSMASQ] = config.enableDnsmasqSpoofing
            prefs[Keys.ENABLE_TC] = config.enableTcThrottling
            prefs[Keys.ENABLE_AUTODROP] = config.enableAutoDropUnauth
            prefs[Keys.SESSION_CHECK_SECS] = config.sessionCheckIntervalSeconds.coerceIn(3, 300)
            prefs[Keys.SIMULATE_DEMO] = config.simulateTrafficInDemo
        }
    }

    val credentialsFlow: Flow<AdminCredentials> = context.portalSettingsDataStore.data.map { prefs ->
        AdminCredentials(
            username = prefs[Keys.ADMIN_USERNAME] ?: "admin",
            password = prefs[Keys.ADMIN_PASSWORD] ?: "admin123"
        )
    }

    suspend fun saveCredentials(credentials: AdminCredentials) {
        context.portalSettingsDataStore.edit { prefs ->
            prefs[Keys.ADMIN_USERNAME] = credentials.username
            prefs[Keys.ADMIN_PASSWORD] = credentials.password
        }
    }

    val powerSaveFlow: Flow<Boolean> = context.portalSettingsDataStore.data.map { prefs ->
        prefs[Keys.POWER_SAVE] ?: true
    }

    suspend fun savePowerSave(enabled: Boolean) {
        context.portalSettingsDataStore.edit { prefs -> prefs[Keys.POWER_SAVE] = enabled }
    }

    val loginCustomizationFlow: Flow<LoginCustomization> = context.portalSettingsDataStore.data.map { prefs ->
        prefs[Keys.LOGIN_CUSTOM]?.let { raw ->
            try { storeJson.decodeFromString<LoginCustomization>(raw) } catch (e: Exception) { LoginCustomization() }
        } ?: LoginCustomization()
    }

    suspend fun saveLoginCustomization(custom: LoginCustomization) {
        context.portalSettingsDataStore.edit { prefs ->
            prefs[Keys.LOGIN_CUSTOM] = storeJson.encodeToString(LoginCustomization.serializer(), custom)
        }
    }

    val blockedRecordsFlow: Flow<List<BlockedClientRecord>> = context.portalSettingsDataStore.data.map { prefs ->
        prefs[Keys.BLOCKED_RECORDS]?.let { raw ->
            try { storeJson.decodeFromString<List<BlockedClientRecord>>(raw) } catch (e: Exception) { emptyList() }
        } ?: emptyList()
    }

    suspend fun saveBlockedRecords(records: List<BlockedClientRecord>) {
        context.portalSettingsDataStore.edit { prefs ->
            prefs[Keys.BLOCKED_RECORDS] = storeJson.encodeToString(ListSerializer(BlockedClientRecord.serializer()), records)
        }
    }

    val restrictionsFlow: Flow<List<ClientRestriction>> = context.portalSettingsDataStore.data.map { prefs ->
        prefs[Keys.RESTRICTIONS]?.let { raw ->
            try { storeJson.decodeFromString<List<ClientRestriction>>(raw) } catch (e: Exception) { emptyList() }
        } ?: emptyList()
    }

    suspend fun saveRestrictions(restrictions: List<ClientRestriction>) {
        context.portalSettingsDataStore.edit { prefs ->
            prefs[Keys.RESTRICTIONS] = storeJson.encodeToString(ListSerializer(ClientRestriction.serializer()), restrictions)
        }
    }

    suspend fun getConfigSnapshot(): PortalConfig = configFlow.first()
    suspend fun getCredentialsSnapshot(): AdminCredentials = credentialsFlow.first()
    suspend fun getBlockedRecordsSnapshot(): List<BlockedClientRecord> = blockedRecordsFlow.first()
    suspend fun getRestrictionsSnapshot(): List<ClientRestriction> = restrictionsFlow.first()
    suspend fun getLoginCustomizationSnapshot(): LoginCustomization = loginCustomizationFlow.first()
    suspend fun getPowerSaveSnapshot(): Boolean = powerSaveFlow.first()
}
