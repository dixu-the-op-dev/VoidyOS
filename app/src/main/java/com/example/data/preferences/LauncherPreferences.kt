package com.example.data.preferences

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

val Context.dataStore by preferencesDataStore(name = "xos_launcher_preferences")

class LauncherPreferences(private val context: Context) {

    private object Keys {
        val GRID_ROWS = intPreferencesKey("grid_rows")
        val GRID_COLS = intPreferencesKey("grid_cols")
        val ICON_SHAPE = stringPreferencesKey("icon_shape")
        val ICON_SIZE = floatPreferencesKey("icon_size")
        val SHOW_LABELS = booleanPreferencesKey("show_labels")
        val DOCK_STYLE = stringPreferencesKey("dock_style")
        val GLASS_INTENSITY = stringPreferencesKey("glass_intensity")
        val SELECTED_WALLPAPER = stringPreferencesKey("selected_wallpaper")
        val DYNAMIC_ISLAND_ENABLED = booleanPreferencesKey("dynamic_island_enabled")
        val DYNAMIC_BUBBLE_ENABLED = booleanPreferencesKey("dynamic_bubble_enabled")
        val FOLAX_API_KEY = stringPreferencesKey("folax_api_key")
        val JOY_CONNECT_DEVICE_NAME = stringPreferencesKey("joy_connect_device_name")
        val ACCENT_COLOR_INDEX = intPreferencesKey("accent_color_index")
        val SETUP_COMPLETED = booleanPreferencesKey("setup_completed")
        val IMMERSIVE_NAV_BAR = booleanPreferencesKey("immersive_nav_bar")
    }

    val gridRowsFlow: Flow<Int> = context.dataStore.data.map { it[Keys.GRID_ROWS] ?: 6 }
    val gridColsFlow: Flow<Int> = context.dataStore.data.map { it[Keys.GRID_COLS] ?: 4 }
    val iconShapeFlow: Flow<String> = context.dataStore.data.map { it[Keys.ICON_SHAPE] ?: "SQUIRCLE" }
    val iconSizeFlow: Flow<Float> = context.dataStore.data.map { it[Keys.ICON_SIZE] ?: 1.0f }
    val showLabelsFlow: Flow<Boolean> = context.dataStore.data.map { it[Keys.SHOW_LABELS] ?: true }
    val dockStyleFlow: Flow<String> = context.dataStore.data.map { it[Keys.DOCK_STYLE] ?: "TRANSLUCENT" }
    val glassIntensityFlow: Flow<String> = context.dataStore.data.map { it[Keys.GLASS_INTENSITY] ?: "HIGH" }
    val selectedWallpaperFlow: Flow<String> = context.dataStore.data.map { it[Keys.SELECTED_WALLPAPER] ?: "wp_aurora_nebula" }

    // Dynamic Island & Dynamic Bubble
    val dynamicIslandEnabledFlow: Flow<Boolean> = context.dataStore.data.map { it[Keys.DYNAMIC_ISLAND_ENABLED] ?: true }
    val dynamicBubbleEnabledFlow: Flow<Boolean> = context.dataStore.data.map { it[Keys.DYNAMIC_BUBBLE_ENABLED] ?: true }

    // Setup & Navigation Bar
    val setupCompletedFlow: Flow<Boolean> = context.dataStore.data.map { it[Keys.SETUP_COMPLETED] ?: false }
    val immersiveNavBarFlow: Flow<Boolean> = context.dataStore.data.map { it[Keys.IMMERSIVE_NAV_BAR] ?: true }

    // Folax AI
    val folaxApiKeyFlow: Flow<String> = context.dataStore.data.map { it[Keys.FOLAX_API_KEY] ?: "" }

    // Joy Connect
    val joyConnectDeviceNameFlow: Flow<String> = context.dataStore.data.map { it[Keys.JOY_CONNECT_DEVICE_NAME] ?: "Infinix XOS 2.0" }

    suspend fun setGrid(rows: Int, cols: Int) {
        context.dataStore.edit {
            it[Keys.GRID_ROWS] = rows
            it[Keys.GRID_COLS] = cols
        }
    }

    suspend fun setIconShape(shape: String) {
        context.dataStore.edit { it[Keys.ICON_SHAPE] = shape }
    }

    suspend fun setIconSize(size: Float) {
        context.dataStore.edit { it[Keys.ICON_SIZE] = size }
    }

    suspend fun setShowLabels(show: Boolean) {
        context.dataStore.edit { it[Keys.SHOW_LABELS] = show }
    }

    suspend fun setDockStyle(style: String) {
        context.dataStore.edit { it[Keys.DOCK_STYLE] = style }
    }

    suspend fun setGlassIntensity(intensity: String) {
        context.dataStore.edit { it[Keys.GLASS_INTENSITY] = intensity }
    }

    suspend fun setSelectedWallpaper(wallpaper: String) {
        context.dataStore.edit { it[Keys.SELECTED_WALLPAPER] = wallpaper }
    }

    suspend fun setDynamicIslandEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DYNAMIC_ISLAND_ENABLED] = enabled }
    }

    suspend fun setDynamicBubbleEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.DYNAMIC_BUBBLE_ENABLED] = enabled }
    }

    suspend fun setSetupCompleted(completed: Boolean) {
        context.dataStore.edit { it[Keys.SETUP_COMPLETED] = completed }
    }

    suspend fun setImmersiveNavBar(immersive: Boolean) {
        context.dataStore.edit { it[Keys.IMMERSIVE_NAV_BAR] = immersive }
    }

    suspend fun setFolaxApiKey(key: String) {
        context.dataStore.edit { it[Keys.FOLAX_API_KEY] = key }
    }

    suspend fun setJoyConnectDeviceName(name: String) {
        context.dataStore.edit { it[Keys.JOY_CONNECT_DEVICE_NAME] = name }
    }
}
