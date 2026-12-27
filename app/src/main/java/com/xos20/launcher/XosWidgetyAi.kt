package com.xos20.launcher

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.xos20.launcher.liquidglass.GlassSlot
import com.xos20.launcher.liquidglass.GlassTheme
import com.xos20.launcher.liquidglass.LiquidGlassPerformance
import com.xos20.launcher.liquidglass.liquidGlass
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

enum class WidgetyAiStyle(val label: String) {
    IOS_GLASS("iOS Glass"),
    GRADIENT_RIM("Gradient Rim"),
    MINIMAL("Minimal"),
    COMPACT("Compact")
}

enum class WidgetyAiModule(val label: String) {
    CLOCK("Clock"),
    DATE("Date"),
    WEATHER("Weather"),
    BATTERY("Battery"),
    PULSE("Voidy Pulse"),
    MEDIA("Media"),
    FOCUS("Focus"),
    QUOTE("Quote"),
    SHORTCUTS("Shortcuts")
}

data class WidgetyAiSpec(
    val id: String = UUID.randomUUID().toString().take(8),
    val title: String = "Daily Focus",
    val subtitle: String = "Stay Sharp & Create",
    val sizeW: Int = 4,
    val sizeH: Int = 2,
    val style: WidgetyAiStyle = WidgetyAiStyle.IOS_GLASS,
    val modules: List<WidgetyAiModule> = listOf(
        WidgetyAiModule.CLOCK,
        WidgetyAiModule.DATE,
        WidgetyAiModule.BATTERY,
        WidgetyAiModule.FOCUS
    ),
    val accentStartHex: Long = 0xFF38BDF8,
    val accentEndHex: Long = 0xFF0A84FF,
    val focusText: String = "Build & Ship Clean",
    val quoteText: String = "Focus creates momentum.",
    val imageLabel: String = ""
) {
    val typeId: String get() = "${WidgetyAiStore.TYPE_PREFIX}$id"

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("title", title)
        put("subtitle", subtitle)
        put("sizeW", sizeW)
        put("sizeH", sizeH)
        put("style", style.name)
        put("modules", JSONArray(modules.map { it.name }))
        put("accentStartHex", accentStartHex)
        put("accentEndHex", accentEndHex)
        put("focusText", focusText)
        put("quoteText", quoteText)
        put("imageLabel", imageLabel)
    }

    companion object {
        fun fromJson(obj: JSONObject): WidgetyAiSpec {
            val style = runCatching { WidgetyAiStyle.valueOf(obj.optString("style", WidgetyAiStyle.IOS_GLASS.name)) }
                .getOrDefault(WidgetyAiStyle.IOS_GLASS)
            val modsArr = obj.optJSONArray("modules")
            val mods = mutableListOf<WidgetyAiModule>()
            if (modsArr != null) {
                for (i in 0 until modsArr.length()) {
                    runCatching { WidgetyAiModule.valueOf(modsArr.optString(i)) }.getOrNull()?.let { mods.add(it) }
                }
            }
            if (mods.isEmpty()) {
                mods.addAll(listOf(WidgetyAiModule.CLOCK, WidgetyAiModule.DATE, WidgetyAiModule.BATTERY, WidgetyAiModule.FOCUS))
            }
            return WidgetyAiSpec(
                id = obj.optString("id", UUID.randomUUID().toString().take(8)),
                title = obj.optString("title", "Daily Focus").ifBlank { "Daily Focus" },
                subtitle = obj.optString("subtitle", "Stay Sharp & Create"),
                sizeW = obj.optInt("sizeW", 4).let { if (it <= 2) 2 else 4 },
                sizeH = obj.optInt("sizeH", 2).let { if (it >= 4) 4 else 2 },
                style = style,
                modules = mods.distinct().take(6),
                accentStartHex = obj.optLong("accentStartHex", 0xFF38BDF8L),
                accentEndHex = obj.optLong("accentEndHex", 0xFF0A84FFL),
                focusText = obj.optString("focusText", "Build & Ship Clean"),
                quoteText = obj.optString("quoteText", "Focus creates momentum."),
                imageLabel = obj.optString("imageLabel", "")
            )
        }
    }
}

data class WidgetyAiResult(
    val spec: WidgetyAiSpec,
    val usedCloudAi: Boolean
)

object WidgetyAiStore {
    const val TYPE_PREFIX = "widgety_ai:"
    private const val PREFS = "xos_widgety_ai"
    private const val K_SPECS = "specs_map"

    var version by mutableIntStateOf(0)
        private set

    fun isWidgetyType(type: String): Boolean = type.startsWith(TYPE_PREFIX)
    fun parseId(type: String): String = type.removePrefix(TYPE_PREFIX)

    fun save(ctx: Context, spec: WidgetyAiSpec) {
        val sp = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val root = runCatching { JSONObject(sp.getString(K_SPECS, "{}") ?: "{}") }.getOrDefault(JSONObject())
        root.put(spec.id, spec.toJson())
        sp.edit().putString(K_SPECS, root.toString()).apply()
        version++
    }

    fun get(ctx: Context, id: String): WidgetyAiSpec? {
        val sp = ctx.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = sp.getString(K_SPECS, null) ?: return null
        return runCatching {
            val root = JSONObject(raw)
            val obj = root.optJSONObject(id) ?: return null
            WidgetyAiSpec.fromJson(obj)
        }.getOrNull()
    }
}

object WidgetyAiGenerator {

    private val responseSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "title" to Schema.string("Short widget title (2-4 words)"),
                "subtitle" to Schema.string("Brief calm caption (2-5 words)"),
                "focusText" to Schema.string("Actionable daily focus line (3-6 words)"),
                "quoteText" to Schema.string("Minimal motivating quote (4-10 words)"),
                "modules" to Schema.array(
                    Schema.string("Module id from: CLOCK, DATE, WEATHER, BATTERY, PULSE, MEDIA, FOCUS, QUOTE, SHORTCUTS")
                ),
                "accentStartHex" to Schema.string("Hex color like #38BDF8"),
                "accentEndHex" to Schema.string("Hex color like #0A84FF")
            )
        )
    }

    fun parseHexOrDefault(raw: String?, fallback: Long): Long {
        if (raw.isNullOrBlank()) return fallback
        val clean = raw.trim().removePrefix("#")
        return runCatching {
            when (clean.length) {
                6 -> ("FF$clean").toLong(16)
                8 -> clean.toLong(16)
                else -> fallback
            }
        }.getOrDefault(fallback)
    }

    fun extractPaletteFromBitmap(bmp: Bitmap?): Pair<Long, Long> {
        if (bmp == null || bmp.isRecycled) return 0xFF38BDF8L to 0xFF0A84FFL
        val sw = XosDepthPipeline.safeSoftwareBitmap(bmp, 64) ?: return 0xFF38BDF8L to 0xFF0A84FFL
        return try {
            val w = sw.width.coerceAtLeast(1)
            val h = sw.height.coerceAtLeast(1)
            val p1 = sw.getPixel(w / 4, h / 3)
            val p2 = sw.getPixel((w * 3) / 4, (h * 2) / 3)
            val c1 = (0xFF000000L or (p1.toLong() and 0x00FFFFFFL))
            val c2 = (0xFF000000L or (p2.toLong() and 0x00FFFFFFL))
            c1 to c2
        } catch (_: Throwable) {
            0xFF38BDF8L to 0xFF0A84FFL
        } finally {
            if (sw !== bmp && !sw.isRecycled) sw.recycle()
        }
    }

    fun generateOfflineSpec(
        prompt: String,
        referenceBitmap: Bitmap?,
        imageLabel: String,
        style: WidgetyAiStyle,
        sizeW: Int,
        sizeH: Int
    ): WidgetyAiSpec {
        val q = prompt.lowercase(Locale.ROOT)
        val modules = mutableListOf<WidgetyAiModule>()
        if (q.contains("clock") || q.contains("time") || modules.isEmpty()) modules.add(WidgetyAiModule.CLOCK)
        if (q.contains("date") || q.contains("day") || q.contains("cal")) modules.add(WidgetyAiModule.DATE)
        if (q.contains("weather") || q.contains("sun") || q.contains("temp")) modules.add(WidgetyAiModule.WEATHER)
        if (q.contains("bat") || q.contains("charge") || q.contains("power")) modules.add(WidgetyAiModule.BATTERY)
        if (q.contains("ram") || q.contains("fps") || q.contains("pulse") || q.contains("perf")) modules.add(WidgetyAiModule.PULSE)
        if (q.contains("music") || q.contains("media") || q.contains("song")) modules.add(WidgetyAiModule.MEDIA)
        if (q.contains("focus") || q.contains("task") || q.contains("todo")) modules.add(WidgetyAiModule.FOCUS)
        if (q.contains("quote") || q.contains("inspire") || q.contains("calm")) modules.add(WidgetyAiModule.QUOTE)
        if (q.contains("app") || q.contains("shortcut")) modules.add(WidgetyAiModule.SHORTCUTS)
        if (modules.size < 3) {
            if (WidgetyAiModule.DATE !in modules) modules.add(WidgetyAiModule.DATE)
            if (WidgetyAiModule.BATTERY !in modules) modules.add(WidgetyAiModule.BATTERY)
            if (WidgetyAiModule.FOCUS !in modules && sizeW >= 4) modules.add(WidgetyAiModule.FOCUS)
        }
        val (palA, palB) = extractPaletteFromBitmap(referenceBitmap)
        val title = when {
            q.contains("pulse") || q.contains("fps") -> "Voidy Pulse"
            q.contains("weather") -> "Sky Glance"
            q.contains("music") -> "Now Playing"
            q.contains("quote") -> "Daily Mantra"
            else -> "Daily Focus"
        }
        val focus = when {
            prompt.isNotBlank() -> prompt.trim().take(34)
            else -> "Focus & Build Clean"
        }
        return WidgetyAiSpec(
            title = title,
            subtitle = if (imageLabel.isNotBlank()) "Inspired by $imageLabel" else "Live VoidUI Data",
            sizeW = sizeW,
            sizeH = sizeH,
            style = style,
            modules = modules.distinct().take(if (sizeW == 2 && sizeH == 2) 3 else 5),
            accentStartHex = palA,
            accentEndHex = palB,
            focusText = focus,
            quoteText = "Small consistent steps build flagship craft.",
            imageLabel = imageLabel
        )
    }

    suspend fun generateWithAiOrFallback(
        prompt: String,
        referenceBitmap: Bitmap?,
        imageLabel: String,
        style: WidgetyAiStyle,
        sizeW: Int,
        sizeH: Int
    ): WidgetyAiResult = withContext(Dispatchers.IO) {
        val offline = generateOfflineSpec(prompt, referenceBitmap, imageLabel, style, sizeW, sizeH)
        val thumb = referenceBitmap?.let { XosDepthPipeline.safeSoftwareBitmap(it, 512) }
        try {
            val userPrompt = """
                Design a compact live-data Android launcher widget (${sizeW}x${sizeH}, style: ${style.label}).
                User request: "${prompt.ifBlank { "Minimal iOS-style focus clock with battery and system pulse" }}".
                ${if (thumb != null) "Match the dominant mood and palette colors of the attached reference image." else ""}
                Choose 3 to 5 relevant modules from: CLOCK, DATE, WEATHER, BATTERY, PULSE, MEDIA, FOCUS, QUOTE, SHORTCUTS.
            """.trimIndent()

            val primary = Firebase.ai.generativeModel(
                modelName = "gemini-4-hydrogen",
                generationConfig = generationConfig {
                    thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
                    responseMimeType = "application/json"
                    responseSchema = responseSchema
                    maxOutputTokens = 4096
                }
            )
            val fallback = Firebase.ai.generativeModel(
                modelName = "gemini-3.5-flash-lite",
                generationConfig = generationConfig {
                    thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                    responseMimeType = "application/json"
                    responseSchema = responseSchema
                    maxOutputTokens = 4096
                }
            )
            val input = content {
                if (thumb != null) image(thumb)
                text(userPrompt)
            }
            val raw = try {
                withTimeout(25_000L) { primary.generateContent(input).text.orEmpty() }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                withTimeout(35_000L) { fallback.generateContent(input).text.orEmpty() }
            }
            val json = JSONObject(raw)
            val modArr = json.optJSONArray("modules")
            val parsedMods = mutableListOf<WidgetyAiModule>()
            if (modArr != null) {
                for (i in 0 until modArr.length()) {
                    runCatching { WidgetyAiModule.valueOf(modArr.optString(i).trim().uppercase(Locale.ROOT)) }
                        .getOrNull()?.let { parsedMods.add(it) }
                }
            }
            val spec = WidgetyAiSpec(
                id = UUID.randomUUID().toString().take(8),
                title = json.optString("title", offline.title).ifBlank { offline.title },
                subtitle = json.optString("subtitle", offline.subtitle).ifBlank { offline.subtitle },
                sizeW = sizeW,
                sizeH = sizeH,
                style = style,
                modules = parsedMods.ifEmpty { offline.modules }.distinct().take(if (sizeW == 2 && sizeH == 2) 3 else 5),
                accentStartHex = parseHexOrDefault(json.optString("accentStartHex"), offline.accentStartHex),
                accentEndHex = parseHexOrDefault(json.optString("accentEndHex"), offline.accentEndHex),
                focusText = json.optString("focusText", offline.focusText).ifBlank { offline.focusText },
                quoteText = json.optString("quoteText", offline.quoteText).ifBlank { offline.quoteText },
                imageLabel = imageLabel
            )
            WidgetyAiResult(spec = spec, usedCloudAi = true)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            WidgetyAiResult(spec = offline, usedCloudAi = false)
        } finally {
            if (thumb != null && thumb !== referenceBitmap && !thumb.isRecycled) thumb.recycle()
        }
    }
}

@Composable
fun WidgetyAiLiveCard(
    spec: WidgetyAiSpec,
    modifier: Modifier = Modifier,
    material: WidgetMaterial = WidgetMaterial.LIQUID_GLASS
) {
    val ctx = LocalContext.current
    val now by rememberTick(30_000L)
    val timeText = remember(now) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(now)) }
    val dateText = remember(now) { SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(now)) }
    val batPct = remember(ctx, now / 60_000L) {
        runCatching {
            val intent = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val lvl = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
            if (lvl >= 0 && scale > 0) ((lvl * 100f) / scale).roundToInt().coerceIn(0, 100) else 84
        }.getOrDefault(84)
    }
    val ramUsedLabel = remember(ctx, now / 60_000L) {
        runCatching {
            val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            val mi = ActivityManager.MemoryInfo()
            am?.getMemoryInfo(mi)
            val totalGb = mi.totalMem / (1024f * 1024f * 1024f)
            val usedGb = ((mi.totalMem - mi.availMem).coerceAtLeast(0L)) / (1024f * 1024f * 1024f)
            String.format(Locale.US, "%.1f/%.0f GB", usedGb, totalGb)
        }.getOrDefault("RAM OK")
    }
    val accentA = Color(spec.accentStartHex)
    val accentB = Color(spec.accentEndHex)
    val shape = RoundedCornerShape(if (spec.style == WidgetyAiStyle.COMPACT) 18.dp else 24.dp)

    val surfMod = when (spec.style) {
        WidgetyAiStyle.IOS_GLASS -> modifier.widgetMaterialSurface(material, 24.dp, rimAccent = accentA)
        WidgetyAiStyle.GRADIENT_RIM -> modifier
            .clip(shape)
            .background(Color(0xD80F172A))
            .border(1.5.dp, Brush.linearGradient(listOf(accentA, accentB)), shape)
        WidgetyAiStyle.MINIMAL -> modifier
            .clip(shape)
            .background(Color(0xCC111827))
            .border(0.8.dp, Color.White.copy(alpha = 0.16f), shape)
        WidgetyAiStyle.COMPACT -> modifier
            .clip(shape)
            .background(Brush.linearGradient(listOf(accentA.copy(alpha = 0.24f), Color(0xD60C121D))))
            .border(1.dp, Color.White.copy(alpha = 0.26f), shape)
    }

    Column(
        modifier = surfMod.padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                if (WidgetyAiModule.CLOCK in spec.modules) {
                    Text(timeText, color = Color.White, fontSize = if (spec.sizeW == 2) 26.sp else 34.sp, fontWeight = FontWeight.Bold, letterSpacing = (-1).sp)
                } else {
                    Text(spec.title, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (WidgetyAiModule.DATE in spec.modules) {
                    Text(dateText, color = Color.White.copy(alpha = 0.78f), fontSize = 11.5.sp, maxLines = 1)
                }
            }
            if (WidgetyAiModule.BATTERY in spec.modules) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(accentA.copy(alpha = 0.22f))
                        .border(0.8.dp, accentA.copy(alpha = 0.55f), CircleShape)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(Icons.Rounded.BatteryChargingFull, "Battery", tint = accentA, modifier = Modifier.size(13.dp))
                    Text("$batPct%", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (WidgetyAiModule.FOCUS in spec.modules) {
                Text(spec.title, color = accentA, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(spec.focusText, color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
            if (WidgetyAiModule.QUOTE in spec.modules) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Icon(Icons.Rounded.FormatQuote, null, tint = accentB, modifier = Modifier.size(13.dp))
                    Text(spec.quoteText, color = Color.White.copy(0.82f), fontSize = 10.5.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (WidgetyAiModule.WEATHER in spec.modules) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(Icons.Rounded.WbSunny, null, tint = Color(0xFFFACC15), modifier = Modifier.size(13.dp))
                        Text("22°C", color = Color.White.copy(0.88f), fontSize = 10.5.sp)
                    }
                }
                if (WidgetyAiModule.PULSE in spec.modules) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(Icons.Rounded.Speed, null, tint = accentA, modifier = Modifier.size(13.dp))
                        Text("$ramUsedLabel • ${LiquidGlassPerformance.measuredFps} FPS", color = Color.White.copy(0.82f), fontSize = 10.sp, maxLines = 1)
                    }
                }
                if (WidgetyAiModule.MEDIA in spec.modules) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                        Icon(Icons.Rounded.MusicNote, null, tint = accentB, modifier = Modifier.size(13.dp))
                        Text("Audio Ready", color = Color.White.copy(0.78f), fontSize = 10.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun WidgetyAiDialog(
    onAddWidget: (type: String, w: Int, h: Int) -> Unit,
    onDismiss: () -> Unit
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var prompt by remember { mutableStateOf("") }
    var selectedStyle by remember { mutableStateOf(WidgetyAiStyle.IOS_GLASS) }
    var selectedSize by remember { mutableStateOf(4 to 2) }
    var refBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var refLabel by remember { mutableStateOf("") }
    var generating by remember { mutableStateOf(false) }
    var previewSpec by remember { mutableStateOf(WidgetyAiSpec()) }
    var statusLabel by remember { mutableStateOf("Ready • Firebase AI + offline fallback") }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val bmp = withContext(Dispatchers.IO) {
                    runCatching {
                        val raw = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                            ImageDecoder.decodeBitmap(ImageDecoder.createSource(ctx.contentResolver, uri))
                        } else {
                            @Suppress("DEPRECATION")
                            MediaStore.Images.Media.getBitmap(ctx.contentResolver, uri)
                        }
                        XosDepthPipeline.safeSoftwareBitmap(raw, 512)
                    }.getOrNull()
                }
                if (bmp != null) {
                    refBitmap = bmp
                    refLabel = uri.lastPathSegment?.substringAfterLast("/") ?: "Reference image"
                    val (pA, pB) = WidgetyAiGenerator.extractPaletteFromBitmap(bmp)
                    previewSpec = previewSpec.copy(accentStartHex = pA, accentEndHex = pB, imageLabel = refLabel)
                    statusLabel = "Palette extracted from image"
                }
            }
        }
    }

    val runGenerate: () -> Unit = {
        if (!generating) {
            generating = true
            statusLabel = "Generating widget layout..."
            scope.launch {
                val result = WidgetyAiGenerator.generateWithAiOrFallback(
                    prompt = prompt,
                    referenceBitmap = refBitmap,
                    imageLabel = refLabel,
                    style = selectedStyle,
                    sizeW = selectedSize.first,
                    sizeH = selectedSize.second
                )
                previewSpec = result.spec
                statusLabel = if (result.usedCloudAi) "Generated with Gemini AI" else "Generated with offline smart template"
                generating = false
            }
        }
    }

    val panelGlass = GlassTheme.config(GlassSlot.Panel)
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.62f))
                .padding(16.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(panelGlass, RoundedCornerShape(28.dp))
                    .background(Color(0xE00C121D), RoundedCornerShape(28.dp))
                    .border(1.dp, Color.White.copy(alpha = 0.18f), RoundedCornerShape(28.dp))
                    .verticalScroll(rememberScrollState())
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.AutoAwesome, "Widgety AI", tint = Color(0xFF38BDF8), modifier = Modifier.size(22.dp))
                        Column {
                            Text("Widgety AI", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text(statusLabel, color = Color.White.copy(0.65f), fontSize = 10.5.sp)
                        }
                    }
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(onClick = onDismiss)
                            .testTag("widgety_close_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Close, "Close", tint = Color.White, modifier = Modifier.size(20.dp))
                    }
                }

                // Live Preview
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(Color.White.copy(alpha = 0.06f))
                        .border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(22.dp))
                        .padding(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text("Live Preview", color = Color.White.copy(0.75f), fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    val prevH = if (selectedSize.second >= 4) 172.dp else 132.dp
                    val prevW = if (selectedSize.first <= 2) 154.dp else 312.dp
                    WidgetyAiLiveCard(
                        spec = previewSpec.copy(style = selectedStyle, sizeW = selectedSize.first, sizeH = selectedSize.second),
                        modifier = Modifier.width(prevW).height(prevH)
                    )
                }

                // Image Reference bar (zero-permission Android Photo Picker)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(0.8.dp, Color.White.copy(alpha = 0.14f), RoundedCornerShape(16.dp))
                        .clickable {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("widgety_pick_image_row"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (refBitmap != null) {
                        Image(
                            bitmap = refBitmap!!.asImageBitmap(),
                            contentDescription = "Reference image",
                            modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Box(
                            modifier = Modifier.size(38.dp).clip(RoundedCornerShape(10.dp)).background(Color(0xFF38BDF8).copy(0.20f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Image, "Attach image", tint = Color(0xFF38BDF8), modifier = Modifier.size(20.dp))
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Image Reference", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (refLabel.isNotBlank()) refLabel else "Optional: attach an image to match palette & mood",
                            color = Color.White.copy(0.62f),
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(Icons.Rounded.AttachFile, null, tint = Color.White.copy(0.75f), modifier = Modifier.size(18.dp))
                }

                // Prompt Input + Generate button
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.10f))
                        .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                        .padding(start = 16.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BasicTextField(
                        value = prompt,
                        onValueChange = { prompt = it },
                        singleLine = true,
                        textStyle = TextStyle(color = Color.White, fontSize = 13.sp),
                        cursorBrush = SolidColor(Color(0xFF38BDF8)),
                        modifier = Modifier.weight(1f).testTag("widgety_prompt_input"),
                        decorationBox = { inner ->
                            if (prompt.isEmpty()) {
                                Text("Describe your widget or attach an image...", color = Color.White.copy(0.45f), fontSize = 12.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            inner()
                        }
                    )
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(enabled = !generating, onClick = runGenerate)
                            .testTag("widgety_generate_btn"),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Brush.linearGradient(listOf(Color(0xFF38BDF8), Color(0xFF0A84FF)))),
                            contentAlignment = Alignment.Center
                        ) {
                            if (generating) {
                                CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, "Generate", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                // Style Pills
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WidgetyAiStyle.entries.forEach { st ->
                        val active = st == selectedStyle
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(if (active) Color.White else Color.White.copy(alpha = 0.09f))
                                .border(0.8.dp, if (active) Color.White else Color.White.copy(alpha = 0.16f), CircleShape)
                                .clickable {
                                    selectedStyle = st
                                    previewSpec = previewSpec.copy(style = st)
                                }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                st.label,
                                color = if (active) Color(0xFF0D0F14) else Color.White,
                                fontSize = 11.5.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }

                // Size Selector (2x2 / 4x2 / 4x4)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Size", color = Color.White.copy(0.82f), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.width(4.dp))
                    listOf("2×2" to (2 to 2), "4×2" to (4 to 2), "4×4" to (4 to 4)).forEach { (lbl, pair) ->
                        val active = selectedSize == pair
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .background(if (active) Color(0xFF0A84FF) else Color.White.copy(alpha = 0.09f))
                                .clickable {
                                    selectedSize = pair
                                    previewSpec = previewSpec.copy(sizeW = pair.first, sizeH = pair.second)
                                }
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(lbl, color = Color.White, fontSize = 12.sp, fontWeight = if (active) FontWeight.Bold else FontWeight.Medium)
                        }
                    }
                }

                // Actions: Regenerate + Add to Home
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.10f))
                            .border(0.8.dp, Color.White.copy(alpha = 0.20f), CircleShape)
                            .clickable(enabled = !generating, onClick = runGenerate)
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .testTag("widgety_regenerate_btn"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Refresh, "Regenerate", tint = Color.White, modifier = Modifier.size(16.dp))
                        Text("Regenerate", color = Color.White, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .background(Brush.horizontalGradient(listOf(Color(0xFF38BDF8), Color(0xFF0A84FF))))
                            .clickable {
                                val finalSpec = previewSpec.copy(
                                    id = UUID.randomUUID().toString().take(8),
                                    style = selectedStyle,
                                    sizeW = selectedSize.first,
                                    sizeH = selectedSize.second
                                )
                                WidgetyAiStore.save(ctx, finalSpec)
                                onAddWidget(finalSpec.typeId, finalSpec.sizeW, finalSpec.sizeH)
                                Toast.makeText(ctx, "Added ${finalSpec.title} to Home", Toast.LENGTH_SHORT).show()
                                onDismiss()
                            }
                            .padding(vertical = 12.dp)
                            .testTag("widgety_add_home_btn"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Add to Home", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
