package com.example.athenix_apps.data

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class HistoryItem(
    val id: Long,
    val originalFileName: String,
    val accessedAt: Long,
    val pdfFileName: String,
    val pdfUri: String,
    val thumbnailPath: String
) {
    val accessedLabel: String
        get() = SimpleDateFormat("d MMM yyyy, HH:mm", Locale("id", "ID")).format(Date(accessedAt))
}

fun HistoryEntity.toHistoryItem(): HistoryItem {
    return HistoryItem(
        id = id,
        originalFileName = originalFileName,
        accessedAt = accessedAt,
        pdfFileName = pdfFileName,
        pdfUri = pdfUri,
        thumbnailPath = thumbnailPath
    )
}