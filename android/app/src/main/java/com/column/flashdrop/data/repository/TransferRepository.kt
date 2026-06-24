package com.column.flashdrop.data.repository

import com.column.flashdrop.data.model.ConnectionType
import com.column.flashdrop.data.model.Device
import com.column.flashdrop.data.model.DevicePlatform
import com.column.flashdrop.data.model.FileTransferStatus
import com.column.flashdrop.data.model.FileType
import com.column.flashdrop.data.model.TransferDirection
import com.column.flashdrop.data.model.TransferFile
import com.column.flashdrop.data.model.TransferSession
import com.column.flashdrop.data.model.TransferState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow

class TransferRepository constructor() {

    fun simulateTransfer(files: List<TransferFile>, target: Device): Flow<TransferSession> = flow {
        val session = TransferSession(
            id = "tx-${System.currentTimeMillis()}",
            targetDevice = target,
            files = files,
            direction = TransferDirection.SEND,
            state = TransferState.CONNECTING,
        )
        emit(session)
        delay(600)

        val fileWeights = files.map { it.sizeBytes.toFloat() }
        val totalWeight = fileWeights.sum()
        var progress = 0f

        while (progress < 1f) {
            progress = (progress + 0.032f).coerceAtMost(1f)
            val consumed = progress * totalWeight
            var acc = 0f

            val updatedFiles = files.mapIndexed { i, file ->
                val w = fileWeights[i]
                val fileProg = when {
                    consumed >= acc + w -> 1f
                    consumed > acc -> (consumed - acc) / w
                    else -> 0f
                }.also { acc += w }

                file.copy(
                    progress = fileProg,
                    status = when {
                        fileProg >= 1f -> FileTransferStatus.DONE
                        fileProg > 0f -> FileTransferStatus.TRANSFERRING
                        else -> FileTransferStatus.QUEUED
                    },
                )
            }

            emit(
                session.copy(
                    files = updatedFiles,
                    state = if (progress >= 1f) TransferState.COMPLETED else TransferState.TRANSFERRING,
                    overallProgress = progress,
                    speedBytesPerSec = ((9 + Math.random() * 4) * 1_048_576).toLong(),
                )
            )
            delay(110)
        }
    }

    fun getHistory(): List<TransferSession> = listOf(
        TransferSession(
            id = "tx-001",
            targetDevice = Device("d1", "小李", DevicePlatform.MAC, true, ConnectionType.WIFI_DIRECT),
            files = sampleFiles(),
            direction = TransferDirection.SEND,
            state = TransferState.COMPLETED,
            overallProgress = 1f,
            durationSeconds = 43,
            speedBytesPerSec = 12_370_000,
        ),
        TransferSession(
            id = "tx-002",
            targetDevice = Device("d2", "小王", DevicePlatform.IPHONE, true, ConnectionType.BLUETOOTH),
            files = listOf(
                TransferFile("f4", "photo_001.jpg", FileType.IMG, 5_500_000, 1f, FileTransferStatus.DONE),
            ),
            direction = TransferDirection.RECEIVE,
            state = TransferState.COMPLETED,
            overallProgress = 1f,
            durationSeconds = 18,
        ),
        TransferSession(
            id = "tx-003",
            targetDevice = Device("d3", "老张", DevicePlatform.ANDROID, false),
            files = listOf(
                TransferFile("f5", "project.zip", FileType.ZIP, 1_288_490_188, 0.3f, FileTransferStatus.FAILED),
            ),
            direction = TransferDirection.SEND,
            state = TransferState.FAILED,
            overallProgress = 0.3f,
        ),
    )

    companion object {
        fun sampleFiles() = listOf(
            TransferFile("f1", "项目方案_2026Q2.pdf", FileType.PDF, 13_000_000),
            TransferFile("f2", "cover_4k_master.heic", FileType.IMG, 40_054_784),
            TransferFile("f3", "demo_v3_final.mp4", FileType.MOV, 549_453_824),
        )
    }
}
