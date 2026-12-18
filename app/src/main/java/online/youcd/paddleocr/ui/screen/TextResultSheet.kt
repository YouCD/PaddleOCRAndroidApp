package online.youcd.paddleocr.ui.screen

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.TextView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import online.youcd.paddleocr.llm.LlmClient
import online.youcd.paddleocr.llm.LlmConfig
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
 * 用于展示 OCR 识别出的文字，并支持 AI 修正。
 * 原始识别文字与 AI 修正结果各带独立的复制 / 分享操作。
 *
 * @param title 弹窗标题（如页码 / "识别结果"）
 * @param subtitle 可选副标题（如置信度）
 * @param text 识别出的原始文字
 * @param imageBitmap 可选原图（视觉模式下随请求发送给多模态模型）
 * @param onDismiss 关闭弹窗回调
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TextResultSheet(
    title: String,
    subtitle: String? = null,
    text: String,
    imageBitmap: Bitmap? = null,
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

    fun shareContent(content: String) {
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, content)
        }
        context.startActivity(Intent.createChooser(shareIntent, "分享识别结果"))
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

            // ── 原始识别文字（自带复制 / 分享） ──
            Row(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "原始识别文字",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = { copyToClipboard(text) }) {
                    Icon(
                        Icons.Default.ContentCopy,
                        contentDescription = "复制原始文字",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = { shareContent(text) }) {
                    Icon(
                        Icons.Default.Share,
                        contentDescription = "分享原始文字",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Card(modifier = Modifier.fillMaxWidth()) {
                SelectionContainer {
                    Text(
                        text = text.ifBlank { "未识别到文字" },
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.fillMaxWidth().padding(16.dp)
                    )
                }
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
                                    // 视觉模式：将原图压缩编码后随请求发送
                                    var imageBase64: String? = null
                                    if (config.visionEnabled && imageBitmap != null) {
                                        val baos = java.io.ByteArrayOutputStream()
                                        imageBitmap.compress(Bitmap.CompressFormat.JPEG, 85, baos)
                                        imageBase64 = android.util.Base64.encodeToString(
                                            baos.toByteArray(), android.util.Base64.NO_WRAP
                                        )
                                    }
                                    val result = LlmClient().correctText(text, config, imageBase64)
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
                    // AI 修正结果（自带复制 / 分享）
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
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
                        IconButton(onClick = { shareContent(state.correctedText) }) {
                            Icon(
                                Icons.Default.Share,
                                contentDescription = "分享修正结果",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    Card(modifier = Modifier.fillMaxWidth()) {
                        val textColor = MaterialTheme.colorScheme.onSurface.toArgb()
                        AndroidView(
                            factory = { ctx ->
                                TextView(ctx).apply {
                                    textSize = 15f
                                    setTextIsSelectable(true)
                                    setPadding(16, 12, 16, 12)
                                    setTextColor(textColor)
                                }
                            },
                            update = { tv ->
                                tv.setTextColor(textColor)
                                markwon.setMarkdown(tv, state.correctedText)
                            }
                        )
                    }
                }

                is AiCorrectionState.Error -> {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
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
        }
    }
}
