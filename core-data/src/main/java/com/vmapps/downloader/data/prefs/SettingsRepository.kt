package com.vmapps.downloader.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "vm_downloader_prefs")

data class AppSettings(
    val wifiOnly: Boolean = false,
    val chargingOnly: Boolean = false,
    val autoResumeOnBoot: Boolean = true,
    val sortByType: Boolean = true,
    val boostMode: Boolean = false,
    val browserAdBlock: Boolean = true,
    val browserPrivateMode: Boolean = false,
    val darkTheme: Boolean = true,
    val themeVariant: String = "MIDNIGHT_CYAN",
    val userShutdown: Boolean = false,
    val language: String = "hi"
)

class SettingsRepository(private val context: Context) {

    private object Keys {
        val WIFI_ONLY = booleanPreferencesKey("wifi_only")
        val CHARGING_ONLY = booleanPreferencesKey("charging_only")
        val AUTO_RESUME_ON_BOOT = booleanPreferencesKey("auto_resume_on_boot")
        val SORT_BY_TYPE = booleanPreferencesKey("sort_by_type")
        val BOOST_MODE = booleanPreferencesKey("boost_mode")
        val BROWSER_AD_BLOCK = booleanPreferencesKey("browser_ad_block")
        val BROWSER_PRIVATE_MODE = booleanPreferencesKey("browser_private_mode")
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val THEME_VARIANT = stringPreferencesKey("theme_variant")
        val USER_SHUTDOWN = booleanPreferencesKey("user_shutdown")
        val LANGUAGE = stringPreferencesKey("language")
    }

    val settings: Flow<AppSettings> = context.dataStore.data.map { prefs ->
        AppSettings(
            wifiOnly = prefs[Keys.WIFI_ONLY] ?: false,
            chargingOnly = prefs[Keys.CHARGING_ONLY] ?: false,
            autoResumeOnBoot = prefs[Keys.AUTO_RESUME_ON_BOOT] ?: true,
            sortByType = prefs[Keys.SORT_BY_TYPE] ?: true,
            boostMode = prefs[Keys.BOOST_MODE] ?: false,
            browserAdBlock = prefs[Keys.BROWSER_AD_BLOCK] ?: true,
            browserPrivateMode = prefs[Keys.BROWSER_PRIVATE_MODE] ?: false,
            darkTheme = prefs[Keys.DARK_THEME] ?: true,
            themeVariant = prefs[Keys.THEME_VARIANT] ?: "MIDNIGHT_CYAN",
            userShutdown = prefs[Keys.USER_SHUTDOWN] ?: false,
            language = prefs[Keys.LANGUAGE] ?: "hi"
        )
    }

    suspend fun setWifiOnly(enabled: Boolean) { context.dataStore.edit { it[Keys.WIFI_ONLY] = enabled } }
    suspend fun setChargingOnly(enabled: Boolean) { context.dataStore.edit { it[Keys.CHARGING_ONLY] = enabled } }
    suspend fun setAutoResumeOnBoot(enabled: Boolean) { context.dataStore.edit { it[Keys.AUTO_RESUME_ON_BOOT] = enabled } }
    suspend fun setSortByType(enabled: Boolean) { context.dataStore.edit { it[Keys.SORT_BY_TYPE] = enabled } }
    suspend fun setBoostMode(enabled: Boolean) { context.dataStore.edit { it[Keys.BOOST_MODE] = enabled } }
    suspend fun setBrowserAdBlock(enabled: Boolean) { context.dataStore.edit { it[Keys.BROWSER_AD_BLOCK] = enabled } }
    suspend fun setBrowserPrivateMode(enabled: Boolean) { context.dataStore.edit { it[Keys.BROWSER_PRIVATE_MODE] = enabled } }
    suspend fun setDarkTheme(enabled: Boolean) { context.dataStore.edit { it[Keys.DARK_THEME] = enabled } }
    suspend fun setThemeVariant(variant: String) { context.dataStore.edit { it[Keys.THEME_VARIANT] = variant; it[Keys.DARK_THEME] = variant != "DAYLIGHT" } }
    suspend fun setUserShutdown(shutdown: Boolean) { context.dataStore.edit { it[Keys.USER_SHUTDOWN] = shutdown } }
    suspend fun setLanguage(lang: String) { context.dataStore.edit { it[Keys.LANGUAGE] = lang } }
}
