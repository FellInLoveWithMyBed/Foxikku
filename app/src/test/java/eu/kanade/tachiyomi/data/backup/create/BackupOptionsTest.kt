package eu.kanade.tachiyomi.data.backup.create

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

// FOX --> Ranger round 15 finding 6: an extension-only backup must be allowed
class BackupOptionsTest {

    private fun only(block: (BackupOptions) -> BackupOptions): BackupOptions {
        val allOff = BackupOptions(
            libraryEntries = false,
            categories = false,
            chapters = false,
            tracking = false,
            history = false,
            readEntries = false,
            appSettings = false,
            extensionStores = false,
            customButton = false,
            sourceSettings = false,
            privateSettings = false,
            extensions = false,
        )
        return block(allOff)
    }

    @Test
    fun `an extensions only backup can be created`() {
        only { it.copy(extensions = true) }.canCreate() shouldBe true
    }

    @Test
    fun `a private settings only backup can be created`() {
        only { it.copy(privateSettings = true) }.canCreate() shouldBe true
    }

    @Test
    fun `no option selected means no backup`() {
        only { it }.canCreate() shouldBe false
    }
}
// FOX <--
