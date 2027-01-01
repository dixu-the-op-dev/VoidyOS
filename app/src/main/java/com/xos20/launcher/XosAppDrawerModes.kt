package com.xos20.launcher

import android.content.Context
import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items as lazyItems
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.xos20.launcher.liquidglass.Glass
import com.xos20.launcher.liquidglass.liquidGlass
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.TextStyle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

val Context.drawerPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "xos_drawer_prefs")

/**
 * In-memory cached + DataStore-backed drawer mode state:
 * - `MODE_DRAWER` = 0 (App Library + Drawer — Drawer view)
 * - `MODE_CATEGORIES` = 1 (App Library + Drawer — Categories view)
 * - `MODE_APP_LIBRARY_ONLY` = 2 (Rightmost home swipe page matching XOS 17)
 */
object XosDrawerModeStore {
    const val MODE_DRAWER = 0
    const val MODE_CATEGORIES = 1
    const val MODE_APP_LIBRARY_ONLY = 2

    private val KEY_DRAWER_MODE = intPreferencesKey("drawer_mode")
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    var cachedMode by mutableIntStateOf(MODE_DRAWER)
        private set
    @Volatile
    private var preloaded = false

    val isAppLibraryOnly: Boolean get() = cachedMode == MODE_APP_LIBRARY_ONLY

    suspend fun preload(ctx: Context): Int {
        val v = runCatching {
            ctx.applicationContext.drawerPrefsDataStore.data.first()[KEY_DRAWER_MODE]?.coerceIn(0, 2)
        }.getOrNull() ?: MODE_DRAWER
        cachedMode = v
        preloaded = true
        return v
    }

    fun isPreloaded(): Boolean = preloaded

    suspend fun persistMode(ctx: Context, mode: Int) {
        val m = mode.coerceIn(0, 2)
        cachedMode = m
        preloaded = true
        runCatching {
            ctx.applicationContext.drawerPrefsDataStore.edit { prefs ->
                prefs[KEY_DRAWER_MODE] = m
            }
        }
    }

    fun setMode(ctx: Context, mode: Int) {
        val m = mode.coerceIn(0, 2)
        cachedMode = m
        preloaded = true
        ioScope.launch {
            runCatching {
                ctx.applicationContext.drawerPrefsDataStore.edit { prefs ->
                    prefs[KEY_DRAWER_MODE] = m
                }
            }
        }
    }
}

@Composable
fun DrawerModePill(
    mode: Int,
    onMode: (Int) -> Unit,
    modifier: Modifier = Modifier,
    inkColor: Color = Color.White,
    darkInk: Boolean = false
) {
    val thumb by animateDpAsState(
        targetValue = if (mode == 0) 0.dp else 103.dp,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "drawer_pill_thumb"
    )
    val thumbBg = if (darkInk) Color(0xFF0F172A).copy(alpha = 0.14f) else Color.White.copy(alpha = 0.28f)
    Box(
        modifier = modifier
            .width(212.dp)
            .height(40.dp)
            .liquidGlass(Glass.Pill, CircleShape)
            .padding(3.dp)
            .testTag("drawer_mode_pill")
    ) {
        Box(
            Modifier
                .offset(x = thumb)
                .width(103.dp)
                .fillMaxHeight()
                .background(thumbBg, CircleShape)
        )
        Row(Modifier.fillMaxSize()) {
            listOf("Drawer", "Categories").forEachIndexed { i, title ->
                val isSelected = mode == i
                val tag = if (i == 0) "drawer_mode_drawer" else "drawer_mode_categories"
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .semantics {
                            role = Role.Tab
                            selected = isSelected
                            contentDescription = "$title mode"
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) { onMode(i) }
                        .testTag(tag),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = title,
                        color = if (isSelected) inkColor else inkColor.copy(alpha = 0.72f),
                        fontSize = 14.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

data class DrawerCategoryBucket(
    val title: String,
    val apps: List<AppEntry>
)

fun buildDrawerCategoryBuckets(
    visibleApps: List<AppEntry>,
    query: String = ""
): List<DrawerCategoryBucket> {
    val q = query.trim()
    val pool = if (q.isBlank()) visibleApps else visibleApps.filter {
        it.label.contains(q, ignoreCase = true) || it.pkg.contains(q, ignoreCase = true)
    }
    if (pool.isEmpty()) return emptyList()

    val grouped = LinkedHashMap<String, MutableList<AppEntry>>()
    if (q.isBlank()) {
        val recent = pool.sortedByDescending { it.installed }.take(12)
        if (recent.isNotEmpty()) {
            grouped["Recently Added"] = recent.toMutableList()
        }
    }
    for (title in LIB_ORDER) {
        val list = pool.filter { libCat(it) == title }.sortedBy { it.label.lowercase() }
        if (list.isNotEmpty()) {
            val displayName = when (title) {
                "Productivity & Finance" -> "Productivity"
                "Information & Reading" -> "Reading"
                "Health & Fitness" -> "Health"
                "Utilities" -> "Tools"
                else -> title
            }
            grouped.getOrPut(displayName) { mutableListOf() }.addAll(list)
        }
    }
    return grouped.entries.map { (title, list) ->
        DrawerCategoryBucket(title = title, apps = list.distinctBy { it.id })
    }
}

@Composable
fun AppLibraryCategoriesGrid(
    buckets: List<DrawerCategoryBucket>,
    ui: Ui,
    ink: Color,
    subInk: Color,
    darkInk: Boolean,
    onOpenBucket: (DrawerCategoryBucket) -> Unit,
    modifier: Modifier = Modifier
) {
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    if (buckets.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No matching categories found", color = subInk, fontSize = 15.sp)
        }
        return
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(if (isLandscape) 3 else 2),
        modifier = modifier
            .fillMaxSize()
            .testTag("drawer_categories_grid"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        items(buckets, key = { it.title }, contentType = { "drawer_category_card" }) { bucket ->
            val previewApps = bucket.apps.take(4)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .springPress()
                    .liquidGlass(Glass.Default, RoundedCornerShape(28.dp))
                    .clickable { onOpenBucket(bucket) }
                    .padding(14.dp)
                    .testTag("drawer_category_card_${bucket.title}"),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = bucket.title,
                        color = ink,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (darkInk) Color(0xFF0F172A).copy(0.08f) else Color.White.copy(0.16f))
                            .padding(horizontal = 7.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "${bucket.apps.size}",
                            color = subInk,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                // Centered 2x2 app icon grid (ColorOS App Library style)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CategoryPreviewSlot(previewApps.getOrNull(0), ui)
                        CategoryPreviewSlot(previewApps.getOrNull(1), ui)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CategoryPreviewSlot(previewApps.getOrNull(2), ui)
                        CategoryPreviewSlot(previewApps.getOrNull(3), ui)
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryPreviewSlot(app: AppEntry?, ui: Ui) {
    if (app == null) {
        Spacer(Modifier.size(52.dp))
    } else {
        Box(
            modifier = Modifier.size(52.dp),
            contentAlignment = Alignment.Center
        ) {
            AppGlyph(app, ui, 50.dp)
        }
    }
}

@Composable
fun ExpandedCategoryFolderOverlay(
    bucket: DrawerCategoryBucket,
    ui: Ui,
    ink: Color,
    subInk: Color,
    labelShadow: androidx.compose.ui.text.TextStyle,
    onLaunchApp: (AppEntry) -> Unit,
    onStartDragToHome: (AppEntry, LayoutCoordinates?) -> Unit,
    onDragFinishCloseDrawer: (committed: Boolean) -> Unit = {},
    onDismiss: () -> Unit
) {
    BackHandler { onDismiss() }
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    val perPage = 12
    val cols = if (isLandscape) 6 else 4
    val pages = remember(bucket.apps) {
        bucket.apps.chunked(perPage).ifEmpty { listOf(emptyList()) }
    }
    val pagerState = rememberPagerState { pages.size }
    val hideForDrag = ui.dragCoordinator.isDraggingFromDrawer

    Box(
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = if (hideForDrag) 0f else 1f }
            .background(Color.Black.copy(alpha = 0.42f))
            .clickable(
                enabled = !hideForDrag,
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { onDismiss() }
            .testTag("drawer_expanded_category_overlay"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 520.dp)
                .fillMaxWidth(0.92f)
                .heightIn(min = 340.dp, max = 500.dp)
                .liquidGlass(Glass.XosFrosted, RoundedCornerShape(32.dp))
                .border(0.9.dp, Color.White.copy(alpha = 0.28f), RoundedCornerShape(32.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { /* consume */ }
                .padding(horizontal = 18.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = bucket.title,
                        color = ink,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${bucket.apps.size} apps • Swipe pages",
                        color = subInk,
                        fontSize = 11.5.sp
                    )
                }
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.14f))
                        .clickable { onDismiss() }
                        .testTag("drawer_expanded_category_close"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Close folder",
                        tint = ink,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("drawer_category_pager"),
                userScrollEnabled = !hideForDrag,
                flingBehavior = androidx.compose.foundation.pager.PagerDefaults.flingBehavior(
                    state = pagerState,
                    snapPositionalThreshold = 0.28f,
                    snapAnimationSpec = androidx.compose.animation.core.spring(dampingRatio = 0.86f, stiffness = 460f)
                )
            ) { pageIndex ->
                val pageApps = pages[pageIndex]
                val rows = pageApps.chunked(cols)
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.Top)
                ) {
                    rows.forEach { rowApps ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            for (c in 0 until cols) {
                                val app = rowApps.getOrNull(c)
                                if (app == null) {
                                    Spacer(Modifier.weight(1f))
                                } else {
                                    var itemCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
                                    Column(
                                        modifier = Modifier
                                            .weight(1f)
                                            .springPress()
                                            .onGloballyPositioned { itemCoords = it }
                                            .drawerTapAndLongPressDrag(
                                                app = app,
                                                source = DragSource.CATEGORIES,
                                                ui = ui,
                                                dragCoordinator = ui.dragCoordinator,
                                                coordsProvider = { itemCoords },
                                                onTap = { onLaunchApp(app) },
                                                onDragStartRevealHome = { onStartDragToHome(app, itemCoords) },
                                                onDragFinishCloseDrawer = { committed ->
                                                    onDismiss()
                                                    onDragFinishCloseDrawer(committed)
                                                }
                                            ),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        AppGlyph(app, ui, 54.dp)
                                        Spacer(Modifier.height(5.dp))
                                        Text(
                                            text = app.label,
                                            color = ink.copy(alpha = 0.95f),
                                            fontSize = ui.cfg.labelFontSizeSp.v.coerceIn(10f, 15f).sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            textAlign = TextAlign.Center,
                                            style = labelShadow
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (pages.size > 1) {
                Row(
                    modifier = Modifier.padding(top = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(pages.size) { pIdx ->
                        val active = pagerState.currentPage == pIdx
                        Box(
                            modifier = Modifier
                                .width(if (active) 20.dp else 7.dp)
                                .height(7.dp)
                                .clip(CircleShape)
                                .background(if (active) ink else ink.copy(alpha = 0.35f))
                        )
                    }
                }
            }
        }
    }
}

val XOS17_LIBRARY_CATEGORY_ORDER = listOf(
    "Suggestions",
    "Recently Added",
    "Music & Audio",
    "Photo & Video",
    "Social",
    "Productivity",
    "Utilities",
    "Game",
    "Accessibility",
    "Other"
)

/**
 * Classifies installed apps into the XOS 17 App Library category folder order:
 * Suggestions, Recently Added, Music & Audio, Photo & Video, Social,
 * Productivity, Utilities, Game, Accessibility, Other.
 */
fun buildXos17AppLibraryCategories(
    visibleApps: List<AppEntry>,
    query: String = ""
): List<DrawerCategoryBucket> {
    val q = query.trim()
    val pool = if (q.isBlank()) visibleApps else visibleApps.filter {
        it.label.contains(q, ignoreCase = true) || it.pkg.contains(q, ignoreCase = true)
    }
    if (pool.isEmpty()) return emptyList()

    val buckets = LinkedHashMap<String, MutableList<AppEntry>>()
    if (q.isBlank()) {
        val suggestions = pool.take(7)
        if (suggestions.isNotEmpty()) buckets["Suggestions"] = suggestions.toMutableList()
        val recent = pool.sortedByDescending { it.installed }.take(7)
        if (recent.isNotEmpty()) buckets["Recently Added"] = recent.toMutableList()
    }

    for (app in pool.sortedBy { it.label.lowercase() }) {
        val lower = "${app.label} ${app.pkg}".lowercase()
        val rawCat = libCat(app)
        val bucketName = when {
            lower.contains("music") || lower.contains("spotify") || lower.contains("audio") ||
                lower.contains("podcast") || lower.contains("radio") || lower.contains("sound") -> "Music & Audio"
            lower.contains("camera") || lower.contains("photo") || lower.contains("gallery") ||
                lower.contains("video") || lower.contains("youtube") || lower.contains("tiktok") ||
                lower.contains("netflix") || lower.contains("capcut") -> "Photo & Video"
            lower.contains("access") || lower.contains("talkback") || lower.contains("magnif") ||
                lower.contains("caption") -> "Accessibility"
            rawCat == "Social" -> "Social"
            rawCat == "Games" || rawCat == "Game" -> "Game"
            rawCat == "Productivity & Finance" || rawCat == "Productivity" -> "Productivity"
            rawCat == "Utilities" -> "Utilities"
            rawCat == "Creativity" -> "Photo & Video"
            rawCat == "Entertainment" -> "Music & Audio"
            else -> "Other"
        }
        buckets.getOrPut(bucketName) { mutableListOf() }.add(app)
    }

    return XOS17_LIBRARY_CATEGORY_ORDER.mapNotNull { title ->
        val list = buckets[title]?.distinctBy { it.id }.orEmpty()
        if (list.isEmpty()) null else DrawerCategoryBucket(title = title, apps = list)
    }
}

/**
 * Builds A–Z grouped list sections with `#` bucket for digits/non-alpha labels.
 */
fun buildAlphabeticalAppIndex(
    visibleApps: List<AppEntry>,
    query: String = ""
): List<Pair<Char, List<AppEntry>>> {
    val q = query.trim()
    val filtered = if (q.isBlank()) visibleApps else visibleApps.filter {
        it.label.contains(q, ignoreCase = true) || it.pkg.contains(q, ignoreCase = true)
    }
    if (filtered.isEmpty()) return emptyList()
    val grouped = filtered
        .sortedBy { it.label.lowercase() }
        .groupBy { app ->
            val first = app.label.trim().firstOrNull()?.uppercaseChar() ?: '#'
            if (first in 'A'..'Z') first else '#'
        }
    return grouped.entries
        .sortedWith(compareBy<Map.Entry<Char, List<AppEntry>>> { if (it.key == '#') 1 else 0 }.thenBy { it.key })
        .map { it.key to it.value }
}

/**
 * Exact XOS 17 rightmost-page App Library matching video `00:03`–`00:16`:
 * - Top crystal-clear optical glass `App Library` search pill
 * - 2-column grid of rounded-square glass category folders showing **3 large icons + 1 sub-quadrant of 4 tiny icons**
 * - Tapping search switches smoothly to A–Z alphabetical list with sticky letter headers, `Cancel`, and right-edge vertical A–Z scrub bar.
 */
@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
fun Xos17AppLibraryPage(
    ui: Ui,
    apps: List<AppEntry>,
    isLightWall: Boolean,
    onLaunchApp: (AppEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    val scope = rememberCoroutineScope()
    var searchActive by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var expandedBucket by remember { mutableStateOf<DrawerCategoryBucket?>(null) }

    val ink = if (isLightWall) Color(0xFF0F172A) else Color.White
    val subInk = if (isLightWall) Color(0xFF334155) else Color.White.copy(alpha = 0.76f)
    val categories = remember(apps) { buildXos17AppLibraryCategories(apps) }
    val alphaSections = remember(apps, searchQuery) { buildAlphabeticalAppIndex(apps, searchQuery) }

    val clearLibraryGlass = remember(isLightWall) {
        com.xos20.launcher.liquidglass.LiquidGlassPresets.iosOriginal.copy(
            blurDp = 0.0f,
            bevelDp = 9.0f,
            strengthDp = 42.0f,
            chroma = 0.36f,
            saturation = 1.95f,
            contrast = 1.35f,
            brightness = 1.07f,
            tint = if (isLightWall) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.11f),
            rimAlpha = 0.90f,
            specAlpha = 0.95f,
            dark = false
        )
    }

    if (searchActive) {
        BackHandler {
            searchQuery = ""
            searchActive = false
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .testTag("xos17_app_library_page")
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top crystal-clear Search Pill (with Cancel button when A-Z mode is active)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(CircleShape)
                        .liquidGlass(clearLibraryGlass, CircleShape)
                        .clickable { searchActive = true }
                        .padding(horizontal = 16.dp)
                        .testTag("xos17_library_search_pill"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search App Library",
                        tint = ink.copy(alpha = 0.80f),
                        modifier = Modifier.size(20.dp)
                    )
                    if (searchActive) {
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = TextStyle(color = ink, fontSize = 16.sp, fontWeight = FontWeight.Medium),
                            cursorBrush = SolidColor(ink),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("xos17_library_search_input"),
                            decorationBox = { inner ->
                                Box(contentAlignment = Alignment.CenterStart) {
                                    if (searchQuery.isEmpty()) {
                                        Text("App Library", color = subInk, fontSize = 16.sp)
                                    }
                                    inner()
                                }
                            }
                        )
                    } else {
                        Text(
                            text = "App Library",
                            color = ink.copy(alpha = 0.86f),
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (searchActive) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(CircleShape)
                            .clickable {
                                searchQuery = ""
                                searchActive = false
                            }
                            .padding(horizontal = 10.dp, vertical = 10.dp)
                            .testTag("xos17_library_search_cancel"),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Cancel",
                            color = ink,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }

            if (!searchActive) {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("xos17_library_folder_grid"),
                    contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 6.dp, bottom = 28.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    items(categories, key = { it.title }) { bucket ->
                        Xos17FolderTile(
                            bucket = bucket,
                            ui = ui,
                            ink = ink,
                            glassCfg = clearLibraryGlass,
                            onLaunchApp = onLaunchApp,
                            onOpenBucket = { expandedBucket = bucket }
                        )
                    }
                }
            } else {
                val listState = rememberLazyListState()
                val letterOrder = remember(alphaSections) { alphaSections.map { it.first } }
                val letterToFlatIndex = remember(alphaSections) {
                    val map = HashMap<Char, Int>()
                    var cursor = 0
                    alphaSections.forEach { (ch, list) ->
                        map[ch] = cursor
                        cursor += 1 + list.size
                    }
                    map
                }
                val scrubChars = remember { (('A'..'Z').toList() + '#') }
                var scrubBarHeightPx by remember { mutableIntStateOf(1) }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(end = 28.dp)
                            .testTag("xos17_library_az_list"),
                        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 6.dp)
                    ) {
                        alphaSections.forEach { (letter, sectionApps) ->
                            stickyHeader(key = "hdr_$letter") {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp)
                                ) {
                                    Text(
                                        text = letter.toString(),
                                        color = ink.copy(alpha = 0.72f),
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            lazyItems(sectionApps, key = { "${letter}_${it.id}" }) { app ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(16.dp))
                                        .clickable { onLaunchApp(app) }
                                        .padding(horizontal = 6.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                                ) {
                                    AppGlyph(app, ui, 44.dp)
                                    Text(
                                        text = app.label,
                                        color = ink,
                                        fontSize = 15.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }
                        }
                    }

                    // Right-edge vertical A–Z scrub bar
                    Column(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight(0.88f)
                            .width(26.dp)
                            .onSizeChanged { scrubBarHeightPx = it.height.coerceAtLeast(1) }
                            .pointerInput(letterToFlatIndex, letterOrder) {
                                detectVerticalDragGestures { change, _ ->
                                    change.consume()
                                    val frac = (change.position.y / scrubBarHeightPx.toFloat()).coerceIn(0f, 0.999f)
                                    val targetChar = scrubChars[(frac * scrubChars.size).toInt().coerceIn(0, scrubChars.lastIndex)]
                                    val resolved = letterToFlatIndex[targetChar]
                                        ?: letterOrder.firstOrNull { it >= targetChar }?.let { letterToFlatIndex[it] }
                                        ?: letterToFlatIndex[letterOrder.lastOrNull()]
                                    if (resolved != null) {
                                        scope.launch { listState.scrollToItem(resolved) }
                                    }
                                }
                            }
                            .pointerInput(letterToFlatIndex, letterOrder) {
                                detectTapGestures { offset ->
                                    val frac = (offset.y / scrubBarHeightPx.toFloat()).coerceIn(0f, 0.999f)
                                    val targetChar = scrubChars[(frac * scrubChars.size).toInt().coerceIn(0, scrubChars.lastIndex)]
                                    val resolved = letterToFlatIndex[targetChar]
                                        ?: letterOrder.firstOrNull { it >= targetChar }?.let { letterToFlatIndex[it] }
                                        ?: letterToFlatIndex[letterOrder.lastOrNull()]
                                    if (resolved != null) {
                                        scope.launch { listState.scrollToItem(resolved) }
                                    }
                                }
                            }
                            .testTag("xos17_az_scrub_bar"),
                        verticalArrangement = Arrangement.SpaceEvenly,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        scrubChars.forEach { ch ->
                            val hasApps = letterToFlatIndex.containsKey(ch)
                            Text(
                                text = ch.toString(),
                                color = if (hasApps) ink.copy(alpha = 0.88f) else ink.copy(alpha = 0.30f),
                                fontSize = 9.sp,
                                fontWeight = if (hasApps) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }

        expandedBucket?.let { bucket ->
            ExpandedCategoryFolderOverlay(
                bucket = bucket,
                ui = ui,
                ink = ink,
                subInk = subInk,
                labelShadow = TextStyle.Default,
                onLaunchApp = {
                    expandedBucket = null
                    onLaunchApp(it)
                },
                onStartDragToHome = { _, _ -> },
                onDismiss = { expandedBucket = null }
            )
        }
    }
}

/**
 * Rounded-square optical glass category folder showing **3 large rounded-square icons**
 * and **1 bottom-right sub-quadrant of 4 tiny icons**, matching XOS 17 (`00:03`–`00:16`).
 */
@Composable
fun Xos17FolderTile(
    bucket: DrawerCategoryBucket,
    ui: Ui,
    ink: Color,
    glassCfg: com.xos20.launcher.liquidglass.LiquidGlassConfig,
    onLaunchApp: (AppEntry) -> Unit,
    onOpenBucket: () -> Unit,
    modifier: Modifier = Modifier
) {
    val folderShape = RoundedCornerShape(30.dp)
    val large0 = bucket.apps.getOrNull(0)
    val large1 = bucket.apps.getOrNull(1)
    val large2 = bucket.apps.getOrNull(2)
    val quadApps = if (bucket.apps.size > 3) bucket.apps.drop(3).take(4) else emptyList()

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("xos17_folder_${bucket.title}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(folderShape)
                .liquidGlass(glassCfg, folderShape)
                .clickable(onClick = onOpenBucket)
                .padding(14.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Xos17LargeSlot(large0, ui, onLaunchApp, Modifier.weight(1f).fillMaxHeight())
                    Xos17LargeSlot(large1, ui, onLaunchApp, Modifier.weight(1f).fillMaxHeight())
                }
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Xos17LargeSlot(large2, ui, onLaunchApp, Modifier.weight(1f).fillMaxHeight())
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(onClick = onOpenBucket),
                        contentAlignment = Alignment.Center
                    ) {
                        if (quadApps.isNotEmpty()) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Xos17MiniSlot(quadApps.getOrNull(0), ui, Modifier.weight(1f).fillMaxHeight())
                                    Xos17MiniSlot(quadApps.getOrNull(1), ui, Modifier.weight(1f).fillMaxHeight())
                                }
                                Row(
                                    modifier = Modifier.weight(1f).fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Xos17MiniSlot(quadApps.getOrNull(2), ui, Modifier.weight(1f).fillMaxHeight())
                                    Xos17MiniSlot(quadApps.getOrNull(3), ui, Modifier.weight(1f).fillMaxHeight())
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(7.dp))
        Text(
            text = bucket.title,
            color = ink.copy(alpha = 0.92f),
            fontSize = 12.5.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun Xos17LargeSlot(
    app: AppEntry?,
    ui: Ui,
    onLaunchApp: (AppEntry) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .let { if (app != null) it.clickable { onLaunchApp(app) } else it },
        contentAlignment = Alignment.Center
    ) {
        if (app != null) {
            AppGlyph(app, ui, 52.dp)
        }
    }
}

@Composable
private fun Xos17MiniSlot(
    app: AppEntry?,
    ui: Ui,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        if (app != null) {
            AppGlyph(app, ui, 23.dp)
        }
    }
}
