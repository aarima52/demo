package com.example.luxuryhotelmanager.data.dao

import androidx.room.*
import com.example.luxuryhotelmanager.data.entity.GuestEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface GuestDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGuest(guest: GuestEntity): Long

    @Update
    suspend fun updateGuest(guest: GuestEntity)

    @Delete
    suspend fun deleteGuest(guest: GuestEntity)

    @Query("SELECT * FROM guests ORDER BY created_at DESC")
    fun getAllGuests(): Flow<List<GuestEntity>>

    @Query("SELECT * FROM guests WHERE id = :guestId")
    fun getGuestById(guestId: Long): Flow<GuestEntity?>

    @Query("SELECT * FROM guests WHERE is_checked_out = 0 ORDER BY check_in_date_time DESC")
    fun getActiveGuests(): Flow<List<GuestEntity>>

    @Query("SELECT * FROM guests WHERE is_checked_out = 1 ORDER BY check_out_date_time DESC")
    fun getCheckedOutGuests(): Flow<List<GuestEntity>>

    @Query("SELECT * FROM guests WHERE full_name LIKE '%' || :query || '%' OR mobile_number LIKE '%' || :query || '%' OR room_number LIKE '%' || :query || '%' OR document_number LIKE '%' || :query || '%' ORDER BY created_at DESC")
    fun searchGuests(query: String): Flow<List<GuestEntity>>

    @Query("SELECT COUNT(*) FROM guests WHERE is_checked_out = 0")
    fun getActiveGuestCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM guests WHERE check_in_date_time >= :startOfDay AND check_in_date_time < :endOfDay")
    fun getTodayCheckInCount(startOfDay: Long, endOfDay: Long): Flow<Int>

    @Query("SELECT COUNT(*) FROM guests WHERE check_out_date_time >= :startOfDay AND check_out_date_time < :endOfDay AND is_checked_out = 1")
    fun getTodayCheckOutCount(startOfDay: Long, endOfDay: Long): Flow<Int>

    @Query("SELECT COALESCE(SUM(total_amount), 0.0) FROM guests WHERE check_in_date_time >= :startOfDay AND check_in_date_time < :endOfDay")
    fun getTodayRevenue(startOfDay: Long, endOfDay: Long): Flow<Double>

    @Query("SELECT COALESCE(SUM(total_amount), 0.0) FROM guests WHERE check_in_date_time >= :startOfMonth AND check_in_date_time < :endOfMonth")
    fun getMonthlyRevenue(startOfMonth: Long, endOfMonth: Long): Flow<Double>

    @Query("SELECT COUNT(*) FROM guests WHERE payment_status = 'PENDING'")
    fun getPendingPaymentCount(): Flow<Int>

    @Query("SELECT * FROM guests ORDER BY created_at DESC")
    suspend fun getAllGuestsSnapshot(): List<GuestEntity>

    @Query("SELECT COUNT(*) FROM guests")
    suspend fun getTotalGuestCount(): Int

    // === NEW PRODUCTION QUERIES ===

    @Query("SELECT * FROM guests WHERE is_excel_synced = 0 ORDER BY created_at ASC")
    suspend fun getUnsyncedGuests(): List<GuestEntity>

    @Query("UPDATE guests SET is_excel_synced = 1, excel_sync_timestamp = :timestamp WHERE id = :guestId")
    suspend fun markExcelSynced(guestId: Long, timestamp: Long)

    @Query("SELECT * FROM guests WHERE check_in_date_time >= :start AND check_in_date_time < :end ORDER BY check_in_date_time DESC")
    suspend fun getGuestsByDateRange(start: Long, end: Long): List<GuestEntity>

    @Query("SELECT * FROM guests WHERE payment_status = :status ORDER BY created_at DESC")
    suspend fun getGuestsByPaymentStatus(status: String): List<GuestEntity>

    @Query("SELECT * FROM guests WHERE room_number = :roomNumber ORDER BY check_in_date_time DESC")
    suspend fun getGuestsByRoom(roomNumber: String): List<GuestEntity>

    @Query("SELECT * FROM guests WHERE document_number = :docNumber OR aadhaar_number = :docNumber OR passport_number = :docNumber LIMIT 1")
    suspend fun findByDocumentNumber(docNumber: String): GuestEntity?

    @Query("SELECT COUNT(*) FROM guests WHERE is_excel_synced = 0")
    fun getUnsyncedCount(): Flow<Int>

    // Direct suspend fetch by ID (avoids loading all guests just to find one)
    @Query("SELECT * FROM guests WHERE id = :guestId LIMIT 1")
    suspend fun getGuestByIdSnapshot(guestId: Long): GuestEntity?

    @Query("SELECT * FROM guests WHERE document_number = :docNum OR aadhaar_number = :docNum ORDER BY check_in_date_time DESC")
    fun getGuestsByDocumentNumber(docNum: String): Flow<List<GuestEntity>>
}
