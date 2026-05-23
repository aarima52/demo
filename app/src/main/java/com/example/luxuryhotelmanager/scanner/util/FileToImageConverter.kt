package com.example.luxuryhotelmanager.scanner.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.apache.poi.xwpf.usermodel.XWPFDocument
import java.io.InputStream

/**
 * Converts various document/image file types into a List<Bitmap>
 * so they can be fed into the OCR pipeline.
 *
 * Supported formats:
 *   Images  : JPG, JPEG, PNG, WEBP, BMP, GIF
 *   PDF     : Any PDF (rendered via Android PdfRenderer — no extra library needed)
 *   Text    : TXT, text/plain (rendered as bitmap so OCR still works uniformly)
 *   Word    : DOCX (text extracted via Apache POI, rendered to bitmap)
 *
 * Returns at most [maxPages] pages/frames (default = 3 to keep memory low).
 */
object FileToImageConverter {

    private const val MAX_PAGES = 3
    private const val PDF_RENDER_DPI = 200  // Balance quality vs. memory

    /** Result of a file conversion */
    data class ConversionResult(
        val pages: List<Bitmap>,
        val pageCount: Int,           // total pages in file (may be > pages.size)
        val fileType: DetectedType,
        val error: String? = null
    )

    enum class DetectedType {
        IMAGE, PDF, DOCX, TXT, UNSUPPORTED
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Main entry point
    // ─────────────────────────────────────────────────────────────────────────
    suspend fun convert(context: Context, uri: Uri, maxPages: Int = MAX_PAGES): ConversionResult =
        withContext(Dispatchers.IO) {
            try {
                val mimeType = context.contentResolver.getType(uri) ?: guessMime(uri)
                when {
                    isImage(mimeType)  -> convertImage(context, uri)
                    isPdf(mimeType)    -> convertPdf(context, uri, maxPages)
                    isDocx(mimeType)   -> convertDocx(context, uri)
                    isTxt(mimeType)    -> convertText(context, uri)
                    else               -> ConversionResult(
                        emptyList(), 0, DetectedType.UNSUPPORTED,
                        "Unsupported file type: $mimeType"
                    )
                }
            } catch (e: Exception) {
                ConversionResult(emptyList(), 0, DetectedType.UNSUPPORTED, e.message)
            }
        }

    // ─────────────────────────────────────────────────────────────────────────
    // Image files (JPEG, PNG, WEBP, BMP …)
    // ─────────────────────────────────────────────────────────────────────────
    private fun convertImage(context: Context, uri: Uri): ConversionResult {
        val bitmap = try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, _, _ ->
                    decoder.isMutableRequired = true
                }
            } else {
                @Suppress("DEPRECATION")
                MediaStore.Images.Media.getBitmap(context.contentResolver, uri)
            }
        } catch (e: Exception) {
            return ConversionResult(emptyList(), 0, DetectedType.IMAGE, e.message)
        }
        return ConversionResult(listOf(bitmap), 1, DetectedType.IMAGE)
    }

    // ─────────────────────────────────────────────────────────────────────────
    // PDF — Android's built-in PdfRenderer (API 21+, no extra library)
    // ─────────────────────────────────────────────────────────────────────────
    private fun convertPdf(context: Context, uri: Uri, maxPages: Int): ConversionResult {
        var pfd: ParcelFileDescriptor? = null
        var renderer: PdfRenderer? = null
        return try {
            pfd = context.contentResolver.openFileDescriptor(uri, "r")
                ?: return ConversionResult(emptyList(), 0, DetectedType.PDF, "Cannot open PDF")
            renderer = PdfRenderer(pfd)
            val totalPages = renderer.pageCount
            val pages = mutableListOf<Bitmap>()

            // Render up to maxPages pages
            for (i in 0 until minOf(totalPages, maxPages)) {
                val page = renderer.openPage(i)
                // Scale to ~A4 at chosen DPI
                val scale = PDF_RENDER_DPI / 72.0f
                val width  = (page.width  * scale).toInt().coerceAtLeast(800)
                val height = (page.height * scale).toInt().coerceAtLeast(1000)
                val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                // Fill white background (PDF transparent bg → white)
                val canvas = Canvas(bmp)
                canvas.drawColor(Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                page.close()
                pages.add(bmp)
            }

            ConversionResult(pages, totalPages, DetectedType.PDF)
        } catch (e: Exception) {
            ConversionResult(emptyList(), 0, DetectedType.PDF, "PDF error: ${e.message}")
        } finally {
            try { renderer?.close() } catch (_: Exception) {}
            try { pfd?.close() } catch (_: Exception) {}
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // DOCX — extract text with Apache POI, render to Bitmap
    // ─────────────────────────────────────────────────────────────────────────
    private fun convertDocx(context: Context, uri: Uri): ConversionResult {
        var stream: InputStream? = null
        return try {
            stream = context.contentResolver.openInputStream(uri)
                ?: return ConversionResult(emptyList(), 0, DetectedType.DOCX, "Cannot open DOCX")
            val doc = XWPFDocument(stream)
            val sb = StringBuilder()
            for (para in doc.paragraphs) {
                val text = para.text.trim()
                if (text.isNotBlank()) sb.appendLine(text)
            }
            // Also extract table cells
            for (table in doc.tables) {
                for (row in table.rows) {
                    val cells = row.tableCells.joinToString(" | ") { it.text.trim() }
                    if (cells.isNotBlank()) sb.appendLine(cells)
                }
            }
            doc.close()
            val bitmap = textToBitmap(sb.toString().ifBlank { "(empty document)" })
            ConversionResult(listOf(bitmap), 1, DetectedType.DOCX)
        } catch (e: Exception) {
            ConversionResult(emptyList(), 0, DetectedType.DOCX, "DOCX error: ${e.message}")
        } finally {
            try { stream?.close() } catch (_: Exception) {}
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Plain text — render to Bitmap so it flows through same OCR pipeline
    // ─────────────────────────────────────────────────────────────────────────
    private fun convertText(context: Context, uri: Uri): ConversionResult {
        var stream: InputStream? = null
        return try {
            stream = context.contentResolver.openInputStream(uri)
                ?: return ConversionResult(emptyList(), 0, DetectedType.TXT, "Cannot open text file")
            val text = stream.bufferedReader(Charsets.UTF_8).readText()
            val bitmap = textToBitmap(text.ifBlank { "(empty file)" })
            ConversionResult(listOf(bitmap), 1, DetectedType.TXT)
        } catch (e: Exception) {
            ConversionResult(emptyList(), 0, DetectedType.TXT, "Text error: ${e.message}")
        } finally {
            try { stream?.close() } catch (_: Exception) {}
        }
    }

    // ─────────────────────────────────────────────────────────────────────────
    // Render text string → Bitmap (for TXT and DOCX)
    // ─────────────────────────────────────────────────────────────────────────
    private fun textToBitmap(text: String): Bitmap {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 28f
            isAntiAlias = true
        }
        val lineHeight = paint.fontSpacing.toInt() + 4
        val lines = wrapText(text, paint, 1100)  // wrap to 1100px width
        val bitmapWidth  = 1200
        val bitmapHeight = (lines.size * lineHeight + 80).coerceAtLeast(400)
        val bitmap = Bitmap.createBitmap(bitmapWidth, bitmapHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        var y = 50f
        for (line in lines) {
            canvas.drawText(line, 40f, y, paint)
            y += lineHeight
        }
        return bitmap
    }

    /** Wrap text into lines that fit within [maxWidth] pixels */
    private fun wrapText(text: String, paint: Paint, maxWidth: Int): List<String> {
        val result = mutableListOf<String>()
        for (paragraph in text.lines()) {
            val words = paragraph.split(" ")
            var currentLine = StringBuilder()
            for (word in words) {
                val test = if (currentLine.isEmpty()) word else "${currentLine} $word"
                if (paint.measureText(test) <= maxWidth) {
                    currentLine = StringBuilder(test)
                } else {
                    if (currentLine.isNotEmpty()) result.add(currentLine.toString())
                    currentLine = StringBuilder(word)
                }
            }
            if (currentLine.isNotEmpty()) result.add(currentLine.toString())
        }
        return result.take(120)  // Cap at 120 lines to avoid huge bitmaps
    }

    // ─────────────────────────────────────────────────────────────────────────
    // MIME type helpers
    // ─────────────────────────────────────────────────────────────────────────
    private fun isImage(mime: String?) = mime != null && (
        mime.startsWith("image/") ||
        mime == "image/jpeg" || mime == "image/png" ||
        mime == "image/webp" || mime == "image/bmp" ||
        mime == "image/gif"
    )

    private fun isPdf(mime: String?) = mime != null && (
        mime == "application/pdf" ||
        mime == "application/x-pdf"
    )

    private fun isDocx(mime: String?) = mime != null && (
        mime == "application/vnd.openxmlformats-officedocument.wordprocessingml.document" ||
        mime == "application/msword"
    )

    private fun isTxt(mime: String?) = mime != null && (
        mime == "text/plain" ||
        mime == "text/txt"
    )

    private fun guessMime(uri: Uri): String {
        val path = uri.lastPathSegment?.lowercase() ?: return "application/octet-stream"
        return when {
            path.endsWith(".pdf")  -> "application/pdf"
            path.endsWith(".docx") -> "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
            path.endsWith(".doc")  -> "application/msword"
            path.endsWith(".txt")  -> "text/plain"
            path.endsWith(".jpg") || path.endsWith(".jpeg") -> "image/jpeg"
            path.endsWith(".png")  -> "image/png"
            path.endsWith(".webp") -> "image/webp"
            path.endsWith(".bmp")  -> "image/bmp"
            else -> "application/octet-stream"
        }
    }
}
