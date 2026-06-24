package com.column.flashdrop.data.transfer

import org.json.JSONArray
import org.json.JSONObject

enum class PackageType {
    RAW,
    ZIP,

    ;

    companion object
}

data class TransferManifestFile(
    val fileId: String,
    val name: String,
    val size: Long,
    val mime: String,
    val checksum: String = "",
) {
    companion object
}

data class ResumeFileState(
    val fileId: String,
    val receivedBytes: Long,
) {
    companion object
}

sealed interface TransferMessage {
    val type: String

    data class Hello(
        val deviceId: String,
        val name: String,
        val role: String,
    ) : TransferMessage {
        override val type: String = TYPE

        companion object {
            const val TYPE = "hello"
        }
    }

    data class TransferRequest(
        val sessionId: String,
        val peerDeviceId: String,
        val peerName: String,
        val packageType: PackageType,
        val files: List<TransferManifestFile>,
    ) : TransferMessage {
        override val type: String = TYPE

        companion object {
            const val TYPE = "transfer-request"
        }
    }

    data class TransferAccept(
        val sessionId: String,
        val accepted: Boolean,
        val reason: String = "",
    ) : TransferMessage {
        override val type: String = TYPE

        companion object {
            const val TYPE = "transfer-accept"
        }
    }

    data class FileStart(
        val sessionId: String,
        val fileId: String,
        val offset: Long,
        val chunkSize: Int,
    ) : TransferMessage {
        override val type: String = TYPE

        companion object {
            const val TYPE = "file-start"
        }
    }

    data class FileChunkMeta(
        val sessionId: String,
        val fileId: String,
        val offset: Long,
        val size: Int,
    ) : TransferMessage {
        override val type: String = TYPE

        companion object {
            const val TYPE = "file-chunk-meta"
        }
    }

    data class FileProgress(
        val sessionId: String,
        val fileId: String,
        val receivedBytes: Long,
    ) : TransferMessage {
        override val type: String = TYPE

        companion object {
            const val TYPE = "file-progress"
        }
    }

    data class FileComplete(
        val sessionId: String,
        val fileId: String,
        val size: Long,
    ) : TransferMessage {
        override val type: String = TYPE

        companion object {
            const val TYPE = "file-complete"
        }
    }

    data class ResumeQuery(
        val sessionId: String,
        val files: List<String>,
    ) : TransferMessage {
        override val type: String = TYPE

        companion object {
            const val TYPE = "resume-query"
        }
    }

    data class ResumeState(
        val sessionId: String,
        val files: List<ResumeFileState>,
    ) : TransferMessage {
        override val type: String = TYPE

        companion object {
            const val TYPE = "resume-state"
        }
    }

    data class Unknown(val raw: String) : TransferMessage {
        override val type: String = "unknown"
    }

    fun toJson(): String {
        val obj = JSONObject()
        obj.put("type", type)
        when (this) {
            is Hello -> {
                obj.put("deviceId", deviceId)
                obj.put("name", name)
                obj.put("role", role)
            }

            is TransferRequest -> {
                obj.put("sessionId", sessionId)
                obj.put("peerDeviceId", peerDeviceId)
                obj.put("peerName", peerName)
                obj.put("packageType", packageType.wireValue)
                obj.put("files", JSONArray(files.map { it.toJson() }))
            }

            is TransferAccept -> {
                obj.put("sessionId", sessionId)
                obj.put("accepted", accepted)
                obj.put("reason", reason)
            }

            is FileStart -> {
                obj.put("sessionId", sessionId)
                obj.put("fileId", fileId)
                obj.put("offset", offset)
                obj.put("chunkSize", chunkSize)
            }

            is FileChunkMeta -> {
                obj.put("sessionId", sessionId)
                obj.put("fileId", fileId)
                obj.put("offset", offset)
                obj.put("size", size)
            }

            is FileProgress -> {
                obj.put("sessionId", sessionId)
                obj.put("fileId", fileId)
                obj.put("receivedBytes", receivedBytes)
            }

            is FileComplete -> {
                obj.put("sessionId", sessionId)
                obj.put("fileId", fileId)
                obj.put("size", size)
            }

            is ResumeQuery -> {
                obj.put("sessionId", sessionId)
                obj.put("files", JSONArray(files))
            }

            is ResumeState -> {
                obj.put("sessionId", sessionId)
                obj.put("files", JSONArray(files.map { it.toJson() }))
            }

            is Unknown -> return raw
        }
        return obj.toString()
    }

    companion object {
        fun fromJson(raw: String): TransferMessage {
            return try {
                val obj = JSONObject(raw)
                when (obj.optString("type")) {
                    Hello.TYPE -> Hello(
                        deviceId = obj.optString("deviceId"),
                        name = obj.optString("name"),
                        role = obj.optString("role"),
                    )

                    TransferRequest.TYPE -> TransferRequest(
                        sessionId = obj.getString("sessionId"),
                        peerDeviceId = obj.optString("peerDeviceId"),
                        peerName = obj.optString("peerName"),
                        packageType = PackageType.fromWireValue(obj.optString("packageType")),
                        files = obj.getJSONArray("files").mapObjects { TransferManifestFile.fromJson(it) },
                    )

                    TransferAccept.TYPE -> TransferAccept(
                        sessionId = obj.getString("sessionId"),
                        accepted = obj.getBoolean("accepted"),
                        reason = obj.optString("reason"),
                    )

                    FileStart.TYPE -> FileStart(
                        sessionId = obj.getString("sessionId"),
                        fileId = obj.getString("fileId"),
                        offset = obj.optLong("offset"),
                        chunkSize = obj.optInt("chunkSize"),
                    )

                    FileChunkMeta.TYPE -> FileChunkMeta(
                        sessionId = obj.getString("sessionId"),
                        fileId = obj.getString("fileId"),
                        offset = obj.optLong("offset"),
                        size = obj.optInt("size"),
                    )

                    FileProgress.TYPE -> FileProgress(
                        sessionId = obj.getString("sessionId"),
                        fileId = obj.getString("fileId"),
                        receivedBytes = obj.optLong("receivedBytes"),
                    )

                    FileComplete.TYPE -> FileComplete(
                        sessionId = obj.getString("sessionId"),
                        fileId = obj.getString("fileId"),
                        size = obj.optLong("size"),
                    )

                    ResumeQuery.TYPE -> ResumeQuery(
                        sessionId = obj.getString("sessionId"),
                        files = obj.getJSONArray("files").mapStrings(),
                    )

                    ResumeState.TYPE -> ResumeState(
                        sessionId = obj.getString("sessionId"),
                        files = obj.getJSONArray("files").mapObjects { ResumeFileState.fromJson(it) },
                    )

                    else -> Unknown(raw)
                }
            } catch (_: Exception) {
                Unknown(raw)
            }
        }
    }
}

val PackageType.wireValue: String
    get() = name.lowercase()

fun PackageType.Companion.fromWireValue(value: String): PackageType {
    return PackageType.entries.firstOrNull { it.wireValue == value.lowercase() } ?: PackageType.RAW
}

private fun TransferManifestFile.toJson(): JSONObject {
    return JSONObject()
        .put("fileId", fileId)
        .put("name", name)
        .put("size", size)
        .put("mime", mime)
        .put("checksum", checksum)
}

private fun TransferManifestFile.Companion.fromJson(obj: JSONObject): TransferManifestFile {
    return TransferManifestFile(
        fileId = obj.getString("fileId"),
        name = obj.getString("name"),
        size = obj.optLong("size"),
        mime = obj.optString("mime", "application/octet-stream"),
        checksum = obj.optString("checksum"),
    )
}

private fun ResumeFileState.toJson(): JSONObject {
    return JSONObject()
        .put("fileId", fileId)
        .put("receivedBytes", receivedBytes)
}

private fun ResumeFileState.Companion.fromJson(obj: JSONObject): ResumeFileState {
    return ResumeFileState(
        fileId = obj.getString("fileId"),
        receivedBytes = obj.optLong("receivedBytes"),
    )
}

private fun JSONArray.mapStrings(): List<String> {
    return List(length()) { i -> getString(i) }
}

private fun <T> JSONArray.mapObjects(transform: (JSONObject) -> T): List<T> {
    return List(length()) { i -> transform(getJSONObject(i)) }
}
