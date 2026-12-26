package com.example.data.export

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.data.model.LoadedTranscript
import com.example.data.model.TranscriptExportFormat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedWriter
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Builds / writes / shares full-book transcripts in multiple formats:
 * TXT, Markdown, HTML, DOCX (real Office Open XML zip) and PDF (paginated
 * chunk-by-chunk, so even huge books never build one giant layout in memory).
 */
object TranscriptExporter {

    private const val PDF_PAGE_WIDTH = 595
    private const val PDF_PAGE_HEIGHT = 842
    private const val PDF_MARGIN = 40
    private const val PDF_CONTENT_WIDTH = PDF_PAGE_WIDTH - PDF_MARGIN * 2

    // ------------------------------------------------------------- direction

    /** True when the sampled text is predominantly Arabic/Hebrew script. */
    fun detectRtl(text: String): Boolean {
        val sample = text.take(6000)
        var rtl = 0
        var latin = 0
        for (ch in sample) {
            when (ch.code) {
                in 0x0600..0x06FF, in 0x0750..0x077F, in 0x08A0..0x08FF, in 0x0590..0x05FF -> rtl++
                in 'a'.code..'z'.code, in 'A'.code..'Z'.code -> latin++
            }
        }
        return rtl > 0 && rtl >= latin
    }

    fun isRtlFor(loaded: LoadedTranscript): Boolean {
        val probe = buildString {
            append(loaded.meta.title)
            append('\n')
            loaded.chunks.firstOrNull()?.let { append(it.text) }
        }
        return detectRtl(probe)
    }

    // ------------------------------------------------------------ plain text

    fun buildPlainText(loaded: LoadedTranscript): String = buildString {
        appendLine(loaded.meta.title)
        if (loaded.meta.sourceLabel.isNotBlank()) appendLine(loaded.meta.sourceLabel)
        if (loaded.chunks.size > 1) appendLine("────────────────")
        loaded.chunks.forEach { chunk ->
            appendLine()
            if (loaded.chunks.size > 1 && chunk.title.isNotBlank()) {
                appendLine(chunk.title)
                appendLine()
            }
            append(chunk.text.trim())
            appendLine()
        }
    }.trim()

    fun buildMarkdown(loaded: LoadedTranscript): String = buildString {
        append("# ").appendLine(loaded.meta.title)
        if (loaded.meta.sourceLabel.isNotBlank()) {
            append("> ").appendLine(loaded.meta.sourceLabel)
        }
        loaded.chunks.forEach { chunk ->
            appendLine()
            if (chunk.title.isNotBlank()) {
                append("## ").appendLine(chunk.title)
                appendLine()
            }
            appendLine(chunk.text.trim())
        }
    }.trim()

    fun buildHtml(loaded: LoadedTranscript): String {
        val rtl = isRtlFor(loaded)
        val dir = if (rtl) "rtl" else "ltr"
        val lang = if (rtl) "ar" else "en"
        return buildString {
            append("<!DOCTYPE html>\n<html lang=\"").append(lang).append("\" dir=\"").append(dir).append("\">\n<head>\n")
            append("<meta charset=\"utf-8\">\n")
            append("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n")
            append("<title>").append(escapeHtml(loaded.meta.title)).append("</title>\n")
            append(
                "<style>body{font-family:Georgia,'Noto Naskh Arabic',serif;max-width:760px;margin:24px auto;padding:0 18px;line-height:1.9;color:#1f2937}" +
                    "h1{font-size:1.6em;text-align:center}h2{font-size:1.25em;margin-top:1.6em;color:#92400e}" +
                    "p{margin:0 0 1em;text-align:justify}blockquote{color:#6b7280}</style>\n"
            )
            append("</head>\n<body>\n")
            append("<h1>").append(escapeHtml(loaded.meta.title)).append("</h1>\n")
            if (loaded.meta.sourceLabel.isNotBlank()) {
                append("<blockquote>").append(escapeHtml(loaded.meta.sourceLabel)).append("</blockquote>\n")
            }
            loaded.chunks.forEach { chunk ->
                if (chunk.title.isNotBlank()) {
                    append("<h2>").append(escapeHtml(chunk.title)).append("</h2>\n")
                }
                append(paragraphsToHtml(chunk.text))
            }
            append("</body>\n</html>")
        }
    }

    private fun paragraphsToHtml(text: String): String {
        val out = StringBuilder()
        for (raw in text.replace("\r\n", "\n").split(Regex("\n\\s*\n"))) {
            val para = raw.trim()
            if (para.isEmpty()) continue
            out.append("<p>").append(escapeHtml(para).replace("\n", "<br>")).append("</p>\n")
        }
        return out.toString()
    }

    fun escapeHtml(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")

    fun escapeXml(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    // ---------------------------------------------------------------- write

    fun writeTo(output: OutputStream, loaded: LoadedTranscript, format: TranscriptExportFormat) {
        when (format) {
            TranscriptExportFormat.TXT -> writePlain(output, loaded)
            TranscriptExportFormat.MARKDOWN -> writeMarkdown(output, loaded)
            TranscriptExportFormat.HTML -> writeHtml(output, loaded)
            TranscriptExportFormat.DOCX -> exportDocx(output, loaded)
            TranscriptExportFormat.PDF -> exportPdf(output, loaded)
        }
    }

    private fun writePlain(output: OutputStream, loaded: LoadedTranscript) {
        BufferedWriter(OutputStreamWriter(output, Charsets.UTF_8)).use { w ->
            w.write(loaded.meta.title)
            w.newLine()
            if (loaded.meta.sourceLabel.isNotBlank()) {
                w.write(loaded.meta.sourceLabel)
                w.newLine()
            }
            val multi = loaded.chunks.size > 1
            if (multi) {
                w.write("────────────────")
                w.newLine()
            }
            for (chunk in loaded.chunks) {
                w.newLine()
                if (multi && chunk.title.isNotBlank()) {
                    w.write(chunk.title)
                    w.newLine()
                    w.newLine()
                }
                w.write(chunk.text.trim())
                w.newLine()
            }
        }
    }

    private fun writeMarkdown(output: OutputStream, loaded: LoadedTranscript) {
        BufferedWriter(OutputStreamWriter(output, Charsets.UTF_8)).use { w ->
            w.write("# ${loaded.meta.title}")
            w.newLine()
            if (loaded.meta.sourceLabel.isNotBlank()) {
                w.write("> ${loaded.meta.sourceLabel}")
                w.newLine()
            }
            for (chunk in loaded.chunks) {
                w.newLine()
                if (chunk.title.isNotBlank()) {
                    w.write("## ${chunk.title}")
                    w.newLine()
                    w.newLine()
                }
                w.write(chunk.text.trim())
                w.newLine()
            }
        }
    }

    private fun writeHtml(output: OutputStream, loaded: LoadedTranscript) {
        OutputStreamWriter(output, Charsets.UTF_8).use { it.write(buildHtml(loaded)) }
    }

    // ----------------------------------------------------------------- DOCX

    fun exportDocx(output: OutputStream, loaded: LoadedTranscript) {
        val rtl = isRtlFor(loaded)
        val zip = ZipOutputStream(output)
        try {
            zip.putNextEntry(ZipEntry("[Content_Types].xml"))
            zip.write(
                (
                    "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                        "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
                        "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
                        "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
                        "<Override PartName=\"/word/document.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml\"/>" +
                        "<Override PartName=\"/word/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.wordprocessingml.styles+xml\"/>" +
                        "</Types>"
                    ).toByteArray(Charsets.UTF_8)
            )
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("_rels/.rels"))
            zip.write(
                (
                    "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
                        "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
                        "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"word/document.xml\"/>" +
                        "</Relationships>"
                    ).toByteArray(Charsets.UTF_8)
            )
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("word/styles.xml"))
            zip.write(buildDocxStyles().toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            zip.putNextEntry(ZipEntry("word/document.xml"))
            zip.write(buildDocxDocument(loaded, rtl).toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        } finally {
            zip.finish()
            zip.flush()
        }
    }

    private fun docxParagraph(text: String, style: String?, rtl: Boolean, justify: Boolean): String {
        val pPr = buildString {
            append("<w:pPr>")
            if (style != null) append("<w:pStyle w:val=\"").append(style).append("\"/>")
            if (rtl) append("<w:bidi/>")
            append("<w:jc w:val=\"").append(if (justify) "both" else if (rtl) "right" else "left").append("\"/>")
            append("</w:pPr>")
        }
        // Preserve line breaks inside the paragraph as soft breaks.
        val runs = text.split("\n").joinToString("") { line ->
            "<w:r><w:t xml:space=\"preserve\">${escapeXml(line)}</w:t></w:r><w:r><w:br/></w:r>"
        }
        return "<w:p>$pPr$runs</w:p>"
    }

    private fun buildDocxDocument(loaded: LoadedTranscript, rtl: Boolean): String = buildString {
        append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        append("<w:document xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\"><w:body>")
        append(docxParagraph(loaded.meta.title, "Heading1", rtl, justify = false))
        if (loaded.meta.sourceLabel.isNotBlank()) {
            append(docxParagraph(loaded.meta.sourceLabel, "Normal", rtl, justify = false))
        }
        loaded.chunks.forEach { chunk ->
            if (chunk.title.isNotBlank()) {
                append(docxParagraph(chunk.title, "Heading2", rtl, justify = false))
            }
            for (rawPara in chunk.text.replace("\r\n", "\n").split(Regex("\n\\s*\n"))) {
                val para = rawPara.trim()
                if (para.isNotEmpty()) append(docxParagraph(para, "Normal", rtl, justify = true))
            }
        }
        append(
            "<w:sectPr><w:pgSz w:w=\"11906\" w:h=\"16838\"/>" +
                "<w:pgMar w:top=\"1134\" w:right=\"1134\" w:bottom=\"1134\" w:left=\"1134\"/>" +
                "</w:sectPr>"
        )
        append("</w:body></w:document>")
    }

    private fun buildDocxStyles(): String =
        ("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<w:styles xmlns:w=\"http://schemas.openxmlformats.org/wordprocessingml/2006/main\">" +
            "<w:docDefaults><w:rPrDefault><w:rPr><w:rFonts w:ascii=\"Calibri\" w:hAnsi=\"Calibri\" w:cs=\"Arial\"/>" +
            "<w:sz w:val=\"24\"/><w:szCs w:val=\"24\"/></w:rPr></w:rPrDefault></w:docDefaults>" +
            "<w:style w:type=\"paragraph\" w:default=\"1\" w:styleId=\"Normal\"><w:name w:val=\"Normal\"/>" +
            "<w:pPr><w:spacing w:after=\"160\" w:line=\"480\" w:lineRule=\"auto\"/></w:pPr></w:style>" +
            "<w:style w:type=\"paragraph\" w:styleId=\"Heading1\"><w:name w:val=\"heading 1\"/><w:basedOn w:val=\"Normal\"/>" +
            "<w:pPr><w:spacing w:before=\"320\" w:after=\"200\"/></w:pPr>" +
            "<w:rPr><w:b/><w:sz w:val=\"40\"/><w:szCs w:val=\"40\"/><w:color w:val=\"92400E\"/></w:rPr></w:style>" +
            "<w:style w:type=\"paragraph\" w:styleId=\"Heading2\"><w:name w:val=\"heading 2\"/><w:basedOn w:val=\"Normal\"/>" +
            "<w:pPr><w:spacing w:before=\"280\" w:after=\"140\"/></w:pPr>" +
            "<w:rPr><w:b/><w:sz w:val=\"30\"/><w:szCs w:val=\"30\"/><w:color w:val=\"1F2937\"/></w:rPr></w:style>" +
            "</w:styles>")

    // ------------------------------------------------------------------ PDF

    fun exportPdf(output: OutputStream, loaded: LoadedTranscript) {
        val rtl = isRtlFor(loaded)
        val pdf = PdfDocument()
        try {
            val writer = PdfFlowWriter(pdf, rtl)
            writer.drawBlock(loaded.meta.title, writer.titlePaint, afterGap = 6f)
            if (loaded.meta.sourceLabel.isNotBlank()) {
                writer.drawBlock(loaded.meta.sourceLabel, writer.metaPaint, afterGap = 14f)
            }
            writer.drawRule()
            for (chunk in loaded.chunks) {
                if (chunk.title.isNotBlank() && loaded.chunks.size > 1) {
                    writer.drawBlock(chunk.title, writer.headingPaint, afterGap = 8f)
                }
                for (rawPara in chunk.text.replace("\r\n", "\n").split(Regex("\n\\s*\n"))) {
                    val para = rawPara.trim()
                    if (para.isNotEmpty()) writer.drawBlock(para, writer.bodyPaint, afterGap = 8f)
                }
            }
            writer.finishLastPage()
            pdf.writeTo(output)
        } finally {
            pdf.close()
        }
    }

    /** Streams blocks across pages so a whole book never becomes one giant layout. */
    private class PdfFlowWriter(
        private val pdf: PdfDocument,
        private val rtl: Boolean
    ) {
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#111827")
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#4B5563")
            textSize = 9.5f
        }
        val headingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#92400E")
            textSize = 13f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1F2937")
            textSize = 11f
        }

        private val alignment =
            if (rtl) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL
        private val direction =
            if (rtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR
        private val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#D97706")
        }
        private val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E5E7EB")
            strokeWidth = 1f
        }
        private val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#6B7280")
            textSize = 8.5f
        }

        private var page: PdfDocument.Page? = null
        private var pageNumber = 0
        private var y = PDF_MARGIN.toFloat()
        private val bottomLimit = (PDF_PAGE_HEIGHT - PDF_MARGIN - 22).toFloat()
        private val topY = (PDF_MARGIN + 10).toFloat()

        private fun startPageIfNeeded() {
            if (page != null) return
            pageNumber++
            val info = PdfDocument.PageInfo.Builder(PDF_PAGE_WIDTH, PDF_PAGE_HEIGHT, pageNumber).create()
            val started = pdf.startPage(info)
            page = started
            started.canvas.drawColor(Color.WHITE)
            started.canvas.drawRect(0f, 0f, PDF_PAGE_WIDTH.toFloat(), 6f, accentPaint)
            y = topY
        }

        private fun finishCurrentPage() {
            val current = page ?: return
            val canvas = current.canvas
            val footerY = (PDF_PAGE_HEIGHT - 20).toFloat()
            canvas.drawLine(PDF_MARGIN.toFloat(), footerY - 12f, (PDF_PAGE_WIDTH - PDF_MARGIN).toFloat(), footerY - 12f, dividerPaint)
            canvas.drawText("Artificial Summarizer", PDF_MARGIN.toFloat(), footerY, footerPaint)
            val numText = "$pageNumber"
            val tw = footerPaint.measureText(numText)
            canvas.drawText(numText, PDF_PAGE_WIDTH - PDF_MARGIN - tw, footerY, footerPaint)
            pdf.finishPage(current)
            page = null
        }

        fun finishLastPage() {
            if (page != null) finishCurrentPage()
            else if (pageNumber == 0) {
                // Empty transcript: still produce one valid blank page.
                startPageIfNeeded()
                finishCurrentPage()
            }
        }

        fun drawRule() {
            startPageIfNeeded()
            if (y + 16f > bottomLimit) {
                finishCurrentPage()
                startPageIfNeeded()
            }
            val canvas = page!!.canvas
            canvas.drawLine(PDF_MARGIN.toFloat(), y, (PDF_PAGE_WIDTH - PDF_MARGIN).toFloat(), y, dividerPaint)
            y += 14f
        }

        fun drawBlock(text: String, paint: TextPaint, afterGap: Float = 0f) {
            if (text.isBlank()) return
            val layout = StaticLayout.Builder
                .obtain(text, 0, text.length, paint, PDF_CONTENT_WIDTH)
                .setAlignment(alignment)
                .setTextDirection(direction)
                .setLineSpacing(0f, 1.32f)
                .setIncludePad(true)
                .build()

            var line = 0
            while (line < layout.lineCount) {
                startPageIfNeeded()
                val available = bottomLimit - y
                val nextLineHeight = (layout.getLineBottom(line) - layout.getLineTop(line)).toFloat()
                if (available < nextLineHeight) {
                    finishCurrentPage()
                    continue
                }
                val startOffsetY = layout.getLineTop(line)
                var endLine = line
                while (endLine < layout.lineCount) {
                    val lineBottom = layout.getLineBottom(endLine) - startOffsetY
                    if (lineBottom > available && endLine > line) break
                    endLine++
                }
                val sliceHeight = layout.getLineBottom(endLine - 1) - startOffsetY
                val canvas = page!!.canvas
                canvas.save()
                canvas.clipRect(
                    PDF_MARGIN.toFloat(),
                    y,
                    (PDF_PAGE_WIDTH - PDF_MARGIN).toFloat(),
                    (y + sliceHeight + 4f).coerceAtMost(PDF_PAGE_HEIGHT.toFloat())
                )
                canvas.translate(PDF_MARGIN.toFloat(), y - startOffsetY)
                layout.draw(canvas)
                canvas.restore()
                y += sliceHeight
                line = endLine
                if (line < layout.lineCount) {
                    finishCurrentPage()
                }
            }
            y += afterGap
        }
    }

    // ---------------------------------------------------------------- share

    suspend fun shareFile(
        context: Context,
        loaded: LoadedTranscript,
        format: TranscriptExportFormat,
        chooserTitle: String
    ): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(context.cacheDir, "shared_summaries").apply { mkdirs() }
            val safeName = sanitizeFileName(loaded.meta.title)
            val file = File(dir, "${safeName}_transcript.${format.extension}")
            FileOutputStream(file).use { out -> writeTo(out, loaded, format) }
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = format.mimeType
                putExtra(Intent.EXTRA_SUBJECT, loaded.meta.title)
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, chooserTitle).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                if (context !is android.app.Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }.isSuccess
    }

    fun sanitizeFileName(raw: String): String =
        raw.replace(Regex("[\\\\/:*?\"<>|\\s]+"), "_").trim('_').take(40).ifBlank { "transcript" }
}
