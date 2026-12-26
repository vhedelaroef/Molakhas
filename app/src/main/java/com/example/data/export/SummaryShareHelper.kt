package com.example.data.export

import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.model.ActiveSummaryResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

object SummaryShareHelper {

    fun buildPlainText(result: ActiveSummaryResult, styleTitle: String): String {
        val sizeSuffix = if (result.targetSizeLabel.isNotBlank()) " • ${result.targetSizeLabel}" else ""
        val cleanBody = result.markdownContent
            .replace(Regex("^#{1,4}\\s+", RegexOption.MULTILINE), "")
            .replace(Regex("\\*\\*([^*]+)\\*\\*"), "$1")
            .replace(Regex("`([^`]+)`"), "$1")
            .replace(Regex("^>\\s*", RegexOption.MULTILINE), "")
            .trim()
        return buildString {
            appendLine(result.documentTitle)
            appendLine("$styleTitle • ${result.scopeLabel}$sizeSuffix")
            appendLine("────────────────")
            appendLine()
            append(cleanBody)
        }
    }

    fun buildMarkdownText(result: ActiveSummaryResult, styleTitle: String): String {
        val sizeSuffix = if (result.targetSizeLabel.isNotBlank()) " | ${result.targetSizeLabel}" else ""
        return "# ${result.documentTitle}\n> ${result.scopeLabel} | $styleTitle$sizeSuffix\n\n${result.markdownContent.trim()}"
    }

    fun shareText(
        context: Context,
        title: String,
        text: String,
        chooserTitle: String
    ): Boolean = runCatching {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            if (context !is android.app.Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(chooser)
    }.isSuccess

    suspend fun sharePdf(
        context: Context,
        result: ActiveSummaryResult,
        isRtl: Boolean,
        chooserTitle: String
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "shared_summaries").apply { mkdirs() }
            val safeName = sanitizeFileName(result.documentTitle)
            val file = File(dir, "${safeName}_summary.pdf")
            FileOutputStream(file).use { out ->
                SummaryExporter.exportPdf(out, result, isRtl)
            }
            launchFileShare(context, file, "application/pdf", result.documentTitle, chooserTitle)
        }.isSuccess
    }

    suspend fun sharePng(
        context: Context,
        result: ActiveSummaryResult,
        isRtl: Boolean,
        chooserTitle: String
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "shared_summaries").apply { mkdirs() }
            val safeName = sanitizeFileName(result.documentTitle)
            val file = File(dir, "${safeName}_summary.png")
            FileOutputStream(file).use { out ->
                SummaryExporter.exportPng(out, result, isRtl)
            }
            launchFileShare(context, file, "image/png", result.documentTitle, chooserTitle)
        }.isSuccess
    }

    private fun launchFileShare(
        context: Context,
        file: File,
        mimeType: String,
        title: String,
        chooserTitle: String
    ) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_SUBJECT, title)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, chooserTitle).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            if (context !is android.app.Activity) {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        }
        context.startActivity(chooser)
    }

    private fun sanitizeFileName(raw: String): String =
        raw.replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_").trim('_').take(40).ifBlank { "mulakhis" }
}
