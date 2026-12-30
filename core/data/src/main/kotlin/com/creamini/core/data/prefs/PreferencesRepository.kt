package com.creamini.core.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.creamini.core.model.AppPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private val Context.creaminiDataStore: DataStore<Preferences> by preferencesDataStore(name = "creamini_prefs")

@Singleton
class PreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context,
    private val json: Json
) {
    private val prefsJsonKey = stringPreferencesKey("app_preferences_json")

    val preferencesFlow: Flow<AppPreferences> = context.creaminiDataStore.data.map { prefs ->
        val raw = prefs[prefsJsonKey]
        decodeSafely(raw)
    }

    suspend fun current(): AppPreferences = preferencesFlow.first()

    /**
     * One-time lossless preference migration when upgrading from v0.1.0 (no prefsSchemaVersion field)
     * to v0.1.1+:
     * - Preserves all user settings (theme, WebDAV, fonts, language, security, holiday JSON, etc.).
     * - Updates old default compressInsertedImages=true -> false once when upgrading from v0.1.0.
     * - Marks lastSeenVersionCode=1 for upgraders (existing persisted prefs without lastSeenVersionCode)
     *   so the v0.1.1 changelog sheet appears cleanly without forcing a destructive reset.
     */
    suspend fun ensureMigrated() {
        context.creaminiDataStore.edit { prefs ->
            val raw = prefs[prefsJsonKey]
            if (raw.isNullOrBlank()) return@edit
            val isLegacyV010 = !raw.contains("\"prefsSchemaVersion\"")
            val current = decodeSafely(raw)
            if (isLegacyV010 || current.prefsSchemaVersion < CURRENT_PREFS_SCHEMA_VERSION) {
                val migrated = current.copy(
                    compressInsertedImages = if (isLegacyV010) false else current.compressInsertedImages,
                    lastSeenVersionCode = if (isLegacyV010 && current.lastSeenVersionCode == 0) 1 else current.lastSeenVersionCode,
                    prefsSchemaVersion = CURRENT_PREFS_SCHEMA_VERSION
                )
                prefs[prefsJsonKey] = json.encodeToString(migrated)
            }
        }
    }

    suspend fun update(transform: (AppPreferences) -> AppPreferences) {
        context.creaminiDataStore.edit { prefs ->
            val existing = decodeSafely(prefs[prefsJsonKey])
            val updated = transform(existing).copy(prefsSchemaVersion = CURRENT_PREFS_SCHEMA_VERSION)
            prefs[prefsJsonKey] = json.encodeToString(updated)
        }
    }

    private fun decodeSafely(raw: String?): AppPreferences {
        if (raw.isNullOrBlank()) return AppPreferences()
        return runCatching { json.decodeFromString<AppPreferences>(raw) }.getOrDefault(AppPreferences())
    }

    companion object {
        const val CURRENT_PREFS_SCHEMA_VERSION = 2
    }
}
