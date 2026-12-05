package com.vendetta.rinconcitoencantador

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.dataStore by preferencesDataStore("settings")

data class AppSettings(
    val url: String?,
    val timeoutSeconds: Int
)

object UrlDataStore {
    const val DEFAULT_TIMEOUT_SECONDS = 30
    const val MIN_TIMEOUT_SECONDS = 10
    const val MAX_TIMEOUT_SECONDS = 120

    private val URL_KEY = stringPreferencesKey("saved_url")
    private val TIMEOUT_KEY = intPreferencesKey("connect_timeout_seconds")

    fun normalizeUrl(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val hasScheme = trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        return if (hasScheme) trimmed else "http://$trimmed"
    }

    suspend fun saveSettings(context: Context, url: String, timeoutSeconds: Int) {
        val normalized = normalizeUrl(url)
        val timeout = timeoutSeconds.coerceIn(MIN_TIMEOUT_SECONDS, MAX_TIMEOUT_SECONDS)
        context.dataStore.edit { prefs ->
            prefs[URL_KEY] = normalized
            prefs[TIMEOUT_KEY] = timeout
        }
    }

    fun getSettings(context: Context): Flow<AppSettings> = context.dataStore.data.map { prefs ->
        val timeout = prefs[TIMEOUT_KEY] ?: DEFAULT_TIMEOUT_SECONDS
        AppSettings(
            url = prefs[URL_KEY]?.takeIf { it.isNotBlank() },
            timeoutSeconds = timeout.coerceIn(MIN_TIMEOUT_SECONDS, MAX_TIMEOUT_SECONDS)
        )
    }
}
