package com.nuvio.app.features.settings

import com.nuvio.app.features.player.skip.DEFAULT_NEXT_EPISODE_COUNTDOWN_SECONDS
import com.nuvio.app.features.player.skip.NEXT_EPISODE_COUNTDOWN_OPTIONS
import com.nuvio.app.features.player.skip.normalizeNextEpisodeCountdownSeconds
import com.nuvio.app.core.ui.AppFont
import com.nuvio.app.core.ui.AppTheme
import com.nuvio.app.core.ui.CustomThemeColors
import com.nuvio.app.core.ui.NativeTabBridge
import com.nuvio.app.core.ui.ThemeColors
import com.nuvio.app.features.membership.MemberAccessRepository
import com.nuvio.app.features.membership.availableAppThemes
import com.nuvio.app.features.membership.resolveAppTheme
import com.nuvio.app.features.membership.resolveCustomThemeColors
import com.nuvio.app.features.profiles.ProfileRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

val SKIP_BUTTON_SECONDS_OPTIONS = listOf(5, 10, 15)
const val DEFAULT_SKIP_BUTTON_SECONDS = 5

/** Stored value to effective seconds: only 5/10/15 are valid; missing or invalid falls back to 5. A stored 10 (the old fixed duration) is kept. */
internal fun normalizeSkipButtonSeconds(stored: Int?): Int =
    stored?.takeIf { it in SKIP_BUTTON_SECONDS_OPTIONS } ?: DEFAULT_SKIP_BUTTON_SECONDS

object ThemeSettingsRepository {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val _selectedThemePreference = MutableStateFlow<AppTheme?>(null)
    val selectedThemePreference: StateFlow<AppTheme?> = _selectedThemePreference.asStateFlow()
    private val _selectedTheme = MutableStateFlow(AppTheme.WHITE)
    val selectedTheme: StateFlow<AppTheme> = _selectedTheme.asStateFlow()

    private val _customThemePreference = MutableStateFlow(CustomThemeColors.Default)
    val customThemePreference: StateFlow<CustomThemeColors> = _customThemePreference.asStateFlow()
    private val _customThemeColors = MutableStateFlow(CustomThemeColors.solid(CustomThemeColors.Default.second))
    val customThemeColors: StateFlow<CustomThemeColors> = _customThemeColors.asStateFlow()

    private val _appFont = MutableStateFlow(AppFont.REDVID_SANS)
    val appFont: StateFlow<AppFont> = _appFont.asStateFlow()

    private val _nextEpisodeCountdownSeconds = MutableStateFlow(DEFAULT_NEXT_EPISODE_COUNTDOWN_SECONDS)
    val nextEpisodeCountdownSeconds: StateFlow<Int> = _nextEpisodeCountdownSeconds.asStateFlow()

    private val _skipButtonSeconds = MutableStateFlow(DEFAULT_SKIP_BUTTON_SECONDS)
    val skipButtonSeconds: StateFlow<Int> = _skipButtonSeconds.asStateFlow()

    private val _amoledEnabled = MutableStateFlow(false)
    val amoledEnabled: StateFlow<Boolean> = _amoledEnabled.asStateFlow()

    private val _liquidGlassNativeTabBarEnabled = MutableStateFlow(false)
    val liquidGlassNativeTabBarEnabled: StateFlow<Boolean> = _liquidGlassNativeTabBarEnabled.asStateFlow()

    private val _desktopNavigationLayout = MutableStateFlow(DesktopNavigationLayout.Default)
    val desktopNavigationLayout: StateFlow<DesktopNavigationLayout> = _desktopNavigationLayout.asStateFlow()

    private val _selectedAppLanguage = MutableStateFlow(AppLanguage.DEVICE)
    val selectedAppLanguage: StateFlow<AppLanguage> = _selectedAppLanguage.asStateFlow()

    private val _navBarStyle = MutableStateFlow(NavBarStyle.ADAPTIVE)
    val navBarStyle: StateFlow<NavBarStyle> = _navBarStyle.asStateFlow()

    private val _navBarGlowEnabled = MutableStateFlow(true)
    val navBarGlowEnabled: StateFlow<Boolean> = _navBarGlowEnabled.asStateFlow()

    private var hasLoaded = false
    private var observesMembership = false

    fun ensureLoaded() {
        observeMembership()
        if (hasLoaded) return
        loadFromDisk()
    }

    fun onProfileChanged() {
        loadFromDisk()
    }

    fun clearLocalState() {
        hasLoaded = false
        _selectedThemePreference.value = null
        _selectedTheme.value = AppTheme.WHITE
        _customThemePreference.value = CustomThemeColors.Default
        _customThemeColors.value = CustomThemeColors.solid(CustomThemeColors.Default.second)
        _appFont.value = AppFont.REDVID_SANS
        _skipButtonSeconds.value = DEFAULT_SKIP_BUTTON_SECONDS
        _nextEpisodeCountdownSeconds.value = DEFAULT_NEXT_EPISODE_COUNTDOWN_SECONDS
        _amoledEnabled.value = false
        _liquidGlassNativeTabBarEnabled.value = false
        _desktopNavigationLayout.value = DesktopNavigationLayout.Default
        NativeTabBridge.publishAccentColor(ThemeColors.White.nativeAccentHex)
        NativeTabBridge.publishLiquidGlassEnabled(false)
        _selectedAppLanguage.value = AppLanguage.DEVICE
        _navBarGlowEnabled.value = true
        _navBarStyle.value = NavBarStyle.ADAPTIVE
    }

    fun applyProfileTheme(profileId: Int) {
        val stored = ThemeSettingsStorage.loadSelectedTheme(profileId)
        _selectedThemePreference.value = AppTheme.entries.firstOrNull { it.name == stored }
        _customThemePreference.value = CustomThemeColors.decode(ThemeSettingsStorage.loadCustomThemeColors(profileId))
        applyEffectiveTheme()
    }

    private fun loadFromDisk() {
        hasLoaded = true
        applyProfileTheme(ProfileRepository.activeProfileId)
        _amoledEnabled.value = ThemeSettingsStorage.loadAmoledEnabled() ?: false
        _appFont.value = AppFont.fromName(ThemeSettingsStorage.loadAppFont())
        _nextEpisodeCountdownSeconds.value = normalizeNextEpisodeCountdownSeconds(ThemeSettingsStorage.loadNextEpisodeCountdownSeconds())
        _skipButtonSeconds.value = normalizeSkipButtonSeconds(ThemeSettingsStorage.loadSkipButtonSeconds())
        val liquidGlassEnabled = ThemeSettingsStorage.loadLiquidGlassNativeTabBarEnabled() ?: false
        _liquidGlassNativeTabBarEnabled.value = liquidGlassEnabled
        NativeTabBridge.publishLiquidGlassEnabled(liquidGlassEnabled)
        _desktopNavigationLayout.value = DesktopNavigationLayout.fromName(
            ThemeSettingsStorage.loadDesktopNavigationLayout(),
        )
        val appLanguage = AppLanguage.fromCode(ThemeSettingsStorage.loadSelectedAppLanguage())
        ThemeSettingsStorage.applySelectedAppLanguage(appLanguage.code)
        _selectedAppLanguage.value = appLanguage
        _navBarGlowEnabled.value = ThemeSettingsStorage.loadNavBarGlowEnabled() ?: true
        _navBarStyle.value = NavBarStyle.fromKey(ThemeSettingsStorage.loadNavBarStyle())
    }

    fun setTheme(theme: AppTheme) {
        ensureLoaded()
        val access = MemberAccessRepository.access.value
        if (theme !in availableAppThemes(access.entitlements)) return
        if (_selectedThemePreference.value == theme) return
        _selectedThemePreference.value = theme
        ThemeSettingsStorage.saveSelectedTheme(theme.name)
        applyEffectiveTheme()
    }

    fun setCustomTheme(colors: CustomThemeColors) {
        ensureLoaded()
        val access = MemberAccessRepository.access.value
        val selectedColors = resolveCustomThemeColors(colors, access.tier)
        ThemeSettingsStorage.saveCustomThemeColors(selectedColors.encode())
        ThemeSettingsStorage.saveSelectedTheme(AppTheme.CUSTOM.name)
        _customThemePreference.value = selectedColors
        _selectedThemePreference.value = AppTheme.CUSTOM
        applyEffectiveTheme()
    }

    fun setNextEpisodeCountdownSeconds(seconds: Int) {
        ensureLoaded()
        if (seconds !in NEXT_EPISODE_COUNTDOWN_OPTIONS || _nextEpisodeCountdownSeconds.value == seconds) return
        _nextEpisodeCountdownSeconds.value = seconds
        ThemeSettingsStorage.saveNextEpisodeCountdownSeconds(seconds)
    }

    fun setSkipButtonSeconds(seconds: Int) {
        ensureLoaded()
        if (seconds !in SKIP_BUTTON_SECONDS_OPTIONS || _skipButtonSeconds.value == seconds) return
        _skipButtonSeconds.value = seconds
        ThemeSettingsStorage.saveSkipButtonSeconds(seconds)
    }

    fun setAppFont(font: AppFont) {
        ensureLoaded()
        if (_appFont.value == font) return
        _appFont.value = font
        ThemeSettingsStorage.saveAppFont(font.name)
    }

    fun setAmoled(enabled: Boolean) {
        ensureLoaded()
        if (_amoledEnabled.value == enabled) return
        _amoledEnabled.value = enabled
        ThemeSettingsStorage.saveAmoledEnabled(enabled)
    }

    fun setLiquidGlassNativeTabBar(enabled: Boolean) {
        ensureLoaded()
        if (_liquidGlassNativeTabBarEnabled.value == enabled) return
        _liquidGlassNativeTabBarEnabled.value = enabled
        ThemeSettingsStorage.saveLiquidGlassNativeTabBarEnabled(enabled)
        NativeTabBridge.publishLiquidGlassEnabled(enabled)
    }

    fun setDesktopNavigationLayout(layout: DesktopNavigationLayout) {
        ensureLoaded()
        if (_desktopNavigationLayout.value == layout) return
        _desktopNavigationLayout.value = layout
        ThemeSettingsStorage.saveDesktopNavigationLayout(layout.name)
    }

    fun setAppLanguage(language: AppLanguage) {
        ensureLoaded()
        if (_selectedAppLanguage.value == language) return
        ThemeSettingsStorage.saveSelectedAppLanguage(language.code)
        ThemeSettingsStorage.applySelectedAppLanguage(language.code)
        _selectedAppLanguage.value = language
    }

    fun setNavBarStyle(style: NavBarStyle) {
        ensureLoaded()
        if (_navBarStyle.value == style) return
        _navBarStyle.value = style
        ThemeSettingsStorage.saveNavBarStyle(style.key)
    }

    fun setNavBarGlowEnabled(enabled: Boolean) {
        ensureLoaded()
        if (_navBarGlowEnabled.value == enabled) return
        _navBarGlowEnabled.value = enabled
        ThemeSettingsStorage.saveNavBarGlowEnabled(enabled)
    }

    private fun observeMembership() {
        if (observesMembership) return
        observesMembership = true
        MemberAccessRepository.ensureStarted()
        scope.launch {
            MemberAccessRepository.access.collect {
                if (hasLoaded) applyEffectiveTheme()
            }
        }
    }

    private fun applyEffectiveTheme() {
        val access = MemberAccessRepository.access.value
        val effective = resolveAppTheme(
            selectedTheme = _selectedThemePreference.value,
            entitlements = access.entitlements,
        )
        _customThemeColors.value = resolveCustomThemeColors(_customThemePreference.value, access.tier)
        _selectedTheme.value = effective
        NativeTabBridge.publishAccentColor(
            ThemeColors.getColorPalette(effective, _customThemeColors.value).nativeAccentHex,
        )
    }
}
