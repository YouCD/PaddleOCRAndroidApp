package com.example.paddleocrapp.ocr

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * OCR 管理器 - 负责引擎初始化和图片识别
 *
 * 优先使用 PP-OCRv6 ONNX Runtime 引擎（如果模型文件就绪），
 * 否则降级使用 Google ML Kit 引擎。
 */
class OCRManager(private val context: Context) {

    companion object {
        private const val TAG = "OCRManager"
        private const val MODEL_DIR = "models"

        /** 设置存储名称（与设置页保持一致） */
        private const val PREFS_NAME = "ocr_settings"

        /** 内置模型文件清单 */
        private val MODEL_FILES = listOf(
            "PP-OCRv6_medium_det.onnx",
            "PP-OCRv6_medium_rec.onnx",
            "ppocrv6_dict.txt"
        )
    }

    /**
     * 从设置中读取用户配置的 OCR 参数
     */
    private fun loadUserConfig(): OCRConfig {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return OCRConfig(
            cpuThreadNum = prefs.getInt("thread_count", 4).coerceIn(1, 16),
            detDbBoxThresh = prefs.getFloat("det_threshold", 0.45f).coerceIn(0.1f, 0.9f),
            recScoreThreshold = prefs.getFloat("rec_threshold", 0.5f).coerceIn(0.1f, 0.9f)
        )
    }

    private val userConfig: OCRConfig
        get() = loadUserConfig()

    /** OCR 引擎接口 */
    interface OCREngineInterface {
        fun initialize(): Boolean
        fun recognize(bitmap: Bitmap): OCRResult
        fun release()
    }

    /** 当前使用的引擎 */
    private var engine: OCREngineInterface? = null

    /** 引擎是否已初始化 */
    private var isInitialized = false

    /** 初始化错误消息 */
    var initErrorMessage: String? = null
        private set

    /** 当前引擎名称 */
    var engineName: String = "未初始化"
        private set

    /**
     * 初始化 OCR 引擎
     */
    suspend fun initialize(): Boolean = withContext(Dispatchers.IO) {
        try {
            Log.i(TAG, "开始初始化 OCR 管理器...")

            // 方案1: 尝试 PP-OCRv6 ONNX 引擎
            Log.i(TAG, "尝试使用 PP-OCRv6 ONNX Runtime 引擎...")
            val paddleEngine = createPaddleEngine()
            if (paddleEngine != null && paddleEngine.initialize()) {
                engine = paddleEngine
                engineName = "PP-OCRv6"
                isInitialized = true
                initErrorMessage = null
                Log.i(TAG, "PP-OCRv6 引擎初始化成功")
                return@withContext true
            }
            paddleEngine?.release()
            Log.w(TAG, "PP-OCRv6 引擎初始化失败，降级到 ML Kit")

            // 方案2: 使用 ML Kit 引擎
            Log.i(TAG, "使用 Google ML Kit 引擎...")
            val mlKitEngine = MLKitEngine()
            if (mlKitEngine.initialize()) {
                engine = mlKitEngine
                engineName = "Google ML Kit"
                isInitialized = true
                initErrorMessage = null
                Log.i(TAG, "ML Kit 引擎初始化成功")
                return@withContext true
            } else {
                mlKitEngine.release()
            }

            initErrorMessage = "OCR 引擎初始化失败。\n\n请检查网络连接后重试。"
            Log.e(TAG, "所有 OCR 引擎初始化失败")
            false
        } catch (e: Exception) {
            initErrorMessage = "OCR 初始化异常: ${e.message}"
            Log.e(TAG, "OCR 管理器初始化异常", e)
            false
        }
    }

    /**
     * 识别单张图片
     */
    suspend fun recognize(bitmap: Bitmap): OCRResult = withContext(Dispatchers.Default) {
        if (!isInitialized || engine == null) {
            return@withContext OCRResult.error("OCR 未初始化")
        }
        try {
            engine!!.recognize(bitmap)
        } catch (e: Exception) {
            Log.e(TAG, "识别失败", e)
            OCRResult.error(e.message ?: "识别失败")
        }
    }

    /**
     * 释放资源
     */
    fun release() {
        engine?.release()
        engine = null
        isInitialized = false
        Log.i(TAG, "OCR 管理器资源已释放")
    }

    fun isReady(): Boolean = isInitialized

    /**
     * 创建 PP-OCRv6 ONNX 引擎（如果模型文件就绪）
     */
    private fun createPaddleEngine(): OCREngine? {
        return try {
            // 确保模型文件已从 assets 复制到 filesDir
            copyModelFilesFromAssets()

            val modelDir = File(context.filesDir, MODEL_DIR)
            val detModel = File(modelDir, "PP-OCRv6_medium_det.onnx")
            val recModel = File(modelDir, "PP-OCRv6_medium_rec.onnx")
            val labelFile = File(modelDir, "ppocrv6_dict.txt")

            // 检查所有模型文件是否存在
            if (!detModel.exists() || !recModel.exists() || !labelFile.exists()) {
                Log.w(TAG, "PP-OCRv6 模型文件不完整")
                return null
            }

            val config = OCRConfig(
                detModelPath = detModel.absolutePath,
                recModelPath = recModel.absolutePath,
                labelPath = labelFile.absolutePath,
                cpuThreadNum = userConfig.cpuThreadNum,
                detDbBoxThresh = userConfig.detDbBoxThresh,
                recScoreThreshold = userConfig.recScoreThreshold
            )

            Log.i(
                TAG,
                "PP-OCRv6 配置: 线程=${config.cpuThreadNum}, " +
                    "检测阈值=${config.detDbBoxThresh}, " +
                    "识别阈值=${config.recScoreThreshold}"
            )

            OCREngine(config)
        } catch (e: Exception) {
            Log.w(TAG, "创建 PP-OCRv6 引擎失败: ${e.message}")
            null
        }
    }

    /**
     * 从 assets 复制模型文件
     */
    private fun copyModelFilesFromAssets() {
        val modelDir = File(context.filesDir, MODEL_DIR)
        if (!modelDir.exists()) modelDir.mkdirs()

        for (filename in MODEL_FILES) {
            val destFile = File(modelDir, filename)
            if (!destFile.exists() || destFile.length() == 0L) {
                try {
                    context.assets.open("models/$filename").use { input ->
                        FileOutputStream(destFile).use { output ->
                            input.copyTo(output)
                        }
                    }
                    Log.d(TAG, "复制模型: $filename")
                } catch (e: Exception) {
                    Log.w(TAG, "复制模型失败: $filename")
                }
            }
        }
    }
}
