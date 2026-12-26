package com.example.routewise.routing

/** Decodes signed-delta polylines using the precision specified by the provider. */
object EncodedPolyline {
    const val MAX_CHARACTERS = 2_000_000
    const val MAX_POINTS = 100_000

    /** Invalid, truncated, out-of-range or oversized geometry throws IllegalArgumentException. */
    fun decode(encoded: String, precision: Int): List<Coordinate> {
        require(precision in 0..7) { "Unsupported polyline precision" }
        require(encoded.length <= MAX_CHARACTERS) { "Polyline exceeds size limit" }
        val scale = POWERS_OF_TEN[precision]
        var index = 0
        var latitude = 0L
        var longitude = 0L
        val points = mutableListOf<Coordinate>()

        fun delta(): Long {
            var value = 0L
            var shift = 0
            while (true) {
                require(index < encoded.length) { "Truncated polyline" }
                val char = encoded[index++].code - 63
                require(char in 0..63 && shift <= 30) { "Invalid polyline encoding" }
                value = value or ((char and 31).toLong() shl shift)
                if (char and 32 == 0) break
                shift += 5
            }
            return if (value and 1L == 0L) value ushr 1 else (value ushr 1).inv()
        }

        while (index < encoded.length) {
            require(points.size < MAX_POINTS) { "Polyline exceeds point limit" }
            latitude += delta()
            longitude += delta()
            require(latitude in -90L * scale..90L * scale && longitude in -180L * scale..180L * scale) {
                "Polyline coordinate out of range"
            }
            points += Coordinate(latitude.toDouble() / scale, longitude.toDouble() / scale)
        }
        return points
    }

    private val POWERS_OF_TEN = longArrayOf(1, 10, 100, 1_000, 10_000, 100_000, 1_000_000, 10_000_000)
}
