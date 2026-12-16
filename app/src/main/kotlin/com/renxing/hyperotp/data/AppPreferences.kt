package com.renxing.hyperotp.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "hyper_otp_prefs")

@Serializable
data class OtpRecord(
    val id: Long,
    val code: String,
    val senderLabel: String,
    val sourceAppName: String,
    val sourcePackage: String,
    val snippet: String,
    val timestampMs: Long,
    val copied: Boolean = false,
)

enum class IslandMode(val id: String, val label: String) {
    LIVE_UPDATES("live_updates", "实时更新"),
    HYPER_FOCUS("hyper_focus", "小米焦点"),
    HYBRID("hybrid", "双通道");

    companion object {
        fun fromId(id: String?): IslandMode = entries.firstOrNull { it.id == id } ?: LIVE_UPDATES
    }
}

data class HyperOtpSettings(
    val serviceEnabled: Boolean = true,
    val autoStartOnBoot: Boolean = true,
    val autoCopyEnabled: Boolean = false,
    val islandFirstFloat: Boolean = true,
    val dismissAfterCopy: Boolean = true,
    val islandTimeoutSeconds: Int = 90,
    val islandMode: IslandMode = IslandMode.LIVE_UPDATES,
    val monitoredPackages: Set<String> = DEFAULT_MONITORED_PACKAGES,
    val recentCodes: List<OtpRecord> = emptyList(),
) {
    companion object {
        const val OPENBUBBLES_PACKAGE = "com.openbubbles.messaging"
        val DEFAULT_MONITORED_PACKAGES = setOf(OPENBUBBLES_PACKAGE)
    }
}

class AppPreferences(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    val settingsFlow: Flow<HyperOtpSettings> = context.dataStore.data.map { prefs ->
        val historyJson = prefs[KEY_HISTORY_JSON]
        val history = if (historyJson.isNullOrBlank()) {
            emptyList()
        } else {
            runCatching { json.decodeFromString<List<OtpRecord>>(historyJson) }.getOrDefault(emptyList())
        }

        HyperOtpSettings(
            serviceEnabled = prefs[KEY_SERVICE_ENABLED] ?: true,
            autoStartOnBoot = prefs[KEY_AUTO_START_ON_BOOT] ?: true,
            autoCopyEnabled = prefs[KEY_AUTO_COPY] ?: false,
            islandFirstFloat = prefs[KEY_ISLAND_FIRST_FLOAT] ?: true,
            dismissAfterCopy = prefs[KEY_DISMISS_AFTER_COPY] ?: true,
            islandTimeoutSeconds = prefs[KEY_ISLAND_TIMEOUT_SECONDS] ?: 90,
            islandMode = IslandMode.fromId(prefs[KEY_ISLAND_MODE]),
            monitoredPackages = prefs[KEY_MONITORED_PACKAGES] ?: HyperOtpSettings.DEFAULT_MONITORED_PACKAGES,
            recentCodes = history,
        )
    }

    suspend fun getSnapshot(): HyperOtpSettings = settingsFlow.first()

    suspend fun setServiceEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_SERVICE_ENABLED] = enabled }
    }

    suspend fun setAutoStartOnBoot(enabled: Boolean) {
        context.dataStore.edit { it[KEY_AUTO_START_ON_BOOT] = enabled }
    }

    suspend fun setAutoCopyEnabled(enabled: Boolean) {
        context.dataStore.edit { it[KEY_AUTO_COPY] = enabled }
    }

    suspend fun setIslandFirstFloat(enabled: Boolean) {
        context.dataStore.edit { it[KEY_ISLAND_FIRST_FLOAT] = enabled }
    }

    suspend fun setDismissAfterCopy(enabled: Boolean) {
        context.dataStore.edit { it[KEY_DISMISS_AFTER_COPY] = enabled }
    }

    suspend fun setIslandTimeoutSeconds(seconds: Int) {
        context.dataStore.edit { it[KEY_ISLAND_TIMEOUT_SECONDS] = seconds.coerceIn(15, 600) }
    }

    suspend fun setIslandMode(mode: IslandMode) {
        context.dataStore.edit { it[KEY_ISLAND_MODE] = mode.id }
    }

    suspend fun setPackageMonitored(packageName: String, monitored: Boolean) {
        val pkg = packageName.trim()
        if (pkg.isEmpty()) return
        context.dataStore.edit { prefs ->
            val current = (prefs[KEY_MONITORED_PACKAGES] ?: HyperOtpSettings.DEFAULT_MONITORED_PACKAGES).toMutableSet()
            if (monitored) {
                current.add(pkg)
            } else {
                current.remove(pkg)
            }
            prefs[KEY_MONITORED_PACKAGES] = current
        }
    }

    suspend fun addOtpRecord(record: OtpRecord) {
        context.dataStore.edit { prefs ->
            val current = prefs[KEY_HISTORY_JSON]
                ?.let { runCatching { json.decodeFromString<List<OtpRecord>>(it) }.getOrNull() }
                .orEmpty()
            val updated = (listOf(record) + current).take(MAX_HISTORY_SIZE)
            prefs[KEY_HISTORY_JSON] = json.encodeToString(updated)
        }
    }

    suspend fun markCodeCopied(code: String) {
        context.dataStore.edit { prefs ->
            val current = prefs[KEY_HISTORY_JSON]
                ?.let { runCatching { json.decodeFromString<List<OtpRecord>>(it) }.getOrNull() }
                .orEmpty()
            if (current.isEmpty()) return@edit
            var marked = false
            val updated = current.map { item ->
                if (!marked && item.code == code) {
                    marked = true
                    item.copy(copied = true)
                } else {
                    item
                }
            }
            prefs[KEY_HISTORY_JSON] = json.encodeToString(updated)
        }
    }

    suspend fun clearHistory() {
        context.dataStore.edit { it.remove(KEY_HISTORY_JSON) }
    }

    companion object {
        private const val MAX_HISTORY_SIZE = 20

        private val KEY_SERVICE_ENABLED = booleanPreferencesKey("service_enabled")
        private val KEY_AUTO_START_ON_BOOT = booleanPreferencesKey("auto_start_on_boot")
        private val KEY_AUTO_COPY = booleanPreferencesKey("auto_copy")
        private val KEY_ISLAND_FIRST_FLOAT = booleanPreferencesKey("island_first_float")
        private val KEY_DISMISS_AFTER_COPY = booleanPreferencesKey("dismiss_after_copy")
        private val KEY_ISLAND_TIMEOUT_SECONDS = intPreferencesKey("island_timeout_seconds")
        private val KEY_ISLAND_MODE = stringPreferencesKey("island_mode")
        private val KEY_MONITORED_PACKAGES = stringSetPreferencesKey("monitored_packages")
        private val KEY_HISTORY_JSON = stringPreferencesKey("history_json")
    }
}
