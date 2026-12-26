@file:Suppress("PropertyName")

package eu.kanade.tachiyomi.data.database.models.manga

import kotlinx.serialization.json.JsonObject
import mihon.core.common.extensions.EMPTY

class ChapterImpl : Chapter {

    override var id: Long? = null

    override var manga_id: Long? = null

    override lateinit var url: String

    override lateinit var name: String

    override var scanlator: String? = null

    override var read: Boolean = false

    override var bookmark: Boolean = false

    override var last_page_read: Int = 0

    override var date_fetch: Long = 0

    override var date_upload: Long = 0

    override var chapter_number: Float = 0f

    override var source_order: Int = 0

    // FOX --> extensions-lib 1.6 / Komikku: hidden per-source metadata.
    // The database does not store it, so it is always empty here.
    override var memo: JsonObject = JsonObject.EMPTY
    // FOX <--

    override var last_modified: Long = 0

    override var version: Long = 0

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other == null || javaClass != other.javaClass) return false

        val chapter = other as Chapter
        if (url != chapter.url) return false
        return id == chapter.id
    }

    override fun hashCode(): Int {
        return url.hashCode() + id.hashCode()
    }
}
