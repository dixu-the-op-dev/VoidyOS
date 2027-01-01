package com.xos20.launcher.sidekick

import android.content.Context
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.ArrayDeque

/**
 * Local-only detected UI edge anchor types for cross-app 3D companion placement.
 * Zero screen text or content is ever captured, logged, or transmitted off-device.
 */
enum class SidekickAnchorKind {
    NONE,
    BOTTOM_NAV,
    VIDEO_PLAYER_EDGE,
    CHAT_INPUT_BAR
}

/**
 * Minimal geometry-only snapshot of an on-screen view node (strictly bounds + structural tags,
 * never user text content).
 */
data class SidekickUiNodeSnapshot(
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val viewId: String = "",
    val className: String = "",
    val isEditable: Boolean = false
) {
    val width: Int get() = (right - left).coerceAtLeast(0)
    val height: Int get() = (bottom - top).coerceAtLeast(0)
}

/**
 * Computed perch position and recommended animation clip for the 3D companion.
 */
data class SidekickAnchorResult(
    val kind: SidekickAnchorKind,
    val pkg: String,
    val anchorX: Int,
    val anchorY: Int,
    val edgeLeft: Int,
    val edgeRight: Int,
    val recommendedClip: SidekickAnimClip
)

/**
 * Persists cross-app overlay toggle and per-app manual drag-to-place offsets.
 */
object SidekickOverlayPrefs {
    private const val PREFS_NAME = "sidekick_overlay_prefs"
    private const val KEY_ENABLED = "overlay_enabled"
    private const val KEY_OFFSET_X_PREFIX = "off_x_"
    private const val KEY_OFFSET_Y_PREFIX = "off_y_"

    private val _enabled = MutableStateFlow(false)
    val enabledFlow: StateFlow<Boolean> = _enabled.asStateFlow()

    fun isOverlayEnabled(ctx: Context): Boolean {
        val v = ctx.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ENABLED, false)
        _enabled.value = v
        return v
    }

    fun setOverlayEnabled(ctx: Context, enabled: Boolean) {
        _enabled.value = enabled
        ctx.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ENABLED, enabled)
            .apply()
    }

    fun saveOffset(ctx: Context, pkg: String, xPx: Int, yPx: Int) {
        val key = sanitizePkg(pkg)
        ctx.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_OFFSET_X_PREFIX + key, xPx)
            .putInt(KEY_OFFSET_Y_PREFIX + key, yPx)
            .apply()
    }

    fun loadOffset(ctx: Context, pkg: String): Pair<Int, Int>? {
        val sp = ctx.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = sanitizePkg(pkg)
        if (!sp.contains(KEY_OFFSET_X_PREFIX + key) || !sp.contains(KEY_OFFSET_Y_PREFIX + key)) {
            return null
        }
        return sp.getInt(KEY_OFFSET_X_PREFIX + key, 0) to sp.getInt(KEY_OFFSET_Y_PREFIX + key, 0)
    }

    private fun sanitizePkg(pkg: String): String =
        pkg.ifBlank { "default" }.replace(Regex("[^a-zA-Z0-9._]"), "_")
}

/**
 * Local-only UI-aware edge anchoring engine driven by AccessibilityService window bounds.
 * Detects:
 * 1. Video player bottom edge (e.g. YouTube) so companion sits with dangling legs between video and title.
 * 2. Chat input bar (e.g. ChatGPT / messaging) so companion perches atop the composer.
 * 3. Bottom navigation bar / dock edge so companion walks or sits along the bar.
 */
object SidekickUiAnchorEngine {
    private const val MIN_INSPECT_INTERVAL_MS = 380L
    private const val MAX_BFS_NODES = 48

    @Volatile
    private var lastInspectMs = 0L

    private val _anchor = MutableStateFlow<SidekickAnchorResult?>(null)
    val anchor: StateFlow<SidekickAnchorResult?> = _anchor.asStateFlow()

    /**
     * Pure-Kotlin heuristic analyzer — independently unit-testable on JVM.
     */
    fun detectAnchorFromBounds(
        nodes: List<SidekickUiNodeSnapshot>,
        pkg: String,
        screenW: Int,
        screenH: Int
    ): SidekickAnchorResult {
        val sw = screenW.coerceAtLeast(320)
        val sh = screenH.coerceAtLeast(480)
        val lowerPkg = pkg.lowercase()

        // Priority 1: Video player bottom edge (YouTube / video apps or explicit player view bounds)
        val videoCandidate = nodes.firstOrNull { n ->
            val id = n.viewId.lowercase()
            val cls = n.className.lowercase()
            val wide = n.width >= (sw * 0.72f)
            val playerHeight = n.height in (sh * 0.16f).toInt()..(sh * 0.56f).toInt()
            val topHalf = n.top in 0..(sh * 0.25f).toInt()
            val edgeInMiddle = n.bottom in (sh * 0.24f).toInt()..(sh * 0.64f).toInt()
            val looksLikePlayer = id.contains("player") || id.contains("video") ||
                id.contains("watch_") || id.contains("exo_") ||
                cls.contains("surfaceview") || cls.contains("textureview") ||
                lowerPkg.contains("youtube") || lowerPkg.contains("vlc") || lowerPkg.contains("netflix")
            wide && playerHeight && topHalf && edgeInMiddle && looksLikePlayer
        }
        if (videoCandidate != null) {
            return SidekickAnchorResult(
                kind = SidekickAnchorKind.VIDEO_PLAYER_EDGE,
                pkg = pkg,
                anchorX = (videoCandidate.right - (sw * 0.28f).toInt()).coerceIn(sw / 4, sw - 40),
                anchorY = videoCandidate.bottom,
                edgeLeft = videoCandidate.left,
                edgeRight = videoCandidate.right,
                recommendedClip = SidekickAnimClip.SIT_DOCK
            )
        }

        // Priority 2: Chat input bar (ChatGPT / WhatsApp / messaging editable bar in lower half)
        val chatCandidate = nodes.firstOrNull { n ->
            val id = n.viewId.lowercase()
            val cls = n.className.lowercase()
            val isInput = n.isEditable || cls.contains("edittext") ||
                id.contains("composer") || id.contains("input") ||
                id.contains("message_text") || id.contains("prompt") || id.contains("entry")
            val inComposerZone = n.top in (sh * 0.45f).toInt()..(sh * 0.94f).toInt()
            val reasonableSize = n.width >= (sw * 0.38f) && n.height in 32..(sh * 0.22f).toInt()
            isInput && inComposerZone && reasonableSize
        }
        if (chatCandidate != null) {
            return SidekickAnchorResult(
                kind = SidekickAnchorKind.CHAT_INPUT_BAR,
                pkg = pkg,
                anchorX = (chatCandidate.right - (sw * 0.18f).toInt()).coerceIn(60, sw - 40),
                anchorY = chatCandidate.top,
                edgeLeft = chatCandidate.left,
                edgeRight = chatCandidate.right,
                recommendedClip = SidekickAnimClip.SIT_DOCK
            )
        }

        // Priority 3: Bottom navigation bar / dock edge
        val navCandidate = nodes.firstOrNull { n ->
            val id = n.viewId.lowercase()
            val cls = n.className.lowercase()
            val wide = n.width >= (sw * 0.72f)
            val atBottom = n.bottom >= (sh * 0.86f) && n.top in (sh * 0.74f).toInt()..(sh * 0.96f).toInt()
            val navHint = id.contains("bottom_nav") || id.contains("nav_bar") || id.contains("tab") ||
                cls.contains("bottomnavigation") || cls.contains("tablayout")
            val navHeight = n.height in 48..(sh * 0.16f).toInt()
            wide && atBottom && navHeight && (navHint || n.bottom < sh)
        }
        if (navCandidate != null) {
            return SidekickAnchorResult(
                kind = SidekickAnchorKind.BOTTOM_NAV,
                pkg = pkg,
                anchorX = (navCandidate.left + navCandidate.right) / 2,
                anchorY = navCandidate.top,
                edgeLeft = navCandidate.left,
                edgeRight = navCandidate.right,
                recommendedClip = SidekickAnimClip.WALK
            )
        }

        return SidekickAnchorResult(
            kind = SidekickAnchorKind.NONE,
            pkg = pkg,
            anchorX = (sw * 0.72f).toInt(),
            anchorY = (sh * 0.82f).toInt(),
            edgeLeft = 0,
            edgeRight = sw,
            recommendedClip = SidekickAnimClip.IDLE
        )
    }

    /**
     * Inspects active window bounds locally on-device with strict throttling and node cap.
     * Never reads or stores `node.text` or `node.contentDescription`.
     */
    fun inspectRootWindow(
        root: AccessibilityNodeInfo?,
        pkg: String,
        screenW: Int,
        screenH: Int
    ) {
        if (root == null || pkg.isBlank()) return
        val now = SystemClock.uptimeMillis()
        if (now - lastInspectMs < MIN_INSPECT_INTERVAL_MS) return
        lastInspectMs = now

        runCatching {
            val collected = ArrayList<SidekickUiNodeSnapshot>(MAX_BFS_NODES)
            val queue = ArrayDeque<AccessibilityNodeInfo>()
            val rect = android.graphics.Rect()
            queue.add(root)
            while (queue.isNotEmpty() && collected.size < MAX_BFS_NODES) {
                val cur = queue.removeFirst()
                cur.getBoundsInScreen(rect)
                if (!rect.isEmpty) {
                    collected.add(
                        SidekickUiNodeSnapshot(
                            left = rect.left,
                            top = rect.top,
                            right = rect.right,
                            bottom = rect.bottom,
                            viewId = cur.viewIdResourceName.orEmpty(),
                            className = cur.className?.toString().orEmpty(),
                            isEditable = cur.isEditable
                        )
                    )
                }
                val childCount = cur.childCount.coerceAtMost(8)
                for (i in 0 until childCount) {
                    cur.getChild(i)?.let { queue.add(it) }
                }
            }
            val result = detectAnchorFromBounds(collected, pkg, screenW, screenH)
            _anchor.value = result
        }
    }

    fun clear() {
        _anchor.value = null
    }
}
