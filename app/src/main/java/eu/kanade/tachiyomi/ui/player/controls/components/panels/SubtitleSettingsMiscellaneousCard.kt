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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AlignVerticalCenter
import androidx.compose.material.icons.filled.EditOff
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import eu.kanade.presentation.player.components.ExpandableCard
import eu.kanade.presentation.player.components.SliderItem
import eu.kanade.presentation.player.components.SwitchPreference
import eu.kanade.tachiyomi.ui.player.MpvHandle
import eu.kanade.tachiyomi.ui.player.SubtitlePlacement
import eu.kanade.tachiyomi.ui.player.controls.CARDS_MAX_WIDTH
import eu.kanade.tachiyomi.ui.player.controls.components.sheets.toFixed
import eu.kanade.tachiyomi.ui.player.controls.panelCardsColors
import eu.kanade.tachiyomi.ui.player.settings.SubtitlePreferences
import kotlinx.coroutines.delay
import tachiyomi.core.common.preference.deleteAndGet
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_reset
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.i18n.aniyomi.player_sheets_sub_misc_title
import tachiyomi.i18n.aniyomi.player_sheets_sub_override_ass
import tachiyomi.i18n.aniyomi.player_sheets_sub_position
import tachiyomi.i18n.aniyomi.player_sheets_sub_scale
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get

// FOX --> a refused main-thread mpv read is retried when mpv is ready or after a short delay
private const val READ_RETRY_ATTEMPTS = 30
private const val READ_RETRY_DELAY_MS = 200L

@Composable
fun SubtitlesMiscellaneousCard(mpv: MpvHandle, modifier: Modifier = Modifier) {
    val preferences = remember { Injekt.get<SubtitlePreferences>() }
    var isExpanded by remember { mutableStateOf(true) }
    ExpandableCard(
        isExpanded,
        title = {
            Row(horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium)) {
                Icon(Icons.Default.Tune, null)
                Text(stringResource(AYMR.strings.player_sheets_sub_misc_title))
            }
        },
        onExpand = { isExpanded = !isExpanded },
        modifier.widthIn(max = CARDS_MAX_WIDTH),
        colors = panelCardsColors(),
    ) {
        Column {
            // FOX --> a main-thread mpv read can time out and return null: keep the saved value,
            // and retry in the effect below when mpv is ready
            val initialOverride = remember { mpv.getPropertyString("sub-ass-override") }
            val initialScale = remember { mpv.getPropertyDouble("sub-scale") }
            val initialPos = remember { mpv.getPropertyInt("sub-pos") }
            var overrideAssSubs by remember {
                mutableStateOf(initialOverride?.let { it == "force" } ?: preferences.overrideSubsASS().get())
            }
            SwitchPreference(
                overrideAssSubs,
                onValueChange = {
                    overrideAssSubs = it
                    preferences.overrideSubsASS().set(it)
                    mpv.setPropertyString("sub-ass-override", if (it) "force" else "scale")
                },
                content = { Text(stringResource(AYMR.strings.player_sheets_sub_override_ass)) },
                modifier = Modifier
                    .fillMaxWidth(),
            )
            // FOX --> a restored backup can hold a tiny scale (0.47): clamp it to a readable minimum
            var subScale by remember {
                mutableStateOf(
                    SubtitlePlacement.clampFontScale(
                        (initialScale ?: preferences.subtitleFontScale().get()).toFloat(),
                    ),
                )
            }
            // FOX --> mpv/libass cuts the text off above 100, so the slider stops at 100
            var subPos by remember {
                mutableStateOf((initialPos ?: preferences.subtitlePos().get()).coerceIn(0, 100))
            }
            LaunchedEffect(Unit) {
                // FOX --> a refused read is null: retry when mpv is ready or after a short delay,
                // and show the real values when they arrive
                if (initialOverride != null && initialScale != null && initialPos != null) {
                    return@LaunchedEffect
                }
                var attempts = 0
                while (attempts < READ_RETRY_ATTEMPTS) {
                    if (mpv.isInitialized) {
                        val overrideRead = mpv.getPropertyString("sub-ass-override")
                        val scaleRead = mpv.getPropertyDouble("sub-scale")
                        val posRead = mpv.getPropertyInt("sub-pos")
                        overrideRead?.let { overrideAssSubs = it == "force" }
                        scaleRead?.let { subScale = SubtitlePlacement.clampFontScale(it.toFloat()) }
                        posRead?.let { subPos = it.coerceIn(0, 100) }
                        if (overrideRead != null && scaleRead != null && posRead != null) {
                            return@LaunchedEffect
                        }
                    }
                    delay(READ_RETRY_DELAY_MS)
                    attempts++
                }
                // FOX <--
            }
            // FOX <--
            SliderItem(
                label = stringResource(AYMR.strings.player_sheets_sub_scale),
                value = subScale,
                valueText = subScale.toFixed(2).toString(),
                onChange = {
                    val scale = SubtitlePlacement.clampFontScale(it)
                    subScale = scale
                    preferences.subtitleFontScale().set(scale)
                    mpv.setPropertyDouble("sub-scale", scale.toDouble())
                },
                max = 5f,
                min = SubtitlePlacement.MIN_FONT_SCALE,
                icon = {
                    Icon(
                        Icons.Default.FormatSize,
                        null,
                    )
                },
            )
            SliderItem(
                label = stringResource(AYMR.strings.player_sheets_sub_position),
                value = subPos,
                valueText = subPos.toString(),
                onChange = {
                    // FOX --> keep the saved position inside the 0..100 range
                    val pos = it.coerceIn(0, 100)
                    subPos = pos
                    preferences.subtitlePos().set(pos)
                    mpv.setPropertyInt("sub-pos", pos)
                },
                max = 100,
                // FOX <--
                icon = {
                    Icon(
                        Icons.Default.AlignVerticalCenter,
                        null,
                    )
                },
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = MaterialTheme.padding.medium, bottom = MaterialTheme.padding.medium),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    onClick = {
                        preferences.subtitlePos().deleteAndGet().let {
                            // FOX --> default 100, clamped like the slider
                            val pos = it.coerceIn(0, 100)
                            subPos = pos
                            mpv.setPropertyInt("sub-pos", pos)
                            // FOX <--
                        }
                        preferences.subtitleFontScale().deleteAndGet().let {
                            // FOX --> reset also lands on the readable minimum, never below it
                            val scale = SubtitlePlacement.clampFontScale(it)
                            subScale = scale
                            mpv.setPropertyDouble("sub-scale", scale.toDouble())
                            // FOX <--
                        }
                        preferences.overrideSubsASS().deleteAndGet().let { overrideAssSubs = it }
                        mpv.setPropertyString("sub-ass-override", "scale") // mpv's default is 'scale'
                    },
                ) {
                    Row {
                        Icon(Icons.Default.EditOff, null)
                        Text(stringResource(MR.strings.action_reset))
                    }
                }
            }
        }
    }
}
