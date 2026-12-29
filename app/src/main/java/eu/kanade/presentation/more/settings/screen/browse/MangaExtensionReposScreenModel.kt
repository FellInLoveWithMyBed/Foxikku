package eu.kanade.presentation.more.settings.screen.browse

import androidx.compose.runtime.Immutable
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import dev.icerock.moko.resources.StringResource
import eu.kanade.domain.source.service.SourcePreferences
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import logcat.LogPriority
import mihon.domain.extensionrepo.manga.interactor.CreateMangaExtensionRepo
import mihon.domain.extensionrepo.manga.interactor.DeleteMangaExtensionRepo
import mihon.domain.extensionrepo.manga.interactor.GetMangaExtensionRepo
import mihon.domain.extensionrepo.manga.interactor.ReplaceMangaExtensionRepo
import mihon.domain.extensionrepo.manga.interactor.UpdateMangaExtensionRepo
import mihon.domain.extensionrepo.model.ExtensionRepo
import tachiyomi.core.common.preference.getAndSet
import tachiyomi.core.common.util.lang.launchIO
import tachiyomi.core.common.util.system.logcat
import tachiyomi.i18n.MR
import tachiyomi.i18n.error_repo_add
import tachiyomi.i18n.error_repo_exists
import tachiyomi.i18n.error_repo_refresh
import tachiyomi.i18n.invalid_repo_name
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

class MangaExtensionReposScreenModel(
    private val getExtensionRepo: GetMangaExtensionRepo = Injekt.get(),
    private val createExtensionRepo: CreateMangaExtensionRepo = Injekt.get(),
    private val deleteExtensionRepo: DeleteMangaExtensionRepo = Injekt.get(),
    private val replaceExtensionRepo: ReplaceMangaExtensionRepo = Injekt.get(),
    private val updateExtensionRepo: UpdateMangaExtensionRepo = Injekt.get(),
    private val sourcePreferences: SourcePreferences = Injekt.get(),
) : StateScreenModel<RepoScreenState>(RepoScreenState.Loading) {

    private val _events: Channel<RepoEvent> = Channel(Int.MAX_VALUE)
    val events = _events.receiveAsFlow()

    init {
        screenModelScope.launchIO {
            // FOX --> watch the repos and the disabled set together, ported from Komikku
            combine(
                getExtensionRepo.subscribeAll(),
                sourcePreferences.disabledMangaExtensionRepos().changes(),
            ) { repos, disabled -> repos.toImmutableSet() to disabled }
                // FOX --> leave the loading state, so an error does not show a spinner forever
                .catch {
                    logcat(LogPriority.ERROR, it)
                    mutableState.update {
                        RepoScreenState.Success(repos = persistentSetOf(), disabledRepos = emptySet())
                    }
                }
                // FOX <--
                .collectLatest { (repos, disabled) ->
                    mutableState.update {
                        RepoScreenState.Success(
                            repos = repos,
                            disabledRepos = disabled,
                        )
                    }
                }
            // FOX <--
        }
    }

    /**
     * Creates and adds a new repo to the database.
     *
     * @param baseUrl The baseUrl of the repo to create.
     */
    fun createRepo(baseUrl: String) {
        screenModelScope.launchIO {
            when (val result = createExtensionRepo.await(baseUrl)) {
                CreateMangaExtensionRepo.Result.InvalidUrl -> _events.send(RepoEvent.InvalidUrl)

                CreateMangaExtensionRepo.Result.RepoAlreadyExists -> _events.send(RepoEvent.RepoAlreadyExists)

                is CreateMangaExtensionRepo.Result.DuplicateFingerprint -> {
                    showDialog(RepoDialog.Conflict(result.oldRepo, result.newRepo))
                }

                CreateMangaExtensionRepo.Result.Error -> _events.send(RepoEvent.AddFailed)

                CreateMangaExtensionRepo.Result.Success -> {}
            }
        }
    }

    /**
     * Inserts a repo to the database, replace a matching repo with the same signing key fingerprint if found.
     *
     * @param newRepo The repo to insert
     */
    fun replaceRepo(newRepo: ExtensionRepo) {
        screenModelScope.launchIO {
            replaceExtensionRepo.await(newRepo)
        }
    }

    /**
     * Refreshes information for each repository.
     */
    fun refreshRepos() {
        val status = state.value

        if (status is RepoScreenState.Success) {
            screenModelScope.launchIO {
                val failed = updateExtensionRepo.awaitAll()
                if (failed > 0) {
                    _events.send(RepoEvent.RefreshFailed)
                }
            }
        }
    }

    /**
     * Deletes the given repo from the database
     */
    fun deleteRepo(baseUrl: String) {
        screenModelScope.launchIO {
            deleteExtensionRepo.await(baseUrl)
        }
    }

    // FOX --> turn one repo on or off, ported from Komikku

    /**
     * A disabled repo stays in the list, but its extensions are hidden and get no updates.
     */
    fun setRepoEnabled(baseUrl: String, enabled: Boolean) {
        sourcePreferences.disabledMangaExtensionRepos().getAndSet { disabled ->
            if (enabled) disabled - baseUrl else disabled + baseUrl
        }
    }
    // FOX <--

    fun showDialog(dialog: RepoDialog) {
        mutableState.update {
            when (it) {
                RepoScreenState.Loading -> it
                is RepoScreenState.Success -> it.copy(dialog = dialog)
            }
        }
    }

    fun dismissDialog() {
        mutableState.update {
            when (it) {
                RepoScreenState.Loading -> it
                is RepoScreenState.Success -> it.copy(dialog = null)
            }
        }
    }
}

sealed class RepoEvent {
    sealed class LocalizedMessage(val stringRes: StringResource) : RepoEvent()
    data object InvalidUrl : LocalizedMessage(MR.strings.invalid_repo_name)
    data object RepoAlreadyExists : LocalizedMessage(MR.strings.error_repo_exists)
    data object AddFailed : LocalizedMessage(MR.strings.error_repo_add)
    data object RefreshFailed : LocalizedMessage(MR.strings.error_repo_refresh)
}

sealed class RepoDialog {
    data object Create : RepoDialog()
    data class Delete(val repo: String) : RepoDialog()
    data class Conflict(val oldRepo: ExtensionRepo, val newRepo: ExtensionRepo) : RepoDialog()
    data class Confirm(val url: String) : RepoDialog()
}

sealed class RepoScreenState {

    @Immutable
    data object Loading : RepoScreenState()

    @Immutable
    data class Success(
        val repos: ImmutableSet<ExtensionRepo>,
        // FOX --> base URL of each repo the user turned off
        val disabledRepos: Set<String> = emptySet(),
        // FOX <--
        val oldRepos: ImmutableSet<String>? = null,
        val dialog: RepoDialog? = null,
    ) : RepoScreenState() {

        val isEmpty: Boolean
            get() = repos.isEmpty()
    }
}
