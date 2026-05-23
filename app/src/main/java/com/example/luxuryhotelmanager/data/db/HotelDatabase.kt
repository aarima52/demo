package com.example.luxuryhotelmanager.data.db

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.luxuryhotelmanager.data.dao.*
import com.example.luxuryhotelmanager.data.entity.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [GuestEntity::class, RoomEntity::class, UserEntity::class, OtaBookingEntity::class, AdvanceBookingEntity::class],
    version = 6,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class HotelDatabase : RoomDatabase() {
    abstract fun guestDao(): GuestDao
    abstract fun roomDao(): RoomDao
    abstract fun userDao(): UserDao
    abstract fun otaBookingDao(): OtaBookingDao
    abstract fun advanceBookingDao(): AdvanceBookingDao

    companion object {
        @Volatile
        private var INSTANCE: HotelDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE guests ADD COLUMN aadhaar_number TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE guests ADD COLUMN passport_number TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE guests ADD COLUMN license_number TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE guests ADD COLUMN pin_code TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE guests ADD COLUMN expiry_date TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE guests ADD COLUMN issue_date TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE guests ADD COLUMN parent_name TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE guests ADD COLUMN guest_photo_path TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE guests ADD COLUMN ocr_confidence_score REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE guests ADD COLUMN front_scan_quality REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE guests ADD COLUMN back_scan_quality REAL NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE guests ADD COLUMN scan_timestamp INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE guests ADD COLUMN front_image_enc_ref TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE guests ADD COLUMN back_image_enc_ref TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE guests ADD COLUMN is_excel_synced INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE guests ADD COLUMN excel_sync_timestamp INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE guests ADD COLUMN payment_method TEXT NOT NULL DEFAULT 'CASH'")
            }
        }

        /** v3 → v4: Add OTA bookings table for booking platform integration */
        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS ota_bookings (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        ota_platform TEXT NOT NULL DEFAULT 'MANUAL',
                        ota_booking_id TEXT NOT NULL DEFAULT '',
                        ota_booking_status TEXT NOT NULL DEFAULT 'PENDING',
                        guest_name TEXT NOT NULL DEFAULT '',
                        guest_email TEXT NOT NULL DEFAULT '',
                        guest_mobile TEXT NOT NULL DEFAULT '',
                        guest_nationality TEXT NOT NULL DEFAULT 'Indian',
                        total_guests INTEGER NOT NULL DEFAULT 1,
                        adults INTEGER NOT NULL DEFAULT 1,
                        children INTEGER NOT NULL DEFAULT 0,
                        room_type_requested TEXT NOT NULL DEFAULT '',
                        room_number_assigned TEXT NOT NULL DEFAULT '',
                        check_in_date INTEGER NOT NULL DEFAULT 0,
                        check_out_date INTEGER NOT NULL DEFAULT 0,
                        nights INTEGER NOT NULL DEFAULT 1,
                        total_amount REAL NOT NULL DEFAULT 0.0,
                        ota_commission REAL NOT NULL DEFAULT 0.0,
                        net_amount REAL NOT NULL DEFAULT 0.0,
                        payment_collected_by TEXT NOT NULL DEFAULT 'HOTEL',
                        is_prepaid INTEGER NOT NULL DEFAULT 0,
                        special_requests TEXT NOT NULL DEFAULT '',
                        meal_plan TEXT NOT NULL DEFAULT 'EP',
                        linked_guest_id INTEGER NOT NULL DEFAULT 0,
                        notes TEXT NOT NULL DEFAULT '',
                        created_at INTEGER NOT NULL DEFAULT 0,
                        updated_at INTEGER NOT NULL DEFAULT 0
                    )
                """.trimIndent())
            }
        }

        /** v4 → v5: Add guest email field (admin editable) */
        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE guests ADD COLUMN email TEXT NOT NULL DEFAULT ''")
            }
        }

        /** v5 → v6: Add advance_bookings table */
        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS advance_bookings (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        guest_name TEXT NOT NULL,
                        mobile_number TEXT NOT NULL,
                        room_preferences TEXT NOT NULL,
                        expected_check_in_time INTEGER NOT NULL,
                        expected_check_out_time INTEGER NOT NULL,
                        advance_amount_paid REAL NOT NULL,
                        reminder_time_ms INTEGER NOT NULL,
                        status TEXT NOT NULL,
                        created_at INTEGER NOT NULL
                    )
                """.trimIndent())
            }
        }

        fun getDatabase(context: Context): HotelDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    HotelDatabase::class.java,
                    "luxury_hotel_database"
                )
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                .addCallback(DatabaseCallback())
                .build()
                INSTANCE = instance
                instance
            }
        }
    }

    private class DatabaseCallback : Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            INSTANCE?.let { database ->
                CoroutineScope(Dispatchers.IO).launch {
                    populateRooms(database.roomDao())
                }
            }
        }

        private suspend fun populateRooms(roomDao: RoomDao) {
            val rooms = mutableListOf<RoomEntity>()
            for (i in 1..10) {
                val num = if (i < 10) "10$i" else "110"
                rooms.add(RoomEntity(roomNumber = num, roomType = RoomType.STANDARD, floor = 1, basePrice = 2500.0))
            }
            for (i in 1..10) {
                val num = if (i < 10) "20$i" else "210"
                rooms.add(RoomEntity(roomNumber = num, roomType = RoomType.DELUXE, floor = 2, basePrice = 4500.0))
            }
            for (i in 1..5) {
                rooms.add(RoomEntity(roomNumber = "30$i", roomType = RoomType.SUITE, floor = 3, basePrice = 8000.0))
            }
            for (i in 6..9) {
                rooms.add(RoomEntity(roomNumber = "30$i", roomType = RoomType.FAMILY, floor = 3, basePrice = 6000.0))
            }
            rooms.add(RoomEntity(roomNumber = "310", roomType = RoomType.FAMILY, floor = 3, basePrice = 6000.0))
            rooms.add(RoomEntity(roomNumber = "401", roomType = RoomType.PRESIDENTIAL, floor = 4, basePrice = 15000.0))
            rooms.add(RoomEntity(roomNumber = "402", roomType = RoomType.PRESIDENTIAL, floor = 4, basePrice = 15000.0))
            rooms.add(RoomEntity(roomNumber = "403", roomType = RoomType.ACCESSIBLE, floor = 4, basePrice = 3000.0))
            rooms.add(RoomEntity(roomNumber = "404", roomType = RoomType.ACCESSIBLE, floor = 4, basePrice = 3000.0))
            roomDao.insertRooms(rooms)
        }
    }
}
