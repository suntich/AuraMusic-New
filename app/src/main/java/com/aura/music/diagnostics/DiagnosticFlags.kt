package com.aura.music.diagnostics

import android.content.Context
import androidx.datastore.preferences.preferencesDataStore
import androidx.datastore.preferences.core.*
import kotlinx.coroutines.flow.*
import java.io.IOException

private val Context.debugStore by preferencesDataStore("diagnostic_flags")
enum class DebugFlag { FRAME_OVERLAY, RECORD_JANK }
fun Context.flag(flag: DebugFlag): Flow<Boolean> = debugStore.data.catch { if(it is IOException) emit(emptyPreferences()) else throw it }.map { it[booleanPreferencesKey(flag.name)] ?: false }.distinctUntilChanged()
suspend fun Context.setFlag(flag:DebugFlag, value:Boolean) { debugStore.edit { it[booleanPreferencesKey(flag.name)] = value } }
