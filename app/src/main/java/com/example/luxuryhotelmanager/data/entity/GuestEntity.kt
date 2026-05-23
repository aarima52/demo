package com.example.luxuryhotelmanager.data.entity

import androidx.room.*
import kotlinx.serialization.Serializable

@Serializable
enum class DocumentType {
    AADHAAR, PAN, DRIVING_LICENSE, VOTER_ID, PASSPORT, UNKNOWN
}

@Serializable
enum class PaymentStatus {
    PAID, PENDING, PARTIAL, REFUNDED
}

@Serializable
enum class BookingSource {
    WALK_IN, ONLINE, PHONE, AGENT, CORPORATE, OTHER
}

@Serializable
enum class GuestType {
    REGULAR, VIP, CORPORATE, GOVERNMENT, FAMILY, COUPLE
}

@Serializable
enum class PaymentMethod {
    CASH, ONLINE, CARD, UPI, MIXED
}

@Entity(tableName = "guests")
data class GuestEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "serial_number") val serialNumber: String = "",
    @ColumnInfo(name = "full_name") val fullName: String = "",
    @ColumnInfo(name = "dob") val dob: String = "",
    @ColumnInfo(name = "gender") val gender: String = "",
    @ColumnInfo(name = "full_address") val fullAddress: String = "",
    @ColumnInfo(name = "nationality") val nationality: String = "Indian",
    @ColumnInfo(name = "document_type") val documentType: DocumentType = DocumentType.UNKNOWN,
    @ColumnInfo(name = "document_number") val documentNumber: String = "",
    @ColumnInfo(name = "profile_photo_path") val profilePhotoPath: String = "",
    @ColumnInfo(name = "id_front_image_path") val idFrontImagePath: String = "",
    @ColumnInfo(name = "id_back_image_path") val idBackImagePath: String = "",
    @ColumnInfo(name = "mobile_number") val mobileNumber: String = "",
    @ColumnInfo(name = "email") val email: String = "",
    @ColumnInfo(name = "room_number") val roomNumber: String = "",
    @ColumnInfo(name = "room_type") val roomType: String = "",
    @ColumnInfo(name = "room_cost") val roomCost: Double = 0.0,
    @ColumnInfo(name = "check_in_date_time") val checkInDateTime: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "check_out_date_time") val checkOutDateTime: Long = 0L,
    @ColumnInfo(name = "payment_status") val paymentStatus: PaymentStatus = PaymentStatus.PENDING,
    @ColumnInfo(name = "advance_payment") val advancePayment: Double = 0.0,
    @ColumnInfo(name = "total_amount") val totalAmount: Double = 0.0,
    @ColumnInfo(name = "total_guests") val totalGuests: Int = 1,
    @ColumnInfo(name = "booking_source") val bookingSource: BookingSource = BookingSource.WALK_IN,
    @ColumnInfo(name = "guest_type") val guestType: GuestType = GuestType.REGULAR,
    @ColumnInfo(name = "staff_name") val staffName: String = "",
    @ColumnInfo(name = "invoice_number") val invoiceNumber: String = "",
    @ColumnInfo(name = "notes") val notes: String = "",
    @ColumnInfo(name = "signature_path") val signaturePath: String = "",
    @ColumnInfo(name = "qr_code_data") val qrCodeData: String = "",
    @ColumnInfo(name = "is_checked_out") val isCheckedOut: Boolean = false,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis(),
    // === NEW PRODUCTION FIELDS ===
    @ColumnInfo(name = "aadhaar_number") val aadhaarNumber: String = "",
    @ColumnInfo(name = "passport_number") val passportNumber: String = "",
    @ColumnInfo(name = "license_number") val licenseNumber: String = "",
    @ColumnInfo(name = "pin_code") val pinCode: String = "",
    @ColumnInfo(name = "expiry_date") val expiryDate: String = "",
    @ColumnInfo(name = "issue_date") val issueDate: String = "",
    @ColumnInfo(name = "parent_name") val parentName: String = "",
    @ColumnInfo(name = "guest_photo_path") val guestPhotoPath: String = "",
    @ColumnInfo(name = "ocr_confidence_score") val ocrConfidenceScore: Float = 0f,
    @ColumnInfo(name = "front_scan_quality") val frontScanQuality: Float = 0f,
    @ColumnInfo(name = "back_scan_quality") val backScanQuality: Float = 0f,
    @ColumnInfo(name = "scan_timestamp") val scanTimestamp: Long = 0L,
    @ColumnInfo(name = "front_image_enc_ref") val frontImageEncRef: String = "",
    @ColumnInfo(name = "back_image_enc_ref") val backImageEncRef: String = "",
    @ColumnInfo(name = "is_excel_synced") val isExcelSynced: Boolean = false,
    @ColumnInfo(name = "excel_sync_timestamp") val excelSyncTimestamp: Long = 0L,
    @ColumnInfo(name = "payment_method") val paymentMethod: PaymentMethod = PaymentMethod.CASH,
)
