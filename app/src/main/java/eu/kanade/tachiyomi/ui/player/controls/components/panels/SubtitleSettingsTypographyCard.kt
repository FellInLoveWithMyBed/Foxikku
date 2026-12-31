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

import android.annotation.SuppressLint
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BorderColor
import androidx.compose.material.icons.filled.BorderStyle
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FormatBold
import androidx.compose.material.icons.filled.FormatClear
import androidx.compose.material.icons.filled.FormatColorText
import androidx.compose.material.icons.filled.FormatItalic
import androidx.compose.material.icons.filled.FormatSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.yubyf.truetypeparser.TTFFile
import dev.icerock.moko.resources.StringResource
import eu.kanade.presentation.components.DropdownMenu
import eu.kanade.presentation.player.components.ExpandableCard
import eu.kanade.presentation.player.components.ExposedTextDropDownMenu
import eu.kanade.presentation.player.components.SliderItem
import eu.kanade.tachiyomi.R
import eu.kanade.tachiyomi.ui.player.MpvHandle
import eu.kanade.tachiyomi.ui.player.SubtitlePlacement
import eu.kanade.tachiyomi.ui.player.controls.CARDS_MAX_WIDTH
import eu.kanade.tachiyomi.ui.player.controls.panelCardsColors
import eu.kanade.tachiyomi.ui.player.settings.SubtitleJustification
import eu.kanade.tachiyomi.ui.player.settings.SubtitlePreferences
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext
import tachiyomi.core.common.preference.deleteAndGet
import tachiyomi.domain.storage.service.StorageManager
import tachiyomi.i18n.MR
import tachiyomi.i18n.action_reset
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.i18n.aniyomi.player_sheets_sub_typography_border_size
import tachiyomi.i18n.aniyomi.player_sheets_sub_typography_border_style
import tachiyomi.i18n.aniyomi.player_sheets_sub_typography_font
import tachiyomi.i18n.aniyomi.player_sheets_sub_typography_font_size
import tachiyomi.i18n.aniyomi.player_sheets_sub_typography_title
import tachiyomi.i18n.aniyomi.player_sheets_subtitles_border_style_background_box
import tachiyomi.i18n.aniyomi.player_sheets_subtitles_border_style_opaque_box
import tachiyomi.i18n.aniyomi.player_sheets_subtitles_border_style_outline_and_shadow
import tachiyomi.i18n.aniyomi.player_sheets_subtitles_shadow_offset
import tachiyomi.presentation.core.components.material.padding
import tachiyomi.presentation.core.i18n.stringResource
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.io.File

@SuppressLint("MutableCollectionMutableState")
@Composable
fun SubtitleSettingsTypographyCard(
    mpv: MpvHandle,
    modifier: Modifier = Modifier,
) {
    val preferences = remember { Injekt.get<SubtitlePreferences>() }
    val storageManager = remember { Injekt.get<StorageManager>() }
    var isExpanded by remember { mutableStateOf(true) }

    val fontsDir = storageManager.getFontsDirectory()
    var fontsLoadingIndicator: (@Composable () -> Unit)? by remember {
        val indicator: (@Composable () -> Unit) = {
            CircularProgressIndicator(Modifier.size(32.dp))
        }
        mutableStateOf(indicator)
    }
    // FOX --> include system fonts (Anikku v0.2.1)
    // A new list is assigned on each change: changing a list in place does not recompose the card,
    // so the font drop-down kept the old list when the switch was turned off or on.
    var fonts by remember { mutableStateOf(listOf(preferences.subtitleFont().defaultValue())) }
    LaunchedEffect(Unit) {
        preferences.subtitleSystemFonts.changes().collectLatest { includeSystemFonts ->
            val fontFamilies = withContext(Dispatchers.IO) {
                val families = mutableListOf(preferences.subtitleFont().defaultValue())
                fontsDir?.listFiles()?.filter { file ->
                    file.name?.lowercase()?.matches(FONT_EXTENSION_REGEX) == true
                }?.mapNotNull {
                    runCatching {
                        it.openInputStream().use { s -> TTFFile.open(s) }.families.values.first()
                    }.getOrNull()
                }?.let { families.addAll(it) }
                if (includeSystemFonts) {
                    SYSTEM_FONT_DIRECTORIES.forEach { directory ->
                        File(directory).listFiles()?.filter { file ->
                            file.isFile && file.name.lowercase().matches(FONT_EXTENSION_REGEX)
                        }?.forEach { file ->
                            runCatching {
                                file.inputStream().use { s -> TTFFile.open(s) }.families.values.first()
                            }.getOrNull()?.let(families::add)
                        }
                    }
                }
                families.distinct()
            }
            fonts = fontFamilies
            fontsLoadingIndicator = null
        }
    }
    // FOX <--

    ExpandableCard(
        isExpanded = isExpanded,
        onExpand = { isExpanded = !isExpanded },
        title = {
            Row(
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium),
            ) {
                Icon(Icons.Default.FormatColorText, null)
                Text(stringResource(AYMR.strings.player_sheets_sub_typography_title))
            }
        },
        modifier = modifier.widthIn(max = CARDS_MAX_WIDTH),
        colors = panelCardsColors(),
    ) {
        Column {
            // FOX --> a main-thread mpv read can time out and return null: keep the saved value,
            // and retry in the effect below when mpv is ready
            val initialBold = remember { mpv.getPropertyBoolean("sub-bold") }
            val initialItalic = remember { mpv.getPropertyBoolean("sub-italic") }
            val initialJustify = remember { mpv.getPropertyString("sub-justify") }
            val initialFont = remember { mpv.getPropertyString("sub-font") }
            val initialFontSize = remember { mpv.getPropertyInt("sub-font-size") }
            val initialBorderStyle = remember { mpv.getPropertyString("sub-border-style") }
            val initialBorderSize = remember { mpv.getPropertyInt("sub-border-size") }
            val initialShadowOffset = remember { mpv.getPropertyInt("sub-shadow-offset") }
            var isBold by remember { mutableStateOf(initialBold ?: preferences.boldSubtitles().get()) }
            var isItalic by remember { mutableStateOf(initialItalic ?: preferences.italicSubtitles().get()) }
            var justify by remember {
                mutableStateOf(
                    SubtitleJustification.entries.firstOrNull { it.value == initialJustify }
                        ?: preferences.subtitleJustification().get(),
                )
            }
            var font by remember { mutableStateOf(initialFont ?: preferences.subtitleFont().get()) }
            // FOX --> a restored backup can hold a tiny font size (10): clamp it to a readable minimum
            var fontSize by remember {
                mutableStateOf(
                    SubtitlePlacement.clampFontSize(initialFontSize ?: preferences.subtitleFontSize().get()),
                )
            }
            var borderStyle by remember {
                mutableStateOf(
                    SubtitlesBorderStyle.entries.firstOrNull { it.value == initialBorderStyle }
                        ?: preferences.borderStyleSubtitles().get(),
                )
            }
            var borderSize by remember {
                mutableStateOf(initialBorderSize ?: preferences.subtitleBorderSize().get())
            }
            var shadowOffset by remember {
                mutableStateOf(initialShadowOffset ?: preferences.shadowOffsetSubtitles().get())
            }
            LaunchedEffect(Unit) {
                // FOX --> a refused read is null: retry when mpv is ready or after a short delay,
                // and show the real values when they arrive
                val allReadsKnown = initialBold != null && initialItalic != null && initialJustify != null &&
                    initialFont != null && initialFontSize != null && initialBorderStyle != null &&
                    initialBorderSize != null && initialShadowOffset != null
                if (allReadsKnown) return@LaunchedEffect
                var attempts = 0
                while (attempts < READ_RETRY_ATTEMPTS) {
                    if (mpv.isInitialized) {
                        val bold = mpv.getPropertyBoolean("sub-bold")
                        val italic = mpv.getPropertyBoolean("sub-italic")
                        val justifyRead = mpv.getPropertyString("sub-justify")
                        val fontRead = mpv.getPropertyString("sub-font")
                        val fontSizeRead = mpv.getPropertyInt("sub-font-size")
                        val borderStyleRead = mpv.getPropertyString("sub-border-style")
                        val borderSizeRead = mpv.getPropertyInt("sub-border-size")
                        val shadowRead = mpv.getPropertyInt("sub-shadow-offset")
                        bold?.let { isBold = it }
                        italic?.let { isItalic = it }
                        justifyRead?.let { value ->
                            SubtitleJustification.entries.firstOrNull { it.value == value }?.let { justify = it }
                        }
                        fontRead?.let { font = it }
                        fontSizeRead?.let { fontSize = SubtitlePlacement.clampFontSize(it) }
                        borderStyleRead?.let { value ->
                            SubtitlesBorderStyle.entries.firstOrNull { it.value == value }?.let { borderStyle = it }
                        }
                        borderSizeRead?.let { borderSize = it }
                        shadowRead?.let { shadowOffset = it }
                        if (bold != null && italic != null && justifyRead != null && fontRead != null &&
                            fontSizeRead != null && borderStyleRead != null && borderSizeRead != null &&
                            shadowRead != null
                        ) {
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
                Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(start = MaterialTheme.padding.extraSmall, end = MaterialTheme.padding.medium),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconToggleButton(
                    checked = isBold,
                    onCheckedChange = {
                        isBold = it
                        preferences.boldSubtitles().set(it)
                        mpv.setPropertyBoolean("sub-bold", it)
                    },
                ) {
                    Icon(
                        Icons.Default.FormatBold,
                        null,
                        modifier = Modifier.size(32.dp),
                    )
                }
                IconToggleButton(
                    checked = isItalic,
                    onCheckedChange = {
                        isItalic = it
                        preferences.italicSubtitles().set(it)
                        mpv.setPropertyBoolean("sub-italic", it)
                    },
                ) {
                    Icon(
                        Icons.Default.FormatItalic,
                        null,
                        modifier = Modifier.size(32.dp),
                    )
                }
                SubtitleJustification.entries.minus(SubtitleJustification.Auto).forEach { justification ->
                    IconToggleButton(
                        checked = justify == justification,
                        onCheckedChange = {
                            justify = justification
                            mpv.setPropertyBoolean("sub-ass-justify", it)
                            if (it) {
                                preferences.subtitleJustification().set(justification)
                                mpv.setPropertyString("sub-justify", justification.value)
                            } else {
                                preferences.subtitleJustification().set(SubtitleJustification.Auto)
                                mpv.setPropertyString("sub-justify", SubtitleJustification.Auto.value)
                            }
                        },
                    ) {
                        Icon(justification.icon, null)
                    }
                }
                Spacer(Modifier.weight(1f))
                TextButton(onClick = {
                    resetTypography(preferences, mpv)
                    // FOX --> reset writes the default preferences to mpv: show those, no extra mpv reads
                    isBold = preferences.boldSubtitles().get()
                    isItalic = preferences.italicSubtitles().get()
                    justify = preferences.subtitleJustification().get()
                    font = preferences.subtitleFont().get()
                    fontSize = SubtitlePlacement.clampFontSize(preferences.subtitleFontSize().get())
                    borderStyle = preferences.borderStyleSubtitles().get()
                    borderSize = preferences.subtitleBorderSize().get()
                    shadowOffset = preferences.shadowOffsetSubtitles().get()
                    // FOX <--
                }) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.extraSmall),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(Icons.Default.FormatClear, null)
                        Text(stringResource(MR.strings.action_reset))
                    }
                }
            }
            Row(
                modifier = Modifier.padding(horizontal = MaterialTheme.padding.medium),
                horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.medium),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    painterResource(R.drawable.outline_brand_family_24),
                    null,
                    modifier = Modifier.size(32.dp),
                )
                ExposedTextDropDownMenu(
                    selectedValue = font,
                    options = fonts.toImmutableList(),
                    label = stringResource(AYMR.strings.player_sheets_sub_typography_font),
                    onValueChangedEvent = {
                        font = it
                        preferences.subtitleFont().set(it)
                        mpv.setPropertyString("sub-font", it)
                    },
                    leadingIcon = fontsLoadingIndicator,
                )
            }
            SliderItem(
                label = stringResource(AYMR.strings.player_sheets_sub_typography_font_size),
                max = SubtitlePlacement.MAX_FONT_SIZE,
                // FOX --> the slider stops at the readable minimum
                min = SubtitlePlacement.MIN_FONT_SIZE,
                value = fontSize,
                valueText = fontSize.toString(),
                onChange = {
                    val size = SubtitlePlacement.clampFontSize(it)
                    fontSize = size
                    preferences.subtitleFontSize().set(size)
                    mpv.setPropertyInt("sub-font-size", size)
                },
                // FOX <--
            ) {
                Icon(Icons.Default.FormatSize, null)
            }

            var selectingBorderStyle by remember { mutableStateOf(false) }
            Box {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(
                            onClick = {
                                selectingBorderStyle = !selectingBorderStyle
                            },
                        )
                        .padding(
                            horizontal = MaterialTheme.padding.medium,
                            vertical = MaterialTheme.padding.small,
                        ),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(MaterialTheme.padding.large),
                ) {
                    Icon(Icons.Default.BorderStyle, null)
                    Column {
                        Text(
                            text = stringResource(AYMR.strings.player_sheets_sub_typography_border_style),
                            style = MaterialTheme.typography.bodyLarge,
                        )
                        Text(
                            text = stringResource(borderStyle.titleRes),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                }
                DropdownMenu(expanded = selectingBorderStyle, onDismissRequest = { selectingBorderStyle = false }) {
                    SubtitlesBorderStyle.entries.map {
                        DropdownMenuItem(
                            text = { Text(stringResource(it.titleRes)) },
                            onClick = {
                                borderStyle = it
                                preferences.borderStyleSubtitles().set(it)
                                mpv.setPropertyString("sub-border-style", it.value)
                                selectingBorderStyle = false
                            },
                            trailingIcon = {
                                if (borderStyle == it) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                    )
                                }
                            },
                        )
                    }
                }
            }
            SliderItem(
                stringResource(AYMR.strings.player_sheets_sub_typography_border_size),
                value = borderSize,
                valueText = borderSize.toString(),
                onChange = {
                    borderSize = it
                    preferences.subtitleBorderSize().set(it)
                    mpv.setPropertyInt("sub-border-size", it)
                },
                max = 100,
                icon = { Icon(Icons.Default.BorderColor, null) },
            )
            SliderItem(
                stringResource(AYMR.strings.player_sheets_subtitles_shadow_offset),
                value = shadowOffset,
                valueText = shadowOffset.toString(),
                onChange = {
                    shadowOffset = it
                    preferences.shadowOffsetSubtitles().set(it)
                    mpv.setPropertyInt("sub-shadow-offset", it)
                },
                max = 100,
                icon = { Icon(painterResource(R.drawable.sharp_shadow_24), null) },
            )
        }
    }
}

// FOX --> a refused main-thread mpv read is retried when mpv is ready or after a short delay
private const val READ_RETRY_ATTEMPTS = 30
private const val READ_RETRY_DELAY_MS = 200L

private val FONT_EXTENSION_REGEX = Regex(""".*\.[ot]tf${'$'}""")

// FOX --> system font folders (Anikku v0.2.1)
private val SYSTEM_FONT_DIRECTORIES = listOf("/system/fonts/", "/product/fonts/")
// FOX <--

fun resetTypography(preferences: SubtitlePreferences, mpv: MpvHandle) {
    mpv.setPropertyBoolean("sub-bold", preferences.boldSubtitles().deleteAndGet())
    mpv.setPropertyBoolean("sub-italic", preferences.italicSubtitles().deleteAndGet())
    mpv.setPropertyBoolean("sub-ass-justify", preferences.overrideSubsASS().deleteAndGet())
    mpv.setPropertyString("sub-justify", preferences.subtitleJustification().deleteAndGet().value)
    mpv.setPropertyString("sub-font", preferences.subtitleFont().deleteAndGet())
    // FOX --> reset also lands on the readable minimum, never below it
    mpv.setPropertyInt("sub-font-size", SubtitlePlacement.clampFontSize(preferences.subtitleFontSize().deleteAndGet()))
    mpv.setPropertyInt("sub-border-size", preferences.subtitleBorderSize().deleteAndGet())
    mpv.setPropertyInt("sub-shadow-offset", preferences.shadowOffsetSubtitles().deleteAndGet())
    mpv.setPropertyString("sub-border-style", preferences.borderStyleSubtitles().deleteAndGet().value)
}

enum class SubtitlesBorderStyle(
    val value: String,
    val titleRes: StringResource,
) {
    OutlineAndShadow("outline-and-shadow", AYMR.strings.player_sheets_subtitles_border_style_outline_and_shadow),
    OpaqueBox("opaque-box", AYMR.strings.player_sheets_subtitles_border_style_opaque_box),
    BackgroundBox("background-box", AYMR.strings.player_sheets_subtitles_border_style_background_box),
}
