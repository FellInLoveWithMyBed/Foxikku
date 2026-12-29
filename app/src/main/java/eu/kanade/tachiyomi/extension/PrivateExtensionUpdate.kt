package eu.kanade.tachiyomi.extension

import eu.kanade.tachiyomi.util.storage.copyAndSetReadOnlyTo
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption

internal enum class PrivateExtensionInstallCheck {
    OK,
    DOWNGRADE,
    UNSIGNED,
    SIGNATURE_MISMATCH,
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
