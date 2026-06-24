package com.column.flashdrop.data.file

import android.net.Uri

enum class SelectedFileCategory(val label: String) {
    ALL("ALL"),
    PHOTOS("PHOTOS"),
    VIDEOS("VIDEOS"),
    AUDIO("AUDIO"),
    DOCS("DOCS"),
    ZIP("ZIP"),
    OTHER("OTHER"),
}

data class SelectedFile(
    val uri: Uri,
    val name: String,
    val sizeBytes: Long,
    val mimeType: String,
    val category: SelectedFileCategory,
) {
    val id: String = uri.toString()

    val sizeDisplay: String
        get() = when {
            sizeBytes >= 1_073_741_824 -> "%.1f GB".format(sizeBytes / 1_073_741_824.0)
            sizeBytes >= 1_048_576 -> "%.1f MB".format(sizeBytes / 1_048_576.0)
            sizeBytes >= 1024 -> "%.1f KB".format(sizeBytes / 1024.0)
            sizeBytes >= 0 -> "$sizeBytes B"
            else -> "UNKNOWN"
        }
}
