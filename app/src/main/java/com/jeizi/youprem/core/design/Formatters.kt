package com.jeizi.youprem.core.design

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

object Formatters {
    fun formatDurationSeconds(seconds: Long): String {
        if (seconds <= 0L) return "0:00"
        val hours = seconds / 3600
        val minutes = (seconds % 3600) / 60
        val secs = seconds % 60
        return if (hours > 0) {
            String.format(Locale.US, "%d:%02d:%02d", hours, minutes, secs)
        } else {
            String.format(Locale.US, "%d:%02d", minutes, secs)
        }
    }

    fun formatDurationMillis(millis: Long): String {
        val safeMillis = millis.coerceAtLeast(0L)
        return formatDurationSeconds(safeMillis / 1000L)
    }

    fun formatViewCount(views: Long): String? {
        if (views < 0L) return null
        return when {
            views >= 1_000_000_000L -> String.format(Locale.US, "%.1fB views", views / 1_000_000_000.0)
            views >= 1_000_000L -> String.format(Locale.US, "%.1fM views", views / 1_000_000.0)
            views >= 1_000L -> String.format(Locale.US, "%.1fK views", views / 1_000.0)
            views == 1L -> "1 view"
            else -> "$views views"
        }
    }

    fun formatUploadDate(rawDate: String?): String? {
        val trimmed = rawDate?.trim()?.takeIf { it.isNotEmpty() } ?: return null
        val isoPrefix = Regex("^(\\d{4}-\\d{2}-\\d{2})").find(trimmed)?.groupValues?.getOrNull(1)
        if (isoPrefix != null) {
            return runCatching {
                val date = LocalDate.parse(isoPrefix)
                date.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault()))
            }.getOrDefault(trimmed)
        }
        return trimmed
    }

    fun formatSubscriberCount(count: Long): String? {
        if (count < 0L) return null
        return when {
            count >= 1_000_000_000L -> String.format(Locale.US, "%.1fB subscribers", count / 1_000_000_000.0)
            count >= 1_000_000L -> String.format(Locale.US, "%.1fM subscribers", count / 1_000_000.0)
            count >= 1_000L -> String.format(Locale.US, "%.1fK subscribers", count / 1_000.0)
            count == 1L -> "1 subscriber"
            else -> "$count subscribers"
        }
    }
}
