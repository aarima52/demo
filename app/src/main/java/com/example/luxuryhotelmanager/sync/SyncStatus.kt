package com.example.luxuryhotelmanager.sync

data class SyncStatus(
    val pendingCount: Int,
    val lastSyncTimestamp: Long,
    val lastSyncSuccess: Boolean,
    val masterFilePath: String,
    val totalRecords: Int
)
