package com.example.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface LauncherDao {
    @Query("SELECT * FROM home_items ORDER BY pageIndex ASC, gridY ASC, gridX ASC")
    fun getAllHomeItemsFlow(): Flow<List<AppItemEntity>>

    @Query("SELECT * FROM home_items WHERE isDock = 1 ORDER BY dockIndex ASC")
    fun getDockItemsFlow(): Flow<List<AppItemEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: AppItemEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItems(items: List<AppItemEntity>)

    @Delete
    suspend fun deleteItem(item: AppItemEntity)

    @Query("DELETE FROM home_items WHERE id = :id")
    suspend fun deleteItemById(id: String)

    @Query("DELETE FROM home_items")
    suspend fun clearHomeItems()

    @Query("SELECT * FROM folders")
    fun getAllFoldersFlow(): Flow<List<FolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFolder(folder: FolderEntity)

    @Delete
    suspend fun deleteFolder(folder: FolderEntity)

    @Query("DELETE FROM folders WHERE folderId = :folderId")
    suspend fun deleteFolderById(folderId: String)
}

@Dao
interface TransferDao {
    @Query("SELECT * FROM transfer_history ORDER BY timestamp DESC LIMIT 50")
    fun getTransfersFlow(): Flow<List<TransferHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransfer(transfer: TransferHistoryEntity)

    @Query("DELETE FROM transfer_history")
    suspend fun clearHistory()
}

@Dao
interface FolaxDao {
    @Query("SELECT * FROM folax_history ORDER BY timestamp ASC LIMIT 100")
    fun getHistoryFlow(): Flow<List<FolaxHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: FolaxHistoryEntity)

    @Query("DELETE FROM folax_history")
    suspend fun clearHistory()
}
