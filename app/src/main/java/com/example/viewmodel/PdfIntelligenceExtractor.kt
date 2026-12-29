package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.Log
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private const val TAG = "PdfIntelligence"
private const val MAX_EXTRACTED_CHARS = 36_000
private const val MAX_EMBEDDED_PAGES = 40
private const val MAX_OCR_PAGES = 10
private const val MIN_EMBEDDED_TEXT_CHARS = 40

data class PdfExtractionResult(
    val text: String,
    val pageCount: Int,
    val usedOcr: Boolean
)

object PdfIntelligenceExtractor {

    @Volatile
    private var pdfBoxInitialized = false

    fun extractEmbeddedTextOnly(
        context: Context?,
        bytes: ByteArray,
        fileName: String
    ): PdfExtractionResult {
        if (bytes.isEmpty()) return PdfExtractionResult("", 0, usedOcr = false)
        ensurePdfBoxInitialized(context)
        return runCatching {
            PDDocument.load(bytes.inputStream()).use { doc ->
                val totalPages = doc.numberOfPages.coerceAtLeast(0)
                val pagesToRead = minOf(totalPages, MAX_EMBEDDED_PAGES)
                val stripper = PDFTextStripper()
                val out = StringBuilder()
                for (page in 1..pagesToRead) {
                    if (out.length >= MAX_EXTRACTED_CHARS) break
                    stripper.startPage = page
                    stripper.endPage = page
                    val raw = runCatching { stripper.getText(doc) }.getOrDefault("")
                    val cleaned = normalizePdfText(raw)
                    if (cleaned.isNotBlank()) {
                        if (totalPages > 1) {
                            out.append("--- Page ").append(page).append(" ---\n")
                        }
                        out.appendLine(cleaned)
                    }
                }
                if (totalPages > pagesToRead && out.length < MAX_EXTRACTED_CHARS) {
                    out.append("\n[... ").append(totalPages - pagesToRead).append(" additional pages indexed on demand]")
                }
                PdfExtractionResult(
                    text = out.toString().trim().take(MAX_EXTRACTED_CHARS),
                    pageCount = totalPages,
                    usedOcr = false
                )
            }
        }.onFailure { err ->
            Log.w(TAG, "PDFBox extraction failed for $fileName: ${err.message}")
        }.getOrDefault(PdfExtractionResult("", 0, usedOcr = false))
    }

    suspend fun extractTextWithOcrFallback(
        context: Context?,
        bytes: ByteArray,
        fileName: String
    ): PdfExtractionResult = withContext(Dispatchers.IO) {
        val embedded = extractEmbeddedTextOnly(context, bytes, fileName)
        val nonWsCount = embedded.text.count { !it.isWhitespace() }
        if (nonWsCount >= MIN_EMBEDDED_TEXT_CHARS || context == null) {
            return@withContext embedded
        }

        // Scanned or image-only PDF: render pages with PdfRenderer and run ML Kit OCR.
        val ocrResult = runCatching {
            extractWithMlKitOcr(context, bytes, fileName)
        }.onFailure { err ->
            if (err is CancellationException) throw err
            Log.w(TAG, "OCR fallback skipped/failed for $fileName: ${err.message}")
        }.getOrNull()

        if (ocrResult != null && ocrResult.text.isNotBlank()) {
            val merged = buildString {
                if (embedded.text.isNotBlank()) {
                    appendLine(embedded.text)
                    appendLine()
                }
                append(ocrResult.text)
            }.trim().take(MAX_EXTRACTED_CHARS)
            PdfExtractionResult(
                text = merged,
                pageCount = maxOf(embedded.pageCount, ocrResult.pageCount),
                usedOcr = true
            )
        } else {
            embedded
        }
    }

    private suspend fun extractWithMlKitOcr(
        context: Context,
        bytes: ByteArray,
        fileName: String
    ): PdfExtractionResult {
        val cacheDir = File(context.cacheDir, "pdf_ocr").apply { mkdirs() }
        val tempFile = File.createTempFile("scan_", ".pdf", cacheDir)
        val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        try {
            tempFile.writeBytes(bytes)
            val pfd = ParcelFileDescriptor.open(tempFile, ParcelFileDescriptor.MODE_READ_ONLY)
            pfd.use { descriptor ->
                val renderer = PdfRenderer(descriptor)
                renderer.use { pdfRenderer ->
                    val totalPages = pdfRenderer.pageCount
                    val pagesToOcr = minOf(totalPages, MAX_OCR_PAGES)
                    val out = StringBuilder()
                    for (index in 0 until pagesToOcr) {
                        if (out.length >= MAX_EXTRACTED_CHARS) break
                        pdfRenderer.openPage(index).use { page ->
                            val (width, height) = computeRenderSize(page.width, page.height)
                            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                            try {
                                Canvas(bitmap).drawColor(Color.WHITE)
                                page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                                val pageText = recognizeBitmapText(recognizer, bitmap).trim()
                                if (pageText.isNotBlank()) {
                                    if (totalPages > 1) {
                                        out.append("--- Page ").append(index + 1).append(" (OCR) ---\n")
                                    }
                                    out.appendLine(pageText)
                                }
                            } finally {
                                bitmap.recycle()
                            }
                        }
                    }
                    return PdfExtractionResult(
                        text = out.toString().trim().take(MAX_EXTRACTED_CHARS),
                        pageCount = totalPages,
                        usedOcr = out.isNotBlank()
                    )
                }
            }
        } finally {
            runCatching { recognizer.close() }
            runCatching { tempFile.delete() }
        }
    }

    private suspend fun recognizeBitmapText(
        recognizer: com.google.mlkit.vision.text.TextRecognizer,
        bitmap: Bitmap
    ): String {
        val image = InputImage.fromBitmap(bitmap, 0)
        return suspendCancellableCoroutine { cont ->
            recognizer.process(image)
                .addOnSuccessListener { result ->
                    if (cont.isActive) cont.resume(result.text.orEmpty())
                }
                .addOnFailureListener { error ->
                    if (cont.isActive) cont.resumeWithException(error)
                }
        }
    }

    internal fun computeRenderSize(pageWidth: Int, pageHeight: Int, maxDim: Int = 1600): Pair<Int, Int> {
        val safeW = pageWidth.coerceAtLeast(1)
        val safeH = pageHeight.coerceAtLeast(1)
        val targetScale = 2.0f
        val scaledW = (safeW * targetScale).toInt()
        val scaledH = (safeH * targetScale).toInt()
        val largest = maxOf(scaledW, scaledH)
        return if (largest <= maxDim) {
            scaledW to scaledH
        } else {
            val ratio = maxDim.toFloat() / largest.toFloat()
            maxOf(1, (scaledW * ratio).toInt()) to maxOf(1, (scaledH * ratio).toInt())
        }
    }

    private fun normalizePdfText(raw: String): String =
        raw.replace("\r\n", "\n")
            .replace(Regex("[ \\t]+"), " ")
            .replace(Regex("\\n{3,}"), "\n\n")
            .trim()

    private fun ensurePdfBoxInitialized(context: Context?) {
        if (pdfBoxInitialized || context == null) return
        synchronized(this) {
            if (!pdfBoxInitialized) {
                runCatching {
                    PDFBoxResourceLoader.init(context.applicationContext)
                    pdfBoxInitialized = true
                }
            }
        }
    }
}
