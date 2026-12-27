package com.example.system.utils

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationManagerCompat

object SystemTeleportHelper {

    /**
     * Checks if notification listener access is enabled for this app.
     */
    fun isNotificationAccessGranted(context: Context): Boolean {
        val enabledPackages = NotificationManagerCompat.getEnabledListenerPackages(context)
        return enabledPackages.contains(context.packageName)
    }

    /**
     * Teleports the user directly to the Notification Access listener settings page.
     */
    fun openNotificationAccessSettings(context: Context): Boolean {
        val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        return safeStartActivity(context, intent)
    }

    /**
     * Teleports the user directly to the System Navigation / Gesture Navigation settings page
     * so they can hide the 3-button navigation bar and use gesture navigation or hide the bar.
     */
    fun openGestureNavigationSettings(context: Context): Boolean {
        // List of vendor and Android standard intents to open Gesture / Navigation bar settings
        val candidateIntents = listOf(
            // Android 10+ standard gesture navigation settings
            Intent("android.settings.GESTURE_NAVIGATION_SETTINGS"),
            Intent("android.settings.SYSTEM_GESTURE_SETTINGS"),
            // Common OEM/AOSP component intents
            Intent().setComponent(ComponentName("com.android.settings", "com.android.settings.gestures.SystemNavigationGestureSettings")),
            Intent().setComponent(ComponentName("com.android.settings", "com.android.settings.Settings\$SystemNavigationGestureSettingsActivity")),
            // Transsion / Infinix / Tecno (XOS / HiOS) custom gesture settings
            Intent().setComponent(ComponentName("com.transsion.systemupdate", "com.transsion.gestures.GestureNavigationActivity")),
            Intent("com.transsion.gesture.navigation"),
            // MIUI / HyperOS / ColorOS gesture settings
            Intent("android.settings.FULL_SCREEN_DISPLAY"),
            Intent("com.miui.fullscreen.navigation"),
            // Fallback to Display or General Settings
            Intent(Settings.ACTION_DISPLAY_SETTINGS),
            Intent(Settings.ACTION_SETTINGS)
        )

        for (intent in candidateIntents) {
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
            if (safeStartActivity(context, intent)) {
                return true
            }
        }
        return false
    }

    /**
     * Opens the default home launcher chooser or settings.
     */
    fun openDefaultHomeSettings(context: Context): Boolean {
        val intents = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            listOf(
                Intent(Settings.ACTION_HOME_SETTINGS),
                Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS),
                Intent(Settings.ACTION_SETTINGS)
            )
        } else {
            listOf(
                Intent(Settings.ACTION_HOME_SETTINGS),
                Intent(Settings.ACTION_SETTINGS)
            )
        }

        for (intent in intents) {
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK
            if (safeStartActivity(context, intent)) {
                return true
            }
        }
        return false
    }

    /**
     * Checks if this launcher is currently set as the default home app.
     */
    fun isDefaultLauncher(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val rm = context.getSystemService(android.app.role.RoleManager::class.java)
            if (rm != null && rm.isRoleHeld(android.app.role.RoleManager.ROLE_HOME)) {
                return true
            }
        }
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
        }
        val resolveInfo = context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
        return resolveInfo?.activityInfo?.packageName == context.packageName
    }

    private fun safeStartActivity(context: Context, intent: Intent): Boolean {
        return try {
            if (intent.resolveActivity(context.packageManager) != null || intent.component != null) {
                context.startActivity(intent)
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }
}
