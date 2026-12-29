package eu.kanade.tachiyomi.ui.base.delegate

import eu.kanade.tachiyomi.core.security.SecurityPreferences
import eu.kanade.tachiyomi.core.security.SecurityPreferences.SecureScreenMode
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class AppLockLogicTest {

    @Test
    fun `a cold start always requires unlock`() {
        shouldRequireUnlockOnAppStart(
            requireUnlock = true,
            isAuthenticating = false,
            lockDelayMinutes = -1,
            lastClosedAt = 0L,
            now = 1_000_000L,
        ) shouldBe true
    }

    @Test
    fun `a closed app in the locked state stays locked`() {
        shouldRequireUnlockOnAppStart(
            requireUnlock = true,
            isAuthenticating = true,
            lockDelayMinutes = 0,
            lastClosedAt = 0L,
            now = 1_000_000L,
        ) shouldBe true
    }

    @Test
    fun `a never lock setting keeps the app unlocked after returning`() {
        shouldRequireUnlockOnAppStart(
            requireUnlock = false,
            isAuthenticating = false,
            lockDelayMinutes = -1,
            lastClosedAt = 0L,
            now = 1_000_000L,
        ) shouldBe false
    }

    @Test
    fun `an always lock setting requires unlock after returning`() {
        shouldRequireUnlockOnAppStart(
            requireUnlock = false,
            isAuthenticating = false,
            lockDelayMinutes = 0,
            lastClosedAt = 0L,
            now = 1_000_000L,
        ) shouldBe true
    }

    @Test
    fun `a delayed lock waits for the full timeout`() {
        val closedAt = 10_000_000L
        val timeoutMs = 5 * 60_000L

        shouldRequireUnlockOnAppStart(
            requireUnlock = false,
            isAuthenticating = false,
            lockDelayMinutes = 5,
            lastClosedAt = closedAt,
            now = closedAt + timeoutMs - 1,
        ) shouldBe false
        shouldRequireUnlockOnAppStart(
            requireUnlock = false,
            isAuthenticating = false,
            lockDelayMinutes = 5,
            lastClosedAt = closedAt,
            now = closedAt + timeoutMs,
        ) shouldBe true
    }

    @Test
    fun `no timed lock is saved while authenticating or when lock is off`() {
        shouldSaveLastAppClosed(
            useAuthenticator = true,
            isAuthenticating = false,
            requireUnlock = false,
            lockDelayMinutes = 5,
        ) shouldBe true
        shouldSaveLastAppClosed(
            useAuthenticator = true,
            isAuthenticating = true,
            requireUnlock = false,
            lockDelayMinutes = 5,
        ) shouldBe false
        shouldSaveLastAppClosed(
            useAuthenticator = true,
            isAuthenticating = false,
            requireUnlock = true,
            lockDelayMinutes = 5,
        ) shouldBe false
        shouldSaveLastAppClosed(
            useAuthenticator = true,
            isAuthenticating = false,
            requireUnlock = false,
            lockDelayMinutes = 0,
        ) shouldBe false
        shouldSaveLastAppClosed(
            useAuthenticator = true,
            isAuthenticating = false,
            requireUnlock = false,
            lockDelayMinutes = -1,
        ) shouldBe false
        shouldSaveLastAppClosed(
            useAuthenticator = false,
            isAuthenticating = false,
            requireUnlock = false,
            lockDelayMinutes = 5,
        ) shouldBe false
    }

    @Test
    fun `the app lock also secures the recent apps snapshot`() {
        shouldSecureScreenForAppLock(
            useAuthenticator = true,
            secureScreen = SecureScreenMode.NEVER,
            incognitoMode = false,
        ) shouldBe true
    }

    @Test
    fun `the secure screen setting still applies without app lock`() {
        shouldSecureScreenForAppLock(
            useAuthenticator = false,
            secureScreen = SecureScreenMode.ALWAYS,
            incognitoMode = false,
        ) shouldBe true
        shouldSecureScreenForAppLock(
            useAuthenticator = false,
            secureScreen = SecureScreenMode.INCOGNITO,
            incognitoMode = true,
        ) shouldBe true
        shouldSecureScreenForAppLock(
            useAuthenticator = false,
            secureScreen = SecureScreenMode.INCOGNITO,
            incognitoMode = false,
        ) shouldBe false
        shouldSecureScreenForAppLock(
            useAuthenticator = false,
            secureScreen = SecureScreenMode.NEVER,
            incognitoMode = false,
        ) shouldBe false
    }
}
