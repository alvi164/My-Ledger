package com.example.myledger.domain.calculation

import com.example.myledger.domain.model.RecurrenceFrequency
import java.time.Instant
import java.time.ZoneId

data class RecurringOccurrence(
    val dueAt: Long,
    val key: String,
)

object RecurringCalculator {
    fun nextDueAfter(
        dueAt: Long,
        frequency: RecurrenceFrequency,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long {
        val dateTime = Instant.ofEpochMilli(dueAt).atZone(zoneId)
        val next = when (frequency) {
            RecurrenceFrequency.DAILY -> dateTime.plusDays(1)
            RecurrenceFrequency.WEEKLY -> dateTime.plusWeeks(1)
            RecurrenceFrequency.MONTHLY -> dateTime.plusMonths(1)
            RecurrenceFrequency.YEARLY -> dateTime.plusYears(1)
        }
        return next.toInstant().toEpochMilli()
    }

    fun dueOccurrences(
        templateId: Long,
        nextDueAt: Long,
        now: Long,
        frequency: RecurrenceFrequency,
        maxOccurrences: Int = 370,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): List<RecurringOccurrence> {
        if (nextDueAt > now) return emptyList()
        val occurrences = mutableListOf<RecurringOccurrence>()
        var due = nextDueAt
        while (due <= now && occurrences.size < maxOccurrences) {
            occurrences += RecurringOccurrence(
                dueAt = due,
                key = "$templateId:$due",
            )
            due = nextDueAfter(due, frequency, zoneId)
        }
        return occurrences
    }
}
