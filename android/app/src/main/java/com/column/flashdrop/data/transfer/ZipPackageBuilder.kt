package com.column.flashdrop.data.transfer

import android.content.Context
import com.column.flashdrop.data.file.SelectedFile
import java.io.File
import java.io.InputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class ZipSource(
    val name: String,
    val sizeBytes: Long,
    val openStream: () -> InputStream,
)

data class ZipPackage(
    val file: File,
    val name: String,
    val sizeBytes: Long,
    val mimeType: String = "application/zip",
)

object ZipPackageBuilder {

    fun build(outputDir: File, sources: List<ZipSource>): ZipPackage {
        require(sources.isNotEmpty()) { "至少需要选择一个文件" }
        outputDir.mkdirs()
        val zipFile = uniqueFile(outputDir, "FlashDrop-${System.currentTimeMillis()}.zip")
        ZipOutputStream(zipFile.outputStream().buffered()).use { zip ->
            sources.forEach { source ->
                val entry = ZipEntry(source.name.trimStart('/').ifBlank { "file" })
                zip.putNextEntry(entry)
                source.openStream().use { input -> input.copyTo(zip) }
                zip.closeEntry()
            }
        }
        return ZipPackage(
            file = zipFile,
            name = zipFile.name,
            sizeBytes = zipFile.length(),
        )
    }

    fun buildFromSelectedFiles(context: Context, files: List<SelectedFile>): ZipPackage {
        val sources = files.map { file ->
            ZipSource(
                name = file.name,
                sizeBytes = file.sizeBytes,
                openStream = {
                    context.contentResolver.openInputStream(file.uri)
                        ?: throw IllegalStateException("无法读取文件: ${file.name}")
                },
            )
        }
        return build(File(context.cacheDir, "zip-packages"), sources)
    }

    private fun uniqueFile(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val base = name.substringBeforeLast('.', name)
        val ext = name.substringAfterLast('.', "")
        var index = 1
        while (candidate.exists()) {
            val next = if (ext.isBlank()) "$base-$index" else "$base-$index.$ext"
            candidate = File(dir, next)
            index += 1
        }
        return candidate
    }
}
