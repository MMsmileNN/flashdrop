package com.column.flashdrop.data.transfer

import java.io.File
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class ResumableFileWriterTest {

    @Test
    fun writesChunksAtOffsetsAndReportsResumeOffset() {
        val root = createTempDir(prefix = "flashdrop-writer")
        val writer = ResumableFileWriter(root)
        try {
            writer.writeChunk("tx-1", "file-1", 0, byteArrayOf(1, 2, 3))
            writer.writeChunk("tx-1", "file-1", 3, byteArrayOf(4, 5))

            assertEquals(5, writer.resumeOffset("tx-1", "file-1"))

            val finalFile = writer.completeFile(
                sessionId = "tx-1",
                fileId = "file-1",
                finalName = "demo.bin",
                expectedSize = 5,
            )

            assertEquals("demo.bin", finalFile.name)
            assertArrayEquals(byteArrayOf(1, 2, 3, 4, 5), finalFile.readBytes())
        } finally {
            root.deleteRecursively()
        }
    }

    private fun createTempDir(prefix: String): File {
        return kotlin.io.path.createTempDirectory(prefix).toFile()
    }
}
