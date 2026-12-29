package eu.kanade.tachiyomi.data.backup

import android.content.Context
import android.net.Uri
import eu.kanade.tachiyomi.data.backup.models.Backup
import eu.kanade.tachiyomi.data.backup.models.LegacyBackup
import kotlinx.serialization.SerializationException
import kotlinx.serialization.protobuf.ProtoBuf
import okio.buffer
import okio.gzip
import okio.source
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.invalid_backup_file_json
import tachiyomi.i18n.invalid_backup_file_unknown
import tachiyomi.i18n.invalid_backup_file_unsupported
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.IOException

class BackupDecoder(
    private val context: Context,
    private val parser: ProtoBuf = Injekt.get(),
) {
    /**
     * Decode a potentially-gzipped backup.
     */
    fun decode(uri: Uri): Backup {
        val inputStream = context.contentResolver.openInputStream(uri)
            ?: throw IOException(context.stringResource(MR.strings.invalid_backup_file_unknown))

        val backupString = try {
            inputStream.use { input ->
                val source = input.source().buffer()

                val id1id2 = source.peek().apply {
                    require(2)
                }.readShort().toInt()
                val bytesSource = when (id1id2) {
                    0x1f8b -> source.gzip().buffer()

                    // 0x1f8b is gzip magic bytes
                    MAGIC_JSON_SIGNATURE1, MAGIC_JSON_SIGNATURE2, MAGIC_JSON_SIGNATURE3 -> {
                        throw InvalidJsonBackupException()
                    }

                    else -> source
                }
                bytesSource.use { it.readByteArray() }
            }
        } catch (_: InvalidJsonBackupException) {
            throw IOException(context.stringResource(MR.strings.invalid_backup_file_json))
        } catch (_: IOException) {
            throw IOException(context.stringResource(MR.strings.invalid_backup_file_unknown))
        } catch (_: IllegalArgumentException) {
            throw IOException(context.stringResource(MR.strings.invalid_backup_file_unknown))
        }

        val backup = try {
            if (BackupDetector.isLegacyBackup(backupString)) {
                parser.decodeFromByteArray(LegacyBackup.serializer(), backupString)
                    .toBackup()
            } else {
                parser.decodeFromByteArray(Backup.serializer(), backupString)
            }
        } catch (_: SerializationException) {
            throw IOException(context.stringResource(MR.strings.invalid_backup_file_unknown))
        }

        if (!BackupFormat.isSupported(backup)) {
            throw IOException(context.stringResource(MR.strings.invalid_backup_file_unsupported))
        }
        return backup
    }

    private class InvalidJsonBackupException : IOException()

    companion object {
        private const val MAGIC_JSON_SIGNATURE1 = 0x7b7d // `{}`
        private const val MAGIC_JSON_SIGNATURE2 = 0x7b22 // `{"`
        private const val MAGIC_JSON_SIGNATURE3 = 0x7b0a // `{\n`
    }
}
