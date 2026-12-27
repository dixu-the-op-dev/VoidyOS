package com.xos20.launcher.liquidglass

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class ImageGlassAnalysisResult(
    val config: LiquidGlassConfig,
    val confidenceScore: Float,
    val detectedMode: String,
    val summary: String,
    val extractedPaletteHex: String,
    val usedCloudVision: Boolean
)

/**
 * AI Image -> Liquid Glass Replicator.
 * Extracts optical glass DNA (frost lift, blur smoothness, specular rim highlights, tint temperature,
 * refraction depth, dark vs airy light glass mode) from any uploaded screenshot:
 * 1) Deterministic on-device optical sampling (always succeeds offline, zero API key required).
 * 2) Optional Gemini Vision multimodal refinement when Gemini API key is configured in Jarvis Settings.
 */
object ImageToLiquidGlassEngine {

    /**
     * Pure deterministic optical analyzer that examines reference screenshots (such as frosted iOS/XOS
     * docks, folders, and search pills) and maps them to an accurate [LiquidGlassConfig].
     */
    fun replicateFromBitmap(
        bitmap: Bitmap?,
        base: LiquidGlassConfig = LiquidGlassPresets.iosOriginal
    ): ImageGlassAnalysisResult {
        if (bitmap == null || bitmap.isRecycled || bitmap.width <= 0 || bitmap.height <= 0) {
            return ImageGlassAnalysisResult(
                config = base,
                confidenceScore = 0.5f,
                detectedMode = "Default Frosted Glass",
                summary = "Fallback optical profile applied.",
                extractedPaletteHex = "#FFFFFF",
                usedCloudVision = false
            )
        }

        val w = 72
        val h = 128
        val scaled = if (bitmap.width == w && bitmap.height == h) bitmap else Bitmap.createScaledBitmap(bitmap, w, h, true)
        val pixels = IntArray(w * h)
        scaled.getPixels(pixels, 0, w, 0, 0, w, h)
        if (scaled !== bitmap && !scaled.isRecycled) scaled.recycle()

        // Measure local brightness, saturation, edge gradient (rim peaks), and low-variance frost zones
        // Focus especially on center/lower bands (search pill, folders, dock zone) as well as full screen
        var lumSum = 0.0
        var satSum = 0.0
        var frostLiftWeight = 0.0
        var frostR = 0.0
        var frostG = 0.0
        var frostB = 0.0
        var frostSamples = 0
        var darkFrostSamples = 0
        var edgeHighlights = 0
        var lowVarSmoothCells = 0
        var totalCells = 0

        val lums = FloatArray(w * h)
        val sats = FloatArray(w * h)
        val hsv = FloatArray(3)

        for (i in pixels.indices) {
            val px = pixels[i]
            val r = (px ushr 16) and 255
            val g = (px ushr 8) and 255
            val b = px and 255
            val lum = (0.2126f * r + 0.7152f * g + 0.0722f * b) / 255f
            android.graphics.Color.RGBToHSV(r, g, b, hsv)
            lums[i] = lum
            sats[i] = hsv[1]
            lumSum += lum
            satSum += hsv[1]
        }

        // Scan 4x4 patches across image for frosted smoothness & edge specular rims
        for (y in 2 until h - 2 step 2) {
            val inUiZone = y > (h * 0.36f) // search bar / folder / dock region
            for (x in 2 until w - 2 step 2) {
                var pMean = 0f
                var pSat = 0f
                var pR = 0f
                var pG = 0f
                var pB = 0f
                for (dy in -1..1) {
                    for (dx in -1..1) {
                        val idx = (y + dy) * w + (x + dx)
                        val px = pixels[idx]
                        pMean += lums[idx]
                        pSat += sats[idx]
                        pR += (px ushr 16) and 255
                        pG += (px ushr 8) and 255
                        pB += px and 255
                    }
                }
                pMean /= 9f
                pSat /= 9f
                pR /= 9f
                pG /= 9f
                pB /= 9f

                var variance = 0f
                for (dy in -1..1) {
                    for (dx in -1..1) {
                        val d = lums[(y + dy) * w + (x + dx)] - pMean
                        variance += d * d
                    }
                }
                variance /= 9f
                totalCells++

                val weight = if (inUiZone) 1.6f else 1.0f
                // Smooth frosted areas have low local variance (< 0.0045)
                if (variance < 0.0045f) {
                    lowVarSmoothCells++
                    if (pMean > 0.56f && pSat < 0.42f) {
                        // Bright airy milky frost (like iOS Search Pill / Frosted Dock / Folder highlights)
                        frostSamples++
                        frostLiftWeight += weight
                        frostR += pR * weight
                        frostG += pG * weight
                        frostB += pB * weight
                    } else if (pMean < 0.30f && pSat < 0.48f) {
                        darkFrostSamples++
                    }
                }

                // Bright white specular rim gradient peaks
                val gx = abs(lums[y * w + (x + 1)] - lums[y * w + (x - 1)])
                val gy = abs(lums[(y + 1) * w + x] - lums[(y - 1) * w + x])
                val grad = sqrt(gx * gx + gy * gy)
                if (grad > 0.14f && lums[y * w + x] > 0.62f) {
                    edgeHighlights++
                }
            }
        }

        val totalPx = pixels.size.coerceAtLeast(1)
        val avgLum = (lumSum / totalPx).toFloat().coerceIn(0f, 1f)
        val avgSat = (satSum / totalPx).toFloat().coerceIn(0f, 1f)
        val smoothRatio = lowVarSmoothCells.toFloat() / max(1, totalCells)
        val brightFrostRatio = frostSamples.toFloat() / max(1, totalCells)
        val darkFrostRatio = darkFrostSamples.toFloat() / max(1, totalCells)
        val edgeRatio = edgeHighlights.toFloat() / max(1, totalCells)

        val isDarkGlass = (darkFrostRatio > brightFrostRatio * 1.35f && avgLum < 0.34f) ||
            (avgLum < 0.22f && brightFrostRatio < 0.12f)
        val avgFrostTintColor = if (frostLiftWeight > 0.5) {
            val rr = (frostR / frostLiftWeight).roundToInt().coerceIn(0, 255)
            val gg = (frostG / frostLiftWeight).roundToInt().coerceIn(0, 255)
            val bb = (frostB / frostLiftWeight).roundToInt().coerceIn(0, 255)
            // Pull tint toward luminous clean neutral white so glass never looks muddy
            val cleanR = ((rr * 0.25f) + (255 * 0.75f)).roundToInt().coerceIn(200, 255)
            val cleanG = ((gg * 0.25f) + (255 * 0.75f)).roundToInt().coerceIn(200, 255)
            val cleanB = ((bb * 0.25f) + (255 * 0.75f)).roundToInt().coerceIn(200, 255)
            Color(cleanR, cleanG, cleanB)
        } else if (isDarkGlass) {
            Color(0xFF141B29)
        } else {
            Color.White
        }

        val blurDp = (9.5f + smoothRatio * 17.5f + brightFrostRatio * 8f).coerceIn(8f, 24f)
        val tintAlpha = if (isDarkGlass) {
            (0.28f + darkFrostRatio * 0.45f).coerceIn(0.24f, 0.56f)
        } else {
            (0.115f + brightFrostRatio * 0.48f).coerceIn(0.12f, 0.34f)
        }
        val rimAlpha = (0.58f + edgeRatio * 2.2f + brightFrostRatio * 0.22f).coerceIn(0.60f, 0.94f)
        val specAlpha = (0.18f + edgeRatio * 1.4f + brightFrostRatio * 0.14f).coerceIn(0.18f, 0.48f)
        val saturation = (1.14f + avgSat * 0.32f).coerceIn(1.12f, 1.44f)
        val strengthDp = (13f + (1f - smoothRatio) * 10f).coerceIn(10f, 24f)
        val bevelDp = (13f + edgeRatio * 28f).coerceIn(12f, 22f)
        val chroma = (0.025f + avgSat * 0.045f).coerceIn(0.02f, 0.08f)
        val brightness = if (isDarkGlass) 0.96f else (1.03f + brightFrostRatio * 0.14f).coerceIn(1.0f, 1.16f)

        val generated = base.copy(
            blurDp = blurDp,
            bevelDp = bevelDp,
            strengthDp = strengthDp,
            chroma = chroma,
            saturation = saturation,
            tint = avgFrostTintColor.copy(alpha = tintAlpha),
            rimAlpha = rimAlpha,
            rimDp = if (rimAlpha > 0.72f) 0.95f else 0.85f,
            specAlpha = specAlpha,
            innerShadow = if (isDarkGlass) 0.04f else 0.012f,
            shadowDp = 9f,
            shadowAlpha = if (isDarkGlass) 0.22f else 0.11f,
            fluid = 0.015f,
            opacity = 1.0f,
            contrast = 1.03f,
            bottomShade = if (isDarkGlass) 0.04f else 0.012f,
            adaptive = true,
            dark = isDarkGlass,
            intensity = 1.05f,
            borderTint = Color.White,
            brightness = brightness,
            borderBrightness = 1.08f
        )

        val hex = String.format("#%06X", 0xFFFFFF and avgFrostTintColor.toArgb())
        val modeLabel = when {
            isDarkGlass -> "Smoked Obsidian Glass"
            blurDp >= 15.5f -> "Luminous Frosted Crystal"
            else -> "Airy Clear Liquid Glass"
        }
        val summary = "Blur ${blurDp.roundToInt()}dp • Frost ${(tintAlpha * 100).roundToInt()}% • Rim ${(rimAlpha * 100).roundToInt()}% • Sat ${String.format(java.util.Locale.US, "%.2f", saturation)}"
        return ImageGlassAnalysisResult(
            config = generated,
            confidenceScore = (0.82f + min(0.16f, brightFrostRatio + edgeRatio)).coerceIn(0.75f, 0.98f),
            detectedMode = modeLabel,
            summary = summary,
            extractedPaletteHex = hex,
            usedCloudVision = false
        )
    }

    /**
     * Runs deterministic optical extraction first, and if user configured a Gemini API key in Jarvis Settings,
     * enhances the optical parameters with multimodal Gemini Vision analysis of the uploaded image.
     */
    suspend fun replicateWithAiOrBitmap(
        context: Context,
        bitmap: Bitmap?,
        base: LiquidGlassConfig = LiquidGlassPresets.iosOriginal
    ): ImageGlassAnalysisResult = withContext(Dispatchers.IO) {
        val localResult = replicateFromBitmap(bitmap, base)
        if (bitmap == null || bitmap.isRecycled) return@withContext localResult

        val thumb = downscaleForVision(bitmap, 512)
        val prompt = """
            Analyze the translucent Liquid Glass UI panels (dock, folders, search bar, cards) in this reference screenshot.
            Output ONLY a single compact JSON object matching these exact keys so an Android Liquid Glass shader reproduces it accurately:
            {"blurDp":4..28,"bevelDp":8..26,"strengthDp":8..28,"chroma":0.01..0.14,"saturation":1.0..1.45,"tintHex":"#RRGGBB","tintAlpha":0.06..0.68,"rimAlpha":0.40..0.98,"rimDp":0.6..1.5,"specAlpha":0.12..0.60,"brightness":0.88..1.20,"dark":false}
        """.trimIndent()

        val aiParsed = try {
            val primary = Firebase.ai.generativeModel(
                modelName = "gemini-4-hydrogen",
                generationConfig = generationConfig {
                    thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
                    responseMimeType = "application/json"
                }
            )
            val fallback = Firebase.ai.generativeModel(
                modelName = "gemini-3.5-flash-lite",
                generationConfig = generationConfig {
                    thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                    responseMimeType = "application/json"
                }
            )
            val inputContent = content {
                image(thumb)
                text(prompt)
            }
            val respText = try {
                withTimeout(15_000L) { primary.generateContent(inputContent).text.orEmpty() }
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                withTimeout(15_000L) { fallback.generateContent(inputContent).text.orEmpty() }
            }
            LiquidGlassSmartHelpers.tryParseJsonFromAi(respText, localResult.config)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            null
        } finally {
            if (thumb !== bitmap && !thumb.isRecycled) thumb.recycle()
        }

        if (aiParsed != null) {
            val blended = localResult.config.copy(
                blurDp = ((aiParsed.blurDp * 0.65f) + (localResult.config.blurDp * 0.35f)).coerceIn(2f, 32f),
                bevelDp = aiParsed.bevelDp.coerceIn(6f, 28f),
                strengthDp = aiParsed.strengthDp.coerceIn(6f, 32f),
                chroma = aiParsed.chroma.coerceIn(0f, 0.25f),
                saturation = aiParsed.saturation.coerceIn(0.95f, 1.55f),
                tint = aiParsed.tint,
                rimAlpha = aiParsed.rimAlpha.coerceIn(0.35f, 0.98f),
                rimDp = aiParsed.rimDp.coerceIn(0.55f, 1.8f),
                specAlpha = aiParsed.specAlpha.coerceIn(0.10f, 0.65f),
                brightness = aiParsed.brightness.coerceIn(0.85f, 1.25f),
                dark = aiParsed.dark
            )
            localResult.copy(
                config = blended,
                confidenceScore = 0.96f,
                detectedMode = if (blended.dark) "AI Vision Smoked Glass" else "AI Vision Frosted Glass",
                summary = "AI Vision + Optical Match • Blur ${blended.blurDp.roundToInt()}dp • Rim ${(blended.rimAlpha * 100).roundToInt()}%",
                usedCloudVision = true
            )
        } else {
            localResult
        }
    }

    private fun downscaleForVision(src: Bitmap, maxDim: Int): Bitmap {
        val m = max(src.width, src.height)
        if (m <= maxDim) return src
        val ratio = maxDim.toFloat() / m.toFloat()
        return Bitmap.createScaledBitmap(
            src,
            (src.width * ratio).roundToInt().coerceAtLeast(1),
            (src.height * ratio).roundToInt().coerceAtLeast(1),
            true
        )
    }
}
