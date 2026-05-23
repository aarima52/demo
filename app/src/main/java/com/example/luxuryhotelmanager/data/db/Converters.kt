package com.example.luxuryhotelmanager.data.db

import androidx.room.TypeConverter
import com.example.luxuryhotelmanager.data.entity.*

class Converters {
    @TypeConverter fun fromDocumentType(value: DocumentType): String = value.name
    @TypeConverter fun toDocumentType(value: String): DocumentType = DocumentType.valueOf(value)
    @TypeConverter fun fromPaymentStatus(value: PaymentStatus): String = value.name
    @TypeConverter fun toPaymentStatus(value: String): PaymentStatus = PaymentStatus.valueOf(value)
    @TypeConverter fun fromBookingSource(value: BookingSource): String = value.name
    @TypeConverter fun toBookingSource(value: String): BookingSource = BookingSource.valueOf(value)
    @TypeConverter fun fromGuestType(value: GuestType): String = value.name
    @TypeConverter fun toGuestType(value: String): GuestType = GuestType.valueOf(value)
    @TypeConverter fun fromRoomStatus(value: RoomStatus): String = value.name
    @TypeConverter fun toRoomStatus(value: String): RoomStatus = RoomStatus.valueOf(value)
    @TypeConverter fun fromRoomType(value: RoomType): String = value.name
    @TypeConverter fun toRoomType(value: String): RoomType = RoomType.valueOf(value)
    @TypeConverter fun fromUserRole(value: UserRole): String = value.name
    @TypeConverter fun toUserRole(value: String): UserRole = UserRole.valueOf(value)
}
