package com.example.myledger.core.util

object UriListUtils {
    fun fromStored(value: String): List<String> =
        value.lineSequence().map { it.trim() }.filter { it.isNotBlank() }.distinct().toList()

    fun toStored(values: List<String>): String =
        values.map { it.trim() }.filter { it.isNotBlank() }.distinct().joinToString("\n")
}
