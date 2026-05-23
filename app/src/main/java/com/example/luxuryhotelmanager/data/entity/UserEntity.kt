package com.example.luxuryhotelmanager.data.entity

import androidx.room.*
import kotlinx.serialization.Serializable

@Serializable
enum class UserRole {
    ADMIN, RECEPTIONIST
}

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(name = "username") val username: String,
    @ColumnInfo(name = "password_hash") val passwordHash: String,
    @ColumnInfo(name = "display_name") val displayName: String,
    @ColumnInfo(name = "role") val role: UserRole = UserRole.RECEPTIONIST,
    @ColumnInfo(name = "is_active") val isActive: Boolean = true,
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis()
)
