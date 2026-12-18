package online.youcd.paddleocr.ui.screen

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

/** AI 模型列表获取状态 */
internal sealed class AiModelsState {
    object Idle : AiModelsState()
    object Loading : AiModelsState()
    data class Loaded(val models: List<String>) : AiModelsState()
    data class Error(val message: String) : AiModelsState()
}

/** 服务商预设（选择后自动填充 Base URL 和推荐模型） */
internal data class AiProviderPreset(
    val id: String,
    val name: String,
    val baseUrl: String,
    val model: String
)

/** 内置服务商列表（统一按 OpenAI 兼容接口处理） */
internal val AI_PROVIDERS = listOf(
    AiProviderPreset(
        id = "openai_compatible",
        name = "OpenAI 兼容",
        baseUrl = "",
        model = ""
    )
)
