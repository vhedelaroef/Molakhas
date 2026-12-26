package com.example.data.export

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.StaticLayout
import android.text.TextDirectionHeuristics
import android.text.TextPaint
import android.text.style.ForegroundColorSpan
import android.text.style.RelativeSizeSpan
import android.text.style.StyleSpan
import com.example.data.model.ActiveSummaryResult
import java.io.OutputStream

object SummaryExporter {

    private const val PDF_PAGE_WIDTH = 595 // A4 width in pt
    private const val PDF_PAGE_HEIGHT = 842 // A4 height in pt
    private const val PDF_MARGIN = 40
    private const val PDF_CONTENT_WIDTH = PDF_PAGE_WIDTH - PDF_MARGIN * 2

    private const val PNG_WIDTH = 1080
    private const val PNG_PADDING = 56
    private const val PNG_CONTENT_WIDTH = PNG_WIDTH - PNG_PADDING * 2
    private const val PNG_MAX_HEIGHT = 4800

    fun exportPdf(
        outputStream: OutputStream,
        result: ActiveSummaryResult,
        isRtl: Boolean
    ) {
        val pdf = PdfDocument()
        try {
            val alignment = if (isRtl) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL
            val direction = if (isRtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR

            val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#111827")
                textSize = 18f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            }
            val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#4B5563")
                textSize = 9.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#1F2937")
                textSize = 11f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#D97706")
            }
            val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#E5E7EB")
                strokeWidth = 1f
            }
            val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#6B7280")
                textSize = 8.5f
            }

            val titleLayout = buildStaticLayout(result.documentTitle, titlePaint, PDF_CONTENT_WIDTH, alignment, direction)
            val metaText = buildMetaLine(result)
            val metaLayout = buildStaticLayout(metaText, metaPaint, PDF_CONTENT_WIDTH, alignment, direction)
            val bodySpanned = markdownToSpanned(result.markdownContent, headingColor = Color.parseColor("#0F172A"))
            val bodyLayout = buildStaticLayout(bodySpanned, bodyPaint, PDF_CONTENT_WIDTH, alignment, direction, lineMult = 1.32f)

            val firstPageBodyTop = PDF_MARGIN + titleLayout.height + 8 + metaLayout.height + 22
            val subsequentBodyTop = PDF_MARGIN + 10
            val bodyBottomLimit = PDF_PAGE_HEIGHT - PDF_MARGIN - 22

            // Paginate line-by-line so text never splits mid-glyph
            val pageRanges = mutableListOf<Pair<Int, Int>>()
            var startLine = 0
            var pageIdx = 0
            while (startLine < bodyLayout.lineCount) {
                val topY = if (pageIdx == 0) firstPageBodyTop else subsequentBodyTop
                val availableHeight = (bodyBottomLimit - topY).coerceAtLeast(80)
                val startOffsetY = bodyLayout.getLineTop(startLine)
                var endLine = startLine
                while (endLine < bodyLayout.lineCount) {
                    val lineBottom = bodyLayout.getLineBottom(endLine) - startOffsetY
                    if (lineBottom > availableHeight && endLine > startLine) break
                    endLine++
                }
                pageRanges.add(startLine to endLine)
                startLine = endLine
                pageIdx++
            }
            if (pageRanges.isEmpty()) pageRanges.add(0 to 0)

            val totalPages = pageRanges.size
            pageRanges.forEachIndexed { idx, (firstLine, endLineExclusive) ->
                val info = PdfDocument.PageInfo.Builder(PDF_PAGE_WIDTH, PDF_PAGE_HEIGHT, idx + 1).create()
                val page = pdf.startPage(info)
                val canvas = page.canvas
                canvas.drawColor(Color.WHITE)

                // Top amber accent strip
                canvas.drawRect(0f, 0f, PDF_PAGE_WIDTH.toFloat(), 6f, accentPaint)

                val bodyTop = if (idx == 0) {
                    var y = PDF_MARGIN.toFloat()
                    canvas.save()
                    canvas.translate(PDF_MARGIN.toFloat(), y)
                    titleLayout.draw(canvas)
                    canvas.restore()
                    y += titleLayout.height + 6f

                    canvas.save()
                    canvas.translate(PDF_MARGIN.toFloat(), y)
                    metaLayout.draw(canvas)
                    canvas.restore()
                    y += metaLayout.height + 10f

                    canvas.drawLine(PDF_MARGIN.toFloat(), y, (PDF_PAGE_WIDTH - PDF_MARGIN).toFloat(), y, dividerPaint)
                    y + 12f
                } else {
                    subsequentBodyTop.toFloat()
                }

                if (endLineExclusive > firstLine) {
                    val startOffsetY = bodyLayout.getLineTop(firstLine)
                    val sliceHeight = bodyLayout.getLineBottom(endLineExclusive - 1) - startOffsetY
                    canvas.save()
                    canvas.clipRect(
                        PDF_MARGIN.toFloat(),
                        bodyTop,
                        (PDF_PAGE_WIDTH - PDF_MARGIN).toFloat(),
                        (bodyTop + sliceHeight + 4f).coerceAtMost(PDF_PAGE_HEIGHT.toFloat())
                    )
                    canvas.translate(PDF_MARGIN.toFloat(), bodyTop - startOffsetY)
                    bodyLayout.draw(canvas)
                    canvas.restore()
                }

                // Footer
                val footerY = (PDF_PAGE_HEIGHT - 20).toFloat()
                canvas.drawLine(
                    PDF_MARGIN.toFloat(),
                    footerY - 12f,
                    (PDF_PAGE_WIDTH - PDF_MARGIN).toFloat(),
                    footerY - 12f,
                    dividerPaint
                )
                canvas.drawText("Artificial Summarizer", PDF_MARGIN.toFloat(), footerY, footerPaint)
                val pageNumText = "${idx + 1} / $totalPages"
                val pageNumW = footerPaint.measureText(pageNumText)
                canvas.drawText(pageNumText, PDF_PAGE_WIDTH - PDF_MARGIN - pageNumW, footerY, footerPaint)

                pdf.finishPage(page)
            }

            pdf.writeTo(outputStream)
        } finally {
            pdf.close()
        }
    }

    fun exportPng(
        outputStream: OutputStream,
        result: ActiveSummaryResult,
        isRtl: Boolean
    ) {
        val alignment = if (isRtl) Layout.Alignment.ALIGN_OPPOSITE else Layout.Alignment.ALIGN_NORMAL
        val direction = if (isRtl) TextDirectionHeuristics.RTL else TextDirectionHeuristics.LTR

        val brandPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F5A623")
            textSize = 26f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F0F6FC")
            textSize = 40f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2DD4BF")
            textSize = 24f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E6EDF3")
            textSize = 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#8B949E")
            textSize = 22f
        }

        val titleLayout = buildStaticLayout(result.documentTitle, titlePaint, PNG_CONTENT_WIDTH - 48, alignment, direction, 1.18f)
        val metaLayout = buildStaticLayout(buildMetaLine(result), metaPaint, PNG_CONTENT_WIDTH - 48, alignment, direction, 1.2f)
        val bodySpanned = markdownToSpanned(result.markdownContent, headingColor = Color.parseColor("#F5A623"))
        val bodyLayout = buildStaticLayout(bodySpanned, bodyPaint, PNG_CONTENT_WIDTH - 48, alignment, direction, 1.38f)

        val headerHeight = 52 + titleLayout.height + 16 + metaLayout.height + 28
        val cardTop = PNG_PADDING + headerHeight + 28
        val rawTotalHeight = cardTop + bodyLayout.height + 48 + 90
        val truncated = rawTotalHeight > PNG_MAX_HEIGHT
        val bitmapHeight = rawTotalHeight.coerceIn(720, PNG_MAX_HEIGHT)

        val bitmap = Bitmap.createBitmap(PNG_WIDTH, bitmapHeight, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            // Obsidian dark background matching the app theme
            canvas.drawColor(Color.parseColor("#0D1117"))

            val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#F5A623")
            }
            canvas.drawRect(0f, 0f, PNG_WIDTH.toFloat(), 12f, accentPaint)

            val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#161E29")
            }
            val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#2B3648")
                style = Paint.Style.STROKE
                strokeWidth = 2.5f
            }

            // Header Card
            val headerRect = RectF(
                PNG_PADDING.toFloat(),
                PNG_PADDING.toFloat(),
                (PNG_WIDTH - PNG_PADDING).toFloat(),
                (PNG_PADDING + headerHeight).toFloat()
            )
            canvas.drawRoundRect(headerRect, 28f, 28f, cardPaint)
            canvas.drawRoundRect(headerRect, 28f, 28f, borderPaint)

            var hy = PNG_PADDING + 34f
            canvas.drawText("Artificial Summarizer", PNG_PADDING + 24f, hy + 18f, brandPaint)
            hy += 44f
            canvas.save()
            canvas.translate(PNG_PADDING + 24f, hy)
            titleLayout.draw(canvas)
            canvas.restore()
            hy += titleLayout.height + 14f
            canvas.save()
            canvas.translate(PNG_PADDING + 24f, hy)
            metaLayout.draw(canvas)
            canvas.restore()

            // Body Card
            val bodyCardBottom = (bitmapHeight - 76).toFloat()
            val bodyRect = RectF(
                PNG_PADDING.toFloat(),
                cardTop.toFloat(),
                (PNG_WIDTH - PNG_PADDING).toFloat(),
                bodyCardBottom
            )
            canvas.drawRoundRect(bodyRect, 28f, 28f, cardPaint)
            canvas.drawRoundRect(bodyRect, 28f, 28f, borderPaint)

            canvas.save()
            canvas.clipRect(
                PNG_PADDING + 24f,
                cardTop + 24f,
                PNG_WIDTH - PNG_PADDING - 24f,
                bodyCardBottom - 24f
            )
            canvas.translate(PNG_PADDING + 24f, cardTop + 24f)
            bodyLayout.draw(canvas)
            canvas.restore()

            // Footer
            val footerNote = if (truncated) {
                "Artificial Summarizer • Long summary clipped — export PDF for all pages"
            } else {
                "Generated with Artificial Summarizer"
            }
            val fw = footerPaint.measureText(footerNote)
            canvas.drawText(footerNote, (PNG_WIDTH - fw) / 2f, bitmapHeight - 30f, footerPaint)

            bitmap.compress(Bitmap.CompressFormat.PNG, 95, outputStream)
        } finally {
            bitmap.recycle()
        }
    }

    private fun buildMetaLine(result: ActiveSummaryResult): String {
        val parts = mutableListOf<String>()
        if (result.formatLabel.isNotBlank()) parts.add(result.formatLabel)
        if (result.scopeLabel.isNotBlank()) parts.add(result.scopeLabel)
        parts.add(result.style.titleAr)
        if (result.targetSizeLabel.isNotBlank()) parts.add(result.targetSizeLabel)
        return parts.joinToString(" • ")
    }

    private fun markdownToSpanned(markdown: String, headingColor: Int): CharSequence {
        val builder = SpannableStringBuilder()
        val lines = markdown.replace("\r\n", "\n").split("\n")
        val filteredLines = lines.filterNot { it.trim().startsWith("```") }
        filteredLines.forEachIndexed { idx, rawLine ->
            val line = rawLine.trimEnd()
            val trimmed = line.trim()
            val start = builder.length

            when {
                trimmed.startsWith("### ") -> {
                    builder.append(stripInlineMarkdown(trimmed.removePrefix("### ")))
                    builder.setSpan(StyleSpan(Typeface.BOLD), start, builder.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    builder.setSpan(RelativeSizeSpan(1.08f), start, builder.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    builder.setSpan(ForegroundColorSpan(headingColor), start, builder.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                trimmed.startsWith("## ") -> {
                    builder.append(stripInlineMarkdown(trimmed.removePrefix("## ")))
                    builder.setSpan(StyleSpan(Typeface.BOLD), start, builder.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    builder.setSpan(RelativeSizeSpan(1.18f), start, builder.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    builder.setSpan(ForegroundColorSpan(headingColor), start, builder.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                trimmed.startsWith("# ") -> {
                    builder.append(stripInlineMarkdown(trimmed.removePrefix("# ")))
                    builder.setSpan(StyleSpan(Typeface.BOLD), start, builder.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    builder.setSpan(RelativeSizeSpan(1.26f), start, builder.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    builder.setSpan(ForegroundColorSpan(headingColor), start, builder.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
                trimmed.startsWith("- ") || trimmed.startsWith("* ") -> {
                    builder.append("• ")
                    appendInlineMarkdown(builder, trimmed.drop(2))
                }
                else -> {
                    appendInlineMarkdown(builder, line)
                }
            }
            if (idx < filteredLines.lastIndex) builder.append("\n")
        }
        return builder
    }

    private fun stripInlineMarkdown(text: String): String =
        text.replace(MARKDOWN_LINK_REGEX, "$1")
            .replace("**", "")
            .replace("__", "")
            .replace(Regex("(?<!\\*)\\*([^*\\n]+)\\*(?!\\*)"), "$1")
            .replace("`", "")

    private fun appendInlineMarkdown(builder: SpannableStringBuilder, text: String) {
        val clean = text.replace(MARKDOWN_LINK_REGEX, "$1").replace("`", "")
        var i = 0
        while (i < clean.length) {
            if (clean.startsWith("**", i)) {
                val close = clean.indexOf("**", i + 2)
                if (close > i + 2) {
                    val bStart = builder.length
                    builder.append(clean.substring(i + 2, close))
                    builder.setSpan(StyleSpan(Typeface.BOLD), bStart, builder.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    i = close + 2
                    continue
                }
            }
            if (clean[i] == '*' && !clean.startsWith("**", i)) {
                val close = clean.indexOf('*', i + 1)
                if (close > i + 1) {
                    val iStart = builder.length
                    builder.append(clean.substring(i + 1, close))
                    builder.setSpan(StyleSpan(Typeface.ITALIC), iStart, builder.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                    i = close + 1
                    continue
                }
            }
            builder.append(clean[i])
            i++
        }
    }

    private val MARKDOWN_LINK_REGEX = Regex("\\[([^\\]]+)]\\([^)]+\\)")

    private fun buildStaticLayout(
        text: CharSequence,
        paint: TextPaint,
        width: Int,
        alignment: Layout.Alignment,
        direction: android.text.TextDirectionHeuristic,
        lineMult: Float = 1.2f
    ): StaticLayout {
        return StaticLayout.Builder
            .obtain(text, 0, text.length, paint, width.coerceAtLeast(1))
            .setAlignment(alignment)
            .setTextDirection(direction)
            .setLineSpacing(0f, lineMult)
            .setIncludePad(true)
            .build()
    }
}
