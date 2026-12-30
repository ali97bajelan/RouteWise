package com.example.routewise.data

import com.example.routewise.routing.MetroEdge
import com.example.routewise.routing.MetroPath
import com.example.routewise.routing.MetroState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.io.ByteArrayInputStream
import java.nio.charset.CharacterCodingException
import java.time.LocalDateTime

class MetroTimetableTest {
    private val timetable = readMetroTimetable(requireNotNull(javaClass.classLoader?.getResourceAsStream("metro/timetables/line-7.json")).bufferedReader().use { it.readText() })
    private fun ride(from: String, to: String, pattern: String = "tehran:route:line-7-main:active-0:reverse") =
        MetroEdge.Ride(MetroState("tehran:station:$from", pattern), MetroState("tehran:station:$to", pattern), null, 1)
    private val ketabToDadman = MetroPath(listOf(ride("meydan-e-ketab", "shahid-dadman")))

    @Test fun intervalLookupUsesDirectedRouteAndMedianObservedDuration() {
        val data = MetroTimetable(listOf(
            TimetableSchedule("r", "WEEKDAY", listOf("a", "b"), listOf(listOf(0, 100), listOf(200, 500), listOf(400, 600))),
            TimetableSchedule("r", "WEEKDAY", listOf("b", "a"), listOf(listOf(0, 400))),
        ))
        fun edge(from: String, to: String, route: String = "r") = MetroEdge.Ride(
            MetroState(from, "$route:active-0"), MetroState(to, "$route:active-0"), null, 1,
        )
        assertEquals(200, data.intervalSeconds(edge("a", "b")))
        assertEquals(400, data.intervalSeconds(edge("b", "a")))
        assertNull(data.intervalSeconds(edge("a", "b", "other")))
        assertNull(data.intervalSeconds(edge("a", "c")))
    }

    @Test fun validatesTimetableStructureBeforeUse() {
        val valid = """{"schedules":[{"routeId":"r","dayType":"WEEKDAY","stations":["a","b"],"trips":[[100,200]]}]}"""
        assertEquals(listOf(100, 200), readMetroTimetable(valid).schedules.single().trips.single())
        val malformed = listOf(
            "{}",
            valid.replace("\"WEEKDAY\"", "\"OTHER\""),
            valid.replace("\"a\",\"b\"", "\"a\",\"a\""),
            valid.replace("[100,200]", "[100]"),
            valid.replace("[100,200]", "[200,100]"),
            valid.replace("[100,200]", "[100,172800]"),
            valid.replace("[100,200]", "[100,200.5]"),
            valid.replace("[100,200]", "[100,null]"),
        )
        malformed.forEach { json -> assertThrows(Exception::class.java) { readMetroTimetable(json) } }
    }

    @Test fun streamReaderRejectsOversizeAndInvalidUtf8() {
        assertThrows(IllegalArgumentException::class.java) {
            readMetroTimetable(ByteArrayInputStream(ByteArray(TehranMetroSnapshotReader.MAX_ASSET_BYTES + 1)))
        }
        assertThrows(CharacterCodingException::class.java) {
            readMetroTimetable(ByteArrayInputStream(byteArrayOf(0xc3.toByte(), 0x28)))
        }
    }

    @Test fun usesRecordedTrainAtOrAfterReadyTime() {
        val ready = LocalDateTime.parse("2026-12-26T05:30:00") // Saturday
        val trip = requireNotNull(timetable.findTrip(ketabToDadman, ready, false))
        assertEquals(LocalDateTime.parse("2026-12-26T05:30:00"), trip.boardAt)
        assertEquals(LocalDateTime.parse("2026-12-26T05:34:00"), trip.alightAt)
        assertEquals(LocalDateTime.parse("2026-12-26T05:45:00"), timetable.findTrip(ketabToDadman, ready.plusSeconds(1), false)?.boardAt)
    }

    @Test fun firstRideUsesTimetableEvenWhenTransferTimeIsUnknown() {
        val first = ride("meydan-e-ketab", "shahid-dadman")
        val nextState = MetroState(first.to.stationId, "another-pattern")
        val transfer = MetroEdge.Transfer(first.to, nextState, null, 1)
        val next = MetroEdge.Ride(nextState, MetroState("another-station", "another-pattern"), null, 1)
        val path = MetroPath(listOf(first, transfer, next))
        val ready = LocalDateTime.parse("2026-12-26T05:30:01")
        assertNull(timetable.findTrip(path, ready, false))
        assertEquals(LocalDateTime.parse("2026-12-26T05:45:00"), timetable.findFirstTrip(path, ready, false)?.boardAt)
    }

    @Test fun connectionRequiresFourMinutesAndWaitsForNextTrain() {
        val first = ride("a", "b", "r1:active-0:forward")
        val second = ride("b", "c", "r2:active-0:forward")
        val transfer = MetroEdge.Transfer(first.to, second.from, null, 1)
        val connection = MetroPath(listOf(first, transfer, second))
        val schedules = MetroTimetable(listOf(
            TimetableSchedule("r1", "WEEKDAY", listOf(first.from.stationId, first.to.stationId), listOf(listOf(36000, 36600))),
            TimetableSchedule("r2", "WEEKDAY", listOf(second.from.stationId, second.to.stationId), listOf(listOf(36839, 37400), listOf(36840, 37500))),
        ))
        val result = requireNotNull(schedules.findTrip(connection, LocalDateTime.parse("2026-12-26T09:59:00"), false))
        assertEquals(LocalDateTime.parse("2026-12-26T10:00:00"), result.boardAt)
        assertEquals(LocalDateTime.parse("2026-12-26T10:25:00"), result.alightAt)
        assertNull(schedules.copy(schedules = schedules.schedules.dropLast(1)).findTrip(connection, LocalDateTime.parse("2026-12-26T09:59:00"), false))
        assertNull(schedules.findTrip(MetroPath(listOf(first, transfer)), LocalDateTime.parse("2026-12-26T09:59:00"), false))
    }

    @Test fun connectionAfterMidnightIsNotAssumed() {
        val first = ride("a", "b", "r1:active-0:forward")
        val second = ride("b", "c", "r2:active-0:forward")
        val schedules = MetroTimetable(listOf(
            TimetableSchedule("r1", "THURSDAY", listOf(first.from.stationId, first.to.stationId), listOf(listOf(86280, 86340))),
            TimetableSchedule("r2", "HOLIDAY", listOf(second.from.stationId, second.to.stationId), listOf(listOf(60, 600))),
        ))
        assertNull(schedules.findTrip(MetroPath(listOf(first, MetroEdge.Transfer(first.to, second.from, null, 1), second)), LocalDateTime.parse("2026-12-31T23:58:00"), false))
    }

    @Test fun stationAccessUsesOverridesInBothDirectionsAndDefaults() {
        assertEquals(5L, stationAccessMinutes("tehran:station:tajrish"))
        assertEquals(4L, stationAccessMinutes("tehran:station:teatr-e-shahr"))
        assertEquals(4L, stationAccessMinutes("tehran:station:meydan-e-hazrat-vali-asr"))
        assertEquals(2L, stationAccessMinutes("tehran:station:other"))
        val time = LocalDateTime.parse("2026-12-26T05:24:00")
        val ready = requireNotNull(platformReadyAt(time, 60.0, "tehran:station:tajrish"))
        assertEquals(LocalDateTime.parse("2026-12-26T05:30:00"), ready)
        assertEquals(LocalDateTime.parse("2026-12-26T05:45:00"), timetable.findTrip(ketabToDadman, ready.plusSeconds(1), false)?.boardAt)
        assertEquals(LocalDateTime.parse("2026-12-26T05:30:01"), destinationArrivalAt(time, 61.0, "tehran:station:tajrish"))
        assertEquals(LocalDateTime.parse("2026-12-26T05:27:00"), destinationArrivalAt(time, 60.0, "tehran:station:other"))
        assertNull(platformReadyAt(time, null, "tehran:station:tajrish"))
        assertNull(destinationArrivalAt(time, null, "tehran:station:tajrish"))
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

    @Test fun line6UsesDirectionAndHolidaySchedule() {
        val line6 = readMetroTimetable(requireNotNull(javaClass.classLoader?.getResourceAsStream("metro/timetables/line-6.json")).bufferedReader().use { it.readText() })
        val forward = "tehran:route:line-6-main:active-0:forward"
        val reverse = "tehran:route:line-6-main:active-1:reverse"
        val northToSouth = MetroPath(listOf(ride("kouhsar", "shohada-ye-kan", forward)))
        val southToNorth = MetroPath(listOf(ride("shohada-ye-dowlat-abad", "kiyan-shahr", reverse)))
        val saturday = LocalDateTime.parse("2026-12-26T05:30:00")
        assertEquals(LocalDateTime.parse("2026-12-26T05:32:00"), line6.findTrip(northToSouth, saturday, false)?.alightAt)
        assertEquals(LocalDateTime.parse("2026-12-26T05:34:00"), line6.findTrip(southToNorth, saturday, false)?.alightAt)
        assertEquals(LocalDateTime.parse("2026-12-26T06:00:00"), line6.findTrip(northToSouth, saturday, true)?.boardAt)
        assertNull(line6.findTrip(ketabToDadman, saturday, false))
        val lateTrip = MetroPath(listOf(ride("kiyan-shahr", "shohada-ye-dowlat-abad", "tehran:route:line-6-main:active-1:forward")))
        assertEquals(LocalDateTime.parse("2027-01-01T00:02:00"), line6.findTrip(lateTrip, LocalDateTime.parse("2026-12-31T23:58:00"), false)?.alightAt)
    }
}
