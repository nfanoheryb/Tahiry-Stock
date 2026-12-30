package com.example.ui

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val numberFormatter: NumberFormat = NumberFormat.getIntegerInstance(Locale.US)
private val dateTimeFormatter: SimpleDateFormat = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
private val dateFormatter: SimpleDateFormat = SimpleDateFormat("dd MMM yyyy", Locale.getDefault())

fun formatAriary(amount: Long): String {
    return "${numberFormatter.format(amount)} Ar"
}

fun formatCompactNumber(value: Long): String {
    return numberFormatter.format(value)
}

fun formatSignedDelta(delta: Long): String {
    return if (delta > 0L) "+${numberFormatter.format(delta)}" else numberFormatter.format(delta)
}

fun formatTimestamp(epochMillis: Long): String {
    return dateTimeFormatter.format(Date(epochMillis))
}

fun formatDate(epochMillis: Long): String {
    return dateFormatter.format(Date(epochMillis))
}
