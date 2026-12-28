// FOX --> Discord Rich Presence settings, ported from Anikku (Apache-2.0)
package eu.kanade.presentation.more.settings.screen

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import eu.kanade.domain.connections.service.ConnectionsPreferences
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.widget.TextPreferenceWidget
import eu.kanade.tachiyomi.data.connections.ConnectionsManager
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentMapOf
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_cancel
import tachiyomi.i18n.action_ok
import tachiyomi.i18n.action_reset
import tachiyomi.i18n.fox.FXMR
import tachiyomi.i18n.fox.active_account
import tachiyomi.i18n.fox.connections_discord
import tachiyomi.i18n.fox.discord_accounts
import tachiyomi.i18n.fox.pref_category_connections
import tachiyomi.i18n.fox.pref_category_discord_customization
import tachiyomi.i18n.fox.pref_discord_custom_message
import tachiyomi.i18n.fox.pref_discord_custom_message_summary
import tachiyomi.i18n.fox.pref_discord_dnd
import tachiyomi.i18n.fox.pref_discord_idle
import tachiyomi.i18n.fox.pref_discord_incognito
import tachiyomi.i18n.fox.pref_discord_incognito_summary
import tachiyomi.i18n.fox.pref_discord_online
import tachiyomi.i18n.fox.pref_discord_rpc
import tachiyomi.i18n.fox.pref_discord_show_buttons
import tachiyomi.i18n.fox.pref_discord_show_buttons_summary
import tachiyomi.i18n.fox.pref_discord_show_discord_button
import tachiyomi.i18n.fox.pref_discord_show_discord_button_summary
import tachiyomi.i18n.fox.pref_discord_show_download_button
import tachiyomi.i18n.fox.pref_discord_show_download_button_summary
import tachiyomi.i18n.fox.pref_discord_show_progress
import tachiyomi.i18n.fox.pref_discord_show_progress_summary_episode
import tachiyomi.i18n.fox.pref_discord_show_timestamp
import tachiyomi.i18n.fox.pref_discord_show_timestamp_summary_episode
import tachiyomi.i18n.fox.pref_discord_status
import tachiyomi.i18n.fox.pref_enable_discord_rpc
import tachiyomi.i18n.fox.show_episodes_titles_subtitle
import tachiyomi.i18n.fox.show_episodes_titles_title
import tachiyomi.i18n.logout
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

object SettingsDiscordScreen : SearchableSettings {
    @Suppress("unused")
    private fun readResolve(): Any = SettingsDiscordScreen

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = FXMR.strings.pref_category_connections

    @Composable
    override fun getPreferences(): List<Preference> {
        val navigator = LocalNavigator.currentOrThrow
        val context = LocalContext.current
        val connectionsPreferences = remember { Injekt.get<ConnectionsPreferences>() }
        val connectionsManager = remember { Injekt.get<ConnectionsManager>() }

        val enableRpcPref = connectionsPreferences.enableDiscordRPC()
        val statusPref = connectionsPreferences.discordRPCStatus()
        val useEpisodeTitlesPref = connectionsPreferences.useChapterTitles()
        val customMessagePref = connectionsPreferences.discordCustomMessage()
        val showProgressPref = connectionsPreferences.discordShowProgress()
        val showTimestampPref = connectionsPreferences.discordShowTimestamp()
        val showButtonsPref = connectionsPreferences.discordShowButtons()
        val showDownloadPref = connectionsPreferences.discordShowDownloadButton()
        val showDiscordButtonPref = connectionsPreferences.discordShowDiscordButton()
        val enableRpc by enableRpcPref.collectAsState()
        val showProgress by showProgressPref.collectAsState()
        val showButtons by showButtonsPref.collectAsState()

        var showCustomMessageDialog by rememberSaveable { mutableStateOf(false) }
        var tempCustomMessage by rememberSaveable { mutableStateOf(customMessagePref.get()) }

        if (showCustomMessageDialog) {
            AlertDialog(
                onDismissRequest = {
                    showCustomMessageDialog = false
                    tempCustomMessage = customMessagePref.get()
                },
                title = { Text(stringResource(FXMR.strings.pref_discord_custom_message)) },
                text = {
                    Column {
                        OutlinedTextField(
                            value = tempCustomMessage,
                            onValueChange = { tempCustomMessage = it },
                            label = { Text(stringResource(FXMR.strings.pref_discord_custom_message_summary)) },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true,
                        )
                        TextButton(
                            onClick = {
                                customMessagePref.delete()
                                tempCustomMessage = ""
                            },
                            modifier = Modifier.align(Alignment.End),
                        ) {
                            Text(stringResource(MR.strings.action_reset))
                        }
                    }
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            customMessagePref.set(tempCustomMessage)
                            showCustomMessageDialog = false
                        },
                    ) {
                        Text(stringResource(MR.strings.action_ok))
                    }
                },
                dismissButton = {
                    TextButton(
                        onClick = {
                            showCustomMessageDialog = false
                            tempCustomMessage = customMessagePref.get()
                        },
                    ) {
                        Text(stringResource(MR.strings.action_cancel))
                    }
                },
            )
        }

        return listOf(
            Preference.PreferenceItem.TextPreference(
                title = stringResource(FXMR.strings.discord_accounts),
                onClick = { navigator.push(DiscordAccountsScreen) },
            ),
            Preference.PreferenceGroup(
                title = stringResource(FXMR.strings.connections_discord),
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.SwitchPreference(
                        preference = enableRpcPref,
                        title = stringResource(FXMR.strings.pref_enable_discord_rpc),
                        onValueChanged = {
                            if (it) {
                                connectionsManager.discord.restartRichPresence(context)
                            } else {
                                eu.kanade.tachiyomi.data.connections.discord.DiscordRPCService.stop(context, 0L)
                            }
                            true
                        },
                    ),
                    Preference.PreferenceItem.ListPreference(
                        preference = statusPref,
                        entries = persistentMapOf(
                            -1 to stringResource(FXMR.strings.pref_discord_dnd),
                            0 to stringResource(FXMR.strings.pref_discord_idle),
                            1 to stringResource(FXMR.strings.pref_discord_online),
                        ),
                        title = stringResource(FXMR.strings.pref_discord_status),
                        enabled = enableRpc,
                        onValueChanged = {
                            connectionsManager.discord.restartRichPresence(context)
                            true
                        },
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = connectionsPreferences.discordRPCIncognito(),
                        title = stringResource(FXMR.strings.pref_discord_incognito),
                        subtitle = stringResource(FXMR.strings.pref_discord_incognito_summary),
                        enabled = enableRpc,
                    ),
                ),
            ),
            Preference.PreferenceGroup(
                title = stringResource(FXMR.strings.pref_category_discord_customization),
                enabled = enableRpc,
                preferenceItems = persistentListOf(
                    Preference.PreferenceItem.TextPreference(
                        title = stringResource(FXMR.strings.pref_discord_custom_message),
                        subtitle = stringResource(FXMR.strings.pref_discord_custom_message_summary),
                        onClick = { showCustomMessageDialog = true },
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = showProgressPref,
                        title = stringResource(FXMR.strings.pref_discord_show_progress),
                        subtitle = stringResource(FXMR.strings.pref_discord_show_progress_summary_episode),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = useEpisodeTitlesPref,
                        title = stringResource(FXMR.strings.show_episodes_titles_title),
                        subtitle = stringResource(FXMR.strings.show_episodes_titles_subtitle),
                        enabled = showProgress,
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = showTimestampPref,
                        title = stringResource(FXMR.strings.pref_discord_show_timestamp),
                        subtitle = stringResource(FXMR.strings.pref_discord_show_timestamp_summary_episode),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = showButtonsPref,
                        title = stringResource(FXMR.strings.pref_discord_show_buttons),
                        subtitle = stringResource(FXMR.strings.pref_discord_show_buttons_summary),
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = showDownloadPref,
                        title = stringResource(FXMR.strings.pref_discord_show_download_button),
                        subtitle = stringResource(FXMR.strings.pref_discord_show_download_button_summary),
                        enabled = showButtons,
                    ),
                    Preference.PreferenceItem.SwitchPreference(
                        preference = showDiscordButtonPref,
                        title = stringResource(FXMR.strings.pref_discord_show_discord_button),
                        subtitle = stringResource(FXMR.strings.pref_discord_show_discord_button_summary),
                        enabled = showButtons,
                    ),
                ),
            ),
            Preference.PreferenceItem.CustomPreference(
                title = stringResource(MR.strings.logout),
                content = {
                    TextPreferenceWidget(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        title = stringResource(MR.strings.logout),
                        icon = Icons.AutoMirrored.Filled.Logout,
                        iconTint = MaterialTheme.colorScheme.error,
                        onPreferenceClick = {
                            enableRpcPref.set(false)
                            connectionsManager.discord.logout()
                            eu.kanade.tachiyomi.data.connections.discord.DiscordRPCService.stop(context, 0L)
                        },
                    )
                },
            ),
        )
    }
}
// FOX <--
