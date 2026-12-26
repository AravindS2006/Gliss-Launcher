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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.haptics.LocalMistHaptics
import com.example.core.haptics.MistHapticEvent
import com.example.data.workspace.AgendaEventSnapshot
import com.example.data.workspace.BatterySnapshot
import com.example.data.workspace.MicroWidgetKind
import com.example.data.workspace.QuickNote
import com.example.ui.theme.FunctionalSansFontFamily
import com.example.ui.theme.MistColors
import java.util.Locale

/**
 * Optional ultra-slim frosted Micro-Widget slot beneath the Date pill.
 * Disabled by default so Home stays serene; users can opt in via Preferences.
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
  val locale = Locale.getDefault()

  val surfaceColor = if (isTopBright) Color(0x28121417) else Color(0x26FFFFFF)
  val borderColor = if (isTopBright) Color(0x36121417) else Color(0x3CFFFFFF)
  val primaryText = if (isTopBright) MistColors.DeepCharcoal else MistColors.PureWhite
  val secondaryText = if (isTopBright) {
    MistColors.DeepCharcoal.copy(alpha = 0.72f)
  } else {
    MistColors.MistGrey.copy(alpha = 0.84f)
  }
  val chipShape = remember { RoundedCornerShape(18.dp) }

  Column(
    modifier = modifier
      .fillMaxWidth()
      .widthIn(max = 420.dp)
      .testTag("home_micro_widget_strip")
  ) {
    HorizontalPager(
      state = pagerState,
      pageSpacing = 10.dp,
      modifier = Modifier.fillMaxWidth()
    ) { page ->
      val kind = enabledKinds[page]
      when (kind) {
        MicroWidgetKind.BATTERY -> {
          val icon = if (battery.isCharging) Icons.Outlined.BatteryChargingFull else Icons.Outlined.BatteryStd
          val headline = when {
            battery.hasReading && battery.isCharging -> stringResource(R.string.widget_battery_charging, battery.percent)
            battery.hasReading && battery.isWarm -> stringResource(R.string.widget_battery_warm, battery.percent)
            battery.hasReading -> "${battery.percent}%"
            else -> stringResource(R.string.widget_battery_title)
          }
          val subtitle = when {
            isAutoEco -> stringResource(R.string.widget_battery_auto_eco)
            isEcoMode -> stringResource(R.string.widget_battery_eco_active)
            else -> stringResource(R.string.widget_battery_balanced)
          }
          MicroWidgetCard(
            icon = icon,
            eyebrow = stringResource(R.string.widget_eyebrow_device_care).uppercase(locale),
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
                  .padding(horizontal = 4.dp)
                  .testTag("micro_widget_eco_toggle")
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(4.dp),
                  modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(
                      if (isEcoMode) MistColors.EcoSageTint.copy(alpha = 0.90f)
                      else Color(0x24FFFFFF)
                    )
                    .border(
                      width = 0.6.dp,
                      color = if (isEcoMode) MistColors.EcoSageTint else borderColor,
                      shape = RoundedCornerShape(10.dp)
                    )
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                ) {
                  Icon(
                    imageVector = Icons.Outlined.Eco,
                    contentDescription = null,
                    tint = if (isEcoMode) MistColors.NearBlack else primaryText,
                    modifier = Modifier.size(12.dp)
                  )
                  Text(
                    text = stringResource(if (isEcoMode) R.string.mode_eco else R.string.mode_balanced),
                    fontFamily = FunctionalSansFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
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
            agendaCalendarOptIn && hasCalendarPermission ->
              stringResource(R.string.widget_agenda_clear) to stringResource(R.string.widget_agenda_no_events)
            else ->
              stringResource(R.string.widget_agenda_default_title) to stringResource(R.string.widget_agenda_link_hint)
          }
          MicroWidgetCard(
            icon = Icons.Outlined.CalendarToday,
            eyebrow = stringResource(R.string.widget_eyebrow_agenda).uppercase(locale),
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
          val title = pinnedNote?.text ?: stringResource(R.string.widget_notes_default_title)
          val subtitle = when {
            pinnedNote != null && pinnedNote.isChecklist -> {
              stringResource(
                if (pinnedNote.isCompleted) R.string.widget_notes_task_done
                else R.string.widget_notes_task_open
              )
            }
            pinnedNote != null -> {
              if (noteCount > 1) stringResource(R.string.widget_notes_pinned_count, noteCount)
              else stringResource(R.string.widget_notes_pinned_edit)
            }
            noteCount > 0 -> stringResource(R.string.widget_notes_saved_count, noteCount)
            else -> stringResource(R.string.widget_notes_empty_hint)
          }
          MicroWidgetCard(
            icon = Icons.Outlined.EditNote,
            eyebrow = stringResource(R.string.widget_eyebrow_notes).uppercase(locale),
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
        modifier = Modifier.padding(start = 8.dp)
      ) {
        enabledKinds.indices.forEach { idx ->
          val active = idx == pagerState.currentPage
          Box(
            modifier = Modifier
              .size(width = if (active) 14.dp else 4.5.dp, height = 4.dp)
              .clip(CircleShape)
              .background(
                if (active) primaryText.copy(alpha = 0.85f)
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
        text = stringResource(R.string.focus_pill_minutes_left, remainingMinutes),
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
      .heightIn(min = 58.dp)
      .clip(shape)
      .background(if (lowEffects) surfaceColor.copy(alpha = (surfaceColor.alpha + 0.08f).coerceAtMost(0.92f)) else surfaceColor)
      .border(0.7.dp, borderColor, shape)
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = ripple(bounded = true, color = primaryText.copy(alpha = 0.2f)),
        role = Role.Button,
        onClick = onClick
      )
      .padding(start = 13.dp, end = if (trailing != null) 8.dp else 14.dp, top = 10.dp, bottom = 10.dp)
      .testTag(testTag)
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
        .size(34.dp)
        .clip(RoundedCornerShape(10.dp))
        .background(primaryText.copy(alpha = 0.11f))
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = primaryText,
        modifier = Modifier.size(17.dp)
      )
    }
    Spacer(modifier = Modifier.width(12.dp))
    Column(
      verticalArrangement = Arrangement.spacedBy(1.dp),
      modifier = Modifier.weight(1f)
    ) {
      Text(
        text = eyebrow,
        fontFamily = FunctionalSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 9.5.sp,
        letterSpacing = 0.9.sp,
        maxLines = 1,
        softWrap = false,
        color = secondaryText.copy(alpha = 0.80f)
      )
      Text(
        text = title,
        fontFamily = FunctionalSansFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.5.sp,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        color = primaryText
      )
      Text(
        text = subtitle,
        fontFamily = FunctionalSansFontFamily,
        fontSize = 11.5.sp,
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
