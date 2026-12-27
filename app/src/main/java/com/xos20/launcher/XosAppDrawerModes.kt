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
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

val Context.drawerPrefsDataStore: DataStore<Preferences> by preferencesDataStore(name = "xos_drawer_prefs")

/**
 * In-memory cached + DataStore-backed drawer mode state ("Drawer" = 0, "Categories" = 1).
 * Preloaded at app start so opening the drawer never flashes the wrong mode.
 */
object XosDrawerModeStore {
    const val MODE_DRAWER = 0
    const val MODE_CATEGORIES = 1

    private val KEY_DRAWER_MODE = intPreferencesKey("drawer_mode")
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    var cachedMode by mutableIntStateOf(MODE_DRAWER)
        private set
    @Volatile
    private var preloaded = false

    suspend fun preload(ctx: Context): Int {
        val v = runCatching {
            ctx.applicationContext.drawerPrefsDataStore.data.first()[KEY_DRAWER_MODE]?.coerceIn(0, 1)
        }.getOrNull() ?: MODE_DRAWER
        cachedMode = v
        preloaded = true
        return v
    }

    fun isPreloaded(): Boolean = preloaded

    suspend fun persistMode(ctx: Context, mode: Int) {
        val m = mode.coerceIn(0, 1)
        cachedMode = m
        preloaded = true
        runCatching {
            ctx.applicationContext.drawerPrefsDataStore.edit { prefs ->
                prefs[KEY_DRAWER_MODE] = m
            }
        }
    }

    fun setMode(ctx: Context, mode: Int) {
        val m = mode.coerceIn(0, 1)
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
