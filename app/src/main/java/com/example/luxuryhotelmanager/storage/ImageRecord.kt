package com.example.luxuryhotelmanager.storage

enum class ImageType { FRONT_ID, BACK_ID, GUEST_PHOTO, SIGNATURE }

data class ImageRecord(
    val filePath: String,
    val encryptedRef: String,
    val timestamp: Long,
    val scanQualityScore: Float,
    val fileSizeBytes: Long,
    val imageType: ImageType
)
