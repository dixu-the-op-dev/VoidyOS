package com.example.ui.appdrawer

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.gestures.drag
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.model.LauncherAppInfo
import com.example.ui.components.SquircleShape
import com.example.ui.components.glass.LiquidGlassSurface
import com.example.ui.home.CountBadge
import com.example.ui.home.XosIcon
import kotlinx.coroutines.launch

/**
 * App Drawer adhering to Section 6 and 10.8
 */
@Composable
fun AppDrawerSheet(
    modifier: Modifier = Modifier,
    apps: List<LauncherAppInfo>,
    onAppClick: (LauncherAppInfo) -> Unit = {},
    onAppLongClick: (LauncherAppInfo) -> Unit = {},
    onClose: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    val gridState = rememberLazyGridState()

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategoryIndex by remember { mutableIntStateOf(0) }
    var activeScrubLetter by remember { mutableStateOf<Char?>(null) }

    val tabs = remember {
        listOf(
            "All", "Communication", "Entertainment", "Tools",
            "Social", "Games", "Productivity", "Photos",
            "Shopping", "Finance", "Travel", "Education",
            "Health & Fitness", "Other"
        )
    }

    val selectedCategory = tabs[selectedCategoryIndex]

    val filteredApps = remember(searchQuery, selectedCategoryIndex, apps) {
        val list = apps.filter { app ->
            val matchesCategory = (selectedCategory == "All") || (app.category == selectedCategory)
            val matchesSearch = searchQuery.isBlank() ||
                app.label.contains(searchQuery, ignoreCase = true) ||
                app.packageName.contains(searchQuery, ignoreCase = true)
            matchesCategory && matchesSearch
        }
        list.sortedBy { it.label.lowercase() }
    }

    // Letters that actually exist in the current filtered list
    val existingLetters = remember(filteredApps) {
        val set = filteredApps.mapNotNull { it.label.firstOrNull()?.uppercaseChar() }
            .filter { it in 'A'..'Z' }
            .toSortedSet()
        if (set.isEmpty()) ('A'..'Z').toList() else set.toList()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.40f))
            .statusBarsPadding()
            .navigationBarsPadding()
            .pointerInput(Unit) {
                detectVerticalDragGestures { _, dragAmount ->
                    if (dragAmount > 50) {
                        onClose()
                    }
                }
            }
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp)
        ) {
            Spacer(modifier = Modifier.height(14.dp))

            // Section 10.8 DrawerTabs (Centers at y ~ 76, 16sp, selected underline 3dp x 28dp)
            DrawerTabs(
                tabs = tabs,
                selected = selectedCategoryIndex,
                onSelect = { selectedCategoryIndex = it }
            )

            Spacer(modifier = Modifier.height(14.dp))

            // Main Grid (4 columns, pitch 91, icon 62dp squircle) + Section 10.8 AlphabetIndex
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                // Apps Grid
                LazyVerticalGrid(
                    columns = GridCells.Fixed(4),
                    state = gridState,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(filteredApps, key = { it.packageName + it.activityName }) { app ->
                        DrawerAppItem(
                            app = app,
                            onClick = { onAppClick(app) },
                            onLongClick = { onAppLongClick(app) }
                        )
                    }
                }

                // Section 10.8 Alphabet Index Rail
                AlphabetIndex(
                    letters = existingLetters,
                    active = activeScrubLetter,
                    onLetter = { char ->
                        activeScrubLetter = char
                        val targetIndex = filteredApps.indexOfFirst {
                            it.label.startsWith(char, ignoreCase = true)
                        }
                        if (targetIndex >= 0) {
                            scope.launch { gridState.scrollToItem(targetIndex) }
                        }
                    },
                    modifier = Modifier.padding(start = 2.dp)
                )
            }

            // Section 6 Search Pill: 382 x 49, glass, magnifier + "Search for apps", three-dot menu
            LiquidGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(49.dp)
                    .padding(bottom = 4.dp),
                cornerRadius = 25.dp,
                glassTint = Color.White.copy(alpha = 0.20f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = "Search for apps",
                                color = Color.White.copy(alpha = 0.65f),
                                fontSize = 16.sp
                            )
                        },
                        modifier = Modifier.weight(1f),
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            disabledContainerColor = Color.Transparent,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            cursorColor = Color(0xFF00E5FF),
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        singleLine = true
                    )
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Options",
                        tint = Color.White.copy(alpha = 0.85f),
                        modifier = Modifier
                            .size(22.dp)
                            .clickable { /* options */ }
                    )
                }
            }
        }
    }
}

/**
 * Section 10.8 DrawerTabs
 */
@Composable
fun DrawerTabs(
    tabs: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit
) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp)
    ) {
        itemsIndexed(tabs) { i, t ->
            val sel = i == selected
            Column(
                modifier = Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { onSelect(i) },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = t,
                    color = Color.White.copy(if (sel) 1f else 0.6f),
                    fontSize = 16.sp,
                    fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier
                        .height(3.dp)
                        .width(28.dp)
                        .background(
                            if (sel) Color.White else Color.Transparent,
                            RoundedCornerShape(2.dp)
                        )
                )
            }
        }
    }
}

/**
 * Section 10.8 AlphabetIndex
 */
@Composable
fun AlphabetIndex(
    letters: List<Char>,
    active: Char?,
    onLetter: (Char) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .width(24.dp)
            .height((letters.size * 16.3f).coerceAtMost(360f).dp)
            .pointerInput(letters) {
                awaitEachGesture {
                    val down = awaitFirstDown()
                    fun pick(y: Float) {
                        val i = ((y / size.height) * letters.size).toInt().coerceIn(0, letters.lastIndex)
                        onLetter(letters[i])
                    }
                    pick(down.position.y)
                    drag(down.id) { c ->
                        pick(c.position.y)
                        c.consume()
                    }
                }
            },
        verticalArrangement = Arrangement.SpaceEvenly,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        letters.forEach { ch ->
            Text(
                text = ch.toString(),
                fontSize = 12.sp,
                fontWeight = if (ch == active) FontWeight.Bold else FontWeight.Normal,
                color = if (ch == active) Color(0xFF3B82F6) else Color.White
            )
        }
    }
}

@Composable
fun DrawerAppItem(
    app: LauncherAppInfo,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clickable(onClick = onClick)
            .padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box {
            XosIcon(
                bitmap = app.iconBitmap?.asImageBitmap(),
                fallbackText = app.label,
                needsPlate = !app.isAdaptive,
                size = 62.dp
            )
            CountBadge(
                count = app.notificationBadgeCount,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = 2.dp)
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = app.label,
            color = Color.White,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
            style = TextStyle(shadow = Shadow(Color.Black.copy(0.35f), Offset(0f, 2f), 6f))
        )
    }
}
