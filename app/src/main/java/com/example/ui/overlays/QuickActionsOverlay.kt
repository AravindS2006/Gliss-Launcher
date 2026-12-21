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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.ui.components.GlassSurface
import com.example.ui.theme.FunctionalSansFontFamily
import com.example.ui.theme.MistColors

@Composable
fun QuickActionsOverlay(
  isDefaultLauncher: Boolean,
  linkedLockAppLabel: String? = null,
  isAccessibilityLockEnabled: Boolean = false,
  isEcoMode: Boolean = false,
  activeFocusMinutesLeft: Int = 0,
  reducedMotion: Boolean = false,
  lowPowerMode: Boolean = false,
  onLockScreen: () -> Unit,
  onToggleEcoMode: () -> Unit = {},
  onToggleFocusSession: () -> Unit = {},
  onOpenQuickNotes: () -> Unit = {},
  onOpenFolders: () -> Unit = {},
  onOpenLibrary: () -> Unit,
  onOpenSearch: () -> Unit,
  onOpenWallpaper: () -> Unit,
  onOpenFavorites: () -> Unit,
  onOpenPreferences: () -> Unit,
  onOpenDeviceSettings: () -> Unit,
  onRequestDefaultHome: () -> Unit,
  onDismiss: () -> Unit
) {
  BackHandler(onBack = onDismiss)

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

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color(0x8A07080A))
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = onDismiss
      )
      .windowInsetsPadding(WindowInsets.navigationBars)
      .padding(horizontal = 20.dp, vertical = 20.dp)
      .testTag("quick_actions_overlay")
  ) {
    GlassSurface(
      modifier = Modifier
        .align(Alignment.BottomEnd)
        .fillMaxWidth()
        .widthIn(max = 324.dp)
        .graphicsLayer {
          val p = reveal.value
          alpha = p.coerceIn(0f, 1f)
          val s = 0.94f + 0.06f * p
          scaleX = s
          scaleY = s
        }
        .clickable(
          interactionSource = remember { MutableInteractionSource() },
          indication = null,
          onClick = {}
        ),
      shape = RoundedCornerShape(24.dp),
      backgroundColor = Color(0xF5111215),
      borderColor = Color(0x30FFFFFF),
      lowPowerMode = lowPowerMode
    ) {
      Column(
        modifier = Modifier
          .verticalScroll(rememberScrollState())
          .padding(vertical = 12.dp)
      ) {
        Text(
          text = stringResource(R.string.quick_actions_title),
          fontFamily = FunctionalSansFontFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = 17.sp,
          letterSpacing = (-0.2).sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          color = MistColors.PureWhite,
          modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
        )

        HorizontalDivider(
          color = MistColors.HairlineDivider,
          modifier = Modifier.padding(bottom = 6.dp)
        )

        // Primary action placed at the very top with luminous emphasis so Preferences is impossible to miss
        QuickActionRow(
          icon = Icons.Outlined.Tune,
          label = stringResource(R.string.action_launcher_settings),
          badge = stringResource(R.string.action_preferences_badge),
          badgeHighlighted = true,
          rowFeatured = true,
          testTag = "qa_preferences",
          onClick = onOpenPreferences
        )

        val lockActive = linkedLockAppLabel != null || isAccessibilityLockEnabled
        QuickActionRow(
          icon = Icons.Rounded.PowerSettingsNew,
          label = stringResource(R.string.action_lock_screen),
          badge = linkedLockAppLabel ?: if (isAccessibilityLockEnabled) "Active" else "Set Up",
          badgeHighlighted = lockActive,
          testTag = "qa_lock_screen",
          onClick = onLockScreen
        )
        QuickActionRow(
          icon = Icons.Outlined.Timer,
          label = if (activeFocusMinutesLeft > 0) "End Focus Session" else "Start Focus Session",
          badge = if (activeFocusMinutesLeft > 0) "${activeFocusMinutesLeft}m left" else "25 min",
          badgeHighlighted = activeFocusMinutesLeft > 0,
          testTag = "qa_focus_session",
          onClick = onToggleFocusSession
        )
        QuickActionRow(
          icon = Icons.Outlined.Eco,
          label = if (isEcoMode) "Mode: Eco" else "Mode: Balanced",
          badge = if (isEcoMode) "Max Saver" else "Fluid",
          badgeHighlighted = isEcoMode,
          testTag = "qa_eco_toggle",
          onClick = onToggleEcoMode
        )
        QuickActionRow(
          icon = Icons.Outlined.EditNote,
          label = stringResource(R.string.action_quick_notes),
          testTag = "qa_quick_notes",
          onClick = onOpenQuickNotes
        )
        QuickActionRow(
          icon = Icons.Outlined.Folder,
          label = stringResource(R.string.action_popup_folders),
          testTag = "qa_folders",
          onClick = onOpenFolders
        )
        QuickActionRow(
          icon = Icons.Outlined.Image,
          label = stringResource(R.string.action_wallpaper_studio),
          testTag = "qa_wallpaper",
          onClick = onOpenWallpaper
        )
        QuickActionRow(
          icon = Icons.Outlined.StarOutline,
          label = stringResource(R.string.action_manage_favorites),
          testTag = "qa_favorites",
          onClick = onOpenFavorites
        )
        QuickActionRow(
          icon = Icons.Outlined.Apps,
          label = stringResource(R.string.action_app_library),
          testTag = "qa_app_library",
          onClick = onOpenLibrary
        )
        QuickActionRow(
          icon = Icons.Outlined.Search,
          label = stringResource(R.string.action_search_apps),
          testTag = "qa_search_apps",
          onClick = onOpenSearch
        )

        HorizontalDivider(
          color = MistColors.HairlineDivider,
          modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
        )

        QuickActionRow(
          icon = Icons.Outlined.Home,
          label = stringResource(
            if (isDefaultLauncher) R.string.action_change_default_home else R.string.action_set_default_home
          ),
          badge = if (isDefaultLauncher) "Switch" else "Set",
          badgeHighlighted = !isDefaultLauncher,
          testTag = "qa_default_home",
          onClick = onRequestDefaultHome
        )
        QuickActionRow(
          icon = Icons.Outlined.Settings,
          label = stringResource(R.string.action_system_settings),
          testTag = "qa_device_settings",
          onClick = onOpenDeviceSettings
        )
      }
    }
  }
}

private val RowShape = RoundedCornerShape(14.dp)
private val IconWellShape = RoundedCornerShape(10.dp)
private val BadgePillShape = RoundedCornerShape(8.dp)

@Composable
private fun QuickActionRow(
  icon: ImageVector,
  label: String,
  testTag: String,
  onClick: () -> Unit,
  badge: String? = null,
  badgeHighlighted: Boolean = false,
  rowFeatured: Boolean = false
) {
  val haptics = LocalMistHaptics.current
  val featuredBg = if (rowFeatured) Modifier.background(Color(0x16FFFFFF)).border(0.65.dp, Color(0x2EFFFFFF), RowShape) else Modifier
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.Start,
    modifier = Modifier
      .fillMaxWidth()
      .padding(horizontal = 8.dp, vertical = if (rowFeatured) 2.dp else 0.dp)
      .heightIn(min = 48.dp)
      .clip(RowShape)
      .then(featuredBg)
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = ripple(bounded = true, color = MistColors.PureWhite),
        onClick = {
          haptics.trigger(MistHapticEvent.TAP_LIGHT)
          onClick()
        }
      )
      .padding(horizontal = 10.dp, vertical = 8.dp)
      .testTag(testTag)
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
        .size(32.dp)
        .clip(IconWellShape)
        .background(if (rowFeatured) Color(0x2EFFFFFF) else Color(0x16FFFFFF))
        .border(0.6.dp, if (rowFeatured) Color(0x46FFFFFF) else Color(0x20FFFFFF), IconWellShape)
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = if (rowFeatured) MistColors.PureWhite else MistColors.OffWhite.copy(alpha = 0.92f),
        modifier = Modifier.size(17.dp)
      )
    }
    Spacer(modifier = Modifier.width(12.dp))
    Text(
      text = label,
      fontFamily = FunctionalSansFontFamily,
      fontWeight = if (rowFeatured) FontWeight.SemiBold else FontWeight.Normal,
      fontSize = 14.sp,
      maxLines = 1,
      overflow = TextOverflow.Ellipsis,
      color = if (rowFeatured) MistColors.PureWhite else MistColors.OffWhite,
      modifier = Modifier.weight(1f)
    )
    if (badge != null) {
      Spacer(modifier = Modifier.width(8.dp))
      Box(
        modifier = Modifier
          .clip(BadgePillShape)
          .background(if (badgeHighlighted) Color(0x28FFFFFF) else Color(0x14FFFFFF))
          .border(
            width = 0.6.dp,
            color = if (badgeHighlighted) Color(0x40FFFFFF) else Color(0x20FFFFFF),
            shape = BadgePillShape
          )
          .padding(horizontal = 8.dp, vertical = 3.dp)
      ) {
        Text(
          text = badge,
          fontFamily = FunctionalSansFontFamily,
          fontWeight = FontWeight.Medium,
          fontSize = 11.sp,
          maxLines = 1,
          softWrap = false,
          overflow = TextOverflow.Ellipsis,
          color = if (badgeHighlighted) MistColors.PureWhite else MistColors.MistGrey,
          modifier = Modifier.widthIn(max = 104.dp)
        )
      }
    }
  }
}
