package com.voxrelay.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "activity_log")
data class ActivityEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestamp: Long,
    val command: String,
    val transcript: String?,
    val source: String,              // "VOICE" or "MANUAL"
    val controllerResponse: String?,
    val result: String,              // "ACKNOWLEDGED", "FAILED", "TIMEOUT", "DISCONNECTED"
    val deviceId: String
)
