package com.example.luxuryhotelmanager.data.repository

import com.example.luxuryhotelmanager.data.dao.OtaBookingDao
import com.example.luxuryhotelmanager.data.entity.OtaBookingEntity
import com.example.luxuryhotelmanager.data.entity.OtaBookingStatus
import com.example.luxuryhotelmanager.data.entity.OtaPlatform
import kotlinx.coroutines.flow.Flow

class OtaBookingRepository(private val dao: OtaBookingDao) {

    fun getAllBookings(): Flow<List<OtaBookingEntity>> = dao.getAllBookings()

    fun getPendingBookings(): Flow<List<OtaBookingEntity>> = dao.getPendingBookings()

    fun getBookingsByPlatform(platform: OtaPlatform): Flow<List<OtaBookingEntity>> =
        dao.getBookingsByPlatform(platform)

    fun getBookingById(id: Long): Flow<OtaBookingEntity?> = dao.getBookingById(id)

    fun searchBookings(query: String): Flow<List<OtaBookingEntity>> = dao.searchBookings(query)

    fun getPendingBookingCount(): Flow<Int> = dao.getPendingBookingCount()

    fun getBookingsByDateRange(startMs: Long, endMs: Long): Flow<List<OtaBookingEntity>> =
        dao.getBookingsByDateRange(startMs, endMs)

    suspend fun insertBooking(booking: OtaBookingEntity): Long = dao.insertBooking(booking)

    suspend fun insertBookings(bookings: List<OtaBookingEntity>) = dao.insertBookings(bookings)

    suspend fun updateBooking(booking: OtaBookingEntity) = dao.updateBooking(booking)

    suspend fun deleteBooking(booking: OtaBookingEntity) = dao.deleteBooking(booking)

    suspend fun findByOtaBookingId(otaId: String): OtaBookingEntity? =
        dao.findByOtaBookingId(otaId)

    /** Mark booking as checked-in and link to the created GuestEntity */
    suspend fun markCheckedIn(bookingId: Long, guestId: Long) {
        dao.markCheckedIn(
            bookingId = bookingId,
            guestId = guestId,
            status = OtaBookingStatus.CHECKED_IN,
            now = System.currentTimeMillis()
        )
    }

    suspend fun cancelBooking(booking: OtaBookingEntity) {
        dao.updateBooking(
            booking.copy(
                otaBookingStatus = OtaBookingStatus.CANCELLED,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun confirmBooking(booking: OtaBookingEntity) {
        dao.updateBooking(
            booking.copy(
                otaBookingStatus = OtaBookingStatus.CONFIRMED,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    /** Generate a unique internal booking ID (used when manually entered) */
    fun generateBookingId(platform: OtaPlatform): String {
        val prefix = when (platform) {
            OtaPlatform.MAKEMYTRIP    -> "MMT"
            OtaPlatform.BOOKING_COM   -> "BKG"
            OtaPlatform.GOIBIBO      -> "GIB"
            OtaPlatform.AIRBNB       -> "ABB"
            OtaPlatform.OYO          -> "OYO"
            OtaPlatform.AGODA        -> "AGD"
            OtaPlatform.EXPEDIA      -> "EXP"
            OtaPlatform.TRIPADVISOR  -> "TRP"
            OtaPlatform.YATRA        -> "YTR"
            OtaPlatform.DIRECT_WEBSITE -> "WEB"
            OtaPlatform.JUSTDIAL       -> "JDL"
            OtaPlatform.MANUAL         -> "MNL"
        }
        return "$prefix${System.currentTimeMillis().toString().takeLast(8)}"
    }
}
