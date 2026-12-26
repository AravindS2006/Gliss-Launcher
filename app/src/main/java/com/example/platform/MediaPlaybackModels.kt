package com.example.platform

import android.os.SystemClock
import androidx.annotation.VisibleForTesting
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToLong

@Immutable
data class NowPlayingMediaState(
  val sessionKey: String,
  val packageName: String,
  val appLabel: String,
  val title: String,
  val artist: String = "",
  val album: String = "",
  val artwork: androidx.compose.ui.graphics.ImageBitmap? = null,
  val accentColorArgb: Int? = null,
  val isPlaying: Boolean = false,
  val positionMs: Long = 0L,
  val durationMs: Long = 0L,
  val lastPositionUpdateTimeMs: Long = 0L,
  val playbackSpeed: Float = 1f,
  val canSkipPrev: Boolean = true,
  val canSkipNext: Boolean = true,
  val canSeek: Boolean = false,
  val volumePercent: Int = 50,
  val pausedAtElapsedRealtimeMs: Long = 0L
) {
  /**
   * Computes the smooth current playback position at [nowElapsedRealtimeMs] without polling
   * Binder IPCs every second. Clamped strictly to `[0L, durationMs]` when duration is known.
   */
  fun computeLivePositionMs(nowElapsedRealtimeMs: Long = SystemClock.elapsedRealtime()): Long {
    val base = positionMs.coerceAtLeast(0L)
    val extrapolated = if (isPlaying && lastPositionUpdateTimeMs > 0L) {
      val elapsed = (nowElapsedRealtimeMs - lastPositionUpdateTimeMs).coerceAtLeast(0L)
      val speed = if (playbackSpeed > 0f && playbackSpeed.isFinite()) playbackSpeed else 1f
      base + (elapsed * speed).roundToLong()
    } else {
      base
    }
    return if (durationMs > 0L) extrapolated.coerceIn(0L, durationMs) else extrapolated
  }

  val sourceBadge: String
    get() = appLabel.ifBlank {
      packageName.substringAfterLast('.')
        .replaceFirstChar { it.titlecase(java.util.Locale.getDefault()) }
        .ifBlank { "MEDIA" }
    }.uppercase(java.util.Locale.getDefault())
}

const val MUSIC_PAUSE_GRACE_MS = 30_000L

/**
 * Single source of truth determining whether the Music Banner should be rendered.
 * By default ([showWhenPaused] = false), the banner stays visible while playing and for a calm
 * grace window ([pauseGraceMs]) right after pausing so users can resume or jump to the player.
 */
fun shouldShowMusicBanner(
  media: NowPlayingMediaState?,
  musicBannerEnabled: Boolean,
  showWhenPaused: Boolean,
  nowElapsedRealtimeMs: Long = SystemClock.elapsedRealtime(),
  pauseGraceMs: Long = MUSIC_PAUSE_GRACE_MS
): Boolean {
  if (!musicBannerEnabled || media == null) return false
  if (media.isPlaying || showWhenPaused) return true
  val pausedAt = media.pausedAtElapsedRealtimeMs
  return pausedAt > 0L && (nowElapsedRealtimeMs - pausedAt) in 0L until pauseGraceMs
}

fun formatMediaTime(durationMs: Long): String {
  val safeSeconds = (durationMs.coerceAtLeast(0L)) / 1000L
  val hours = safeSeconds / 3600L
  val minutes = (safeSeconds % 3600L) / 60L
  val seconds = safeSeconds % 60L
  return if (hours > 0L) {
    "$hours:${minutes.toString().padStart(2, '0')}:${seconds.toString().padStart(2, '0')}"
  } else {
    "$minutes:${seconds.toString().padStart(2, '0')}"
  }
}

/**
 * Lightweight in-memory holder for the active media session snapshot.
 * Zero disk writes, zero background threads, directly testable from Robolectric.
 */
object MediaPlaybackRegistry {
  private val _activeMedia = MutableStateFlow<NowPlayingMediaState?>(null)
  val activeMedia: StateFlow<NowPlayingMediaState?> = _activeMedia.asStateFlow()

  internal fun update(state: NowPlayingMediaState?) {
    _activeMedia.value = state
  }

  fun clear() {
    _activeMedia.value = null
  }

  @VisibleForTesting
  fun updateForTest(state: NowPlayingMediaState?) {
    _activeMedia.value = state
  }
}
