package com.example.paddleocrapp.ui

import android.content.Intent
import android.graphics.drawable.AnimatedVectorDrawable
import android.net.Uri
import android.os.Bundle
import android.widget.ImageView
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.paddleocrapp.R
import com.example.paddleocrapp.ui.screen.CameraScreen
import com.example.paddleocrapp.ui.screen.MainScreen
import com.example.paddleocrapp.ui.screen.RecognitionScreen
import com.example.paddleocrapp.ui.screen.RegionOCRScreen
import com.example.paddleocrapp.ui.screen.SettingsScreen
import com.example.paddleocrapp.ui.theme.PaddleOCRTheme
import com.example.paddleocrapp.viewmodel.MainViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

object Routes {
    const val MAIN = "main"
    const val RECOGNITION = "recognition"
    const val REGION_OCR = "region_ocr"
    const val CAMERA = "camera"
    const val SETTINGS = "settings"
}

/**
 * 主界面 - 单 Activity + Compose Navigation
 *
 * 支持接收其他应用分享的图片（ACTION_SEND），分享后弹出快捷操作菜单：
 * - 选区识别：直接进入选区识别页
 * - 全文识别：加入列表并直接全文 OCR
 * - 加入列表：仅加入主界面图片列表
 */
class MainActivity : ComponentActivity() {

    /** 待处理的分享图片 URI 列表 */
    private val sharedImages = MutableStateFlow<List<Uri>>(emptyList())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleShareIntent(intent)
        setContent {
            PaddleOCRTheme {
                val mainViewModel: MainViewModel = viewModel(viewModelStoreOwner = this)
                val pendingUris by sharedImages.collectAsStateWithLifecycle()

                var showSplash by rememberSaveable { mutableStateOf(true) }
                if (showSplash) {
                    BrandSplashScreen(onFinished = { showSplash = false })
                } else {
                    val navController = rememberNavController()
                    val scope = rememberCoroutineScope()

                    // 分享进来的图片：弹出快捷操作菜单
                    ShareActionMenu(
                        uris = pendingUris,
                        onDismiss = { sharedImages.value = emptyList() },
                        onRegionOcr = { uris ->
                            sharedImages.value = emptyList()
                            uris.firstOrNull()?.let { uri ->
                                navController.navigate(
                                    "${Routes.REGION_OCR}?imageUri=${Uri.encode(uri.toString())}"
                                )
                            }
                        },
                        onFullOcr = { uris ->
                            sharedImages.value = emptyList()
                            scope.launch {
                                mainViewModel.addImagesFromUris(this@MainActivity, uris)
                                navController.navigate(Routes.RECOGNITION)
                            }
                        },
                        onAddToList = { uris ->
                            sharedImages.value = emptyList()
                            scope.launch {
                                mainViewModel.addImagesFromUris(this@MainActivity, uris)
                            }
                        }
                    )

                    AppNavHost(navController)
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShareIntent(intent)
    }

    /**
     * 解析分享 Intent，提取图片 URI
     */
    private fun handleShareIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND || intent?.action == Intent.ACTION_SEND_MULTIPLE) {
            val uris = mutableListOf<Uri>()
            intent.clipData?.let { clip ->
                for (i in 0 until clip.itemCount) {
                    clip.getItemAt(i).uri?.let { uris.add(it) }
                }
            } ?: intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)?.let { uris.add(it) }
            if (uris.isNotEmpty()) {
                sharedImages.value = uris
            }
        }
    }
}

/**
 * 全屏品牌启动页
 *
 * 显示完整的圆角方块 logo（无系统圆形遮罩），播放 logo 的渐现 + 扫描动画，
 * 停留约 2 秒后进入主界面。
 */
@Composable
fun BrandSplashScreen(onFinished: () -> Unit) {
    LaunchedEffect(Unit) {
        delay(2000)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF1B2A6B)),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            factory = { ctx ->
                val drawable = ContextCompat.getDrawable(ctx, R.drawable.splash)
                ImageView(ctx).apply {
                    setImageDrawable(drawable)
                    // 播放 splash.xml 动画矢量图
                    (drawable as? AnimatedVectorDrawable)?.start()
                }
            },
            modifier = Modifier.size(220.dp)
        )
    }
}

/** 分享图片后的快捷操作菜单 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShareActionMenu(
    uris: List<Uri>,
    onDismiss: () -> Unit,
    onRegionOcr: (List<Uri>) -> Unit,
    onFullOcr: (List<Uri>) -> Unit,
    onAddToList: (List<Uri>) -> Unit
) {
    if (uris.isEmpty()) return

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 40.dp)
        ) {
            Text(
                text = "收到 ${uris.size} 张图片",
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(bottom = 8.dp)
            )
            Text(
                text = "选择如何处理",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 16.dp)
            )

            Button(
                onClick = { onRegionOcr(uris) },
                enabled = uris.size == 1,
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
            ) {
                Text("选区识别")
            }
            OutlinedButton(
                onClick = { onFullOcr(uris) },
                modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)
            ) {
                Text("全文识别")
            }
            OutlinedButton(
                onClick = { onAddToList(uris) },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("加入识别列表")
            }
        }
    }
}

@Composable
fun AppNavHost(navController: NavHostController) {
    NavHost(navController = navController, startDestination = Routes.MAIN) {
        composable(Routes.MAIN) { MainScreen(navController) }
        composable(Routes.RECOGNITION) { RecognitionScreen(navController) }
        composable(
            route = "${Routes.REGION_OCR}?imageUri={imageUri}",
            arguments = listOf(
                navArgument("imageUri") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) { entry ->
            val imageUri = entry.arguments?.getString("imageUri")
            RegionOCRScreen(navController, initialImageUri = imageUri)
        }
        composable(Routes.CAMERA) { CameraScreen(navController) }
        composable(Routes.SETTINGS) { SettingsScreen(navController) }
    }
}
