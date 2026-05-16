package com.heitemol.showoff.data

import com.heitemol.showoff.network.MediaApi
import com.heitemol.showoff.shared.dto.EpisodeWatchDto
import com.heitemol.showoff.shared.dto.MediaItemDto
import com.heitemol.showoff.shared.dto.MediaUpsertRequest
import com.heitemol.showoff.shared.model.EpisodeWatch
import com.heitemol.showoff.shared.model.MediaItem
import com.heitemol.showoff.shared.model.MediaType
import com.heitemol.showoff.shared.model.WatchStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * HTTP-backed replacement for the local [MediaRepository]. Exposes the same surface
 * (`observeAll` + suspending mutators) so `App.kt` doesn't need to know whether the
 * source of truth is local SQLite or a remote server.
 *
 * Keeps an in-memory cache in a [MutableStateFlow]; every mutation updates the cache
 * optimistically after the server's success response. Call [refresh] after login to
 * seed the list, and [clear] on logout.
 */
class RemoteMediaRepository(private val api: MediaApi) {
    private val state = MutableStateFlow<List<MediaItem>>(emptyList())

    fun observeAll(): Flow<List<MediaItem>> = state.asStateFlow()

    suspend fun refresh() = withContext(Dispatchers.Default) {
        state.value = api.list().map { it.toDomain() }
    }

    suspend fun insert(item: MediaItem) = withContext(Dispatchers.Default) {
        val created = api.create(item.toUpsert()).toDomain()
        state.value = (listOf(created) + state.value)
    }

    suspend fun update(item: MediaItem) = withContext(Dispatchers.Default) {
        val updated = api.update(item.id, item.toUpsert()).toDomain()
        state.value = state.value.map { if (it.id == updated.id) updated else it }
    }

    suspend fun delete(id: Long) = withContext(Dispatchers.Default) {
        api.delete(id)
        state.value = state.value.filterNot { it.id == id }
    }

    suspend fun bulkInsert(items: List<MediaItem>) = withContext(Dispatchers.Default) {
        val created = items.map { api.create(it.toUpsert()).toDomain() }
        state.value = (created.reversed() + state.value)
    }

    /** Clear the in-memory cache (call on logout). */
    fun clear() {
        state.value = emptyList()
    }
}

private fun MediaItem.toUpsert() = MediaUpsertRequest(
    title = title,
    type = type.name,
    year = year,
    rating = rating,
    status = status.name,
    genre = genre,
    notes = notes,
    posterUrl = posterUrl,
    tmdbRating = tmdbRating,
    plot = plot,
    watchedDates = watchedDates,
    tmdbId = tmdbId,
    episodeWatches = episodeWatches.map {
        EpisodeWatchDto(it.season, it.episode, it.watchedAt)
    },
    originalTitle = originalTitle,
)

private fun MediaItemDto.toDomain() = MediaItem(
    id = id,
    title = title,
    type = runCatching { MediaType.valueOf(type) }.getOrDefault(MediaType.MOVIE),
    year = year,
    rating = rating,
    status = runCatching { WatchStatus.valueOf(status) }.getOrDefault(WatchStatus.COMPLETED),
    genre = genre,
    notes = notes,
    posterUrl = posterUrl,
    tmdbRating = tmdbRating,
    plot = plot,
    watchedDates = watchedDates,
    tmdbId = tmdbId,
    episodeWatches = episodeWatches.map {
        EpisodeWatch(it.season, it.episode, it.watchedAt)
    },
    originalTitle = originalTitle,
)
