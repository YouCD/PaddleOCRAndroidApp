package com.example.paddleocrapp.ui.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.TextView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.paddleocrapp.llm.LlmClient
import com.example.paddleocrapp.llm.LlmConfig
import io.noties.markwon.Markwon
import kotlinx.coroutines.launch

/** AI 修正过程状态 */
private sealed class AiCorrectionState {
    object Idle : AiCorrectionState()
    object Loading : AiCorrectionState()
    data class Success(val correctedText: String) : AiCorrectionState()
    data class Error(val message: String) : AiCorrectionState()
}

/**
 * 统一的识别结果弹窗
 *
 * 用于展示 OCR 识别出的文字，并支持：
 * - AI 修正（调用配置好的 LLM 服务，返回内容以 Markdown 渲染）
 * - 复制 / 分享
 *
 * 批量识别页与局部选区识别共用此组件。
 *
 * @param title 弹窗标题（如页码 / "识别结果"）
 * @param subtitle 可选副标题（如置信度）
 * @param text 识别出的原始文字
 * @param onDismiss 关闭弹窗回调
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextResultSheet(
    title: String,
    subtitle: String? = null,
    text: String,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var aiState by remember { mutableStateOf<AiCorrectionState>(AiCorrectionState.Idle) }
    val markwon = remember { Markwon.create(context) }

    val hasText = text.isNotBlank()

    fun copyToClipboard(content: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText("OCR 识别文字", content))
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 40.dp)
                .verticalScroll(rememberScrollState())
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(top = 4.dp)
            )
            subtitle?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            // 原始识别文字
            Card(modifier = Modifier.fillMaxWidth().padding(top = 12.dp)) {
                Text(
                    text = text.ifBlank { "未识别到文字" },
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.fillMaxWidth().padding(16.dp)
                )
            }

            // ── AI 修正区域 ──
            when (val state = aiState) {
                is AiCorrectionState.Idle -> {
                    if (hasText) {
                        Button(
                            onClick = {
                                aiState = AiCorrectionState.Loading
                                scope.launch {
                                    val config = LlmConfig.load(context)
                                    val result = LlmClient().correctText(text, config)
                                    result.onSuccess { corrected ->
                                        aiState = AiCorrectionState.Success(corrected)
                                    }.onFailure { e ->
                                        aiState = AiCorrectionState.Error(
                                            e.message ?: "AI 修正失败"
                                        )
                                    }
                                }
                            },
                            modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
                        ) {
                            Icon(
                                Icons.Default.AutoFixHigh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Text("AI 修正", modifier = Modifier.padding(start = 8.dp))
                        }
                    }
                }

                is AiCorrectionState.Loading -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp))
                        Text(
                            text = "AI 修正中，请稍候...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(start = 10.dp)
                        )
                    }
                }

                is AiCorrectionState.Success -> {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "AI 修正结果",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { copyToClipboard(state.correctedText) }) {
                            Icon(
                                Icons.Default.ContentCopy,
                                contentDescription = "复制修正结果",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Card(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
                        AndroidView(
                            factory = { ctx ->
                                TextView(ctx).apply {
                                    textSize = 15f
                                    setTextIsSelectable(true)
                                    setPadding(16, 12, 16, 12)
                                }
                            },
                            update = { tv ->
                                markwon.setMarkdown(tv, state.correctedText)
                            }
                        )
                    }
                }

                is AiCorrectionState.Error -> {
                    HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { aiState = AiCorrectionState.Idle }) {
                            Text("重试")
                        }
                    }
                }
            }

            // ── 底部操作 ──
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedButton(
                    onClick = { copyToClipboard(text) },
                    modifier = Modifier.weight(1f)
                ) { Text("复制") }
                OutlinedButton(
                    onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, text)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, "分享识别结果"))
                    },
                    modifier = Modifier.weight(1f)
                ) { Text("分享") }
            }
        }
    }
}
