package com.xos20.launcher

import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.test.core.app.ApplicationProvider
import com.xos20.launcher.jarvis.JarvisLifecycleState
import com.xos20.launcher.jarvis.JarvisSecurityStore
import com.xos20.launcher.jarvis.JarvisViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class XosRound5ArchitectureAndRegressionTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        DynamicBarController.resetAlertDebounceForTest()
    }

    @After
    fun tearDown() {
        DynamicBarLiveSignals.voiceRecording.value = DynamicBarLiveSignals.VoiceRecordingState()
        DynamicBarController.resetAlertDebounceForTest()
    }

    @Test
    fun contextMenuPlacement_staysInsideSafeBoundsAcrossEdgesAndExpansion() {
        val w = 1080f
        val h = 2400f
        val sideMargin = 36f
        val safeTop = 120f
        val safeBottom = 2120f

        val anchors = listOf(
            Offset(0f, 40f),                 // Top-left corner
            Offset(1020f, 60f),              // Top-right corner
            Offset(12f, 2060f),              // Bottom-left near dock
            Offset(980f, 2090f),             // Bottom-right near dock
            Offset(520f, 1180f)              // Center
        )
        val menuSizes = listOf(
            IntSize(720, 920),               // Compact menu
            IntSize(760, 1780)               // Expanded Customize & Tools menu
        )

        for (anchor in anchors) {
            for (menuSize in menuSizes) {
                val p = computeBoundedContextMenuPlacement(
                    anchorPosPx = anchor,
                    anchorSizePx = Size(180f, 200f),
                    screenWidthPx = w,
                    screenHeightPx = h,
                    menuSizePx = menuSize,
                    fallbackWidthPx = 720f,
                    fallbackMaxHeightPx = 1560f,
                    safeTopPx = safeTop,
                    safeBottomPx = safeBottom,
                    sideMarginPx = sideMargin,
                    gapPx = 28f
                )
                assertTrue("xPx=${p.xPx} < sideMargin=$sideMargin", p.xPx >= sideMargin - 0.5f)
                assertTrue(
                    "right edge ${p.xPx + p.clampedWidthPx} > ${w - sideMargin}",
                    p.xPx + p.clampedWidthPx <= w - sideMargin + 0.5f
                )
                assertTrue("yPx=${p.yPx} < safeTop=$safeTop", p.yPx >= safeTop - 0.5f)
                assertTrue(
                    "bottom edge ${p.yPx + p.clampedHeightPx} > $safeBottom",
                    p.yPx + p.clampedHeightPx <= safeBottom + 0.5f
                )
                assertTrue(p.transformOriginX in 0.1f..0.9f)
                assertTrue(p.transformOriginY in 0.05f..0.95f)
            }
        }
    }

    @Test
    fun dockSafeZone_reservesClearanceAboveSearchAndDock() {
        val density = Density(density = 3f, fontScale = 1f)
        val wPx = 1080
        val hPx = 2400

        val withSearch = computeDockSafeZoneTopPx(
            wPx = wPx,
            hPx = hPx,
            density = density,
            sizeClass = XosSizeClass.COMPACT,
            showSearchPill = true,
            bottomInsetPx = 72f,
            slotCount = 4,
            dockIconDp = 58f
        )
        val withoutSearch = computeDockSafeZoneTopPx(
            wPx = wPx,
            hPx = hPx,
            density = density,
            sizeClass = XosSizeClass.COMPACT,
            showSearchPill = false,
            bottomInsetPx = 72f,
            slotCount = 4,
            dockIconDp = 58f
        )
        assertTrue("Search pill should reserve extra bottom clearance", withSearch < withoutSearch)
        assertTrue("Safe zone must stay meaningfully above dock chrome", hPx - withSearch > 350f)
    }

    @Test
    fun packageInstallTracker_suppressesStalePreExisting90PercentSessionsUntilLiveDelta() {
        val tracker = PackageInstallTracker(context)

        // Pre-existing OEM/Play Store deferred session stuck at 90% on an already-installed app
        tracker.ingestInitialSession(
            sessionId = 701,
            pkg = "com.google.android.apps.bard",
            isActive = true,
            progress = 0.90f
        )
        assertNull(
            "Pre-existing >=85% staged session must not render a stuck 90% ring on launch",
            tracker.progress.value["com.google.android.apps.bard"]
        )

        // Repeated status polls with identical 0.90f value must keep it suppressed
        tracker.processSessionEvent(
            sessionId = 701,
            pkg = "com.google.android.apps.bard",
            isActive = true,
            progress = 0.90f,
            fromProgressCallback = true
        )
        assertNull(tracker.progress.value["com.google.android.apps.bard"])

        // Actual live progress movement unlocks tracking
        tracker.processSessionEvent(
            sessionId = 701,
            pkg = "com.google.android.apps.bard",
            isActive = true,
            progress = 0.93f,
            fromProgressCallback = true
        )
        assertEquals(0.93f, tracker.progress.value["com.google.android.apps.bard"] ?: -1f, 0.001f)

        // Genuine new installation event starting at 15% tracks immediately and clears at 100%
        tracker.processSessionEvent(
            sessionId = 702,
            pkg = "com.openai.chatgpt",
            isActive = true,
            progress = 0.15f,
            fromProgressCallback = false
        )
        assertEquals(0.15f, tracker.progress.value["com.openai.chatgpt"] ?: -1f, 0.001f)

        tracker.processSessionEvent(
            sessionId = 702,
            pkg = "com.openai.chatgpt",
            isActive = true,
            progress = 0.995f,
            fromProgressCallback = true
        )
        assertNull(tracker.progress.value["com.openai.chatgpt"])
    }

    @Test
    fun depthCutoutCleaner_removesSkyHaloBottomCorridorAndCornerClutterPreservingSubject() {
        val w = 100
        val h = 100
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        // 1. Faint sky halo at top (alpha ~0.18f = 46)
        for (y in 5 until 18) {
            for (x in 15 until 85) {
                bmp.setPixel(x, y, AndroidColor.argb(46, 130, 200, 255))
            }
        }
        // 2. Central connected main character subject spanning x=32..68, y=22..72
        for (y in 22 until 72) {
            for (x in 32 until 68) {
                bmp.setPixel(x, y, AndroidColor.argb(255, 40, 180, 140))
            }
        }
        // 3. Disconnected corner/bottom-left flower island overlapping side app tile (x=2..18, y=68..82)
        for (y in 68 until 82) {
            for (x in 2 until 18) {
                bmp.setPixel(x, y, AndroidColor.argb(255, 255, 210, 40))
            }
        }
        // 4. Bottom dock/search overlap stems (x=42..58, y=86..97)
        for (y in 86 until 98) {
            for (x in 42 until 58) {
                bmp.setPixel(x, y, AndroidColor.argb(255, 90, 170, 60))
            }
        }

        val cleaned = DepthV3Processor.cleanSubjectCutoutBitmap(bmp)
        assertEquals(w, cleaned.width)
        assertEquals(h, cleaned.height)

        // Central torso stays solid
        assertTrue(AndroidColor.alpha(cleaned.getPixel(50, 45)) > 230)
        // Faint sky haze stripped cleanly
        assertEquals(0, AndroidColor.alpha(cleaned.getPixel(50, 10)))
        // Disconnected corner flower clutter removed
        assertEquals(0, AndroidColor.alpha(cleaned.getPixel(10, 74)))
        // Bottom search/dock corridor cleared
        assertEquals(0, AndroidColor.alpha(cleaned.getPixel(50, 92)))
    }

    @Test
    fun dynamicBar_passiveDeduplicationAndAlertBurstCooldownWorkCleanly() {
        val alertA = BarCard(
            id = "notif_1",
            sourceKey = "notifications",
            kind = BarKind.ALERT,
            priority = 40,
            title = "Alex",
            subtitle = "On my way",
            appPkg = "com.whatsapp",
            isPassiveEvent = true
        )
        val alertADuplicate = alertA.copy(id = "notif_2")

        val merged = DynamicBarController.buildMergedCards(
            ctx = context,
            rawLists = listOf(listOf(alertA, alertADuplicate)),
            foregroundPkg = ""
        )
        assertEquals(1, merged.size)

        // Burst cooldown suppresses identical passive fingerprint within 3.5s, allows after window
        assertFalse(DynamicBarController.isDuplicateAlertBurst(alertA, nowMs = 1_000L, windowMs = 3_500L))
        assertTrue(DynamicBarController.isDuplicateAlertBurst(alertADuplicate, nowMs = 2_200L, windowMs = 3_500L))
        assertFalse(DynamicBarController.isDuplicateAlertBurst(alertADuplicate, nowMs = 6_000L, windowMs = 3_500L))
    }

    @Test
    fun dynamicBar_voiceRecordingLiveSignalReflectsRecordingLifecycle() {
        var stopped = false
        DynamicBarLiveSignals.voiceRecording.value = DynamicBarLiveSignals.VoiceRecordingState(
            active = true,
            label = "Voice Memo",
            elapsedSec = 12,
            isRealMic = true,
            onStop = { stopped = true }
        )
        val st = DynamicBarLiveSignals.voiceRecording.value
        assertTrue(st.active)
        assertEquals(12, st.elapsedSec)
        assertNotNull(st.onStop)
        st.onStop?.invoke()
        assertTrue(stopped)
    }

    @Test
    fun threeFingerClassifier_separatesUpFromDownAndRejectsPinchOrTwoFingers() {
        val startY = mapOf(1L to 1200f, 2L to 1210f, 3L to 1195f)
        val startX = mapOf(1L to 200f, 2L to 400f, 3L to 600f)

        // 3 fingers swiped UP >= 160px -> UP
        assertEquals(
            ThreeFingerSwipeDirection.UP,
            classifyThreeFingerVerticalSwipe(
                startYById = startY,
                currentYById = mapOf(1L to 980f, 2L to 990f, 3L to 970f),
                startXById = startX,
                currentXById = mapOf(1L to 205f, 2L to 402f, 3L to 596f),
                thresholdPx = 160f
            )
        )

        // 3 fingers swiped DOWN >= 160px -> DOWN (screenshot)
        assertEquals(
            ThreeFingerSwipeDirection.DOWN,
            classifyThreeFingerVerticalSwipe(
                startYById = startY,
                currentYById = mapOf(1L to 1410f, 2L to 1420f, 3L to 1405f),
                startXById = startX,
                currentXById = mapOf(1L to 202f, 2L to 400f, 3L to 599f),
                thresholdPx = 160f
            )
        )

        // Opposing finger movements (pinch/spread) -> NONE
        assertEquals(
            ThreeFingerSwipeDirection.NONE,
            classifyThreeFingerVerticalSwipe(
                startYById = startY,
                currentYById = mapOf(1L to 950f, 2L to 1450f, 3L to 960f),
                thresholdPx = 160f
            )
        )

        // Dominant horizontal movement -> NONE
        assertEquals(
            ThreeFingerSwipeDirection.NONE,
            classifyThreeFingerVerticalSwipe(
                startYById = startY,
                currentYById = mapOf(1L to 1000f, 2L to 1010f, 3L to 995f),
                startXById = startX,
                currentXById = mapOf(1L to 520f, 2L to 720f, 3L to 920f),
                thresholdPx = 160f
            )
        )

        // 2-finger gesture -> NONE
        assertEquals(
            ThreeFingerSwipeDirection.NONE,
            classifyThreeFingerVerticalSwipe(
                startYById = startY,
                currentYById = mapOf(1L to 900f, 2L to 900f),
                thresholdPx = 160f
            )
        )
    }

    @Test
    fun jarvisViewModel_enforcesOnDemandLifecycleAndSecurityStorePersists3FingerSetting() {
        val store = JarvisSecurityStore(context)
        assertTrue(store.current.threeFingerSwipeJarvisEnabled)
        store.updateThreeFingerGesture(enabled = false, distanceDp = 120f)
        assertFalse(store.current.threeFingerSwipeJarvisEnabled)
        assertEquals(90f, store.current.threeFingerSwipeDistanceDp, 0.01f)
        store.updateThreeFingerGesture(enabled = true, distanceDp = 52f)
        assertTrue(store.current.threeFingerSwipeJarvisEnabled)
        assertEquals(52f, store.current.threeFingerSwipeDistanceDp, 0.01f)

        val app = ApplicationProvider.getApplicationContext<Application>()
        val vm = JarvisViewModel(app)
        assertEquals(JarvisLifecycleState.INACTIVE, vm.uiState.value.lifecycleState)
        assertFalse(vm.uiState.value.isListening)
        assertFalse(vm.uiState.value.isGenerating)

        vm.activateOnDemand(startVoice = false)
        assertEquals(JarvisLifecycleState.ACTIVE, vm.uiState.value.lifecycleState)

        vm.deactivateOnDemand()
        assertEquals(JarvisLifecycleState.INACTIVE, vm.uiState.value.lifecycleState)
        assertFalse(vm.uiState.value.isListening)
        assertFalse(vm.uiState.value.isSpeaking)
        assertFalse(vm.uiState.value.isGenerating)
    }
}
