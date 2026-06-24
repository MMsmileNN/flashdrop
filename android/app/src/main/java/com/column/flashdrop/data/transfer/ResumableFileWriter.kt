package com.column.flashdrop.data.transfer

import java.io.File
import java.io.RandomAccessFile

class ResumableFileWriter(private val rootDir: File) {

    fun writeChunk(sessionId: String, fileId: String, offset: Long, data: ByteArray): Long {
        val file = partialFile(sessionId, fileId)
        file.parentFile?.mkdirs()
        RandomAccessFile(file, "rw").use { raf ->
            raf.seek(offset)
            raf.write(data)
        }
        return file.length()
    }

    fun resumeOffset(sessionId: String, fileId: String): Long {
        return partialFile(sessionId, fileId).takeIf { it.exists() }?.length() ?: 0L
    }

    fun completeFile(sessionId: String, fileId: String, finalName: String, expectedSize: Long): File {
        val partial = partialFile(sessionId, fileId)
        require(partial.exists()) { "Partial file does not exist: $fileId" }
        require(expectedSize <= 0L || partial.length() == expectedSize) {
            "Partial file size mismatch: expected=$expectedSize actual=${partial.length()}"
        }
        val finalFile = uniqueFile(rootDir, finalName)
        finalFile.parentFile?.mkdirs()
        if (!partial.renameTo(finalFile)) {
            partial.copyTo(finalFile, overwrite = true)
            partial.delete()
        }
        return finalFile
    }

    fun cleanup(sessionId: String) {
        sessionDir(sessionId).deleteRecursively()
    }

    private fun partialFile(sessionId: String, fileId: String): File {
        return File(sessionDir(sessionId), "$fileId.part")
    }

    private fun sessionDir(sessionId: String): File {
        return File(rootDir, ".partial/$sessionId")
    }

    private fun uniqueFile(dir: File, name: String): File {
        val cleanName = name.ifBlank { "flashdrop-file" }
        var candidate = File(dir, cleanName)
        if (!candidate.exists()) return candidate

        val base = cleanName.substringBeforeLast('.', cleanName)
        val ext = cleanName.substringAfterLast('.', "")
        var index = 1
        while (candidate.exists()) {
            val nextName = if (ext.isEmpty()) "$base-$index" else "$base-$index.$ext"
            candidate = File(dir, nextName)
            index += 1
        }
        return candidate
    }
}
