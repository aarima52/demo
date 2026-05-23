package com.example.luxuryhotelmanager.scanner.analyzer

import androidx.annotation.OptIn
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions

/**
 * Streaming text analyzer used by the live camera preview.
 *
 * Differences from a generic ML Kit example:
 *   – Throttles to one analysis every 700 ms (cheaper than the original 500 ms
 *     and avoids stale frames during slow OCR responses).
 *   – Requires a meaningful chunk of text (≥ 25 chars AND ≥ 2 lines) before
 *     surfacing it to the caller. Reduces false positives from background noise.
 *   – Reuses a single recognizer instance — ML Kit clients are heavy.
 */
class TextAnalyzer(
    private val onTextRecognized: (String) -> Unit,
    private val onError: (Exception) -> Unit = {}
) : ImageAnalysis.Analyzer {

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private var lastAnalyzedTimestamp = 0L

    @OptIn(ExperimentalGetImage::class)
    override fun analyze(imageProxy: ImageProxy) {
        val now = System.currentTimeMillis()
        if (now - lastAnalyzedTimestamp < THROTTLE_MS) {
            imageProxy.close(); return
        }
        lastAnalyzedTimestamp = now

        val mediaImage = imageProxy.image ?: run { imageProxy.close(); return }
        val image = InputImage.fromMediaImage(mediaImage, imageProxy.imageInfo.rotationDegrees)
        recognizer.process(image)
            .addOnSuccessListener { visionText ->
                val text = visionText.text
                if (text.isMeaningful()) onTextRecognized(text)
            }
            .addOnFailureListener { e -> onError(e) }
            .addOnCompleteListener { imageProxy.close() }
    }

    private fun String.isMeaningful(): Boolean {
        if (length < MIN_CHARS) return false
        val lines = this.lineSequence().filter { it.isNotBlank() }.count()
        return lines >= MIN_LINES
    }

    companion object {
        private const val THROTTLE_MS = 700L
        private const val MIN_CHARS = 25
        private const val MIN_LINES = 2
    }
}
