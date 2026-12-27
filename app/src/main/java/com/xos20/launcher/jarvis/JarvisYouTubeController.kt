package com.xos20.launcher.jarvis

import android.content.Context
import android.content.Intent
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import com.squareup.moshi.Moshi
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.ln
import kotlin.math.max

enum class YouTubeIntentAction {
    PLAY_BEST,
    SEARCH_ONLY,
    OPEN_DIRECT_URL
}

data class YouTubePlan(
    val action: YouTubeIntentAction,
    val rawInput: String,
    val cleanQuery: String,
    val directVideoId: String?,
    val channelHint: String? = null
)

data class YouTubeCandidate(
    val videoId: String,
    val title: String,
    val channel: String,
    val durationText: String = "",
    val viewCountText: String = "",
    val isLive: Boolean = false,
    val isShort: Boolean = false,
    val initialRank: Int = 0
)

sealed interface YouTubeSearchResult {
    data class Success(val candidates: List<YouTubeCandidate>) : YouTubeSearchResult
    data class Failure(val reason: String) : YouTubeSearchResult
}

data class ScoredYouTubeCandidate(
    val candidate: YouTubeCandidate,
    val score: Float,
    val matchReasons: List<String>
)

sealed interface YouTubeRankingOutcome {
    data object Empty : YouTubeRankingOutcome
    data class Confident(
        val top: ScoredYouTubeCandidate,
        val alternatives: List<ScoredYouTubeCandidate>
    ) : YouTubeRankingOutcome

    data class Ambiguous(
        val top: ScoredYouTubeCandidate,
        val alternatives: List<ScoredYouTubeCandidate>,
        val reason: String
    ) : YouTubeRankingOutcome
}

sealed interface YouTubePlanResolution {
    data class Direct(val plan: YouTubePlan, val videoId: String) : YouTubePlanResolution
    data class Ranked(val plan: YouTubePlan, val ranking: YouTubeRankingOutcome) : YouTubePlanResolution
    data class SearchError(val plan: YouTubePlan, val reason: String) : YouTubePlanResolution
}

object JarvisYouTubeController {

    private val VIDEO_ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")
    private val URL_V_PARAM_REGEX = Regex("""[?&]v=([A-Za-z0-9_-]{11})(?:[&#]|$)""")
    private val URL_PATH_ID_REGEX = Regex(
        """(?:youtu\.be/|youtube\.com/(?:shorts|live|embed|v)/|vnd\.youtube:(?://)?)([A-Za-z0-9_-]{11})(?:[?&#/]|$)""",
        RegexOption.IGNORE_CASE
    )
    private val STOPWORDS = setOf(
        "the", "a", "an", "on", "in", "for", "of", "to", "and", "or", "youtube", "yt", "video", "song", "play", "search"
    )

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    /**
     * Pure-JVM extractor for direct YouTube URLs / deep links / explicit video IDs.
     */
    fun extractYouTubeVideoId(input: String, allowBareId: Boolean = false): String? {
        val trimmed = input.trim().trim('"', '\'', '<', '>')
        if (trimmed.isEmpty()) return null
        if (allowBareId && VIDEO_ID_REGEX.matches(trimmed)) {
            return trimmed
        }
        val lower = trimmed.lowercase(Locale.US)
        val looksLikeYouTubeLink = lower.contains("youtube.com") ||
            lower.contains("youtu.be") ||
            lower.startsWith("vnd.youtube:")
        if (!looksLikeYouTubeLink) return null

        URL_PATH_ID_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { id ->
            if (VIDEO_ID_REGEX.matches(id)) return id
        }
        URL_V_PARAM_REGEX.find(trimmed)?.groupValues?.getOrNull(1)?.let { id ->
            if (VIDEO_ID_REGEX.matches(id)) return id
        }
        return null
    }

    /**
     * Pure-JVM intent planner normalizing queries, explicit video IDs, and requested actions.
     */
    fun planFromArgsOrPrompt(
        queryOrUrl: String,
        actionArg: String = "play",
        channelHint: String = "",
        confirmedVideoId: String = ""
    ): YouTubePlan {
        val cleanHint = channelHint.trim().takeIf { it.isNotEmpty() }
        val verifiedConfirmedId = extractYouTubeVideoId(confirmedVideoId, allowBareId = true)
        if (verifiedConfirmedId != null) {
            return YouTubePlan(
                action = YouTubeIntentAction.OPEN_DIRECT_URL,
                rawInput = queryOrUrl,
                cleanQuery = stripYouTubeFiller(queryOrUrl).ifBlank { verifiedConfirmedId },
                directVideoId = verifiedConfirmedId,
                channelHint = cleanHint
            )
        }
        val urlVideoId = extractYouTubeVideoId(queryOrUrl, allowBareId = false)
        if (urlVideoId != null) {
            return YouTubePlan(
                action = YouTubeIntentAction.OPEN_DIRECT_URL,
                rawInput = queryOrUrl,
                cleanQuery = urlVideoId,
                directVideoId = urlVideoId,
                channelHint = cleanHint
            )
        }
        val normalizedAction = when (actionArg.trim().lowercase(Locale.US)) {
            "search", "find", "list" -> YouTubeIntentAction.SEARCH_ONLY
            "open", "play" -> YouTubeIntentAction.PLAY_BEST
            else -> YouTubeIntentAction.PLAY_BEST
        }
        val cleaned = stripYouTubeFiller(queryOrUrl)
        return YouTubePlan(
            action = normalizedAction,
            rawInput = queryOrUrl,
            cleanQuery = cleaned.ifBlank { queryOrUrl.trim() },
            directVideoId = null,
            channelHint = cleanHint
        )
    }

    internal fun stripYouTubeFiller(raw: String): String {
        return raw.trim()
            .replace(Regex("""(?i)\b(?:please|can you|could you)\b"""), " ")
            .replace(Regex("""(?i)^(?:open youtube and play|play|watch|search youtube for|search on youtube for|search youtube|find on youtube|open)\s+"""), " ")
            .replace(Regex("""(?i)\s+(?:on youtube|in youtube|from youtube|via youtube)$"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    /**
     * Extracts balanced JSON object for YouTube's `ytInitialData` payload from HTML.
     */
    fun parseYtInitialDataJson(html: String): String? {
        if (html.isBlank()) return null
        val markers = listOf(
            "var ytInitialData =",
            "window[\"ytInitialData\"] =",
            "window['ytInitialData'] =",
            "ytInitialData ="
        )
        var jsonStart = -1
        for (marker in markers) {
            val idx = html.indexOf(marker)
            if (idx >= 0) {
                val braceIdx = html.indexOf('{', idx + marker.length)
                if (braceIdx >= 0 && braceIdx - idx < 80) {
                    jsonStart = braceIdx
                    break
                }
            }
        }
        if (jsonStart < 0) return null

        var depth = 0
        var inString = false
        var escaped = false
        for (i in jsonStart until html.length) {
            val ch = html[i]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (ch == '\\') {
                    escaped = true
                } else if (ch == '"') {
                    inString = false
                }
                continue
            }
            when (ch) {
                '"' -> inString = true
                '{' -> depth++
                '}' -> {
                    depth--
                    if (depth == 0) {
                        return html.substring(jsonStart, i + 1)
                    }
                }
            }
        }
        return null
    }

    private val moshiAnyAdapter by lazy {
        Moshi.Builder().build().adapter<Any>(Any::class.java)
    }

    /**
     * Recursively extracts real `videoRenderer` entries from parsed `ytInitialData` JSON.
     */
    fun parseYouTubeCandidatesFromInitialData(jsonText: String, maxResults: Int = 8): List<YouTubeCandidate> {
        if (jsonText.isBlank()) return emptyList()
        val root = runCatching { moshiAnyAdapter.fromJson(jsonText) }.getOrNull() ?: return emptyList()
        val out = mutableListOf<YouTubeCandidate>()
        val seenIds = mutableSetOf<String>()

        fun walk(node: Any?) {
            if (out.size >= maxResults || node == null) return
            when (node) {
                is Map<*, *> -> {
                    val renderer = node["videoRenderer"] as? Map<*, *>
                    if (renderer != null) {
                        val candidate = parseVideoRenderer(renderer, out.size)
                        if (candidate != null && seenIds.add(candidate.videoId)) {
                            out.add(candidate)
                        }
                    }
                    if (out.size >= maxResults) return
                    for ((key, value) in node) {
                        if (key == "videoRenderer") continue
                        walk(value)
                        if (out.size >= maxResults) return
                    }
                }
                is List<*> -> {
                    for (item in node) {
                        walk(item)
                        if (out.size >= maxResults) return
                    }
                }
            }
        }

        walk(root)
        return out
    }

    private fun parseVideoRenderer(obj: Map<*, *>, rankIndex: Int): YouTubeCandidate? {
        val videoId = (obj["videoId"] as? String)?.trim().orEmpty()
        if (!VIDEO_ID_REGEX.matches(videoId)) return null
        val title = readTextField(obj["title"] as? Map<*, *>).ifBlank { return null }
        val channel = readTextField(obj["ownerText"] as? Map<*, *>)
            .ifBlank { readTextField(obj["longBylineText"] as? Map<*, *>) }
            .ifBlank { readTextField(obj["shortBylineText"] as? Map<*, *>) }
            .ifBlank { "YouTube Creator" }
        val duration = readTextField(obj["lengthText"] as? Map<*, *>)
        val views = readTextField(obj["shortViewCountText"] as? Map<*, *>)
            .ifBlank { readTextField(obj["viewCountText"] as? Map<*, *>) }

        val navUrl = (((obj["navigationEndpoint"] as? Map<*, *>)
            ?.get("commandMetadata") as? Map<*, *>)
            ?.get("webCommandMetadata") as? Map<*, *>)
            ?.get("url") as? String ?: ""
        val isShort = navUrl.contains("/shorts/", ignoreCase = true)

        var isLive = duration.equals("LIVE", ignoreCase = true)
        val badges = obj["badges"] as? List<*>
        if (!isLive && badges != null) {
            for (badge in badges) {
                val label = ((badge as? Map<*, *>)
                    ?.get("metadataBadgeRenderer") as? Map<*, *>)
                    ?.get("label") as? String ?: ""
                if (label.contains("LIVE", ignoreCase = true)) {
                    isLive = true
                    break
                }
            }
        }

        return YouTubeCandidate(
            videoId = videoId,
            title = title,
            channel = channel,
            durationText = duration,
            viewCountText = views,
            isLive = isLive,
            isShort = isShort,
            initialRank = rankIndex
        )
    }

    private fun readTextField(obj: Map<*, *>?): String {
        if (obj == null) return ""
        val simple = (obj["simpleText"] as? String)?.trim().orEmpty()
        if (simple.isNotEmpty()) return simple
        val runs = obj["runs"] as? List<*> ?: return ""
        val sb = StringBuilder()
        for (item in runs) {
            val part = ((item as? Map<*, *>)?.get("text") as? String).orEmpty()
            sb.append(part)
        }
        return sb.toString().trim()
    }

    /**
     * Multi-factor deterministic candidate ranking with ambiguity detection.
     */
    fun rankYouTubeCandidates(
        query: String,
        candidates: List<YouTubeCandidate>,
        channelHint: String? = null
    ): YouTubeRankingOutcome {
        if (candidates.isEmpty()) return YouTubeRankingOutcome.Empty
        val normQuery = normalizeText(query)
        val queryTokens = tokenizeMeaningful(normQuery)
        val hintLower = normalizeText(channelHint.orEmpty())
        val queryWantsShort = normQuery.contains("short") || normQuery.contains("reel")
        val queryWantsLive = normQuery.contains("live") || normQuery.contains("stream")

        val scored = candidates.map { c ->
            val reasons = mutableListOf<String>()
            val normTitle = normalizeText(c.title)
            val normChannel = normalizeText(c.channel)
            var score = 0f

            // 1. Exact or strong title substring match
            if (normQuery.isNotEmpty()) {
                if (normTitle == normQuery) {
                    score += 0.34f
                    reasons.add("exact title")
                } else if (normTitle.contains(normQuery)) {
                    score += 0.22f
                    reasons.add("phrase match")
                }
            }

            // 2. Meaningful token coverage in title + channel
            if (queryTokens.isNotEmpty()) {
                val combinedTokens = (normTitle + " " + normChannel).split(' ').toSet()
                val titleTokens = normTitle.split(' ').toSet()
                val matchedTitle = queryTokens.count { t -> titleTokens.any { it == t || it.contains(t) } }
                val matchedAny = queryTokens.count { t -> combinedTokens.any { it == t || it.contains(t) } }
                val coverage = (matchedTitle * 0.85f + matchedAny * 0.15f) / queryTokens.size.toFloat()
                score += coverage * 0.46f
                if (matchedTitle == queryTokens.size) reasons.add("all keywords")
            } else {
                score += 0.25f
            }

            // 3. Explicit channel hint or query mentioning creator
            if (hintLower.isNotEmpty() && (normChannel.contains(hintLower) || hintLower.contains(normChannel))) {
                score += 0.22f
                reasons.add("channel match")
            } else if (normChannel.length >= 3 && normQuery.contains(normChannel)) {
                score += 0.14f
                reasons.add("creator in query")
            }

            // 4. YouTube search relevance prior
            val rankPrior = max(0f, 0.14f - c.initialRank * 0.018f)
            score += rankPrior

            // 5. Log popularity bonus
            val views = parseCompactViewCount(c.viewCountText)
            if (views > 0L) {
                val popBonus = (ln(views.toDouble() + 1.0) / ln(1_000_000_000.0)).toFloat().coerceIn(0f, 1f) * 0.06f
                score += popBonus
            }

            // 6. Format fit adjustment
            if (c.isShort && !queryWantsShort) score -= 0.08f
            if (c.isLive && !queryWantsLive) score -= 0.03f

            ScoredYouTubeCandidate(
                candidate = c,
                score = score.coerceIn(0f, 1.25f),
                matchReasons = reasons
            )
        }.sortedByDescending { it.score }

        val top = scored.first()
        val alts = scored.take(4)
        if (scored.size == 1) {
            return YouTubeRankingOutcome.Confident(top, alts)
        }
        val second = scored[1]
        val margin = top.score - second.score
        val isGenericShortQuery = queryTokens.size <= 1 && hintLower.isEmpty()
        val ambiguous = (margin < 0.065f && top.score < 0.92f) ||
            (top.score < 0.52f) ||
            (isGenericShortQuery && margin < 0.12f)

        return if (ambiguous) {
            val reason = when {
                top.score < 0.52f -> "Low keyword confidence for top result"
                isGenericShortQuery -> "Broad single-term YouTube query has close matches"
                else -> "Top two results scored closely (${"%.2f".format(top.score)} vs ${"%.2f".format(second.score)})"
            }
            YouTubeRankingOutcome.Ambiguous(top, alts, reason)
        } else {
            YouTubeRankingOutcome.Confident(top, alts)
        }
    }

    internal fun parseCompactViewCount(raw: String): Long {
        val clean = raw.lowercase(Locale.US)
            .replace("views", "")
            .replace("view", "")
            .replace(",", "")
            .trim()
        if (clean.isEmpty()) return 0L
        val m = Regex("""([\d.]+)\s*([kmb])?""").find(clean) ?: return 0L
        val num = m.groupValues[1].toDoubleOrNull() ?: return 0L
        val mult = when (m.groupValues[2]) {
            "k" -> 1_000.0
            "m" -> 1_000_000.0
            "b" -> 1_000_000_000.0
            else -> 1.0
        }
        return (num * mult).toLong().coerceAtLeast(0L)
    }

    private fun normalizeText(raw: String): String {
        return raw.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun tokenizeMeaningful(norm: String): List<String> {
        if (norm.isBlank()) return emptyList()
        val all = norm.split(' ').filter { it.isNotBlank() }
        val filtered = all.filter { it !in STOPWORDS && it.length >= 2 }
        return filtered.ifEmpty { all }
    }

    /**
     * Real network YouTube search via YouTube's public search endpoint.
     * Never invents fake/mock results when offline or unparseable.
     */
    suspend fun searchYouTubeReal(query: String, maxResults: Int = 8): YouTubeSearchResult = withContext(Dispatchers.IO) {
        val clean = query.trim()
        if (clean.isEmpty()) {
            return@withContext YouTubeSearchResult.Failure("Search query is empty.")
        }
        val encoded = runCatching { URLEncoder.encode(clean, "UTF-8") }.getOrDefault(clean)
        val url = "https://www.youtube.com/results?search_query=$encoded&hl=en&gl=US"
        val request = Request.Builder()
            .url(url)
            .header(
                "User-Agent",
                "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
            )
            .header("Accept-Language", "en-US,en;q=0.9")
            .get()
            .build()

        runCatching {
            httpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@use YouTubeSearchResult.Failure("YouTube returned HTTP ${resp.code}.")
                }
                val html = resp.body?.string().orEmpty()
                if (html.isBlank()) {
                    return@use YouTubeSearchResult.Failure("YouTube returned an empty response body.")
                }
                val jsonPayload = parseYtInitialDataJson(html)
                    ?: return@use YouTubeSearchResult.Failure("Unable to locate YouTube ytInitialData search payload.")
                val candidates = parseYouTubeCandidatesFromInitialData(jsonPayload, maxResults)
                if (candidates.isEmpty()) {
                    YouTubeSearchResult.Failure("No playable YouTube videos found for \"$clean\".")
                } else {
                    YouTubeSearchResult.Success(candidates)
                }
            }
        }.getOrElse { err ->
            YouTubeSearchResult.Failure("YouTube search unreachable (${err.localizedMessage ?: "network error"}).")
        }
    }

    private val CHANNEL_ID_REGEX = Regex("""UC[A-Za-z0-9_-]{22}""")
    private val CHANNEL_META_REGEX = Regex(
        """(?i)(?:itemprop=["']channelId["'][^>]*content=|"(?:externalId|browseId|channelId)"\s*:\s*|/channel/)(UC[A-Za-z0-9_-]{22})"""
    )

    fun isChannelLatestQuery(rawInput: String, channelHint: String? = null): Boolean {
        val low = rawInput.lowercase(Locale.US).trim()
        val hasLatestCue = low.contains("latest") ||
            low.contains("newest") ||
            low.contains("recent upload") ||
            low.contains("latest upload") ||
            low.contains("new video")
        val hasHandle = rawInput.contains("@") && low.split(' ').size <= 5
        return hasLatestCue || (hasHandle && channelHint != null)
    }

    fun extractChannelQuery(rawInput: String, channelHint: String? = null): String {
        val hint = channelHint?.trim().orEmpty()
        if (hint.isNotBlank()) return hint
        val handle = Regex("""@([A-Za-z0-9_.-]{2,40})""").find(rawInput)?.value
        if (!handle.isNullOrBlank()) return handle
        return rawInput.trim()
            .replace(Regex("""(?i)\b(?:please|can you|could you|play|open|watch|show|get|find)\b"""), " ")
            .replace(Regex("""(?i)\b(?:the|my|their)?\s*(?:latest|newest|most recent|last|new)\s*(?:youtube\s*)?(?:video|upload|clip|post)?\b"""), " ")
            .replace(Regex("""(?i)\b(?:from|by|of|on)\b"""), " ")
            .replace(Regex("""(?i)\byoutube\b"""), " ")
            .replace(Regex("""['’]s\b"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    fun parseChannelIdFromHtml(html: String): String? {
        if (html.isBlank()) return null
        CHANNEL_META_REGEX.find(html)?.groupValues?.getOrNull(1)?.let { id ->
            if (CHANNEL_ID_REGEX.matches(id)) return id
        }
        return CHANNEL_ID_REGEX.find(html)?.value
    }

    fun parseChannelRssLatestVideos(xml: String, maxResults: Int = 5): List<YouTubeCandidate> {
        if (xml.isBlank()) return emptyList()
        val channelAuthor = Regex("""<author>\s*<name>(.*?)</name>""", RegexOption.DOT_MATCHES_ALL)
            .find(xml)?.groupValues?.getOrNull(1)?.let(::decodeXmlEntities)?.trim().orEmpty()
        val entryRegex = Regex("""<entry>([\s\S]*?)</entry>""")
        val out = mutableListOf<YouTubeCandidate>()
        for (match in entryRegex.findAll(xml)) {
            if (out.size >= maxResults) break
            val block = match.groupValues[1]
            val vid = Regex("""<yt:videoId>([A-Za-z0-9_-]{11})</yt:videoId>""")
                .find(block)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            if (!VIDEO_ID_REGEX.matches(vid)) continue
            val title = Regex("""<title>([\s\S]*?)</title>""")
                .find(block)?.groupValues?.getOrNull(1)?.let(::decodeXmlEntities)?.trim().orEmpty()
            val entryAuthor = Regex("""<name>([\s\S]*?)</name>""")
                .find(block)?.groupValues?.getOrNull(1)?.let(::decodeXmlEntities)?.trim()
                ?.ifBlank { channelAuthor }.orEmpty().ifBlank { "YouTube Channel" }
            val linkHref = Regex("""<link[^>]*href=["']([^"']+)["']""")
                .find(block)?.groupValues?.getOrNull(1).orEmpty()
            val views = Regex("""statistics\s+views=["'](\d+)["']""")
                .find(block)?.groupValues?.getOrNull(1).orEmpty()
            if (title.isNotEmpty()) {
                out += YouTubeCandidate(
                    videoId = vid,
                    title = title,
                    channel = entryAuthor,
                    viewCountText = views,
                    isShort = linkHref.contains("/shorts/", ignoreCase = true),
                    initialRank = out.size
                )
            }
        }
        return out
    }

    private fun decodeXmlEntities(raw: String): String {
        return raw
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
    }

    suspend fun resolveChannelLatestVideoReal(channelQuery: String): YouTubeSearchResult = withContext(Dispatchers.IO) {
        val clean = channelQuery.trim()
        if (clean.isEmpty()) return@withContext YouTubeSearchResult.Failure("Channel name or handle is empty.")
        val mobileUa = "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

        fun fetchText(url: String): String? = runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", mobileUa)
                .header("Accept-Language", "en-US,en;q=0.9")
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        }.getOrNull()

        var channelId: String? = if (CHANNEL_ID_REGEX.matches(clean)) clean else null
        if (channelId == null && clean.startsWith("@")) {
            val handleHtml = fetchText("https://www.youtube.com/${clean}/videos")
            if (!handleHtml.isNullOrBlank()) {
                channelId = parseChannelIdFromHtml(handleHtml)
            }
        }
        if (channelId == null) {
            val encoded = runCatching { URLEncoder.encode(clean, "UTF-8") }.getOrDefault(clean)
            // sp=EgIQAg%3D%3D restricts results to Channels on YouTube
            val searchHtml = fetchText("https://www.youtube.com/results?search_query=$encoded&sp=EgIQAg%253D%253D&hl=en&gl=US")
                ?: fetchText("https://www.youtube.com/results?search_query=$encoded&hl=en&gl=US")
            if (!searchHtml.isNullOrBlank()) {
                channelId = parseChannelIdFromHtml(searchHtml)
            }
        }
        if (channelId == null) {
            return@withContext YouTubeSearchResult.Failure("Could not resolve a YouTube channel ID for \"$clean\".")
        }

        val rssXml = fetchText("https://www.youtube.com/feeds/videos.xml?channel_id=$channelId")
        val rssCandidates = if (!rssXml.isNullOrBlank()) parseChannelRssLatestVideos(rssXml, maxResults = 5) else emptyList()
        val preferred = rssCandidates.filter { !it.isShort }.ifEmpty { rssCandidates }
        if (preferred.isNotEmpty()) {
            return@withContext YouTubeSearchResult.Success(preferred)
        }

        val channelHtml = fetchText("https://www.youtube.com/channel/$channelId/videos?hl=en&gl=US")
        val ytJson = channelHtml?.let(::parseYtInitialDataJson)
        val htmlCandidates = ytJson?.let { parseYouTubeCandidatesFromInitialData(it, maxResults = 5) }.orEmpty()
        if (htmlCandidates.isNotEmpty()) {
            return@withContext YouTubeSearchResult.Success(htmlCandidates)
        }
        YouTubeSearchResult.Failure("No recent uploads found for YouTube channel \"$clean\" [$channelId].")
    }

    suspend fun resolvePlan(
        queryOrUrl: String,
        actionArg: String = "play",
        channelHint: String = "",
        confirmedVideoId: String = ""
    ): YouTubePlanResolution {
        val plan = planFromArgsOrPrompt(queryOrUrl, actionArg, channelHint, confirmedVideoId)
        plan.directVideoId?.let { vid ->
            return YouTubePlanResolution.Direct(plan, vid)
        }
        if (isChannelLatestQuery(queryOrUrl, plan.channelHint)) {
            val channelQuery = extractChannelQuery(queryOrUrl, plan.channelHint)
            return when (val latestRes = resolveChannelLatestVideoReal(channelQuery)) {
                is YouTubeSearchResult.Success -> {
                    val top = ScoredYouTubeCandidate(
                        candidate = latestRes.candidates.first(),
                        score = 1.0f,
                        matchReasons = listOf("latest channel upload")
                    )
                    val alts = latestRes.candidates.mapIndexed { idx, c ->
                        ScoredYouTubeCandidate(c, (1.0f - idx * 0.05f).coerceAtLeast(0.5f), listOf("recent upload"))
                    }
                    YouTubePlanResolution.Ranked(plan, YouTubeRankingOutcome.Confident(top, alts))
                }
                is YouTubeSearchResult.Failure -> {
                    // Fall back to standard YouTube search before failing
                    when (val search = searchYouTubeReal(plan.cleanQuery)) {
                        is YouTubeSearchResult.Failure -> YouTubePlanResolution.SearchError(plan, latestRes.reason)
                        is YouTubeSearchResult.Success -> YouTubePlanResolution.Ranked(
                            plan,
                            rankYouTubeCandidates(plan.cleanQuery, search.candidates, plan.channelHint)
                        )
                    }
                }
            }
        }
        return when (val search = searchYouTubeReal(plan.cleanQuery)) {
            is YouTubeSearchResult.Failure -> YouTubePlanResolution.SearchError(plan, search.reason)
            is YouTubeSearchResult.Success -> {
                val ranking = rankYouTubeCandidates(plan.cleanQuery, search.candidates, plan.channelHint)
                YouTubePlanResolution.Ranked(plan, ranking)
            }
        }
    }

    fun buildLaunchIntents(videoId: String): List<Intent> {
        val appDeepLink = Intent(Intent.ACTION_VIEW, Uri.parse("vnd.youtube:$videoId"))
            .setPackage("com.google.android.youtube")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val appWebLink = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=$videoId"))
            .setPackage("com.google.android.youtube")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val browserLink = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/watch?v=$videoId"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return listOf(appDeepLink, appWebLink, browserLink)
    }

    fun executeVerifiedPlay(
        context: Context,
        videoId: String,
        title: String? = null,
        channel: String? = null
    ): JarvisToolExecution {
        val cleanId = extractYouTubeVideoId(videoId, allowBareId = true)
            ?: return JarvisToolExecution(
                tool = "youtube_control",
                summary = "Invalid YouTube video ID",
                details = "Expected an 11-character YouTube video ID, got '$videoId'.",
                success = false
            )

        val pm = context.packageManager
        val intents = buildLaunchIntents(cleanId)
        for (intent in intents) {
            val resolved = runCatching { pm.resolveActivity(intent, 0) }.getOrNull()
            if (resolved != null || intent.`package` == null) {
                val launched = runCatching {
                    context.startActivity(intent)
                    resolved?.activityInfo?.packageName ?: intent.`package` ?: "system handler"
                }
                if (launched.isSuccess) {
                    val handlerPkg = launched.getOrThrow()
                    val label = title?.takeIf { it.isNotBlank() } ?: "Video $cleanId"
                    val by = channel?.takeIf { it.isNotBlank() }?.let { " by $it" }.orEmpty()
                    return JarvisToolExecution(
                        tool = "youtube_control",
                        summary = "Playing \"$label\"",
                        details = "Verified launch$by [id=$cleanId] via $handlerPkg (https://www.youtube.com/watch?v=$cleanId)",
                        success = true,
                        outputUri = "https://www.youtube.com/watch?v=$cleanId"
                    )
                }
            }
        }
        return JarvisToolExecution(
            tool = "youtube_control",
            summary = "YouTube playback unavailable",
            details = "No YouTube app or browser activity resolved https://www.youtube.com/watch?v=$cleanId on this device.",
            success = false
        )
    }

    fun formatSearchSummary(query: String, outcome: YouTubeRankingOutcome): JarvisToolExecution {
        val items = when (outcome) {
            YouTubeRankingOutcome.Empty -> emptyList()
            is YouTubeRankingOutcome.Confident -> outcome.alternatives
            is YouTubeRankingOutcome.Ambiguous -> outcome.alternatives
        }
        if (items.isEmpty()) {
            return JarvisToolExecution(
                tool = "youtube_control",
                summary = "No YouTube matches",
                details = "No videos returned for \"$query\".",
                success = false
            )
        }
        val lines = items.mapIndexed { idx, s ->
            val c = s.candidate
            val dur = c.durationText.takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
            "${idx + 1}. ${c.title}$dur — ${c.channel} [id=${c.videoId}]"
        }
        return JarvisToolExecution(
            tool = "youtube_control",
            summary = "Found ${items.size} YouTube match(es)",
            details = lines.joinToString("\n"),
            success = true,
            outputUri = "https://www.youtube.com/watch?v=${items.first().candidate.videoId}"
        )
    }
}
