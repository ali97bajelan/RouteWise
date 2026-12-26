package com.example.routewise.data

import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction
import java.nio.charset.StandardCharsets

/** Bounded UTF-8 staging ingestion. The caller owns and closes the stream. */
object MetroDatasetReader {
    const val MAX_BYTES = 10_000_000

    /** Call off the main thread for streams that may block. Structural validation is not release approval. */
    fun read(input: InputStream, maxBytes: Int = MAX_BYTES): MetroDataset {
        require(maxBytes in 1..MAX_BYTES)
        try {
            val bytes = ByteArrayOutputStream(minOf(maxBytes, 8192))
            val buffer = ByteArray(8192)
            var total = 0
            while (true) {
                // Read at most one byte beyond the limit to detect oversized or unbounded streams.
                val count = input.read(buffer, 0, minOf(buffer.size, maxBytes - total + 1))
                if (count < 0) break
                if (count == 0) {
                    val byte = input.read()
                    if (byte < 0) break
                    if (total == maxBytes) throw DatasetDecodeException("Dataset exceeds byte limit")
                    bytes.write(byte)
                    total++
                } else {
                    if (count > maxBytes - total) throw DatasetDecodeException("Dataset exceeds byte limit")
                    bytes.write(buffer, 0, count)
                    total += count
                }
            }
            val decoder = StandardCharsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            val json = try {
                decoder.decode(ByteBuffer.wrap(bytes.toByteArray())).toString()
            } catch (error: CharacterCodingException) {
                throw DatasetDecodeException("Dataset is not valid UTF-8", error)
            }
            return MetroDatasetDecoder.decode(json)
        } catch (error: IOException) {
            throw DatasetDecodeException("Cannot read dataset", error)
        }
    }
}
