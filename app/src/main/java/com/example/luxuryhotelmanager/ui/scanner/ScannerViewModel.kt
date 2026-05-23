package com.example.luxuryhotelmanager.ui.scanner

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.luxuryhotelmanager.data.entity.GuestEntity
import com.example.luxuryhotelmanager.data.repository.GuestRepository
import com.example.luxuryhotelmanager.scanner.model.ExtractedIdData
import com.example.luxuryhotelmanager.scanner.pipeline.OcrPipeline
import com.example.luxuryhotelmanager.scanner.pipeline.ScanQualityAnalyzer
import com.example.luxuryhotelmanager.scanner.util.FileToImageConverter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class ScanStep { FRONT, BACK, PROCESSING, REVIEW }

data class DualScanState(
    val currentStep: ScanStep = ScanStep.FRONT,
    val frontBitmap: Bitmap? = null,
    val backBitmap: Bitmap? = null,
    val frontQuality: ScanQualityAnalyzer.ScanQuality? = null,
    val backQuality: ScanQualityAnalyzer.ScanQuality? = null,
    val extractedData: ExtractedIdData? = null,
    val isProcessing: Boolean = false,
    val processingProgress: Float = 0f,
    val processingTimeMs: Long = 0,
    val error: String? = null,
    val corrections: List<String> = emptyList(),
    // Returning customer detected after document number lookup
    val returningGuest: GuestEntity? = null,
    val isCheckingReturning: Boolean = false
)

class ScannerViewModel(
    private val guestRepo: GuestRepository? = null
) : ViewModel() {
    private val _state = MutableStateFlow(DualScanState())
    val state = _state.asStateFlow()

    fun onFrontCaptured(bitmap: Bitmap, quality: ScanQualityAnalyzer.ScanQuality) {
        _state.value = _state.value.copy(
            frontBitmap = bitmap,
            frontQuality = quality,
            currentStep = ScanStep.BACK,
            error = null
        )
    }

    fun onBackCaptured(bitmap: Bitmap, quality: ScanQualityAnalyzer.ScanQuality) {
        _state.value = _state.value.copy(
            backBitmap = bitmap,
            backQuality = quality,
            currentStep = ScanStep.PROCESSING,
            error = null
        )
        processImages()
    }

    /** Called when user picks front image from Gallery / WhatsApp / Files */
    fun onFrontPickedFromGallery(bitmap: Bitmap) {
        viewModelScope.launch {
            val quality = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                ScanQualityAnalyzer.analyze(bitmap)
            }
            _state.value = _state.value.copy(
                frontBitmap = bitmap,
                frontQuality = quality,
                currentStep = ScanStep.BACK,
                error = null
            )
        }
    }

    /** Called when user picks back image from Gallery / WhatsApp / Files */
    fun onBackPickedFromGallery(bitmap: Bitmap) {
        viewModelScope.launch {
            val quality = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                ScanQualityAnalyzer.analyze(bitmap)
            }
            _state.value = _state.value.copy(
                backBitmap = bitmap,
                backQuality = quality,
                currentStep = ScanStep.PROCESSING,
                error = null
            )
            processImages()
        }
    }

    /** Pick only a single image (front) and process immediately — for quick single-side scan */
    fun onSingleImagePicked(bitmap: Bitmap) {
        viewModelScope.launch {
            val quality = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                ScanQualityAnalyzer.analyze(bitmap)
            }
            _state.value = _state.value.copy(
                frontBitmap = bitmap,
                frontQuality = quality,
                backBitmap = null,
                currentStep = ScanStep.PROCESSING,
                error = null
            )
            processImages()
        }
    }

    /**
     * Process any document file (PDF, DOCX, TXT, image) by:
     * 1. Converting it to bitmaps via FileToImageConverter
     * 2. Using page 1 as "front" and page 2 (if exists) as "back"
     * 3. Running through the normal OCR pipeline
     */
    fun onDocumentFilePicked(context: Context, uri: android.net.Uri) {
        viewModelScope.launch {
            _state.value = _state.value.copy(
                currentStep = ScanStep.PROCESSING,
                processingProgress = 0.05f,
                error = null
            )
            try {
                val result = FileToImageConverter.convert(context, uri)

                if (result.pages.isEmpty()) {
                    _state.value = _state.value.copy(
                        currentStep = ScanStep.FRONT,
                        error = result.error ?: "Could not extract images from file"
                    )
                    return@launch
                }

                val frontPage  = result.pages[0]
                val backPage   = if (result.pages.size > 1) result.pages[1] else null
                val frontQual  = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                    ScanQualityAnalyzer.analyze(frontPage)
                }
                val backQual   = backPage?.let {
                    kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
                        ScanQualityAnalyzer.analyze(it)
                    }
                }

                _state.value = _state.value.copy(
                    frontBitmap   = frontPage,
                    frontQuality  = frontQual,
                    backBitmap    = backPage,
                    backQuality   = backQual,
                    processingProgress = 0.3f
                )

                // Show page count info in error field (non-blocking)
                val pageInfo = when {
                    result.pageCount > result.pages.size ->
                        "Note: ${result.fileType.name} had ${result.pageCount} pages — showing first ${result.pages.size}"
                    else -> null
                }

                processImages()

            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    currentStep = ScanStep.FRONT,
                    error = "File processing failed: ${e.message}"
                )
            }
        }
    }

    fun skipBack() {
        _state.value = _state.value.copy(
            currentStep = ScanStep.PROCESSING,
            error = null
        )
        processImages()
    }

    private fun processImages() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isProcessing = true, processingProgress = 0.1f)
            try {
                val front = _state.value.frontBitmap ?: throw IllegalStateException("No front image")
                _state.value = _state.value.copy(processingProgress = 0.3f)
                val result = OcrPipeline.process(front, _state.value.backBitmap)
                _state.value = _state.value.copy(
                    extractedData = result.extractedData,
                    frontQuality = result.frontQuality ?: _state.value.frontQuality,
                    backQuality = result.backQuality ?: _state.value.backQuality,
                    corrections = result.corrections,
                    processingTimeMs = result.processingTimeMs,
                    isProcessing = false,
                    processingProgress = 1f,
                    currentStep = ScanStep.REVIEW,
                    returningGuest = null,
                    isCheckingReturning = false
                )
                // ── Returning customer lookup ─────────────────────────────────
                val docNum = result.extractedData.documentNumber.trim()
                if (docNum.isNotBlank() && guestRepo != null) {
                    _state.value = _state.value.copy(isCheckingReturning = true)
                    try {
                        val existing = guestRepo.findByDocumentNumber(docNum)
                        _state.value = _state.value.copy(
                            returningGuest = existing,
                            isCheckingReturning = false
                        )
                    } catch (_: Exception) {
                        _state.value = _state.value.copy(isCheckingReturning = false)
                    }
                }
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    isProcessing = false,
                    error = e.message ?: "Processing failed",
                    currentStep = ScanStep.FRONT
                )
            }
        }
    }

    fun rescanFront() {
        _state.value = _state.value.copy(
            currentStep = ScanStep.FRONT,
            frontBitmap = null,
            frontQuality = null,
            extractedData = null,
            error = null
        )
    }

    fun rescanBack() {
        _state.value = _state.value.copy(
            currentStep = ScanStep.BACK,
            backBitmap = null,
            backQuality = null,
            extractedData = null,
            error = null
        )
    }

    fun clearReturningGuest() {
        _state.value = _state.value.copy(returningGuest = null)
    }

    fun reset() {
        _state.value = DualScanState()
    }

    /** Factory that injects GuestRepository so the VM can do returning-customer lookups */
    class Factory(private val guestRepo: GuestRepository) : androidx.lifecycle.ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : androidx.lifecycle.ViewModel> create(modelClass: Class<T>): T =
            ScannerViewModel(guestRepo) as T
    }
}
