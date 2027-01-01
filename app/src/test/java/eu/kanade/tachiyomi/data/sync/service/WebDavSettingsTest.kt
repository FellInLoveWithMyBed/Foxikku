package eu.kanade.tachiyomi.data.sync.service

import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.Test
import tachiyomi.i18n.MR
import tachiyomi.i18n.fox.FXMR
import tachiyomi.i18n.fox.webdav_invalid_settings
import tachiyomi.i18n.invalid_backup_file_unknown

// FOX --> Ranger round 15 finding 9: missing WebDAV settings name the WebDAV settings
class WebDavSettingsTest {

    @Test
    fun `an empty or malformed url reports the WebDAV settings`() {
        webDavSettingsError("", "user", "secret") shouldBe FXMR.strings.webdav_invalid_settings
        webDavSettingsError("ftp://host", "user", "secret") shouldBe FXMR.strings.webdav_invalid_settings
    }

    @Test
    fun `empty credentials report the WebDAV settings`() {
        webDavSettingsError("https://host/dav", "", "secret") shouldBe FXMR.strings.webdav_invalid_settings
        webDavSettingsError("https://host/dav", "user", "  ") shouldBe FXMR.strings.webdav_invalid_settings
    }

    @Test
    fun `the WebDAV error is not the invalid backup file error`() {
        FXMR.strings.webdav_invalid_settings shouldNotBe MR.strings.invalid_backup_file_unknown
    }

    @Test
    fun `complete WebDAV settings have no error`() {
        webDavSettingsError("https://host/dav", "user", "secret") shouldBe null
    }
}
// FOX <--
