package com.example.ui.navigation

sealed interface Screen {
    data object Home : Screen
    data object Drawer : Screen
    data object AppLibrary : Screen
    data class FolderOpen(val id: Long) : Screen
    data object EditMode : Screen
    data object Settings : Screen
    data object Jarvis : Screen
    data object Folax : Screen
    data object WidgetPicker : Screen
    data object FeatureCenter : Screen
    data object CapabilityCenter : Screen
    data object Setup : Screen
}
