package online.youcd.paddleocr.llm

import android.util.Log
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Dns
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.xbill.DNS.ARecord
import org.xbill.DNS.DClass
import org.xbill.DNS.Lookup
import org.xbill.DNS.Name
import org.xbill.DNS.Record
import org.xbill.DNS.SimpleResolver
import org.xbill.DNS.Type
import java.net.InetAddress
import java.net.UnknownHostException
import java.security.Security
import java.util.concurrent.TimeUnit
import org.conscrypt.Conscrypt

/**
 * LLM 客户端 - OpenAI 兼容的 /chat/completions 接口封装
 *
 * 通过配置的 Base URL / API Key / 模型名，将 OCR 识别文本交给大模型修正。
 */
class LlmClient {

    companion object {
        private const val TAG = "LlmClient"
        private const val JSON_MEDIA_TYPE = "application/json; charset=utf-8"

        init {
            // 注册新版 Conscrypt（BoringSSL），修复旧系统 Conscrypt 与部分 CDN 的 TLS 兼容问题
            try {
                Security.insertProviderAt(Conscrypt.newProvider(), 1)
                Log.i(TAG, "已启用新版 Conscrypt TLS 提供方")
            } catch (e: Exception) {
                Log.w(TAG, "注册新版 Conscrypt 失败，使用系统默认", e)
            }
        }
    }

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        // 强制 HTTP/1.1，规避部分网络环境下 HTTP/2 连接读取超时的问题
        .protocols(listOf(Protocol.HTTP_1_1))
        // 自定义 DNS：优先公共 DNS 解析结果，规避运营商 DNS 污染（返回坏 IP）
        .dns(object : Dns {
            override fun lookup(hostname: String): List<InetAddress> {
                // 已知 DeepSeek 正常 CDN IP（运营商 DNS 劫持时优先使用）
                val knownGood = when (hostname) {
                    "api.deepseek.com" -> listOf("43.242.198.77", "175.12.122.167")
                    else -> emptyList()
                }.map { InetAddress.getByName(it) }
                val public = lookupWithPublicDns(hostname)
                val system = try {
                    Dns.SYSTEM.lookup(hostname)
                } catch (e: Exception) {
                    emptyList()
                }
                val combined = (knownGood + public + system).distinct()
                Log.i(TAG, "DNS $hostname -> ${combined.map { it.hostAddress }}")
                return combined.ifEmpty { throw UnknownHostException(hostname) }
            }
        })
        .build()

    /**
     * 通过国内公共 DNS 查询域名的 A 记录
     *
     * 使用 dnsjava 直接向可信公共 DNS 发起 UDP 查询，
     * 规避运营商 DNS 把域名解析到被污染/不可用 IP 的问题。
     */
    private fun lookupWithPublicDns(hostname: String): List<InetAddress> {
        val dnsServers = listOf("114.114.114.114", "223.5.5.5")
        val result = mutableListOf<InetAddress>()
        for (dnsServer in dnsServers) {
            try {
                val lookup = Lookup(Name.fromString("$hostname."), Type.A)
                lookup.setResolver(SimpleResolver(dnsServer))
                lookup.setCache(null)
                val records = lookup.run()
                records?.forEach { record ->
                    if (record is ARecord) {
                        result.add(record.address)
                    }
                }
                if (result.isNotEmpty()) break
            } catch (e: Exception) {
                Log.w(TAG, "公共 DNS $dnsServer 查询失败: ${e.message}")
            }
        }
        return result.distinct()
    }

    /**
     * 调用大模型修正 OCR 识别文本
     *
     * @param originalText OCR 识别出的原始文字
     * @param config LLM 连接配置
     * @return 修正后的文本（Markdown 格式）
     */
    suspend fun correctText(originalText: String, config: LlmConfig, imageBase64: String? = null): Result<String> {
        // 拼接提示词：将 {text} 替换为识别文本
        var prompt = config.prompt.replace("{text}", originalText)
        if (imageBase64 != null) {
            prompt += "\n\n附带图片为该段文字对应的原始图片，请结合图片内容修正识别错误。"
        }
        return chat(prompt, config, imageBase64)
    }

    /**
     * 测试 LLM 连接是否可用
     *
     * 发送一个简单的对话请求，验证 Base URL / API Key / 模型名配置是否正确。
     *
     * @param config LLM 连接配置
     * @return 成功时携带模型的简短回复
     */
    suspend fun testConnection(config: LlmConfig): Result<String> {
        return chat("请只回复\"连接成功\"四个字，不要加任何其他内容。", config)
    }

    /**
     * 获取服务商可用模型列表（OpenAI 兼容 GET /v1/models）
     *
     * @param baseUrl 服务 Base URL（末尾是否带 /v1 均可）
     * @param apiKey API Key
     * @return 成功时携带模型 id 列表
     */
    suspend fun fetchModels(baseUrl: String, apiKey: String): Result<List<String>> = withContext(Dispatchers.IO) {
        try {
            // 拼接 Base URL，兼容末尾是否带 /v1，并去除可能误填的 /chat/completions
            var url = baseUrl.trim().trimEnd('/')
            if (url.endsWith("/chat/completions")) {
                url = url.removeSuffix("/chat/completions")
            }
            if (!url.endsWith("/v1")) {
                url += "/v1"
            }
            val endpoint = "$url/models"
            Log.i(TAG, "请求模型列表: $endpoint")

            val request = Request.Builder()
                .url(endpoint)
                .addHeader("Authorization", "Bearer ${apiKey.trim()}")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                val responseBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    Log.e(TAG, "模型列表请求失败: HTTP ${response.code} $responseBody")
                    return@withContext Result.failure(
                        RuntimeException("获取模型列表失败 (HTTP ${response.code}): ${response.message}")
                    )
                }
                val root = JsonParser.parseString(responseBody).asJsonObject
                val data = root.getAsJsonArray("data")
                    ?: return@withContext Result.failure(RuntimeException("响应格式异常：缺少 data 字段"))
                val models = data.mapNotNull { it.asJsonObject.get("id")?.asString }
                Log.i(TAG, "获取到 ${models.size} 个模型")
                Result.success(models)
            }
        } catch (e: Exception) {
            Log.e(TAG, "获取模型列表异常", e)
            Result.failure(e)
        }
    }

    /**
     * 发送单条 user 消息的对话请求（OpenAI 兼容 /chat/completions）
     */
    private suspend fun chat(content: String, config: LlmConfig, imageBase64: String? = null): Result<String> {
        return withContext(Dispatchers.IO) {
            try {
                if (!config.isValid) {
                    return@withContext Result.failure(IllegalStateException("AI 服务未配置完整，请前往设置页填写"))
                }

                // 构造请求体（OpenAI 兼容格式）
                val body = JsonObject().apply {
                    addProperty("model", config.model)
                    addProperty("temperature", 0.1f)
                    // 未开启思考时携带 thinking:disabled 关闭思考（DeepSeek V3.1+ 支持）
                    if (!config.thinkingEnabled) {
                        add("thinking", JsonObject().apply {
                            addProperty("type", "disabled")
                        })
                    }
                    add("messages", JsonArray().apply {
                        add(JsonObject().apply {
                            addProperty("role", "user")
                            if (imageBase64 != null) {
                                // 多模态消息：文本 + 图片（OpenAI 兼容 image_url 格式）
                                add("content", JsonArray().apply {
                                    add(JsonObject().apply {
                                        addProperty("type", "text")
                                        addProperty("text", content)
                                    })
                                    add(JsonObject().apply {
                                        addProperty("type", "image_url")
                                        add("image_url", JsonObject().apply {
                                            addProperty("url", "data:image/jpeg;base64,$imageBase64")
                                        })
                                    })
                                })
                            } else {
                                addProperty("content", content)
                            }
                        })
                    })
                }

                // 拼接 Base URL，兼容末尾是否带 /v1
                val endpoint = buildEndpoint(config.baseUrl)
                val requestBody = body.toString()
                Log.i(TAG, "请求 LLM: $endpoint 模型=${config.model} bodyLen=${requestBody.length}")
                Log.i(TAG, "content 摘要: ${content.take(300).replace("\n", "\\n")}")

                val request = Request.Builder()
                    .url(endpoint)
                    .addHeader("Authorization", "Bearer ${config.apiKey}")
                    .addHeader("Content-Type", "application/json")
                    .post(requestBody.toRequestBody(JSON_MEDIA_TYPE.toMediaType()))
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
