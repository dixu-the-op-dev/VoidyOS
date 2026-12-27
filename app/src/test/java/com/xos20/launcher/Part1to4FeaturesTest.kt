package com.xos20.launcher

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.test.core.app.ApplicationProvider
import com.xos20.launcher.liquidglass.GlassSlot
import com.xos20.launcher.liquidglass.GlassTheme
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidglass.LiquidGlassPresets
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
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Part1to4FeaturesTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("xos_liquid_glass", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("xos_dynamic_bar_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("xos_dynamic_bar", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("xos_widgets_real_data", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("xos_widget_instances", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("xos_custom_icons", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("xos", Context.MODE_PRIVATE).edit().clear().commit()
        LiquidGlassManager.resetAll(null)
    }

    @Test
    fun glassThemeSlotsPersistAndResetIndependently() {
        val sp = context.getSharedPreferences("xos_liquid_glass", Context.MODE_PRIVATE)
        val dockCustom = GlassTheme.config(GlassSlot.Dock).copy(blurDp = 31f, rimAlpha = 0.88f, chroma = 0.22f)
        val panelCustom = GlassTheme.config(GlassSlot.Panel).copy(blurDp = 19f, saturation = 1.45f)

        LiquidGlassManager.updateSlotConfig(GlassSlot.Dock, dockCustom, sp)
        LiquidGlassManager.updateSlotConfig(GlassSlot.Panel, panelCustom, sp)

        LiquidGlassManager.init(context)

        assertEquals(31f, GlassTheme.config(GlassSlot.Dock).blurDp, 0.01f)
        assertEquals(0.88f, GlassTheme.config(GlassSlot.Dock).rimAlpha, 0.01f)
        assertEquals(19f, GlassTheme.config(GlassSlot.Panel).blurDp, 0.01f)
        assertEquals(1.45f, GlassTheme.config(GlassSlot.Panel).saturation, 0.01f)

        // Pill stays untouched
        assertEquals(GlassSlot.Pill.defaultConfig(LiquidGlassPresets.xosAdaptive).blurDp, GlassTheme.config(GlassSlot.Pill).blurDp, 0.01f)

        // Reset only Dock slot
        LiquidGlassManager.resetSlot(GlassSlot.Dock, sp)
        assertEquals(GlassSlot.Dock.defaultConfig(LiquidGlassPresets.xosAdaptive).blurDp, GlassTheme.config(GlassSlot.Dock).blurDp, 0.01f)
        assertEquals(19f, GlassTheme.config(GlassSlot.Panel).blurDp, 0.01f)
    }

    @Test
    fun liquidGlassIntensityPersistsAndLightMasterProducesLightDock() {
        val sp = context.getSharedPreferences("xos_liquid_glass", Context.MODE_PRIVATE)
        val lightMaster = LiquidGlassPresets.xosAdaptive.copy(
            dark = false,
            intensity = 1.42f,
            tint = Color.White.copy(alpha = 0.24f)
        )
        LiquidGlassManager.updateConfig(
            config = lightMaster,
            presetIndex = LiquidGlassPresets.DEFAULT_PRESET_INDEX,
            sp = sp,
            syncAllStandardSlots = true,
            forceSyncSlots = true
        )
        LiquidGlassManager.init(context)

        assertEquals(1.42f, LiquidGlassManager.activeConfig.intensity, 0.01f)
        val derivedDock = GlassTheme.config(GlassSlot.Dock)
        assertFalse(derivedDock.dark)
        assertEquals(1.42f, derivedDock.intensity, 0.01f)
        assertTrue(derivedDock.tint.red > 0.8f && derivedDock.tint.green > 0.8f && derivedDock.tint.blue > 0.8f)
    }

    @Test
    fun iosDockMetricsScaleProportionallyAndFormatBadgesUpTo999() {
        val m412 = computeIosDockMetrics(
            screenWidthDp = 412f,
            screenHeightDp = 915f,
            slotCount = 4,
            baseIconDp = 66f,
            isLandscape = false
        )
        assertEquals(1.0f, m412.scale, 0.001f)
        assertEquals(372f, m412.dockWidth.value, 0.1f)
        assertEquals(100f, m412.dockHeight.value, 0.1f)
        assertEquals(42f, m412.cornerRadius.value, 0.1f)
        assertEquals(66f, m412.iconSize.value, 0.1f)
        assertEquals(84f, m412.searchPillWidth.value, 0.1f)
        assertEquals(28f, m412.searchPillHeight.value, 0.1f)
        assertEquals(27f, m412.searchAboveDockGap.value, 0.1f)
        assertEquals(14f, m412.dotsAboveSearchGap.value, 0.1f)

        // 5 slots fit inside the dock comfortably
        val m5 = computeIosDockMetrics(412f, 915f, slotCount = 5, baseIconDp = 66f, isLandscape = false)
        assertTrue(m5.iconSize.value * 5 + m5.iconSpacing.value * 4 + m5.innerHorizontalPad.value * 2 <= m5.dockWidth.value + 0.5f)

        // Landscape uses shorter edge so dock doesn't bloat to full landscape width
        val mLand = computeIosDockMetrics(915f, 412f, slotCount = 4, baseIconDp = 66f, isLandscape = true)
        assertEquals(1.0f, mLand.scale, 0.001f)

        // Badge formatting rule: exact count up to 999, "99+" ONLY above 999
        assertEquals("1", formatDockBadgeText(1))
        assertEquals("201", formatDockBadgeText(201))
        assertEquals("999", formatDockBadgeText(999))
        assertEquals("99+", formatDockBadgeText(1000))
    }

    @Test
    fun dynamicBarMergePriorityExclusionsAlwaysShowAndCapsWork() {
        assertFalse(DynamicBarPrefs.alwaysShowEnabled(context))
        DynamicBarPrefs.setAlwaysShowEnabled(context, true)
        assertTrue(DynamicBarPrefs.alwaysShowEnabled(context))

        val sampleCards = listOf(
            listOf(
                BarCard("c_low", "system", BarKind.ALERT, priority = 20, title = "Alert", subtitle = "Info", isLive = false),
                BarCard("c_med", "media", BarKind.MEDIA, priority = 55, title = "Song", subtitle = "Artist", appPkg = "com.spotify.music", isLive = true)
            ),
            listOf(
                BarCard("c_call", "call", BarKind.CALL, priority = 100, title = "Call", subtitle = "00:12", appPkg = "com.android.dialer", isLive = true),
                BarCard("c_nav", "navigation", BarKind.NAVIGATION, priority = 80, title = "Turn Right", subtitle = "200m", appPkg = "com.google.android.apps.maps", isLive = true)
            ),
            (1..10).map { i ->
                BarCard("dl_$i", "downloads", BarKind.DOWNLOAD, priority = 40 + i, title = "File $i", subtitle = "$i%", isLive = true)
            }
        )

        val merged = DynamicBarController.buildMergedCards(context, sampleCards, foregroundPkg = "")
        assertEquals(8, merged.size)
        assertEquals("c_call", merged.first().id)
        assertEquals("c_nav", merged[1].id)

        // Foreground app exclusion blanks the bar
        DynamicBarPrefs.toggleExcludedApp(context, "com.example.game")
        val excludedMerged = DynamicBarController.buildMergedCards(context, sampleCards, foregroundPkg = "com.example.game")
        assertTrue(excludedMerged.isEmpty())

        // Card appPkg exclusion filters out cards from excluded package
        DynamicBarPrefs.toggleExcludedApp(context, "com.spotify.music")
        val filteredMedia = DynamicBarController.buildMergedCards(context, sampleCards, foregroundPkg = "")
        assertTrue(filteredMedia.none { it.id == "c_med" })

        // Source toggle disables downloads source
        DynamicBarPrefs.setSourceEnabled(context, "downloads", false)
        val noDownloads = DynamicBarController.buildMergedCards(context, sampleCards, foregroundPkg = "")
        assertTrue(noDownloads.none { it.sourceKey == "downloads" })
    }

    @Test
    fun realDataWidgetParsersAndCore28CatalogWork() {
        assertEquals(28, XosCore28Catalog.entries.size)
        assertEquals(28, XosCore28Catalog.entries.map { it.id }.toSet().size)
        assertEquals("sys_11", XosCore28Catalog.entries.first { it.title == "Screen Time" }.id)
        assertEquals("One-Tap Lock Screen", WidgetCatalog.find("sys_22")?.name)

        // Weather JSON parser
        val weatherJson = """
            {
              "current": {"temperature_2m": 21.6, "weather_code": 2, "relative_humidity_2m": 48, "wind_speed_10m": 14.2},
              "daily": {"temperature_2m_max": [25.0], "temperature_2m_min": [14.0]},
              "hourly": {
                "time": ["2026-11-24T09:00", "2026-11-24T12:00", "2026-11-24T15:00"],
                "temperature_2m": [18.0, 22.0, 24.0],
                "weather_code": [0, 2, 1]
              }
            }
        """.trimIndent()
        val parsedWeather = XosWidgetsDataHub.parseOpenMeteoJson(weatherJson, "Cupertino")
        assertNotNull(parsedWeather)
        assertEquals("Cupertino", parsedWeather!!.city)
        assertEquals(22, parsedWeather.tempC)
        assertEquals(25, parsedWeather.highC)
        assertEquals(14, parsedWeather.lowC)
        assertEquals(48, parsedWeather.humidity)
        assertEquals(14, parsedWeather.windKmh)
        assertEquals(3, parsedWeather.hourly.size)

        // RSS XML parser
        val rssXml = """
            <rss><channel>
              <item><title>Android Launches Update</title><link>https://example.com/1</link><pubDate>Tue, 24 Nov 2026</pubDate></item>
              <item><title>Compose 1.8 Optics</title><link>https://example.com/2</link></item>
            </channel></rss>
        """.trimIndent()
        val headlines = XosWidgetsDataHub.parseRssXml(rssXml, "example.com")
        assertEquals(2, headlines.size)
        assertEquals("Android Launches Update", headlines[0].title)
        assertEquals("https://example.com/1", headlines[0].link)

        // Stock JSON parser (Finnhub + AlphaVantage formats)
        val finnhub = XosWidgetsDataHub.parseStockJson("AAPL", """{"c": 229.45, "dp": 1.38}""")
        assertNotNull(finnhub)
        assertEquals("AAPL", finnhub!!.symbol)
        assertEquals(229.45, finnhub.price, 0.01)
        assertEquals(1.38, finnhub.changePct, 0.01)

        val alpha = XosWidgetsDataHub.parseStockJson("NVDA", """{"Global Quote": {"05. price": "142.80", "10. change percent": "-0.92%"}}""")
        assertNotNull(alpha)
        assertEquals(142.80, alpha!!.price, 0.01)
        assertEquals(-0.92, alpha.changePct, 0.01)

        // Reminders persistence & toggling
        XosWidgetsDataHub.addReminder(context, "Buy espresso beans")
        val afterAdd = XosWidgetsDataHub.getReminders(context)
        assertEquals("Buy espresso beans", afterAdd.first().text)
        XosWidgetsDataHub.toggleReminder(context, afterAdd.first().id)
        assertTrue(XosWidgetsDataHub.getReminders(context).first().done)
    }

    @Test
    fun smartStackDropMergeAndContextualRotationWork() {
        SmartStackStore.createFromDrop(context, "w_target", "weather_0", "cal_0")
        val merged = SmartStackStore.get(context, "w_target")
        assertEquals(listOf("weather_0", "cal_0"), merged.widgetTypes)

        val stack = listOf("weather_0", "cal_0", "music_0", "clock_22", "custom_13")
        // Media playing prioritizes music_0
        assertEquals(2, SmartStackStore.bestIndexForContext(stack, hourOfDay = 9, isMediaPlaying = true, hasActiveTimer = false))
        // Active timer prioritizes clock_22
        assertEquals(3, SmartStackStore.bestIndexForContext(stack, hourOfDay = 9, isMediaPlaying = false, hasActiveTimer = true))
        // Morning surfaces weather_0
        assertEquals(0, SmartStackStore.bestIndexForContext(stack, hourOfDay = 8, isMediaPlaying = false, hasActiveTimer = false))
        // Evening surfaces fitness custom_13
        assertEquals(4, SmartStackStore.bestIndexForContext(stack, hourOfDay = 18, isMediaPlaying = false, hasActiveTimer = false))
    }

    @Test
    fun customIconStoreSavesOneToOneSquareAndPersistsAcrossReload() {
        val app = AppEntry(pkg = "com.example.demo", cls = "MainActivity", label = "Demo", category = 0, installed = 1L)
        val tmpFile = File(context.cacheDir, "wide_logo.png")
        val src = Bitmap.createBitmap(160, 80, Bitmap.Config.ARGB_8888).apply {
            eraseColor(android.graphics.Color.CYAN)
        }
        tmpFile.outputStream().use { src.compress(Bitmap.CompressFormat.PNG, 100, it) }
        src.recycle()

        val saved = CustomIconStore.saveCustomIcon(context, app.id, Uri.fromFile(tmpFile))
        assertTrue(saved)
        assertTrue(CustomIconStore.hasCustomIcon(context, app))

        val loaded = CustomIconStore.loadBitmap(context, app)
        assertNotNull(loaded)
        assertEquals(256, loaded!!.width)
        assertEquals(256, loaded.height)
        loaded.recycle()

        CustomIconStore.clearCustomIcon(context, app)
        assertFalse(CustomIconStore.hasCustomIcon(context, app))
        assertNull(CustomIconStore.loadBitmap(context, app))
        tmpFile.delete()
    }

    @Test
    fun xosLockScreenDisabledWhenLauncherIsNotDefault() {
        context.getSharedPreferences("xos", Context.MODE_PRIVATE).edit().putBoolean("lockOn", true).commit()
        // In Robolectric sandbox packageManager default HOME is null / not XOS launcher
        assertFalse(shouldActivateXosLockScreen(context))
    }

    @Test
    fun depthAutoArrangeMovesBuriedItemsAndKeepsClearItems() {
        val mw = 40
        val mh = 80
        // Create alpha mask where top-left [0..19, 0..39] is covered by depth subject and right half is clear sky
        val mask = FloatArray(mw * mh)
        for (y in 0 until 40) {
            for (x in 0 until 20) {
                mask[y * mw + x] = 1f
            }
        }
        val items = listOf(
            HomeItem(id = "buried_widget", type = IT.WIDGET, page = 0, col = 0, row = 0, w = 2, h = 2, data = "weather_0"),
            HomeItem(id = "clear_app", type = IT.APP, page = 0, col = 3, row = 5, w = 1, h = 1, data = "com.example/app")
        )
        val result = XosDepthComposition.autoArrangeHomeItemsForDepth(
            items = items,
            gridCols = 4,
            gridRows = 6,
            currentPages = 2,
            gridLeftPx = 0f,
            gridTopPx = 0f,
            cellWPx = 100f,
            cellHPx = 100f,
            viewportW = 400f,
            viewportH = 600f,
            alphaMask = mask,
            maskW = mw,
            maskH = mh,
            srcW = 400,
            srcH = 600
        )

        assertTrue(result.relocatedCount >= 1)
        val movedWidget = result.items.first { it.id == "buried_widget" }
        assertTrue(movedWidget.col >= 2 || movedWidget.row >= 3)
        val clearApp = result.items.first { it.id == "clear_app" }
        assertEquals(3, clearApp.col)
        assertEquals(5, clearApp.row)
    }

    @Test
    fun clockOptionsAutoVsCustomColorDistinctionHolds() {
        val customRed = XosClockOptions.colorSwatches.first { it == 0xFFD9381EL }
        assertFalse(customRed == XosClockOptions.COLOR_AUTO_BW)
        assertTrue(XosClockOptions.appearanceNames.contains("Liquid Glass"))
        assertTrue(XosClockOptions.appearanceNames.contains("Frosted Glass"))
    }
}
