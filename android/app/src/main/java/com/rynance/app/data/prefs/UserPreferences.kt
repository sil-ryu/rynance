package com.rynance.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException

private val Context.rynanceDataStore: DataStore<Preferences> by preferencesDataStore(name = "rynance_prefs")

/** Session token, server address override and small bits of worker state, in DataStore. */
class UserPreferences(
    context: Context,
    private val defaultBaseUrl: String,
) {
    private val store = context.applicationContext.rynanceDataStore

    private object Keys {
        val TOKEN = stringPreferencesKey("auth_token")
        val USER_NAME = stringPreferencesKey("user_name")
        val BASE_URL = stringPreferencesKey("base_url_override")
        val LAST_LOW_ALERT_DATE = stringPreferencesKey("last_low_safe_spend_alert")
    }

    private val data: Flow<Preferences> = store.data.catch { e ->
        if (e is IOException) emit(emptyPreferences()) else throw e
    }

    val token: Flow<String?> = data.map { it[Keys.TOKEN] }.distinctUntilChanged()

    val userName: Flow<String?> = data.map { it[Keys.USER_NAME] }.distinctUntilChanged()

    /** User-entered server address, or null when using the build default. */
    val baseUrlOverride: Flow<String?> = data.map { it[Keys.BASE_URL] }.distinctUntilChanged()

    val effectiveBaseUrl: Flow<String> = baseUrlOverride.map { override ->
        override?.takeIf { it.isNotBlank() } ?: defaultBaseUrl
    }

    val buildDefaultBaseUrl: String get() = defaultBaseUrl

    suspend fun currentToken(): String? = token.first()

    suspend fun saveSession(token: String, userName: String) {
        store.edit {
            it[Keys.TOKEN] = token
            it[Keys.USER_NAME] = userName
        }
    }

    suspend fun clearSession() {
        store.edit {
            it.remove(Keys.TOKEN)
            it.remove(Keys.USER_NAME)
        }
    }

    /** Pass null (or blank) to go back to the build default. */
    suspend fun setBaseUrlOverride(url: String?) {
        store.edit {
            if (url.isNullOrBlank()) it.remove(Keys.BASE_URL) else it[Keys.BASE_URL] = url
        }
    }

    suspend fun lastLowAlertDate(): String? = data.first()[Keys.LAST_LOW_ALERT_DATE]

    suspend fun setLastLowAlertDate(isoDate: String) {
        store.edit { it[Keys.LAST_LOW_ALERT_DATE] = isoDate }
    }
}
