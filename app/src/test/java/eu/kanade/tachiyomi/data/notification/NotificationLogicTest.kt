package eu.kanade.tachiyomi.data.notification

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class NotificationLogicTest {

    @Test
    fun `a negative hash notification id is valid`() {
        isValidNotificationId(-301) shouldBe true
        isValidNotificationId(-1301) shouldBe true
    }

    @Test
    fun `the default missing notification id is not valid`() {
        isValidNotificationId(NO_NOTIFICATION_ID) shouldBe false
    }

    @Test
    fun `the group summary is cancelled when the last entry is dismissed`() {
        shouldCancelGroupSummary(
            activeGroupIds = listOf(Notifications.ID_NEW_CHAPTERS, -500),
            dismissedId = -500,
            groupId = Notifications.ID_NEW_CHAPTERS,
        ) shouldBe true
    }

    @Test
    fun `the group summary stays while another entry remains`() {
        shouldCancelGroupSummary(
            activeGroupIds = listOf(Notifications.ID_NEW_CHAPTERS, -500, -600),
            dismissedId = -500,
            groupId = Notifications.ID_NEW_CHAPTERS,
        ) shouldBe false
    }

    @Test
    fun `old per-entry notifications are stale when a new update arrives`() {
        val stale = staleGroupNotificationIds(
            activeNotifications = listOf(
                Notifications.ID_NEW_CHAPTERS to Notifications.GROUP_NEW_CHAPTERS,
                -500 to Notifications.GROUP_NEW_CHAPTERS,
                -600 to Notifications.GROUP_NEW_CHAPTERS,
                -700 to Notifications.GROUP_NEW_EPISODES,
            ),
            keepIds = setOf(-500),
            summaryId = Notifications.ID_NEW_CHAPTERS,
            group = Notifications.GROUP_NEW_CHAPTERS,
        )

        stale shouldBe listOf(-600)
    }

    @Test
    fun `progress fraction is zero for an empty total and is clamped`() {
        notificationProgressFraction(progress = 3, maxAmount = 0) shouldBe 0f
        notificationProgressFraction(progress = -2, maxAmount = 10) shouldBe 0f
        notificationProgressFraction(progress = 5, maxAmount = 10) shouldBe 0.5f
        notificationProgressFraction(progress = 20, maxAmount = 10) shouldBe 1f
    }

    @Test
    fun `manga and anime extension update notifications use different ids`() {
        extensionUpdatesNotificationId(anime = false) shouldBe Notifications.ID_UPDATES_TO_EXTS
        extensionUpdatesNotificationId(anime = true) shouldBe Notifications.ID_UPDATES_TO_ANIME_EXTS
        (extensionUpdatesNotificationId(false) != extensionUpdatesNotificationId(true)) shouldBe true
    }

    @Test
    fun `notification permission is asked once after an upgrade on Android 13`() {
        shouldRequestNotificationPermission(
            sdkInt = 33,
            onboardingComplete = true,
            alreadyRequested = false,
            permissionGranted = false,
        ) shouldBe true
    }

    @Test
    fun `notification permission is not asked before onboarding or when already handled`() {
        shouldRequestNotificationPermission(
            sdkInt = 33,
            onboardingComplete = false,
            alreadyRequested = false,
            permissionGranted = false,
        ) shouldBe false
        shouldRequestNotificationPermission(
            sdkInt = 33,
            onboardingComplete = true,
            alreadyRequested = true,
            permissionGranted = false,
        ) shouldBe false
        shouldRequestNotificationPermission(
            sdkInt = 33,
            onboardingComplete = true,
            alreadyRequested = false,
            permissionGranted = true,
        ) shouldBe false
        shouldRequestNotificationPermission(
            sdkInt = 32,
            onboardingComplete = true,
            alreadyRequested = false,
            permissionGranted = false,
        ) shouldBe false
    }
}
