package com.heitemol.showoff

interface Platform {
    val name: String
}

expect fun getPlatform(): Platform