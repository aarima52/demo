package com.example.luxuryhotelmanager.data.dao

import androidx.room.*
import com.example.luxuryhotelmanager.data.entity.RoomEntity
import com.example.luxuryhotelmanager.data.entity.RoomStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface RoomDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRoom(room: RoomEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRooms(rooms: List<RoomEntity>)

    @Update
    suspend fun updateRoom(room: RoomEntity)

    @Delete
    suspend fun deleteRoom(room: RoomEntity)

    @Query("SELECT * FROM rooms ORDER BY room_number ASC")
    fun getAllRooms(): Flow<List<RoomEntity>>

    @Query("SELECT * FROM rooms WHERE status = :status ORDER BY room_number ASC")
    fun getRoomsByStatus(status: RoomStatus): Flow<List<RoomEntity>>

    @Query("SELECT * FROM rooms WHERE room_number = :roomNumber")
    suspend fun getRoomByNumber(roomNumber: String): RoomEntity?

    @Query("SELECT COUNT(*) FROM rooms WHERE status = 'AVAILABLE'")
    fun getAvailableRoomCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM rooms WHERE status = 'OCCUPIED'")
    fun getOccupiedRoomCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM rooms")
    fun getTotalRoomCount(): Flow<Int>

    @Query("SELECT * FROM rooms WHERE status = 'AVAILABLE' ORDER BY room_number ASC LIMIT 1")
    suspend fun getFirstAvailableRoom(): RoomEntity?

    @Query("SELECT COUNT(*) FROM rooms")
    suspend fun getRoomCount(): Int
}
