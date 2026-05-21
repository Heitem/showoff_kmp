package com.heitemol.showoff

/**
 * True only on the web (wasmJs) build. Used to gate UI that only makes sense in
 * the browser — e.g. the "download the native apps" buttons, which would be
 * redundant inside the Android/desktop apps themselves.
 */
expect fun isWebApp(): Boolean
