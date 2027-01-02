/*
 * Foxikku - Parents guide and cast data source.
 *
 * The response shapes and the parents guide request are ported from Nuvio:
 * https://github.com/NuvioMedia/NuvioMobile
 * (composeApp/src/commonMain/kotlin/com/nuvio/app/features/player/ParentalGuideRepository.kt)
 * and https://github.com/NuvioMedia/NuvioTV
 * (app/src/main/java/com/nuvio/tv/data/remote/api/ParentalGuideApi.kt).
 *
 * Nuvio is free software, licensed under the GNU General Public License v3.0.
 * Foxikku is free software, licensed under the GNU General Public License v3.0.
 * See <https://www.gnu.org/licenses/>.
 */

package eu.kanade.tachiyomi.data.guide

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

internal const val ANIME_GUIDE_BASE_URL = "https://api.tiffara.com"

internal class AnimeGuideApi(
    private val client: OkHttpClient,
    private val json: Json,
) {
    fun searchTitles(title: String): List<ImdbTitle> {
        val url = "$ANIME_GUIDE_BASE_URL/search/titles".toHttpUrl().newBuilder()
            .addQueryParameter("query", title)
            .addQueryParameter("limit", "10")
            .build()
        return json.decodeFromString<SearchTitlesResponse>(request(url)).titles
    }

    fun parentsGuide(imdbId: String): ParentsGuideResponse {
        val url = "$ANIME_GUIDE_BASE_URL/titles/$imdbId/parentsGuide".toHttpUrl()
        return json.decodeFromString(request(url))
    }

    fun credits(imdbId: String): CreditsResponse {
        val url = "$ANIME_GUIDE_BASE_URL/titles/$imdbId/credits".toHttpUrl().newBuilder()
            .addQueryParameter("categories", "actor")
            .addQueryParameter("categories", "actress")
            .addQueryParameter("pageSize", "25")
            .build()
        return json.decodeFromString(request(url))
    }

    private fun request(url: HttpUrl): String {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IOException("HTTP ${response.code}")
            }
            return response.body.string()
        }
    }
}

@Serializable
internal data class SearchTitlesResponse(
    val titles: List<ImdbTitle> = emptyList(),
)

@Serializable
internal data class ImdbTitle(
    val id: String = "",
    val type: String? = null,
    val primaryTitle: String = "",
    val originalTitle: String? = null,
    val startYear: Int? = null,
    val endYear: Int? = null,
)

@Serializable
internal data class ParentsGuideResponse(
    @SerialName("parentsGuide") val parentsGuide: List<ParentsGuideCategory> = emptyList(),
)

@Serializable
internal data class ParentsGuideCategory(
    val category: String = "",
    val severityBreakdowns: List<SeverityBreakdown>? = null,
)

@Serializable
internal data class SeverityBreakdown(
    val severityLevel: String = "",
    val voteCount: Int = 0,
)

@Serializable
internal data class CreditsResponse(
    val credits: List<ImdbCredit> = emptyList(),
)

@Serializable
internal data class ImdbCredit(
    val name: ImdbName? = null,
    val category: String = "",
    val characters: List<String>? = null,
)

@Serializable
internal data class ImdbName(
    val displayName: String = "",
    val primaryImage: ImdbImage? = null,
)

@Serializable
internal data class ImdbImage(
    val url: String? = null,
)
