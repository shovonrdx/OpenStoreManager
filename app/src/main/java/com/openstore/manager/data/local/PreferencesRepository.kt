package com.openstore.manager.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.openstore.manager.domain.model.AdBlockMode
import com.openstore.manager.domain.model.GeminiModelOption
import com.openstore.manager.domain.model.ReplacedPackageRecord
import com.openstore.manager.domain.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.openStoreDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "openstore_preferences"
)

data class AppPreferences(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val disableInsteadOfUninstall: Boolean = true,
    val autoScanVirusTotal: Boolean = true,
    val selectedGeminiModel: GeminiModelOption = GeminiModelOption.GEMINI_HELIUM,
    val adBlockMode: AdBlockMode = AdBlockMode.PRIVATE_DNS,
    val adBlockEnabled: Boolean = false,
    val replacedPackages: List<ReplacedPackageRecord> = emptyList()
)

class PreferencesRepository(
    private val context: Context,
    private val json: Json
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DISABLE_INSTEAD_OF_UNINSTALL = booleanPreferencesKey("disable_instead_of_uninstall")
        val AUTO_SCAN_VT = booleanPreferencesKey("auto_scan_virustotal")
        val GEMINI_MODEL = stringPreferencesKey("gemini_model")
        val ADBLOCK_MODE = stringPreferencesKey("adblock_mode")
        val ADBLOCK_ENABLED = booleanPreferencesKey("adblock_enabled")
        val REPLACED_PACKAGES_JSON = stringPreferencesKey("replaced_packages_json")
    }

    val preferences: Flow<AppPreferences> = context.openStoreDataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]
            ?.let { raw -> ThemeMode.entries.firstOrNull { it.name == raw } }
            ?: ThemeMode.SYSTEM

        val geminiModel = prefs[Keys.GEMINI_MODEL]
            ?.let { id -> GeminiModelOption.entries.firstOrNull { it.modelId == id } }
            ?: GeminiModelOption.GEMINI_HELIUM

        val adBlockMode = prefs[Keys.ADBLOCK_MODE]
            ?.let { raw -> AdBlockMode.entries.firstOrNull { it.name == raw } }
            ?: AdBlockMode.PRIVATE_DNS

        val replacedList = prefs[Keys.REPLACED_PACKAGES_JSON]?.let { raw ->
            runCatching { json.decodeFromString<List<ReplacedPackageRecord>>(raw) }
                .getOrDefault(emptyList())
        } ?: emptyList()

        AppPreferences(
            themeMode = theme,
            disableInsteadOfUninstall = prefs[Keys.DISABLE_INSTEAD_OF_UNINSTALL] ?: true,
            autoScanVirusTotal = prefs[Keys.AUTO_SCAN_VT] ?: true,
            selectedGeminiModel = geminiModel,
            adBlockMode = adBlockMode,
            adBlockEnabled = prefs[Keys.ADBLOCK_ENABLED] ?: false,
            replacedPackages = replacedList
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.openStoreDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDisableInsteadOfUninstall(enabled: Boolean) {
        context.openStoreDataStore.edit { it[Keys.DISABLE_INSTEAD_OF_UNINSTALL] = enabled }
    }

    suspend fun setAutoScanVirusTotal(enabled: Boolean) {
        context.openStoreDataStore.edit { it[Keys.AUTO_SCAN_VT] = enabled }
    }

    suspend fun setGeminiModel(model: GeminiModelOption) {
        context.openStoreDataStore.edit { it[Keys.GEMINI_MODEL] = model.modelId }
    }

    suspend fun setAdBlockMode(mode: AdBlockMode) {
        context.openStoreDataStore.edit { it[Keys.ADBLOCK_MODE] = mode.name }
    }

    suspend fun setAdBlockEnabled(enabled: Boolean) {
        context.openStoreDataStore.edit { it[Keys.ADBLOCK_ENABLED] = enabled }
    }

    suspend fun recordReplacedPackage(record: ReplacedPackageRecord) {
        context.openStoreDataStore.edit { prefs ->
            val current = prefs[Keys.REPLACED_PACKAGES_JSON]?.let { raw ->
                runCatching { json.decodeFromString<List<ReplacedPackageRecord>>(raw) }
                    .getOrDefault(emptyList())
            } ?: emptyList()
            val updated = current.filterNot { it.stockPackageName == record.stockPackageName } + record
            prefs[Keys.REPLACED_PACKAGES_JSON] = json.encodeToString(updated)
        }
    }

    suspend fun removeReplacedPackageRecord(stockPackageName: String) {
        context.openStoreDataStore.edit { prefs ->
            val current = prefs[Keys.REPLACED_PACKAGES_JSON]?.let { raw ->
                runCatching { json.decodeFromString<List<ReplacedPackageRecord>>(raw) }
                    .getOrDefault(emptyList())
            } ?: emptyList()
            val updated = current.filterNot { it.stockPackageName == stockPackageName }
            prefs[Keys.REPLACED_PACKAGES_JSON] = json.encodeToString(updated)
        }
    }
}
