package eu.kanade.tachiyomi.extension

import dev.icerock.moko.resources.StringResource
import eu.kanade.tachiyomi.util.storage.copyAndSetReadOnlyTo
import tachiyomi.i18n.fox.FXMR
import tachiyomi.i18n.fox.extension_install_failed
import tachiyomi.i18n.fox.extension_update_copy_failed
import tachiyomi.i18n.fox.extension_update_downgrade
import tachiyomi.i18n.fox.extension_update_signature_mismatch
import tachiyomi.i18n.fox.extension_update_unsigned
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

internal enum class PrivateExtensionInstallCheck {
    OK,
    DOWNGRADE,
    UNSIGNED,
    SIGNATURE_MISMATCH,
}

internal enum class PrivateExtensionInstallFailure {
    INVALID_PACKAGE,
    DOWNGRADE,
    UNSIGNED,
    SIGNATURE_MISMATCH,
    COPY_FAILED,
}

internal fun checkPrivateExtensionInstall(
    currentVersionCode: Long?,
    currentSignatures: List<String>?,
    newVersionCode: Long,
    newSignatures: List<String>?,
): PrivateExtensionInstallCheck {
    if (newSignatures.isNullOrEmpty()) {
        return PrivateExtensionInstallCheck.UNSIGNED
    }
    if (currentVersionCode == null) {
        return PrivateExtensionInstallCheck.OK
    }
    if (newVersionCode < currentVersionCode) {
        return PrivateExtensionInstallCheck.DOWNGRADE
    }
    if (currentSignatures.isNullOrEmpty() || !newSignatures.containsAll(currentSignatures)) {
        return PrivateExtensionInstallCheck.SIGNATURE_MISMATCH
    }
    return PrivateExtensionInstallCheck.OK
}

internal fun PrivateExtensionInstallCheck.toFailure(): PrivateExtensionInstallFailure? {
    return when (this) {
        PrivateExtensionInstallCheck.OK -> null
        PrivateExtensionInstallCheck.DOWNGRADE -> PrivateExtensionInstallFailure.DOWNGRADE
        PrivateExtensionInstallCheck.UNSIGNED -> PrivateExtensionInstallFailure.UNSIGNED
        PrivateExtensionInstallCheck.SIGNATURE_MISMATCH -> PrivateExtensionInstallFailure.SIGNATURE_MISMATCH
    }
}

internal fun privateExtensionInstallFailureMessage(failure: PrivateExtensionInstallFailure): StringResource {
    return when (failure) {
        PrivateExtensionInstallFailure.INVALID_PACKAGE -> FXMR.strings.extension_install_failed
        PrivateExtensionInstallFailure.DOWNGRADE -> FXMR.strings.extension_update_downgrade
        PrivateExtensionInstallFailure.UNSIGNED -> FXMR.strings.extension_update_unsigned
        PrivateExtensionInstallFailure.SIGNATURE_MISMATCH -> FXMR.strings.extension_update_signature_mismatch
        PrivateExtensionInstallFailure.COPY_FAILED -> FXMR.strings.extension_update_copy_failed
    }
}

/**
 * Copies [source] next to [target] first, then renames it over [target]. If copying fails, the
 * already installed extension at [target] is left untouched.
 */
internal fun replacePrivateExtensionFile(source: File, target: File, temp: File): Boolean {
    return try {
        if (temp.exists() && !temp.delete()) {
            return false
        }
        source.copyAndSetReadOnlyTo(temp, overwrite = true)
        if (temp.renameTo(target)) {
            return true
        }
        // On some file systems renameTo does not replace an existing file.
        Files.move(temp.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        true
    } catch (_: Exception) {
        temp.delete()
        false
    }
}
