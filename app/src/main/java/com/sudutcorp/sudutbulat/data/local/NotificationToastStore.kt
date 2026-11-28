package com.sudutcorp.sudutbulat.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import java.io.IOException

private const val MAX_STORED_TOAST_IDS = 300

private val Context.notificationToastDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "notification_toast_prefs"
)

interface NotificationToastStore {
    fun observeShownToastIds(scopeKey: String): Flow<Set<String>>
    suspend fun markToastsShown(scopeKey: String, ids: Set<String>)
}

class DataStoreNotificationToastStore(
    context: Context
) : NotificationToastStore {

    private val dataStore = context.applicationContext.notificationToastDataStore

    private fun keyFor(scopeKey: String): Preferences.Key<Set<String>> {
        val sanitized = scopeKey.trim().lowercase().replace(Regex("[^a-z0-9_]+"), "_").ifBlank { "default" }
        return stringSetPreferencesKey("shown_toast_ids_$sanitized")
    }

    override fun observeShownToastIds(scopeKey: String): Flow<Set<String>> {
        val prefKey = keyFor(scopeKey)
        return dataStore.data
            .catch { e ->
                if (e is IOException) emit(emptyPreferences()) else throw e
            }
            .map { prefs -> prefs[prefKey].orEmpty() }
    }

    override suspend fun markToastsShown(scopeKey: String, ids: Set<String>) {
        val cleanIds = ids.filter { it.isNotBlank() }
        if (cleanIds.isEmpty()) return
        val prefKey = keyFor(scopeKey)
        dataStore.edit { prefs ->
            val current = prefs[prefKey].orEmpty()
            val merged = (current + cleanIds).toList()
            // Cap stored history to avoid unbounded growth in preferences file.
            prefs[prefKey] = if (merged.size > MAX_STORED_TOAST_IDS) {
                merged.takeLast(MAX_STORED_TOAST_IDS).toSet()
            } else {
                merged.toSet()
            }
        }
    }
}

class InMemoryNotificationToastStore : NotificationToastStore {
    private val store = MutableStateFlow<Map<String, Set<String>>>(emptyMap())

    override fun observeShownToastIds(scopeKey: String): Flow<Set<String>> =
        store.map { it[scopeKey].orEmpty() }

    override suspend fun markToastsShown(scopeKey: String, ids: Set<String>) {
        val cleanIds = ids.filter { it.isNotBlank() }
        if (cleanIds.isEmpty()) return
        store.update { current ->
            val existing = current[scopeKey].orEmpty()
            current + (scopeKey to (existing + cleanIds))
        }
    }
}
