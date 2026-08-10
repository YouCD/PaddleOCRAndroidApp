package com.example.paddleocrapp.ui.screen

import androidx.compose.ui.graphics.vector.ImageVector

/**
 * 设置分组模型
 *
 * 设置页按分组组织，每个分组对应一类配置（如 OCR 模型、AI 服务……）。
 */
data class SettingsGroup(
    val key: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector
)

/** AI 服务连接测试状态 */
internal sealed class AiTestState {
    object Idle : AiTestState()
    object Loading : AiTestState()
    data class Success(val message: String, val latencyMs: Long) : AiTestState()
    data class Error(val message: String) : AiTestState()
}

/** 服务商预设（选择后自动填充 Base URL 和推荐模型） */
internal data class AiProviderPreset(
    val id: String,
    val name: String,
    val baseUrl: String,
    val model: String
)

/** 内置服务商列表 */
internal val AI_PROVIDERS = listOf(
    AiProviderPreset(
        id = "siliconflow",
        name = "硅基流动 SiliconFlow",
        baseUrl = "https://api.siliconflow.cn/v1",
        model = "deepseek-ai/DeepSeek-V3"
    ),
    AiProviderPreset(
        id = "deepseek",
        name = "DeepSeek",
        baseUrl = "https://api.deepseek.com",
        model = "deepseek-chat"
    ),
    AiProviderPreset(
        id = "aliyun",
        name = "阿里云百炼",
        baseUrl = "https://dashscope.aliyuncs.com",
        model = "qwen-max"
    ),
    AiProviderPreset(
        id = "custom",
        name = "自定义",
        baseUrl = "",
        model = ""
    )
)
