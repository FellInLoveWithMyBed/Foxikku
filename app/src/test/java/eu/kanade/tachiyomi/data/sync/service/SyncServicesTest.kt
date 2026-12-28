package eu.kanade.tachiyomi.data.sync.service

import android.content.Context
import eu.kanade.domain.sync.SyncPreferences
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.BackupManga
import eu.kanade.tachiyomi.data.sync.SyncNotifier
import eu.kanade.tachiyomi.data.testutil.FakePreferenceStore
import eu.kanade.tachiyomi.data.testutil.LocalHttpServer
import io.kotest.matchers.shouldBe
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.protobuf.ProtoBuf
import org.junit.jupiter.api.Test

class SyncServicesTest {

    private val json = Json {
        encodeDefaults = true
        ignoreUnknownKeys = true
    }
    private val context = mockk<Context>(relaxed = true)
    private val notifier = mockk<SyncNotifier>(relaxed = true)

    @Test
    fun `sync yomi uploads a new backup and keeps the returned etag`() = withServer({ request ->
        when (request.method) {
            "GET" -> LocalHttpServer.Response(404)
            "PUT" -> LocalHttpServer.Response(200, headers = mapOf("ETag" to "\"yomi-etag\""))
            else -> LocalHttpServer.Response(405)
        }
    }) { server ->
        val preferences = yomiPreferences(server.url)
        val service = SyncYomiSyncService(context, json, preferences, notifier, ProtoBuf.Default)

        val result = service.doSync(syncData(localBackup()))

        result?.backupManga?.map { it.url } shouldBe listOf("local-manga")
        preferences.lastSyncEtag().get() shouldBe "\"yomi-etag\""
        server.requests.map { it.method } shouldBe listOf("GET", "PUT")
        server.requests[0].path shouldBe "/api/sync/content"
        server.requests[0].header("X-API-Token") shouldBe "api-key"
        server.requests[1].header("X-API-Token") shouldBe "api-key"
        server.requests[1].header("If-Match") shouldBe null
        server.requests[1].body.isNotEmpty() shouldBe true
    }

    @Test
    fun `sync yomi returns null when the upload conflicts`() = withServer({ request ->
        when (request.method) {
            "GET" -> LocalHttpServer.Response(404)
            else -> LocalHttpServer.Response(412)
        }
    }) { server ->
        val preferences = yomiPreferences(server.url)
        val service = SyncYomiSyncService(context, json, preferences, notifier, ProtoBuf.Default)

        service.doSync(syncData(localBackup())) shouldBe null

        preferences.lastSyncEtag().get() shouldBe ""
    }

    @Test
    fun `sync yomi returns null and shows one error when the upload fails`() = withServer({ request ->
        when (request.method) {
            "GET" -> LocalHttpServer.Response(404)
            else -> LocalHttpServer.Response(500)
        }
    }) { server ->
        val preferences = yomiPreferences(server.url)
        val service = SyncYomiSyncService(context, json, preferences, notifier, ProtoBuf.Default)

        service.doSync(syncData(localBackup())) shouldBe null

        preferences.lastSyncEtag().get() shouldBe ""
        verify(exactly = 1) { notifier.showSyncError(any()) }
    }

    @Test
    fun `sync yomi returns null and shows one error when the download is rejected`() = withServer({ _ ->
        LocalHttpServer.Response(401)
    }) { server ->
        val preferences = yomiPreferences(server.url)
        val service = SyncYomiSyncService(context, json, preferences, notifier, ProtoBuf.Default)

        service.doSync(syncData(localBackup())) shouldBe null

        verify(exactly = 1) { notifier.showSyncError(any()) }
    }

    @Test
    fun `sync yomi merges the remote backup and sends the pulled etag on upload`() = withServer({ request ->
        when (request.method) {
            "GET" -> LocalHttpServer.Response(
                code = 200,
                headers = mapOf("ETag" to "e1"),
                body = backupBytes(remoteBackup()),
            )

            else -> LocalHttpServer.Response(200, headers = mapOf("ETag" to "e2"))
        }
    }) { server ->
        val preferences = yomiPreferences(server.url)
        val service = SyncYomiSyncService(context, json, preferences, notifier, ProtoBuf.Default)

        val result = service.doSync(syncData(localBackup()))

        result?.backupManga?.map { it.url }?.toSet() shouldBe setOf("local-manga", "remote-manga")
        preferences.lastSyncEtag().get() shouldBe "e2"
        server.requests[0].header("If-None-Match") shouldBe null
        server.requests[1].header("If-Match") shouldBe "e1"
    }

    @Test
    fun `webdav returns null when the upload conflicts`() = withServer({ request ->
        when (request.method) {
            "MKCOL" -> LocalHttpServer.Response(201)
            "GET" -> LocalHttpServer.Response(404)
            else -> LocalHttpServer.Response(412)
        }
    }) { server ->
        val preferences = webDavPreferences("${server.url}/dav")
        val service = WebDavSyncService(context, json, preferences, notifier, ProtoBuf.Default)

        service.doSync(syncData(localBackup())) shouldBe null

        preferences.lastSyncEtag().get() shouldBe ""
        verify(exactly = 1) { notifier.showSyncError(any()) }
    }

    @Test
    fun `webdav creates the folder, uploads a new backup and keeps the etag quotes`() = withServer({ request ->
        when (request.method) {
            "MKCOL" -> LocalHttpServer.Response(201)
            "GET" -> LocalHttpServer.Response(404)
            else -> LocalHttpServer.Response(201, headers = mapOf("ETag" to "\"dav-etag\""))
        }
    }) { server ->
        val preferences = webDavPreferences("${server.url}/dav")
        val service = WebDavSyncService(context, json, preferences, notifier, ProtoBuf.Default)

        val result = service.doSync(syncData(localBackup()))

        result?.backupManga?.map { it.url } shouldBe listOf("local-manga")
        preferences.lastSyncEtag().get() shouldBe "\"dav-etag\""
        server.requests.map { it.method } shouldBe listOf("MKCOL", "GET", "PUT")
        server.requests.map { it.path } shouldBe listOf(
            "/dav/foxikku",
            "/dav/foxikku/backup.proto",
            "/dav/foxikku/backup.proto",
        )
        server.requests[1].header("If-None-Match") shouldBe null
        server.requests[2].header("If-Match") shouldBe null
        server.requests[2].header("Authorization")?.startsWith("Basic ") shouldBe true
    }

    @Test
    fun `webdav merges an existing remote backup and sends the pulled etag on upload`() = withServer({ request ->
        when (request.method) {
            "MKCOL" -> LocalHttpServer.Response(201)

            "GET" -> LocalHttpServer.Response(
                code = 200,
                headers = mapOf("ETag" to "\"dav-etag\""),
                body = backupBytes(remoteBackup()),
            )

            else -> LocalHttpServer.Response(201, headers = mapOf("ETag" to "\"new-etag\""))
        }
    }) { server ->
        val preferences = webDavPreferences("${server.url}/dav")
        preferences.lastSyncEtag().set("\"old-etag\"")
        val service = WebDavSyncService(context, json, preferences, notifier, ProtoBuf.Default)

        val result = service.doSync(syncData(localBackup()))

        result?.backupManga?.map { it.url }?.toSet() shouldBe setOf("local-manga", "remote-manga")
        preferences.lastSyncEtag().get() shouldBe "\"new-etag\""
        server.requests[1].header("If-None-Match") shouldBe "\"old-etag\""
        server.requests[2].header("If-Match") shouldBe "\"dav-etag\""
    }

    @Test
    fun `webdav keeps the etag quotes against a strict server that rejects unquoted conditional headers`(): Unit =
        runBlocking {
            var remoteEtag = "\"strict-v1\""
            var uploadNumber = 0
            val strictServer = LocalHttpServer { request ->
                when (request.method) {
                    "MKCOL" -> LocalHttpServer.Response(201)

                    "GET" -> {
                        val ifNoneMatch = request.header("If-None-Match")
                        when {
                            ifNoneMatch != null && !ifNoneMatch.isQuotedEtag() ->
                                LocalHttpServer.Response(412)

                            ifNoneMatch == remoteEtag -> LocalHttpServer.Response(304)

                            else -> LocalHttpServer.Response(
                                code = 200,
                                headers = mapOf("ETag" to remoteEtag),
                                body = backupBytes(remoteBackup()),
                            )
                        }
                    }

                    "PUT" -> {
                        val ifMatch = request.header("If-Match")
                        if (ifMatch != null && !ifMatch.isQuotedEtag()) {
                            LocalHttpServer.Response(412)
                        } else if (ifMatch != null && ifMatch != remoteEtag) {
                            LocalHttpServer.Response(412)
                        } else {
                            uploadNumber += 1
                            remoteEtag = "\"strict-upload-$uploadNumber\""
                            LocalHttpServer.Response(201, headers = mapOf("ETag" to remoteEtag))
                        }
                    }

                    else -> LocalHttpServer.Response(405)
                }
            }
            try {
                val preferences = webDavPreferences("${strictServer.url}/dav")
                preferences.lastSyncEtag().set("\"strict-v0\"")
                val service = WebDavSyncService(context, json, preferences, notifier, ProtoBuf.Default)

                val firstResult = service.doSync(syncData(localBackup()))

                firstResult?.backupManga?.map { it.url }?.toSet() shouldBe setOf("local-manga", "remote-manga")
                preferences.lastSyncEtag().get() shouldBe "\"strict-upload-1\""
                strictServer.requests[1].header("If-None-Match") shouldBe "\"strict-v0\""
                strictServer.requests[2].header("If-Match") shouldBe "\"strict-v1\""

                val secondResult = service.doSync(syncData(localBackup()))

                secondResult?.backupManga?.map { it.url } shouldBe listOf("local-manga")
                preferences.lastSyncEtag().get() shouldBe "\"strict-upload-2\""
                strictServer.requests[4].header("If-None-Match") shouldBe "\"strict-upload-1\""
                strictServer.requests[5].header("If-Match") shouldBe "\"strict-upload-1\""
            } finally {
                strictServer.close()
            }
        }

    private fun String.isQuotedEtag(): Boolean {
        val value = removePrefix("W/")
        return value.length >= 2 && value.startsWith('"') && value.endsWith('"')
    }

    @Test
    fun `webdav returns null when the upload fails`() = withServer({ request ->
        when (request.method) {
            "MKCOL" -> LocalHttpServer.Response(201)
            "GET" -> LocalHttpServer.Response(404)
            else -> LocalHttpServer.Response(500)
        }
    }) { server ->
        val preferences = webDavPreferences("${server.url}/dav")
        val service = WebDavSyncService(context, json, preferences, notifier, ProtoBuf.Default)

        service.doSync(syncData(localBackup())) shouldBe null

        preferences.lastSyncEtag().get() shouldBe ""
        verify(exactly = 1) { notifier.showSyncError(any()) }
    }

    @Test
    fun `webdav without a url returns null without any request`() = withServer({ _ ->
        LocalHttpServer.Response(500)
    }) { server ->
        val preferences = webDavPreferences("")
        val service = WebDavSyncService(context, json, preferences, notifier, ProtoBuf.Default)

        service.doSync(syncData(localBackup())) shouldBe null

        server.requests shouldBe emptyList()
        verify(exactly = 1) { notifier.showSyncError(any()) }
    }

    private fun yomiPreferences(host: String) = SyncPreferences(FakePreferenceStore()).apply {
        clientHost().set(host)
        clientAPIKey().set("api-key")
    }

    private fun webDavPreferences(url: String) = SyncPreferences(FakePreferenceStore()).apply {
        webDavUrl().set(url)
        webDavUsername().set("user")
        webDavPassword().set("secret")
    }

    private fun localBackup() = Backup(
        backupManga = listOf(
            BackupManga(source = 1L, url = "local-manga", title = "Local", favorite = true),
        ),
    )

    private fun remoteBackup() = Backup(
        backupManga = listOf(
            BackupManga(source = 2L, url = "remote-manga", title = "Remote", favorite = true),
        ),
    )

    private fun syncData(backup: Backup) = SyncData(deviceId = "device", backup = backup)

    private fun backupBytes(backup: Backup): ByteArray =
        ProtoBuf.Default.encodeToByteArray(Backup.serializer(), backup)

    private fun withServer(
        handler: (LocalHttpServer.Request) -> LocalHttpServer.Response,
        block: suspend (LocalHttpServer) -> Unit,
    ) {
        val server = LocalHttpServer(handler)
        try {
            runBlocking { block(server) }
        } finally {
            server.close()
        }
    }
}
