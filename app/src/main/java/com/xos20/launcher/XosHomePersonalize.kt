package com.xos20.launcher

import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageInstaller
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BlurOn
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.FormatSize
import androidx.compose.material.icons.rounded.Lens
import androidx.compose.material.icons.rounded.LockClock
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Title
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import kotlin.math.abs
import kotlin.math.roundToInt
import com.xos20.launcher.liquidglass.LiquidDropletSegmentedControl
import com.xos20.launcher.liquidglass.LiquidGlassManager
import com.xos20.launcher.liquidglass.adaptiveGlassInk
import com.xos20.launcher.liquidglass.isGlassSurfaceLight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * Tracks real Android PackageInstaller session progress by app package name
 * so active app installs render live progress arcs directly inside home/drawer icons.
 */
class PackageInstallTracker(private val ctx: Context) {
    private val _progress = MutableStateFlow<Map<String, Float>>(emptyMap())
    val progress: StateFlow<Map<String, Float>> = _progress.asStateFlow()

    private val sessionPkgMap = LinkedHashMap<Int, String>()
    private val unverifiedExisting = LinkedHashMap<Int, Float>()
    private var registered = false
    private val installer: PackageInstaller? = runCatching { ctx.packageManager.packageInstaller }.getOrNull()

    private val callback = object : PackageInstaller.SessionCallback() {
        override fun onCreated(sessionId: Int) {
            unverifiedExisting.remove(sessionId)
            syncSession(sessionId, fromProgressCallback = false)
        }
        override fun onBadgingChanged(sessionId: Int) = syncSession(sessionId, fromProgressCallback = false)
        override fun onActiveChanged(sessionId: Int, active: Boolean) {
            if (!active) {
                clearSession(sessionId)
            } else {
                syncSession(sessionId, fromProgressCallback = false)
            }
        }
        override fun onProgressChanged(sessionId: Int, progress: Float) =
            syncSession(sessionId, progress, fromProgressCallback = true)
        override fun onFinished(sessionId: Int, success: Boolean) = clearSession(sessionId)
    }

    private fun clearSession(sessionId: Int) {
        unverifiedExisting.remove(sessionId)
        val pkg = sessionPkgMap.remove(sessionId)
            ?: runCatching { installer?.getSessionInfo(sessionId)?.appPackageName }.getOrNull()
        if (pkg != null) {
            _progress.value = _progress.value - pkg
        }
    }

    private fun syncSession(
        sessionId: Int,
        explicitProgress: Float? = null,
        fromProgressCallback: Boolean = false
    ) {
        val info = runCatching { installer?.getSessionInfo(sessionId) }.getOrNull()
        processSessionEvent(
            sessionId = sessionId,
            pkg = info?.appPackageName,
            isActive = info?.isActive == true,
            progress = explicitProgress ?: (info?.progress ?: 0f),
            fromProgressCallback = fromProgressCallback
        )
    }

    internal fun ingestInitialSession(
        sessionId: Int,
        pkg: String?,
        isActive: Boolean,
        progress: Float
    ) {
        if (pkg.isNullOrBlank()) return
        val p = progress.coerceIn(0f, 1f)
        if (!isActive || p >= 0.99f || p <= 0.005f) return
        sessionPkgMap[sessionId] = pkg
        if (p >= 0.85f) {
            // OEM app stores/Play Store commonly leave staged/deferred sessions stuck at ~0.90f on already-installed apps.
            // Suppress them until a live onProgressChanged callback proves actual movement.
            unverifiedExisting[sessionId] = p
        } else {
            _progress.value = _progress.value + (pkg to p)
        }
    }

    internal fun processSessionEvent(
        sessionId: Int,
        pkg: String?,
        isActive: Boolean,
        progress: Float,
        fromProgressCallback: Boolean
    ) {
        if (pkg.isNullOrBlank()) {
            clearSession(sessionId)
            return
        }
        sessionPkgMap[sessionId] = pkg
        val p = progress.coerceIn(0f, 1f)
        if (!isActive || p >= 0.99f || p <= 0.005f) {
            unverifiedExisting.remove(sessionId)
            _progress.value = _progress.value - pkg
            return
        }
        val base = unverifiedExisting[sessionId]
        if (base != null) {
            if (fromProgressCallback && abs(p - base) >= 0.005f) {
                unverifiedExisting.remove(sessionId)
                _progress.value = _progress.value + (pkg to p)
            }
            return
        }
        if (!fromProgressCallback && p >= 0.85f && _progress.value[pkg] == null) {
            // Do not surface static ~90% staged OEM sessions triggered after start() unless live progress deltas arrive.
            unverifiedExisting[sessionId] = p
            return
        }
        _progress.value = _progress.value + (pkg to p)
    }

    fun start() {
        if (registered) return
        runCatching {
            installer?.registerSessionCallback(callback, Handler(Looper.getMainLooper()))
            unverifiedExisting.clear()
            sessionPkgMap.clear()
            _progress.value = emptyMap()
            installer?.mySessions?.forEach { info ->
                ingestInitialSession(
                    sessionId = info.sessionId,
                    pkg = info.appPackageName,
                    isActive = info.isActive,
                    progress = info.progress
                )
            }
            registered = true
        }
    }

    fun stop() {
        if (!registered) return
        runCatching {
            installer?.unregisterSessionCallback(callback)
        }
        unverifiedExisting.clear()
        registered = false
    }

    fun setSessionProgressForTest(pkg: String, value: Float?) {
        _progress.value = if (value == null || value >= 0.99f || value <= 0.005f) _progress.value - pkg
        else _progress.value + (pkg to value.coerceIn(0f, 1f))
    }
}

/**
 * XOS 16.2.0 Home Personalisation Bottom Bar shown during Edit Mode.
 */
@Composable
fun HomePersonalizeBottomBar(
    ui: Ui,
    onOpenDialog: (String) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val actions = remember {
        listOf(
            Triple("Wallpaper", Icons.Rounded.Wallpaper, "wall_preset"),
            Triple("Theme", Icons.Rounded.Brush, "ai_theme"),
            Triple("Widgets", Icons.Rounded.Widgets, "add_widget"),
            Triple("Settings", Icons.Rounded.Settings, "settings")
        )
    }
    val voidDarkGlass = remember {
        com.xos20.launcher.liquidglass.GlassTheme.config(com.xos20.launcher.liquidglass.GlassSlot.Pill).copy(
            dark = true,
            adaptive = false,
            tint = Color(0xFF1C1C20).copy(alpha = 0.56f),
            rimAlpha = 0.72f,
            rimDp = 1.0f,
            specAlpha = 0.48f,
            shadowDp = 6f,
            shadowAlpha = 0.14f
        )
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 8.dp)
            .testTag("home_personalize_bottom_bar"),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.Top
    ) {
        actions.forEach { (label, icon, key) ->
            PersonalizeActionPill(
                label = label,
                icon = icon,
                glassConfig = voidDarkGlass,
                testTag = "edit_action_$key",
                onClick = { onOpenDialog(key) }
            )
        }
    }
}

@Composable
private fun PersonalizeActionPill(
    label: String,
    icon: ImageVector,
    glassConfig: com.xos20.launcher.liquidglass.LiquidGlassConfig,
    testTag: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .springPress()
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 2.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(58.dp)
                .clip(CircleShape)
                .background(Color(0xFF1D1D21).copy(alpha = 0.54f))
                .border(
                    width = 0.9.dp,
                    brush = androidx.compose.ui.graphics.Brush.linearGradient(
                        0f to Color.White.copy(alpha = 0.52f),
                        0.45f to Color.White.copy(alpha = 0.14f),
                        1f to Color.White.copy(alpha = 0.36f)
                    ),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White,
                modifier = Modifier.size(25.dp)
            )
        }
        Text(
            text = label,
            color = Color.White.copy(alpha = 0.94f),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

/**
 * Per-Widget Instance Customisation Dialog (title, note text, timezone, 24h format, accent rim).
 */
@Composable
fun WidgetInstanceSettingsDialog(
    item: HomeItem,
    sp: SharedPreferences,
    onOpenStackEditor: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    val isSearchWidget = item.type == IT.SEARCH || item.data == "custom_0"
    val effectiveTemplateId = if (item.type == IT.SEARCH && item.data.isBlank()) "custom_0" else item.data
    val isWeatherWidget = effectiveTemplateId.startsWith("weather")
    val isMapsWidget = effectiveTemplateId == "custom_24"
    val isSmartStack = effectiveTemplateId == "custom_6" || effectiveTemplateId == "smart_stack"
    val existing = remember(item.id) { WidgetInstanceStore.get(sp, item.id) }
    var customTitle by remember { mutableStateOf(existing.customTitle) }
    var noteText by remember { mutableStateOf(existing.noteText) }
    var timeZoneId by remember { mutableStateOf(existing.timeZoneId) }
    var use24Hour by remember { mutableStateOf(existing.use24Hour) }
    var accentHex by remember { mutableStateOf(existing.accentHex) }
    val isOversizedClock = item.data == "clock_22"
    var showVoiceIcon by remember { mutableStateOf(existing.showVoiceIcon) }
    var showLensIcon by remember { mutableStateOf(existing.showLensIcon) }
    var clockFontIndex by remember { mutableIntStateOf(existing.clockFontIndex) }
    var clockAppearance by remember { mutableIntStateOf(existing.clockAppearance) }
    var clockWeight by remember { mutableIntStateOf(existing.clockWeight) }
    var clockVerticalStretch by remember { mutableFloatStateOf(existing.clockVerticalStretch) }
    var clockOpacity by remember { mutableFloatStateOf(existing.clockOpacity) }
    var clockAlignment by remember { mutableIntStateOf(existing.clockAlignment) }
    var clockDateStyle by remember { mutableIntStateOf(existing.clockDateStyle) }
    var clockShowDate by remember { mutableStateOf(existing.clockShowDate) }
    var weatherCity by remember(item.id) { mutableStateOf(XosWidgetsDataHub.getSavedCity(ctx)) }
    var mapHomeAddress by remember(item.id) { mutableStateOf(XosWidgetsDataHub.getMapAddress(ctx, "home")) }
    var mapWorkAddress by remember(item.id) { mutableStateOf(XosWidgetsDataHub.getMapAddress(ctx, "work")) }
    var selectedMaterial by remember(item.id) {
        mutableStateOf(WidgetInstanceStore.resolveMaterial(sp, item.id, effectiveTemplateId))
    }

    val timeZones = remember {
        listOf("" to "System Local", "UTC" to "UTC", "America/New_York" to "New York", "Europe/London" to "London", "Asia/Kolkata" to "IST", "Asia/Tokyo" to "Tokyo")
    }
    val accents = remember {
        listOf(0L, 0xFF00E5FFL, 0xFF38BDF8L, 0xFFA855F7L, 0xFF10B981L, 0xFFF43F5EL, 0xFFFBBF24L)
    }
    val palette = rememberPopupGlassPalette()
    val tickNow by rememberTick(15000)

    LaunchedEffect(Unit) {
        XosClockFonts.preloadAll(ctx)
    }

    val saveAndClose = {
        WidgetInstanceStore.save(
            sp,
            WidgetInstanceConfig(
                instanceId = item.id,
                customTitle = customTitle.trim(),
                noteText = noteText.trim(),
                timeZoneId = timeZoneId,
                use24Hour = use24Hour,
                accentHex = accentHex,
                material = selectedMaterial,
                showVoiceIcon = showVoiceIcon,
                showLensIcon = showLensIcon,
                clockFontIndex = clockFontIndex,
                clockAppearance = clockAppearance,
                clockWeight = clockWeight,
                clockVerticalStretch = clockVerticalStretch,
                clockOpacity = clockOpacity,
                clockAlignment = clockAlignment,
                clockDateStyle = clockDateStyle,
                clockShowDate = clockShowDate
            )
        )
        if (isWeatherWidget && weatherCity.isNotBlank()) {
            XosWidgetsDataHub.setSavedCity(ctx, weatherCity.trim())
        }
        if (isMapsWidget) {
            XosWidgetsDataHub.setMapAddress(ctx, "home", mapHomeAddress.trim())
            XosWidgetsDataHub.setMapAddress(ctx, "work", mapWorkAddress.trim())
        }
        onDismiss()
    }

    XosSettingsModalSheet(
        title = if (isSearchWidget) "Google Search Bar" else "Widget Settings",
        subtitle = "Customize ${if (isSearchWidget) "Google Search Capsule" else (WidgetCatalog.find(effectiveTemplateId)?.name ?: effectiveTemplateId)}",
        onDismiss = onDismiss,
        palette = palette,
        testTag = "widget_instance_settings_sheet",
        footer = {
            XosSettingsActionPill(
                label = "Reset",
                destructive = true,
                onClick = {
                    WidgetInstanceStore.remove(sp, item.id)
                    onDismiss()
                },
                palette = palette,
                modifier = Modifier.weight(0.85f)
            )
            XosSettingsActionPill(
                label = "Cancel",
                onClick = onDismiss,
                palette = palette,
                modifier = Modifier.weight(0.95f)
            )
            XosSettingsActionPill(
                label = "Save",
                primary = true,
                onClick = saveAndClose,
                palette = palette,
                modifier = Modifier.weight(1.1f)
            )
        }
    ) {
        XosSettingsPreferenceGroup(title = "Surface & Material", palette = palette) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                WidgetMaterial.entries.forEach { mat ->
                    val sel = selectedMaterial == mat
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .springPress()
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (sel) palette.accent else palette.controlTrack)
                            .border(
                                width = if (sel) 1.5.dp else 0.8.dp,
                                color = if (sel) palette.accent else palette.cardBorder,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { selectedMaterial = mat }
                            .padding(vertical = 10.dp)
                            .testTag("widget_material_${mat.id}"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = mat.label,
                            color = if (sel) palette.accentContent else palette.inkPrimary,
                            fontSize = 12.5.sp,
                            fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
            Text(
                text = if (selectedMaterial == WidgetMaterial.LIQUID_GLASS) {
                    "Uses live Liquid Glass Studio configuration"
                } else {
                    "Retains opaque solid surface design"
                },
                color = palette.inkSecondary,
                fontSize = 11.5.sp
            )
            XosSettingsActionRow(
                title = "Apply ${selectedMaterial.label} to All Similar",
                subtitle = "Updates every widget of this kind across pages",
                icon = Icons.Rounded.Widgets,
                showChevron = true,
                palette = palette,
                testTag = "widget_material_apply_all",
                onClick = {
                    WidgetInstanceStore.setKindMaterial(sp, effectiveTemplateId, selectedMaterial)
                    Toast.makeText(
                        ctx,
                        "Applied ${selectedMaterial.label} to all widgets of this kind",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            )
            if (isSmartStack && onOpenStackEditor != null) {
                XosSettingsDivider(palette, startIndent = 44.dp)
                XosSettingsActionRow(
                    title = "Edit Smart Stack Cards & Order",
                    icon = Icons.Rounded.AutoAwesome,
                    palette = palette,
                    onClick = onOpenStackEditor
                )
            }
        }

        XosSettingsPreferenceGroup(title = "Label & Content", palette = palette) {
            Text(
                text = if (isSearchWidget) "Search Hint Text" else "Custom Label",
                color = palette.inkSecondary,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
            BasicTextField(
                value = customTitle,
                onValueChange = { customTitle = it },
                textStyle = TextStyle(color = palette.inkPrimary, fontSize = 14.sp),
                singleLine = true,
                decorationBox = { inner ->
                    if (customTitle.isEmpty()) {
                        Text(
                            if (isSearchWidget) "Search Google..." else "Optional custom title",
                            color = palette.inkSecondary.copy(alpha = 0.6f),
                            fontSize = 14.sp
                        )
                    }
                    inner()
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(palette.controlTrack)
                    .padding(horizontal = 12.dp, vertical = 11.dp)
            )

            if (isSearchWidget) {
                XosSettingsDivider(palette)
                XosM3ExpressiveSwitchRow(
                    title = "Voice Search Mic",
                    icon = Icons.Rounded.Mic,
                    checked = showVoiceIcon,
                    onCheckedChange = { showVoiceIcon = it },
                    palette = palette
                )
                XosSettingsDivider(palette, startIndent = 44.dp)
                XosM3ExpressiveSwitchRow(
                    title = "Visual Lens Icon",
                    icon = Icons.Rounded.Lens,
                    checked = showLensIcon,
                    onCheckedChange = { showLensIcon = it },
                    palette = palette
                )
            } else if (isWeatherWidget) {
                Text("Weather Location City", color = palette.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                BasicTextField(
                    value = weatherCity,
                    onValueChange = { weatherCity = it },
                    textStyle = TextStyle(color = palette.inkPrimary, fontSize = 13.5.sp),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.controlTrack)
                        .padding(horizontal = 12.dp, vertical = 11.dp)
                )
            } else if (isMapsWidget) {
                Text("Home Address (Transit)", color = palette.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                BasicTextField(
                    value = mapHomeAddress,
                    onValueChange = { mapHomeAddress = it },
                    textStyle = TextStyle(color = palette.inkPrimary, fontSize = 13.5.sp),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.controlTrack)
                        .padding(horizontal = 12.dp, vertical = 11.dp)
                )
                Text("Work Address (Transit)", color = palette.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                BasicTextField(
                    value = mapWorkAddress,
                    onValueChange = { mapWorkAddress = it },
                    textStyle = TextStyle(color = palette.inkPrimary, fontSize = 13.5.sp),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.controlTrack)
                        .padding(horizontal = 12.dp, vertical = 11.dp)
                )
            } else if (item.data.startsWith("note") || item.data.startsWith("custom")) {
                Text("Widget Note / Content", color = palette.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                BasicTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    textStyle = TextStyle(color = palette.inkPrimary, fontSize = 13.5.sp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(68.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(palette.controlTrack)
                        .padding(12.dp)
                )
            }
        }

        if (item.data.startsWith("clock")) {
            XosSettingsPreferenceGroup(title = "Clock & Typography", palette = palette) {
                XosM3ExpressiveSwitchRow(
                    title = "24-Hour Clock",
                    icon = Icons.Rounded.Schedule,
                    checked = use24Hour,
                    onCheckedChange = { use24Hour = it },
                    palette = palette
                )

                Text("Time Zone", color = palette.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                XosSegmentedPillSelector(
                    options = timeZones.map { it.second },
                    selectedIndex = timeZones.indexOfFirst { it.first == timeZoneId }.coerceAtLeast(0),
                    onSelect = { idx -> timeZoneId = timeZones[idx].first },
                    palette = palette,
                    scrollable = true,
                    modifier = Modifier.fillMaxWidth(),
                    testTagPrefix = "widget_clock_tz"
                )

                if (isOversizedClock) {
                    val livePreviewText = remember(tickNow, use24Hour) {
                        formatClockPreviewTime(tickNow, use24Hour)
                    }
                    Text(
                        text = "Clock Font (${XosClockFonts.get(clockFontIndex).name})",
                        color = palette.inkSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(XosClockFonts.all, key = { it.id }) { spec ->
                            XosLiveClockFontCard(
                                spec = spec,
                                selected = clockFontIndex == spec.id,
                                formattedTime = livePreviewText,
                                accentColor = palette.accent,
                                isLightSurface = !palette.isDarkSheet,
                                onClick = { clockFontIndex = spec.id }
                            )
                        }
                    }

                    Text("Glass & Material Appearance", color = palette.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    XosSegmentedPillSelector(
                        options = XosClockOptions.appearanceNames,
                        selectedIndex = clockAppearance.coerceIn(0, XosClockOptions.appearanceNames.lastIndex),
                        onSelect = { clockAppearance = it },
                        palette = palette,
                        modifier = Modifier.fillMaxWidth(),
                        scrollable = true,
                        testTagPrefix = "widget_clock_appearance"
                    )

                    Text("Alignment", color = palette.inkSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                    XosSegmentedPillSelector(
                        options = XosClockOptions.alignmentNames,
                        selectedIndex = clockAlignment.coerceIn(0, XosClockOptions.alignmentNames.lastIndex),
                        onSelect = { clockAlignment = it },
                        palette = palette,
                        modifier = Modifier.fillMaxWidth(),
                        testTagPrefix = "widget_clock_alignment"
                    )

                    XosM3ExpressiveSwitchRow(
                        title = "Show Date Above Clock",
                        checked = clockShowDate,
                        onCheckedChange = { clockShowDate = it },
                        palette = palette
                    )

                    if (clockShowDate) {
                        XosSegmentedPillSelector(
                            options = XosClockOptions.dateStyleNames,
                            selectedIndex = clockDateStyle.coerceIn(0, XosClockOptions.dateStyleNames.lastIndex),
                            onSelect = { clockDateStyle = it },
                            palette = palette,
                            scrollable = true,
                            modifier = Modifier.fillMaxWidth(),
                            testTagPrefix = "widget_clock_datestyle"
                        )
                    }

                    XosSettingsDivider(palette)
                    XosExpressiveSliderRow(
                        title = "Weight",
                        value = clockWeight.toFloat(),
                        valueRange = 100f..900f,
                        valueText = "$clockWeight",
                        icon = Icons.Rounded.FormatSize,
                        palette = palette,
                        onValueChange = { clockWeight = ((it / 50f).roundToInt() * 50).coerceIn(100, 900) }
                    )
                    XosExpressiveSliderRow(
                        title = "Vertical Stretch",
                        value = clockVerticalStretch,
                        valueRange = 0.85f..2.05f,
                        valueText = "${(clockVerticalStretch * 100).roundToInt()}%",
                        icon = Icons.Rounded.Title,
                        palette = palette,
                        onValueChange = { clockVerticalStretch = it.coerceIn(0.85f, 2.05f) }
                    )
                    XosExpressiveSliderRow(
                        title = "Opacity",
                        value = clockOpacity,
                        valueRange = 0.25f..1.0f,
                        valueText = "${(clockOpacity * 100).roundToInt()}%",
                        icon = Icons.Rounded.Opacity,
                        palette = palette,
                        onValueChange = { clockOpacity = it.coerceIn(0.25f, 1.0f) }
                    )
                }
            }
        }

        XosSettingsPreferenceGroup(title = "Rim Accent", palette = palette) {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                accents.forEach { hex ->
                    val sel = accentHex == hex
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .springPress()
                            .clip(CircleShape)
                            .background(if (hex == 0L) palette.controlTrack else Color(hex))
                            .border(if (sel) 2.5.dp else 1.dp, if (sel) palette.accent else palette.cardBorder, CircleShape)
                            .clickable { accentHex = hex }
                    )
                }
            }
        }
    }
}

private data class RainStreakSeed(
    val xFrac: Float,
    val yOffset: Float,
    val lengthFrac: Float,
    val speedMult: Float,
    val alpha: Float,
    val widthDp: Float
)

@Composable
fun RainWallpaperEffectOverlay(
    modifier: Modifier = Modifier
) {
    val seeds = remember {
        List(44) { idx ->
            val h1 = ((idx * 73 + 19) % 100) / 100f
            val h2 = ((idx * 137 + 41) % 100) / 100f
            val h3 = ((idx * 53 + 7) % 100) / 100f
            RainStreakSeed(
                xFrac = h1,
                yOffset = h2,
                lengthFrac = 0.035f + h3 * 0.045f,
                speedMult = 1.0f + (idx % 3) * 0.35f,
                alpha = 0.14f + (idx % 5) * 0.055f,
                widthDp = if (idx % 4 == 0) 1.6f else 1.1f
            )
        }
    }
    val transition = rememberInfiniteTransition(label = "void_rain_wall")
    val fallPhase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "rain_fall"
    )
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val slantX = -w * 0.032f
        seeds.forEach { s ->
            val rawY = (s.yOffset + fallPhase * s.speedMult) % 1.18f - 0.12f
            val x0 = s.xFrac * w
            val y0 = rawY * h
            val len = h * s.lengthFrac
            drawLine(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        Color.Transparent,
                        Color.White.copy(alpha = s.alpha * 0.65f),
                        Color.White.copy(alpha = s.alpha)
                    ),
                    startY = y0,
                    endY = y0 + len
                ),
                start = Offset(x0, y0),
                end = Offset(x0 + slantX, y0 + len),
                strokeWidth = s.widthDp.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        // Subtle water droplets resting on glass surface
        for (i in 0 until 14) {
            val dx = ((i * 89 + 23) % 94 + 3) / 100f * w
            val dy = ((i * 61 + 17) % 88 + 6) / 100f * h
            val r = (1.6f + (i % 3) * 0.9f).dp.toPx()
            drawCircle(
                color = Color.White.copy(alpha = 0.22f),
                radius = r,
                center = Offset(dx, dy)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.45f),
                radius = r * 0.35f,
                center = Offset(dx - r * 0.28f, dy - r * 0.28f)
            )
        }
    }
}

/**
 * Full-screen Wallpaper & Effects Preview matching Void Launcher Screenshot 4.
 * Top bar: Cancel (dark glass) | Apply (blue pill).
 * Center: Rounded phone mockup with 2:32 clock, 2 widget cards, 4x2 app tiles, page dots, 4 dock tiles,
 * swipeable wallpaper presets + live 3D Effect / Blur / Rain preview.
 * Bottom: Circular toggles (3d effect | Blur | Rain) + compact Gallery / Destination / Library row.
 */
@Composable
fun VoidWallpaperEffectsPreviewDialog(
    currentHomeWall: Bitmap?,
    initial3dEffect: Boolean,
    initialBlur: Boolean,
    initialRain: Boolean,
    onPickFromGallery: (WallpaperTarget) -> Unit,
    onOpenLibrary: () -> Unit,
    onApply: (selectedPresetResId: Int?, target: WallpaperTarget, enable3d: Boolean, enableBlur: Boolean, enableRain: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    val presets = remember {
        listOf<Pair<String, Int?>>(
            "Current Wallpaper" to null,
            "VoidUI Obsidian" to com.example.R.drawable.img_voidui_flagship_wp,
            "Bugatti Bolide" to com.example.R.drawable.wp_bugatti_bolide_default,
            "Bugatti Chiron White" to com.example.R.drawable.img_bugatti_white_wp,
            "Tomioka Giyu" to com.example.R.drawable.wp_giyu_overlook,
            "Tanjiro Clean" to com.example.R.drawable.wp_tanjiro_clean,
            "Mountain Sunset" to com.example.R.drawable.wp_mountain_sunset,
            "Anime Forest" to com.example.R.drawable.wp_anime_forest,
            "Aurora Nebula" to com.example.R.drawable.wp_aurora_nebula,
            "Bronze Ribbon" to com.example.R.drawable.wp_bronze_ribbon
        )
    }
    var draft3d by remember { mutableStateOf(initial3dEffect) }
    var draftBlur by remember { mutableStateOf(initialBlur) }
    var draftRain by remember { mutableStateOf(initialRain) }
    var selectedTarget by remember { mutableStateOf(WallpaperTarget.BOTH) }

    val pagerState = rememberPagerState(initialPage = 0, pageCount = { presets.size })
    val selectedPresetResId = presets[pagerState.currentPage].second

    val currentBlurredBitmap by produceState<Bitmap?>(initialValue = null, currentHomeWall) {
        value = withContext(Dispatchers.Default) {
            currentHomeWall?.let { WallpaperStore.blur(it, scale = 5, r = 10) }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF141518), Color(0xFF1B1C20), Color(0xFF121316))
                    )
                )
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("wall_preset_sheet")
        ) {
            // Subtle atmospheric ambient backdrop derived from current wall
            (if (draftBlur && currentBlurredBitmap != null) currentBlurredBitmap else currentHomeWall)?.let { bg ->
                Image(
                    bitmap = bg.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = 0.24f,
                    modifier = Modifier.fillMaxSize().blur(28.dp)
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top Action Bar: Cancel | Apply
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 88.dp, minHeight = 42.dp)
                            .springPress()
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.14f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.20f), CircleShape)
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 22.dp)
                            .testTag("wall_effects_cancel_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Cancel",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 88.dp, minHeight = 42.dp)
                            .springPress()
                            .clip(CircleShape)
                            .background(Color(0xFF4A7DFF))
                            .clickable {
                                onApply(selectedPresetResId, selectedTarget, draft3d, draftBlur, draftRain)
                            }
                            .padding(horizontal = 24.dp)
                            .testTag("wall_effects_apply_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Apply",
                            color = Color.White,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Centered Phone Screen Preview Card (Swipeable presets + live effects)
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    HorizontalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxHeight()
                            .aspectRatio(9f / 18.8f, matchHeightConstraintsFirst = true)
                            .shadow(26.dp, RoundedCornerShape(28.dp), spotColor = Color.Black.copy(alpha = 0.5f))
                            .clip(RoundedCornerShape(28.dp))
                            .background(Color(0xFF0E0F12))
                            .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(28.dp))
                    ) { page ->
                        val (_, resId) = presets[page]
                        Box(modifier = Modifier.fillMaxSize()) {
                            val imgMod = Modifier
                                .fillMaxSize()
                                .then(if (draftBlur) Modifier.blur(18.dp) else Modifier)
                                .then(
                                    if (draft3d) Modifier.graphicsLayer {
                                        scaleX = 1.06f
                                        scaleY = 1.06f
                                    } else Modifier
                                )
                            if (resId == null) {
                                val bmpToShow = if (draftBlur && currentBlurredBitmap != null) currentBlurredBitmap else currentHomeWall
                                if (bmpToShow != null) {
                                    Image(
                                        bitmap = bmpToShow.asImageBitmap(),
                                        contentDescription = "Wallpaper Preview",
                                        contentScale = ContentScale.Crop,
                                        modifier = imgMod
                                    )
                                } else {
                                    Image(
                                        painter = painterResource(id = com.example.R.drawable.wp_bugatti_bolide_default),
                                        contentDescription = "Wallpaper Preview",
                                        contentScale = ContentScale.Crop,
                                        modifier = imgMod
                                    )
                                }
                            } else {
                                Image(
                                    painter = painterResource(id = resId),
                                    contentDescription = presets[page].first,
                                    contentScale = ContentScale.Crop,
                                    modifier = imgMod
                                )
                            }

                            if (draftRain) {
                                RainWallpaperEffectOverlay(modifier = Modifier.fillMaxSize())
                            }

                            // Mock Home Screen Layout matching Screenshot 4
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 16.dp, vertical = 18.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                // Clock preview "2:32"
                                Text(
                                    text = "2:32",
                                    color = Color.White,
                                    fontSize = 52.sp,
                                    fontWeight = FontWeight.Normal,
                                    letterSpacing = (-1).sp,
                                    modifier = Modifier.padding(top = 6.dp)
                                )

                                // Middle Widgets (2 square cards) + 4x2 Icons + Page Dots
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        repeat(2) {
                                            Box(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .aspectRatio(1f)
                                                    .clip(RoundedCornerShape(18.dp))
                                                    .background(Color.White.copy(alpha = 0.24f))
                                            )
                                        }
                                    }

                                    repeat(2) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            repeat(4) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(34.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(Color.White.copy(alpha = 0.24f))
                                                )
                                            }
                                        }
                                    }

                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(top = 2.dp)
                                    ) {
                                        Box(Modifier.size(5.dp).clip(CircleShape).background(Color.White))
                                        Box(Modifier.size(5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.35f)))
                                        Box(Modifier.size(5.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.35f)))
                                    }
                                }

                                // 4 Dock Placeholder Icons
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    repeat(4) {
                                        Box(
                                            modifier = Modifier
                                                .size(36.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(Color.White.copy(alpha = 0.24f))
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Compact source & target quick strip
                Row(
                    modifier = Modifier
                        .padding(top = 10.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VoidEffectMiniPill(
                        label = "Gallery",
                        selected = false,
                        onClick = { onPickFromGallery(selectedTarget) }
                    )
                    val targetLabel = when (selectedTarget) {
                        WallpaperTarget.HOME -> "Target: Home"
                        WallpaperTarget.LOCK -> "Target: Lock"
                        WallpaperTarget.BOTH -> "Target: Both"
                    }
                    VoidEffectMiniPill(
                        label = targetLabel,
                        selected = true,
                        onClick = {
                            selectedTarget = when (selectedTarget) {
                                WallpaperTarget.BOTH -> WallpaperTarget.HOME
                                WallpaperTarget.HOME -> WallpaperTarget.LOCK
                                WallpaperTarget.LOCK -> WallpaperTarget.BOTH
                            }
                        }
                    )
                    VoidEffectMiniPill(
                        label = "Library",
                        selected = false,
                        onClick = onOpenLibrary
                    )
                }

                // Bottom Circular Effect Toggles matching Screenshot 4: 3d effect | Blur  Rain
                Row(
                    modifier = Modifier
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VoidWallEffectToggleButton(
                        label = "3d effect",
                        icon = Icons.Rounded.ViewInAr,
                        selected = draft3d,
                        testTag = "wall_effect_3d_btn",
                        onClick = { draft3d = !draft3d }
                    )

                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(34.dp)
                            .offset(y = (-10).dp)
                            .background(Color.White.copy(alpha = 0.22f))
                    )

                    VoidWallEffectToggleButton(
                        label = "Blur",
                        icon = Icons.Rounded.BlurOn,
                        selected = draftBlur,
                        testTag = "wall_effect_blur_btn",
                        onClick = { draftBlur = !draftBlur }
                    )

                    VoidWallEffectToggleButton(
                        label = "Rain",
                        icon = Icons.Rounded.WaterDrop,
                        selected = draftRain,
                        testTag = "wall_effect_rain_btn",
                        onClick = { draftRain = !draftRain }
                    )
                }
            }
        }
    }
}

@Composable
private fun VoidEffectMiniPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) Color(0xFF4A7DFF).copy(alpha = 0.25f) else Color.White.copy(alpha = 0.10f))
            .border(0.8.dp, if (selected) Color(0xFF4A7DFF).copy(alpha = 0.7f) else Color.White.copy(alpha = 0.16f), CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            color = Color.White.copy(alpha = if (selected) 1f else 0.85f),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun VoidWallEffectToggleButton(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .springPress()
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(
                    if (selected) Color.White.copy(alpha = 0.26f)
                    else Color.White.copy(alpha = 0.10f)
                )
                .border(
                    width = if (selected) 1.2.dp else 0.8.dp,
                    color = if (selected) Color.White.copy(alpha = 0.72f) else Color.White.copy(alpha = 0.16f),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = Color.White.copy(alpha = if (selected) 1f else 0.65f),
                modifier = Modifier.size(24.dp)
            )
        }
        Text(
            text = label,
            color = Color.White.copy(alpha = if (selected) 1f else 0.58f),
            fontSize = 12.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
        )
    }
}

