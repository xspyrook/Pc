package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppLanguage
import com.example.model.NetworkMode
import com.example.model.PerformanceProfile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.Locale

private val Context.dataStore by preferencesDataStore(name = "pc_emulator_settings")

data class EmulatorSettings(
    val language: AppLanguage = if (Locale.getDefault().language == "ar") AppLanguage.ARABIC else AppLanguage.ARABIC,
    val pureBlackTheme: Boolean = true,
    val defaultProfile: PerformanceProfile = PerformanceProfile.BALANCED,
    val defaultNetworkMode: NetworkMode = NetworkMode.USER_NAT,
    val customQemuPath: String = "",
    val defaultVncHost: String = "127.0.0.1",
    val defaultVncPort: Int = 5901,
    val sharedFolderUri: String = ""
)

class SettingsDataStore(private val context: Context) {

    private object Keys {
        val LANGUAGE = stringPreferencesKey("language")
        val PURE_BLACK = booleanPreferencesKey("pure_black")
        val PROFILE = stringPreferencesKey("perf_profile")
        val NETWORK_MODE = stringPreferencesKey("network_mode")
        val CUSTOM_QEMU_PATH = stringPreferencesKey("custom_qemu_path")
        val VNC_HOST = stringPreferencesKey("vnc_host")
        val VNC_PORT = intPreferencesKey("vnc_port")
        val SHARED_URI = stringPreferencesKey("shared_folder_uri")
    }

    val settingsFlow: Flow<EmulatorSettings> = context.dataStore.data.map { prefs ->
        val defaultLang = if (Locale.getDefault().language == "en") AppLanguage.ENGLISH else AppLanguage.ARABIC
        val langCode = prefs[Keys.LANGUAGE] ?: defaultLang.code
        EmulatorSettings(
            language = if (langCode == AppLanguage.ENGLISH.code) AppLanguage.ENGLISH else AppLanguage.ARABIC,
            pureBlackTheme = prefs[Keys.PURE_BLACK] ?: true,
            defaultProfile = prefs[Keys.PROFILE]?.let {
                runCatching { PerformanceProfile.valueOf(it) }.getOrNull()
            } ?: PerformanceProfile.BALANCED,
            defaultNetworkMode = prefs[Keys.NETWORK_MODE]?.let {
                runCatching { NetworkMode.valueOf(it) }.getOrNull()
            } ?: NetworkMode.USER_NAT,
            customQemuPath = prefs[Keys.CUSTOM_QEMU_PATH] ?: "",
            defaultVncHost = prefs[Keys.VNC_HOST] ?: "127.0.0.1",
            defaultVncPort = prefs[Keys.VNC_PORT] ?: 5901,
            sharedFolderUri = prefs[Keys.SHARED_URI] ?: ""
        )
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.dataStore.edit { it[Keys.LANGUAGE] = language.code }
    }

    suspend fun setPureBlackTheme(enabled: Boolean) {
        context.dataStore.edit { it[Keys.PURE_BLACK] = enabled }
    }

    suspend fun setPerformanceProfile(profile: PerformanceProfile) {
        context.dataStore.edit { it[Keys.PROFILE] = profile.name }
    }

    suspend fun setNetworkMode(mode: NetworkMode) {
        context.dataStore.edit { it[Keys.NETWORK_MODE] = mode.name }
    }

    suspend fun setCustomQemuPath(path: String) {
        context.dataStore.edit { it[Keys.CUSTOM_QEMU_PATH] = path }
    }

    suspend fun setVncEndpoint(host: String, port: Int) {
        context.dataStore.edit {
            it[Keys.VNC_HOST] = host
            it[Keys.VNC_PORT] = port
        }
    }

    suspend fun setSharedFolderUri(uri: String) {
        context.dataStore.edit { it[Keys.SHARED_URI] = uri }
    }
}
