package com.xos20.launcher.iosapps

import android.annotation.SuppressLint
import android.content.Intent
import android.media.AudioManager
import android.media.ToneGenerator
import android.net.Uri
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.People
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneIphone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tab
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.viewinterop.AndroidView
import com.xos20.launcher.liquidglass.InAppGlassScaffold
import com.xos20.launcher.liquidglass.InAppGlassTone
import com.xos20.launcher.liquidglass.inAppLiquidGlass
import kotlin.math.roundToInt

private data class SafariBookmark(val title: String, val url: String, val badgeColor: Long, val letter: String)

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun XosSafariApp(onBack: () -> Unit) {
    var currentUrl by remember { mutableStateOf<String?>(null) }
    var addressInput by remember { mutableStateOf("") }
    var pageProgress by remember { mutableIntStateOf(100) }
    var tabsOpen by remember { mutableIntStateOf(1) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    val favorites = remember {
        listOf(
            SafariBookmark("Apple", "https://www.apple.com", 0xFF1C1C1E, "A"),
            SafariBookmark("Google", "https://www.google.com", 0xFF4285F4, "G"),
            SafariBookmark("Wikipedia", "https://en.wikipedia.org", 0xFF6E6E73, "W"),
            SafariBookmark("GitHub", "https://github.com", 0xFF24292F, "GH"),
            SafariBookmark("Android", "https://developer.android.com", 0xFF34C759, "AD"),
            SafariBookmark("DuckDuckGo", "https://duckduckgo.com", 0xFFFF9500, "DD")
        )
    }

    fun navigateTo(raw: String) {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return
        val resolved = when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            trimmed.contains(".") && !trimmed.contains(" ") -> "https://$trimmed"
            else -> "https://www.google.com/search?q=${Uri.encode(trimmed)}"
        }
        currentUrl = resolved
        addressInput = resolved
        webViewRef?.loadUrl(resolved)
    }

    BackHandler {
        val wv = webViewRef
        if (wv != null && wv.canGoBack() && currentUrl != null) {
            wv.goBack()
        } else if (currentUrl != null) {
            currentUrl = null
        } else {
            onBack()
        }
    }

    val safariBottomCapsule: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit = {
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .shadow(
                    elevation = 10.dp,
                    shape = RoundedCornerShape(26.dp),
                    ambientColor = Color.Black.copy(alpha = 0.14f),
                    spotColor = Color.Black.copy(alpha = 0.16f)
                )
                .inAppLiquidGlass(RoundedCornerShape(26.dp), InAppGlassTone.Elevated, IosAppPalette.SystemBlue, false)
                .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            OutlinedTextField(
                value = addressInput,
                onValueChange = { addressInput = it },
                placeholder = { Text("Search or enter website name", fontSize = 13.5.sp) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                keyboardActions = KeyboardActions(onGo = { navigateTo(addressInput) }),
                shape = CircleShape,
                trailingIcon = {
                    if (addressInput.isNotEmpty()) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Clear",
                            modifier = Modifier.clickable { addressInput = "" }
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceAround,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = IosAppPalette.SystemBlue,
                    modifier = Modifier.size(26.dp).clickable {
                        val wv = webViewRef
                        if (wv != null && wv.canGoBack()) wv.goBack() else currentUrl = null
                    }
                )
                Icon(
                    Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "Forward",
                    tint = IosAppPalette.SystemBlue,
                    modifier = Modifier.size(26.dp).clickable {
                        webViewRef?.takeIf { it.canGoForward() }?.goForward()
                    }
                )
                Icon(
                    Icons.Rounded.Refresh,
                    contentDescription = "Reload",
                    tint = IosAppPalette.SystemBlue,
                    modifier = Modifier.size(26.dp).clickable {
                        if (currentUrl != null) webViewRef?.reload()
                    }
                )
                Icon(
                    Icons.Rounded.Bookmark,
                    contentDescription = "Start Page",
                    tint = IosAppPalette.SystemBlue,
                    modifier = Modifier.size(26.dp).clickable { currentUrl = null }
                )
                Icon(
                    Icons.Rounded.Tab,
                    contentDescription = "New Tab",
                    tint = IosAppPalette.SystemBlue,
                    modifier = Modifier.size(26.dp).clickable {
                        tabsOpen += 1
                        currentUrl = null
                        addressInput = ""
                    }
                )
            }
        }
    }

    val safariRootModifier = Modifier
        .fillMaxSize()
        .background(IosAppPalette.LightGroupedBg)
        .statusBarsPadding()
        .navigationBarsPadding()
        .testTag("ios_safari_root")

    if (currentUrl == null) {
        InAppGlassScaffold(
            modifier = safariRootModifier,
            backdrop = {
                Column(Modifier.fillMaxSize()) {
                    IosLiquidNavBar(
                        title = "Start Page",
                        onBack = onBack
                    )
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(3),
                        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 16.dp, bottom = 110.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) {
                        items(favorites) { fav ->
                            Column(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(IosAppPalette.LightCard)
                                    .clickable { navigateTo(fav.url) }
                                    .padding(vertical = 16.dp, horizontal = 8.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color(fav.badgeColor)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(fav.letter, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                                }
                                Spacer(Modifier.height(8.dp))
                                Text(fav.title, color = IosAppPalette.LightTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 1)
                            }
                        }
                    }
                }
            },
            overlay = safariBottomCapsule
        )
    } else {
        Box(modifier = safariRootModifier) {
            Column(Modifier.fillMaxSize()) {
                IosLiquidNavBar(
                    title = Uri.parse(currentUrl).host ?: "Safari",
                    onBack = onBack,
                    trailing = {
                        IosLiquidCapsuleButton(
                            label = "Tabs ($tabsOpen)",
                            icon = Icons.Rounded.Tab,
                            onClick = { currentUrl = null },
                            primary = false
                        )
                    }
                )

                if (pageProgress in 1..99) {
                    LinearProgressIndicator(
                        progress = { pageProgress / 100f },
                        color = IosAppPalette.SystemBlue,
                        modifier = Modifier.fillMaxWidth().height(2.dp)
                    )
                }

                AndroidView(
                    factory = { c ->
                        WebView(c).apply {
                            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            webViewClient = object : WebViewClient() {
                                override fun onPageFinished(view: WebView?, url: String?) {
                                    if (!url.isNullOrBlank()) {
                                        currentUrl = url
                                        addressInput = url
                                    }
                                }
                            }
                            webChromeClient = object : WebChromeClient() {
                                override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                    pageProgress = newProgress
                                }
                            }
                            webViewRef = this
                            loadUrl(currentUrl!!)
                        }
                    },
                    update = { wv ->
                        webViewRef = wv
                    },
                    modifier = Modifier.weight(1f).fillMaxWidth().padding(bottom = 82.dp)
                )
            }
            safariBottomCapsule()
        }
    }
}

private data class MapLandmark(
    val id: String,
    val name: String,
    val category: String,
    val etaMin: Int,
    val distKm: Double,
    val xFrac: Float,
    val yFrac: Float,
    val pinColor: Long
)

@Composable
fun XosMapsApp(onBack: () -> Unit) {
    BackHandler { onBack() }
    val ctx = LocalContext.current
    var mode by remember { mutableIntStateOf(0) } // 0 Explore, 1 Transit, 2 Satellite
    var search by remember { mutableStateOf("") }
    var panX by remember { mutableFloatStateOf(0f) }
    var panY by remember { mutableFloatStateOf(0f) }
    var selectedId by remember { mutableStateOf("l1") }

    val landmarks = remember {
        listOf(
            MapLandmark("l1", "Apple Park", "Campus", 14, 6.4, 0.50f, 0.44f, 0xFF007AFF),
            MapLandmark("l2", "Central Transit Hub", "Train & Metro", 9, 3.2, 0.30f, 0.62f, 0xFF34C759),
            MapLandmark("l3", "Bayfront Marina", "Park", 19, 8.8, 0.74f, 0.28f, 0xFFFF9500),
            MapLandmark("l4", "City General Hospital", "Medical", 7, 2.1, 0.68f, 0.68f, 0xFFFF3B30)
        )
    }
    val selected = landmarks.firstOrNull { it.id == selectedId } ?: landmarks.first()

    InAppGlassScaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(if (mode == 2) Color(0xFF141E22) else Color(0xFFEDF2EC))
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("ios_maps_root"),
        backdrop = {
            // Stylized iOS Vector / Satellite Canvas Map
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectDragGestures { _, drag ->
                            panX = (panX + drag.x).coerceIn(-180f, 180f)
                            panY = (panY + drag.y).coerceIn(-180f, 180f)
                        }
                    }
            ) {
                val w = size.width
                val h = size.height
                val water = if (mode == 2) Color(0xFF122B3B) else Color(0xFFAAD8FF)
                val park = if (mode == 2) Color(0xFF1F3828) else Color(0xFFCDECC5)
                val roadMain = if (mode == 2) Color(0xFF475569) else Color.White
                val roadMinor = if (mode == 2) Color(0xFF334155) else Color(0xFFDCDFE3)

                drawRect(water, Offset(w * 0.62f + panX * 0.4f, 0f), size = androidx.compose.ui.geometry.Size(w * 0.55f, h * 0.36f))
                drawCircle(park, radius = w * 0.22f, center = Offset(w * 0.24f + panX * 0.5f, h * 0.38f + panY * 0.5f))

                for (i in 1..6) {
                    val y = h * (i * 0.14f) + panY * 0.6f
                    drawLine(roadMinor, Offset(0f, y), Offset(w, y + 26f), strokeWidth = 4f)
                }
                for (i in 1..5) {
                    val x = w * (i * 0.18f) + panX * 0.6f
                    drawLine(roadMinor, Offset(x, 0f), Offset(x - 18f, h), strokeWidth = 4f)
                }
                // Highway route
                val selPt = Offset(w * selected.xFrac + panX, h * selected.yFrac + panY)
                val mePt = Offset(w * 0.48f + panX, h * 0.56f + panY)
                drawLine(roadMain, Offset(0f, h * 0.48f + panY), Offset(w, h * 0.36f + panY), strokeWidth = 14f)
                drawLine(
                    color = IosAppPalette.SystemBlue,
                    start = mePt,
                    end = selPt,
                    strokeWidth = 9f,
                    pathEffect = if (mode == 1) PathEffect.dashPathEffect(floatArrayOf(18f, 12f)) else null
                )

                landmarks.forEach { lm ->
                    val pt = Offset(w * lm.xFrac + panX, h * lm.yFrac + panY)
                    drawCircle(Color.White, radius = if (lm.id == selectedId) 20f else 14f, center = pt)
                    drawCircle(Color(lm.pinColor), radius = if (lm.id == selectedId) 15f else 10f, center = pt)
                }
                // User blue pulsing dot
                drawCircle(Color.White, radius = 16f, center = mePt)
                drawCircle(IosAppPalette.SystemBlue, radius = 11f, center = mePt)
            }
        },
        overlay = {
            Column(Modifier.fillMaxWidth()) {
                IosLiquidNavBar(
                    title = "Maps",
                    onBack = onBack,
                    darkSurface = mode == 2,
                    trailing = {
                        IosLiquidCapsuleButton(
                            label = listOf("Explore", "Transit", "Satellite")[mode],
                            icon = Icons.Rounded.Map,
                            onClick = { mode = (mode + 1) % 3 },
                            primary = false,
                            darkSurface = mode == 2
                        )
                    }
                )
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("Search Maps", color = if (mode == 2) Color.White.copy(0.7f) else IosAppPalette.LightTextSecondary) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = if (mode == 2) Color.White else IosAppPalette.LightTextPrimary) },
                    singleLine = true,
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .shadow(6.dp, CircleShape, ambientColor = Color.Black.copy(0.12f))
                        .inAppLiquidGlass(CircleShape, InAppGlassTone.Elevated, IosAppPalette.SystemBlue, mode == 2)
                )
            }

            // Bottom Liquid Glass place card refracting live canvas map streets underneath
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(16.dp)
                    .shadow(12.dp, RoundedCornerShape(26.dp), ambientColor = Color.Black.copy(0.16f))
                    .inAppLiquidGlass(RoundedCornerShape(26.dp), InAppGlassTone.Elevated, IosAppPalette.SystemBlue, mode == 2)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    landmarks.filter { search.isBlank() || it.name.contains(search, true) }.forEach { lm ->
                        val act = lm.id == selectedId
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (act) IosAppPalette.SystemBlue else if (mode == 2) Color.White.copy(0.16f) else IosAppPalette.LightSecondaryFill.copy(0.72f))
                                .clickable { selectedId = lm.id }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                lm.name.substringBefore(" "),
                                color = if (act || mode == 2) Color.White else Color.Black,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.LocationOn, contentDescription = null, tint = Color(selected.pinColor), modifier = Modifier.size(32.dp))
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            selected.name,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (mode == 2) Color.White else IosAppPalette.LightTextPrimary
                        )
                        Text(
                            "${selected.category} • ${selected.distKm} km • ${selected.etaMin} min",
                            fontSize = 13.sp,
                            color = if (mode == 2) Color.White.copy(0.75f) else IosAppPalette.LightTextSecondary
                        )
                    }
                    IosLiquidCapsuleButton(
                        label = "Directions",
                        icon = Icons.Rounded.Directions,
                        onClick = {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=${Uri.encode(selected.name)}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            runCatching { ctx.startActivity(intent) }.onFailure {
                                Toast.makeText(ctx, "ETA to ${selected.name}: ${selected.etaMin} min", Toast.LENGTH_SHORT).show()
                            }
                        },
                        primary = true
                    )
                }
            }
        }
    )
}

private data class FindMyDevice(
    val id: String,
    val name: String,
    val location: String,
    val batteryPct: Int,
    val category: String, // Device or Item
    val lostMode: Boolean = false
)

@Composable
fun XosFindMyApp(onBack: () -> Unit) {
    BackHandler { onBack() }
    val ctx = LocalContext.current
    var tab by remember { mutableIntStateOf(1) }
    val devices = remember {
        mutableStateListOf(
            FindMyDevice("d1", "iPhone 17 Pro", "With You • Now", 94, "Device"),
            FindMyDevice("d2", "MacBook Pro 16\"", "Studio Desk • 2m ago", 81, "Device"),
            FindMyDevice("d3", "AirPods Pro", "Backpack • 5m ago", 68, "Device"),
            FindMyDevice("i1", "Keys AirTag", "Entryway • Now", 100, "Item"),
            FindMyDevice("i2", "Travel Luggage", "Gate B14 • 18m ago", 88, "Item")
        )
    }

    val tabs = remember {
        listOf(
            IosTabSpec("people", "People", Icons.Rounded.People),
            IosTabSpec("devices", "Devices", Icons.Rounded.Devices),
            IosTabSpec("items", "Items", Icons.Rounded.TrackChanges),
            IosTabSpec("me", "Me", Icons.Rounded.Person)
        )
    }

    InAppGlassScaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(IosAppPalette.LightGroupedBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("ios_findmy_root"),
        backdrop = {
            Column(Modifier.fillMaxSize()) {
                IosLiquidNavBar(title = "Find My", onBack = onBack, accentColor = IosAppPalette.SystemGreen)

                // Radar preview map header
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(170.dp)
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color(0xFFE5F2E9))
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        val c = Offset(size.width * 0.5f, size.height * 0.5f)
                        drawCircle(IosAppPalette.SystemGreen.copy(alpha = 0.14f), radius = size.minDimension * 0.44f, center = c)
                        drawCircle(IosAppPalette.SystemGreen.copy(alpha = 0.24f), radius = size.minDimension * 0.28f, center = c, style = Stroke(2f))
                        drawCircle(Color.White, radius = 16f, center = c)
                        drawCircle(IosAppPalette.SystemBlue, radius = 11f, center = c)
                    }
                    Text(
                        "Find My Network • Active",
                        color = IosAppPalette.SystemGreen,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.5.sp,
                        modifier = Modifier.align(Alignment.BottomStart).padding(12.dp)
                    )
                }

                val visible = when (tab) {
                    0 -> listOf(FindMyDevice("p1", "Emma Harper", "1.4 km away • Live", 72, "People"))
                    2 -> devices.filter { it.category == "Item" }
                    3 -> listOf(FindMyDevice("me1", "Share My Location", "Sharing with 3 friends", 100, "Me"))
                    else -> devices.filter { it.category == "Device" }
                }

                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(visible, key = { it.id }) { d ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(18.dp))
                                .background(IosAppPalette.LightCard)
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = when {
                                    d.name.contains("Mac") -> Icons.Rounded.LaptopMac
                                    d.name.contains("AirPods") -> Icons.Rounded.Headphones
                                    d.category == "People" -> Icons.Rounded.Person
                                    else -> Icons.Rounded.PhoneIphone
                                },
                                contentDescription = null,
                                tint = IosAppPalette.SystemGreen,
                                modifier = Modifier.size(30.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(d.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = IosAppPalette.LightTextPrimary)
                                Text("${d.location} • ${d.batteryPct}%", fontSize = 12.5.sp, color = IosAppPalette.LightTextSecondary)
                            }
                            if (tab == 1 || tab == 2) {
                                IosLiquidCapsuleButton(
                                    label = "Sound",
                                    icon = Icons.Rounded.NotificationsActive,
                                    onClick = {
                                        runCatching { ToneGenerator(AudioManager.STREAM_ALARM, 70).startTone(ToneGenerator.TONE_CDMA_ALERT_CALL_GUARD, 420) }
                                        Toast.makeText(ctx, "Playing sound on ${d.name}", Toast.LENGTH_SHORT).show()
                                    },
                                    accentColor = IosAppPalette.SystemGreen,
                                    primary = false
                                )
                            } else if (tab == 3) {
                                val idx = devices.indexOfFirst { it.id == "d1" }
                                val lost = if (idx >= 0) devices[idx].lostMode else false
                                IosLiquidGlassSwitch(
                                    checked = !lost,
                                    onCheckedChange = {
                                        if (idx >= 0) devices[idx] = devices[idx].copy(lostMode = !it)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        },
        overlay = {
            IosLiquidBottomTabBar(
                tabs = tabs,
                selectedIndex = tab,
                onSelect = { tab = it },
                accentColor = IosAppPalette.SystemGreen,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    )
}
