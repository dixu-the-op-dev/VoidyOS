package com.xos20.launcher

import android.app.Application
import android.graphics.Color as AndroidColor
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DepthAlignmentAndTrackerTest {

    @Test
    fun computeCropOverlayPlacement_matchesContentScaleCropAndParallax() {
        // 1000x1000 source image displayed inside a 1080x2400 full-screen box via ContentScale.Crop
        // scale = max(1080/1000, 2400/1000) = 2.4 -> drawSize = 2400x2400, centered X offset = (1080-2400)/2 = -660
        val wallBounds = Rect(0f, 0f, 1080f, 2400f)
        val placement = computeCropOverlayPlacement(
            cutoutWidth = 1000,
            cutoutHeight = 1000,
            wallBoundsInRoot = wallBounds,
            hostPosInRoot = Offset(120f, 300f),
            parallaxOffset = Offset(14f, -8f)
        )
        assertEquals(IntSize(2400, 2400), placement.dstSize)
        assertEquals(IntOffset(-660 - 120 + 14, 0 - 300 - 8), placement.dstOffset)
    }

    @Test
    fun maskStats_fromFullFloatMask_projectsWithCenterCrop() {
        // Wide 2000x1000 mask centered into a 1000x1000 portrait window (scale = max(1000/2000, 1000/1000) = 1.0)
        // Left/right margins x < 500 or x >= 1500 are cropped out of the window!
        val w = 2000
        val h = 1000
        val fullMask = FloatArray(w * h)
        // Paint left cropped-off edge [0..450] (should NOT show inside window!)
        for (y in 0 until h) {
            val row = y * w
            for (x in 0 until 450) fullMask[row + x] = 1f
            // Paint dead center inside visible window [800..1200, 200..800]
            if (y in 200 until 800) {
                for (x in 800 until 1200) fullMask[row + x] = 1f
            }
        }
        val stats = MaskStats.fromFullFloatMask(fullMask, w, h, windowW = 1000, windowH = 1000)
        // Top-left inside visible window (cropped past x=500) must have ~0 coverage, NOT cropped-off left stripe
        assertEquals(0f, stats.coverage(Rect(20f, 20f, 200f, 200f)), 0.02f)
        // Center of visible window (maps to x=800..1200 in 2000px mask -> 300..700 in 1000px window)
        assertTrue(stats.coverage(Rect(350f, 300f, 650f, 700f)) > 0.92f)
    }

    @Test
    fun cleanSubjectCutoutAlphaMask_removesTopCloudsSoftHazeAndCornerFoliage() {
        val w = 100
        val h = 200
        val pixels = IntArray(w * h)

        // 1. Center character silhouette (opaque emerald/navy block at center x=35..65, y=45..135)
        for (y in 45..135) {
            for (x in 35..65) {
                pixels[y * w + x] = AndroidColor.argb(255, 24, 96, 82)
            }
        }
        // 2. Top desaturated bright sky/cloud fringe (yNorm < 0.36, bright R=235 G=242 B=248)
        for (y in 5..35) {
            for (x in 20..80) {
                pixels[y * w + x] = AndroidColor.argb(240, 235, 242, 248)
            }
        }
        // 3. Soft semi-transparent cloud haze (alpha < 0.38 -> 80/255 = 0.31)
        for (y in 60..90) {
            for (x in 5..25) {
                pixels[y * w + x] = AndroidColor.argb(80, 180, 200, 220)
            }
        }
        // 4. Lower-left yellow foliage/flower bleed (yNorm >= 0.60 -> y=130..185, x=2..22)
        for (y in 130..185) {
            for (x in 2..22) {
                pixels[y * w + x] = AndroidColor.argb(255, 230, 195, 40)
            }
        }

        val cleaned = DepthV3Processor.cleanSubjectCutoutAlphaMask(pixels, w, h)
        // Core character pixel stays intact
        assertTrue(cleaned[90 * w + 50] > 0.90f)
        // Top sky/cloud pixel cleared
        assertEquals(0f, cleaned[20 * w + 50], 0.001f)
        // Low-alpha haze cleared
        assertEquals(0f, cleaned[75 * w + 15], 0.001f)
        // Lower-left flower/grass bleed cleared
        assertEquals(0f, cleaned[160 * w + 10], 0.001f)

        // Wide connected central subject (e.g., supercar fender extending to x=8..92 at y=130..165) must NOT be sliced off
        val carPixels = IntArray(w * h)
        for (y in 115..165) {
            for (x in 8..92) {
                carPixels[y * w + x] = AndroidColor.argb(255, 195, 200, 210)
            }
        }
        val cleanedCar = DepthV3Processor.cleanSubjectCutoutAlphaMask(carPixels, w, h)
        assertTrue(cleanedCar[140 * w + 15] > 0.90f)
        assertTrue(cleanedCar[140 * w + 85] > 0.90f)
    }

    @Test
    fun packageInstallTracker_suppressesStaticStagedNinetyPercentSessionsUntilRealDelta() {
        val ctx = ApplicationProvider.getApplicationContext<Application>()
        val tracker = PackageInstallTracker(ctx)

        // Initial OEM staged/deferred session at 0.90f on already-installed Gemini/ChatGPT must NOT emit progress
        tracker.ingestInitialSession(sessionId = 101, pkg = "com.google.android.apps.bard", isActive = true, progress = 0.90f)
        assertTrue(tracker.progress.value.isEmpty())

        // Non-progress metadata updates (onBadgingChanged / onCreated) at 0.90f must also stay suppressed
        tracker.processSessionEvent(sessionId = 102, pkg = "com.openai.chatgpt", isActive = true, progress = 0.90f, fromProgressCallback = false)
        assertFalse(tracker.progress.value.containsKey("com.openai.chatgpt"))

        // If the same session receives the exact same 0.90f on onProgressChanged without moving, stay suppressed
        tracker.processSessionEvent(sessionId = 101, pkg = "com.google.android.apps.bard", isActive = true, progress = 0.90f, fromProgressCallback = true)
        assertFalse(tracker.progress.value.containsKey("com.google.android.apps.bard"))

        // When a real active download progresses from 0.25f -> 0.52f via callbacks, it IS shown and then cleared on finish
        tracker.processSessionEvent(sessionId = 103, pkg = "com.example.downloading", isActive = true, progress = 0.25f, fromProgressCallback = true)
        assertEquals(0.25f, tracker.progress.value["com.example.downloading"] ?: -1f, 0.001f)
        tracker.processSessionEvent(sessionId = 103, pkg = "com.example.downloading", isActive = false, progress = 1.0f, fromProgressCallback = true)
        assertFalse(tracker.progress.value.containsKey("com.example.downloading"))
    }

    @Test
    fun dynamicBarVisibility_hiddenInAppDrawerAndEditMode_allowedInBarStudio() {
        // Hidden in App Drawer
        assertFalse(
            isLauncherDynamicBarAllowed(
                isDeviceLocked = false,
                isBarEditing = false,
                isPanelVisible = false,
                isHomeScreen = false,
                isHomeEditOrSelection = false,
                isDrawerOrDragging = true,
                hasMenuOrDialogOrOverlay = false,
                isImeVisible = false,
                isBarStudioOpen = false
            )
        )
        // Hidden in Home Edit Mode
        assertFalse(
            isLauncherDynamicBarAllowed(
                isDeviceLocked = false,
                isBarEditing = false,
                isPanelVisible = false,
                isHomeScreen = true,
                isHomeEditOrSelection = true,
                isDrawerOrDragging = false,
                hasMenuOrDialogOrOverlay = false,
                isImeVisible = false,
                isBarStudioOpen = false
            )
        )
        // Shown cleanly inside Bar Studio preview
        assertTrue(
            isLauncherDynamicBarAllowed(
                isDeviceLocked = false,
                isBarEditing = false,
                isPanelVisible = false,
                isHomeScreen = false,
                isHomeEditOrSelection = false,
                isDrawerOrDragging = false,
                hasMenuOrDialogOrOverlay = false,
                isImeVisible = false,
                isBarStudioOpen = true
            )
        )
    }
}
