package com.example.athenix_apps.ui.pilih

import android.net.Uri

data class PhotoItem(
    val uri: Uri,
    val fileName: String,
    val dateAdded: Long
)