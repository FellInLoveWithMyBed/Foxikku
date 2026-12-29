package eu.kanade.tachiyomi.extension

import io.kotest.matchers.shouldBe
import mihon.domain.extensionrepo.service.ExtensionRepoValidation
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File

class ExtensionInstallValidationTest {

    @Test
    fun `new unsigned extension is rejected and signed new install is allowed`() {
        checkPrivateExtensionInstall(
            currentVersionCode = null,
            currentSignatures = null,
            newVersionCode = 1,
            newSignatures = null,
        ) shouldBe PrivateExtensionInstallCheck.UNSIGNED

        checkPrivateExtensionInstall(
            currentVersionCode = null,
            currentSignatures = null,
            newVersionCode = 1,
            newSignatures = emptyList(),
        ) shouldBe PrivateExtensionInstallCheck.UNSIGNED

        checkPrivateExtensionInstall(
            currentVersionCode = null,
            currentSignatures = null,
            newVersionCode = 1,
            newSignatures = listOf("sig-a"),
        ) shouldBe PrivateExtensionInstallCheck.OK
    }

    @Test
    fun `extension update rejects downgrade and different signature`() {
        checkPrivateExtensionInstall(
            currentVersionCode = 5,
            currentSignatures = listOf("sig-a"),
            newVersionCode = 4,
            newSignatures = listOf("sig-a"),
        ) shouldBe PrivateExtensionInstallCheck.DOWNGRADE

        checkPrivateExtensionInstall(
            currentVersionCode = 5,
            currentSignatures = listOf("sig-a"),
            newVersionCode = 6,
            newSignatures = listOf("sig-b"),
        ) shouldBe PrivateExtensionInstallCheck.SIGNATURE_MISMATCH

        checkPrivateExtensionInstall(
            currentVersionCode = 5,
            currentSignatures = emptyList(),
            newVersionCode = 6,
            newSignatures = listOf("sig-a"),
        ) shouldBe PrivateExtensionInstallCheck.SIGNATURE_MISMATCH

        checkPrivateExtensionInstall(
            currentVersionCode = 5,
            currentSignatures = listOf("sig-a"),
            newVersionCode = 6,
            newSignatures = null,
        ) shouldBe PrivateExtensionInstallCheck.UNSIGNED

        checkPrivateExtensionInstall(
            currentVersionCode = 5,
            currentSignatures = listOf("sig-a"),
            newVersionCode = 6,
            newSignatures = listOf("sig-a", "sig-b"),
        ) shouldBe PrivateExtensionInstallCheck.OK
    }

    @Test
    fun `failed replacement keeps the installed extension file`(@TempDir dir: File) {
        val target = File(dir, "pkg.ext").apply { writeText("old") }
        val temp = File(dir, "pkg.ext.tmp")
        val missingSource = File(dir, "missing.apk")

        replacePrivateExtensionFile(missingSource, target, temp) shouldBe false

        target.readText() shouldBe "old"
        temp.exists() shouldBe false
    }

    @Test
    fun `successful replacement swaps the extension file`(@TempDir dir: File) {
        val target = File(dir, "pkg.ext").apply { writeText("old") }
        val temp = File(dir, "pkg.ext.tmp")
        val source = File(dir, "new.apk").apply { writeText("new") }

        replacePrivateExtensionFile(source, target, temp) shouldBe true

        target.readText() shouldBe "new"
        temp.exists() shouldBe false
    }

    @Test
    fun `empty or malformed store details are rejected`() {
        ExtensionRepoValidation.isValidStoreDetails("Store", "abc123") shouldBe true
        ExtensionRepoValidation.isValidStoreDetails("", "abc123") shouldBe false
        ExtensionRepoValidation.isValidStoreDetails("Store", "") shouldBe false
        ExtensionRepoValidation.isValidStoreDetails("   ", "   ") shouldBe false
    }
}
