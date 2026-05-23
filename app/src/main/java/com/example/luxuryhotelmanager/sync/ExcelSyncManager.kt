package com.example.luxuryhotelmanager.sync

import android.content.Context
import com.example.luxuryhotelmanager.data.repository.GuestRepository
import com.example.luxuryhotelmanager.export.ExcelExporter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Coordinates Excel synchronization after guest registration.
 */
class ExcelSyncManager(
    private val context: Context,
    private val guestRepository: GuestRepository
) {
    /**
     * Sync a specific guest immediately after registration.
     */
    suspend fun syncGuest(guestId: Long): Boolean = withContext(Dispatchers.IO) {
        try {
            // Bug fix: use direct ID lookup instead of loading ALL guests and filtering
            val guest = guestRepository.getGuestByIdSnapshot(guestId) ?: return@withContext false
            val success = ExcelExporter.appendGuest(context, guest)
            if (success) {
                guestRepository.markExcelSynced(guestId, System.currentTimeMillis())
            }
            success
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    /**
     * Sync all pending (unsynced) guests.
     */
    suspend fun syncAllPending(): Int = withContext(Dispatchers.IO) {
        try {
            val unsynced = guestRepository.getUnsyncedGuests()
            if (unsynced.isEmpty()) return@withContext 0
            val success = ExcelExporter.appendGuests(context, unsynced)
            if (success) {
                val now = System.currentTimeMillis()
                unsynced.forEach { guestRepository.markExcelSynced(it.id, now) }
            }
            if (success) unsynced.size else 0
        } catch (e: Exception) {
            e.printStackTrace()
            0
        }
    }

    /**
     * Get current sync status.
     */
    suspend fun getSyncStatus(): SyncStatus = withContext(Dispatchers.IO) {
        val masterFile = ExcelExporter.getMasterFilePath(context)
        val unsynced = guestRepository.getUnsyncedGuests()
        val total = guestRepository.getTotalGuestCount()
        SyncStatus(
            pendingCount = unsynced.size,
            lastSyncTimestamp = if (masterFile.exists()) masterFile.lastModified() else 0L,
            lastSyncSuccess = unsynced.isEmpty(),
            masterFilePath = masterFile.absolutePath,
            totalRecords = total
        )
    }

    /**
     * Generate and export daily report.
     */
    suspend fun generateDailyReport(date: Long): String? = withContext(Dispatchers.IO) {
        val guests = guestRepository.getAllGuestsSnapshot()
        ExcelExporter.exportDailyReport(context, guests, date)?.absolutePath
    }

    /**
     * Generate and export monthly report.
     */
    suspend fun generateMonthlyReport(month: Int, year: Int): String? = withContext(Dispatchers.IO) {
        val guests = guestRepository.getAllGuestsSnapshot()
        ExcelExporter.exportMonthlyReport(context, guests, month, year)?.absolutePath
    }
}
