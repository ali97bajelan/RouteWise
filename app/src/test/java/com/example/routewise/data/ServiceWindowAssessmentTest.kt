package com.example.routewise.data

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import org.junit.Assert.*
import org.junit.Test

class ServiceWindowAssessmentTest {
    private val monday = LocalDate.of(2026, 1, 5)
    private val timing = DatasetServiceTiming(
        patternId = "p",
        window = DatasetServiceWindow(LocalTime.of(23, 0), LocalTime.of(1, 0)),
        headway = null,
        validFrom = monday,
        validUntil = monday,
        sourceIds = listOf("fixture"),
        daysOfWeek = setOf(DayOfWeek.MONDAY),
    )

    private fun assess(instant: String, vararg records: DatasetServiceTiming) =
        assessServiceWindows("p", Instant.parse(instant), records.toList())

    @Test fun overnightUsesTehranStartingServiceDateAndExclusiveEnd() {
        // Tehran is UTC+03:30 on these dates: Monday 23:00 through Tuesday 01:00.
        val expected = ServiceWindowAssessment.WithinRecordedWindow(listOf(timing))
        assertEquals(expected, assess("2026-01-05T19:30:00Z", timing))
        assertEquals(expected, assess("2026-01-05T21:29:59Z", timing))
        assertEquals(ServiceWindowAssessment.OutsideRecordedWindows, assess("2026-01-05T21:30:00Z", timing))
        assertEquals(ServiceWindowAssessment.OutsideRecordedWindows, assess("2026-01-06T19:30:00Z", timing))
    }

    @Test fun missingConstraintsAndMissingRecordsStayUnknown() {
        val inside = "2026-01-05T20:00:00Z"
        for (record in listOf(timing.copy(window = null), timing.copy(validFrom = null),
            timing.copy(validUntil = null), timing.copy(daysOfWeek = null))) {
            assertEquals(ServiceWindowAssessment.Unknown, assess(inside, record))
        }
        assertEquals(ServiceWindowAssessment.Unknown, assess(inside))
        assertEquals(ServiceWindowAssessment.Unknown, assess(inside, timing.copy(patternId = "other")))
        assertEquals(ServiceWindowAssessment.OutsideRecordedWindows, assess("2026-01-05T12:00:00Z", timing.copy(validFrom = null)))
    }

    @Test fun matchingEvidenceWinsOverUnknownAndOutsideRecords() {
        val inside = "2026-01-05T20:00:00Z"
        val unknown = timing.copy(window = null)
        val outside = timing.copy(daysOfWeek = setOf(DayOfWeek.TUESDAY))
        assertEquals(ServiceWindowAssessment.WithinRecordedWindow(listOf(timing)), assess(inside, unknown, outside, timing))
        assertEquals(ServiceWindowAssessment.Unknown, assess(inside, unknown, outside))
    }

    @Test fun usesHistoricalTehranTimezoneRules() {
        val date = LocalDate.of(2021, 6, 7)
        val record = timing.copy(window = DatasetServiceWindow(LocalTime.of(8, 0), LocalTime.of(9, 0)),
            validFrom = date, validUntil = date)
        assertEquals(ServiceWindowAssessment.WithinRecordedWindow(listOf(record)), assess("2021-06-07T03:30:00Z", record))
        assertEquals(ServiceWindowAssessment.OutsideRecordedWindows, assess("2021-06-07T04:30:00Z", record))
    }

    @Test fun daytimeWindowHonorsBothInclusiveValidityDates() {
        val daytime = timing.copy(window = DatasetServiceWindow(LocalTime.of(8, 0), LocalTime.of(9, 0)),
            validUntil = monday.plusDays(7))
        val expected = ServiceWindowAssessment.WithinRecordedWindow(listOf(daytime))
        assertEquals(expected, assess("2026-01-05T04:30:00Z", daytime))
        assertEquals(expected, assess("2026-01-12T04:30:00Z", daytime))
        assertEquals(ServiceWindowAssessment.OutsideRecordedWindows, assess("2026-01-12T05:30:00Z", daytime))
        assertEquals(ServiceWindowAssessment.OutsideRecordedWindows, assess("2026-01-19T04:30:00Z", daytime))
    }
}
