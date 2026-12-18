package online.youcd.paddleocr.ui.screen

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog

/** 通用设置分组卡片 */
@Composable
internal fun SettingsGroupCard(
    group: SettingsGroup,
    actions: @Composable () -> Unit,
    content: @Composable () -> Unit
) {
    Card(colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = Sc.card)) {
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
                            .background(Sc.highlightBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = group.icon,
                            contentDescription = null,
                            tint = Sc.brandBlue,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.padding(start = 12.dp)) {
                        Text(text = group.title, style = MaterialTheme.typography.titleMedium, color = Sc.textPrimary)
                        Text(
                            text = group.subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = Sc.textSecondary
                        )
                    }
                }
                actions()
            }

            HorizontalDivider(color = Sc.divider, modifier = Modifier.padding(vertical = 16.dp))

            content()
        }
    }
}

/**
 * AI 服务分组（折叠面板结构）
 *
 * - Header：标题 + 恢复默认 + 连接状态卡片
 * - 连接配置（服务商选择 / Base URL / API Key）
 * - 模型与参数（模型名称 / 思考模式）
 * - 提示词模板（默认折叠，展开编辑）
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AiServiceGroup(
    baseUrl: String,
    apiKey: String,
    model: String,
    prompt: String,
    thinkingEnabled: Boolean,
    visionEnabled: Boolean,
    provider: String,
    connExpanded: Boolean,
    modelExpanded: Boolean,
    promptExpanded: Boolean,
    aiTestState: AiTestState,
    modelsState: AiModelsState,
    onTestConnection: () -> Unit,
    onProviderSelect: (String) -> Unit,
    onConnExpandedChange: (Boolean) -> Unit,
    onModelExpandedChange: (Boolean) -> Unit,
    onPromptExpandedChange: (Boolean) -> Unit,
    onBaseUrlChange: (String) -> Unit,
    onApiKeyChange: (String) -> Unit,
    onModelChange: (String) -> Unit,
    onPromptChange: (String) -> Unit,
    onThinkingChange: (Boolean) -> Unit,
    onVisionChange: (Boolean) -> Unit,
    onRestoreDefaults: () -> Unit,
    onFetchModels: () -> Unit
) {
    // 模型选择弹窗状态
    var showModelPicker by remember { mutableStateOf(false) }

    Card(colors = androidx.compose.material3.CardDefaults.cardColors(containerColor = Sc.card)) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            // ── Header：图标 + 标题 + 恢复默认 ──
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
                            .background(Sc.highlightBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.SmartToy, contentDescription = null, tint = Sc.brandBlue, modifier = Modifier.size(20.dp))
                    }
                    Column(modifier = Modifier.padding(start = 12.dp)) {
                        Text("AI 服务", style = MaterialTheme.typography.titleMedium, color = Sc.textPrimary)
                        Text(
                            text = "配置大模型接口，用于修正识别结果",
                            style = MaterialTheme.typography.bodySmall,
                            color = Sc.textSecondary
                        )
                    }
                }
                TextButton(onClick = onRestoreDefaults) {
                    Text("恢复默认", color = Sc.textSecondary)
                }
            }

            // ── 连接状态卡片 ──
            AiStatusCard(aiTestState = aiTestState, model = model, provider = provider)

            HorizontalDivider(color = Sc.divider, modifier = Modifier.padding(vertical = 16.dp))

            // ── 连接配置（折叠） ──
            CollapsibleSection(
                title = "连接配置",
                subtitle = "服务商 / Base URL / API Key",
                expanded = connExpanded,
                onToggle = { onConnExpandedChange(!connExpanded) }
            ) {
                // 服务商选择器
                ProviderSelector(provider = provider, onProviderChange = onProviderSelect)

                OutlinedTextField(
                    value = baseUrl,
                    onValueChange = onBaseUrlChange,
                    label = { Text("Base URL") },
                    placeholder = { Text("https://api.deepseek.com") },
                    singleLine = true,
                    colors = darkTextFieldColors(),
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                )

                // API Key（眼睛显隐）
                var apiKeyVisible by remember { mutableStateOf(false) }
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = onApiKeyChange,
                    label = { Text("API Key") },
                    singleLine = true,
                    visualTransformation = if (apiKeyVisible) {
                        VisualTransformation.None
                    } else {
                        PasswordVisualTransformation()
                    },
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Password),
                    colors = darkTextFieldColors(),
                    trailingIcon = {
                        IconButton(onClick = { apiKeyVisible = !apiKeyVisible }) {
                            Icon(
                                imageVector = if (apiKeyVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                contentDescription = if (apiKeyVisible) "隐藏 API Key" else "显示 API Key",
                                tint = Sc.textSecondary
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                )
                Text(
                    text = "您的 Key 仅存储在本地，不会上传服务器",
                    style = MaterialTheme.typography.bodySmall,
                    color = Sc.textSecondary,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            HorizontalDivider(color = Sc.divider, modifier = Modifier.padding(vertical = 12.dp))

            // ── 模型与参数（折叠） ──
            CollapsibleSection(
                title = "模型与参数",
                subtitle = "模型名称 / 思考模式",
                expanded = modelExpanded,
                onToggle = { onModelExpandedChange(!modelExpanded) }
            ) {
                OutlinedTextField(
                    value = model,
                    onValueChange = onModelChange,
                    label = { Text("模型名称") },
                    placeholder = { Text("deepseek-chat") },
                    singleLine = true,
                    colors = darkTextFieldColors(),
                    trailingIcon = {
                        // 刷新按钮：拉取模型列表并打开可搜索的选择弹窗
                        IconButton(
                            onClick = {
                                showModelPicker = true
                                onFetchModels()
                            },
                            enabled = modelsState !is AiModelsState.Loading
                        ) {
                            if (modelsState is AiModelsState.Loading) {
                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(
                                    Icons.Default.Refresh,
                                    contentDescription = "获取模型列表",
                                    tint = Sc.textSecondary
                                )
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().padding(top = 4.dp)
                )

                // 模型列表状态提示（点击右侧刷新按钮打开可搜索列表）
                when (val st = modelsState) {
                    is AiModelsState.Loaded -> {
                        Text(
                            text = if (st.models.isEmpty()) {
                                "该服务未返回模型列表，可手动输入"
                            } else {
                                "已获取 ${st.models.size} 个模型，点击右侧按钮搜索选择"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Sc.textSecondary,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    is AiModelsState.Error -> {
                        Text(
                            text = "获取模型列表失败：${st.message}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Sc.errorRed,
                            modifier = Modifier.padding(top = 8.dp)
                        )
                    }
                    else -> {}
                }

                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("思考模式", style = MaterialTheme.typography.bodyMedium, color = Sc.textPrimary)
                        Text(
                            text = "开启后保留思考过程，响应更慢；关闭可加快响应",
                            style = MaterialTheme.typography.bodySmall,
                            color = Sc.textSecondary
                        )
                    }
                    Switch(
                        checked = thinkingEnabled,
                        onCheckedChange = onThinkingChange,
                        colors = androidx.compose.material3.SwitchDefaults.colors(
                            checkedThumbColor = Sc.brandBlue,
                            checkedTrackColor = Sc.brandBlue.copy(alpha = 0.4f)
                        )
                    )
                }

                // 视觉模式：将原图随请求发送给多模态模型
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("发送原图给模型", style = MaterialTheme.typography.bodyMedium, color = Sc.textPrimary)
                        Text(
                            text = "需模型支持图片输入（如 qwen-vl / GPT-4o），结合原图修正识别结果，请求体积更大",
                            style = MaterialTheme.typography.bodySmall,
                            color = Sc.textSecondary
                        )
                    }
                    Switch(
                        checked = visionEnabled,
                        onCheckedChange = onVisionChange,
                        colors = androidx.compose.material3.SwitchDefaults.colors(
                            checkedThumbColor = Sc.brandBlue,
                            checkedTrackColor = Sc.brandBlue.copy(alpha = 0.4f)
                        )
                    )
                }
            }

            HorizontalDivider(color = Sc.divider, modifier = Modifier.padding(vertical = 12.dp))

            // ── 提示词模板（默认折叠） ──
            CollapsibleSection(
                title = "提示词模板",
                subtitle = promptSummary(prompt),
                expanded = promptExpanded,
                onToggle = { onPromptExpandedChange(!promptExpanded) }
            ) {
                OutlinedTextField(
                    value = prompt,
                    onValueChange = onPromptChange,
                    label = { Text("提示词") },
                    minLines = 6,
                    maxLines = 12,
                    colors = darkTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "提示词中的 {text} 会被替换为 OCR 识别出的原始文字。",
                    style = MaterialTheme.typography.bodySmall,
                    color = Sc.textSecondary,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            // ── 测试连接（AI 服务内部操作） ──
            OutlinedButton(
                onClick = onTestConnection,
                enabled = aiTestState !is AiTestState.Loading,
                modifier = Modifier.fillMaxWidth().padding(top = 16.dp).height(44.dp)
            ) {
                when (aiTestState) {
                    is AiTestState.Loading -> {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("测试中...")
                    }
                    else -> {
                        Icon(Icons.Default.CloudDone, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("测试连接", modifier = Modifier.padding(start = 6.dp))
                    }
                }
            }

            // ── 模型选择弹窗（可搜索列表） ──
            if (showModelPicker) {
                ModelPickerDialog(
                    modelsState = modelsState,
                    currentModel = model,
                    onDismiss = { showModelPicker = false },
                    onSelect = { name ->
                        onModelChange(name)
                        showModelPicker = false
                    }
                )
            }
        }
    }
}

/** 模型选择弹窗：搜索框 + 模型列表，点击选中 */
@Composable
private fun ModelPickerDialog(
    modelsState: AiModelsState,
    currentModel: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val models = (modelsState as? AiModelsState.Loaded)?.models.orEmpty()
    val filtered = if (query.isBlank()) models else models.filter { it.contains(query, ignoreCase = true) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Sc.card,
            modifier = Modifier.fillMaxWidth(0.92f)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (modelsState is AiModelsState.Loaded) "选择模型（${models.size}）" else "选择模型",
                        style = MaterialTheme.typography.titleMedium,
                        color = Sc.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "关闭", tint = Sc.textSecondary)
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text("搜索模型") },
                    singleLine = true,
                    colors = darkTextFieldColors(),
                    leadingIcon = {
                        Icon(Icons.Default.Search, contentDescription = null, tint = Sc.textSecondary)
                    },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                when (modelsState) {
                    is AiModelsState.Loading -> {
                        Row(
                            modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            CircularProgressIndicator(strokeWidth = 2.dp)
                        }
                    }
                    is AiModelsState.Error -> {
                        Text(
                            text = "获取失败：${(modelsState as AiModelsState.Error).message}",
                            style = MaterialTheme.typography.bodySmall,
                            color = Sc.errorRed,
                            modifier = Modifier.padding(vertical = 16.dp)
                        )
                    }
                    is AiModelsState.Loaded -> {
                        if (filtered.isEmpty()) {
                            Text(
                                text = if (models.isEmpty()) "该服务未返回模型列表" else "无匹配模型",
                                style = MaterialTheme.typography.bodySmall,
                                color = Sc.textSecondary,
                                modifier = Modifier.padding(vertical = 16.dp)
                            )
                        } else {
                            LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                                items(filtered) { name ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onSelect(name) }
                                            .padding(vertical = 12.dp, horizontal = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (name == currentModel) Sc.brandBlue else Sc.textPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (name == currentModel) {
                                            Icon(
                                                Icons.Default.Check,
                                                contentDescription = "当前模型",
                                                tint = Sc.brandBlue,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    else -> {}
                }
            }
        }
    }
}

/** 折叠分区标题 + 内容 */
@Composable
internal fun CollapsibleSection(
    title: String,
    subtitle: String?,
    expanded: Boolean,
    onToggle: () -> Unit,
    content: @Composable () -> Unit
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggle)
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = Sc.textPrimary)
                subtitle?.let {
                    Text(
                        text = it,
                        style = MaterialTheme.typography.bodySmall,
                        color = Sc.textSecondary,
                        maxLines = 1
                    )
                }
            }
            Icon(
                imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                contentDescription = if (expanded) "收起" else "展开",
                tint = Sc.textSecondary
            )
        }
        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.padding(top = 4.dp)) {
                content()
            }
        }
    }
}

/** 连接状态卡片：彩色圆点 + 状态 + 延迟 + 模型 */
@Composable
private fun AiStatusCard(aiTestState: AiTestState, model: String, provider: String) {
    val providerName = AI_PROVIDERS.firstOrNull { it.id == provider }?.name ?: "自定义"
    val (dotColor, bgColor, statusText) = when (aiTestState) {
        is AiTestState.Success -> Triple(Sc.successGreen, Sc.successGreen.copy(alpha = 0.12f), "已连接")
        is AiTestState.Error -> Triple(Sc.errorRed, Sc.errorRed.copy(alpha = 0.12f), "连接失败")
        is AiTestState.Loading -> Triple(Sc.warningYellow, Sc.warningYellow.copy(alpha = 0.12f), "检测中...")
        else -> Triple(Sc.textSecondary, Sc.textSecondary.copy(alpha = 0.1f), "未连接")
    }
    val latency = (aiTestState as? AiTestState.Success)?.latencyMs

    Surface(color = bgColor, shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
            Column(modifier = Modifier.padding(start = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(statusText, style = MaterialTheme.typography.bodyMedium, color = Sc.textPrimary)
                    if (aiTestState is AiTestState.Success && latency != null) {
                        Text(
                            text = " · $providerName · 延迟 $latency ms",
                            style = MaterialTheme.typography.bodySmall,
                            color = Sc.textSecondary,
                            modifier = Modifier.padding(start = 6.dp)
                        )
                    } else if (aiTestState !is AiTestState.Success) {
                        Text(
                            text = " · $providerName",
                            style = MaterialTheme.typography.bodySmall,
                            color = Sc.textSecondary,
                            modifier = Modifier.padding(start = 6.dp)
                        )
                    }
                }
                Text(
                    text = "模型: ${model.ifBlank { "未设置" }}",
                    style = MaterialTheme.typography.bodySmall,
                    color = Sc.textSecondary,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
    }
}

/** 服务商选择器（下拉选择后自动填充配置） */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProviderSelector(provider: String, onProviderChange: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val currentName = AI_PROVIDERS.firstOrNull { it.id == provider }?.name ?: "自定义"

    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = currentName,
            onValueChange = {},
            readOnly = true,
            label = { Text("服务商") },
            colors = darkTextFieldColors(),
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor()
                .fillMaxWidth()
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            AI_PROVIDERS.forEach { preset ->
                DropdownMenuItem(
                    text = { Text(preset.name) },
                    onClick = {
                        onProviderChange(preset.id)
                        expanded = false
                    }
                )
            }
        }
    }
}


private fun promptSummary(prompt: String): String {
    if (prompt.isBlank()) return "未设置"
    val preview = prompt.replace("\n", " ").trim()
    val summary = if (preview.length > 40) preview.take(40) + "..." else preview
    return "${prompt.length} 字 · $summary"
}

@Composable
internal fun SliderRow(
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
            color = Sc.brandBlue,
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}

@Composable
internal fun ThresholdSlider(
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
            Text(label, modifier = Modifier.weight(1f), color = Sc.textPrimary)
            Text(
                text = "${(value * 100).toInt()}%",
                style = MaterialTheme.typography.bodyMedium,
                fontFamily = FontFamily.Monospace,
                color = Sc.brandBlue
            )
            IconButton(onClick = onShowInfo, modifier = Modifier.size(28.dp)) {
                Icon(
                    Icons.Default.Info,
                    contentDescription = "关于$label",
                    tint = Sc.textSecondary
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
                .background(Brush.horizontalGradient(listOf(Sc.successGreen, Sc.errorRed)))
        )
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("低召回", style = MaterialTheme.typography.labelSmall, color = Sc.textSecondary)
            Text("高精度", style = MaterialTheme.typography.labelSmall, color = Sc.textSecondary)
        }
    }
}
