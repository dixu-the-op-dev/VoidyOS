package com.xos20.launcher.jarvis

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import com.xos20.launcher.Sys
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

object JarvisInfoTools {
    private val http = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    suspend fun webSearch(query: String): JarvisToolExecution = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isEmpty()) return@withContext JarvisToolExecution("web_search", "Empty query", "Provide a search query.", false)
        val encoded = URLEncoder.encode(q, "UTF-8")

        // 1. DuckDuckGo Instant Answer JSON
        val ddgSummary = runCatching {
            val req = Request.Builder()
                .url("https://api.duckduckgo.com/?q=$encoded&format=json&no_html=1&skip_disambig=1")
                .header("User-Agent", "XOS20Jarvis/2.0")
                .get()
                .build()
            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use ""
                val obj = JSONObject(res.body?.string().orEmpty())
                val abstractTxt = obj.optString("AbstractText").trim()
                val answer = obj.optString("Answer").trim()
                val url = obj.optString("AbstractURL").trim()
                val topics = obj.optJSONArray("RelatedTopics")
                val firstTopic = if (topics != null && topics.length() > 0) {
                    topics.optJSONObject(0)?.optString("Text").orEmpty().trim()
                } else ""
                listOf(answer, abstractTxt, firstTopic, url).filter { it.isNotBlank() }.joinToString("\n")
            }
        }.getOrDefault("")

        if (ddgSummary.isNotBlank()) {
            return@withContext JarvisToolExecution("web_search", "Searched: $q", ddgSummary.take(900), true)
        }

        // 2. Wikipedia OpenSearch + Summary fallback
        val wikiSummary = runCatching {
            val searchReq = Request.Builder()
                .url("https://en.wikipedia.org/w/api.php?action=opensearch&search=$encoded&limit=3&format=json")
                .header("User-Agent", "XOS20Jarvis/2.0")
                .get()
                .build()
            val arr = http.newCall(searchReq).execute().use { res ->
                if (!res.isSuccessful) null else JSONArray(res.body?.string().orEmpty())
            }
            val titles = arr?.optJSONArray(1)
            val topTitle = titles?.optString(0)?.takeIf { it.isNotBlank() } ?: return@runCatching ""
            val titleEnc = URLEncoder.encode(topTitle.replace(" ", "_"), "UTF-8")
            val sumReq = Request.Builder()
                .url("https://en.wikipedia.org/api/rest_v1/page/summary/$titleEnc")
                .header("User-Agent", "XOS20Jarvis/2.0")
                .get()
                .build()
            http.newCall(sumReq).execute().use { sRes ->
                if (!sRes.isSuccessful) "" else {
                    val sObj = JSONObject(sRes.body?.string().orEmpty())
                    val extract = sObj.optString("extract").trim()
                    if (extract.isNotBlank()) "${sObj.optString("title")}: $extract" else ""
                }
            }
        }.getOrDefault("")

        if (wikiSummary.isNotBlank()) {
            JarvisToolExecution("web_search", "Wikipedia: $q", wikiSummary.take(900), true)
        } else {
            JarvisToolExecution("web_search", "No live snippets", "Search returned no summary for '$q'. Try fetch_url or open_url.", false)
        }
    }

    suspend fun getWeather(city: String): JarvisToolExecution = withContext(Dispatchers.IO) {
        val cleanCity = city.trim().ifBlank { "London" }
        runCatching {
            val targetCity = if (cleanCity.equals("auto", true)) "New York" else cleanCity
            val enc = URLEncoder.encode(targetCity, "UTF-8")
            val geoReq = Request.Builder()
                .url("https://geocoding-api.open-meteo.com/v1/search?name=$enc&count=1&language=en&format=json")
                .get()
                .build()
            val geoObj = http.newCall(geoReq).execute().use { res ->
                if (!res.isSuccessful) error("Geocoding HTTP ${res.code}")
                JSONObject(res.body?.string().orEmpty())
            }
            val first = geoObj.optJSONArray("results")?.optJSONObject(0)
                ?: return@withContext JarvisToolExecution("get_weather", "City not found", "Could not locate '$targetCity'.", false)
            val lat = first.getDouble("latitude")
            val lon = first.getDouble("longitude")
            val placeName = "${first.optString("name")}, ${first.optString("country")}".trim(',', ' ')

            val meteoReq = Request.Builder()
                .url("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon&current=temperature_2m,relative_humidity_2m,apparent_temperature,wind_speed_10m,weather_code&daily=temperature_2m_max,temperature_2m_min&timezone=auto")
                .get()
                .build()
            val meteo = http.newCall(meteoReq).execute().use { res ->
                if (!res.isSuccessful) error("Open-Meteo HTTP ${res.code}")
                JSONObject(res.body?.string().orEmpty())
            }
            val cur = meteo.getJSONObject("current")
            val tempC = cur.optDouble("temperature_2m")
            val feelsC = cur.optDouble("apparent_temperature")
            val hum = cur.optInt("relative_humidity_2m")
            val wind = cur.optDouble("wind_speed_10m")
            val code = cur.optInt("weather_code", 0)
            val desc = wmoCodeDescription(code)
            val daily = meteo.optJSONObject("daily")
            val hi = daily?.optJSONArray("temperature_2m_max")?.optDouble(0)
            val lo = daily?.optJSONArray("temperature_2m_min")?.optDouble(0)
            val range = if (hi != null && lo != null && !hi.isNaN() && !lo.isNaN()) {
                " • H:${"%.0f".format(hi)}° L:${"%.0f".format(lo)}°"
            } else ""
            JarvisToolExecution(
                tool = "get_weather",
                summary = "$placeName: ${"%.1f".format(tempC)}°C $desc",
                details = "Location: $placeName\nCondition: $desc\nTemp: ${"%.1f".format(tempC)}°C (feels ${"%.1f".format(feelsC)}°C)$range\nHumidity: $hum% • Wind: ${"%.1f".format(wind)} km/h",
                success = true
            )
        }.getOrElse { err ->
            JarvisToolExecution("get_weather", "Weather lookup failed", err.localizedMessage ?: "Network unavailable", false)
        }
    }

    suspend fun fetchUrl(url: String): JarvisToolExecution = withContext(Dispatchers.IO) {
        val clean = url.trim()
        val normalized = if (clean.startsWith("http://", true) || clean.startsWith("https://", true)) clean else "https://$clean"
        runCatching {
            val req = Request.Builder().url(normalized).header("User-Agent", "XOS20Jarvis/2.0").get().build()
            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) {
                    return@withContext JarvisToolExecution("fetch_url", "HTTP ${res.code}", "Failed to fetch $normalized", false)
                }
                val raw = res.body?.string().orEmpty()
                val text = raw
                    .replace(Regex("<script[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), " ")
                    .replace(Regex("<style[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), " ")
                    .replace(Regex("<[^>]+>"), " ")
                    .replace(Regex("\\s+"), " ")
                    .trim()
                    .take(1500)
                JarvisToolExecution("fetch_url", "Fetched ${normalized.take(40)}", text.ifBlank { "(Empty page text)" }, true)
            }
        }.getOrElse { err ->
            JarvisToolExecution("fetch_url", "Fetch failed", err.localizedMessage ?: "Connection failed", false)
        }
    }

    suspend fun defineWord(word: String): JarvisToolExecution = withContext(Dispatchers.IO) {
        val clean = word.trim().lowercase(Locale.US)
        if (clean.isEmpty()) return@withContext JarvisToolExecution("define_word", "Missing word", "Specify a word to define.", false)
        runCatching {
            val enc = URLEncoder.encode(clean, "UTF-8")
            val req = Request.Builder().url("https://api.dictionaryapi.dev/api/v2/entries/en/$enc").get().build()
            http.newCall(req).execute().use { res ->
                if (!res.isSuccessful) {
                    return@withContext JarvisToolExecution("define_word", "Definition not found", "No entry found for '$clean'.", false)
                }
                val arr = JSONArray(res.body?.string().orEmpty())
                val first = arr.getJSONObject(0)
                val phonetic = first.optString("phonetic")
                val meanings = first.optJSONArray("meanings")
                val sb = StringBuilder()
                if (phonetic.isNotBlank()) sb.appendLine("$clean ($phonetic)")
                if (meanings != null) {
                    for (i in 0 until minOf(2, meanings.length())) {
                        val m = meanings.getJSONObject(i)
                        val pos = m.optString("partOfSpeech")
                        val def = m.optJSONArray("definitions")?.optJSONObject(0)?.optString("definition").orEmpty()
                        if (def.isNotBlank()) sb.appendLine("[$pos] $def")
                    }
                }
                JarvisToolExecution("define_word", "Defined '$clean'", sb.toString().trim(), true)
            }
        }.getOrElse { err ->
            JarvisToolExecution("define_word", "Dictionary error", err.localizedMessage ?: "Network unavailable", false)
        }
    }

    fun worldTime(zoneQuery: String): JarvisToolExecution {
        val q = zoneQuery.trim().ifBlank { ZoneId.systemDefault().id }
        val resolvedZone = ZoneId.getAvailableZoneIds().firstOrNull {
            it.equals(q, true) || it.substringAfterLast('/').replace('_', ' ').contains(q, true)
        }?.let { ZoneId.of(it) } ?: ZoneId.systemDefault()
        val now = ZonedDateTime.now(resolvedZone)
        val formatted = now.format(DateTimeFormatter.ofPattern("EEE, MMM d yyyy • HH:mm:ss z", Locale.US))
        return JarvisToolExecution("world_time", formatted, "Timezone: ${resolvedZone.id}", true)
    }

    fun deviceStatus(context: Context): JarvisToolExecution {
        val bmIntent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = bmIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = bmIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100)?.coerceAtLeast(1) ?: 100
        val pct = if (level >= 0) (level * 100) / scale else -1
        val status = bmIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        val tempC = (bmIntent?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0) ?: 0) / 10f

        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val mi = ActivityManager.MemoryInfo()
        runCatching { am?.getMemoryInfo(mi) }
        val availMb = mi.availMem / (1024L * 1024L)
        val totalMb = mi.totalMem / (1024L * 1024L)

        val stat = runCatching { StatFs(Environment.getDataDirectory().path) }.getOrNull()
        val freeGb = stat?.let { (it.availableBytes / (1024.0 * 1024.0 * 1024.0)) } ?: 0.0

        val wifiOn = Sys.wifi(context)
        val btOn = Sys.bt(context)
        val dndOn = Sys.dnd(context)

        val details = buildString {
            appendLine("Battery: ${if (pct >= 0) "$pct%" else "Unknown"} ${if (charging) "(Charging)" else "(Discharging)"} • ${"%.1f".format(tempC)}°C")
            appendLine("RAM Available: $availMb MB / $totalMb MB")
            appendLine("Internal Storage Free: ${"%.1f".format(freeGb)} GB")
            appendLine("Radios: Wi-Fi=${if (wifiOn) "ON" else "OFF"}, Bluetooth=${if (btOn) "ON" else "OFF"}, DND=${if (dndOn) "ON" else "OFF"}")
        }.trim()
        return JarvisToolExecution("device_status", "Battery ${if (pct >= 0) "$pct%" else "?"} • ${availMb}MB free RAM", details, true)
    }

    fun calculate(expression: String): JarvisToolExecution {
        return runCatching {
            val value = MathParser(expression).parse()
            val formatted = if (abs(value - value.toLong().toDouble()) < 1e-9) {
                value.toLong().toString()
            } else {
                String.format(Locale.US, "%.6f", value).trimEnd('0').trimEnd('.')
            }
            JarvisToolExecution("calculate", "$expression = $formatted", "Evaluated result: $formatted", true)
        }.getOrElse { err ->
            JarvisToolExecution("calculate", "Invalid math expression", err.localizedMessage ?: "Syntax error", false)
        }
    }

    fun convertUnits(value: Double, fromUnit: String, toUnit: String): JarvisToolExecution {
        val f = fromUnit.trim().lowercase(Locale.US)
        val t = toUnit.trim().lowercase(Locale.US)
        // Temperature special cases
        val tempC = when (f) {
            "c", "celsius" -> value
            "f", "fahrenheit" -> (value - 32.0) * 5.0 / 9.0
            "k", "kelvin" -> value - 273.15
            else -> null
        }
        if (tempC != null) {
            val out = when (t) {
                "c", "celsius" -> tempC
                "f", "fahrenheit" -> tempC * 9.0 / 5.0 + 32.0
                "k", "kelvin" -> tempC + 273.15
                else -> return JarvisToolExecution("convert_units", "Incompatible temperature unit '$toUnit'", "", false)
            }
            val res = String.format(Locale.US, "%.2f", out)
            return JarvisToolExecution("convert_units", "$value $fromUnit = $res $toUnit", "Converted $value $fromUnit to $res $toUnit", true)
        }

        val lengthMeters = mapOf(
            "m" to 1.0, "meter" to 1.0, "meters" to 1.0,
            "km" to 1000.0, "kilometer" to 1000.0, "kilometers" to 1000.0,
            "cm" to 0.01, "mm" to 0.001,
            "mi" to 1609.344, "mile" to 1609.344, "miles" to 1609.344,
            "ft" to 0.3048, "foot" to 0.3048, "feet" to 0.3048,
            "in" to 0.0254, "inch" to 0.0254, "inches" to 0.0254,
            "yd" to 0.9144, "yard" to 0.9144
        )
        val massGrams = mapOf(
            "g" to 1.0, "gram" to 1.0, "grams" to 1.0,
            "kg" to 1000.0, "kilogram" to 1000.0, "kilograms" to 1000.0,
            "mg" to 0.001,
            "lb" to 453.59237, "lbs" to 453.59237, "pound" to 453.59237, "pounds" to 453.59237,
            "oz" to 28.349523, "ounce" to 28.349523
        )
        val dataBytes = mapOf(
            "b" to 1.0, "kb" to 1024.0, "mb" to 1024.0 * 1024.0,
            "gb" to 1024.0 * 1024.0 * 1024.0, "tb" to 1024.0 * 1024.0 * 1024.0 * 1024.0
        )

        val table = listOf(lengthMeters, massGrams, dataBytes).firstOrNull { f in it && t in it }
            ?: return JarvisToolExecution("convert_units", "Unsupported unit conversion ($fromUnit -> $toUnit)", "Supported: length, mass, temperature, data size.", false)

        val out = value * table.getValue(f) / table.getValue(t)
        val res = String.format(Locale.US, "%.4f", out).trimEnd('0').trimEnd('.')
        return JarvisToolExecution("convert_units", "$value $fromUnit = $res $toUnit", "Converted $value $fromUnit to $res $toUnit", true)
    }

    private fun wmoCodeDescription(code: Int): String = when (code) {
        0 -> "Clear sky"
        1, 2, 3 -> "Partly cloudy"
        45, 48 -> "Foggy"
        51, 53, 55 -> "Drizzle"
        61, 63, 65 -> "Rain"
        71, 73, 75 -> "Snow"
        80, 81, 82 -> "Rain showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Mixed conditions"
    }

    private class MathParser(private val str: String) {
        private var pos = -1
        private var ch = 0

        private fun nextChar() {
            pos++
            ch = if (pos < str.length) str[pos].code else -1
        }

        private fun eat(charToEat: Int): Boolean {
            while (ch == ' '.code) nextChar()
            if (ch == charToEat) {
                nextChar()
                return true
            }
            return false
        }

        fun parse(): Double {
            nextChar()
            val x = parseExpression()
            if (pos < str.length) error("Unexpected '${ch.toChar()}'")
            return x
        }

        private fun parseExpression(): Double {
            var x = parseTerm()
            while (true) {
                x = when {
                    eat('+'.code) -> x + parseTerm()
                    eat('-'.code) -> x - parseTerm()
                    else -> return x
                }
            }
        }

        private fun parseTerm(): Double {
            var x = parseFactor()
            while (true) {
                x = when {
                    eat('*'.code) -> x * parseFactor()
                    eat('/'.code) -> {
                        val d = parseFactor()
                        if (d == 0.0) error("Division by zero") else x / d
                    }
                    else -> return x
                }
            }
        }

        private fun parseFactor(): Double {
            if (eat('+'.code)) return parseFactor()
            if (eat('-'.code)) return -parseFactor()
            var x: Double
            val startPos = pos
            if (eat('('.code)) {
                x = parseExpression()
                if (!eat(')'.code)) error("Missing closing parenthesis")
            } else if (ch in '0'.code..'9'.code || ch == '.'.code) {
                while (ch in '0'.code..'9'.code || ch == '.'.code) nextChar()
                x = str.substring(startPos, pos).toDouble()
            } else if (ch in 'a'.code..'z'.code || ch in 'A'.code..'Z'.code) {
                while (ch in 'a'.code..'z'.code || ch in 'A'.code..'Z'.code) nextChar()
                val func = str.substring(startPos, pos).lowercase(Locale.US)
                if (func == "pi") {
                    x = PI
                } else if (func == "e") {
                    x = Math.E
                } else {
                    x = parseFactor()
                    x = when (func) {
                        "sqrt" -> sqrt(x)
                        "abs" -> abs(x)
                        "sin" -> sin(Math.toRadians(x))
                        "cos" -> cos(Math.toRadians(x))
                        "tan" -> tan(Math.toRadians(x))
                        "ln" -> ln(x)
                        "log" -> log10(x)
                        else -> error("Unknown function: $func")
                    }
                }
            } else {
                error("Unexpected character")
            }
            if (eat('^'.code)) x = x.pow(parseFactor())
            return x
        }
    }
}
