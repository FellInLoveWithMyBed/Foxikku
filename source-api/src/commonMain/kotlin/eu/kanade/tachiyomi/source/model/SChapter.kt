@file:Suppress("PropertyName")

package eu.kanade.tachiyomi.source.model

import kotlinx.serialization.json.JsonObject
import java.io.Serializable

interface SChapter : Serializable {

    var url: String

    var name: String

    var date_upload: Long

    var chapter_number: Float

    var scanlator: String?

    // FOX --> extensions-lib 1.6 / Komikku: hidden per-source metadata.
    // A source built for 1.6 calls getMemo(). Not saved to the database.
    var memo: JsonObject
    // FOX <--

    fun copyFrom(other: SChapter) {
        name = other.name
        url = other.url
        date_upload = other.date_upload
        chapter_number = other.chapter_number
        scanlator = other.scanlator
        // FOX -->
        memo = other.memo
        // FOX <--
    }

    companion object {
        fun create(): SChapter {
            return SChapterImpl()
        }
    }
}
