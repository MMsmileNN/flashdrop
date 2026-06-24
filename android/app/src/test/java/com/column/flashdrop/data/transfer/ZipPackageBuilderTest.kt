package com.column.flashdrop.data.transfer

import java.io.File
import java.util.zip.ZipFile
import org.junit.Assert.assertEquals
import org.junit.Test

class ZipPackageBuilderTest {

    @Test
    fun createsZipWithAllSourceEntries() {
        val root = kotlin.io.path.createTempDirectory("flashdrop-zip").toFile()
        try {
            val first = File(root, "a.txt").apply { writeText("alpha") }
            val second = File(root, "b.txt").apply { writeText("beta") }

            val zip = ZipPackageBuilder.build(
                outputDir = root,
                sources = listOf(
                    ZipSource(name = "a.txt", sizeBytes = first.length()) { first.inputStream() },
                    ZipSource(name = "nested/b.txt", sizeBytes = second.length()) { second.inputStream() },
                ),
            )

            ZipFile(zip.file).use { archive ->
                assertEquals("alpha", archive.getInputStream(archive.getEntry("a.txt")).reader().readText())
                assertEquals("beta", archive.getInputStream(archive.getEntry("nested/b.txt")).reader().readText())
            }
            assertEquals("application/zip", zip.mimeType)
        } finally {
            root.deleteRecursively()
        }
    }
}
