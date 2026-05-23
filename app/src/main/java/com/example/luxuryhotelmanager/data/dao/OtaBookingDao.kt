package com.example.luxuryhotelmanager.data.dao

import androidx.room.*
import com.example.luxuryhotelmanager.data.entity.OtaBookingEntity
import com.example.luxuryhotelmanager.data.entity.OtaBookingStatus
import com.example.luxuryhotelmanager.data.entity.OtaPlatform
import kotlinx.coroutines.flow.Flow

@Dao
interface OtaBookingDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBooking(booking: OtaBookingEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBookings(bookings: List<OtaBookingEntity>)

    @Update
    suspend fun updateBooking(booking: OtaBookingEntity)

    @Delete
    suspend fun deleteBooking(booking: OtaBookingEntity)

    @Query("SELECT * FROM ota_bookings ORDER BY check_in_date ASC")
    fun getAllBookings(): Flow<List<OtaBookingEntity>>

    @Query("SELECT * FROM ota_bookings WHERE ota_booking_status = :status ORDER BY check_in_date ASC")
    fun getBookingsByStatus(status: OtaBookingStatus): Flow<List<OtaBookingEntity>>

    @Query("SELECT * FROM ota_bookings WHERE ota_booking_status = 'PENDING' OR ota_booking_status = 'CONFIRMED' ORDER BY check_in_date ASC")
    fun getPendingBookings(): Flow<List<OtaBookingEntity>>

    @Query("SELECT * FROM ota_bookings WHERE ota_platform = :platform ORDER BY check_in_date ASC")
    fun getBookingsByPlatform(platform: OtaPlatform): Flow<List<OtaBookingEntity>>

    @Query("SELECT * FROM ota_bookings WHERE id = :id")
    fun getBookingById(id: Long): Flow<OtaBookingEntity?>

    @Query("SELECT * FROM ota_bookings WHERE ota_booking_id = :otaId LIMIT 1")
    suspend fun findByOtaBookingId(otaId: String): OtaBookingEntity?

    @Query("SELECT COUNT(*) FROM ota_bookings WHERE ota_booking_status = 'PENDING' OR ota_booking_status = 'CONFIRMED'")
    fun getPendingBookingCount(): Flow<Int>

    @Query("SELECT * FROM ota_bookings WHERE check_in_date >= :startMs AND check_in_date < :endMs ORDER BY check_in_date ASC")
    fun getBookingsByDateRange(startMs: Long, endMs: Long): Flow<List<OtaBookingEntity>>

    @Query("SELECT * FROM ota_bookings WHERE guest_name LIKE '%' || :query || '%' OR guest_mobile LIKE '%' || :query || '%' OR ota_booking_id LIKE '%' || :query || '%' ORDER BY created_at DESC")
    fun searchBookings(query: String): Flow<List<OtaBookingEntity>>

    @Query("UPDATE ota_bookings SET ota_booking_status = :status, linked_guest_id = :guestId, updated_at = :now WHERE id = :bookingId")
    suspend fun markCheckedIn(bookingId: Long, guestId: Long, status: OtaBookingStatus, now: Long)

    @Query("SELECT COUNT(*) FROM ota_bookings WHERE ota_booking_status = 'PENDING' OR ota_booking_status = 'CONFIRMED'")
    suspend fun getPendingCount(): Int
}
