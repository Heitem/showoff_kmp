package com.heitemol.showoff

expect fun currentTimeMillis(): Long

/** Format epoch millis as "MMM d, yyyy" (e.g. "Apr 24, 2026"). */
expect fun formatDate(epochMillis: Long): String

/** Parse "YYYY-MM-DD" into epoch millis, or null if invalid. */
expect fun parseDateOrNull(text: String): Long?
