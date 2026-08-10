package com.example.paddleocrapp.ui.screen

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * OCR 模型分组（折叠面板结构）
 *
 * - Header：图标 + 标题 + 恢复默认
 * - 性能参数（线程数）
 * - 检测参数（检测阈值）
 * - 识别参数（识别阈值）
 */
@Composable
internal fun OcrModelGroup(
    threadCount: Int,
    detThreshold: Float,
    recThreshold: Float,
    perfExpanded: Boolean,
    detExpanded: Boolean,
    recExpanded: Boolean,
    onThreadCountChange: (Int) -> Unit,
    onDetThresholdChange: (Float) -> Unit,
    onRecThresholdChange: (Float) -> Unit,
    onPerfExpandedChange: (Boolean) -> Unit,
    onDetExpandedChange: (Boolean) -> Unit,
    onRecExpandedChange: (Boolean) -> Unit,
    onShowDetInfo: () -> Unit,
    onShowRecInfo: () -> Unit,
    onRestoreDefaults: () -> Unit
) {
    SettingsGroupCard(
        group = SettingsGroup(
            key = "ocr_model",
            title = "OCR 模型",
            subtitle = "调整识别引擎的性能与精度平衡",
            icon = Icons.Default.Tune
        ),
        actions = {
            TextButton(onClick = onRestoreDefaults) {
                Text("恢复默认", color = Sc.textSecondary)
            }
        }
    ) {
        // ── 性能参数（折叠） ──
        CollapsibleSection(
            title = "性能参数",
            subtitle = "CPU 推理线程数",
            expanded = perfExpanded,
            onToggle = { onPerfExpandedChange(!perfExpanded) }
        ) {
            Text("线程数", color = Sc.textPrimary)
            SliderRow(
                value = threadCount.toFloat(),
                onValueChange = { onThreadCountChange(it.roundToInt()) },
                valueRange = 1f..16f,
                steps = 14,
                valueText = "$threadCount 线程"
            )
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("1", style = MaterialTheme.typography.labelSmall, color = Sc.textSecondary)
                Text("4 ★ 推荐", style = MaterialTheme.typography.labelSmall, color = Sc.textSecondary)
                Text("8", style = MaterialTheme.typography.labelSmall, color = Sc.textSecondary)
                Text("16", style = MaterialTheme.typography.labelSmall, color = Sc.textSecondary)
            }
        }

        HorizontalDivider(color = Sc.divider, modifier = Modifier.padding(vertical = 12.dp))

        // ── 检测参数（折叠） ──
        CollapsibleSection(
            title = "检测参数",
            subtitle = "文本检测（DB）阈值",
            expanded = detExpanded,
            onToggle = { onDetExpandedChange(!detExpanded) }
        ) {
            ThresholdSlider(
                label = "检测阈值",
                value = detThreshold,
                valueRange = 0.1f..0.9f,
                steps = 7,
                onValueChange = onDetThresholdChange,
                onShowInfo = onShowDetInfo
            )
        }

        HorizontalDivider(color = Sc.divider, modifier = Modifier.padding(vertical = 12.dp))

        // ── 识别参数（折叠） ──
        CollapsibleSection(
            title = "识别参数",
            subtitle = "识别结果置信度阈值",
            expanded = recExpanded,
            onToggle = { onRecExpandedChange(!recExpanded) }
        ) {
            ThresholdSlider(
                label = "识别阈值",
                value = recThreshold,
                valueRange = 0.1f..0.9f,
                steps = 7,
                onValueChange = onRecThresholdChange,
                onShowInfo = onShowRecInfo
            )
        }
    }
}
