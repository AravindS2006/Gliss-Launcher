package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.VolumeMute
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.core.haptics.LocalMistHaptics
import com.example.core.haptics.MistHapticEvent
import com.example.platform.NowPlayingMediaState
import com.example.platform.formatMediaTime
import com.example.platform.shouldShowMusicBanner
import com.example.ui.theme.FunctionalSansFontFamily
import com.example.ui.theme.MistColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.math.roundToLong

/**
 * Gliss signature obsidian frosted-glass Music Banner & expandable Controller.
 *
 * Visibility & battery rules:
 * - Rendered ONLY when [shouldShowMusicBanner] returns true (by default, strictly while music plays).
 * - Equalizer bar animation runs ONLY when playing AND neither reduced motion nor Low Power mode is active.
 * - Playback progress ticker runs every 1s ONLY while expanded, playing, and duration > 0ms.
 * - Horizontal drag skips Next/Previous with elastic resistance and tactile detents.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MusicBanner(
  media: NowPlayingMediaState?,
  musicBannerEnabled: Boolean,
  showWhenPaused: Boolean,
  accentGlowEnabled: Boolean,
  reducedMotion: Boolean,
  lowPowerMode: Boolean,
  compactDrawerVariant: Boolean = false,
  initialExpanded: Boolean = false,
  onTogglePlayPause: () -> Unit,
  onSkipPrevious: () -> Unit,
  onSkipNext: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onSeekRelative: (Long) -> Unit,
  onVolumeChange: (Int) -> Unit,
  onOpenPlayer: () -> Unit,
  modifier: Modifier = Modifier
) {
  val visible = shouldShowMusicBanner(
    media = media,
    musicBannerEnabled = musicBannerEnabled,
    showWhenPaused = showWhenPaused
  )

  val enterAnim = if (reducedMotion) {
    EnterTransition.None
  } else {
    fadeIn(tween(200, easing = FastOutSlowInEasing)) +
      expandVertically(
        animationSpec = spring(dampingRatio = 0.82f, stiffness = Spring.StiffnessMediumLow)
      )
  }
  val exitAnim = if (reducedMotion) {
    ExitTransition.None
  } else {
    fadeOut(tween(150)) + shrinkVertically(animationSpec = tween(170))
  }

  AnimatedVisibility(
    visible = visible,
    enter = enterAnim,
    exit = exitAnim,
    modifier = modifier
  ) {
    val active = media ?: return@AnimatedVisibility
    Column(modifier = Modifier.fillMaxWidth()) {
      if (compactDrawerVariant) {
        Spacer(modifier = Modifier.height(8.dp))
      }
      MusicBannerCard(
        media = active,
        accentGlowEnabled = accentGlowEnabled,
        reducedMotion = reducedMotion,
        lowPowerMode = lowPowerMode,
        compactDrawerVariant = compactDrawerVariant,
        initialExpanded = initialExpanded,
        onTogglePlayPause = onTogglePlayPause,
        onSkipPrevious = onSkipPrevious,
        onSkipNext = onSkipNext,
        onSeekTo = onSeekTo,
        onSeekRelative = onSeekRelative,
        onVolumeChange = onVolumeChange,
        onOpenPlayer = onOpenPlayer
      )
      if (compactDrawerVariant) {
        Spacer(modifier = Modifier.height(2.dp))
      } else {
        Spacer(modifier = Modifier.height(16.dp))
      }
    }
  }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MusicBannerCard(
  media: NowPlayingMediaState,
  accentGlowEnabled: Boolean,
  reducedMotion: Boolean,
  lowPowerMode: Boolean,
  compactDrawerVariant: Boolean,
  initialExpanded: Boolean,
  onTogglePlayPause: () -> Unit,
  onSkipPrevious: () -> Unit,
  onSkipNext: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onSeekRelative: (Long) -> Unit,
  onVolumeChange: (Int) -> Unit,
  onOpenPlayer: () -> Unit
) {
  val haptics = LocalMistHaptics.current
  val density = LocalDensity.current
  val scope = rememberCoroutineScope()

  var isExpanded by remember(compactDrawerVariant) { mutableStateOf(initialExpanded && !compactDrawerVariant) }
  var isDraggingSeek by remember { mutableStateOf(false) }
  var dragSeekFraction by remember { mutableFloatStateOf(0f) }
  var volumeSliderValue by remember(media.volumePercent) { mutableFloatStateOf(media.volumePercent / 100f) }
  var livePositionMs by remember(
    media.sessionKey,
    media.positionMs,
    media.lastPositionUpdateTimeMs,
    media.isPlaying
  ) {
    mutableLongStateOf(media.computeLivePositionMs())
  }

  // Zero idle wakeups: progress ticker runs strictly while expanded + playing + known duration.
  LaunchedEffect(isExpanded, media.isPlaying, media.durationMs, media.sessionKey, media.positionMs, media.lastPositionUpdateTimeMs) {
    livePositionMs = media.computeLivePositionMs()
    if (!isExpanded || !media.isPlaying || media.durationMs <= 0L) return@LaunchedEffect
    while (true) {
      delay(1_000L)
      if (!isDraggingSeek) {
        livePositionMs = media.computeLivePositionMs()
      }
    }
  }

  val targetAccent = if (accentGlowEnabled && !lowPowerMode && media.accentColorArgb != null) {
    Color(media.accentColorArgb)
  } else {
    MistColors.OffWhite
  }
  val animatedAccent by animateColorAsState(
    targetValue = targetAccent,
    animationSpec = if (reducedMotion) snap() else tween(360, easing = FastOutSlowInEasing),
    label = "music_accent"
  )

  val swipeOffsetPx = remember { Animatable(0f) }
  val swipeThresholdPx = with(density) { 52.dp.toPx() }
  val maxDragPx = with(density) { 78.dp.toPx() }
  val currentOnSkipNext by rememberUpdatedState(onSkipNext)
  val currentOnSkipPrev by rememberUpdatedState(onSkipPrevious)
  val currentCanNext by rememberUpdatedState(media.canSkipNext)
  val currentCanPrev by rememberUpdatedState(media.canSkipPrev)

  val cornerRadius = if (compactDrawerVariant) 18.dp else 22.dp
  val cardShape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
  val showAmbientGlow = accentGlowEnabled && !lowPowerMode && media.accentColorArgb != null
  val progressFraction = if (media.durationMs > 0L) {
    (livePositionMs.toFloat() / media.durationMs.toFloat()).coerceIn(0f, 1f)
  } else {
    0f
  }

  val borderBrush = remember(showAmbientGlow, animatedAccent) {
    Brush.linearGradient(
      colors = listOf(
        if (showAmbientGlow) animatedAccent.copy(alpha = 0.44f) else MistColors.MediaCardBorder,
        Color(0x1CFFFFFF),
        Color(0x36FFFFFF)
      )
    )
  }

  val backgroundModifier = if (lowPowerMode) {
    Modifier
      .clip(cardShape)
      .background(Color(0xDE14161B))
      .border(0.75.dp, Color(0x36FFFFFF), cardShape)
  } else {
    Modifier
      .clip(cardShape)
      .drawWithCache {
        val bodyBrush = Brush.verticalGradient(
          colors = listOf(
            Color(0xD8222630),
            Color(0xEA0F1116)
          )
        )
        val glowBrush = if (showAmbientGlow) {
          Brush.radialGradient(
            colors = listOf(
              animatedAccent.copy(alpha = 0.28f),
              animatedAccent.copy(alpha = 0.08f),
              Color.Transparent
            ),
            center = Offset(size.width * 0.18f, size.height * 0.35f),
            radius = (size.width * 0.72f).coerceAtLeast(120f)
          )
        } else {
          null
        }
        val topSheenBrush = Brush.verticalGradient(
          colors = listOf(Color(0x20FFFFFF), Color.Transparent),
          startY = 0f,
          endY = (size.height * 0.28f).coerceAtLeast(12f)
        )
        onDrawBehind {
          drawRect(brush = bodyBrush)
          if (glowBrush != null) {
            drawRect(brush = glowBrush)
          }
          drawRect(
            brush = topSheenBrush,
            topLeft = Offset.Zero,
            size = Size(size.width, size.height * 0.28f)
          )
        }
      }
      .border(
        width = 0.85.dp,
        brush = borderBrush,
        shape = cardShape
      )
  }

  val rootTestTag = if (compactDrawerVariant) "music_banner_drawer_pill" else "music_banner"
  val toggleExpandAction = {
    haptics.trigger(MistHapticEvent.TAP_LIGHT)
    isExpanded = !isExpanded
  }

  Box(
    modifier = Modifier
      .fillMaxWidth()
      .graphicsLayer {
        translationX = swipeOffsetPx.value
      }
      .pointerInput(swipeThresholdPx, maxDragPx) {
        detectHorizontalDragGestures(
          onHorizontalDrag = { change, dragAmount ->
            val target = (swipeOffsetPx.value + dragAmount * 0.65f).coerceIn(-maxDragPx, maxDragPx)
            scope.launch { swipeOffsetPx.snapTo(target) }
            if (kotlin.math.abs(dragAmount) > 2f) change.consume()
          },
          onDragEnd = {
            val finalOffset = swipeOffsetPx.value
            if (finalOffset <= -swipeThresholdPx && currentCanNext) {
              haptics.trigger(MistHapticEvent.CONFIRM)
              currentOnSkipNext()
            } else if (finalOffset >= swipeThresholdPx && currentCanPrev) {
              haptics.trigger(MistHapticEvent.CONFIRM)
              currentOnSkipPrev()
            }
            scope.launch {
              if (reducedMotion) {
                swipeOffsetPx.snapTo(0f)
              } else {
                swipeOffsetPx.animateTo(
                  0f,
                  animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium)
                )
              }
            }
          },
          onDragCancel = {
            scope.launch { swipeOffsetPx.snapTo(0f) }
          }
        )
      }
      .then(backgroundModifier)
      .testTag(rootTestTag)
  ) {
    Column(modifier = Modifier.fillMaxWidth()) {
      // Compact Playing Row
      Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
          .fillMaxWidth()
          .clickable(
            interactionSource = remember { MutableInteractionSource() },
            indication = ripple(bounded = true, color = MistColors.PureWhite.copy(alpha = 0.16f)),
            role = Role.Button,
            onClick = {
              if (compactDrawerVariant) {
                isExpanded = !isExpanded
                haptics.trigger(MistHapticEvent.TAP_LIGHT)
              } else {
                toggleExpandAction()
              }
            }
          )
          .padding(
            start = if (compactDrawerVariant) 10.dp else 12.dp,
            end = if (compactDrawerVariant) 6.dp else 8.dp,
            top = if (compactDrawerVariant) 8.dp else 10.dp,
            bottom = if (compactDrawerVariant) 8.dp else 10.dp
          )
          .testTag("music_banner_body")
      ) {
        // Album art tile with smooth crossfade on track changes
        AlbumArtTile(
          media = media,
          size = if (compactDrawerVariant) 36.dp else 46.dp,
          accentColor = animatedAccent,
          reducedMotion = reducedMotion,
          lowPowerMode = lowPowerMode
        )

        Spacer(modifier = Modifier.width(if (compactDrawerVariant) 10.dp else 12.dp))

        // Track title, artist, source badge & live mini equalizer
        Column(modifier = Modifier.weight(1f)) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
          ) {
            MiniEqualizerBars(
              isPlaying = media.isPlaying,
              animate = media.isPlaying && !reducedMotion && !lowPowerMode,
              barColor = if (showAmbientGlow) animatedAccent else MistColors.OffWhite
            )
            Text(
              text = media.sourceBadge,
              fontFamily = FunctionalSansFontFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = 9.5.sp,
              letterSpacing = 0.9.sp,
              maxLines = 1,
              softWrap = false,
              overflow = TextOverflow.Ellipsis,
              color = if (showAmbientGlow) {
                animatedAccent.copy(alpha = 0.92f)
              } else {
                MistColors.MistGrey.copy(alpha = 0.85f)
              }
            )
          }

          Spacer(modifier = Modifier.height(1.dp))

          val titleMarquee = if (media.isPlaying && !lowPowerMode && !reducedMotion) {
            Modifier.basicMarquee(iterations = Int.MAX_VALUE)
          } else {
            Modifier
          }
          Text(
            text = media.title,
            fontFamily = FunctionalSansFontFamily,
            fontWeight = FontWeight.SemiBold,
            fontSize = if (compactDrawerVariant) 13.sp else 14.sp,
            color = MistColors.PureWhite,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis,
            modifier = titleMarquee.testTag("music_banner_title")
          )

          val subtitle = buildString {
            if (media.artist.isNotBlank()) append(media.artist)
            if (media.album.isNotBlank() && !compactDrawerVariant && !isExpanded && media.artist.isBlank()) {
              append(media.album)
            }
          }
          if (subtitle.isNotBlank()) {
            Text(
              text = subtitle,
              fontFamily = FunctionalSansFontFamily,
              fontSize = if (compactDrawerVariant) 11.sp else 11.5.sp,
              color = MistColors.MistGrey.copy(alpha = 0.82f),
              maxLines = 1,
              softWrap = false,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.testTag("music_banner_artist")
            )
          }
        }

        // Transport controls (strict 48.dp touch targets on every icon button)
        if (!compactDrawerVariant) {
          IconButton(
            onClick = {
              haptics.trigger(MistHapticEvent.TAP_LIGHT)
              onSkipPrevious()
            },
            enabled = media.canSkipPrev,
            modifier = Modifier
              .size(48.dp)
              .testTag("music_banner_prev")
          ) {
            Icon(
              imageVector = Icons.Rounded.SkipPrevious,
              contentDescription = stringResource(R.string.music_cd_previous),
              tint = if (media.canSkipPrev) MistColors.OffWhite else MistColors.FrostedGrey.copy(alpha = 0.45f),
              modifier = Modifier.size(22.dp)
            )
          }
        }

        // Luminous circular Play / Pause hero button
        Box(
          contentAlignment = Alignment.Center,
          modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = ripple(bounded = false, radius = 22.dp, color = MistColors.PureWhite),
              role = Role.Button,
              onClick = {
                haptics.trigger(MistHapticEvent.CONFIRM)
                onTogglePlayPause()
              }
            )
            .testTag("music_banner_play_pause")
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
              .size(if (compactDrawerVariant) 34.dp else 38.dp)
              .clip(CircleShape)
              .background(
                if (media.isPlaying) MistColors.PureWhite else Color(0x36FFFFFF)
              )
              .border(
                width = 0.75.dp,
                color = if (media.isPlaying) MistColors.PureWhite else Color(0x55FFFFFF),
                shape = CircleShape
              )
          ) {
            Icon(
              imageVector = if (media.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
              contentDescription = stringResource(
                if (media.isPlaying) R.string.music_cd_pause else R.string.music_cd_play
              ),
              tint = if (media.isPlaying) MistColors.NearBlack else MistColors.PureWhite,
              modifier = Modifier.size(if (compactDrawerVariant) 19.dp else 21.dp)
            )
          }
        }

        IconButton(
          onClick = {
            haptics.trigger(MistHapticEvent.TAP_LIGHT)
            onSkipNext()
          },
          enabled = media.canSkipNext,
          modifier = Modifier
            .size(48.dp)
            .testTag("music_banner_next")
        ) {
          Icon(
            imageVector = Icons.Rounded.SkipNext,
            contentDescription = stringResource(R.string.music_cd_next),
            tint = if (media.canSkipNext) MistColors.OffWhite else MistColors.FrostedGrey.copy(alpha = 0.45f),
            modifier = Modifier.size(22.dp)
          )
        }
      }

      // Expanded Rich Controller Deck
      AnimatedVisibility(
        visible = isExpanded,
        enter = if (reducedMotion) EnterTransition.None else {
          expandVertically(spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMedium)) + fadeIn(tween(150))
        },
        exit = if (reducedMotion) ExitTransition.None else {
          shrinkVertically(tween(160)) + fadeOut(tween(120))
        }
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(start = 14.dp, end = 14.dp, bottom = 10.dp)
            .testTag("music_banner_expanded_controls")
        ) {
          HorizontalDivider(color = MistColors.HairlineDivider)
          Spacer(modifier = Modifier.height(8.dp))

          // Progress scrubber & tabular timestamps
          if (media.durationMs > 0L) {
            val shownFraction = if (isDraggingSeek) dragSeekFraction else progressFraction
            val shownTimeMs = if (isDraggingSeek) {
              (dragSeekFraction * media.durationMs).roundToLong()
            } else {
              livePositionMs
            }

            Slider(
              value = shownFraction,
              enabled = media.canSeek,
              onValueChange = { next ->
                isDraggingSeek = true
                dragSeekFraction = next.coerceIn(0f, 1f)
              },
              onValueChangeFinished = {
                if (media.canSeek) {
                  val targetMs = (dragSeekFraction * media.durationMs).roundToLong()
                  livePositionMs = targetMs
                  onSeekTo(targetMs)
                }
                isDraggingSeek = false
              },
              colors = SliderDefaults.colors(
                thumbColor = MistColors.PureWhite,
                activeTrackColor = if (showAmbientGlow) animatedAccent else MistColors.PureWhite,
                inactiveTrackColor = Color(0x36FFFFFF),
                disabledThumbColor = MistColors.MistGrey,
                disabledActiveTrackColor = MistColors.OffWhite.copy(alpha = 0.72f),
                disabledInactiveTrackColor = Color(0x24FFFFFF)
              ),
              modifier = Modifier
                .fillMaxWidth()
                .height(32.dp)
                .testTag("music_banner_seekbar")
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically
            ) {
              Text(
                text = formatMediaTime(shownTimeMs),
                fontFamily = FunctionalSansFontFamily,
                fontSize = 11.sp,
                color = MistColors.MistGrey,
                modifier = Modifier.testTag("music_banner_elapsed_time")
              )
              if (media.canSeek) {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                  IconButton(
                    onClick = {
                      haptics.trigger(MistHapticEvent.TAP_LIGHT)
                      onSeekRelative(-10_000L)
                    },
                    modifier = Modifier
                      .size(48.dp)
                      .testTag("music_banner_rewind_10")
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Replay10,
                      contentDescription = stringResource(R.string.music_cd_rewind_10),
                      tint = MistColors.OffWhite,
                      modifier = Modifier.size(19.dp)
                    )
                  }
                  IconButton(
                    onClick = {
                      haptics.trigger(MistHapticEvent.TAP_LIGHT)
                      onSeekRelative(10_000L)
                    },
                    modifier = Modifier
                      .size(48.dp)
                      .testTag("music_banner_forward_10")
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Forward10,
                      contentDescription = stringResource(R.string.music_cd_forward_10),
                      tint = MistColors.OffWhite,
                      modifier = Modifier.size(19.dp)
                    )
                  }
                }
              }
              Text(
                text = formatMediaTime(media.durationMs),
                fontFamily = FunctionalSansFontFamily,
                fontSize = 11.sp,
                color = MistColors.FrostedGrey,
                modifier = Modifier.testTag("music_banner_total_time")
              )
            }
          }

          // Media volume quick slider with tap-to-mute toggle
          var preMuteVolume by remember { mutableFloatStateOf(0.5f) }
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
              .fillMaxWidth()
              .padding(top = 2.dp)
          ) {
            val isMuted = volumeSliderValue <= 0.01f
            IconButton(
              onClick = {
                haptics.trigger(MistHapticEvent.TAP_LIGHT)
                if (isMuted) {
                  val restored = preMuteVolume.coerceIn(0.15f, 1f)
                  volumeSliderValue = restored
                  onVolumeChange((restored * 100f).roundToInt())
                } else {
                  preMuteVolume = volumeSliderValue
                  volumeSliderValue = 0f
                  onVolumeChange(0)
                }
              },
              modifier = Modifier
                .size(48.dp)
                .testTag("music_banner_mute_toggle")
            ) {
              Icon(
                imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeMute else Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = stringResource(R.string.music_cd_volume),
                tint = if (isMuted) MistColors.FrostedGrey else MistColors.MistGrey,
                modifier = Modifier.size(19.dp)
              )
            }
            Slider(
              value = volumeSliderValue,
              onValueChange = { next ->
                volumeSliderValue = next.coerceIn(0f, 1f)
              },
              onValueChangeFinished = {
                onVolumeChange((volumeSliderValue * 100f).roundToInt())
              },
              colors = SliderDefaults.colors(
                thumbColor = MistColors.OffWhite,
                activeTrackColor = MistColors.OffWhite.copy(alpha = 0.88f),
                inactiveTrackColor = Color(0x28FFFFFF)
              ),
              modifier = Modifier
                .weight(1f)
                .height(30.dp)
                .testTag("music_banner_volume_slider")
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
              text = "${(volumeSliderValue * 100f).roundToInt()}%",
              fontFamily = FunctionalSansFontFamily,
              fontSize = 11.sp,
              color = MistColors.FrostedGrey,
              modifier = Modifier.width(34.dp)
            )
          }

          Spacer(modifier = Modifier.height(6.dp))

          // Footer: Open Player action + Collapse toggle
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              modifier = Modifier
                .heightIn(min = 48.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0x20FFFFFF))
                .border(0.7.dp, Color(0x36FFFFFF), RoundedCornerShape(14.dp))
                .clickable(
                  interactionSource = remember { MutableInteractionSource() },
                  indication = ripple(bounded = true, color = MistColors.PureWhite),
                  role = Role.Button,
                  onClick = {
                    haptics.trigger(MistHapticEvent.CONFIRM)
                    onOpenPlayer()
                  }
                )
                .padding(horizontal = 14.dp, vertical = 8.dp)
                .testTag("music_banner_open_app")
            ) {
              Icon(
                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                contentDescription = null,
                tint = MistColors.PureWhite,
                modifier = Modifier.size(15.dp)
              )
              Spacer(modifier = Modifier.width(6.dp))
              Text(
                text = stringResource(R.string.music_open_player),
                fontFamily = FunctionalSansFontFamily,
                fontWeight = FontWeight.Medium,
                fontSize = 12.sp,
                color = MistColors.PureWhite
              )
            }

            if (compactDrawerVariant) {
              IconButton(
                onClick = {
                  haptics.trigger(MistHapticEvent.TAP_LIGHT)
                  onSkipPrevious()
                },
                enabled = media.canSkipPrev,
                modifier = Modifier
                  .size(48.dp)
                  .testTag("music_banner_drawer_prev")
              ) {
                Icon(
                  imageVector = Icons.Rounded.SkipPrevious,
                  contentDescription = stringResource(R.string.music_cd_previous),
                  tint = MistColors.OffWhite,
                  modifier = Modifier.size(20.dp)
                )
              }
            } else {
              Text(
                text = stringResource(R.string.music_swipe_hint),
                fontFamily = FunctionalSansFontFamily,
                fontSize = 10.5.sp,
                color = MistColors.FrostedGrey.copy(alpha = 0.72f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                  .weight(1f)
                  .padding(horizontal = 10.dp)
              )
            }

            IconButton(
              onClick = toggleExpandAction,
              modifier = Modifier
                .size(48.dp)
                .testTag("music_banner_expand_toggle")
            ) {
              Icon(
                imageVector = if (isExpanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                contentDescription = stringResource(
                  if (isExpanded) R.string.music_cd_collapse else R.string.music_cd_expand
                ),
                tint = MistColors.MistGrey,
                modifier = Modifier.size(22.dp)
              )
            }
          }
        }
      }

      // Razor-thin bottom progress ribbon when collapsed & duration is known
      if (!isExpanded && media.durationMs > 0L) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(2.dp)
            .background(Color(0x16FFFFFF))
        ) {
          Box(
            modifier = Modifier
              .fillMaxWidth(progressFraction.coerceIn(0f, 1f))
              .height(2.dp)
              .background(
                if (showAmbientGlow) animatedAccent.copy(alpha = 0.90f)
                else MistColors.OffWhite.copy(alpha = 0.78f)
              )
          )
        }
      }
    }
  }
}

@Composable
private fun AlbumArtTile(
  media: NowPlayingMediaState,
  size: Dp,
  accentColor: Color,
  reducedMotion: Boolean,
  lowPowerMode: Boolean
) {
  val artShape = remember { RoundedCornerShape(12.dp) }
  Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier
      .size(size)
      .clip(artShape)
      .background(
        if (lowPowerMode) {
          Brush.linearGradient(listOf(Color(0xFF22242B), Color(0xFF141519)))
        } else {
          Brush.linearGradient(
            listOf(
              accentColor.copy(alpha = 0.28f),
              Color(0xFF191B22)
            )
          )
        }
      )
      .border(0.7.dp, Color(0x36FFFFFF), artShape)
  ) {
    AnimatedContent(
      targetState = media.artwork,
      transitionSpec = {
        if (reducedMotion) {
          EnterTransition.None togetherWith ExitTransition.None
        } else {
          fadeIn(tween(220)) togetherWith fadeOut(tween(140))
        }
      },
      label = "album_art_crossfade"
    ) { bitmap ->
      if (bitmap != null) {
        Image(
          bitmap = bitmap,
          contentDescription = stringResource(R.string.music_cd_artwork),
          contentScale = ContentScale.Crop,
          modifier = Modifier.fillMaxSize()
        )
      } else {
        Icon(
          imageVector = Icons.Rounded.MusicNote,
          contentDescription = stringResource(R.string.music_cd_artwork),
          tint = MistColors.OffWhite.copy(alpha = 0.88f),
          modifier = Modifier.size(size * 0.48f)
        )
      }
    }
  }
}

@Composable
private fun MiniEqualizerBars(
  isPlaying: Boolean,
  animate: Boolean,
  barColor: Color
) {
  val heights = if (animate) {
    val transition = rememberInfiniteTransition(label = "eq_bars")
    val b1 by transition.animateFloat(
      initialValue = 0.28f,
      targetValue = 0.96f,
      animationSpec = infiniteRepeatable(tween(440, easing = FastOutSlowInEasing), RepeatMode.Reverse),
      label = "eq_b1"
    )
    val b2 by transition.animateFloat(
      initialValue = 0.92f,
      targetValue = 0.34f,
      animationSpec = infiniteRepeatable(tween(580, easing = FastOutSlowInEasing), RepeatMode.Reverse),
      label = "eq_b2"
    )
    val b3 by transition.animateFloat(
      initialValue = 0.42f,
      targetValue = 0.88f,
      animationSpec = infiniteRepeatable(tween(510, easing = FastOutSlowInEasing), RepeatMode.Reverse),
      label = "eq_b3"
    )
    Triple(b1, b2, b3)
  } else if (isPlaying) {
    Triple(0.55f, 0.92f, 0.68f)
  } else {
    Triple(0.28f, 0.42f, 0.30f)
  }

  Row(
    verticalAlignment = Alignment.Bottom,
    horizontalArrangement = Arrangement.spacedBy(2.dp),
    modifier = Modifier
      .height(10.dp)
      .testTag("music_banner_equalizer")
  ) {
    EqualizerBar(fraction = heights.first, color = barColor)
    EqualizerBar(fraction = heights.second, color = barColor)
    EqualizerBar(fraction = heights.third, color = barColor)
  }
}

@Composable
private fun EqualizerBar(fraction: Float, color: Color) {
  Box(
    modifier = Modifier
      .width(2.2.dp)
      .height((10f * fraction.coerceIn(0.2f, 1f)).dp)
      .clip(CircleShape)
      .background(color)
  )
}
