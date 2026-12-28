package tachiyomi.data.entries.manga

import eu.kanade.tachiyomi.source.model.UpdateStrategy
import tachiyomi.domain.entries.manga.model.CustomMangaInfo
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.entries.manga.repository.CustomMangaRepository
import tachiyomi.domain.library.manga.LibraryManga
import uy.kohesive.injekt.injectLazy

object MangaMapper {
    // FOX --> custom manga info. The edited values win over the values of the source.
    private val customMangaRepository: CustomMangaRepository by injectLazy()
    // FOX <--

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
    ): Manga {
        // FOX --> custom manga info. An edited value wins over the value of the source.
        val customInfo = customMangaRepository.get(id)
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
// FOX <--
