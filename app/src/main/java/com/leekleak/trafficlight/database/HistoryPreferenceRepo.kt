package com.leekleak.trafficlight.database

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.leekleak.core.util.valueOfOrNull
import com.leekleak.trafficlight.model.AppManager
import com.leekleak.trafficlight.model.AppManager.Companion.allApp
import com.leekleak.trafficlight.ui.history.Timespan
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

private val Context.historyPreferences: DataStore<Preferences> by preferencesDataStore(name = "history")

class HistoryPreferenceRepo (
    private val context: Context,
    appManager: AppManager,
) {
    private val dataStore get() = context.historyPreferences
    private val data get() = dataStore.data

    val query1: Flow<UsageQuery> = data.map { prefs ->
        UsageQuery(
            dataType = prefs[QUERY1_TYPE]?.let { valueOfOrNull<DataType>(it) } ?: DataType.Mobile,
            dataDirection = prefs[QUERY1_DIRECTION]?.let { valueOfOrNull<DataDirection>(it) } ?: DataDirection.Bidirectional,
            dataUID = prefs[QUERY1_UID]?.let { appManager.getAppForUID(it) } ?: allApp,
            dataState = prefs[QUERY1_STATE]?.let { valueOfOrNull<DataState>(it) } ?: DataState.All,
        )
    }.distinctUntilChanged()
    val query2: Flow<UsageQuery> = data.map { prefs ->
        UsageQuery(
            dataType = prefs[QUERY2_TYPE]?.let { valueOfOrNull<DataType>(it) } ?: DataType.None,
            dataDirection = prefs[QUERY2_DIRECTION]?.let { valueOfOrNull<DataDirection>(it) } ?: DataDirection.Bidirectional,
            dataUID = prefs[QUERY2_UID]?.let { appManager.getAppForUID(it) } ?: allApp,
            dataState = prefs[QUERY2_STATE]?.let { valueOfOrNull<DataState>(it) } ?: DataState.All,
        )
    }.distinctUntilChanged()

    val timespan: Flow<Timespan> = data.map { prefs ->
        prefs[TIMESPAN]?.let { valueOfOrNull<Timespan>(it) } ?: Timespan.Day
    }.distinctUntilChanged()

    suspend fun saveQuery(n: Int, query: UsageQuery) {
        dataStore.edit { prefs ->
            val typeKey = if (n == 1) QUERY1_TYPE else QUERY2_TYPE
            val directionKey = if (n == 1) QUERY1_DIRECTION else QUERY2_DIRECTION
            val uidKey = if (n == 1) QUERY1_UID else QUERY2_UID
            val stateKey = if (n == 1) QUERY1_STATE else QUERY2_STATE
            prefs[typeKey] = query.dataType.name
            prefs[directionKey] = query.dataDirection.name
            prefs[uidKey] = query.dataUID.uid
            prefs[stateKey] = query.dataState.name
        }
    }

    suspend fun saveTimespan(timespan: Timespan) {
        dataStore.edit { it[TIMESPAN] = timespan.name }
    }

    private companion object {
        private val QUERY1_TYPE = stringPreferencesKey("query1_data_type")
        private val QUERY2_TYPE = stringPreferencesKey("query2_data_type")
        private val QUERY1_DIRECTION = stringPreferencesKey("query1_direction")
        private val QUERY2_DIRECTION = stringPreferencesKey("query2_direction")
        private val QUERY1_UID = intPreferencesKey("query1_uid")
        private val QUERY2_UID = intPreferencesKey("query2_uid")
        private val QUERY1_STATE = stringPreferencesKey("query1_state")
        private val QUERY2_STATE = stringPreferencesKey("query2_state")
        private val TIMESPAN = stringPreferencesKey("timespan")
    }
}