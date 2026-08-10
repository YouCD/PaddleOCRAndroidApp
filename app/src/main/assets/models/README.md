# 模型文件目录

## 必需文件

1. **PP-OCRv6_medium_det.onnx** - 文本检测模型（~62MB）
2. **PP-OCRv6_medium_rec.onnx** - 文本识别模型（~76.5MB）
3. **ppocrv6_dict.txt** - 中文字典标签文件（18708 字符）

## 模型下载

PP-OCRv6 官方 ONNX 推理模型托管在 Hugging Face（文件名为 `inference.onnx`），
字典文件在 PaddleOCR 官方 GitHub 仓库。

### 方式一：命令行下载（推荐）

```bash
# 1. 文本检测模型（约 62MB）
curl -L -o PP-OCRv6_medium_det.onnx \
  https://huggingface.co/PaddlePaddle/PP-OCRv6_medium_det_onnx/resolve/main/inference.onnx

# 2. 文本识别模型（约 76.5MB）
curl -L -o PP-OCRv6_medium_rec.onnx \
  https://huggingface.co/PaddlePaddle/PP-OCRv6_medium_rec_onnx/resolve/main/inference.onnx

# 3. 中文字典（18708 字符）
curl -L -o ppocrv6_dict.txt \
  https://raw.githubusercontent.com/PaddlePaddle/PaddleOCR/main/ppocr/utils/dict/ppocrv6_dict.txt
```

### 方式二：浏览器下载

- 检测模型页面：https://huggingface.co/PaddlePaddle/PP-OCRv6_medium_det_onnx
- 识别模型页面：https://huggingface.co/PaddlePaddle/PP-OCRv6_medium_rec_onnx

进入页面后下载 `inference.onnx` 文件，并重命名为对应的 `PP-OCRv6_medium_*.onnx`。

### 校验

下载后可通过 md5 校验文件完整性：

```bash
md5sum PP-OCRv6_medium_det.onnx PP-OCRv6_medium_rec.onnx ppocrv6_dict.txt
```

| 文件 | md5 |
|------|-----|
| PP-OCRv6_medium_det.onnx | （官方校验值见 Hugging Face 页面，sha256: `eb13b44b25bb36f89528b68720af8a61d9cf381176107f465db1757b65d086e1`） |
| PP-OCRv6_medium_rec.onnx | `2e23144eb0947b80041f9784587ba44d` |
| ppocrv6_dict.txt | `68c581dfdd791747b70eb3ac2b35233d` |

将三个文件放入 `app/src/main/assets/models/` 目录。

## 模型说明

| 模型 | 大小 | 用途 |
|------|------|------|
| PP-OCRv6 medium det | ~62MB | 检测图片中的文本区域 |
| PP-OCRv6 medium rec | ~76.5MB | 识别文本内容（SVTR + CTC） |

## 推理引擎

本应用使用 **ONNX Runtime**（`com.microsoft.onnxruntime:onnxruntime-android`）执行模型推理。
