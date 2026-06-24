package com.column.flashdrop.data.history

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.column.flashdrop.data.model.ConnectionType
import com.column.flashdrop.data.model.Device
import com.column.flashdrop.data.model.DevicePlatform
import com.column.flashdrop.data.model.FileTransferStatus
import com.column.flashdrop.data.model.FileType
import com.column.flashdrop.data.model.TransferDirection
import com.column.flashdrop.data.model.TransferFile
import com.column.flashdrop.data.model.TransferSession
import com.column.flashdrop.data.model.TransferState
import org.json.JSONArray
import org.json.JSONObject

@Entity(tableName = "transfer_history")
data class TransferHistoryEntity(
    @PrimaryKey val id: String,
    val targetDeviceId: String,
    val targetDeviceName: String,
    val targetDevicePlatform: String,
    val targetDeviceConnectionType: String?,
    val targetDeviceLastSeenMillis: Long,
    val direction: String,
    val state: String,
    val overallProgress: Float,
    val speedBytesPerSec: Long,
    val durationSeconds: Int,
    val timestampMillis: Long,
    val filesJson: String,
)

fun TransferSession.toHistoryEntity(): TransferHistoryEntity {
    return TransferHistoryEntity(
        id = id,
        targetDeviceId = targetDevice.id,
        targetDeviceName = targetDevice.name,
        targetDevicePlatform = targetDevice.platform.name,
        targetDeviceConnectionType = targetDevice.connectionType?.name,
        targetDeviceLastSeenMillis = targetDevice.lastSeenMillis,
        direction = direction.name,
        state = state.name,
        overallProgress = overallProgress,
        speedBytesPerSec = speedBytesPerSec,
        durationSeconds = durationSeconds,
        timestampMillis = timestampMillis,
        filesJson = files.toHistoryJson(),
    )
}

fun TransferHistoryEntity.toTransferSession(): TransferSession {
    return TransferSession(
        id = id,
        targetDevice = Device(
            id = targetDeviceId,
            name = targetDeviceName,
            platform = enumValueOrDefault(targetDevicePlatform, DevicePlatform.WEB),
            isOnline = false,
            connectionType = targetDeviceConnectionType?.let { enumValueOrDefault(it, ConnectionType.QR) },
            lastSeenMillis = targetDeviceLastSeenMillis,
        ),
        files = filesJson.toTransferFiles(),
        direction = enumValueOrDefault(direction, TransferDirection.SEND),
        state = enumValueOrDefault(state, TransferState.COMPLETED),
        overallProgress = overallProgress,
        speedBytesPerSec = speedBytesPerSec,
        durationSeconds = durationSeconds,
        timestampMillis = timestampMillis,
    )
}

private fun List<TransferFile>.toHistoryJson(): String {
    val array = JSONArray()
    forEach { file ->
        array.put(
            JSONObject()
                .put("id", file.id)
                .put("name", file.name)
                .put("type", file.type.name)
                .put("sizeBytes", file.sizeBytes)
                .put("progress", file.progress.toDouble())
                .put("status", file.status.name)
        )
    }
    return array.toString()
}

private fun String.toTransferFiles(): List<TransferFile> {
    val array = JSONArray(this)
    return buildList {
        for (index in 0 until array.length()) {
            val item = array.getJSONObject(index)
            add(
                TransferFile(
                    id = item.getString("id"),
                    name = item.getString("name"),
                    type = enumValueOrDefault(item.optString("type"), FileType.DOC),
                    sizeBytes = item.optLong("sizeBytes"),
                    progress = item.optDouble("progress", 0.0).toFloat(),
                    status = enumValueOrDefault(item.optString("status"), FileTransferStatus.DONE),
                )
            )
        }
    }
}

private inline fun <reified T : Enum<T>> enumValueOrDefault(value: String, default: T): T {
    return runCatching { enumValueOf<T>(value) }.getOrDefault(default)
}
