package com.example.luxuryhotelmanager.data.entity

import androidx.room.*
import kotlinx.serialization.Serializable

/** Which OTA platform the booking came from */
@Serializable
enum class OtaPlatform {
    MAKEMYTRIP,
    BOOKING_COM,
    GOIBIBO,
    AIRBNB,
    OYO,
    AGODA,
    EXPEDIA,
    TRIPADVISOR,
    YATRA,
    DIRECT_WEBSITE,
    JUSTDIAL,
    MANUAL
}

/** Lifecycle status of an OTA booking */
@Serializable
enum class OtaBookingStatus {
    PENDING,        // Received from OTA, not yet checked-in
    CONFIRMED,      // Hotel confirmed the booking
    CHECKED_IN,     // Guest has arrived and checked in
    CHECKED_OUT,    // Stay completed
    CANCELLED,      // Booking cancelled
    NO_SHOW         // Guest never arrived
}

/**
 * Represents a booking received from an Online Travel Agency (OTA)
 * like MakeMyTrip, Booking.com, Goibibo, Airbnb etc.
 *
 * When status = PENDING, front desk can review and convert to a GuestEntity
 * by pressing "Check In" — which copies all data to GuestRegistrationScreen.
 */
@Entity(tableName = "ota_bookings")
data class OtaBookingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,

    // OTA-specific identifiers
    @ColumnInfo(name = "ota_platform")       val otaPlatform: OtaPlatform = OtaPlatform.MANUAL,
    @ColumnInfo(name = "ota_booking_id")     val otaBookingId: String = "",      // e.g. MMT12345678
    @ColumnInfo(name = "ota_booking_status") val otaBookingStatus: OtaBookingStatus = OtaBookingStatus.PENDING,

    // Guest info (pre-filled from OTA)
    @ColumnInfo(name = "guest_name")         val guestName: String = "",
    @ColumnInfo(name = "guest_email")        val guestEmail: String = "",
    @ColumnInfo(name = "guest_mobile")       val guestMobile: String = "",
    @ColumnInfo(name = "guest_nationality")  val guestNationality: String = "Indian",
    @ColumnInfo(name = "total_guests")       val totalGuests: Int = 1,
    @ColumnInfo(name = "adults")             val adults: Int = 1,
    @ColumnInfo(name = "children")           val children: Int = 0,

    // Stay details
    @ColumnInfo(name = "room_type_requested") val roomTypeRequested: String = "",
    @ColumnInfo(name = "room_number_assigned") val roomNumberAssigned: String = "",
    @ColumnInfo(name = "check_in_date")      val checkInDate: Long = 0L,
    @ColumnInfo(name = "check_out_date")     val checkOutDate: Long = 0L,
    @ColumnInfo(name = "nights")             val nights: Int = 1,

    // Payment info from OTA
    @ColumnInfo(name = "total_amount")       val totalAmount: Double = 0.0,
    @ColumnInfo(name = "ota_commission")     val otaCommission: Double = 0.0,    // % OTA charges
    @ColumnInfo(name = "net_amount")         val netAmount: Double = 0.0,        // totalAmount - commission
    @ColumnInfo(name = "payment_collected_by") val paymentCollectedBy: String = "HOTEL", // HOTEL or OTA
    @ColumnInfo(name = "is_prepaid")         val isPrepaid: Boolean = false,

    // Special requests from guest
    @ColumnInfo(name = "special_requests")   val specialRequests: String = "",
    @ColumnInfo(name = "meal_plan")          val mealPlan: String = "EP",        // EP/CP/MAP/AP

    // Internal tracking
    @ColumnInfo(name = "linked_guest_id")    val linkedGuestId: Long = 0L,       // Set after check-in
    @ColumnInfo(name = "notes")              val notes: String = "",
    @ColumnInfo(name = "created_at")         val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(name = "updated_at")         val updatedAt: Long = System.currentTimeMillis()
)
