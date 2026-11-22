package com.poxiao.app.zhijing.data.import

import android.graphics.BitmapFactory
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.chinese.ChineseTextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.Closeable
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * 端侧 OCR 抽象（D2）。
 *
 * - [OcrRecognizer] 与 Android / ML Kit 解耦，JVM 单测可用 fake 实现；
 * - 生产实现 [MlKitChineseOcrRecognizer] 使用 **bundled** 中文模型
 *   `com.google.mlkit:text-recognition-chinese`，完全离线，不访问网络；
 * - 返回 **逐块文本**（[OcrBlock]），由 [PaperSourceReader] 按页序合并。
 */
data class OcrBlock(
    val text: String,
    val left: Int = 0,
    val top: Int = 0,
    val right: Int = 0,
    val bottom: Int = 0,
) {
    init {
        require(text.isNotBlank()) { "ocr block text must not be blank" }
    }
}

data class OcrPage(
    /** 1-based 页码；识别器内部固定返回 1，按页调用方会覆盖。 */
    val page: Int = 1,
    val blocks: List<OcrBlock> = emptyList(),
    val text: String = blocks.joinToString("\n") { it.text },
    val width: Int = 0,
    val height: Int = 0,
)

class OcrException(
    val code: String,
    message: String,
    cause: Throwable? = null,
) : Exception(message, cause)

/** 识别一张图片（PNG/JPEG bytes），返回逐块文本。 */
fun interface OcrRecognizer {
    suspend fun recognize(imageBytes: ByteArray): OcrPage
}

/** PDF 页面渲染接口：扫描件 OCR 前把每页渲染成图片字节。 */
interface PdfPageRenderer {
    /**
     * @param maxPages 最多渲染页数
     * @param dpi 渲染分辨率
     * @return 按页序返回的图片字节（PNG）
     */
    fun renderPages(bytes: ByteArray, maxPages: Int, dpi: Int = 200): List<ByteArray>
}

/**
 * ML Kit 中文 OCR（离线 bundled 模型）。
 *
 * 注意：`TextRecognition.getClient` 会加载模型，首次调用较慢；建议在导入线程调用。
 */
class MlKitChineseOcrRecognizer : OcrRecognizer, Closeable {

    private val recognizer: TextRecognizer by lazy {
        TextRecognition.getClient(ChineseTextRecognizerOptions.Builder().build())
    }

    @Volatile
    private var closed = false

    override suspend fun recognize(imageBytes: ByteArray): OcrPage {
        if (closed) throw OcrException("ocr_closed", "OCR 识别器已关闭")
        if (imageBytes.isEmpty()) throw OcrException("ocr_empty_image", "图片为空")
        val bitmap = BitmapFactory.decodeByteArray(imageBytes, 0, imageBytes.size)
            ?: throw OcrException("ocr_decode_failed", "图片无法解码")
        val image = InputImage.fromBitmap(bitmap, 0)
        return suspendCancellableCoroutine { continuation ->
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    val page = toOcrPage(visionText, bitmap.width, bitmap.height)
                    if (!bitmap.isRecycled) bitmap.recycle()
                    if (continuation.isActive) continuation.resume(page)
                }
                .addOnFailureListener { throwable ->
                    if (!bitmap.isRecycled) bitmap.recycle()
                    if (!continuation.isActive) return@addOnFailureListener
                    continuation.resumeWithException(
                        OcrException(
                            code = "ocr_failed",
                            message = throwable.message ?: "ML Kit OCR 失败",
                            cause = throwable,
                        ),
                    )
                }
            continuation.invokeOnCancellation {
                runCatching { if (!bitmap.isRecycled) bitmap.recycle() }
            }
        }
    }

    override fun close() {
        if (closed) return
        closed = true
        runCatching { recognizer.close() }
    }

    private fun toOcrPage(visionText: Text, width: Int, height: Int): OcrPage {
        val blocks = visionText.textBlocks
            .mapNotNull { block ->
                val text = block.text.trim()
                if (text.isEmpty()) return@mapNotNull null
                val rect = block.boundingBox
                OcrBlock(
                    text = text,
                    left = rect?.left ?: 0,
                    top = rect?.top ?: 0,
                    right = rect?.right ?: 0,
                    bottom = rect?.bottom ?: 0,
                )
            }
            .sortedWith(compareBy<OcrBlock> { it.top }.thenBy { it.left }.thenBy { it.text })
        return OcrPage(
            page = 1,
            blocks = blocks,
            text = blocks.joinToString("\n") { it.text },
            width = width,
            height = height,
        )
    }
}
