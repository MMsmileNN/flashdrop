package com.column.flashdrop.data.transfer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TransferProtocolTest {

    @Test
    fun transferRequestRoundTripsSessionPackageAndFiles() {
        val request = TransferMessage.TransferRequest(
            sessionId = "tx-1",
            peerDeviceId = "device-a",
            peerName = "Pixel 8",
            packageType = PackageType.ZIP,
            files = listOf(
                TransferManifestFile(
                    fileId = "file-1",
                    name = "archive.zip",
                    size = 1024,
                    mime = "application/zip",
                )
            ),
        )

        val decoded = TransferMessage.fromJson(request.toJson())

        assertTrue(decoded is TransferMessage.TransferRequest)
        decoded as TransferMessage.TransferRequest
        assertEquals("tx-1", decoded.sessionId)
        assertEquals(PackageType.ZIP, decoded.packageType)
        assertEquals("archive.zip", decoded.files.single().name)
    }

    @Test
    fun resumeStateSerializesReceivedOffsets() {
        val state = TransferMessage.ResumeState(
            sessionId = "tx-1",
            files = listOf(ResumeFileState(fileId = "file-1", receivedBytes = 2048)),
        )

        val decoded = TransferMessage.fromJson(state.toJson())

        assertTrue(decoded is TransferMessage.ResumeState)
        decoded as TransferMessage.ResumeState
        assertEquals(2048, decoded.files.single().receivedBytes)
    }
}
