package com.example.routewise.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AddressSearchTest {
    @Test fun acceptsPersianAndEnglishLabelsAndRejectsInvalidCoordinates() {
        val point = MapCoordinate(35.7, 51.4)
        assertEquals(AddressResult("تهران، میدان انقلاب", point), validAddressResult("تهران، میدان انقلاب", 35.7, 51.4))
        assertEquals(AddressResult("Enghelab Square, Tehran", point), validAddressResult("Enghelab Square, Tehran", 35.7, 51.4))
        assertNull(validAddressResult(" ", 35.7, 51.4))
        assertNull(validAddressResult("Tehran", Double.NaN, 51.4))
        assertNull(validAddressResult("Tehran", 35.7, 181.0))
    }
}
