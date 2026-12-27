package com.xos20.launcher

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.xos20.launcher.liquidglass.LiquidGlassPresets
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class XosUiAndThemeIntegrityTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun wallpaperThemeEngine_extractsFiveDistinctSwatchesAndSyncsStore() = runBlocking {
        val bmp = Bitmap.createBitmap(72, 72, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint()
        paint.color = 0xFFE11D48.toInt()
        canvas.drawRect(0f, 0f, 36f, 36f, paint)
        paint.color = 0xFFF59E0B.toInt()
        canvas.drawRect(36f, 0f, 72f, 36f, paint)
        paint.color = 0xFF10B981.toInt()
        canvas.drawRect(0f, 36f, 36f, 72f, paint)
        paint.color = 0xFF0EA5E9.toInt()
        canvas.drawRect(36f, 36f, 72f, 72f, paint)

        val extracted = XosWallpaperThemeEngine.extractThemeFromBitmap(bmp)
        assertEquals(5, extracted.swatches.size)
        assertEquals(5, extracted.swatches.distinct().size)

        val sp = context.getSharedPreferences("test_xos_theme_prefs", Context.MODE_PRIVATE)
        XosWallpaperThemeEngine.applyThemeToLiquidGlass(
            theme = extracted,
            sp = sp,
            sourceMode = 0,
            ctx = context
        )
        assertEquals(5, XosThemeStore.state.value.activePalette.size)
        assertEquals(extracted.swatches.first(), XosThemeStore.state.value.wallpaperAccentArgb)

        val manualPrimary = 0xFF7C3AED.toInt()
        val manualSecondary = 0xFFEC4899.toInt()
        XosWallpaperThemeEngine.applyManualColorTheme(
            primaryArgb = manualPrimary,
            secondaryArgb = manualSecondary,
            name = "Vivid Orchid",
            sp = sp,
            sourceMode = 2,
            ctx = context
        )
        assertEquals(5, XosThemeStore.state.value.activePalette.size)
        assertEquals(manualPrimary, XosThemeStore.state.value.wallpaperAccentArgb)
    }

    @Test
    fun popupGlassPalette_tintsLightModePopupsWithActiveAiThemePalette() {
        val warmPalette = listOf(
            Color(0xFFEA580C),
            Color(0xFFF59E0B),
            Color(0xFFFB7185),
            Color(0xFF10B981),
            Color(0xFF6366F1)
        )
        val lightPreset = LiquidGlassPresets.transparentAdaptive.copy(dark = false)
        val palette = computePopupGlassPalette(
            config = lightPreset,
            isLightWallpaper = true,
            reduceTransparency = false,
            increaseContrast = false,
            forceDarkSheet = false,
            themePalette = warmPalette
        )

        assertFalse(palette.isDarkSheet)
        assertTrue(palette.boostedBlurDp >= 32f)
        assertTrue(palette.scrimAlpha >= 0.80f)
        assertNotEquals(Color.White, palette.surfaceTop.copy(alpha = 1f))
        assertNotEquals(Color.White, palette.surfaceBottom.copy(alpha = 1f))
        assertTrue("Light AI-tinted sheet top should keep warm red bias", palette.surfaceTop.red >= palette.surfaceTop.blue)
        assertTrue("Light AI-tinted card should not be sterile pure white", palette.cardSurface.red < 0.999f || palette.cardSurface.blue < 0.999f)
    }

    @Test
    fun iosOriginalLiquidGlass_maintainsWaterDropletOptics() {
        val ios = LiquidGlassPresets.iosOriginal
        assertTrue("iOS droplet glass must stay crystal clear (blurDp <= 6f)", ios.blurDp <= 6f)
        assertTrue("iOS droplet glass needs visible edge dispersion", ios.chroma >= 0.12f)
        assertTrue("iOS droplet glass needs strong lens refraction", ios.strengthDp >= 22f)
        assertTrue("iOS droplet glass needs bright curved rim highlight", ios.rimAlpha >= 0.80f)
        assertTrue("iOS droplet glass needs glossy specular highlight", ios.specAlpha >= 0.50f)
    }

    @Test
    fun deviceMediaPure_normalizesAlbumIdsDatesStorageAndDirectories() {
        assertEquals("device_12345", XosDeviceMediaPure.sanitizeAlbumId("12345", "Camera"))
        assertEquals("device_whatsapp_images", XosDeviceMediaPure.sanitizeAlbumId(null, "WhatsApp Images"))
        assertEquals("device_camera", XosDeviceMediaPure.sanitizeAlbumId("   ", "   "))

        val validMs = 1_735_689_600_000L
        assertEquals(validMs, XosDeviceMediaPure.normalizeMediaDateMs(validMs, 0L, nowMs = 999L))
        assertEquals(1_735_689_600_000L, XosDeviceMediaPure.normalizeMediaDateMs(0L, 1_735_689_600L, nowMs = 999L))
        assertEquals(999L, XosDeviceMediaPure.normalizeMediaDateMs(0L, 0L, nowMs = 999L))

        assertEquals("32.0 GB / 128.0 GB", XosDeviceMediaPure.buildStorageSummaryLabel(32_000_000_000L, 128_000_000_000L))
        assertEquals("Internal Storage", XosDeviceMediaPure.buildStorageSummaryLabel(0L, 0L))

        val tempDir = File(context.cacheDir, "test_media_dir_filter").apply {
            deleteRecursively()
            mkdirs()
        }
        val dirAlpha = File(tempDir, "Camera").apply { mkdirs() }
        val hiddenFile = File(tempDir, ".nomedia").apply { writeText("") }
        val photoFile = File(tempDir, "img_01.jpg").apply { writeText("x") }

        val visibleOnly = XosDeviceMediaPure.filterDeviceDirectories(listOf(photoFile, hiddenFile, dirAlpha), showHidden = false)
        assertEquals(listOf("Camera", "img_01.jpg"), visibleOnly.map { it.name })

        val withHidden = XosDeviceMediaPure.filterDeviceDirectories(listOf(photoFile, hiddenFile, dirAlpha), showHidden = true)
        assertEquals(listOf("Camera", ".nomedia", "img_01.jpg"), withHidden.map { it.name })
        tempDir.deleteRecursively()
    }
}
