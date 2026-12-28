package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.security.SecureRandom
import android.util.Base64

private val Context.pinDataStore by preferencesDataStore(name = "coach_don_pin_prefs")

data class PinState(
    val pinEnabled: Boolean = false,
    val pinHash: String = "",
    val pinSalt: String = "",
    val lastActiveMs: Long = 0L,
)

class PinLockStore(private val context: Context) {

    private val keyEnabled = booleanPreferencesKey("pin_enabled")
    private val keyHash = stringPreferencesKey("pin_hash")
    private val keySalt = stringPreferencesKey("pin_salt")
    private val keyLastActive = longPreferencesKey("last_active_ms")

    val state: Flow<PinState> = context.pinDataStore.data.map { prefs ->
        PinState(
            pinEnabled = prefs[keyEnabled] ?: false,
            pinHash = prefs[keyHash] ?: "",
            pinSalt = prefs[keySalt] ?: "",
            lastActiveMs = prefs[keyLastActive] ?: 0L,
        )
    }

    suspend fun setPin(pin: String) {
        val saltBytes = ByteArray(16)
        SecureRandom().nextBytes(saltBytes)
        val salt = Base64.encodeToString(saltBytes, Base64.NO_WRAP)
        val hash = hashPin(pin, salt)
        context.pinDataStore.edit { prefs ->
            prefs[keyEnabled] = true
            prefs[keySalt] = salt
            prefs[keyHash] = hash
            prefs[keyLastActive] = System.currentTimeMillis()
        }
    }

    suspend fun disablePin() {
        context.pinDataStore.edit { prefs ->
            prefs[keyEnabled] = false
            prefs[keyHash] = ""
            prefs[keySalt] = ""
        }
    }

    suspend fun verifyPin(pin: String): Boolean {
        val current = state.first()
        if (!current.pinEnabled || current.pinHash.isBlank() || current.pinSalt.isBlank()) return true
        val matches = hashPin(pin, current.pinSalt) == current.pinHash
        if (matches) {
            recordActivity()
        }
        return matches
    }

    suspend fun recordActivity(nowMs: Long = System.currentTimeMillis()) {
        context.pinDataStore.edit { prefs ->
            prefs[keyLastActive] = nowMs
        }
    }

    fun shouldLock(pinState: PinState, nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!pinState.pinEnabled || pinState.pinHash.isBlank()) return false
        if (pinState.lastActiveMs == 0L) return true
        return (nowMs - pinState.lastActiveMs) >= IDLE_TIMEOUT_MS
    }

    private fun hashPin(pin: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest("$salt:$pin".toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(bytes, Base64.NO_WRAP)
    }

    companion object {
        const val IDLE_TIMEOUT_MS = 5L * 60L * 1000L // 5 minutes idle lock
    }
}
