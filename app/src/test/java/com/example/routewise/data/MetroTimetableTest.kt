package com.example.routewise.data

import com.example.routewise.routing.MetroEdge
import com.example.routewise.routing.MetroPath
import com.example.routewise.routing.MetroState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime

class MetroTimetableTest {
    private val timetable = readMetroTimetable(requireNotNull(javaClass.classLoader?.getResourceAsStream("metro/timetables/line-7.json")).bufferedReader().use { it.readText() })
    private fun ride(from: String, to: String, pattern: String = "tehran:route:line-7-main:active-0:reverse") =
        MetroEdge.Ride(MetroState("tehran:station:$from", pattern), MetroState("tehran:station:$to", pattern), null, 1)
    private val ketabToDadman = MetroPath(listOf(ride("meydan-e-ketab", "shahid-dadman")))

    @Test fun usesRecordedTrainAtOrAfterReadyTime() {
        val ready = LocalDateTime.parse("2026-12-26T05:30:00") // Saturday
        val trip = requireNotNull(timetable.findTrip(ketabToDadman, ready, false))
        assertEquals(LocalDateTime.parse("2026-12-26T05:30:00"), trip.boardAt)
        assertEquals(LocalDateTime.parse("2026-12-26T05:34:00"), trip.alightAt)
        assertEquals(LocalDateTime.parse("2026-12-26T05:45:00"), timetable.findTrip(ketabToDadman, ready.plusSeconds(1), false)?.boardAt)
    }

    @Test fun holidayOverridesWeekdayAndFridayUsesHoliday() {
        val saturday = LocalDateTime.parse("2026-12-26T05:30:00")
        assertEquals(LocalDateTime.parse("2026-12-26T06:00:00"), timetable.findTrip(ketabToDadman, saturday, true)?.boardAt)
        assertEquals(LocalDateTime.parse("2027-01-01T06:00:00"), timetable.findTrip(ketabToDadman, LocalDateTime.parse("2027-01-01T05:30:00"), false)?.boardAt)
    }

    @Test fun rejectsWrongRouteAndLateDeparture() {
        val ready = LocalDateTime.parse("2026-12-26T05:30:00")
        val wrong = MetroPath(listOf(ride("meydan-e-ketab", "shahid-dadman", "other:active-0:reverse")))
        assertNull(timetable.findTrip(wrong, ready, false))
        assertNull(timetable.findTrip(ketabToDadman, ready.withHour(23), false))
    }

    @Test fun selectsOppositeDirectionAndThursday() {
        val path = MetroPath(listOf(ride("varzeshgah-e-takhti", "basij", "tehran:route:line-7-main:active-0:forward")))
        val trip = requireNotNull(timetable.findTrip(path, LocalDateTime.parse("2026-12-31T05:30:00"), false))
        assertEquals(LocalDateTime.parse("2026-12-31T05:30:00"), trip.boardAt)
        assertEquals(LocalDateTime.parse("2026-12-31T05:34:00"), trip.alightAt)
    }
}
