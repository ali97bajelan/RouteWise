package com.example.routewise.routing

import org.junit.Assert.*
import org.junit.Test

class EncodedPolylineTest {
    @Test fun decodesKnownFiveDecimalPolyline() {
        val geometry = EncodedPolyline.decode("_p~iF~ps|U_ulLnnqC_mqNvxq`@", 5)
        assertEquals(listOf(Coordinate(38.5, -120.2), Coordinate(40.7, -120.95), Coordinate(43.252, -126.453)), geometry)
    }

    @Test fun honorsPrecisionAndSignedDeltas() {
        val encoded = "??AA@@"
        assertEquals(listOf(Coordinate(0.0, 0.0), Coordinate(0.000001, 0.000001), Coordinate(0.0, 0.0)),
            EncodedPolyline.decode(encoded, 6))
        assertEquals(Coordinate(0.00001, 0.00001), EncodedPolyline.decode(encoded, 5)[1])
        assertTrue(EncodedPolyline.decode("", 6).isEmpty())
    }

    @Test fun rejectsMalformedTruncatedAndInvalidCoordinates() {
        for (encoded in listOf("?", "_", "? ", "~~~~~~~~?", "_p~iF~ps|U_")) {
            assertThrows(IllegalArgumentException::class.java) { EncodedPolyline.decode(encoded, 5) }
        }
        // At precision zero, 91 degrees latitude is outside WGS84.
        assertThrows(IllegalArgumentException::class.java) { EncodedPolyline.decode("uD?", 0) }
        assertThrows(IllegalArgumentException::class.java) { EncodedPolyline.decode("??", 8) }
    }

    @Test fun rejectsTooManyPointsAndExcessiveInput() {
        assertThrows(IllegalArgumentException::class.java) { EncodedPolyline.decode("??".repeat(EncodedPolyline.MAX_POINTS + 1), 6) }
        assertThrows(IllegalArgumentException::class.java) { EncodedPolyline.decode("?".repeat(EncodedPolyline.MAX_CHARACTERS + 1), 6) }
    }
}
