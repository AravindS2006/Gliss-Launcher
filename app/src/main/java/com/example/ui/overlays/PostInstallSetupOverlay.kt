package com.example.ui.overlays

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Call
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SwipeUp
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.haptics.LocalMistHaptics
import com.example.core.haptics.MistHapticEvent
import com.example.data.preferences.HomeAlphabetVisibility
import com.example.data.preferences.IconStyle
import com.example.data.preferences.LauncherPreferences
import com.example.data.preferences.PerformanceProfile
import com.example.data.preferences.TypographyStyle
import com.example.ui.theme.EditorialDisplayFontFamily
import com.example.ui.theme.FunctionalSansFontFamily
import com.example.ui.theme.MistColors

private const val SETUP_STEP_COUNT = 4

@Composable
fun PostInstallSetupOverlay(
  currentStep: Int,
  preferences: LauncherPreferences,
  isDefaultLauncher: Boolean,
  onStepChange: (Int) -> Unit,
  onSetSwipeUpOpensDrawer: (Boolean) -> Unit,
  onSetHomeAlphabetVisibility: (HomeAlphabetVisibility) -> Unit,
  onSetShowLeftHiddenAlphabet: (Boolean) -> Unit,
  onSetIconStyle: (IconStyle) -> Unit,
  onSetUseSystemWallpaper: (Boolean) -> Unit,
  onSetGrayscaleWallpaper: (Boolean) -> Unit,
  onSetTypographyStyle: (TypographyStyle) -> Unit,
  onSetPerformanceProfile: (PerformanceProfile) -> Unit,
  onSetShowDrawerTopSearchBar: (Boolean) -> Unit,
  onSetHapticFeedback: (Boolean) -> Unit,
  onRequestDefaultHome: () -> Unit,
  onOpenCallCompatibility: () -> Unit,
  onFinishSetup: () -> Unit,
  onFinishAndTakeTour: () -> Unit,
  onSkipSetup: () -> Unit
) {
  val safeStep = currentStep.coerceIn(0, SETUP_STEP_COUNT - 1)
  val haptics = LocalMistHaptics.current

  BackHandler {
    if (safeStep > 0) {
      onStepChange(safeStep - 1)
    } else {
      onSkipSetup()
    }
  }

  val reveal = remember { Animatable(if (preferences.effectiveReducedMotion) 1f else 0f) }
  LaunchedEffect(preferences.effectiveReducedMotion) {
    if (preferences.effectiveReducedMotion) {
      reveal.snapTo(1f)
    } else {
      reveal.animateTo(
        targetValue = 1f,
        animationSpec = spring(dampingRatio = 0.84f, stiffness = Spring.StiffnessMedium)
      )
    }
  }

  val cardShape = remember { RoundedCornerShape(26.dp) }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color(0xD808090B))
      .windowInsetsPadding(WindowInsets.statusBars)
      .windowInsetsPadding(WindowInsets.navigationBars)
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = {}
      )
      .testTag("setup_wizard_overlay")
  ) {
    Box(
      modifier = Modifier
        .align(Alignment.Center)
        .padding(horizontal = 16.dp, vertical = 14.dp)
        .fillMaxWidth()
        .widthIn(max = 460.dp)
        .graphicsLayer {
          val p = reveal.value
          alpha = p.coerceIn(0f, 1f)
          val s = 0.95f + 0.05f * p
          scaleX = s
          scaleY = s
        }
        .clip(cardShape)
        .background(SETUP_CARD_FILL)
        .border(0.9.dp, SETUP_CARD_RIM, cardShape)
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(vertical = 16.dp)
      ) {
        // Header: Step Counter + Skip
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
        ) {
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(10.dp))
              .background(Color(0x1EFFFFFF))
              .border(0.6.dp, Color(0x36FFFFFF), RoundedCornerShape(10.dp))
              .padding(horizontal = 10.dp, vertical = 4.dp)
          ) {
            Text(
              text = "WELCOME · ${safeStep + 1} / $SETUP_STEP_COUNT",
              fontFamily = FunctionalSansFontFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = 10.5.sp,
              letterSpacing = 0.9.sp,
              maxLines = 1,
              softWrap = false,
              color = MistColors.OffWhite,
              modifier = Modifier.testTag("setup_step_counter")
            )
          }

          TextButton(
            onClick = {
              haptics.trigger(MistHapticEvent.TAP_LIGHT)
              onSkipSetup()
            },
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("setup_skip_button")
          ) {
            Text(
              text = stringResource(R.string.setup_skip),
              fontFamily = FunctionalSansFontFamily,
              fontSize = 13.sp,
              maxLines = 1,
              softWrap = false,
              color = MistColors.MistGrey
            )
          }
        }

        // Scrollable Step Content
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f, fill = false)
            .heightIn(max = 520.dp)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 8.dp),
          verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
          when (safeStep) {
            0 -> DrawerGestureSetupStep(
              preferences = preferences,
              onSetSwipeUpOpensDrawer = onSetSwipeUpOpensDrawer,
              onSetHomeAlphabetVisibility = onSetHomeAlphabetVisibility,
              onSetShowLeftHiddenAlphabet = onSetShowLeftHiddenAlphabet
            )
            1 -> ThemeSetupStep(
              preferences = preferences,
              onSetIconStyle = onSetIconStyle,
              onSetUseSystemWallpaper = onSetUseSystemWallpaper,
              onSetGrayscaleWallpaper = onSetGrayscaleWallpaper,
              onSetTypographyStyle = onSetTypographyStyle
            )
            2 -> PerformanceAndSearchSetupStep(
              preferences = preferences,
              onSetPerformanceProfile = onSetPerformanceProfile,
              onSetShowDrawerTopSearchBar = onSetShowDrawerTopSearchBar,
              onSetHapticFeedback = onSetHapticFeedback
            )
            else -> QuickGuideSetupStep(
              preferences = preferences,
              isDefaultLauncher = isDefaultLauncher,
              onRequestDefaultHome = onRequestDefaultHome,
              onOpenCallCompatibility = onOpenCallCompatibility
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Progress Indicator Dots
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically
        ) {
          repeat(SETUP_STEP_COUNT) { idx ->
            val selected = idx == safeStep
            Box(
              modifier = Modifier
                .padding(horizontal = 3.5.dp)
                .size(width = if (selected) 22.dp else 6.dp, height = 6.dp)
                .clip(CircleShape)
                .background(if (selected) MistColors.PureWhite else Color(0x45FFFFFF))
            )
          }
        }

        Spacer(modifier = Modifier.height(12.dp))
        HorizontalDivider(color = MistColors.HairlineDivider)
        Spacer(modifier = Modifier.height(10.dp))

        // Footer Controls
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
        ) {
          if (safeStep > 0) {
            TextButton(
              onClick = {
                haptics.trigger(MistHapticEvent.TAP_LIGHT)
                onStepChange(safeStep - 1)
              },
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("setup_back_button")
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = null,
                tint = MistColors.OffWhite,
                modifier = Modifier.size(16.dp)
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = stringResource(R.string.setup_back),
                fontFamily = FunctionalSansFontFamily,
                fontSize = 13.sp,
                maxLines = 1,
                softWrap = false,
                color = MistColors.OffWhite
              )
            }
          } else {
            Spacer(modifier = Modifier.width(4.dp))
          }

          val isLastStep = safeStep == SETUP_STEP_COUNT - 1
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            if (isLastStep) {
              TextButton(
                onClick = {
                  haptics.trigger(MistHapticEvent.TAP_LIGHT)
                  onFinishAndTakeTour()
                },
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("setup_take_tour_button")
              ) {
                Text(
                  text = stringResource(R.string.setup_finish_and_tour),
                  fontFamily = FunctionalSansFontFamily,
                  fontSize = 12.5.sp,
                  maxLines = 1,
                  softWrap = false,
                  color = MistColors.OffWhite
                )
              }
            }

            Button(
              onClick = {
                if (isLastStep) {
                  haptics.trigger(MistHapticEvent.CONFIRM)
                  onFinishSetup()
                } else {
                  haptics.trigger(MistHapticEvent.TAP_LIGHT)
                  onStepChange(safeStep + 1)
                }
              },
              shape = RoundedCornerShape(14.dp),
              colors = ButtonDefaults.buttonColors(
                containerColor = MistColors.PureWhite,
                contentColor = MistColors.NearBlack
              ),
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag(if (isLastStep) "setup_finish_button" else "setup_next_button")
            ) {
              Text(
                text = stringResource(if (isLastStep) R.string.setup_finish else R.string.setup_next),
                fontFamily = FunctionalSansFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                maxLines = 1,
                softWrap = false
              )
              if (!isLastStep) {
                Spacer(modifier = Modifier.width(6.dp))
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                  contentDescription = null,
                  modifier = Modifier.size(16.dp)
                )
              }
            }
          }
        }
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DrawerGestureSetupStep(
  preferences: LauncherPreferences,
  onSetSwipeUpOpensDrawer: (Boolean) -> Unit,
  onSetHomeAlphabetVisibility: (HomeAlphabetVisibility) -> Unit,
  onSetShowLeftHiddenAlphabet: (Boolean) -> Unit
) {
  SetupStepHeader(
    icon = Icons.Outlined.Gesture,
    badge = "STEP 1 · APP DRAWER GESTURE",
    title = "How should apps open?",
    subtitle = "Unlike standard launchers, swiping up on Home is OFF by default so your screen stays calm. Slide the A–Z edge rail to open apps — or enable Swipe Up below."
  )

  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(12.dp))
      .background(Color(0x1EFFFFFF))
      .border(0.6.dp, Color(0x36FFFFFF), RoundedCornerShape(12.dp))
      .padding(horizontal = 12.dp, vertical = 9.dp)
      .testTag("setup_trust_badge")
  ) {
    Icon(
      imageVector = Icons.Outlined.VerifiedUser,
      contentDescription = null,
      tint = MistColors.PureWhite,
      modifier = Modifier.size(16.dp)
    )
    Text(
      text = stringResource(R.string.trust_badge_headline),
      fontFamily = FunctionalSansFontFamily,
      fontWeight = FontWeight.Medium,
      fontSize = 11.5.sp,
      color = MistColors.OffWhite,
      modifier = Modifier.weight(1f)
    )
  }

  // Live miniature gesture visual preview
  DrawerGestureMiniDiagram(swipeUpEnabled = preferences.swipeUpOpensDrawer)

  SetupOptionCard(
    title = "Alphabet Slide Only",
    badge = "Gliss Default",
    subtitle = "Drag or tap along the right A–Z rail (or hidden left edge) to open & jump straight to any letter. Swiping up on Home does nothing.",
    selected = !preferences.swipeUpOpensDrawer,
    testTag = "setup_drawer_slide_only",
    onClick = { onSetSwipeUpOpensDrawer(false) }
  )

  SetupOptionCard(
    title = "Swipe Up & Alphabet Slide",
    badge = "Familiar",
    subtitle = "Swipe up anywhere on Home to open the full app list, plus slide the curved A–Z rails anytime.",
    selected = preferences.swipeUpOpensDrawer,
    testTag = "setup_drawer_swipe_and_slide",
    onClick = { onSetSwipeUpOpensDrawer(true) }
  )

  Column(
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(14.dp))
      .background(Color(0x16FFFFFF))
      .border(0.6.dp, Color(0x28FFFFFF), RoundedCornerShape(14.dp))
      .padding(horizontal = 14.dp, vertical = 10.dp)
  ) {
    Text(
      text = "A–Z EDGE STYLE",
      fontFamily = FunctionalSansFontFamily,
      fontWeight = FontWeight.SemiBold,
      fontSize = 10.sp,
      letterSpacing = 0.9.sp,
      color = MistColors.FrostedGrey
    )
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      SetupChip(
        label = "Visible A–Z Rail",
        selected = preferences.homeAlphabetVisibility == HomeAlphabetVisibility.VISIBLE,
        testTag = "setup_rail_visible",
        onClick = { onSetHomeAlphabetVisibility(HomeAlphabetVisibility.VISIBLE) }
      )
      SetupChip(
        label = "Invisible Edge",
        selected = preferences.homeAlphabetVisibility == HomeAlphabetVisibility.INVISIBLE_EDGE,
        testTag = "setup_rail_invisible",
        onClick = { onSetHomeAlphabetVisibility(HomeAlphabetVisibility.INVISIBLE_EDGE) }
      )
      SetupChip(
        label = if (preferences.showLeftHiddenAlphabet) "Left Edge: On" else "Left Edge: Off",
        selected = preferences.showLeftHiddenAlphabet,
        testTag = "setup_left_edge_toggle",
        onClick = { onSetShowLeftHiddenAlphabet(!preferences.showLeftHiddenAlphabet) }
      )
    }
  }
}

@Composable
private fun DrawerGestureMiniDiagram(swipeUpEnabled: Boolean) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(14.dp))
      .background(Color(0x20FFFFFF))
      .border(0.75.dp, Color(0x3DFFFFFF), RoundedCornerShape(14.dp))
      .padding(horizontal = 12.dp, vertical = 10.dp)
  ) {
    // Mini Phone Frame
    Box(
      modifier = Modifier
        .size(width = 56.dp, height = 74.dp)
        .clip(RoundedCornerShape(10.dp))
        .background(Color(0xE00C0D10))
        .border(0.9.dp, Color(0x66FFFFFF), RoundedCornerShape(10.dp))
        .padding(4.dp)
    ) {
      // Left hidden edge bar
      Box(
        modifier = Modifier
          .align(Alignment.CenterStart)
          .size(width = 3.dp, height = 38.dp)
          .clip(CircleShape)
          .background(Color(0x88FFFFFF))
      )
      // Right active A-Z bar
      Box(
        modifier = Modifier
          .align(Alignment.CenterEnd)
          .size(width = 4.dp, height = 44.dp)
          .clip(CircleShape)
          .background(MistColors.PureWhite)
      )
      // Center swipe up indicator
      Icon(
        imageVector = Icons.Outlined.SwipeUp,
        contentDescription = null,
        tint = if (swipeUpEnabled) MistColors.PureWhite else MistColors.FrostedGrey.copy(alpha = 0.32f),
        modifier = Modifier
          .align(Alignment.Center)
          .size(20.dp)
      )
    }

    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
      Text(
        text = if (swipeUpEnabled) {
          "Swipe Up + A–Z Slide Active"
        } else {
          "A–Z Edge Slide Active · Swipe Up Off"
        },
        fontFamily = FunctionalSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.5.sp,
        color = MistColors.PureWhite
      )
      Text(
        text = if (swipeUpEnabled) {
          "Swipe up anywhere on Home OR drag the right/left A–Z edge to open your apps."
        } else {
          "Slide your finger up or down the right A–Z letters (or left edge) to open & jump to apps."
        },
        fontFamily = FunctionalSansFontFamily,
        fontSize = 11.5.sp,
        lineHeight = 16.sp,
        color = MistColors.OffWhite.copy(alpha = 0.85f)
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThemeSetupStep(
  preferences: LauncherPreferences,
  onSetIconStyle: (IconStyle) -> Unit,
  onSetUseSystemWallpaper: (Boolean) -> Unit,
  onSetGrayscaleWallpaper: (Boolean) -> Unit,
  onSetTypographyStyle: (TypographyStyle) -> Unit
) {
  SetupStepHeader(
    icon = Icons.Outlined.Palette,
    badge = "STEP 2 · THEME & ATMOSPHERE",
    title = "Pick your theme & look",
    subtitle = "Choose monochrome sculpted icons or original full color, plus your wallpaper mood and clock typography."
  )

  IconThemeCard(
    title = "Obsidian Mono",
    subtitle = "Pure black & white OLED glass silhouettes — zero color clutter",
    swatchColors = listOf(Color(0xFFEDEDED), Color(0xFF9A9A9E), Color(0xFF3A3A3F)),
    selected = preferences.iconStyle == IconStyle.PURE_MONO,
    testTag = "setup_icon_pure_mono",
    onClick = { onSetIconStyle(IconStyle.PURE_MONO) }
  )

  IconThemeCard(
    title = "Prism Glass",
    subtitle = "Monochrome glass kissed with subtle brand color tints for fast spotting",
    swatchColors = listOf(Color(0xFFD6E8E2), Color(0xFFE7D3CC), Color(0xFFD2D8EE)),
    selected = preferences.iconStyle == IconStyle.DOT_MONO,
    testTag = "setup_icon_dot_mono",
    onClick = { onSetIconStyle(IconStyle.DOT_MONO) }
  )

  IconThemeCard(
    title = "Original Icons",
    subtitle = "Native full-color app icons in clean minimalist framing",
    swatchColors = listOf(Color(0xFF4285F4), Color(0xFF34A853), Color(0xFFEA4335)),
    selected = preferences.iconStyle == IconStyle.ORIGINAL,
    testTag = "setup_icon_original",
    onClick = { onSetIconStyle(IconStyle.ORIGINAL) }
  )

  Column(
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(14.dp))
      .background(Color(0x16FFFFFF))
      .border(0.6.dp, Color(0x28FFFFFF), RoundedCornerShape(14.dp))
      .padding(horizontal = 14.dp, vertical = 10.dp)
  ) {
    Text(
      text = "WALLPAPER TONE",
      fontFamily = FunctionalSansFontFamily,
      fontWeight = FontWeight.SemiBold,
      fontSize = 10.sp,
      letterSpacing = 0.9.sp,
      color = MistColors.FrostedGrey
    )
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      SetupChip(
        label = "Grayscale Mist",
        selected = !preferences.useSystemWallpaper && preferences.grayscaleWallpaper,
        testTag = "setup_wall_grayscale",
        onClick = {
          onSetUseSystemWallpaper(false)
          onSetGrayscaleWallpaper(true)
        }
      )
      SetupChip(
        label = "Full Color Mist",
        selected = !preferences.useSystemWallpaper && !preferences.grayscaleWallpaper,
        testTag = "setup_wall_color",
        onClick = {
          onSetUseSystemWallpaper(false)
          onSetGrayscaleWallpaper(false)
        }
      )
      SetupChip(
        label = "Device Wallpaper",
        selected = preferences.useSystemWallpaper,
        testTag = "setup_wall_system",
        onClick = { onSetUseSystemWallpaper(true) }
      )
    }

    Spacer(modifier = Modifier.height(2.dp))
    Text(
      text = "CLOCK TYPOGRAPHY",
      fontFamily = FunctionalSansFontFamily,
      fontWeight = FontWeight.SemiBold,
      fontSize = 10.sp,
      letterSpacing = 0.9.sp,
      color = MistColors.FrostedGrey
    )
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
      TypographyStyle.entries.forEach { style ->
        SetupChip(
          label = style.displayName,
          selected = preferences.typographyStyle == style,
          testTag = "setup_typo_${style.name.lowercase()}",
          onClick = { onSetTypographyStyle(style) }
        )
      }
    }
  }
}

@Composable
private fun PerformanceAndSearchSetupStep(
  preferences: LauncherPreferences,
  onSetPerformanceProfile: (PerformanceProfile) -> Unit,
  onSetShowDrawerTopSearchBar: (Boolean) -> Unit,
  onSetHapticFeedback: (Boolean) -> Unit
) {
  val haptics = LocalMistHaptics.current
  SetupStepHeader(
    icon = Icons.Outlined.BatteryChargingFull,
    badge = "STEP 3 · EFFICIENCY & SEARCH",
    title = "Efficiency & search layout",
    subtitle = "Both modes stay calm on battery with zero idle polling. Choose fluid Balanced glass or maximum Eco savings, and set how Search appears in your App Library."
  )

  SetupOptionCard(
    title = "Balanced",
    badge = "Recommended",
    subtitle = "Fluid GPU springs, subtle frosted glass & foreground-only icon caching — automatically pauses into Eco whenever Android Battery Saver turns on.",
    selected = preferences.performanceProfile == PerformanceProfile.BALANCED,
    testTag = "setup_perf_balanced",
    onClick = { onSetPerformanceProfile(PerformanceProfile.BALANCED) }
  )

  SetupOptionCard(
    title = "Eco",
    badge = "Battery Saver",
    subtitle = "Disables blur shaders, snaps transitions & minimizes icon memory to stretch every charge as far as possible.",
    selected = preferences.performanceProfile == PerformanceProfile.ECO,
    testTag = "setup_perf_eco",
    onClick = { onSetPerformanceProfile(PerformanceProfile.ECO) }
  )

  SetupOptionCard(
    title = "Top Search Bar + Bottom Button",
    badge = "Search",
    subtitle = "Shows a quick search pill above Recent apps plus the bottom-right search icon.",
    selected = preferences.showDrawerTopSearchBar,
    testTag = "setup_search_top_and_bottom",
    onClick = { onSetShowDrawerTopSearchBar(true) }
  )

  SetupOptionCard(
    title = "Bottom Search Button Only",
    badge = "Minimal",
    subtitle = "Keeps the top of your App Library clutter-free — tap the bottom-right search icon anytime.",
    selected = !preferences.showDrawerTopSearchBar,
    testTag = "setup_search_bottom_only",
    onClick = { onSetShowDrawerTopSearchBar(false) }
  )

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 52.dp)
      .clip(RoundedCornerShape(14.dp))
      .background(Color(0x16FFFFFF))
      .border(0.6.dp, Color(0x28FFFFFF), RoundedCornerShape(14.dp))
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = ripple(bounded = true),
        onClick = {
          haptics.trigger(MistHapticEvent.TAP_LIGHT)
          onSetHapticFeedback(!preferences.hapticFeedback)
        }
      )
      .padding(horizontal = 14.dp, vertical = 8.dp)
      .testTag("setup_haptics_toggle")
  ) {
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = "Haptic Feedback",
        fontFamily = FunctionalSansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.5.sp,
        color = MistColors.PureWhite
      )
      Text(
        text = "Crisp tactile ticks as you slide along the A–Z edge",
        fontFamily = FunctionalSansFontFamily,
        fontSize = 11.5.sp,
        color = MistColors.FrostedGrey
      )
    }
    Spacer(modifier = Modifier.width(8.dp))
    Switch(
      checked = preferences.hapticFeedback,
      onCheckedChange = {
        haptics.trigger(MistHapticEvent.TAP_LIGHT)
        onSetHapticFeedback(it)
      },
      colors = SwitchDefaults.colors(
        checkedThumbColor = MistColors.NearBlack,
        checkedTrackColor = MistColors.OffWhite,
        uncheckedThumbColor = MistColors.MistGrey,
        uncheckedTrackColor = MistColors.SecondaryCharcoal
      )
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun QuickGuideSetupStep(
  preferences: LauncherPreferences,
  isDefaultLauncher: Boolean,
  onRequestDefaultHome: () -> Unit,
  onOpenCallCompatibility: () -> Unit
) {
  val haptics = LocalMistHaptics.current
  SetupStepHeader(
    icon = Icons.Outlined.Home,
    badge = "STEP 4 · QUICK CONTROL GUIDE",
    title = "Three things to remember",
    subtitle = "Your preferences are saved live. Here is your quick map for everyday use:"
  )

  GuideTipCard(
    icon = Icons.Outlined.Gesture,
    title = if (preferences.swipeUpOpensDrawer) {
      "Open Apps: Swipe Up or Slide A–Z Edge"
    } else {
      "Open Apps: Slide A–Z Edge (Swipe Up is OFF)"
    },
    body = if (preferences.swipeUpOpensDrawer) {
      "Swipe up anywhere on Home to open all apps, or drag along the right A–Z rail (or hidden left edge) to jump straight to a letter."
    } else {
      "Vertical swipes on Home stay calm and do NOT open the drawer. Drag or tap the right A–Z rail (or left edge) to open and jump straight to any letter."
    },
    testTag = "setup_guide_drawer_card"
  )

  GuideTipCard(
    icon = Icons.Rounded.PowerSettingsNew,
    title = "Preferences & Quick Actions: Hold Bottom-Right",
    body = "Press & hold the bottom-right button anytime to open Gliss Preferences, Wallpaper Studio & Quick Actions. Tap it to lock your screen (or open Preferences).",
    testTag = "setup_guide_power_card"
  )

  GuideTipCard(
    icon = Icons.Outlined.Search,
    title = "Everything Stayed Offline & Tunable",
    body = "Active setup: ${preferences.iconStyle.displayName} · ${preferences.performanceProfile.displayName} · ${if (preferences.showDrawerTopSearchBar) "Top & Bottom Search" else "Bottom Search Only"}. Long-press any app icon to pin favorites or hide clutter.",
    testTag = "setup_guide_summary_card"
  )

  // Essential system actions: Default Home + Calls & Pop-ups
  Column(
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(14.dp))
      .background(Color(0x1EFFFFFF))
      .border(0.75.dp, Color(0x3DFFFFFF), RoundedCornerShape(14.dp))
      .padding(horizontal = 14.dp, vertical = 12.dp)
  ) {
    Text(
      text = "SYSTEM READINESS",
      fontFamily = FunctionalSansFontFamily,
      fontWeight = FontWeight.SemiBold,
      fontSize = 10.sp,
      letterSpacing = 0.9.sp,
      color = MistColors.FrostedGrey
    )
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
      modifier = Modifier.fillMaxWidth()
    ) {
      OutlinedButton(
        onClick = {
          haptics.trigger(MistHapticEvent.CONFIRM)
          onRequestDefaultHome()
        },
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.outlinedButtonColors(
          containerColor = if (isDefaultLauncher) Color(0x28FFFFFF) else Color.Transparent,
          contentColor = MistColors.PureWhite
        ),
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("setup_default_home_button")
      ) {
        Icon(
          imageVector = if (isDefaultLauncher) Icons.Rounded.CheckCircle else Icons.Outlined.Home,
          contentDescription = null,
          modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = if (isDefaultLauncher) "Default Home Active" else "Set as Default Home",
          fontFamily = FunctionalSansFontFamily,
          fontSize = 12.5.sp,
          maxLines = 1,
          softWrap = false,
          overflow = TextOverflow.Ellipsis
        )
      }

      OutlinedButton(
        onClick = {
          haptics.trigger(MistHapticEvent.TAP_LIGHT)
          onOpenCallCompatibility()
        },
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.outlinedButtonColors(
          containerColor = Color.Transparent,
          contentColor = MistColors.PureWhite
        ),
        modifier = Modifier
          .heightIn(min = 48.dp)
          .testTag("setup_call_compat_button")
      ) {
        Icon(
          imageVector = Icons.Outlined.Call,
          contentDescription = null,
          modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "Calls & Pop-ups",
          fontFamily = FunctionalSansFontFamily,
          fontSize = 12.5.sp,
          maxLines = 1,
          softWrap = false,
          overflow = TextOverflow.Ellipsis
        )
      }
    }
  }
}

@Composable
private fun SetupStepHeader(
  icon: ImageVector,
  badge: String,
  title: String,
  subtitle: String
) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(verticalAlignment = Alignment.CenterVertically) {
      Box(
        modifier = Modifier
          .size(40.dp)
          .clip(RoundedCornerShape(12.dp))
          .background(Color(0x24FFFFFF))
          .border(0.7.dp, Color(0x42FFFFFF), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
      ) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          tint = MistColors.PureWhite,
          modifier = Modifier.size(20.dp)
        )
      }
      Spacer(modifier = Modifier.width(12.dp))
      Text(
        text = badge,
        fontFamily = FunctionalSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.5.sp,
        letterSpacing = 1.0.sp,
        color = MistColors.MistGrey.copy(alpha = 0.88f),
        modifier = Modifier.weight(1f)
      )
    }
    Text(
      text = title,
      fontFamily = EditorialDisplayFontFamily,
      fontSize = 25.sp,
      lineHeight = 29.sp,
      color = MistColors.PureWhite,
      modifier = Modifier.testTag("setup_step_title")
    )
    Text(
      text = subtitle,
      fontFamily = FunctionalSansFontFamily,
      fontSize = 12.5.sp,
      lineHeight = 18.sp,
      color = MistColors.OffWhite.copy(alpha = 0.86f)
    )
  }
}

@Composable
private fun SetupOptionCard(
  title: String,
  badge: String,
  subtitle: String,
  selected: Boolean,
  testTag: String,
  onClick: () -> Unit
) {
  val haptics = LocalMistHaptics.current
  val shape = RoundedCornerShape(16.dp)
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 56.dp)
      .clip(shape)
      .background(if (selected) Color(0x2AFFFFFF) else Color(0x12FFFFFF))
      .border(
        width = if (selected) 1.2.dp else 0.7.dp,
        color = if (selected) MistColors.PureWhite else Color(0x32FFFFFF),
        shape = shape
      )
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = ripple(bounded = true),
        onClick = {
          haptics.trigger(MistHapticEvent.CONFIRM)
          onClick()
        }
      )
      .padding(horizontal = 14.dp, vertical = 12.dp)
      .testTag(testTag)
  ) {
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
      ) {
        Text(
          text = title,
          fontFamily = FunctionalSansFontFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = 14.sp,
          color = MistColors.PureWhite
        )
        Box(
          modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) MistColors.PureWhite else Color(0x24FFFFFF))
            .padding(horizontal = 7.dp, vertical = 2.dp)
        ) {
          Text(
            text = badge,
            fontFamily = FunctionalSansFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.sp,
            color = if (selected) MistColors.NearBlack else MistColors.OffWhite
          )
        }
      }
      Text(
        text = subtitle,
        fontFamily = FunctionalSansFontFamily,
        fontSize = 12.sp,
        lineHeight = 16.5.sp,
        color = MistColors.OffWhite.copy(alpha = 0.84f)
      )
    }
    Spacer(modifier = Modifier.width(10.dp))
    Box(
      modifier = Modifier
        .size(22.dp)
        .clip(CircleShape)
        .background(if (selected) MistColors.PureWhite else Color.Transparent)
        .border(
          width = 1.4.dp,
          color = if (selected) MistColors.PureWhite else MistColors.MistGrey.copy(alpha = 0.65f),
          shape = CircleShape
        ),
      contentAlignment = Alignment.Center
    ) {
      if (selected) {
        Icon(
          imageVector = Icons.Rounded.CheckCircle,
          contentDescription = "Selected",
          tint = MistColors.NearBlack,
          modifier = Modifier.size(18.dp)
        )
      }
    }
  }
}

@Composable
private fun IconThemeCard(
  title: String,
  subtitle: String,
  swatchColors: List<Color>,
  selected: Boolean,
  testTag: String,
  onClick: () -> Unit
) {
  val haptics = LocalMistHaptics.current
  val shape = RoundedCornerShape(16.dp)
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 56.dp)
      .clip(shape)
      .background(if (selected) Color(0x2AFFFFFF) else Color(0x12FFFFFF))
      .border(
        width = if (selected) 1.2.dp else 0.7.dp,
        color = if (selected) MistColors.PureWhite else Color(0x32FFFFFF),
        shape = shape
      )
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = ripple(bounded = true),
        onClick = {
          haptics.trigger(MistHapticEvent.CONFIRM)
          onClick()
        }
      )
      .padding(horizontal = 14.dp, vertical = 11.dp)
      .testTag(testTag)
  ) {
    Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
      swatchColors.forEach { swatch ->
        Box(
          modifier = Modifier
            .size(20.dp)
            .clip(CircleShape)
            .background(swatch)
            .border(1.dp, Color(0x99111216), CircleShape)
        )
      }
    }
    Spacer(modifier = Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Text(
        text = title,
        fontFamily = FunctionalSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        color = MistColors.PureWhite
      )
      Text(
        text = subtitle,
        fontFamily = FunctionalSansFontFamily,
        fontSize = 11.5.sp,
        lineHeight = 16.sp,
        color = MistColors.OffWhite.copy(alpha = 0.84f)
      )
    }
    if (selected) {
      Spacer(modifier = Modifier.width(8.dp))
      Icon(
        imageVector = Icons.Rounded.CheckCircle,
        contentDescription = "Selected",
        tint = MistColors.PureWhite,
        modifier = Modifier.size(20.dp)
      )
    }
  }
}

@Composable
private fun GuideTipCard(
  icon: ImageVector,
  title: String,
  body: String,
  testTag: String
) {
  Row(
    verticalAlignment = Alignment.Top,
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(14.dp))
      .background(Color(0x16FFFFFF))
      .border(0.65.dp, Color(0x2EFFFFFF), RoundedCornerShape(14.dp))
      .padding(horizontal = 13.dp, vertical = 11.dp)
      .testTag(testTag)
  ) {
    Box(
      modifier = Modifier
        .size(32.dp)
        .clip(RoundedCornerShape(10.dp))
        .background(Color(0x24FFFFFF)),
      contentAlignment = Alignment.Center
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MistColors.PureWhite,
        modifier = Modifier.size(17.dp)
      )
    }
    Spacer(modifier = Modifier.width(11.dp))
    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
      Text(
        text = title,
        fontFamily = FunctionalSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        color = MistColors.PureWhite
      )
      Text(
        text = body,
        fontFamily = FunctionalSansFontFamily,
        fontSize = 12.sp,
        lineHeight = 17.sp,
        color = MistColors.OffWhite.copy(alpha = 0.84f)
      )
    }
  }
}

@Composable
private fun SetupChip(
  label: String,
  selected: Boolean,
  testTag: String,
  onClick: () -> Unit
) {
  val haptics = LocalMistHaptics.current
  val shape = RoundedCornerShape(10.dp)
  Box(
    modifier = Modifier
      .testTag(testTag)
      .minimumInteractiveComponentSize()
      .heightIn(min = 40.dp)
      .clip(shape)
      .background(if (selected) MistColors.OffWhite else MistColors.SecondaryCharcoal.copy(alpha = 0.72f))
      .border(
        width = 0.75.dp,
        color = if (selected) MistColors.OffWhite else MistColors.FrostedPanelBorder,
        shape = shape
      )
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = ripple(bounded = true),
        onClick = {
          haptics.trigger(MistHapticEvent.TAP_LIGHT)
          onClick()
        }
      )
      .padding(horizontal = 12.dp, vertical = 8.dp),
    contentAlignment = Alignment.Center
  ) {
    Text(
      text = label,
      fontFamily = FunctionalSansFontFamily,
      fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
      fontSize = 12.sp,
      maxLines = 1,
      softWrap = false,
      color = if (selected) MistColors.NearBlack else MistColors.OffWhite
    )
  }
}

private val SETUP_CARD_FILL = Brush.verticalGradient(
  colors = listOf(Color(0xF51C1D22), Color(0xF7111216))
)

private val SETUP_CARD_RIM = Brush.linearGradient(
  colors = listOf(MistColors.SpecularRimTop, MistColors.SpecularRimMid, MistColors.SpecularRimBottom)
)
