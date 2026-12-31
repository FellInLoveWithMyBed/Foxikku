/*
 * Copyright 2024 Abdallah Mehiz
 * https://github.com/abdallahmehiz/mpvKt
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package eu.kanade.tachiyomi.ui.player.controls.components.panels

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BorderColor
import androidx.compose.material.icons.filled.FormatColorFill
import androidx.compose.material.icons.filled.FormatColorReset
import androidx.compose.material.icons.filled.FormatColorText
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.core.graphics.alpha
import androidx.core.graphics.blue
import androidx.core.graphics.green
import androidx.core.graphics.red
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.player.components.ExpandableCard
import eu.kanade.presentation.player.components.TintedSliderItem
import eu.kanade.tachiyomi.ui.player.MpvHandle
import eu.kanade.tachiyomi.ui.player.controls.CARDS_MAX_WIDTH
import eu.kanade.tachiyomi.ui.player.controls.panelCardsColors
import eu.kanade.tachiyomi.ui.player.settings.SubtitlePreferences
import kotlinx.coroutines.delay
import tachiyomi.core.common.preference.Preference
import tachiyomi.core.common.preference.deleteAndGet
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_reset
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.i18n.aniyomi.player_sheets_sub_color_alpha
import tachiyomi.i18n.aniyomi.player_sheets_sub_color_blue
import tachiyomi.i18n.aniyomi.player_sheets_sub_color_green
import tachiyomi.i18n.aniyomi.player_sheets_sub_color_red
import tachiyomi.i18n.aniyomi.player_sheets_sub_colors_title
import tachiyomi.i18n.aniyomi.player_sheets_subtitles_color_background
import tachiyomi.i18n.aniyomi.player_sheets_subtitles_color_border
import tachiyomi.i18n.aniyomi.player_sheets_subtitles_color_text
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

@Composable
fun SubtitleSettingsColorsCard(
    mpv: MpvHandle,
    modifier: Modifier = Modifier,
) {
    val preferences = remember { Injekt.get<SubtitlePreferences>() }
    var isExpanded by remember { mutableStateOf(true) }
    ExpandableCard(
        isExpanded = isExpanded,
        onExpand = { isExpanded = !isExpanded },
        title = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium),
            ) {
                Icon(Icons.Default.Palette, null)
                Text(stringResource(AYMR.strings.player_sheets_sub_colors_title))
            }
        },
        modifier = modifier.widthIn(max = CARDS_MAX_WIDTH),
        colors = panelCardsColors(),
    ) {
        Column {
            var currentColorType by remember { mutableStateOf(SubColorType.Text) }
            // FOX --> a timed-out mpv read is null: show the saved colour, not a crash
            var currentColor by remember {
                mutableIntStateOf(
                    readCurrentMPVColor(currentColorType, mpv)
                        ?: currentColorType.preference(preferences).get(),
                )
            }
            LaunchedEffect(currentColorType) {
                // FOX --> a refused read is null: retry when mpv is ready or after a short delay,
                // and show the real colour when it arrives
                var attempts = 0
                while (attempts < READ_RETRY_ATTEMPTS) {
                    if (mpv.isInitialized) {
                        val read = readCurrentMPVColor(currentColorType, mpv)
                        if (read != null) {
                            currentColor = read
                            return@LaunchedEffect
                        }
                    }
                    delay(READ_RETRY_DELAY_MS)
                    attempts++
                }
                // FOX <--
            }
            // FOX <--
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = MaterialTheme.padding.extraSmall, end = MaterialTheme.padding.medium),
            ) {
                SubColorType.entries.forEach { type ->
                    IconToggleButton(
                        checked = currentColorType == type,
                        onCheckedChange = { currentColorType = type },
                    ) {
                        Icon(
                            when (type) {
                                SubColorType.Text -> Icons.Default.FormatColorText
                                SubColorType.Border -> Icons.Default.BorderColor
                                SubColorType.Background -> Icons.Default.FormatColorFill
                            },
                            null,
                        )
                    }
                }
                Text(stringResource(currentColorType.titleRes))
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = {
                        resetColors(preferences, currentColorType, mpv)
                        // FOX --> fall back to the reset preference value when the read is not known yet
                        currentColor = readCurrentMPVColor(currentColorType, mpv)
                            ?: currentColorType.preference(preferences).get()
                        // FOX <--
                    },
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.FormatColorReset, null)
                        Text(stringResource(MR.strings.action_reset))
                    }
                }
            }
            SubtitlesColorPicker(
                currentColor,
                onColorChange = {
                    currentColor = it
                    currentColorType.preference(preferences).set(it)
                    mpv.setPropertyString(currentColorType.property, it.toColorHexString())
                },
            )
        }
    }
}

fun Int.copyAsArgb(
    alpha: Int = this.alpha,
    red: Int = this.red,
    green: Int = this.green,
    blue: Int = this.blue,
) = (alpha shl 24) or (red shl 16) or (green shl 8) or blue

@OptIn(ExperimentalStdlibApi::class)
fun Int.toColorHexString() = "#" + this.toHexString().uppercase()

enum class SubColorType(
    val titleRes: StringResource,
    val property: String,
    val preference: (SubtitlePreferences) -> Preference<Int>,
) {
    Text(
        AYMR.strings.player_sheets_subtitles_color_text,
        "sub-color",
        preference = SubtitlePreferences::textColorSubtitles,
    ),
    Border(
        AYMR.strings.player_sheets_subtitles_color_border,
        "sub-border-color",
        preference = SubtitlePreferences::borderColorSubtitles,
    ),
    Background(
        AYMR.strings.player_sheets_subtitles_color_background,
        "sub-back-color",
        preference = SubtitlePreferences::backgroundColorSubtitles,
    ),
}

fun resetColors(preferences: SubtitlePreferences, type: SubColorType, mpv: MpvHandle) {
    when (type) {
        SubColorType.Text -> {
            mpv.setPropertyString("sub-color", preferences.textColorSubtitles().deleteAndGet().toColorHexString())
        }

        SubColorType.Border -> {
            mpv.setPropertyString(
                "sub-border-color",
                preferences.borderColorSubtitles().deleteAndGet().toColorHexString(),
            )
        }

        SubColorType.Background -> {
            mpv.setPropertyString(
                "sub-back-color",
                preferences.backgroundColorSubtitles().deleteAndGet().toColorHexString(),
            )
        }
    }
}

// FOX --> a refused main-thread mpv read is retried when mpv is ready or after a short delay
private const val READ_RETRY_ATTEMPTS = 30
private const val READ_RETRY_DELAY_MS = 200L

// FOX --> a timed-out mpv read is null: return null instead of crashing with !!
fun readCurrentMPVColor(colorType: SubColorType, mpv: MpvHandle): Int? =
    mpv.getPropertyString(colorType.property)?.let {
        runCatching { android.graphics.Color.parseColor(it.uppercase()) }.getOrNull()
    }
// FOX <--

@Composable
fun SubtitlesColorPicker(
    color: Int,
    onColorChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(modifier) {
        TintedSliderItem(
            stringResource(AYMR.strings.player_sheets_sub_color_red),
            color.red,
            color.red.toString(),
            onChange = { onColorChange(color.copyAsArgb(red = it)) },
            max = 255,
            tint = Color.Red,
        )

        TintedSliderItem(
            stringResource(AYMR.strings.player_sheets_sub_color_green),
            color.green,
            color.green.toString(),
            onChange = { onColorChange(color.copyAsArgb(green = it)) },
            max = 255,
            tint = Color.Green,
        )

        TintedSliderItem(
            stringResource(AYMR.strings.player_sheets_sub_color_blue),
            color.blue,
            color.blue.toString(),
            onChange = { onColorChange(color.copyAsArgb(blue = it)) },
            max = 255,
            tint = Color.Blue,
        )

        TintedSliderItem(
            stringResource(AYMR.strings.player_sheets_sub_color_alpha),
            color.alpha,
            color.alpha.toString(),
            onChange = { onColorChange(color.copyAsArgb(alpha = it)) },
            max = 255,
            tint = Color.White,
        )
    }
}
