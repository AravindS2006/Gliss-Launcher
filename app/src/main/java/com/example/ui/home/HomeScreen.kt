package com.example.ui.home

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.graphics.AppIconCache
import com.example.core.haptics.LocalMistHaptics
import com.example.core.haptics.MistHapticEvent
import com.example.data.apps.AppInfo
import com.example.data.preferences.HomeAlphabetVisibility
import com.example.data.preferences.QuickActionMode
import com.example.data.preferences.TypographyStyle
import com.example.data.workspace.AppFolder
import com.example.data.workspace.MicroWidgetKind
import com.example.platform.ClockSnapshot
import com.example.ui.LauncherUiState
import com.example.ui.components.AlphabetRail
import com.example.ui.components.AlphabetRailSide
import com.example.ui.components.ClockView
import com.example.ui.components.FloatingCircleButton
import com.example.ui.components.GlassSurface
import com.example.ui.components.LeftAlphabetEdgeSensor
import com.example.ui.components.MistAppIcon
import com.example.ui.components.MusicBanner
import com.example.ui.components.rememberAlphabetRailController
import com.example.ui.overlays.HomeFolderTile
import com.example.ui.theme.FunctionalSansFontFamily
import com.example.ui.theme.MistColors
import com.example.ui.theme.appLabelTextStyle

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
fun HomeScreen(
  uiState: LauncherUiState,
  clockSnapshot: ClockSnapshot,
  iconCache: AppIconCache,
  drawerProgressProvider: () -> Float,
  activeHomeScrubSide: AlphabetRailSide? = null,
  onScrubToDrawerSection: (String, AlphabetRailSide) -> Unit,
  onOpenDrawer: () -> Unit = {},
  onSwipeUpPullChanged: (Float) -> Unit = {},
  onScrubPullChanged: (Float) -> Unit = {},
  onContinuousScrub: ((Float) -> Unit)? = null,
  onScrubDragEnd: () -> Unit,
  onLaunchApp: (AppInfo) -> Unit,
  onLongPressApp: (AppInfo) -> Unit,
  onPowerButtonTap: () -> Unit,
  onPowerButtonLongPress: () -> Unit,
  onClockClick: () -> Unit,
  onDateClick: () -> Unit,
  onRequestDefaultHome: () -> Unit,
  onStartTour: () -> Unit,
  onOpenSetupWizard: () -> Unit = {},
  onDismissOnboarding: () -> Unit,
  onDismissQuickActionsHint: () -> Unit = {},
  onMediaTogglePlayPause: () -> Unit = {},
  onMediaSkipPrevious: () -> Unit = {},
  onMediaSkipNext: () -> Unit = {},
  onMediaSeekTo: (Long) -> Unit = {},
  onMediaSeekRelative: (Long) -> Unit = {},
  onMediaVolumeChange: (Int) -> Unit = {},
  onMediaOpenPlayer: () -> Unit = {},
  onBatteryWidgetClick: () -> Unit = {},
  onToggleEcoMode: () -> Unit = {},
  onAgendaWidgetClick: () -> Unit = {},
  onNotesWidgetClick: () -> Unit = {},
  onFocusSessionClick: () -> Unit = {},
  onOpenFolder: (AppFolder) -> Unit = {},
  onManageFolders: () -> Unit = {},
  modifier: Modifier = Modifier
) {
  val prefs = uiState.preferences
  val haptics = LocalMistHaptics.current
  val density = LocalDensity.current
  val homeRailController = rememberAlphabetRailController()

  val availableSections = remember(uiState.sections) {
    uiState.sections.map { it.header }.toSet()
  }

  val currentSwipeUpEnabled by rememberUpdatedState(prefs.swipeUpOpensDrawer)
  val currentHapticsEnabled by rememberUpdatedState(prefs.hapticFeedback)
  val currentOnOpenDrawer by rememberUpdatedState(onOpenDrawer)
  val currentOnSwipeUpPullChanged by rememberUpdatedState(onSwipeUpPullChanged)
  val swipeTriggerPx = with(density) { 54.dp.toPx() }
  val swipeFlingVelocityPx = with(density) { 420.dp.toPx() }
  var swipeUpAccumulatedPx by remember { mutableFloatStateOf(0f) }

  fun updateSwipePull(nextPx: Float) {
    val clamped = nextPx.coerceIn(0f, swipeTriggerPx * 2.2f)
    swipeUpAccumulatedPx = clamped
    currentOnSwipeUpPullChanged((clamped / swipeTriggerPx).coerceIn(0f, 1f))
  }

  fun finishSwipeUp(velocityY: Float) {
    val triggered = currentSwipeUpEnabled && (
      swipeUpAccumulatedPx >= swipeTriggerPx ||
        (swipeUpAccumulatedPx >= swipeTriggerPx * 0.28f && velocityY <= -swipeFlingVelocityPx)
      )
    swipeUpAccumulatedPx = 0f
    currentOnSwipeUpPullChanged(0f)
    if (triggered) {
      if (currentHapticsEnabled) {
        haptics.trigger(MistHapticEvent.CONFIRM)
      }
      currentOnOpenDrawer()
    }
  }

  val homeSwipeNestedScroll = remember(swipeTriggerPx, swipeFlingVelocityPx) {
    object : NestedScrollConnection {
      override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (!currentSwipeUpEnabled || source != NestedScrollSource.UserInput) return Offset.Zero
        if (swipeUpAccumulatedPx > 0f && available.y > 0f) {
          val prev = swipeUpAccumulatedPx
          val next = (prev - available.y).coerceAtLeast(0f)
          updateSwipePull(next)
          return Offset(0f, prev - next)
        }
        return Offset.Zero
      }

      override fun onPostScroll(
        consumed: Offset,
        available: Offset,
        source: NestedScrollSource
      ): Offset {
        if (!currentSwipeUpEnabled || source != NestedScrollSource.UserInput) return Offset.Zero
        if (available.y < 0f) {
          updateSwipePull(swipeUpAccumulatedPx - available.y)
          return Offset(0f, available.y)
        }
        return Offset.Zero
      }

      override suspend fun onPreFling(available: Velocity): Velocity {
        if (swipeUpAccumulatedPx > 0f) {
          finishSwipeUp(available.y)
          return available
        }
        return Velocity.Zero
      }
    }
  }

  val homeCanvasSwipeModifier = if (prefs.swipeUpOpensDrawer) {
    Modifier
      .nestedScroll(homeSwipeNestedScroll)
      .pointerInput(swipeTriggerPx, swipeFlingVelocityPx) {
        val velocityTracker = VelocityTracker()
        detectVerticalDragGestures(
          onDragStart = {
            velocityTracker.resetTracking()
            swipeUpAccumulatedPx = 0f
            currentOnSwipeUpPullChanged(0f)
          },
          onVerticalDrag = { change, dragAmount ->
            velocityTracker.addPosition(change.uptimeMillis, change.position)
            if (dragAmount < 0f || swipeUpAccumulatedPx > 0f) {
              updateSwipePull(swipeUpAccumulatedPx - dragAmount)
              change.consume()
            }
          },
          onDragEnd = {
            finishSwipeUp(velocityTracker.calculateVelocity().y)
          },
          onDragCancel = {
            swipeUpAccumulatedPx = 0f
            currentOnSwipeUpPullChanged(0f)
          }
        )
      }
  } else {
    Modifier
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .testTag("home_screen")
      .windowInsetsPadding(WindowInsets.statusBars)
      .windowInsetsPadding(WindowInsets.navigationBars)
      .padding(top = 18.dp, bottom = 9.dp)
  ) {
    val useSans = prefs.typographyStyle == TypographyStyle.CLEAN_SANS

    // Isolate the Home swipe-up drawer gesture to the canvas layer so sibling edge controls
    // (especially the bottom-right lock button and alphabet rails) never lose taps to tiny thumb drift.
    Box(
      modifier = Modifier
        .fillMaxSize()
        .then(homeCanvasSwipeModifier)
    ) {
      // Zero-cost static adaptive edge scrim only when wallpaper edges are bright
      if (uiState.wallpaper.isEdgesBright && prefs.homeAlphabetVisibility == HomeAlphabetVisibility.VISIBLE) {
        Box(
          modifier = Modifier
            .align(Alignment.CenterEnd)
            .width(56.dp)
            .fillMaxHeight()
            .graphicsLayer {
              val p = drawerProgressProvider()
              alpha = (1f - p * 1.4f).coerceIn(0f, 1f)
            }
            .background(RIGHT_EDGE_CONTRAST_SCRIM)
        )
      }

      // Main Home Column: inset 28dp from left edge to preserve an ergonomic hidden left scrub gutter
      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(
            start = 28.dp,
            end = 44.dp,
            bottom = 77.dp
          )
          .graphicsLayer {
            val p = drawerProgressProvider()
            alpha = (1f - p * 1.32f).coerceIn(0f, 1f)
            translationY = -p * 28.dp.toPx()
            if (!prefs.effectiveReducedMotion && p > 0.001f) {
              val s = 1f - (0.042f * p)
              scaleX = s
              scaleY = s
            }
          }
      ) {
      Spacer(modifier = Modifier.height(20.dp))

      ClockView(
        snapshot = clockSnapshot,
        showClock = prefs.showClock,
        showDate = prefs.showDate,
        isTopBright = uiState.wallpaper.isTopBright,
        typographyStyle = prefs.typographyStyle,
        lowPowerMode = prefs.effectiveLowEffects,
        onClockClick = onClockClick,
        onDateClick = onDateClick
      )

      Spacer(modifier = Modifier.height(10.dp))

      if (uiState.activeFocusMinutesLeft > 0) {
        ActiveFocusSessionPill(
          remainingMinutes = uiState.activeFocusMinutesLeft,
          isTopBright = uiState.wallpaper.isTopBright,
          onClick = onFocusSessionClick
        )
        Spacer(modifier = Modifier.height(8.dp))
      }

      if (prefs.showMicroWidgets) {
        val enabledKinds = remember(
          prefs.microWidgetBatteryEnabled,
          prefs.microWidgetAgendaEnabled,
          prefs.microWidgetNotesEnabled
        ) {
          buildList {
            if (prefs.microWidgetBatteryEnabled) add(MicroWidgetKind.BATTERY)
            if (prefs.microWidgetAgendaEnabled) add(MicroWidgetKind.AGENDA)
            if (prefs.microWidgetNotesEnabled) add(MicroWidgetKind.NOTES)
          }
        }
        val pinnedNote = remember(prefs.quickNotes) {
          prefs.quickNotes.firstOrNull { it.isPinned } ?: prefs.quickNotes.firstOrNull()
        }
        if (enabledKinds.isNotEmpty()) {
          MicroWidgetStrip(
            enabledKinds = enabledKinds,
            battery = uiState.batterySnapshot,
            isEcoMode = prefs.isEcoMode,
            isAutoEco = prefs.isAutoEcoBySystemSaver,
            nextEvent = uiState.nextAgendaEvent,
            agendaCalendarOptIn = prefs.agendaCalendarOptIn,
            hasCalendarPermission = uiState.hasCalendarPermission,
            pinnedNote = pinnedNote,
            noteCount = prefs.quickNotes.size,
            isTopBright = uiState.wallpaper.isTopBright,
            lowEffects = prefs.effectiveLowEffects,
            onBatteryClick = onBatteryWidgetClick,
            onToggleEcoMode = onToggleEcoMode,
            onAgendaClick = onAgendaWidgetClick,
            onNotesClick = onNotesWidgetClick
          )
          Spacer(modifier = Modifier.height(10.dp))
        }
      }

      MusicBanner(
        media = uiState.activeMedia,
        musicBannerEnabled = prefs.musicBannerEnabled,
        showWhenPaused = prefs.musicBannerShowWhenPaused,
        accentGlowEnabled = prefs.musicBannerAccentGlow,
        reducedMotion = prefs.effectiveReducedMotion,
        lowPowerMode = prefs.effectiveLowEffects,
        onTogglePlayPause = onMediaTogglePlayPause,
        onSkipPrevious = onMediaSkipPrevious,
        onSkipNext = onMediaSkipNext,
        onSeekTo = onMediaSeekTo,
        onSeekRelative = onMediaSeekRelative,
        onVolumeChange = onMediaVolumeChange,
        onOpenPlayer = onMediaOpenPlayer,
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 420.dp)
      )

      // Compact icon-only favorite rail offset past the invisible left scrub gutter
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth(),
        contentAlignment = Alignment.TopStart
      ) {
        Column(
          modifier = Modifier
            .verticalScroll(rememberScrollState())
            .testTag("home_favorites_rail"),
          verticalArrangement = Arrangement.spacedBy(14.dp),
          horizontalAlignment = Alignment.Start
        ) {
          uiState.homeShortcutApps.forEach { app ->
            val interactionSource = remember(app.componentKey) { MutableInteractionSource() }
            val isPressed by interactionSource.collectIsPressedAsState()

            val rowModifier = if (prefs.showHomeLabels) {
              Modifier
                .clip(RoundedCornerShape(22.dp))
                .padding(start = 2.dp, end = 10.dp, top = 2.dp, bottom = 2.dp)
            } else {
              Modifier
                .clip(RoundedCornerShape(22.dp))
                .padding(horizontal = 2.dp, vertical = 2.dp)
            }

            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier
                .testTag("home_favorite_${app.packageName}")
                .heightIn(min = 48.dp)
                .then(rowModifier)
                .combinedClickable(
                  interactionSource = interactionSource,
                  indication = ripple(bounded = true, color = MistColors.PureWhite.copy(alpha = 0.25f)),
                  onClick = {
                    haptics.trigger(MistHapticEvent.CONFIRM)
                    onLaunchApp(app)
                  },
                  onLongClick = {
                    haptics.trigger(MistHapticEvent.LONG_PRESS)
                    onLongPressApp(app)
                  }
                )
                .semantics { contentDescription = app.label }
            ) {
              MistAppIcon(
                app = app,
                iconCache = iconCache,
                iconStyle = prefs.iconStyle,
                tileSize = prefs.iconSize.homeTileDp.dp,
                isPressed = isPressed,
                reducedMotion = prefs.effectiveReducedMotion,
                lowPowerMode = prefs.effectiveLowEffects,
                highContrastBackdrop = uiState.wallpaper.isMiddleBright
              )

              if (prefs.showHomeLabels) {
                Spacer(modifier = Modifier.width(12.dp))
                Text(
                  text = app.label,
                  style = appLabelTextStyle(
                    isItalic = prefs.typographyStyle == TypographyStyle.SERIF_ITALIC,
                    useSans = useSans
                  ).copy(
                    shadow = if (prefs.effectiveLowEffects) {
                      null
                    } else {
                      androidx.compose.ui.graphics.Shadow(
                        color = Color(if (uiState.wallpaper.isMiddleBright) 0xB8000000.toInt() else 0x72000000),
                        offset = androidx.compose.ui.geometry.Offset(0f, 1.5f),
                        blurRadius = if (uiState.wallpaper.isMiddleBright) 8f else 5f
                      )
                    }
                  ),
                  color = MistColors.OffWhite.copy(alpha = 0.96f),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.widthIn(max = 190.dp)
                )
              }
            }
          }

          if (uiState.pinnedHomeFolders.isNotEmpty()) {
            val appByKey = remember(uiState.visibleApps) {
              uiState.visibleApps.associateBy { it.componentKey }
            }
            uiState.pinnedHomeFolders.forEach { folder ->
              val previewApps = remember(folder, appByKey) {
                folder.appKeys.mapNotNull { appByKey[it] }.take(4)
              }
              HomeFolderTile(
                folder = folder,
                previewApps = previewApps,
                showLabel = prefs.showHomeLabels,
                tileSize = prefs.iconSize.homeTileDp.dp,
                iconCache = iconCache,
                iconStyle = prefs.iconStyle,
                reducedMotion = prefs.effectiveReducedMotion,
                lowPowerMode = prefs.effectiveLowEffects,
                onClick = { onOpenFolder(folder) },
                onLongClick = onManageFolders
              )
            }
          }
        }
      }
    }
    }

    // Left-edge single-Box touch sensor driving the SAME single shared Home A-Z wave & drawer controller
    val showHomeLeftRail = prefs.showLeftHiddenAlphabet &&
      (!uiState.isDrawerOpen || activeHomeScrubSide == AlphabetRailSide.LEFT)
    if (showHomeLeftRail) {
      Box(
        modifier = Modifier
          .align(Alignment.CenterStart)
          .fillMaxHeight()
          .padding(top = 52.dp, bottom = 87.dp)
          .testTag("home_left_alphabet_rail_container"),
        contentAlignment = Alignment.CenterStart
      ) {
        LeftAlphabetEdgeSensor(
          controller = homeRailController,
          hapticEnabled = prefs.hapticFeedback,
          onSelectKey = { onScrubToDrawerSection(it, AlphabetRailSide.LEFT) },
          onDragPullChanged = onScrubPullChanged,
          onContinuousScrub = onContinuousScrub,
          onDragEnd = onScrubDragEnd
        )
      }
    }

    // Single right-edge curved Alphabet Rail (shared with left-edge sensor; mutually exclusive with Drawer's rail)
    val showHomeRightRail = !uiState.isDrawerOpen ||
      activeHomeScrubSide == AlphabetRailSide.RIGHT ||
      activeHomeScrubSide == AlphabetRailSide.LEFT
    if (showHomeRightRail) {
      Box(
        modifier = Modifier
          .align(Alignment.CenterEnd)
          .fillMaxHeight()
          .padding(top = 52.dp, bottom = 87.dp, end = 6.dp)
          .testTag("home_alphabet_rail_container"),
        contentAlignment = Alignment.CenterEnd
      ) {
        AlphabetRail(
          controller = homeRailController,
          availableSections = availableSections,
          activeKeyProvider = { null },
          hasFavorites = uiState.favoriteApps.isNotEmpty(),
          hapticEnabled = prefs.hapticFeedback,
          side = AlphabetRailSide.RIGHT,
          invisibleMode = prefs.homeAlphabetVisibility == HomeAlphabetVisibility.INVISIBLE_EDGE,
          reducedMotion = prefs.effectiveReducedMotion,
          useSansBubble = useSans,
          isEdgeBright = uiState.wallpaper.isEdgesBright,
          onSelectKey = { onScrubToDrawerSection(it, AlphabetRailSide.RIGHT) },
          onDragPullChanged = onScrubPullChanged,
          onContinuousScrub = onContinuousScrub,
          onDragEnd = onScrubDragEnd
        )
      }
    }

    // Subtle non-blocking A-Z edge pointer pill when swipe-up is off and user hasn't finished tour yet
    val showAlphabetHintPill = !prefs.swipeUpOpensDrawer &&
      !prefs.walkthroughCompleted &&
      !prefs.onboardingDismissed &&
      !uiState.isDrawerOpen &&
      !uiState.showSetupWizard &&
      !uiState.showWalkthrough
    if (showAlphabetHintPill) {
      GlassSurface(
        modifier = Modifier
          .align(Alignment.CenterEnd)
          .padding(end = 36.dp)
          .graphicsLayer {
            val p = drawerProgressProvider()
            alpha = (1f - p * 1.6f).coerceIn(0f, 1f)
          }
          .clip(RoundedCornerShape(14.dp))
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = ripple(bounded = true, color = MistColors.PureWhite),
            onClick = {
              haptics.trigger(MistHapticEvent.CONFIRM)
              onOpenDrawer()
            }
          )
          .testTag("home_alphabet_hint_pill"),
        shape = RoundedCornerShape(14.dp)
      ) {
        Text(
          text = stringResource(R.string.home_alphabet_edge_hint),
          fontFamily = FunctionalSansFontFamily,
          fontWeight = FontWeight.Medium,
          fontSize = 11.5.sp,
          color = MistColors.OffWhite,
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
        )
      }
    }

    // Subtle first-run onboarding & tour pill (leaves edges and power button unobstructed)
    val showOnboardingPill = !prefs.onboardingDismissed && (!uiState.isDefaultLauncher || !prefs.walkthroughCompleted)
    if (showOnboardingPill) {
      val needsDefaultPrompt = !uiState.isDefaultLauncher
      GlassSurface(
        modifier = Modifier
          .align(Alignment.BottomStart)
          .padding(start = 20.dp, end = 92.dp, bottom = 15.dp)
          .widthIn(max = 320.dp)
          .graphicsLayer {
            val p = drawerProgressProvider()
            alpha = (1f - p * 1.4f).coerceIn(0f, 1f)
          }
          .testTag("default_home_onboarding"),
        shape = RoundedCornerShape(18.dp)
      ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
          Text(
            text = stringResource(
              if (needsDefaultPrompt) R.string.onboarding_title else R.string.onboarding_tour_only_title
            ),
            fontFamily = FunctionalSansFontFamily,
            fontSize = 13.sp,
            color = MistColors.OffWhite
          )
          Spacer(modifier = Modifier.height(3.dp))
          Text(
            text = stringResource(
              if (needsDefaultPrompt) R.string.onboarding_body else R.string.onboarding_tour_only_body
            ),
            fontFamily = FunctionalSansFontFamily,
            fontSize = 11.5.sp,
            lineHeight = 16.sp,
            color = MistColors.MistGrey.copy(alpha = 0.85f)
          )
          Spacer(modifier = Modifier.height(6.dp))
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
          ) {
            TextButton(
              onClick = {
                haptics.trigger(MistHapticEvent.CONFIRM)
                onOpenSetupWizard()
              },
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("home_open_setup_button")
            ) {
              Text(
                text = stringResource(R.string.onboarding_setup_guide),
                fontFamily = FunctionalSansFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                maxLines = 1,
                softWrap = false,
                color = MistColors.PureWhite
              )
            }
            if (!prefs.walkthroughCompleted) {
              TextButton(
                onClick = {
                  haptics.trigger(MistHapticEvent.CONFIRM)
                  onStartTour()
                },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("home_start_tour_button")
              ) {
                Text(
                  text = stringResource(R.string.onboarding_start_tour),
                  fontFamily = FunctionalSansFontFamily,
                  fontSize = 12.sp,
                  maxLines = 1,
                  softWrap = false,
                  color = MistColors.PureWhite
                )
              }
            }
            if (needsDefaultPrompt) {
              TextButton(
                onClick = {
                  haptics.trigger(MistHapticEvent.CONFIRM)
                  onRequestDefaultHome()
                },
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .testTag("onboarding_set_default_button")
              ) {
                Text(
                  text = stringResource(R.string.onboarding_cta),
                  fontFamily = FunctionalSansFontFamily,
                  fontSize = 12.sp,
                  maxLines = 1,
                  softWrap = false,
                  color = MistColors.PureWhite
                )
              }
            }
            TextButton(
              onClick = {
                haptics.trigger(MistHapticEvent.TAP_LIGHT)
                onDismissOnboarding()
              },
              contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("onboarding_dismiss_button")
            ) {
              Text(
                text = stringResource(R.string.onboarding_dismiss),
                fontFamily = FunctionalSansFontFamily,
                fontSize = 12.sp,
                maxLines = 1,
                softWrap = false,
                color = MistColors.FrostedGrey
              )
            }
          }
        }
      }
    }

    val hasLinkedLockApp = uiState.linkedLockApp != null
    val isAdaptiveSettingsFallback = prefs.quickActionMode == QuickActionMode.LOCK_SCREEN &&
      !hasLinkedLockApp &&
      !uiState.isAccessibilityLockEnabled &&
      prefs.accessibilityLockDeclined

    // Self-dismissing frosted tip above Power/Settings icon when user skips/dismisses tour before discovering long-press
    val showPowerHoldHint = !showOnboardingPill &&
      !uiState.isDrawerOpen &&
      prefs.quickActionMode == QuickActionMode.LOCK_SCREEN &&
      !prefs.quickActionsDiscovered
    if (showPowerHoldHint) {
      GlassSurface(
        modifier = Modifier
          .align(Alignment.BottomEnd)
          .padding(start = 16.dp, end = 22.dp, bottom = 82.dp)
          .graphicsLayer {
            val p = drawerProgressProvider()
            alpha = (1f - p * 1.6f).coerceIn(0f, 1f)
          }
          .testTag("power_hold_hint_pill"),
        shape = RoundedCornerShape(14.dp)
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically
        ) {
          Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
              .weight(1f, fill = false)
              .heightIn(min = 48.dp)
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = MistColors.PureWhite),
                onClick = {
                  haptics.trigger(MistHapticEvent.CONFIRM)
                  onPowerButtonLongPress()
                }
              )
              .padding(start = 14.dp, end = 6.dp)
              .testTag("power_hold_hint_action")
          ) {
            Text(
              text = stringResource(
                if (isAdaptiveSettingsFallback) R.string.power_hold_settings_hint else R.string.power_hold_hint
              ),
              fontFamily = FunctionalSansFontFamily,
              fontWeight = FontWeight.Medium,
              fontSize = 11.5.sp,
              maxLines = 1,
              softWrap = false,
              overflow = TextOverflow.Ellipsis,
              color = MistColors.OffWhite
            )
          }
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(48.dp)
              .clip(RoundedCornerShape(10.dp))
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true, color = MistColors.PureWhite),
                onClick = {
                  haptics.trigger(MistHapticEvent.TAP_LIGHT)
                  onDismissQuickActionsHint()
                }
              )
              .testTag("dismiss_power_hint_button")
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = stringResource(R.string.cd_dismiss_hint),
              tint = MistColors.MistGrey,
              modifier = Modifier.size(15.dp)
            )
          }
        }
      }
    }

    // Bottom-right floating glass button (3-tier priority):
    // 1. Installed/linked Lock App -> Power icon (Tap = Lock App, Hold = Quick Actions)
    // 2. Accessibility Service active OR not yet declined -> Power icon (Tap = Lock or Disclosure, Hold = Quick Actions)
    // 3. User declined Accessibility & no Lock App -> Settings gear icon (Tap = Gliss Preferences, Hold = Quick Actions)
    val quickButtonIcon = when (prefs.quickActionMode) {
      QuickActionMode.LOCK_SCREEN -> {
        if (isAdaptiveSettingsFallback) Icons.Rounded.Settings else Icons.Rounded.PowerSettingsNew
      }
      QuickActionMode.QUICK_PANEL -> Icons.Rounded.Tune
      QuickActionMode.DIRECT_SEARCH -> Icons.Rounded.Search
      QuickActionMode.DIRECT_LIBRARY -> Icons.Rounded.Apps
      QuickActionMode.LOCK_SETTINGS -> Icons.Outlined.Lock
    }
    val quickButtonDescription = stringResource(
      if (isAdaptiveSettingsFallback) {
        R.string.cd_open_preferences_or_quick_actions
      } else {
        R.string.cd_open_quick_actions
      }
    )
    FloatingCircleButton(
      icon = quickButtonIcon,
      contentDescription = quickButtonDescription,
      testTag = "home_quick_actions_button",
      onClick = onPowerButtonTap,
      onLongClick = onPowerButtonLongPress,
      hapticFeedback = prefs.hapticFeedback,
      reducedMotion = prefs.effectiveReducedMotion,
      lowPowerMode = prefs.effectiveLowEffects,
      touchPadding = 9.dp,
      excludeFromSystemGestures = true,
      modifier = Modifier
        .align(Alignment.BottomEnd)
        .padding(end = 13.dp)
        .graphicsLayer {
          val p = drawerProgressProvider()
          alpha = (1f - p * 1.4f).coerceIn(0f, 1f)
        }
    )
  }
}

private val RIGHT_EDGE_CONTRAST_SCRIM = Brush.horizontalGradient(
  colors = listOf(Color.Transparent, Color(0x300B0B0D))
)
