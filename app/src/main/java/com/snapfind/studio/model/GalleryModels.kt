package com.snapfind.studio.model

import android.net.Uri
import java.util.Locale

enum class GalleryFilter(val labelAr: String) {
    ALL("الكل"),
    RECENT("آخر 7 أيام"),
    SCREENSHOTS("لقطات شاشة"),
    CAMERA("الكاميرا"),
    DOWNLOADS("التنزيلات"),
    TAGGED("موسومة")
}

data class MediaAsset(
    val id: Long,
    val displayName: String,
    val bucketName: String,
    val relativePath: String,
    val dateModifiedSec: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val contentUri: Uri
) {
    val dimensionsLabel: String
        get() = if (width > 0 && height > 0) "${width}×${height}" else ""

    val formattedSize: String
        get() {
            val kb = sizeBytes / 1024f
            return if (kb >= 1024f) {
                String.format(Locale.US, "%.1f MB", kb / 1024f)
            } else {
                String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(0f))
            }
        }

    fun buildSearchBlob(tag: String): String {
        return "$displayName $bucketName $relativePath $dimensionsLabel $tag"
            .lowercase(Locale.ROOT)
    }
}

data class GalleryUiState(
    val isScanning: Boolean = false,
    val hasPermission: Boolean = false,
    val totalIndexed: Int = 0,
    val activeFilter: GalleryFilter = GalleryFilter.ALL,
    val query: String = "",
    val results: List<MediaAsset> = emptyList(),
    val tags: Map<Long, String> = emptyMap(),
    val errorMessage: String? = null
)
