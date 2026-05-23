package com.example.luxuryhotelmanager.storage

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.*

/**
 * Secure image storage with two-folder structure:
 *
 * 1. INTERNAL private folder (by DB guest ID) — app-only access, never visible in file manager
 *    Path: app/files/secure_images/YYYY/MM/DD/guest_<id>/
 *
 * 2. EXTERNAL named folder (by SR_NO) — accessible via file manager, same name as Excel row
 *    Path: Android/data/<app>/files/GuestDocuments/<SR_NO>/
 *    Files: <SR_NO>_FRONT_ID.jpg, <SR_NO>_BACK_ID.jpg, <SR_NO>_PROFILE.jpg
 *
 * This ensures anyone can find a guest's documents by looking up their SR_NO in the Excel sheet.
 */
class SecureImageStorage(private val context: Context) {

    private val dateFormat = SimpleDateFormat("yyyy/MM/dd", Locale.getDefault())

    /**
     * Save a bitmap securely — saves to BOTH internal (private) and external (named) folders.
     *
     * @param bitmap        The image to save
     * @param guestId       Internal DB ID (used for private folder structure)
     * @param imageType     Front ID / Back ID / Profile / etc.
     * @param qualityScore  OCR quality score (0.0 – 1.0)
     * @param serialNumber  Guest serial number (e.g. "LH-12345678") — used for named folder
     */
    fun saveImage(
        bitmap: Bitmap,
        guestId: String,
        imageType: ImageType,
        qualityScore: Float = 0f,
        serialNumber: String = ""
    ): ImageRecord {
        val compressed = compressBitmap(bitmap)

        // --- 1. Save to internal private folder (by DB ID) ---
        val internalDir = getInternalImageDir(guestId)
        internalDir.mkdirs()
        val internalFile = File(internalDir, "${imageType.name.lowercase()}_${System.currentTimeMillis()}.jpg")
        FileOutputStream(internalFile).use { compressed.compress(Bitmap.CompressFormat.JPEG, 85, it) }

        // --- 2. Save to external named folder (by SR_NO) so it matches Excel ---
        if (serialNumber.isNotBlank()) {
            val extDir = getDocumentDir(serialNumber)
            extDir.mkdirs()
            // Name format: LH-12345678_FRONT_ID.jpg
            val extFile = File(extDir, "${serialNumber}_${imageType.name}.jpg")
            FileOutputStream(extFile).use { compressed.compress(Bitmap.CompressFormat.JPEG, 85, it) }
        }

        if (compressed != bitmap) compressed.recycle()

        val hash = sha256(internalFile)
        return ImageRecord(
            filePath = internalFile.absolutePath,
            encryptedRef = hash,
            timestamp = System.currentTimeMillis(),
            scanQualityScore = qualityScore,
            fileSizeBytes = internalFile.length(),
            imageType = imageType
        )
    }

    /**
     * Save from a file path (used when camera saves to temp file first).
     */
    fun saveFromPath(
        sourcePath: String,
        guestId: String,
        imageType: ImageType,
        qualityScore: Float = 0f,
        serialNumber: String = ""
    ): ImageRecord? {
        val source = File(sourcePath)
        if (!source.exists()) return null
        val bitmap = BitmapFactory.decodeFile(sourcePath) ?: return null
        val record = saveImage(bitmap, guestId, imageType, qualityScore, serialNumber)
        bitmap.recycle()
        return record
    }

    /**
     * Returns the external named document folder for a guest's serial number.
     * e.g.: Android/data/com.example.luxuryhotelmanager/files/GuestDocuments/LH-12345678/
     *
     * Files inside:
     *   LH-12345678_FRONT_ID.jpg
     *   LH-12345678_BACK_ID.jpg
     *   LH-12345678_PROFILE.jpg
     */
    fun getDocumentDir(serialNumber: String): File =
        File(context.getExternalFilesDir(null), "GuestDocuments/$serialNumber")

    /**
     * List all document image files for a guest by serial number.
     */
    fun listDocumentFiles(serialNumber: String): List<File> {
        val dir = getDocumentDir(serialNumber)
        return if (dir.exists()) dir.listFiles()?.sortedBy { it.name } ?: emptyList() else emptyList()
    }

    /**
     * Returns paths of front and back ID images for a given serial number.
     * Returns null if not found.
     */
    fun getIdImagePaths(serialNumber: String): Pair<String?, String?> {
        val dir = getDocumentDir(serialNumber)
        val front = File(dir, "${serialNumber}_FRONT_ID.jpg").let { if (it.exists()) it.absolutePath else null }
        val back  = File(dir, "${serialNumber}_BACK_ID.jpg").let { if (it.exists()) it.absolutePath else null }
        return Pair(front, back)
    }

    /**
     * Internal private folder path (by DB ID).
     * Structure: app/files/secure_images/YYYY/MM/DD/guest_<id>/
     */
    private fun getInternalImageDir(guestId: String): File {
        val datePath = dateFormat.format(Date())
        return File(context.filesDir, "secure_images/$datePath/guest_$guestId")
    }

    /** Compress to max 1920px while maintaining aspect ratio */
    private fun compressBitmap(bitmap: Bitmap): Bitmap {
        val maxDim = 1920
        if (bitmap.width <= maxDim && bitmap.height <= maxDim) return bitmap
        val scale = minOf(maxDim.toFloat() / bitmap.width, maxDim.toFloat() / bitmap.height)
        return Bitmap.createScaledBitmap(bitmap, (bitmap.width * scale).toInt(), (bitmap.height * scale).toInt(), true)
    }

    /** Calculate SHA-256 hash of a file for integrity verification */
    private fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(8192)
            var bytesRead: Int
            while (input.read(buffer).also { bytesRead = it } != -1) {
                digest.update(buffer, 0, bytesRead)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    /** Delete all images for a guest (both folders) */
    fun deleteGuestImages(guestId: String, serialNumber: String = "") {
        // Delete internal folder
        File(context.filesDir, "secure_images")
            .walkTopDown()
            .filter { it.isDirectory && it.name == "guest_$guestId" }
            .forEach { it.deleteRecursively() }
        // Delete external named folder
        if (serialNumber.isNotBlank()) getDocumentDir(serialNumber).deleteRecursively()
    }

    /** Get total storage used across both folders */
    fun getTotalStorageBytes(): Long {
        val internal = File(context.filesDir, "secure_images")
        val external = File(context.getExternalFilesDir(null), "GuestDocuments")
        return listOf(internal, external).sumOf { dir ->
            if (dir.exists()) dir.walkTopDown().filter { it.isFile }.sumOf { it.length() } else 0L
        }
    }
}
