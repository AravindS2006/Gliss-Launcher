package com.example.data.preferences

import androidx.compose.runtime.Immutable

enum class IconStyle(val displayName: String) {
  PURE_MONO("Obsidian Mono"),
  DOT_MONO("Prism Glass"),
  ORIGINAL("Original")
}

enum class IconSize(val displayName: String, val homeTileDp: Int, val drawerTileDp: Int) {
  COMPACT("Compact", 42, 32),
  BALANCED("Balanced", 46, 36),
  GENEROUS("Generous", 50, 40)
}

enum class TypographyStyle(val displayName: String) {
  EDITORIAL_SERIF("Instrument Serif"),
  SERIF_ITALIC("Italic Serif"),
  CLEAN_SANS("Plus Jakarta Sans")
}

enum class HomeAlphabetVisibility(val displayName: String) {
  VISIBLE("Visible"),
  INVISIBLE_EDGE("Invisible Edge"),
  OFF("Off")
}

enum class QuickActionMode(val displayName: String) {
  LOCK_SCREEN("Lock Screen"),
  QUICK_PANEL("Quick Actions Panel"),
  DIRECT_SEARCH("Open Search"),
  DIRECT_LIBRARY("Open App Library"),
  LOCK_SETTINGS("Screen Lock Settings")
}

enum class PerformanceProfile(val displayName: String) {
  ULTRA_SMOOTH("Ultra-Smooth"),
  POWER_SAVER("Low Power")
}

enum class HapticProfile(val displayName: String) {
  SUBTLE("Subtle"),
  BALANCED("Balanced"),
  CRISP("Crisp")
}

enum class AlphabetFocusBlur(
  val displayName: String,
  val blurRadiusDp: Float,
  val dimAlpha: Float,
  val scaleFactor: Float
) {
  OFF("Off", 0f, 1f, 1f),
  SOFT("Soft Mist", 5f, 0.52f, 0.98f),
  FROSTED("Frosted Lens", 9f, 0.34f, 0.96f),
  DEEP("Deep Bokeh", 14f, 0.22f, 0.94f)
}

@Immutable
data class LauncherPreferences(
  val favoriteKeys: List<String> = emptyList(),
  val recentKeys: List<String> = emptyList(),
  val homeShortcutLimit: Int = 6,
  val hiddenKeys: Set<String> = emptySet(),
  val customWallpaperPath: String? = null,
  val useSystemWallpaper: Boolean = false,
  val grayscaleWallpaper: Boolean = true,
  val wallpaperDarkening: Float = 0.14f,
  val drawerBlurIntensity: Float = 0.78f,
  val iconStyle: IconStyle = IconStyle.PURE_MONO,
  val iconSize: IconSize = IconSize.COMPACT,
  val typographyStyle: TypographyStyle = TypographyStyle.CLEAN_SANS,
  val showClock: Boolean = true,
  val showDate: Boolean = true,
  val showHomeLabels: Boolean = false,
  val showAlphabetIndex: Boolean = true,
  val showLeftHiddenAlphabet: Boolean = true,
  val alphabetFocusBlur: AlphabetFocusBlur = AlphabetFocusBlur.FROSTED,
  val homeAlphabetVisibility: HomeAlphabetVisibility = HomeAlphabetVisibility.VISIBLE,
  val swipeUpOpensDrawer: Boolean = false,
  val showDrawerTopSearchBar: Boolean = true,
  val searchAutoFocusKeyboard: Boolean = true,
  val performanceProfile: PerformanceProfile = PerformanceProfile.ULTRA_SMOOTH,
  val reducedMotion: Boolean = false,
  val lowEffectsMode: Boolean = false,
  val hapticFeedback: Boolean = true,
  val hapticProfile: HapticProfile = HapticProfile.BALANCED,
  val quickActionMode: QuickActionMode = QuickActionMode.LOCK_SCREEN,
  val lockAppComponentKey: String? = null,
  val accessibilityLockDeclined: Boolean = false,
  val setupCompleted: Boolean = false,
  val onboardingDismissed: Boolean = false,
  val walkthroughCompleted: Boolean = false,
  val quickActionsDiscovered: Boolean = false,
  val favoritesSeeded: Boolean = false,
  val musicBannerEnabled: Boolean = true,
  val musicBannerShowInDrawer: Boolean = true,
  val musicBannerShowWhenPaused: Boolean = false,
  val musicBannerAccentGlow: Boolean = true,
  /** Live (not persisted) mirror of Android's system Battery Saver; forces the low-power path while it is on. */
  val systemBatterySaver: Boolean = false
) {
  val isPowerSaver: Boolean
    get() = performanceProfile == PerformanceProfile.POWER_SAVER || systemBatterySaver

  val effectiveReducedMotion: Boolean
    get() = reducedMotion || isPowerSaver

  val effectiveLowEffects: Boolean
    get() = lowEffectsMode || isPowerSaver
}
