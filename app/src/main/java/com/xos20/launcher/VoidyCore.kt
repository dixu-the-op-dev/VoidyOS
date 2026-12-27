package com.xos20.launcher

import android.app.ActivityManager
import android.content.Context
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidglass.LiquidGlassPerformance
import com.xos20.launcher.perf.LagGuard
import com.xos20.launcher.perf.LagLevel

enum class SmartGlassTier(val profileIndex: Int, val label: String, val summary: String) {
    ULTRA(0, "Ultra", "Full optical refraction, caustics & highest blur clarity"),
    BALANCED(1, "Balanced", "Crisp Liquid Glass tuned for sustained smooth frame times"),
    LITE(2, "Lite", "Low-RAM adaptive glass (<= 3 GB) & lightweight compositing"),
    ADAPTIVE(3, "Adaptive", "Dynamic LagGuard + thermal auto-scaling");

    companion object {
        fun fromProfile(index: Int): SmartGlassTier =
            entries.firstOrNull { it.profileIndex == index } ?: ADAPTIVE
    }
}

data class FlushReport(
    val freedCacheBytes: Long,
    val iconCacheCleared: Boolean,
    val wallpaperBlurCleared: Boolean,
    val availRamMbAfter: Long
)

/**
 * Voidy Core: low-RAM adaptive performance orchestrator, Smart Glass Tier controller,
 * and on-demand memory/cache flush utility.
 */
object VoidyCore {

    fun resolvePhysicalRamGb(ctx: Context): Float {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 0f
        val mi = ActivityManager.MemoryInfo()
        runCatching { am.getMemoryInfo(mi) }
        return if (mi.totalMem > 0L) mi.totalMem / (1024f * 1024f * 1024f) else 0f
    }

    fun resolveAvailRamMb(ctx: Context): Long {
        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager ?: return 0L
        val mi = ActivityManager.MemoryInfo()
        runCatching { am.getMemoryInfo(mi) }
        return mi.availMem / (1024L * 1024L)
    }

    fun autoTierForRam(ctx: Context): SmartGlassTier {
        val ramGb = resolvePhysicalRamGb(ctx)
        // Devices with <= 3 GB physical RAM (typically reporting ~2.6-3.1 GB) auto-select LITE
        return if (ramGb in 0.1f..3.5f) {
            SmartGlassTier.LITE
        } else {
            val recommended = LiquidGlassPerformance.optimizeForDevice(ctx)
            SmartGlassTier.fromProfile(recommended)
        }
    }

    fun applyTier(ctx: Context, cfg: Cfg, tier: SmartGlassTier) {
        cfg.perfProfile.set(tier.profileIndex)
        val glassSp = ctx.getSharedPreferences("xos_liquid_glass", Context.MODE_PRIVATE)
        LiquidGlassManager.updatePerfProfile(tier.profileIndex, glassSp, ctx)
        when (tier) {
            SmartGlassTier.ULTRA -> LagGuard.setManualOverride(ctx, LagLevel.Full)
            SmartGlassTier.LITE -> LagGuard.setManualOverride(ctx, LagLevel.Light)
            SmartGlassTier.BALANCED -> LagGuard.setManualOverride(ctx, LagLevel.NoCaustics)
            SmartGlassTier.ADAPTIVE -> LagGuard.setManualOverride(ctx, null)
        }
    }

    fun autoApplyRecommendedTier(ctx: Context, cfg: Cfg): SmartGlassTier {
        val tier = autoTierForRam(ctx)
        applyTier(ctx, cfg, tier)
        return tier
    }

    fun forceFlush(ctx: Context, icons: IconStore? = null): FlushReport {
        val beforeBytes = XosDiagnosticsReader.dirSize(ctx.cacheDir) + XosDiagnosticsReader.dirSize(ctx.codeCacheDir)
        runCatching { XosDiagnosticsReader.clearDirContents(ctx.cacheDir) }
        runCatching { XosDiagnosticsReader.clearDirContents(ctx.codeCacheDir) }
        if (icons != null) {
            icons.clear()
        } else {
            XosIconPipeline.clear()
        }
        WallpaperStore.clearTransientCaches()
        com.xos20.launcher.perf.WallpaperBlurCache.clear()
        XosDepthPipeline.clearMemoryCache()
        val afterBytes = XosDiagnosticsReader.dirSize(ctx.cacheDir) + XosDiagnosticsReader.dirSize(ctx.codeCacheDir)
        runCatching { System.gc() }
        return FlushReport(
            freedCacheBytes = (beforeBytes - afterBytes).coerceAtLeast(0L),
            iconCacheCleared = true,
            wallpaperBlurCleared = true,
            availRamMbAfter = resolveAvailRamMb(ctx)
        )
    }
}
