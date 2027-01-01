package com.example.ui.settings

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.R
import com.example.core.haptics.LocalMistHaptics
import com.example.core.haptics.MistHapticEvent
import com.example.data.preferences.AlphabetFocusBlur
import com.example.data.preferences.HapticProfile
import com.example.data.preferences.HomeAlphabetVisibility
import com.example.data.preferences.IconSize
import com.example.data.preferences.IconStyle
import com.example.data.preferences.PerformanceProfile
import com.example.data.preferences.QuickActionMode
import com.example.data.preferences.TypographyStyle
import com.example.platform.DeviceCompatibilityGuide
import com.example.ui.LauncherUiState
import com.example.ui.components.GlassSurface
import com.example.ui.theme.EditorialDisplayFontFamily
import com.example.ui.theme.FunctionalSansFontFamily
import com.example.ui.theme.MistColors

@Composable
fun SettingsScreen(
  uiState: LauncherUiState,
  onSetPerformanceProfile: (PerformanceProfile) -> Unit,
  onSetIconStyle: (IconStyle) -> Unit,
  onSetIconSize: (IconSize) -> Unit,
  onSetTypographyStyle: (TypographyStyle) -> Unit,
  onSetShowClock: (Boolean) -> Unit,
  onSetShowDate: (Boolean) -> Unit,
  onSetShowHomeLabels: (Boolean) -> Unit,
  onSetShowAlphabetIndex: (Boolean) -> Unit,
  onSetShowLeftHiddenAlphabet: (Boolean) -> Unit,
  onSetAlphabetFocusBlur: (AlphabetFocusBlur) -> Unit,
  onSetHomeAlphabetVisibility: (HomeAlphabetVisibility) -> Unit,
  onSetHomeShortcutLimit: (Int) -> Unit,
  onSetQuickActionMode: (QuickActionMode) -> Unit,
  onSetSwipeUpOpensDrawer: (Boolean) -> Unit,
  onSetShowDrawerTopSearchBar: (Boolean) -> Unit,
  onSetSearchAutoFocus: (Boolean) -> Unit,
  onSetReducedMotion: (Boolean) -> Unit,
  onSetLowEffectsMode: (Boolean) -> Unit,
  onSetHapticFeedback: (Boolean) -> Unit,
  onSetHapticProfile: (HapticProfile) -> Unit,
  onOpenWallpaperStudio: () -> Unit,
  onOpenFavoritesManager: () -> Unit,
  onOpenHiddenApps: () -> Unit,
  onOpenLockAppPicker: () -> Unit,
  onOpenAccessibilityLockSetup: () -> Unit,
  onOpenLockScreenSettings: () -> Unit,
  onOpenSystemNavigationSettings: () -> Unit = {},
  onOpenCallCompatibility: () -> Unit = {},
  onRequestDefaultHome: () -> Unit,
  onStartSetupWizard: () -> Unit = {},
  onStartWalkthrough: () -> Unit,
  onSetMusicBannerEnabled: (Boolean) -> Unit = {},
  onSetMusicBannerShowWhenPaused: (Boolean) -> Unit = {},
  onSetMusicBannerAccentGlow: (Boolean) -> Unit = {},
  onOpenMusicAccessSetup: () -> Unit = {},
  onSetShowMicroWidgets: (Boolean) -> Unit = {},
  onSetMicroWidgetBatteryEnabled: (Boolean) -> Unit = {},
  onSetMicroWidgetAgendaEnabled: (Boolean) -> Unit = {},
  onSetMicroWidgetNotesEnabled: (Boolean) -> Unit = {},
  onOpenFoldersManager: () -> Unit = {},
  onOpenFocusWellbeing: () -> Unit = {},
  onClose: () -> Unit
) {
  BackHandler(onBack = onClose)
  val prefs = uiState.preferences
  val haptics = LocalMistHaptics.current
  var showGestureGuideDialog by remember { mutableStateOf(false) }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color(0xD90B0B0D))
      .windowInsetsPadding(WindowInsets.statusBars)
      .windowInsetsPadding(WindowInsets.navigationBars)
      .testTag("settings_screen"),
    contentAlignment = Alignment.TopCenter
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 620.dp)
    ) {
      // Header
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 10.dp)
      ) {
        IconButton(
          onClick = {
            haptics.trigger(MistHapticEvent.TAP_LIGHT)
            onClose()
          },
          modifier = Modifier.testTag("settings_back_button")
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = stringResource(R.string.cd_back),
            tint = MistColors.OffWhite
          )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = stringResource(R.string.settings_title),
          fontFamily = FunctionalSansFontFamily,
          fontSize = 24.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          color = MistColors.OffWhite,
          modifier = Modifier.weight(1f)
        )
      }

      Column(
        modifier = Modifier
          .fillMaxSize()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
      ) {
        // BANKING & UPI SAFETY SHIELD
        GlassSurface(
          shape = RoundedCornerShape(18.dp),
          backgroundColor = Color(0x1EFFFFFF),
          borderColor = Color(0x38FFFFFF),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("settings_trust_shield_card")
        ) {
          Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 14.dp)
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Color(0x28FFFFFF))
            ) {
              Icon(
                imageVector = Icons.Outlined.VerifiedUser,
                contentDescription = null,
                tint = MistColors.PureWhite,
                modifier = Modifier.size(18.dp)
              )
            }
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
              Text(
                text = stringResource(R.string.trust_badge_headline),
                fontFamily = FunctionalSansFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.5.sp,
                color = MistColors.PureWhite
              )
              Text(
                text = stringResource(R.string.trust_badge_body),
                fontFamily = FunctionalSansFontFamily,
                fontSize = 11.5.sp,
                lineHeight = 16.sp,
                color = MistColors.OffWhite.copy(alpha = 0.80f)
              )
            }
          }
        }

        // EFFICIENCY & BATTERY
        SectionBlock(title = "Efficiency & Battery") {
          SegmentedPreferenceRow(
            title = "Visual Mode",
            subtitle = if (prefs.isAutoEcoBySystemSaver) {
              "Android Battery Saver is on — auto-switched to Eco until it turns off"
            } else if (prefs.isEcoMode) {
              "Eco active — blur, motion & background prewarm reduced for maximum battery savings"
            } else {
              "Balanced active — fluid GPU springs, subtle frosted glass & foreground-only caching"
            },
            options = PerformanceProfile.entries,
            selected = prefs.performanceProfile,
            label = { it.displayName },
            optionTestTag = { "perf_mode_${it.name.lowercase(java.util.Locale.ROOT)}" },
            onSelect = onSetPerformanceProfile
          )
          DividerLine()
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 11.dp)
              .testTag("efficiency_contract_card"),
            verticalArrangement = Arrangement.spacedBy(2.dp)
          ) {
            Text(
              text = "Efficiency Contract",
              fontFamily = FunctionalSansFontFamily,
              fontWeight = FontWeight.Medium,
              fontSize = 13.sp,
              color = MistColors.OffWhite
            )
            Text(
              text = "Zero internet permission · Zero background loops · Home-only media & battery listeners · Auto-Eco sync with system Battery Saver",
              fontFamily = FunctionalSansFontFamily,
              fontSize = 11.5.sp,
              lineHeight = 16.sp,
              color = MistColors.FrostedGrey
            )
          }
        }

        // FOLDERS & WELLBEING
        SectionBlock(title = "Folders & Wellbeing") {
          NavigationPreferenceRow(
            title = "Smart App Groups & Pop-Up Folders",
            subtitle = if (prefs.folders.isEmpty()) {
              "One-tap offline grouping or create pinned 2×2 glass folders"
            } else {
              "${prefs.folders.size} folder${if (prefs.folders.size == 1) "" else "s"} · ${uiState.pinnedHomeFolders.size} pinned on Home"
            },
            testTag = "settings_folders_row",
            onClick = onOpenFoldersManager
          )
          DividerLine()
          NavigationPreferenceRow(
            title = "Focus Pause & Wellbeing",
            subtitle = if (prefs.guardedAppKeys.isEmpty()) {
              "Mindful breathing pause before distracting apps — zero extra permissions"
            } else {
              "${prefs.guardedAppKeys.size} guarded · ${prefs.focusPauseSeconds}s pause · ${prefs.focusGraceMinutes}m grace"
            },
            testTag = "settings_focus_wellbeing_row",
            onClick = onOpenFocusWellbeing
          )
        }

        // HOME MICRO-WIDGETS
        SectionBlock(title = "Home Micro-Widgets") {
          TogglePreferenceRow(
            title = "Show Micro-Widget Pill",
            subtitle = "Single swipeable glass slot beneath the clock & date",
            checked = prefs.showMicroWidgets,
            testTag = "pref_micro_widgets_enabled",
            onCheckedChange = onSetShowMicroWidgets
          )
          if (prefs.showMicroWidgets) {
            DividerLine()
            TogglePreferenceRow(
              title = "Battery & Eco Toggle",
              subtitle = "Live battery percent & one-tap Balanced / Eco switch",
              checked = prefs.microWidgetBatteryEnabled,
              testTag = "pref_micro_widget_battery",
              onCheckedChange = onSetMicroWidgetBatteryEnabled
            )
            DividerLine()
            TogglePreferenceRow(
              title = "Today's Agenda",
              subtitle = "Opt-in next event preview from your local Calendar",
              checked = prefs.microWidgetAgendaEnabled,
              testTag = "pref_micro_widget_agenda",
              onCheckedChange = onSetMicroWidgetAgendaEnabled
            )
            DividerLine()
            TogglePreferenceRow(
              title = "Quick Notes",
              subtitle = "Pinned offline thought or checklist right on Home",
              checked = prefs.microWidgetNotesEnabled,
              testTag = "pref_micro_widget_notes",
              onCheckedChange = onSetMicroWidgetNotesEnabled
            )
          }
        }

        // MEDIA & MUSIC (Home Screen Only)
        SectionBlock(title = "Media & Music") {
          NavigationPreferenceRow(
            title = "Music Notification Access",
            subtitle = if (uiState.isMediaListenerEnabled) {
              "Active — detects playing media on Home only (calls & messages ignored)"
            } else {
              "Off — tap to review privacy disclosure & enable Home music banner"
            },
            testTag = "settings_music_access_row",
            onClick = onOpenMusicAccessSetup
          )
          DividerLine()
          TogglePreferenceRow(
            title = "Home Music Banner",
            subtitle = "Liquid-glass playback pill on Home (tap album art to open player)",
            checked = prefs.musicBannerEnabled,
            testTag = "pref_music_banner_enabled",
            onCheckedChange = onSetMusicBannerEnabled
          )
          if (prefs.musicBannerEnabled) {
            DividerLine()
            TogglePreferenceRow(
              title = "Keep Visible When Paused",
              subtitle = if (prefs.musicBannerShowWhenPaused) {
                "Banner stays visible while paused"
              } else {
                "Stays 30s after pausing, then hides automatically"
              },
              checked = prefs.musicBannerShowWhenPaused,
              testTag = "pref_music_show_when_paused",
              onCheckedChange = onSetMusicBannerShowWhenPaused
            )
            DividerLine()
            TogglePreferenceRow(
              title = "Album Art Accent Glow",
              subtitle = if (prefs.effectiveLowEffects) {
                "Paused while Eco / Battery Saver is active"
              } else {
                "Subtle atmospheric tint extracted from current album art"
              },
              checked = prefs.musicBannerAccentGlow,
              enabled = !prefs.effectiveLowEffects,
              testTag = "pref_music_accent_glow",
              onCheckedChange = onSetMusicBannerAccentGlow
            )
          }
        }

        // APPEARANCE
        SectionBlock(title = "Appearance") {
          SegmentedPreferenceRow(
            title = "Icon Style",
            subtitle = when (prefs.iconStyle) {
              IconStyle.PURE_MONO -> "Sculpted black & white OLED glass — crisp silhouettes, zero color distraction"
              IconStyle.DOT_MONO -> "Frosted monochrome glass kissed with each app's brand hue for fast spotting"
              IconStyle.ORIGINAL -> "Native full-color app icons"
            },
            options = IconStyle.entries,
            selected = prefs.iconStyle,
            label = { it.displayName },
            optionTestTag = { "icon_style_${it.name.lowercase(java.util.Locale.ROOT)}" },
            onSelect = onSetIconStyle
          )
          DividerLine()
          SegmentedPreferenceRow(
            title = "Icon Size",
            options = IconSize.entries,
            selected = prefs.iconSize,
            label = { it.displayName },
            onSelect = onSetIconSize
          )
          DividerLine()
          SegmentedPreferenceRow(
            title = "Typography",
            options = TypographyStyle.entries,
            selected = prefs.typographyStyle,
            label = { it.displayName },
            onSelect = onSetTypographyStyle
          )
          DividerLine()
          NavigationPreferenceRow(
            title = "Wallpaper & Frosted Glass",
            subtitle = when {
              prefs.useSystemWallpaper -> "Device system wallpaper · Seamless Recents"
              prefs.grayscaleWallpaper -> "Grayscale atmosphere"
              else -> "Full color"
            },
            testTag = "settings_wallpaper_row",
            onClick = onOpenWallpaperStudio
          )
          DividerLine()
          TogglePreferenceRow(
            title = "Show Clock",
            checked = prefs.showClock,
            onCheckedChange = onSetShowClock
          )
          DividerLine()
          TogglePreferenceRow(
            title = "Show Date",
            checked = prefs.showDate,
            onCheckedChange = onSetShowDate
          )
          DividerLine()
          TogglePreferenceRow(
            title = "Home Shortcut Labels",
            subtitle = "Display names beside left-edge favorites",
            checked = prefs.showHomeLabels,
            onCheckedChange = onSetShowHomeLabels
          )
          DividerLine()
          SegmentedPreferenceRow(
            title = "Home Alphabet Bar",
            options = HomeAlphabetVisibility.entries.filter { it != HomeAlphabetVisibility.OFF },
            selected = prefs.homeAlphabetVisibility,
            label = { it.displayName },
            onSelect = onSetHomeAlphabetVisibility
          )
          DividerLine()
          TogglePreferenceRow(
            title = "Left Hidden Alphabet Edge",
            subtitle = "Reveal curved wave drawer on left-edge drag",
            checked = prefs.showLeftHiddenAlphabet,
            onCheckedChange = onSetShowLeftHiddenAlphabet
          )
          DividerLine()
          TogglePreferenceRow(
            title = "Drawer Alphabet Index",
            checked = prefs.showAlphabetIndex,
            onCheckedChange = onSetShowAlphabetIndex
          )
          DividerLine()
          TogglePreferenceRow(
            title = "Drawer Top Search Bar",
            subtitle = if (prefs.showDrawerTopSearchBar) {
              "Show top search bar and bottom search button"
            } else {
              "Hidden — use the bottom-right search button only"
            },
            checked = prefs.showDrawerTopSearchBar,
            testTag = "pref_drawer_top_search_bar",
            onCheckedChange = onSetShowDrawerTopSearchBar
          )
          DividerLine()
          SegmentedPreferenceRow(
            title = "Alphabet Focus Blur",
            subtitle = when (prefs.alphabetFocusBlur) {
              AlphabetFocusBlur.OFF -> "All drawer alphabets remain crisp while jumping"
              AlphabetFocusBlur.SOFT -> "Gentle optical mist around non-selected alphabets"
              AlphabetFocusBlur.FROSTED -> "Frosted lens blur fades other alphabets while centering"
              AlphabetFocusBlur.DEEP -> "Deep camera bokeh isolates the centered alphabet"
            },
            options = AlphabetFocusBlur.entries,
            selected = prefs.alphabetFocusBlur,
            label = { it.displayName },
            optionTestTag = { "focus_blur_${it.name.lowercase(java.util.Locale.ROOT)}" },
            onSelect = onSetAlphabetFocusBlur
          )
        }

        // HOME
        SectionBlock(title = "Home") {
          NavigationPreferenceRow(
            title = "Favorites & Shortcuts",
            subtitle = "${uiState.homeShortcutApps.size} active on Home",
            testTag = "settings_favorites_row",
            onClick = onOpenFavoritesManager
          )
          DividerLine()
          SegmentedPreferenceRow(
            title = "Home Shortcut Count",
            options = listOf(4, 5, 6, 7),
            selected = prefs.homeShortcutLimit,
            label = { "$it" },
            onSelect = onSetHomeShortcutLimit
          )
          DividerLine()
          SegmentedPreferenceRow(
            title = "Open App Drawer",
            subtitle = if (prefs.swipeUpOpensDrawer) {
              "Swipe up anywhere on Home or slide the alphabet list to open"
            } else {
              "Slide or tap the alphabet list to open (swipe up disabled)"
            },
            options = listOf(false, true),
            selected = prefs.swipeUpOpensDrawer,
            label = { if (it) "Swipe Up & Slide" else "Alphabet Slide" },
            optionTestTag = {
              if (it) "pref_drawer_open_swipe_and_slide" else "pref_drawer_open_slide_only"
            },
            onSelect = onSetSwipeUpOpensDrawer
          )
          DividerLine()
          SegmentedPreferenceRow(
            title = "Bottom-Right Lock Button Tap",
            options = QuickActionMode.entries,
            selected = prefs.quickActionMode,
            label = { it.displayName },
            onSelect = onSetQuickActionMode
          )
          DividerLine()
          NavigationPreferenceRow(
            title = "Hidden Applications",
            subtitle = if (uiState.hiddenApps.isEmpty()) "None hidden" else "${uiState.hiddenApps.size} hidden",
            testTag = "settings_hidden_apps_row",
            onClick = onOpenHiddenApps
          )
        }

        // BEHAVIOR
        SectionBlock(title = "Behavior") {
          TogglePreferenceRow(
            title = "Auto-Focus Search Keyboard",
            checked = prefs.searchAutoFocusKeyboard,
            onCheckedChange = onSetSearchAutoFocus
          )
          DividerLine()
          TogglePreferenceRow(
            title = "Reduced Motion",
            subtitle = if (prefs.isEcoMode) {
              "Managed by Eco mode — transitions snapped"
            } else {
              "Minimize transition animations"
            },
            checked = prefs.effectiveReducedMotion,
            enabled = !prefs.isEcoMode,
            onCheckedChange = onSetReducedMotion
          )
          DividerLine()
          TogglePreferenceRow(
            title = "Low-Effects Mode",
            subtitle = if (prefs.isEcoMode) {
              "Managed by Eco mode — blur & shaders off"
            } else {
              "Disable wallpaper & focus blur for weaker devices"
            },
            checked = prefs.effectiveLowEffects,
            enabled = !prefs.isEcoMode,
            onCheckedChange = onSetLowEffectsMode
          )
          DividerLine()
          TogglePreferenceRow(
            title = "Haptic Feedback",
            subtitle = "Zero-permission tactile detents across waves & actions",
            checked = prefs.hapticFeedback,
            onCheckedChange = onSetHapticFeedback
          )
          if (prefs.hapticFeedback) {
            DividerLine()
            SegmentedPreferenceRow(
              title = "Haptic Feel",
              subtitle = when (prefs.hapticProfile) {
                HapticProfile.SUBTLE -> "Minimal whisper ticks along the alphabet wave & confirms"
                HapticProfile.BALANCED -> "Sculpted glass clicks, rhythmic letter ticks & crisp confirms"
                HapticProfile.CRISP -> "Articulated mechanical clicks across every tap & control"
              },
              options = HapticProfile.entries,
              selected = prefs.hapticProfile,
              label = { it.displayName },
              optionTestTag = { "haptic_profile_${it.name.lowercase(java.util.Locale.ROOT)}" },
              onSelect = { profile ->
                haptics.preview(profile)
                onSetHapticProfile(profile)
              }
            )
          }
        }

        // SYSTEM INTEGRATION
        SectionBlock(title = "System Integration") {
          NavigationPreferenceRow(
            title = stringResource(R.string.call_compat_title),
            subtitle = stringResource(R.string.call_compat_subtitle),
            testTag = "settings_call_compat_row",
            onClick = onOpenCallCompatibility
          )
          DividerLine()
          NavigationPreferenceRow(
            title = "Linked Lock Screen App",
            subtitle = uiState.linkedLockApp?.let {
              "Linked to ${it.label} — used first (no Accessibility needed)"
            } ?: "None linked — Gliss auto-detects installed OEM/Lock Screen apps first",
            testTag = "settings_lock_app_row",
            onClick = onOpenLockAppPicker
          )
          DividerLine()
          NavigationPreferenceRow(
            title = "One-Tap Accessibility Lock",
            subtitle = when {
              uiState.linkedLockApp != null ->
                "Standby — using ${uiState.linkedLockApp.label} first"
              uiState.isAccessibilityLockEnabled ->
                "Active — locks screen only (never reads content)"
              prefs.accessibilityLockDeclined ->
                "Off — bottom button opens Preferences (tap to enable anytime)"
              else ->
                "Off — optional fallback if no Lock Screen app is installed"
            },
            testTag = "settings_accessibility_lock_row",
            onClick = onOpenAccessibilityLockSetup
          )
          DividerLine()
          NavigationPreferenceRow(
            title = "Screen Lock & Security Settings",
            subtitle = "Open Android Lock Screen, PIN & display timeout settings",
            testTag = "settings_screen_lock_row",
            onClick = onOpenLockScreenSettings
          )
          DividerLine()
          NavigationPreferenceRow(
            title = "Navigation Gestures & OEM Guide",
            subtitle = if (DeviceCompatibilityGuide.isGestureRestrictedByOem()) {
              "MIUI / HyperOS restricts gestures on 3rd-party launchers — tap for details"
            } else {
              "Open system navigation settings or resolve edge Back gesture conflicts"
            },
            testTag = "settings_navigation_gestures_row",
            onClick = { showGestureGuideDialog = true }
          )
          DividerLine()
          NavigationPreferenceRow(
            title = if (uiState.isDefaultLauncher) "Change Default Home App" else "Default Home Application",
            subtitle = if (uiState.isDefaultLauncher) {
              "Gliss Launcher is active — tap to switch to another launcher"
            } else {
              "Tap to set Gliss Launcher as default Home"
            },
            testTag = "settings_default_home_row",
            onClick = onRequestDefaultHome
          )
        }

        // HELP & WALKTHROUGH
        SectionBlock(title = "Guide & Version") {
          NavigationPreferenceRow(
            title = stringResource(R.string.settings_setup_wizard_title),
            subtitle = stringResource(R.string.settings_setup_wizard_subtitle),
            testTag = "settings_setup_wizard_row",
            onClick = onStartSetupWizard
          )
          DividerLine()
          NavigationPreferenceRow(
            title = "Interactive Feature Tour",
            subtitle = "Walk through gestures, curved alphabet wave & previews",
            testTag = "settings_walkthrough_row",
            onClick = onStartWalkthrough
          )
          DividerLine()
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 14.dp)
              .testTag("settings_version_info")
          ) {
            Text(
              text = "Gliss Launcher v${BuildConfig.VERSION_NAME}",
              fontFamily = FunctionalSansFontFamily,
              fontSize = 14.5.sp,
              color = MistColors.OffWhite
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
              text = "Build ${BuildConfig.VERSION_CODE} · 100% offline · Optional Lock & Media Controls",
              fontFamily = FunctionalSansFontFamily,
              fontSize = 12.sp,
              color = MistColors.FrostedGrey
            )
          }
        }

        Spacer(modifier = Modifier.height(24.dp))
      }
    }

    if (showGestureGuideDialog) {
      GestureNavigationGuideDialog(
        isOemRestricted = DeviceCompatibilityGuide.isGestureRestrictedByOem(),
        onOpenNavigationSettings = {
          showGestureGuideDialog = false
          onOpenSystemNavigationSettings()
        },
        onDismiss = { showGestureGuideDialog = false }
      )
    }
  }
}

@Composable
private fun GestureNavigationGuideDialog(
  isOemRestricted: Boolean,
  onOpenNavigationSettings: () -> Unit,
  onDismiss: () -> Unit
) {
  val haptics = LocalMistHaptics.current
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    GlassSurface(
      shape = RoundedCornerShape(24.dp),
      backgroundColor = Color(0xF216171B),
      modifier = Modifier
        .padding(horizontal = 18.dp, vertical = 24.dp)
        .fillMaxWidth()
        .widthIn(max = 420.dp)
        .testTag("gesture_navigation_guide_dialog")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Text(
          text = "SYSTEM NAVIGATION",
          fontFamily = FunctionalSansFontFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = 10.5.sp,
          letterSpacing = 1.1.sp,
          color = MistColors.FrostedGrey
        )
        Text(
          text = "Navigation Gestures",
          fontFamily = EditorialDisplayFontFamily,
          fontSize = 24.sp,
          color = MistColors.PureWhite
        )
        Text(
          text = if (isOemRestricted) {
            "On Xiaomi, Redmi, and Poco devices running MIUI or HyperOS, the operating system itself switches back to 3-button navigation whenever any third-party Home launcher is set as default. This is an OS-level lock controlled by SystemUI."
          } else {
            "Gliss Launcher supports Android's full-screen Gesture Navigation cleanly. If your phone switched to 3-button navigation after changing your default Home app, you can re-enable Gesture Navigation in System Settings."
          },
          fontFamily = FunctionalSansFontFamily,
          fontSize = 13.sp,
          lineHeight = 19.sp,
          color = MistColors.OffWhite.copy(alpha = 0.90f)
        )
        Text(
          text = "Tip: If Android's left-edge Back gesture conflicts with Gliss's left alphabet drag, turn off \"Left Hidden Alphabet Edge\" under Appearance.",
          fontFamily = FunctionalSansFontFamily,
          fontSize = 12.sp,
          lineHeight = 17.sp,
          color = MistColors.FrostedGrey
        )
        HorizontalDivider(color = MistColors.HairlineDivider)
        Button(
          onClick = {
            haptics.trigger(MistHapticEvent.CONFIRM)
            onOpenNavigationSettings()
          },
          shape = RoundedCornerShape(14.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = MistColors.PureWhite,
            contentColor = MistColors.NearBlack
          ),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("gesture_open_settings_button")
        ) {
          Text(
            text = "Open System Navigation Settings",
            fontFamily = FunctionalSansFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.5.sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
          )
        }
        TextButton(
          onClick = {
            haptics.trigger(MistHapticEvent.TAP_LIGHT)
            onDismiss()
          },
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
        ) {
          Text(
            text = "Close",
            fontFamily = FunctionalSansFontFamily,
            fontSize = 13.sp,
            color = MistColors.MistGrey
          )
        }
      }
    }
  }
}

@Composable
private fun SectionBlock(
  title: String,
  content: @Composable () -> Unit
) {
  Column {
    Text(
      text = title.uppercase(java.util.Locale.getDefault()),
      fontFamily = FunctionalSansFontFamily,
      fontSize = 11.sp,
      letterSpacing = 1.2.sp,
      color = MistColors.FrostedGrey,
      modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
    )
    GlassSurface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(18.dp),
      backgroundColor = Color(0x99171719)
    ) {
      Column {
        content()
      }
    }
  }
}

@Composable
private fun DividerLine() {
  HorizontalDivider(
    color = MistColors.HairlineDivider,
    modifier = Modifier.padding(horizontal = 16.dp)
  )
}

@Composable
private fun TogglePreferenceRow(
  title: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  subtitle: String? = null,
  enabled: Boolean = true,
  testTag: String? = null
) {
  val haptics = LocalMistHaptics.current
  val tagModifier = if (testTag != null) Modifier.testTag(testTag) else Modifier
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 56.dp)
      .clickable(
        enabled = enabled,
        interactionSource = remember { MutableInteractionSource() },
        indication = ripple(bounded = true, color = MistColors.PureWhite),
        onClick = {
          haptics.trigger(MistHapticEvent.TAP_LIGHT)
          onCheckedChange(!checked)
        }
      )
      .padding(horizontal = 16.dp, vertical = 10.dp)
      .then(tagModifier)
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        fontFamily = FunctionalSansFontFamily,
        fontSize = 14.5.sp,
        color = if (enabled) MistColors.OffWhite else MistColors.OffWhite.copy(alpha = 0.72f)
      )
      if (subtitle != null) {
        Text(
          text = subtitle,
          fontFamily = FunctionalSansFontFamily,
          fontSize = 12.sp,
          color = MistColors.FrostedGrey
        )
      }
    }
    Spacer(modifier = Modifier.width(12.dp))
    Switch(
      checked = checked,
      enabled = enabled,
      onCheckedChange = {
        haptics.trigger(MistHapticEvent.TAP_LIGHT)
        onCheckedChange(it)
      },
      colors = SwitchDefaults.colors(
        checkedThumbColor = MistColors.NearBlack,
        checkedTrackColor = MistColors.OffWhite,
        disabledCheckedThumbColor = MistColors.NearBlack,
        disabledCheckedTrackColor = MistColors.OffWhite.copy(alpha = 0.65f),
        uncheckedThumbColor = MistColors.MistGrey,
        uncheckedTrackColor = MistColors.SecondaryCharcoal,
        uncheckedBorderColor = MistColors.FrostedGrey.copy(alpha = 0.5f)
      )
    )
  }
}

@Composable
private fun NavigationPreferenceRow(
  title: String,
  subtitle: String,
  testTag: String,
  onClick: () -> Unit
) {
  val haptics = LocalMistHaptics.current
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 56.dp)
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = ripple(bounded = true, color = MistColors.PureWhite),
        onClick = {
          haptics.trigger(MistHapticEvent.TAP_LIGHT)
          onClick()
        }
      )
      .padding(horizontal = 16.dp, vertical = 12.dp)
      .testTag(testTag)
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = title,
        fontFamily = FunctionalSansFontFamily,
        fontSize = 14.5.sp,
        color = MistColors.OffWhite
      )
      Text(
        text = subtitle,
        fontFamily = FunctionalSansFontFamily,
        fontSize = 12.sp,
        color = MistColors.FrostedGrey
      )
    }
    Icon(
      imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
      contentDescription = null,
      tint = MistColors.FrostedGrey,
      modifier = Modifier.size(20.dp)
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> SegmentedPreferenceRow(
  title: String,
  options: List<T>,
  selected: T,
  label: (T) -> String,
  onSelect: (T) -> Unit,
  subtitle: String? = null,
  optionTestTag: ((T) -> String)? = null
) {
  val haptics = LocalMistHaptics.current
  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 16.dp, vertical = 12.dp)
  ) {
    Text(
      text = title,
      fontFamily = FunctionalSansFontFamily,
      fontSize = 14.5.sp,
      color = MistColors.OffWhite
    )
    if (subtitle != null) {
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = subtitle,
        fontFamily = FunctionalSansFontFamily,
        fontSize = 12.sp,
        color = MistColors.FrostedGrey
      )
    }
    Spacer(modifier = Modifier.height(10.dp))
    FlowRow(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      options.forEach { option ->
        val isSelected = option == selected
        val shape = RoundedCornerShape(10.dp)
        val tagModifier = optionTestTag?.let { Modifier.testTag(it(option)) } ?: Modifier
        Box(
          modifier = Modifier
            .then(tagModifier)
            .heightIn(min = 38.dp)
            .clip(shape)
            .background(
              if (isSelected) MistColors.OffWhite else MistColors.SecondaryCharcoal.copy(alpha = 0.7f)
            )
            .border(
              width = 0.75.dp,
              color = if (isSelected) MistColors.OffWhite else MistColors.FrostedPanelBorder,
              shape = shape
            )
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = ripple(bounded = true),
              onClick = {
                haptics.trigger(MistHapticEvent.TAP_LIGHT)
                onSelect(option)
              }
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
          contentAlignment = Alignment.Center
        ) {
          Text(
            text = label(option),
            fontFamily = FunctionalSansFontFamily,
            fontSize = 12.5.sp,
            maxLines = 1,
            softWrap = false,
            color = if (isSelected) MistColors.NearBlack else MistColors.OffWhite
          )
        }
      }
    }
  }
}
