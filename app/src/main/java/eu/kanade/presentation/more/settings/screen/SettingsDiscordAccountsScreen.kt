// FOX --> Discord account list, ported from Anikku (Apache-2.0)
package eu.kanade.presentation.more.settings.screen

import android.os.SystemClock
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import cafe.adriel.voyager.core.model.StateScreenModel
import cafe.adriel.voyager.core.model.rememberScreenModel
import cafe.adriel.voyager.core.model.screenModelScope
import cafe.adriel.voyager.core.screen.Screen
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import coil3.compose.AsyncImage
import eu.kanade.domain.connections.service.ConnectionsPreferences
import eu.kanade.presentation.components.AppBar
import eu.kanade.tachiyomi.data.connections.ConnectionsManager
import eu.kanade.tachiyomi.data.connections.discord.DiscordAccount
import eu.kanade.tachiyomi.ui.setting.connections.DiscordLoginScreen
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_add
import tachiyomi.i18n.action_cancel
import tachiyomi.i18n.action_delete
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.i18n.aniyomi.delete_confirmation
import tachiyomi.i18n.fox.FXMR
import tachiyomi.i18n.fox.active_account
import tachiyomi.i18n.fox.discord_accounts
import tachiyomi.i18n.fox.no_accounts_found
import tachiyomi.presentation.core.components.material.Scaffold
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

object DiscordAccountsScreen : Screen {
    @Suppress("unused")
    private fun readResolve(): Any = DiscordAccountsScreen

    @Composable
    override fun Content() {
        val screenModel = rememberScreenModel { DiscordAccountsScreenModel() }
        val navigator = LocalNavigator.currentOrThrow
        val state by screenModel.state.collectAsState()
        val context = LocalContext.current
        var accountToRemove by remember { mutableStateOf<DiscordAccount?>(null) }
        var dialogClosedAt by remember { mutableLongStateOf(0L) }

        Scaffold(
            topBar = {
                AppBar(
                    title = stringResource(FXMR.strings.discord_accounts),
                    navigateUp = navigator::pop,
                    actions = {
                        IconButton(onClick = { navigator.push(DiscordLoginScreen()) }) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = stringResource(MR.strings.action_add),
                            )
                        }
                    },
                )
            },
        ) { paddingValues ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
            ) {
                when {
                    state.isLoading -> CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))

                    state.accounts.isEmpty() -> Text(
                        text = stringResource(FXMR.strings.no_accounts_found),
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(16.dp),
                    )

                    else -> LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(16.dp),
                    ) {
                        items(state.accounts, key = { it.id }) { account ->
                            DiscordAccountItem(
                                account = account,
                                onRemove = { accountToRemove = account },
                                onSetActive = {
                                    if (SystemClock.uptimeMillis() - dialogClosedAt > 500L) {
                                        screenModel.setActiveAccount(account.id, context)
                                    }
                                },
                            )
                        }
                    }
                }
            }
        }

        accountToRemove?.let { account ->
            AlertDialog(
                onDismissRequest = {
                    accountToRemove = null
                    dialogClosedAt = SystemClock.uptimeMillis()
                },
                text = { Text(stringResource(AYMR.strings.delete_confirmation, account.username)) },
                confirmButton = {
                    TextButton(
                        onClick = {
                            screenModel.removeAccount(account.id, context)
                            accountToRemove = null
                            dialogClosedAt = SystemClock.uptimeMillis()
                        },
                    ) {
                        Text(stringResource(MR.strings.action_delete))
                    }
                },
                dismissButton = {
                    TextButton(onClick = { accountToRemove = null }) {
                        Text(stringResource(MR.strings.action_cancel))
                    }
                },
            )
        }

        LaunchedEffect(Unit) {
            screenModel.refreshAccounts()
        }
    }
}

data class DiscordAccountsScreenState(
    val accounts: List<DiscordAccount> = emptyList(),
    val isLoading: Boolean = false,
)

class DiscordAccountsScreenModel : StateScreenModel<DiscordAccountsScreenState>(DiscordAccountsScreenState()) {
    private val discord = Injekt.get<ConnectionsManager>().discord
    private val connectionsPreferences = Injekt.get<ConnectionsPreferences>()

    init {
        screenModelScope.launch {
            connectionsPreferences.discordAccounts().changes().collect { loadAccounts() }
        }
        loadAccounts()
    }

    private fun loadAccounts() {
        screenModelScope.launch {
            mutableState.update { it.copy(isLoading = true) }
            val accounts = runCatching { discord.getAccounts() }.getOrDefault(emptyList())
            mutableState.update { it.copy(accounts = accounts, isLoading = false) }
        }
    }

    fun refreshAccounts() = loadAccounts()

    fun removeAccount(accountId: String, context: android.content.Context) {
        screenModelScope.launch {
            runCatching {
                if (discord.removeAccount(accountId)) discord.restartRichPresence(context)
            }
            loadAccounts()
        }
    }

    fun setActiveAccount(accountId: String, context: android.content.Context) {
        screenModelScope.launch {
            runCatching {
                discord.setActiveAccount(accountId)
                discord.restartRichPresence(context)
            }
            loadAccounts()
        }
    }
}

@Composable
private fun DiscordAccountItem(
    account: DiscordAccount,
    onRemove: () -> Unit,
    onSetActive: () -> Unit,
) {
    Card(
        onClick = onSetActive,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                model = account.avatarUrl,
                contentDescription = null,
                modifier = Modifier.size(40.dp),
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp),
            ) {
                Text(
                    text = account.username,
                    style = MaterialTheme.typography.titleMedium,
                )
                if (account.isActive) {
                    Text(
                        text = stringResource(FXMR.strings.active_account),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            IconButton(onClick = onRemove) {
                Icon(
                    imageVector = Icons.Default.Delete,
                    contentDescription = stringResource(MR.strings.action_delete),
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}
// FOX <--
