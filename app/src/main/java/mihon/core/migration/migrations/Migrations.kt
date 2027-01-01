package mihon.core.migration.migrations

import mihon.core.migration.Migration

val migrations: List<Migration>
    get() = listOf(
        SetupBackupCreateMigration(),
        SetupAnimeLibraryUpdateMigration(),
        SetupMangaLibraryUpdateMigration(),
        InternalChapterCacheDirMigration(),
        CoverToExternalFileMigration(),
        DeleteExternalChapterCacheDirMigration(),
        ResetSortPreferenceRemovedMigration(),
        MigrateToTriStateMigration(),
        ForceMALLogOutMigration(),
        DOHMigration(),
        ResetRotationMigration(),
        MigrateRotationViewerValuesMigration(),
        RemoveOneTwoHourUpdateMigration(),
        SetupBackgroundTasksMigration(),
        MigrateSortingModeMigration(),
        AddAllLangMigration(),
        RemoveQuickUpdateMigration(),
        CombineUpdateRestrictionMigration(),
        MigrateSecureScreenMigration(),
        RemoveReaderTapMigration(),
        RenameEnumMigration(),
        MergeSortTypeDirectionMigration(),
        EnableAutoBackupMigration(),
        MoveChapterPreferencesMigration(),
        SplitPreferencesMigration(),
        PlayerPreferenceMigration(),
        MovePlayerPreferencesMigration(),
        UseWorkManagerMigration(),
        RemoveBackgroundJobsMigration(),
        MigrateTriStateMigration(),
        DontRunJobsMigration(),
        RelativeTimestampMigration(),
        NoAppStateMigration(),
        ExternalRepoMigration(),
        PrivatePreferenceMigration(),
        PermaTrustExtensionsMigration(),
        NavigationOptionsMigration(),
        LogOutMALMigration(),
        EnumsMigration(),
        TrustExtensionRepositoryMigration(),
        VideoPlayerPreferenceMigration(),
        VideoOrientationMigration(),
        CategoryPreferencesCleanupMigration(),
        PrefLangMigration(),
        // FOX --> keep Discord login tokens private
        DiscordAccountsPrivateKeyMigration(),
        // FOX --> add the default anime and manga extension repos on a fresh setup
        DefaultExtensionReposMigration(),
        // FOX --> recover legacy tracking updates only when the media type is unambiguous
        RecoverLegacyTrackingQueueMigration(),
        // FOX <--
    )
