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
}
