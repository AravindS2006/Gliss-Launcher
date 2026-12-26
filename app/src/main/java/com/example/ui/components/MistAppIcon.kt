package com.example.ui.components

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.graphics.AppIconCache
import com.example.data.apps.AppInfo
import com.example.data.preferences.IconStyle
import com.example.ui.theme.FunctionalSansFontFamily
import com.example.ui.theme.MistColors

@Composable
fun MistAppIcon(
  app: AppInfo,
  iconCache: AppIconCache,
  iconStyle: IconStyle,
  tileSize: Dp,
  modifier: Modifier = Modifier,
  isPressed: Boolean = false,
  reducedMotion: Boolean = false,
  lowPowerMode: Boolean = false,
  highContrastBackdrop: Boolean = false
) {
  val cached = iconCache.getCached(app.componentKey, iconStyle)
  val iconBitmap: ImageBitmap? = if (cached != null) {
    cached
  } else {
    val produced by produceState<ImageBitmap?>(
      initialValue = null,
      key1 = app.componentKey,
      key2 = iconStyle
    ) {
      value = iconCache.loadIcon(app, iconStyle)
    }
    produced
  }

  val isPureMono = iconStyle == IconStyle.PURE_MONO
  val isPrismGlass = iconStyle == IconStyle.DOT_MONO
  val isMonochromeTile = isPureMono || isPrismGlass
  val originalShape = remember(tileSize, isMonochromeTile) {
    if (isMonochromeTile) null else RoundedCornerShape((tileSize.value * 0.30f).dp)
  }

  // Only look up pre-attentive brand hue in Prism Glass mode; Pure Mono skips color lookup completely
  val prismStyle: LiquidPrismStyle? = remember(app.componentKey, iconBitmap, isPrismGlass) {
    if (!isPrismGlass) null
    else iconCache.getAccentColor(app.componentKey)?.let { LiquidPrismPalette.forArgb(it) }
  }

  // All geometry (CornerRadius, Stroke, Size, Offset) is cached per layout pass via drawWithCache,
  // avoiding per-frame allocations & halving GPU shader switches during 60-120Hz scrolling.
  val tileModifier = when {
    isPureMono -> {
      if (lowPowerMode) {
        val flatColor = if (highContrastBackdrop) Color(0xE80A0B0E) else Color(0xDF0D0E12)
        val borderColor = if (highContrastBackdrop) Color(0x40FFFFFF) else Color(0x2EFFFFFF)
        Modifier.drawWithCache {
          val radius = size.width * 0.36f
          val corner = CornerRadius(radius, radius)
          val stroke = Stroke(width = 0.75.dp.toPx())
          onDrawBehind {
            drawRoundRect(color = flatColor, cornerRadius = corner)
            drawRoundRect(color = borderColor, cornerRadius = corner, style = stroke)
          }
        }
      } else {
        val fillBrush = if (highContrastBackdrop) OBSIDIAN_FILL_CONTRAST_BRUSH else OBSIDIAN_FILL_BRUSH
        Modifier.drawWithCache {
          val radius = size.width * 0.36f
          val corner = CornerRadius(radius, radius)
          val stroke = Stroke(width = 0.78.dp.toPx())
          onDrawBehind {
            // Single sculpted obsidian glass body with baked upper-hemisphere quartz light-catch
            drawRoundRect(brush = fillBrush, cornerRadius = corner)
            // Precision machined platinum-to-graphite diagonal rim for tactile OLED depth
            drawRoundRect(brush = OBSIDIAN_RIM_BRUSH, cornerRadius = corner, style = stroke)
          }
        }
      }
    }
    isPrismGlass -> {
      if (lowPowerMode) {
        val flatColor = if (highContrastBackdrop) Color(0xD215161A) else MistColors.IconTileFillBottom
        val borderColor = prismStyle?.lowPowerBorder ?: MistColors.FrostedPanelBorder
        Modifier.drawWithCache {
          val radius = size.width * 0.35f
          val corner = CornerRadius(radius, radius)
          val stroke = Stroke(width = 0.75.dp.toPx())
          onDrawBehind {
            drawRoundRect(color = flatColor, cornerRadius = corner)
            drawRoundRect(color = borderColor, cornerRadius = corner, style = stroke)
          }
        }
      } else {
        val fillBrush = if (highContrastBackdrop) TILE_FILL_CONTRAST_BRUSH else TILE_FILL_BRUSH
        val sheenBrush = prismStyle?.sheenBrush ?: INNER_SHEEN_BRUSH
        val rimBrush = prismStyle?.rimBrush ?: RIM_HIGHLIGHT_BRUSH
        val sheenHeightFraction = if (prismStyle != null) 0.72f else 0.46f
        Modifier.drawWithCache {
          val radius = size.width * 0.35f
          val corner = CornerRadius(radius, radius)
          val sheenSize = Size(size.width, size.height * sheenHeightFraction)
          val stroke = Stroke(width = 0.8.dp.toPx())
          onDrawBehind {
            drawRoundRect(brush = fillBrush, cornerRadius = corner)
            drawRoundRect(brush = sheenBrush, size = sheenSize, cornerRadius = corner)
            drawRoundRect(brush = rimBrush, cornerRadius = corner, style = stroke)
          }
        }
      }
    }
    else -> {
      Modifier.clip(originalShape!!)
    }
  }

  // Optical glyph sizing: Obsidian Mono uses slightly larger silhouette scale (0.165f inset)
  // so shape constancy & internal negative space remain instantly recognizable without color.
  val glyphInsetDp = when {
    isPureMono -> (tileSize.value * 0.165f).dp
    isPrismGlass -> (tileSize.value * 0.19f).dp
    else -> 0.dp
  }

  Box(
    modifier = modifier
      .size(tileSize)
      .then(
        if (!isPressed || reducedMotion) Modifier else Modifier.graphicsLayer {
          scaleX = 0.91f
          scaleY = 0.91f
        }
      )
      .then(tileModifier),
    contentAlignment = Alignment.Center
  ) {
    val bmp = iconBitmap
    if (bmp != null) {
      Image(
        bitmap = bmp,
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = Modifier
          .fillMaxSize()
          .padding(glyphInsetDp)
      )
    } else {
      val trimmed = app.label.trim()
      val initial = if (trimmed.isNotEmpty()) {
        String(Character.toChars(Character.codePointAt(trimmed, 0))).uppercase(java.util.Locale.getDefault())
      } else {
        "?"
      }
      Text(
        text = initial,
        fontFamily = FunctionalSansFontFamily,
        fontSize = (tileSize.value * 0.36f).sp,
        color = MistColors.OffWhite.copy(alpha = 0.88f)
      )
    }
  }
}

@Immutable
private data class LiquidPrismStyle(
  val sheenBrush: Brush,
  val rimBrush: Brush,
  val lowPowerBorder: Color
)

/**
 * 12 pre-allocated spectral liquid-glass buckets (30° hue increments).
 * Eliminates per-icon Skia gradient shader allocations during rapid 120Hz scrolling.
 */
private object LiquidPrismPalette {
  private val buckets: Array<LiquidPrismStyle> = Array(12) { idx ->
    val hue = idx * 30f
    val argb = AndroidColor.HSVToColor(255, floatArrayOf(hue, 0.58f, 0.94f))
    val c = Color(argb)
    LiquidPrismStyle(
      sheenBrush = Brush.verticalGradient(
        colors = listOf(
          c.copy(alpha = 0.28f),
          c.copy(alpha = 0.09f),
          Color.Transparent
        )
      ),
      rimBrush = Brush.linearGradient(
        colors = listOf(
          c.copy(alpha = 0.44f),
          MistColors.SpecularRimMid,
          c.copy(alpha = 0.18f)
        )
      ),
      lowPowerBorder = c.copy(alpha = 0.36f)
    )
  }

  fun forArgb(argb: Int): LiquidPrismStyle {
    val hsv = FloatArray(3)
    AndroidColor.colorToHSV(argb, hsv)
    val idx = (((hsv[0] + 15f) % 360f) / 30f).toInt().coerceIn(0, buckets.lastIndex)
    return buckets[idx]
  }
}

private val OBSIDIAN_FILL_BRUSH = Brush.verticalGradient(
  colorStops = arrayOf(
    0.0f to Color(0xF02B2E38),
    0.26f to Color(0xEC181A21),
    1.0f to Color(0xF208090C)
  )
)

private val OBSIDIAN_FILL_CONTRAST_BRUSH = Brush.verticalGradient(
  colorStops = arrayOf(
    0.0f to Color(0xF6252831),
    0.26f to Color(0xF414161C),
    1.0f to Color(0xFA050608)
  )
)

private val OBSIDIAN_RIM_BRUSH = Brush.linearGradient(
  colors = listOf(Color(0x56FFFFFF), Color(0x22FFFFFF), Color(0x10FFFFFF))
)

private val TILE_FILL_BRUSH = Brush.verticalGradient(
  colors = listOf(MistColors.IconTileFillTop, MistColors.IconTileFillBottom)
)

private val TILE_FILL_CONTRAST_BRUSH = Brush.verticalGradient(
  colors = listOf(Color(0xDE22242C), Color(0xD0111218))
)

private val RIM_HIGHLIGHT_BRUSH = Brush.linearGradient(
  colors = listOf(
    MistColors.SpecularRimTop,
    MistColors.SpecularRimMid,
    MistColors.SpecularRimBottom
  )
)

private val INNER_SHEEN_BRUSH = Brush.verticalGradient(
  colors = listOf(MistColors.InnerTopSheen, Color.Transparent)
)

private val PEARL_MENISCUS_BRUSH = Brush.verticalGradient(
  colors = listOf(Color(0x36FFFFFF), Color.Transparent)
)
