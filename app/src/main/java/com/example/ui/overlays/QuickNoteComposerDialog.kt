package com.example.ui.overlays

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckBox
import androidx.compose.material.icons.outlined.CheckBoxOutlineBlank
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.core.haptics.LocalMistHaptics
import com.example.core.haptics.MistHapticEvent
import com.example.data.workspace.QuickNote
import com.example.ui.components.GlassSurface
import com.example.ui.theme.EditorialDisplayFontFamily
import com.example.ui.theme.FunctionalSansFontFamily
import com.example.ui.theme.MistColors
import java.util.UUID

/**
 * Offline frosted Quick Note & Checklist sheet feeding the Home Micro-Widget slot.
 */
@Composable
fun QuickNotesDialog(
  notes: List<QuickNote>,
  lowEffects: Boolean,
  onSaveNote: (QuickNote) -> Unit,
  onDeleteNote: (String) -> Unit,
  onDismiss: () -> Unit
) {
  val haptics = LocalMistHaptics.current
  var draft by remember { mutableStateOf("") }
  var isChecklist by remember { mutableStateOf(true) }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    GlassSurface(
      shape = RoundedCornerShape(24.dp),
      backgroundColor = Color(0xF214151A),
      lowPowerMode = lowEffects,
      modifier = Modifier
        .padding(horizontal = 16.dp, vertical = 24.dp)
        .fillMaxWidth()
        .widthIn(max = 440.dp)
        .heightIn(max = 580.dp)
        .testTag("quick_notes_dialog")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 18.dp)
      ) {
        Text(
          text = "OFFLINE SCRATCHPAD",
          fontFamily = FunctionalSansFontFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = 10.sp,
          letterSpacing = 1.1.sp,
          color = MistColors.FrostedGrey
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
          text = "Quick Notes",
          fontFamily = EditorialDisplayFontFamily,
          fontSize = 26.sp,
          color = MistColors.PureWhite
        )
        Spacer(modifier = Modifier.height(12.dp))

        // Composer row
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x26FFFFFF))
            .border(0.75.dp, Color(0x40FFFFFF), RoundedCornerShape(14.dp))
            .padding(start = 12.dp, end = 6.dp, top = 4.dp, bottom = 4.dp)
        ) {
          Box(
            modifier = Modifier
              .weight(1f)
              .padding(vertical = 8.dp),
            contentAlignment = Alignment.CenterStart
          ) {
            if (draft.isEmpty()) {
              Text(
                text = if (isChecklist) "Add a calm priority…" else "Write a quick note…",
                fontFamily = FunctionalSansFontFamily,
                fontSize = 13.5.sp,
                color = MistColors.FrostedGrey
              )
            }
            BasicTextField(
              value = draft,
              onValueChange = { if (it.length <= 160) draft = it },
              singleLine = true,
              textStyle = TextStyle(
                fontFamily = FunctionalSansFontFamily,
                fontSize = 13.5.sp,
                color = MistColors.PureWhite
              ),
              cursorBrush = SolidColor(MistColors.PureWhite),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("quick_note_input")
            )
          }
          IconButton(
            onClick = {
              val trimmed = draft.trim()
              if (trimmed.isNotEmpty()) {
                haptics.trigger(MistHapticEvent.CONFIRM)
                onSaveNote(
                  QuickNote(
                    id = "note_${UUID.randomUUID()}",
                    text = trimmed,
                    isChecklist = isChecklist,
                    isCompleted = false,
                    isPinned = notes.none { it.isPinned },
                    updatedAtMs = System.currentTimeMillis()
                  )
                )
                draft = ""
              }
            },
            modifier = Modifier.testTag("quick_note_add_button")
          ) {
            Icon(
              imageVector = Icons.Rounded.Add,
              contentDescription = "Save note",
              tint = if (draft.isNotBlank()) MistColors.PureWhite else MistColors.FrostedGrey
            )
          }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          ModeChip(
            label = "Checklist",
            selected = isChecklist,
            onClick = { isChecklist = true }
          )
          ModeChip(
            label = "Note",
            selected = !isChecklist,
            onClick = { isChecklist = false }
          )
        }

        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = MistColors.HairlineDivider)
        Spacer(modifier = Modifier.height(6.dp))

        if (notes.isEmpty()) {
          Text(
            text = "Your pinned note or top priority appears silently inside the Home Micro-Widget. Stored 100% locally on this device.",
            fontFamily = FunctionalSansFontFamily,
            fontSize = 12.5.sp,
            lineHeight = 18.sp,
            color = MistColors.FrostedGrey,
            modifier = Modifier.padding(vertical = 18.dp)
          )
        } else {
          LazyColumn(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f, fill = false)
              .heightIn(max = 280.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            items(items = notes, key = { it.id }) { note ->
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(min = 48.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(if (note.isPinned) Color(0x1EFFFFFF) else Color.Transparent)
                  .padding(horizontal = 4.dp, vertical = 2.dp)
              ) {
                if (note.isChecklist) {
                  IconButton(
                    onClick = {
                      haptics.trigger(MistHapticEvent.TAP_LIGHT)
                      onSaveNote(
                        note.copy(
                          isCompleted = !note.isCompleted,
                          updatedAtMs = System.currentTimeMillis()
                        )
                      )
                    }
                  ) {
                    Icon(
                      imageVector = if (note.isCompleted) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                      contentDescription = "Toggle done",
                      tint = if (note.isCompleted) MistColors.FrostedGrey else MistColors.OffWhite,
                      modifier = Modifier.size(19.dp)
                    )
                  }
                } else {
                  Spacer(modifier = Modifier.width(12.dp))
                }
                Text(
                  text = note.text,
                  fontFamily = FunctionalSansFontFamily,
                  fontSize = 13.5.sp,
                  textDecoration = if (note.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                  color = if (note.isCompleted) MistColors.FrostedGrey else MistColors.PureWhite,
                  maxLines = 2,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f)
                )
                IconButton(
                  onClick = {
                    haptics.trigger(MistHapticEvent.TAP_LIGHT)
                    onSaveNote(
                      note.copy(
                        isPinned = !note.isPinned,
                        updatedAtMs = System.currentTimeMillis()
                      )
                    )
                  }
                ) {
                  Icon(
                    imageVector = if (note.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                    contentDescription = if (note.isPinned) "Unpin from Home" else "Pin to Home",
                    tint = if (note.isPinned) MistColors.PureWhite else MistColors.FrostedGrey,
                    modifier = Modifier.size(17.dp)
                  )
                }
                IconButton(
                  onClick = {
                    haptics.trigger(MistHapticEvent.TAP_LIGHT)
                    onDeleteNote(note.id)
                  }
                ) {
                  Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = "Delete note",
                    tint = MistColors.FrostedGrey,
                    modifier = Modifier.size(18.dp)
                  )
                }
              }
            }
          }
        }

        Spacer(modifier = Modifier.height(8.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.End
        ) {
          Button(
            onClick = {
              haptics.trigger(MistHapticEvent.TAP_LIGHT)
              onDismiss()
            },
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = MistColors.PureWhite,
              contentColor = MistColors.NearBlack
            ),
            modifier = Modifier.heightIn(min = 48.dp)
          ) {
            Text(
              text = "Done",
              fontFamily = FunctionalSansFontFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = 13.sp
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ModeChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit
) {
  val haptics = LocalMistHaptics.current
  val shape = RoundedCornerShape(10.dp)
  Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier
      .heightIn(min = 38.dp)
      .clip(shape)
      .background(if (selected) MistColors.OffWhite else Color(0x20FFFFFF))
      .border(0.6.dp, if (selected) MistColors.OffWhite else Color(0x36FFFFFF), shape)
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = ripple(bounded = true),
        onClick = {
          haptics.trigger(MistHapticEvent.TAP_LIGHT)
          onClick()
        }
      )
      .padding(horizontal = 12.dp, vertical = 6.dp)
  ) {
    Text(
      text = label,
      fontFamily = FunctionalSansFontFamily,
      fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
      fontSize = 12.sp,
      color = if (selected) MistColors.NearBlack else MistColors.OffWhite
    )
  }
}
