package com.bankflow.app.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "bankflow_prefs")

data class UserPrefs(
    val darkTheme: Boolean = false,
    val confirmationNotificationsEnabled: Boolean = true,
    val autoReconcileSelfTransfers: Boolean = true
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val CONFIRM_NOTIFS = booleanPreferencesKey("confirm_notifications")
        val AUTO_RECONCILE = booleanPreferencesKey("auto_reconcile_transfers")
    }

    val prefsFlow: Flow<UserPrefs> = context.dataStore.data.map { prefs ->
        UserPrefs(
            darkTheme = prefs[Keys.DARK_THEME] ?: false,
            confirmationNotificationsEnabled = prefs[Keys.CONFIRM_NOTIFS] ?: true,
            autoReconcileSelfTransfers = prefs[Keys.AUTO_RECONCILE] ?: true
        )
    }

    suspend fun setConfirmationNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.CONFIRM_NOTIFS] = enabled }
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setAutoReconcileSelfTransfers(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_RECONCILE] = enabled }
    }
}
