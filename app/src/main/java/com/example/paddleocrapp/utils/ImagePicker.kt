package com.example.paddleocrapp.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.example.paddleocrapp.model.ImageItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 图片选择工具 - 从系统相册 Intent 中提取图片信息
 */
object ImagePicker {

    /**
     * 从相册选择结果中提取图片列表
     */
    suspend fun extractImageItems(context: Context, data: Intent?): List<ImageItem> {
        val uris = mutableListOf<Uri>()
        data?.clipData?.let { clipData ->
            for (i in 0 until clipData.itemCount) {
                uris.add(clipData.getItemAt(i).uri)
            }
        } ?: data?.data?.let { uri ->
            uris.add(uri)
        }
        return processUris(context, uris)
    }

    /**
     * 处理 URI 列表，获取图片详细信息
     */
    private suspend fun processUris(context: Context, uris: List<Uri>): List<ImageItem> =
        withContext(Dispatchers.IO) {
            uris.mapIndexedNotNull { index, uri ->
                getImageItemFromUri(context, uri, index.toLong(), index)
            }
        }

    /**
     * 从 URI 获取图片详细信息
     */
    private fun getImageItemFromUri(context: Context, uri: Uri, id: Long, index: Int): ImageItem? {
        return try {
            val projection = arrayOf(
                MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.DATA,
                MediaStore.Images.Media.DATE_TAKEN,
                MediaStore.Images.Media.DATE_MODIFIED,
                MediaStore.Images.Media.WIDTH,
                MediaStore.Images.Media.HEIGHT,
                MediaStore.Images.Media.SIZE
            )

            var name = ""
            var path = ""
            var dateTaken = 0L
            var dateModified = 0L
            var width = 0
            var height = 0
            var size = 0L

            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    name = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)) ?: ""
                    path = cursor.getString(cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATA)) ?: ""
                    dateTaken = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_TAKEN))
                    dateModified = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)) * 1000
                    width = cursor.getInt(cursor.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH))
                    height = cursor.getInt(cursor.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT))
                    size = cursor.getLong(cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE))
                }
            }

            // 如果 MediaStore 查询失败，尝试从 OpenableColumns 获取基本信息
            if (name.isEmpty()) {
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIndex >= 0) {
                            name = cursor.getString(nameIndex) ?: "unknown"
                        }
                        val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (sizeIndex >= 0) {
                            size = cursor.getLong(sizeIndex)
                        }
                    }
                }
            }

            // 如果拍摄时间为空，使用修改时间
            if (dateTaken == 0L) {
                dateTaken = dateModified
            }

            ImageItem(
                id = id,
                uri = uri,
                name = name,
                path = path,
                dateTaken = dateTaken,
                dateModified = dateModified,
                width = width,
                height = height,
                size = size,
                order = index
            )
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }
}
