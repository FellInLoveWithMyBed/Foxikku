package tachiyomi.data.entries.manga

import eu.kanade.tachiyomi.source.model.UpdateStrategy
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import tachiyomi.domain.entries.manga.model.CustomMangaInfo
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.library.manga.LibraryManga

// FOX --> custom manga info comes from the query row itself, so it cannot be a cold cache.
private val genreSerializer = ListSerializer(String.serializer())
private val json = Json
// FOX <--

object MangaMapper {

    fun mapManga(
        id: Long,
        source: Long,
        url: String,
        artist: String?,
        author: String?,
        description: String?,
        genre: List<String>?,
        title: String,
        status: Long,
        thumbnailUrl: String?,
        favorite: Boolean,
        lastUpdate: Long?,
        nextUpdate: Long?,
        initialized: Boolean,
        viewerFlags: Long,
        chapterFlags: Long,
        coverLastModified: Long,
        dateAdded: Long,
        updateStrategy: UpdateStrategy,
        calculateInterval: Long,
        lastModifiedAt: Long,
        favoriteModifiedAt: Long?,
        version: Long,
        @Suppress("UNUSED_PARAMETER")
        isSyncing: Long,
        // FOX --> custom manga info columns of the same query row
        customTitle: String? = null,
        customAuthor: String? = null,
        customArtist: String? = null,
        customThumbnailUrl: String? = null,
        customDescription: String? = null,
        customGenre: String? = null,
        customStatus: Long? = null,
        // FOX <--
    ): Manga {
        // FOX --> custom manga info. An edited value wins over the value of the source.
        val customInfo = customMangaInfo(
            id = id,
            title = customTitle,
            author = customAuthor,
            artist = customArtist,
            thumbnailUrl = customThumbnailUrl,
            description = customDescription,
            genre = customGenre,
            status = customStatus,
        )
        // FOX <--
        return Manga(
            id = id,
            source = source,
            favorite = favorite,
            lastUpdate = lastUpdate ?: 0,
            nextUpdate = nextUpdate ?: 0,
            fetchInterval = calculateInterval.toInt(),
            dateAdded = dateAdded,
            viewerFlags = viewerFlags,
            chapterFlags = chapterFlags,
            coverLastModified = coverLastModified,
            url = url,
            title = title,
            artist = artist,
            author = author,
            description = description,
            genre = genre,
            status = status,
            thumbnailUrl = thumbnailUrl,
            updateStrategy = updateStrategy,
            initialized = initialized,
            lastModifiedAt = lastModifiedAt,
            favoriteModifiedAt = favoriteModifiedAt,
            version = version,
            // FOX --> the values of the source, used by the backup
            ogTitle = title,
            ogAuthor = author,
            ogArtist = artist,
            ogDescription = description,
            ogGenre = genre,
            ogStatus = status,
            ogThumbnailUrl = thumbnailUrl,
            // FOX <--
        ).applyCustomMangaInfo(customInfo)
    }

    fun mapLibraryManga(
        id: Long,
        source: Long,
        url: String,
        artist: String?,
        author: String?,
        description: String?,
        genre: List<String>?,
        title: String,
        status: Long,
        thumbnailUrl: String?,
        favorite: Boolean,
        lastUpdate: Long?,
        nextUpdate: Long?,
        initialized: Boolean,
        viewerFlags: Long,
        chapterFlags: Long,
        coverLastModified: Long,
        dateAdded: Long,
        updateStrategy: UpdateStrategy,
        calculateInterval: Long,
        lastModifiedAt: Long,
        favoriteModifiedAt: Long?,
        version: Long,
        isSyncing: Long,
        totalCount: Long,
        readCount: Double,
        latestUpload: Long,
        chapterFetchedAt: Long,
        lastRead: Long,
        bookmarkCount: Double,
        category: Long,
        // FOX --> custom manga info columns of the same view row
        customTitle: String? = null,
        customAuthor: String? = null,
        customArtist: String? = null,
        customThumbnailUrl: String? = null,
        customDescription: String? = null,
        customGenre: String? = null,
        customStatus: Long? = null,
        // FOX <--
    ): LibraryManga = LibraryManga(
        manga = mapManga(
            id,
            source,
            url,
            artist,
            author,
            description,
            genre,
            title,
            status,
            thumbnailUrl,
            favorite,
            lastUpdate,
            nextUpdate,
            initialized,
            viewerFlags,
            chapterFlags,
            coverLastModified,
            dateAdded,
            updateStrategy,
            calculateInterval,
            lastModifiedAt,
            favoriteModifiedAt,
            version,
            isSyncing,
            customTitle,
            customAuthor,
            customArtist,
            customThumbnailUrl,
            customDescription,
            customGenre,
            customStatus,
        ),
        category = category,
        totalChapters = totalCount,
        readCount = readCount.toLong(),
        bookmarkCount = bookmarkCount.toLong(),
        latestUpload = latestUpload,
        chapterFetchedAt = chapterFetchedAt,
        lastRead = lastRead,
    )
}

// FOX --> custom manga info: an edit wins over the source value, the og values always keep the source values.
// Public so the app unit tests can call it.
fun Manga.applyCustomMangaInfo(customInfo: CustomMangaInfo?): Manga {
    if (customInfo == null) return this
    return copy(
        title = customInfo.title ?: title,
        artist = customInfo.artist ?: artist,
        author = customInfo.author ?: author,
        description = customInfo.description ?: description,
        genre = customInfo.genre ?: genre,
        status = customInfo.status ?: status,
        thumbnailUrl = customInfo.thumbnailUrl ?: thumbnailUrl,
    )
}

private fun customMangaInfo(
    id: Long,
    title: String?,
    author: String?,
    artist: String?,
    thumbnailUrl: String?,
    description: String?,
    genre: String?,
    status: Long?,
): CustomMangaInfo? {
    if (
        title == null &&
        author == null &&
        artist == null &&
        thumbnailUrl == null &&
        description == null &&
        genre == null &&
        status == null
    ) {
        return null
    }
    return CustomMangaInfo(
        id = id,
        title = title,
        author = author,
        artist = artist,
        thumbnailUrl = thumbnailUrl,
        description = description,
        genre = genre?.let { runCatching { json.decodeFromString(genreSerializer, it) }.getOrNull() },
        status = status,
    )
}
// FOX <--
