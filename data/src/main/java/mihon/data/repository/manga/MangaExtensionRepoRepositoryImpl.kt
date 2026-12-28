package mihon.data.repository.manga

import android.database.sqlite.SQLiteException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import mihon.domain.extensionrepo.exception.SaveExtensionRepoException
import mihon.domain.extensionrepo.manga.repository.MangaExtensionRepoRepository
import mihon.domain.extensionrepo.model.ExtensionRepo
import tachiyomi.data.handlers.manga.MangaDatabaseHandler

class MangaExtensionRepoRepositoryImpl(
    private val handler: MangaDatabaseHandler,
) : MangaExtensionRepoRepository {
    override fun subscribeAll(): Flow<List<ExtensionRepo>> {
        return handler.subscribeToList { extension_reposQueries.findAll(::mapExtensionRepo) }
    }

    override suspend fun getAll(): List<ExtensionRepo> {
        return handler.awaitList { extension_reposQueries.findAll(::mapExtensionRepo) }
    }

    override suspend fun getRepo(baseUrl: String): ExtensionRepo? {
        return handler.awaitOneOrNull { extension_reposQueries.findOne(baseUrl, ::mapExtensionRepo) }
    }

    override suspend fun getRepoBySigningKeyFingerprint(fingerprint: String): ExtensionRepo? {
        return handler.awaitOneOrNull {
            extension_reposQueries.findOneBySigningKeyFingerprint(fingerprint, ::mapExtensionRepo)
        }
    }

    override fun getCount(): Flow<Int> {
        return handler.subscribeToOne { extension_reposQueries.count() }.map { it.toInt() }
    }

    override suspend fun insertRepo(
        baseUrl: String,
        name: String,
        shortName: String?,
        website: String,
        signingKeyFingerprint: String,
    ) {
        try {
            handler.await {
                extension_reposQueries.insert(
                    baseUrl,
                    name,
                    shortName,
                    website,
                    // FOX --> an empty key is not a key
                    resolveFingerprint(baseUrl, signingKeyFingerprint),
                    // FOX <--
                )
            }
        } catch (ex: SQLiteException) {
            throw SaveExtensionRepoException(ex)
        }
    }

    override suspend fun upsertRepo(
        baseUrl: String,
        name: String,
        shortName: String?,
        website: String,
        signingKeyFingerprint: String,
    ) {
        try {
            handler.await {
                extension_reposQueries.upsert(
                    baseUrl,
                    name,
                    shortName,
                    website,
                    // FOX --> an empty key is not a key, and the upsert ignores a key another repo holds
                    resolveFingerprint(baseUrl, signingKeyFingerprint),
                    // FOX <--
                )
            }
        } catch (ex: SQLiteException) {
            throw SaveExtensionRepoException(ex)
        }
    }

    override suspend fun replaceRepo(newRepo: ExtensionRepo) {
        handler.await {
            extension_reposQueries.replace(
                newRepo.baseUrl,
                newRepo.name,
                newRepo.shortName,
                newRepo.website,
                // FOX --> an empty key is not a key
                resolveFingerprint(newRepo.baseUrl, newRepo.signingKeyFingerprint),
                // FOX <--
            )
        }
    }

    override suspend fun deleteRepo(baseUrl: String) {
        return handler.await { extension_reposQueries.delete(baseUrl) }
    }

    // FOX --> an empty or unknown key must not be shared: give each repo its own placeholder.
    // A placeholder keeps the "NOFINGERPRINT" prefix that UpdateMangaExtensionRepo looks for,
    // so the real key is filled in when repo.json or index.pb provides one.
    private fun resolveFingerprint(baseUrl: String, fingerprint: String): String {
        return fingerprint.ifBlank { "NOFINGERPRINT-$baseUrl" }
    }
    // FOX <--

    private fun mapExtensionRepo(
        baseUrl: String,
        name: String,
        shortName: String?,
        website: String,
        signingKeyFingerprint: String,
    ): ExtensionRepo = ExtensionRepo(
        baseUrl = baseUrl,
        name = name,
        shortName = shortName,
        website = website,
        signingKeyFingerprint = signingKeyFingerprint,
    )
}
