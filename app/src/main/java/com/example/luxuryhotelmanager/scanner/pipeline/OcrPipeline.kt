package com.example.luxuryhotelmanager.scanner.pipeline

import android.graphics.Bitmap
import com.example.luxuryhotelmanager.scanner.model.ExtractedIdData
import com.example.luxuryhotelmanager.scanner.parser.DocumentParser
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

/**
 * Enterprise OCR Pipeline Orchestrator.
 *
 * Flow:  Input → Preprocess → AutoCrop → Multi-orientation OCR (Latin + Devanagari)
 *        → Pick best orientation → Parse → Validate → Score → Output
 *
 * Key improvements over the previous version:
 *   – Tries up to four rotations (0°/90°/180°/270°) and keeps the best result.
 *     ML Kit is extremely sensitive to orientation; this rescues sideways and
 *     upside-down captures that would otherwise return no text.
 *   – Runs both the Latin and Devanagari recognizers in parallel. Aadhaar and
 *     Voter ID print bilingual text and the Hindi side often contains the
 *     cleanest copy of the holder's name.
 *   – Uses ML Kit's per-line confidence (when available) instead of a constant.
 *   – Crops borders intelligently before recognition.
 */
object OcrPipeline {

    data class PipelineResult(
        val extractedData: ExtractedIdData,
        val confidence: OcrConfidenceScorer.DocumentConfidence,
        val frontQuality: ScanQualityAnalyzer.ScanQuality?,
        val backQuality: ScanQualityAnalyzer.ScanQuality?,
        val corrections: List<String>,
        val processingTimeMs: Long
    )

    /** Combined OCR output (text + per-line confidence + chosen orientation). */
    data class OcrCandidate(
        val text: String,
        val avgConfidence: Float,
        val rotation: Int,
        val script: Script
    ) {
        enum class Script { LATIN, DEVANAGARI, MERGED }
    }

    private val latinRecognizer by lazy {
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    }
    private val devanagariRecognizer by lazy {
        TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build())
    }

    suspend fun process(frontBitmap: Bitmap, backBitmap: Bitmap?): PipelineResult {
        val start = System.currentTimeMillis()

        // ── Preprocess both sides ──────────────────────────────────────────
        val frontPre = ImagePreprocessor.preprocess(frontBitmap)
        val frontCropped = ImagePreprocessor.autoCrop(frontPre.processedBitmap)
        val backPre = backBitmap?.let { ImagePreprocessor.preprocess(it) }
        val backCropped = backPre?.let { ImagePreprocessor.autoCrop(it.processedBitmap) }

        // ── Quality analysis ───────────────────────────────────────────────
        val frontQuality = ScanQualityAnalyzer.analyze(frontCropped)
        val backQuality = backCropped?.let { ScanQualityAnalyzer.analyze(it) }

        // ── Multi-orientation / multi-script OCR ───────────────────────────
        val frontResult = ocrBestEffort(frontCropped)
        val backResult = backCropped?.let { ocrBestEffort(it) }

        // ── Parse + validate ───────────────────────────────────────────────
        val validation = MultiPassValidator.validate(
            frontText = frontResult.text,
            backText = backResult?.text ?: "",
            frontConfidence = frontResult.avgConfidence,
            backConfidence = backResult?.avgConfidence ?: 0f
        )
        val data = validation.data

        val confidence = OcrConfidenceScorer.scoreDocument(
            data.documentType, data.fullName, data.dob, data.gender, data.address,
            data.documentNumber, data.aadhaarNumber, data.passportNumber, data.licenseNumber,
            data.pinCode, data.nationality, data.expiryDate, data.issueDate, data.parentName
        )
        // Blend ML Kit's per-line confidence with regex-based confidence
        val blendedOverall = (confidence.overallScore * 0.7f + frontResult.avgConfidence * 0.3f)
            .coerceIn(0f, 1f)
        val finalData = data.copy(
            confidenceScore = blendedOverall,
            fieldConfidences = confidence.fieldConfidences.mapValues { it.value.confidence },
            warnings = confidence.warnings + validation.corrections,
            frontRawText = frontResult.text,
            backRawText = backResult?.text ?: ""
        )

        return PipelineResult(
            extractedData = finalData,
            confidence = confidence.copy(overallScore = blendedOverall),
            frontQuality = frontQuality,
            backQuality = backQuality,
            corrections = validation.corrections,
            processingTimeMs = System.currentTimeMillis() - start
        )
    }

    // ── Public helpers ─────────────────────────────────────────────────────

    /**
     * Convenience for tools that already have raw text (e.g. share-extension);
     * still routes through the parser + scorer.
     */
    suspend fun processRawText(rawText: String, prevDocType: com.example.luxuryhotelmanager.data.entity.DocumentType? = null): ExtractedIdData {
        val parsed = DocumentParser.parse(rawText, prevDocType)
        return parsed
    }

    // ── Internal: multi-orientation, multi-script OCR ──────────────────────

    /**
     * Tries Latin OCR first on the image as-is. If the result is short or has
     * low confidence, sweeps the other three rotations. Then runs Devanagari
     * OCR for the best Latin orientation and merges. Returns the best candidate.
     */
    suspend fun ocrBestEffort(bitmap: Bitmap): OcrCandidate {
        // 1. Latin OCR on all four orientations, picking the best.
        val rotations = listOf(0, 90, 180, 270)
        var bestLatin = OcrCandidate("", 0f, 0, OcrCandidate.Script.LATIN)

        // First try 0° — most photos are upright.
        val initial = runRecognizer(bitmap, 0, latinScript = true)
        bestLatin = initial
        // If 0° looks good, skip extra rotations to save time.
        val needFurther = initial.text.length < 40 || initial.avgConfidence < 0.55f
        if (needFurther) {
            for (rot in rotations.drop(1)) {
                val rotated = ImagePreprocessor.rotateBitmap(bitmap, rot.toFloat())
                val cand = runRecognizer(rotated, rot, latinScript = true)
                if (rotated != bitmap) {
                    // Release intermediate rotation bitmap unless it’s still in use.
                    try { rotated.recycle() } catch (_: Throwable) {}
                }
                if (cand.score() > bestLatin.score()) bestLatin = cand
            }
        }

        // 2. Devanagari pass on the same orientation — supplemental.
        val devSource = if (bestLatin.rotation == 0) bitmap
            else ImagePreprocessor.rotateBitmap(bitmap, bestLatin.rotation.toFloat())
        val dev = try {
            runRecognizer(devSource, bestLatin.rotation, latinScript = false)
        } catch (_: Throwable) {
            OcrCandidate("", 0f, bestLatin.rotation, OcrCandidate.Script.DEVANAGARI)
        }
        if (devSource != bitmap) try { devSource.recycle() } catch (_: Throwable) {}

        return if (dev.text.isNotBlank()) {
            // Merge Latin + Devanagari output for parsers that look for Hindi labels.
            val merged = buildString {
                append(bestLatin.text)
                if (bestLatin.text.isNotEmpty() && !bestLatin.text.endsWith("\n")) append('\n')
                append(dev.text)
            }
            OcrCandidate(
                text = merged,
                avgConfidence = (bestLatin.avgConfidence + dev.avgConfidence) / 2f,
                rotation = bestLatin.rotation,
                script = OcrCandidate.Script.MERGED
            )
        } else {
            bestLatin
        }
    }

    private fun OcrCandidate.score(): Float {
        // Lightly reward longer text — short outputs are usually garbage.
        val lengthBonus = minOf(text.length / 600f, 0.4f)
        return avgConfidence * 0.7f + lengthBonus
    }

    private suspend fun runRecognizer(bitmap: Bitmap, rotation: Int, latinScript: Boolean): OcrCandidate =
        suspendCancellableCoroutine { cont ->
            val recognizer = if (latinScript) latinRecognizer else devanagariRecognizer
            recognizer.process(InputImage.fromBitmap(bitmap, 0))
                .addOnSuccessListener { visionText ->
                    val text = visionText.text
                    val avg = averageLineConfidence(visionText)
                    val script = if (latinScript) OcrCandidate.Script.LATIN else OcrCandidate.Script.DEVANAGARI
                    if (cont.isActive) cont.resume(OcrCandidate(text, avg, rotation, script))
                }
                .addOnFailureListener {
                    if (cont.isActive) cont.resume(OcrCandidate(
                        "", 0f, rotation,
                        if (latinScript) OcrCandidate.Script.LATIN else OcrCandidate.Script.DEVANAGARI
                    ))
                }
        }

    /**
     * ML Kit text recognition results may include line-level confidence
     * (`Text.Line.confidence`). We average across all detected lines.
     * Falls back to a heuristic based on text length when confidence is null.
     */
    private fun averageLineConfidence(text: Text): Float {
        var sum = 0f
        var count = 0
        for (block in text.textBlocks) {
            for (line in block.lines) {
                val c = try { line.confidence } catch (_: Throwable) { null }
                if (c != null && !c.isNaN()) {
                    sum += c
                    count++
                }
            }
        }
        if (count > 0) return (sum / count).coerceIn(0f, 1f)
        // Heuristic when confidence is unavailable: longer text → higher conf.
        return when {
            text.text.length > 400 -> 0.75f
            text.text.length > 200 -> 0.6f
            text.text.length > 80 -> 0.5f
            text.text.length > 20 -> 0.4f
            else -> 0.2f
        }
    }
}
