package com.example.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "home_items")
data class AppItemEntity(
    @PrimaryKey val id: String, // "pkg/activity" or "folder_id"
    val packageName: String,
    val activityName: String,
    val label: String,
    val pageIndex: Int,
    val gridX: Int,
    val gridY: Int,
    val itemType: String = "APP", // "APP", "FOLDER", "WIDGET"
    val folderId: String? = null,
    val isDock: Boolean = false,
    val dockIndex: Int = -1
)

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey val folderId: String,
    val name: String,
    val style: String = "LARGE", // "GRID", "LARGE", "STACK"
    val colorTint: Long = 0x22FFFFFF,
    val pageIndex: Int = 0,
    val gridX: Int = 0,
    val gridY: Int = 0
)

@Entity(tableName = "transfer_history")
data class TransferHistoryEntity(
    @PrimaryKey val id: String,
    val deviceName: String,
    val fileName: String,
    val fileSize: Long,
    val direction: String, // "SEND" or "RECEIVE"
    val timestamp: Long,
    val status: String // "SUCCESS", "FAILED", "CANCELLED"
)

@Entity(tableName = "folax_history")
data class FolaxHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val role: String, // "user", "assistant"
    val content: String,
    val timestamp: Long
)
