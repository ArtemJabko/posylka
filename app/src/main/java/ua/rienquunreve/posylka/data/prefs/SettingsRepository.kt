package ua.rienquunreve.posylka.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import ua.rienquunreve.posylka.domain.model.Carrier
import ua.rienquunreve.posylka.domain.model.ThemeMode

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColors: Boolean = false,
    val notificationsEnabled: Boolean = true,
    val syncIntervalMinutes: Int = 60,
    val novaPoshtaApiKey: String = "",
    val ukrposhtaToken: String = "",
    val meestToken: String = "",
) {
    fun tokenFor(carrier: Carrier): String = when (carrier) {
        Carrier.NOVA_POSHTA -> novaPoshtaApiKey
        Carrier.UKRPOSHTA -> ukrposhtaToken
        Carrier.MEEST -> meestToken
        Carrier.UNKNOWN -> ""
    }
}

private val Context.posylkaSettingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "posylka_settings",
)

class SettingsRepository(private val dataStore: DataStore<Preferences>) {

    constructor(context: Context) : this(context.applicationContext.posylkaSettingsDataStore)

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLORS = booleanPreferencesKey("dynamic_colors")
        val NOTIFICATIONS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val SYNC_INTERVAL_MINUTES = intPreferencesKey("sync_interval_minutes")
        val NOVA_POSHTA_API_KEY = stringPreferencesKey("nova_poshta_api_key")
        val UKRPOSHTA_TOKEN = stringPreferencesKey("ukrposhta_token")
        val MEEST_TOKEN = stringPreferencesKey("meest_token")
    }

    val settings: Flow<AppSettings> = dataStore.data.map { prefs ->
        AppSettings(
            themeMode = ThemeMode.fromName(prefs[Keys.THEME_MODE]),
            dynamicColors = prefs[Keys.DYNAMIC_COLORS] ?: false,
            notificationsEnabled = prefs[Keys.NOTIFICATIONS_ENABLED] ?: true,
            syncIntervalMinutes = (prefs[Keys.SYNC_INTERVAL_MINUTES] ?: 60).coerceAtLeast(MIN_SYNC_INTERVAL_MINUTES),
            novaPoshtaApiKey = prefs[Keys.NOVA_POSHTA_API_KEY].orEmpty(),
            ukrposhtaToken = prefs[Keys.UKRPOSHTA_TOKEN].orEmpty(),
            meestToken = prefs[Keys.MEEST_TOKEN].orEmpty(),
        )
    }

    suspend fun current(): AppSettings = settings.first()

    suspend fun setThemeMode(mode: ThemeMode) {
        dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColors(enabled: Boolean) {
        dataStore.edit { it[Keys.DYNAMIC_COLORS] = enabled }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        dataStore.edit { it[Keys.NOTIFICATIONS_ENABLED] = enabled }
    }

    suspend fun setSyncIntervalMinutes(minutes: Int) {
        val clamped = minutes.coerceAtLeast(MIN_SYNC_INTERVAL_MINUTES)
        dataStore.edit { it[Keys.SYNC_INTERVAL_MINUTES] = clamped }
    }

    suspend fun setNovaPoshtaApiKey(apiKey: String) {
        dataStore.edit { it[Keys.NOVA_POSHTA_API_KEY] = apiKey.trim() }
    }

    suspend fun setUkrposhtaToken(token: String) {
        dataStore.edit { it[Keys.UKRPOSHTA_TOKEN] = token.trim() }
    }

    suspend fun setMeestToken(token: String) {
        dataStore.edit { it[Keys.MEEST_TOKEN] = token.trim() }
    }

    companion object {
        const val MIN_SYNC_INTERVAL_MINUTES = 15
    }
}
