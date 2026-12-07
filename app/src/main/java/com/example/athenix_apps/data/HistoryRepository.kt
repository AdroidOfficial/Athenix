package com.example.athenix_apps.data

import androidx.lifecycle.LiveData
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class HistoryRepository(private val dao: HistoryDao) {

    val allHistory: Flow<List<HistoryItem>> = dao.observeAll().map { entities ->
        entities.map { it.toHistoryItem() }
    }

    fun search(query: String): Flow<List<HistoryItem>> = dao.search(query).map { entities ->
        entities.map { it.toHistoryItem() }
    }

    suspend fun insert(item: HistoryEntity): Long = dao.insert(item)

    suspend fun renamePdf(uri: String, name: String) = dao.updatePdfFileName(uri, name)

    suspend fun delete(item: HistoryEntity) = dao.delete(item)
}