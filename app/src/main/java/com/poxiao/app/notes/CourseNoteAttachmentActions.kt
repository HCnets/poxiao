package com.poxiao.app.notes

import android.content.Context
import android.content.Intent
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import java.io.File

internal fun formatNoteAttachmentSize(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> String.format("%.0f KB", bytes / 1024.0)
    else -> "$bytes B"
}

internal fun CourseNoteAttachment.readableTypeLabel(): String = when {
    mimeType.startsWith("image/") -> "图片"
    mimeType.contains("pdf", ignoreCase = true) || displayName.endsWith(".pdf", true) -> "PDF"
    mimeType.contains("powerpoint", ignoreCase = true) ||
        displayName.endsWith(".ppt", true) ||
        displayName.endsWith(".pptx", true) -> "PPT"
    else -> "文件"
}

internal fun Context.openCourseNoteAttachment(file: File, mimeType: String, displayName: String): Boolean {
    if (!file.exists()) return false
    val contentUri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", file)
    val resolvedMimeType = mimeType.ifBlank { guessMimeType(file.name) }
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(contentUri, resolvedMimeType)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return runCatching {
        startActivity(
            Intent.createChooser(intent, "打开${displayName.ifBlank { "附件" }}").apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        )
    }.isSuccess
}

internal fun Context.shareCourseNoteAttachment(file: File, mimeType: String, displayName: String): Boolean {
    if (!file.exists()) return false
    val contentUri = FileProvider.getUriForFile(this, "${packageName}.fileprovider", file)
    val resolvedMimeType = mimeType.ifBlank { guessMimeType(file.name) }
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = resolvedMimeType
        putExtra(Intent.EXTRA_STREAM, contentUri)
        putExtra(Intent.EXTRA_TITLE, displayName.ifBlank { file.name })
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    return runCatching {
        startActivity(
            Intent.createChooser(intent, "分享${displayName.ifBlank { "附件" }}").apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        )
    }.isSuccess
}

private fun guessMimeType(fileName: String): String {
    val extension = fileName.substringAfterLast('.', "").lowercase()
    if (extension.isBlank()) return "application/octet-stream"
    if (extension == "pdf") return "application/pdf"
    if (extension == "ppt") return "application/vnd.ms-powerpoint"
    if (extension == "pptx") {
        return "application/vnd.openxmlformats-officedocument.presentationml.presentation"
    }
    return MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: "application/octet-stream"
}
