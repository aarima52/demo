package com.example.luxuryhotelmanager.scanner.model

sealed class ScanState {
    data object Idle : ScanState()
    data object Scanning : ScanState()
    data class TextDetected(val text: String) : ScanState()
    data class Parsed(val data: ExtractedIdData) : ScanState()
    data class Error(val message: String) : ScanState()
}
