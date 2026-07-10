package com.example.myledger.core.util

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException

object TimeUtils {
    private val dateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    private val dateFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy")

    fun now(): Long = System.currentTimeMillis()

    fun startOfDay(millis: Long = now(), zoneId: ZoneId = ZoneId.systemDefault()): Long =
        Instant.ofEpochMilli(millis).atZone(zoneId).toLocalDate().atStartOfDay(zoneId).toInstant().toEpochMilli()

    fun startOfWeek(
        millis: Long = now(),
        firstDayOfWeek: DayOfWeek = DayOfWeek.MONDAY,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): Long {
        var date = Instant.ofEpochMilli(millis).atZone(zoneId).toLocalDate()
        while (date.dayOfWeek != firstDayOfWeek) {
            date = date.minusDays(1)
        }
        return date.atStartOfDay(zoneId).toInstant().toEpochMilli()
    }

    fun startOfMonth(millis: Long = now(), zoneId: ZoneId = ZoneId.systemDefault()): Long =
        YearMonth.from(Instant.ofEpochMilli(millis).atZone(zoneId)).atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()

    fun startOfLastMonth(millis: Long = now(), zoneId: ZoneId = ZoneId.systemDefault()): Long =
        YearMonth.from(Instant.ofEpochMilli(millis).atZone(zoneId)).minusMonths(1).atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()

    fun startOfYear(millis: Long = now(), zoneId: ZoneId = ZoneId.systemDefault()): Long =
        Instant.ofEpochMilli(millis).atZone(zoneId).toLocalDate().withDayOfYear(1).atStartOfDay(zoneId).toInstant().toEpochMilli()

    fun endOfDayExclusive(millis: Long = now(), zoneId: ZoneId = ZoneId.systemDefault()): Long =
        Instant.ofEpochMilli(startOfDay(millis, zoneId)).atZone(zoneId).plusDays(1).toInstant().toEpochMilli()

    fun endOfMonthExclusive(millis: Long = now(), zoneId: ZoneId = ZoneId.systemDefault()): Long =
        YearMonth.from(Instant.ofEpochMilli(millis).atZone(zoneId)).plusMonths(1).atDay(1).atStartOfDay(zoneId).toInstant().toEpochMilli()

    fun currentMonth(zoneId: ZoneId = ZoneId.systemDefault()): YearMonth =
        YearMonth.from(Instant.ofEpochMilli(now()).atZone(zoneId))

    fun formatDateTime(millis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(millis).atZone(zoneId).format(dateTimeFormatter)

    fun formatDate(millis: Long, zoneId: ZoneId = ZoneId.systemDefault()): String =
        Instant.ofEpochMilli(millis).atZone(zoneId).format(dateFormatter)

    fun parseDateTime(value: String, zoneId: ZoneId = ZoneId.systemDefault()): Long? =
        try {
            LocalDateTime.parse(value.trim(), dateTimeFormatter).atZone(zoneId).toInstant().toEpochMilli()
        } catch (_: DateTimeParseException) {
            null
        }

    fun fromDate(year: Int, month: Int, day: Int, zoneId: ZoneId = ZoneId.systemDefault()): Long =
        LocalDate.of(year, month, day).atStartOfDay(zoneId).toInstant().toEpochMilli()
}
