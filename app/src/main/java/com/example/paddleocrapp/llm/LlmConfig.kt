package com.example.paddleocrapp.llm

import android.content.Context

/**
 * LLM 配置
 *
 * 从设置页保存的 SharedPreferences("ocr_settings") 中读取 AI 服务的连接参数。
 * 使用 OpenAI 兼容接口，可对接 DeepSeek / 通义 / 智谱 / Kimi 等主流模型服务。
 */
data class LlmConfig(
    val baseUrl: String,
    val apiKey: String,
    val model: String,
    val prompt: String
) {
    /** 判断配置是否完整可用 */
    val isValid: Boolean
        get() = baseUrl.isNotBlank() && apiKey.isNotBlank() && model.isNotBlank()

    companion object {
        private const val PREFS_NAME = "ocr_settings"

        /** 默认提示词模板，{text} 会被替换为 OCR 识别出的原始文字 */
        const val DEFAULT_PROMPT =
            "你是一个专业的 OCR 文字识别结果修正助手。" +
                "请修正以下 OCR 识别文本中的错误（错别字、漏字、多字、标点混乱等），" +
                "保持原有格式和换行结构，只输出修正后的文本，不要添加任何解释或前缀。\n\n" +
                "OCR 原始文本：\n{text}"

        /** 从 SharedPreferences 读取配置 */
        fun load(context: Context): LlmConfig {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return LlmConfig(
                baseUrl = prefs.getString("ai_base_url", "https://api.deepseek.com") ?: "",
                apiKey = prefs.getString("ai_api_key", "") ?: "",
                model = prefs.getString("ai_model", "deepseek-chat") ?: "",
                prompt = prefs.getString("ai_prompt", DEFAULT_PROMPT) ?: DEFAULT_PROMPT
            )
        }
    }
}
