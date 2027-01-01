package com.xos20.launcher

import android.content.ComponentCallbacks2
import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.test.core.app.ApplicationProvider
import com.xos20.launcher.liquidglass.VoidyClearSubMode
import com.xos20.launcher.liquidglass.VoidyDarkSubMode
import com.xos20.launcher.liquidglass.VoidyGlassMode
import com.xos20.launcher.liquidglass.VoidyGlassStore
import com.xos20.launcher.sidekick.SidekickAnchorKind
import com.xos20.launcher.sidekick.SidekickAnimClip
import com.xos20.launcher.sidekick.SidekickOverlayPrefs
import com.xos20.launcher.sidekick.SidekickUiAnchorEngine
import com.xos20.launcher.sidekick.SidekickUiNodeSnapshot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MasterContinuationFeaturesTest {

    private lateinit var ctx: Context

    @Before
    fun setUp() {
        ctx = ApplicationProvider.getApplicationContext()
        AppIconCache.clear()
        VoidyGlassStore.resetForTest()
        SidekickUiAnchorEngine.clear()
    }

    @Test
    fun appIconCacheStoresRetrievesAndTrimsMemorySafely() {
        val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).asImageBitmap()
        AppIconCache.putForTest("com.example.music", bmp)
        assertNotNull(AppIconCache.getCached("com.example.music"))
        assertNull(AppIconCache.getCached(""))
        assertTrue(AppIconCache.currentSizeKb() > 0)

        AppIconCache.trimMemory(ComponentCallbacks2.TRIM_MEMORY_COMPLETE)
        assertNull(AppIconCache.getCached("com.example.music"))
        assertEquals(0, AppIconCache.currentSizeKb())
    }

    @Test
    fun voidyGlassStoreSupportsAllFiveModesWithZeroInteriorBlurOnClearAndBubble() {
        VoidyGlassStore.setMode(ctx, VoidyGlassMode.CLEAR, isSystemDark = false)
        val clearCfg = VoidyGlassStore.config.value.toLiquidGlassConfig(isSystemDark = false)
        assertEquals(0.0f, clearCfg.blurDp, 0.001f)
        assertEquals(VoidyGlassMode.CLEAR, VoidyGlassStore.config.value.mode)

        VoidyGlassStore.setMode(ctx, VoidyGlassMode.BUBBLE, isSystemDark = false)
        val bubbleCfg = VoidyGlassStore.config.value.toLiquidGlassConfig(isSystemDark = false)
        assertEquals(0.0f, bubbleCfg.blurDp, 0.001f)
        assertTrue("Bubble chroma should be strong", bubbleCfg.chroma >= 0.4f)

        VoidyGlassStore.setMode(ctx, VoidyGlassMode.DARK, isSystemDark = false)
        VoidyGlassStore.setDarkSubMode(ctx, VoidyDarkSubMode.ALWAYS, isSystemDark = false)
        assertTrue(VoidyGlassStore.config.value.toLiquidGlassConfig(isSystemDark = false).dark)

        VoidyGlassStore.setMode(ctx, VoidyGlassMode.CLEAR, isSystemDark = true)
        VoidyGlassStore.setClearSubMode(ctx, VoidyClearSubMode.LIGHT, isSystemDark = true)
        assertEquals(false, VoidyGlassStore.config.value.toLiquidGlassConfig(isSystemDark = true).dark)

        VoidyGlassStore.setMode(ctx, VoidyGlassMode.TINTED, isSystemDark = false)
        assertEquals(1, VoidyGlassStore.config.value.toLegacyIconStyle())
    }

    @Test
    fun dynamicBarCentersDirectlyOverPhysicalCutoutWhenCompactAndExpandsDownward() {
        val screenW = 1080
        val screenH = 2400
        val cutoutCx = 540
        val cutoutCy = 52
        val cutoutBottom = 86

        val compactOrigin = BarPlacementGeometry.computeOriginPx(
            screenWPx = screenW,
            screenHPx = screenH,
            barWPx = 320,
            barHPx = 90,
            fx = 0.5f,
            fy = 0.05f,
            followCutout = true,
            cutoutCenterPx = cutoutCx,
            cutoutBottomPx = cutoutBottom,
            isActiveOrExpanded = true,
            cutoutCenterYPx = cutoutCy,
            isExpandedCard = false
        )
        assertEquals(cutoutCx - 160, compactOrigin.leftPx)
        assertEquals(cutoutCy - 45, compactOrigin.topPx)
        assertTrue("Compact pill must overlap physical cutout Y", compactOrigin.topPx <= cutoutCy)

        val expandedOrigin = BarPlacementGeometry.computeOriginPx(
            screenWPx = screenW,
            screenHPx = screenH,
            barWPx = 960,
            barHPx = 420,
            fx = 0.5f,
            fy = 0.05f,
            followCutout = true,
            cutoutCenterPx = cutoutCx,
            cutoutBottomPx = cutoutBottom,
            isActiveOrExpanded = true,
            cutoutCenterYPx = cutoutCy,
            isExpandedCard = true
        )
        assertTrue("Expanded card must start near cutout top", expandedOrigin.topPx < cutoutBottom)
        assertTrue("Expanded card bottom extends below cutout", expandedOrigin.topPx + 420 > cutoutBottom)
    }

    @Test
    fun xos17AppLibraryCategoriesAndAlphabeticalIndexGroupCorrectly() {
        val sampleApps = listOf(
            AppEntry("com.spotify.music", "Main", "Spotify", 1, 10L),
            AppEntry("com.google.android.youtube", "Main", "YouTube", 2, 20L),
            AppEntry("com.whatsapp", "Main", "WhatsApp", 4, 30L),
            AppEntry("com.example.game", "Main", "Asphalt", 0, 40L),
            AppEntry("com.example.notes", "Main", "1Note", 7, 50L)
        )
        val cats = buildXos17AppLibraryCategories(sampleApps)
        val titles = cats.map { it.title }
        assertTrue(titles.contains("Suggestions"))
        assertTrue(titles.contains("Recently Added"))
        assertTrue(titles.contains("Music & Audio"))
        assertTrue(titles.contains("Photo & Video"))

        val alpha = buildAlphabeticalAppIndex(sampleApps)
        assertEquals('A', alpha.first().first)
        assertEquals('#', alpha.last().first)
    }

    @Test
    fun sidekickUiAnchorDetectsVideoEdgeChatInputAndBottomNav() {
        // Video player bottom edge (YouTube mockup)
        val videoNodes = listOf(
            SidekickUiNodeSnapshot(
                left = 0, top = 80, right = 1080, bottom = 740,
                viewId = "com.google.android.youtube:id/watch_player",
                className = "android.view.SurfaceView"
            )
        )
        val videoRes = SidekickUiAnchorEngine.detectAnchorFromBounds(videoNodes, "com.google.android.youtube", 1080, 2400)
        assertEquals(SidekickAnchorKind.VIDEO_PLAYER_EDGE, videoRes.kind)
        assertEquals(740, videoRes.anchorY)
        assertEquals(SidekickAnimClip.SIT_DOCK, videoRes.recommendedClip)

        // Chat input composer bar (ChatGPT / messaging)
        val chatNodes = listOf(
            SidekickUiNodeSnapshot(
                left = 48, top = 1980, right = 1032, bottom = 2120,
                viewId = "com.openai.chatgpt:id/prompt_input",
                className = "android.widget.EditText",
                isEditable = true
            )
        )
        val chatRes = SidekickUiAnchorEngine.detectAnchorFromBounds(chatNodes, "com.openai.chatgpt", 1080, 2400)
        assertEquals(SidekickAnchorKind.CHAT_INPUT_BAR, chatRes.kind)
        assertEquals(1980, chatRes.anchorY)
        assertEquals(SidekickAnimClip.SIT_DOCK, chatRes.recommendedClip)

        // Bottom nav bar
        val navNodes = listOf(
            SidekickUiNodeSnapshot(
                left = 0, top = 2180, right = 1080, bottom = 2340,
                viewId = "com.example.app:id/bottom_nav",
                className = "com.google.android.material.bottomnavigation.BottomNavigationView"
            )
        )
        val navRes = SidekickUiAnchorEngine.detectAnchorFromBounds(navNodes, "com.example.app", 1080, 2400)
        assertEquals(SidekickAnchorKind.BOTTOM_NAV, navRes.kind)
        assertEquals(SidekickAnimClip.WALK, navRes.recommendedClip)

        // Per-app manual offset persistence
        SidekickOverlayPrefs.saveOffset(ctx, "com.google.android.youtube", 420, 610)
        assertEquals(420 to 610, SidekickOverlayPrefs.loadOffset(ctx, "com.google.android.youtube"))
    }

    @Test
    fun chargingModesExposeTemporaryDissolveSpecsAndPersistSelection() {
        assertTrue(ChargingProfileMode.FLASH_IN_MS in 150..250)
        assertTrue(ChargingProfileMode.FLASH_DISSOLVE_MS in 450..650)
        assertTrue(ChargingProfileMode.WATER_RISE_MS >= 400)
        ChargingProfileStore.save(ctx, ChargingProfileMode.HYPER)
        assertEquals(ChargingProfileMode.HYPER, ChargingProfileStore.load(ctx))
    }
}
