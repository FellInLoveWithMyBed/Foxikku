// FOX --> Custom manga info edit dialog, ported from Komikku (EditMangaDialog).
package eu.kanade.presentation.entries.manga.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import eu.kanade.tachiyomi.source.model.SManga
import tachiyomi.domain.entries.manga.model.CustomMangaInfo
import tachiyomi.domain.entries.manga.model.Manga
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_cancel
import tachiyomi.i18n.action_save
import tachiyomi.i18n.artist
import tachiyomi.i18n.author
import tachiyomi.i18n.cancelled
import tachiyomi.i18n.completed
import tachiyomi.i18n.fox.FXMR
import tachiyomi.i18n.fox.action_edit_info
import tachiyomi.i18n.fox.edit_info_description
import tachiyomi.i18n.fox.edit_info_reset
import tachiyomi.i18n.fox.edit_info_tags
import tachiyomi.i18n.fox.edit_info_thumbnail_url
import tachiyomi.i18n.label_default
import tachiyomi.i18n.licensed
import tachiyomi.i18n.on_hiatus
import tachiyomi.i18n.ongoing
import tachiyomi.i18n.publishing_finished
import tachiyomi.i18n.status
import tachiyomi.i18n.title
import tachiyomi.presentation.core.i18n.stringResource

@Composable
fun EditMangaDialog(
    manga: Manga,
    onDismissRequest: () -> Unit,
    onSave: (CustomMangaInfo) -> Unit,
    onReset: () -> Unit,
) {
    var title by rememberSaveable { mutableStateOf(manga.title) }
    var author by rememberSaveable { mutableStateOf(manga.author.orEmpty()) }
    var artist by rememberSaveable { mutableStateOf(manga.artist.orEmpty()) }
    var thumbnailUrl by rememberSaveable { mutableStateOf(manga.thumbnailUrl.orEmpty()) }
    var description by rememberSaveable { mutableStateOf(manga.description.orEmpty()) }
    var tags by rememberSaveable { mutableStateOf(manga.genre.orEmpty().joinToString(", ")) }
    var status by rememberSaveable {
        mutableStateOf<Long?>(manga.status.takeIf { it != manga.ogStatus })
    }

    AlertDialog(
        onDismissRequest = onDismissRequest,
        title = { Text(text = stringResource(FXMR.strings.action_edit_info)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(text = stringResource(MR.strings.title)) },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = author,
                    onValueChange = { author = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(text = stringResource(MR.strings.author)) },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = artist,
                    onValueChange = { artist = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(text = stringResource(MR.strings.artist)) },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = thumbnailUrl,
                    onValueChange = { thumbnailUrl = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(text = stringResource(FXMR.strings.edit_info_thumbnail_url)) },
                    singleLine = true,
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(text = stringResource(FXMR.strings.edit_info_description)) },
                )
                OutlinedTextField(
                    value = tags,
                    onValueChange = { tags = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(text = stringResource(FXMR.strings.edit_info_tags)) },
                    singleLine = true,
                )
                Text(text = stringResource(MR.strings.status))
                // FOX --> FlowRow: seven chips do not fit in one Row on a phone, so the last ones were off screen.
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val statusOptions = listOf(
                        null to MR.strings.label_default,
                        SManga.ONGOING.toLong() to MR.strings.ongoing,
                        SManga.COMPLETED.toLong() to MR.strings.completed,
                        SManga.LICENSED.toLong() to MR.strings.licensed,
                        SManga.PUBLISHING_FINISHED.toLong() to MR.strings.publishing_finished,
                        SManga.CANCELLED.toLong() to MR.strings.cancelled,
                        SManga.ON_HIATUS.toLong() to MR.strings.on_hiatus,
                    )
                    statusOptions.forEach { (value, label) ->
                        FilterChip(
                            selected = status == value,
                            onClick = { status = value },
                            label = { Text(text = stringResource(label)) },
                        )
                    }
                }
                TextButton(onClick = onReset) {
                    Text(text = stringResource(FXMR.strings.edit_info_reset))
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val newTitle = title.trim().takeIf { it.isNotEmpty() && it != manga.ogTitle }
                    val newAuthor = author.trim().takeIf { it.isNotEmpty() && it != manga.ogAuthor }
                    val newArtist = artist.trim().takeIf { it.isNotEmpty() && it != manga.ogArtist }
                    val newThumbnailUrl = thumbnailUrl.trim()
                        .takeIf { it.isNotEmpty() && it != manga.ogThumbnailUrl }
                    val newDescription = description.trim().takeIf { it.isNotEmpty() && it != manga.ogDescription }
                    val newGenre = tags.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                        .takeIf { it.isNotEmpty() && it != manga.ogGenre }
                    onSave(
                        CustomMangaInfo(
                            id = manga.id,
                            title = newTitle,
                            author = newAuthor,
                            artist = newArtist,
                            thumbnailUrl = newThumbnailUrl,
                            description = newDescription,
                            genre = newGenre,
                            status = status,
                        ),
                    )
                },
            ) {
                Text(text = stringResource(MR.strings.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismissRequest) {
                Text(text = stringResource(MR.strings.action_cancel))
            }
        },
    )
}
// FOX <--
