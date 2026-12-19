package com.heitemol.showoff.shared.dto

import kotlinx.serialization.Serializable

@Serializable
data class ErrorResponse(val error: String, val details: String? = null)

@Serializable
data class ServiceInfo(val service: String, val endpoints: List<String>)

@Serializable
data class HealthResponse(val status: String)

@Serializable
data class AnimeCheckResponse(val warning: String? = null, val title: TitleInfo)

@Serializable
data class LatestVersion(
    val version: String,
    val downloads: PlatformDownloads,
    val releaseNotesUrl: String? = null,
    val mandatory: Boolean = false,
)

@Serializable
data class PlatformDownloads(
    val windows: String? = null,
    val macos: String? = null,
    val linux: String? = null,
    val android: String? = null,
)
