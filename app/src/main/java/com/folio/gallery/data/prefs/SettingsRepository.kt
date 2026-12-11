package com.folio.gallery.data.prefs

import android.content.Context
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.store by preferencesDataStore("folio_settings")

/** themeMode: 0 = system, 1 = dark (default), 2 = light. quality: 0 fast, 1 balanced, 2 sharp. */
data class AppSettings(
    val themeMode: Int = 1,
    val accent: Int = 0,
    val columns: Int = 3,
    val quality: Int = 1,
    val animations: Boolean = true,
    val haptics: Boolean = true,
    val sortNewest: Boolean = true,
    val discordPresence: Boolean = true,
    /** Show the open photo/video file name on Discord. Private album items are never shown regardless. */
    val discordFileNames: Boolean = true,
)

object Keys {
    val themeMode = intPreferencesKey("theme_mode")
    val accent = intPreferencesKey("accent")
    val columns = intPreferencesKey("columns")
    val quality = intPreferencesKey("quality")
    val animations = booleanPreferencesKey("animations")
    val haptics = booleanPreferencesKey("haptics")
    val sortNewest = booleanPreferencesKey("sort_newest")
    val discordPresence = booleanPreferencesKey("discord_presence")
    val discordFileNames = booleanPreferencesKey("discord_file_names")
}

class SettingsRepository(private val context: Context) {
    val flow: Flow<AppSettings> = context.store.data.map { p ->
        val d = AppSettings()
        AppSettings(
            themeMode = p[Keys.themeMode] ?: d.themeMode,
            accent = p[Keys.accent] ?: d.accent,
            columns = (p[Keys.columns] ?: d.columns).coerceIn(2, 6),
            quality = p[Keys.quality] ?: d.quality,
            animations = p[Keys.animations] ?: d.animations,
            haptics = p[Keys.haptics] ?: d.haptics,
            sortNewest = p[Keys.sortNewest] ?: d.sortNewest,
            discordPresence = p[Keys.discordPresence] ?: d.discordPresence,
            discordFileNames = p[Keys.discordFileNames] ?: d.discordFileNames,
        )
    }

    suspend fun <T> set(key: Preferences.Key<T>, value: T) {
        context.store.edit { it[key] = value }
    }
}
