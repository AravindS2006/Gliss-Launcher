package com.example.data.preferences

import androidx.compose.runtime.Immutable

import com.example.data.workspace.AppFolder
import com.example.data.workspace.DailyMindfulStats
import com.example.data.workspace.QuickNote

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
  BALANCED("Balanced"),
  ECO("Eco")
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
  val performanceProfile: PerformanceProfile = PerformanceProfile.BALANCED,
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
  val musicBannerShowWhenPaused: Boolean = false,
  val musicBannerAccentGlow: Boolean = true,
  // Home Micro-Widgets (Battery, Agenda, Notes) — off by default for a calm Home
  val showMicroWidgets: Boolean = false,
  val microWidgetBatteryEnabled: Boolean = true,
  val microWidgetAgendaEnabled: Boolean = true,
  val microWidgetNotesEnabled: Boolean = true,
  val agendaCalendarOptIn: Boolean = false,
  // Smart App Groups & Pop-Up Folders
  val folders: List<AppFolder> = emptyList(),
  val showFoldersInDrawer: Boolean = true,
  // Offline Quick Notes & Checklist
  val quickNotes: List<QuickNote> = emptyList(),
  // Focus Pause & Mindful Screen-Time Guardrails
  val guardedAppKeys: Set<String> = emptySet(),
  val focusPauseSeconds: Int = 8,
  val focusGraceMinutes: Int = 5,
  val focusSessionEndEpochMs: Long = 0L,
  val focusSessionDurationMinutes: Int = 0,
  val dailyMindfulStats: DailyMindfulStats = DailyMindfulStats(),
  /** Live (not persisted) mirror of Android's system Battery Saver; forces Eco mode while it is on. */
  val systemBatterySaver: Boolean = false
) {
  val isEcoMode: Boolean
    get() = performanceProfile == PerformanceProfile.ECO || systemBatterySaver

  val isAutoEcoBySystemSaver: Boolean
    get() = systemBatterySaver && performanceProfile == PerformanceProfile.BALANCED

  val effectiveReducedMotion: Boolean
    get() = reducedMotion || isEcoMode

  val effectiveLowEffects: Boolean
    get() = lowEffectsMode || isEcoMode
}
