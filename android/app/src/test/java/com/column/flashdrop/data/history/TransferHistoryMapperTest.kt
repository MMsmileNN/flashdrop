package com.column.flashdrop.data.history

import com.column.flashdrop.data.model.ConnectionType
import com.column.flashdrop.data.model.Device
import com.column.flashdrop.data.model.DevicePlatform
import com.column.flashdrop.data.model.FileTransferStatus
import com.column.flashdrop.data.model.FileType
import com.column.flashdrop.data.model.TransferDirection
import com.column.flashdrop.data.model.TransferFile
import com.column.flashdrop.data.model.TransferSession
import com.column.flashdrop.data.model.TransferState
import org.junit.Assert.assertEquals
import org.junit.Test

class TransferHistoryMapperTest {

    @Test
    fun transferSessionRoundTripsThroughHistoryRecord() {
        val session = TransferSession(
            id = "tx-42",
            targetDevice = Device(
                id = "device-42",
                name = "Pixel 9",
                platform = DevicePlatform.ANDROID,
                isOnline = false,
                connectionType = ConnectionType.QR,
            ),
            files = listOf(
                TransferFile(
                    id = "file-1",
                    name = "report.pdf",
                    type = FileType.PDF,
                    sizeBytes = 2048,
                    progress = 1f,
                    status = FileTransferStatus.DONE,
                ),
                TransferFile(
                    id = "file-2",
                    name = "clip.mp4",
                    type = FileType.MOV,
                    sizeBytes = 4096,
                    progress = 1f,
                    status = FileTransferStatus.DONE,
                ),
            ),
            direction = TransferDirection.SEND,
            state = TransferState.COMPLETED,
            overallProgress = 1f,
            speedBytesPerSec = 8192,
            durationSeconds = 12,
            timestampMillis = 1_717_000_000_000,
        )

        val restored = session.toHistoryEntity().toTransferSession()

        assertEquals(session, restored)
    }
}
