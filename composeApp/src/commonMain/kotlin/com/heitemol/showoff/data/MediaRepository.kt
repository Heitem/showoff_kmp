package com.heitemol.showoff.data

import app.cash.sqldelight.coroutines.asFlow
import app.cash.sqldelight.coroutines.mapToList
import com.heitemol.showoff.db.ShowOffDatabase
import com.heitemol.showoff.shared.model.MediaItem
import com.heitemol.showoff.shared.model.MediaType
import com.heitemol.showoff.shared.model.WatchStatus
import com.heitemol.showoff.shared.model.decodeEpisodeWatches
import com.heitemol.showoff.shared.model.encodeEpisodeWatches
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import com.heitemol.showoff.db.MediaEntry as MediaEntryDb

class MediaRepository(database: ShowOffDatabase) {
    private val queries = database.mediaEntryQueries

    fun observeAll(): Flow<List<MediaItem>> =
        queries.selectAll()
            .asFlow()
            .mapToList(Dispatchers.Default)
            .map { rows -> rows.map { it.toDomain() } }

    suspend fun insert(item: MediaItem) = withContext(Dispatchers.Default) {
        queries.insertItem(
            title = item.title,
            type = item.type.name,
            year = item.year?.toLong(),
            rating = item.rating.toDouble(),
            status = item.status.name,
            genre = item.genre,
            notes = item.notes,
            posterUrl = item.posterUrl,
            tmdbRating = item.tmdbRating.toDouble(),
            plot = item.plot,
            watchedDates = item.watchedDates.joinToString(","),
            tmdbId = item.tmdbId,
            episodeWatches = encodeEpisodeWatches(item.episodeWatches),
            originalTitle = item.originalTitle
        )
    }

    suspend fun update(item: MediaItem) = withContext(Dispatchers.Default) {
        queries.updateItem(
            title = item.title,
            type = item.type.name,
            year = item.year?.toLong(),
            rating = item.rating.toDouble(),
            status = item.status.name,
            genre = item.genre,
            notes = item.notes,
            posterUrl = item.posterUrl,
            tmdbRating = item.tmdbRating.toDouble(),
            plot = item.plot,
            watchedDates = item.watchedDates.joinToString(","),
            tmdbId = item.tmdbId,
            episodeWatches = encodeEpisodeWatches(item.episodeWatches),
            originalTitle = item.originalTitle,
            id = item.id
        )
    }

    suspend fun delete(id: Long) = withContext(Dispatchers.Default) {
        queries.deleteById(id)
    }

    suspend fun bulkInsert(items: List<MediaItem>) = withContext(Dispatchers.Default) {
        queries.transaction {
            items.forEach { item ->
                queries.insertItem(
                    title = item.title,
                    type = item.type.name,
                    year = item.year?.toLong(),
                    rating = item.rating.toDouble(),
                    status = item.status.name,
                    genre = item.genre,
                    notes = item.notes,
                    posterUrl = item.posterUrl,
                    tmdbRating = item.tmdbRating.toDouble(),
                    plot = item.plot,
                    watchedDates = item.watchedDates.joinToString(","),
                    tmdbId = item.tmdbId,
                    episodeWatches = encodeEpisodeWatches(item.episodeWatches),
                    originalTitle = item.originalTitle
                )
            }
        }
    }
}

private fun MediaEntryDb.toDomain() = MediaItem(
    id = id,
    title = title,
    type = runCatching { MediaType.valueOf(type) }.getOrDefault(MediaType.MOVIE),
    year = year?.toInt(),
    rating = rating.toFloat(),
    status = runCatching { WatchStatus.valueOf(status) }.getOrDefault(WatchStatus.COMPLETED),
    genre = genre,
    notes = notes,
    posterUrl = posterUrl,
    tmdbRating = tmdbRating.toFloat(),
    plot = plot,
    watchedDates = watchedDates.split(',').mapNotNull { it.trim().toLongOrNull() },
    tmdbId = tmdbId,
    episodeWatches = decodeEpisodeWatches(episodeWatches),
    originalTitle = originalTitle
)
