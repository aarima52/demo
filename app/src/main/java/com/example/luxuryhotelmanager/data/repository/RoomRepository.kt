package com.example.luxuryhotelmanager.data.repository

import com.example.luxuryhotelmanager.data.dao.RoomDao
import com.example.luxuryhotelmanager.data.entity.RoomEntity
import com.example.luxuryhotelmanager.data.entity.RoomStatus
import kotlinx.coroutines.flow.Flow

class RoomRepository(private val roomDao: RoomDao) {
    fun getAllRooms(): Flow<List<RoomEntity>> = roomDao.getAllRooms()
    fun getRoomsByStatus(status: RoomStatus): Flow<List<RoomEntity>> = roomDao.getRoomsByStatus(status)
    fun getAvailableRoomCount(): Flow<Int> = roomDao.getAvailableRoomCount()
    fun getOccupiedRoomCount(): Flow<Int> = roomDao.getOccupiedRoomCount()
    fun getTotalRoomCount(): Flow<Int> = roomDao.getTotalRoomCount()
    suspend fun getRoomByNumber(roomNumber: String): RoomEntity? = roomDao.getRoomByNumber(roomNumber)
    suspend fun updateRoom(room: RoomEntity) = roomDao.updateRoom(room)
    suspend fun getFirstAvailableRoom(): RoomEntity? = roomDao.getFirstAvailableRoom()
    suspend fun getRoomCount(): Int = roomDao.getRoomCount()
    suspend fun insertRoom(room: RoomEntity): Long = roomDao.insertRoom(room)
    suspend fun deleteRoom(room: RoomEntity) = roomDao.deleteRoom(room)
}
