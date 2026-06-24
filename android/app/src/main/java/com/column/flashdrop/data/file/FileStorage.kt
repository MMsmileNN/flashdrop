package com.column.flashdrop.data.file

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

data class SavedFile(
    val name: String,
    val path: String,
    val uri: Uri,
    val sizeBytes: Long,
    val mimeType: String,
    val timestamp: Long = System.currentTimeMillis(),
)

class FileStorage(private val context: Context) {

    private val flashDropDir = "FlashDrop"

    fun saveFile(fileName: String, data: ByteArray, mimeType: String? = null): SavedFile {
        val resolvedMime = mimeType ?: guessMimeType(fileName)

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveViaMediaStore(fileName, data, resolvedMime)
        } else {
            saveToLegacyStorage(fileName, data, resolvedMime)
        }
    }

    fun saveFileFromDisk(sourceFile: File, fileName: String, mimeType: String? = null): SavedFile {
        val resolvedMime = mimeType ?: guessMimeType(fileName)
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveDiskFileViaMediaStore(sourceFile, fileName, resolvedMime)
        } else {
            saveDiskFileToLegacyStorage(sourceFile, fileName, resolvedMime)
        }
    }

    private fun saveDiskFileViaMediaStore(sourceFile: File, fileName: String, mimeType: String): SavedFile {
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, mimeType)
            put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$flashDropDir")
            put(MediaStore.Downloads.SIZE, sourceFile.length())
        }

        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("Failed to create MediaStore entry")

        resolver.openOutputStream(uri)?.use { output ->
            FileInputStream(sourceFile).use { input -> input.copyTo(output) }
        } ?: throw IllegalStateException("Failed to open output stream")

        val path = "${Environment.DIRECTORY_DOWNLOADS}/$flashDropDir/$fileName"
        return SavedFile(
            name = fileName,
            path = path,
            uri = uri,
            sizeBytes = sourceFile.length(),
            mimeType = mimeType,
        )
    }

    @Suppress("DEPRECATION")
    private fun saveDiskFileToLegacyStorage(sourceFile: File, fileName: String, mimeType: String): SavedFile {
        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            flashDropDir,
        )
        dir.mkdirs()
        val file = uniqueFile(dir, fileName)
        FileInputStream(sourceFile).use { input ->
            FileOutputStream(file).use { output -> input.copyTo(output) }
        }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )

        return SavedFile(
            name = file.name,
            path = file.absolutePath,
            uri = uri,
            sizeBytes = file.length(),
            mimeType = mimeType,
        )
    }

    private fun saveViaMediaStore(fileName: String, data: ByteArray, mimeType: String): SavedFile {
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, fileName)
            put(MediaStore.Downloads.MIME_TYPE, mimeType)
            put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/$flashDropDir")
            put(MediaStore.Downloads.SIZE, data.size.toLong())
        }

        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            ?: throw IllegalStateException("Failed to create MediaStore entry")

        resolver.openOutputStream(uri)?.use { it.write(data) }
            ?: throw IllegalStateException("Failed to open output stream")

        val path = "${Environment.DIRECTORY_DOWNLOADS}/$flashDropDir/$fileName"
        return SavedFile(
            name = fileName,
            path = path,
            uri = uri,
            sizeBytes = data.size.toLong(),
            mimeType = mimeType,
        )
    }

    @Suppress("DEPRECATION")
    private fun saveToLegacyStorage(fileName: String, data: ByteArray, mimeType: String): SavedFile {
        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            flashDropDir,
        )
        dir.mkdirs()
        val file = File(dir, fileName)
        FileOutputStream(file).use { it.write(data) }

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )

        return SavedFile(
            name = fileName,
            path = file.absolutePath,
            uri = uri,
            sizeBytes = data.size.toLong(),
            mimeType = mimeType,
        )
    }

    fun getReceivedFiles(): List<SavedFile> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return queryMediaStore()
        }
        return queryLegacy()
    }

    private fun queryMediaStore(): List<SavedFile> {
        val files = mutableListOf<SavedFile>()
        val resolver = context.contentResolver
        val projection = arrayOf(
            MediaStore.Downloads._ID,
            MediaStore.Downloads.DISPLAY_NAME,
            MediaStore.Downloads.SIZE,
            MediaStore.Downloads.MIME_TYPE,
            MediaStore.Downloads.DATE_ADDED,
            MediaStore.Downloads.RELATIVE_PATH,
        )
        val selection = "${MediaStore.Downloads.RELATIVE_PATH} LIKE ?"
        val selectionArgs = arrayOf("%$flashDropDir%")
        val sortOrder = "${MediaStore.Downloads.DATE_ADDED} DESC"

        resolver.query(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            projection, selection, selectionArgs, sortOrder,
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads._ID)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.DISPLAY_NAME)
            val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.SIZE)
            val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.MIME_TYPE)
            val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.DATE_ADDED)
            val pathCol = cursor.getColumnIndexOrThrow(MediaStore.Downloads.RELATIVE_PATH)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val uri = Uri.withAppendedPath(MediaStore.Downloads.EXTERNAL_CONTENT_URI, id.toString())
                files.add(
                    SavedFile(
                        name = cursor.getString(nameCol) ?: "unknown",
                        path = (cursor.getString(pathCol) ?: "") + (cursor.getString(nameCol) ?: ""),
                        uri = uri,
                        sizeBytes = cursor.getLong(sizeCol),
                        mimeType = cursor.getString(mimeCol) ?: "application/octet-stream",
                        timestamp = cursor.getLong(dateCol) * 1000,
                    )
                )
            }
        }
        return files
    }

    @Suppress("DEPRECATION")
    private fun queryLegacy(): List<SavedFile> {
        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            flashDropDir,
        )
        if (!dir.exists()) return emptyList()
        return dir.listFiles()?.sortedByDescending { it.lastModified() }?.map { file ->
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            SavedFile(
                name = file.name,
                path = file.absolutePath,
                uri = uri,
                sizeBytes = file.length(),
                mimeType = guessMimeType(file.name),
                timestamp = file.lastModified(),
            )
        } ?: emptyList()
    }

    fun openFile(savedFile: SavedFile): Intent {
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(savedFile.uri, savedFile.mimeType)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun openFlashDropDirectory(): Intent {
        val documentId = "primary:${Environment.DIRECTORY_DOWNLOADS}/$flashDropDir"
        val uri = DocumentsContract.buildDocumentUri(
            "com.android.externalstorage.documents",
            documentId,
        )

        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, DocumentsContract.Document.MIME_TYPE_DIR)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun openFlashDropDirectoryPicker(): Intent {
        val documentId = "primary:${Environment.DIRECTORY_DOWNLOADS}/$flashDropDir"
        val uri = DocumentsContract.buildTreeDocumentUri(
            "com.android.externalstorage.documents",
            documentId,
        )

        return Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            putExtra(DocumentsContract.EXTRA_INITIAL_URI, uri)
        }
    }

    private fun guessMimeType(name: String): String {
        val ext = name.substringAfterLast('.', "").lowercase()
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
    }

    private fun uniqueFile(dir: File, fileName: String): File {
        var candidate = File(dir, fileName)
        if (!candidate.exists()) return candidate
        val base = fileName.substringBeforeLast('.', fileName)
        val ext = fileName.substringAfterLast('.', "")
        var index = 1
        while (candidate.exists()) {
            val name = if (ext.isBlank()) "$base-$index" else "$base-$index.$ext"
            candidate = File(dir, name)
            index += 1
        }
        return candidate
    }
}
