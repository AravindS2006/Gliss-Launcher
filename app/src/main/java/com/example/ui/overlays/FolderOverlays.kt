package com.example.ui.overlays

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.graphics.AppIconCache
import com.example.core.haptics.LocalMistHaptics
import com.example.core.haptics.MistHapticEvent
import com.example.data.apps.AppIndexHelper
import com.example.data.apps.AppInfo
import com.example.data.preferences.IconStyle
import com.example.data.workspace.AppFolder
import com.example.ui.components.GlassSurface
import com.example.ui.components.MistAppIcon
import com.example.ui.theme.EditorialDisplayFontFamily
import com.example.ui.theme.FunctionalSansFontFamily
import com.example.ui.theme.MistColors
import java.util.UUID

/**
 * Refined 2x2 liquid-glass mini-preview squircle representing a Pinned Pop-Up Folder on Home.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun HomeFolderTile(
  folder: AppFolder,
  previewApps: List<AppInfo>,
  showLabel: Boolean,
  tileSize: Dp,
  iconCache: AppIconCache,
  iconStyle: IconStyle,
  reducedMotion: Boolean,
  lowPowerMode: Boolean,
  onClick: () -> Unit,
  onLongClick: () -> Unit,
  modifier: Modifier = Modifier
) {
  val haptics = LocalMistHaptics.current
  val shape = remember { RoundedCornerShape(14.dp) }
  val fillModifier = if (lowPowerMode) {
    Modifier.background(Color(0xD81B1D24)).border(0.75.dp, Color(0x46FFFFFF), shape)
  } else {
    Modifier
      .background(
        Brush.verticalGradient(listOf(MistColors.IconTileFillTop, MistColors.IconTileFillBottom))
      )
      .border(0.85.dp, Brush.linearGradient(listOf(MistColors.SpecularRimTop, MistColors.SpecularRimMid, MistColors.SpecularRimBottom)), shape)
  }
  val miniSize = (tileSize - 14.dp) / 2f

  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = modifier
      .heightIn(min = 48.dp)
      .clip(RoundedCornerShape(16.dp))
      .combinedClickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = ripple(bounded = true, color = MistColors.PureWhite.copy(alpha = 0.25f)),
        onClick = {
          haptics.trigger(MistHapticEvent.TAP_LIGHT)
          onClick()
        },
        onLongClick = {
          haptics.trigger(MistHapticEvent.LONG_PRESS)
          onLongClick()
        }
      )
      .padding(horizontal = 2.dp, vertical = 2.dp)
      .testTag("home_folder_${folder.id}")
  ) {
    Box(
      contentAlignment = Alignment.Center,
      modifier = Modifier
        .size(tileSize)
        .clip(shape)
        .then(fillModifier)
        .padding(5.dp)
    ) {
      if (previewApps.isEmpty()) {
        Icon(
          imageVector = Icons.Outlined.Folder,
          contentDescription = folder.name,
          tint = MistColors.OffWhite.copy(alpha = 0.85f),
          modifier = Modifier.size(tileSize * 0.45f)
        )
      } else {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            previewApps.getOrNull(0)?.let {
              MistAppIcon(it, iconCache, iconStyle, tileSize = miniSize, reducedMotion = reducedMotion, lowPowerMode = lowPowerMode)
            } ?: Spacer(modifier = Modifier.size(miniSize))
            previewApps.getOrNull(1)?.let {
              MistAppIcon(it, iconCache, iconStyle, tileSize = miniSize, reducedMotion = reducedMotion, lowPowerMode = lowPowerMode)
            } ?: Spacer(modifier = Modifier.size(miniSize))
          }
          Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            previewApps.getOrNull(2)?.let {
              MistAppIcon(it, iconCache, iconStyle, tileSize = miniSize, reducedMotion = reducedMotion, lowPowerMode = lowPowerMode)
            } ?: Spacer(modifier = Modifier.size(miniSize))
            previewApps.getOrNull(3)?.let {
              MistAppIcon(it, iconCache, iconStyle, tileSize = miniSize, reducedMotion = reducedMotion, lowPowerMode = lowPowerMode)
            } ?: Spacer(modifier = Modifier.size(miniSize))
          }
        }
      }
    }
    if (showLabel) {
      Spacer(modifier = Modifier.width(12.dp))
      Column {
        Text(
          text = folder.name,
          fontFamily = FunctionalSansFontFamily,
          fontWeight = FontWeight.Medium,
          fontSize = 15.sp,
          color = MistColors.OffWhite,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis
        )
        Text(
          text = "${folder.appKeys.size} apps",
          fontFamily = FunctionalSansFontFamily,
          fontSize = 11.sp,
          color = MistColors.FrostedGrey
        )
      }
    }
  }
}

/**
 * Centered frosted Pop-Up Folder Glass Deck.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PopUpFolderDialog(
  folder: AppFolder,
  apps: List<AppInfo>,
  iconCache: AppIconCache,
  iconStyle: IconStyle,
  reducedMotion: Boolean,
  lowPowerMode: Boolean,
  onLaunchApp: (AppInfo) -> Unit,
  onEditFolder: () -> Unit,
  onTogglePin: () -> Unit,
  onDismiss: () -> Unit
) {
  val haptics = LocalMistHaptics.current
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    GlassSurface(
      shape = RoundedCornerShape(26.dp),
      backgroundColor = Color(0xF215161B),
      lowPowerMode = lowPowerMode,
      modifier = Modifier
        .padding(horizontal = 20.dp, vertical = 28.dp)
        .fillMaxWidth()
        .widthIn(max = 380.dp)
        .testTag("popup_folder_dialog")
    ) {
      Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "POP-UP FOLDER",
              fontFamily = FunctionalSansFontFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = 9.5.sp,
              letterSpacing = 1.1.sp,
              color = MistColors.FrostedGrey
            )
            Text(
              text = folder.name,
              fontFamily = EditorialDisplayFontFamily,
              fontSize = 26.sp,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              color = MistColors.PureWhite
            )
          }
          IconButton(onClick = {
            haptics.trigger(MistHapticEvent.TAP_LIGHT)
            onTogglePin()
          }) {
            Icon(
              imageVector = if (folder.pinToHome) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
              contentDescription = if (folder.pinToHome) "Unpin from Home" else "Pin to Home",
              tint = if (folder.pinToHome) MistColors.PureWhite else MistColors.FrostedGrey
            )
          }
          IconButton(
            onClick = {
              haptics.trigger(MistHapticEvent.TAP_LIGHT)
              onEditFolder()
            },
            modifier = Modifier.testTag("popup_folder_edit_button")
          ) {
            Icon(
              imageVector = Icons.Outlined.Edit,
              contentDescription = "Edit folder",
              tint = MistColors.OffWhite
            )
          }
        }

        HorizontalDivider(color = MistColors.HairlineDivider, modifier = Modifier.padding(vertical = 8.dp))

        if (apps.isEmpty()) {
          Text(
            text = "No apps in this folder yet. Tap the edit icon to add essentials.",
            fontFamily = FunctionalSansFontFamily,
            fontSize = 13.sp,
            color = MistColors.FrostedGrey,
            modifier = Modifier.padding(vertical = 18.dp)
          )
        } else {
          FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.fillMaxWidth()
          ) {
            apps.forEach { app ->
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                  .width(74.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = ripple(bounded = true, color = MistColors.PureWhite.copy(alpha = 0.2f)),
                    onClick = {
                      haptics.trigger(MistHapticEvent.CONFIRM)
                      onLaunchApp(app)
                    }
                  )
                  .padding(vertical = 6.dp, horizontal = 4.dp)
              ) {
                MistAppIcon(
                  app = app,
                  iconCache = iconCache,
                  iconStyle = iconStyle,
                  tileSize = 46.dp,
                  reducedMotion = reducedMotion,
                  lowPowerMode = lowPowerMode
                )
                Spacer(modifier = Modifier.height(5.dp))
                Text(
                  text = app.label,
                  fontFamily = FunctionalSansFontFamily,
                  fontSize = 11.5.sp,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  color = MistColors.OffWhite
                )
              }
            }
          }
        }
      }
    }
  }
}

/**
 * Create/Edit Pop-Up Folder dialog with searchable app selector.
 */
@Composable
fun FolderEditorDialog(
  initialFolder: AppFolder?,
  allApps: List<AppInfo>,
  iconCache: AppIconCache,
  iconStyle: IconStyle,
  lowPowerMode: Boolean,
  onSave: (AppFolder) -> Unit,
  onDelete: ((String) -> Unit)? = null,
  onDismiss: () -> Unit
) {
  val haptics = LocalMistHaptics.current
  var name by remember(initialFolder?.id) { mutableStateOf(initialFolder?.name.orEmpty()) }
  var pinToHome by remember(initialFolder?.id) { mutableStateOf(initialFolder?.pinToHome ?: true) }
  var selectedKeys by remember(initialFolder?.id) { mutableStateOf(initialFolder?.appKeys?.toSet() ?: emptySet()) }
  var query by remember { mutableStateOf("") }

  val filteredApps = remember(allApps, query) {
    AppIndexHelper.filterApps(allApps, query)
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    GlassSurface(
      shape = RoundedCornerShape(24.dp),
      backgroundColor = Color(0xF515161B),
      lowPowerMode = lowPowerMode,
      modifier = Modifier
        .padding(horizontal = 16.dp, vertical = 20.dp)
        .fillMaxWidth()
        .widthIn(max = 440.dp)
        .heightIn(max = 620.dp)
        .testTag("folder_editor_dialog")
    ) {
      Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
        Text(
          text = if (initialFolder == null) "New Pop-Up Folder" else "Edit Folder",
          fontFamily = EditorialDisplayFontFamily,
          fontSize = 25.sp,
          color = MistColors.PureWhite
        )
        Spacer(modifier = Modifier.height(10.dp))

        // Name field
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x28FFFFFF))
            .border(0.75.dp, Color(0x42FFFFFF), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 12.dp),
          contentAlignment = Alignment.CenterStart
        ) {
          if (name.isEmpty()) {
            Text(
              text = "Folder name (e.g. Work, Social, Finance)",
              fontFamily = FunctionalSansFontFamily,
              fontSize = 13.5.sp,
              color = MistColors.FrostedGrey
            )
          }
          BasicTextField(
            value = name,
            onValueChange = { if (it.length <= 24) name = it },
            singleLine = true,
            textStyle = TextStyle(
              fontFamily = FunctionalSansFontFamily,
              fontSize = 14.sp,
              color = MistColors.PureWhite
            ),
            cursorBrush = SolidColor(MistColors.PureWhite),
            modifier = Modifier
              .fillMaxWidth()
              .testTag("folder_name_input")
          )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
        ) {
          Text(
            text = "Pin folder on Home screen",
            fontFamily = FunctionalSansFontFamily,
            fontSize = 13.5.sp,
            color = MistColors.OffWhite,
            modifier = Modifier.weight(1f)
          )
          Switch(
            checked = pinToHome,
            onCheckedChange = { pinToHome = it },
            colors = SwitchDefaults.colors(
              checkedThumbColor = MistColors.NearBlack,
              checkedTrackColor = MistColors.OffWhite,
              uncheckedThumbColor = MistColors.MistGrey,
              uncheckedTrackColor = MistColors.SecondaryCharcoal
            )
          )
        }

        // App filter
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x1CFFFFFF))
            .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = MistColors.MistGrey,
            modifier = Modifier.size(17.dp)
          )
          Spacer(modifier = Modifier.width(8.dp))
          Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (query.isEmpty()) {
              Text(
                text = "Select apps (${selectedKeys.size} chosen)…",
                fontFamily = FunctionalSansFontFamily,
                fontSize = 13.sp,
                color = MistColors.FrostedGrey
              )
            }
            BasicTextField(
              value = query,
              onValueChange = { query = it },
              singleLine = true,
              textStyle = TextStyle(
                fontFamily = FunctionalSansFontFamily,
                fontSize = 13.sp,
                color = MistColors.PureWhite
              ),
              cursorBrush = SolidColor(MistColors.PureWhite),
              modifier = Modifier.fillMaxWidth()
            )
          }
        }

        Spacer(modifier = Modifier.height(6.dp))

        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f, fill = false)
            .heightIn(min = 120.dp, max = 260.dp),
          verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
          items(items = filteredApps, key = { it.componentKey }) { app ->
            val checked = app.componentKey in selectedKeys
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(if (checked) Color(0x22FFFFFF) else Color.Transparent)
                .clickable {
                  haptics.trigger(MistHapticEvent.TAP_LIGHT)
                  selectedKeys = if (checked) selectedKeys - app.componentKey else selectedKeys + app.componentKey
                }
                .padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
              MistAppIcon(app, iconCache, iconStyle, tileSize = 30.dp, lowPowerMode = lowPowerMode)
              Spacer(modifier = Modifier.width(10.dp))
              Text(
                text = app.label,
                fontFamily = FunctionalSansFontFamily,
                fontSize = 13.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                color = MistColors.OffWhite,
                modifier = Modifier.weight(1f)
              )
              Icon(
                imageVector = if (checked) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                contentDescription = null,
                tint = if (checked) MistColors.PureWhite else MistColors.FrostedGrey,
                modifier = Modifier.size(20.dp)
              )
            }
          }
        }

        HorizontalDivider(color = MistColors.HairlineDivider, modifier = Modifier.padding(vertical = 8.dp))

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          if (initialFolder != null && onDelete != null) {
            TextButton(onClick = {
              haptics.trigger(MistHapticEvent.TAP_LIGHT)
              onDelete(initialFolder.id)
            }) {
              Icon(
                imageVector = Icons.Outlined.DeleteOutline,
                contentDescription = null,
                tint = MistColors.MistGrey,
                modifier = Modifier.size(16.dp)
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text("Delete", color = MistColors.MistGrey, fontFamily = FunctionalSansFontFamily, fontSize = 12.5.sp)
            }
          } else {
            TextButton(onClick = onDismiss) {
              Text("Cancel", color = MistColors.MistGrey, fontFamily = FunctionalSansFontFamily, fontSize = 12.5.sp)
            }
          }
          Button(
            onClick = {
              val cleanName = name.trim().ifBlank { "Folder" }
              haptics.trigger(MistHapticEvent.CONFIRM)
              onSave(
                AppFolder(
                  id = initialFolder?.id ?: "folder_${UUID.randomUUID()}",
                  name = cleanName,
                  appKeys = selectedKeys.toList(),
                  pinToHome = pinToHome,
                  categoryTag = initialFolder?.categoryTag
                )
              )
            },
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = MistColors.PureWhite,
              contentColor = MistColors.NearBlack
            ),
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("folder_save_button")
          ) {
            Text("Save Folder", fontFamily = FunctionalSansFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
          }
        }
      }
    }
  }
}

/**
 * Full-screen manager for Smart App Groups & Pinned Pop-Up Folders.
 */
@Composable
fun FoldersManagerScreen(
  folders: List<AppFolder>,
  showFoldersInDrawer: Boolean,
  allApps: List<AppInfo>,
  iconCache: AppIconCache,
  iconStyle: IconStyle,
  lowPowerMode: Boolean,
  onSaveFolder: (AppFolder) -> Unit,
  onDeleteFolder: (String) -> Unit,
  onApplySmartSuggestions: () -> Unit,
  onSetShowFoldersInDrawer: (Boolean) -> Unit,
  onClose: () -> Unit
) {
  BackHandler(onBack = onClose)
  val haptics = LocalMistHaptics.current
  var editingFolder by remember { mutableStateOf<AppFolder?>(null) }
  var showNewEditor by remember { mutableStateOf(false) }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(Color(0xE00B0B0D))
      .windowInsetsPadding(WindowInsets.statusBars)
      .windowInsetsPadding(WindowInsets.navigationBars)
      .testTag("folders_manager_screen"),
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
          text = "Pop-Up Folders",
          fontFamily = FunctionalSansFontFamily,
          fontSize = 23.sp,
          color = MistColors.OffWhite,
          modifier = Modifier.weight(1f)
        )
        IconButton(
          onClick = {
            haptics.trigger(MistHapticEvent.TAP_LIGHT)
            showNewEditor = true
          },
          modifier = Modifier.testTag("folders_create_button")
        ) {
          Icon(Icons.Rounded.Add, contentDescription = "Create folder", tint = MistColors.PureWhite)
        }
      }

      Column(
        modifier = Modifier
          .fillMaxSize()
          .padding(horizontal = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
      ) {
        // Smart Auto-Group button (100% offline Android app categories)
        GlassSurface(
          shape = RoundedCornerShape(18.dp),
          backgroundColor = Color(0x9E17181E),
          lowPowerMode = lowPowerMode,
          modifier = Modifier.fillMaxWidth()
        ) {
          Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = MistColors.PureWhite, modifier = Modifier.size(18.dp))
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = "Smart Auto-Group (Offline)",
                fontFamily = FunctionalSansFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.5.sp,
                color = MistColors.PureWhite
              )
            }
            Text(
              text = "Automatically creates calm folders like Social, Media, Work & Finance using Android's offline app categories.",
              fontFamily = FunctionalSansFontFamily,
              fontSize = 12.sp,
              lineHeight = 17.sp,
              color = MistColors.FrostedGrey
            )
            OutlinedButton(
              onClick = {
                haptics.trigger(MistHapticEvent.CONFIRM)
                onApplySmartSuggestions()
              },
              shape = RoundedCornerShape(12.dp),
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("folders_smart_suggest_button")
            ) {
              Text("Create Suggested Folders", fontFamily = FunctionalSansFontFamily, fontSize = 13.sp, color = MistColors.PureWhite)
            }
          }
        }

        GlassSurface(
          shape = RoundedCornerShape(16.dp),
          backgroundColor = Color(0x9017181E),
          lowPowerMode = lowPowerMode,
          modifier = Modifier.fillMaxWidth()
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 10.dp)
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Show Folders in App Library", fontFamily = FunctionalSansFontFamily, fontSize = 14.sp, color = MistColors.OffWhite)
              Text("Adds a slim chip strip above your A–Z list", fontFamily = FunctionalSansFontFamily, fontSize = 11.5.sp, color = MistColors.FrostedGrey)
            }
            Switch(
              checked = showFoldersInDrawer,
              onCheckedChange = onSetShowFoldersInDrawer,
              colors = SwitchDefaults.colors(
                checkedThumbColor = MistColors.NearBlack,
                checkedTrackColor = MistColors.OffWhite,
                uncheckedThumbColor = MistColors.MistGrey,
                uncheckedTrackColor = MistColors.SecondaryCharcoal
              )
            )
          }
        }

        if (folders.isEmpty()) {
          Text(
            text = "No folders yet. Tap + to build a custom Pop-Up Folder or run Smart Auto-Group above.",
            fontFamily = FunctionalSansFontFamily,
            fontSize = 13.sp,
            color = MistColors.FrostedGrey,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 12.dp)
          )
        } else {
          LazyColumn(
            verticalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f)
          ) {
            items(items = folders, key = { it.id }) { folder ->
              GlassSurface(
                shape = RoundedCornerShape(16.dp),
                backgroundColor = Color(0x9417181E),
                lowPowerMode = lowPowerMode,
                modifier = Modifier
                  .fillMaxWidth()
                  .clickable {
                    haptics.trigger(MistHapticEvent.TAP_LIGHT)
                    editingFolder = folder
                  }
              ) {
                Row(
                  verticalAlignment = Alignment.CenterVertically,
                  modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                  Icon(Icons.Outlined.Folder, contentDescription = null, tint = MistColors.OffWhite, modifier = Modifier.size(20.dp))
                  Spacer(modifier = Modifier.width(12.dp))
                  Column(modifier = Modifier.weight(1f)) {
                    Text(folder.name, fontFamily = FunctionalSansFontFamily, fontWeight = FontWeight.SemiBold, fontSize = 14.5.sp, color = MistColors.PureWhite)
                    Text(
                      text = "${folder.appKeys.size} apps · ${if (folder.pinToHome) "Pinned on Home" else "Library only"}",
                      fontFamily = FunctionalSansFontFamily,
                      fontSize = 12.sp,
                      color = MistColors.FrostedGrey
                    )
                  }
                  IconButton(onClick = {
                    haptics.trigger(MistHapticEvent.TAP_LIGHT)
                    onSaveFolder(folder.copy(pinToHome = !folder.pinToHome))
                  }) {
                    Icon(
                      imageVector = if (folder.pinToHome) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                      contentDescription = if (folder.pinToHome) "Unpin" else "Pin",
                      tint = if (folder.pinToHome) MistColors.PureWhite else MistColors.FrostedGrey
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (showNewEditor) {
    FolderEditorDialog(
      initialFolder = null,
      allApps = allApps,
      iconCache = iconCache,
      iconStyle = iconStyle,
      lowPowerMode = lowPowerMode,
      onSave = {
        onSaveFolder(it)
        showNewEditor = false
      },
      onDismiss = { showNewEditor = false }
    )
  }

  editingFolder?.let { target ->
    FolderEditorDialog(
      initialFolder = target,
      allApps = allApps,
      iconCache = iconCache,
      iconStyle = iconStyle,
      lowPowerMode = lowPowerMode,
      onSave = {
        onSaveFolder(it)
        editingFolder = null
      },
      onDelete = { id ->
        onDeleteFolder(id)
        editingFolder = null
      },
      onDismiss = { editingFolder = null }
    )
  }
}
