package com.example.myledger.core.util

object TagUtils {
    fun fromCsv(value: String): List<String> =
        value.split(",").map { it.trim() }.filter { it.isNotBlank() }.distinct()

    fun toCsv(tags: List<String>): String =
        tags.map { it.trim() }.filter { it.isNotBlank() }.distinct().joinToString(",")
}
