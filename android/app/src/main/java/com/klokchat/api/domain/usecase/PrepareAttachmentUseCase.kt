package com.klokchat.api.domain.usecase

import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import com.klokchat.api.domain.model.AttachmentItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Inspects picked files before upload so users see file size, PDF page count,
 * and rough token impact prior to spending API quota.
 */
class PrepareAttachmentUseCase(private val context: Context) {

    suspend fun inspect(uri: Uri): AttachmentItem = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val mimeType = resolver.getType(uri) ?: "application/octet-stream"
        var displayName = "attachment"
        var sizeBytes = 0L

        resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                if (nameIdx >= 0) displayName = c.getString(nameIdx) ?: displayName
                if (sizeIdx >= 0) sizeBytes = c.getLong(sizeIdx)
            }
        }

        val pageCount = if (mimeType == "application/pdf") {
            runCatching {
                resolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    PdfRenderer(pfd).use { renderer -> renderer.pageCount }
                }
            }.getOrNull()
        } else null

        val estimatedTokens = when {
            pageCount != null -> pageCount * 258
            mimeType.startsWith("image/") -> 258
            mimeType.startsWith("text/") -> (sizeBytes / 4L).toInt().coerceAtLeast(1)
            else -> (sizeBytes / 256L).toInt().coerceAtLeast(100)
        }

        AttachmentItem(
            uriString = uri.toString(),
            displayName = displayName,
            mimeType = mimeType,
            sizeBytes = sizeBytes,
            pageCount = pageCount,
            estimatedTokens = estimatedTokens
        )
    }
}
