package eu.kanade.presentation.more.settings.screen

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.browse.AnimeExtensionStoresScreen
import eu.kanade.presentation.more.settings.screen.browse.MangaExtensionReposScreen
import eu.kanade.tachiyomi.util.system.AuthenticatorUtil.authenticate
import kotlinx.collections.immutable.persistentListOf
import mihon.domain.extension.anime.interactor.GetAnimeExtensionStoreCountAsFlow
import mihon.domain.extensionrepo.manga.interactor.GetMangaExtensionRepoCount
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.i18n.aniyomi.label_anime_extension_repos
import tachiyomi.i18n.aniyomi.label_manga_extension_repos
import tachiyomi.i18n.aniyomi.pref_hide_in_anime_library_items
import tachiyomi.i18n.aniyomi.pref_hide_in_manga_library_items
import tachiyomi.i18n.browse
import tachiyomi.i18n.fox.FXMR
import tachiyomi.i18n.fox.pref_expand_related_mangas
import tachiyomi.i18n.fox.pref_expand_related_mangas_summary
import tachiyomi.i18n.fox.pref_show_home_on_related_mangas
import tachiyomi.i18n.fox.pref_show_home_on_related_mangas_summary
import tachiyomi.i18n.fox.pref_source_related_mangas
import tachiyomi.i18n.fox.pref_source_related_mangas_summary
import tachiyomi.i18n.fox.put_related_mangas_in_overflow
import tachiyomi.i18n.fox.put_related_mangas_in_overflow_summary
import tachiyomi.i18n.label_sources
import tachiyomi.i18n.num_repos
import tachiyomi.i18n.parental_controls_info
import tachiyomi.i18n.pref_category_nsfw_content
import tachiyomi.i18n.pref_show_nsfw_source
import tachiyomi.i18n.requires_app_restart
import tachiyomi.presentation.core.i18n.pluralStringResource
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

object SettingsBrowseScreen : SearchableSettings {

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.browse

    @Composable
    override fun getPreferences(): List<Preference> {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow

        val sourcePreferences = remember { Injekt.get<SourcePreferences>() }
        // FOX --> related manga suggestions, ported from Komikku/Anikku
        val uiPreferences = remember { Injekt.get<UiPreferences>() }
        val relatedMangasInOverflow by uiPreferences.relatedMangasInOverflow.collectAsState()
        // FOX <--
        val getMangaExtensionRepoCount = remember { Injekt.get<GetMangaExtensionRepoCount>() }
        val getExtensionStoreCountAsFlow = remember { Injekt.get<GetAnimeExtensionStoreCountAsFlow>() }

        val mangaReposCount by getMangaExtensionRepoCount.subscribe().collectAsState(0)
        val animeReposCount by getExtensionStoreCountAsFlow().collectAsState(0)

        return listOf(
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.label_sources),
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = sourcePreferences.hideInAnimeLibraryItems(),
                        title = stringResource(AYMR.strings.pref_hide_in_anime_library_items),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = sourcePreferences.hideInMangaLibraryItems(),
                        title = stringResource(AYMR.strings.pref_hide_in_manga_library_items),
                    ),
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(AYMR.strings.label_anime_extension_repos),
                        subtitle = pluralStringResource(
                            MR.plurals.num_repos,
                            animeReposCount.toInt(),
                            animeReposCount,
                        ),
                        onClick = {
                            navigator.push(AnimeExtensionStoresScreen())
                        },
                    ),
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(AYMR.strings.label_manga_extension_repos),
                        subtitle = pluralStringResource(
                            MR.plurals.num_repos,
                            mangaReposCount,
                            mangaReposCount,
                        ),
                        onClick = {
                            navigator.push(MangaExtensionReposScreen())
                        },
                    ),
                ),
            ),
            // FOX --> related manga suggestions, ported from Komikku/Anikku
            Preference.PreferenceGroup(
                title = stringResource(FXMR.strings.pref_source_related_mangas),
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = sourcePreferences.relatedMangas(),
                        title = stringResource(FXMR.strings.pref_source_related_mangas),
                        subtitle = stringResource(FXMR.strings.pref_source_related_mangas_summary),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = uiPreferences.expandRelatedMangas,
                        title = stringResource(FXMR.strings.pref_expand_related_mangas),
                        subtitle = stringResource(FXMR.strings.pref_expand_related_mangas_summary),
                        enabled = sourcePreferences.relatedMangas().get(),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = uiPreferences.relatedMangasInOverflow,
                        enabled = !relatedMangasInOverflow,
                        title = stringResource(FXMR.strings.put_related_mangas_in_overflow),
                        subtitle = stringResource(FXMR.strings.put_related_mangas_in_overflow_summary),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = uiPreferences.showHomeOnRelatedMangas,
                        title = stringResource(FXMR.strings.pref_show_home_on_related_mangas),
                        subtitle = stringResource(FXMR.strings.pref_show_home_on_related_mangas_summary),
                        enabled = sourcePreferences.relatedMangas().get(),
                    ),
                ),
            ),
            // FOX <--
            Preference.PreferenceGroup(
                title = stringResource(MR.strings.pref_category_nsfw_content),
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = sourcePreferences.showNsfwSource(),
                        title = stringResource(MR.strings.pref_show_nsfw_source),
                        subtitle = stringResource(MR.strings.requires_app_restart),
                        onValueChanged = {
                            (context as FragmentActivity).authenticate(
                                title = context.stringResource(MR.strings.pref_category_nsfw_content),
                            )
                        },
                    ),
                    Preference.PreferenceItem.InfoPreference(
                        stringResource(MR.strings.parental_controls_info),
                    ),
                ),
            ),
        )
    }
}
