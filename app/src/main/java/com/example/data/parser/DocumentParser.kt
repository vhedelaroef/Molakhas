package com.example.data.parser

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import android.util.Xml
import com.example.data.model.DocumentChunk
import com.example.data.model.DocumentFormat
import com.example.data.model.ParsedDocument
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.cos.COSDictionary
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDDocumentOutline
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.xmlpull.v1.XmlPullParser
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.StringWriter
import java.net.URLDecoder
import java.util.UUID
import java.util.zip.ZipInputStream

class DocumentParser(private val context: Context) {

    @Volatile
    private var pdfBoxInitialized = false

    private fun ensurePdfBox() {
        if (!pdfBoxInitialized) {
            synchronized(this) {
                if (!pdfBoxInitialized) {
                    PDFBoxResourceLoader.init(context.applicationContext)
                    pdfBoxInitialized = true
                }
            }
        }
    }

    suspend fun parseUri(
        uri: Uri,
        maxChunkWords: Int,
        onProgress: (String) -> Unit = {}
    ): ParsedDocument = withContext(Dispatchers.IO) {
        val (fileName, fileSize) = queryFileMeta(uri)
        val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
        val ext = fileName.substringAfterLast('.', "").lowercase()
        val warnings = mutableListOf<String>()

        if (fileSize > MAX_SAFE_BYTES) {
            warnings.add(
                "حجم الملف كبير جداً (${formatBytes(fileSize)}). يُنصح بتقسيمه إلى أجزاء أصغر لتجنب نفاد ذاكرة الهاتف."
            )
        } else if (fileSize > LARGE_FILE_WARNING_BYTES) {
            warnings.add(
                "ملف كبير (${formatBytes(fileSize)}). سيُعالج عبر التلخيص المرحلي (Map-Reduce) لتجنب فشل الطلبات."
            )
        }

        val format = detectFormat(ext, mime)
        onProgress("جارٍ قراءة ملف ${format.labelAr}...")

        when (format) {
            DocumentFormat.PDF -> parsePdf(uri, fileName, fileSize, maxChunkWords, warnings, onProgress)
            DocumentFormat.EPUB -> parseEpub(uri, fileName, fileSize, maxChunkWords, warnings, onProgress)
            DocumentFormat.DOCX -> parseDocx(uri, fileName, fileSize, maxChunkWords, warnings, onProgress)
            DocumentFormat.MD, DocumentFormat.TXT -> parsePlainText(uri, fileName, fileSize, format, maxChunkWords, warnings)
            DocumentFormat.IMAGE -> ParsedDocument(
                id = UUID.randomUUID().toString(),
                title = fileName.substringBeforeLast('.').ifBlank { "صورة مستند" },
                fileName = fileName,
                format = DocumentFormat.IMAGE,
                fileSizeBytes = fileSize,
                totalPages = 1,
                scannedPageIndices = listOf(0),
                warnings = warnings + "هذه صورة بدون طبقة نصية. اضغط على «استخراج النص (OCR)» لقراءتها عبر موديل رؤية مجاني مثل Gemini API.",
                sourceUriString = uri.toString()
            )
            DocumentFormat.TEXT_INPUT, DocumentFormat.VIDEO, DocumentFormat.WEB -> parsePlainText(uri, fileName, fileSize, DocumentFormat.TXT, maxChunkWords, warnings)
        }
    }

    suspend fun createMultiImageDocument(uris: List<Uri>): ParsedDocument = withContext(Dispatchers.IO) {
        require(uris.isNotEmpty()) { "لم يتم تحديد أي صور." }
        val metas = uris.map { queryFileMeta(it) }
        val totalSize = metas.sumOf { it.second }
        val firstName = metas.first().first.substringBeforeLast('.').ifBlank { "صورة مستند" }
        val title = if (uris.size == 1) {
            firstName
        } else {
            "صور مستند (${uris.size} صفحات)"
        }
        val fileName = if (uris.size == 1) {
            metas.first().first
        } else {
            "${uris.size}_images.img"
        }
        val warningMsg = if (uris.size == 1) {
            "هذه صورة بدون طبقة نصية. اضغط على «استخراج النص (OCR)» لقراءتها عبر Gemini المدمج أو موديل رؤية."
        } else {
            "تم إضافة ${uris.size} صور بدون طبقة نصية. اضغط على «استخراج النص (OCR)» لقراءتها كلها بالترتيب في مستند واحد."
        }
        ParsedDocument(
            id = UUID.randomUUID().toString(),
            title = title,
            fileName = fileName,
            format = DocumentFormat.IMAGE,
            fileSizeBytes = totalSize,
            totalPages = uris.size,
            scannedPageIndices = uris.indices.toList(),
            warnings = listOf(warningMsg),
            sourceUriString = uris.first().toString(),
            sourceUriStrings = uris.map { it.toString() }
        )
    }

    fun parseDirectText(title: String, rawText: String, maxChunkWords: Int): ParsedDocument {
        val clean = TextChunker.normalizeText(rawText)
        val (chunks, hasHeadings) = TextChunker.splitTextIntoChunks(clean, maxChunkWords)
        val totalWords = chunks.sumOf { it.wordCount }
        val totalTokens = chunks.sumOf { it.estimatedTokens }
        return ParsedDocument(
            id = UUID.randomUUID().toString(),
            title = title.ifBlank { "نص مباشر" },
            fileName = "${title.ifBlank { "text" }}.txt",
            format = DocumentFormat.TEXT_INPUT,
            fileSizeBytes = clean.toByteArray(Charsets.UTF_8).size.toLong(),
            totalPages = 0,
            totalWords = totalWords,
            totalEstimatedTokens = totalTokens,
            chunks = chunks,
            hasTocFromFile = hasHeadings
        )
    }

    private fun parsePdf(
        uri: Uri,
        fileName: String,
        fileSize: Long,
        maxChunkWords: Int,
        warnings: MutableList<String>,
        onProgress: (String) -> Unit
    ): ParsedDocument {
        ensurePdfBox()
        val tempFile = copyUriToCache(uri, "mulakhis_tmp_${UUID.randomUUID()}.pdf")
        try {
            // Keep normal PDFs (<= 45 MB) purely in RAM to avoid slow flash-storage scratch seeks.
            val memSetting = if (fileSize in 1..(45L * 1024L * 1024L)) {
                MemoryUsageSetting.setupMainMemoryOnly()
            } else {
                MemoryUsageSetting.setupTempFileOnly()
            }
            PDDocument.load(tempFile, memSetting).use { doc ->
                if (doc.isEncrypted) {
                    warnings.add("ملف PDF محمي بكلمة مرور ولا يمكن استخراج نصه مباشرة. أزل الحماية ثم أعد رفعه.")
                    return ParsedDocument(
                        id = UUID.randomUUID().toString(),
                        title = fileName.substringBeforeLast('.').ifBlank { "ملف PDF" },
                        fileName = fileName,
                        format = DocumentFormat.PDF,
                        fileSizeBytes = fileSize,
                        totalPages = doc.numberOfPages,
                        warnings = warnings,
                        sourceUriString = uri.toString()
                    )
                }

                val totalPages = doc.numberOfPages
                val pageTexts = ArrayList<String>(totalPages)
                val scannedIndices = mutableListOf<Int>()
                var currentPageNumber = 0
                val pageBuffer = StringWriter(4096)

                fun checkScanned(text: String, zeroBasedIdx: Int) {
                    var nonSpace = 0
                    for (i in text.indices) {
                        if (!text[i].isWhitespace()) {
                            nonSpace++
                            if (nonSpace >= 25) return
                        }
                    }
                    scannedIndices.add(zeroBasedIdx)
                }

                // Disable O(N^2) overlapping-glyph deduplication & extra formatting (3x-10x faster on Arabic PDFs).
                val singlePassStripper = object : PDFTextStripper() {
                    init {
                        suppressDuplicateOverlappingText = false
                        addMoreFormatting = false
                        setShouldSeparateByBeads(false)
                    }

                    override fun startPage(page: PDPage?) {
                        super.startPage(page)
                        currentPageNumber++
                        pageBuffer.buffer.setLength(0)
                        output = pageBuffer
                        if (currentPageNumber == 1 || currentPageNumber % 20 == 0 || currentPageNumber == totalPages) {
                            onProgress("استخراج نص الصفحة $currentPageNumber من $totalPages...")
                        }
                    }

                    override fun endPage(page: PDPage?) {
                        super.endPage(page)
                        val text = TextChunker.normalizeText(pageBuffer.toString())
                        pageTexts.add(text)
                        checkScanned(text, (currentPageNumber - 1).coerceAtLeast(0))
                    }
                }
                singlePassStripper.startPage = 1
                singlePassStripper.endPage = totalPages
                runCatching {
                    singlePassStripper.writeText(doc, pageBuffer)
                }.onFailure { err ->
                    android.util.Log.w("DocumentParser", "Single-pass PDF extract stopped at page ${pageTexts.size + 1}/$totalPages: ${err.message}")
                    // Preserve pages already extracted and only resume from the failing page.
                    val resumeFrom = (pageTexts.size + 1).coerceAtLeast(1)
                    val fallbackStripper = PDFTextStripper().apply {
                        suppressDuplicateOverlappingText = false
                        addMoreFormatting = false
                        setShouldSeparateByBeads(false)
                    }
                    for (pageIdx in resumeFrom..totalPages) {
                        if (pageIdx == resumeFrom || pageIdx % 20 == 0 || pageIdx == totalPages) {
                            onProgress("استخراج نص الصفحة $pageIdx من $totalPages...")
                        }
                        fallbackStripper.startPage = pageIdx
                        fallbackStripper.endPage = pageIdx
                        val text = runCatching {
                            TextChunker.normalizeText(fallbackStripper.getText(doc))
                        }.getOrDefault("")
                        pageTexts.add(text)
                        checkScanned(text, pageIdx - 1)
                    }
                }

                onProgress("استخراج الفهرس وتقسيم الفصول...")
                val tocEntries = extractPdfOutline(doc, doc.documentCatalog?.documentOutline)
                val chunks = TextChunker.splitPagesIntoChunks(pageTexts, tocEntries, maxChunkWords)
                val totalWords = chunks.sumOf { it.wordCount }
                val totalTokens = chunks.sumOf { it.estimatedTokens }

                if (scannedIndices.isNotEmpty()) {
                    val ratio = ((scannedIndices.size * 100f) / totalPages.coerceAtLeast(1)).toInt()
                    if (ratio >= 80) {
                        warnings.add(
                            "تحذير تقني: هذا الملف مصور (بدون طبقة نصية) بنسبة $ratio% (${scannedIndices.size} من $totalPages صفحة). " +
                                "يمكنك تشغيل OCR عبر Gemini API (رؤية مجانية) أو تحويله مسبقاً إلى PDF قابل للبحث."
                        )
                    } else {
                        warnings.add(
                            "يوجد ${scannedIndices.size} صفحة مصورة/فارغة ($ratio%) قد لا تحتوي على نص قابل للنسخ. " +
                                "يمكنك محاولة استخراج نصها عبر زر OCR."
                        )
                    }
                }

                return ParsedDocument(
                    id = UUID.randomUUID().toString(),
                    title = doc.documentInformation?.title?.takeIf { it.isNotBlank() }
                        ?: fileName.substringBeforeLast('.').ifBlank { "كتاب PDF" },
                    fileName = fileName,
                    format = DocumentFormat.PDF,
                    fileSizeBytes = fileSize,
                    totalPages = totalPages,
                    totalWords = totalWords,
                    totalEstimatedTokens = totalTokens,
                    chunks = chunks,
                    pageTexts = pageTexts,
                    hasTocFromFile = tocEntries.size >= 2,
                    scannedPageIndices = scannedIndices,
                    warnings = warnings,
                    sourceUriString = uri.toString()
                )
            }
        } catch (e: OutOfMemoryError) {
            warnings.add(
                "تجاوز حجم الملف ذاكرة الجهاز المتاحة أثناء القراءة. يُنصح بتقسيم ملف PDF إلى أجزاء أصغر أو رفع فصول منفصلة."
            )
            return ParsedDocument(
                id = UUID.randomUUID().toString(),
                title = fileName.substringBeforeLast('.'),
                fileName = fileName,
                format = DocumentFormat.PDF,
                fileSizeBytes = fileSize,
                warnings = warnings,
                sourceUriString = uri.toString()
            )
        } catch (e: Exception) {
            warnings.add("تعذرت قراءة ملف PDF: ${e.localizedMessage ?: "صيغة غير مدعومة أو ملف تالف"}")
            return ParsedDocument(
                id = UUID.randomUUID().toString(),
                title = fileName.substringBeforeLast('.'),
                fileName = fileName,
                format = DocumentFormat.PDF,
                fileSizeBytes = fileSize,
                warnings = warnings,
                sourceUriString = uri.toString()
            )
        } finally {
            runCatching { tempFile.delete() }
        }
    }

    private fun extractPdfOutline(doc: PDDocument, outline: PDDocumentOutline?): List<Pair<Int, String>> {
        if (outline == null) return emptyList()
        val pageIndexByCos = HashMap<COSDictionary, Int>(doc.numberOfPages * 2)
        val pages = doc.pages
        for (i in 0 until pages.count) {
            pageIndexByCos[pages.get(i).cosObject] = i
        }
        val result = mutableListOf<Pair<Int, String>>()
        fun traverse(item: PDOutlineItem?) {
            var current = item
            var safety = 0
            while (current != null && safety++ < 2500) {
                val title = current.title?.trim().orEmpty()
                val destPage = runCatching { current.findDestinationPage(doc) }.getOrNull()
                if (destPage != null && title.isNotBlank()) {
                    val idx = pageIndexByCos[destPage.cosObject]
                    if (idx != null) {
                        result.add((idx + 1) to title)
                    }
                }
                if (current.hasChildren()) {
                    traverse(current.firstChild)
                }
                current = current.nextSibling
            }
        }
        traverse(outline.firstChild)
        return result
    }

    private fun parseEpub(
        uri: Uri,
        fileName: String,
        fileSize: Long,
        maxChunkWords: Int,
        warnings: MutableList<String>,
        onProgress: (String) -> Unit
    ): ParsedDocument {
        val entries = linkedMapOf<String, ByteArray>()
        var zipBudgetExceeded = false
        try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ZipInputStream(BufferedInputStream(stream, 64 * 1024)).use { zis ->
                    var entry = zis.nextEntry
                    var totalRead = 0L
                    var entryCount = 0
                    while (entry != null) {
                        if (++entryCount > MAX_ZIP_ENTRIES) {
                            zipBudgetExceeded = true
                            break
                        }
                        if (!entry.isDirectory) {
                            val normalizedName = normalizeZipEntryName(entry.name)
                            if (normalizedName != null && isTextLikeEpubEntry(normalizedName)) {
                                val remainingBudget = (MAX_EPUB_UNCOMPRESSED_BYTES - totalRead).coerceAtMost(MAX_ZIP_ENTRY_BYTES)
                                val bytes = if (remainingBudget > 0L) readZipEntryBounded(zis, remainingBudget) else null
                                if (bytes == null) {
                                    zipBudgetExceeded = true
                                    break
                                }
                                totalRead += bytes.size.toLong()
                                entries[normalizedName] = bytes
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            }
        } catch (e: Exception) {
            warnings.add("تعذر فك ضغط ملف EPUB: ${e.localizedMessage ?: "ملف غير صالح"}")
            return ParsedDocument(
                id = UUID.randomUUID().toString(),
                title = fileName.substringBeforeLast('.'),
                fileName = fileName,
                format = DocumentFormat.EPUB,
                fileSizeBytes = fileSize,
                warnings = warnings,
                sourceUriString = uri.toString()
            )
        }
        if (zipBudgetExceeded) {
            warnings.add("يتجاوز محتوى EPUB غير المضغوط الحد الأقصى الآمن المسموح به.")
        }

        val containerBytes = entries.entries.firstOrNull {
            it.key.equals("META-INF/container.xml", ignoreCase = true)
        }?.value
        val opfPath = containerBytes?.let { findOpfPath(it) }
            ?: entries.keys.firstOrNull { it.endsWith(".opf", ignoreCase = true) }

        val opfDir = opfPath?.substringBeforeLast('/', "")?.let { if (it.isEmpty()) "" else "$it/" }.orEmpty()
        var bookTitle = fileName.substringBeforeLast('.').ifBlank { "كتاب EPUB" }
        val manifest = mutableMapOf<String, String>()
        val spineIds = mutableListOf<String>()
        val tocTitles = mutableMapOf<String, String>() // normalized path -> title

        val opfBytes = opfPath?.let { entries[it] }
        if (opfBytes != null) {
            parseOpf(opfBytes, manifest, spineIds) { detectedTitle ->
                if (detectedTitle.isNotBlank()) bookTitle = detectedTitle
            }
            // Try NCX toc titles
            val ncxEntry = entries.entries.firstOrNull { it.key.endsWith(".ncx", ignoreCase = true) }
            if (ncxEntry != null) {
                parseNcxTitles(ncxEntry.value, ncxEntry.key.substringBeforeLast('/', ""), tocTitles)
            }
        }

        onProgress("استخراج فصول كتاب EPUB...")
        val orderedHtmlPaths = if (spineIds.isNotEmpty() && manifest.isNotEmpty()) {
            spineIds.mapNotNull { id ->
                val rawHref = manifest[id]?.substringBefore('#') ?: return@mapNotNull null
                val href = runCatching { URLDecoder.decode(rawHref, "UTF-8") }.getOrDefault(rawHref)
                val candidate = "$opfDir$href".replace(Regex("/+"), "/")
                entries.keys.firstOrNull { it.equals(candidate, true) }
                    ?: entries.keys.firstOrNull { it.endsWith("/$href", true) || it.equals(href, true) }
                    ?: entries.keys.firstOrNull { it.endsWith("/$rawHref", true) || it.equals(rawHref, true) }
            }.distinct()
        } else {
            entries.keys.filter {
                it.endsWith(".xhtml", true) || it.endsWith(".html", true) || it.endsWith(".htm", true)
            }.sorted()
        }

        val chunks = mutableListOf<DocumentChunk>()
        var chunkIdx = 1
        for (path in orderedHtmlPaths) {
            val rawHtml = entries[path]?.toString(Charsets.UTF_8).orEmpty()
            val text = stripHtmlToText(rawHtml)
            val wc = TextChunker.countWords(text)
            if (wc < 15) continue
            val fallbackTitle = extractHtmlTitle(rawHtml)
                ?: "فصل $chunkIdx"
            val chapterTitle = tocTitles[path]
                ?: tocTitles.entries.firstOrNull { path.endsWith(it.key, true) }?.value
                ?: fallbackTitle

            if (wc <= maxChunkWords) {
                chunks.add(
                    DocumentChunk(
                        index = chunkIdx++,
                        title = chapterTitle.take(90),
                        text = text,
                        wordCount = wc,
                        estimatedTokens = TextChunker.estimateTokens(text, wc)
                    )
                )
            } else {
                val parts = TextChunker.splitByWords(text, maxChunkWords)
                parts.forEachIndexed { idx, part ->
                    val pw = TextChunker.countWords(part)
                    chunks.add(
                        DocumentChunk(
                            index = chunkIdx++,
                            title = "${chapterTitle.take(75)} (جزء ${idx + 1}/${parts.size})",
                            text = part,
                            wordCount = pw,
                            estimatedTokens = TextChunker.estimateTokens(part, pw)
                        )
                    )
                }
            }
        }

        if (chunks.isEmpty()) {
            warnings.add("لم يُعثر على نص كافٍ داخل ملف EPUB (قد يكون كتاباً مصوراً أو محمياً بحقوق DRM).")
        }

        return ParsedDocument(
            id = UUID.randomUUID().toString(),
            title = bookTitle,
            fileName = fileName,
            format = DocumentFormat.EPUB,
            fileSizeBytes = fileSize,
            totalWords = chunks.sumOf { it.wordCount },
            totalEstimatedTokens = chunks.sumOf { it.estimatedTokens },
            chunks = chunks,
            hasTocFromFile = tocTitles.isNotEmpty() || chunks.size >= 2,
            warnings = warnings,
            sourceUriString = uri.toString()
        )
    }

    private fun parseDocx(
        uri: Uri,
        fileName: String,
        fileSize: Long,
        maxChunkWords: Int,
        warnings: MutableList<String>,
        onProgress: (String) -> Unit
    ): ParsedDocument {
        var documentXml: ByteArray? = null
        var docxOversized = false
        try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                ZipInputStream(BufferedInputStream(stream, 64 * 1024)).use { zis ->
                    var entry = zis.nextEntry
                    var entryCount = 0
                    while (entry != null) {
                        if (++entryCount > MAX_ZIP_ENTRIES) {
                            docxOversized = true
                            break
                        }
                        if (!entry.isDirectory) {
                            val safeName = normalizeZipEntryName(entry.name)
                            if (safeName != null && safeName.equals("word/document.xml", ignoreCase = true)) {
                                documentXml = readZipEntryBounded(zis, MAX_DOCX_XML_BYTES)
                                if (documentXml == null) {
                                    docxOversized = true
                                }
                                break
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
            }
        } catch (e: Exception) {
            warnings.add("تعذر فتح ملف DOCX: ${e.localizedMessage ?: "ملف غير صالح"}")
        }
        if (docxOversized) {
            warnings.add("ملف word/document.xml يتجاوز الحد الآمن للحجم أو عدد الملفات المضغوطة.")
        }

        val xmlBytes = documentXml
        if (xmlBytes == null) {
            warnings.add("لم يُعثر على محتوى word/document.xml داخل الملف. تأكد أنه بصيغة DOCX حديثة وليس DOC قديمة.")
            return ParsedDocument(
                id = UUID.randomUUID().toString(),
                title = fileName.substringBeforeLast('.'),
                fileName = fileName,
                format = DocumentFormat.DOCX,
                fileSizeBytes = fileSize,
                warnings = warnings,
                sourceUriString = uri.toString()
            )
        }

        onProgress("تحليل فقرات وعناوين ملف DOCX...")
        val extracted = extractDocxWithHeadings(xmlBytes)
        val (chunks, hasHeadings) = TextChunker.splitTextIntoChunks(extracted, maxChunkWords)

        if (chunks.isEmpty()) {
            warnings.add("الملف فارغ أو يحتوي على صور فقط بدون نص قابل للاستخراج.")
        }

        return ParsedDocument(
            id = UUID.randomUUID().toString(),
            title = fileName.substringBeforeLast('.').ifBlank { "مستند Word" },
            fileName = fileName,
            format = DocumentFormat.DOCX,
            fileSizeBytes = fileSize,
            totalWords = chunks.sumOf { it.wordCount },
            totalEstimatedTokens = chunks.sumOf { it.estimatedTokens },
            chunks = chunks,
            hasTocFromFile = hasHeadings,
            warnings = warnings,
            sourceUriString = uri.toString()
        )
    }

    private fun parsePlainText(
        uri: Uri,
        fileName: String,
        fileSize: Long,
        format: DocumentFormat,
        maxChunkWords: Int,
        warnings: MutableList<String>
    ): ParsedDocument {
        val raw = try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val (text, truncated) = readStreamSafely(BufferedInputStream(stream, 64 * 1024), MAX_TEXT_READ_BYTES)
                if (truncated) {
                    warnings.add("حجم الملف النصي تجاوز ${formatBytes(MAX_TEXT_READ_BYTES.toLong())} وتمت قراءة الجزء الأول منه حفاظاً على ذاكرة الهاتف.")
                }
                text
            }.orEmpty()
        } catch (e: Exception) {
            warnings.add("تعذرت قراءة الملف النصي: ${e.localizedMessage}")
            ""
        }

        val (chunks, hasHeadings) = TextChunker.splitTextIntoChunks(raw, maxChunkWords)
        if (chunks.isEmpty()) {
            warnings.add("الملف النصي فارغ أو غير قابل للقراءة.")
        }

        return ParsedDocument(
            id = UUID.randomUUID().toString(),
            title = fileName.substringBeforeLast('.').ifBlank { "مستند نصي" },
            fileName = fileName,
            format = format,
            fileSizeBytes = fileSize,
            totalWords = chunks.sumOf { it.wordCount },
            totalEstimatedTokens = chunks.sumOf { it.estimatedTokens },
            chunks = chunks,
            hasTocFromFile = hasHeadings,
            warnings = warnings,
            sourceUriString = uri.toString()
        )
    }

    /**
     * Thread-safe reusable PdfRenderer session that keeps the PDF open once across many pages
     * and serializes only the native render call (Android PdfRenderer is not thread-safe).
     * Each page Bitmap is immediately compressed to JPEG and recycled so at most 1 Bitmap lives in RAM.
     */
    class PdfRenderSession internal constructor(
        private val pfd: ParcelFileDescriptor,
        private val renderer: PdfRenderer
    ) : Closeable {
        private val renderMutex = Mutex()
        val pageCount: Int get() = renderer.pageCount

        suspend fun renderPageToJpeg(pageIndex: Int, maxDimPx: Int = 1150, jpegQuality: Int = 74): ByteArray? =
            withContext(Dispatchers.IO) {
                renderMutex.withLock {
                    if (pageIndex < 0 || pageIndex >= renderer.pageCount) return@withLock null
                    runCatching {
                        renderer.openPage(pageIndex).use { page ->
                            val scale = minOf(
                                maxDimPx.toFloat() / page.width.coerceAtLeast(1),
                                maxDimPx.toFloat() / page.height.coerceAtLeast(1),
                                1.8f
                            ).coerceAtLeast(0.5f)
                            val w = (page.width * scale).toInt().coerceAtLeast(100)
                            val h = (page.height * scale).toInt().coerceAtLeast(100)
                            val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                            try {
                                Canvas(bitmap).drawColor(Color.WHITE)
                                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                val out = ByteArrayOutputStream(96 * 1024)
                                bitmap.compress(Bitmap.CompressFormat.JPEG, jpegQuality, out)
                                out.toByteArray()
                            } finally {
                                bitmap.recycle()
                            }
                        }
                    }.getOrNull()
                }
            }

        override fun close() {
            runCatching { renderer.close() }
            runCatching { pfd.close() }
        }
    }

    suspend fun openPdfRenderSession(uri: Uri): PdfRenderSession? = withContext(Dispatchers.IO) {
        try {
            val pfd = context.contentResolver.openFileDescriptor(uri, "r") ?: return@withContext null
            val renderer = PdfRenderer(pfd)
            PdfRenderSession(pfd, renderer)
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Renders a single PDF page (0-based) to JPEG bytes for Vision OCR using Android's PdfRenderer.
     */
    suspend fun renderPdfPageToJpeg(uri: Uri, pageIndex: Int, maxDimPx: Int = 1150): ByteArray? =
        openPdfRenderSession(uri)?.use { session ->
            session.renderPageToJpeg(pageIndex, maxDimPx = maxDimPx, jpegQuality = 74)
        }

    suspend fun loadImageAsJpeg(uri: Uri, maxDimPx: Int = 1200): ByteArray? =
        withContext(Dispatchers.IO) {
            var bmp: Bitmap? = null
            var rotated: Bitmap? = null
            try {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                var sample = 1
                while (bounds.outWidth / sample > maxDimPx || bounds.outHeight / sample > maxDimPx) {
                    sample *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                bmp = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                } ?: return@withContext null

                val orientation = runCatching {
                    context.contentResolver.openInputStream(uri)?.use { stream ->
                        ExifInterface(stream).getAttributeInt(
                            ExifInterface.TAG_ORIENTATION,
                            ExifInterface.ORIENTATION_NORMAL
                        )
                    } ?: ExifInterface.ORIENTATION_NORMAL
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

                val matrix = Matrix().apply {
                    when (orientation) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
                        ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
                        ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
                        ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
                        ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
                    }
                }
                val finalBmp = if (!matrix.isIdentity) {
                    rotated = Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true)
                    rotated
                } else {
                    bmp
                }
                val out = ByteArrayOutputStream(96 * 1024)
                finalBmp.compress(Bitmap.CompressFormat.JPEG, 76, out)
                out.toByteArray()
            } catch (_: Exception) {
                null
            } finally {
                if (rotated != null && rotated !== bmp) {
                    runCatching { rotated?.recycle() }
                }
                runCatching { bmp?.recycle() }
            }
        }

    private fun extractDocxWithHeadings(xmlBytes: ByteArray): String {
        val sb = StringBuilder()
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(xmlBytes), "UTF-8")
        var event = parser.eventType
        var inParagraph = false
        var isHeading = false
        val paraText = StringBuilder()

        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    when (parser.name) {
                        "w:p", "p" -> {
                            inParagraph = true
                            isHeading = false
                            paraText.clear()
                        }
                        "w:pStyle", "pStyle" -> {
                            val styleVal = parser.getAttributeValue(null, "w:val")
                                ?: parser.getAttributeValue(null, "val")
                                ?: ""
                            if (styleVal.contains("Heading", true) ||
                                styleVal.contains("Title", true) ||
                                styleVal.contains("عنوان", true)
                            ) {
                                isHeading = true
                            }
                        }
                        "w:t", "t" -> {
                            if (inParagraph) {
                                paraText.append(parser.nextText())
                            }
                        }
                        "w:br", "br" -> if (inParagraph) paraText.append("\n")
                        "w:tab", "tab" -> if (inParagraph) paraText.append(" ")
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "w:p" || parser.name == "p") {
                        val line = paraText.toString().trim()
                        if (line.isNotEmpty()) {
                            if (isHeading && line.length <= 100) {
                                sb.append("## ").append(line).append("\n\n")
                            } else {
                                sb.append(line).append("\n\n")
                            }
                        }
                        inParagraph = false
                    }
                }
            }
            event = parser.next()
        }
        return sb.toString()
    }

    private fun findOpfPath(containerXml: ByteArray): String? = runCatching {
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(containerXml), "UTF-8")
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG && parser.name == "rootfile") {
                val path = parser.getAttributeValue(null, "full-path")
                if (!path.isNullOrBlank()) return@runCatching path
            }
            event = parser.next()
        }
        null
    }.getOrNull()

    private fun parseOpf(
        opfBytes: ByteArray,
        manifest: MutableMap<String, String>,
        spineIds: MutableList<String>,
        onTitle: (String) -> Unit
    ) = runCatching {
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(opfBytes), "UTF-8")
        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            if (event == XmlPullParser.START_TAG) {
                when (parser.name.lowercase()) {
                    "dc:title", "title" -> {
                        val t = parser.nextText().trim()
                        if (t.isNotBlank()) onTitle(t)
                    }
                    "item" -> {
                        val id = parser.getAttributeValue(null, "id")
                        val href = parser.getAttributeValue(null, "href")
                        if (!id.isNullOrBlank() && !href.isNullOrBlank()) {
                            manifest[id] = href
                        }
                    }
                    "itemref" -> {
                        val idref = parser.getAttributeValue(null, "idref")
                        if (!idref.isNullOrBlank()) spineIds.add(idref)
                    }
                }
            }
            event = parser.next()
        }
    }

    private fun parseNcxTitles(ncxBytes: ByteArray, baseDir: String, out: MutableMap<String, String>) = runCatching {
        val parser = Xml.newPullParser()
        parser.setInput(ByteArrayInputStream(ncxBytes), "UTF-8")
        var event = parser.eventType
        var currentLabel = ""
        var inLabel = false
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> when (parser.name.lowercase()) {
                    "navlabel" -> {
                        inLabel = true
                        currentLabel = ""
                    }
                    "text" -> if (inLabel) {
                        currentLabel = parser.nextText().trim()
                    }
                    "content" -> {
                        val src = parser.getAttributeValue(null, "src")?.substringBefore('#')
                        if (!src.isNullOrBlank() && currentLabel.isNotBlank()) {
                            val full = if (baseDir.isNotEmpty()) "$baseDir/$src" else src
                            out.putIfAbsent(full.replace(Regex("/+"), "/"), currentLabel)
                            out.putIfAbsent(src, currentLabel)
                        }
                    }
                }
                XmlPullParser.END_TAG -> if (parser.name.equals("navlabel", true)) inLabel = false
            }
            event = parser.next()
        }
    }

    private fun stripHtmlToText(html: String): String {
        val noScripts = HTML_SCRIPT_STYLE_REGEX.replace(html, " ")
        val withNewlines = HTML_BLOCK_TAG_REGEX.replace(noScripts, "\n")
        val noTags = HTML_TAG_REGEX.replace(withNewlines, " ")
        val decoded = noTags
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
        return TextChunker.normalizeText(decoded)
    }

    private fun extractHtmlTitle(html: String): String? {
        val hMatch = HTML_HEADING_REGEX.find(html)?.groupValues?.get(1)
        val clean = hMatch?.let { HTML_TAG_REGEX.replace(it, "") }?.trim()
        return clean?.takeIf { it.length in 2..90 }
    }

    private fun detectFormat(ext: String, mime: String): DocumentFormat = when {
        ext == "pdf" || mime == "application/pdf" -> DocumentFormat.PDF
        ext == "epub" || mime.contains("epub") -> DocumentFormat.EPUB
        ext == "docx" || mime.contains("wordprocessingml") -> DocumentFormat.DOCX
        ext == "md" || ext == "markdown" || mime == "text/markdown" -> DocumentFormat.MD
        mime.startsWith("image/") || ext in setOf("png", "jpg", "jpeg", "webp", "bmp") -> DocumentFormat.IMAGE
        else -> DocumentFormat.TXT
    }

    private fun queryFileMeta(uri: Uri): Pair<String, Long> {
        var name = "document"
        var size = 0L
        runCatching {
            context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) size = cursor.getLong(sizeIdx)
                }
            }
        }
        return name to size
    }

    private fun copyUriToCache(uri: Uri, targetName: String): File {
        val outFile = File(context.cacheDir, targetName)
        context.contentResolver.openInputStream(uri)?.use { input ->
            BufferedOutputStream(FileOutputStream(outFile), 64 * 1024).use { output ->
                input.copyTo(output, bufferSize = 64 * 1024)
            }
        } ?: error("تعذر الوصول إلى الملف المحدد.")
        return outFile
    }

    private fun readStreamSafely(input: InputStream, maxBytes: Int): Pair<String, Boolean> {
        val out = ByteArrayOutputStream()
        val buf = ByteArray(8192)
        var total = 0
        var truncated = false
        while (true) {
            val read = input.read(buf)
            if (read == -1) break
            val allowed = minOf(read, maxBytes - total)
            if (allowed > 0) {
                out.write(buf, 0, allowed)
                total += allowed
            }
            if (total >= maxBytes) {
                truncated = input.read() != -1
                break
            }
        }
        return out.toString(Charsets.UTF_8.name()) to truncated
    }

    companion object {
        private const val LARGE_FILE_WARNING_BYTES = 60L * 1024 * 1024
        private const val MAX_SAFE_BYTES = 250L * 1024 * 1024
        internal const val MAX_EPUB_UNCOMPRESSED_BYTES = 80L * 1024 * 1024
        internal const val MAX_ZIP_ENTRY_BYTES = 25L * 1024 * 1024
        internal const val MAX_DOCX_XML_BYTES = 35L * 1024 * 1024
        internal const val MAX_ZIP_ENTRIES = 10_000
        private const val MAX_TEXT_READ_BYTES = 20 * 1024 * 1024

        private val HTML_SCRIPT_STYLE_REGEX = Regex("(?is)<(script|style|head).*?>.*?</\\1>")
        private val HTML_BLOCK_TAG_REGEX = Regex("(?i)</?(p|div|br|h[1-6]|li|tr|blockquote)[^>]*>")
        private val HTML_TAG_REGEX = Regex("<[^>]+>")
        private val HTML_HEADING_REGEX = Regex("(?is)<h[1-3][^>]*>(.*?)</h[1-3]>")
        private val WINDOWS_DRIVE_REGEX = Regex("^[a-zA-Z]:.*")

        internal fun normalizeZipEntryName(rawName: String?): String? {
            if (rawName.isNullOrBlank() || rawName.indexOf('\u0000') >= 0) return null
            val normalized = rawName.replace('\\', '/').trimStart()
            if (normalized.startsWith("/") || WINDOWS_DRIVE_REGEX.matches(normalized)) return null
            val segments = normalized.split('/')
            if (segments.any { it == ".." || it == "." && normalized.contains("../") }) return null
            val cleanedSegments = segments.filter { it.isNotEmpty() && it != "." }
            if (cleanedSegments.isEmpty()) return null
            return cleanedSegments.joinToString("/")
        }

        internal fun isSafeZipEntryPath(rawName: String?): Boolean = normalizeZipEntryName(rawName) != null

        internal fun isTextLikeEpubEntry(name: String): Boolean =
            name.endsWith(".xml", true) ||
                name.endsWith(".opf", true) ||
                name.endsWith(".ncx", true) ||
                name.endsWith(".xhtml", true) ||
                name.endsWith(".html", true) ||
                name.endsWith(".htm", true)

        /**
         * Reads a ZIP entry stream up to [maxBytes], returning null immediately if the entry exceeds [maxBytes]
         * so oversized entries (ZIP bombs) cannot exhaust heap memory.
         */
        internal fun readZipEntryBounded(input: InputStream, maxBytes: Long): ByteArray? {
            if (maxBytes <= 0L) return null
            val cap = maxBytes.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
            val out = ByteArrayOutputStream()
            val buffer = ByteArray(16 * 1024)
            var total = 0L
            while (true) {
                val read = input.read(buffer)
                if (read == -1) break
                total += read.toLong()
                if (total > cap) return null
                out.write(buffer, 0, read)
            }
            return out.toByteArray()
        }

        fun formatBytes(bytes: Long): String {
            if (bytes <= 0) return "—"
            val kb = bytes / 1024.0
            if (kb < 1024) return "${kb.toInt()} KB"
            val mb = kb / 1024.0
            return String.format(java.util.Locale.US, "%.1f MB", mb)
        }
    }
}
