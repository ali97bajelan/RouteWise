package com.example.routewise.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WalkingDisplayMinutesTest {
    @Test fun totalMatchesIndividuallyRoundedLegs() {
        assertEquals(7, displayedWalkingMinutes(361.0))
        assertEquals(4, displayedWalkingMinutes(181.0))
        assertEquals(11, displayedWalkingTotalMinutes(361.0, 181.0))
        assertEquals(5, displayedWalkingTotalMinutes(120.0, 180.0))
        assertEquals(0, displayedWalkingTotalMinutes(0.0, 0.0))
        assertNull(displayedWalkingTotalMinutes(null, 180.0))
    }
}
