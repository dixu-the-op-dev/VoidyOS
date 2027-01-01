package com.xos20.launcher

import android.graphics.Bitmap
import android.text.format.DateFormat
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SignalCellularAlt
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiCalling3
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import com.xos20.launcher.iosapps.TorchSvgIcon
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Exact 756px-wide OriginOS 6 Control Center reference geometry & root-aligned frosted optics.
 * Mirrors MainActivity_930355d0.kt pixel-for-pixel while wiring every control to real Android state.
 */
@Immutable
internal data class OriginGlassContext(
    val frost: ImageBitmap?,
    val screen: IntSize,
    val u: Float
)

internal val LocalOriginGlass = staticCompositionLocalOf {
    OriginGlassContext(frost = null, screen = IntSize.Zero, u = 1f)
}

/** One design pixel of the 756px-wide reference screenshot. */
@Composable
internal fun Int.ccD(): Dp = (this * LocalOriginGlass.current.u).dp

@Composable
internal fun Int.ccSp(): TextUnit = with(LocalDensity.current) { this@ccSp.ccD().toSp() }

/**
 * Authentic frosted glass: samples the deeply blurred wallpaper (frost r=9, 3-pass)
 * aligned to this tile's exact screen position, overlays a delicate tint, and adds a faint white border.
 */
@Composable
internal fun Modifier.originFrosted(
    shape: Shape,
    tint: Color = Color.White.copy(alpha = 0.14f)
): Modifier {
    val glass = LocalOriginGlass.current
    var pos by remember { mutableStateOf(Offset.Zero) }
    return onGloballyPositioned { pos = it.positionInRoot() }
        .clip(shape)
        .drawBehind {
            val frostBmp = glass.frost
            var drewFrost = false
            if (frostBmp != null && glass.screen.width > 0 && glass.screen.height > 0) {
                drewFrost = runCatching {
                    drawImage(
                        image = frostBmp,
                        dstOffset = IntOffset(-pos.x.toInt(), -pos.y.toInt()),
                        dstSize = glass.screen
                    )
                    true
                }.getOrDefault(false)
            }
            if (!drewFrost) {
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.16f), Color.White.copy(alpha = 0.08f))
                    )
                )
            }
            drawRect(tint)
        }
        .border(
            width = 1.dp,
            brush = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.35f), Color.White.copy(alpha = 0.08f))
            ),
            shape = shape
        )
}

@Immutable
data class OriginCcTileItem(
    val id: String,
    val label: String,
    val icon: ImageVector,
    val supported: Boolean = true
)

/**
 * Data-driven button list matching the 756px reference 4x3 grid.
 * Add more entries here — extra items wrap automatically into rows of 4 and scroll smoothly.
 */
val DEFAULT_ORIGIN_CC_TILES: List<OriginCcTileItem> = listOf(
    OriginCcTileItem("vowifi", "VoWiFi", Icons.Rounded.WifiCalling3),
    OriginCcTileItem("bt", "Bluetooth", Icons.Rounded.Bluetooth),
    OriginCcTileItem("rot", "Auto-rotate", Icons.Rounded.ScreenRotation),
    OriginCcTileItem("torch", "Flashlight", Icons.Rounded.FlashlightOn),
    OriginCcTileItem("loc", "Location", Icons.Rounded.LocationOn),
    OriginCcTileItem("hotspot", "Personal\nhotspot", Icons.Rounded.WifiTethering),
    OriginCcTileItem("device_controls", "Device\ncontrols", Icons.Rounded.Home),
    OriginCcTileItem("wallet", "Wallet", Icons.Rounded.AccountBalanceWallet),
    OriginCcTileItem("quick_share", "Quick Share", Icons.Rounded.Link),
    OriginCcTileItem("calc", "Calculator", Icons.Rounded.Calculate),
    OriginCcTileItem("ultra_game", "Ultra Game\nMode", Icons.Rounded.SportsEsports),
    OriginCcTileItem("qr", "Scan code", Icons.Rounded.QrCodeScanner)
)

private val CC_GREEN = Color(0xFF4CD471)
private val CC_BLUE = Color(0xFF4594F5)
private val CC_DND_PURPLE = Color(0xFF7B6CF6)

@Composable
internal fun OriginOs6ReferencePanel(
    softBackdrop: ImageBitmap?,
    frostBackdrop: ImageBitmap?,
    panelProgress: Float,
    tiles: List<OriginCcTileItem>,
    wifiOn: Boolean,
    cellOn: Boolean,
    airOn: Boolean,
    vibOn: Boolean,
    silentOn: Boolean,
    dndOn: Boolean,
    headsetConnected: Boolean,
    volume: Float,
    brightness: Float,
    mediaTitle: String?,
    mediaArt: Bitmap?,
    isPlaying: Boolean,
    isTileOn: (String) -> Boolean,
    isTileEnabled: (String) -> Boolean,
    tileActiveTint: (String) -> Color,
    onWifiClick: () -> Unit,
    onWifiLongPress: () -> Unit,
    onCellClick: () -> Unit,
    onCellLongPress: () -> Unit,
    onAirClick: () -> Unit,
    onOpenMedia: () -> Unit,
    onCast: () -> Unit,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onVibrateClick: () -> Unit,
    onSilentClick: () -> Unit,
    onDndClick: () -> Unit,
    onVolumeChange: (Float) -> Unit,
    onVolumeLongPress: () -> Unit,
    onBrightnessChange: (Float) -> Unit,
    onBrightnessDragEnd: () -> Unit,
    onBrightnessLongPress: () -> Unit,
    onTileClick: (String) -> Unit,
    onTileLongPress: (String, String) -> Unit,
    carrierLabel: String = "",
    networkType: String = "",
    batteryPct: Int = 100,
    isCharging: Boolean = false,
    isVolte: Boolean = false,
    statusTick: Int = 0
) {
    var rootSize by remember { mutableStateOf(IntSize.Zero) }
    val scrollState = rememberScrollState()

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { rootSize = it }
            .testTag("control_center_root"),
        contentAlignment = Alignment.TopCenter
    ) {
        // Full-screen soft blurred background (r=3, 3-pass) with resilient frosted fallback
        val clampedAlpha = (panelProgress * 1.1f).coerceIn(0.35f, 1f)
        if (softBackdrop != null) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                runCatching {
                    drawImage(
                        image = softBackdrop,
                        dstSize = IntSize(
                            size.width.toInt().coerceAtLeast(1),
                            size.height.toInt().coerceAtLeast(1)
                        ),
                        alpha = clampedAlpha
                    )
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xCC24302B),
                                Color(0xCC1E2429),
                                Color(0xCC2A2322)
                            )
                        )
                    )
            )
        }
        // Subtle atmospheric veil so white typography stays legible over any wallpaper
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.10f * clampedAlpha))
        )

        val safeWidth = maxWidth.value.coerceIn(320f, 480f)
        val u = safeWidth / 756f
        CompositionLocalProvider(LocalOriginGlass provides OriginGlassContext(frostBackdrop, rootSize, u)) {
            Column(
                modifier = Modifier
                    .width(756.ccD())
                    .fillMaxHeight()
                    .verticalScroll(scrollState)
                    .safeDrawingPadding()
                    .padding(start = 73.ccD(), end = 73.ccD(), top = 18.ccD(), bottom = 60.ccD())
            ) {
                OriginRefStatusRow(
                    carrierLabel = carrierLabel,
                    networkType = networkType,
                    wifiOn = wifiOn,
                    cellOn = cellOn,
                    airOn = airOn,
                    vibOn = vibOn,
                    silentOn = silentOn,
                    dndOn = dndOn,
                    isVolte = isVolte,
                    batteryPct = batteryPct,
                    isCharging = isCharging,
                    statusTick = statusTick
                )

                Spacer(Modifier.height(26.ccD()))

                // Row 1: Exact 283x283 Network & Media square cards with 44 gap
                Row(horizontalArrangement = Arrangement.spacedBy(44.ccD())) {
                    OriginRefNetworkCard(
                        wifiOn = wifiOn,
                        cellOn = cellOn,
                        airOn = airOn,
                        onWifiClick = onWifiClick,
                        onWifiLongPress = onWifiLongPress,
                        onCellClick = onCellClick,
                        onCellLongPress = onCellLongPress,
                        onAirClick = onAirClick
                    )
                    OriginRefMediaCard(
                        title = mediaTitle,
                        artwork = mediaArt,
                        isPlaying = isPlaying,
                        onOpenMedia = onOpenMedia,
                        onCast = onCast,
                        onPrev = onPrev,
                        onPlayPause = onPlayPause,
                        onNext = onNext
                    )
                }

                Spacer(Modifier.height(45.ccD()))

                // Row 2: Stacked Ringer + DND pills (283 wide) | Tall Volume + Brightness sliders (121x286)
                Row {
                    Column(
                        modifier = Modifier.width(283.ccD()),
                        verticalArrangement = Arrangement.spacedBy(44.ccD())
                    ) {
                        OriginRefRingerPill(
                            vibOn = vibOn,
                            silentOn = silentOn,
                            onVibrateClick = onVibrateClick,
                            onSilentClick = onSilentClick
                        )
                        OriginRefDndPill(
                            dndOn = dndOn,
                            onClick = onDndClick
                        )
                    }
                    Spacer(Modifier.width(43.ccD()))
                    OriginRefVerticalSlider(
                        value = volume,
                        icon = if (headsetConnected) Icons.Rounded.Headphones else Icons.AutoMirrored.Rounded.VolumeUp,
                        activeTint = CC_BLUE,
                        isAutoBrightness = false,
                        contentDescription = if (headsetConnected) "Headphone Volume" else "Volume",
                        onValueChange = onVolumeChange,
                        onDragEnd = {},
                        onLongPress = onVolumeLongPress,
                        modifier = Modifier.testTag("cc_volume_slider")
                    )
                    Spacer(Modifier.width(42.ccD()))
                    OriginRefVerticalSlider(
                        value = brightness,
                        icon = null,
                        activeTint = Color(0xFF555555),
                        isAutoBrightness = true,
                        contentDescription = "Brightness",
                        onValueChange = onBrightnessChange,
                        onDragEnd = onBrightnessDragEnd,
                        onLongPress = onBrightnessLongPress,
                        modifier = Modifier.testTag("cc_brightness_slider")
                    )
                }

                Spacer(Modifier.height(44.ccD()))

                // Row 3+: Data-driven grid of 4 circular frosted tiles (120px, 43px gap, 195px row height)
                val rows = remember(tiles) { tiles.chunked(4) }
                rows.forEachIndexed { rowIdx, row ->
                    key(rowIdx) {
                        Row(
                            modifier = Modifier.height(195.ccD()),
                            horizontalArrangement = Arrangement.spacedBy(43.ccD())
                        ) {
                            row.forEach { tile ->
                                key(tile.id) {
                                    OriginRefTileButton(
                                        tile = tile,
                                        isOn = isTileOn(tile.id),
                                        enabled = tile.supported && isTileEnabled(tile.id),
                                        activeTint = tileActiveTint(tile.id),
                                        onClick = { onTileClick(tile.id) },
                                        onLongPress = { onTileLongPress(tile.id, tile.label.replace("\n", " ")) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OriginRefOrb(
    active: Boolean,
    sizePx: Int = 98,
    activeColor: Color = CC_GREEN,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (active) activeColor else Color.White.copy(alpha = 0.16f),
        label = "origin_ref_orb_bg"
    )
    Box(
        modifier = modifier
            .size(sizePx.ccD())
            .clip(CircleShape)
            .background(bg)
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            ),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun OriginRefLabel(
    text: String,
    sizePx: Int = 25,
    alpha: Float = 1f,
    modifier: Modifier = Modifier
) {
    Text(
        text = text,
        modifier = modifier,
        color = Color.White.copy(alpha = alpha),
        fontSize = sizePx.ccSp(),
        lineHeight = (sizePx + 4).ccSp(),
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center,
        softWrap = false
    )
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OriginRefNetworkCard(
    wifiOn: Boolean,
    cellOn: Boolean,
    airOn: Boolean,
    onWifiClick: () -> Unit,
    onWifiLongPress: () -> Unit,
    onCellClick: () -> Unit,
    onCellLongPress: () -> Unit,
    onAirClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(283.ccD())
            .originFrosted(RoundedCornerShape(70.ccD()))
    ) {
        // Wi-Fi top capsule hit area (real state: green or frosted blue when ON)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(142.ccD())
                .combinedClickable(onClick = onWifiClick, onLongClick = onWifiLongPress)
                .testTag("cc_wifi_pill")
        ) {}
        OriginRefOrb(
            active = wifiOn,
            sizePx = 98,
            activeColor = CC_BLUE,
            onClick = onWifiClick,
            onLongClick = onWifiLongPress,
            modifier = Modifier.offset(26.ccD(), 25.ccD())
        ) {
            Icon(
                imageVector = Icons.Rounded.Wifi,
                contentDescription = "Wi-Fi",
                modifier = Modifier.size((98 * 11 / 20).ccD()),
                tint = Color.White
            )
        }
        OriginRefLabel(
            text = "Wi-Fi",
            modifier = Modifier.offset(142.ccD(), 60.ccD())
        )
        Box(
            modifier = Modifier
                .offset(35.ccD(), 142.ccD())
                .size(213.ccD(), 2.ccD())
                .background(Color.White.copy(alpha = 0.30f))
        )
        OriginRefOrb(
            active = cellOn,
            sizePx = 98,
            activeColor = CC_GREEN,
            onClick = onCellClick,
            onLongClick = onCellLongPress,
            modifier = Modifier
                .offset(26.ccD(), 160.ccD())
                .testTag("cc_mobile_data_pill")
        ) {
            OriginMobileDataIcon(tint = Color.White, size = 54.ccD())
        }
        OriginRefOrb(
            active = airOn,
            sizePx = 98,
            activeColor = Color(0xFFF59E0B),
            onClick = onAirClick,
            modifier = Modifier
                .offset(159.ccD(), 160.ccD())
                .testTag("cc_airplane_orb")
        ) {
            Icon(
                imageVector = Icons.Rounded.Flight,
                contentDescription = "Airplane Mode",
                modifier = Modifier
                    .size((98 * 11 / 20).ccD())
                    .rotate(90f),
                tint = Color.White
            )
        }
    }
}

@Composable
private fun OriginRefMediaCard(
    title: String?,
    artwork: Bitmap?,
    isPlaying: Boolean,
    onOpenMedia: () -> Unit,
    onCast: () -> Unit,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(283.ccD())
            .originFrosted(RoundedCornerShape(70.ccD()))
            .clickable(onClick = onOpenMedia)
            .testTag("cc_media_card")
    ) {
        if (artwork != null && !artwork.isRecycled) {
            Image(
                bitmap = artwork.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(0.26f)
            )
        }
        Box(
            modifier = Modifier
                .offset(21.ccD(), 21.ccD())
                .size(90.ccD())
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.85f)),
            contentAlignment = Alignment.Center
        ) {
            if (artwork != null && !artwork.isRecycled) {
                Image(
                    bitmap = artwork.asImageBitmap(),
                    contentDescription = "Album art",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    modifier = Modifier.size(60.ccD()),
                    tint = Color(0xFF7D8A75)
                )
            }
        }
        Box(
            modifier = Modifier
                .offset(212.ccD(), 19.ccD())
                .minimumInteractiveComponentSize()
                .size(52.ccD())
                .clip(CircleShape)
                .clickable(onClick = onCast),
            contentAlignment = Alignment.Center
        ) {
            OriginCastOutputIcon(tint = Color.White.copy(alpha = 0.42f), size = 38.ccD())
        }
        Text(
            text = title ?: if (isPlaying) "Playing" else "Not playing",
            modifier = Modifier
                .offset(24.ccD(), 134.ccD())
                .width(235.ccD()),
            color = Color.White,
            fontSize = 25.ccSp(),
            lineHeight = 29.ccSp(),
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Row(
            modifier = Modifier
                .offset(16.ccD(), 200.ccD())
                .width(251.ccD()),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = "Previous",
                modifier = Modifier
                    .size(64.ccD())
                    .clip(CircleShape)
                    .clickable(onClick = onPrev),
                tint = Color.White
            )
            Icon(
                imageVector = if (isPlaying && title != null) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = "Play or Pause",
                modifier = Modifier
                    .size(64.ccD())
                    .clip(CircleShape)
                    .clickable(onClick = onPlayPause),
                tint = Color.White
            )
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = "Next",
                modifier = Modifier
                    .size(64.ccD())
                    .clip(CircleShape)
                    .clickable(onClick = onNext),
                tint = Color.White
            )
        }
    }
}

@Composable
private fun OriginRefRingerPill(
    vibOn: Boolean,
    silentOn: Boolean,
    onVibrateClick: () -> Unit,
    onSilentClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(283.ccD(), 121.ccD())
            .originFrosted(CircleShape)
            .testTag("cc_split_sound_pill")
    ) {
        OriginRefOrb(
            active = vibOn,
            sizePx = 92,
            activeColor = CC_BLUE,
            onClick = onVibrateClick,
            modifier = Modifier.offset(23.ccD(), 14.ccD())
        ) {
            OriginVibrateIcon(tint = Color.White, size = 50.ccD())
        }
        Box(
            modifier = Modifier
                .offset(141.ccD(), 39.ccD())
                .size(2.ccD(), 43.ccD())
                .background(Color.White.copy(alpha = 0.30f))
        )
        OriginRefOrb(
            active = silentOn,
            sizePx = 92,
            activeColor = Color(0xFFFF453A),
            onClick = onSilentClick,
            modifier = Modifier.offset(168.ccD(), 14.ccD())
        ) {
            Icon(
                imageVector = Icons.Rounded.NotificationsOff,
                contentDescription = "Mute",
                modifier = Modifier.size((92 * 11 / 20).ccD()),
                tint = Color.White
            )
        }
    }
}

@Composable
private fun OriginRefDndPill(
    dndOn: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(283.ccD(), 121.ccD())
            .originFrosted(CircleShape)
            .clickable(onClick = onClick)
            .testTag("cc_focus_pill")
    ) {
        OriginRefOrb(
            active = dndOn,
            sizePx = 92,
            activeColor = CC_DND_PURPLE,
            onClick = onClick,
            modifier = Modifier.offset(19.ccD(), 14.ccD())
        ) {
            Icon(
                imageVector = Icons.Rounded.DarkMode,
                contentDescription = "Do Not Disturb",
                modifier = Modifier.size((92 * 11 / 20).ccD()),
                tint = Color.White
            )
        }
        Text(
            text = "Do Not\nDisturb",
            modifier = Modifier.offset(137.ccD(), 30.ccD()),
            color = Color.White,
            fontSize = 26.ccSp(),
            lineHeight = 30.ccSp(),
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun OriginRefVerticalSlider(
    value: Float,
    icon: ImageVector?,
    activeTint: Color,
    isAutoBrightness: Boolean,
    contentDescription: String,
    onValueChange: (Float) -> Unit,
    onDragEnd: () -> Unit,
    onLongPress: () -> Unit,
    modifier: Modifier = Modifier
) {
    var localVal by remember(value) { mutableFloatStateOf(value.coerceIn(0f, 1f)) }
    val shape = RoundedCornerShape(60.ccD())
    val onWhiteFill = localVal >= 0.22f
    val glyphTint = if (onWhiteFill) activeTint else Color.White.copy(alpha = 0.94f)

    Box(
        modifier = modifier
            .size(121.ccD(), 286.ccD())
            .originFrosted(shape)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { off ->
                        val h = size.height.coerceAtLeast(1).toFloat()
                        val next = (1f - off.y / h).coerceIn(0f, 1f)
                        localVal = next
                        onValueChange(next)
                        onDragEnd()
                    },
                    onLongPress = { onLongPress() }
                )
            }
            .pointerInput(Unit) {
                detectVerticalDragGestures(
                    onDragEnd = { onDragEnd() },
                    onVerticalDrag = { change, drag ->
                        change.consume()
                        val h = size.height.coerceAtLeast(1).toFloat()
                        val next = (localVal - drag / h).coerceIn(0f, 1f)
                        localVal = next
                        onValueChange(next)
                    }
                )
            },
        contentAlignment = Alignment.BottomCenter
    ) {
        // Draw-phase fill for 120/144 FPS smoothness without recomposing layout children
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    val frac = localVal.coerceIn(0f, 1f)
                    if (frac > 0.005f) {
                        val fh = size.height * frac
                        drawRect(
                            color = Color.White.copy(alpha = 0.92f),
                            topLeft = Offset(0f, size.height - fh),
                            size = androidx.compose.ui.geometry.Size(size.width, fh)
                        )
                    }
                }
        )
        Box(
            modifier = Modifier
                .padding(bottom = 26.ccD())
                .size(62.ccD()),
            contentAlignment = Alignment.Center
        ) {
            if (isAutoBrightness) {
                OriginAutoBrightnessIcon(
                    tint = glyphTint,
                    size = 62.ccD(),
                    showAutoLetter = true
                )
            } else if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    modifier = Modifier.size(62.ccD()),
                    tint = glyphTint
                )
            }
        }
        // Subtle outer border above white fill so full brightness still shows crisp frosted rim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .border(
                    width = 1.dp,
                    brush = Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.35f), Color.White.copy(alpha = 0.08f))
                    ),
                    shape = shape
                )
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OriginRefTileButton(
    tile: OriginCcTileItem,
    isOn: Boolean,
    enabled: Boolean,
    activeTint: Color,
    onClick: () -> Unit,
    onLongPress: () -> Unit
) {
    val alpha = if (enabled) 1f else 0.40f
    val fillAlpha by animateFloatAsState(
        targetValue = if (isOn) 0.95f else 0.14f,
        label = "origin_ref_tile_fill"
    )
    val glyphTint = if (isOn) activeTint else Color.White.copy(alpha = alpha)

    Column(
        modifier = Modifier.width(120.ccD()),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(120.ccD())
                .originFrosted(CircleShape, Color.White.copy(alpha = fillAlpha))
                .combinedClickable(
                    enabled = enabled,
                    onClick = onClick,
                    onLongClick = onLongPress
                )
                .testTag("cc_tile_${tile.id}"),
            contentAlignment = Alignment.Center
        ) {
            val iconSz = 62.ccD()
            when (tile.id) {
                "torch" -> TorchSvgIcon(
                    isOn = isOn,
                    size = iconSz,
                    onTint = activeTint,
                    offTint = glyphTint,
                    beamColor = Color(0xFFF59E0B),
                    showGlow = false
                )
                "rot" -> OriginAutoRotateIcon(tint = glyphTint, size = iconSz)
                "hotspot" -> OriginHotspotIcon(tint = glyphTint, size = iconSz)
                "device_controls" -> OriginDeviceHomeIcon(tint = glyphTint, size = iconSz * 0.94f)
                "quick_share" -> OriginQuickShareIcon(tint = glyphTint, size = iconSz)
                "calc" -> OriginCalculatorIcon(tint = glyphTint, size = iconSz)
                "qr" -> OriginScanCodeIcon(tint = glyphTint, size = iconSz)
                else -> Icon(
                    imageVector = tile.icon,
                    contentDescription = tile.label.replace("\n", " "),
                    modifier = Modifier.size(iconSz),
                    tint = glyphTint
                )
            }
        }
        Spacer(Modifier.height(12.ccD()))
        OriginRefLabel(
            text = tile.label,
            sizePx = 23,
            alpha = alpha,
            modifier = Modifier.wrapContentWidth(unbounded = true)
        )
    }
}

@Composable
private fun OriginRefStatusRow(
    carrierLabel: String,
    networkType: String,
    wifiOn: Boolean,
    cellOn: Boolean,
    airOn: Boolean,
    vibOn: Boolean,
    silentOn: Boolean,
    dndOn: Boolean,
    isVolte: Boolean,
    batteryPct: Int,
    isCharging: Boolean,
    statusTick: Int
) {
    val context = LocalContext.current
    val is24Hour = remember(statusTick) { DateFormat.is24HourFormat(context) }
    val timeText = remember(statusTick, is24Hour) {
        SimpleDateFormat(if (is24Hour) "HH:mm" else "h:mm", Locale.getDefault()).format(Date())
    }
    val dateText = remember(statusTick) {
        SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date())
    }
    val cleanCarrier = carrierLabel.trim().takeIf { it.isNotEmpty() && !it.equals("Mobile", ignoreCase = true) }
    val showNetBadge = !airOn && networkType.isNotBlank() &&
        !networkType.equals("Wi-Fi", ignoreCase = true) &&
        !networkType.equals("None", ignoreCase = true) &&
        !networkType.equals("Offline", ignoreCase = true)
    val clampedBattery = batteryPct.coerceIn(0, 100)
    val iconColor = Color.White.copy(alpha = 0.94f)
    val subtleColor = Color.White.copy(alpha = 0.78f)
    val batteryFillColor = when {
        isCharging -> CC_GREEN
        clampedBattery <= 15 -> Color(0xFFFF453A)
        else -> Color.White.copy(alpha = 0.95f)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.ccD())
            .padding(horizontal = 4.ccD())
            .testTag("cc_status_row"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Left: Live time, date, and real carrier name (when present)
        Row(
            modifier = Modifier
                .weight(1f, fill = false)
                .padding(end = 16.ccD()),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.ccD())
        ) {
            Text(
                text = timeText,
                color = iconColor,
                fontSize = 27.ccSp(),
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.testTag("cc_status_time")
            )
            Text(
                text = if (cleanCarrier != null) "$dateText · $cleanCarrier" else dateText,
                color = subtleColor,
                fontSize = 20.ccSp(),
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                softWrap = false
            )
        }

        // Right: Live system status icons + battery percentage & pill
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.ccD())
        ) {
            if (dndOn) {
                Icon(
                    imageVector = Icons.Rounded.DarkMode,
                    contentDescription = "Do Not Disturb active",
                    tint = iconColor,
                    modifier = Modifier.size(24.ccD())
                )
            }
            if (silentOn) {
                Icon(
                    imageVector = Icons.Rounded.NotificationsOff,
                    contentDescription = "Silent mode",
                    tint = iconColor,
                    modifier = Modifier.size(24.ccD())
                )
            } else if (vibOn) {
                Icon(
                    imageVector = Icons.Rounded.Vibration,
                    contentDescription = "Vibrate mode",
                    tint = iconColor,
                    modifier = Modifier.size(24.ccD())
                )
            }
            if (wifiOn) {
                Icon(
                    imageVector = Icons.Rounded.Wifi,
                    contentDescription = "Wi-Fi connected",
                    tint = iconColor,
                    modifier = Modifier.size(25.ccD())
                )
            }
            if (airOn) {
                Icon(
                    imageVector = Icons.Rounded.Flight,
                    contentDescription = "Airplane mode",
                    tint = iconColor,
                    modifier = Modifier.size(25.ccD())
                )
            } else {
                if (isVolte) {
                    Text(
                        text = "HD",
                        color = subtleColor,
                        fontSize = 15.ccSp(),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                if (showNetBadge) {
                    Text(
                        text = networkType,
                        color = iconColor,
                        fontSize = 18.ccSp(),
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.SignalCellularAlt,
                    contentDescription = if (cellOn) "Mobile signal active" else "Mobile signal",
                    tint = if (cellOn) iconColor else Color.White.copy(alpha = 0.45f),
                    modifier = Modifier.size(25.ccD())
                )
            }

            // Battery percent + custom OriginOS-style rounded battery pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.ccD()),
                modifier = Modifier
                    .semantics {
                        contentDescription = if (isCharging) "Battery $clampedBattery percent, charging" else "Battery $clampedBattery percent"
                    }
                    .testTag("cc_status_battery")
            ) {
                Text(
                    text = "$clampedBattery%",
                    color = iconColor,
                    fontSize = 21.ccSp(),
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    softWrap = false
                )
                Box(
                    modifier = Modifier.size(width = 40.ccD(), height = 22.ccD()),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val capW = size.width * 0.08f
                        val capH = size.height * 0.40f
                        val bodyW = size.width - capW - size.width * 0.04f
                        val strokeW = size.height * 0.09f
                        val corner = CornerRadius(size.height * 0.28f, size.height * 0.28f)

                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.72f),
                            topLeft = Offset(strokeW / 2f, strokeW / 2f),
                            size = Size(bodyW - strokeW, size.height - strokeW),
                            cornerRadius = corner,
                            style = Stroke(width = strokeW)
                        )
                        drawRoundRect(
                            color = Color.White.copy(alpha = 0.65f),
                            topLeft = Offset(bodyW + size.width * 0.02f, (size.height - capH) / 2f),
                            size = Size(capW, capH),
                            cornerRadius = CornerRadius(capW / 2f, capW / 2f)
                        )
                        val pad = strokeW * 1.4f
                        val maxFillW = (bodyW - pad * 2f).coerceAtLeast(0f)
                        val fillW = maxFillW * (clampedBattery / 100f)
                        if (fillW > 0.5f) {
                            drawRoundRect(
                                color = batteryFillColor,
                                topLeft = Offset(pad, pad),
                                size = Size(fillW, (size.height - pad * 2f).coerceAtLeast(0f)),
                                cornerRadius = CornerRadius(size.height * 0.16f, size.height * 0.16f)
                            )
                        }
                    }
                    if (isCharging) {
                        Icon(
                            imageVector = Icons.Rounded.Bolt,
                            contentDescription = "Charging",
                            tint = Color(0xFF0A2E14),
                            modifier = Modifier
                                .size(18.ccD())
                                .offset(x = (-1.5f).dp)
                        )
                    }
                }
            }
        }
    }
}

