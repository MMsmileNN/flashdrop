package com.column.flashdrop.data.transfer

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IncomingRequestVisibilityTest {

    @Test
    fun activeReceiveStatusesShowHomeDot() {
        assertTrue(IncomingRequestStatus.PENDING.isReceivable)
        assertTrue(IncomingRequestStatus.ACCEPTED.isReceivable)
        assertTrue(IncomingRequestStatus.TRANSFERRING.isReceivable)
        assertTrue(IncomingRequestStatus.PAUSED.isReceivable)
    }

    @Test
    fun terminalStatusesDoNotShowHomeDot() {
        assertFalse(IncomingRequestStatus.REJECTED.isReceivable)
        assertFalse(IncomingRequestStatus.COMPLETED.isReceivable)
        assertFalse(IncomingRequestStatus.FAILED.isReceivable)
    }
}
