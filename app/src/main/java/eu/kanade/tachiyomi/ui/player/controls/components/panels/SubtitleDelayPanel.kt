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

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.constraintlayout.compose.ConstraintLayout
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.player.components.OutlinedNumericChooser
import eu.kanade.tachiyomi.ui.player.MpvHandle
import eu.kanade.tachiyomi.ui.player.controls.CARDS_MAX_WIDTH
import eu.kanade.tachiyomi.ui.player.controls.panelCardsColors
import eu.kanade.tachiyomi.ui.player.settings.SubtitlePreferences
import kotlinx.coroutines.delay
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.i18n.aniyomi.player_generic_unit_ms
import tachiyomi.i18n.aniyomi.player_sheets_delay_set_as_default
import tachiyomi.i18n.aniyomi.player_sheets_sub_delay_audio_sound_heard
import tachiyomi.i18n.aniyomi.player_sheets_sub_delay_delay
import tachiyomi.i18n.aniyomi.player_sheets_sub_delay_sound_sound_spotted
import tachiyomi.i18n.aniyomi.player_sheets_sub_delay_speed
import tachiyomi.i18n.aniyomi.player_sheets_sub_delay_subtitle_text_seen
import tachiyomi.i18n.aniyomi.player_sheets_sub_delay_subtitle_type_primary
import tachiyomi.i18n.aniyomi.player_sheets_sub_delay_subtitle_type_primary_and_secondary
import tachiyomi.i18n.aniyomi.player_sheets_sub_delay_subtitle_type_secondary
import tachiyomi.i18n.aniyomi.player_sheets_sub_delay_subtitle_voice_heard
import tachiyomi.i18n.aniyomi.player_sheets_sub_delay_title
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import kotlin.math.round
import kotlin.math.roundToInt

@Composable
fun SubtitleDelayPanel(
    mpv: MpvHandle,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val preferences = remember { Injekt.get<SubtitlePreferences>() }

    ConstraintLayout(
        modifier = modifier
            .fillMaxSize()
            .padding(MaterialTheme.padding.medium),
    ) {
        val delayControlCard = createRef()

        var affectedSubtitle by remember { mutableStateOf(SubtitleDelayType.Primary) }
        // FOX --> a timed-out mpv read is null: show the saved values, and write mpv only on a
        // real change (never write the shown values back on open)
        var delay by remember {
            mutableIntStateOf(
                mpv.getPropertyDouble("sub-delay")?.let { (it * 1000).roundToInt() }
                    ?: preferences.subtitlesDelay().get(),
            )
        }
        var secondaryDelay by remember {
            mutableIntStateOf(
                mpv.getPropertyDouble("secondary-sub-delay")?.let { (it * 1000).roundToInt() }
                    ?: preferences.subtitlesSecondaryDelay().get(),
            )
        }
        var speed by remember {
            mutableFloatStateOf(
                mpv.getPropertyDouble("sub-speed")?.toFloat() ?: preferences.subtitlesSpeed().get(),
            )
        }
        fun writeDelay(value: Int) {
            val finalDelay = value / 1000.0
            when (affectedSubtitle) {
                SubtitleDelayType.Primary -> mpv.setPropertyDouble("sub-delay", finalDelay)

                SubtitleDelayType.Secondary -> mpv.setPropertyDouble("secondary-sub-delay", finalDelay)

                else -> {
                    mpv.setPropertyDouble("sub-delay", finalDelay)
                    mpv.setPropertyDouble("secondary-sub-delay", finalDelay)
                }
            }
        }
        fun writeSpeed(value: Float) {
            if (value in 0.1f..1f) mpv.setPropertyDouble("sub-speed", value.toDouble())
        }
        LaunchedEffect(affectedSubtitle) {
            // keep the value the panel already shows when a read comes back unknown
            val secondaryProperty = if (affectedSubtitle == SubtitleDelayType.Both) {
                "sub-delay"
            } else {
                "secondary-sub-delay"
            }
            mpv.getPropertyDouble(secondaryProperty)?.let {
                secondaryDelay = (it * 1000).toInt()
            }
            mpv.getPropertyDouble("sub-delay")?.let {
                delay = (it * 1000).toInt()
            }
        }
        SubtitleDelayCard(
            delay = if (affectedSubtitle == SubtitleDelayType.Secondary) secondaryDelay else delay,
            onDelayChange = {
                if (affectedSubtitle == SubtitleDelayType.Secondary) {
                    secondaryDelay = it
                } else {
                    delay = it
                }
                writeDelay(it)
            },
            speed = speed,
            onSpeedChange = {
                val rounded = round(it * 1000) / 1000f
                speed = rounded
                writeSpeed(rounded)
            },
            affectedSubtitle = affectedSubtitle,
            onTypeChange = { affectedSubtitle = it },
            onApply = {
                preferences.subtitlesDelay().set(delay)
                preferences.subtitlesSecondaryDelay().set(secondaryDelay)
                if (speed in 0.1f..10f) preferences.subtitlesSpeed().set(speed)
            },
            onReset = {
                delay = 0
                secondaryDelay = 0
                speed = 1f
                writeDelay(0)
                writeSpeed(1f)
            },
            // FOX <--
            onClose = onDismissRequest,
            modifier = Modifier.constrainAs(delayControlCard) {
                linkTo(parent.top, parent.bottom, bias = 0.8f)
                end.linkTo(parent.end)
            },
        )
    }
}

@Composable
fun SubtitleDelayCard(
    delay: Int,
    onDelayChange: (Int) -> Unit,
    speed: Float,
    onSpeedChange: (Float) -> Unit,
    affectedSubtitle: SubtitleDelayType,
    onTypeChange: (SubtitleDelayType) -> Unit,
    onApply: () -> Unit,
    onReset: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    DelayCard(
        delay = delay,
        onDelayChange = onDelayChange,
        onApply = onApply,
        onReset = onReset,
        title = {
            SubtitleDelayTitle(
                affectedSubtitle = affectedSubtitle,
                onClose = onClose,
                onTypeChange = onTypeChange,
            )
        },
        extraSettings = {
            when (affectedSubtitle) {
                SubtitleDelayType.Primary -> {
                    OutlinedNumericChooser(
                        label = { Text(stringResource(AYMR.strings.player_sheets_sub_delay_speed)) },
                        value = speed,
                        onChange = onSpeedChange,
                        max = 10f,
                        step = .01f,
                        min = .1f,
                    )
                }

                else -> {}
            }
        },
        delayType = DelayType.Subtitle,
        modifier = modifier,
    )
}

enum class SubtitleDelayType(
    val title: StringResource,
) {
    Primary(AYMR.strings.player_sheets_sub_delay_subtitle_type_primary),
    Secondary(AYMR.strings.player_sheets_sub_delay_subtitle_type_secondary),
    Both(AYMR.strings.player_sheets_sub_delay_subtitle_type_primary_and_secondary),
}

@Suppress("LambdaParameterInRestartableEffect") // Intentional
@Composable
fun DelayCard(
    delay: Int,
    onDelayChange: (Int) -> Unit,
    onApply: () -> Unit,
    onReset: () -> Unit,
    title: @Composable () -> Unit,
    delayType: DelayType,
    modifier: Modifier = Modifier,
    extraSettings: @Composable ColumnScope.() -> Unit = {},
) {
    Card(
        modifier = modifier
            .widthIn(max = CARDS_MAX_WIDTH)
            .animateContentSize(),
        colors = panelCardsColors(),
    ) {
        Column(
            Modifier
                .verticalScroll(rememberScrollState())
                .padding(
                    horizontal = MaterialTheme.padding.medium,
                    vertical = MaterialTheme.padding.small,
                ),
            verticalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
        ) {
            title()
            OutlinedNumericChooser(
                label = { Text(stringResource(AYMR.strings.player_sheets_sub_delay_delay)) },
                value = delay,
                onChange = onDelayChange,
                step = 50,
                min = Int.MIN_VALUE,
                max = Int.MAX_VALUE,
                suffix = { Text(stringResource(AYMR.strings.player_generic_unit_ms)) },
            )
            Column(
                modifier = Modifier.animateContentSize(),
            ) { extraSettings() }
            // true (heard -> spotted), false (spotted -> heard)
            var isDirectionPositive by remember { mutableStateOf<Boolean?>(null) }
            Row(
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
            ) {
                var timerStart by remember { mutableStateOf<Long?>(null) }
                var finalDelay by remember { mutableIntStateOf(delay) }
                var timerWasRunning by remember { mutableStateOf(false) }
                LaunchedEffect(isDirectionPositive) {
                    if (isDirectionPositive == null) {
                        // FOX --> apply only a delay the timer changed: opening the panel must not
                        // write the shown value back to mpv
                        if (timerWasRunning) {
                            timerWasRunning = false
                            onDelayChange(finalDelay)
                        }
                        // FOX <--
                        return@LaunchedEffect
                    }
                    timerWasRunning = true
                    finalDelay = delay
                    timerStart = System.currentTimeMillis()
                    val startingDelay: Int = finalDelay
                    while (isDirectionPositive != null && timerStart != null) {
                        val elapsed = System.currentTimeMillis() - timerStart!!
                        finalDelay = startingDelay + (if (isDirectionPositive!!) elapsed else -elapsed).toInt()
                        // Arbitrary delay of 20ms
                        delay(20)
                    }
                }
                Button(
                    onClick = {
                        isDirectionPositive = if (isDirectionPositive == null) delayType == DelayType.Audio else null
                    },
                    modifier = Modifier.weight(1f),
                    enabled = isDirectionPositive != (delayType == DelayType.Audio),
                ) {
                    Text(
                        stringResource(
                            if (delayType == DelayType.Audio) {
                                AYMR.strings.player_sheets_sub_delay_audio_sound_heard
                            } else {
                                AYMR.strings.player_sheets_sub_delay_subtitle_voice_heard
                            },
                        ),
                    )
                }
                Button(
                    onClick = {
                        isDirectionPositive = if (isDirectionPositive == null) delayType != DelayType.Audio else null
                    },
                    modifier = Modifier.weight(1f),
                    enabled = isDirectionPositive != (delayType == DelayType.Subtitle),
                ) {
                    Text(
                        stringResource(
                            if (delayType == DelayType.Audio) {
                                AYMR.strings.player_sheets_sub_delay_sound_sound_spotted
                            } else {
                                AYMR.strings.player_sheets_sub_delay_subtitle_text_seen
                            },
                        ),
                    )
                }
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.small),
            ) {
                Button(
                    onClick = onApply,
                    modifier = Modifier.weight(1f),
                    enabled = isDirectionPositive == null,
                ) {
                    Text(stringResource(AYMR.strings.player_sheets_delay_set_as_default))
                }
                FilledIconButton(
                    onClick = onReset,
                    enabled = isDirectionPositive == null,
                ) {
                    Icon(Icons.Default.Refresh, null)
                }
            }
        }
    }
}

@Composable
fun SubtitleDelayTitle(
    affectedSubtitle: SubtitleDelayType,
    onClose: () -> Unit,
    onTypeChange: (SubtitleDelayType) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall),
        modifier = modifier.fillMaxWidth(),
    ) {
        Text(
            stringResource(AYMR.strings.player_sheets_sub_delay_title),
            style = MaterialTheme.typography.headlineMedium,
        )
        var showDropDownMenu by remember { mutableStateOf(false) }
        Row(modifier = Modifier.clickable { showDropDownMenu = true }) {
            Text(
                stringResource(affectedSubtitle.title),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                style = MaterialTheme.typography.bodyMedium,
            )
            Icon(Icons.Default.ArrowDropDown, null)
            DropdownMenu(
                expanded = showDropDownMenu,
                onDismissRequest = { showDropDownMenu = false },
            ) {
                SubtitleDelayType.entries.forEach {
                    DropdownMenuItem(
                        text = { Text(stringResource(it.title)) },
                        onClick = {
                            onTypeChange(it)
                            showDropDownMenu = false
                        },
                    )
                }
            }
        }
        Spacer(Modifier.weight(1f))
        IconButton(onClose) {
            Icon(
                Icons.Default.Close,
                null,
                modifier = Modifier.size(32.dp),
            )
        }
    }
}

enum class DelayType {
    Audio,
    Subtitle,
}
