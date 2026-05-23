package com.example.luxuryhotelmanager.data.entity

import androidx.room.*
import kotlinx.serialization.Serializable

@Serializable
enum class RoomStatus {
    AVAILABLE, OCCUPIED, RESERVED, MAINTENANCE, CHECKOUT_PENDING
}

@Serializable
enum class RoomType {
    STANDARD, DELUXE, SUITE, PRESIDENTIAL, FAMILY, ACCESSIBLE
}

@Entity(tableName = "rooms")
data class RoomEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "room_number") val roomNumber: String,
    @ColumnInfo(name = "room_type") val roomType: RoomType = RoomType.STANDARD,
    @ColumnInfo(name = "floor") val floor: Int = 1,
    @ColumnInfo(name = "base_price") val basePrice: Double = 0.0,
    @ColumnInfo(name = "status") val status: RoomStatus = RoomStatus.AVAILABLE,
    @ColumnInfo(name = "current_guest_id") val currentGuestId: Long? = null,
    @ColumnInfo(name = "notes") val notes: String = ""
)
