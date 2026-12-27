package com.xos20.launcher

import com.xos20.launcher.jarvis.JarvisSecurityStore
import com.xos20.launcher.jarvis.JarvisWakeMatcher
import com.xos20.launcher.liquidglass.LiquidGlassPresets
import com.xos20.launcher.liquidglass.computeSingleColorGlassVeil
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure JVM JUnit4 tests covering core optical presets, Dynamic Bar lifecycle & cutout geometry,
 * strict launcher Dynamic Bar visibility rules, and Jarvis Charon/wake defaults.
 */
class XosCoreLogicUnitTest {

    @Test
    fun liquidGlassPresets_haveDistinctOpticalBehaviorsAndCarouselSync() {
        assertEquals(2, LiquidGlassPresets.studioCarousel9.size)
        val ios = LiquidGlassPresets.studioCarousel9[0].second
        val pixel = LiquidGlassPresets.studioCarousel9[1].second

        assertFalse(ios.dark)
        assertFalse(pixel.dark)

        assertTrue(ios.blurDp < pixel.blurDp)
        assertTrue(ios.specAlpha > pixel.specAlpha)
        assertTrue(ios.chroma > pixel.chroma)
        assertTrue(ios.strengthDp > pixel.strengthDp)
        assertTrue(pixel.tint.alpha > ios.tint.alpha)

        LiquidGlassPresets.studioCarousel9.forEachIndexed { idx, (_, cfg) ->
            assertEquals(idx, LiquidGlassPresets.resolveCarouselIndexForConfig(cfg))
        }

        val (topLight, _) = computeSingleColorGlassVeil(0.12f, 0.30f, darkGlass = false, opacity = 1f)
        assertTrue(topLight.red > 0.9f && topLight.green > 0.9f && topLight.blue > 0.9f)
        assertTrue(topLight.alpha > 0.05f)
    }

    @Test
    fun dynamicBarLifecycleAndCutoutPlacement_workAcrossAllStates() {
        val safeArea = computeXosSafeArea(
            statusTopDp = 34f,
            navBottomDp = 24f,
            safeLeftDp = 0f,
            safeRightDp = 0f,
            cutoutTopDp = 12f,
            cutoutLeftDp = 0f,
            cutoutRightDp = 0f,
            screenWidthDp = 412f,
            cutoutRectsLeftPx = listOf(Triple(190f, 222f, 38f)),
            cutoutBottomMaxDp = 38f
        )
        val placement = BarPlacement(yDp = 10f)

        assertEquals(12f, computeDynamicBarTopOffsetDp(safeArea, placement, DynamicBarLifecycleState.IDLE), 0.01f)
        assertEquals(12f, computeDynamicBarTopOffsetDp(safeArea, placement, DynamicBarLifecycleState.RETURNING_TO_IDLE), 0.01f)
        assertEquals(46f, computeDynamicBarTopOffsetDp(safeArea, placement, DynamicBarLifecycleState.TEMPORARY_NOTIFICATION), 0.01f)
        assertEquals(46f, computeDynamicBarTopOffsetDp(safeArea, placement, DynamicBarLifecycleState.PERSISTENT_ACTIVITY), 0.01f)
        assertEquals(46f, computeDynamicBarTopOffsetDp(safeArea, placement, DynamicBarLifecycleState.EXPANDED), 0.01f)

        val passive = BarCard("n1", "notif", BarKind.ALERT, 20, "Ping", "Body", isLive = false, isPassiveEvent = true, isPersistentActivity = false)
        val active = BarCard("torch_on", "torch", BarKind.SYSTEM, 78, "Flashlight On", "Tap to turn off", isLive = true, isPassiveEvent = false, isPersistentActivity = true)

        assertEquals(DynamicBarLifecycleState.IDLE, resolveDynamicBarLifecycleState(DynamicBarState(), wasVisible = false, dismissedAction = false))
        assertEquals(DynamicBarLifecycleState.RETURNING_TO_IDLE, resolveDynamicBarLifecycleState(DynamicBarState(), wasVisible = true, dismissedAction = false))
        assertEquals(DynamicBarLifecycleState.DISMISSED, resolveDynamicBarLifecycleState(DynamicBarState(), wasVisible = true, dismissedAction = true))
        assertEquals(DynamicBarLifecycleState.TEMPORARY_NOTIFICATION, resolveDynamicBarLifecycleState(DynamicBarState(listOf(passive), DynamicBarMode.PEEK), wasVisible = false, dismissedAction = false))
        assertEquals(DynamicBarLifecycleState.PERSISTENT_ACTIVITY, resolveDynamicBarLifecycleState(DynamicBarState(listOf(active), DynamicBarMode.PEEK), wasVisible = false, dismissedAction = false))
        assertEquals(DynamicBarLifecycleState.EXPANDED, resolveDynamicBarLifecycleState(DynamicBarState(listOf(active), DynamicBarMode.EXPANDED), wasVisible = true, dismissedAction = false))
    }

    @Test
    fun dynamicBarVisibilityRules_restrictToHomePanelAndEditor() {
        assertTrue(isLauncherDynamicBarAllowed(false, false, false, true, false, false, false, false))
        assertTrue(isLauncherDynamicBarAllowed(false, false, true, true, false, false, false, false))
        assertTrue(isLauncherDynamicBarAllowed(false, true, false, false, false, false, false, false))

        assertFalse(isLauncherDynamicBarAllowed(false, false, false, false, false, false, false, false)) // Non-home (App Drawer / Settings)
        assertFalse(isLauncherDynamicBarAllowed(false, false, false, true, true, false, false, false))  // Home Edit / Selection
        assertFalse(isLauncherDynamicBarAllowed(false, false, false, true, false, true, false, false))  // Drawer Dragging
        assertFalse(isLauncherDynamicBarAllowed(false, false, false, true, false, false, true, false))  // Menu / Dialog / Folder / Overlay
        assertFalse(isLauncherDynamicBarAllowed(true, false, false, true, false, false, false, false))  // Lock Screen
        assertFalse(isLauncherDynamicBarAllowed(false, false, false, true, false, false, false, true))  // IME keyboard
    }

    @Test
    fun jarvisDefaults_areCharonVoiceAndAccurateWakeMatcher() {
        assertEquals("Charon", JarvisSecurityStore.DEFAULT_VOICE_NAME)
        assertTrue(JarvisWakeMatcher.matches("Hey Jarvis turn on flashlight"))
        assertEquals("turn on flashlight", JarvisWakeMatcher.extractCommandAfterWakeWord("Hey Jarvis, turn on flashlight"))
    }

    @Test
    fun deviceAdoptionLogic_classifiesFilesParsesFlagsAndFormatsDates() {
        assertEquals(XosFileCategory.FOLDER, XosAdoptionPureLogic.classifyFileCategory("DCIM", "vnd.android.document/directory", isDirectory = true))
        assertEquals(XosFileCategory.IMAGE, XosAdoptionPureLogic.classifyFileCategory("vacation.heic", "application/octet-stream"))
        assertEquals(XosFileCategory.VIDEO, XosAdoptionPureLogic.classifyFileCategory("clip.mp4", "video/mp4"))
        assertEquals(XosFileCategory.AUDIO, XosAdoptionPureLogic.classifyFileCategory("memo.m4a", "audio/mp4"))
        assertEquals(XosFileCategory.CODE, XosAdoptionPureLogic.classifyFileCategory("Theme.kt", "text/plain"))
        assertEquals(XosFileCategory.DOCUMENT, XosAdoptionPureLogic.classifyFileCategory("report.pdf", "application/pdf"))
        assertEquals(XosFileCategory.ARCHIVE, XosAdoptionPureLogic.classifyFileCategory("bundle.zip", "application/zip"))
        assertEquals(XosFileCategory.APK, XosAdoptionPureLogic.classifyFileCategory("build.apk", "application/vnd.android.package-archive"))
        assertEquals(XosFileCategory.OTHER, XosAdoptionPureLogic.classifyFileCategory("blob.bin", "application/octet-stream"))

        assertEquals("Internal Storage", XosAdoptionPureLogic.deriveFriendlyTreeLabel("primary:", null))
        assertEquals("Download", XosAdoptionPureLogic.deriveFriendlyTreeLabel("primary:Download", null))
        assertEquals("Camera", XosAdoptionPureLogic.deriveFriendlyTreeLabel("primary:DCIM/Camera", null))
        assertEquals("SD_Archive", XosAdoptionPureLogic.deriveFriendlyTreeLabel("1A2B-3C4D:Work/SD_Archive", null))

        val caps = XosAdoptionPureLogic.parseSafDocumentFlags(
            android.provider.DocumentsContract.Document.FLAG_SUPPORTS_DELETE or
                android.provider.DocumentsContract.Document.FLAG_SUPPORTS_WRITE or
                android.provider.DocumentsContract.Document.FLAG_DIR_SUPPORTS_CREATE
        )
        assertTrue(caps.canDelete)
        assertFalse(caps.canRename)
        assertTrue(caps.canWrite)
        assertTrue(caps.canCreateDir)

        val (year, month) = XosAdoptionPureLogic.formatYearAndMonth(1735689600_000L, fallbackNowMs = 1700000000_000L)
        assertEquals("2025", year)
        assertTrue(month.contains("2025"))

        val (fallbackYear, _) = XosAdoptionPureLogic.formatYearAndMonth(0L, fallbackNowMs = 1700000000_000L)
        assertEquals("2023", fallbackYear)
    }
}
