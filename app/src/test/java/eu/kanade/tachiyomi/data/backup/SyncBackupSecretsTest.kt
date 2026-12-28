package eu.kanade.tachiyomi.data.backup

import android.content.Context
import eu.kanade.tachiyomi.data.backup.create.creators.PreferenceBackupCreator
import eu.kanade.tachiyomi.data.backup.models.BackupPreference
import eu.kanade.tachiyomi.data.backup.models.StringPreferenceValue
import eu.kanade.tachiyomi.data.backup.models.withPrivateKeys
import eu.kanade.tachiyomi.data.backup.restore.restorers.PreferenceRestorer
import eu.kanade.tachiyomi.data.testutil.FakePreferenceStore
import io.kotest.matchers.shouldBe
import io.mockk.mockk
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Test
import tachiyomi.core.common.preference.Preference

class SyncBackupSecretsTest {

    private val webDavPasswordKey = "connection_webdav_password"
    private val syncClientApiKey = "connection_sync_client_api_key"
    private val privateWebDavPasswordKey = Preference.privateKey(webDavPasswordKey)
    private val privateSyncClientApiKey = Preference.privateKey(syncClientApiKey)
    private val legacyDiscordAccountsKey = "discord_accounts"
    private val privateDiscordAccountsKey = Preference.privateKey(legacyDiscordAccountsKey)

    @Test
    fun `withPrivateKeys moves plain secrets to the private keys and drops obsolete ones`() {
        val result = listOf(
            BackupPreference(webDavPasswordKey, StringPreferenceValue("dav")),
            BackupPreference(syncClientApiKey, StringPreferenceValue("key")),
            BackupPreference("webdav_password", StringPreferenceValue("old-dav")),
            BackupPreference("sync_client_api_key", StringPreferenceValue("old-key")),
            BackupPreference(legacyDiscordAccountsKey, StringPreferenceValue("[]")),
            BackupPreference("theme", StringPreferenceValue("dark")),
        ).withPrivateKeys()

        result.associate { it.key to it.value } shouldBe mapOf(
            privateWebDavPasswordKey to StringPreferenceValue("dav"),
            privateSyncClientApiKey to StringPreferenceValue("key"),
            privateDiscordAccountsKey to StringPreferenceValue("[]"),
            "theme" to StringPreferenceValue("dark"),
        )
    }

    @Test
    fun `withPrivateKeys keeps a filled private value instead of the plain one`() {
        val result = listOf(
            BackupPreference(webDavPasswordKey, StringPreferenceValue("old")),
            BackupPreference(privateWebDavPasswordKey, StringPreferenceValue("new")),
        ).withPrivateKeys()

        result shouldBe listOf(BackupPreference(privateWebDavPasswordKey, StringPreferenceValue("new")))
    }

    @Test
    fun `withPrivateKeys replaces an empty private value with the plain one`() {
        val result = listOf(
            BackupPreference(privateWebDavPasswordKey, StringPreferenceValue("")),
            BackupPreference(webDavPasswordKey, StringPreferenceValue("old")),
        ).withPrivateKeys()

        result shouldBe listOf(BackupPreference(privateWebDavPasswordKey, StringPreferenceValue("old")))
    }

    @Test
    fun `withPrivateKeys without keepLegacy drops the plain and obsolete secrets`() {
        val result = listOf(
            BackupPreference(webDavPasswordKey, StringPreferenceValue("dav")),
            BackupPreference("webdav_password", StringPreferenceValue("old-dav")),
            BackupPreference(privateSyncClientApiKey, StringPreferenceValue("key")),
            BackupPreference("theme", StringPreferenceValue("dark")),
        ).withPrivateKeys(keepLegacy = false)

        result.associate { it.key to it.value } shouldBe mapOf(
            privateSyncClientApiKey to StringPreferenceValue("key"),
            "theme" to StringPreferenceValue("dark"),
        )
    }

    @Test
    fun `app backup keeps legacy secrets out of backups without private settings`() {
        val store = FakePreferenceStore()
        store.getString(webDavPasswordKey, "").set("dav-pass")
        store.getString(syncClientApiKey, "").set("yomi-key")
        store.getString("webdav_password", "").set("obsolete-dav")
        store.getString("sync_client_api_key", "").set("obsolete-yomi")
        store.getString(legacyDiscordAccountsKey, "").set("[]")
        store.getString("theme", "").set("dark")
        store.getString(Preference.appStateKey("last_sync_timestamp"), "").set("1")
        val creator = PreferenceBackupCreator(mockk(), mockk(), store)

        val publicKeys = creator.createApp(includePrivatePreferences = false).map { it.key }

        publicKeys shouldBe listOf("theme")
    }

    @Test
    fun `app backup with private settings moves secrets to private keys and drops obsolete ones`() {
        val store = FakePreferenceStore()
        store.getString(webDavPasswordKey, "").set("dav-pass")
        store.getString(syncClientApiKey, "").set("yomi-key")
        store.getString("webdav_password", "").set("obsolete-dav")
        store.getString("sync_client_api_key", "").set("obsolete-yomi")
        store.getString(legacyDiscordAccountsKey, "").set("[]")
        store.getString("theme", "").set("dark")
        val creator = PreferenceBackupCreator(mockk(), mockk(), store)

        val privatePreferences = creator.createApp(includePrivatePreferences = true)
            .associate { it.key to it.value }

        privatePreferences shouldBe mapOf(
            privateWebDavPasswordKey to StringPreferenceValue("dav-pass"),
            privateSyncClientApiKey to StringPreferenceValue("yomi-key"),
            privateDiscordAccountsKey to StringPreferenceValue("[]"),
            "theme" to StringPreferenceValue("dark"),
        )
    }

    @Test
    fun `clearing secrets removes the webdav password when the backup changes the url`() {
        val store = FakePreferenceStore()
        store.getString(privateWebDavPasswordKey, "").set("old-pass")
        store.getString("connection_webdav_url", "").set("https://old.example/dav")
        store.getString(privateSyncClientApiKey, "").set("old-key")
        store.getString("connection_sync_client_host", "").set("https://old-sync.example")
        val restorer = restorer(store)

        restorer.clearSecretsOfReplacedServers(
            listOf(
                BackupPreference("connection_webdav_url", StringPreferenceValue("https://new.example/dav")),
            ),
        )

        store.getString(privateWebDavPasswordKey, "").isSet() shouldBe false
        store.getString(privateSyncClientApiKey, "").get() shouldBe "old-key"
    }

    @Test
    fun `clearing secrets keeps the webdav password when the url stays the same`() {
        val store = FakePreferenceStore()
        store.getString(privateWebDavPasswordKey, "").set("old-pass")
        store.getString("connection_webdav_url", "").set("https://old.example/dav")
        val restorer = restorer(store)

        restorer.clearSecretsOfReplacedServers(
            listOf(
                BackupPreference("connection_webdav_url", StringPreferenceValue("https://old.example/dav")),
            ),
        )

        store.getString(privateWebDavPasswordKey, "").get() shouldBe "old-pass"
    }

    @Test
    fun `clearing secrets removes the webdav password when the backup changes the username`() {
        val store = FakePreferenceStore()
        store.getString(privateWebDavPasswordKey, "").set("old-pass")
        store.getString("connection_webdav_username", "").set("old-user")
        val restorer = restorer(store)

        restorer.clearSecretsOfReplacedServers(
            listOf(
                BackupPreference("connection_webdav_username", StringPreferenceValue("new-user")),
            ),
        )

        store.getString(privateWebDavPasswordKey, "").isSet() shouldBe false
    }

    @Test
    fun `clearing secrets removes the api key when the backup changes the sync host`() {
        val store = FakePreferenceStore()
        store.getString(privateWebDavPasswordKey, "").set("old-pass")
        store.getString("connection_webdav_url", "").set("https://old.example/dav")
        store.getString(privateSyncClientApiKey, "").set("old-key")
        store.getString("connection_sync_client_host", "").set("https://old-sync.example")
        val restorer = restorer(store)

        restorer.clearSecretsOfReplacedServers(
            listOf(
                BackupPreference(
                    "connection_sync_client_host",
                    StringPreferenceValue("https://new-sync.example"),
                ),
            ),
        )

        store.getString(privateSyncClientApiKey, "").isSet() shouldBe false
        store.getString(privateWebDavPasswordKey, "").get() shouldBe "old-pass"
    }

    @Test
    fun `clearing secrets does not delete an old secret when the backup brings a new one`() {
        val store = FakePreferenceStore()
        store.getString(privateWebDavPasswordKey, "").set("old-pass")
        store.getString("connection_webdav_url", "").set("https://old.example/dav")
        val restorer = restorer(store)

        restorer.clearSecretsOfReplacedServers(
            listOf(
                BackupPreference("connection_webdav_url", StringPreferenceValue("https://new.example/dav")),
                BackupPreference(privateWebDavPasswordKey, StringPreferenceValue("new-pass")),
            ),
        )

        store.getString(privateWebDavPasswordKey, "").get() shouldBe "old-pass"
    }

    @Test
    fun `restore keeps the old webdav password when the backup is from the same server`(): Unit = runBlocking {
        val store = FakePreferenceStore()
        store.getString(privateWebDavPasswordKey, "").set("old-pass")
        store.getString("connection_webdav_url", "").set("https://same.example/dav")
        store.getString("connection_webdav_username", "").set("user")
        store.getString("theme", "").set("light")
        val restorer = restorer(store)

        restorer.restoreAppPreferences(
            listOf(
                BackupPreference("connection_webdav_url", StringPreferenceValue("https://same.example/dav")),
                BackupPreference("connection_webdav_username", StringPreferenceValue("user")),
                BackupPreference("theme", StringPreferenceValue("dark")),
            ),
            backupCategories = null,
        )

        store.getString(privateWebDavPasswordKey, "").get() shouldBe "old-pass"
        store.getString("connection_webdav_url", "").get() shouldBe "https://same.example/dav"
        store.getString("theme", "").get() shouldBe "dark"
    }

    @Test
    fun `restore clears the old webdav password when the backup changes the server`(): Unit = runBlocking {
        val store = FakePreferenceStore()
        store.getString(privateWebDavPasswordKey, "").set("old-pass")
        store.getString("connection_webdav_url", "").set("https://old.example/dav")
        val restorer = restorer(store)

        restorer.restoreAppPreferences(
            listOf(
                BackupPreference("connection_webdav_url", StringPreferenceValue("https://new.example/dav")),
            ),
            backupCategories = null,
        )

        store.getString(privateWebDavPasswordKey, "").isSet() shouldBe false
        store.getString("connection_webdav_url", "").get() shouldBe "https://new.example/dav"
    }

    @Test
    fun `restore of the same server stores a password from a legacy backup`(): Unit = runBlocking {
        val store = FakePreferenceStore()
        store.getString(privateWebDavPasswordKey, "").set("old-pass")
        store.getString("connection_webdav_url", "").set("https://same.example/dav")
        val restorer = restorer(store)

        restorer.restoreAppPreferences(
            listOf(
                BackupPreference("connection_webdav_url", StringPreferenceValue("https://same.example/dav")),
                BackupPreference(webDavPasswordKey, StringPreferenceValue("backup-pass")),
            ),
            backupCategories = null,
        )

        store.getString(privateWebDavPasswordKey, "").get() shouldBe "backup-pass"
    }

    private fun restorer(store: FakePreferenceStore) = PreferenceRestorer(
        context = mockk<Context>(relaxed = true),
        getMangaCategories = mockk(),
        getAnimeCategories = mockk(),
        preferenceStore = store,
    )
}
