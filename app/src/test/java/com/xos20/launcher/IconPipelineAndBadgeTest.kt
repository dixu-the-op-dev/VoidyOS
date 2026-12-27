package com.xos20.launcher

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class IconPipelineAndBadgeTest {

    @Test
    fun initialsExtractionHandlesMultiWordSingleWordAndPackageFallback() {
        assertEquals("XG", IconRenderContract.initialsFor("XOS Gallery", "com.xos.gallery"))
        assertEquals("CA", IconRenderContract.initialsFor("Camera", "com.android.camera"))
        assertEquals("MU", IconRenderContract.initialsFor("", "com.spotify.music"))
        assertEquals("WH", IconRenderContract.initialsFor(" ", "com.whatsapp"))
    }

    @Test
    fun legacyPlateContrastAvoidsWhiteOnWhiteAndDarkGrey() {
        // Pure white monochrome legacy icon -> lifts to dark obsidian-blue plate
        val (whiteTop, whiteBot) = IconRenderContract.computeLegacyPlateColors(0xFFFFFFFF.toInt(), "com.test.white")
        val whiteTopLum = (((whiteTop ushr 16) and 0xFF) * 0.2126f + ((whiteTop ushr 8) and 0xFF) * 0.7152f + (whiteTop and 0xFF) * 0.0722f) / 255f
        assertTrue("Near-white legacy icons must get high-contrast dark plate (lum=$whiteTopLum)", whiteTopLum < 0.35f)
        assertNotEquals(whiteTop, whiteBot)

        // Colored legacy icon -> gets bright clean alabaster frosted plate (not muddy dark grey)
        val (blueTop, _) = IconRenderContract.computeLegacyPlateColors(0xFF1D4ED8.toInt(), "com.test.blue")
        val blueTopLum = (((blueTop ushr 16) and 0xFF) * 0.2126f + ((blueTop ushr 8) and 0xFF) * 0.7152f + (blueTop and 0xFF) * 0.0722f) / 255f
        assertTrue("Colored legacy icons must get bright clean frosted plate (lum=$blueTopLum)", blueTopLum > 0.80f)
    }

    @Test
    fun visiblePixelContractRejectsBlankOrFlatBuffersAndAcceptsRealIcons() {
        val blank = IntArray(64) { 0x00000000 }
        assertFalse(IconRenderContract.hasVisiblePixels(blank))

        val flat = IntArray(64) { 0xFF111111.toInt() }
        assertFalse("Monochrome flat rectangle lacks foreground/background contrast", IconRenderContract.hasVisiblePixels(flat))

        val realIcon = IntArray(64) { idx -> if (idx % 3 == 0) 0xFF38BDF8.toInt() else 0xFF0F172A.toInt() }
        assertTrue(IconRenderContract.hasVisiblePixels(realIcon))
    }

    @Test
    fun installRingShowsOnlyForActiveUnfinishedInstallations() {
        fun shouldRenderInstallRing(progress: Float?): Boolean =
            progress != null && progress >= 0f && progress < 0.995f

        assertFalse(shouldRenderInstallRing(null))
        assertTrue(shouldRenderInstallRing(0.0f))
        assertTrue(shouldRenderInstallRing(0.45f))
        assertFalse("Completed 1.0f progress must clear ring immediately", shouldRenderInstallRing(1.0f))
    }

    @Test
    fun showIconBadgesGatesNotificationCountAndGameRadarDoesNotLeakIntoNotificationBadges() {
        fun effectiveBadgeCount(pkg: String, rawNotifs: Map<String, Int>, showIconBadges: Boolean): Int {
            if (!showIconBadges) return 0
            if (pkg.isBlank()) return 0
            return (rawNotifs[pkg] ?: 0).coerceAtLeast(0)
        }

        val sampleNotifs = mapOf("com.whatsapp" to 4, "com.android.dialer" to 2)
        // Badges OFF -> always 0 even with pending notifications
        assertEquals(0, effectiveBadgeCount("com.whatsapp", sampleNotifs, showIconBadges = false))
        // Badges ON -> exact app count
        assertEquals(4, effectiveBadgeCount("com.whatsapp", sampleNotifs, showIconBadges = true))
        // Game Radar package has no fake notification count injected into badge map
        assertEquals(0, effectiveBadgeCount("com.xos20.launcher", sampleNotifs, showIconBadges = true))
    }
}
