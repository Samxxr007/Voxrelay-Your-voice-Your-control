package com.voxrelay.app.data.repository

import com.voxrelay.app.data.local.ActivityDao
import com.voxrelay.app.data.local.ActivityEntity
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ActivityRepository @Inject constructor(
    private val activityDao: ActivityDao
) {
    fun observeAll(): Flow<List<ActivityEntity>> = activityDao.observeAll()

    fun observeRecent(limit: Int = 3): Flow<List<ActivityEntity>> = activityDao.observeRecent(limit)

    suspend fun logEvent(
        command: String,
        transcript: String?,
        source: String,
        controllerResponse: String?,
        result: String,
        deviceId: String
    ) {
        activityDao.insert(
            ActivityEntity(
                timestamp = System.currentTimeMillis(),
                command = command,
                transcript = transcript,
                source = source,
                controllerResponse = controllerResponse,
                result = result,
                deviceId = deviceId
            )
        )
    }

    suspend fun clearAll() {
        activityDao.clearAll()
    }

    suspend fun exportToCsv(): String {
        val rows = activityDao.getAllSnapshot()
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        val sb = StringBuilder()
        sb.appendLine("id,timestamp,command,transcript,source,controller_response,result,device_id")
        for (row in rows) {
            val timeStr = sdf.format(Date(row.timestamp))
            sb.append(row.id).append(',')
                .append(escapeCsv(timeStr)).append(',')
                .append(escapeCsv(row.command)).append(',')
                .append(escapeCsv(row.transcript.orEmpty())).append(',')
                .append(escapeCsv(row.source)).append(',')
                .append(escapeCsv(row.controllerResponse.orEmpty())).append(',')
                .append(escapeCsv(row.result)).append(',')
                .append(escapeCsv(row.deviceId))
                .appendLine()
        }
        return sb.toString()
    }

    private fun escapeCsv(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
