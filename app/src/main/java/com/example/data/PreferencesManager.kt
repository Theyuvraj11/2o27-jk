package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.squadPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "squad_trip_prefs")

class PreferencesManager(private val context: Context) {
    private val appContext = context.applicationContext

    val snowEnabled: Flow<Boolean> = appContext.squadPrefsDataStore.data.map { prefs ->
        prefs[KEY_SNOW_ENABLED] ?: true
    }

    val notificationsEnabled: Flow<Boolean> = appContext.squadPrefsDataStore.data.map { prefs ->
        prefs[KEY_NOTIFS_ENABLED] ?: false
    }

    val tapBestScore: Flow<Int> = appContext.squadPrefsDataStore.data.map { prefs ->
        prefs[KEY_TAP_BEST_SCORE] ?: 0
    }

    suspend fun setSnowEnabled(enabled: Boolean) {
        appContext.squadPrefsDataStore.edit { it[KEY_SNOW_ENABLED] = enabled }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        appContext.squadPrefsDataStore.edit { it[KEY_NOTIFS_ENABLED] = enabled }
    }

    suspend fun updateTapBestScore(score: Int) {
        appContext.squadPrefsDataStore.edit { prefs ->
            val current = prefs[KEY_TAP_BEST_SCORE] ?: 0
            if (score > current) prefs[KEY_TAP_BEST_SCORE] = score
        }
    }

    suspend fun hasMilestoneBeenSent(key: String): Boolean {
        val prefs = appContext.squadPrefsDataStore.data.first()
        return prefs[KEY_SENT_MILESTONES]?.contains(key) == true
    }

    suspend fun markMilestoneSent(key: String) {
        appContext.squadPrefsDataStore.edit { prefs ->
            val updated = (prefs[KEY_SENT_MILESTONES] ?: emptySet()) + key
            prefs[KEY_SENT_MILESTONES] = updated
        }
    }

    private companion object {
        val KEY_SNOW_ENABLED = booleanPreferencesKey("snow_enabled")
        val KEY_NOTIFS_ENABLED = booleanPreferencesKey("notifications_enabled")
        val KEY_TAP_BEST_SCORE = intPreferencesKey("tap_best_score")
        val KEY_SENT_MILESTONES = stringSetPreferencesKey("sent_milestones")
    }
}
