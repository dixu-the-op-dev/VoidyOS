package com.example.ui.applibrary

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.model.LauncherAppInfo
import com.example.ui.components.glass.LiquidGlassSurface

@Composable
fun AppLibraryScreen(
    modifier: Modifier = Modifier,
    apps: List<LauncherAppInfo>,
    onAppClick: (LauncherAppInfo) -> Unit = {}
) {
    var searchQuery by remember { mutableStateOf("") }

    val categories = remember(apps) {
        listOf(
            "Suggestions" to apps.take(4),
            "Recently Added" to apps.reversed().take(4),
            "Social" to apps.filter { it.category == "Social" || it.category == "Communication" },
            "Utilities" to apps.filter { it.category == "Tools" },
            "Productivity" to apps.filter { it.category == "Productivity" },
            "Entertainment" to apps.filter { it.category == "Entertainment" },
            "Health & Fitness" to apps.filter { it.category == "Health & Fitness" },
            "Other" to apps.filter { it.category == "Other" }
        ).filter { it.second.isNotEmpty() }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Pinned Search Bar "App Library"
            LiquidGlassSurface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .padding(vertical = 4.dp),
                cornerRadius = 24.dp,
                glassTint = Color(0x351F2430)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(imageVector = Icons.Default.Search, contentDescription = "Search", tint = Color.White.copy(alpha = 0.6f))
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("App Library", color = Color.White.copy(alpha = 0.5f), fontSize = 15.sp) },
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = Color.Transparent,
                            unfocusedContainerColor = Color.Transparent,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 2-Column Masonry of Category Cards
            LazyVerticalGrid(
                columns = GridCells.Fixed(2),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(categories) { (categoryTitle, catApps) ->
                    AppLibraryCard(
                        title = categoryTitle,
                        apps = catApps,
                        onAppClick = onAppClick
                    )
                }
            }
        }
    }
}

@Composable
fun AppLibraryCard(
    title: String,
    apps: List<LauncherAppInfo>,
    onAppClick: (LauncherAppInfo) -> Unit
) {
    LiquidGlassSurface(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp),
        cornerRadius = 28.dp,
        glassTint = Color(0x35181C26)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp)
        ) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(10.dp))

            // 2x2 Grid inside the category card
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.SpaceEvenly
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    MiniAppTile(app = apps.getOrNull(0), onClick = onAppClick)
                    MiniAppTile(app = apps.getOrNull(1), onClick = onAppClick)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    MiniAppTile(app = apps.getOrNull(2), onClick = onAppClick)
                    MiniAppTile(app = apps.getOrNull(3), onClick = onAppClick)
                }
            }
        }
    }
}

@Composable
private fun MiniAppTile(
    app: LauncherAppInfo?,
    onClick: (LauncherAppInfo) -> Unit
) {
    if (app == null) {
        Box(modifier = Modifier.size(46.dp))
        return
    }

    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x25FFFFFF))
            .clickable { onClick(app) },
        contentAlignment = Alignment.Center
    ) {
        if (app.iconBitmap != null) {
            Image(
                bitmap = app.iconBitmap.asImageBitmap(),
                contentDescription = app.label,
                modifier = Modifier.size(38.dp)
            )
        } else {
            Text(
                text = app.label.take(1),
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
}
