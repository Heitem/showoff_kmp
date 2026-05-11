package com.heitemol.showoff

expect fun currentTimeMillis(): Long

/** Format epoch millis as "MMM d, yyyy" (e.g. "Apr 24, 2026"). */
expect fun formatDate(epochMillis: Long): String

/** Format epoch millis as "YYYY-MM-DD" (e.g. "2026-04-24"). */
expect fun formatDateIso(epochMillis: Long): String

/** Parse "YYYY-MM-DD" into epoch millis, or null if invalid. */
expect fun parseDateOrNull(text: String): Long?
