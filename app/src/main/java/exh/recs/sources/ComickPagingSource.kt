// FOX -->
// Ported from Komikku exh/recs/sources/ComickPagingSource.kt.
package exh.recs.sources

import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.network.GET
import eu.kanade.tachiyomi.network.NetworkHelper
import eu.kanade.tachiyomi.network.awaitSuccess
import eu.kanade.tachiyomi.network.parseAs
import eu.kanade.tachiyomi.source.model.MangasPage
import eu.kanade.tachiyomi.source.model.SManga
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.Headers
import okhttp3.HttpUrl.Companion.toHttpUrl
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.i18n.fox.FXMR
import tachiyomi.i18n.fox.community_recommendations
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import uy.kohesive.injekt.injectLazy

class ComickPagingSource(
    manga: Manga,
    private val recommendationSource: RecommendationSource,
) : RecommendationPagingSource(manga, recommendationSource) {

    override val name: String
        get() = "Comick"

    override val category: StringResource
        get() = FXMR.strings.community_recommendations

    override val associatedSourceId: Long
        get() = recommendationSource.id

    private val client by lazy { Injekt.get<NetworkHelper>().client }
    private val json by injectLazy<Json>()
    private val thumbnailBaseUrl = "https://meo.comick.pictures/"

    override suspend fun requestNextPage(currentPage: Int): MangasPage {
        val mangasPage = coroutineScope {
            val headers = Headers.Builder().apply {
                add("Referer", "api.comick.fun/")
                add("User-Agent", "Tachiyomi ${System.getProperty("http.agent")}")
            }

            // Comick extension populates the URL field with: '/comic/{hid}#'
            val url = "https://api.comick.fun/v1.0${manga.url}".toHttpUrl()
                .newBuilder()
                .addQueryParameter("tachiyomi", "true")
                .build()

            val request = GET(url, headers.build())

            val data = with(json) {
                client.newCall(request).awaitSuccess()
                    .parseAs<JsonObject>()
            }

            val recs = data["comic"]!!
                .jsonObject["recommendations"]!!
                .jsonArray
                .map { it.jsonObject["relates"]!! }
                .map { it.jsonObject }

            MangasPage(
                recs.map { rec ->
                    SManga.create().also {
                        it.title = rec["title"]!!.jsonPrimitive.content
                        it.url = "/comic/${rec["hid"]!!.jsonPrimitive.content}#"
                        it.thumbnail_url = thumbnailBaseUrl + rec["md_covers"]!!
                            .jsonArray
                            .map { it.jsonObject["b2key"]!!.jsonPrimitive.content }
                            .firstOrNull()
                        // Mark as uninitialized to force fetching missing metadata
                        it.initialized = false
                    }
                },
                false,
            )
        }

        return mangasPage.takeIf { it.mangas.isNotEmpty() } ?: throw NoResultsException()
    }

    companion object {
        // Same ids as Komikku source-api exh/source/SourceIds.kt (COMICK_IDS).
        val COMICK_IDS: Set<Long> = setOf(
            982606170401027267, // all
            2971557565147974499, // en
            8729626158695297897, // pt-BR
            5846182885417171581, // ru
            9126078936214680667, // fr
            3182432228546767958, // es-419
            7005108854993254607, // pl
            7186425300860782365, // tr
            8807318985460553537, // it
            9052019484488287695, // es
            5506707690027487154, // id
            7838940669485160901, // hu
            9191587139933034493, // vi
            3140511316190656180, // zh-Hant
            8266599095155001097, // ar
            7552236568334706863, // de
            1071494508319622063, // zh-Hans
            2159382907508433047, // ca
            8981320463367739957, // bg
            4246541831082737053, // th
            3146252372540608964, // fa
            3505068018066717349, // uk
            2147260678391898600, // mn
            6676949771764486043, // ro
            5354540502202034685, // he
            4731643595200952045, // ms
            8549617092958820123, // tl
            8288710818308434509, // ja
            5176570178081213805, // hi
            9199495862098963317, // my
            3493720175703105662, // ko
            2651978322082769022, // cs
            4153491877797434408, // pt
            6104206360977276112, // nl
            979314012722687145, // sv
            3598159956413889411, // bn
            5932005504194733317, // no
            1792260331167396074, // lt
            6190162673651111756, // el
            571668187470919545, // sr
            7137437402245830147, // da
        )
    }
}
// FOX <--
