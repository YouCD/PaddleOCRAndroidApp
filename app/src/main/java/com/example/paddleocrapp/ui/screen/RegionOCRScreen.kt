package com.example.paddleocrapp.ui.screen

import android.content.Intent
import android.graphics.Bitmap
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import com.example.paddleocrapp.model.RecognitionState
import com.example.paddleocrapp.utils.BitmapUtils
import com.example.paddleocrapp.utils.FileExporter
import com.example.paddleocrapp.utils.ImagePicker
import com.example.paddleocrapp.viewmodel.RegionOCRViewModel
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.min

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RegionOCRScreen(navController: NavHostController) {
    val context = LocalContext.current
    val viewModel: RegionOCRViewModel = viewModel()
    val recognizing by viewModel.recognizing.collectAsStateWithLifecycle()
    val result by viewModel.result.collectAsStateWithLifecycle()
    val errorMessage by viewModel.errorMessage.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var imageName by remember { mutableStateOf("") }
    var selection by remember { mutableStateOf<Rect?>(null) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }

    val pickImageLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            scope.launch {
                val item = ImagePicker.extractImageItems(context, result.data).firstOrNull()
                if (item != null) {
                    imageName = item.name
                    val loaded = BitmapUtils.loadBitmapFromUri(context, item.uri)
                    if (loaded != null) {
                        bitmap = loaded
                        selection = null
                    } else {
                        snackbarHostState.showSnackbar("无法加载图片")
                    }
                }
            }
        }
    }

    LaunchedEffect(errorMessage) {
        errorMessage?.let {
            snackbarHostState.showSnackbar(it)
            viewModel.clearError()
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("选区识别") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (bitmap != null) {
                SelectionBottomBar(
                    hasSelection = selection != null,
                    recognizing = recognizing,
                    onReselect = { selection = null },
                    onRecognize = {
                        val bmp = bitmap ?: return@SelectionBottomBar
                        val sel = selection ?: return@SelectionBottomBar
                        val cropped = cropSelection(bmp, sel, containerSize)
                        if (cropped != null) {
                            viewModel.recognizeRegion(cropped)
                        }
                    }
                )
            }
        }
    ) { padding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            val currentBitmap = bitmap
            if (currentBitmap == null) {
                PickImagePrompt(onPickImage = {
                    val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
                        type = "image/*"
                        addCategory(Intent.CATEGORY_OPENABLE)
                    }
                    pickImageLauncher.launch(intent)
                })
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .onSizeChanged { containerSize = it }
                ) {
                    Image(
                        bitmap = currentBitmap.asImageBitmap(),
                        contentDescription = imageName,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                    SelectionOverlay(
                        selection = selection,
                        onSelectionChange = { selection = it },
                        modifier = Modifier.fillMaxSize()
                    )
                    if (selection == null) {
                        Text(
                            text = "拖动手指框选要识别的文字区域",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 16.dp)
                        )
                    }
                }
            }

            if (recognizing) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.4f)),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = Color.White)
                        Text(
                            text = "正在识别选区...",
                            color = Color.White,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                    }
                }
            }
        }
    }

    result?.let { ocrResult ->
        ModalBottomSheet(onDismissRequest = { viewModel.clearResult() }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 40.dp)
            ) {
                Text("识别结果", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = ocrResult.text.ifBlank { "未识别到文字" },
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
                Text(
                    text = "置信度: ${(ocrResult.score * 100).toInt()}%",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            FileExporter.copyToClipboard(context, ocrResult.text)
                            scope.launch { snackbarHostState.showSnackbar("已复制到剪贴板") }
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("复制") }
                    OutlinedButton(
                        onClick = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, ocrResult.text)
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "分享识别结果"))
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("分享") }
                }
            }
        }
    }
}

@Composable
private fun PickImagePrompt(onPickImage: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Outlined.Image,
            contentDescription = null,
            modifier = Modifier.size(72.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "选择一张图片进行选区识别",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 12.dp, bottom = 20.dp)
        )
        Button(onClick = onPickImage) { Text("选择图片") }
    }
}

@Composable
private fun SelectionBottomBar(
    hasSelection: Boolean,
    recognizing: Boolean,
    onReselect: () -> Unit,
    onRecognize: () -> Unit
) {
    Surface(shadowElevation = 8.dp) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onReselect,
                enabled = hasSelection && !recognizing,
                modifier = Modifier.weight(1f)
            ) { Text("重选") }
            Button(
                onClick = onRecognize,
                enabled = hasSelection && !recognizing,
                modifier = Modifier.weight(1.4f)
            ) { Text("识别") }
        }
    }
}

/**
 * 选区叠加层 - 手势绘制矩形选区
 */
@Composable
private fun SelectionOverlay(
    selection: Rect?,
    onSelectionChange: (Rect?) -> Unit,
    modifier: Modifier = Modifier
) {
    var dragMode by remember { mutableStateOf(SelectionDragMode.CREATE) }
    var dragStart by remember { mutableStateOf(Offset.Zero) }
    val currentSelection by rememberUpdatedState(selection)
    val selectionFill = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
    val selectionBorder = MaterialTheme.colorScheme.primary

    Canvas(
        modifier = modifier.pointerInput(Unit) {
            val handleTouchRadius = 14.dp.toPx()
            val minSide = 12.dp.toPx()
            detectDragGestures(
                onDragStart = { offset ->
                    dragStart = offset
                    val sel = currentSelection
                    dragMode = if (sel == null) {
                        SelectionDragMode.CREATE
                    } else {
                        cornerHit(sel, offset, handleTouchRadius)
                            ?: if (offset in sel) SelectionDragMode.MOVE else SelectionDragMode.CREATE
                    }
                },
                onDrag = { change, dragAmount ->
                    change.consume()
                    val pos = change.position
                    val newSelection = if (dragMode == SelectionDragMode.CREATE) {
                        Rect(
                            left = min(dragStart.x, pos.x),
                            top = min(dragStart.y, pos.y),
                            right = max(dragStart.x, pos.x),
                            bottom = max(dragStart.y, pos.y)
                        )
                    } else {
                        val sel = currentSelection ?: return@detectDragGestures
                        when (dragMode) {
                            SelectionDragMode.MOVE -> {
                                val w = sel.width
                                val h = sel.height
                                val maxLeft = (size.width - w).coerceAtLeast(0f)
                                val maxTop = (size.height - h).coerceAtLeast(0f)
                                val left = (sel.left + dragAmount.x).coerceIn(0f, maxLeft)
                                val top = (sel.top + dragAmount.y).coerceIn(0f, maxTop)
                                Rect(left, top, left + w, top + h)
                            }
                            SelectionDragMode.RESIZE_TL -> resizeSelection(
                                sel, dragAmount, minSide, resizeLeft = true, resizeTop = true
                            )
                            SelectionDragMode.RESIZE_TR -> resizeSelection(
                                sel, dragAmount, minSide, resizeLeft = false, resizeTop = true
                            )
                            SelectionDragMode.RESIZE_BR -> resizeSelection(
                                sel, dragAmount, minSide, resizeLeft = false, resizeTop = false
                            )
                            SelectionDragMode.RESIZE_BL -> resizeSelection(
                                sel, dragAmount, minSide, resizeLeft = true, resizeTop = false
                            )
                            else -> sel
                        }
                    }
                    onSelectionChange(newSelection)
                },
                onDragEnd = {
                    dragMode = SelectionDragMode.CREATE
                },
                onDragCancel = {
                    dragMode = SelectionDragMode.CREATE
                }
            )
        }
    ) {
        selection?.let { rect ->
            if (rect.width < 12.dp.toPx() || rect.height < 12.dp.toPx()) {
                return@let
            }
            drawRect(
                color = selectionFill,
                topLeft = rect.topLeft,
                size = Size(rect.width, rect.height)
            )
            drawRect(
                color = selectionBorder,
                topLeft = rect.topLeft,
                size = Size(rect.width, rect.height),
                style = Stroke(
                    width = 2.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 6f))
                )
            )
            val handleRadius = 5.dp.toPx()
            val outerRadius = handleRadius + 2.dp.toPx()
            listOf(rect.topLeft, rect.topRight, rect.bottomLeft, rect.bottomRight).forEach { p ->
                drawCircle(Color.White, outerRadius, p)
                drawCircle(selectionBorder, handleRadius, p)
            }
        }
    }
}

/**
 * 选区拖动模式
 */
private enum class SelectionDragMode {
    CREATE,     // 在选框外拖动，创建新选框
    MOVE,       // 在选框内拖动，移动选框
    RESIZE_TL,  // 拖动左上角，调整大小
    RESIZE_TR,  // 拖动右上角，调整大小
    RESIZE_BR,  // 拖动右下角，调整大小
    RESIZE_BL   // 拖动左下角，调整大小
}

/**
 * 判断手指是否命中选框的某个角点，返回对应的调整模式
 */
private fun cornerHit(sel: Rect, offset: Offset, radius: Float): SelectionDragMode? {
    return when {
        (offset - sel.topLeft).getDistance() <= radius -> SelectionDragMode.RESIZE_TL
        (offset - sel.topRight).getDistance() <= radius -> SelectionDragMode.RESIZE_TR
        (offset - sel.bottomRight).getDistance() <= radius -> SelectionDragMode.RESIZE_BR
        (offset - sel.bottomLeft).getDistance() <= radius -> SelectionDragMode.RESIZE_BL
        else -> null
    }
}

/**
 * 拖动角点调整选框大小，保证不翻转且不小于最小尺寸
 */
private fun resizeSelection(
    sel: Rect,
    dragAmount: Offset,
    minSide: Float,
    resizeLeft: Boolean,
    resizeTop: Boolean
): Rect {
    var left = if (resizeLeft) sel.left + dragAmount.x else sel.left
    var right = if (!resizeLeft) sel.right + dragAmount.x else sel.right
    var top = if (resizeTop) sel.top + dragAmount.y else sel.top
    var bottom = if (!resizeTop) sel.bottom + dragAmount.y else sel.bottom

    if (right - left < minSide) {
        if (resizeLeft) left = right - minSide else right = left + minSide
    }
    if (bottom - top < minSide) {
        if (resizeTop) top = bottom - minSide else bottom = top + minSide
    }
    return Rect(left, top, right, bottom)
}

/**
 * 将屏幕上的选区坐标裁剪为图片 Bitmap
 */
private fun cropSelection(
    bitmap: Bitmap,
    selection: Rect,
    containerSize: IntSize
): Bitmap? {
    Log.d("RegionCrop", "bitmap=${bitmap.width}x${bitmap.height} selection=[${selection.left},${selection.top}..${selection.right},${selection.bottom}] container=${containerSize.width}x${containerSize.height}")
    if (containerSize.width <= 0 || containerSize.height <= 0) return null
    val scale = min(
        containerSize.width.toFloat() / bitmap.width,
        containerSize.height.toFloat() / bitmap.height
    )
    val displayWidth = bitmap.width * scale
    val displayHeight = bitmap.height * scale
    val left = (containerSize.width - displayWidth) / 2f
    val top = (containerSize.height - displayHeight) / 2f

    val imgX = ((selection.left - left) / scale).toInt().coerceIn(0, bitmap.width - 1)
    val imgY = ((selection.top - top) / scale).toInt().coerceIn(0, bitmap.height - 1)
    val imgW = ((selection.right - selection.left) / scale).toInt().coerceIn(1, bitmap.width - imgX)
    val imgH = ((selection.bottom - selection.top) / scale).toInt().coerceIn(1, bitmap.height - imgY)

    Log.d("RegionCrop", "scale=$scale display=${displayWidth}x${displayHeight} offset=($left,$top) crop=$imgX,$imgY,$imgW,$imgH")
    return try {
        Bitmap.createBitmap(bitmap, imgX, imgY, imgW, imgH)
    } catch (e: Exception) {
        null
    }
}
