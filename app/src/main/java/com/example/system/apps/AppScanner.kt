package com.example.system.apps

import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import com.example.core.model.LauncherAppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AppScanner(private val context: Context) {

    private val packageManager: PackageManager = context.packageManager
    private val iconCache = object : LruCache<String, Bitmap>(100) {}

    suspend fun getInstalledApps(): List<LauncherAppInfo> = withContext(Dispatchers.IO) {
        val mainIntent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }

        val resolveInfos: List<ResolveInfo> = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            packageManager.queryIntentActivities(
                mainIntent,
                PackageManager.ResolveInfoFlags.of(0)
            )
        } else {
            @Suppress("DEPRECATION")
            packageManager.queryIntentActivities(mainIntent, 0)
        }

        val appList = mutableListOf<LauncherAppInfo>()

        for (info in resolveInfos) {
            val pkg = info.activityInfo.packageName
            // Don't show ourselves in our own app drawer unless user wants
            val activityName = info.activityInfo.name
            val label = info.loadLabel(packageManager).toString()

            val appInfo = info.activityInfo.applicationInfo
            val isSystem = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
            val category = resolveCategory(pkg, label, appInfo)

            var isAdaptive = false
            try {
                val drawable = info.loadIcon(packageManager)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && drawable is android.graphics.drawable.AdaptiveIconDrawable) {
                    isAdaptive = true
                }
            } catch (_: Exception) {}

            val bitmap = getOrLoadIcon(pkg, info)

            appList.add(
                LauncherAppInfo(
                    packageName = pkg,
                    activityName = activityName,
                    label = label,
                    iconBitmap = bitmap,
                    category = category,
                    isSystemApp = isSystem,
                    isAdaptive = isAdaptive
                )
            )
        }

        appList.sortedBy { it.label.lowercase() }
    }

    private fun getOrLoadIcon(pkg: String, info: ResolveInfo): Bitmap? {
        val cached = iconCache.get(pkg)
        if (cached != null) return cached

        return try {
            val drawable = info.loadIcon(packageManager)
            val bitmap = drawableToBitmap(drawable)
            if (bitmap != null) {
                iconCache.put(pkg, bitmap)
            }
            bitmap
        } catch (_: Exception) {
            null
        }
    }

    private fun drawableToBitmap(drawable: Drawable): Bitmap? {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return drawable.bitmap
        }
        val width = if (drawable.intrinsicWidth > 0) drawable.intrinsicWidth else 128
        val height = if (drawable.intrinsicHeight > 0) drawable.intrinsicHeight else 128
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    private fun resolveCategory(pkg: String, label: String, appInfo: ApplicationInfo): String {
        val lowerPkg = pkg.lowercase()
        val lowerLabel = label.lowercase()

        return when {
            lowerPkg.contains("whatsapp") || lowerPkg.contains("telegram") || lowerPkg.contains("discord") ||
            lowerPkg.contains("message") || lowerPkg.contains("dialer") || lowerPkg.contains("phone") ||
            lowerPkg.contains("contact") -> "Communication"

            lowerPkg.contains("youtube") || lowerPkg.contains("netflix") || lowerPkg.contains("spotify") ||
            lowerPkg.contains("music") || lowerPkg.contains("video") || lowerPkg.contains("tiktok") -> "Entertainment"

            lowerPkg.contains("setting") || lowerPkg.contains("calculator") || lowerPkg.contains("clock") ||
            lowerPkg.contains("file") || lowerPkg.contains("tool") -> "Tools"

            lowerPkg.contains("instagram") || lowerPkg.contains("facebook") || lowerPkg.contains("twitter") ||
            lowerPkg.contains("snapchat") || lowerPkg.contains("social") -> "Social"

            lowerPkg.contains("game") || lowerPkg.contains("roblox") || lowerPkg.contains("minecraft") -> "Games"

            lowerPkg.contains("doc") || lowerPkg.contains("sheet") || lowerPkg.contains("note") ||
            lowerPkg.contains("calendar") || lowerPkg.contains("mail") || lowerPkg.contains("gmail") -> "Productivity"

            lowerPkg.contains("health") || lowerPkg.contains("fit") ||
            lowerPkg.contains("track") -> "Health & Fitness"

            lowerPkg.contains("camera") || lowerPkg.contains("gallery") || lowerPkg.contains("photo") -> "Photos"

            lowerPkg.contains("pay") || lowerPkg.contains("bank") || lowerPkg.contains("wallet") -> "Finance"

            lowerPkg.contains("amazon") || lowerPkg.contains("shop") || lowerPkg.contains("flipkart") -> "Shopping"

            else -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    when (appInfo.category) {
                        ApplicationInfo.CATEGORY_AUDIO, ApplicationInfo.CATEGORY_VIDEO -> "Entertainment"
                        ApplicationInfo.CATEGORY_GAME -> "Games"
                        ApplicationInfo.CATEGORY_IMAGE -> "Photos"
                        ApplicationInfo.CATEGORY_SOCIAL -> "Social"
                        ApplicationInfo.CATEGORY_NEWS -> "Productivity"
                        ApplicationInfo.CATEGORY_MAPS -> "Tools"
                        ApplicationInfo.CATEGORY_PRODUCTIVITY -> "Productivity"
                        else -> "Other"
                    }
                } else {
                    "Other"
                }
            }
        }
    }
}
