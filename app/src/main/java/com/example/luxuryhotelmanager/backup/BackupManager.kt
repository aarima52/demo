package com.example.luxuryhotelmanager.backup

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

object BackupManager {
    private val dateFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())
    private const val DB_NAME = "luxury_hotel_database"

    /**
     * Returns app-scoped external backup directory.
     * Uses getExternalFilesDir — no special permissions needed on any API level.
     * Files are accessible by the user via file manager under:
     *   Android/data/com.example.luxuryhotelmanager/files/Backup/
     */
    private fun getBackupDir(context: Context): File {
        val dir = File(context.getExternalFilesDir(null), "Backup")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    suspend fun backupDatabase(context: Context): File? = withContext(Dispatchers.IO) {
        return@withContext try {
            val dbPath = context.getDatabasePath(DB_NAME)
            if (!dbPath.exists()) return@withContext null

            val timestamp = dateFormat.format(Date())
            val backupDir = getBackupDir(context)
            val backupFile = File(backupDir, "backup_$timestamp.db")

            // Copy main db file
            dbPath.copyTo(backupFile, overwrite = true)

            // Also copy WAL and SHM if they exist (for in-progress transactions)
            val walFile = File(dbPath.path + "-wal")
            val shmFile = File(dbPath.path + "-shm")
            if (walFile.exists()) walFile.copyTo(File(backupDir, "backup_$timestamp.db-wal"), overwrite = true)
            if (shmFile.exists()) shmFile.copyTo(File(backupDir, "backup_$timestamp.db-shm"), overwrite = true)

            backupFile
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    suspend fun restoreDatabase(context: Context, backupFile: File): Boolean = withContext(Dispatchers.IO) {
        return@withContext try {
            if (!backupFile.exists()) return@withContext false
            val dbPath = context.getDatabasePath(DB_NAME)
            dbPath.parentFile?.mkdirs()
            backupFile.copyTo(dbPath, overwrite = true)

            // Copy WAL and SHM if available
            val walBackup = File(backupFile.path + "-wal")
            val shmBackup = File(backupFile.path + "-shm")
            if (walBackup.exists()) walBackup.copyTo(File(dbPath.path + "-wal"), overwrite = true)
            if (shmBackup.exists()) shmBackup.copyTo(File(dbPath.path + "-shm"), overwrite = true)

            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    fun listBackups(context: Context): List<File> {
        val backupDir = getBackupDir(context)
        return backupDir.listFiles { f -> f.name.endsWith(".db") }
            ?.sortedByDescending { it.lastModified() }
            ?: emptyList()
    }

    /**
     * Shares a backup file via Android share sheet so the user can copy it
     * to Google Drive, WhatsApp, email, Downloads, etc.
     */
    fun shareBackup(context: Context, backupFile: File) {
        try {
            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                backupFile
            )
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "application/octet-stream"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Luxinn Hotel Backup — ${backupFile.name}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share Backup File"))
        } catch (e: Exception) {
            Toast.makeText(context, "Could not share backup: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }
}
