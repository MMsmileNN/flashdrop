package com.column.flashdrop.data.history

import com.column.flashdrop.data.file.SelectedFile
import com.column.flashdrop.data.model.FileTransferStatus
import com.column.flashdrop.data.model.FileType
import com.column.flashdrop.data.model.TransferFile
import com.column.flashdrop.data.transfer.TransferManifestFile

fun selectedFilesToTransferFiles(files: List<SelectedFile>, status: FileTransferStatus): List<TransferFile> {
    return files.map { file ->
        TransferFile(
            id = file.id,
            name = file.name,
            type = resolveFileType(file.mimeType, file.name),
            sizeBytes = file.sizeBytes.coerceAtLeast(0L),
            progress = if (status == FileTransferStatus.DONE) 1f else 0f,
            status = status,
        )
    }
}

fun manifestFilesToTransferFiles(
    files: List<TransferManifestFile>,
    progress: Map<String, Long>,
    status: FileTransferStatus,
): List<TransferFile> {
    return files.map { file ->
        val received = progress[file.fileId] ?: 0L
        val fileProgress = if (file.size <= 0L) 0f else (received.toFloat() / file.size).coerceIn(0f, 1f)
        TransferFile(
            id = file.fileId,
            name = file.name,
            type = resolveFileType(file.mime, file.name),
            sizeBytes = file.size,
            progress = if (status == FileTransferStatus.DONE) 1f else fileProgress,
            status = status,
        )
    }
}

fun resolveFileType(mimeType: String, name: String): FileType {
    val lowerName = name.lowercase()
    return when {
        mimeType == "application/pdf" || lowerName.endsWith(".pdf") -> FileType.PDF
        mimeType.startsWith("image/") -> FileType.IMG
        mimeType.startsWith("video/") -> FileType.MOV
        mimeType == "application/zip" || lowerName.endsWith(".zip") -> FileType.ZIP
        else -> FileType.DOC
    }
}
