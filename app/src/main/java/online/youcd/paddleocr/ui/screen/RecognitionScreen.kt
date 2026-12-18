package online.youcd.paddleocr.ui.screen

import androidx.activity.ComponentActivity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.TextView
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import coil3.compose.AsyncImage
import online.youcd.paddleocr.llm.LlmClient
import online.youcd.paddleocr.llm.LlmConfig
import online.youcd.paddleocr.utils.BitmapUtils
import online.youcd.paddleocr.model.PageData
import online.youcd.paddleocr.model.RecognitionState
import online.youcd.paddleocr.ui.Routes
import online.youcd.paddleocr.utils.FileExporter
import online.youcd.paddleocr.viewmodel.MainViewModel
import online.youcd.paddleocr.viewmodel.TextResultViewModel
import io.noties.markwon.Markwon
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** 页面内 AI 修正过程状态 */
private sealed class AiCorrectionUiState {
    object Idle : AiCorrectionUiState()
    object Loading : AiCorrectionUiState()
    data class Success(val correctedText: String) : AiCorrectionUiState()
    data class Error(val message: String) : AiCorrectionUiState()
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecognitionScreen(navController: NavHostController) {
    val context = LocalContext.current
    val activity = context as ComponentActivity
    val mainViewModel: MainViewModel = viewModel(viewModelStoreOwner = activity)
    val textResultViewModel: TextResultViewModel = viewModel()
    val images by mainViewModel.selectedImages.collectAsStateWithLifecycle()
    val state by textResultViewModel.recognitionState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var menuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (images.isEmpty()) {
            navController.popBackStack()
            return@LaunchedEffect
        }
        textResultViewModel.startRecognition(images)
    }

    DisposableEffect(Unit) {
        onDispose {
            val updated = textResultViewModel.getUpdatedImages()
            if (updated.isNotEmpty()) {
                mainViewModel.updateRecognizedResults(updated)
            }
        }
    }

    val successPages = (state as? RecognitionState.Success)?.pages.orEmpty()
    val pagerState = rememberPagerState(initialPage = 0, pageCount = { successPages.size })

    // 页面内 AI 修正状态（记录针对哪一页）
    var aiPageIndex by remember { mutableStateOf(-1) }
    var aiState by remember { mutableStateOf<AiCorrectionUiState>(AiCorrectionUiState.Idle) }

    fun startAiCorrection(pageIndex: Int, originalText: String, imageUri: android.net.Uri?) {
        // 未配置 AI 服务时给出明确引导，避免点击后无反馈
        val config = LlmConfig.load(context)
        if (!config.isValid) {
            scope.launch {
                val result = snackbarHostState.showSnackbar(
                    message = "请先在设置页配置 AI 服务（Base URL / API Key / 模型名称）",
                    actionLabel = "去设置"
                )
                if (result == SnackbarResult.ActionPerformed) {
                    navController.navigate(Routes.SETTINGS)
                }
            }
            return
        }

        aiPageIndex = pageIndex
        aiState = AiCorrectionUiState.Loading
        scope.launch {
            // 视觉模式：压缩原图并编码为 base64，随请求一起发送
            var imageBase64: String? = null
            if (config.visionEnabled && imageUri != null) {
                val bitmap = BitmapUtils.loadBitmapFromUri(context, imageUri, maxDimension = 1600)
                if (bitmap != null) {
                    val baos = java.io.ByteArrayOutputStream()
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 85, baos)
                    imageBase64 = android.util.Base64.encodeToString(
                        baos.toByteArray(), android.util.Base64.NO_WRAP
                    )
                }
            }
            val result = LlmClient().correctText(originalText, config, imageBase64)
            result.onSuccess { corrected ->
                aiState = AiCorrectionUiState.Success(corrected)
            }.onFailure { e ->
                aiState = AiCorrectionUiState.Error(e.message ?: "AI 修正失败")
            }
        }
    }

    fun resetAiCorrection() {
        aiPageIndex = -1
        aiState = AiCorrectionUiState.Idle
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("识别结果") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(Icons.Default.MoreVert, contentDescription = "更多操作")
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("保存为文本") },
                                onClick = {
                                    menuExpanded = false
                                    saveResult(context, state, snackbarHostState, scope, true)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("保存为纯文本（无页码）") },
                                onClick = {
                                    menuExpanded = false
                                    saveResult(context, state, snackbarHostState, scope, false)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("分享") },
                                onClick = {
                                    menuExpanded = false
                                    shareResult(context, state)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("复制全部文字") },
                                onClick = {
                                    menuExpanded = false
                                    copyAllText(context, state, snackbarHostState, scope)
                                }
                            )
                        }
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (successPages.isNotEmpty()) {
                PageNavBar(
                    currentPage = pagerState.currentPage,
                    totalPages = successPages.size,
                    onPrev = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) } },
                    onNext = { scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) } }
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when (state) {
                is RecognitionState.Idle -> {}
                is RecognitionState.Loading -> LoadingContent("正在初始化模型...")
                is RecognitionState.Processing -> ProcessingContent(state as RecognitionState.Processing)
                is RecognitionState.Success -> {
                    if (successPages.isNotEmpty()) {
                        HorizontalPager(
                            state = pagerState,
                            contentPadding = PaddingValues(16.dp)
                        ) { page ->
                            PageContent(
                                page = successPages[page],
                                aiState = if (aiPageIndex == page) aiState else null,
                                onCopy = {
                                    val clipboard =
                                        context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    clipboard.setPrimaryClip(
                                        ClipData.newPlainText("OCR 识别文字", successPages[page].textContent)
                                    )
                                    scope.launch { snackbarHostState.showSnackbar("已复制本页文字") }
                                },
                                onStartAiCorrection = {
                                    startAiCorrection(
                                        page,
                                        successPages[page].textContent,
                                        successPages[page].imageItem.uri
                                    )
                                },
                                onApplyCorrection = { corrected ->
                                    textResultViewModel.applyCorrection(page, corrected)
                                    resetAiCorrection()
                                    scope.launch {
                                        snackbarHostState.showSnackbar("已应用 AI 修正")
                                    }
                                },
                                onDiscardCorrection = { resetAiCorrection() }
                            )
                        }
                    }
                }
                is RecognitionState.Error -> ErrorContent(
                    message = (state as RecognitionState.Error).message,
                    onBack = { navController.popBackStack() }
                )
            }
        }
    }
}

@Composable
private fun LoadingContent(message: String) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator()
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 16.dp)
        )
    }
}

@Composable
private fun ProcessingContent(state: RecognitionState.Processing) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "正在识别: ${state.current}/${state.total}",
            style = MaterialTheme.typography.titleMedium
        )
        LinearProgressIndicator(
            progress = { if (state.total > 0) state.current.toFloat() / state.total else 0f },
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
        )
    }
}

@Composable
private fun ErrorContent(message: String, onBack: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "识别失败",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.error
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 12.dp, bottom = 24.dp)
        )
        TextButton(onClick = onBack) { Text("返回") }
    }
}

@Composable
private fun PageContent(
    page: PageData,
    aiState: AiCorrectionUiState?,
    onCopy: () -> Unit,
    onStartAiCorrection: () -> Unit,
    onApplyCorrection: (String) -> Unit,
    onDiscardCorrection: () -> Unit
) {
    val hasText = page.textContent.isNotBlank() && page.errorMessage == null

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp)
    ) {
        item {
            Text(
                text = page.getFormattedPageNumber(),
                style = MaterialTheme.typography.titleLarge
            )
            Text(
                text = page.getImageInfo(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )
        }
        item {
            Card(modifier = Modifier.fillMaxWidth().padding(vertical = 12.dp)) {
                AsyncImage(
                    model = page.imageItem.uri,
                    contentDescription = page.imageItem.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxWidth().height(220.dp)
                )
            }
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "识别文字",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f)
                )
                // 复制本页识别结果
                IconButton(
                    onClick = onCopy,
                    enabled = hasText
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "复制本页文字")
                }
            }
        }
        item {
            Card(modifier = Modifier.fillMaxWidth()) {
                SelectionContainer {
                    Text(
                        text = page.errorMessage?.let { "识别失败: $it" }
                            ?: page.textContent.ifBlank { "未识别到文字" },
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.fillMaxWidth().padding(16.dp)
                    )
                }
            }

            // ── 页面内 AI 修正区域 ──
            when (val state = aiState) {
                null, is AiCorrectionUiState.Idle -> {
                    // 当前页无进行中的修正：显示入口按钮
                    if (hasText) {
                        Button(
                            onClick = onStartAiCorrection,
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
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

                is AiCorrectionUiState.Loading -> {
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

                is AiCorrectionUiState.Success -> {
                    Text(
                        text = "AI 修正预览",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 16.dp, bottom = 8.dp)
                    )
                    MarkdownContent(state.correctedText)
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            onClick = { onApplyCorrection(state.correctedText) },
                            modifier = Modifier.weight(1f)
                        ) { Text("应用修正") }
                        OutlinedButton(
                            onClick = onDiscardCorrection,
                            modifier = Modifier.weight(1f)
                        ) { Text("放弃") }
                    }
                }

                is AiCorrectionUiState.Error -> {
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
                        TextButton(onClick = onStartAiCorrection) { Text("重试") }
                        TextButton(onClick = onDiscardCorrection) { Text("放弃") }
                    }
                }
            }
        }
    }
}

/**
 * Markdown 内容渲染（AI 修正结果以 Markdown 展示）
 */
@Composable
private fun MarkdownContent(text: String) {
    val context = LocalContext.current
    val markwon = remember { Markwon.create(context) }
    val textColor = MaterialTheme.colorScheme.onSurface.toArgb()
    Card(modifier = Modifier.fillMaxWidth()) {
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
                markwon.setMarkdown(tv, text)
            }
        )
    }
}

@Composable
private fun PageNavBar(
    currentPage: Int,
    totalPages: Int,
    onPrev: () -> Unit,
    onNext: () -> Unit
) {
    Surface(shadowElevation = 8.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onPrev, enabled = currentPage > 0) {
                Text("上一页")
            }
            Text(
                text = "${currentPage + 1} / $totalPages",
                style = MaterialTheme.typography.bodyMedium
            )
            TextButton(onClick = onNext, enabled = currentPage < totalPages - 1) {
                Text("下一页")
            }
        }
    }
}

private fun saveResult(
    context: android.content.Context,
    state: RecognitionState,
    snackbarHostState: SnackbarHostState,
    scope: CoroutineScope,
    withPageHeader: Boolean
) {
    val pages = (state as? RecognitionState.Success)?.pages ?: return
    scope.launch {
        val uri = FileExporter.exportToText(context, pages, withPageHeader)
        if (uri != null) {
            snackbarHostState.showSnackbar(
                if (withPageHeader) "已保存到下载文件夹（含页码）" else "已保存到下载文件夹（纯文本）"
            )
        } else {
            snackbarHostState.showSnackbar("保存失败")
        }
    }
}

private fun shareResult(context: android.content.Context, state: RecognitionState) {
    val pages = (state as? RecognitionState.Success)?.pages ?: return
    FileExporter.shareText(context, pages)
}

private fun copyAllText(
    context: android.content.Context,
    state: RecognitionState,
    snackbarHostState: SnackbarHostState,
    scope: CoroutineScope
) {
    val pages = (state as? RecognitionState.Success)?.pages ?: return
    FileExporter.copyAllToClipboard(context, pages)
    scope.launch { snackbarHostState.showSnackbar("已复制全部文字") }
}
