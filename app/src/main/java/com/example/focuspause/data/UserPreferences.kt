package com.example.focuspause.data

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class UserPreferences(private val dataStore: DataStore<Preferences>) {
    
    companion object {
        val BLOCKED_APPS = stringSetPreferencesKey("blocked_apps")
        val PAUSE_DURATION = intPreferencesKey("pause_duration")
    }
    
    val blockedApps: Flow<Set<String>> = dataStore.data.map { preferences ->
        preferences[BLOCKED_APPS] ?: emptySet()
    }
    
    val pauseDuration: Flow<Int> = dataStore.data.map { preferences ->
        preferences[PAUSE_DURATION] ?: 15 // Default 15 minutes
    }
    
    suspend fun updateBlockedApps(apps: Set<String>) {
        dataStore.edit { preferences ->
            preferences[BLOCKED_APPS] = apps
        }
    }
    
    suspend fun updatePauseDuration(duration: Int) {
        dataStore.edit { preferences ->
            preferences[PAUSE_DURATION] = duration
        }
    }
}
