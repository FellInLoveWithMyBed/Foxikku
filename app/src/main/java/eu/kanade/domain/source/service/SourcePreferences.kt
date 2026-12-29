package eu.kanade.domain.source.service

import eu.kanade.domain.source.interactor.SetMigrateSorting
import eu.kanade.tachiyomi.util.system.LocaleHelper
import mihon.domain.migration.model.MigrationFlag
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.preference.getEnum
import tachiyomi.domain.library.model.LibraryDisplayMode

class SourcePreferences(
    private val preferenceStore: PreferenceStore,
) {

    // Common options

    fun sourceDisplayMode() = preferenceStore.getObject(
        "pref_display_mode_catalogue",
        LibraryDisplayMode.default,
        LibraryDisplayMode.Serializer::serialize,
        LibraryDisplayMode.Serializer::deserialize,
    )

    fun enabledLanguages() = preferenceStore.getStringSet(
        "source_languages",
        LocaleHelper.getDefaultEnabledLanguages(),
    )

    fun showNsfwSource() = preferenceStore.getBoolean("show_nsfw_source", true)

    fun migrationSortingMode() = preferenceStore.getEnum(
        "pref_migration_sorting",
        SetMigrateSorting.Mode.ALPHABETICAL,
    )

    fun migrationSortingDirection() = preferenceStore.getEnum(
        "pref_migration_direction",
        SetMigrateSorting.Direction.ASCENDING,
    )

    // FOX --> mass migration, ported from komikku-app/anikku. Source ids are kept in order.
    fun migrationSources() = preferenceStore.getString("migration_anime_sources", "")

    fun migrationFlags() = preferenceStore.getInt("migration_anime_flags", MigrationFlag.all())

    fun migrationDeepSearchMode() = preferenceStore.getBoolean("migration_anime_deep_search", false)

    fun migrationPrioritizeByEpisodes() = preferenceStore.getBoolean("migration_anime_prioritize_by_episodes", false)

    fun migrationHideUnmatched() = preferenceStore.getBoolean("migration_anime_hide_unmatched", false)

    fun migrationHideWithoutUpdates() = preferenceStore.getBoolean("migration_anime_hide_without_updates", false)
    // FOX <--

    // FOX --> manga mass migration, ported from komikku-app/komikku. Kept apart from the anime side.
    fun mangaMigrationSources() = preferenceStore.getString("migration_manga_sources", "")

    fun mangaMigrationFlags() = preferenceStore.getInt("migration_manga_flags", MigrationFlag.all())

    fun mangaMigrationDeepSearchMode() = preferenceStore.getBoolean("migration_manga_deep_search", false)

    fun mangaMigrationPrioritizeByChapters() =
        preferenceStore.getBoolean("migration_manga_prioritize_by_chapters", false)

    fun mangaMigrationHideUnmatched() = preferenceStore.getBoolean("migration_manga_hide_unmatched", false)

    fun mangaMigrationHideWithoutUpdates() =
        preferenceStore.getBoolean("migration_manga_hide_without_updates", false)
    // FOX <--

    fun animeExtensionRepos() = preferenceStore.getStringSet("anime_extension_repos", emptySet())

    fun mangaExtensionRepos() = preferenceStore.getStringSet("extension_repos", emptySet())

    // FOX --> a disabled repo keeps its extensions out of the list, ported from Komikku
    fun disabledMangaExtensionRepos() = preferenceStore.getStringSet("disabled_manga_extension_repos", emptySet())
    // FOX <--

    fun trustedExtensions() = preferenceStore.getStringSet(
        Preference.appStateKey("trusted_extensions"),
        emptySet(),
    )

    fun globalSearchFilterState() = preferenceStore.getBoolean(
        Preference.appStateKey("has_filters_toggle_state"),
        false,
    )

    fun globalMangaSearchPinnedOnly() = preferenceStore.getBoolean(
        Preference.appStateKey("global_manga_search_pinned_only"),
        true,
    )

    fun globalAnimeSearchPinnedOnly() = preferenceStore.getBoolean(
        Preference.appStateKey("global_anime_search_pinned_only"),
        true,
    )

    // Mixture Sources

    fun disabledAnimeSources() = preferenceStore.getStringSet("hidden_anime_catalogues", emptySet())
    fun disabledMangaSources() = preferenceStore.getStringSet("hidden_catalogues", emptySet())

    fun incognitoAnimeExtensions() = preferenceStore.getStringSet("incognito_anime_extensions", emptySet())
    fun incognitoMangaExtensions() = preferenceStore.getStringSet("incognito_manga_extensions", emptySet())

    fun pinnedAnimeSources() = preferenceStore.getStringSet("pinned_anime_catalogues", emptySet())
    fun pinnedMangaSources() = preferenceStore.getStringSet("pinned_catalogues", emptySet())

    fun lastUsedAnimeSource() = preferenceStore.getLong(
        Preference.appStateKey("last_anime_catalogue_source"),
        -1,
    )
    fun lastUsedMangaSource() = preferenceStore.getLong(
        Preference.appStateKey("last_catalogue_source"),
        -1,
    )

    fun animeExtensionUpdatesCount() = preferenceStore.getInt("animeext_updates_count", 0)
    fun mangaExtensionUpdatesCount() = preferenceStore.getInt("ext_updates_count", 0)

    fun hideInAnimeLibraryItems() = preferenceStore.getBoolean(
        "browse_hide_in_anime_library_items",
        false,
    )

    fun hideInMangaLibraryItems() = preferenceStore.getBoolean(
        "browse_hide_in_library_items",
        false,
    )

    // SY -->

    // fun enableSourceBlacklist() = preferenceStore.getBoolean("eh_enable_source_blacklist", true)

    // fun sourcesTabCategories() = preferenceStore.getStringSet("sources_tab_categories", mutableSetOf())

    // fun sourcesTabCategoriesFilter() = preferenceStore.getBoolean("sources_tab_categories_filter", false)

    // fun sourcesTabSourcesInCategories() = preferenceStore.getStringSet("sources_tab_source_categories", mutableSetOf())

    fun dataSaver() = preferenceStore.getEnum("data_saver", DataSaver.NONE)

    fun dataSaverIgnoreJpeg() = preferenceStore.getBoolean("ignore_jpeg", false)

    fun dataSaverIgnoreGif() = preferenceStore.getBoolean("ignore_gif", true)

    fun dataSaverImageQuality() = preferenceStore.getInt("data_saver_image_quality", 80)

    fun dataSaverImageFormatJpeg() = preferenceStore.getBoolean(
        "data_saver_image_format_jpeg",
        false,
    )

    fun dataSaverServer() = preferenceStore.getString("data_saver_server", "")

    fun dataSaverColorBW() = preferenceStore.getBoolean("data_saver_color_bw", false)

    fun dataSaverExcludedSources() = preferenceStore.getStringSet("data_saver_excluded", emptySet())

    fun dataSaverDownloader() = preferenceStore.getBoolean("data_saver_downloader", true)

    enum class DataSaver {
        NONE,
        BANDWIDTH_HERO,
        WSRV_NL,
        RESMUSH_IT,
    }
    // SY <--

    // FOX --> source categories, ported from Anikku (sourcesTabCategories / sourcesTabSourcesInCategories).
    // Manga categories use the Anikku key names; anime categories have their own keys.
    fun sourcesTabCategories() = preferenceStore.getStringSet("sources_tab_categories", mutableSetOf())

    fun sourcesTabAnimeCategories() =
        preferenceStore.getStringSet("sources_tab_anime_categories", mutableSetOf())

    fun sourcesTabSourcesInCategories() =
        preferenceStore.getStringSet("sources_tab_source_categories", mutableSetOf())

    fun sourcesTabAnimeSourcesInCategories() =
        preferenceStore.getStringSet("sources_tab_anime_source_categories", mutableSetOf())
    // FOX <--

    // FOX --> related manga suggestions, ported from Komikku/Anikku
    fun relatedMangas() = preferenceStore.getBoolean("related_mangas", true)
    // FOX <--
}
