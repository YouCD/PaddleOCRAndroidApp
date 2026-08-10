package com.example.paddleocrapp.viewmodel

import android.app.Application
import android.graphics.Bitmap
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.paddleocrapp.ocr.OCRManager
import com.example.paddleocrapp.ocr.OCRResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * 选区识别 ViewModel - 对用户框选的图片区域执行 OCR
 */
class RegionOCRViewModel(application: Application) : AndroidViewModel(application) {

    private val ocrManager = OCRManager(application.applicationContext)

    private val _recognizing = MutableStateFlow(false)
    val recognizing: StateFlow<Boolean> = _recognizing.asStateFlow()

    private val _result = MutableStateFlow<OCRResult?>(null)
    val result: StateFlow<OCRResult?> = _result.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    /**
     * 识别指定区域的图片
     */
    fun recognizeRegion(bitmap: Bitmap) {
        viewModelScope.launch {
            _recognizing.value = true
            _errorMessage.value = null
            try {
                if (!ocrManager.isReady()) {
                    val initialized = ocrManager.initialize()
                    if (!initialized) {
                        _errorMessage.value = ocrManager.initErrorMessage ?: "OCR 模型初始化失败"
                        return@launch
                    }
                }
                _result.value = ocrManager.recognize(bitmap)
            } catch (e: Exception) {
                _errorMessage.value = e.message ?: "识别失败"
            } finally {
                bitmap.recycle()
                _recognizing.value = false
            }
        }
    }

    fun clearResult() {
        _result.value = null
    }

    fun clearError() {
        _errorMessage.value = null
    }

    override fun onCleared() {
        super.onCleared()
        ocrManager.release()
    }
}
