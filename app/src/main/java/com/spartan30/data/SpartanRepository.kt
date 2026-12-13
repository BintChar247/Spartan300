package com.spartan30.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.spartanStore: DataStore<Preferences> by preferencesDataStore(name = "spartan30")

data class SpartanSettings(
    val lowImpact: Boolean = false,
    val audioEnabled: Boolean = true,
    val hapticEnabled: Boolean = true,
    val quickWorkSec: Int = 40,
    val quickRestSec: Int = 20,
    val quickRounds: Int = 8,
)

/** Local-only persistence (Jetpack DataStore Preferences). Nothing leaves the device. */
class SpartanRepository private constructor(context: Context) {
    private val store = context.applicationContext.spartanStore

    private object Keys {
        val LOW_IMPACT = booleanPreferencesKey("low_impact")
        val AUDIO = booleanPreferencesKey("audio_enabled")
        val HAPTIC = booleanPreferencesKey("haptic_enabled")
        val QUICK_WORK = intPreferencesKey("quick_work_sec")
        val QUICK_REST = intPreferencesKey("quick_rest_sec")
        val QUICK_ROUNDS = intPreferencesKey("quick_rounds")
        val HISTORY = stringPreferencesKey("history_v1")
    }

    val settings: Flow<SpartanSettings> = store.data.map { p ->
        SpartanSettings(
            lowImpact = p[Keys.LOW_IMPACT] ?: false,
            audioEnabled = p[Keys.AUDIO] ?: true,
            hapticEnabled = p[Keys.HAPTIC] ?: true,
            quickWorkSec = p[Keys.QUICK_WORK] ?: 40,
            quickRestSec = p[Keys.QUICK_REST] ?: 20,
            quickRounds = p[Keys.QUICK_ROUNDS] ?: 8,
        )
    }

    /** Newest first. */
    val history: Flow<List<HistoryEntry>> = store.data.map { p ->
        HistoryCodec.decode(p[Keys.HISTORY]).sortedByDescending { it.timestampMs }
    }

    suspend fun setLowImpact(value: Boolean) = store.edit { it[Keys.LOW_IMPACT] = value }
    suspend fun setAudio(value: Boolean) = store.edit { it[Keys.AUDIO] = value }
    suspend fun setHaptic(value: Boolean) = store.edit { it[Keys.HAPTIC] = value }

    suspend fun setQuickTimer(workSec: Int, restSec: Int, rounds: Int) = store.edit {
        it[Keys.QUICK_WORK] = workSec
        it[Keys.QUICK_REST] = restSec
        it[Keys.QUICK_ROUNDS] = rounds
    }

    suspend fun addHistory(entry: HistoryEntry) = store.edit { p ->
        val list = HistoryCodec.decode(p[Keys.HISTORY]) + entry
        p[Keys.HISTORY] = HistoryCodec.encode(list.takeLast(MAX_HISTORY))
    }

    suspend fun clearHistory() = store.edit { it.remove(Keys.HISTORY) }

    companion object {
        private const val MAX_HISTORY = 1000

        @Volatile
        private var instance: SpartanRepository? = null

        fun get(context: Context): SpartanRepository =
            instance ?: synchronized(this) {
                instance ?: SpartanRepository(context).also { instance = it }
            }
    }
}
