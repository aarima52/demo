package com.example.luxuryhotelmanager.scanner.pipeline

import android.graphics.Bitmap

/**
 * Real-time / post-capture quality scoring used by the live coaching strip and
 * by the OCR pipeline to record per-side scan quality.
 *
 * Heuristics:
 *   – `sharpness`   from Laplacian variance (preprocessor).
 *   – `brightness`  remapped to 0-1 where 0.5 = ideal exposure.
 *   – `glareScore`  inverse of fraction of saturated pixels.
 *   – `documentDetected` simple presence check: requires both dark + bright
 *     pixels in roughly the right ratio (filters out blank walls / black floor).
 */
object ScanQualityAnalyzer {

    enum class ScanRecommendation {
        GOOD, MOVE_CLOSER, REDUCE_GLARE, IMPROVE_LIGHTING, HOLD_STEADY,
        ALIGN_DOCUMENT, TOO_DARK, TOO_BRIGHT
    }

    data class ScanQuality(
        val overallScore: Float,
        val sharpnessScore: Float,
        val brightnessScore: Float,
        val glareScore: Float,
        val documentDetected: Boolean,
        val recommendation: ScanRecommendation,
        val message: String
    ) {
        val isAcceptable get() = overallScore >= 0.5f
        val isGood get() = overallScore >= 0.72f
    }

    fun analyze(bitmap: Bitmap): ScanQuality {
        val sharpness = try { ImagePreprocessor.calculateSharpness(bitmap) } catch (_: Throwable) { 0f }
        val brightness = try { ImagePreprocessor.calculateBrightness(bitmap) } catch (_: Throwable) { 0.5f }
        val glare = try { ImagePreprocessor.detectGlare(bitmap) } catch (_: Throwable) { 0f }
        val documentDetected = try { detectDocumentPresence(bitmap) } catch (_: Throwable) { true }

        // Brightness remap: closer to 0.5 = higher score.
        val brightnessScore = when {
            brightness in 0.35f..0.65f -> 1f
            brightness in 0.20f..0.80f -> 0.7f
            brightness in 0.10f..0.90f -> 0.4f
            else -> 0.1f
        }
        val glareScore = (1f - glare).coerceIn(0f, 1f)

        // Weighted overall: sharpness dominates because OCR needs sharp edges.
        val overall = (
            sharpness * 0.40f +
            brightnessScore * 0.25f +
            glareScore * 0.20f +
            (if (documentDetected) 0.15f else -0.20f)
        ).coerceIn(0f, 1f)

        val (rec, msg) = when {
            !documentDetected     -> ScanRecommendation.ALIGN_DOCUMENT to "Place ID card in frame"
            sharpness < 0.22f     -> ScanRecommendation.HOLD_STEADY    to "Hold steady — image is blurry"
            brightness < 0.18f    -> ScanRecommendation.TOO_DARK       to "Too dark — move to a brighter spot"
            brightness > 0.82f    -> ScanRecommendation.TOO_BRIGHT     to "Too bright — reduce direct light"
            glare > 0.45f         -> ScanRecommendation.REDUCE_GLARE   to "Glare detected — tilt the card"
            sharpness < 0.40f     -> ScanRecommendation.MOVE_CLOSER    to "Move closer for sharper text"
            else                  -> ScanRecommendation.GOOD           to "Good quality — tap to capture"
        }
        return ScanQuality(overall, sharpness, brightnessScore, glareScore, documentDetected, rec, msg)
    }

    private fun detectDocumentPresence(bitmap: Bitmap): Boolean {
        val targetW = 100.coerceAtMost(bitmap.width)
        val targetH = (targetW * bitmap.height / bitmap.width).coerceAtLeast(8)
        val scaled = Bitmap.createScaledBitmap(bitmap, targetW, targetH, true)
        val pixels = IntArray(scaled.width * scaled.height)
        scaled.getPixels(pixels, 0, scaled.width, 0, 0, scaled.width, scaled.height)
        var minLum = 255
        var maxLum = 0
        val hist = IntArray(256)
        for (p in pixels) {
            val lum = (0.299 * ((p shr 16) and 0xFF) + 0.587 * ((p shr 8) and 0xFF) + 0.114 * (p and 0xFF))
                .toInt().coerceIn(0, 255)
            hist[lum]++
            if (lum < minLum) minLum = lum
            if (lum > maxLum) maxLum = lum
        }
        if (scaled != bitmap) scaled.recycle()
        val darkRatio = hist.take(100).sum().toFloat() / pixels.size
        // Reasonable dynamic range + a sane proportion of dark/light.
        return (maxLum - minLum) > 80 && darkRatio in 0.05f..0.85f
    }
}
