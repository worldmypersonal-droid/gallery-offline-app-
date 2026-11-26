package com.example.ui.util

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object FormatUtils {

    fun formatDateHeader(millis: Long): String {
        val nowCal = Calendar.getInstance()
        val targetCal = Calendar.getInstance().apply { timeInMillis = millis }

        val sameYear = nowCal.get(Calendar.YEAR) == targetCal.get(Calendar.YEAR)
        val todayDay = nowCal.get(Calendar.DAY_OF_YEAR)
        val targetDay = targetCal.get(Calendar.DAY_OF_YEAR)

        return when {
            sameYear && todayDay == targetDay -> "Today"
            sameYear && todayDay - targetDay == 1 -> "Yesterday"
            sameYear -> SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(Date(millis))
            else -> SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(millis))
        }
    }

    fun formatMonthYear(millis: Long): String {
        return SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date(millis))
    }

    fun formatFullDateTime(millis: Long): String {
        return SimpleDateFormat("MMM d, yyyy • h:mm a", Locale.getDefault()).format(Date(millis))
    }

    fun formatDuration(durationMs: Long): String {
        if (durationMs <= 0L) return "0:00"
        val totalSeconds = durationMs / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        val hours = minutes / 60L
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes % 60L, seconds)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, seconds)
        }
    }

    fun formatFileSize(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.US, "%.2f GB", gb)
    }

    fun daysRemainingInTrash(trashedAtMillis: Long?, retentionDays: Int = 30): Int {
        if (trashedAtMillis == null) return retentionDays
        val elapsedDays = ((System.currentTimeMillis() - trashedAtMillis) / (24L * 60L * 60L * 1000L)).toInt()
        return (retentionDays - elapsedDays).coerceAtLeast(0)
    }
}
