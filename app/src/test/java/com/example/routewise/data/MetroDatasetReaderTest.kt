package com.example.routewise.data

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream

class MetroDatasetReaderTest {
    private fun fixture(): ByteArray = requireNotNull(
        javaClass.getResourceAsStream("/metro-dataset-synthetic-v1.json")
    ).use { it.readBytes() }

    @Test fun acceptsExactByteLimitAndLeavesStreamOpen() {
        val bytes = fixture()
        var closed = false
        val input = object : ByteArrayInputStream(bytes) {
            override fun close() { closed = true; super.close() }
        }
        assertEquals("synthetic-1", MetroDatasetReader.read(input, bytes.size).metadata.datasetVersion)
        assertFalse(closed)
    }

    @Test fun acceptsShortAndOccasionallyEmptyReads() {
        val source = ByteArrayInputStream(fixture())
        val input = object : InputStream() {
            var emptyNext = true
            override fun read(): Int = source.read()
            override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
                if (emptyNext) { emptyNext = false; return 0 }
                emptyNext = true
                return source.read(buffer, offset, minOf(length, 7))
            }
        }
        assertEquals("synthetic-1", MetroDatasetReader.read(input).metadata.datasetVersion)
    }

    @Test fun rejectsOversizedInputWithoutReadingBeyondOneExtraByte() {
        val bytes = fixture()
        val input = ByteArrayInputStream(bytes)
        val limit = bytes.size - 2
        assertThrows(DatasetDecodeException::class.java) { MetroDatasetReader.read(input, limit) }
        assertEquals(1, input.available())
    }

    @Test fun rejectsInvalidUtf8AndMalformedOrInvalidDataset() {
        val invalidUtf8 = byteArrayOf(0xc3.toByte(), 0x28)
        val invalidStructure = fixture().toString(Charsets.UTF_8).replace("\"schemaVersion\": 1", "\"schemaVersion\": 2").toByteArray()
        listOf(invalidUtf8, "{".toByteArray(), invalidStructure).forEach { bytes ->
            assertThrows(DatasetDecodeException::class.java) { MetroDatasetReader.read(ByteArrayInputStream(bytes)) }
        }
    }

    @Test fun wrapsIoErrorsAndRejectsInvalidLimit() {
        val broken = object : InputStream() { override fun read(): Int = throw IOException("failure") }
        assertThrows(DatasetDecodeException::class.java) { MetroDatasetReader.read(broken) }
        assertThrows(IllegalArgumentException::class.java) { MetroDatasetReader.read(ByteArrayInputStream(fixture()), 0) }
        assertThrows(IllegalArgumentException::class.java) { MetroDatasetReader.read(ByteArrayInputStream(fixture()), MetroDatasetReader.MAX_BYTES + 1) }
    }
}
