package com.example.core.model

import android.graphics.Bitmap

data class LauncherAppInfo(
    val packageName: String,
    val activityName: String,
    val label: String,
    val iconBitmap: Bitmap? = null,
    val category: String = "Other",
    val installTime: Long = 0L,
    val isSystemApp: Boolean = false,
    val isAdaptive: Boolean = false,
    val isLocked: Boolean = false,
    val isHidden: Boolean = false,
    val notificationBadgeCount: Int = 0
)

data class FolderData(
    val id: String,
    val name: String,
    val style: String = "LARGE", // "LARGE" (2x2 interactive), "GRID", "STACK"
    val colorTint: Long = 0x22FFFFFF,
    val apps: List<LauncherAppInfo> = emptyList(),
    val pageIndex: Int = 0,
    val gridX: Int = 0,
    val gridY: Int = 0
)

enum class IslandType {
    IDLE,
    MEDIA,
    CHARGING,
    TIMER,
    CALL,
    TORCH,
    NOTIFICATION
}

data class DynamicIslandState(
    val type: IslandType = IslandType.MEDIA,
    val title: String = "Demon Slayer OST",
    val subtitle: String = "Gurenge • LiSA",
    val progress: Float = 0.45f,
    val isExpanded: Boolean = false,
    val leadingIconName: String = "music",
    val trailingText: String = "02:14",
    val isPlaying: Boolean = true,
    // Dynamic Auxiliary Bubble
    val isBubbleVisible: Boolean = true,
    val bubbleText: String = "60%",
    val bubbleType: IslandType = IslandType.CHARGING
)

data class ControlCenterTileState(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val isActive: Boolean = false,
    val isQuickAction: Boolean = true
)

data class FolaxChatMessage(
    val id: Long = System.currentTimeMillis(),
    val role: String, // "user", "assistant"
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isActionConfirmation: Boolean = false,
    val actionName: String? = null
)
