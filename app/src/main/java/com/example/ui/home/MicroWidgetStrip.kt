package com.example.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.BatteryStd
import androidx.compose.material.icons.outlined.CalendarToday
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.haptics.LocalMistHaptics
import com.example.core.haptics.MistHapticEvent
import com.example.data.workspace.AgendaEventSnapshot
import com.example.data.workspace.BatterySnapshot
import com.example.data.workspace.MicroWidgetKind
import com.example.data.workspace.QuickNote
import com.example.ui.theme.FunctionalSansFontFamily
import com.example.ui.theme.MistColors

/**
 * Single ultra-slim frosted Micro-Widget slot beneath the Date pill.
 * Houses Battery & Eco, Today's Agenda, and Quick Notes in one calm swipeable pill
 * so Home stays uncluttered while delivering paid-tier daily utility.
 */
@Composable
fun MicroWidgetStrip(
  enabledKinds: List<MicroWidgetKind>,
  battery: BatterySnapshot,
  isEcoMode: Boolean,
  isAutoEco: Boolean,
  nextEvent: AgendaEventSnapshot?,
  agendaCalendarOptIn: Boolean,
  hasCalendarPermission: Boolean,
  pinnedNote: QuickNote?,
  noteCount: Int,
  isTopBright: Boolean,
  lowEffects: Boolean,
  onBatteryClick: () -> Unit,
  onToggleEcoMode: () -> Unit,
  onAgendaClick: () -> Unit,
  onNotesClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  if (enabledKinds.isEmpty()) return
  val haptics = LocalMistHaptics.current
  val pagerState = rememberPagerState(initialPage = 0, pageCount = { enabledKinds.size })

  val surfaceColor = if (isTopBright) Color(0x28121417) else Color(0x26FFFFFF)
  val borderColor = if (isTopBright) Color(0x3A121417) else Color(0x42FFFFFF)
  val primaryText = if (isTopBright) MistColors.DeepCharcoal else MistColors.PureWhite
  val secondaryText = if (isTopBright) {
    MistColors.DeepCharcoal.copy(alpha = 0.74f)
  } else {
    MistColors.MistGrey.copy(alpha = 0.86f)
  }
  val chipShape = remember { RoundedCornerShape(16.dp) }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .widthIn(max = 420.dp)
      .testTag("home_micro_widget_strip")
  ) {
    HorizontalPager(
      state = pagerState,
      pageSpacing = 8.dp,
      modifier = Modifier.fillMaxWidth()
    ) { page ->
      val kind = enabledKinds[page]
      when (kind) {
        MicroWidgetKind.BATTERY -> {
          val icon = if (battery.isCharging) Icons.Outlined.BatteryChargingFull else Icons.Outlined.BatteryStd
          val headline = if (battery.hasReading) {
            buildString {
              append("${battery.percent}%")
              if (battery.isCharging) append(" · Charging")
              else if (battery.isWarm) append(" · Warm")
            }
          } else {
            "Battery"
          }
          val subtitle = when {
            isAutoEco -> "Auto-Eco (Battery Saver)"
            isEcoMode -> "Eco mode active"
            else -> "Balanced · Calm efficiency"
          }
          MicroWidgetCard(
            icon = icon,
            eyebrow = "DEVICE CARE",
            title = headline,
            subtitle = subtitle,
            surfaceColor = surfaceColor,
            borderColor = borderColor,
            primaryText = primaryText,
            secondaryText = secondaryText,
            lowEffects = lowEffects,
            shape = chipShape,
            testTag = "micro_widget_battery",
            trailing = {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                  .heightIn(min = 48.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true, color = primaryText.copy(alpha = 0.2f)),
                    role = Role.Button,
                    onClick = {
                      haptics.trigger(MistHapticEvent.TAP_LIGHT)
                      onToggleEcoMode()
                    }
                  )
                  .padding(horizontal = 6.dp)
                  .testTag("micro_widget_eco_toggle")
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                  modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                      if (isEcoMode) MistColors.EcoSageTint.copy(alpha = 0.90f)
                      else Color(0x28FFFFFF)
                    )
                    .border(
                      width = 0.6.dp,
                      color = if (isEcoMode) MistColors.EcoSageTint else borderColor,
                      shape = RoundedCornerShape(10.dp)
                    )
                    .padding(horizontal = 9.dp, vertical = 5.dp)
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Eco,
                    contentDescription = null,
                    tint = if (isEcoMode) MistColors.NearBlack else primaryText,
                    modifier = Modifier.size(12.dp)
                  )
                  Text(
                    text = if (isEcoMode) "Eco" else "Balanced",
                    fontFamily = FunctionalSansFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.5.sp,
                    maxLines = 1,
                    softWrap = false,
                    color = if (isEcoMode) MistColors.NearBlack else primaryText
                  )
                }
              }
            },
            onClick = {
              haptics.trigger(MistHapticEvent.TAP_LIGHT)
              onBatteryClick()
            }
          )
        }

        MicroWidgetKind.AGENDA -> {
          val (title, subtitle) = when {
            nextEvent != null -> nextEvent.title to nextEvent.formattedTime
            agendaCalendarOptIn && hasCalendarPermission -> "Clear schedule" to "No events in the next 48h"
            else -> "Today's Agenda" to "Tap to link Calendar or open"
          }
          MicroWidgetCard(
            icon = Icons.Outlined.CalendarToday,
            eyebrow = "AGENDA",
            title = title,
            subtitle = subtitle,
            surfaceColor = surfaceColor,
            borderColor = borderColor,
            primaryText = primaryText,
            secondaryText = secondaryText,
            lowEffects = lowEffects,
            shape = chipShape,
            testTag = "micro_widget_agenda",
            onClick = {
              haptics.trigger(MistHapticEvent.TAP_LIGHT)
              onAgendaClick()
            }
          )
        }

        MicroWidgetKind.NOTES -> {
          val title = pinnedNote?.text ?: "Quick Note"
          val subtitle = when {
            pinnedNote != null && pinnedNote.isChecklist -> {
              if (pinnedNote.isCompleted) "Done · Tap to view notes" else "Top task · Tap to check off"
            }
            pinnedNote != null -> {
              if (noteCount > 1) "Pinned · $noteCount notes saved" else "Pinned · Tap to edit"
            }
            noteCount > 0 -> "$noteCount saved · Tap to open"
            else -> "Tap to jot a calm note or todo"
          }
          MicroWidgetCard(
            icon = Icons.Outlined.EditNote,
            eyebrow = "NOTES",
            title = title,
            subtitle = subtitle,
            surfaceColor = surfaceColor,
            borderColor = borderColor,
            primaryText = primaryText,
            secondaryText = secondaryText,
            lowEffects = lowEffects,
            shape = chipShape,
            testTag = "micro_widget_notes",
            onClick = {
              haptics.trigger(MistHapticEvent.TAP_LIGHT)
              onNotesClick()
            }
          )
        }
      }
    }

    if (enabledKinds.size > 1) {
      Spacer(modifier = Modifier.height(6.dp))
      Row(
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier.padding(start = 6.dp)
      ) {
        enabledKinds.indices.forEach { idx ->
          val active = idx == pagerState.currentPage
          Box(
            modifier = Modifier
              .size(width = if (active) 14.dp else 4.5.dp, height = 4.dp)
              .clip(CircleShape)
              .background(
                if (active) primaryText.copy(alpha = 0.88f)
                else primaryText.copy(alpha = 0.28f)
              )
          )
        }
      }
    }
  }
}

@Composable
fun ActiveFocusSessionPill(
  remainingMinutes: Int,
  isTopBright: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val haptics = LocalMistHaptics.current
  val shape = remember { RoundedCornerShape(12.dp) }
  val bg = if (isTopBright) Color(0x28121417) else Color(0x2EFFFFFF)
  val border = if (isTopBright) Color(0x40121417) else Color(0x52FFFFFF)
  val fg = if (isTopBright) MistColors.DeepCharcoal else MistColors.PureWhite

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = modifier
      .heightIn(min = 48.dp)
      .clip(shape)
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = ripple(bounded = true, color = fg.copy(alpha = 0.2f)),
        role = Role.Button,
        onClick = {
          haptics.trigger(MistHapticEvent.TAP_LIGHT)
          onClick()
        }
      )
      .testTag("home_focus_session_pill")
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
      modifier = Modifier
        .clip(shape)
        .background(bg)
        .border(0.7.dp, border, shape)
        .padding(horizontal = 11.dp, vertical = 6.dp)
    ) {
      Icon(
        imageVector = Icons.Outlined.Timer,
        contentDescription = null,
        tint = fg,
        modifier = Modifier.size(13.dp)
      )
      Text(
        text = "Focus · ${remainingMinutes}m left",
        fontFamily = FunctionalSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.5.sp,
        maxLines = 1,
        softWrap = false,
        color = fg
      )
    }
  }
}

@Composable
private fun MicroWidgetCard(
  icon: ImageVector,
  eyebrow: String,
  title: String,
  subtitle: String,
  surfaceColor: Color,
  borderColor: Color,
  primaryText: Color,
  secondaryText: Color,
  lowEffects: Boolean,
  shape: RoundedCornerShape,
  testTag: String,
  onClick: () -> Unit,
  trailing: (@Composable () -> Unit)? = null
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 54.dp)
      .clip(shape)
      .background(if (lowEffects) surfaceColor.copy(alpha = (surfaceColor.alpha + 0.08f).coerceAtMost(0.92f)) else surfaceColor)
      .border(0.75.dp, borderColor, shape)
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = ripple(bounded = true, color = primaryText.copy(alpha = 0.2f)),
        role = Role.Button,
        onClick = onClick
      )
      .padding(start = 12.dp, end = if (trailing != null) 6.dp else 12.dp, top = 8.dp, bottom = 8.dp)
      .testTag(testTag)
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
        .size(30.dp)
        .clip(RoundedCornerShape(9.dp))
        .background(primaryText.copy(alpha = 0.12f))
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = primaryText,
        modifier = Modifier.size(16.dp)
      )
    }
    Spacer(modifier = Modifier.width(10.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = eyebrow,
        fontFamily = FunctionalSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 9.sp,
        letterSpacing = 1.0.sp,
        maxLines = 1,
        softWrap = false,
        color = secondaryText.copy(alpha = 0.85f)
      )
      Text(
        text = title,
        fontFamily = FunctionalSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        color = primaryText
      )
      Text(
        text = subtitle,
        fontFamily = FunctionalSansFontFamily,
        fontSize = 11.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        color = secondaryText
      )
    }
    if (trailing != null) {
      Spacer(modifier = Modifier.width(6.dp))
      trailing()
    }
  }
}
