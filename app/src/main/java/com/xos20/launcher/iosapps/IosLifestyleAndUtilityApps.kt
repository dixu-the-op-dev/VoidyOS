package com.xos20.launcher.iosapps

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.speech.tts.TextToSpeech
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Book
import androidx.compose.material.icons.rounded.DirectionsRun
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Newspaper
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TipsAndUpdates
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.xos20.launcher.liquidglass.InAppGlassScaffold
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.roundToInt

/** Pure math helpers verified by unit tests */
object FitnessRingMath {
    fun progressFractions(moveKcal: Int, moveGoal: Int, exerciseMin: Int, exerciseGoal: Int, standHours: Int, standGoal: Int): Triple<Float, Float, Float> {
        val m = (moveKcal.toFloat() / moveGoal.coerceAtLeast(1)).coerceIn(0f, 1.25f)
        val e = (exerciseMin.toFloat() / exerciseGoal.coerceAtLeast(1)).coerceIn(0f, 1.25f)
        val s = (standHours.toFloat() / standGoal.coerceAtLeast(1)).coerceIn(0f, 1.25f)
        return Triple(m, e, s)
    }
}

object MeasureMath {
    fun computeTiltDegrees(ax: Float, ay: Float, az: Float): Float {
        val horiz = hypot(ax.toDouble(), ay.toDouble())
        val angle = Math.toDegrees(atan2(horiz, az.toDouble().coerceAtLeast(0.001))).toFloat()
        return angle.coerceIn(0f, 90f)
    }
}

@Composable
fun XosWalletApp(onBack: () -> Unit) {
    BackHandler { onBack() }
    val ctx = LocalContext.current
    var expressTransit by remember { mutableStateOf(true) }
    var selectedPass by remember { mutableStateOf("Apple Card") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(IosAppPalette.LightGroupedBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("ios_wallet_root")
    ) {
        IosLiquidNavBar(title = "Wallet", onBack = onBack)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFFFFFFFF), Color(0xFFE5E6EB))))
                    .clickable { selectedPass = "Apple Card" }
                    .padding(20.dp)
            ) {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Apple Card", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color.Black)
                        Text("$1,240.00", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = IosAppPalette.LightTextSecondary)
                    }
                    Text("•••• 4289 • Daily Cash 2%", color = IosAppPalette.LightTextSecondary, fontSize = 13.sp)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF007AFF), Color(0xFF5856D6))))
                    .clickable { selectedPass = "Transit Pass" }
                    .padding(18.dp)
            ) {
                Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                    Text("Express Transit Card", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    Text("Balance: $46.50 • Ready at Gate", color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(IosAppPalette.LightCard).padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(Modifier.weight(1f)) {
                    Text("Express Mode ($selectedPass)", fontWeight = FontWeight.SemiBold, fontSize = 15.5.sp)
                    Text("Tap without unlocking", fontSize = 12.5.sp, color = IosAppPalette.LightTextSecondary)
                }
                IosLiquidGlassSwitch(checked = expressTransit, onCheckedChange = {
                    expressTransit = it
                    Toast.makeText(ctx, if (it) "Express Transit Enabled" else "Express Transit Paused", Toast.LENGTH_SHORT).show()
                })
            }
        }
    }
}

@Composable
fun XosHealthApp(onBack: () -> Unit) {
    BackHandler { onBack() }
    val ctx = LocalContext.current
    var steps by remember { mutableIntStateOf(6420) }
    var waterMl by remember { mutableIntStateOf(1500) }
    var tab by remember { mutableIntStateOf(0) }

    DisposableEffect(Unit) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val stepSensor = sm?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val v = event?.values?.firstOrNull()?.toInt() ?: return
                if (v > 0) steps = v
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (stepSensor != null) sm.registerListener(listener, stepSensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm?.unregisterListener(listener) }
    }

    val tabs = remember {
        listOf(
            IosTabSpec("summary", "Summary", Icons.Rounded.Favorite),
            IosTabSpec("browse", "Browse", Icons.Rounded.Apps)
        )
    }

    InAppGlassScaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(IosAppPalette.LightGroupedBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("ios_health_root"),
        backdrop = {
            Column(Modifier.fillMaxSize()) {
            IosLiquidNavBar(title = "Health", onBack = onBack, accentColor = IosAppPalette.SystemPink)
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(IosAppPalette.LightCard).padding(16.dp)) {
                        Text("Steps", color = IosAppPalette.SystemOrange, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Spacer(Modifier.height(4.dp))
                        Text("$steps steps", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = IosAppPalette.LightTextPrimary)
                        Text("Daily goal: 8,000 steps", fontSize = 13.sp, color = IosAppPalette.LightTextSecondary)
                    }
                }
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(IosAppPalette.LightCard).padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Rounded.WaterDrop, contentDescription = null, tint = IosAppPalette.SystemBlue, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Hydration", color = IosAppPalette.SystemBlue, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                            Text("$waterMl ml today", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        }
                        IosLiquidCapsuleButton(label = "+250 ml", onClick = { waterMl += 250 }, primary = true)
                    }
                }
                item {
                    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(IosAppPalette.LightCard).padding(16.dp)) {
                        Text("Resting Heart Rate", color = IosAppPalette.SystemPink, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Text("64 BPM", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                        Text("Sleep Duration: 7h 40m", fontSize = 13.sp, color = IosAppPalette.LightTextSecondary)
                    }
                }
            }
            }
        },
        overlay = {
            IosLiquidBottomTabBar(tabs = tabs, selectedIndex = tab, onSelect = { tab = it }, accentColor = IosAppPalette.SystemPink, modifier = Modifier.align(Alignment.BottomCenter))
        }
    )
}

@Composable
fun XosFitnessApp(onBack: () -> Unit) {
    BackHandler { onBack() }
    var moveKcal by remember { mutableIntStateOf(460) }
    var exerciseMin by remember { mutableIntStateOf(24) }
    var standHrs by remember { mutableIntStateOf(9) }
    val (moveFrac, exFrac, standFrac) = FitnessRingMath.progressFractions(moveKcal, 600, exerciseMin, 30, standHrs, 12)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(IosAppPalette.DarkBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("ios_fitness_root")
    ) {
        IosLiquidNavBar(title = "Fitness", onBack = onBack, darkSurface = true, accentColor = Color(0xFF92E82A))

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(IosAppPalette.DarkCard)
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Canvas(modifier = Modifier.size(180.dp)) {
                val stroke = 20f
                fun ring(radius: Float, color: Color, frac: Float) {
                    val topLeft = Offset(center.x - radius, center.y - radius)
                    val sz = Size(radius * 2, radius * 2)
                    drawArc(color.copy(alpha = 0.22f), 0f, 360f, false, topLeft, sz, style = Stroke(stroke, cap = StrokeCap.Round))
                    drawArc(color, -90f, 360f * frac.coerceIn(0f, 1f), false, topLeft, sz, style = Stroke(stroke, cap = StrokeCap.Round))
                }
                ring(size.minDimension * 0.44f, Color(0xFFFA114F), moveFrac)
                ring(size.minDimension * 0.32f, Color(0xFF92E82A), exFrac)
                ring(size.minDimension * 0.20f, Color(0xFF00F5EA), standFrac)
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("MOVE", color = Color(0xFFFA114F), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text("$moveKcal/600 CAL", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("EXERCISE", color = Color(0xFF92E82A), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text("$exerciseMin/30 MIN", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("STAND", color = Color(0xFF00F5EA), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Text("$standHrs/12 HRS", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
            }
        }

        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(
                Triple("Outdoor Run (20 min)", 180, 20),
                Triple("HIIT Conditioning (15 min)", 150, 15),
                Triple("Strength Training (25 min)", 140, 25)
            ).forEach { (label, kcal, mins) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(IosAppPalette.DarkCard)
                        .clickable {
                            moveKcal += kcal; exerciseMin += mins; standHrs = (standHrs + 1).coerceAtMost(12)
                        }
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.DirectionsRun, contentDescription = null, tint = Color(0xFF92E82A))
                    Spacer(Modifier.width(10.dp))
                    Text(label, color = Color.White, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text("Log +$kcal Cal", color = Color(0xFF92E82A), fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private data class StockTicker(val symbol: String, val company: String, val price: Double, val deltaPct: Double, val points: List<Float>)

@Composable
fun XosStocksApp(onBack: () -> Unit) {
    BackHandler { onBack() }
    val stocks = remember {
        listOf(
            StockTicker("AAPL", "Apple Inc.", 234.80, +1.84, listOf(224f, 226f, 225f, 229f, 232f, 234.8f)),
            StockTicker("GOOGL", "Alphabet Inc.", 192.40, +1.12, listOf(188f, 187f, 189f, 190f, 191.5f, 192.4f)),
            StockTicker("NVDA", "NVIDIA Corp.", 141.15, -0.62, listOf(143f, 144f, 142f, 140.5f, 141.8f, 141.15f)),
            StockTicker("MSFT", "Microsoft Corp.", 446.20, +0.75, listOf(439f, 441f, 440f, 443f, 445f, 446.2f))
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(IosAppPalette.DarkBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("ios_stocks_root")
    ) {
        IosLiquidNavBar(title = "Stocks", onBack = onBack, darkSurface = true)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(stocks, key = { it.symbol }) { st ->
                val positive = st.deltaPct >= 0
                val tint = if (positive) IosAppPalette.SystemGreen else IosAppPalette.SystemRed
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(IosAppPalette.DarkCard).padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(st.symbol, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                        Text(st.company, color = IosAppPalette.DarkTextSecondary, fontSize = 12.5.sp)
                    }
                    Canvas(modifier = Modifier.size(72.dp, 28.dp)) {
                        val minV = st.points.minOrNull() ?: 0f
                        val span = ((st.points.maxOrNull() ?: 1f) - minV).coerceAtLeast(0.01f)
                        val p = Path()
                        st.points.forEachIndexed { idx, v ->
                            val x = size.width * idx / (st.points.size - 1).coerceAtLeast(1)
                            val y = size.height * (1f - (v - minV) / span)
                            if (idx == 0) p.moveTo(x, y) else p.lineTo(x, y)
                        }
                        drawPath(p, color = tint, style = Stroke(4f, cap = StrokeCap.Round))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(String.format("%.2f", st.price), color = Color.White, fontWeight = FontWeight.SemiBold)
                        Box(Modifier.clip(RoundedCornerShape(8.dp)).background(tint).padding(horizontal = 8.dp, vertical = 2.dp)) {
                            Text("${if (positive) "+" else ""}${String.format("%.2f", st.deltaPct)}%", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun XosTranslateApp(onBack: () -> Unit) {
    BackHandler { onBack() }
    val ctx = LocalContext.current
    var sourceLang by remember { mutableStateOf("English") }
    var targetLang by remember { mutableStateOf("Spanish") }
    var inputText by remember { mutableStateOf("Hello, how are you?") }
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }

    DisposableEffect(Unit) {
        val engine = TextToSpeech(ctx) { }
        tts = engine
        onDispose { engine.shutdown() }
    }

    val dictionary = remember {
        mapOf(
            "Spanish" to mapOf("hello" to "Hola", "thank you" to "Gracias", "good morning" to "Buenos días", "how are you" to "¿Cómo estás?", "where is" to "¿Dónde está?"),
            "French" to mapOf("hello" to "Bonjour", "thank you" to "Merci", "good morning" to "Bonjour", "how are you" to "Comment allez-vous ?", "where is" to "Où est ?"),
            "Hindi" to mapOf("hello" to "नमस्ते", "thank you" to "धन्यवाद", "good morning" to "सुप्रभात", "how are you" to "आप कैसे हैं?", "where is" to "कहाँ है?"),
            "German" to mapOf("hello" to "Hallo", "thank you" to "Danke", "good morning" to "Guten Morgen", "how are you" to "Wie geht es dir?", "where is" to "Wo ist?")
        )
    }

    val translated = remember(inputText, targetLang) {
        val lower = inputText.trim().lowercase()
        val langMap = dictionary[targetLang].orEmpty()
        langMap.entries.firstOrNull { lower.contains(it.key) }?.value
            ?: if (inputText.isBlank()) "" else "[$targetLang] $inputText"
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(IosAppPalette.LightGroupedBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("ios_translate_root")
    ) {
        IosLiquidNavBar(title = "Translate", onBack = onBack)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                IosLiquidCapsuleButton(label = sourceLang, onClick = { }, primary = false, modifier = Modifier.weight(1f))
                Icon(
                    Icons.Rounded.SwapHoriz,
                    contentDescription = "Cycle target language",
                    tint = IosAppPalette.SystemBlue,
                    modifier = Modifier.padding(horizontal = 8.dp).clickable {
                        val langs = listOf("Spanish", "French", "Hindi", "German")
                        targetLang = langs[(langs.indexOf(targetLang) + 1) % langs.size]
                    }
                )
                IosLiquidCapsuleButton(
                    label = targetLang,
                    onClick = {
                        val langs = listOf("Spanish", "French", "Hindi", "German")
                        targetLang = langs[(langs.indexOf(targetLang) + 1) % langs.size]
                    },
                    primary = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(22.dp)).background(IosAppPalette.LightCard).padding(16.dp)) {
                OutlinedTextField(value = inputText, onValueChange = { inputText = it }, label = { Text(sourceLang) }, minLines = 2, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(14.dp))
                Text(targetLang, color = IosAppPalette.SystemBlue, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(4.dp))
                Text(translated, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = IosAppPalette.SystemBlue)
                Spacer(Modifier.height(10.dp))
                IosLiquidCapsuleButton(
                    label = "Speak",
                    icon = Icons.Rounded.VolumeUp,
                    onClick = {
                        val loc = when (targetLang) {
                            "French" -> Locale.FRENCH
                            "German" -> Locale.GERMAN
                            "Hindi" -> Locale("hi", "IN")
                            else -> Locale("es", "ES")
                        }
                        tts?.language = loc
                        tts?.speak(translated, TextToSpeech.QUEUE_FLUSH, null, "xos_trans")
                    },
                    primary = true
                )
            }
        }
    }
}

@Composable
fun XosMeasureApp(onBack: () -> Unit) {
    BackHandler { onBack() }
    val ctx = LocalContext.current
    val density = LocalDensity.current
    var tab by remember { mutableIntStateOf(0) }
    var tiltDeg by remember { mutableFloatStateOf(0f) }
    var p1 by remember { mutableStateOf<Offset?>(null) }
    var p2 by remember { mutableStateOf<Offset?>(null) }

    DisposableEffect(Unit) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val v = event?.values ?: return
                if (v.size >= 3) tiltDeg = MeasureMath.computeTiltDegrees(v[0], v[1], v[2])
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (accel != null) sm.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
        onDispose { sm?.unregisterListener(listener) }
    }

    val tabs = remember {
        listOf(
            IosTabSpec("measure", "Measure", Icons.Rounded.Straighten),
            IosTabSpec("level", "Level", Icons.Rounded.SwapHoriz)
        )
    }

    InAppGlassScaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(IosAppPalette.DarkBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("ios_measure_root"),
        backdrop = {
            Column(Modifier.fillMaxSize()) {
            IosLiquidNavBar(title = if (tab == 0) "Measure" else "Level", onBack = onBack, darkSurface = true, accentColor = IosAppPalette.SystemYellow)

            if (tab == 0) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(16.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .background(IosAppPalette.DarkCard)
                        .pointerInput(Unit) {
                            detectTapGestures { pos ->
                                if (p1 == null || p2 != null) {
                                    p1 = pos; p2 = null
                                } else {
                                    p2 = pos
                                }
                            }
                        }
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        p1?.let { drawCircle(IosAppPalette.SystemYellow, 14f, it) }
                        p2?.let { drawCircle(IosAppPalette.SystemYellow, 14f, it) }
                        if (p1 != null && p2 != null) {
                            drawLine(Color.White, p1!!, p2!!, strokeWidth = 6f, cap = StrokeCap.Round)
                        }
                    }
                    val cm = if (p1 != null && p2 != null) {
                        val pxDist = hypot((p2!!.x - p1!!.x).toDouble(), (p2!!.y - p1!!.y).toDouble())
                        val dpDist = pxDist / density.density
                        String.format("%.1f cm", dpDist / 63f)
                    } else "Tap two points to measure"
                    Text(cm, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp, modifier = Modifier.align(Alignment.TopCenter).padding(top = 18.dp))
                }
            } else {
                val levelGreen = tiltDeg < 1.5f
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(if (levelGreen) Color(0xFF0E3A1E) else IosAppPalette.DarkBg),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("${tiltDeg.roundToInt()}°", color = if (levelGreen) IosAppPalette.SystemGreen else Color.White, fontSize = 68.sp, fontWeight = FontWeight.Bold)
                        Text(if (levelGreen) "Level" else "Tilt surface to level", color = Color.White.copy(alpha = 0.75f))
                    }
                }
            }
            Spacer(Modifier.height(82.dp))
            }
        },
        overlay = {
            IosLiquidBottomTabBar(tabs = tabs, selectedIndex = tab, onSelect = { tab = it }, darkSurface = true, accentColor = IosAppPalette.SystemYellow, modifier = Modifier.align(Alignment.BottomCenter))
        }
    )
}

@Composable
fun XosJournalApp(onBack: () -> Unit) {
    BackHandler { onBack() }
    val entries = remember {
        mutableStateListOf(
            Triple("Morning Walk & Coffee", "Tested the new Depth Wallpaper lock screen along the waterfront.", "Today"),
            Triple("Design Reflections", "Liquid Glass buttons feel great when paired with opaque grouped lists.", "Yesterday")
        )
    }
    var showAdd by remember { mutableStateOf(false) }
    var title by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(IosAppPalette.LightGroupedBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("ios_journal_root")
    ) {
        IosLiquidNavBar(
            title = "Journal",
            onBack = onBack,
            accentColor = IosAppPalette.SystemIndigo,
            trailing = { IosLiquidCapsuleButton(label = "New Entry", icon = Icons.Rounded.Add, onClick = { showAdd = true }, accentColor = IosAppPalette.SystemIndigo) }
        )
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(entries) { (t, b, d) ->
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(IosAppPalette.LightCard).padding(16.dp)) {
                    Text(d, color = IosAppPalette.SystemIndigo, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(t, fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Spacer(Modifier.height(4.dp))
                    Text(b, color = IosAppPalette.LightTextSecondary, fontSize = 14.sp)
                }
            }
        }
    }

    if (showAdd) {
        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("New Journal Entry") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Headline") }, singleLine = true)
                    OutlinedTextField(value = body, onValueChange = { body = it }, label = { Text("Start writing…") }, minLines = 3)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (title.isNotBlank()) {
                        entries.add(0, Triple(title.trim(), body.trim(), "Just now"))
                        title = ""; body = ""; showAdd = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text("Cancel") } }
        )
    }
}

@Composable
fun XosNewsApp(onBack: () -> Unit) {
    BackHandler { onBack() }
    var selectedStory by remember { mutableStateOf<Pair<String, String>?>(null) }
    val stories = remember {
        listOf(
            "Apple Introduces Optical Liquid Glass" to "Specularity, catchlight borders, and fluid spring physics reshape everyday mobile controls.",
            "Android 16 + Compose Motion" to "High-refresh 120Hz launchers pair hardware acceleration with expressive dynamic transitions.",
            "On-Device AI Assistants" to "Context-aware actions keep everyday workflows fast and private."
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(IosAppPalette.LightGroupedBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("ios_news_root")
    ) {
        IosLiquidNavBar(title = "News", onBack = onBack, accentColor = IosAppPalette.SystemRed)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            items(stories) { story ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(IosAppPalette.LightCard)
                        .clickable { selectedStory = story }
                        .padding(16.dp)
                ) {
                    Text("TOP STORIES", color = IosAppPalette.SystemRed, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(story.first, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(4.dp))
                    Text(story.second, color = IosAppPalette.LightTextSecondary, fontSize = 14.sp)
                }
            }
        }
    }

    selectedStory?.let { (h, b) ->
        AlertDialog(
            onDismissRequest = { selectedStory = null },
            title = { Text(h) },
            text = { Text(b) },
            confirmButton = { TextButton(onClick = { selectedStory = null }) { Text("Close") } }
        )
    }
}

@Composable
fun XosAppStoreApp(onBack: () -> Unit, onOpenBuiltin: (String) -> Unit = {}) {
    BackHandler { onBack() }
    var tab by remember { mutableIntStateOf(0) }
    val apps = remember {
        listOf(
            Triple("XArena Game Hub", "Performance & Gaming", "xarena"),
            Triple("Freeform Canvas", "Creativity & Boards", "freeform"),
            Triple("Passwords", "Security & 2FA Codes", "passwords"),
            Triple("Translate", "Speech & Offline Phrases", "translate")
        )
    }
    val tabs = remember {
        listOf(
            IosTabSpec("today", "Today", Icons.Rounded.Newspaper),
            IosTabSpec("games", "Games", Icons.Rounded.SportsEsports),
            IosTabSpec("apps", "Apps", Icons.Rounded.Apps),
            IosTabSpec("search", "Search", Icons.Rounded.Search)
        )
    }

    InAppGlassScaffold(
        modifier = Modifier
            .fillMaxSize()
            .background(IosAppPalette.LightGroupedBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("ios_appstore_root"),
        backdrop = {
            Column(Modifier.fillMaxSize()) {
            IosLiquidNavBar(title = "App Store", onBack = onBack)
            LazyColumn(
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(apps) { (name, cat, cls) ->
                    Row(
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(IosAppPalette.LightCard).padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(48.dp).clip(RoundedCornerShape(12.dp)).background(IosAppPalette.SystemBlue), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Apps, contentDescription = null, tint = Color.White)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(name, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                            Text(cat, fontSize = 12.5.sp, color = IosAppPalette.LightTextSecondary)
                        }
                        IosLiquidCapsuleButton(label = "Open", onClick = { onOpenBuiltin(cls) }, primary = true)
                    }
                }
            }
            }
        },
        overlay = {
            IosLiquidBottomTabBar(tabs = tabs, selectedIndex = tab, onSelect = { tab = it }, modifier = Modifier.align(Alignment.BottomCenter))
        }
    )
}

@Composable
fun XosHomeApp(onBack: () -> Unit) {
    BackHandler { onBack() }
    var livingLights by remember { mutableStateOf(true) }
    var deskLamp by remember { mutableStateOf(false) }
    var frontLock by remember { mutableStateOf(true) }
    var brightness by remember { mutableFloatStateOf(0.75f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(IosAppPalette.LightGroupedBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("ios_home_root")
    ) {
        IosLiquidNavBar(title = "My Home", onBack = onBack, accentColor = IosAppPalette.SystemOrange)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(IosAppPalette.LightCard).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Lightbulb, contentDescription = null, tint = IosAppPalette.SystemOrange)
                Spacer(Modifier.width(12.dp))
                Text("Living Room Lights", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                IosLiquidGlassSwitch(checked = livingLights, onCheckedChange = { livingLights = it }, accentColor = IosAppPalette.SystemOrange)
            }
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(IosAppPalette.LightCard).padding(16.dp)) {
                Text("Ambient Dimmer (${(brightness * 100).roundToInt()}%)", fontWeight = FontWeight.SemiBold)
                IosLiquidGlassSlider(value = brightness, onValueChange = { brightness = it }, accentColor = IosAppPalette.SystemOrange)
            }
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(IosAppPalette.LightCard).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Studio Desk Lamp", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                IosLiquidGlassSwitch(checked = deskLamp, onCheckedChange = { deskLamp = it }, accentColor = IosAppPalette.SystemOrange)
            }
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp)).background(IosAppPalette.LightCard).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Front Door Smart Lock", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                IosLiquidGlassSwitch(checked = frontLock, onCheckedChange = { frontLock = it }, accentColor = IosAppPalette.SystemGreen)
            }
        }
    }
}

@Composable
fun XosTipsApp(onBack: () -> Unit, onOpenBuiltin: (String) -> Unit = {}) {
    BackHandler { onBack() }
    val tips = remember {
        listOf(
            Triple("Liquid Glass Presets", "Switch between iOS and Pixel Expressive optics in Settings -> Glass & Optics.", "settings"),
            Triple("Depth Lock Screen", "Customize clocks and preview particle subject isolation on Lock Screen.", "settings"),
            Triple("2FA Codes in Passwords", "Generate live 30-second verification codes automatically.", "passwords"),
            Triple("Instant Magnifier", "Zoom and toggle flashlight right from the Magnifier app.", "magnifier")
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(IosAppPalette.LightGroupedBg)
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("ios_tips_root")
    ) {
        IosLiquidNavBar(title = "Tips", onBack = onBack, accentColor = IosAppPalette.SystemYellow)
        LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(tips) { (title, desc, target) ->
                Row(
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(IosAppPalette.LightCard).padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Rounded.TipsAndUpdates, contentDescription = null, tint = IosAppPalette.SystemOrange, modifier = Modifier.size(30.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(title, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(desc, color = IosAppPalette.LightTextSecondary, fontSize = 13.sp)
                    }
                    IosLiquidCapsuleButton(label = "Try", onClick = { onOpenBuiltin(target) }, primary = false)
                }
            }
        }
    }
}
