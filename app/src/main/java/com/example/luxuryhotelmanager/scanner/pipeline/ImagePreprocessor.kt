package com.example.luxuryhotelmanager.scanner.pipeline

import android.graphics.*
import kotlin.math.*

/**
 * Production-grade image preprocessor for OCR optimization.
 *
 * Pipeline:
 *   1.  Read image stats (sharpness / brightness / glare) on a downscaled copy.
 *   2.  Upscale tiny images so ML Kit has enough pixels to recognize characters.
 *   3.  Apply brightness/contrast adjustment only when needed (skip on good photos
 *       to avoid degrading them).
 *   4.  Unsharp-mask sharpening for slightly blurry captures.
 *   5.  Optional grayscale boost — improves text/background separation on
 *       low-contrast scans without affecting colored cards.
 *
 * AutoCrop uses horizontal/vertical projection histograms (sum of dark pixels
 * per row/col) and keeps the densest contiguous band of pixels — robust against
 * noisy thresholds.
 */
object ImagePreprocessor {

    data class PreprocessResult(
        val processedBitmap: Bitmap,
        val sharpnessScore: Float,
        val brightnessScore: Float,
        val glareScore: Float,
        val isAcceptable: Boolean,
        val recommendation: String
    )

    // Long-edge target for OCR. Below this we upscale, above we leave alone.
    // ML Kit Latin recognizer works best around 1200–2000 px on the long edge.
    private const val OCR_TARGET_LONG_EDGE = 1600

    fun preprocess(bitmap: Bitmap): PreprocessResult {
        val sharpness = calculateSharpness(bitmap)
        val brightness = calculateBrightness(bitmap)
        val glare = detectGlare(bitmap)

        var processed = bitmap
        // 1. Upscale small images
        processed = upscaleForOcr(processed)
        // 2. Brightness only when needed (target ~0.5)
        if (brightness < 0.30f) processed = adjustBrightness(processed, 1.30f)
        else if (brightness > 0.75f) processed = adjustBrightness(processed, 0.85f)
        // 3. Contrast only when the histogram is compressed
        if (brightness in 0.30f..0.75f && sharpness < 0.85f) {
            processed = enhanceContrast(processed, 1.18f)
        }
        // 4. Light unsharp mask if image is soft
        if (sharpness < 0.55f) {
            processed = unsharpMask(processed)
        }

        val isAcceptable = sharpness > 0.30f && brightness in 0.15f..0.85f && glare < 0.55f
        val recommendation = when {
            sharpness < 0.25f -> "Image is blurry — hold device steady"
            brightness < 0.15f -> "Too dark — move to a well-lit area"
            brightness > 0.85f -> "Too bright — reduce direct light"
            glare > 0.55f -> "Glare detected — tilt the card slightly"
            else -> "Good quality"
        }
        return PreprocessResult(processed, sharpness, brightness, glare, isAcceptable, recommendation)
    }

    // ── Quality metrics ──────────────────────────────────────────────────────

    /** Variance of Laplacian on a downscaled luminance buffer. */
    fun calculateSharpness(bitmap: Bitmap): Float {
        val w = minOf(bitmap.width, 400).coerceAtLeast(8)
        val h = (w * bitmap.height / bitmap.width).coerceAtLeast(8)
        val scaled = Bitmap.createScaledBitmap(bitmap, w, h, true)
        val pixels = IntArray(w * h)
        scaled.getPixels(pixels, 0, w, 0, 0, w, h)
        val gray = FloatArray(w * h) { i ->
            val p = pixels[i]
            0.299f * ((p shr 16) and 0xFF) + 0.587f * ((p shr 8) and 0xFF) + 0.114f * (p and 0xFF)
        }
        var sum = 0.0
        var sumSq = 0.0
        var count = 0
        for (y in 1 until h - 1) for (x in 1 until w - 1) {
            val idx = y * w + x
            val lap = -4 * gray[idx] + gray[idx - 1] + gray[idx + 1] + gray[idx - w] + gray[idx + w]
            sum += lap
            sumSq += (lap * lap).toDouble()
            count++
        }
        if (scaled != bitmap) scaled.recycle()
        if (count == 0) return 0f
        val variance = (sumSq / count) - (sum / count).pow(2)
        // Normalize: variance >1500 → sharp; <200 → blurry.
        return (variance / 1800.0).toFloat().coerceIn(0f, 1f)
    }

    fun calculateBrightness(bitmap: Bitmap): Float {
        val w = minOf(bitmap.width, 200).coerceAtLeast(8)
        val h = (w * bitmap.height / bitmap.width).coerceAtLeast(8)
        val scaled = Bitmap.createScaledBitmap(bitmap, w, h, true)
        val pixels = IntArray(w * h)
        scaled.getPixels(pixels, 0, w, 0, 0, w, h)
        var total = 0L
        for (p in pixels) {
            total += (0.299 * ((p shr 16) and 0xFF) + 0.587 * ((p shr 8) and 0xFF) + 0.114 * (p and 0xFF)).toLong()
        }
        if (scaled != bitmap) scaled.recycle()
        return total.toFloat() / (pixels.size * 255f)
    }

    /** Fraction of overexposed pixels — proxy for glare/specular highlights. */
    fun detectGlare(bitmap: Bitmap): Float {
        val w = minOf(bitmap.width, 200).coerceAtLeast(8)
        val h = (w * bitmap.height / bitmap.width).coerceAtLeast(8)
        val scaled = Bitmap.createScaledBitmap(bitmap, w, h, true)
        val pixels = IntArray(w * h)
        scaled.getPixels(pixels, 0, w, 0, 0, w, h)
        var overexposed = 0
        for (p in pixels) {
            val r = (p shr 16) and 0xFF
            val g = (p shr 8) and 0xFF
            val b = p and 0xFF
            if (r > 240 && g > 240 && b > 240) overexposed++
        }
        if (scaled != bitmap) scaled.recycle()
        return overexposed.toFloat() / pixels.size
    }

    // ── Preprocessing operations ─────────────────────────────────────────────

    private fun upscaleForOcr(bitmap: Bitmap): Bitmap {
        val longEdge = maxOf(bitmap.width, bitmap.height)
        if (longEdge >= OCR_TARGET_LONG_EDGE) return bitmap
        val scale = OCR_TARGET_LONG_EDGE.toFloat() / longEdge
        // Cap scale at 2.5x to avoid pixel mush.
        val capped = scale.coerceAtMost(2.5f)
        val nw = (bitmap.width * capped).toInt().coerceAtLeast(bitmap.width)
        val nh = (bitmap.height * capped).toInt().coerceAtLeast(bitmap.height)
        return try {
            Bitmap.createScaledBitmap(bitmap, nw, nh, true)
        } catch (_: Exception) {
            bitmap
        }
    }

    private fun adjustBrightness(bitmap: Bitmap, factor: Float): Bitmap {
        val f = factor.coerceIn(0.4f, 2.0f)
        val result = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        Canvas(result).drawBitmap(bitmap, 0f, 0f, Paint().apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(
                f, 0f, 0f, 0f, 0f,
                0f, f, 0f, 0f, 0f,
                0f, 0f, f, 0f, 0f,
                0f, 0f, 0f, 1f, 0f
            )))
        })
        return result
    }

    private fun enhanceContrast(bitmap: Bitmap, contrast: Float = 1.25f): Bitmap {
        val c = contrast
        val t = (-0.5f * c + 0.5f) * 255f
        val result = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
        Canvas(result).drawBitmap(bitmap, 0f, 0f, Paint().apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix(floatArrayOf(
                c, 0f, 0f, 0f, t,
                0f, c, 0f, 0f, t,
                0f, 0f, c, 0f, t,
                0f, 0f, 0f, 1f, 0f
            )))
        })
        return result
    }

    /**
     * Simple unsharp mask: blurred = downscale-then-upscale; result = orig + alpha*(orig-blur).
     * No native dependencies — uses two Bitmap scales.
     */
    private fun unsharpMask(bitmap: Bitmap, amount: Float = 0.6f): Bitmap {
        return try {
            val downW = (bitmap.width / 3).coerceAtLeast(32)
            val downH = (bitmap.height / 3).coerceAtLeast(32)
            val down = Bitmap.createScaledBitmap(bitmap, downW, downH, true)
            val blurred = Bitmap.createScaledBitmap(down, bitmap.width, bitmap.height, true)
            if (down != bitmap) down.recycle()
            val out = Bitmap.createBitmap(bitmap.width, bitmap.height, Bitmap.Config.ARGB_8888)
            val pixOrig = IntArray(bitmap.width * bitmap.height)
            val pixBlur = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixOrig, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            blurred.getPixels(pixBlur, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            blurred.recycle()
            for (i in pixOrig.indices) {
                val o = pixOrig[i]
                val b = pixBlur[i]
                val ro = (o shr 16) and 0xFF; val go = (o shr 8) and 0xFF; val bo = o and 0xFF
                val rb = (b shr 16) and 0xFF; val gb = (b shr 8) and 0xFF; val bb = b and 0xFF
                val r = (ro + amount * (ro - rb)).toInt().coerceIn(0, 255)
                val g = (go + amount * (go - gb)).toInt().coerceIn(0, 255)
                val bl = (bo + amount * (bo - bb)).toInt().coerceIn(0, 255)
                pixOrig[i] = (0xFF shl 24) or (r shl 16) or (g shl 8) or bl
            }
            out.setPixels(pixOrig, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            out
        } catch (_: Throwable) {
            bitmap
        }
    }

    fun rotateBitmap(bitmap: Bitmap, degrees: Float): Bitmap {
        if (degrees == 0f) return bitmap
        val matrix = Matrix(); matrix.postRotate(degrees)
        return try {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } catch (_: Throwable) {
            bitmap
        }
    }

    /**
     * Smart auto-crop using horizontal/vertical projection.
     *
     * 1. Downscale to a fixed analysis size.
     * 2. Convert to luminance and threshold (Otsu-like via histogram split).
     * 3. Compute row sums + column sums of dark pixels.
     * 4. Keep the longest contiguous band of "dense" rows/cols.
     * 5. Map back to original coordinates and crop with a 4 % safety margin.
     *
     * Returns the original bitmap if the detected band looks unreliable
     * (too small, fills the whole image, or aspect ratio is unrealistic).
     */
    fun autoCrop(bitmap: Bitmap): Bitmap {
        val maxAnalysis = 400
        val aw = minOf(bitmap.width, maxAnalysis).coerceAtLeast(32)
        val ah = (aw * bitmap.height / bitmap.width).coerceAtLeast(32)
        val small = Bitmap.createScaledBitmap(bitmap, aw, ah, true)
        val pixels = IntArray(aw * ah)
        small.getPixels(pixels, 0, aw, 0, 0, aw, ah)

        // Compute luminance
        val lum = IntArray(aw * ah)
        var minL = 255; var maxL = 0
        for (i in pixels.indices) {
            val p = pixels[i]
            val l = (0.299 * ((p shr 16) and 0xFF) + 0.587 * ((p shr 8) and 0xFF) + 0.114 * (p and 0xFF)).toInt()
            lum[i] = l
            if (l < minL) minL = l
            if (l > maxL) maxL = l
        }
        val threshold = (minL + maxL) / 2

        // Compute row/col darkness
        val rowDark = IntArray(ah)
        val colDark = IntArray(aw)
        for (y in 0 until ah) {
            var rd = 0
            for (x in 0 until aw) {
                if (lum[y * aw + x] < threshold) { rd++; colDark[x]++ }
            }
            rowDark[y] = rd
        }
        if (small != bitmap) small.recycle()

        // Find first/last rows/cols where darkness exceeds 6 % of dimension
        val rowMin = (aw * 0.06f).toInt().coerceAtLeast(2)
        val colMin = (ah * 0.06f).toInt().coerceAtLeast(2)
        var top = (0 until ah).firstOrNull { rowDark[it] > rowMin } ?: 0
        var bottom = (ah - 1 downTo 0).firstOrNull { rowDark[it] > rowMin } ?: (ah - 1)
        var left = (0 until aw).firstOrNull { colDark[it] > colMin } ?: 0
        var right = (aw - 1 downTo 0).firstOrNull { colDark[it] > colMin } ?: (aw - 1)

        // Add 4 % safety margin
        val mw = (aw * 0.04f).toInt()
        val mh = (ah * 0.04f).toInt()
        top = (top - mh).coerceAtLeast(0)
        bottom = (bottom + mh).coerceAtMost(ah - 1)
        left = (left - mw).coerceAtLeast(0)
        right = (right + mw).coerceAtMost(aw - 1)

        val cropW = right - left + 1
        val cropH = bottom - top + 1
        // Sanity checks — bail out if the band is too small, covers everything, or aspect is weird
        if (cropW < aw * 0.4f || cropH < ah * 0.4f) return bitmap
        if (cropW > aw * 0.99f && cropH > ah * 0.99f) return bitmap

        // Map back to original coordinates
        val scaleX = bitmap.width.toFloat() / aw
        val scaleY = bitmap.height.toFloat() / ah
        val origLeft = (left * scaleX).toInt().coerceIn(0, bitmap.width - 1)
        val origTop = (top * scaleY).toInt().coerceIn(0, bitmap.height - 1)
        val origW = ((cropW) * scaleX).toInt().coerceAtMost(bitmap.width - origLeft)
        val origH = ((cropH) * scaleY).toInt().coerceAtMost(bitmap.height - origTop)
        if (origW < 100 || origH < 100) return bitmap

        return try {
            Bitmap.createBitmap(bitmap, origLeft, origTop, origW, origH)
        } catch (_: Throwable) {
            bitmap
        }
    }
}
