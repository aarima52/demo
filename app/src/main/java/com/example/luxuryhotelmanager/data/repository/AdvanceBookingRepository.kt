package com.example.luxuryhotelmanager.data.repository

import com.example.luxuryhotelmanager.data.dao.AdvanceBookingDao
import com.example.luxuryhotelmanager.data.entity.AdvanceBookingEntity
import kotlinx.coroutines.flow.Flow

class AdvanceBookingRepository(private val dao: AdvanceBookingDao) {
    fun getAllBookings(): Flow<List<AdvanceBookingEntity>> = dao.getAllBookings()
    
    fun getUpcomingBookings(): Flow<List<AdvanceBookingEntity>> = dao.getUpcomingBookings()

    suspend fun getBookingById(id: Long): AdvanceBookingEntity? = dao.getBookingById(id)

    suspend fun insertBooking(booking: AdvanceBookingEntity): Long = dao.insertBooking(booking)

    suspend fun updateBooking(booking: AdvanceBookingEntity) = dao.updateBooking(booking)

    suspend fun deleteBooking(booking: AdvanceBookingEntity) = dao.deleteBooking(booking)
}
