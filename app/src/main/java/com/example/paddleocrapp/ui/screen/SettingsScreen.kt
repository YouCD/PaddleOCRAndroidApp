package com.example.paddleocrapp.ui.screen

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import com.example.paddleocrapp.ui.theme.AppTextSecondary
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(navController: NavHostController) {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("ocr_settings", Context.MODE_PRIVATE)

    var threadCount by remember { mutableIntStateOf(prefs.getInt("thread_count", 4)) }
    var detThreshold by remember { mutableFloatStateOf(prefs.getFloat("det_threshold", 0.3f)) }
    var recThreshold by remember { mutableFloatStateOf(prefs.getFloat("rec_threshold", 0.5f)) }
    var useGpu by remember { mutableStateOf(prefs.getBoolean("use_gpu", false)) }
    var language by remember { mutableStateOf(prefs.getString("language", "ch") ?: "ch") }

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
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(
                        text = "模型设置",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("线程数")
                        Text(
                            text = "$threadCount",
                            color = AppTextSecondary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Slider(
                        value = threadCount.toFloat(),
                        onValueChange = {
                            threadCount = it.roundToInt()
                            save("thread_count", threadCount)
                        },
                        valueRange = 1f..8f,
                        steps = 6
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("检测阈值")
                        Text(
                            text = String.format("%.2f", detThreshold),
                            color = AppTextSecondary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Slider(
                        value = detThreshold,
                        onValueChange = {
                            detThreshold = it
                            save("det_threshold", it)
                        },
                        valueRange = 0.1f..0.9f,
                        steps = 7
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("识别阈值")
                        Text(
                            text = String.format("%.2f", recThreshold),
                            color = AppTextSecondary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                    Slider(
                        value = recThreshold,
                        onValueChange = {
                            recThreshold = it
                            save("rec_threshold", it)
                        },
                        valueRange = 0.1f..0.9f,
                        steps = 7
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("使用 GPU 加速")
                        Switch(
                            checked = useGpu,
                            onCheckedChange = {
                                useGpu = it
                                save("use_gpu", it)
                            }
                        )
                    }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                    Text(
                        text = "识别语言",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = language == "ch",
                            onClick = {
                                language = "ch"
                                save("language", language)
                            },
                            label = { Text("中文") }
                        )
                        FilterChip(
                            selected = language == "en",
                            onClick = {
                                language = "en"
                                save("language", language)
                            },
                            label = { Text("英文") }
                        )
                        FilterChip(
                            selected = language == "ch_en",
                            onClick = {
                                language = "ch_en"
                                save("language", language)
                            },
                            label = { Text("中英文混合") }
                        )
                    }
                }
            }
        }
    }
}
