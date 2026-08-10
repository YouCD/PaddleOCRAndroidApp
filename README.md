# PaddleOCR 图片转文字 Android App

基于百度飞桨 PaddleOCR 开源项目开发的 Android 图片转文字应用，支持批量导入拍摄的图片，按拍摄顺序生成一页一页的文字结果。

## 功能特性

- **批量导入图片**：支持从相册批量选择多张图片
- **按拍摄顺序排序**：自动读取图片 EXIF 拍摄时间，按拍摄先后顺序排列
- **手动拖拽排序**：支持长按拖拽调整图片顺序
- **分页展示结果**：每张图片对应一页，左右滑动查看
- **OCR 文字识别**：基于 PP-OCRv6 的离线文字识别
- **导出分享**：支持保存为文本文件、分享、复制到剪贴板

## 技术架构

| 层级 | 技术 |
|------|------|
| OCR 引擎 | PP-OCRv6 (ONNX Runtime) |
| 开发语言 | Kotlin |
| UI 框架 | Android Material Design 3 |
| 架构模式 | MVVM |
| 异步处理 | Kotlin Coroutines + Flow |
| 图片加载 | Glide |

## 项目结构

```
PaddleOCRAndroidApp/
├── app/
│   ├── src/main/
│   │   ├── java/com/example/paddleocrapp/
│   │   │   ├── ocr/
│   │   │   │   ├── OnnxPredictor.kt # ONNX Runtime 推理封装
│   │   │   │   ├── Detector.kt      # DB 文本检测
│   │   │   │   ├── Recognizer.kt    # SVTR+CTC 文本识别
│   │   │   │   ├── OCREngine.kt     # OCR 流水线编排
│   │   │   │   └── OCRManager.kt    # OCR 管理器
│   │   │   ├── model/
│   │   │   │   ├── ImageItem.kt   # 图片数据模型
│   │   │   │   └── PageData.kt    # 分页数据模型
│   │   │   ├── adapter/
│   │   │   │   ├── ImageGridAdapter.kt
│   │   │   │   └── PageAdapter.kt
│   │   │   ├── ui/
│   │   │   │   ├── MainActivity.kt
│   │   │   │   ├── TextResultActivity.kt
│   │   │   │   ├── BatchImportActivity.kt
│   │   │   │   └── SettingsActivity.kt
│   │   │   ├── viewmodel/
│   │   │   │   ├── MainViewModel.kt
│   │   │   │   └── TextResultViewModel.kt
│   │   │   └── utils/
│   │   │       ├── ImagePicker.kt
│   │   │       ├── BitmapUtils.kt
│   │   │       ├── PermissionHelper.kt
│   │   │       └── FileExporter.kt
│   │   ├── res/                    # 布局和资源文件
│   │   └── assets/models/          # 模型文件目录（ONNX 格式）
│   └── build.gradle
├── build.gradle
└── settings.gradle
```

## 环境要求

- Android Studio Arctic Fox (2020.3.1) 或更高版本
- Android SDK 24+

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

## 使用说明

1. 打开应用，点击右下角 **+** 按钮批量导入图片
2. 图片会自动按拍摄时间排序，也可手动拖拽调整顺序
3. 点击 **开始识别** 按钮进行 OCR 识别
4. 识别结果按页展示，左右滑动切换页面
5. 支持保存、分享、复制识别结果

## 注意事项

- 首次运行需要从 assets 复制模型文件到应用私有目录，可能需要几秒钟
- 模型文件较大（约 140MB），APK 体积相应较大
- 识别精度受图片质量影响，建议使用清晰的拍摄图片

## 参考资源

- [PaddleOCR 官方文档](https://www.paddleocr.ai/)
- [PaddleOCR GitHub](https://github.com/PaddlePaddle/PaddleOCR)
- [ONNX Runtime Android](https://onnxruntime.ai/)
