package eu.kanade.presentation.more.settings.screen

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MultiChoiceSegmentedButtonRow
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.core.net.toUri
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.hippo.unifile.UniFile
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.data.CreateBackupScreen
import eu.kanade.presentation.more.settings.screen.data.RestoreBackupScreen
import eu.kanade.presentation.more.settings.screen.data.StorageInfo
import eu.kanade.presentation.more.settings.screen.data.SyncSettingsSelector
import eu.kanade.presentation.more.settings.screen.data.SyncTriggerOptionsScreen
import eu.kanade.presentation.more.settings.widget.BasePreferenceWidget
import eu.kanade.presentation.more.settings.widget.PrefsHorizontalPadding
import eu.kanade.presentation.util.openUriCatching
import eu.kanade.presentation.util.relativeTimeSpanString
import eu.kanade.tachiyomi.data.backup.create.BackupCreateJob
import eu.kanade.tachiyomi.data.backup.restore.BackupRestoreJob
import eu.kanade.tachiyomi.data.cache.ChapterCache
import eu.kanade.tachiyomi.data.export.ExportEntry
import eu.kanade.tachiyomi.data.export.ExportEntry.Companion.toExportEntry
import eu.kanade.tachiyomi.data.export.LibraryExporter
import eu.kanade.tachiyomi.data.export.LibraryExporter.ExportOptions
import eu.kanade.tachiyomi.ui.storage.StorageTab
import eu.kanade.tachiyomi.util.system.DeviceUtil
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.collections.immutable.toPersistentList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import logcat.LogPriority
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.core.common.storage.displayablePath
import tachiyomi.core.common.util.lang.launchNonCancellable
import tachiyomi.core.common.util.lang.withUIContext
import tachiyomi.core.common.util.system.logcat
import tachiyomi.domain.backup.service.BackupPreferences
import tachiyomi.domain.entries.anime.interactor.GetAnimeFavorites
import tachiyomi.domain.entries.manga.interactor.GetMangaFavorites
import tachiyomi.domain.library.service.LibraryPreferences
import tachiyomi.domain.storage.service.StoragePreferences
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_cancel
import tachiyomi.i18n.action_save
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.i18n.aniyomi.label_storage
import tachiyomi.i18n.aniyomi.pref_auto_clear_chapter_cache
import tachiyomi.i18n.aniyomi.pref_clear_chapter_cache
import tachiyomi.i18n.aniyomi.type
import tachiyomi.i18n.artist
import tachiyomi.i18n.author
import tachiyomi.i18n.backup_info
import tachiyomi.i18n.cache_delete_error
import tachiyomi.i18n.cache_deleted
import tachiyomi.i18n.export
import tachiyomi.i18n.file_null_uri_error
import tachiyomi.i18n.file_picker_error
import tachiyomi.i18n.file_picker_uri_permission_unsupported
import tachiyomi.i18n.file_select_backup
import tachiyomi.i18n.fox.FXMR
import tachiyomi.i18n.fox.pref_show_restoring_progress_banner
import tachiyomi.i18n.fox.pref_show_syncing_progress_banner
import tachiyomi.i18n.fox.pref_sync_choose
import tachiyomi.i18n.fox.pref_sync_interval
import tachiyomi.i18n.fox.pref_sync_none
import tachiyomi.i18n.fox.pref_sync_now
import tachiyomi.i18n.fox.pref_sync_options
import tachiyomi.i18n.fox.pref_sync_service
import tachiyomi.i18n.fox.pref_sync_syncyomi
import tachiyomi.i18n.fox.pref_sync_webdav
import tachiyomi.i18n.fox.sync_api_key
import tachiyomi.i18n.fox.sync_host
import tachiyomi.i18n.fox.webdav_folder
import tachiyomi.i18n.fox.webdav_password
import tachiyomi.i18n.fox.webdav_url
import tachiyomi.i18n.fox.webdav_username
import tachiyomi.i18n.invalid_location
import tachiyomi.i18n.label_backup
import tachiyomi.i18n.label_data_storage
import tachiyomi.i18n.last_auto_backup_info
import tachiyomi.i18n.library_exported
import tachiyomi.i18n.library_list
import tachiyomi.i18n.migration_dialog_what_to_include
import tachiyomi.i18n.no_location_set
import tachiyomi.i18n.off
import tachiyomi.i18n.pref_backup_interval
import tachiyomi.i18n.pref_create_backup
import tachiyomi.i18n.pref_restore_backup
import tachiyomi.i18n.pref_storage_location
import tachiyomi.i18n.pref_storage_location_info
import tachiyomi.i18n.pref_storage_usage
import tachiyomi.i18n.restore_in_progress
import tachiyomi.i18n.restore_miui_warning
import tachiyomi.i18n.title
import tachiyomi.i18n.tracking_guide
import tachiyomi.i18n.update_12hour
import tachiyomi.i18n.update_24hour
import tachiyomi.i18n.update_48hour
import tachiyomi.i18n.update_6hour
import tachiyomi.i18n.update_weekly
import tachiyomi.i18n.used_cache
import tachiyomi.presentation.core.components.material.TextButton
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

object SettingsDataScreen : SearchableSettings {

    val restorePreferenceKeyString = MR.strings.label_backup
    const val HELP_URL = "https://aniyomi.org/docs/faq/storage"

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.label_data_storage

    @Composable
    override fun RowScope.AppBarAction() {
        val context = LocalContext.current
        val uriHandler = LocalUriHandler.current
        IconButton(onClick = { uriHandler.openUriCatching(context, HELP_URL) }) {
            Icon(
                imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                contentDescription = stringResource(MR.strings.tracking_guide),
            )
        }
    }

    @Composable
    override fun getPreferences(): List<Preference> {
        val backupPreferences = Injekt.get<BackupPreferences>()
        val storagePreferences = Injekt.get<StoragePreferences>()

        return persistentListOf(
            getStorageLocationPref(storagePreferences = storagePreferences),
            Preference.PreferenceItem.InfoPreference(stringResource(MR.strings.pref_storage_location_info)),

            // FOX -->
            getSyncGroup(),
            // FOX <--
            getBackupAndRestoreGroup(backupPreferences = backupPreferences),
            getDataGroup(),
            getExportGroup(),
        )
    }

    @Composable
    fun storageLocationPicker(
        storageDirPref: tachiyomi.core.common.preference.Preference<String>,
    ): ManagedActivityResultLauncher<Uri?, Uri?> {
        val context = LocalContext.current

        return rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocumentTree(),
        ) { uri ->
            if (uri != null) {
                // FOX --> save the picked folder first. A failure after this point must not lose it,
                // which used to leave the welcome screen on "No storage location set".
                val file = runCatching { UniFile.fromUri(context, uri) }.getOrNull()
                if (file == null) {
                    logcat(LogPriority.ERROR) { "Unreadable storage location: $uri" }
                }
                storageDirPref.set((file?.uri ?: uri).toString())
                // FOX <--

                val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or
                    Intent.FLAG_GRANT_WRITE_URI_PERMISSION

                // For some reason InkBook devices do not implement the SAF properly. Persistable URI grants do not
                // work. However, simply retrieving the URI and using it works fine for these devices. Access is not
                // revoked after the app is closed or the device is restarted.
                // This also holds for some Samsung devices. Thus, we simply execute inside of a try-catch block and
                // ignore the exception if it is thrown.
                // FOX --> catch every exception here, so a bad grant cannot crash the app and undo the pick.
                try {
                    context.contentResolver.takePersistableUriPermission(uri, flags)
                } catch (e: Exception) {
                    logcat(LogPriority.ERROR, e)
                    context.toast(MR.strings.file_picker_uri_permission_unsupported)
                }
                // FOX <--
            }
        }
    }

    @Composable
    fun storageLocationText(
        storageDirPref: tachiyomi.core.common.preference.Preference<String>,
    ): String {
        // FOX --> read the pref here so a new folder recomposes this text.
        val storageDir by storageDirPref.collectAsState()
        // FOX <--
        return storageLocationTextNow(LocalContext.current, storageDir, storageDirPref.isSet())
    }

    // FOX --> plain function, so a caller can build the text from its own state.
    fun storageLocationTextNow(
        context: Context,
        storageDirPref: tachiyomi.core.common.preference.Preference<String>,
    ): String {
        return storageLocationTextNow(context, storageDirPref.get(), storageDirPref.isSet())
    }

    fun storageLocationTextNow(context: Context, storageDir: String, isSet: Boolean): String {
        if (!isSet) {
            return context.stringResource(MR.strings.no_location_set)
        }
        // show the picked folder even when UniFile cannot read it, so a real folder never looks unset.
        val file = runCatching { UniFile.fromUri(context, storageDir.toUri()) }.getOrNull()
        return file?.displayablePath
            ?: storageDir.substringAfter("/tree/", missingDelimiterValue = storageDir)
                .replace("%3A", ":")
                .replace("%2F", "/")
    }
    // FOX <--

    @Composable
    private fun getStorageLocationPref(
        storagePreferences: StoragePreferences,
    ): Preference.PreferenceItem.TextPreference {
        val context = LocalContext.current
        val pickStorageLocation = storageLocationPicker(storagePreferences.baseStorageDirectory())

        return Preference.PreferenceItem.TextPreference(
            title = stringResource(MR.strings.pref_storage_location),
            subtitle = storageLocationText(storagePreferences.baseStorageDirectory()),
            onClick = {
                try {
                    pickStorageLocation.launch(null)
                } catch (e: ActivityNotFoundException) {
                    context.toast(MR.strings.file_picker_error)
                }
            },
        )
    }

    // FOX -->
    @Composable
    private fun getSyncGroup(): Preference.PreferenceGroup {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()
        val syncPreferences = remember { Injekt.get<eu.kanade.domain.sync.SyncPreferences>() }
        val syncService by syncPreferences.syncService().collectAsState()

        val serviceFields = when (syncService) {
            1 -> persistentListOf<Preference.PreferenceItem<out Any>>(
                Preference.PreferenceItem.EditTextPreference(
                    preference = syncPreferences.clientHost(),
                    title = stringResource(FXMR.strings.sync_host),
                ),
                Preference.PreferenceItem.EditTextPreference(
                    preference = syncPreferences.clientAPIKey(),
                    title = stringResource(FXMR.strings.sync_api_key),
                ),
            )

            3 -> persistentListOf<Preference.PreferenceItem<out Any>>(
                Preference.PreferenceItem.EditTextPreference(
                    preference = syncPreferences.webDavUrl(),
                    title = stringResource(FXMR.strings.webdav_url),
                ),
                Preference.PreferenceItem.EditTextPreference(
                    preference = syncPreferences.webDavUsername(),
                    title = stringResource(FXMR.strings.webdav_username),
                ),
                Preference.PreferenceItem.EditTextPreference(
                    preference = syncPreferences.webDavPassword(),
                    title = stringResource(FXMR.strings.webdav_password),
                ),
                Preference.PreferenceItem.EditTextPreference(
                    preference = syncPreferences.webDavFolder(),
                    title = stringResource(FXMR.strings.webdav_folder),
                ),
            )

            else -> persistentListOf<Preference.PreferenceItem<out Any>>()
        }

        return Preference.PreferenceGroup(
            title = stringResource(FXMR.strings.pref_sync_service),
            preferenceItems = (
                persistentListOf<Preference.PreferenceItem<out Any>>(
                    Preference.PreferenceItem.ListPreference(
                        preference = syncPreferences.syncService(),
                        entries = persistentMapOf(
                            0 to stringResource(FXMR.strings.pref_sync_none),
                            1 to stringResource(FXMR.strings.pref_sync_syncyomi),
                            3 to stringResource(FXMR.strings.pref_sync_webdav),
                        ),
                        title = stringResource(FXMR.strings.pref_sync_service),
                        onValueChanged = {
                            eu.kanade.tachiyomi.data.sync.SyncDataJob.setupTask(context)
                            true
                        },
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = syncPreferences.syncInterval(),
                        entries = persistentMapOf(
                            0 to stringResource(MR.strings.off),
                            360 to stringResource(MR.strings.update_6hour),
                            720 to stringResource(MR.strings.update_12hour),
                            1440 to stringResource(MR.strings.update_24hour),
                            2880 to stringResource(MR.strings.update_48hour),
                            10080 to stringResource(MR.strings.update_weekly),
                        ),
                        title = stringResource(FXMR.strings.pref_sync_interval),
                        onValueChanged = {
                            eu.kanade.tachiyomi.data.sync.SyncDataJob.setupTask(context, it)
                            true
                        },
                    ),
                ) + serviceFields + persistentListOf(
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(FXMR.strings.pref_sync_choose),
                        onClick = { navigator.push(SyncSettingsSelector()) },
                    ),
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(FXMR.strings.pref_sync_options),
                        onClick = { navigator.push(SyncTriggerOptionsScreen()) },
                    ),
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(FXMR.strings.pref_sync_now),
                        enabled = syncService != 0,
                        onClick = {
                            // FOX --> the WorkManager lookup in startNow blocks, so keep it off the main thread
                            scope.launch {
                                withContext(Dispatchers.IO) {
                                    eu.kanade.tachiyomi.data.sync.SyncDataJob.startNow(context, manual = true)
                                }
                            }
                            // FOX <--
                        },
                    ),
                    // progress banner toggle (item 10)
                    Preference.PreferenceItem.SwitchPreference(
                        preference = syncPreferences.showSyncingProgressBanner(),
                        title = stringResource(FXMR.strings.pref_show_syncing_progress_banner),
                    ),
                )
                ).toPersistentList(),
        )
    }
    // FOX <--

    @Composable
    private fun getBackupAndRestoreGroup(backupPreferences: BackupPreferences): Preference.PreferenceGroup {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()

        val lastAutoBackup by backupPreferences.lastAutoBackupTimestamp().collectAsState()

        val chooseBackup = rememberLauncherForActivityResult(
            object : ActivityResultContracts.GetContent() {
                override fun createIntent(context: Context, input: String): Intent {
                    val intent = super.createIntent(context, input)
                    return Intent.createChooser(intent, context.stringResource(MR.strings.file_select_backup))
                }
            },
        ) {
            if (it == null) {
                context.toast(MR.strings.file_null_uri_error)
                return@rememberLauncherForActivityResult
            }

            navigator.push(RestoreBackupScreen(it.toString()))
        }

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.label_backup),
            preferenceItems = persistentListOf(
                // Manual actions
                Preference.PreferenceItem.CustomPreference(
                    title = stringResource(restorePreferenceKeyString),
                ) {
                    BasePreferenceWidget(
                        subcomponent = {
                            MultiChoiceSegmentedButtonRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(intrinsicSize = IntrinsicSize.Min)
                                    .padding(horizontal = PrefsHorizontalPadding),
                            ) {
                                SegmentedButton(
                                    modifier = Modifier.fillMaxHeight(),
                                    checked = false,
                                    onCheckedChange = { navigator.push(CreateBackupScreen()) },
                                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                                ) {
                                    Text(stringResource(MR.strings.pref_create_backup))
                                }
                                SegmentedButton(
                                    modifier = Modifier.fillMaxHeight(),
                                    checked = false,
                                    onCheckedChange = {
                                        // FOX --> isRunning blocks on WorkManager, so read it off the main thread
                                        scope.launch {
                                            val running = withContext(Dispatchers.IO) {
                                                BackupRestoreJob.isRunning(context)
                                            }
                                            if (!running) {
                                                if (DeviceUtil.isMiui && DeviceUtil.isMiuiOptimizationDisabled()) {
                                                    context.toast(MR.strings.restore_miui_warning)
                                                }

                                                // no need to catch because it's wrapped with a chooser
                                                chooseBackup.launch("*/*")
                                            } else {
                                                context.toast(MR.strings.restore_in_progress)
                                            }
                                        }
                                        // FOX <--
                                    },
                                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                                ) {
                                    Text(stringResource(MR.strings.pref_restore_backup))
                                }
                            }
                        },
                    )
                },

                // Automatic backups
                Preference.PreferenceItem.ListPreference(
                    preference = backupPreferences.backupInterval(),
                    entries = persistentMapOf(
                        0 to stringResource(MR.strings.off),
                        6 to stringResource(MR.strings.update_6hour),
                        12 to stringResource(MR.strings.update_12hour),
                        24 to stringResource(MR.strings.update_24hour),
                        48 to stringResource(MR.strings.update_48hour),
                        168 to stringResource(MR.strings.update_weekly),
                    ),
                    title = stringResource(MR.strings.pref_backup_interval),
                    onValueChanged = {
                        BackupCreateJob.setupTask(context, it)
                        true
                    },
                ),
                Preference.PreferenceItem.InfoPreference(
                    stringResource(MR.strings.backup_info) +
                        "\n\n" +
                        stringResource(MR.strings.last_auto_backup_info, relativeTimeSpanString(lastAutoBackup)),
                ),
                // FOX --> progress banner toggle (item 10)
                Preference.PreferenceItem.SwitchPreference(
                    preference = backupPreferences.showRestoringProgressBanner(),
                    title = stringResource(FXMR.strings.pref_show_restoring_progress_banner),
                ),
                // FOX <--
            ),
        )
    }

    @Composable
    private fun getDataGroup(): Preference.PreferenceGroup {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow
        val scope = rememberCoroutineScope()
        val libraryPreferences = remember { Injekt.get<LibraryPreferences>() }

        val chapterCache = remember { Injekt.get<ChapterCache>() }
        var cacheReadableSizeSema by remember { mutableIntStateOf(0) }
        val cacheReadableSize = remember(cacheReadableSizeSema) { chapterCache.readableSize }

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_storage_usage),
            preferenceItems = persistentListOf(
                Preference.PreferenceItem.CustomPreference(
                    title = stringResource(MR.strings.pref_storage_usage),
                ) {
                    BasePreferenceWidget(
                        subcomponent = {
                            StorageInfo(
                                modifier = Modifier.padding(horizontal = PrefsHorizontalPadding),
                                // FOX --> recompute the free space after the cache is cleared
                                refreshKey = cacheReadableSizeSema,
                                // FOX <--
                            )
                        },
                    )
                },

                Preference.PreferenceItem.TextPreference(
                    title = stringResource(AYMR.strings.label_storage),
                    icon = Icons.Outlined.Storage,
                    onClick = {
                        navigator.push(StorageTab)
                    },
                ),

                Preference.PreferenceItem.TextPreference(
                    title = stringResource(AYMR.strings.pref_clear_chapter_cache),
                    subtitle = stringResource(MR.strings.used_cache, cacheReadableSize),
                    onClick = {
                        scope.launchNonCancellable {
                            try {
                                val deletedFiles = chapterCache.clear()
                                withUIContext {
                                    context.toast(context.stringResource(MR.strings.cache_deleted, deletedFiles))
                                    cacheReadableSizeSema++
                                }
                            } catch (e: Throwable) {
                                logcat(LogPriority.ERROR, e)
                                withUIContext { context.toast(MR.strings.cache_delete_error) }
                            }
                        }
                    },
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = libraryPreferences.autoClearItemCache(),
                    title = stringResource(AYMR.strings.pref_auto_clear_chapter_cache),
                ),
            ),
        )
    }

    @Composable
    private fun getExportGroup(): Preference.PreferenceGroup {
        var showDialog by remember { mutableStateOf(false) }
        var exportOptions by remember {
            mutableStateOf(
                ExportOptions(
                    includeTitle = true,
                    includeType = true,
                    includeAuthor = true,
                    includeArtist = true,
                ),
            )
        }

        val context = LocalContext.current
        val scope = rememberCoroutineScope()

        val getAnimeFavorites = remember { Injekt.get<GetAnimeFavorites>() }
        val getMangaFavorites = remember { Injekt.get<GetMangaFavorites>() }

        var favorites by remember { mutableStateOf<List<ExportEntry>>(emptyList()) }
        LaunchedEffect(Unit) {
            favorites = getAnimeFavorites.await().map { it.toExportEntry() } +
                getMangaFavorites.await().map { it.toExportEntry() }
        }

        val saveFileLauncher = rememberLauncherForActivityResult(
            // FOX --> let an earlier CSV export be picked for replace (Komikku and Anikku, 27 Dec 2026)
            contract = CreateCsvDocument,
            // FOX <--
        ) { uri ->
            uri?.let {
                scope.launch {
                    LibraryExporter.exportToCsv(
                        context = context,
                        uri = it,
                        favorites = favorites,
                        options = exportOptions,
                        onExportComplete = {
                            scope.launch(Dispatchers.Main) {
                                context.toast(MR.strings.library_exported)
                            }
                        },
                    )
                }
            }
        }

        if (showDialog) {
            ColumnSelectionDialog(
                options = exportOptions,
                onConfirm = { options ->
                    exportOptions = options
                    saveFileLauncher.launch("aniyomi_library.csv")
                },
                onDismissRequest = { showDialog = false },
            )
        }

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.export),
            preferenceItems = persistentListOf(
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(MR.strings.library_list),
                    onClick = { showDialog = true },
                ),
            ),
        )
    }

    // FOX --> the file picker only lets a file be replaced when its type is one that was asked for,
    // and Android gives a .csv file the older "text/comma-separated-values" (Komikku and Anikku, 27 Dec 2026)
    private object CreateCsvDocument : ActivityResultContracts.CreateDocument("text/csv") {
        override fun createIntent(context: Context, input: String): Intent =
            super.createIntent(context, input)
                .putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("text/csv", "text/comma-separated-values"))
    }
    // FOX <--

    @Composable
    private fun ColumnSelectionDialog(
        options: ExportOptions,
        onConfirm: (ExportOptions) -> Unit,
        onDismissRequest: () -> Unit,
    ) {
        var titleSelected by remember { mutableStateOf(options.includeTitle) }
        var typeSelected by remember { mutableStateOf(options.includeType) }
        var authorSelected by remember { mutableStateOf(options.includeAuthor) }
        var artistSelected by remember { mutableStateOf(options.includeArtist) }

        AlertDialog(
            onDismissRequest = onDismissRequest,
            title = {
                Text(text = stringResource(MR.strings.migration_dialog_what_to_include))
            },
            text = {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = titleSelected,
                            onCheckedChange = { checked ->
                                titleSelected = checked
                                if (!checked) {
                                    authorSelected = false
                                    artistSelected = false
                                    typeSelected = false
                                }
                            },
                        )
                        Text(text = stringResource(MR.strings.title))
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = typeSelected,
                            onCheckedChange = { typeSelected = it },
                            enabled = titleSelected,
                        )
                        Text(text = stringResource(AYMR.strings.type))
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = authorSelected,
                            onCheckedChange = { authorSelected = it },
                            enabled = titleSelected,
                        )
                        Text(text = stringResource(MR.strings.author))
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = artistSelected,
                            onCheckedChange = { artistSelected = it },
                            enabled = titleSelected,
                        )
                        Text(text = stringResource(MR.strings.artist))
                    }
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onConfirm(
                            ExportOptions(
                                includeTitle = titleSelected,
                                includeType = typeSelected,
                                includeAuthor = authorSelected,
                                includeArtist = artistSelected,
                            ),
                        )
                        onDismissRequest()
                    },
                ) {
                    Text(text = stringResource(MR.strings.action_save))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismissRequest) {
                    Text(text = stringResource(MR.strings.action_cancel))
                }
            },
        )
    }
}
