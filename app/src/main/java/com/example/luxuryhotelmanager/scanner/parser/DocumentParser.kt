package com.example.luxuryhotelmanager.scanner.parser

import com.example.luxuryhotelmanager.data.entity.DocumentType
import com.example.luxuryhotelmanager.scanner.model.ExtractedIdData

object DocumentParser {
    fun parse(rawText: String, documentType: DocumentType? = null): ExtractedIdData {
        val detectedType = documentType ?: DocumentTypeDetector.detect(rawText)
        return when (detectedType) {
            DocumentType.AADHAAR -> AadhaarParser.parse(rawText)
            DocumentType.PAN -> PanCardParser.parse(rawText)
            DocumentType.DRIVING_LICENSE -> DrivingLicenseParser.parse(rawText)
            DocumentType.VOTER_ID -> VoterIdParser.parse(rawText)
            DocumentType.PASSPORT -> PassportParser.parse(rawText)
            DocumentType.UNKNOWN -> ExtractedIdData(DocumentType.UNKNOWN, rawText = rawText)
        }
    }
}
