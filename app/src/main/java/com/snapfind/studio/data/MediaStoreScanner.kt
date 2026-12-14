package com.snapfind.studio.data

import android.content.ContentUris
import android.content.Context
import android.database.Cursor
import android.os.Build
import android.provider.MediaStore
import com.snapfind.studio.model.MediaAsset
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MediaStoreScanner(private val context: Context) {

    data class ScanOutput(
        val items: List<MediaAsset>,
        val error: String? = null
    )

    suspend fun scanImages(): ScanOutput = withContext(Dispatchers.IO) {
        val list = mutableListOf<MediaAsset>()
        val resolver = context.applicationContext.contentResolver
        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI

        val projection = buildList {
            add(MediaStore.Images.Media._ID)
            add(MediaStore.Images.Media.DISPLAY_NAME)
            add(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
            add(MediaStore.Images.Media.DATE_MODIFIED)
            add(MediaStore.Images.Media.SIZE)
            add(MediaStore.Images.Media.WIDTH)
            add(MediaStore.Images.Media.HEIGHT)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Images.Media.RELATIVE_PATH)
            }
        }.toTypedArray()

        val sortOrder = "${MediaStore.Images.Media.DATE_MODIFIED} DESC"

        try {
            resolver.query(collection, projection, null, null, sortOrder)?.use { cursor: Cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val bucketCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
                val wCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
                val hCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
                val relCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Images.Media.RELATIVE_PATH)
                } else {
                    -1
                }

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: ""
                    val bucket = cursor.getString(bucketCol) ?: "غير مصنف"
                    val dateMod = cursor.getLong(dateCol)
                    val size = cursor.getLong(sizeCol)
                    val width = cursor.getInt(wCol)
                    val height = cursor.getInt(hCol)
                    val relPath = if (relCol >= 0) cursor.getString(relCol) ?: "" else ""

                    val contentUri = ContentUris.withAppendedId(collection, id)
                    list.add(
                        MediaAsset(
                            id = id,
                            displayName = name,
                            bucketName = bucket,
                            relativePath = relPath,
                            dateModifiedSec = dateMod,
                            sizeBytes = size,
                            width = width,
                            height = height,
                            contentUri = contentUri
                        )
                    )
                }
            }
            ScanOutput(items = list, error = null)
        } catch (ex: Exception) {
            ScanOutput(items = list, error = ex.localizedMessage ?: "تعذر قراءة المعرض")
        }
    }
}
