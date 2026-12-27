package com.xos20.launcher.iosapps

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioManager
import android.media.ToneGenerator
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.FlashOff
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.xos20.launcher.liquidglass.InAppGlassScaffold
import com.xos20.launcher.liquidglass.InAppGlassTone
import com.xos20.launcher.liquidglass.inAppLiquidGlass
import java.io.File

@Composable
fun XosCameraApp(onBack: () -> Unit) {
    BackHandler { onBack() }
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasCameraPerm by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasCameraPerm = granted
    }
    LaunchedEffect(Unit) {
        if (!hasCameraPerm) permLauncher.launch(Manifest.permission.CAMERA)
    }

    var useFront by remember { mutableStateOf(false) }
    var flashOn by remember { mutableStateOf(false) }
    var zoomPreset by remember { mutableFloatStateOf(1f) }
    var modeIndex by remember { mutableIntStateOf(1) } // 0 Video, 1 Photo, 2 Portrait, 3 Pano
    var boundCamera by remember { mutableStateOf<Camera?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var shutterFlash by remember { mutableStateOf(false) }
    val shutterAlpha by animateFloatAsState(if (shutterFlash) 0.55f else 0f, label = "cam_flash")

    LaunchedEffect(shutterFlash) {
        if (shutterFlash) {
            kotlinx.coroutines.delay(130)
            shutterFlash = false
        }
    }

    LaunchedEffect(boundCamera, zoomPreset, flashOn) {
        runCatching {
            boundCamera?.cameraControl?.setZoomRatio(zoomPreset)
            boundCamera?.cameraControl?.enableTorch(flashOn)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(IosAppPalette.DarkBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("ios_camera_root")
    ) {
        IosLiquidNavBar(
            title = "Camera",
            onBack = onBack,
            darkSurface = true,
            accentColor = IosAppPalette.SystemYellow,
            trailing = {
                IosLiquidCapsuleButton(
                    label = if (flashOn) "Flash ON" else "Flash",
                    icon = if (flashOn) Icons.Rounded.FlashOn else Icons.Rounded.FlashOff,
                    onClick = { flashOn = !flashOn },
                    accentColor = IosAppPalette.SystemYellow,
                    primary = flashOn,
                    darkSurface = true
                )
            }
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 10.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xFF0E0E10))
        ) {
            if (hasCameraPerm) {
                val previewView = remember { PreviewView(ctx) }
                DisposableEffect(useFront, hasCameraPerm) {
                    val future = ProcessCameraProvider.getInstance(ctx)
                    val listener = Runnable {
                        runCatching {
                            val provider = future.get()
                            val preview = Preview.Builder().build().also {
                                it.surfaceProvider = previewView.surfaceProvider
                            }
                            val capture = ImageCapture.Builder()
                                .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                                .build()
                            val selector = if (useFront) CameraSelector.DEFAULT_FRONT_CAMERA else CameraSelector.DEFAULT_BACK_CAMERA
                            provider.unbindAll()
                            boundCamera = provider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
                            imageCapture = capture
                        }
                    }
                    future.addListener(listener, ContextCompat.getMainExecutor(ctx))
                    onDispose {
                        runCatching { future.get().unbindAll() }
                    }
                }
                AndroidView(factory = { previewView }, modifier = Modifier.fillMaxSize())
            } else {
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = IosAppPalette.SystemYellow, modifier = Modifier.size(48.dp))
                    Spacer(Modifier.height(10.dp))
                    Text("Camera access lets XOS Camera capture photos", color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    Spacer(Modifier.height(12.dp))
                    IosLiquidCapsuleButton(
                        label = "Allow Camera",
                        onClick = { permLauncher.launch(Manifest.permission.CAMERA) },
                        accentColor = IosAppPalette.SystemYellow,
                        primary = true
                    )
                }
            }

            if (shutterAlpha > 0f) {
                Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = shutterAlpha)))
            }

            // Lens zoom pills (0.5x / 1x / 2x)
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 16.dp)
                    .inAppLiquidGlass(CircleShape, InAppGlassTone.Elevated, IosAppPalette.SystemYellow, true)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(1f to "1x", 1.5f to "1.5x", 2f to "2x").forEach { (ratio, label) ->
                    val act = zoomPreset == ratio
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(if (act) IosAppPalette.SystemYellow else Color.Transparent)
                            .clickable { zoomPreset = ratio },
                        contentAlignment = Alignment.Center
                    ) {
                        Text(label, color = if (act) Color.Black else Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Camera Modes + Shutter Control Dock
        Column(
            modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                listOf("VIDEO", "PHOTO", "PORTRAIT", "PANO").forEachIndexed { idx, name ->
                    val sel = idx == modeIndex
                    Text(
                        name,
                        color = if (sel) IosAppPalette.SystemYellow else Color.White.copy(alpha = 0.65f),
                        fontSize = 12.5.sp,
                        fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                        modifier = Modifier.clickable { modeIndex = idx }
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 34.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(IosAppPalette.DarkCard),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = "Photos", tint = Color.White.copy(alpha = 0.7f))
                }

                // Classic iOS Outer-Ring Shutter Button
                Box(
                    modifier = Modifier
                        .size(74.dp)
                        .clip(CircleShape)
                        .border(3.5.dp, Color.White, CircleShape)
                        .padding(6.dp)
                        .clip(CircleShape)
                        .background(if (modeIndex == 0) IosAppPalette.SystemRed else Color.White)
                        .clickable {
                            shutterFlash = true
                            val cap = imageCapture
                            if (cap != null && hasCameraPerm) {
                                val dir = File(ctx.filesDir, "xos_photos").apply { mkdirs() }
                                val outFile = File(dir, "IMG_${System.currentTimeMillis()}.jpg")
                                val opts = ImageCapture.OutputFileOptions.Builder(outFile).build()
                                cap.takePicture(
                                    opts,
                                    ContextCompat.getMainExecutor(ctx),
                                    object : ImageCapture.OnImageSavedCallback {
                                        override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                                            Toast.makeText(ctx, "Saved ${outFile.name}", Toast.LENGTH_SHORT).show()
                                        }
                                        override fun onError(exception: ImageCaptureException) {
                                            Toast.makeText(ctx, "Capture failed", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                )
                            } else {
                                Toast.makeText(ctx, "Shutter simulated (grant camera permission for live capture)", Toast.LENGTH_SHORT).show()
                            }
                        }
                        .testTag("camera_shutter_btn")
                )

                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(IosAppPalette.DarkCard)
                        .clickable { useFront = !useFront },
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.Cameraswitch, contentDescription = "Flip Camera", tint = Color.White)
                }
            }
        }
    }
}

@Composable
fun XosMagnifierApp(onBack: () -> Unit) {
    BackHandler { onBack() }
    val ctx = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    var hasPerm by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasPerm = it }
    LaunchedEffect(Unit) { if (!hasPerm) launcher.launch(Manifest.permission.CAMERA) }

    var zoomFraction by remember { mutableFloatStateOf(0.25f) }
    var torchOn by remember { mutableStateOf(false) }
    var filterMode by remember { mutableIntStateOf(0) } // 0 None, 1 Contrast, 2 Yellow Tint
    var cam by remember { mutableStateOf<Camera?>(null) }

    LaunchedEffect(cam, zoomFraction, torchOn) {
        runCatching {
            cam?.cameraControl?.setLinearZoom(zoomFraction.coerceIn(0f, 1f))
            cam?.cameraControl?.enableTorch(torchOn)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(IosAppPalette.DarkBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("ios_magnifier_root")
    ) {
        IosLiquidNavBar(
            title = "Magnifier",
            onBack = onBack,
            darkSurface = true,
            accentColor = IosAppPalette.SystemYellow,
            trailing = {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .inAppLiquidGlass(CircleShape, InAppGlassTone.Elevated, IosAppPalette.SystemYellow, true)
                        .clickable { torchOn = !torchOn },
                    contentAlignment = Alignment.Center
                ) {
                    TorchSvgIcon(isOn = torchOn, size = 20.dp)
                }
            }
        )

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(Color(0xFF101012))
        ) {
            if (hasPerm) {
                val pv = remember { PreviewView(ctx) }
                DisposableEffect(hasPerm) {
                    val f = ProcessCameraProvider.getInstance(ctx)
                    f.addListener({
                        runCatching {
                            val p = f.get()
                            val prev = Preview.Builder().build().also { it.surfaceProvider = pv.surfaceProvider }
                            p.unbindAll()
                            cam = p.bindToLifecycle(lifecycleOwner, CameraSelector.DEFAULT_BACK_CAMERA, prev)
                        }
                    }, ContextCompat.getMainExecutor(ctx))
                    onDispose { runCatching { f.get().unbindAll() } }
                }
                AndroidView(factory = { pv }, modifier = Modifier.fillMaxSize())
            } else {
                Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(Icons.Rounded.ZoomIn, contentDescription = null, tint = IosAppPalette.SystemYellow, modifier = Modifier.size(44.dp))
                    Spacer(Modifier.height(8.dp))
                    IosLiquidCapsuleButton(label = "Enable Camera", onClick = { launcher.launch(Manifest.permission.CAMERA) }, accentColor = IosAppPalette.SystemYellow)
                }
            }

            if (filterMode == 1) {
                Box(Modifier.fillMaxSize().background(Color.White.copy(alpha = 0.10f)))
            } else if (filterMode == 2) {
                Box(Modifier.fillMaxSize().background(Color(0x33FFD60A)))
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(IosAppPalette.DarkCard)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Optical Magnification", color = Color.White, fontWeight = FontWeight.SemiBold)
                Text("${String.format("%.1f", 1f + zoomFraction * 7f)}x", color = IosAppPalette.SystemYellow, fontWeight = FontWeight.Bold)
            }
            IosLiquidGlassSlider(
                value = zoomFraction,
                onValueChange = { zoomFraction = it },
                accentColor = IosAppPalette.SystemYellow,
                darkSurface = true
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Standard", "High Contrast", "Amber Filter").forEachIndexed { idx, name ->
                    val sel = idx == filterMode
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(CircleShape)
                            .background(if (sel) IosAppPalette.SystemYellow else IosAppPalette.DarkElevated)
                            .clickable { filterMode = idx }
                            .padding(vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(name, color = if (sel) Color.Black else Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                }
            }
        }
    }
}

private data class IosTrack(val id: String, val title: String, val artist: String, val durationSec: Int, val colorArgb: Long)

@Composable
fun XosMusicApp(onBack: () -> Unit) {
    BackHandler { onBack() }
    var tab by remember { mutableIntStateOf(0) }
    var playingIndex by remember { mutableIntStateOf(0) }
    var isPlaying by remember { mutableStateOf(false) }
    var progress by remember { mutableFloatStateOf(0.28f) }

    val tracks = remember {
        listOf(
            IosTrack("s1", "Midnight Refraction", "Glassworks", 214, 0xFFFF2D55),
            IosTrack("s2", "Solaris Coast", "Aether Ensemble", 198, 0xFF5856D6),
            IosTrack("s3", "Velocity 120", "Studio Pulse", 242, 0xFF007AFF),
            IosTrack("s4", "Golden Hour Drive", "Pacific Wave", 185, 0xFFFF9500)
        )
    }

    LaunchedEffect(isPlaying, playingIndex) {
        while (isPlaying) {
            kotlinx.coroutines.delay(1000)
            progress = (progress + 0.015f).let { if (it >= 1f) 0f else it }
        }
    }

    val tabs = remember {
        listOf(
            IosTabSpec("home", "Home", Icons.Rounded.Home),
            IosTabSpec("new", "New", Icons.Rounded.Star),
            IosTabSpec("radio", "Radio", Icons.Rounded.Radio),
            IosTabSpec("library", "Library", Icons.Rounded.LibraryMusic),
            IosTabSpec("search", "Search", Icons.Rounded.Search)
        )
    }

    InAppGlassScaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(IosAppPalette.LightGroupedBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("ios_music_root"),
        backdrop = {
            Column(Modifier.fillMaxSize()) {
            IosLiquidNavBar(title = "Music", onBack = onBack, accentColor = IosAppPalette.SystemPink)

            val current = tracks[playingIndex]
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(IosAppPalette.LightCard)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(56.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Brush.linearGradient(listOf(Color(current.colorArgb), Color(0xFF1C1C1E)))),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.LibraryMusic, contentDescription = null, tint = Color.White, modifier = Modifier.size(28.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(current.title, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = IosAppPalette.LightTextPrimary)
                        Text("${current.artist} • Lossless", fontSize = 13.sp, color = IosAppPalette.LightTextSecondary)
                    }
                    Icon(
                        Icons.Rounded.FastRewind,
                        contentDescription = "Previous",
                        tint = IosAppPalette.SystemPink,
                        modifier = Modifier.size(30.dp).clickable { playingIndex = (playingIndex - 1 + tracks.size) % tracks.size; progress = 0f }
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = "Play Pause",
                        tint = IosAppPalette.SystemPink,
                        modifier = Modifier.size(34.dp).clickable {
                            isPlaying = !isPlaying
                            if (isPlaying) runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 40).startTone(ToneGenerator.TONE_PROP_ACK, 120) }
                        }
                    )
                    Spacer(Modifier.width(6.dp))
                    Icon(
                        Icons.Rounded.FastForward,
                        contentDescription = "Next",
                        tint = IosAppPalette.SystemPink,
                        modifier = Modifier.size(30.dp).clickable { playingIndex = (playingIndex + 1) % tracks.size; progress = 0f }
                    )
                }
                IosLiquidGlassSlider(
                    value = progress,
                    onValueChange = { progress = it },
                    accentColor = IosAppPalette.SystemPink
                )
            }

            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(tracks) { idx, t ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(IosAppPalette.LightCard)
                            .clickable { playingIndex = idx; isPlaying = true; progress = 0f }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(Color(t.colorArgb)))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(t.title, fontWeight = FontWeight.SemiBold, color = if (idx == playingIndex) IosAppPalette.SystemPink else IosAppPalette.LightTextPrimary)
                            Text(t.artist, fontSize = 12.5.sp, color = IosAppPalette.LightTextSecondary)
                        }
                        Text("${t.durationSec / 60}:${(t.durationSec % 60).toString().padStart(2, '0')}", color = IosAppPalette.LightTextSecondary, fontSize = 12.sp)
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
                accentColor = IosAppPalette.SystemPink,
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    )
}

@Composable
fun XosPodcastsApp(onBack: () -> Unit) {
    BackHandler { onBack() }
    var tab by remember { mutableIntStateOf(0) }
    var activeShow by remember { mutableStateOf("Waveform Daily • Ep. 214") }
    var scrub by remember { mutableFloatStateOf(0.42f) }
    var playing by remember { mutableStateOf(false) }

    val shows = remember {
        listOf(
            Triple("Waveform Daily • Ep. 214", "Android & Apple Hardware", "38m left"),
            Triple("Design Details", "Liquid Glass Materiality", "52m left"),
            Triple("Accidental Tech Podcast", "Swift, Compose & Shaders", "1h 12m")
        )
    }
    val tabs = remember {
        listOf(
            IosTabSpec("home", "Home", Icons.Rounded.Home),
            IosTabSpec("browse", "Browse", Icons.Rounded.Explore),
            IosTabSpec("library", "Library", Icons.Rounded.Podcasts),
            IosTabSpec("search", "Search", Icons.Rounded.Search)
        )
    }

    InAppGlassScaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(IosAppPalette.LightGroupedBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("ios_podcasts_root"),
        backdrop = {
            Column(Modifier.fillMaxSize()) {
            IosLiquidNavBar(title = "Podcasts", onBack = onBack, accentColor = IosAppPalette.SystemPurple)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(IosAppPalette.LightCard)
                    .padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(IosAppPalette.SystemPurple), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Podcasts, contentDescription = null, tint = Color.White)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("UP NEXT", color = IosAppPalette.SystemPurple, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        Text(activeShow, fontWeight = FontWeight.Bold, color = IosAppPalette.LightTextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IosLiquidCapsuleButton(
                        label = if (playing) "Pause" else "Play",
                        icon = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        onClick = { playing = !playing },
                        accentColor = IosAppPalette.SystemPurple
                    )
                }
                Spacer(Modifier.height(8.dp))
                IosLiquidGlassSlider(value = scrub, onValueChange = { scrub = it }, accentColor = IosAppPalette.SystemPurple)
            }
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(shows) { _, (title, sub, time) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(IosAppPalette.LightCard)
                            .clickable { activeShow = title; playing = true; scrub = 0.05f }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(title, fontWeight = FontWeight.SemiBold, color = IosAppPalette.LightTextPrimary)
                            Text(sub, fontSize = 12.5.sp, color = IosAppPalette.LightTextSecondary)
                        }
                        Text(time, color = IosAppPalette.SystemPurple, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                    }
                }
            }
            }
        },
        overlay = {
            IosLiquidBottomTabBar(tabs = tabs, selectedIndex = tab, onSelect = { tab = it }, accentColor = IosAppPalette.SystemPurple, modifier = Modifier.align(Alignment.BottomCenter))
        }
    )
}

@Composable
fun XosTvApp(onBack: () -> Unit) {
    BackHandler { onBack() }
    val ctx = LocalContext.current
    var tab by remember { mutableIntStateOf(0) }
    val titles = remember {
        listOf(
            Triple("Severance • S2", "Apple TV+ • Sci-Fi Thriller", "4K Dolby Vision"),
            Triple("Silo • Season 2", "Apple TV+ • Drama", "New Episode"),
            Triple("F1: Apex Telemetry", "Apple TV Sports", "Live Replay")
        )
    }
    val tabs = remember {
        listOf(
            IosTabSpec("home", "Home", Icons.Rounded.Home),
            IosTabSpec("tvplus", "Apple TV+", Icons.Rounded.LiveTv),
            IosTabSpec("store", "Store", Icons.Rounded.Movie),
            IosTabSpec("search", "Search", Icons.Rounded.Search)
        )
    }

    InAppGlassScaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(IosAppPalette.DarkBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("ios_tv_root"),
        backdrop = {
            Column(Modifier.fillMaxSize()) {
            IosLiquidNavBar(title = "TV", onBack = onBack, darkSurface = true, accentColor = Color.White)
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                itemsIndexed(titles) { _, (name, genre, badge) ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(22.dp))
                            .background(IosAppPalette.DarkCard)
                            .clickable { Toast.makeText(ctx, "Playing preview: $name", Toast.LENGTH_SHORT).show() }
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(badge, color = IosAppPalette.SystemBlue, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        Text(name, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        Text(genre, color = IosAppPalette.DarkTextSecondary, fontSize = 13.5.sp)
                        Spacer(Modifier.height(4.dp))
                        IosLiquidCapsuleButton(
                            label = "Watch Now",
                            icon = Icons.Rounded.PlayArrow,
                            onClick = { Toast.makeText(ctx, "Streaming $name", Toast.LENGTH_SHORT).show() },
                            accentColor = Color.White,
                            primary = false,
                            darkSurface = true
                        )
                    }
                }
            }
            }
        },
        overlay = {
            IosLiquidBottomTabBar(tabs = tabs, selectedIndex = tab, onSelect = { tab = it }, darkSurface = true, accentColor = Color.White, modifier = Modifier.align(Alignment.BottomCenter))
        }
    )
}

@Composable
fun XosBooksApp(onBack: () -> Unit) {
    BackHandler { onBack() }
    var tab by remember { mutableIntStateOf(0) }
    var readingBook by remember { mutableStateOf<String?>(null) }
    var fontSizeSp by remember { mutableFloatStateOf(16f) }

    val library = remember {
        listOf(
            Triple("The Design of Everyday Things", "Don Norman", 0.64f),
            Triple("Steve Jobs", "Walter Isaacson", 0.42f),
            Triple("Clean Architecture", "Robert C. Martin", 0.88f)
        )
    }
    val tabs = remember {
        listOf(
            IosTabSpec("reading", "Reading Now", Icons.Rounded.AutoStories),
            IosTabSpec("library", "Library", Icons.Rounded.Book),
            IosTabSpec("store", "Book Store", Icons.Rounded.Storefront),
            IosTabSpec("search", "Search", Icons.Rounded.Search)
        )
    }

    InAppGlassScaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(IosAppPalette.LightGroupedBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("ios_books_root"),
        backdrop = {
            Column(Modifier.fillMaxSize()) {
            IosLiquidNavBar(title = "Books", onBack = onBack, accentColor = IosAppPalette.SystemOrange)
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                itemsIndexed(library) { _, (title, author, prog) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(IosAppPalette.LightCard)
                            .clickable { readingBook = title }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier.size(52.dp, 68.dp).clip(RoundedCornerShape(8.dp)).background(IosAppPalette.SystemOrange),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Book, contentDescription = null, tint = Color.White)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(title, fontWeight = FontWeight.Bold, color = IosAppPalette.LightTextPrimary)
                            Text(author, fontSize = 13.sp, color = IosAppPalette.LightTextSecondary)
                            Spacer(Modifier.height(6.dp))
                            Text("${(prog * 100).toInt()}% completed", color = IosAppPalette.SystemOrange, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            }
        },
        overlay = {
            IosLiquidBottomTabBar(tabs = tabs, selectedIndex = tab, onSelect = { tab = it }, accentColor = IosAppPalette.SystemOrange, modifier = Modifier.align(Alignment.BottomCenter))
        }
    )

    if (readingBook != null) {
        AlertDialog(
            onDismissRequest = { readingBook = null },
            title = { Text(readingBook!!) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Good design is actually a lot harder to notice than poor design, in part because good designs fit our needs so well that the design is invisible.",
                        fontSize = fontSizeSp.sp,
                        lineHeight = (fontSizeSp * 1.45f).sp
                    )
                    Text("Reader Text Size (${fontSizeSp.toInt()}sp)", fontSize = 12.sp, color = IosAppPalette.LightTextSecondary)
                    IosLiquidGlassSlider(
                        value = fontSizeSp,
                        onValueChange = { fontSizeSp = it },
                        valueRange = 13f..22f,
                        accentColor = IosAppPalette.SystemOrange
                    )
                }
            },
            confirmButton = { TextButton(onClick = { readingBook = null }) { Text("Done") } }
        )
    }
}
