package com.column.flashdrop.data.model

enum class FileType { PDF, IMG, MOV, ZIP, DOC }

data class TransferFile(
    val id: String,
    val name: String,
    val type: FileType,
    val sizeBytes: Long,
    val progress: Float = 0f,
    val status: FileTransferStatus = FileTransferStatus.QUEUED,
) {
    val sizeDisplay: String
        get() = when {
            sizeBytes >= 1_073_741_824 -> "%.1f GB".format(sizeBytes / 1_073_741_824.0)
            sizeBytes >= 1_048_576 -> "%.1f MB".format(sizeBytes / 1_048_576.0)
            sizeBytes >= 1024 -> "%.1f KB".format(sizeBytes / 1024.0)
            else -> "$sizeBytes B"
        }
}

enum class FileTransferStatus { QUEUED, TRANSFERRING, DONE, FAILED }
