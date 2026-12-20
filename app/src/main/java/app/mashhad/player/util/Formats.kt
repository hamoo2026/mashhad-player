package app.mashhad.player.util

import java.util.Locale

/**
 * The app always shows Western digits, in Arabic too: he asked for that once and
 * it stays. Arabic-Indic and Extended Arabic-Indic digits are folded to ASCII.
 */
fun String.westernDigits(): String {
    val out = StringBuilder(length)
    for (ch in this) {
        out.append(
            when (ch) {
                in '\u0660'..'\u0669' -> '0' + (ch - '\u0660')
                in '\u06F0'..'\u06F9' -> '0' + (ch - '\u06F0')
                else -> ch
            },
        )
    }
    return out.toString()
}

fun formatDuration(millis: Long): String {
    if (millis <= 0L) return "00:00"
    val totalSeconds = millis / 1000
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    val text = if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
    return text.westernDigits()
}

fun formatSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    val megabytes = bytes / (1024.0 * 1024.0)
    val text = if (megabytes >= 1024) {
        String.format(Locale.US, "%.1f GB", megabytes / 1024.0)
    } else {
        String.format(Locale.US, "%.0f MB", megabytes)
    }
    return text.westernDigits()
}

fun formatSpeed(speed: Float): String {
    val text = if (speed == speed.toInt().toFloat()) {
        speed.toInt().toString()
    } else {
        String.format(Locale.US, "%.2f", speed).trimEnd('0')
    }
    return "$text×".westernDigits()
}
