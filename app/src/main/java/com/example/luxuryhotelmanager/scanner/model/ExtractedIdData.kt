package com.example.luxuryhotelmanager.scanner.model

import com.example.luxuryhotelmanager.data.entity.DocumentType

data class ExtractedIdData(
    val documentType: DocumentType = DocumentType.UNKNOWN,
    val documentNumber: String = "",
    val fullName: String = "",
    val dob: String = "",
    val gender: String = "",
    val address: String = "",
    val nationality: String = "Indian",
    val fatherName: String = "",
    val rawText: String = "",
    // New fields for production upgrade
    val aadhaarNumber: String = "",
    val passportNumber: String = "",
    val licenseNumber: String = "",
    val pinCode: String = "",
    val expiryDate: String = "",
    val issueDate: String = "",
    val parentName: String = "",
    val mobileNumber: String = "",
    val confidenceScore: Float = 0f,
    val fieldConfidences: Map<String, Float> = emptyMap(),
    val frontRawText: String = "",
    val backRawText: String = "",
    val warnings: List<String> = emptyList()
)
