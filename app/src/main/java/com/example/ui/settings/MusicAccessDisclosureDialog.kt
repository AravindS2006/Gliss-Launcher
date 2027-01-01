package com.example.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import com.example.R
import com.example.core.haptics.LocalMistHaptics
import com.example.core.haptics.MistHapticEvent
import com.example.ui.components.GlassSurface
import com.example.ui.theme.EditorialDisplayFontFamily
import com.example.ui.theme.FunctionalSansFontFamily
import com.example.ui.theme.MistColors

/**
 * Google Play-compliant Prominent Disclosure dialog shown before routing the user to
 * Android's Notification Access settings solely to enable the foreground-only Music Banner.
 */
@Composable
fun MusicAccessDisclosureDialog(
  onAllow: () -> Unit,
  onDecline: () -> Unit
) {
  val haptics = LocalMistHaptics.current

  Dialog(
    onDismissRequest = onDecline,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    GlassSurface(
      shape = RoundedCornerShape(24.dp),
      backgroundColor = Color(0xF216171B),
      modifier = Modifier
        .padding(horizontal = 16.dp, vertical = 24.dp)
        .fillMaxWidth()
        .widthIn(max = 420.dp)
        .testTag("music_access_disclosure_dialog")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .verticalScroll(rememberScrollState())
          .padding(horizontal = 20.dp, vertical = 20.dp)
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Box(
            modifier = Modifier
              .size(42.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(Color(0x24FFFFFF))
              .border(0.7.dp, Color(0x42FFFFFF), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Rounded.GraphicEq,
              contentDescription = null,
              tint = MistColors.PureWhite,
              modifier = Modifier.size(21.dp)
            )
          }
          Spacer(modifier = Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = stringResource(R.string.music_disclosure_eyebrow),
              fontFamily = FunctionalSansFontFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = 10.5.sp,
              letterSpacing = 1.0.sp,
              color = MistColors.FrostedGrey
            )
            Text(
              text = stringResource(R.string.music_disclosure_title),
              fontFamily = EditorialDisplayFontFamily,
              fontSize = 23.sp,
              lineHeight = 27.sp,
              color = MistColors.PureWhite
            )
          }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
          text = stringResource(R.string.music_disclosure_body),
          fontFamily = FunctionalSansFontFamily,
          fontSize = 12.5.sp,
          lineHeight = 18.sp,
          color = MistColors.OffWhite.copy(alpha = 0.88f)
        )

        Spacer(modifier = Modifier.height(12.dp))

        Column(
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x16FFFFFF))
            .border(0.65.dp, Color(0x2EFFFFFF), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
        ) {
          MusicDisclosureBullet(text = stringResource(R.string.music_disclosure_bullet_media))
          MusicDisclosureBullet(text = stringResource(R.string.music_disclosure_bullet_calls))
          MusicDisclosureBullet(text = stringResource(R.string.music_disclosure_bullet_battery))
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
          text = "Completely optional — you can leave Notification Access off anytime and still use every core Gliss feature safely.",
          fontFamily = FunctionalSansFontFamily,
          fontSize = 11.5.sp,
          lineHeight = 16.sp,
          color = MistColors.MistGrey.copy(alpha = 0.86f)
        )

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = MistColors.HairlineDivider)
        Spacer(modifier = Modifier.height(12.dp))

        Button(
          onClick = {
            haptics.trigger(MistHapticEvent.CONFIRM)
            onAllow()
          },
          shape = RoundedCornerShape(14.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = MistColors.PureWhite,
            contentColor = MistColors.NearBlack
          ),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("music_disclosure_allow_button")
        ) {
          Text(
            text = stringResource(R.string.music_disclosure_allow),
            fontFamily = FunctionalSansFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = 13.5.sp,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
          )
        }

        Spacer(modifier = Modifier.height(6.dp))

        TextButton(
          onClick = {
            haptics.trigger(MistHapticEvent.TAP_LIGHT)
            onDecline()
          },
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("music_disclosure_decline_button")
        ) {
          Text(
            text = stringResource(R.string.music_disclosure_decline),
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
private fun MusicDisclosureBullet(text: String) {
  Row(
    verticalAlignment = Alignment.Top,
    modifier = Modifier.fillMaxWidth()
  ) {
    Icon(
      imageVector = Icons.Outlined.VerifiedUser,
      contentDescription = null,
      tint = MistColors.OffWhite.copy(alpha = 0.86f),
      modifier = Modifier
        .padding(top = 2.dp)
        .size(15.dp)
    )
    Spacer(modifier = Modifier.width(8.dp))
    Text(
      text = text,
      fontFamily = FunctionalSansFontFamily,
      fontSize = 12.sp,
      lineHeight = 17.sp,
      color = MistColors.OffWhite.copy(alpha = 0.88f),
      modifier = Modifier.weight(1f)
    )
  }
}
