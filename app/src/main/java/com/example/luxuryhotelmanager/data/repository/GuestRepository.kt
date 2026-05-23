package com.example.luxuryhotelmanager.data.repository

import com.example.luxuryhotelmanager.data.dao.GuestDao
import com.example.luxuryhotelmanager.data.entity.GuestEntity
import kotlinx.coroutines.flow.Flow

class GuestRepository(private val guestDao: GuestDao) {
    fun getAllGuests(): Flow<List<GuestEntity>> = guestDao.getAllGuests()
    fun getActiveGuests(): Flow<List<GuestEntity>> = guestDao.getActiveGuests()
    fun getCheckedOutGuests(): Flow<List<GuestEntity>> = guestDao.getCheckedOutGuests()
    fun searchGuests(query: String): Flow<List<GuestEntity>> = guestDao.searchGuests(query)
    fun getGuestById(id: Long): Flow<GuestEntity?> = guestDao.getGuestById(id)
    fun getActiveGuestCount(): Flow<Int> = guestDao.getActiveGuestCount()
    fun getTodayCheckInCount(s: Long, e: Long): Flow<Int> = guestDao.getTodayCheckInCount(s, e)
    fun getTodayCheckOutCount(s: Long, e: Long): Flow<Int> = guestDao.getTodayCheckOutCount(s, e)
    fun getTodayRevenue(s: Long, e: Long): Flow<Double> = guestDao.getTodayRevenue(s, e)
    fun getMonthlyRevenue(s: Long, e: Long): Flow<Double> = guestDao.getMonthlyRevenue(s, e)
    fun getPendingPaymentCount(): Flow<Int> = guestDao.getPendingPaymentCount()
    suspend fun insertGuest(guest: GuestEntity): Long = guestDao.insertGuest(guest)
    suspend fun updateGuest(guest: GuestEntity) = guestDao.updateGuest(guest)
    suspend fun deleteGuest(guest: GuestEntity) = guestDao.deleteGuest(guest)
    suspend fun getAllGuestsSnapshot(): List<GuestEntity> = guestDao.getAllGuestsSnapshot()
    suspend fun getTotalGuestCount(): Int = guestDao.getTotalGuestCount()

    // === NEW PRODUCTION METHODS ===
    suspend fun getUnsyncedGuests(): List<GuestEntity> = guestDao.getUnsyncedGuests()
    suspend fun markExcelSynced(guestId: Long, timestamp: Long) = guestDao.markExcelSynced(guestId, timestamp)
    suspend fun getGuestsByDateRange(start: Long, end: Long): List<GuestEntity> = guestDao.getGuestsByDateRange(start, end)
    suspend fun getGuestsByPaymentStatus(status: String): List<GuestEntity> = guestDao.getGuestsByPaymentStatus(status)
    suspend fun getGuestsByRoom(roomNumber: String): List<GuestEntity> = guestDao.getGuestsByRoom(roomNumber)
    suspend fun findByDocumentNumber(docNumber: String): GuestEntity? = guestDao.findByDocumentNumber(docNumber)
    fun getUnsyncedCount(): Flow<Int> = guestDao.getUnsyncedCount()
    // Efficient single-row fetch by ID (no full table scan)
    suspend fun getGuestByIdSnapshot(guestId: Long): GuestEntity? = guestDao.getGuestByIdSnapshot(guestId)
    fun getGuestsByDocumentNumber(docNum: String): kotlinx.coroutines.flow.Flow<List<GuestEntity>> = guestDao.getGuestsByDocumentNumber(docNum)
}
