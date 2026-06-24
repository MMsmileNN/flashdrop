package com.column.flashdrop.data.file

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext

object SelectedFileRepository {
    private val _selectedFiles = MutableStateFlow<List<SelectedFile>>(emptyList())
    private val _zipBeforeSend = MutableStateFlow(false)
    val selectedFiles: StateFlow<List<SelectedFile>> = _selectedFiles
    val zipBeforeSend: StateFlow<Boolean> = _zipBeforeSend

    fun setSelectedFiles(files: List<SelectedFile>) {
        _selectedFiles.value = files
    }

    fun setZipBeforeSend(enabled: Boolean) {
        _zipBeforeSend.value = enabled
    }

    suspend fun loadDeviceFiles(context: Context): List<SelectedFile> = withContext(Dispatchers.IO) {
        val collection = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.MIME_TYPE,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
        )
        val selection = "${MediaStore.Files.FileColumns.MIME_TYPE} IS NOT NULL"
        val sortOrder = "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"
        val files = mutableListOf<SelectedFile>()

        context.contentResolver.query(
            collection,
            projection,
            selection,
            null,
            sortOrder,
        )?.use { cursor ->
            val idIndex = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
            val nameIndex = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
            val sizeIndex = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
            val mimeIndex = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MIME_TYPE)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idIndex)
                val name = cursor.getString(nameIndex) ?: continue
                val size = if (!cursor.isNull(sizeIndex)) cursor.getLong(sizeIndex) else -1L
                val mimeType = cursor.getString(mimeIndex) ?: "application/octet-stream"
                val uri = ContentUris.withAppendedId(collection, id)

                files.add(
                    SelectedFile(
                        uri = uri,
                        name = name,
                        sizeBytes = size,
                        mimeType = mimeType,
                        category = resolveCategory(mimeType, name),
                    )
                )
            }
        }

        files.distinctBy { it.id }
    }

    suspend fun resolve(context: Context, uris: List<Uri>): List<SelectedFile> = withContext(Dispatchers.IO) {
        uris.map { uri ->
            val mimeType = context.contentResolver.getType(uri) ?: "application/octet-stream"
            val (name, size) = queryDisplayMeta(context, uri)
            SelectedFile(
                uri = uri,
                name = name ?: uri.lastPathSegment ?: "unknown",
                sizeBytes = size ?: -1L,
                mimeType = mimeType,
                category = resolveCategory(mimeType, name ?: uri.toString()),
            )
        }
    }

    private fun queryDisplayMeta(context: Context, uri: Uri): Pair<String?, Long?> {
        context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (cursor.moveToFirst()) {
                val name = if (nameIndex >= 0) cursor.getString(nameIndex) else null
                val size = if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) cursor.getLong(sizeIndex) else null
                return name to size
            }
        }
        return null to null
    }

    fun resolveCategory(mimeType: String, name: String): SelectedFileCategory {
        val ext = name.substringAfterLast('.', "").lowercase()
        return when {
            mimeType.startsWith("image/") -> SelectedFileCategory.PHOTOS
            mimeType.startsWith("video/") -> SelectedFileCategory.VIDEOS
            mimeType.startsWith("audio/") -> SelectedFileCategory.AUDIO
            ext in setOf("zip", "rar", "7z", "tar", "gz") -> SelectedFileCategory.ZIP
            mimeType.startsWith("text/") ||
                ext in setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md") -> SelectedFileCategory.DOCS
            else -> SelectedFileCategory.OTHER
        }
    }
}
