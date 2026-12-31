package eu.kanade.tachiyomi.ui.browse.anime.migration.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.model.StateScreenModel
import eu.kanade.domain.entries.anime.interactor.UpdateAnime
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.presentation.components.IndicatorSize
import eu.kanade.tachiyomi.animesource.model.FetchType
import eu.kanade.tachiyomi.data.cache.AnimeBackgroundCache
import eu.kanade.tachiyomi.data.cache.AnimeCoverCache
import eu.kanade.tachiyomi.data.download.anime.AnimeDownloadManager
import eu.kanade.tachiyomi.data.track.TrackerManager
import eu.kanade.tachiyomi.ui.browse.anime.migration.AnimeMigrationFlags
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.update
import logcat.LogPriority
import mihon.domain.migration.model.MigrationOutcome
import mihon.domain.migration.usecase.MigrateAnimeUseCase
import mihon.domain.source.interactor.UpdateAnimeFromRemote
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.PreferenceStore
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.category.anime.interactor.GetAnimeCategories
import tachiyomi.domain.category.anime.interactor.SetAnimeCategories
import tachiyomi.domain.entries.anime.model.Anime
import tachiyomi.domain.items.episode.interactor.GetEpisodesByAnimeId
import tachiyomi.domain.items.episode.interactor.UpdateEpisode
import tachiyomi.domain.source.anime.service.AnimeSourceManager
import tachiyomi.domain.track.anime.interactor.GetAnimeTracks
import tachiyomi.domain.track.anime.interactor.InsertAnimeTrack
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_close
import tachiyomi.i18n.action_retry
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.i18n.aniyomi.action_show_anime
import tachiyomi.i18n.aniyomi.label_cant_migrate_episode
import tachiyomi.i18n.aniyomi.label_cant_migrate_season
import tachiyomi.i18n.aniyomi.label_show_seasons
import tachiyomi.i18n.copy
import tachiyomi.i18n.migrate
import tachiyomi.i18n.migration_dialog_what_to_include
import tachiyomi.i18n.migration_failed_for_entry
import tachiyomi.i18n.migration_failed_source
import tachiyomi.i18n.migration_failed_source_missing
import tachiyomi.i18n.migration_failed_unknown
import tachiyomi.i18n.migration_failed_write
import tachiyomi.presentation.core.components.LabeledCheckbox
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.screens.LoadingScreen
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

@Composable
internal fun MigrateAnimeDialog(
    oldAnime: Anime,
    newAnime: Anime,
    screenModel: MigrateAnimeDialogScreenModel,
    onDismissRequest: () -> Unit,
    onClickTitle: () -> Unit,
    onClickSeasons: () -> Unit,
    onPopScreen: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val state by screenModel.state.collectAsState()

    val flags = remember { AnimeMigrationFlags.getFlags(oldAnime, screenModel.migrateFlags.get()) }
    val selectedFlags = remember { flags.map { it.isDefaultSelected }.toMutableStateList() }
    val canMigrate = remember { oldAnime.fetchType == newAnime.fetchType }

    if (state.isMigrating) {
        LoadingScreen(
            modifier = Modifier
                .background(MaterialTheme.colorScheme.background.copy(alpha = 0.7f)),
        )
    } else {
        AlertDialog(
            onDismissRequest = onDismissRequest,
            title = {
                Text(text = stringResource(MR.strings.migration_dialog_what_to_include))
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                ) {
                    // FOX --> show why the last migration failed and for which entry
                    state.error?.let { error ->
                        Row(
                            modifier = Modifier.padding(bottom = MaterialTheme.padding.small),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                modifier = Modifier.size(IndicatorSize),
                                tint = MaterialTheme.colorScheme.error,
                            )
                            Column {
                                Text(
                                    text = stringResource(MR.strings.migration_failed_for_entry, error.entryTitle),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                )
                                Text(
                                    text = migrationFailureMessage(error),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                    // FOX <--
                    if (canMigrate) {
                        flags.forEachIndexed { index, flag ->
                            LabeledCheckbox(
                                label = stringResource(flag.titleId),
                                checked = selectedFlags[index],
                                onCheckedChange = { selectedFlags[index] = it },
                            )
                        }
                    } else {
                        val message = if (oldAnime.fetchType == FetchType.Seasons) {
                            AYMR.strings.label_cant_migrate_season
                        } else {
                            AYMR.strings.label_cant_migrate_episode
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ErrorOutline,
                                contentDescription = null,
                                modifier = Modifier.size(IndicatorSize),
                                tint = MaterialTheme.colorScheme.error,
                            )
                            Text(
                                text = stringResource(message),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            },
            confirmButton = {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall),
                ) {
                    TextButton(
                        onClick = {
                            onDismissRequest()
                            onClickTitle()
                        },
                    ) {
                        Text(text = stringResource(AYMR.strings.action_show_anime))
                    }

                    if (newAnime.fetchType != FetchType.Episodes) {
                        TextButton(
                            onClick = {
                                onDismissRequest()
                                onClickSeasons()
                            },
                        ) {
                            Text(text = stringResource(AYMR.strings.label_show_seasons))
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    if (canMigrate) {
                        // FOX --> on a failure the user can close the dialog or retry the failed action
                        val error = state.error
                        if (error != null) {
                            TextButton(
                                onClick = {
                                    screenModel.clearError()
                                    onDismissRequest()
                                },
                            ) {
                                Text(text = stringResource(MR.strings.action_close))
                            }
                            TextButton(
                                onClick = {
                                    scope.launchIO {
                                        val migrated = screenModel.migrateAnime(
                                            oldAnime,
                                            newAnime,
                                            error.replace,
                                            AnimeMigrationFlags.getSelectedFlagsBitMap(selectedFlags, flags),
                                        )
                                        if (migrated) {
                                            withUIContext { onPopScreen() }
                                        }
                                    }
                                },
                            ) {
                                Text(text = stringResource(MR.strings.action_retry))
                            }
                        } else {
                            TextButton(
                                onClick = {
                                    scope.launchIO {
                                        val migrated = screenModel.migrateAnime(
                                            oldAnime,
                                            newAnime,
                                            false,
                                            AnimeMigrationFlags.getSelectedFlagsBitMap(selectedFlags, flags),
                                        )
                                        if (migrated) {
                                            withUIContext { onPopScreen() }
                                        }
                                    }
                                },
                            ) {
                                Text(text = stringResource(MR.strings.copy))
                            }
                            TextButton(
                                onClick = {
                                    scope.launchIO {
                                        val migrated = screenModel.migrateAnime(
                                            oldAnime,
                                            newAnime,
                                            true,
                                            AnimeMigrationFlags.getSelectedFlagsBitMap(selectedFlags, flags),
                                        )
                                        if (migrated) {
                                            withUIContext { onPopScreen() }
                                        }
                                    }
                                },
                            ) {
                                Text(text = stringResource(MR.strings.migrate))
                            }
                        }
                        // FOX <--
                    }
                }
            },
        )
    }
}

internal class MigrateAnimeDialogScreenModel(
    private val sourceManager: AnimeSourceManager = Injekt.get(),
    private val downloadManager: AnimeDownloadManager = Injekt.get(),
    private val updateAnime: UpdateAnime = Injekt.get(),
    private val getEpisodesByAnimeId: GetEpisodesByAnimeId = Injekt.get(),
    private val updateEpisode: UpdateEpisode = Injekt.get(),
    private val getCategories: GetAnimeCategories = Injekt.get(),
    private val setAnimeCategories: SetAnimeCategories = Injekt.get(),
    private val getTracks: GetAnimeTracks = Injekt.get(),
    private val insertTrack: InsertAnimeTrack = Injekt.get(),
    private val coverCache: AnimeCoverCache = Injekt.get(),
    private val backgroundCache: AnimeBackgroundCache = Injekt.get(),
    private val preferenceStore: PreferenceStore = Injekt.get(),
    private val updateAnimeFromRemote: UpdateAnimeFromRemote = Injekt.get(),
    private val sourcePreferences: SourcePreferences = Injekt.get(),
) : StateScreenModel<MigrateAnimeDialogScreenModel.State>(State()) {

    val migrateFlags: Preference<Int> by lazy {
        preferenceStore.getInt("migrate_flags", Int.MAX_VALUE)
    }

    private val migrateUseCase by lazy {
        MigrateAnimeUseCase(
            sourceManager = sourceManager,
            trackerManager = Injekt.get<TrackerManager>(),
            downloadManager = downloadManager,
            updateAnime = updateAnime,
            updateAnimeFromRemote = updateAnimeFromRemote,
            getEpisodesByAnimeId = getEpisodesByAnimeId,
            updateEpisode = updateEpisode,
            getCategories = getCategories,
            setAnimeCategories = setAnimeCategories,
            getTracks = getTracks,
            insertTrack = insertTrack,
            coverCache = coverCache,
            backgroundCache = backgroundCache,
            sourcePreferences = sourcePreferences,
        )
    }

    /** Returns true when the target entry is ready. On failure the old entry is untouched and the reason is shown. */
    suspend fun migrateAnime(
        oldAnime: Anime,
        newAnime: Anime,
        replace: Boolean,
        flags: Int,
    ): Boolean {
        migrateFlags.set(flags)
        mutableState.update { it.copy(isMigrating = true, error = null) }
        return try {
            when (
                val outcome = migrateUseCase.migrate(
                    current = oldAnime,
                    target = newAnime,
                    replace = replace,
                    presetFlags = AnimeMigrationFlags.toMigrationFlags(flags),
                )
            ) {
                MigrationOutcome.Success -> true

                is MigrationOutcome.Failure -> {
                    logMigrationFailure(oldAnime, newAnime, outcome.reason, outcome.cause)
                    setError(
                        MigrationDialogError(
                            entryTitle = oldAnime.title,
                            reason = outcome.reason,
                            detail = outcome.cause?.message ?: outcome.cause?.javaClass?.simpleName,
                            replace = replace,
                        ),
                    )
                    false
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            // FOX --> a failure outside the use case (for example a tracker error) is shown too
            logMigrationFailure(oldAnime, newAnime, null, e)
            setError(
                MigrationDialogError(
                    entryTitle = oldAnime.title,
                    reason = null,
                    detail = e.message ?: e.javaClass.simpleName,
                    replace = replace,
                ),
            )
            false
        } finally {
            mutableState.update { it.copy(isMigrating = false) }
        }
    }

    fun clearError() = mutableState.update { it.copy(error = null) }

    private fun setError(error: MigrationDialogError) = mutableState.update { it.copy(error = error) }

    private fun logMigrationFailure(
        oldAnime: Anime,
        newAnime: Anime,
        reason: MigrationOutcome.FailureReason?,
        cause: Throwable?,
    ) {
        logcat(LogPriority.ERROR, cause) {
            "Migration failed (${reason ?: "UNEXPECTED"}): '${oldAnime.title}' [source ${oldAnime.source}]" +
                " -> '${newAnime.title}' [source ${newAnime.source}]"
        }
    }

    @Immutable
    data class State(
        val isMigrating: Boolean = false,
        // FOX --> last migration failure, shown in the dialog
        val error: MigrationDialogError? = null,
        // FOX <--
    )
}

// FOX --> failure shown in the migrate dialog
internal data class MigrationDialogError(
    val entryTitle: String,
    val reason: MigrationOutcome.FailureReason?,
    val detail: String?,
    val replace: Boolean,
)

@Composable
private fun migrationFailureMessage(error: MigrationDialogError): String {
    val detail = error.detail.orEmpty()
    return when (error.reason) {
        MigrationOutcome.FailureReason.SOURCE_NOT_INSTALLED -> stringResource(
            MR.strings.migration_failed_source_missing,
        )

        MigrationOutcome.FailureReason.SOURCE_FETCH_FAILED -> stringResource(MR.strings.migration_failed_source, detail)

        MigrationOutcome.FailureReason.WRITE_FAILED -> stringResource(MR.strings.migration_failed_write, detail)

        null -> stringResource(MR.strings.migration_failed_unknown, detail)
    }
}
// FOX <--
