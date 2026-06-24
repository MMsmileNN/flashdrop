package com.column.flashdrop.data.transfer

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.system.measureTimeMillis

class IncomingRequestStoreTest {

    @Test
    fun addAcceptRejectAndProgressUpdateRequestState() {
        val store = IncomingRequestStore()
        val request = IncomingTransferRequest(
            sessionId = "tx-1",
            peerDeviceId = "device-a",
            peerName = "Pixel 8",
            files = listOf(TransferManifestFile("file-1", "demo.mp4", 1000, "video/mp4")),
            totalBytes = 1000,
            packageType = PackageType.RAW,
            status = IncomingRequestStatus.PENDING,
        )

        store.addOrUpdate(request)
        assertEquals(IncomingRequestStatus.PENDING, store.find("tx-1")?.status)

        store.accept("tx-1")
        assertEquals(IncomingRequestStatus.ACCEPTED, store.find("tx-1")?.status)

        store.updateProgress("tx-1", "file-1", 500)
        val progress = store.find("tx-1")?.fileProgress?.get("file-1")
        assertEquals(500L, progress)
        assertEquals(IncomingRequestStatus.TRANSFERRING, store.find("tx-1")?.status)

        store.reject("tx-1")
        assertEquals(IncomingRequestStatus.REJECTED, store.find("tx-1")?.status)

        store.remove("tx-1")
        assertNull(store.find("tx-1"))
    }

    @Test
    fun acceptDoesNotRunResponderOnCallingThread() {
        val store = IncomingRequestStore()
        val enteredResponder = CountDownLatch(1)
        val releaseResponder = CountDownLatch(1)
        store.addOrUpdate(
            IncomingTransferRequest(
                sessionId = "tx-1",
                peerDeviceId = "device-a",
                peerName = "Pixel 8",
                files = listOf(TransferManifestFile("file-1", "demo.mp4", 1000, "video/mp4")),
                totalBytes = 1000,
                packageType = PackageType.RAW,
                status = IncomingRequestStatus.PENDING,
            )
        )
        store.setResponder("tx-1") {
            enteredResponder.countDown()
            releaseResponder.await(2, TimeUnit.SECONDS)
        }

        val elapsedMillis = measureTimeMillis {
            store.accept("tx-1")
        }

        assertTrue("accept must not block on network responder", elapsedMillis < 250)
        assertTrue("responder should still run", enteredResponder.await(1, TimeUnit.SECONDS))
        releaseResponder.countDown()
    }

    @Test
    fun addSavedFileStoresCompletedFileInfo() {
        val store = IncomingRequestStore()
        store.addOrUpdate(
            IncomingTransferRequest(
                sessionId = "tx-1",
                peerDeviceId = "device-a",
                peerName = "Pixel 8",
                files = listOf(TransferManifestFile("file-1", "demo.mp4", 1000, "video/mp4")),
                totalBytes = 1000,
                packageType = PackageType.RAW,
                status = IncomingRequestStatus.TRANSFERRING,
            )
        )

        store.addSavedFile(
            sessionId = "tx-1",
            file = ReceivedFileInfo(
                name = "demo.mp4",
                path = "Downloads/FlashDrop/demo.mp4",
                sizeBytes = 1000,
                mimeType = "video/mp4",
            ),
        )

        val savedFile = store.find("tx-1")?.savedFiles?.single()
        assertEquals("demo.mp4", savedFile?.name)
        assertEquals("Downloads/FlashDrop/demo.mp4", savedFile?.path)
        assertEquals(1000L, savedFile?.sizeBytes)
        assertEquals("video/mp4", savedFile?.mimeType)
    }
}
