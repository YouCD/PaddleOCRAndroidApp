package com.example.paddleocrapp.ui.screen

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Environment
import android.widget.FrameLayout
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.paddleocrapp.model.ImageItem
import com.example.paddleocrapp.ui.Routes
import com.example.paddleocrapp.utils.BitmapUtils
import com.example.paddleocrapp.viewmodel.MainViewModel
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 拍照识别页面
 *
 * 使用 CameraX 实时取景，拍照后提供三种处理方式：
 * - 选区识别：进入选区识别页，手动框选文字区域
 * - 全文识别：拍照图片加入列表并直接全文 OCR
 * - 加入列表：仅加入主界面图片列表，稍后识别
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CameraScreen(navController: androidx.navigation.NavHostController) {
    val context = LocalContext.current
    val activity = context as ComponentActivity
    val mainViewModel: MainViewModel = viewModel(viewModelStoreOwner = activity)
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val hasCamera = remember {
        context.packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)
    }

    var permissionGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var flashOn by remember { mutableStateOf(false) }
    var useFrontCamera by remember { mutableStateOf(false) }
    var capturing by remember { mutableStateOf(false) }
    var capturedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var capturedFile by remember { mutableStateOf<File?>(null) }
    var showCaptureSheet by remember { mutableStateOf(false) }

    var previewView by remember { mutableStateOf<PreviewView?>(null) }
    var cameraProvider by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    val cameraProviderFuture = remember { ProcessCameraProvider.getInstance(context) }

    fun unbindCamera() {
        cameraProvider?.unbindAll()
        imageCapture = null
    }

    /**
     * 绑定相机：预览 + 拍照（闪光灯状态、前后摄像头）
     */
    fun bindCamera() {
        val provider = cameraProvider ?: return
        val view = previewView ?: return
        val preview = Preview.Builder().build().also {
            it.setSurfaceProvider(view.surfaceProvider)
        }
        val capture = ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .setFlashMode(
                if (flashOn && !useFrontCamera) ImageCapture.FLASH_MODE_ON
                else ImageCapture.FLASH_MODE_OFF
            )
            .build()
        try {
            provider.unbindAll()
            val selector = if (useFrontCamera) {
                CameraSelector.DEFAULT_FRONT_CAMERA
            } else {
                CameraSelector.DEFAULT_BACK_CAMERA
            }
            provider.bindToLifecycle(lifecycleOwner, selector, preview, capture)
            imageCapture = capture
        } catch (e: Exception) {
            scope.launch { snackbarHostState.showSnackbar("无法启动相机") }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        permissionGranted = granted
        if (!granted) {
            scope.launch { snackbarHostState.showSnackbar("需要相机权限才能拍照") }
        }
    }

    // 首次进入自动请求相机权限
    LaunchedEffect(Unit) {
        if (hasCamera && !permissionGranted) {
            permissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    // 权限就绪后等待 PreviewView 就绪并绑定相机
    LaunchedEffect(permissionGranted) {
        if (!permissionGranted) {
            unbindCamera()
            return@LaunchedEffect
        }
        var view = previewView
        var attempts = 0
        while (view == null && attempts < 100) {
            delay(50)
            view = previewView
            attempts++
        }
        if (view == null) return@LaunchedEffect
        try {
            cameraProvider = cameraProviderFuture.get()
            bindCamera()
        } catch (e: Exception) {
            scope.launch { snackbarHostState.showSnackbar("相机初始化失败") }
        }
    }

    fun toggleFlash() {
        if (useFrontCamera) return
        flashOn = !flashOn
        if (imageCapture != null) bindCamera()
    }

    fun switchCamera() {
        useFrontCamera = !useFrontCamera
        if (useFrontCamera && flashOn) flashOn = false
        if (imageCapture != null) bindCamera()
    }

    /**
     * 拍照：保存到应用私有目录，加载 Bitmap 后弹出处理方式选择
     */
    fun takePhoto() {
        val capture = imageCapture ?: return
        capturing = true
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.cacheDir
        val ts = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val file = File(dir, "capture_$ts.jpg")
        val options = ImageCapture.OutputFileOptions.Builder(file).build()
        capture.takePicture(options, context.mainExecutor, object : ImageCapture.OnImageSavedCallback {
            override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
                capturing = false
                scope.launch(Dispatchers.IO) {
                    val bmp = BitmapUtils.loadBitmapFromUri(context, Uri.fromFile(file))
                    withContext(Dispatchers.Main) {
                        if (bmp != null) {
                            capturedFile = file
                            capturedBitmap = bmp
                            showCaptureSheet = true
                            unbindCamera()
                        } else {
                            snackbarHostState.showSnackbar("拍照失败，请重试")
                        }
                    }
                }
            }

            override fun onError(exception: ImageCaptureException) {
                capturing = false
                scope.launch { snackbarHostState.showSnackbar("拍照失败：${exception.message}") }
            }
        })
    }

    fun buildImageItem(file: File, bmp: Bitmap): ImageItem {
        val now = System.currentTimeMillis()
        return ImageItem(
            id = now,
            uri = Uri.fromFile(file),
            name = "拍照图片 ${SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())}",
            path = file.absolutePath,
            dateTaken = now,
            dateModified = now,
            width = bmp.width,
            height = bmp.height,
            size = file.length(),
            order = mainViewModel.selectedImages.value.size
        )
    }

    fun retake() {
        capturedBitmap = null
        capturedFile = null
        showCaptureSheet = false
        bindCamera()
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("拍照识别") },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                actions = {
                    IconButton(onClick = { toggleFlash() }, enabled = !useFrontCamera && capturedBitmap == null) {
                        Icon(
                            if (flashOn) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                            contentDescription = "闪光灯",
                            tint = Color.White
                        )
                    }
                    IconButton(onClick = { switchCamera() }, enabled = capturedBitmap == null) {
                        Icon(
                            Icons.Filled.Cameraswitch,
                            contentDescription = "切换摄像头",
                            tint = Color.White
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize().padding(padding)) {
            when {
                !hasCamera -> CameraMissing()

                !permissionGranted -> PermissionPrompt(
                    onGrant = { permissionLauncher.launch(Manifest.permission.CAMERA) }
                )

                else -> {
                    // 实时取景
                    AndroidView(
                        factory = { ctx ->
                            PreviewView(ctx).apply {
                                layoutParams = FrameLayout.LayoutParams(
                                    FrameLayout.LayoutParams.MATCH_PARENT,
                                    FrameLayout.LayoutParams.MATCH_PARENT
                                )
                                implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                                scaleType = PreviewView.ScaleType.FILL_CENTER
                                previewView = this
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )

                    // 拍照后的图片预览（覆盖取景画面）
                    capturedBitmap?.let { bmp ->
                        Box(modifier = Modifier.fillMaxSize().background(Color.Black)) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "拍照结果",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }

                    // 拍照中遮罩
                    if (capturing) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.4f)),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = Color.White)
                        }
                    }

                    // 拍照控制条
                    if (capturedBitmap == null && !capturing) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .align(Alignment.BottomCenter)
                                .padding(horizontal = 32.dp)
                                .padding(bottom = 24.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Spacer(modifier = Modifier.weight(1f))
                            ShutterButton(onClick = { takePhoto() })
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }

    // 拍照完成后的处理方式选择
    if (showCaptureSheet && capturedFile != null && capturedBitmap != null) {
        val file = capturedFile!!
        val bmp = capturedBitmap!!
        ModalBottomSheet(onDismissRequest = { retake() }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 40.dp)
            ) {
                Text(
                    text = "拍照完成",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(bottom = 8.dp)
                )
                Text(
                    text = "选择如何处理这张照片",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(bottom = 16.dp)
                )
                Button(
                    onClick = {
                        showCaptureSheet = false
                        navController.navigate(
                            "${Routes.REGION_OCR}?imageUri=${Uri.encode(Uri.fromFile(file).toString())}"
                        ) {
                            popUpTo(Routes.MAIN) { inclusive = false }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                ) { Text("选区识别") }
                OutlinedButton(
                    onClick = {
                        showCaptureSheet = false
                        mainViewModel.addImages(listOf(buildImageItem(file, bmp)))
                        navController.navigate(Routes.RECOGNITION) {
                            popUpTo(Routes.MAIN) { inclusive = false }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
                ) { Text("全文识别") }
                OutlinedButton(
                    onClick = {
                        showCaptureSheet = false
                        mainViewModel.addImages(listOf(buildImageItem(file, bmp)))
                        navController.popBackStack()
                    },
                    modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp)
                ) { Text("加入识别列表") }
                TextButton(onClick = { retake() }) { Text("重新拍摄") }
            }
        }
    }
}

/**
 * 快门按钮
 */
@Composable
private fun ShutterButton(onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(76.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.25f))
            .border(4.dp, Color.White, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(56.dp)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

@Composable
private fun CameraMissing() {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "当前设备没有可用的相机",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun PermissionPrompt(onGrant: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "需要相机权限才能拍照",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 16.dp)
        )
        Button(onClick = onGrant) { Text("允许相机权限") }
    }
}
