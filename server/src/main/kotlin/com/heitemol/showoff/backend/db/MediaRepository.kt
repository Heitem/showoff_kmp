package com.heitemol.showoff.backend.db

import com.heitemol.showoff.shared.dto.EpisodeWatchDto
import com.heitemol.showoff.shared.dto.MediaItemDto
import com.heitemol.showoff.shared.dto.MediaUpsertRequest
import org.jetbrains.exposed.v1.core.ResultRow
import org.jetbrains.exposed.v1.core.SortOrder
import org.jetbrains.exposed.v1.core.and
import org.jetbrains.exposed.v1.core.dao.id.EntityID
import org.jetbrains.exposed.v1.core.eq
import org.jetbrains.exposed.v1.jdbc.deleteWhere
import org.jetbrains.exposed.v1.jdbc.insertAndGetId
import org.jetbrains.exposed.v1.jdbc.selectAll
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.jetbrains.exposed.v1.jdbc.update

private fun encodeEpisodeWatchDtos(items: List<EpisodeWatchDto>): String =
    items.joinToString(";") {
        "${it.season ?: ""}|${it.episode ?: ""}|${it.watchedAt ?: ""}"
    }

private fun decodeEpisodeWatchDtos(text: String): List<EpisodeWatchDto> {
    if (text.isBlank()) return emptyList()
    return text.split(";").mapNotNull { entry ->
        val parts = entry.split("|")
        if (parts.size < 3) return@mapNotNull null
        val season = parts[0].toIntOrNull()
        val episode = parts[1].toIntOrNull()
        val watchedAt = parts[2].toLongOrNull()
        if (season == null && episode == null && watchedAt == null) null
        else EpisodeWatchDto(season, episode, watchedAt)
    }
}

class MediaRepository {

    fun listForUser(userId: Long): List<MediaItemDto> = transaction {
        MediaEntries.selectAll()
            .where { MediaEntries.userId eq userId }
            .orderBy(MediaEntries.id, SortOrder.DESC)
            .map { it.toDto() }
    }

    fun getForUser(userId: Long, id: Long): MediaItemDto? = transaction {
        MediaEntries.selectAll()
            .where { (MediaEntries.id eq id) and (MediaEntries.userId eq userId) }
            .limit(1)
            .firstOrNull()
            ?.toDto()
    }

    fun create(userId: Long, req: MediaUpsertRequest): MediaItemDto = transaction {
        val now = System.currentTimeMillis()
        val newId = MediaEntries.insertAndGetId {
            it[MediaEntries.userId] = EntityID(userId, Users)
            it[title] = req.title
            it[type] = req.type
            it[year] = req.year
            it[rating] = req.rating.toDouble()
            it[status] = req.status
            it[genre] = req.genre
            it[notes] = req.notes
            it[posterUrl] = req.posterUrl
            it[tmdbRating] = req.tmdbRating.toDouble()
            it[plot] = req.plot
            it[watchedDates] = req.watchedDates.joinToString(",")
            it[tmdbId] = req.tmdbId
            it[episodeWatches] = encodeEpisodeWatchDtos(req.episodeWatches)
            it[originalTitle] = req.originalTitle
            it[updatedAt] = now
        }.value
        getForUser(userId, newId)!!
    }

    /** Returns the updated row, or null if it doesn't exist or doesn't belong to the user. */
    fun update(userId: Long, id: Long, req: MediaUpsertRequest): MediaItemDto? = transaction {
        val now = System.currentTimeMillis()
        val updated = MediaEntries.update({ (MediaEntries.id eq id) and (MediaEntries.userId eq userId) }) {
            it[title] = req.title
            it[type] = req.type
            it[year] = req.year
            it[rating] = req.rating.toDouble()
            it[status] = req.status
            it[genre] = req.genre
            it[notes] = req.notes
            it[posterUrl] = req.posterUrl
            it[tmdbRating] = req.tmdbRating.toDouble()
            it[plot] = req.plot
            it[watchedDates] = req.watchedDates.joinToString(",")
            it[tmdbId] = req.tmdbId
            it[episodeWatches] = encodeEpisodeWatchDtos(req.episodeWatches)
            it[originalTitle] = req.originalTitle
            it[updatedAt] = now
        }
        if (updated == 0) null else getForUser(userId, id)
    }

    fun delete(userId: Long, id: Long): Boolean = transaction {
        MediaEntries.deleteWhere { (MediaEntries.id eq id) and (MediaEntries.userId eq userId) } > 0
    }
}

private fun ResultRow.toDto() = MediaItemDto(
    id = this[MediaEntries.id].value,
    title = this[MediaEntries.title],
    type = this[MediaEntries.type],
    year = this[MediaEntries.year],
    rating = this[MediaEntries.rating].toFloat(),
    status = this[MediaEntries.status],
    genre = this[MediaEntries.genre],
    notes = this[MediaEntries.notes],
    posterUrl = this[MediaEntries.posterUrl],
    tmdbRating = this[MediaEntries.tmdbRating].toFloat(),
    plot = this[MediaEntries.plot],
    watchedDates = this[MediaEntries.watchedDates]
        .split(',')
        .mapNotNull { it.trim().toLongOrNull() },
    tmdbId = this[MediaEntries.tmdbId],
    episodeWatches = decodeEpisodeWatchDtos(this[MediaEntries.episodeWatches]),
    originalTitle = this[MediaEntries.originalTitle],
    updatedAt = this[MediaEntries.updatedAt],
)
