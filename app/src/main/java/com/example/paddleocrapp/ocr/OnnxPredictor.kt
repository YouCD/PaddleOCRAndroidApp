package com.example.paddleocrapp.ocr

import android.util.Log
import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtException
import ai.onnxruntime.OrtSession
import java.nio.FloatBuffer
import java.util.Collections

/**
 * ONNX Runtime 预测器封装
 *
 * 通过 ONNX Runtime Android 库执行模型推理，
 * 接口：loadModel / run / getOutputShape / release。
 */
class OnnxPredictor {

    companion object {
        private const val TAG = "OnnxPredictor"

        /** ONNX Runtime 全局环境（进程内单例） */
        private var environment: OrtEnvironment? = null

        private fun getEnvironment(): OrtEnvironment {
            if (environment == null) {
                environment = OrtEnvironment.getEnvironment()
            }
            return environment!!
        }
    }

    /** ONNX 推理会话 */
    private var session: OrtSession? = null

    /** 模型是否已加载 */
    private var isLoaded = false

    /** 最近一次推理的输出形状缓存 */
    private var outputShape: LongArray = LongArray(0)

    /**
     * 加载 ONNX 模型
     *
     * @param modelPath 模型文件路径
     * @param threadNum CPU 推理线程数
     */
    fun loadModel(modelPath: String, threadNum: Int = 4): Boolean {
        return try {
            val options = OrtSession.SessionOptions()
            options.setIntraOpNumThreads(threadNum)
            options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)

            session = getEnvironment().createSession(modelPath, options)
            isLoaded = session != null
            if (isLoaded) {
                Log.i(TAG, "模型加载成功: $modelPath")
            } else {
                Log.e(TAG, "模型加载失败: $modelPath")
            }
            isLoaded
        } catch (e: Exception) {
            Log.e(TAG, "模型加载失败: $modelPath", e)
            isLoaded = false
            false
        }
    }

    /**
     * 执行模型推理
     *
     * @param inputData 输入数据（NCHW float 展开）
     * @param shape 输入张量形状
     * @return 输出张量数据（展平的 float 数组）
     */
    fun run(inputData: FloatArray, shape: LongArray): FloatArray {
        val sess = session ?: return floatArrayOf()
        return try {
            val inputName = sess.inputNames.firstOrNull() ?: return floatArrayOf()
            val buffer = FloatBuffer.wrap(inputData)
            OnnxTensor.createTensor(getEnvironment(), buffer, shape).use { input ->
                val inputs = Collections.singletonMap(inputName, input)
                sess.run(inputs).use { result ->
                    val output = result.get(0) as? OnnxTensor ?: return floatArrayOf()
                    outputShape = output.info.shape
                    return output.floatBuffer.remaining().let { size ->
                        val data = FloatArray(size)
                        output.floatBuffer.get(data)
                        data
                    }
                }
            }
        } catch (e: OrtException) {
            Log.e(TAG, "推理失败", e)
            floatArrayOf()
        } catch (e: Exception) {
            Log.e(TAG, "推理失败", e)
            floatArrayOf()
        }
    }

    /**
     * 获取最近一次推理的输出形状
     */
    fun getOutputShape(): LongArray = outputShape

    /**
     * 释放预测器资源
     */
    fun release() {
        try {
            session?.close()
        } catch (e: Exception) {
            Log.w(TAG, "释放会话异常", e)
        }
        session = null
        isLoaded = false
        outputShape = LongArray(0)
    }

    fun isReady(): Boolean = isLoaded && session != null
}
