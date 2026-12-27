// FOX --> ported from komikku-app/anikku, mass migration. Adapted for anime.
package mihon.feature.migration.config

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.presentation.components.AppBar
import eu.kanade.presentation.util.Screen
import eu.kanade.tachiyomi.animesource.AnimeCatalogueSource
import kotlinx.coroutines.flow.update
import mihon.feature.migration.list.MigrationListScreen
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.i18n.fox.FXMR
import tachiyomi.i18n.fox.mass_migration_available_header
import tachiyomi.i18n.fox.mass_migration_continue
import tachiyomi.i18n.fox.mass_migration_selected_header
import tachiyomi.i18n.fox.mass_migration_title
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

/**
 * Screen that lets the user pick the sources used by the mass migration.
 * The selection is saved, and the next step opens the migration list.
 */
class MigrationConfigScreen(private val animeIds: Collection<Long>) : Screen() {

    constructor(animeId: Long) : this(listOf(animeId))

    @Composable
    override fun Content() {
        val navigator = LocalNavigator.currentOrThrow
        val screenModel = rememberScreenModel { ScreenModel() }
        val state by screenModel.state.collectAsState()

        var sheetOpen by rememberSaveable { mutableStateOf(false) }

        if (state.isLoading) {
            LoadingScreen()
            return
        }

        val (selectedSources, availableSources) = state.sources.partition { it.isSelected }

        Scaffold(
            topBar = {
                AppBar(
                    title = stringResource(FXMR.strings.mass_migration_title),
                    navigateUp = navigator::pop,
                    scrollBehavior = it,
                )
            },
            floatingActionButton = {
                if (selectedSources.isNotEmpty()) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            screenModel.saveSources()
                            sheetOpen = true
                        },
                    ) {
                        Text(text = stringResource(FXMR.strings.mass_migration_continue))
                    }
                }
            },
        ) { contentPadding ->
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    top = contentPadding.calculateTopPadding(),
                    bottom = contentPadding.calculateBottomPadding() + 88.dp,
                ),
            ) {
                if (selectedSources.isNotEmpty()) {
                    item("selected-header") {
                        Text(
                            text = stringResource(FXMR.strings.mass_migration_selected_header),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    items(selectedSources, key = { "selected-${it.source.id}" }) { item ->
                        SourceItem(
                            item = item,
                            onClick = { screenModel.toggleSelection(item.source.id) },
                        )
                    }
                }
                if (availableSources.isNotEmpty()) {
                    item("available-header") {
                        Text(
                            text = stringResource(FXMR.strings.mass_migration_available_header),
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        )
                    }
                    items(availableSources, key = { "available-${it.source.id}" }) { item ->
                        SourceItem(
                            item = item,
                            onClick = { screenModel.toggleSelection(item.source.id) },
                        )
                    }
                }
            }
        }

        if (sheetOpen) {
            MigrationConfigScreenSheet(
                preferences = screenModel.sourcePreferences,
                onDismissRequest = { sheetOpen = false },
                onStartMigration = { extraSearchQuery ->
                    sheetOpen = false
                    navigator.replace(MigrationListScreen(animeIds, extraSearchQuery))
                },
            )
        }
    }

    @Composable
    private fun SourceItem(
        item: MigrationSource,
        onClick: () -> Unit,
    ) {
        ListItem(
            headlineContent = {
                Text(
                    text = item.source.name,
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            trailingContent = {
                Checkbox(
                    checked = item.isSelected,
                    onCheckedChange = null,
                )
            },
            modifier = Modifier.clickable(onClick = onClick),
        )
    }

    private class ScreenModel(
        val sourcePreferences: SourcePreferences = Injekt.get(),
        private val sourceManager: AnimeSourceManager = Injekt.get(),
    ) : StateScreenModel<ScreenModel.State>(State()) {

        init {
            screenModelScope.launchIO {
                initSources()
                mutableState.update { it.copy(isLoading = false) }
            }
        }

        private fun updateSources(action: (List<MigrationSource>) -> List<MigrationSource>) {
            mutableState.update { state ->
                state.copy(
                    sources = action(state.sources)
                        .sortedWith(compareBy({ !it.isSelected }, { it.source.name })),
                )
            }
        }

        private fun initSources() {
            val languages = sourcePreferences.enabledLanguages().get()
            val savedSources = sourcePreferences.migrationSources().get()
                .split(",")
                .mapNotNull { it.trim().toLongOrNull() }

            val sources = sourceManager.getOnlineSources()
                .filterIsInstance<AnimeCatalogueSource>()
                .filter { languages.isEmpty() || it.lang in languages }
                .map {
                    MigrationSource(
                        source = it,
                        isSelected = if (savedSources.isNotEmpty()) {
                            it.id in savedSources
                        } else {
                            true
                        },
                    )
                }

            updateSources { sources }
        }

        fun toggleSelection(id: Long) {
            updateSources { sources ->
                sources.map { source ->
                    if (source.source.id == id) {
                        source.copy(isSelected = !source.isSelected)
                    } else {
                        source
                    }
                }
            }
        }

        fun saveSources() {
            state.value.sources
                .filter { it.isSelected }
                .joinToString(",") { it.source.id.toString() }
                .let { sourcePreferences.migrationSources().set(it) }
        }

        data class State(
            val isLoading: Boolean = true,
            val sources: List<MigrationSource> = emptyList(),
        )
    }

    private data class MigrationSource(
        val source: AnimeCatalogueSource,
        val isSelected: Boolean,
    )
}
// FOX <--
