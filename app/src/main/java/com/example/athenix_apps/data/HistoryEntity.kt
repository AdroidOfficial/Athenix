package com.example.athenix_apps.data

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val originalFileName: String,
    val accessedAt: Long,
    val pdfFileName: String,
    val pdfUri: String,
    val thumbnailPath: String
)