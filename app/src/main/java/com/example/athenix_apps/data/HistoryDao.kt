package com.example.athenix_apps.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {
    @Insert
    suspend fun insert(item: HistoryEntity): Long

    @Query("SELECT * FROM history ORDER BY accessedAt DESC")
    fun observeAll(): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM history WHERE originalFileName LIKE '%' || :q || '%' OR pdfFileName LIKE '%' || :q || '%' ORDER BY accessedAt DESC")
    fun search(q: String): Flow<List<HistoryEntity>>

    @Delete
    suspend fun delete(item: HistoryEntity)
}