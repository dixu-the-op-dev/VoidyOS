package com.xos20.launcher.liquidglass

import android.content.Context
import android.graphics.Bitmap
import android.util.Base64
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

val Context.liquidGlassDataStore: DataStore<Preferences> by preferencesDataStore(name = "liquid_glass_studio_v2")

internal object GlassDataStoreKeys {
    val LOOK_JSON = stringPreferencesKey("active_look_json")
    val LIGHT_LOOK_JSON = stringPreferencesKey("light_look_json")
    val DARK_LOOK_JSON = stringPreferencesKey("dark_look_json")
    val CUSTOM_PRESETS_JSON = stringPreferencesKey("custom_presets_json")
    val REDUCE_TRANSPARENCY = booleanPreferencesKey("reduce_transparency")
    val INCREASE_CONTRAST = booleanPreferencesKey("increase_contrast")
    val APPEARANCE_MODE = intPreferencesKey("appearance_mode") // 0 Auto, 1 Light, 2 Dark
    val SCHEDULE_ENABLED = booleanPreferencesKey("schedule_enabled")
    val DAY_START_HOUR = intPreferencesKey("day_start_hour")
    val NIGHT_START_HOUR = intPreferencesKey("night_start_hour")
    val PERF_PROFILE = intPreferencesKey("perf_profile")
    val PRESET_INDEX = intPreferencesKey("preset_idx")
    val THIN_WHITE_RIM = booleanPreferencesKey("thin_white_rim")
}

data class CustomGlassPreset(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val config: LiquidGlassConfig,
    val createdAtMs: Long = System.currentTimeMillis()
)

data class GlassLookSnapshot(
    val slots: Map<GlassSlot, LiquidGlassConfig>,
    val activeConfig: LiquidGlassConfig,
    val presetIndex: Int,
    val perfProfile: Int,
    val thinWhiteRim: Boolean,
    val reduceTransparency: Boolean,
    val increaseContrast: Boolean,
    val label: String = "Applied Look",
    val timestampMs: Long = System.currentTimeMillis()
)

data class GlassContrastReport(
    val slot: GlassSlot,
    val backdropLuminance: Float,
    val surfaceLuminance: Float,
    val bestInk: Color,
    val contrastRatio: Float,
    val passesAa: Boolean
)

/**
 * Pure serialization, WCAG contrast, Match Wallpaper palette mapping, and Jarvis Look parser helpers
 * for Liquid Glass Studio v2.
 */
object LiquidGlassCodec {

    fun configToJson(c: LiquidGlassConfig): JSONObject = JSONObject().apply {
        put("blurDp", c.blurDp.toDouble())
        put("bevelDp", c.bevelDp.toDouble())
        put("strengthDp", c.strengthDp.toDouble())
        put("chroma", c.chroma.toDouble())
        put("saturation", c.saturation.toDouble())
        put("tintArgb", c.tint.toArgb())
        put("rimAlpha", c.rimAlpha.toDouble())
        put("rimDp", c.rimDp.toDouble())
        put("specAlpha", c.specAlpha.toDouble())
        put("innerShadow", c.innerShadow.toDouble())
        put("shadowDp", c.shadowDp.toDouble())
        put("shadowAlpha", c.shadowAlpha.toDouble())
        put("fluid", c.fluid.toDouble())
        put("opacity", c.opacity.toDouble())
        put("contrast", c.contrast.toDouble())
        put("bottomShade", c.bottomShade.toDouble())
        put("adaptive", c.adaptive)
        put("dark", c.dark)
        put("intensity", c.intensity.toDouble())
        put("cornerRadiusDp", c.cornerRadiusDp.toDouble())
        put("thicknessDp", c.thicknessDp.toDouble())
        put("borderTintArgb", c.borderTint.toArgb())
        put("lightAngleDeg", c.lightAngleDeg.toDouble())
        put("causticSpeed", c.causticSpeed.toDouble())
        put("brightness", c.brightness.toDouble())
        put("borderBrightness", c.borderBrightness.toDouble())
    }

    fun configFromJson(o: JSONObject, fallback: LiquidGlassConfig = LiquidGlassPresets.xosAdaptive): LiquidGlassConfig {
        val rawTint = if (o.has("tintArgb")) Color(o.optInt("tintArgb", fallback.tint.toArgb())) else fallback.tint
        val rawBorderTint = if (o.has("borderTintArgb")) Color(o.optInt("borderTintArgb", Color.White.toArgb())) else fallback.borderTint
        return LiquidGlassConfig(
            blurDp = o.optDouble("blurDp", fallback.blurDp.toDouble()).toFloat().coerceIn(0f, 44f),
            bevelDp = o.optDouble("bevelDp", fallback.bevelDp.toDouble()).toFloat().coerceIn(0f, 40f),
            strengthDp = o.optDouble("strengthDp", fallback.strengthDp.toDouble()).toFloat().coerceIn(0f, 48f),
            chroma = o.optDouble("chroma", fallback.chroma.toDouble()).toFloat().coerceIn(0f, 0.45f),
            saturation = o.optDouble("saturation", fallback.saturation.toDouble()).toFloat().coerceIn(0.4f, 2.2f),
            tint = rawTint,
            rimAlpha = o.optDouble("rimAlpha", fallback.rimAlpha.toDouble()).toFloat().coerceIn(0f, 1f),
            rimDp = o.optDouble("rimDp", fallback.rimDp.toDouble()).toFloat().coerceIn(0.25f, 3.5f),
            specAlpha = o.optDouble("specAlpha", fallback.specAlpha.toDouble()).toFloat().coerceIn(0f, 1f),
            innerShadow = o.optDouble("innerShadow", fallback.innerShadow.toDouble()).toFloat().coerceIn(0f, 0.5f),
            shadowDp = o.optDouble("shadowDp", fallback.shadowDp.toDouble()).toFloat().coerceIn(0f, 32f),
            shadowAlpha = o.optDouble("shadowAlpha", fallback.shadowAlpha.toDouble()).toFloat().coerceIn(0f, 1f),
            fluid = o.optDouble("fluid", fallback.fluid.toDouble()).toFloat().coerceIn(0f, 0.45f),
            opacity = o.optDouble("opacity", fallback.opacity.toDouble()).toFloat().coerceIn(0.1f, 1f),
            contrast = o.optDouble("contrast", fallback.contrast.toDouble()).toFloat().coerceIn(0.6f, 1.8f),
            bottomShade = o.optDouble("bottomShade", fallback.bottomShade.toDouble()).toFloat().coerceIn(0f, 0.5f),
            adaptive = o.optBoolean("adaptive", fallback.adaptive),
            dark = o.optBoolean("dark", fallback.dark),
            intensity = o.optDouble("intensity", fallback.intensity.toDouble()).toFloat().coerceIn(0.25f, 1.85f),
            cornerRadiusDp = o.optDouble("cornerRadiusDp", fallback.cornerRadiusDp.toDouble()).toFloat().let {
                if (it < 0f) -1f else it.coerceIn(0f, 48f)
            },
            thicknessDp = o.optDouble("thicknessDp", fallback.thicknessDp.toDouble()).toFloat().coerceIn(0.25f, 3.0f),
            borderTint = rawBorderTint,
            lightAngleDeg = o.optDouble("lightAngleDeg", fallback.lightAngleDeg.toDouble()).toFloat().let {
                ((it % 360f) + 360f) % 360f
            },
            causticSpeed = o.optDouble("causticSpeed", fallback.causticSpeed.toDouble()).toFloat().coerceIn(0.1f, 3.0f),
            brightness = o.optDouble("brightness", fallback.brightness.toDouble()).toFloat().coerceIn(0.6f, 1.5f),
            borderBrightness = o.optDouble("borderBrightness", fallback.borderBrightness.toDouble()).toFloat().coerceIn(0.4f, 1.6f)
        )
    }

    fun slotMapToJson(slots: Map<GlassSlot, LiquidGlassConfig>): JSONObject = JSONObject().apply {
        slots.forEach { (slot, cfg) -> put(slot.name, configToJson(cfg)) }
    }

    fun slotMapFromJson(o: JSONObject, masterFallback: LiquidGlassConfig = LiquidGlassPresets.xosAdaptive): Map<GlassSlot, LiquidGlassConfig> {
        val out = linkedMapOf<GlassSlot, LiquidGlassConfig>()
        GlassSlot.entries.forEach { slot ->
            val sub = o.optJSONObject(slot.name)
            val def = slot.defaultConfig(masterFallback)
            out[slot] = if (sub != null) configFromJson(sub, def) else def
        }
        return out
    }

    fun exportLookJson(
        slots: Map<GlassSlot, LiquidGlassConfig>,
        presetIndex: Int,
        perfProfile: Int,
        thinWhiteRim: Boolean,
        reduceTransparency: Boolean,
        increaseContrast: Boolean
    ): String = JSONObject().apply {
        put("schema", "xos_liquid_glass_v2")
        put("presetIndex", presetIndex)
        put("perfProfile", perfProfile)
        put("thinWhiteRim", thinWhiteRim)
        put("reduceTransparency", reduceTransparency)
        put("increaseContrast", increaseContrast)
        put("slots", slotMapToJson(slots))
    }.toString(2)

    fun parseLookJson(rawJson: String): GlassLookSnapshot? = runCatching {
        val cleaned = rawJson.trim()
        val obj = JSONObject(cleaned)
        val slotsObj = obj.optJSONObject("slots")
        val slots = if (slotsObj != null) {
            slotMapFromJson(slotsObj)
        } else {
            // Allow importing a single-config JSON directly into all slots (keeping DynamicBar solid black unless explicitly named)
            val single = configFromJson(obj)
            GlassSlot.entries.associateWith { slot ->
                if (slot == GlassSlot.DynamicBar) slot.defaultConfig(single) else single
            }
        }
        val cardCfg = slots[GlassSlot.Card] ?: LiquidGlassPresets.xosAdaptive
        GlassLookSnapshot(
            slots = slots,
            activeConfig = cardCfg,
            presetIndex = obj.optInt("presetIndex", LiquidGlassPresets.DEFAULT_PRESET_INDEX)
                .coerceIn(0, LiquidGlassPresets.all.lastIndex),
            perfProfile = obj.optInt("perfProfile", 3).coerceIn(0, 3),
            thinWhiteRim = obj.optBoolean("thinWhiteRim", true),
            reduceTransparency = obj.optBoolean("reduceTransparency", false),
            increaseContrast = obj.optBoolean("increaseContrast", false),
            label = "Imported Look"
        )
    }.getOrNull()

    fun exportLookCode(snapshot: GlassLookSnapshot): String {
        val compact = JSONObject().apply {
            put("v", 2)
            put("p", snapshot.presetIndex)
            put("r", snapshot.thinWhiteRim)
            put("rt", snapshot.reduceTransparency)
            put("ic", snapshot.increaseContrast)
            put("s", slotMapToJson(snapshot.slots))
        }.toString()
        val b64 = Base64.encodeToString(compact.toByteArray(Charsets.UTF_8), Base64.NO_WRAP or Base64.URL_SAFE)
        return "XOSLG2:$b64"
    }

    fun parseLookCode(codeOrJson: String): GlassLookSnapshot? {
        val trimmed = codeOrJson.trim()
        if (trimmed.startsWith("{")) return parseLookJson(trimmed)
        if (!trimmed.startsWith("XOSLG2:")) return null
        return runCatching {
            val payload = trimmed.removePrefix("XOSLG2:")
            val json = String(Base64.decode(payload, Base64.URL_SAFE or Base64.NO_WRAP), Charsets.UTF_8)
            val obj = JSONObject(json)
            val slotsObj = obj.optJSONObject("s") ?: return null
            val slots = slotMapFromJson(slotsObj)
            GlassLookSnapshot(
                slots = slots,
                activeConfig = slots[GlassSlot.Card] ?: LiquidGlassPresets.xosAdaptive,
                presetIndex = obj.optInt("p", LiquidGlassPresets.DEFAULT_PRESET_INDEX)
                    .coerceIn(0, LiquidGlassPresets.all.lastIndex),
                perfProfile = 3,
                thinWhiteRim = obj.optBoolean("r", true),
                reduceTransparency = obj.optBoolean("rt", false),
                increaseContrast = obj.optBoolean("ic", false),
                label = "Code Import"
            )
        }.getOrNull()
    }

    fun customPresetsToJson(list: List<CustomGlassPreset>): String = JSONArray().apply {
        list.forEach { preset ->
            put(
                JSONObject().apply {
                    put("id", preset.id)
                    put("name", preset.name)
                    put("createdAtMs", preset.createdAtMs)
                    put("config", configToJson(preset.config))
                }
            )
        }
    }.toString()

    fun customPresetsFromJson(raw: String?): List<CustomGlassPreset> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val name = obj.optString("name", "Custom Preset").takeIf { it.isNotBlank() } ?: "Custom Preset"
                val cfgObj = obj.optJSONObject("config") ?: return@mapNotNull null
                CustomGlassPreset(
                    id = obj.optString("id", UUID.randomUUID().toString()),
                    name = name,
                    config = configFromJson(cfgObj),
                    createdAtMs = obj.optLong("createdAtMs", System.currentTimeMillis())
                )
            }
        }.getOrDefault(emptyList())
    }
}

object LiquidGlassSmartHelpers {

    private fun linearizeChannel(c: Float): Float {
        val v = c.coerceIn(0f, 1f)
        return if (v <= 0.03928f) v / 12.92f else ((v + 0.055f) / 1.055f).pow(2.4f)
    }

    fun relativeLuminance(color: Color): Float =
        0.2126f * linearizeChannel(color.red) +
            0.7152f * linearizeChannel(color.green) +
            0.0722f * linearizeChannel(color.blue)

    fun wcagContrastRatio(lumA: Float, lumB: Float): Float {
        val lighter = max(lumA, lumB)
        val darker = min(lumA, lumB)
        return ((lighter + 0.05f) / (darker + 0.05f)).coerceAtLeast(1f)
    }

    fun estimateGlassSurfaceLuminance(config: LiquidGlassConfig, backdropLuminance: Float): Float {
        val tAlpha = (config.tint.alpha * config.opacity).coerceIn(0f, 1f)
        val tintLum = relativeLuminance(config.tint)
        val veilAdjust = if (config.dark) -0.14f else 0.04f
        return ((backdropLuminance * (1f - tAlpha) + tintLum * tAlpha) + veilAdjust).coerceIn(0f, 1f)
    }

    fun evaluateContrast(
        slot: GlassSlot,
        config: LiquidGlassConfig,
        backdropLuminance: Float
    ): GlassContrastReport {
        val effLum = if (slot == GlassSlot.DynamicBar && config.tint == Color.Black) {
            0.02f
        } else {
            estimateGlassSurfaceLuminance(config, backdropLuminance)
        }
        val whiteContrast = wcagContrastRatio(1f, effLum)
        val darkInk = Color(0xFF0A0D14)
        val darkContrast = wcagContrastRatio(relativeLuminance(darkInk), effLum)
        val bestInk = if (whiteContrast >= darkContrast) Color.White else darkInk
        val bestRatio = max(whiteContrast, darkContrast)
        return GlassContrastReport(
            slot = slot,
            backdropLuminance = backdropLuminance,
            surfaceLuminance = effLum,
            bestInk = bestInk,
            contrastRatio = bestRatio,
            passesAa = bestRatio >= 4.5f
        )
    }

    fun autoFixForContrast(config: LiquidGlassConfig, backdropLuminance: Float): LiquidGlassConfig {
        val preferDarkSurface = backdropLuminance < 0.60f
        var candidate = if (preferDarkSurface) {
            config.copy(
                tint = Color(0xFF0E1525).copy(alpha = max(config.tint.alpha, 0.56f)),
                dark = true,
                rimAlpha = max(config.rimAlpha, 0.72f),
                contrast = max(config.contrast, 1.08f)
            )
        } else {
            config.copy(
                tint = Color(0xFFF8FAFC).copy(alpha = max(config.tint.alpha, 0.68f)),
                dark = false,
                rimAlpha = max(config.rimAlpha, 0.72f),
                contrast = max(config.contrast, 1.06f)
            )
        }
        var step = 0
        while (step < 8 && !evaluateContrast(GlassSlot.Card, candidate, backdropLuminance).passesAa) {
            val nextAlpha = (candidate.tint.alpha + 0.07f).coerceAtMost(0.92f)
            candidate = candidate.copy(tint = candidate.tint.copy(alpha = nextAlpha), opacity = 1f)
            step++
        }
        return candidate
    }

    /**
     * Match Wallpaper: samples bitmap palette & luminance to produce harmonious glass tint, saturation & adaptive settings.
     */
    fun deriveFromWallpaper(bitmap: Bitmap?, base: LiquidGlassConfig): LiquidGlassConfig {
        if (bitmap == null || bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) {
            return base
        }
        var rSum = 0L
        var gSum = 0L
        var bSum = 0L
        var lumSum = 0.0
        var count = 0
        val grid = 12
        for (gy in 0 until grid) {
            val y = ((gy + 0.5f) * bitmap.height / grid).toInt().coerceIn(0, bitmap.height - 1)
            for (gx in 0 until grid) {
                val x = ((gx + 0.5f) * bitmap.width / grid).toInt().coerceIn(0, bitmap.width - 1)
                val px = bitmap.getPixel(x, y)
                val r = (px ushr 16) and 255
                val g = (px ushr 8) and 255
                val b = px and 255
                rSum += r
                gSum += g
                bSum += b
                lumSum += (0.2126 * r + 0.7152 * g + 0.0722 * b) / 255.0
                count++
            }
        }
        val n = max(1, count)
        val avgR = (rSum / n).toInt().coerceIn(0, 255)
        val avgG = (gSum / n).toInt().coerceIn(0, 255)
        val avgB = (bSum / n).toInt().coerceIn(0, 255)
        val avgLum = (lumSum / n).toFloat().coerceIn(0f, 1f)
        val hsv = FloatArray(3)
        android.graphics.Color.RGBToHSV(avgR, avgG, avgB, hsv)
        val tintedColor = Color.hsv(
            hue = hsv[0],
            saturation = (hsv[1] * 0.45f).coerceIn(0.06f, 0.42f),
            value = if (avgLum > 0.58f) 0.96f else 0.24f
        )
        val useDark = avgLum < 0.36f
        return base.copy(
            tint = tintedColor.copy(alpha = if (useDark) 0.26f else 0.14f),
            borderTint = Color.hsv(hsv[0], (hsv[1] * 0.25f).coerceIn(0f, 0.28f), 1f),
            saturation = if (hsv[1] < 0.25f) 1.42f else 1.26f,
            adaptive = true,
            dark = useDark,
            rimAlpha = if (avgLum > 0.65f) 0.88f else 0.80f,
            blurDp = if (avgLum > 0.65f) 10f else 5.5f
        )
    }

    /**
     * Deterministic Jarvis Look prompt-to-config parser (instant offline fallback + JSON sanitizer).
     */
    fun parsePromptToConfig(prompt: String, base: LiquidGlassConfig): LiquidGlassConfig {
        val lower = prompt.lowercase()
        var out = base
        if ("frost" in lower || "blur" in lower || "milky" in lower) {
            out = out.copy(blurDp = 22f, strengthDp = 12f, tint = out.tint.copy(alpha = 0.24f))
        }
        if ("clear" in lower || "crystal" in lower || "water" in lower || "liquid" in lower) {
            out = out.copy(blurDp = 3.5f, strengthDp = 34f, bevelDp = 24f, chroma = 0.24f, specAlpha = 0.54f, fluid = 0.06f)
        }
        if ("lens" in lower || "prism" in lower || "rainbow" in lower || "chromatic" in lower) {
            out = out.copy(chroma = 0.32f, strengthDp = 38f, bevelDp = 26f)
        }
        if ("dark" in lower || "night" in lower || "obsidian" in lower || "stealth" in lower || "midnight" in lower) {
            out = out.copy(dark = true, tint = Color(0xFF0E1422).copy(alpha = 0.48f), shadowAlpha = 0.26f)
        } else if ("light" in lower || "white" in lower || "snow" in lower || "milk" in lower) {
            out = out.copy(dark = false, tint = Color.White.copy(alpha = 0.34f))
        }
        when {
            "cyan" in lower || "ice" in lower || "arc" in lower || "jarvis" in lower || "stark" in lower ->
                out = out.copy(tint = Color(0xFF38BDF8).copy(alpha = 0.18f), borderTint = Color(0xFF7DD3FC), rimAlpha = 0.92f)
            "blue" in lower || "cobalt" in lower || "ocean" in lower ->
                out = out.copy(tint = Color(0xFF2563EB).copy(alpha = 0.22f), borderTint = Color(0xFF93C5FD))
            "purple" in lower || "violet" in lower || "neon" in lower ->
                out = out.copy(tint = Color(0xFF7C3AED).copy(alpha = 0.22f), borderTint = Color(0xFFDDD6FE))
            "emerald" in lower || "green" in lower || "mint" in lower ->
                out = out.copy(tint = Color(0xFF10B981).copy(alpha = 0.20f), borderTint = Color(0xFFA7F3D0))
            "gold" in lower || "amber" in lower || "warm" in lower || "sunset" in lower ->
                out = out.copy(tint = Color(0xFFF59E0B).copy(alpha = 0.20f), borderTint = Color(0xFFFDE68A), lightAngleDeg = 45f)
            "rose" in lower || "pink" in lower || "sakura" in lower || "red" in lower ->
                out = out.copy(tint = Color(0xFFF43F5E).copy(alpha = 0.20f), borderTint = Color(0xFFFECDD3))
        }
        if ("sharp" in lower || "square" in lower) {
            out = out.copy(cornerRadiusDp = 12f)
        } else if ("pill" in lower || "round" in lower || "bubble" in lower) {
            out = out.copy(cornerRadiusDp = 34f)
        }
        if ("minimal" in lower || "subtle" in lower || "flat" in lower) {
            out = out.copy(rimAlpha = 0.42f, specAlpha = 0.16f, fluid = 0f, shadowDp = 4f)
        } else if ("glossy" in lower || "shiny" in lower || "bright" in lower) {
            out = out.copy(rimAlpha = 0.98f, specAlpha = 0.68f, intensity = 1.35f)
        }
        return out
    }

    fun tryParseJsonFromAi(rawText: String, fallback: LiquidGlassConfig): LiquidGlassConfig? = runCatching {
        val start = rawText.indexOf('{')
        val end = rawText.lastIndexOf('}')
        if (start < 0 || end <= start) return@runCatching null
        val obj = JSONObject(rawText.substring(start, end + 1))
        val tintHex = obj.optString("tintHex", "")
        val parsedTint = if (tintHex.startsWith("#")) {
            runCatching { Color(android.graphics.Color.parseColor(tintHex)) }.getOrNull()
        } else null
        val base = LiquidGlassCodec.configFromJson(obj, fallback)
        if (parsedTint != null) {
            val a = obj.optDouble("tintAlpha", base.tint.alpha.toDouble()).toFloat().coerceIn(0f, 0.92f)
            base.copy(tint = parsedTint.copy(alpha = a))
        } else {
            base
        }
    }.getOrNull()

    suspend fun syncToDataStore(
        context: Context,
        slots: Map<GlassSlot, LiquidGlassConfig>,
        presetIndex: Int,
        perfProfile: Int,
        thinWhiteRim: Boolean,
        reduceTransparency: Boolean,
        increaseContrast: Boolean,
        appearanceMode: Int,
        scheduleEnabled: Boolean,
        dayStartHour: Int,
        nightStartHour: Int,
        lightLook: Map<GlassSlot, LiquidGlassConfig>,
        darkLook: Map<GlassSlot, LiquidGlassConfig>,
        customPresets: List<CustomGlassPreset>
    ) {
        runCatching {
            context.liquidGlassDataStore.edit { prefs ->
                prefs[GlassDataStoreKeys.LOOK_JSON] = LiquidGlassCodec.slotMapToJson(slots).toString()
                prefs[GlassDataStoreKeys.LIGHT_LOOK_JSON] = LiquidGlassCodec.slotMapToJson(lightLook).toString()
                prefs[GlassDataStoreKeys.DARK_LOOK_JSON] = LiquidGlassCodec.slotMapToJson(darkLook).toString()
                prefs[GlassDataStoreKeys.CUSTOM_PRESETS_JSON] = LiquidGlassCodec.customPresetsToJson(customPresets)
                prefs[GlassDataStoreKeys.PRESET_INDEX] = presetIndex
                prefs[GlassDataStoreKeys.PERF_PROFILE] = perfProfile
                prefs[GlassDataStoreKeys.THIN_WHITE_RIM] = thinWhiteRim
                prefs[GlassDataStoreKeys.REDUCE_TRANSPARENCY] = reduceTransparency
                prefs[GlassDataStoreKeys.INCREASE_CONTRAST] = increaseContrast
                prefs[GlassDataStoreKeys.APPEARANCE_MODE] = appearanceMode
                prefs[GlassDataStoreKeys.SCHEDULE_ENABLED] = scheduleEnabled
                prefs[GlassDataStoreKeys.DAY_START_HOUR] = dayStartHour
                prefs[GlassDataStoreKeys.NIGHT_START_HOUR] = nightStartHour
            }
        }
    }

    suspend fun readFromDataStore(context: Context): Preferences? = runCatching {
        context.liquidGlassDataStore.data.first()
    }.getOrNull()
}
