package com.klokchat.api.core.export

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class ParsedCodeBlock(
    val language: String,
    val fileName: String?,
    val code: String
)

object ProjectZipExporter {

    private val fencedBlockRegex = Regex("""```([a-zA-Z0-9_+\-.]*)\s*\n([\s\S]*?)```""")
    private val fileHeaderRegex = Regex("""^(?://|#|<!--)\s*(?:file|filename):\s*([\w./\-]+)""")

    fun extractCodeBlocks(markdown: String): List<ParsedCodeBlock> =
        fencedBlockRegex.findAll(markdown).mapIndexed { index, match ->
            val lang = match.groupValues[1].ifBlank { "txt" }
            val body = match.groupValues[2].trimEnd()
            val firstLine = body.lineSequence().firstOrNull().orEmpty().trim()
            val detectedFile = fileHeaderRegex.find(firstLine)?.groupValues?.getOrNull(1)
            ParsedCodeBlock(
                language = lang,
                fileName = detectedFile ?: "snippet_${index + 1}.${extensionFor(lang)}",
                code = body
            )
        }.toList()

    suspend fun writeZipToUri(context: Context, destination: Uri, blocks: List<ParsedCodeBlock>): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                context.contentResolver.openOutputStream(destination)?.use { out ->
                    ZipOutputStream(out).use { zip ->
                        val usedNames = mutableSetOf<String>()
                        blocks.forEachIndexed { idx, block ->
                            val baseName = block.fileName ?: "file_${idx + 1}.txt"
                            val safeName = if (usedNames.add(baseName)) baseName else "${idx}_$baseName"
                            zip.putNextEntry(ZipEntry(safeName))
                            zip.write(block.code.toByteArray(Charsets.UTF_8))
                            zip.closeEntry()
                        }
                    }
                } ?: return@runCatching false
                true
            }.getOrDefault(false)
        }

    private fun extensionFor(lang: String): String = when (lang.lowercase()) {
        "kotlin", "kt" -> "kt"
        "python", "py" -> "py"
        "javascript", "js" -> "js"
        "typescript", "ts" -> "ts"
        "html" -> "html"
        "css" -> "css"
        "java" -> "java"
        "sql" -> "sql"
        "json" -> "json"
        "xml" -> "xml"
        else -> "txt"
    }
}
