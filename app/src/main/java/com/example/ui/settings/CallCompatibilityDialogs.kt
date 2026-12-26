package com.example.ui.settings

import android.os.Build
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.haptics.LocalMistHaptics
import com.example.core.haptics.MistHapticEvent
import com.example.platform.CallCompatibilityHelper
import com.example.platform.CallingAppCandidate
import com.example.ui.components.GlassSurface
import com.example.ui.theme.EditorialDisplayFontFamily
import com.example.ui.theme.FunctionalSansFontFamily
import com.example.ui.theme.MistColors

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CallCompatibilityDialog(
  onOpenNotificationSettings: (String) -> Unit,
  onOpenFullScreenSettings: (String) -> Unit,
  onOpenAppInfo: (String) -> Unit,
  onDismiss: () -> Unit
) {
  val context = LocalContext.current
  val haptics = LocalMistHaptics.current
  val oemGuide = remember { CallCompatibilityHelper.oemCallGuideFor() }
  val callingApps = remember(context) { CallCompatibilityHelper.discoverCallingApps(context) }
  val supportsFullScreenIntentSettings = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    GlassSurface(
      shape = RoundedCornerShape(24.dp),
      backgroundColor = Color(0xF216171B),
      modifier = Modifier
        .padding(horizontal = 16.dp, vertical = 24.dp)
        .fillMaxWidth()
        .widthIn(max = 440.dp)
        .testTag("call_compatibility_dialog")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        Text(
          text = "CALLS & INCOMING POP-UPS",
          fontFamily = FunctionalSansFontFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = 10.5.sp,
          letterSpacing = 1.0.sp,
          color = MistColors.FrostedGrey
        )
        Text(
          text = "Phone & WhatsApp Calls",
          fontFamily = EditorialDisplayFontFamily,
          fontSize = 24.sp,
          color = MistColors.PureWhite
        )

        // OEM Pop-Up & Battery Saver Guide (Vivo / iQOO, Xiaomi, OnePlus, Samsung, Android 14+)
        Column(
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x16FFFFFF))
            .border(0.65.dp, Color(0x2CFFFFFF), RoundedCornerShape(16.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("call_oem_guide_card")
        ) {
          Text(
            text = oemGuide.deviceFamily.uppercase(java.util.Locale.getDefault()),
            fontFamily = FunctionalSansFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.sp,
            letterSpacing = 0.9.sp,
            color = MistColors.FrostedGrey
          )
          Text(
            text = oemGuide.summary,
            fontFamily = FunctionalSansFontFamily,
            fontSize = 12.sp,
            lineHeight = 17.sp,
            color = MistColors.OffWhite.copy(alpha = 0.88f)
          )
          oemGuide.checklist.forEachIndexed { idx, step ->
            Row(verticalAlignment = Alignment.Top) {
              Text(
                text = "${idx + 1}.",
                fontFamily = FunctionalSansFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                color = MistColors.PureWhite,
                modifier = Modifier.width(18.dp)
              )
              Text(
                text = step,
                fontFamily = FunctionalSansFontFamily,
                fontSize = 12.sp,
                lineHeight = 16.5.sp,
                color = MistColors.OffWhite.copy(alpha = 0.90f),
                modifier = Modifier.weight(1f)
              )
            }
          }
        }

        // Per-App Quick Fixes for Phone & VoIP apps
        if (callingApps.isNotEmpty()) {
          Text(
            text = "NATIVE CALLING APP SETTINGS",
            fontFamily = FunctionalSansFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.sp,
            letterSpacing = 0.9.sp,
            color = MistColors.FrostedGrey
          )
          callingApps.forEach { app ->
            CallingAppQuickFixCard(
              app = app,
              supportsFullScreenButton = supportsFullScreenIntentSettings,
              onOpenNotifications = { onOpenNotificationSettings(app.packageName) },
              onOpenFullScreen = { onOpenFullScreenSettings(app.packageName) },
              onOpenAppInfo = { onOpenAppInfo(app.packageName) }
            )
          }
        }

        OutlinedButton(
          onClick = {
            haptics.trigger(MistHapticEvent.TAP_LIGHT)
            onOpenAppInfo(context.packageName)
          },
          shape = RoundedCornerShape(12.dp),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = MistColors.PureWhite),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("call_compat_gliss_app_info_button")
        ) {
          Text(
            text = "Gliss App Info (Battery Settings)",
            fontFamily = FunctionalSansFontFamily,
            fontSize = 12.5.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
          )
        }

        HorizontalDivider(color = MistColors.HairlineDivider)

        TextButton(
          onClick = {
            haptics.trigger(MistHapticEvent.TAP_LIGHT)
            onDismiss()
          },
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("call_compat_close_button")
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CallingAppQuickFixCard(
  app: CallingAppCandidate,
  supportsFullScreenButton: Boolean,
  onOpenNotifications: () -> Unit,
  onOpenFullScreen: () -> Unit,
  onOpenAppInfo: () -> Unit
) {
  val haptics = LocalMistHaptics.current
  Column(
    verticalArrangement = Arrangement.spacedBy(8.dp),
    modifier = Modifier
      .fillMaxWidth()
      .clip(RoundedCornerShape(14.dp))
      .background(Color(0x14FFFFFF))
      .border(0.6.dp, Color(0x28FFFFFF), RoundedCornerShape(14.dp))
      .padding(horizontal = 12.dp, vertical = 10.dp)
      .testTag("call_app_fix_${app.packageName}")
  ) {
    Row(
      verticalAlignment = Alignment.CenterVertically,
      modifier = Modifier.fillMaxWidth()
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = app.label,
          fontFamily = FunctionalSansFontFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = 13.5.sp,
          color = MistColors.PureWhite,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = app.roleLabel,
          fontFamily = FunctionalSansFontFamily,
          fontSize = 11.sp,
          color = MistColors.FrostedGrey
        )
      }
    }
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(8.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
      QuickSettingsChip(
        label = stringResource(R.string.call_compat_notifications_btn),
        onClick = {
          haptics.trigger(MistHapticEvent.TAP_LIGHT)
          onOpenNotifications()
        }
      )
      if (supportsFullScreenButton) {
        QuickSettingsChip(
          label = stringResource(R.string.call_compat_fullscreen_btn),
          onClick = {
            haptics.trigger(MistHapticEvent.TAP_LIGHT)
            onOpenFullScreen()
          }
        )
      }
      QuickSettingsChip(
        label = stringResource(R.string.call_compat_app_info_btn),
        onClick = {
          haptics.trigger(MistHapticEvent.TAP_LIGHT)
          onOpenAppInfo()
        }
      )
    }
  }
}

@Composable
private fun QuickSettingsChip(
  label: String,
  onClick: () -> Unit
) {
  Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier
      .heightIn(min = 48.dp)
      .clip(RoundedCornerShape(12.dp))
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = ripple(bounded = true, color = MistColors.PureWhite),
        onClick = onClick
      )
      .background(Color(0x22FFFFFF))
      .border(0.65.dp, Color(0x3DFFFFFF), RoundedCornerShape(12.dp))
      .padding(horizontal = 12.dp, vertical = 8.dp)
  ) {
    Text(
      text = label,
      fontFamily = FunctionalSansFontFamily,
      fontWeight = FontWeight.Medium,
      fontSize = 12.sp,
      maxLines = 1,
      softWrap = false,
      color = MistColors.PureWhite
    )
  }
}
