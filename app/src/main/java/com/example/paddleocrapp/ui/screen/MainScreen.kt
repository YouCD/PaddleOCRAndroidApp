package com.example.paddleocrapp.ui.screen

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import coil3.compose.AsyncImage
import com.example.paddleocrapp.ui.Routes
import com.example.paddleocrapp.model.ImageItem
import com.example.paddleocrapp.model.PageData
import com.example.paddleocrapp.model.SortMode
import com.example.paddleocrapp.ui.theme.SuccessGreen
import com.example.paddleocrapp.utils.FileExporter
import com.example.paddleocrapp.utils.ImagePicker
import com.example.paddleocrapp.viewmodel.MainViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(navController: NavHostController) {
    val context = LocalContext.current
    val activity = context as ComponentActivity
    val viewModel: MainViewModel = viewModel(viewModelStoreOwner = activity)
    val images by viewModel.selectedImages.collectAsStateWithLifecycle()
    val isLoading by viewModel.isLoading.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var showSortMenu by remember { mutableStateOf(false) }
    var showClearDialog by remember { mutableStateOf(false) }
    val recognizedCount = viewModel.getRecognizedCount()

    val pickImagesLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            scope.launch {
                val items = ImagePicker.extractImageItems(context, result.data)
                if (items.isNotEmpty()) {
                    viewModel.addImages(items)
                }
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.all { it }) {
            launchPicker(pickImagesLauncher)
        } else {
            scope.launch { snackbarHostState.showSnackbar("需要存储权限来访问图片") }
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("PaddleOCR 图片转文字") },
                actions = {
                    IconButton(onClick = { navController.navigate(Routes.CAMERA) }) {
                        Icon(Icons.Filled.PhotoCamera, contentDescription = "拍照识别")
                    }
                    IconButton(onClick = { navController.navigate(Routes.REGION_OCR) }) {
                        Icon(Icons.Default.Crop, contentDescription = "选区识别")
                    }
                    IconButton(onClick = { navController.navigate(Routes.SETTINGS) }) {
                        Icon(Icons.Default.Settings, contentDescription = "设置")
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            FloatingActionButton(onClick = { checkAndPick(context, permissionLauncher, pickImagesLauncher) }) {
                Icon(Icons.Default.Add, contentDescription = "添加图片")
            }
        },
        bottomBar = {
            if (images.isNotEmpty()) {
                BottomActionBar(
                    count = images.size,
                    recognizedCount = recognizedCount,
                    sortMenuExpanded = showSortMenu,
                    onSortClick = { showSortMenu = true },
                    onSortMenuDismiss = { showSortMenu = false },
                    onSortByDate = {
                        viewModel.sortImages(SortMode.BY_DATE_TAKEN)
                        showSortMenu = false
                    },
                    onSortByName = {
                        viewModel.sortImages(SortMode.BY_NAME)
                        showSortMenu = false
                    },
                    onClear = { showClearDialog = true },
                    onStartRecognition = {
                        if (images.isNotEmpty()) navController.navigate(Routes.RECOGNITION)
                        else scope.launch { snackbarHostState.showSnackbar("未选择图片") }
                    },
                    onExport = {
                        exportAllResults(context, viewModel, snackbarHostState, scope)
                    }
                )
            }
        }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            if (images.isEmpty()) {
                EmptyState()
            } else {
                ImageGrid(
                    images = images,
                    viewModel = viewModel
                )
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            title = { Text("确认清空") },
            text = { Text("确定要清空所有已选择的图片吗？") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearImages()
                    showClearDialog = false
                }) { Text("确定") }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) { Text("取消") }
            }
        )
    }
}

private fun launchPicker(
    launcher: androidx.activity.result.ActivityResultLauncher<android.content.Intent>
) {
    val intent = android.content.Intent(android.content.Intent.ACTION_GET_CONTENT).apply {
        type = "image/*"
        putExtra(android.content.Intent.EXTRA_ALLOW_MULTIPLE, true)
        addCategory(android.content.Intent.CATEGORY_OPENABLE)
    }
    launcher.launch(intent)
}

private fun checkAndPick(
    context: android.content.Context,
    permissionLauncher: androidx.activity.result.ActivityResultLauncher<Array<String>>,
    pickLauncher: androidx.activity.result.ActivityResultLauncher<android.content.Intent>
) {
    val permissions = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
    } else {
        arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
    }
    val granted = permissions.all {
        ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
    }
    if (granted) {
        launchPicker(pickLauncher)
    } else {
        permissionLauncher.launch(permissions)
    }
}

private fun exportAllResults(
    context: android.content.Context,
    viewModel: MainViewModel,
    snackbarHostState: SnackbarHostState,
    scope: CoroutineScope
) {
    val recognizedImages = viewModel.getRecognizedImagesInOrder()
    if (recognizedImages.isEmpty()) {
        scope.launch { snackbarHostState.showSnackbar("没有可导出的识别结果") }
        return
    }
    val pages = recognizedImages.mapIndexed { index, imageItem ->
        PageData(
            pageNumber = index + 1,
            imageItem = imageItem,
            textContent = imageItem.recognizedText ?: ""
        )
    }
    scope.launch {
        val uri = FileExporter.exportToText(context, pages, includePageHeader = true)
        if (uri != null) {
            snackbarHostState.showSnackbar("已保存到下载文件夹（共 ${pages.size} 页）")
        } else {
            snackbarHostState.showSnackbar("保存失败")
        }
    }
}

@Composable
private fun EmptyState() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            Icons.Outlined.PhotoLibrary,
            contentDescription = null,
            modifier = Modifier.size(72.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "点击右下角 + 选择图片",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 12.dp)
        )
    }
}

@Composable
private fun ImageGrid(
    images: List<ImageItem>,
    viewModel: MainViewModel
) {
    LazyVerticalGrid(
        columns = GridCells.Fixed(3),
        contentPadding = PaddingValues(8.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        items(images, key = { it.uri }) { image ->
            ImageGridItem(
                image = image,
                onMoveUp = { viewModel.moveItemUp(image) },
                onMoveDown = { viewModel.moveItemDown(image) },
                onDelete = { viewModel.removeImage(image) }
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ImageGridItem(
    image: ImageItem,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Box {
        Card(
            modifier = Modifier
                .padding(4.dp)
                .combinedClickable(
                    onClick = {},
                    onLongClick = { menuExpanded = true }
                )
        ) {
            Box {
                AsyncImage(
                    model = image.uri,
                    contentDescription = image.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                        .size(22.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "${image.order + 1}",
                        color = androidx.compose.ui.graphics.Color.White,
                        style = MaterialTheme.typography.labelSmall
                    )
                }
                if (image.isRecognized) {
                    Icon(
                        Icons.Default.CheckCircle,
                        contentDescription = "已识别",
                        tint = SuccessGreen,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .size(20.dp)
                    )
                }
            }
        }
        DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false }
        ) {
            DropdownMenuItem(
                text = { Text("上移") },
                onClick = {
                    menuExpanded = false
                    onMoveUp()
                }
            )
            DropdownMenuItem(
                text = { Text("下移") },
                onClick = {
                    menuExpanded = false
                    onMoveDown()
                }
            )
            DropdownMenuItem(
                text = { Text("删除") },
                onClick = {
                    menuExpanded = false
                    onDelete()
                }
            )
        }
    }
}

@Composable
private fun BottomActionBar(
    count: Int,
    recognizedCount: Int,
    sortMenuExpanded: Boolean,
    onSortClick: () -> Unit,
    onSortMenuDismiss: () -> Unit,
    onSortByDate: () -> Unit,
    onSortByName: () -> Unit,
    onClear: () -> Unit,
    onStartRecognition: () -> Unit,
    onExport: () -> Unit
) {
    Surface(shadowElevation = 8.dp) {
        Column(modifier = Modifier.fillMaxWidth().padding(12.dp)) {
            Text(
                text = "已选择 $count 张图片",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(modifier = Modifier.weight(1f)) {
                    OutlinedButton(onClick = onSortClick, modifier = Modifier.fillMaxWidth()) {
                        Text("排序")
                    }
                    DropdownMenu(
                        expanded = sortMenuExpanded,
                        onDismissRequest = onSortMenuDismiss
                    ) {
                        DropdownMenuItem(
                            text = { Text("按拍摄时间排序") },
                            onClick = onSortByDate
                        )
                        DropdownMenuItem(
                            text = { Text("按文件名排序") },
                            onClick = onSortByName
                        )
                    }
                }
                OutlinedButton(onClick = onClear, modifier = Modifier.weight(1f)) {
                    Text("清空")
                }
                Button(onClick = onStartRecognition, modifier = Modifier.weight(1.4f)) {
                    Text("开始识别")
                }
            }
            if (recognizedCount > 0) {
                OutlinedButton(
                    onClick = onExport,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                ) {
                    Text("导出全部结果 ($recognizedCount 页)")
                }
            }
        }
    }
}
