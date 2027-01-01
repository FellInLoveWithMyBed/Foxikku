package eu.kanade.tachiyomi.ui.browse.anime.extension

import android.content.Context
import eu.kanade.domain.base.BasePreferences
import eu.kanade.domain.extension.anime.interactor.GetAnimeExtensionsByType
import eu.kanade.domain.source.service.SourcePreferences
import eu.kanade.tachiyomi.data.testutil.FakePreferenceStore
import eu.kanade.tachiyomi.extension.anime.AnimeExtensionManager
import eu.kanade.tachiyomi.extension.anime.model.AnimeExtension
import io.kotest.matchers.shouldBe
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import java.util.Collections

// FOX --> Ranger round 15 finding 7: update all must not skip extensions hidden by the search filter
@OptIn(ExperimentalCoroutinesApi::class)
class ExtensionsUpdateAllTest {

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun installed(pkg: String, name: String, hasUpdate: Boolean) = AnimeExtension.Installed(
        name = name,
        pkgName = pkg,
        versionName = "1.0",
        versionCode = 1L,
        libVersion = 1.4,
        lang = "en",
        isNsfw = false,
        isTorrent = false,
        pkgFactory = null,
        sources = emptyList(),
        icon = null,
        hasUpdate = hasUpdate,
        isObsolete = false,
        isShared = false,
    )

    @Test
    fun `update all updates extensions hidden by the search filter`(): Unit = runBlocking {
        val context = mockk<Context>(relaxed = true)
        val preferences = SourcePreferences(FakePreferenceStore())
        val basePreferences = BasePreferences(context, FakePreferenceStore())
        val manager = mockk<AnimeExtensionManager>(relaxed = true)
        val visible = installed("visible", "Visible Ext", hasUpdate = true)
        val hidden = installed("hidden", "Hidden Ext", hasUpdate = true)
        val updated = Collections.synchronizedList(mutableListOf<String>())
        every { manager.installedExtensionsFlow } returns MutableStateFlow(listOf(visible, hidden))
        every { manager.availableExtensionsFlow } returns MutableStateFlow(emptyList())
        every { manager.untrustedExtensionsFlow } returns MutableStateFlow(emptyList())
        every { manager.updateExtension(any()) } answers {
            updated += firstArg<AnimeExtension.Installed>().pkgName
            emptyFlow()
        }
        val getExtensions = GetAnimeExtensionsByType(preferences, manager)

        val model = AnimeExtensionsScreenModel(preferences, basePreferences, manager, getExtensions)
        model.search("Visible")
        withTimeout(5000) {
            while (model.state.value.items.values.flatten().map { it.extension.pkgName } != listOf("visible")) {
                delay(20)
            }
        }

        model.updateAllExtensions()
        withTimeout(5000) {
            while (updated.size < 2) delay(20)
        }

        updated.toSet() shouldBe setOf("visible", "hidden")
    }
}
// FOX <--
