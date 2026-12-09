package com.example.util

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

fun formatMoney(amount: Double, symbol: String = "$", includeSign: Boolean = false): String {
    val absVal = abs(amount)
    val formatted = String.format(Locale.US, "%,.2f", absVal)
    val sign = when {
        amount < -0.004 -> "-"
        includeSign && amount > 0.004 -> "+"
        else -> ""
    }
    return "$sign$symbol$formatted"
}

fun formatQty(qty: Double): String {
    return if (qty % 1.0 == 0.0) {
        qty.toLong().toString()
    } else {
        String.format(Locale.US, "%.2f", qty)
    }
}

fun formatDateShort(timestamp: Long): String {
    return SimpleDateFormat("MMM dd, yyyy", Locale.US).format(Date(timestamp))
}

fun formatDateTime(timestamp: Long): String {
    return SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(timestamp))
}

fun formatIsoDate(timestamp: Long): String {
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(timestamp))
}

fun formatMonthBucket(timestamp: Long): String {
    return SimpleDateFormat("MMM yyyy", Locale.US).format(Date(timestamp))
}
