package com.xos20.launcher

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.roundToInt

/* =====================================================================================
   1. WEATHER REPOSITORY (Open-Meteo live fetch + offline deterministic fallback)
   ===================================================================================== */

data class XosWeatherCity(
    val id: String,
    val name: String,
    val region: String,
    val lat: Double,
    val lon: Double,
    val fallbackTempC: Int,
    val fallbackCondition: String,
    val fallbackHighC: Int,
    val fallbackLowC: Int,
    val fallbackHumidity: Int,
    val fallbackWindKmh: Int,
    val fallbackAqi: Int,
    val fallbackUv: Int
)

data class XosHourlyPoint(
    val label: String,
    val tempC: Int,
    val code: Int
)

data class XosDailyPoint(
    val day: String,
    val lowC: Int,
    val highC: Int,
    val code: Int
)

data class XosWeatherSnapshot(
    val city: XosWeatherCity,
    val currentTempC: Int,
    val condition: String,
    val highC: Int,
    val lowC: Int,
    val humidityPct: Int,
    val windKmh: Int,
    val aqi: Int,
    val uvIndex: Int,
    val isLive: Boolean,
    val updatedLabel: String,
    val hourly: List<XosHourlyPoint>,
    val daily: List<XosDailyPoint>
)

object XosWeatherRepository {
    private const val PREFS = "xos_weather"
    private const val KEY_CITY_ID = "city_id"
    private const val KEY_FAHRENHEIT = "use_f"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .build()
    }

    val cities: List<XosWeatherCity> = listOf(
        XosWeatherCity("new_delhi", "New Delhi", "India", 28.6139, 77.2090, 28, "Partly Cloudy", 32, 21, 56, 14, 48, 6),
        XosWeatherCity("mumbai", "Mumbai", "India", 19.0760, 72.8777, 30, "Coastal Breeze", 33, 25, 74, 19, 38, 7),
        XosWeatherCity("london", "London", "UK", 51.5072, -0.1276, 14, "Light Clouds", 17, 10, 68, 16, 24, 3),
        XosWeatherCity("new_york", "New York", "USA", 40.7128, -74.0060, 18, "Clear Sky", 21, 12, 52, 13, 28, 5),
        XosWeatherCity("tokyo", "Tokyo", "Japan", 35.6762, 139.6503, 20, "Mostly Sunny", 23, 15, 58, 11, 22, 5),
        XosWeatherCity("san_francisco", "San Francisco", "USA", 37.7749, -122.4194, 17, "Bay Mist", 20, 12, 71, 21, 19, 4)
    )

    fun loadPrefs(ctx: Context): Pair<String, Boolean> {
        val sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val cid = sp.getString(KEY_CITY_ID, cities.first().id) ?: cities.first().id
        val validCid = if (cities.any { it.id == cid }) cid else cities.first().id
        return validCid to sp.getBoolean(KEY_FAHRENHEIT, false)
    }

    fun savePrefs(ctx: Context, cityId: String, useFahrenheit: Boolean) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_CITY_ID, cityId)
            .putBoolean(KEY_FAHRENHEIT, useFahrenheit)
            .apply()
    }

    fun cityById(id: String): XosWeatherCity = cities.firstOrNull { it.id == id } ?: cities.first()

    fun formatTemp(tempC: Int, useFahrenheit: Boolean): String {
        val v = if (useFahrenheit) ((tempC * 9f / 5f) + 32f).roundToInt() else tempC
        return "$v°"
    }

    fun weatherCodeToLabel(code: Int): String = when (code) {
        0 -> "Clear Sky"
        1, 2 -> "Partly Cloudy"
        3 -> "Overcast"
        45, 48 -> "Foggy"
        51, 53, 55 -> "Light Drizzle"
        61, 63, 65, 80, 81, 82 -> "Rain Showers"
        71, 73, 75 -> "Snowfall"
        95, 96, 99 -> "Thunderstorm"
        else -> "Partly Cloudy"
    }

    fun fallbackSnapshot(city: XosWeatherCity): XosWeatherSnapshot {
        val base = city.fallbackTempC
        val hours = listOf(
            XosHourlyPoint("Now", base, 2),
            XosHourlyPoint("12PM", base + 1, 1),
            XosHourlyPoint("1PM", base + 3, 0),
            XosHourlyPoint("2PM", base + 4, 0),
            XosHourlyPoint("3PM", base + 2, 2),
            XosHourlyPoint("4PM", base + 1, 2),
            XosHourlyPoint("5PM", base - 1, 1),
            XosHourlyPoint("6PM", base - 3, 3)
        )
        val dayLabels = listOf("Today", "Thu", "Fri", "Sat", "Sun", "Mon", "Tue")
        val days = dayLabels.mapIndexed { idx, d ->
            val delta = ((idx % 3) - 1)
            XosDailyPoint(
                day = d,
                lowC = city.fallbackLowC + delta,
                highC = city.fallbackHighC + delta,
                code = if (idx % 2 == 0) 1 else 2
            )
        }
        return XosWeatherSnapshot(
            city = city,
            currentTempC = city.fallbackTempC,
            condition = city.fallbackCondition,
            highC = city.fallbackHighC,
            lowC = city.fallbackLowC,
            humidityPct = city.fallbackHumidity,
            windKmh = city.fallbackWindKmh,
            aqi = city.fallbackAqi,
            uvIndex = city.fallbackUv,
            isLive = false,
            updatedLabel = "Cached",
            hourly = hours,
            daily = days
        )
    }

    suspend fun fetchWeather(city: XosWeatherCity): XosWeatherSnapshot = withContext(Dispatchers.IO) {
        val url = "https://api.open-meteo.com/v1/forecast?latitude=${city.lat}&longitude=${city.lon}" +
            "&current=temperature_2m,relative_humidity_2m,wind_speed_10m,weather_code" +
            "&hourly=temperature_2m,weather_code&daily=temperature_2m_max,temperature_2m_min,weather_code" +
            "&forecast_days=7&timezone=auto"
        runCatching {
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val raw = resp.body?.string().orEmpty()
                val json = JSONObject(raw)
                val current = json.getJSONObject("current")
                val curTemp = current.optDouble("temperature_2m", city.fallbackTempC.toDouble()).roundToInt()
                val humidity = current.optDouble("relative_humidity_2m", city.fallbackHumidity.toDouble()).roundToInt()
                val wind = current.optDouble("wind_speed_10m", city.fallbackWindKmh.toDouble()).roundToInt()
                val curCode = current.optInt("weather_code", 2)

                val hourlyObj = json.optJSONObject("hourly")
                val hTimes = hourlyObj?.optJSONArray("time")
                val hTemps = hourlyObj?.optJSONArray("temperature_2m")
                val hCodes = hourlyObj?.optJSONArray("weather_code")
                val hourlyList = buildList {
                    val count = minOf(8, hTimes?.length() ?: 0)
                    for (i in 0 until count) {
                        val rawTime = hTimes?.optString(i).orEmpty()
                        val lbl = if (i == 0) "Now" else rawTime.substringAfter('T', "").take(5).ifBlank { "+${i}h" }
                        add(
                            XosHourlyPoint(
                                label = lbl,
                                tempC = hTemps?.optDouble(i, curTemp.toDouble())?.roundToInt() ?: curTemp,
                                code = hCodes?.optInt(i, curCode) ?: curCode
                            )
                        )
                    }
                }.ifEmpty { fallbackSnapshot(city).hourly }

                val dailyObj = json.optJSONObject("daily")
                val dTimes = dailyObj?.optJSONArray("time")
                val dMax = dailyObj?.optJSONArray("temperature_2m_max")
                val dMin = dailyObj?.optJSONArray("temperature_2m_min")
                val dCodes = dailyObj?.optJSONArray("weather_code")
                val inFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                val outFmt = SimpleDateFormat("EEE", Locale.getDefault())
                val dailyList = buildList {
                    val count = minOf(7, dTimes?.length() ?: 0)
                    for (i in 0 until count) {
                        val dateStr = dTimes?.optString(i).orEmpty()
                        val dayLbl = if (i == 0) "Today" else {
                            runCatching { inFmt.parse(dateStr)?.let { outFmt.format(it) } }.getOrNull() ?: "Day $i"
                        }
                        add(
                            XosDailyPoint(
                                day = dayLbl,
                                lowC = dMin?.optDouble(i, city.fallbackLowC.toDouble())?.roundToInt() ?: city.fallbackLowC,
                                highC = dMax?.optDouble(i, city.fallbackHighC.toDouble())?.roundToInt() ?: city.fallbackHighC,
                                code = dCodes?.optInt(i, curCode) ?: curCode
                            )
                        )
                    }
                }.ifEmpty { fallbackSnapshot(city).daily }

                val nowFmt = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
                XosWeatherSnapshot(
                    city = city,
                    currentTempC = curTemp,
                    condition = weatherCodeToLabel(curCode),
                    highC = dailyList.firstOrNull()?.highC ?: city.fallbackHighC,
                    lowC = dailyList.firstOrNull()?.lowC ?: city.fallbackLowC,
                    humidityPct = humidity,
                    windKmh = wind,
                    aqi = city.fallbackAqi,
                    uvIndex = if (curCode == 0) 6 else 4,
                    isLive = true,
                    updatedLabel = "Live • $nowFmt",
                    hourly = hourlyList,
                    daily = dailyList
                )
            }
        }.getOrNull() ?: fallbackSnapshot(city)
    }
}

/* =====================================================================================
   2. ALARM & WORLD CLOCK STORES
   ===================================================================================== */

object XosAlarmStore {
    private const val PREFS = "xos_alarms"
    private const val KEY = "alarms_json"

    private fun defaults(): List<XosAlarm> = listOf(
        XosAlarm("1", "06:30", "Morning Workout • AM", "Mon, Tue, Wed, Thu, Fri", true),
        XosAlarm("2", "07:45", "Work Standup • AM", "Mon, Tue, Wed, Thu, Fri", true),
        XosAlarm("3", "09:00", "Weekend Wake Up • AM", "Sat, Sun", false)
    )

    fun load(ctx: Context): List<XosAlarm> {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        if (raw.isNullOrBlank()) return defaults()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        XosAlarm(
                            id = o.getString("id"),
                            time = o.getString("time"),
                            label = o.optString("label", "Alarm"),
                            days = o.optString("days", "Every day"),
                            isEnabled = o.optBoolean("enabled", true)
                        )
                    )
                }
            }
        }.getOrElse { defaults() }
    }

    fun save(ctx: Context, list: List<XosAlarm>) {
        val arr = JSONArray()
        list.forEach { a ->
            arr.put(
                JSONObject()
                    .put("id", a.id)
                    .put("time", a.time)
                    .put("label", a.label)
                    .put("days", a.days)
                    .put("enabled", a.isEnabled)
            )
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
    }
}

data class XosWorldCity(
    val id: String,
    val name: String,
    val timeZoneId: String
)

object XosWorldClockEngine {
    val catalog: List<XosWorldCity> = listOf(
        XosWorldCity("delhi", "New Delhi", "Asia/Kolkata"),
        XosWorldCity("london", "London", "Europe/London"),
        XosWorldCity("ny", "New York", "America/New_York"),
        XosWorldCity("tokyo", "Tokyo", "Asia/Tokyo"),
        XosWorldCity("sydney", "Sydney", "Australia/Sydney"),
        XosWorldCity("dubai", "Dubai", "Asia/Dubai"),
        XosWorldCity("paris", "Paris", "Europe/Paris"),
        XosWorldCity("sg", "Singapore", "Asia/Singapore"),
        XosWorldCity("sf", "San Francisco", "America/Los_Angeles")
    )

    fun cityById(id: String): XosWorldCity? = catalog.firstOrNull { it.id == id }

    fun formatCityClock(
        city: XosWorldCity,
        nowMs: Long = System.currentTimeMillis(),
        referenceZone: TimeZone = TimeZone.getDefault()
    ): Pair<String, String> {
        val tz = TimeZone.getTimeZone(city.timeZoneId)
        val fmt = SimpleDateFormat("hh:mm a", Locale.getDefault()).apply { timeZone = tz }
        val timeText = fmt.format(Date(nowMs))

        val refCal = Calendar.getInstance(referenceZone).apply { timeInMillis = nowMs }
        val cityCal = Calendar.getInstance(tz).apply { timeInMillis = nowMs }
        val dayLabel = when {
            cityCal.get(Calendar.YEAR) > refCal.get(Calendar.YEAR) ||
                cityCal.get(Calendar.DAY_OF_YEAR) > refCal.get(Calendar.DAY_OF_YEAR) -> "Tomorrow"
            cityCal.get(Calendar.YEAR) < refCal.get(Calendar.YEAR) ||
                cityCal.get(Calendar.DAY_OF_YEAR) < refCal.get(Calendar.DAY_OF_YEAR) -> "Yesterday"
            else -> "Today"
        }

        val diffMin = (tz.getOffset(nowMs) - referenceZone.getOffset(nowMs)) / 60000
        val sign = if (diffMin >= 0) "+" else "-"
        val absMin = abs(diffMin)
        val hrs = absMin / 60
        val remMin = absMin % 60
        val diffLabel = if (remMin == 0) "${sign}${hrs}HRS" else "${sign}${hrs}:${String.format(Locale.US, "%02d", remMin)}HRS"
        return timeText to "$dayLabel, $diffLabel"
    }
}

object XosWorldClockStore {
    private const val PREFS = "xos_world_clocks"
    private const val KEY = "city_ids"

    private val defaultIds = listOf("delhi", "london", "ny", "tokyo", "sydney")

    fun loadIds(ctx: Context): List<String> {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        if (raw.isNullOrBlank()) return defaultIds
        val parsed = raw.split(',').map { it.trim() }.filter { XosWorldClockEngine.cityById(it) != null }
        return parsed.ifEmpty { defaultIds }
    }

    fun saveIds(ctx: Context, ids: List<String>) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY, ids.distinct().joinToString(","))
            .apply()
    }
}

/* =====================================================================================
   3. VOICE MEMOS STORE & RECORDER / PLAYER ENGINE
   ===================================================================================== */

data class XosVoiceMemo(
    val id: String,
    val title: String,
    val durationStr: String,
    val durationSec: Int,
    val createdLabel: String,
    val filePath: String = ""
)

object XosVoiceMemoStore {
    private const val PREFS = "xos_voice_memos"
    private const val KEY = "memos_json"

    private fun defaults(): List<XosVoiceMemo> = listOf(
        XosVoiceMemo("m3", "New Recording 3", "03:14", 194, "Today"),
        XosVoiceMemo("m2", "New Recording 2", "01:25", 85, "Today"),
        XosVoiceMemo("m1", "Idea Brainstorm", "05:42", 342, "Yesterday")
    )

    fun load(ctx: Context): List<XosVoiceMemo> {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        if (raw.isNullOrBlank()) return defaults()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        XosVoiceMemo(
                            id = o.getString("id"),
                            title = o.getString("title"),
                            durationStr = o.optString("durStr", "00:00"),
                            durationSec = o.optInt("durSec", 0),
                            createdLabel = o.optString("created", "Today"),
                            filePath = o.optString("path", "")
                        )
                    )
                }
            }
        }.getOrElse { defaults() }
    }

    fun save(ctx: Context, list: List<XosVoiceMemo>) {
        val arr = JSONArray()
        list.forEach { m ->
            arr.put(
                JSONObject()
                    .put("id", m.id)
                    .put("title", m.title)
                    .put("durStr", m.durationStr)
                    .put("durSec", m.durationSec)
                    .put("created", m.createdLabel)
                    .put("path", m.filePath)
            )
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
    }
}

class XosVoiceRecorderEngine(private val ctx: Context) {
    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    var activeFilePath: String = ""
        private set

    fun startCapture(memoId: String): Boolean {
        stopPlayback()
        stopCaptureOnly()
        val dir = File(ctx.filesDir, "xos_voice_memos").apply { if (!exists()) mkdirs() }
        val outFile = File(dir, "memo_${memoId}.m4a")
        activeFilePath = outFile.absolutePath
        return runCatching {
            val rec = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(ctx)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            rec.setAudioSource(MediaRecorder.AudioSource.MIC)
            rec.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            rec.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            rec.setAudioEncodingBitRate(96000)
            rec.setAudioSamplingRate(44100)
            rec.setOutputFile(outFile.absolutePath)
            rec.prepare()
            rec.start()
            recorder = rec
            true
        }.getOrElse {
            runCatching { recorder?.release() }
            recorder = null
            activeFilePath = ""
            false
        }
    }

    fun stopCapture(): String {
        val path = activeFilePath
        stopCaptureOnly()
        return if (path.isNotBlank() && File(path).exists() && File(path).length() > 0L) path else ""
    }

    private fun stopCaptureOnly() {
        runCatching { recorder?.stop() }
        runCatching { recorder?.release() }
        recorder = null
    }

    fun startPlayback(filePath: String, onComplete: () -> Unit): Boolean {
        stopPlayback()
        if (filePath.isBlank() || !File(filePath).exists()) return false
        return runCatching {
            val mp = MediaPlayer()
            mp.setDataSource(filePath)
            mp.setOnCompletionListener { onComplete() }
            mp.prepare()
            mp.start()
            player = mp
            true
        }.getOrElse {
            runCatching { player?.release() }
            player = null
            false
        }
    }

    fun stopPlayback() {
        runCatching { player?.stop() }
        runCatching { player?.release() }
        player = null
    }

    fun release() {
        stopCaptureOnly()
        stopPlayback()
    }
}

/* =====================================================================================
   4. NOTES STORE (Shared across Notes App & AI Call Assistant Export)
   ===================================================================================== */

object XosNotesStore {
    private const val PREFS = "xos_notes"
    private const val KEY = "notes_json"

    private fun defaults(): List<XosReminderItem> = listOf(
        XosReminderItem("1", "VoidUI Performance Calibration", "Development", "High"),
        XosReminderItem("2", "Liquid Glass Neutral White Reflections", "Design", "High"),
        XosReminderItem("3", "AI Call Assistant transcript verification", "Features", "Med")
    )

    fun load(ctx: Context): List<XosReminderItem> {
        val saved = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        if (saved.isNullOrBlank()) return defaults()
        return runCatching {
            val arr = JSONArray(saved)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        XosReminderItem(
                            id = o.getString("id"),
                            title = o.getString("title"),
                            category = o.optString("category", "Notes"),
                            priority = o.optString("priority", "Normal"),
                            isDone = o.optBoolean("done", false),
                            dueText = o.optString("due", "Today")
                        )
                    )
                }
            }
        }.getOrElse { defaults() }
    }

    fun save(ctx: Context, notes: List<XosReminderItem>) {
        val arr = JSONArray()
        notes.forEach { r ->
            arr.put(
                JSONObject()
                    .put("id", r.id)
                    .put("title", r.title)
                    .put("category", r.category)
                    .put("priority", r.priority)
                    .put("done", r.isDone)
                    .put("due", r.dueText)
            )
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, arr.toString()).apply()
    }

    fun appendTranscript(ctx: Context, contactName: String, summaryText: String) {
        val current = load(ctx).toMutableList()
        val timeFmt = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date())
        current.add(
            0,
            XosReminderItem(
                id = "call_${System.currentTimeMillis()}",
                title = "Call with $contactName: $summaryText",
                category = "Calls",
                priority = "High",
                isDone = false,
                dueText = timeFmt
            )
        )
        save(ctx, current)
    }
}

/* =====================================================================================
   5. GALLERY & MY CARD STORES
   ===================================================================================== */

data class XosGalleryAiMeta(
    val caption: String = "",
    val tags: List<String> = emptyList(),
    val mood: String = "",
    val category: String = ""
)

data class XosGalleryPhotoItem(
    val id: String,
    val title: String,
    val resId: Int? = null,
    val uriString: String? = null,
    val yearLabel: String = "2025",
    val monthLabel: String = "Nov 2025",
    val mimeType: String = "image/jpeg",
    val dateTakenMs: Long = 0L,
    val sourceLabel: String = "VoidUI Studio",
    val albumId: String = "preset",
    val localCachePath: String? = null
) {
    val isVideo: Boolean get() = mimeType.startsWith("video/", ignoreCase = true)

    fun resolveReadableUri(ctx: Context): Uri? {
        val local = localCachePath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
        if (local != null) {
            return XosFileShareHelper.fileToShareUri(ctx, local) ?: Uri.fromFile(local)
        }
        return uriString?.takeIf { it.isNotBlank() }?.let { Uri.parse(it) }
    }
}

object XosGalleryStore {
    private const val PREFS = "xos_gallery"
    private const val KEY_FAVS = "favorite_ids"
    private const val KEY_IMPORTS = "imported_json"
    private const val KEY_AI_META = "ai_meta_json"
    private const val MAX_IMPORTED_MEDIA = 400
    private const val MAX_MEDIA_CACHE_BYTES = 48L * 1024L * 1024L

    fun loadFavorites(ctx: Context): Set<String> =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getStringSet(KEY_FAVS, emptySet())?.toSet() ?: emptySet()

    fun toggleFavorite(ctx: Context, photoId: String): Set<String> {
        val next = loadFavorites(ctx).toMutableSet()
        if (!next.add(photoId)) next.remove(photoId)
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putStringSet(KEY_FAVS, next).apply()
        return next
    }

    fun setFavorites(ctx: Context, ids: Set<String>) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putStringSet(KEY_FAVS, ids).apply()
    }

    fun loadAiMetaMap(ctx: Context): Map<String, XosGalleryAiMeta> {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_AI_META, null) ?: return emptyMap()
        return runCatching {
            val root = JSONObject(raw)
            val map = linkedMapOf<String, XosGalleryAiMeta>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val id = keys.next()
                val o = root.optJSONObject(id) ?: continue
                val tagsArr = o.optJSONArray("tags")
                val tags = buildList {
                    if (tagsArr != null) {
                        for (i in 0 until tagsArr.length()) {
                            tagsArr.optString(i).takeIf { it.isNotBlank() }?.let { add(it) }
                        }
                    }
                }
                map[id] = XosGalleryAiMeta(
                    caption = o.optString("caption", ""),
                    tags = tags,
                    mood = o.optString("mood", ""),
                    category = o.optString("category", "")
                )
            }
            map
        }.getOrDefault(emptyMap())
    }

    fun saveAiMeta(ctx: Context, photoId: String, meta: XosGalleryAiMeta): Map<String, XosGalleryAiMeta> {
        val sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val root = runCatching { JSONObject(sp.getString(KEY_AI_META, null) ?: "{}") }.getOrElse { JSONObject() }
        val tagsArr = JSONArray().apply { meta.tags.forEach { put(it) } }
        root.put(
            photoId,
            JSONObject()
                .put("caption", meta.caption)
                .put("tags", tagsArr)
                .put("mood", meta.mood)
                .put("category", meta.category)
        )
        sp.edit().putString(KEY_AI_META, root.toString()).apply()
        return loadAiMetaMap(ctx)
    }

    fun loadImportedPhotos(ctx: Context): List<XosGalleryPhotoItem> {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_IMPORTS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val uri = o.optString("uri").takeIf { it.isNotBlank() }
                    val cache = o.optString("cache").takeIf { it.isNotBlank() }
                    if (uri != null || cache != null) {
                        add(
                            XosGalleryPhotoItem(
                                id = o.getString("id"),
                                title = o.optString("title", "Adopted Media"),
                                resId = null,
                                uriString = uri,
                                yearLabel = o.optString("year", "2025"),
                                monthLabel = o.optString("month", "Recent"),
                                mimeType = o.optString("mime", "image/jpeg"),
                                dateTakenMs = o.optLong("dateMs", 0L),
                                sourceLabel = o.optString("source", "Photo Picker"),
                                albumId = o.optString("album", "adopted"),
                                localCachePath = cache
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun saveImportedPhotos(ctx: Context, list: List<XosGalleryPhotoItem>) {
        val arr = JSONArray()
        list.take(MAX_IMPORTED_MEDIA).forEach { p ->
            arr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("title", p.title)
                    .put("uri", p.uriString.orEmpty())
                    .put("year", p.yearLabel)
                    .put("month", p.monthLabel)
                    .put("mime", p.mimeType)
                    .put("dateMs", p.dateTakenMs)
                    .put("source", p.sourceLabel)
                    .put("album", p.albumId)
                    .put("cache", p.localCachePath.orEmpty())
            )
        }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY_IMPORTS, arr.toString()).apply()
    }

    fun addImportedPhoto(ctx: Context, uri: Uri, title: String? = null): XosGalleryPhotoItem {
        val (displayName, size, mime) = XosDeviceFileAdoptionStore.queryDisplayNameSizeMime(ctx, uri)
        val persisted = XosDeviceFileAdoptionStore.tryTakePersistablePermission(ctx.contentResolver, uri, includeWrite = false)
        val dateMs = XosMediaCodecHelper.extractCaptureTimestampMs(ctx, uri)
        val (year, month) = XosAdoptionPureLogic.formatYearAndMonth(dateMs)
        val cleanName = (title ?: displayName.substringBeforeLast('.', displayName)).ifBlank { "Adopted Photo" }.take(40)

        var cachePath: String? = null
        // Android Photo Picker URIs often do NOT grant persistable permission across reboots; materialize locally when needed
        if (!persisted || size in 1L..MAX_MEDIA_CACHE_BYTES) {
            runCatching {
                val dir = File(ctx.filesDir, "xos_gallery_media").apply { if (!exists()) mkdirs() }
                val ext = displayName.substringAfterLast('.', "").lowercase(Locale.US)
                    .takeIf { it.length in 2..5 && it.all(Char::isLetterOrDigit) }
                    ?: if (mime.startsWith("video/")) "mp4" else "jpg"
                val dest = File(dir, "media_${System.currentTimeMillis()}_${uri.toString().hashCode() and 0x7FFF}.$ext")
                ctx.contentResolver.openInputStream(uri)?.use { input ->
                    var total = 0L
                    val buf = ByteArray(16 * 1024)
                    dest.outputStream().use { out ->
                        while (true) {
                            val r = input.read(buf)
                            if (r <= 0) break
                            total += r
                            if (total > MAX_MEDIA_CACHE_BYTES) break
                            out.write(buf, 0, r)
                        }
                    }
                    if (total in 1L..MAX_MEDIA_CACHE_BYTES) {
                        cachePath = dest.absolutePath
                    } else {
                        dest.delete()
                    }
                }
            }
        }

        val item = XosGalleryPhotoItem(
            id = "imp_${System.currentTimeMillis()}_${uri.toString().hashCode()}",
            title = cleanName,
            resId = null,
            uriString = uri.toString(),
            yearLabel = year,
            monthLabel = month,
            mimeType = mime,
            dateTakenMs = dateMs,
            sourceLabel = "Photo Picker",
            albumId = "adopted",
            localCachePath = cachePath
        )
        val list = loadImportedPhotos(ctx).filterNot { it.uriString == item.uriString }.toMutableList()
        list.add(0, item)
        saveImportedPhotos(ctx, list)
        return item
    }

    suspend fun addImportedPhotos(ctx: Context, uris: List<Uri>): List<XosGalleryPhotoItem> = withContext(Dispatchers.IO) {
        uris.forEach { addImportedPhoto(ctx, it) }
        loadImportedPhotos(ctx)
    }

    fun removeImportedPhotos(ctx: Context, ids: Set<String>): List<XosGalleryPhotoItem> {
        val current = loadImportedPhotos(ctx)
        current.filter { it.id in ids }.forEach { item ->
            item.localCachePath?.let { path -> runCatching { File(path).delete() } }
        }
        val next = current.filterNot { it.id in ids }
        saveImportedPhotos(ctx, next)
        return next
    }

    /**
     * Discovers app-owned images saved by Jarvis AI / launcher tools without requesting any storage permissions.
     */
    suspend fun loadAppOwnedSavedMedia(ctx: Context): List<XosGalleryPhotoItem> = withContext(Dispatchers.IO) {
        val items = mutableListOf<XosGalleryPhotoItem>()
        val jarvisDir = File(ctx.filesDir, "jarvis_pictures")
        if (jarvisDir.exists()) {
            jarvisDir.listFiles()?.filter { it.isFile && it.length() > 0L }?.forEach { file ->
                val (yr, mo) = XosAdoptionPureLogic.formatYearAndMonth(file.lastModified())
                items.add(
                    XosGalleryPhotoItem(
                        id = "appfile_${file.name.hashCode()}",
                        title = file.name.substringBeforeLast('.', file.name),
                        resId = null,
                        uriString = null,
                        yearLabel = yr,
                        monthLabel = mo,
                        mimeType = "image/png",
                        dateTakenMs = file.lastModified(),
                        sourceLabel = "Jarvis Pictures",
                        albumId = "jarvis",
                        localCachePath = file.absolutePath
                    )
                )
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            runCatching {
                val cr = ctx.contentResolver
                val proj = arrayOf(
                    android.provider.MediaStore.Images.Media._ID,
                    android.provider.MediaStore.Images.Media.DISPLAY_NAME,
                    android.provider.MediaStore.Images.Media.DATE_TAKEN,
                    android.provider.MediaStore.Images.Media.DATE_MODIFIED,
                    android.provider.MediaStore.Images.Media.MIME_TYPE
                )
                val sel = "${android.provider.MediaStore.Images.Media.OWNER_PACKAGE_NAME} = ?"
                cr.query(
                    android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    proj,
                    sel,
                    arrayOf(ctx.packageName),
                    "${android.provider.MediaStore.Images.Media.DATE_MODIFIED} DESC"
                )?.use { c ->
                    val idCol = c.getColumnIndexOrThrow(android.provider.MediaStore.Images.Media._ID)
                    val nameCol = c.getColumnIndex(android.provider.MediaStore.Images.Media.DISPLAY_NAME)
                    val takenCol = c.getColumnIndex(android.provider.MediaStore.Images.Media.DATE_TAKEN)
                    val modCol = c.getColumnIndex(android.provider.MediaStore.Images.Media.DATE_MODIFIED)
                    val mimeCol = c.getColumnIndex(android.provider.MediaStore.Images.Media.MIME_TYPE)
                    var count = 0
                    while (c.moveToNext() && count < 60) {
                        val rowId = c.getLong(idCol)
                        val contentUri = android.content.ContentUris.withAppendedId(
                            android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                            rowId
                        )
                        val name = if (nameCol >= 0) c.getString(nameCol).orEmpty().substringBeforeLast('.') else "Saved Image"
                        val taken = if (takenCol >= 0 && !c.isNull(takenCol)) c.getLong(takenCol) else 0L
                        val mod = if (modCol >= 0 && !c.isNull(modCol)) c.getLong(modCol) * 1000L else System.currentTimeMillis()
                        val ts = if (taken > 946684800_000L) taken else mod
                        val (yr, mo) = XosAdoptionPureLogic.formatYearAndMonth(ts)
                        val mime = if (mimeCol >= 0) c.getString(mimeCol).orEmpty().ifBlank { "image/png" } else "image/png"
                        items.add(
                            XosGalleryPhotoItem(
                                id = "ms_own_$rowId",
                                title = name.ifBlank { "Jarvis Creation" },
                                resId = null,
                                uriString = contentUri.toString(),
                                yearLabel = yr,
                                monthLabel = mo,
                                mimeType = mime,
                                dateTakenMs = ts,
                                sourceLabel = "VoidUI Created",
                                albumId = "jarvis"
                            )
                        )
                        count++
                    }
                }
            }
        }
        items.sortedByDescending { it.dateTakenMs }
    }
}

object XosGalleryAiAnalyzer {
    private val schema: Schema by lazy {
        Schema.obj(
            mapOf(
                "caption" to Schema.string("Short crisp 1-sentence description of the photo"),
                "tags" to Schema.array(
                    Schema.string("Concise 1-2 word visual search keyword"),
                    description = "4 to 6 searchable visual tags"
                ),
                "mood" to Schema.string("Overall mood or lighting in 1-2 words"),
                "category" to Schema.string("Single album category such as Automotive, Portrait, Landscape, Architecture, Art, Document, Nature, Urban")
            )
        )
    }

    private val primaryModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 1024
            }
        )
    }

    private val fallbackModel: GenerativeModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 1024
            }
        )
    }

    suspend fun analyzeBitmap(bitmap: android.graphics.Bitmap): Result<XosGalleryAiMeta> = withContext(Dispatchers.IO) {
        val maxSide = maxOf(bitmap.width, bitmap.height)
        val scaled = if (maxSide > 768) {
            val r = 768f / maxSide.toFloat()
            android.graphics.Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * r).roundToInt().coerceAtLeast(1),
                (bitmap.height * r).roundToInt().coerceAtLeast(1),
                true
            )
        } else bitmap

        val input = content {
            image(scaled)
            text("Analyze this gallery media frame. Return a concise caption, 5 searchable tags, mood, and album category.")
        }

        try {
            val jsonText = try {
                withTimeout(25_000L) {
                    val sb = StringBuilder()
                    primaryModel.generateContentStream(input).collect { chunk ->
                        chunk.text?.let { sb.append(it) }
                    }
                    sb.toString()
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                val msg = e.message.orEmpty().lowercase(Locale.US)
                val transient = e is TimeoutCancellationException ||
                    e is RequestTimeoutException ||
                    e is QuotaExceededException ||
                    (e is ServerException &&
                        !Regex("\\b(?:400|401|403)\\b").containsMatchIn(msg))
                if (!transient) throw e
                withTimeout(35_000L) {
                    val sb = StringBuilder()
                    fallbackModel.generateContentStream(input).collect { chunk ->
                        chunk.text?.let { sb.append(it) }
                    }
                    sb.toString()
                }
            }

            val obj = JSONObject(jsonText)
            val tagsArr = obj.optJSONArray("tags")
            val tags = buildList {
                if (tagsArr != null) {
                    for (i in 0 until tagsArr.length()) {
                        tagsArr.optString(i).trim().takeIf { it.isNotBlank() }?.let { add(it) }
                    }
                }
            }
            Result.success(
                XosGalleryAiMeta(
                    caption = obj.optString("caption", "").trim(),
                    tags = tags,
                    mood = obj.optString("mood", "").trim(),
                    category = obj.optString("category", "").trim()
                )
            )
        } catch (ce: kotlinx.coroutines.CancellationException) {
            throw ce
        } catch (e: Exception) {
            android.util.Log.e("XosGalleryAi", "AI gallery analysis failed", e)
            Result.failure(e)
        } finally {
            if (scaled !== bitmap && !scaled.isRecycled) runCatching { scaled.recycle() }
        }
    }
}

data class XosMyCardProfile(
    val name: String,
    val phone: String,
    val email: String
) {
    fun initials(): String {
        val parts = name.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        return when {
            parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
            parts.size == 1 -> parts[0].take(2).uppercase()
            else -> "XO"
        }
    }
}

object XosMyCardStore {
    private const val PREFS = "xos_contacts_card"

    fun load(ctx: Context): XosMyCardProfile {
        val sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return XosMyCardProfile(
            name = sp.getString("name", "Voidy User") ?: "Voidy User",
            phone = sp.getString("phone", "+91 98765 00000") ?: "+91 98765 00000",
            email = sp.getString("email", "user@voidui.app") ?: "user@voidui.app"
        )
    }

    fun save(ctx: Context, profile: XosMyCardProfile) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("name", profile.name.trim().ifBlank { "Voidy User" })
            .putString("phone", profile.phone.trim())
            .putString("email", profile.email.trim())
            .apply()
    }
}
