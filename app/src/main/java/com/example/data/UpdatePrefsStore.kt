package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.updateDataStore by preferencesDataStore(name = "run360_update_prefs")

data class UpdatePrefsState(
    val lastCheckMs: Long = 0L,
    val dismissedVersion: String = "",
)

class UpdatePrefsStore(private val context: Context) {

    private val keyLastCheck = longPreferencesKey("last_update_check_ms")
    private val keyDismissedVersion = stringPreferencesKey("dismissed_update_version")

    val state: Flow<UpdatePrefsState> = context.updateDataStore.data.map { prefs ->
        UpdatePrefsState(
            lastCheckMs = prefs[keyLastCheck] ?: 0L,
            dismissedVersion = prefs[keyDismissedVersion].orEmpty(),
        )
    }

    suspend fun recordCheck(nowMs: Long = System.currentTimeMillis()) {
        context.updateDataStore.edit { prefs ->
            prefs[keyLastCheck] = nowMs
        }
    }

    suspend fun dismissVersion(version: String) {
        context.updateDataStore.edit { prefs ->
            prefs[keyDismissedVersion] = version.trim()
        }
    }
}
