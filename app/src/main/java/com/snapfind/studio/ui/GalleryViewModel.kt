package com.snapfind.studio.ui

import com.snapfind.studio.data.MediaStoreScanner
import com.snapfind.studio.data.TagStore
import com.snapfind.studio.model.GalleryFilter
import com.snapfind.studio.model.GalleryUiState
import com.snapfind.studio.model.MediaAsset
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale

class GalleryViewModel(
    private val scanner: MediaStoreScanner,
    private val tagStore: TagStore,
    private val scope: CoroutineScope
) {
    private var allAssets: List<MediaAsset> = emptyList()

    private val _uiState = MutableStateFlow(
        GalleryUiState(tags = tagStore.loadAll())
    )
    val uiState: StateFlow<GalleryUiState> = _uiState.asStateFlow()

    fun setPermissionGranted(granted: Boolean) {
        _uiState.update { it.copy(hasPermission = granted) }
        if (granted) {
            refreshGallery()
        } else {
            _uiState.update {
                it.copy(
                    isScanning = false,
                    errorMessage = "يرجى منح صلاحية الوصول للصور لفهرسة المعرض والبحث الذكي."
                )
            }
        }
    }

    fun refreshGallery() {
        if (!_uiState.value.hasPermission) return
        scope.launch {
            _uiState.update { it.copy(isScanning = true, errorMessage = null) }
            val output = scanner.scanImages()
            allAssets = output.items
            _uiState.update { state ->
                val filtered = computeFiltered(allAssets, state.query, state.activeFilter, state.tags)
                state.copy(
                    isScanning = false,
                    totalIndexed = allAssets.size,
                    results = filtered,
                    errorMessage = output.error
                )
            }
        }
    }

    fun onQueryChanged(newQuery: String) {
        _uiState.update { state ->
            val filtered = computeFiltered(allAssets, newQuery, state.activeFilter, state.tags)
            state.copy(query = newQuery, results = filtered)
        }
    }

    fun onFilterSelected(filter: GalleryFilter) {
        _uiState.update { state ->
            val filtered = computeFiltered(allAssets, state.query, filter, state.tags)
            state.copy(activeFilter = filter, results = filtered)
        }
    }

    fun saveTag(mediaId: Long, tagText: String) {
        scope.launch(Dispatchers.IO) {
            val updatedTags = tagStore.saveTag(mediaId, tagText)
            _uiState.update { state ->
                val filtered = computeFiltered(allAssets, state.query, state.activeFilter, updatedTags)
                state.copy(tags = updatedTags, results = filtered)
            }
        }
    }

    fun clearTag(mediaId: Long) {
        scope.launch(Dispatchers.IO) {
            val updatedTags = tagStore.clearTag(mediaId)
            _uiState.update { state ->
                val filtered = computeFiltered(allAssets, state.query, state.activeFilter, updatedTags)
                state.copy(tags = updatedTags, results = filtered)
            }
        }
    }

    private fun computeFiltered(
        items: List<MediaAsset>,
        rawQuery: String,
        filter: GalleryFilter,
        tags: Map<Long, String>
    ): List<MediaAsset> {
        val nowSec = System.currentTimeMillis() / 1000L
        val sevenDaysSec = 7L * 24L * 3600L
        val tokens = rawQuery.trim().lowercase(Locale.ROOT)
            .split("\\s+".toRegex())
            .filter { it.isNotBlank() }

        return items.filter { asset ->
            val tag = tags[asset.id].orEmpty()
            val bucketLower = asset.bucketName.lowercase(Locale.ROOT)
            val pathLower = asset.relativePath.lowercase(Locale.ROOT)
            val nameLower = asset.displayName.lowercase(Locale.ROOT)

            val filterMatch = when (filter) {
                GalleryFilter.ALL -> true
                GalleryFilter.RECENT -> (nowSec - asset.dateModifiedSec) <= sevenDaysSec
                GalleryFilter.SCREENSHOTS ->
                    bucketLower.contains("screenshot") || pathLower.contains("screenshot") ||
                        nameLower.contains("screenshot") || nameLower.contains("scr_")
                GalleryFilter.CAMERA ->
                    bucketLower.contains("camera") || pathLower.contains("dcim/camera")
                GalleryFilter.DOWNLOADS ->
                    bucketLower.contains("download") || pathLower.contains("download")
                GalleryFilter.TAGGED -> tag.isNotBlank()
            }

            if (!filterMatch) return@filter false

            if (tokens.isEmpty()) return@filter true
            val blob = asset.buildSearchBlob(tag)
            tokens.all { token -> blob.contains(token) }
        }
    }
}
