package com.example.paddleocrapp.ocr

/**
 * OCR 配置类
 *
 * 包含 PP-OCRv6 引擎运行所需的所有参数配置，包括：
 * - 检测模型参数（DB 文本检测算法）
 * - 识别模型参数（SVTR + CTC）
 * - 运行时参数（线程数、模型路径等）
 *
 * 参数默认值与 PaddleOCR PP-OCRv6 官方推理配置对齐。
 */
data class OCRConfig(
    // ==================== 检测模型参数 ====================
    /** 检测时图像长边最大长度，超过此值会等比缩放（官方 limit_side_len=736） */
    val maxSideLen: Int = 736,

    /** DB 二值化阈值，用于从概率图生成二值文本区域图（官方 thresh=0.2） */
    val detDbThresh: Float = 0.2f,

    /** DB 文本框阈值，过滤得分低于此阈值的文本框（官方 box_thresh=0.45） */
    val detDbBoxThresh: Float = 0.45f,

    /** DB 扩展系数（Vatti clipping 算法），用于扩展文本框使其更完整地包含文字（官方 unclip_ratio=1.4） */
    val detDbUnclipRatio: Float = 1.4f,

    /** 是否对二值化结果进行膨胀操作，可帮助连接断裂的文本 */
    val detDbUseDilate: Boolean = false,

    // ==================== 识别模型参数 ====================
    /** 识别模型输入图像高度（固定值 48，SVTR 要求） */
    val recImageHeight: Int = 48,

    /** 识别模型输入最大宽度（宽度按原图宽高比动态计算，最多到该值） */
    val recImageWidth: Int = 640,

    /** 识别结果置信度阈值，得分低于此值的文本行会被过滤（PaddleOCR 官方 rec_score_thresh=0.6） */
    val recScoreThreshold: Float = 0.5f,

    // ==================== 运行时参数 ====================
    /** CPU 推理线程数 */
    val cpuThreadNum: Int = 4,

    /** 检测模型文件路径（.onnx 格式） */
    val detModelPath: String = "",

    /** 识别模型文件路径（.onnx 格式） */
    val recModelPath: String = "",

    /** 字典标签文件路径（ppocrv6_dict.txt） */
    val labelPath: String = ""
)
