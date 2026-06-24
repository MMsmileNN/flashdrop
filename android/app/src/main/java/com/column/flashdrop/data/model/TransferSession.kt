package com.column.flashdrop.data.model

data class TransferSession(
    val id: String,
    val targetDevice: Device,
    val files: List<TransferFile>,
    val direction: TransferDirection,
    val state: TransferState,
    val overallProgress: Float = 0f,
    val speedBytesPerSec: Long = 0,
    val durationSeconds: Int = 0,
    val timestampMillis: Long = System.currentTimeMillis(),
)

enum class TransferDirection { SEND, RECEIVE }

enum class TransferState {
    CONNECTING,
    TRANSFERRING,
    COMPLETED,
    FAILED,
    INTERRUPTED,
}
