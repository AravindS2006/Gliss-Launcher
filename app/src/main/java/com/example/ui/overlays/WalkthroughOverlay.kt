package com.example.ui.overlays

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material3.minimumInteractiveComponentSize
import com.example.data.preferences.IconStyle
import com.example.data.preferences.PerformanceProfile
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.snapshotFlow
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
import com.example.ui.theme.EditorialDisplayFontFamily
import com.example.ui.theme.FunctionalSansFontFamily
import com.example.ui.theme.MistColors
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

private enum class SpatialAnchor {
  CENTER,
  TOP_LEFT,
  BOTH_EDGES,
  LEFT_GUTTER,
  BOTTOM_RIGHT
}

private data class WalkthroughStep(
  val badge: String,
  val title: String,
  val description: String,
  val tip: String,
  val icon: ImageVector,
  val anchor: SpatialAnchor
)

private fun buildWalkthroughSteps(
  swipeUpOpensDrawer: Boolean,
  iconStyle: IconStyle,
  performanceProfile: PerformanceProfile
): List<WalkthroughStep> = listOf(
  WalkthroughStep(
    badge = "Atmosphere & Efficiency",
    title = "Pure Calm, Zero Battery Drain",
    description = "Active theme: ${iconStyle.displayName} · ${performanceProfile.displayName}. Gliss pre-scales wallpapers off the main thread with zero background polling and syncs live with Android Battery Saver.",
    tip = "Switch theme, icon style, or Balanced vs Eco anytime in Setup or Preferences.",
    icon = Icons.Outlined.BatteryChargingFull,
    anchor = SpatialAnchor.CENTER
  ),
  WalkthroughStep(
    badge = "Upper-Left Anchor",
    title = "Unified Clock & Calendar Pill",
    description = "Tap the crisp clock digits anytime to open Alarms, or tap the frosted date pill beside it to launch Calendar. Ink adapts automatically to bright or dark wallpapers.",
    tip = "Switch typography styles anytime in Preferences.",
    icon = Icons.Outlined.Schedule,
    anchor = SpatialAnchor.TOP_LEFT
  ),
  WalkthroughStep(
    badge = "How to Open App Library",
    title = if (swipeUpOpensDrawer) {
      "A–Z Edge Slide & Swipe Up Active"
    } else {
      "Slide A–Z Edge (Swipe Up Is OFF)"
    },
    description = if (swipeUpOpensDrawer) {
      "Both gestures are enabled: swipe up anywhere on Home to open all apps, or slide along the right A–Z rail (or hidden left edge) to jump straight to any letter."
    } else {
      "Important: By default, swiping up on Home does NOT open the app drawer. Instead, slide or tap along the visible right A–Z rail (or hidden left edge) to open & jump straight to any app."
    },
    tip = "Prefer classic swipe-up? Switch modes right below.",
    icon = Icons.Outlined.Gesture,
    anchor = SpatialAnchor.BOTH_EDGES
  ),
  WalkthroughStep(
    badge = "Left Gutter & Preview",
    title = "Compact Icons & Pop-Up Preview",
    description = "Keep 4–7 daily essentials tucked cleanly inside the left scrub gutter. Long-press any app anywhere to summon the frosted Pop-Up App Preview.",
    tip = "Pin favorites, reorder slots, or hide clutter without leaving your flow.",
    icon = Icons.Outlined.Apps,
    anchor = SpatialAnchor.LEFT_GUTTER
  ),
  WalkthroughStep(
    badge = "Bottom-Right Control",
    title = "Hold for Preferences & Quick Actions",
    description = "Tap Power to lock your screen (or Preferences if unlinked). Press & hold the bottom-right button anytime to open Gliss Preferences, Calls & Pop-ups setup, and Quick Actions.",
    tip = "If Phone or WhatsApp incoming call pop-ups hide over Gliss, open Preferences → Calls & Pop-ups.",
    icon = Icons.Rounded.PowerSettingsNew,
    anchor = SpatialAnchor.BOTTOM_RIGHT
  )
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WalkthroughOverlay(
  currentStep: Int,
  reducedMotion: Boolean = false,
  swipeUpOpensDrawer: Boolean = false,
  iconStyle: IconStyle = IconStyle.PURE_MONO,
  performanceProfile: PerformanceProfile = PerformanceProfile.BALANCED,
  onSetSwipeUpOpensDrawer: (Boolean) -> Unit = {},
  onOpenSetupWizard: () -> Unit = {},
  onStepChange: (Int) -> Unit,
  onFinish: () -> Unit
) {
  BackHandler(onBack = onFinish)
  val haptics = LocalMistHaptics.current
  val steps = remember(swipeUpOpensDrawer, iconStyle, performanceProfile) {
    buildWalkthroughSteps(swipeUpOpensDrawer, iconStyle, performanceProfile)
  }

  val pagerState = rememberPagerState(
    initialPage = currentStep.coerceIn(0, steps.lastIndex),
    pageCount = { steps.size }
  )
  val scope = rememberCoroutineScope()

  // Keep ViewModel step synced with horizontal swipes
  LaunchedEffect(pagerState) {
    snapshotFlow { pagerState.currentPage }
      .distinctUntilChanged()
      .collect { page -> onStepChange(page) }
  }

  // Finite spring card entrance (0 continuous loops)
  val reveal = remember { Animatable(if (reducedMotion) 1f else 0f) }
  LaunchedEffect(reducedMotion) {
    if (reducedMotion) {
      reveal.snapTo(1f)
    } else {
      reveal.animateTo(
        targetValue = 1f,
        animationSpec = spring(dampingRatio = 0.80f, stiffness = Spring.StiffnessMedium)
      )
    }
  }

  val activeStep = steps[pagerState.currentPage]
  val cardShape = remember { RoundedCornerShape(26.dp) }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color(0x9E08090B))
      .windowInsetsPadding(WindowInsets.statusBars)
      .windowInsetsPadding(WindowInsets.navigationBars)
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = {}
      )
      .testTag("walkthrough_overlay")
  ) {
    // Spatial edge & corner anchor beacons highlighting where each gesture lives on screen
    SpatialAnchorBeacons(anchor = activeStep.anchor)

    // Centered Frosted Tour Deck
    Box(
      modifier = Modifier
        .align(Alignment.Center)
        .padding(horizontal = 16.dp)
        .fillMaxWidth()
        .widthIn(max = 420.dp)
        .graphicsLayer {
          val p = reveal.value
          alpha = p.coerceIn(0f, 1f)
          val s = 0.94f + 0.06f * p
          scaleX = s
          scaleY = s
        }
        .clip(cardShape)
        .background(TOUR_CARD_FILL_BRUSH)
        .border(0.9.dp, TOUR_CARD_RIM_BRUSH, cardShape)
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(vertical = 18.dp)
      ) {
        // Top Header: Step counter + Skip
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
              text = "TOUR · ${pagerState.currentPage + 1} / ${steps.size}",
              fontFamily = FunctionalSansFontFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = 10.5.sp,
              letterSpacing = 0.9.sp,
              maxLines = 1,
              softWrap = false,
              color = MistColors.OffWhite,
              modifier = Modifier.testTag("walkthrough_step_counter")
            )
          }

          TextButton(
            onClick = {
              haptics.trigger(MistHapticEvent.TAP_LIGHT)
              onFinish()
            },
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("walkthrough_skip_button")
          ) {
            Text(
              text = stringResource(R.string.tour_skip),
              fontFamily = FunctionalSansFontFamily,
              fontSize = 13.sp,
              maxLines = 1,
              softWrap = false,
              color = MistColors.MistGrey
            )
          }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Swipeable Multi-Step Cards
        HorizontalPager(
          state = pagerState,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("walkthrough_pager")
        ) { pageIndex ->
          val step = steps[pageIndex]
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 22.dp, vertical = 6.dp)
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Box(
                modifier = Modifier
                  .size(44.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .background(Color(0x26FFFFFF))
                  .border(0.7.dp, Color(0x42FFFFFF), RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
              ) {
                Icon(
                  imageVector = step.icon,
                  contentDescription = null,
                  tint = MistColors.PureWhite,
                  modifier = Modifier.size(22.dp)
                )
              }
              Spacer(modifier = Modifier.width(12.dp))
              Text(
                text = step.badge.uppercase(java.util.Locale.getDefault()),
                fontFamily = FunctionalSansFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp,
                letterSpacing = 1.0.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = MistColors.MistGrey.copy(alpha = 0.85f),
                modifier = Modifier.weight(1f)
              )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
              text = step.title,
              fontFamily = EditorialDisplayFontFamily,
              fontSize = 25.sp,
              lineHeight = 29.sp,
              color = MistColors.PureWhite,
              modifier = if (pageIndex == pagerState.currentPage) {
                Modifier.testTag("walkthrough_step_title")
              } else {
                Modifier
              }
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
              text = step.description,
              fontFamily = FunctionalSansFontFamily,
              fontSize = 13.sp,
              lineHeight = 19.sp,
              color = MistColors.OffWhite.copy(alpha = 0.88f)
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Interactive choices directly inside key tour steps
            if (pageIndex == 2) {
              FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
              ) {
                WalkthroughChoicePill(
                  label = "Alphabet Slide Only",
                  selected = !swipeUpOpensDrawer,
                  testTag = "walkthrough_drawer_slide_only",
                  onClick = {
                    haptics.trigger(MistHapticEvent.CONFIRM)
                    onSetSwipeUpOpensDrawer(false)
                  }
                )
                WalkthroughChoicePill(
                  label = "Swipe Up & Slide",
                  selected = swipeUpOpensDrawer,
                  testTag = "walkthrough_drawer_swipe_and_slide",
                  onClick = {
                    haptics.trigger(MistHapticEvent.CONFIRM)
                    onSetSwipeUpOpensDrawer(true)
                  }
                )
              }
            } else {
              // Concise Frosted Tip Callout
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
                  text = step.tip,
                  fontFamily = FunctionalSansFontFamily,
                  fontSize = 12.sp,
                  lineHeight = 17.sp,
                  color = MistColors.FrostedGrey
                )
                if (pageIndex == 0) {
                  WalkthroughChoicePill(
                    label = "Open Theme & Mode Setup",
                    selected = false,
                    testTag = "walkthrough_open_setup_button",
                    onClick = {
                      haptics.trigger(MistHapticEvent.TAP_LIGHT)
                      onOpenSetupWizard()
                    }
                  )
                }
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Progress Dot Strip
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.Center,
          verticalAlignment = Alignment.CenterVertically
        ) {
          steps.indices.forEach { idx ->
            val selected = idx == pagerState.currentPage
            Box(
              modifier = Modifier
                .padding(horizontal = 3.5.dp)
                .size(width = if (selected) 20.dp else 6.dp, height = 6.dp)
                .clip(CircleShape)
                .background(if (selected) MistColors.PureWhite else Color(0x45FFFFFF))
            )
          }
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = MistColors.HairlineDivider)
        Spacer(modifier = Modifier.height(12.dp))

        // Footer Navigation Row (Back / Next / Finish)
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 18.dp)
        ) {
          if (pagerState.currentPage > 0) {
            TextButton(
              onClick = {
                haptics.trigger(MistHapticEvent.TAP_LIGHT)
                val target = (pagerState.currentPage - 1).coerceAtLeast(0)
                scope.launch {
                  if (reducedMotion) pagerState.scrollToPage(target)
                  else pagerState.animateScrollToPage(target)
                }
              },
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("walkthrough_back_button")
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = null,
                tint = MistColors.OffWhite,
                modifier = Modifier.size(16.dp)
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = stringResource(R.string.tour_back),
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

          val isLastStep = pagerState.currentPage == steps.lastIndex
          Button(
            onClick = {
              if (isLastStep) {
                haptics.trigger(MistHapticEvent.CONFIRM)
                onFinish()
              } else {
                haptics.trigger(MistHapticEvent.TAP_LIGHT)
                val target = (pagerState.currentPage + 1).coerceAtMost(steps.lastIndex)
                scope.launch {
                  if (reducedMotion) pagerState.scrollToPage(target)
                  else pagerState.animateScrollToPage(target)
                }
              }
            },
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = MistColors.PureWhite,
              contentColor = MistColors.NearBlack
            ),
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag(if (isLastStep) "walkthrough_done_button" else "walkthrough_next_button")
          ) {
            Text(
              text = stringResource(if (isLastStep) R.string.tour_finish else R.string.tour_next),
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

@Composable
private fun SpatialAnchorBeacons(anchor: SpatialAnchor) {
  Box(modifier = Modifier.fillMaxSize()) {
    when (anchor) {
      SpatialAnchor.CENTER -> Unit

      SpatialAnchor.TOP_LEFT -> {
        SpatialBeaconPill(
          label = "Clock & Calendar Area",
          modifier = Modifier
            .align(Alignment.TopStart)
            .padding(start = 24.dp, top = 28.dp)
        )
      }

      SpatialAnchor.BOTH_EDGES -> {
        Box(
          modifier = Modifier
            .align(Alignment.CenterStart)
            .padding(start = 6.dp, top = 64.dp, bottom = 84.dp)
            .size(width = 8.dp, height = 220.dp)
            .clip(CircleShape)
            .background(Color(0x55FFFFFF))
            .border(0.8.dp, Color(0xAAFFFFFF), CircleShape)
        )
        Box(
          modifier = Modifier
            .align(Alignment.CenterEnd)
            .padding(end = 8.dp, top = 64.dp, bottom = 84.dp)
            .size(width = 8.dp, height = 220.dp)
            .clip(CircleShape)
            .background(Color(0x55FFFFFF))
            .border(0.8.dp, Color(0xAAFFFFFF), CircleShape)
        )
        SpatialBeaconPill(
          label = "Drag Left or Right Edge",
          modifier = Modifier
            .align(Alignment.TopCenter)
            .padding(top = 24.dp)
        )
      }

      SpatialAnchor.LEFT_GUTTER -> {
        SpatialBeaconPill(
          label = "Left Favorites Rail · Hold Any App",
          modifier = Modifier
            .align(Alignment.TopStart)
            .padding(start = 24.dp, top = 28.dp)
        )
      }

      SpatialAnchor.BOTTOM_RIGHT -> {
        SpatialBeaconPill(
          label = "Power / Preferences · Hold for Quick Actions",
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(start = 16.dp, end = 22.dp, bottom = 78.dp)
        )
        Box(
          modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(end = 22.dp, bottom = 18.dp)
            .size(54.dp)
            .clip(CircleShape)
            .border(1.5.dp, Color(0xCCFFFFFF), CircleShape)
        )
      }
    }
  }
}

@Composable
private fun SpatialBeaconPill(
  label: String,
  modifier: Modifier = Modifier
) {
  Box(
    modifier = modifier
      .clip(RoundedCornerShape(12.dp))
      .background(Color(0xCC1C1E23))
      .border(0.8.dp, Color(0x77FFFFFF), RoundedCornerShape(12.dp))
      .padding(horizontal = 12.dp, vertical = 6.dp)
  ) {
    Text(
      text = label,
      fontFamily = FunctionalSansFontFamily,
      fontWeight = FontWeight.Medium,
      fontSize = 11.5.sp,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      color = MistColors.PureWhite
    )
  }
}

@Composable
private fun WalkthroughChoicePill(
  label: String,
  selected: Boolean,
  testTag: String,
  onClick: () -> Unit
) {
  val shape = RoundedCornerShape(10.dp)
  Box(
    modifier = Modifier
      .testTag(testTag)
      .minimumInteractiveComponentSize()
      .heightIn(min = 38.dp)
      .clip(shape)
      .background(if (selected) MistColors.PureWhite else MistColors.SecondaryCharcoal.copy(alpha = 0.72f))
      .border(
        width = 0.75.dp,
        color = if (selected) MistColors.PureWhite else MistColors.FrostedPanelBorder,
        shape = shape
      )
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = ripple(bounded = true),
        onClick = onClick
      )
      .padding(horizontal = 12.dp, vertical = 8.dp),
    contentAlignment = Alignment.Center
  ) {
    Text(
      text = label,
      fontFamily = FunctionalSansFontFamily,
      fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
      fontSize = 12.sp,
      maxLines = 1,
      softWrap = false,
      color = if (selected) MistColors.NearBlack else MistColors.OffWhite
    )
  }
}

private val TOUR_CARD_FILL_BRUSH = Brush.verticalGradient(
  colors = listOf(Color(0xF01C1D22), Color(0xF2111216))
)

private val TOUR_CARD_RIM_BRUSH = Brush.linearGradient(
  colors = listOf(MistColors.SpecularRimTop, MistColors.SpecularRimMid, MistColors.SpecularRimBottom)
)
