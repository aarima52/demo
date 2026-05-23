package com.example.luxuryhotelmanager.data.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "advance_bookings")
data class AdvanceBookingEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    @ColumnInfo(name = "guest_name")
    val guestName: String,
    @ColumnInfo(name = "mobile_number")
    val mobileNumber: String,
    @ColumnInfo(name = "room_preferences")
    val roomPreferences: String,
    @ColumnInfo(name = "expected_check_in_time")
    val expectedCheckInTime: Long,
    @ColumnInfo(name = "expected_check_out_time")
    val expectedCheckOutTime: Long,
    @ColumnInfo(name = "advance_amount_paid")
    val advanceAmountPaid: Double,
    @ColumnInfo(name = "reminder_time_ms")
    val reminderTimeMs: Long,
    @ColumnInfo(name = "status")
    val status: String = "UPCOMING", // UPCOMING, CHECKED_IN, CANCELLED
    @ColumnInfo(name = "created_at")
    val createdAt: Long = System.currentTimeMillis()
)
