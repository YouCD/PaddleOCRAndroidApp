package online.youcd.paddleocr.ui.screen

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavHostController
import online.youcd.paddleocr.llm.LlmClient
import online.youcd.paddleocr.llm.LlmConfig
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(navController: NavHostController) {
    val context = LocalContext.current
    val prefs = context.getSharedPreferences("ocr_settings", Context.MODE_PRIVATE)

    var threadCount by remember { mutableIntStateOf(prefs.getInt("thread_count", 4)) }
    var detThreshold by remember { mutableFloatStateOf(prefs.getFloat("det_threshold", 0.45f)) }
    var recThreshold by remember { mutableFloatStateOf(prefs.getFloat("rec_threshold", 0.5f)) }

    // AI 服务配置
    var aiBaseUrl by remember {
        mutableStateOf(prefs.getString("ai_base_url", "https://api.deepseek.com") ?: "")
    }
    var aiApiKey by remember { mutableStateOf(prefs.getString("ai_api_key", "") ?: "") }
    var aiModel by remember {
        mutableStateOf(prefs.getString("ai_model", "deepseek-v4-flash") ?: "")
    }
    var aiPrompt by remember {
        mutableStateOf(prefs.getString("ai_prompt", LlmConfig.DEFAULT_PROMPT) ?: LlmConfig.DEFAULT_PROMPT)
    }
    var aiThinking by remember { mutableStateOf(prefs.getBoolean("ai_thinking", false)) }
    var aiVision by remember { mutableStateOf(prefs.getBoolean("ai_vision", false)) }

    // 当前服务商（仅支持 OpenAI 兼容接口）
    var aiProvider by remember {
        mutableStateOf("openai_compatible")
    }

    // AI 服务分区折叠状态（默认折叠）
    var aiConnExpanded by remember { mutableStateOf(false) }
    var aiModelExpanded by remember { mutableStateOf(false) }
    var aiPromptExpanded by remember { mutableStateOf(false) }

    // OCR 模型分区折叠状态（默认折叠）
    var ocrPerfExpanded by remember { mutableStateOf(false) }
    var ocrDetExpanded by remember { mutableStateOf(false) }
    var ocrRecExpanded by remember { mutableStateOf(false) }

    var showDetInfo by remember { mutableStateOf(false) }
    var showRecInfo by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // 是否有未确认的设置改动（无改动时「应用设置」按钮置灰）
    var settingsDirty by remember { mutableStateOf(false) }

    // AI 服务连接测试状态
    var aiTestState by remember { mutableStateOf<AiTestState>(AiTestState.Idle) }

    // AI 模型列表获取状态（同一连接配置只拉取一次，避免重复请求）
    var aiModelsState by remember { mutableStateOf<AiModelsState>(AiModelsState.Idle) }
    var aiModelsCacheKey by remember { mutableStateOf("") }

    fun fetchAiModels() {
        val base = aiBaseUrl.trim()
        val key = aiApiKey.trim()
        if (base.isBlank() || key.isBlank()) {
            aiModelsState = AiModelsState.Error("请先填写 Base URL 和 API Key")
            return
        }
        val cacheKey = "$base|$key"
        if (cacheKey == aiModelsCacheKey && aiModelsState is AiModelsState.Loaded) return
        aiModelsState = AiModelsState.Loading
        scope.launch {
            LlmClient().fetchModels(base, key)
                .onSuccess { models ->
                    aiModelsCacheKey = cacheKey
                    aiModelsState = AiModelsState.Loaded(models)
                }
                .onFailure { e ->
                    aiModelsState = AiModelsState.Error(e.message ?: "获取模型列表失败")
                }
        }
    }

    // 展开「模型与参数」分区时自动拉取模型列表
    LaunchedEffect(aiModelExpanded) {
        if (aiModelExpanded) fetchAiModels()
    }

    fun testAiConnection() {
        val config = LlmConfig(
            baseUrl = aiBaseUrl.trim(),
            apiKey = aiApiKey.trim(),
            model = aiModel.trim(),
            prompt = aiPrompt,
            thinkingEnabled = aiThinking,
            visionEnabled = aiVision
        )
        if (!config.isValid) {
            aiTestState = AiTestState.Error("请先填写 Base URL / API Key / 模型名称")
            return
        }
        aiTestState = AiTestState.Loading
        val start = System.currentTimeMillis()
        scope.launch {
            val result = LlmClient().testConnection(config)
            val latency = System.currentTimeMillis() - start
            result.onSuccess { message ->
                aiTestState = AiTestState.Success(message, latency)
            }.onFailure { e ->
                aiTestState = AiTestState.Error(e.message ?: "连接测试失败")
            }
        }
    }

    // 进入页面或配置变化后自动检测连接状态（600ms 防抖，避免每敲一个字符就发一次请求）
    LaunchedEffect(aiBaseUrl, aiApiKey, aiModel) {
        kotlinx.coroutines.delay(600)
        if (aiBaseUrl.isNotBlank() && aiApiKey.isNotBlank() && aiModel.isNotBlank()) {
            testAiConnection()
        }
    }

    fun save(key: String, value: Any) {
        settingsDirty = true
        val editor = prefs.edit()
        when (value) {
            is Int -> editor.putInt(key, value)
            is Float -> editor.putFloat(key, value)
            is Boolean -> editor.putBoolean(key, value)
            is String -> editor.putString(key, value)
        }
        editor.apply()
    }

    // 选择服务商后自动填充 Base URL 和推荐模型
    fun selectAiProvider(providerId: String) {
        aiProvider = providerId
        val preset = AI_PROVIDERS.firstOrNull { it.id == providerId } ?: return
        if (preset.baseUrl.isNotEmpty()) {
            aiBaseUrl = preset.baseUrl
            aiModel = preset.model
            save("ai_base_url", aiBaseUrl)
            save("ai_model", aiModel)
        }
    }

    fun restoreOcrDefaults() {
        threadCount = 4
        detThreshold = 0.45f
        recThreshold = 0.5f
        save("thread_count", 4)
        save("det_threshold", 0.45f)
        save("rec_threshold", 0.5f)
    }

    fun restoreAiDefaults() {
        aiProvider = "openai_compatible"
        aiBaseUrl = "https://api.deepseek.com"
        aiApiKey = ""
        aiModel = "deepseek-v4-flash"
        aiPrompt = LlmConfig.DEFAULT_PROMPT
        aiThinking = false
        aiVision = false
        save("ai_base_url", aiBaseUrl)
        save("ai_api_key", aiApiKey)
        save("ai_model", aiModel)
        save("ai_prompt", aiPrompt)
        save("ai_thinking", false)
        save("ai_vision", false)
    }

    // 当前支持的配置分组（未来在此扩展）
    val groups = listOf(
        SettingsGroup(
            key = "ocr_model",
            title = "OCR 模型",
            subtitle = "调整识别引擎的性能与精度平衡",
            icon = Icons.Default.Tune
        ),
        SettingsGroup(
            key = "ai_service",
            title = "AI 服务",
            subtitle = "配置大模型接口，用于 AI 修正识别结果",
            icon = Icons.Default.SmartToy
        )
    )

    Scaffold(
        containerColor = Sc.background,
        topBar = {
            CenterAlignedTopAppBar(
                title = { Text("设置", color = Sc.textPrimary) },
                navigationIcon = {
                    IconButton(onClick = { navController.popBackStack() }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回", tint = Sc.textPrimary)
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            // ── 固定底部操作栏（全局操作） ──
            Surface(color = Sc.card) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    Button(
                        onClick = {
                            settingsDirty = false
                            scope.launch { snackbarHostState.showSnackbar("设置已应用") }
                        },
                        enabled = settingsDirty,
                        modifier = Modifier.weight(1f).height(48.dp)
                    ) {
                        Text(if (settingsDirty) "应用设置" else "设置已生效")
                    }
                }
            }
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
            // 渲染所有配置分组（未来在此扩展）
            groups.forEach { group ->
                when (group.key) {
                    "ocr_model" -> OcrModelGroup(
                        threadCount = threadCount,
                        detThreshold = detThreshold,
                        recThreshold = recThreshold,
                        perfExpanded = ocrPerfExpanded,
                        detExpanded = ocrDetExpanded,
                        recExpanded = ocrRecExpanded,
                        onThreadCountChange = {
                            threadCount = it
                            save("thread_count", it)
                        },
                        onDetThresholdChange = {
                            detThreshold = it
                            save("det_threshold", it)
                        },
                        onRecThresholdChange = {
                            recThreshold = it
                            save("rec_threshold", it)
                        },
                        onPerfExpandedChange = { ocrPerfExpanded = it },
                        onDetExpandedChange = { ocrDetExpanded = it },
                        onRecExpandedChange = { ocrRecExpanded = it },
                        onShowDetInfo = { showDetInfo = true },
                        onShowRecInfo = { showRecInfo = true },
                        onRestoreDefaults = { restoreOcrDefaults() }
                    )

                    "ai_service" -> AiServiceGroup(
                        baseUrl = aiBaseUrl,
                        apiKey = aiApiKey,
                        model = aiModel,
                        prompt = aiPrompt,
                        thinkingEnabled = aiThinking,
                        visionEnabled = aiVision,
                        provider = aiProvider,
                        connExpanded = aiConnExpanded,
                        modelExpanded = aiModelExpanded,
                        promptExpanded = aiPromptExpanded,
                        aiTestState = aiTestState,
                        modelsState = aiModelsState,
                        onTestConnection = { testAiConnection() },
                        onProviderSelect = { selectAiProvider(it) },
                        onConnExpandedChange = { aiConnExpanded = it },
                        onModelExpandedChange = { aiModelExpanded = it },
                        onPromptExpandedChange = { aiPromptExpanded = it },
                        onBaseUrlChange = {
                            aiBaseUrl = it
                            save("ai_base_url", it.trim())
                        },
                        onApiKeyChange = {
                            aiApiKey = it
                            save("ai_api_key", it.trim())
                        },
                        onModelChange = {
                            aiModel = it
                            save("ai_model", it.trim())
                        },
                        onPromptChange = {
                            aiPrompt = it
                            save("ai_prompt", it)
                        },
                        onThinkingChange = {
                            aiThinking = it
                            save("ai_thinking", it)
                        },
                        onVisionChange = {
                            aiVision = it
                            save("ai_vision", it)
                        },
                        onRestoreDefaults = { restoreAiDefaults() },
                        onFetchModels = { fetchAiModels() }
                    )
                }
            }
        }
    }

    if (showDetInfo) {
        AlertDialog(
            onDismissRequest = { showDetInfo = false },
            title = { Text("检测阈值") },
            text = { Text("降低此值可识别更多候选区域，但可能引入噪声。") },
            confirmButton = {
                TextButton(onClick = { showDetInfo = false }) { Text("知道了") }
            }
        )
    }

    if (showRecInfo) {
        AlertDialog(
            onDismissRequest = { showRecInfo = false },
            title = { Text("识别阈值") },
            text = { Text("提高此值可提升结果可信度，但可能漏掉模糊文字。") },
            confirmButton = {
                TextButton(onClick = { showRecInfo = false }) { Text("知道了") }
            }
        )
    }
}
