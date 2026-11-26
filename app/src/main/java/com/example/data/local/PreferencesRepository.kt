package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.AppThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "local_photos_prefs")

class PreferencesRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val GRID_COLUMNS = intPreferencesKey("grid_columns")
        val LOCKED_PIN_HASH = stringPreferencesKey("locked_pin_hash")
    }

    val themeMode: Flow<AppThemeMode> = context.dataStore.data.map { prefs ->
        val stored = prefs[Keys.THEME_MODE]
        AppThemeMode.entries.find { it.name == stored } ?: AppThemeMode.SYSTEM
    }

    val gridColumns: Flow<Int> = context.dataStore.data.map { prefs ->
        (prefs[Keys.GRID_COLUMNS] ?: 3).coerceIn(2, 5)
    }

    val hasLockedPin: Flow<Boolean> = context.dataStore.data.map { prefs ->
        !prefs[Keys.LOCKED_PIN_HASH].isNullOrBlank()
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setGridColumns(columns: Int) {
        context.dataStore.edit { it[Keys.GRID_COLUMNS] = columns.coerceIn(2, 5) }
    }

    suspend fun setLockedPin(pin: String) {
        val hash = sha256(pin)
        context.dataStore.edit { it[Keys.LOCKED_PIN_HASH] = hash }
    }

    suspend fun verifyLockedPin(pin: String): Boolean {
        var matched = false
        context.dataStore.edit { prefs ->
            val stored = prefs[Keys.LOCKED_PIN_HASH]
            matched = stored != null && stored == sha256(pin)
        }
        return matched
    }

    suspend fun clearLockedPin() {
        context.dataStore.edit { it.remove(Keys.LOCKED_PIN_HASH) }
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
}
