package com.xos20.launcher

import android.Manifest
import android.annotation.SuppressLint
import android.app.AlarmManager
import android.app.AppOpsManager
import android.app.DownloadManager
import android.app.usage.UsageStatsManager
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.location.LocationManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.Process
import android.os.StatFs
import android.provider.CalendarContract
import android.provider.ContactsContract
import android.provider.Settings
import android.util.Xml
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/* =====================================================================================
   XOS 2.0 REAL-DATA WIDGET REPOSITORIES & PARSERS (28 IOS/XOS WIDGETS)
   ===================================================================================== */

data class WeatherForecastPoint(
    val label: String,
    val tempC: Int,
    val code: Int
)

data class WeatherWidgetData(
    val city: String,
    val tempC: Int,
    val highC: Int,
    val lowC: Int,
    val condition: String,
    val weatherCode: Int,
    val humidity: Int,
    val windKmh: Int,
    val hourly: List<WeatherForecastPoint> = emptyList(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

data class RssHeadline(
    val title: String,
    val source: String,
    val link: String,
    val pubDate: String = ""
)

data class StockQuoteItem(
    val symbol: String,
    val price: Double,
    val changePct: Double
)

data class CalendarEventItem(
    val title: String,
    val startMs: Long,
    val endMs: Long,
    val location: String
)

data class FavoriteContactItem(
    val name: String,
    val number: String
)

data class ScreenTimeAppItem(
    val pkg: String,
    val label: String,
    val minutes: Int
)

data class ReminderItem(
    val id: String,
    val text: String,
    val done: Boolean
)

/**
 * Shared preference stores and network caches for real-data widgets (all HTTP & ContentProvider work runs off-main).
 */
object XosWidgetsDataHub {
    private const val PREFS = "xos_widgets_real_data"

    private fun sp(ctx: Context): SharedPreferences =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    val refreshTick = MutableStateFlow(0)

    // --- Permission Checks ---
    fun hasPermission(ctx: Context, perm: String): Boolean =
        ContextCompat.checkSelfPermission(ctx, perm) == PackageManager.PERMISSION_GRANTED

    fun hasUsageStatsAccess(ctx: Context): Boolean {
        val appOps = ctx.getSystemService(Context.APP_OPS_SERVICE) as? AppOpsManager ?: return false
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    fun isHealthConnectAvailable(ctx: Context): Boolean {
        val pm = ctx.packageManager
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) true
            else pm.getPackageInfo("com.google.android.apps.healthdata", 0) != null
        }.getOrDefault(false)
    }

    // --- Saved City / Weather ---
    fun getSavedCity(ctx: Context): String = sp(ctx).getString("weather_city", "San Francisco") ?: "San Francisco"
    fun setSavedCity(ctx: Context, city: String) {
        sp(ctx).edit().putString("weather_city", city.trim().ifBlank { "San Francisco" }).remove("weather_cache_json").apply()
        refreshTick.value++
    }

    // --- RSS Feed URLs & News ---
    fun getRssFeeds(ctx: Context): List<String> {
        val raw = sp(ctx).getString("rss_feeds", "https://feeds.bbci.co.uk/news/technology/rss.xml,https://rss.nytimes.com/services/xml/rss/nyt/Technology.xml")
            .orEmpty()
        return raw.split(",").map { it.trim() }.filter { it.startsWith("http") }
    }

    fun setRssFeeds(ctx: Context, feeds: List<String>) {
        sp(ctx).edit().putString("rss_feeds", feeds.filter { it.isNotBlank() }.joinToString(",")).remove("rss_cache_json").apply()
        refreshTick.value++
    }

    // --- Stocks Tickers & Optional User Endpoint/API Key ---
    fun getStockTickers(ctx: Context): List<String> {
        val raw = sp(ctx).getString("stock_tickers", "AAPL,GOOGL,NVDA,MSFT").orEmpty()
        return raw.split(",").map { it.trim().uppercase() }.filter { it.isNotBlank() }
    }

    fun setStockTickers(ctx: Context, tickers: List<String>) {
        sp(ctx).edit().putString("stock_tickers", tickers.joinToString(",")).apply()
        refreshTick.value++
    }

    fun getStocksEndpointTemplate(ctx: Context): String =
        sp(ctx).getString("stocks_endpoint", "").orEmpty()

    fun setStocksEndpointTemplate(ctx: Context, template: String) {
        sp(ctx).edit().putString("stocks_endpoint", template.trim()).apply()
        refreshTick.value++
    }

    fun getStocksApiKey(ctx: Context): String = sp(ctx).getString("stocks_api_key", "").orEmpty()
    fun setStocksApiKey(ctx: Context, key: String) {
        sp(ctx).edit().putString("stocks_api_key", key.trim()).apply()
        refreshTick.value++
    }

    // --- Saved Maps Addresses ---
    fun getMapAddress(ctx: Context, kind: String): String =
        sp(ctx).getString("map_$kind", "").orEmpty()

    fun setMapAddress(ctx: Context, kind: String, address: String) {
        sp(ctx).edit().putString("map_$kind", address.trim()).apply()
        refreshTick.value++
    }

    // --- Interactive Reminders ---
    fun getReminders(ctx: Context): List<ReminderItem> {
        val raw = sp(ctx).getString("reminders_json", null)
        if (raw.isNullOrBlank()) {
            return listOf(
                ReminderItem("r1", "Review project milestones", false),
                ReminderItem("r2", "Workout & hydrate", false),
                ReminderItem("r3", "Backup photos tonight", true)
            )
        }
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i ->
                val o = arr.getJSONObject(i)
                ReminderItem(
                    id = o.optString("id", "r$i"),
                    text = o.optString("text", ""),
                    done = o.optBoolean("done", false)
                )
            }.filter { it.text.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    fun saveReminders(ctx: Context, items: List<ReminderItem>) {
        val arr = JSONArray()
        items.forEach { r ->
            arr.put(JSONObject().put("id", r.id).put("text", r.text).put("done", r.done))
        }
        sp(ctx).edit().putString("reminders_json", arr.toString()).apply()
        refreshTick.value++
    }

    fun toggleReminder(ctx: Context, id: String) {
        val updated = getReminders(ctx).map { if (it.id == id) it.copy(done = !it.done) else it }
        saveReminders(ctx, updated)
    }

    fun addReminder(ctx: Context, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val updated = listOf(ReminderItem("r_${System.currentTimeMillis()}", clean, false)) + getReminders(ctx)
        saveReminders(ctx, updated.take(12))
    }

    // --- Photo Widget Selected URIs ---
    fun getPhotoUris(ctx: Context): List<String> {
        val raw = sp(ctx).getString("photo_uris_json", null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { arr.optString(it) }.filter { it.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    fun addPhotoUris(ctx: Context, uris: List<Uri>) {
        val existing = getPhotoUris(ctx).toMutableList()
        uris.forEach { uri ->
            runCatching {
                ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val s = uri.toString()
            if (s !in existing) existing.add(0, s)
        }
        val arr = JSONArray()
        existing.take(20).forEach { arr.put(it) }
        sp(ctx).edit().putString("photo_uris_json", arr.toString()).apply()
        refreshTick.value++
    }

    // --- Real Data Fetchers (IO / ContentResolver) ---
    suspend fun fetchWeather(ctx: Context, forceRefresh: Boolean = false): WeatherWidgetData? = withContext(Dispatchers.IO) {
        val prefs = sp(ctx)
        val cachedJson = prefs.getString("weather_cache_json", null)
        val cachedAt = prefs.getLong("weather_cache_ts", 0L)
        if (!forceRefresh && cachedJson != null && System.currentTimeMillis() - cachedAt < 15 * 60_000L) {
            parseOpenMeteoJson(cachedJson, prefs.getString("weather_cached_city", getSavedCity(ctx)) ?: getSavedCity(ctx))?.let {
                return@withContext it
            }
        }

        var lat: Double? = null
        var lon: Double? = null
        var resolvedCity = getSavedCity(ctx)

        if (hasPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION)) {
            runCatching {
                val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                @SuppressLint("MissingPermission")
                val loc = lm?.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                    ?: lm?.getLastKnownLocation(LocationManager.PASSIVE_PROVIDER)
                    ?: lm?.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                if (loc != null) {
                    lat = loc.latitude
                    lon = loc.longitude
                    resolvedCity = "Current Location"
                }
            }
        }

        if (lat == null || lon == null) {
            val encodedCity = URLEncoder.encode(resolvedCity, "UTF-8")
            val geoUrl = "https://geocoding-api.open-meteo.com/v1/search?name=$encodedCity&count=1&language=en&format=json"
            val geoBody = httpGetText(geoUrl)
            if (geoBody != null) {
                runCatching {
                    val results = JSONObject(geoBody).optJSONArray("results")
                    if (results != null && results.length() > 0) {
                        val first = results.getJSONObject(0)
                        lat = first.getDouble("latitude")
                        lon = first.getDouble("longitude")
                        resolvedCity = first.optString("name", resolvedCity)
                    }
                }
            }
        }

        val finalLat = lat ?: return@withContext cachedJson?.let { parseOpenMeteoJson(it, resolvedCity) }
        val finalLon = lon ?: return@withContext cachedJson?.let { parseOpenMeteoJson(it, resolvedCity) }
        val weatherUrl =
            "https://api.open-meteo.com/v1/forecast?latitude=$finalLat&longitude=$finalLon" +
                "&current=temperature_2m,relative_humidity_2m,weather_code,wind_speed_10m" +
                "&hourly=temperature_2m,weather_code&daily=temperature_2m_max,temperature_2m_min&timezone=auto&forecast_days=1"
        val body = httpGetText(weatherUrl)
        if (body != null) {
            val parsed = parseOpenMeteoJson(body, resolvedCity)
            if (parsed != null) {
                prefs.edit()
                    .putString("weather_cache_json", body)
                    .putString("weather_cached_city", resolvedCity)
                    .putLong("weather_cache_ts", System.currentTimeMillis())
                    .apply()
                return@withContext parsed
            }
        }
        return@withContext cachedJson?.let { parseOpenMeteoJson(it, resolvedCity) }
    }

    internal fun parseOpenMeteoJson(raw: String, city: String): WeatherWidgetData? = runCatching {
        val root = JSONObject(raw)
        val cur = root.getJSONObject("current")
        val temp = cur.optDouble("temperature_2m", 22.0).roundToInt()
        val code = cur.optInt("weather_code", 0)
        val hum = cur.optInt("relative_humidity_2m", 55)
        val wind = cur.optDouble("wind_speed_10m", 8.0).roundToInt()
        val daily = root.optJSONObject("daily")
        val hi = daily?.optJSONArray("temperature_2m_max")?.optDouble(0, temp + 4.0)?.roundToInt() ?: (temp + 4)
        val lo = daily?.optJSONArray("temperature_2m_min")?.optDouble(0, temp - 4.0)?.roundToInt() ?: (temp - 4)

        val hourlyObj = root.optJSONObject("hourly")
        val times = hourlyObj?.optJSONArray("time")
        val hTemps = hourlyObj?.optJSONArray("temperature_2m")
        val hCodes = hourlyObj?.optJSONArray("weather_code")
        val hourlyList = mutableListOf<WeatherForecastPoint>()
        if (times != null && hTemps != null && hCodes != null) {
            val step = (times.length() / 5).coerceAtLeast(1)
            var idx = 0
            while (idx < times.length() && hourlyList.size < 5) {
                val tStr = times.optString(idx, "").substringAfter("T").take(5)
                hourlyList.add(
                    WeatherForecastPoint(
                        label = tStr.ifBlank { "${idx}h" },
                        tempC = hTemps.optDouble(idx, temp.toDouble()).roundToInt(),
                        code = hCodes.optInt(idx, code)
                    )
                )
                idx += step
            }
        }

        WeatherWidgetData(
            city = city,
            tempC = temp,
            highC = hi,
            lowC = lo,
            condition = weatherConditionText(code),
            weatherCode = code,
            humidity = hum,
            windKmh = wind,
            hourly = hourlyList
        )
    }.getOrNull()

    fun weatherConditionText(code: Int): String = when (code) {
        0 -> "Clear"
        1, 2 -> "Partly Cloudy"
        3 -> "Cloudy"
        45, 48 -> "Foggy"
        51, 53, 55, 61, 63, 65, 80, 81, 82 -> "Rain"
        71, 73, 75, 77, 85, 86 -> "Snow"
        95, 96, 99 -> "Thunderstorm"
        else -> "Clear"
    }

    suspend fun fetchRssNews(ctx: Context): List<RssHeadline> = withContext(Dispatchers.IO) {
        val feeds = getRssFeeds(ctx)
        val collected = mutableListOf<RssHeadline>()
        for (feed in feeds.take(3)) {
            val xml = httpGetText(feed) ?: continue
            val host = runCatching { Uri.parse(feed).host.orEmpty().removePrefix("www.") }.getOrDefault("Feed")
            collected.addAll(parseRssXml(xml, host))
            if (collected.size >= 8) break
        }
        collected.take(8)
    }

    internal fun parseRssXml(xmlText: String, sourceLabel: String): List<RssHeadline> {
        val list = mutableListOf<RssHeadline>()
        runCatching {
            val parser = Xml.newPullParser()
            parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            parser.setInput(StringReader(xmlText))
            var insideItem = false
            var title = ""
            var link = ""
            var pubDate = ""
            var currentTag = ""
            var ev = parser.eventType
            while (ev != XmlPullParser.END_DOCUMENT && list.size < 8) {
                when (ev) {
                    XmlPullParser.START_TAG -> {
                        currentTag = parser.name.orEmpty().lowercase()
                        if (currentTag == "item" || currentTag == "entry") {
                            insideItem = true
                            title = ""
                            link = ""
                            pubDate = ""
                        } else if (insideItem && currentTag == "link") {
                            val href = parser.getAttributeValue(null, "href")
                            if (!href.isNullOrBlank()) link = href
                        }
                    }
                    XmlPullParser.TEXT -> if (insideItem) {
                        val txt = parser.text.orEmpty()
                        when (currentTag) {
                            "title" -> title += txt
                            "link" -> if (link.isBlank()) link += txt
                            "pubdate", "updated" -> pubDate += txt
                        }
                    }
                    XmlPullParser.END_TAG -> {
                        val endName = parser.name.orEmpty().lowercase()
                        if ((endName == "item" || endName == "entry") && insideItem) {
                            insideItem = false
                            val cleanTitle = title.trim()
                            if (cleanTitle.isNotEmpty()) {
                                list.add(RssHeadline(cleanTitle, sourceLabel, link.trim(), pubDate.trim()))
                            }
                        }
                        currentTag = ""
                    }
                }
                ev = parser.next()
            }
        }
        return list
    }

    suspend fun fetchStocks(ctx: Context): Pair<List<StockQuoteItem>, String?> = withContext(Dispatchers.IO) {
        val endpoint = getStocksEndpointTemplate(ctx)
        val tickers = getStockTickers(ctx)
        if (endpoint.isBlank()) {
            return@withContext emptyList<StockQuoteItem>() to "Configure Stocks feed URL / API key in Settings → Stocks & News"
        }
        val quotes = mutableListOf<StockQuoteItem>()
        val apiKey = getStocksApiKey(ctx)
        for (sym in tickers.take(4)) {
            val url = endpoint
                .replace("{SYMBOL}", URLEncoder.encode(sym, "UTF-8"))
                .replace("{API_KEY}", URLEncoder.encode(apiKey, "UTF-8"))
            val body = httpGetText(url) ?: continue
            parseStockJson(sym, body)?.let { quotes.add(it) }
        }
        val msg = if (quotes.isEmpty()) "No quotes returned — check Stocks endpoint in Settings" else null
        quotes to msg
    }

    internal fun parseStockJson(symbol: String, body: String): StockQuoteItem? = runCatching {
        val obj = JSONObject(body)
        // Supports Finnhub (`c`, `dp`), AlphaVantage (`Global Quote`), or simple (`price`, `changePct`)
        when {
            obj.has("c") && obj.has("dp") -> StockQuoteItem(symbol, obj.getDouble("c"), obj.getDouble("dp"))
            obj.has("price") -> StockQuoteItem(symbol, obj.getDouble("price"), obj.optDouble("changePct", 0.0))
            obj.has("Global Quote") -> {
                val gq = obj.getJSONObject("Global Quote")
                val price = gq.optString("05. price", "0").toDoubleOrNull() ?: 0.0
                val ch = gq.optString("10. change percent", "0").replace("%", "").toDoubleOrNull() ?: 0.0
                StockQuoteItem(symbol, price, ch)
            }
            else -> null
        }
    }.getOrNull()

    suspend fun loadCalendarEvents(ctx: Context): List<CalendarEventItem> = withContext(Dispatchers.IO) {
        if (!hasPermission(ctx, Manifest.permission.READ_CALENDAR)) return@withContext emptyList()
        val list = mutableListOf<CalendarEventItem>()
        val now = System.currentTimeMillis()
        val end = now + 7L * 24L * 3600_000L
        runCatching {
            val projection = arrayOf(
                CalendarContract.Events.TITLE,
                CalendarContract.Events.DTSTART,
                CalendarContract.Events.DTEND,
                CalendarContract.Events.EVENT_LOCATION
            )
            val selection = "${CalendarContract.Events.DTSTART} >= ? AND ${CalendarContract.Events.DTSTART} <= ?"
            val args = arrayOf(now.toString(), end.toString())
            ctx.contentResolver.query(
                CalendarContract.Events.CONTENT_URI,
                projection,
                selection,
                args,
                "${CalendarContract.Events.DTSTART} ASC"
            )?.use { c ->
                while (c.moveToNext() && list.size < 6) {
                    val title = c.getString(0).orEmpty().ifBlank { "Untitled Event" }
                    val startMs = c.getLong(1)
                    val endMs = c.getLong(2)
                    val loc = c.getString(3).orEmpty()
                    list.add(CalendarEventItem(title, startMs, endMs, loc))
                }
            }
        }
        list
    }

    suspend fun loadFavoriteContacts(ctx: Context): List<FavoriteContactItem> = withContext(Dispatchers.IO) {
        if (!hasPermission(ctx, Manifest.permission.READ_CONTACTS)) return@withContext emptyList()
        val list = mutableListOf<FavoriteContactItem>()
        runCatching {
            ctx.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(
                    ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                    ContactsContract.CommonDataKinds.Phone.NUMBER,
                    ContactsContract.CommonDataKinds.Phone.STARRED
                ),
                "${ContactsContract.CommonDataKinds.Phone.STARRED} = 1",
                null,
                "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
            )?.use { c ->
                val seen = HashSet<String>()
                while (c.moveToNext() && list.size < 6) {
                    val name = c.getString(0).orEmpty()
                    val num = c.getString(1).orEmpty()
                    if (name.isNotBlank() && seen.add(name)) {
                        list.add(FavoriteContactItem(name, num))
                    }
                }
            }
            if (list.isEmpty()) {
                ctx.contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    arrayOf(
                        ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
                        ContactsContract.CommonDataKinds.Phone.NUMBER
                    ),
                    null,
                    null,
                    "${ContactsContract.CommonDataKinds.Phone.TIMES_CONTACTED} DESC"
                )?.use { c ->
                    val seen = HashSet<String>()
                    while (c.moveToNext() && list.size < 4) {
                        val name = c.getString(0).orEmpty()
                        val num = c.getString(1).orEmpty()
                        if (name.isNotBlank() && seen.add(name)) {
                            list.add(FavoriteContactItem(name, num))
                        }
                    }
                }
            }
        }
        list
    }

    suspend fun loadScreenTimeTopApps(ctx: Context): Pair<Int, List<ScreenTimeAppItem>> = withContext(Dispatchers.IO) {
        if (!hasUsageStatsAccess(ctx)) return@withContext 0 to emptyList()
        val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as? UsageStatsManager ?: return@withContext 0 to emptyList()
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val stats = runCatching {
            usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, cal.timeInMillis, System.currentTimeMillis())
        }.getOrDefault(emptyList())
        val pm = ctx.packageManager
        val grouped = stats
            .filter { it.totalTimeInForeground >= 60_000L && it.packageName != ctx.packageName }
            .groupBy { it.packageName }
            .map { (pkg, entries) ->
                val ms = entries.maxOf { it.totalTimeInForeground }
                val label = runCatching {
                    val ai = pm.getApplicationInfo(pkg, 0)
                    pm.getApplicationLabel(ai).toString()
                }.getOrDefault(pkg.substringAfterLast('.'))
                ScreenTimeAppItem(pkg, label, (ms / 60_000L).toInt().coerceAtLeast(1))
            }
            .sortedByDescending { it.minutes }
        val totalMin = grouped.sumOf { it.minutes }
        totalMin to grouped.take(4)
    }

    private fun httpGetText(urlStr: String): String? = runCatching {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 5000
            readTimeout = 5000
            requestMethod = "GET"
            setRequestProperty("User-Agent", "XOS-Launcher/2.0")
        }
        try {
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else null
        } finally {
            conn.disconnect()
        }
    }.getOrNull()
}

/* =====================================================================================
   THE 28 NAMED IPHONE / XOS REAL-DATA WIDGETS CATALOG & RENDERERS
   ===================================================================================== */

data class CoreWidgetSpec(
    val id: String,
    val title: String,
    val subtitle: String,
    val defaultW: Int,
    val defaultH: Int,
    val supportedSizes: List<Pair<Int, Int>>,
    val icon: ImageVector,
    val accent: Color
)

object XosCore28Catalog {
    val entries: List<CoreWidgetSpec> = listOf(
        CoreWidgetSpec("weather_0", "Weather", "Live Open-Meteo temperature & hourly", 2, 2, listOf(2 to 2, 4 to 2, 4 to 4), Icons.Rounded.WbSunny, Color(0xFF38BDF8)),
        CoreWidgetSpec("cal_0", "Calendar", "Upcoming CalendarContract events", 2, 2, listOf(2 to 2, 4 to 2, 4 to 4), Icons.Rounded.CalendarMonth, Color(0xFFEF4444)),
        CoreWidgetSpec("clock_22", "Clock", "World clock & next system alarm", 2, 2, listOf(2 to 2, 4 to 2, 4 to 4), Icons.Rounded.AccessTime, Color(0xFFF59E0B)),
        CoreWidgetSpec("sys_0", "Batteries", "Phone & connected Bluetooth battery", 2, 2, listOf(2 to 2, 4 to 2, 4 to 4), Icons.Rounded.BatteryChargingFull, Color(0xFF22C55E)),
        CoreWidgetSpec("photo_0", "Photos", "Photo Picker memories & album viewer", 2, 2, listOf(2 to 2, 4 to 2, 4 to 4), Icons.Rounded.Photo, Color(0xFFEC4899)),
        CoreWidgetSpec("music_0", "Music", "Live MediaSession art & controls", 4, 2, listOf(2 to 2, 4 to 2, 4 to 4), Icons.Rounded.MusicNote, Color(0xFFFA233B)),
        CoreWidgetSpec("note_0", "Notes", "Recent XOS Notes & quick compose", 2, 2, listOf(2 to 2, 4 to 2, 4 to 4), Icons.Rounded.NoteAlt, Color(0xFFFACC15)),
        CoreWidgetSpec("note_1", "Reminders", "Interactive check-off tasks", 2, 2, listOf(2 to 2, 4 to 2, 4 to 4), Icons.Rounded.CheckCircle, Color(0xFF3B82F6)),
        CoreWidgetSpec("custom_24", "Maps", "Saved Home/Work ETA & geo launch", 2, 2, listOf(2 to 2, 4 to 2, 4 to 4), Icons.Rounded.Map, Color(0xFF10B981)),
        CoreWidgetSpec("custom_18", "Stocks", "User tickers & live market quotes", 4, 2, listOf(2 to 2, 4 to 2, 4 to 4), Icons.Rounded.ShowChart, Color(0xFF14B8A6)),
        CoreWidgetSpec("custom_13", "Fitness", "Live step counter & daily goal ring", 2, 2, listOf(2 to 2, 4 to 2, 4 to 4), Icons.Rounded.DirectionsRun, Color(0xFF22C55E)),
        CoreWidgetSpec("sys_11", "Screen Time", "UsageStats daily app breakdown", 4, 2, listOf(2 to 2, 4 to 2, 4 to 4), Icons.Rounded.HourglassBottom, Color(0xFF6366F1)),
        CoreWidgetSpec("custom_7", "Shortcuts", "1-tap system actions & quick launches", 4, 2, listOf(2 to 2, 4 to 2, 4 to 4), Icons.Rounded.Bolt, Color(0xFF8B5CF6)),
        CoreWidgetSpec("sys_18", "Find My", "Find My Device & connected gear", 2, 2, listOf(2 to 2, 4 to 2, 4 to 4), Icons.Rounded.Radar, Color(0xFF06B6D4)),
        CoreWidgetSpec("custom_11", "Home", "Smart home scenes & device toggles", 4, 2, listOf(2 to 2, 4 to 2, 4 to 4), Icons.Rounded.Home, Color(0xFFF59E0B)),
        CoreWidgetSpec("custom_2", "News", "Live RSS feeds from Settings", 4, 2, listOf(2 to 2, 4 to 2, 4 to 4), Icons.Rounded.Newspaper, Color(0xFFF43F5E)),
        CoreWidgetSpec("music_4", "Podcasts", "Podcast MediaSession & resume", 2, 2, listOf(2 to 2, 4 to 2), Icons.Rounded.Podcasts, Color(0xFFA855F7)),
        CoreWidgetSpec("custom_3", "Tips", "Interactive XOS 2.0 discovery tips", 2, 2, listOf(2 to 2, 4 to 2), Icons.Rounded.Lightbulb, Color(0xFF0EA5E9)),
        CoreWidgetSpec("comm_0", "Contacts", "Favorite contacts quick dial & SMS", 2, 2, listOf(2 to 2, 4 to 2, 4 to 4), Icons.Rounded.Contacts, Color(0xFF34D399)),
        CoreWidgetSpec("comm_3", "Mail", "Recent inbox alerts & quick compose", 4, 2, listOf(2 to 2, 4 to 2, 4 to 4), Icons.Rounded.Email, Color(0xFF3B82F6)),
        CoreWidgetSpec("sys_15", "Files", "Downloads & storage availability", 2, 2, listOf(2 to 2, 4 to 2, 4 to 4), Icons.Rounded.Folder, Color(0xFF60A5FA)),
        CoreWidgetSpec("ai", "AI Suggestions", "UsageStats + time-weighted apps", 2, 2, listOf(2 to 2, 4 to 1, 4 to 2), Icons.Rounded.AutoAwesome, Color(0xFF00E5FF)),
        CoreWidgetSpec("custom_15", "Sleep", "Bedtime schedule & Health Connect", 2, 2, listOf(2 to 2, 4 to 2), Icons.Rounded.Bedtime, Color(0xFF818CF8)),
        CoreWidgetSpec("custom_14", "Health", "Health Connect vitals & steps", 2, 2, listOf(2 to 2, 4 to 2), Icons.Rounded.Favorite, Color(0xFFF43F5E)),
        CoreWidgetSpec("custom_5", "Journal", "On This Day & daily reflection", 2, 2, listOf(2 to 2, 4 to 2, 4 to 4), Icons.Rounded.MenuBook, Color(0xFFC084FC)),
        CoreWidgetSpec("custom_0", "Search", "Quick app & web search bar", 4, 1, listOf(4 to 1, 4 to 2), Icons.Rounded.Search, Color(0xFF38BDF8)),
        CoreWidgetSpec("custom_20", "Compass", "Live hardware magnetometer heading", 2, 2, listOf(2 to 2, 4 to 2), Icons.Rounded.Explore, Color(0xFFEF4444)),
        CoreWidgetSpec("custom_6", "Smart Stack", "Swipeable context-aware widget stack", 2, 2, listOf(2 to 2, 4 to 2, 4 to 4), Icons.Rounded.ViewCarousel, Color(0xFF38BDF8)),
        CoreWidgetSpec("voidy_pulse", "Voidy Pulse", "Glanceable RAM, battery, FPS & status pill", 4, 1, listOf(4 to 1, 2 to 1, 4 to 2), Icons.Rounded.AutoAwesome, Color(0xFF00E5FF)),
        CoreWidgetSpec("solid_clock", "Perimeter Clock", "Bold minimal Liquid Glass square clock", 2, 2, listOf(2 to 2, 4 to 2), Icons.Rounded.Schedule, Color(0xFF93C5FD)),
        CoreWidgetSpec("sys_3", "Storage Ring", "Internal storage free space ring", 2, 2, listOf(2 to 2, 4 to 2), Icons.Rounded.Storage, Color(0xFF38BDF8)),
        CoreWidgetSpec("sys_4", "RAM Cleaner", "Live memory usage & 1-tap boost", 2, 2, listOf(2 to 2, 4 to 2), Icons.Rounded.Memory, Color(0xFF22C55E)),
        CoreWidgetSpec("sys_5", "CPU Load", "Real-time processor load gauge", 2, 2, listOf(2 to 2, 4 to 2), Icons.Rounded.Speed, Color(0xFFF59E0B)),
        CoreWidgetSpec("sys_7", "Network Speed", "Live Wi-Fi & 5G connection pulse", 2, 1, listOf(2 to 1, 4 to 1, 2 to 2), Icons.Rounded.NetworkCheck, Color(0xFF06B6D4)),
        CoreWidgetSpec("sys_12", "Refresh Rate", "Live display Hz readout", 2, 1, listOf(2 to 1, 2 to 2), Icons.Rounded.MonitorHeart, Color(0xFF10B981)),
        CoreWidgetSpec("sys_14", "Brightness Capsule", "Interactive Liquid Glass brightness bar", 4, 1, listOf(4 to 1, 2 to 1), Icons.Rounded.BrightnessHigh, Color(0xFFFACC15)),
        CoreWidgetSpec("sys_16", "Torch Toggle", "1-tap real hardware flashlight tile", 2, 1, listOf(2 to 1, 2 to 2), Icons.Rounded.FlashlightOn, Color(0xFFF97316)),
        CoreWidgetSpec("game_0", "XArena Hub", "Esports launcher & live FPS badge", 2, 2, listOf(2 to 2, 4 to 2), Icons.Rounded.SportsEsports, Color(0xFFEF4444))
    )
}

@Composable
internal fun WidgetPermissionPromptCard(
    title: String,
    explanation: String,
    buttonText: String,
    material: WidgetMaterial,
    accent: Color,
    onGrant: () -> Unit
) {
    val ink = rememberWidgetInk(material)
    Column(
        modifier = Modifier
            .fillMaxSize()
            .widgetMaterialSurface(material, 24.dp, rimAccent = accent)
            .padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(Icons.Rounded.LockOpen, null, tint = accent, modifier = Modifier.size(16.dp))
            Text(title, color = ink, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1)
        }
        Text(explanation, color = ink.copy(0.75f), fontSize = 10.5.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .clip(CircleShape)
                .background(accent.copy(0.24f))
                .border(0.8.dp, accent, CircleShape)
                .clickable { onGrant() },
            contentAlignment = Alignment.Center
        ) {
            Text(buttonText, color = ink, fontSize = 11.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun RealWeatherWidget(
    ui: Ui,
    instanceId: String,
    material: WidgetMaterial,
    modifier: Modifier = Modifier
) {
    val ctx = ui.act
    val tick by XosWidgetsDataHub.refreshTick.collectAsState()
    var data by remember { mutableStateOf<WeatherWidgetData?>(null) }
    var permGranted by remember { mutableStateOf(XosWidgetsDataHub.hasPermission(ctx, Manifest.permission.ACCESS_COARSE_LOCATION)) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        permGranted = ok
    }
    LaunchedEffect(tick, permGranted) {
        data = XosWidgetsDataHub.fetchWeather(ctx)
    }
    val ink = rememberWidgetInk(material)
    val subInk = ink.copy(0.72f)
    val weatherSky = Brush.verticalGradient(listOf(Color(0xFF1D4ED8), Color(0xFF0EA5E9)))

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .then(
                if (material == WidgetMaterial.SOLID) {
                    Modifier.clip(RoundedCornerShape(24.dp)).background(weatherSky)
                } else Modifier.widgetMaterialSurface(material, 24.dp, Color(0xFF38BDF8))
            )
            .clickable { ui.launch(AppEntry(OWN, "weather", "Weather", -1, 0)) }
            .padding(14.dp)
    ) {
        val isWide = maxWidth > 220.dp
        val isTall = maxHeight > 220.dp
        val d = data
        val displayInk = if (material == WidgetMaterial.SOLID) Color.White else ink
        val displaySub = if (material == WidgetMaterial.SOLID) Color.White.copy(0.82f) else subInk

        if (d == null) {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                Text(XosWidgetsDataHub.getSavedCity(ctx), color = displayInk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text("Fetching Open-Meteo…", color = displaySub, fontSize = 12.sp)
                if (!permGranted) {
                    Text(
                        "Tap here to use Location",
                        color = Color(0xFF7DD3FC),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { permLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION) }
                    )
                }
            }
        } else {
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.Top) {
                    Column(Modifier.weight(1f)) {
                        Text(d.city, color = displayInk, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("${d.tempC}°", color = displayInk, fontSize = if (isTall) 42.sp else 32.sp, fontWeight = FontWeight.Light)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Icon(Icons.Rounded.WbSunny, null, tint = Color(0xFFFACC15), modifier = Modifier.size(22.dp))
                        Text(d.condition, color = displayInk, fontSize = 11.5.sp, fontWeight = FontWeight.Medium)
                        Text("H:${d.highC}° L:${d.lowC}°", color = displaySub, fontSize = 10.5.sp)
                    }
                }
                if (isWide && d.hourly.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        d.hourly.take(5).forEach { pt ->
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(pt.label, color = displaySub, fontSize = 10.sp)
                                Text("${pt.tempC}°", color = displayInk, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                } else {
                    Text("Hum ${d.humidity}% • Wind ${d.windKmh} km/h", color = displaySub, fontSize = 10.5.sp, maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun RealCalendarWidget(
    ui: Ui,
    material: WidgetMaterial,
    modifier: Modifier = Modifier
) {
    val ctx = ui.act
    var granted by remember { mutableStateOf(XosWidgetsDataHub.hasPermission(ctx, Manifest.permission.READ_CALENDAR)) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    var events by remember { mutableStateOf<List<CalendarEventItem>>(emptyList()) }
    LaunchedEffect(granted) {
        if (granted) events = XosWidgetsDataHub.loadCalendarEvents(ctx)
    }
    if (!granted) {
        WidgetPermissionPromptCard(
            title = "Calendar",
            explanation = "Allow Calendar access to show upcoming meetings & schedule.",
            buttonText = "Allow Calendar",
            material = material,
            accent = Color(0xFFEF4444),
            onGrant = { permLauncher.launch(Manifest.permission.READ_CALENDAR) }
        )
        return
    }
    val ink = rememberWidgetInk(material)
    val subInk = ink.copy(0.68f)
    val cal = remember { Calendar.getInstance() }
    val dayName = remember { SimpleDateFormat("EEEE", Locale.getDefault()).format(cal.time).uppercase() }
    val dayNum = cal.get(Calendar.DAY_OF_MONTH)
    val timeFmt = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .widgetMaterialSurface(material, 24.dp, Color(0xFFEF4444))
            .clickable {
                runCatching {
                    ctx.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
            .padding(14.dp)
    ) {
        val isWide = maxWidth > 220.dp
        val isTall = maxHeight > 220.dp
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column {
                    Text(dayName, color = Color(0xFFEF4444), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                    Text("$dayNum", color = ink, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                }
                if (isWide) {
                    Text("${events.size} Upcoming", color = subInk, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                }
            }
            if (events.isEmpty()) {
                Text("No upcoming events", color = subInk, fontSize = 12.sp)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    events.take(if (isTall) 4 else if (isWide) 2 else 1).forEach { ev ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFFEF4444).copy(0.14f))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(ev.title, color = ink, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                            Spacer(Modifier.width(6.dp))
                            Text(timeFmt.format(Date(ev.startMs)), color = subInk, fontSize = 10.sp)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RealBatteriesWidget(
    ui: Ui,
    material: WidgetMaterial,
    modifier: Modifier = Modifier
) {
    val ctx = ui.act
    var pct by remember { mutableIntStateOf(85) }
    var charging by remember { mutableStateOf(false) }
    var btName by remember { mutableStateOf<String?>(null) }
    DisposableEffect(ctx) {
        val recv = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                intent ?: return
                val lvl = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                val sc = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
                if (lvl >= 0 && sc > 0) pct = (lvl * 100f / sc).toInt().coerceIn(0, 100)
                val st = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
                charging = st == BatteryManager.BATTERY_STATUS_CHARGING || st == BatteryManager.BATTERY_STATUS_FULL
            }
        }
        runCatching { ctx.registerReceiver(recv, IntentFilter(Intent.ACTION_BATTERY_CHANGED)) }
        runCatching {
            val bm = ctx.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            @SuppressLint("MissingPermission")
            val devs = if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || XosWidgetsDataHub.hasPermission(ctx, Manifest.permission.BLUETOOTH_CONNECT)) {
                bm?.adapter?.bondedDevices?.firstOrNull()
            } else null
            @SuppressLint("MissingPermission")
            btName = devs?.name
        }
        onDispose { runCatching { ctx.unregisterReceiver(recv) } }
    }
    val ink = rememberWidgetInk(material)
    val ringColor = if (pct <= 18) Color(0xFFFF3B30) else Color(0xFF34C759)

    Box(
        modifier = modifier
            .fillMaxSize()
            .widgetMaterialSurface(material, 24.dp, ringColor)
            .clickable { runCatching { ctx.startActivity(Intent(Intent.ACTION_POWER_USAGE_SUMMARY).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
            .padding(14.dp)
    ) {
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("BATTERIES", color = ringColor, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                if (charging) Icon(Icons.Rounded.Bolt, null, tint = ringColor, modifier = Modifier.size(16.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawArc(ink.copy(0.18f), 0f, 360f, false, style = Stroke(4.5.dp.toPx(), cap = StrokeCap.Round))
                        drawArc(ringColor, -90f, 360f * (pct / 100f), false, style = Stroke(4.5.dp.toPx(), cap = StrokeCap.Round))
                    }
                    Text("$pct%", color = ink, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
                Column {
                    Text(Build.MODEL ?: "Phone", color = ink, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text(if (charging) "Charging" else "Active • ${btName ?: "No BT audio"}", color = ink.copy(0.68f), fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun RealPhotosWidget(
    ui: Ui,
    material: WidgetMaterial,
    modifier: Modifier = Modifier,
    instanceId: String = "photo_0"
) {
    val ctx = ui.act
    val cfgVer by PhotosWidgetConfigStore.version.collectAsState()
    val legacyTick by XosWidgetsDataHub.refreshTick.collectAsState()
    val cfg = remember(ctx, instanceId, cfgVer) { PhotosWidgetConfigStore.get(ctx, instanceId) }
    val legacyUris = remember(legacyTick) { XosWidgetsDataHub.getPhotoUris(ctx) }
    val effectiveUris = if (cfg.uris.isNotEmpty()) cfg.uris else legacyUris
    var showConfig by remember { mutableStateOf(false) }

    val fallbackRes = remember {
        listOf(
            com.example.R.drawable.wp_bugatti_bolide_default,
            com.example.R.drawable.wp_tanjiro_clean,
            com.example.R.drawable.wp_mountain_sunset,
            com.example.R.drawable.img_voidui_flagship_wp,
            com.example.R.drawable.img_bugatti_white_wp,
            com.example.R.drawable.wp_giyu_overlook,
            com.example.R.drawable.wp_anime_forest,
            com.example.R.drawable.wp_aurora_nebula,
            com.example.R.drawable.wp_bronze_ribbon
        )
    }
    val poolSize = if (effectiveUris.isNotEmpty()) effectiveUris.size else fallbackRes.size
    var idx by remember(instanceId, cfg.currentIndex, poolSize) {
        mutableIntStateOf(cfg.currentIndex % poolSize.coerceAtLeast(1))
    }

    LaunchedEffect(instanceId, cfg.intervalSeconds, poolSize) {
        if (cfg.intervalSeconds > 0 && poolSize > 1) {
            val waitMs = (cfg.intervalSeconds.toLong() * 1000L).coerceAtLeast(1000L)
            while (true) {
                kotlinx.coroutines.delay(waitMs)
                idx = (idx + 1) % poolSize
            }
        }
    }

    val contentScale = if (cfg.cropToFill) ContentScale.Crop else ContentScale.Fit

    Box(
        modifier = modifier
            .fillMaxSize()
            .widgetMaterialSurface(material, cfg.cornerRadiusDp.dp, Color(0xFFEC4899))
            .combinedClickable(
                onClick = {
                    if (poolSize > 1) idx = (idx + 1) % poolSize
                },
                onLongClick = { showConfig = true }
            )
    ) {
        if (effectiveUris.isNotEmpty()) {
            AsyncImage(
                model = Uri.parse(effectiveUris[idx % effectiveUris.size]),
                contentDescription = "Memory photo",
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Image(
                painter = androidx.compose.ui.res.painterResource(fallbackRes[idx % fallbackRes.size]),
                contentDescription = "Photos widget",
                contentScale = contentScale,
                modifier = Modifier.fillMaxSize()
            )
        }
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(0.68f))))
                .padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val subtitle = buildString {
                if (effectiveUris.isEmpty()) append("Hold to configure") else append("Memories (${effectiveUris.size})")
                if (cfg.intervalSeconds > 0) append(" • ${cfg.intervalSeconds}s")
                if (cfg.changeOnBoot) append(" • Boot")
            }
            Text(
                text = subtitle,
                color = Color.White,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(Color.White.copy(0.22f))
                    .clickable { showConfig = true }
                    .padding(horizontal = 8.dp, vertical = 3.dp)
            ) {
                Text("⚙", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
        }
    }

    if (showConfig) {
        PhotosWidgetConfigDialog(
            instanceId = instanceId,
            fallbackDrawables = fallbackRes,
            onDismiss = { showConfig = false }
        )
    }
}

@Composable
fun RealRemindersWidget(
    ui: Ui,
    material: WidgetMaterial,
    modifier: Modifier = Modifier
) {
    val ctx = ui.act
    val tick by XosWidgetsDataHub.refreshTick.collectAsState()
    val items = remember(tick) { XosWidgetsDataHub.getReminders(ctx) }
    val ink = rememberWidgetInk(material)
    val accent = Color(0xFF3B82F6)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .widgetMaterialSurface(material, 24.dp, accent)
            .padding(12.dp)
    ) {
        val maxShow = if (maxHeight > 220.dp) 5 else 3
        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("REMINDERS", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text("${items.count { !it.done }}", color = ink, fontSize = 15.sp, fontWeight = FontWeight.Black)
            }
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                items.take(maxShow).forEach { r ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { XosWidgetsDataHub.toggleReminder(ctx, r.id) }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(15.dp)
                                .clip(CircleShape)
                                .background(if (r.done) accent else Color.Transparent)
                                .border(1.3.dp, if (r.done) accent else ink.copy(0.45f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (r.done) Icon(Icons.Rounded.Check, null, tint = Color.White, modifier = Modifier.size(10.dp))
                        }
                        Text(
                            text = r.text,
                            color = ink.copy(if (r.done) 0.45f else 0.92f),
                            fontSize = 11.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textDecoration = if (r.done) TextDecoration.LineThrough else TextDecoration.None
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun RealMapsWidget(
    ui: Ui,
    material: WidgetMaterial,
    modifier: Modifier = Modifier
) {
    val ctx = ui.act
    val tick by XosWidgetsDataHub.refreshTick.collectAsState()
    val homeAddr = remember(tick) { XosWidgetsDataHub.getMapAddress(ctx, "home").ifBlank { "Home" } }
    val workAddr = remember(tick) { XosWidgetsDataHub.getMapAddress(ctx, "work").ifBlank { "Work" } }
    val ink = rememberWidgetInk(material)
    val accent = Color(0xFF10B981)

    Column(
        modifier = modifier
            .fillMaxSize()
            .widgetMaterialSurface(material, 24.dp, accent)
            .padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("MAPS", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Icon(Icons.Rounded.Map, null, tint = accent, modifier = Modifier.size(16.dp))
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("Home" to homeAddr, "Work" to workAddr).forEach { (lbl, addr) ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(0.14f))
                        .clickable {
                            val q = Uri.encode(addr)
                            runCatching {
                                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0?q=$q")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        }
                        .padding(horizontal = 9.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(lbl, color = ink, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                    Text(addr, color = ink.copy(0.72f), fontSize = 10.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
fun RealStocksWidget(
    ui: Ui,
    material: WidgetMaterial,
    modifier: Modifier = Modifier
) {
    val ctx = ui.act
    val tick by XosWidgetsDataHub.refreshTick.collectAsState()
    var quotes by remember { mutableStateOf<List<StockQuoteItem>>(emptyList()) }
    var statusMsg by remember { mutableStateOf<String?>("Loading quotes…") }
    LaunchedEffect(tick) {
        val (res, msg) = XosWidgetsDataHub.fetchStocks(ctx)
        quotes = res
        statusMsg = msg
    }
    val ink = rememberWidgetInk(material)
    val accent = Color(0xFF14B8A6)

    Column(
        modifier = modifier
            .fillMaxSize()
            .widgetMaterialSurface(material, 24.dp, accent)
            .padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("STOCKS", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Icon(Icons.Rounded.ShowChart, null, tint = accent, modifier = Modifier.size(16.dp))
        }
        if (quotes.isEmpty()) {
            Column {
                Text(statusMsg ?: "No endpoint configured", color = ink.copy(0.78f), fontSize = 11.sp, maxLines = 3)
                Text("Tickers: ${XosWidgetsDataHub.getStockTickers(ctx).joinToString(", ")}", color = accent, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                quotes.take(3).forEach { q ->
                    val up = q.changePct >= 0.0
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(q.symbol, color = ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(String.format("%.2f", q.price), color = ink, fontSize = 11.5.sp)
                            Text(
                                String.format("%+.1f%%", q.changePct),
                                color = if (up) Color(0xFF22C55E) else Color(0xFFEF4444),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun RealFitnessWidget(
    ui: Ui,
    material: WidgetMaterial,
    modifier: Modifier = Modifier
) {
    val ctx = ui.act
    var permOk by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
                XosWidgetsDataHub.hasPermission(ctx, Manifest.permission.ACTIVITY_RECOGNITION)
        )
    }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permOk = it }
    var steps by remember { mutableIntStateOf(0) }

    DisposableEffect(ctx, permOk) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val stepSensor = if (permOk) sm?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) else null
        var baseline = -1f
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                val total = event?.values?.firstOrNull() ?: return
                if (baseline < 0f) baseline = total
                steps = (total - baseline).toInt().coerceAtLeast(0)
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        if (stepSensor != null) {
            runCatching { sm?.registerListener(listener, stepSensor, SensorManager.SENSOR_DELAY_NORMAL) }
        }
        onDispose { runCatching { sm?.unregisterListener(listener) } }
    }

    if (!permOk) {
        WidgetPermissionPromptCard(
            title = "Fitness",
            explanation = "Allow Activity Recognition to read live hardware step counter.",
            buttonText = "Allow Activity",
            material = material,
            accent = Color(0xFF22C55E),
            onGrant = {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    permLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                }
            }
        )
        return
    }

    val ink = rememberWidgetInk(material)
    val accent = Color(0xFF22C55E)
    val goal = 10000f
    Column(
        modifier = modifier
            .fillMaxSize()
            .widgetMaterialSurface(material, 24.dp, accent)
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("FITNESS", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Icon(Icons.Rounded.DirectionsRun, null, tint = accent, modifier = Modifier.size(16.dp))
        }
        Text("$steps steps", color = ink, fontSize = 20.sp, fontWeight = FontWeight.Black)
        Column {
            LinearProgressIndicator(
                progress = { (steps / goal).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(CircleShape),
                color = accent,
                trackColor = ink.copy(0.18f)
            )
            Spacer(Modifier.height(3.dp))
            Text("${(steps * 0.04f).toInt()} kcal • Goal 10k", color = ink.copy(0.68f), fontSize = 10.sp)
        }
    }
}

@Composable
fun RealScreenTimeWidget(
    ui: Ui,
    material: WidgetMaterial,
    modifier: Modifier = Modifier
) {
    val ctx = ui.act
    var hasAccess by remember { mutableStateOf(XosWidgetsDataHub.hasUsageStatsAccess(ctx)) }
    var totalMin by remember { mutableIntStateOf(0) }
    var topApps by remember { mutableStateOf<List<ScreenTimeAppItem>>(emptyList()) }
    LaunchedEffect(hasAccess) {
        hasAccess = XosWidgetsDataHub.hasUsageStatsAccess(ctx)
        if (hasAccess) {
            val (t, list) = XosWidgetsDataHub.loadScreenTimeTopApps(ctx)
            totalMin = t
            topApps = list
        }
    }
    if (!hasAccess) {
        WidgetPermissionPromptCard(
            title = "Screen Time",
            explanation = "Grant Usage Access to show real daily Screen Time & app totals.",
            buttonText = "Grant Usage Access",
            material = material,
            accent = Color(0xFF6366F1),
            onGrant = {
                runCatching { ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
        )
        return
    }
    val ink = rememberWidgetInk(material)
    val accent = Color(0xFF6366F1)
    Column(
        modifier = modifier
            .fillMaxSize()
            .widgetMaterialSurface(material, 24.dp, accent)
            .clickable {
                runCatching { ctx.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            .padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            Text("SCREEN TIME", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text("${totalMin / 60}h ${totalMin % 60}m", color = ink, fontSize = 15.sp, fontWeight = FontWeight.Bold)
        }
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            if (topApps.isEmpty()) {
                Text("No usage recorded yet today", color = ink.copy(0.65f), fontSize = 11.sp)
            } else {
                topApps.take(3).forEach { a ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(a.label, color = ink, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text("${a.minutes}m", color = ink.copy(0.7f), fontSize = 10.5.sp)
                    }
                }
            }
        }
    }
}

@Composable
fun RealNewsWidget(
    ui: Ui,
    material: WidgetMaterial,
    modifier: Modifier = Modifier
) {
    val ctx = ui.act
    val tick by XosWidgetsDataHub.refreshTick.collectAsState()
    var headlines by remember { mutableStateOf<List<RssHeadline>>(emptyList()) }
    LaunchedEffect(tick) {
        headlines = XosWidgetsDataHub.fetchRssNews(ctx)
    }
    val ink = rememberWidgetInk(material)
    val accent = Color(0xFFF43F5E)

    Column(
        modifier = modifier
            .fillMaxSize()
            .widgetMaterialSurface(material, 24.dp, accent)
            .padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("TOP STORIES", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Icon(Icons.Rounded.Newspaper, null, tint = accent, modifier = Modifier.size(16.dp))
        }
        if (headlines.isEmpty()) {
            Text("Loading RSS feeds (configure in Settings → Stocks & News)…", color = ink.copy(0.7f), fontSize = 11.sp, maxLines = 3)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                headlines.take(2).forEach { h ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable {
                                if (h.link.isNotBlank()) {
                                    runCatching { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(h.link)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                                }
                            }
                            .padding(vertical = 2.dp)
                    ) {
                        Text(h.title, color = ink, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(h.source, color = accent, fontSize = 9.5.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
fun RealContactsWidget(
    ui: Ui,
    material: WidgetMaterial,
    modifier: Modifier = Modifier
) {
    val ctx = ui.act
    var permOk by remember { mutableStateOf(XosWidgetsDataHub.hasPermission(ctx, Manifest.permission.READ_CONTACTS)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { permOk = it }
    var contacts by remember { mutableStateOf<List<FavoriteContactItem>>(emptyList()) }
    LaunchedEffect(permOk) {
        if (permOk) contacts = XosWidgetsDataHub.loadFavoriteContacts(ctx)
    }
    if (!permOk) {
        WidgetPermissionPromptCard(
            title = "Contacts",
            explanation = "Allow Contacts access to show your starred favorites with 1-tap dial.",
            buttonText = "Allow Contacts",
            material = material,
            accent = Color(0xFF34D399),
            onGrant = { launcher.launch(Manifest.permission.READ_CONTACTS) }
        )
        return
    }
    val ink = rememberWidgetInk(material)
    val accent = Color(0xFF34D399)
    Column(
        modifier = modifier
            .fillMaxSize()
            .widgetMaterialSurface(material, 24.dp, accent)
            .padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("FAVORITES", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Icon(Icons.Rounded.Contacts, null, tint = accent, modifier = Modifier.size(16.dp))
        }
        if (contacts.isEmpty()) {
            Text("No starred contacts found", color = ink.copy(0.68f), fontSize = 11.sp)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                contacts.take(3).forEach { c ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(accent.copy(0.14f))
                            .clickable {
                                runCatching {
                                    ctx.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:${Uri.encode(c.number)}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }
                            }
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(c.name, color = ink, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, modifier = Modifier.weight(1f))
                        Icon(Icons.Rounded.Call, null, tint = accent, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
    }
}

@Composable
fun RealCompassWidget(
    ui: Ui,
    material: WidgetMaterial,
    modifier: Modifier = Modifier
) {
    val ctx = ui.act
    var azimuthDeg by remember { mutableFloatStateOf(0f) }

    DisposableEffect(ctx) {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val accel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val mag = sm?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)
        val gravity = FloatArray(3)
        val geo = FloatArray(3)
        var hasG = false
        var hasM = false
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                event ?: return
                when (event.sensor.type) {
                    Sensor.TYPE_ACCELEROMETER -> { System.arraycopy(event.values, 0, gravity, 0, 3); hasG = true }
                    Sensor.TYPE_MAGNETIC_FIELD -> { System.arraycopy(event.values, 0, geo, 0, 3); hasM = true }
                }
                if (hasG && hasM) {
                    val r = FloatArray(9)
                    val i = FloatArray(9)
                    if (SensorManager.getRotationMatrix(r, i, gravity, geo)) {
                        val orient = FloatArray(3)
                        SensorManager.getOrientation(r, orient)
                        azimuthDeg = ((Math.toDegrees(orient[0].toDouble()).toFloat() + 360f) % 360f)
                    }
                }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }
        if (accel != null && mag != null) {
            runCatching {
                sm?.registerListener(listener, accel, SensorManager.SENSOR_DELAY_UI)
                sm?.registerListener(listener, mag, SensorManager.SENSOR_DELAY_UI)
            }
        }
        onDispose { runCatching { sm?.unregisterListener(listener) } }
    }

    val cardinal = remember(azimuthDeg.toInt()) {
        val dirs = listOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")
        dirs[((azimuthDeg + 22.5f) / 45f).toInt() % 8]
    }
    val ink = rememberWidgetInk(material)
    val accent = Color(0xFFEF4444)

    Column(
        modifier = modifier
            .fillMaxSize()
            .widgetMaterialSurface(material, 24.dp, accent)
            .clickable { ui.launch(AppEntry(OWN, "compass", "Compass", -1, 0)) }
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("COMPASS", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text("${azimuthDeg.roundToInt()}° $cardinal", color = ink, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
        Canvas(Modifier.size(64.dp)) {
            val r = size.minDimension * 0.45f
            drawCircle(ink.copy(0.24f), r, style = Stroke(2.dp.toPx()))
            rotate(-azimuthDeg) {
                val needle = Path().apply {
                    moveTo(center.x, center.y - r * 0.85f)
                    lineTo(center.x + 5.dp.toPx(), center.y)
                    lineTo(center.x - 5.dp.toPx(), center.y)
                    close()
                }
                drawPath(needle, accent)
                drawCircle(ink, 4.dp.toPx())
            }
        }
    }
}

@Composable
fun RealShortcutsWidget(
    ui: Ui,
    material: WidgetMaterial,
    modifier: Modifier = Modifier
) {
    val ctx = ui.act
    val ink = rememberWidgetInk(material)
    val accent = Color(0xFF8B5CF6)
    val actions = listOf(
        Triple("Torch", Icons.Rounded.FlashlightOn) { Torch.toggle(ctx) },
        Triple("Timer", Icons.Rounded.Timer) { DynamicBarLiveSignals.startStopwatch(); DynamicBarController.revealDeck() },
        Triple("Dial", Icons.Rounded.Call) { runCatching { ctx.startActivity(Intent(Intent.ACTION_DIAL).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } },
        Triple("Jarvis", Icons.Rounded.AutoAwesome) { ui.launch(AppEntry(OWN, "settings", "Settings", -1, 0)) }
    )
    Column(
        modifier = modifier
            .fillMaxSize()
            .widgetMaterialSurface(material, 24.dp, accent)
            .padding(12.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text("SHORTCUTS", color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            actions.forEach { (lbl, ic, act) ->
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(0.20f))
                        .clickable { act() }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(ic, lbl, tint = ink, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.height(3.dp))
                    Text(lbl, color = ink, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
    }
}

@Composable
fun RealTipsAndMiscWidget(
    kindId: String,
    ui: Ui,
    material: WidgetMaterial,
    modifier: Modifier = Modifier
) {
    val ctx = ui.act
    val ink = rememberWidgetInk(material)
    val notifs by NotifStore.items.collectAsState()
    val dynState by DynamicBarController.state.collectAsState()

    val (badgeTitle, accent, mainTitle, bodyText, onClickAction) = remember(kindId, notifs, dynState) {
        when (kindId) {
            "comm_3" -> { // Mail
                val mailN = notifs.firstOrNull {
                    it.pkg.contains("gm", true) || it.pkg.contains("mail", true) || it.pkg.contains("outlook", true)
                }
                ListTuple(
                    "MAIL", Color(0xFF3B82F6),
                    mailN?.title?.ifBlank { "New Email" } ?: "Inbox Ready",
                    mailN?.text?.ifBlank { "Tap to compose" } ?: "No unread mail notifications • Tap to compose"
                ) {
                    val launch = mailN?.pi
                    if (launch != null) runCatching { launch.send() }
                    else runCatching { ctx.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
            }
            "music_4" -> { // Podcasts
                val pod = dynState.cards.firstOrNull { it.kind == BarKind.MEDIA }
                ListTuple(
                    "PODCASTS", Color(0xFFA855F7),
                    pod?.title ?: "Up Next",
                    pod?.subtitle ?: "Start any podcast app to sync playback"
                ) { pod?.onPrimaryAction?.invoke() ?: ui.launch(AppEntry(OWN, "recorder", "Recorder", -1, 0)) }
            }
            "sys_15" -> { // Files
                val st = StatFs(Environment.getDataDirectory().path)
                val freeGb = (st.availableBytes / (1024f * 1024f * 1024f)).roundToInt()
                val totalGb = (st.totalBytes / (1024f * 1024f * 1024f)).roundToInt()
                ListTuple(
                    "FILES", Color(0xFF60A5FA),
                    "$freeGb GB Free",
                    "of $totalGb GB internal • Tap to browse Files"
                ) { ui.launch(AppEntry(OWN, "files", "Files", -1, 0)) }
            }
            "sys_18" -> { // Find My
                ListTuple(
                    "FIND MY", Color(0xFF06B6D4),
                    Build.MODEL ?: "This Device",
                    "Ready • Tap to open Find My Device"
                ) {
                    val fmd = ctx.packageManager.getLaunchIntentForPackage("com.google.android.apps.adm")
                    if (fmd != null) runCatching { ctx.startActivity(fmd.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    else runCatching { ctx.startActivity(Intent(Settings.ACTION_SECURITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
            }
            "custom_11" -> { // Home
                ListTuple(
                    "HOME", Color(0xFFF59E0B),
                    if (Torch.on) "Torch ON • Night Ready" else "All Scenes Ready",
                    "Tap to open Smart Home / Toggle scene"
                ) {
                    val gh = ctx.packageManager.getLaunchIntentForPackage("com.google.android.apps.chromecast.app")
                    if (gh != null) runCatching { ctx.startActivity(gh.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    else Torch.toggle(ctx)
                }
            }
            "custom_15", "custom_14" -> { // Sleep / Health
                val am = ctx.getSystemService(Context.ALARM_SERVICE) as? AlarmManager
                val nextAlarm = runCatching { am?.nextAlarmClock?.triggerTime }.getOrNull()
                val alarmTxt = nextAlarm?.let { SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(it)) } ?: "No alarm set"
                val hcInstalled = XosWidgetsDataHub.isHealthConnectAvailable(ctx)
                ListTuple(
                    if (kindId == "custom_15") "SLEEP" else "HEALTH",
                    if (kindId == "custom_15") Color(0xFF818CF8) else Color(0xFFF43F5E),
                    if (kindId == "custom_15") "Next Wake: $alarmTxt" else if (hcInstalled) "Health Connect Active" else "Health Ready",
                    if (hcInstalled) "Tap to view Health Connect data" else "Install Health Connect or view Clock alarms"
                ) {
                    val hcIntent = ctx.packageManager.getLaunchIntentForPackage("com.google.android.apps.healthdata")
                    if (hcIntent != null) runCatching { ctx.startActivity(hcIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                    else ui.launch(AppEntry(OWN, "clock", "Clock", -1, 0))
                }
            }
            "custom_5" -> { // Journal
                ListTuple(
                    "JOURNAL", Color(0xFFC084FC),
                    "On This Day",
                    "What stood out most today? Tap to write"
                ) { ui.launch(AppEntry(OWN, "notes", "Notes", -1, 0)) }
            }
            else -> { // Tips
                ListTuple(
                    "XOS 2.0 TIPS", Color(0xFF0EA5E9),
                    "Drop widgets to stack",
                    "Drag any widget onto another to create a Smart Stack"
                ) { ui.launch(AppEntry(OWN, "settings", "Settings", -1, 0)) }
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .widgetMaterialSurface(material, 24.dp, accent)
            .clickable { onClickAction() }
            .padding(14.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(badgeTitle, color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(mainTitle, color = ink, fontSize = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(bodyText, color = ink.copy(0.72f), fontSize = 11.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

private data class ListTuple(
    val badge: String,
    val accent: Color,
    val title: String,
    val body: String,
    val onClick: () -> Unit
)
