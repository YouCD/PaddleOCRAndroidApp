# PaddleOCR 图片转文字 Android App

基于百度飞桨 PaddleOCR 开源项目开发的 Android 图片转文字应用，支持批量导入拍摄的图片，按拍摄顺序生成一页一页的文字结果，并可选用大模型（AI）对识别结果进行修正。

## 功能特性

- **批量导入图片**：支持从相册批量选择多张图片，也支持其他应用分享图片进入
- **拍照识别**：CameraX 相机拍照直接识别
- **选区识别**：框选图片局部区域进行 OCR
- **按拍摄顺序排序**：自动读取图片 EXIF 拍摄时间，按拍摄先后顺序排列，支持手动拖拽调整
- **分页展示结果**：每张图片对应一页，左右滑动查看，单页一键复制
- **OCR 文字识别**：基于 PP-OCRv6 的离线文字识别（ONNX Runtime），模型未就绪时自动降级 Google ML Kit
- **AI 修正**：对接 OpenAI 兼容大模型接口修正 OCR 文本，支持「视觉模式」——开关开启后将原图随文本一起发送给多模态模型（如 qwen-vl / GPT-4o），结合原图纠错
- **模型列表获取**：设置页一键拉取服务商可用模型列表（`GET /v1/models`），弹窗内可搜索选择
- **导出分享**：保存为文本 / 纯文本、分享、复制全部文字、单页复制

## 技术架构

| 层级 | 技术 |
|------|------|
| OCR 引擎 | PP-OCRv6 (ONNX Runtime)，降级 Google ML Kit |
| AI 修正 | OpenAI 兼容 /chat/completions（OkHttp + 公共 DNS + Conscrypt） |
| 开发语言 | Kotlin |
| UI 框架 | Jetpack Compose + Material Design 3 |
| 架构模式 | MVVM + Navigation Compose |
| 异步处理 | Kotlin Coroutines + Flow |
| 图片加载 | Coil 3 |
| 相机 | CameraX |

## 项目结构

```
PaddleOCRAndroidApp/
├── app/
│   ├── src/main/
│   │   ├── java/online/youcd/paddleocr/
│   │   │   ├── ocr/
│   │   │   │   ├── OnnxPredictor.kt      # ONNX Runtime 推理封装
│   │   │   │   ├── Detector.kt           # DB 文本检测
│   │   │   │   ├── Recognizer.kt         # SVTR+CTC 文本识别
│   │   │   │   ├── OCREngine.kt          # OCR 流水线编排
│   │   │   │   ├── OCRManager.kt         # 引擎管理（PP-OCRv6 / MLKit 降级）
│   │   │   │   ├── MLKitEngine.kt        # Google ML Kit 降级引擎
│   │   │   │   ├── ImagePreprocessor.kt  # 图像预处理增强
│   │   │   │   ├── TextPostProcessor.kt  # 识别结果后处理纠错
│   │   │   │   └── OCRConfig.kt          # 线程数 / 阈值配置
│   │   │   ├── llm/
│   │   │   │   ├── LlmClient.kt          # OpenAI 兼容客户端（对话 / 模型列表 / 视觉模式）
│   │   │   │   └── LlmConfig.kt          # AI 服务配置读取
│   │   │   ├── model/
│   │   │   │   ├── ImageItem.kt          # 图片数据模型
│   │   │   │   └── PageData.kt           # 分页数据模型
│   │   │   ├── ui/
│   │   │   │   ├── MainActivity.kt       # 单 Activity 入口
│   │   │   │   └── screen/               # Compose 界面
│   │   │   │       ├── MainScreen.kt         # 主页（图片列表）
│   │   │   │       ├── RecognitionScreen.kt  # 识别结果分页
│   │   │   │       ├── CameraScreen.kt       # 拍照识别
│   │   │   │       ├── RegionOCRScreen.kt    # 选区识别
│   │   │   │       ├── TextResultSheet.kt    # 识别结果弹窗
│   │   │   │       └── Settings*.kt          # 设置页
│   │   │   ├── viewmodel/                # Main / TextResult / RegionOCR ViewModel
│   │   │   └── utils/
│   │   │       ├── ImagePicker.kt
│   │   │       ├── BitmapUtils.kt
│   │   │       └── FileExporter.kt        # 导出 / 分享 / 复制
│   │   ├── res/                          # 资源文件
│   │   └── assets/models/                # PP-OCRv6 ONNX 模型（约 140MB）
│   └── build.gradle
├── build.gradle
└── settings.gradle
```

## 环境要求

- Android Studio Arctic Fox (2020.3.1) 或更高版本
- Android SDK 24+（仅 arm64-v8a）

## 模型准备

本项目内置 PP-OCRv6 官方 ONNX 推理模型（位于 `app/src/main/assets/models/`），如需自行下载，步骤如下：

### 1. 下载模型文件

官方 ONNX 模型托管在 Hugging Face，字典在 PaddleOCR 官方 GitHub 仓库：

```bash
# 文本检测模型（约 62MB）
curl -L -o app/src/main/assets/models/PP-OCRv6_medium_det.onnx \
  https://huggingface.co/PaddlePaddle/PP-OCRv6_medium_det_onnx/resolve/main/inference.onnx

# 文本识别模型（约 76.5MB）
curl -L -o app/src/main/assets/models/PP-OCRv6_medium_rec.onnx \
  https://huggingface.co/PaddlePaddle/PP-OCRv6_medium_rec_onnx/resolve/main/inference.onnx

# 中文字典（18708 字符）
curl -L -o app/src/main/assets/models/ppocrv6_dict.txt \
  https://raw.githubusercontent.com/PaddlePaddle/PaddleOCR/main/ppocr/utils/dict/ppocrv6_dict.txt
```

浏览器下载入口：
- 检测模型：https://huggingface.co/PaddlePaddle/PP-OCRv6_medium_det_onnx
- 识别模型：https://huggingface.co/PaddlePaddle/PP-OCRv6_medium_rec_onnx

### 2. 校验文件

```bash
md5sum app/src/main/assets/models/PP-OCRv6_medium_rec.onnx app/src/main/assets/models/ppocrv6_dict.txt
```

| 文件 | md5 |
|------|-----|
| PP-OCRv6_medium_rec.onnx | `2e23144eb0947b80041f9784587ba44d` |
| ppocrv6_dict.txt | `68c581dfdd791747b70eb3ac2b35233d` |

det 模型 sha256 校验值：`eb13b44b25bb36f89528b68720af8a61d9cf381176107f465db1757b65d086e1`

## 编译运行

1. 克隆项目并导入 Android Studio
2. 同步 Gradle 依赖
3. 连接 Android 设备（arm64-v8a）
4. 点击 Run 运行

命令行构建与安装：

```bash
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## 使用说明

1. 打开应用，点击右下角 **+** 按钮批量导入图片（顶栏相机图标可直接拍照）
2. 图片自动按拍摄时间排序，也可手动拖拽调整顺序
3. 点击 **开始识别** 进行 OCR 识别
4. 识别结果按页展示，左右滑动切换页面；「识别文字」旁按钮复制单页，右上角 ⋮ 菜单保存 / 分享 / 复制全部
5. 需要纠错时点击 **AI 修正**：需先在设置页配置 AI 服务（Base URL / API Key / 模型，可一键拉取模型列表搜索选择）；模型支持图片输入时可开启「发送原图给模型」提升修正质量

## 注意事项

- 首次运行需要从 assets 复制模型文件到应用私有目录，可能需要几秒钟
- 模型文件较大（约 140MB），APK 体积相应较大
- 识别精度受图片质量影响，建议使用清晰的拍摄图片
- 视觉模式会增加请求体积（原图压缩到长边 ≤1600px、JPEG 85% 后 base64 传输）

## 参考资源

- [PaddleOCR 官方文档](https://www.paddleocr.ai/)
- [PaddleOCR GitHub](https://github.com/PaddlePaddle/PaddleOCR)（框架现为 3.x 系列；PP-OCRv6 即 3.x 线最新一代模型，本 App 已使用）
- [ONNX Runtime Android](https://onnxruntime.ai/)