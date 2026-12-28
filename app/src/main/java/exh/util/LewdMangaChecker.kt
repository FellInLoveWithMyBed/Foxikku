// FOX --> lewd filter, ported from Komikku exh/util/LewdMangaChecker.kt
// Komikku checks its embedded sources. Foxikku has no embedded sources, so the source id lists
// below are the extension ids and the old ids, and the source name check covers the rest.
package exh.util

import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.domain.source.manga.service.MangaSourceManager
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// Public so the library clean titles action can limit itself to these sources, like Komikku.
val eHentaiSourceIds = setOf(
    1713178126840476467L, // E-Hentai
    6225928719850211219L, // ExHentai
    6901L, // old E-Hentai
    6902L, // old ExHentai
)

val nHentaiSourceIds = setOf(
    7309872737163460316L, // NHentai
    6907L, // old NHentai
)

private val otherLewdSourceIds = setOf(
    2221515250486218861L, // Pururin
    6707338697138388238L, // Tsumino
    1802675169972965535L, // 8muses
    1401584337232758222L, // HBrowse
    6909L, // old Tsumino
    6912L, // old HBrowse
)

// Komikku also hides the old lewd source series:
private val oldLewdSourceRange = 6905L..6913L

// Komikku's isEhBasedManga() needs its embedded source. Foxikku has no embedded source, so the
// check is the extension ids above plus the extension name. Internal so it can be tested.
internal fun isEhBasedSource(sourceId: Long, sourceName: String?): Boolean {
    if (sourceId in eHentaiSourceIds) return true
    if (sourceName == null) return false
    return sourceName.contains("e-hentai", true) || sourceName.contains("exhentai", true)
}

fun Manga.isEhBasedManga(): Boolean {
    if (source in eHentaiSourceIds) return true
    val sourceName = Injekt.get<MangaSourceManager>().get(source)?.name
    return isEhBasedSource(source, sourceName)
}

internal fun isLewdEntry(sourceId: Long, sourceName: String?, genre: List<String>?): Boolean {
    val tags = genre.orEmpty()

    // E-Hentai based sources (also language extensions, matched by name) and NHentai use the Non-H tag.
    if (isEhBasedSource(sourceId, sourceName) || sourceId in nHentaiSourceIds) {
        return tags.none { tag -> tag.contains("non-h", true) }
    }

    return sourceId in oldLewdSourceRange ||
        sourceId in otherLewdSourceIds ||
        (sourceName != null && isLewdSourceName(sourceName)) ||
        tags.any { tag -> isLewdTag(tag) }
}

fun Manga.isLewd(): Boolean {
    val sourceName = Injekt.get<MangaSourceManager>().get(source)?.name
    return isLewdEntry(source, sourceName, genre)
}

private fun isLewdTag(tag: String): Boolean {
    return tag.contains("hentai", true) ||
        tag.contains("adult", true) ||
        tag.contains("smut", true) ||
        tag.contains("lewd", true) ||
        tag.contains("nsfw", true) ||
        tag.contains("erotica", true) ||
        tag.contains("pornographic", true) ||
        tag.contains("mature", true) ||
        tag.contains("18+", true)
}

private fun isLewdSourceName(source: String): Boolean {
    return source.contains("allporncomic", true) ||
        source.contains("hentai cafe", true) ||
        source.contains("hentai2read", true) ||
        source.contains("hentaifox", true) ||
        source.contains("hentainexus", true) ||
        source.contains("manhwahentai.me", true) ||
        source.contains("milftoon", true) ||
        source.contains("myhentaicomics", true) ||
        source.contains("myhentaigallery", true) ||
        source.contains("ninehentai", true) ||
        source.contains("pururin", true) ||
        source.contains("simply hentai", true) ||
        source.contains("tsumino", true) ||
        source.contains("8muses", true) ||
        source.contains("hbrowse", true) ||
        source.contains("nhentai", true) ||
        source.contains("erofus", true) ||
        source.contains("luscious", true) ||
        source.contains("doujins", true) ||
        source.contains("multporn", true) ||
        source.contains("vcp", true) ||
        source.contains("vmp", true) ||
        source.contains("hentai", true)
}
// FOX <--
