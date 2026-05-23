package com.example.luxuryhotelmanager.scanner.analyzer

import android.graphics.Bitmap
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

object FaceExtractor {
    private val options = FaceDetectorOptions.Builder()
        .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE).build()
    private val faceDetector = FaceDetection.getClient(options)

    suspend fun extractFaceFromBitmap(bitmap: Bitmap): Bitmap? = suspendCancellableCoroutine { cont ->
        faceDetector.process(InputImage.fromBitmap(bitmap, 0))
            .addOnSuccessListener { faces ->
                if (faces.isNotEmpty()) {
                    val bounds = faces[0].boundingBox
                    val pad = (bounds.width() * 0.15).toInt()
                    val x = (bounds.left - pad).coerceAtLeast(0)
                    val y = (bounds.top - pad).coerceAtLeast(0)
                    val w = (bounds.width() + 2 * pad).coerceAtMost(bitmap.width - x)
                    val h = (bounds.height() + 2 * pad).coerceAtMost(bitmap.height - y)
                    try { cont.resume(Bitmap.createBitmap(bitmap, x, y, w, h)) }
                    catch (e: Exception) { cont.resume(null) }
                } else cont.resume(null)
            }
            .addOnFailureListener { cont.resume(null) }
    }
}
