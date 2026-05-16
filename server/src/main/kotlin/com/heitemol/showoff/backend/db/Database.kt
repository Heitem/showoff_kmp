package com.heitemol.showoff.backend.db

import org.jetbrains.exposed.v1.core.ReferenceOption
import org.jetbrains.exposed.v1.core.dao.id.LongIdTable
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.SchemaUtils
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import java.io.File

object Users : LongIdTable("users") {
    val email = varchar("email", 255).uniqueIndex()
    val passwordHash = varchar("password_hash", 100) // bcrypt $2a$... is 60 chars; 100 leaves headroom
    val createdAt = long("created_at")
}

object MediaEntries : LongIdTable("media_entries") {
    val userId = reference("user_id", Users, onDelete = ReferenceOption.CASCADE).index()
    val title = text("title")
    val type = varchar("type", 32)
    val year = integer("year").nullable()
    val rating = double("rating").default(0.0)
    val status = varchar("status", 32)
    val genre = text("genre").default("")
    val notes = text("notes").default("")
    val posterUrl = text("poster_url").default("")
    val tmdbRating = double("tmdb_rating").default(0.0)
    val plot = text("plot").default("")
    val watchedDates = text("watched_dates").default("") // comma-joined longs
    val tmdbId = varchar("tmdb_id", 32).default("")
    val episodeWatches = text("episode_watches").default("") // see encodeEpisodeWatches
    val originalTitle = text("original_title").default("")
    val updatedAt = long("updated_at")
}

object DatabaseFactory {
    fun init(path: String) {
        val file = File(path).absoluteFile
        file.parentFile?.mkdirs()
        Database.connect(
            url = "jdbc:sqlite:${file.absolutePath}",
            driver = "org.sqlite.JDBC",
        )
        transaction {
            SchemaUtils.createMissingTablesAndColumns(Users, MediaEntries)
        }
    }
}
