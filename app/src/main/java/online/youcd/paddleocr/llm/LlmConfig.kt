package online.youcd.paddleocr.llm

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
    val prompt: String,
    /** 是否开启思考模式（false 时请求携带 thinking:disabled 关闭思考，加快响应） */
    val thinkingEnabled: Boolean = false,
    /** 是否将原图发送给多模态模型（需模型支持图片输入） */
    val visionEnabled: Boolean = false
) {
    /** 判断配置是否完整可用 */
    val isValid: Boolean
        get() = baseUrl.isNotBlank() && apiKey.isNotBlank() && model.isNotBlank()

    companion object {
        private const val PREFS_NAME = "ocr_settings"

        /** 默认提示词模板，{text} 会被替换为 OCR 识别出的原始文字 */
        val DEFAULT_PROMPT =
            """你是一个专业的 OCR 文字识别结果修正助手。请修正以下 OCR 识别文本中的错误，并输出修正后的结果。

处理要求：
1. **文字修正**：修正错别字、漏字、多字、标点符号错误；将乱码、形近字错误还原为正确内容，根据上下文语义合理推测
2. **乱码处理**：对于严重乱码且无法推测原意的部分，删除明显无意义的乱码字符，保留可识别的有效信息；若关键信息无法识别，用"[识别不清]"标注，禁止直接输出无意义字符串
3. **格式还原**：根据文本实际内容类型（如聊天记录、文章、表格、票据、书籍段落等），自动判断并还原为符合该类内容特征的合理排版与换行结构，条目之间清晰分隔，不要将所有内容合并成连续无换行的文本块
4. **信息保留**：完整保留数字、金额、时间、特殊标记（如[图片]、[链接]）、编号、符号等关键信息，不遗漏、不篡改
5. **结构保持**：保持原文的段落边界和逻辑分段，不随意打乱原有内容的先后顺序
6. **纯文本输出**：只输出修正后的文本及其合理排版，严禁添加"修正结果"、"以下是优化后的文本"等任何前缀、解释、总结或 markdown 代码块标记

OCR 原始文本：
{text}""".trim()

        /** 从 SharedPreferences 读取配置（trim 掉首尾空白，避免粘贴时带入换行/空格） */
        fun load(context: Context): LlmConfig {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            return LlmConfig(
                baseUrl = (prefs.getString("ai_base_url", "https://api.deepseek.com") ?: "").trim(),
                apiKey = (prefs.getString("ai_api_key", "") ?: "").trim(),
                model = (prefs.getString("ai_model", "deepseek-v4-flash") ?: "").trim(),
                prompt = (prefs.getString("ai_prompt", DEFAULT_PROMPT) ?: DEFAULT_PROMPT).trim(),
                thinkingEnabled = prefs.getBoolean("ai_thinking", false),
                visionEnabled = prefs.getBoolean("ai_vision", false)
            )
        }
    }
}
