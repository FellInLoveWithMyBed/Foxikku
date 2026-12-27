package eu.kanade.presentation.more.settings.screen

import android.app.Activity
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import cafe.adriel.voyager.navigator.LocalNavigator
import cafe.adriel.voyager.navigator.currentOrThrow
import com.materialkolor.PaletteStyle
import eu.kanade.domain.ui.UiPreferences
import eu.kanade.domain.ui.model.AppTheme
import eu.kanade.domain.ui.model.NavStyle
import eu.kanade.domain.ui.model.StartScreen
import eu.kanade.domain.ui.model.TabletUiMode
import eu.kanade.domain.ui.model.ThemeMode
import eu.kanade.domain.ui.model.setAppCompatDelegateThemeMode
import eu.kanade.presentation.more.settings.Preference
import eu.kanade.presentation.more.settings.screen.appearance.AppCustomThemeColorPickerScreen
import eu.kanade.presentation.more.settings.screen.appearance.AppLanguageScreen
import eu.kanade.presentation.more.settings.widget.AppThemeModePreferenceWidget
import eu.kanade.presentation.more.settings.widget.AppThemePreferenceWidget
import eu.kanade.tachiyomi.util.system.toast
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableMap
import tachiyomi.core.common.i18n.stringResource
import tachiyomi.i18n.MR
import tachiyomi.i18n.aniyomi.AYMR
import tachiyomi.i18n.aniyomi.pref_start_screen
import tachiyomi.i18n.fox.FXMR
import tachiyomi.i18n.fox.custom_color_description
import tachiyomi.i18n.fox.pref_custom_color
import tachiyomi.i18n.fox.pref_custom_theme_style
import tachiyomi.i18n.fox.pref_panorama_cover
import tachiyomi.i18n.fox.pref_panorama_cover_flow
import tachiyomi.i18n.fox.pref_panorama_cover_flow_summary
import tachiyomi.i18n.fox.pref_panorama_cover_summary
import tachiyomi.i18n.fox.pref_theme_cover_based_style_content
import tachiyomi.i18n.fox.pref_theme_cover_based_style_expressive
import tachiyomi.i18n.fox.pref_theme_cover_based_style_fidelity
import tachiyomi.i18n.fox.pref_theme_cover_based_style_fruitsalad
import tachiyomi.i18n.fox.pref_theme_cover_based_style_monochrome
import tachiyomi.i18n.fox.pref_theme_cover_based_style_neutral
import tachiyomi.i18n.fox.pref_theme_cover_based_style_rainbow
import tachiyomi.i18n.fox.pref_theme_cover_based_style_tonalspot
import tachiyomi.i18n.fox.pref_theme_cover_based_style_vibrant
import tachiyomi.i18n.label_default
import tachiyomi.i18n.pref_app_language
import tachiyomi.i18n.pref_app_theme
import tachiyomi.i18n.pref_category_appearance
import tachiyomi.i18n.pref_category_display
import tachiyomi.i18n.pref_category_theme
import tachiyomi.i18n.pref_dark_theme_pure_black
import tachiyomi.i18n.pref_date_format
import tachiyomi.i18n.pref_relative_format
import tachiyomi.i18n.pref_relative_format_summary
import tachiyomi.i18n.pref_tablet_ui_mode
import tachiyomi.i18n.relative_time_today
import tachiyomi.i18n.requires_app_restart
import tachiyomi.presentation.core.i18n.stringResource
import tachiyomi.presentation.core.util.collectAsState
import uy.kohesive.injekt.Injekt
import uy.kohesive.injekt.api.get
import java.time.LocalDate

object SettingsAppearanceScreen : SearchableSettings {

    @ReadOnlyComposable
    @Composable
    override fun getTitleRes() = MR.strings.pref_category_appearance

    @Composable
    override fun getPreferences(): List<Preference> {
        val uiPreferences = remember { Injekt.get<UiPreferences>() }

        return listOf(
            getThemeGroup(uiPreferences = uiPreferences),
            getDisplayGroup(uiPreferences = uiPreferences),
        )
    }

    @Composable
    private fun getThemeGroup(
        uiPreferences: UiPreferences,
    ): Preference.PreferenceGroup {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow

        val themeModePref = uiPreferences.themeMode()
        val themeMode by themeModePref.collectAsState()

        val appThemePref = uiPreferences.appTheme()
        val appTheme by appThemePref.collectAsState()

        val amoledPref = uiPreferences.themeDarkAmoled()
        val amoled by amoledPref.collectAsState()

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_category_theme),
            preferenceItems = persistentListOf(
                Preference.PreferenceItem.CustomPreference(
                    title = stringResource(MR.strings.pref_app_theme),
                ) {
                    Column {
                        AppThemeModePreferenceWidget(
                            value = themeMode,
                            onItemClick = {
                                themeModePref.set(it)
                                setAppCompatDelegateThemeMode(it)
                            },
                        )

                        AppThemePreferenceWidget(
                            value = appTheme,
                            amoled = amoled,
                            onItemClick = { appThemePref.set(it) },
                        )
                    }
                },
                // FOX --> custom theme colour and palettes, ported from Komikku/Anikku
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(FXMR.strings.pref_custom_color),
                    subtitle = stringResource(FXMR.strings.custom_color_description),
                    enabled = appTheme == AppTheme.CUSTOM,
                    onClick = { navigator.push(AppCustomThemeColorPickerScreen()) },
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = uiPreferences.customThemeStyle(),
                    entries = PaletteStyle.entries
                        .associateWith {
                            when (it) {
                                PaletteStyle.TonalSpot ->
                                    stringResource(FXMR.strings.pref_theme_cover_based_style_tonalspot)

                                PaletteStyle.Neutral ->
                                    stringResource(FXMR.strings.pref_theme_cover_based_style_neutral)

                                PaletteStyle.Vibrant ->
                                    stringResource(FXMR.strings.pref_theme_cover_based_style_vibrant)

                                PaletteStyle.Expressive ->
                                    stringResource(FXMR.strings.pref_theme_cover_based_style_expressive)

                                PaletteStyle.Rainbow ->
                                    stringResource(FXMR.strings.pref_theme_cover_based_style_rainbow)

                                PaletteStyle.FruitSalad ->
                                    stringResource(FXMR.strings.pref_theme_cover_based_style_fruitsalad)

                                PaletteStyle.Monochrome ->
                                    stringResource(FXMR.strings.pref_theme_cover_based_style_monochrome)

                                PaletteStyle.Fidelity ->
                                    stringResource(FXMR.strings.pref_theme_cover_based_style_fidelity)

                                PaletteStyle.Content ->
                                    stringResource(FXMR.strings.pref_theme_cover_based_style_content)
                            }
                        }
                        .toImmutableMap(),
                    title = stringResource(FXMR.strings.pref_custom_theme_style),
                    enabled = appTheme == AppTheme.CUSTOM,
                    onValueChanged = {
                        (context as? Activity)?.let { ActivityCompat.recreate(it) }
                        true
                    },
                ),
                // FOX <--
                Preference.PreferenceItem.SwitchPreference(
                    preference = amoledPref,
                    title = stringResource(MR.strings.pref_dark_theme_pure_black),
                    enabled = themeMode != ThemeMode.LIGHT,
                    onValueChanged = {
                        (context as? Activity)?.let { ActivityCompat.recreate(it) }
                        true
                    },
                ),
            ),
        )
    }

    @Composable
    private fun getDisplayGroup(
        uiPreferences: UiPreferences,
    ): Preference.PreferenceGroup {
        val context = LocalContext.current
        val navigator = LocalNavigator.currentOrThrow

        val now = remember { LocalDate.now() }

        val dateFormat by uiPreferences.dateFormat().collectAsState()
        val formattedNow = remember(dateFormat) {
            UiPreferences.dateFormat(dateFormat).format(now)
        }

        return Preference.PreferenceGroup(
            title = stringResource(MR.strings.pref_category_display),
            preferenceItems = persistentListOf(
                Preference.PreferenceItem.TextPreference(
                    title = stringResource(MR.strings.pref_app_language),
                    onClick = { navigator.push(AppLanguageScreen()) },
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = uiPreferences.tabletUiMode(),
                    entries = TabletUiMode.entries
                        .associateWith { stringResource(it.titleRes) }
                        .toImmutableMap(),
                    title = stringResource(MR.strings.pref_tablet_ui_mode),
                    onValueChanged = {
                        context.toast(MR.strings.requires_app_restart)
                        true
                    },
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = uiPreferences.startScreen(),
                    entries = StartScreen.entries
                        .associateWith { stringResource(it.titleRes) }
                        .toImmutableMap(),
                    title = stringResource(AYMR.strings.pref_start_screen),
                    onValueChanged = {
                        context.toast(MR.strings.requires_app_restart)
                        true
                    },
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = uiPreferences.navStyle(),
                    entries = NavStyle.entries
                        .associateWith { stringResource(it.titleRes) }
                        .toImmutableMap(),
                    title = "Navigation Style",
                    onValueChanged = { true },
                ),
                Preference.PreferenceItem.ListPreference(
                    preference = uiPreferences.dateFormat(),
                    entries = DateFormats
                        .associateWith {
                            val formattedDate = UiPreferences.dateFormat(it).format(now)
                            "${it.ifEmpty { stringResource(MR.strings.label_default) }} ($formattedDate)"
                        }
                        .toImmutableMap(),
                    title = stringResource(MR.strings.pref_date_format),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.relativeTime(),
                    title = stringResource(MR.strings.pref_relative_format),
                    subtitle = stringResource(
                        MR.strings.pref_relative_format_summary,
                        stringResource(MR.strings.relative_time_today),
                        formattedNow,
                    ),
                ),
                // FOX --> panorama cover, ported from Komikku/Anikku
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.usePanoramaCoverMangaInfo(),
                    title = stringResource(FXMR.strings.pref_panorama_cover),
                    subtitle = stringResource(FXMR.strings.pref_panorama_cover_summary),
                ),
                Preference.PreferenceItem.SwitchPreference(
                    preference = uiPreferences.usePanoramaCoverFlow(),
                    title = stringResource(FXMR.strings.pref_panorama_cover_flow),
                    subtitle = stringResource(FXMR.strings.pref_panorama_cover_flow_summary),
                ),
                // FOX <--
            ),
        )
    }
}

private val DateFormats = listOf(
    "", // Default
    "MM/dd/yy",
    "dd/MM/yy",
    "yyyy-MM-dd",
    "dd MMM yyyy",
    "MMM dd, yyyy",
)
