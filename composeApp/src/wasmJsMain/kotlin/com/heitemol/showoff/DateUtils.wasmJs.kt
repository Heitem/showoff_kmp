@file:OptIn(kotlin.js.ExperimentalWasmJsInterop::class)

package com.heitemol.showoff

/**
 * JS interop helpers — wasmJs cannot reach `kotlin.js.Date` directly, so we
 * expose minimal shims with `@JsFun`. We lean on the browser's `Date` and
 * `Intl.DateTimeFormat` so we don't need a date library in the wasm bundle.
 */

@JsFun("() => Date.now()")
private external fun jsNow(): Double

@JsFun(
    """(ms) => new Intl.DateTimeFormat('en-US', {
        year: 'numeric', month: 'short', day: 'numeric'
    }).format(new Date(ms))"""
)
private external fun jsFormatDate(epochMillis: Double): String

@JsFun(
    """(ms) => {
        const d = new Date(ms);
        const y = d.getFullYear();
        const m = String(d.getMonth() + 1).padStart(2, '0');
        const day = String(d.getDate()).padStart(2, '0');
        return y + '-' + m + '-' + day;
    }"""
)
private external fun jsFormatDateIso(epochMillis: Double): String

/**
 * Parse "YYYY-MM-DD" as a local-midnight epoch. Returns NaN on failure.
 * We deliberately split on '-' rather than passing to `new Date(str)`: that
 * constructor treats bare "YYYY-MM-DD" as UTC, which would shift the day in
 * negative timezones. Using the (year, monthIndex, day) ctor keeps it local.
 */
@JsFun(
    """(s) => {
        const m = /^(\d{4})-(\d{2})-(\d{2})$/.exec((s || '').trim());
        if (!m) return NaN;
        const d = new Date(+m[1], +m[2] - 1, +m[3]);
        return d.getTime();
    }"""
)
private external fun jsParseDate(text: String): Double

actual fun currentTimeMillis(): Long = jsNow().toLong()

actual fun formatDate(epochMillis: Long): String = jsFormatDate(epochMillis.toDouble())

actual fun formatDateIso(epochMillis: Long): String = jsFormatDateIso(epochMillis.toDouble())

actual fun parseDateOrNull(text: String): Long? {
    val ms = jsParseDate(text)
    return if (ms.isNaN()) null else ms.toLong()
}
