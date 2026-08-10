package com.example.paddleocrapp.llm

import android.util.Log
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.concurrent.TimeUnit

/**
 * LLM 客户端 - OpenAI 兼容的 /chat/completions 接口封装
 *
 * 通过配置的 Base URL / API Key / 模型名，将 OCR 识别文本交给大模型修正。
 */
class LlmClient {

    companion object {
        private const val TAG = "LlmClient"
        private const val JSON_MEDIA_TYPE = "application/json; charset=utf-8"
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    /**
     * 调用大模型修正 OCR 识别文本
     *
     * @param originalText OCR 识别出的原始文字
     * @param config LLM 连接配置
     * @return 修正后的文本（Markdown 格式）
     */
    suspend fun correctText(originalText: String, config: LlmConfig): Result<String> {
        return withContext(Dispatchers.IO) {
            try {
                if (!config.isValid) {
                    return@withContext Result.failure(IllegalStateException("AI 服务未配置完整，请前往设置页填写"))
                }

                // 拼接提示词：将 {text} 替换为识别文本
                val systemPrompt = config.prompt.replace("{text}", originalText)

                // 构造请求体（OpenAI 兼容格式）
                val body = JsonObject().apply {
                    addProperty("model", config.model)
                    addProperty("temperature", 0.1f)
                    add("messages", JsonArray().apply {
                        add(JsonObject().apply {
                            addProperty("role", "user")
                            addProperty("content", systemPrompt)
                        })
                    })
                }

                // 拼接 Base URL，兼容末尾是否带 /v1
                val endpoint = buildEndpoint(config.baseUrl)
                Log.i(TAG, "请求 LLM: $endpoint 模型=${config.model}")

                val request = Request.Builder()
                    .url(endpoint)
                    .addHeader("Authorization", "Bearer ${config.apiKey}")
                    .addHeader("Content-Type", "application/json")
                    .post(body.toString().toRequestBody(JSON_MEDIA_TYPE.toMediaType()))
                    .build()

                client.newCall(request).execute().use { response ->
                    val responseBody = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        Log.e(TAG, "LLM 请求失败: HTTP ${response.code} $responseBody")
                        return@withContext Result.failure(
                            RuntimeException("AI 服务请求失败 (HTTP ${response.code}): ${response.message}")
                        )
                    }

                    val content = parseContent(responseBody)
                    if (content.isNullOrBlank()) {
                        return@withContext Result.failure(RuntimeException("AI 返回内容为空"))
                    }

                    Result.success(content.trim())
                }
            } catch (e: Exception) {
                Log.e(TAG, "LLM 请求异常", e)
                Result.failure(e)
            }
        }
    }

    /**
     * 拼接请求地址：Base URL + /chat/completions
     *
     * 兼容以下 Base URL 写法：
     * - https://api.deepseek.com         -> https://api.deepseek.com/chat/completions
     * - https://api.deepseek.com/v1      -> https://api.deepseek.com/v1/chat/completions
     * - https://api.deepseek.com/v1/     -> https://api.deepseek.com/v1/chat/completions
     */
    private fun buildEndpoint(baseUrl: String): String {
        var url = baseUrl.trim().trimEnd('/')
        if (!url.endsWith("/chat/completions")) {
            url += "/chat/completions"
        }
        return url
    }

    /**
     * 解析 OpenAI 兼容响应的 choices[0].message.content
     */
    private fun parseContent(responseBody: String): String? {
        return try {
            val root = JsonParser.parseString(responseBody).asJsonObject
            val choices = root.getAsJsonArray("choices")
            if (choices.isEmpty) return null
            val message = choices[0].asJsonObject.getAsJsonObject("message")
            message.get("content")?.asString
        } catch (e: Exception) {
            Log.e(TAG, "解析 LLM 响应失败", e)
            null
        }
    }
}
