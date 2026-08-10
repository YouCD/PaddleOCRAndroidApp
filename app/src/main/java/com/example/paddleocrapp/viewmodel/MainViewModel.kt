package com.example.paddleocrapp.viewmodel

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import com.example.paddleocrapp.model.ImageItem
import com.example.paddleocrapp.model.SortMode
import com.example.paddleocrapp.utils.ImagePicker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * 主界面 ViewModel
 */
class MainViewModel : ViewModel() {

    private val _selectedImages = MutableStateFlow<List<ImageItem>>(emptyList())
    val selectedImages: StateFlow<List<ImageItem>> = _selectedImages.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    /**
     * 从分享/外部传入的 URI 列表创建 ImageItem 并加入列表
     */
    suspend fun addImagesFromUris(context: Context, uris: List<Uri>) {
        if (uris.isEmpty()) return
        val items = withContext(Dispatchers.IO) {
            val result = mutableListOf<ImageItem>()
            val existingUris = _selectedImages.value.mapTo(mutableSetOf()) { it.uri.toString() }
            var order = _selectedImages.value.size
            for (uri in uris) {
                if (!existingUris.add(uri.toString())) continue
                val item = ImageItem(
                    id = System.currentTimeMillis() + order.toLong(),
                    uri = uri,
                    name = "分享图片 ${order + 1}",
                    path = uri.toString(),
                    dateTaken = System.currentTimeMillis(),
                    dateModified = System.currentTimeMillis(),
                    width = 0,
                    height = 0,
                    size = 0L,
                    order = order
                )
                result.add(item)
                order++
            }
            result
        }
        if (items.isNotEmpty()) {
            addImages(items)
        }
    }

    /**
     * 添加图片（按 uri 去重，避免重复添加同一张图片导致列表 key 冲突）
     */
    fun addImages(images: List<ImageItem>) {
        val current = _selectedImages.value.toMutableList()
        val existingUris = current.mapTo(mutableSetOf()) { it.uri.toString() }
        for (image in images) {
            if (existingUris.add(image.uri.toString())) {
                current.add(image)
            }
        }
        _selectedImages.value = reorder(current)
    }

    /**
     * 移除图片
     */
    fun removeImage(imageItem: ImageItem) {
        val current = _selectedImages.value.toMutableList()
        current.remove(imageItem)
        _selectedImages.value = current
    }

    /**
     * 清空图片
     */
    fun clearImages() {
        _selectedImages.value = emptyList()
    }

    /**
     * 排序图片
     */
    fun sortImages(sortMode: SortMode) {
        val current = _selectedImages.value
        val sorted = when (sortMode) {
            SortMode.BY_DATE_TAKEN -> ImageItem.sortByDateTaken(current)
            SortMode.BY_DATE_MODIFIED -> ImageItem.sortByDateModified(current)
            SortMode.BY_NAME -> ImageItem.sortByName(current)
        }
        _selectedImages.value = sorted
    }

    /**
     * 移动项目位置
     */
    fun moveItem(fromPosition: Int, toPosition: Int) {
        val current = _selectedImages.value.toMutableList()
        if (fromPosition in current.indices && toPosition in current.indices) {
            val item = current.removeAt(fromPosition)
            current.add(toPosition, item)
            _selectedImages.value = reorder(current)
        }
    }

    /**
     * 按列表位置重排 order，保证序号连续唯一
     */
    private fun reorder(items: List<ImageItem>): List<ImageItem> {
        return items.mapIndexed { index, item -> item.copy(order = index) }
    }

    /**
     * 项目上移
     */
    fun moveItemUp(imageItem: ImageItem) {
        val current = _selectedImages.value
        val index = current.indexOf(imageItem)
        if (index > 0) {
            moveItem(index, index - 1)
        }
    }

    /**
     * 项目下移
     */
    fun moveItemDown(imageItem: ImageItem) {
        val current = _selectedImages.value
        val index = current.indexOf(imageItem)
        if (index >= 0 && index < current.size - 1) {
            moveItem(index, index + 1)
        }
    }

    /**
     * 更新图片的识别结果（从 TextResultActivity 返回）
     */
    fun updateRecognizedResults(updatedImages: List<ImageItem>) {
        val current = _selectedImages.value.toMutableList()
        for (updated in updatedImages) {
            val index = current.indexOfFirst { it.uri == updated.uri }
            if (index >= 0) {
                current[index] = updated
            }
        }
        _selectedImages.value = current
    }

    /**
     * 获取已识别的图片数量
     */
    fun getRecognizedCount(): Int {
        return _selectedImages.value.count { it.isRecognized }
    }

    /**
     * 获取所有已识别图片按当前顺序排列
     */
    fun getRecognizedImagesInOrder(): List<ImageItem> {
        return _selectedImages.value.filter { it.isRecognized }
    }

    /**
     * 是否有已识别的结果可以导出
     */
    fun hasRecognizedResults(): Boolean {
        return _selectedImages.value.any { it.isRecognized }
    }
}
