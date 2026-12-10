package com.sudutcorp.sudutbulat.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException

private const val MAX_STORED_PUSHED_IDS = 300

private val Context.pushNotificationDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "push_notification_prefs"
)

data class AnomalyAlertState(
    val lastAlertedCount: Int = 0,
    val lastLatestId: String? = null
)

interface PushNotificationStore {
    suspend fun getPushedIds(scopeKey: String): Set<String>
    suspend fun markPushed(scopeKey: String, ids: Set<String>)
    suspend fun getAnomalyAlertState(scopeKey: String): AnomalyAlertState
    suspend fun saveAnomalyAlertState(scopeKey: String, state: AnomalyAlertState)
}

class DataStorePushNotificationStore(
    context: Context
) : PushNotificationStore {

    private val dataStore = context.applicationContext.pushNotificationDataStore

    private fun sanitize(scopeKey: String): String =
        scopeKey.trim().lowercase().replace(Regex("[^a-z0-9_]+"), "_").ifBlank { "default" }

    private fun pushedIdsKey(scopeKey: String) =
        stringSetPreferencesKey("pushed_notif_ids_${sanitize(scopeKey)}")

    private fun anomalyCountKey(scopeKey: String) =
        intPreferencesKey("anomaly_alert_count_${sanitize(scopeKey)}")

    private fun anomalyLatestIdKey(scopeKey: String) =
        stringPreferencesKey("anomaly_alert_latest_id_${sanitize(scopeKey)}")

    private suspend fun readPrefs(): Preferences = dataStore.data
        .catch { e ->
            if (e is IOException) emit(emptyPreferences()) else throw e
        }
        .first()

    override suspend fun getPushedIds(scopeKey: String): Set<String> {
        return readPrefs()[pushedIdsKey(scopeKey)].orEmpty()
    }

    override suspend fun markPushed(scopeKey: String, ids: Set<String>) {
        val cleanIds = ids.filter { it.isNotBlank() }
        if (cleanIds.isEmpty()) return
        val key = pushedIdsKey(scopeKey)
        dataStore.edit { prefs ->
            val merged = (prefs[key].orEmpty() + cleanIds).toList()
            prefs[key] = if (merged.size > MAX_STORED_PUSHED_IDS) {
                merged.takeLast(MAX_STORED_PUSHED_IDS).toSet()
            } else {
                merged.toSet()
            }
        }
    }

    override suspend fun getAnomalyAlertState(scopeKey: String): AnomalyAlertState {
        val prefs = readPrefs()
        return AnomalyAlertState(
            lastAlertedCount = prefs[anomalyCountKey(scopeKey)] ?: 0,
            lastLatestId = prefs[anomalyLatestIdKey(scopeKey)]?.ifBlank { null }
        )
    }

    override suspend fun saveAnomalyAlertState(scopeKey: String, state: AnomalyAlertState) {
        val countKey = anomalyCountKey(scopeKey)
        val latestIdKey = anomalyLatestIdKey(scopeKey)
        dataStore.edit { prefs ->
            prefs[countKey] = state.lastAlertedCount
            val latest = state.lastLatestId
            if (latest.isNullOrBlank()) {
                prefs.remove(latestIdKey)
            } else {
                prefs[latestIdKey] = latest
            }
        }
    }
}

class InMemoryPushNotificationStore : PushNotificationStore {
    private val mutex = Mutex()
    private val pushedByScope = mutableMapOf<String, Set<String>>()
    private val anomalyByScope = mutableMapOf<String, AnomalyAlertState>()

    override suspend fun getPushedIds(scopeKey: String): Set<String> = mutex.withLock {
        pushedByScope[scopeKey].orEmpty()
    }

    override suspend fun markPushed(scopeKey: String, ids: Set<String>) {
        val cleanIds = ids.filter { it.isNotBlank() }
        if (cleanIds.isEmpty()) return
        mutex.withLock {
            val existing = pushedByScope[scopeKey].orEmpty()
            pushedByScope[scopeKey] = existing + cleanIds
        }
    }

    override suspend fun getAnomalyAlertState(scopeKey: String): AnomalyAlertState = mutex.withLock {
        anomalyByScope[scopeKey] ?: AnomalyAlertState()
    }

    override suspend fun saveAnomalyAlertState(scopeKey: String, state: AnomalyAlertState) {
        mutex.withLock {
            anomalyByScope[scopeKey] = state
        }
    }
}
