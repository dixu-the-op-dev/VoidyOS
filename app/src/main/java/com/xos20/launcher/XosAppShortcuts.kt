package com.xos20.launcher

import android.content.Context
import android.content.pm.LauncherApps
import android.content.pm.ShortcutInfo
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Build
import android.os.Process
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.util.concurrent.ConcurrentHashMap

data class AppQuickShortcut(
    val id: String,
    val pkg: String,
    val label: String,
    val info: ShortcutInfo,
    val icon: ImageBitmap?
)

/**
 * Queries real system app shortcuts via LauncherApps (dynamic, manifest, pinned)
 * and launches them on tap from Home / Dock icon long-press menus.
 */
object XosAppShortcuts {
    private val cache = ConcurrentHashMap<String, List<AppQuickShortcut>>()

    fun invalidate(pkg: String? = null) {
        if (pkg == null) cache.clear() else cache.remove(pkg)
    }

    fun query(ctx: Context, pkg: String, limit: Int = 4): List<AppQuickShortcut> {
        if (pkg.isBlank() || pkg == ctx.packageName) return emptyList()
        cache[pkg]?.let { return it.take(limit) }

        val la = ctx.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps ?: return emptyList()
        val hasPerm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching { la.hasShortcutHostPermission() }.getOrDefault(false)
        } else true
        if (!hasPerm) return emptyList()

        val flags = LauncherApps.ShortcutQuery.FLAG_MATCH_DYNAMIC or
            LauncherApps.ShortcutQuery.FLAG_MATCH_MANIFEST or
            LauncherApps.ShortcutQuery.FLAG_MATCH_PINNED
        val q = LauncherApps.ShortcutQuery()
            .setPackage(pkg)
            .setQueryFlags(flags)

        val rawList: List<ShortcutInfo> = runCatching {
            la.getShortcuts(q, Process.myUserHandle())
        }.getOrNull().orEmpty()

        val mapped = rawList
            .asSequence()
            .filter { it.isEnabled }
            .sortedWith(
                compareByDescending<ShortcutInfo> { it.isDynamic }
                    .thenBy { it.rank }
            )
            .distinctBy { it.id }
            .take(limit)
            .map { si ->
                val label = (si.shortLabel ?: si.longLabel ?: si.id).toString().trim().ifEmpty { si.id }
                val iconBmp = runCatching {
                    val d: Drawable? = la.getShortcutIconDrawable(si, ctx.resources.displayMetrics.densityDpi)
                    d?.let { drawableToBitmap(it, 64) }?.asImageBitmap()
                }.getOrNull()
                AppQuickShortcut(
                    id = si.id,
                    pkg = pkg,
                    label = label,
                    info = si,
                    icon = iconBmp
                )
            }
            .toList()

        cache[pkg] = mapped
        return mapped
    }

    fun launch(ctx: Context, shortcut: AppQuickShortcut): Boolean {
        val la = ctx.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps ?: return false
        return runCatching {
            la.startShortcut(shortcut.info, null, null)
            true
        }.getOrDefault(false)
    }

    private fun drawableToBitmap(d: Drawable, px: Int): Bitmap {
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        d.setBounds(0, 0, px, px)
        d.draw(c)
        return bmp
    }
}
