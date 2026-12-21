package com.example.ui.overlays

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.SelfImprovement
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.graphics.AppIconCache
import com.example.core.haptics.LocalMistHaptics
import com.example.core.haptics.MistHapticEvent
import com.example.data.apps.AppIndexHelper
import com.example.data.apps.AppInfo
import com.example.data.preferences.IconStyle
import com.example.data.workspace.DailyMindfulStats
import com.example.data.workspace.FocusPauseRequest
import com.example.ui.components.GlassSurface
import com.example.ui.components.MistAppIcon
import com.example.ui.theme.EditorialDisplayFontFamily
import com.example.ui.theme.FunctionalSansFontFamily
import com.example.ui.theme.MistColors
import kotlinx.coroutines.delay

/**
 * Mindful Focus Pause overlay ("Breathe before opening").
 * Shows a calm breathing countdown ring in Balanced mode, or a static bar in Eco mode.
 * Zero special permissions required.
 */
@Composable
fun FocusPauseOverlay(
  request: FocusPauseRequest,
  pauseDurationSeconds: Int,
  graceMinutes: Int,
  isEcoMode: Boolean,
  onReturnToCalm: () -> Unit,
  onProceedAnyway: () -> Unit
) {
  BackHandler(onBack = onReturnToCalm)
  val haptics = LocalMistHaptics.current
  val totalSeconds = pauseDurationSeconds.coerceIn(5, 15)
  var secondsLeft by remember(request.appComponentKey) { mutableIntStateOf(totalSeconds) }
  val readyToProceed = secondsLeft <= 0

  LaunchedEffect(request.appComponentKey, totalSeconds) {
    while (secondsLeft > 0) {
      delay(1_000L)
      secondsLeft--
    }
    haptics.trigger(MistHapticEvent.TAP_LIGHT)
  }

  val progressTarget = if (totalSeconds > 0) (totalSeconds - secondsLeft).toFloat() / totalSeconds.toFloat() else 1f
  val animatedProgress by animateFloatAsState(
    targetValue = progressTarget,
    animationSpec = if (isEcoMode) snap() else tween(durationMillis = 850),
    label = "focus_pause_ring"
  )

  Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier
      .fillMaxSize()
      .background(Color(0xF208090C))
      .windowInsetsPadding(WindowInsets.statusBars)
      .windowInsetsPadding(WindowInsets.navigationBars)
      .padding(24.dp)
      .testTag("focus_pause_overlay")
  ) {
    GlassSurface(
      shape = RoundedCornerShape(28.dp),
      backgroundColor = Color(0xF012141A),
      lowPowerMode = isEcoMode,
      modifier = Modifier
        .fillMaxWidth()
        .widthIn(max = 380.dp)
    ) {
      Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp)
      ) {
        Text(
          text = if (request.isFocusSessionActive) "FOCUS SESSION ACTIVE" else "MINDFUL PAUSE",
          fontFamily = FunctionalSansFontFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = 10.sp,
          letterSpacing = 1.4.sp,
          color = MistColors.FrostedGrey
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = "Take one calm breath",
          fontFamily = EditorialDisplayFontFamily,
          fontSize = 28.sp,
          textAlign = TextAlign.Center,
          color = MistColors.PureWhite
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = "Opening ${request.appLabel} · ${if (request.opensToday == 0) "First open today" else "Opened ${request.opensToday}× today"}",
          fontFamily = FunctionalSansFontFamily,
          fontSize = 12.5.sp,
          textAlign = TextAlign.Center,
          color = MistColors.MistGrey.copy(alpha = 0.85f)
        )

        Spacer(modifier = Modifier.height(26.dp))

        if (isEcoMode) {
          // Static low-power countdown bar
          Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
              text = if (readyToProceed) "Ready" else "${secondsLeft}s",
              fontFamily = FunctionalSansFontFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = 28.sp,
              color = MistColors.PureWhite
            )
            Spacer(modifier = Modifier.height(10.dp))
            Box(
              modifier = Modifier
                .fillMaxWidth(0.7f)
                .height(4.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(Color(0x28FFFFFF))
            ) {
              Box(
                modifier = Modifier
                  .fillMaxWidth(progressTarget.coerceIn(0f, 1f))
                  .height(4.dp)
                  .background(MistColors.PureWhite)
              )
            }
          }
        } else {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(124.dp)
          ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
              drawArc(
                color = Color(0x24FFFFFF),
                startAngle = -90f,
                sweepAngle = 360f,
                useCenter = false,
                style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
              )
              drawArc(
                color = Color(0xF0FFFFFF),
                startAngle = -90f,
                sweepAngle = 360f * animatedProgress.coerceIn(0f, 1f),
                useCenter = false,
                style = Stroke(width = 6.dp.toPx(), cap = StrokeCap.Round)
              )
            }
            Text(
              text = if (readyToProceed) "✓" else "$secondsLeft",
              fontFamily = FunctionalSansFontFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = 32.sp,
              color = MistColors.PureWhite
            )
          }
        }

        Spacer(modifier = Modifier.height(26.dp))

        Button(
          onClick = {
            haptics.trigger(MistHapticEvent.CONFIRM)
            onReturnToCalm()
          },
          shape = RoundedCornerShape(14.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = MistColors.PureWhite,
            contentColor = MistColors.NearBlack
          ),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .testTag("focus_pause_return_button")
        ) {
          Text(
            text = "Return to Calm",
            fontFamily = FunctionalSansFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.sp
          )
        }

        Spacer(modifier = Modifier.height(8.dp))

        TextButton(
          onClick = {
            if (readyToProceed) {
              haptics.trigger(MistHapticEvent.TAP_LIGHT)
              onProceedAnyway()
            }
          },
          enabled = readyToProceed,
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("focus_pause_proceed_button")
        ) {
          Text(
            text = if (readyToProceed) {
              "Continue for ${graceMinutes}m"
            } else {
              "Pause (${secondsLeft}s)…"
            },
            fontFamily = FunctionalSansFontFamily,
            fontSize = 13.sp,
            color = if (readyToProceed) MistColors.MistGrey else MistColors.FrostedGrey.copy(alpha = 0.45f)
          )
        }
      }
    }
  }
}

/**
 * Full Focus & Wellbeing studio screen inside Preferences / Quick Actions.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusWellbeingScreen(
  allApps: List<AppInfo>,
  guardedAppKeys: Set<String>,
  pauseDurationSeconds: Int,
  graceMinutes: Int,
  activeFocusMinutesLeft: Int,
  stats: DailyMindfulStats,
  iconCache: AppIconCache,
  iconStyle: IconStyle,
  lowPowerMode: Boolean,
  onStartFocusSession: (Int) -> Unit,
  onEndFocusSession: () -> Unit,
  onToggleGuardedApp: (String) -> Unit,
  onSetPauseSeconds: (Int) -> Unit,
  onSetGraceMinutes: (Int) -> Unit,
  onClose: () -> Unit
) {
  BackHandler(onBack = onClose)
  val haptics = LocalMistHaptics.current
  var query by remember { mutableStateOf("") }
  val filteredApps = remember(allApps, query) { AppIndexHelper.filterApps(allApps, query) }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color(0xE00B0B0D))
      .windowInsetsPadding(WindowInsets.statusBars)
      .windowInsetsPadding(WindowInsets.navigationBars)
      .testTag("focus_wellbeing_screen"),
    contentAlignment = Alignment.TopCenter
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 620.dp)
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 10.dp)
      ) {
        IconButton(onClick = {
          haptics.trigger(MistHapticEvent.TAP_LIGHT)
          onClose()
        }) {
          Icon(
            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = stringResource(R.string.cd_back),
            tint = MistColors.OffWhite
          )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Text(
          text = "Focus & Wellbeing",
          fontFamily = FunctionalSansFontFamily,
          fontSize = 23.sp,
          color = MistColors.OffWhite,
          modifier = Modifier.weight(1f)
        )
      }

      LazyColumn(
        modifier = Modifier
          .fillMaxSize()
          .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        // Daily local stats row (100% offline, zero special permissions)
        item {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
          ) {
            MindfulStatCard(
              value = "${stats.pausesHonored}",
              label = "Pauses Honored",
              lowPowerMode = lowPowerMode,
              modifier = Modifier.weight(1f)
            )
            MindfulStatCard(
              value = "${stats.totalGuardedOpens}",
              label = "Guarded Opens",
              lowPowerMode = lowPowerMode,
              modifier = Modifier.weight(1f)
            )
            MindfulStatCard(
              value = "${stats.focusMinutesCompleted}m",
              label = "Focus Today",
              lowPowerMode = lowPowerMode,
              modifier = Modifier.weight(1f)
            )
          }
        }

        // Silent Focus Session starter / active status
        item {
          GlassSurface(
            shape = RoundedCornerShape(18.dp),
            backgroundColor = Color(0x9E17181E),
            lowPowerMode = lowPowerMode,
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.Timer, contentDescription = null, tint = MistColors.PureWhite, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                  text = if (activeFocusMinutesLeft > 0) "Focus Active · ${activeFocusMinutesLeft}m left" else "Silent Focus Session",
                  fontFamily = FunctionalSansFontFamily,
                  fontWeight = FontWeight.SemiBold,
                  fontSize = 14.5.sp,
                  color = MistColors.PureWhite
                )
              }
              Text(
                text = "While a Focus Session runs, guarded apps show a calm breathing pause before opening. Zero background services.",
                fontFamily = FunctionalSansFontFamily,
                fontSize = 12.sp,
                lineHeight = 17.sp,
                color = MistColors.FrostedGrey
              )
              if (activeFocusMinutesLeft > 0) {
                OutlinedButton(
                  onClick = {
                    haptics.trigger(MistHapticEvent.CONFIRM)
                    onEndFocusSession()
                  },
                  shape = RoundedCornerShape(12.dp),
                  modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                ) {
                  Text("End Focus Session", fontFamily = FunctionalSansFontFamily, color = MistColors.PureWhite)
                }
              } else {
                FlowRow(
                  horizontalArrangement = Arrangement.spacedBy(8.dp),
                  verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                  listOf(15, 25, 45, 60).forEach { min ->
                    SmallPillButton(
                      label = "${min}m",
                      selected = false,
                      onClick = {
                        haptics.trigger(MistHapticEvent.CONFIRM)
                        onStartFocusSession(min)
                      }
                    )
                  }
                }
              }
            }
          }
        }

        // Pause duration & grace pass selectors
        item {
          GlassSurface(
            shape = RoundedCornerShape(18.dp),
            backgroundColor = Color(0x9617181E),
            lowPowerMode = lowPowerMode,
            modifier = Modifier.fillMaxWidth()
          ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Outlined.SelfImprovement, contentDescription = null, tint = MistColors.OffWhite, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Breathing Pause Length", fontFamily = FunctionalSansFontFamily, fontSize = 14.sp, color = MistColors.PureWhite)
              }
              FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 8, 12, 15).forEach { sec ->
                  SmallPillButton(
                    label = "${sec}s",
                    selected = pauseDurationSeconds == sec,
                    onClick = { onSetPauseSeconds(sec) }
                  )
                }
              }
              Text("Grace Pass After Pause", fontFamily = FunctionalSansFontFamily, fontSize = 13.5.sp, color = MistColors.OffWhite)
              FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(5, 10, 15).forEach { min ->
                  SmallPillButton(
                    label = "${min} min",
                    selected = graceMinutes == min,
                    onClick = { onSetGraceMinutes(min) }
                  )
                }
              }
            }
          }
        }

        // Guarded apps header + search
        item {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Outlined.Shield, contentDescription = null, tint = MistColors.FrostedGrey, modifier = Modifier.size(16.dp))
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = "GUARDED APPS (${guardedAppKeys.size})",
                fontFamily = FunctionalSansFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                letterSpacing = 1.1.sp,
                color = MistColors.FrostedGrey
              )
            }
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0x1EFFFFFF))
                .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
              Icon(Icons.Rounded.Search, contentDescription = null, tint = MistColors.MistGrey, modifier = Modifier.size(17.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty()) {
                  Text("Filter apps to pause before opening…", fontFamily = FunctionalSansFontFamily, fontSize = 13.sp, color = MistColors.FrostedGrey)
                }
                BasicTextField(
                  value = query,
                  onValueChange = { query = it },
                  singleLine = true,
                  textStyle = TextStyle(fontFamily = FunctionalSansFontFamily, fontSize = 13.sp, color = MistColors.PureWhite),
                  cursorBrush = SolidColor(MistColors.PureWhite),
                  modifier = Modifier.fillMaxWidth()
                )
              }
            }
          }
        }

        items(items = filteredApps, key = { it.componentKey }) { app ->
          val guarded = app.componentKey in guardedAppKeys
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(min = 50.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(if (guarded) Color(0x1EFFFFFF) else Color.Transparent)
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = ripple(bounded = true),
                onClick = {
                  haptics.trigger(MistHapticEvent.TAP_LIGHT)
                  onToggleGuardedApp(app.componentKey)
                }
              )
              .padding(horizontal = 10.dp, vertical = 6.dp)
          ) {
            MistAppIcon(app, iconCache, iconStyle, tileSize = 32.dp, lowPowerMode = lowPowerMode)
            Spacer(modifier = Modifier.width(12.dp))
            Text(
              text = app.label,
              fontFamily = FunctionalSansFontFamily,
              fontSize = 14.sp,
              color = MistColors.OffWhite,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f)
            )
            Icon(
              imageVector = if (guarded) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
              contentDescription = if (guarded) "Guarded" else "Not guarded",
              tint = if (guarded) MistColors.PureWhite else MistColors.FrostedGrey,
              modifier = Modifier.size(20.dp)
            )
          }
        }

        item { Spacer(modifier = Modifier.height(24.dp)) }
      }
    }
  }
}

@Composable
private fun MindfulStatCard(
  value: String,
  label: String,
  lowPowerMode: Boolean,
  modifier: Modifier = Modifier
) {
  GlassSurface(
    shape = RoundedCornerShape(16.dp),
    backgroundColor = Color(0x9417181E),
    lowPowerMode = lowPowerMode,
    modifier = modifier
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = 12.dp, horizontal = 8.dp)
    ) {
      Text(
        text = value,
        fontFamily = EditorialDisplayFontFamily,
        fontSize = 26.sp,
        color = MistColors.PureWhite
      )
      Text(
        text = label,
        fontFamily = FunctionalSansFontFamily,
        fontSize = 10.5.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        color = MistColors.FrostedGrey
      )
    }
  }
}

@Composable
private fun SmallPillButton(
  label: String,
  selected: Boolean,
  onClick: () -> Unit
) {
  val haptics = LocalMistHaptics.current
  val shape = RoundedCornerShape(10.dp)
  Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier
      .heightIn(min = 40.dp)
      .clip(shape)
      .background(if (selected) MistColors.PureWhite else Color(0x22FFFFFF))
      .border(0.7.dp, if (selected) MistColors.PureWhite else Color(0x3AFFFFFF), shape)
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = ripple(bounded = true),
        onClick = {
          haptics.trigger(MistHapticEvent.TAP_LIGHT)
          onClick()
        }
      )
      .padding(horizontal = 14.dp, vertical = 8.dp)
  ) {
    Text(
      text = label,
      fontFamily = FunctionalSansFontFamily,
      fontWeight = FontWeight.Medium,
      fontSize = 12.5.sp,
      color = if (selected) MistColors.NearBlack else MistColors.OffWhite
    )
  }
}
