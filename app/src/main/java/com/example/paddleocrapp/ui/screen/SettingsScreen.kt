package com.example.paddleocrapp.ui.screen

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.example.paddleocrapp.llm.LlmConfig
import com.example.paddleocrapp.ui.theme.DarkErrorRed
import com.example.paddleocrapp.ui.theme.DarkSuccessGreen
import com.example.paddleocrapp.ui.theme.ErrorRed
import com.example.paddleocrapp.ui.theme.SuccessGreen
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 设置分组模型
 *
 * 设置页按分组组织，每个分组对应一类配置（如 OCR 模型、通用、外观……）。
 * 未来新增配置类别时，只需在 groups 列表添加一个 [SettingsGroup] 并在渲染处
 * 增加对应的内容区块即可。
 */
data class SettingsGroup(
    val key: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(navController: NavHostController) {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("ocr_settings", Context.MODE_PRIVATE)

    var threadCount by remember { mutableIntStateOf(prefs.getInt("thread_count", 4)) }
    var detThreshold by remember { mutableFloatStateOf(prefs.getFloat("det_threshold", 0.45f)) }
    var recThreshold by remember { mutableFloatStateOf(prefs.getFloat("rec_threshold", 0.5f)) }

    // AI 服务配置
    var aiBaseUrl by remember {
        mutableStateOf(prefs.getString("ai_base_url", "https://api.deepseek.com") ?: "")
    }
    var aiApiKey by remember { mutableStateOf(prefs.getString("ai_api_key", "") ?: "") }
    var aiModel by remember {
        mutableStateOf(prefs.getString("ai_model", "deepseek-chat") ?: "")
    }
    var aiPrompt by remember {
        mutableStateOf(prefs.getString("ai_prompt", LlmConfig.DEFAULT_PROMPT) ?: LlmConfig.DEFAULT_PROMPT)
    }

    var showDetInfo by remember { mutableStateOf(false) }
    var showRecInfo by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    fun save(key: String, value: Any) {
        val editor = prefs.edit()
        when (value) {
            is Int -> editor.putInt(key, value)
            is Float -> editor.putFloat(key, value)
            is Boolean -> editor.putBoolean(key, value)
            is String -> editor.putString(key, value)
        }
        editor.apply()
    }

    fun restoreOcrDefaults() {
        threadCount = 4
        detThreshold = 0.45f
        recThreshold = 0.5f
        save("thread_count", 4)
        save("det_threshold", 0.45f)
        save("rec_threshold", 0.5f)
    }

    fun restoreAiDefaults() {
        aiBaseUrl = "https://api.deepseek.com"
        aiApiKey = ""
        aiModel = "deepseek-chat"
        aiPrompt = LlmConfig.DEFAULT_PROMPT
        save("ai_base_url", aiBaseUrl)
        save("ai_api_key", aiApiKey)
        save("ai_model", aiModel)
        save("ai_prompt", aiPrompt)
    }

    // 当前支持的配置分组（未来在此扩展）
    val groups = listOf(
        SettingsGroup(
            key = "ocr_model",
            title = "OCR 模型",
            subtitle = "调整识别引擎的性能与精度平衡",
            icon = Icons.Default.Tune
        ),
        SettingsGroup(
            key = "ai_service",
            title = "AI 服务",
            subtitle = "配置大模型接口，用于 AI 修正识别结果",
            icon = Icons.Default.SmartToy
        )
    )

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("设置") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 渲染所有配置分组（未来在此扩展）
            groups.forEach { group ->
                when (group.key) {
                    "ocr_model" -> SettingsGroupCard(
                        group = group,
                        actions = {
                            TextButton(onClick = { restoreOcrDefaults() }) {
                                Text("恢复默认")
                            }
                        }
                    ) {
                        // ── OCR 模型分组内容 ──
                        Text("线程数")
                        SliderRow(
                            value = threadCount.toFloat(),
                            onValueChange = {
                                threadCount = it.roundToInt()
                                save("thread_count", threadCount)
                            },
                            valueRange = 1f..16f,
                            steps = 14,
                            valueText = "$threadCount 线程"
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("1", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("4 ★ 推荐", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("8", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text("16", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }

                        HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))

                        ThresholdSlider(
                            label = "检测阈值",
                            value = detThreshold,
                            valueRange = 0.1f..0.9f,
                            steps = 7,
                            onValueChange = {
                                detThreshold = it
                                save("det_threshold", it)
                            },
                            onShowInfo = { showDetInfo = true }
                        )

                        HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))

                        ThresholdSlider(
                            label = "识别阈值",
                            value = recThreshold,
                            valueRange = 0.1f..0.9f,
                            steps = 7,
                            onValueChange = {
                                recThreshold = it
                                save("rec_threshold", it)
                            },
                            onShowInfo = { showRecInfo = true }
                        )
                    }

                    "ai_service" -> AiServiceGroup(
                        baseUrl = aiBaseUrl,
                        apiKey = aiApiKey,
                        model = aiModel,
                        prompt = aiPrompt,
                        onBaseUrlChange = {
                            aiBaseUrl = it
                            save("ai_base_url", it)
                        },
                        onApiKeyChange = {
                            aiApiKey = it
                            save("ai_api_key", it)
                        },
                        onModelChange = {
                            aiModel = it
                            save("ai_model", it)
                        },
                        onPromptChange = {
                            aiPrompt = it
                            save("ai_prompt", it)
                        },
                        onRestoreDefaults = { restoreAiDefaults() }
                    )
                }
            }

            Button(
                onClick = {
                    scope.launch { snackbarHostState.showSnackbar("设置已应用") }
                },
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("应用设置")
            }
        }
    }

    if (showDetInfo) {
        AlertDialog(
            onDismissRequest = { showDetInfo = false },
            title = { Text("检测阈值") },
            text = { Text("降低此值可识别更多候选区域，但可能引入噪声。") },
            confirmButton = {
                TextButton(onClick = { showDetInfo = false }) { Text("知道了") }
            }
        )
    }

    if (showRecInfo) {
        AlertDialog(
            onDismissRequest = { showRecInfo = false },
            title = { Text("识别阈值") },
            text = { Text("提高此值可提升结果可信度，但可能漏掉模糊文字。") },
            confirmButton = {
                TextButton(onClick = { showRecInfo = false }) { Text("知道了") }
            }
        )
    }
}

/**
 * 通用设置分组卡片
 *
 * 统一的头部样式（图标 + 标题 + 副标题 + 右侧操作区），内容通过 slot 传入，
 * 新增配置分组时复用此组件即可保持视觉一致。
 */
@Composable
private fun SettingsGroupCard(
    group: SettingsGroup,
    actions: @Composable () -> Unit,
    content: @Composable () -> Unit
) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = group.icon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.padding(start = 12.dp)) {
                        Text(
                            text = group.title,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = group.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                actions()
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))

            content()
        }
    }
}

/**
 * AI 服务分组：配置 OpenAI 兼容的大模型接口
 *
 * - Base URL：服务地址（如 https://api.deepseek.com）
 * - API Key：密钥
 * - 模型名：如 deepseek-chat
 * - 提示词：可自定义，{text} 会被替换为 OCR 原始文本
 */
@Composable
private fun AiServiceGroup(
    baseUrl: String,
    apiKey: String,
    model: String,
    prompt: String,
    onBaseUrlChange: (String) -> Unit,
    onApiKeyChange: (String) -> Unit,
    onModelChange: (String) -> Unit,
    onPromptChange: (String) -> Unit,
    onRestoreDefaults: () -> Unit
) {
    SettingsGroupCard(
        group = SettingsGroup(
            key = "ai_service",
            title = "AI 服务",
            subtitle = "配置大模型接口，用于 AI 修正识别结果",
            icon = Icons.Default.SmartToy
        ),
        actions = {
            TextButton(onClick = onRestoreDefaults) {
                Text("恢复默认")
            }
        }
    ) {
        OutlinedTextField(
            value = baseUrl,
            onValueChange = onBaseUrlChange,
            label = { Text("Base URL") },
            placeholder = { Text("https://api.deepseek.com") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = apiKey,
            onValueChange = onApiKeyChange,
            label = { Text("API Key") },
            singleLine = true,
            visualTransformation = PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
        )

        OutlinedTextField(
            value = model,
            onValueChange = onModelChange,
            label = { Text("模型名称") },
            placeholder = { Text("deepseek-chat") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
        )

        OutlinedTextField(
            value = prompt,
            onValueChange = onPromptChange,
            label = { Text("提示词") },
            minLines = 5,
            maxLines = 10,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
        )
        Text(
            text = "提示词中的 {text} 会被替换为 OCR 识别出的原始文字。",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 6.dp)
        )
    }
}

@Composable
private fun SliderRow(
    value: Float,
    onValueChange: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    valueText: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = valueText,
            style = MaterialTheme.typography.bodyMedium,
            fontFamily = FontFamily.Monospace,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}

@Composable
private fun ThresholdSlider(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    steps: Int,
    onValueChange: (Float) -> Unit,
    onShowInfo: () -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(label, modifier = Modifier.weight(1f))
            Text(
                text = "${(value * 100).toInt()}%",
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.primary
            )
            IconButton(onClick = onShowInfo, modifier = Modifier.size(28.dp)) {
                Icon(
                    Icons.Default.Info,
                    contentDescription = "关于$label",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            steps = steps
        )
        // 低召回（绿）→ 高精度（红）渐变条
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            if (isSystemInDarkTheme()) DarkSuccessGreen else SuccessGreen,
                            if (isSystemInDarkTheme()) DarkErrorRed else ErrorRed
                        )
                    )
                )
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("低召回", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("高精度", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
