package com.example.myledger.domain.calculation

import com.example.myledger.domain.model.RecurrenceFrequency
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Test

class RecurringCalculatorTest {
    private val zone = ZoneId.of("UTC")

    @Test
    fun monthlyNextDuePreservesCalendarIntent() {
        val start = LocalDate.of(2026, 1, 31).atStartOfDay(zone).toInstant().toEpochMilli()
        val next = RecurringCalculator.nextDueAfter(start, RecurrenceFrequency.MONTHLY, zone)
        val nextDate = java.time.Instant.ofEpochMilli(next).atZone(zone).toLocalDate()

        assertEquals(LocalDate.of(2026, 2, 28), nextDate)
    }

    @Test
    fun dueOccurrencesGeneratesSafeKeysUpToNow() {
        val start = LocalDate.of(2026, 7, 1).atStartOfDay(zone).toInstant().toEpochMilli()
        val now = LocalDate.of(2026, 7, 4).atStartOfDay(zone).toInstant().toEpochMilli()

        val occurrences = RecurringCalculator.dueOccurrences(
            templateId = 7,
            nextDueAt = start,
            now = now,
            frequency = RecurrenceFrequency.DAILY,
            zoneId = zone,
        )

        assertEquals(4, occurrences.size)
        assertEquals("7:$start", occurrences.first().key)
    }

    @Test
    fun yearlyNextDueFromLeapDayLandsOnFeb28() {
        val start = LocalDate.of(2028, 2, 29).atStartOfDay(zone).toInstant().toEpochMilli()
        val next = RecurringCalculator.nextDueAfter(start, RecurrenceFrequency.YEARLY, zone)

        assertEquals(
            LocalDate.of(2029, 2, 28),
            java.time.Instant.ofEpochMilli(next).atZone(zone).toLocalDate(),
        )
    }

    @Test
    fun monthlyAnchorDriftsAfterShortMonth() {
        // Characterisation: only the next due date is stored, so Jan 31 ->
        // Feb 28 -> Mar 28 (the original 31st anchor is not recovered).
        val jan31 = LocalDate.of(2026, 1, 31).atStartOfDay(zone).toInstant().toEpochMilli()
        val feb = RecurringCalculator.nextDueAfter(jan31, RecurrenceFrequency.MONTHLY, zone)
        val mar = RecurringCalculator.nextDueAfter(feb, RecurrenceFrequency.MONTHLY, zone)

        assertEquals(
            LocalDate.of(2026, 3, 28),
            java.time.Instant.ofEpochMilli(mar).atZone(zone).toLocalDate(),
        )
    }

    @Test
    fun weeklyNextDuePreservesLocalTimeAcrossDst() {
        val newYork = ZoneId.of("America/New_York")
        // US DST starts 2026-03-08; a 09:00 weekly item stays at 09:00 local.
        val start = LocalDate.of(2026, 3, 7).atTime(9, 0).atZone(newYork)
        val next = RecurringCalculator.nextDueAfter(
            start.toInstant().toEpochMilli(),
            RecurrenceFrequency.WEEKLY,
            newYork,
        )
        val nextLocal = java.time.Instant.ofEpochMilli(next).atZone(newYork)

        assertEquals(LocalDate.of(2026, 3, 14), nextLocal.toLocalDate())
        assertEquals(9, nextLocal.hour)
    }

    @Test
    fun dueOccurrencesEmptyWhenNextDueIsInFuture() {
        val now = LocalDate.of(2026, 7, 1).atStartOfDay(zone).toInstant().toEpochMilli()

        val occurrences = RecurringCalculator.dueOccurrences(
            templateId = 7,
            nextDueAt = now + 1L,
            now = now,
            frequency = RecurrenceFrequency.DAILY,
            zoneId = zone,
        )

        assertEquals(emptyList<RecurringOccurrence>(), occurrences)
    }

    @Test
    fun dueOccurrencesIncludesExactlyNow() {
        val now = LocalDate.of(2026, 7, 1).atStartOfDay(zone).toInstant().toEpochMilli()

        val occurrences = RecurringCalculator.dueOccurrences(
            templateId = 7,
            nextDueAt = now,
            now = now,
            frequency = RecurrenceFrequency.DAILY,
            zoneId = zone,
        )

        assertEquals(1, occurrences.size)
        assertEquals(now, occurrences.single().dueAt)
    }

    @Test
    fun dueOccurrencesRespectsMaxOccurrencesCap() {
        val start = LocalDate.of(2020, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()
        val now = LocalDate.of(2026, 1, 1).atStartOfDay(zone).toInstant().toEpochMilli()

        val occurrences = RecurringCalculator.dueOccurrences(
            templateId = 7,
            nextDueAt = start,
            now = now,
            frequency = RecurrenceFrequency.DAILY,
            maxOccurrences = 10,
            zoneId = zone,
        )

        assertEquals(10, occurrences.size)
        assertEquals(occurrences.size, occurrences.map { it.key }.distinct().size)
    }
}
