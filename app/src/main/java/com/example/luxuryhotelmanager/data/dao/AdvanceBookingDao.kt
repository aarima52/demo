package com.example.luxuryhotelmanager.data.dao

import androidx.room.*
import com.example.luxuryhotelmanager.data.entity.AdvanceBookingEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AdvanceBookingDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBooking(booking: AdvanceBookingEntity): Long

    @Update
    suspend fun updateBooking(booking: AdvanceBookingEntity)

    @Delete
    suspend fun deleteBooking(booking: AdvanceBookingEntity)

    @Query("SELECT * FROM advance_bookings ORDER BY expected_check_in_time ASC")
    fun getAllBookings(): Flow<List<AdvanceBookingEntity>>

    @Query("SELECT * FROM advance_bookings WHERE status = 'UPCOMING' ORDER BY expected_check_in_time ASC")
    fun getUpcomingBookings(): Flow<List<AdvanceBookingEntity>>

    @Query("SELECT * FROM advance_bookings WHERE id = :id")
    suspend fun getBookingById(id: Long): AdvanceBookingEntity?
}
