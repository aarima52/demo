package com.example.luxuryhotelmanager.ui.guest

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.luxuryhotelmanager.data.entity.*
import com.example.luxuryhotelmanager.data.repository.GuestRepository
import com.example.luxuryhotelmanager.data.repository.RoomRepository
import com.example.luxuryhotelmanager.scanner.model.ExtractedIdData
import com.example.luxuryhotelmanager.data.entity.OtaBookingEntity
import com.example.luxuryhotelmanager.sync.ExcelSyncManager
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class GuestFormState(
    // Scanned fields
    val fullName: String = "", val dob: String = "", val gender: String = "",
    val fullAddress: String = "", val nationality: String = "Indian",
    val documentType: DocumentType = DocumentType.UNKNOWN, val documentNumber: String = "",
    val profilePhotoPath: String = "", val idFrontImagePath: String = "", val idBackImagePath: String = "",
    // New OCR fields
    val aadhaarNumber: String = "", val passportNumber: String = "", val licenseNumber: String = "",
    val pinCode: String = "", val expiryDate: String = "", val issueDate: String = "",
    val parentName: String = "", val guestPhotoPath: String = "",
    val ocrConfidenceScore: Float = 0f, val fieldConfidences: Map<String, Float> = emptyMap(),
    val warnings: List<String> = emptyList(),
    // Manual fields
    val mobileNumber: String = "", val email: String = "",
    val roomNumber: String = "", val roomType: String = "",
    val roomCost: String = "", val checkInDateTime: Long = System.currentTimeMillis(),
    val checkOutDateTime: Long = 0L, val paymentStatus: PaymentStatus = PaymentStatus.PENDING,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val advancePayment: String = "", val totalGuests: String = "1",
    val bookingSource: BookingSource = BookingSource.WALK_IN,
    val guestType: GuestType = GuestType.REGULAR,
    val staffName: String = "", val invoiceNumber: String = "", val notes: String = "",
    // UI state
    val isSaving: Boolean = false, val isSaved: Boolean = false, val error: String? = null,
    val excelSynced: Boolean = false, val duplicateWarning: String? = null,
    val savedGuestId: Long? = null         // set after successful insert
)

class GuestRegistrationViewModel(
    private val guestRepo: GuestRepository,
    private val roomRepo: RoomRepository
) : ViewModel() {
    private val _state = MutableStateFlow(GuestFormState())
    val state = _state.asStateFlow()
    private val _rooms = MutableStateFlow<List<RoomEntity>>(emptyList())
    val availableRooms = _rooms.asStateFlow()

    init {
        viewModelScope.launch {
            roomRepo.getRoomsByStatus(RoomStatus.AVAILABLE).collect { _rooms.value = it }
        }
    }

    fun applyScannedData(data: ExtractedIdData) {
        _state.value = _state.value.copy(
            fullName = data.fullName, dob = data.dob, gender = data.gender,
            fullAddress = data.address, nationality = data.nationality,
            mobileNumber = if (data.mobileNumber.isNotBlank()) data.mobileNumber else _state.value.mobileNumber,
            documentType = data.documentType, documentNumber = data.documentNumber,
            aadhaarNumber = data.aadhaarNumber, passportNumber = data.passportNumber,
            licenseNumber = data.licenseNumber, pinCode = data.pinCode,
            expiryDate = data.expiryDate, issueDate = data.issueDate,
            parentName = data.parentName, ocrConfidenceScore = data.confidenceScore,
            fieldConfidences = data.fieldConfidences, warnings = data.warnings
        )
        // Check for duplicates
        viewModelScope.launch {
            if (data.documentNumber.isNotBlank()) {
                val existing = guestRepo.findByDocumentNumber(data.documentNumber)
                if (existing != null) {
                    _state.value = _state.value.copy(
                        duplicateWarning = "⚠️ Guest with this document already registered: ${existing.fullName} (Room ${existing.roomNumber})"
                    )
                }
            }
        }
    }

    /**
     * Merges a returning guest's historical record with fresh OCR data.
     * Historical data used: mobile, email, guestType, bookingSource.
     * Fresh OCR data used for: name, DOB, address, document fields (more accurate from new scan).
     */
    fun applyReturningGuest(guest: GuestEntity, scannedData: ExtractedIdData) {
        _state.value = _state.value.copy(
            // Fresh OCR fields (more accurate than stored values)
            fullName        = scannedData.fullName.ifBlank { guest.fullName },
            dob             = scannedData.dob.ifBlank { guest.dob },
            gender          = scannedData.gender.ifBlank { guest.gender },
            fullAddress     = scannedData.address.ifBlank { guest.fullAddress },
            nationality     = scannedData.nationality.ifBlank { guest.nationality },
            documentType    = scannedData.documentType,
            documentNumber  = scannedData.documentNumber.ifBlank { guest.documentNumber },
            aadhaarNumber   = scannedData.aadhaarNumber.ifBlank { guest.aadhaarNumber },
            passportNumber  = scannedData.passportNumber.ifBlank { guest.passportNumber },
            licenseNumber   = scannedData.licenseNumber.ifBlank { guest.licenseNumber },
            pinCode         = scannedData.pinCode.ifBlank { guest.pinCode },
            expiryDate      = scannedData.expiryDate.ifBlank { guest.expiryDate },
            issueDate       = scannedData.issueDate.ifBlank { guest.issueDate },
            parentName      = scannedData.parentName.ifBlank { guest.parentName },
            ocrConfidenceScore = scannedData.confidenceScore,
            fieldConfidences   = scannedData.fieldConfidences,
            warnings           = scannedData.warnings,
            // Historical contact data (preserve from DB — guest hasn't re-entered these)
            mobileNumber    = if (scannedData.mobileNumber.isNotBlank()) scannedData.mobileNumber else guest.mobileNumber,
            email           = guest.email,
            guestType       = guest.guestType,
            bookingSource   = guest.bookingSource,
            notes           = if (guest.notes.isNotBlank()) "Returning guest. Previous: ${guest.notes.take(100)}" else ""
        )
    }

    fun updateField(block: GuestFormState.() -> GuestFormState) {
        _state.value = _state.value.block()
    }

    fun selectRoom(room: RoomEntity) {
        _state.value = _state.value.copy(
            roomNumber = room.roomNumber, roomType = room.roomType.name,
            roomCost = room.basePrice.toString()
        )
    }

    /** Pre-fill the registration form from an OTA booking (MakeMyTrip, Booking.com, etc.) */
    fun applyOtaBooking(ota: OtaBookingEntity) {
        _state.value = _state.value.copy(
            fullName         = ota.guestName,
            mobileNumber     = ota.guestMobile,
            nationality      = ota.guestNationality,
            roomType         = ota.roomTypeRequested,
            roomNumber       = ota.roomNumberAssigned,
            totalGuests      = ota.totalGuests.toString(),
            checkInDateTime  = ota.checkInDate,
            checkOutDateTime = ota.checkOutDate,
            bookingSource    = BookingSource.ONLINE,
            notes            = buildString {
                append("OTA Booking: ${ota.otaPlatform.name} | ID: ${ota.otaBookingId}")
                if (ota.specialRequests.isNotBlank()) append(" | Requests: ${ota.specialRequests}")
                if (ota.mealPlan.isNotBlank()) append(" | Meal: ${ota.mealPlan}")
            },
            paymentMethod    = if (ota.isPrepaid) PaymentMethod.ONLINE else PaymentMethod.CASH,
            paymentStatus    = if (ota.isPrepaid) PaymentStatus.PAID else PaymentStatus.PENDING
        )
    }

    fun dismissDuplicateWarning() {
        _state.value = _state.value.copy(duplicateWarning = null)
    }

    fun saveGuest(context: Context? = null) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isSaving = true, error = null)
            try {
                val s = _state.value
                val serialNum = "LH-${System.currentTimeMillis().toString().takeLast(8)}"
                val invNum = "INV-${System.currentTimeMillis().toString().takeLast(6)}"
                val cost = s.roomCost.toDoubleOrNull() ?: 0.0
                val advance = s.advancePayment.toDoubleOrNull() ?: 0.0
                // Bug fix: totalAmount represents the full charge; advance is what was paid upfront.
                // paymentStatus auto-corrects if advance >= cost.
                val correctedPaymentStatus = when {
                    advance >= cost && cost > 0 -> PaymentStatus.PAID
                    advance > 0 -> PaymentStatus.PARTIAL
                    else -> s.paymentStatus
                }
                val guest = GuestEntity(
                    serialNumber = serialNum, fullName = s.fullName, dob = s.dob,
                    gender = s.gender, fullAddress = s.fullAddress, nationality = s.nationality,
                    documentType = s.documentType, documentNumber = s.documentNumber,
                    profilePhotoPath = s.profilePhotoPath, idFrontImagePath = s.idFrontImagePath,
                    idBackImagePath = s.idBackImagePath, mobileNumber = s.mobileNumber,
                    email = s.email,
                    roomNumber = s.roomNumber, roomType = s.roomType, roomCost = cost,
                    checkInDateTime = s.checkInDateTime, paymentStatus = correctedPaymentStatus,
                    paymentMethod = s.paymentMethod,
                    advancePayment = advance, totalAmount = cost,
                    totalGuests = s.totalGuests.toIntOrNull() ?: 1,
                    bookingSource = s.bookingSource, guestType = s.guestType,
                    staffName = s.staffName, invoiceNumber = invNum, notes = s.notes,
                    // New production fields
                    aadhaarNumber = s.aadhaarNumber, passportNumber = s.passportNumber,
                    licenseNumber = s.licenseNumber, pinCode = s.pinCode,
                    expiryDate = s.expiryDate, issueDate = s.issueDate,
                    parentName = s.parentName, guestPhotoPath = s.guestPhotoPath,
                    ocrConfidenceScore = s.ocrConfidenceScore,
                    scanTimestamp = System.currentTimeMillis()
                )
                val guestId = guestRepo.insertGuest(guest)
                // Update room status
                if (s.roomNumber.isNotEmpty()) {
                    roomRepo.getRoomByNumber(s.roomNumber)?.let {
                        roomRepo.updateRoom(it.copy(status = RoomStatus.OCCUPIED))
                    }
                }
                // Auto-sync to Excel
                if (context != null) {
                    try {
                        val syncManager = ExcelSyncManager(context, guestRepo)
                        val synced = syncManager.syncGuest(guestId)
                        _state.value = _state.value.copy(excelSynced = synced)
                    } catch (_: Exception) { /* Excel sync is best-effort */ }
                }
                _state.value = _state.value.copy(isSaving = false, isSaved = true, savedGuestId = guestId)
            } catch (e: Exception) {
                _state.value = _state.value.copy(isSaving = false, error = e.message)
            }
        }
    }

    class Factory(private val gR: GuestRepository, private val rR: RoomRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = GuestRegistrationViewModel(gR, rR) as T
    }
}
