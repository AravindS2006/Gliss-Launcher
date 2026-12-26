package com.example.platform

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Foreground-only MediaSession bridge for Gliss Launcher.
 *
 * Battery & call-safety design:
 * - Registers [MediaSessionManager.OnActiveSessionsChangedListener] and [MediaController.Callback]
 *   ONLY while [setActive]`(true)` (Gliss is visible, Music Banner enabled, and Notification Access granted).
 * - Immediately unregisters all listeners and cancels any artwork work on [setActive]`(false)`
 *   (app pause/stop, incoming calls, or screen off).
 * - Downscales album art to <=128px off the UI thread and caches both the scaled [ImageBitmap]
 *   and muted accent color per track key so repeated playback-state updates do zero bitmap work.
 */
class GlissMediaSessionController(
  context: Context
) {
  private val appContext = context.applicationContext ?: context
  private val mainHandler = Handler(Looper.getMainLooper())
  private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
  private val sessionManager =
    appContext.getSystemService(Context.MEDIA_SESSION_SERVICE) as? MediaSessionManager
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

  private val appLabelCache = ConcurrentHashMap<String, String>()
  private var cachedArtworkKey: String? = null
  private var cachedArtwork: ImageBitmap? = null
  private var cachedAccentArgb: Int? = null
  private var artworkJob: Job? = null

  private var isActive = false
  private var activeSessionsListenerRegistered = false
  private var activeController: MediaController? = null
  private var lastActivePackageName: String? = null
  private val lastPlayingByKey = ConcurrentHashMap<String, Boolean>()
  private val pausedAtByKey = ConcurrentHashMap<String, Long>()

  private val activeSessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
    if (!isActive) return@OnActiveSessionsChangedListener
    selectBestController(controllers.orEmpty())
  }

  private val controllerCallback = object : MediaController.Callback() {
    override fun onPlaybackStateChanged(state: PlaybackState?) {
      if (!isActive) return
      publishCurrentControllerState()
    }

    override fun onMetadataChanged(metadata: MediaMetadata?) {
      if (!isActive) return
      publishCurrentControllerState()
    }

    override fun onSessionDestroyed() {
      if (!isActive) return
      detachController()
      refreshActiveSessions()
    }
  }

  fun setActive(active: Boolean) {
    if (isActive == active) {
      if (active) refreshActiveSessions()
      return
    }
    isActive = active
    if (active) {
      registerSessionsListener()
      refreshActiveSessions()
    } else {
      artworkJob?.cancel()
      artworkJob = null
      detachController()
      unregisterSessionsListener()
    }
  }

  fun refreshNow() {
    if (!isActive) return
    refreshActiveSessions()
  }

  fun clearArtworkCache() {
    artworkJob?.cancel()
    artworkJob = null
    cachedArtworkKey = null
    cachedArtwork = null
    cachedAccentArgb = null
  }

  fun clearAppLabelCache() {
    appLabelCache.clear()
  }

  fun release() {
    setActive(false)
    clearArtworkCache()
    appLabelCache.clear()
    lastPlayingByKey.clear()
    pausedAtByKey.clear()
    scope.cancel()
  }

  private fun registerSessionsListener() {
    if (activeSessionsListenerRegistered) return
    val manager = sessionManager ?: return
    val component = GlissMediaListenerService.componentName(appContext)
    val ok = runCatching {
      manager.addOnActiveSessionsChangedListener(activeSessionsListener, component, mainHandler)
    }.isSuccess
    activeSessionsListenerRegistered = ok
  }

  private fun unregisterSessionsListener() {
    if (!activeSessionsListenerRegistered) return
    activeSessionsListenerRegistered = false
    runCatching {
      sessionManager?.removeOnActiveSessionsChangedListener(activeSessionsListener)
    }
  }

  private fun refreshActiveSessions() {
    val manager = sessionManager ?: run {
      detachController()
      MediaPlaybackRegistry.clear()
      return
    }
    val component = GlissMediaListenerService.componentName(appContext)
    val controllers = runCatching { manager.getActiveSessions(component) }.getOrNull().orEmpty()
    selectBestController(controllers)
  }

  private fun selectBestController(controllers: List<MediaController>) {
    if (controllers.isEmpty()) {
      detachController()
      MediaPlaybackRegistry.clear()
      return
    }

    val chosen = controllers.firstOrNull { isActivelyPlayingState(it.playbackState?.state) }
      ?: controllers.firstOrNull { it.packageName == lastActivePackageName }
      ?: controllers.firstOrNull { hasUsefulMetadata(it.metadata) }
      ?: controllers.first()

    if (activeController?.sessionToken != chosen.sessionToken) {
      detachController()
      activeController = chosen
      runCatching { chosen.registerCallback(controllerCallback, mainHandler) }
    }
    lastActivePackageName = chosen.packageName
    publishCurrentControllerState()
  }

  private fun detachController() {
    activeController?.let { controller ->
      runCatching { controller.unregisterCallback(controllerCallback) }
    }
    activeController = null
  }

  private fun publishCurrentControllerState() {
    val controller = activeController ?: run {
      MediaPlaybackRegistry.clear()
      return
    }
    val metadata = controller.metadata
    val playback = controller.playbackState
    val pkg = controller.packageName.orEmpty()
    val appLabel = resolveAppLabel(pkg)

    val title = metadata?.getString(MediaMetadata.METADATA_KEY_TITLE)
      ?.takeIf { it.isNotBlank() }
      ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE)
        ?.takeIf { it.isNotBlank() }
      ?: appLabel.ifBlank { "Now Playing" }

    val artist = metadata?.getString(MediaMetadata.METADATA_KEY_ARTIST)
      ?.takeIf { it.isNotBlank() }
      ?: metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
        ?.takeIf { it.isNotBlank() }
      ?: metadata?.getString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE)
        ?.takeIf { it.isNotBlank() }
      ?: ""

    val album = metadata?.getString(MediaMetadata.METADATA_KEY_ALBUM)
      ?.takeIf { it.isNotBlank() }
      ?: ""

    val stateInt = playback?.state ?: PlaybackState.STATE_NONE
    val isPlaying = isActivelyPlayingState(stateInt)
    val actions = playback?.actions ?: 0L
    val durationMs = (metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L).coerceAtLeast(0L)
    val positionMs = (playback?.position ?: 0L).coerceAtLeast(0L)
    val lastUpdate = playback?.lastPositionUpdateTime?.takeIf { it > 0L }
      ?: SystemClock.elapsedRealtime()
    val playbackSpeed = playback?.playbackSpeed ?: 1f

    val canSkipPrev = actions == 0L || (actions and PlaybackState.ACTION_SKIP_TO_PREVIOUS) != 0L
    val canSkipNext = actions == 0L || (actions and PlaybackState.ACTION_SKIP_TO_NEXT) != 0L
    val canSeek = durationMs > 0L && (actions and PlaybackState.ACTION_SEEK_TO) != 0L

    val volumePercent = readMusicVolumePercent()
    val trackKey = "$pkg|$title|$artist|$album"
    val nowElapsed = SystemClock.elapsedRealtime()
    val wasPlaying = lastPlayingByKey[trackKey] == true
    val pausedAtMs = when {
      isPlaying -> {
        pausedAtByKey.remove(trackKey)
        0L
      }
      wasPlaying -> {
        val stamp = nowElapsed
        pausedAtByKey[trackKey] = stamp
        stamp
      }
      else -> pausedAtByKey[trackKey] ?: 0L
    }
    lastPlayingByKey[trackKey] = isPlaying

    val artworkMatch = cachedArtworkKey == trackKey
    val currentArt = if (artworkMatch) cachedArtwork else null
    val currentAccent = if (artworkMatch) cachedAccentArgb else null

    val snapshot = NowPlayingMediaState(
      sessionKey = trackKey,
      packageName = pkg,
      appLabel = appLabel,
      title = title,
      artist = artist,
      album = album,
      artwork = currentArt,
      accentColorArgb = currentAccent,
      isPlaying = isPlaying,
      positionMs = positionMs,
      durationMs = durationMs,
      lastPositionUpdateTimeMs = lastUpdate,
      playbackSpeed = playbackSpeed,
      canSkipPrev = canSkipPrev,
      canSkipNext = canSkipNext,
      canSeek = canSeek,
      volumePercent = volumePercent,
      pausedAtElapsedRealtimeMs = pausedAtMs
    )
    MediaPlaybackRegistry.update(snapshot)

    if (!artworkMatch) {
      val rawBitmap = extractRawArtworkBitmap(metadata)
      if (rawBitmap == null) {
        artworkJob?.cancel()
        cachedArtworkKey = trackKey
        cachedArtwork = null
        cachedAccentArgb = null
      } else {
        artworkJob?.cancel()
        artworkJob = scope.launch {
          val processed = withContext(Dispatchers.Default) {
            processArtworkBitmap(rawBitmap)
          }
          if (!isActive || MediaPlaybackRegistry.activeMedia.value?.sessionKey != trackKey) {
            return@launch
          }
          cachedArtworkKey = trackKey
          cachedArtwork = processed.first
          cachedAccentArgb = processed.second
          MediaPlaybackRegistry.activeMedia.value?.let { current ->
            if (current.sessionKey == trackKey) {
              MediaPlaybackRegistry.update(
                current.copy(artwork = processed.first, accentColorArgb = processed.second)
              )
            }
          }
        }
      }
    }
  }

  private fun extractRawArtworkBitmap(metadata: MediaMetadata?): Bitmap? {
    if (metadata == null) return null
    return runCatching {
      metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART)
        ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_ART)
        ?: metadata.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
    }.getOrNull()?.takeUnless { it.isRecycled || it.width <= 0 || it.height <= 0 }
  }

  private fun processArtworkBitmap(source: Bitmap): Pair<ImageBitmap?, Int?> {
    return runCatching {
      val maxDim = MAX_ARTWORK_PX
      val largest = max(source.width, source.height)
      val scaled = if (largest > maxDim) {
        val ratio = maxDim.toFloat() / largest.toFloat()
        val targetW = (source.width * ratio).roundToInt().coerceAtLeast(1)
        val targetH = (source.height * ratio).roundToInt().coerceAtLeast(1)
        Bitmap.createScaledBitmap(source, targetW, targetH, true)
      } else {
        source.copy(Bitmap.Config.ARGB_8888, false)
      }
      val accent = extractMutedAccentColor(scaled)
      scaled.asImageBitmap() to accent
    }.getOrDefault(null to null)
  }

  private fun extractMutedAccentColor(bitmap: Bitmap): Int? {
    val sample = runCatching { Bitmap.createScaledBitmap(bitmap, 20, 20, true) }.getOrNull()
      ?: return null
    return try {
      val w = sample.width
      val h = sample.height
      val pixels = IntArray(w * h)
      sample.getPixels(pixels, 0, w, 0, 0, w, h)
      val hsv = FloatArray(3)
      var rSum = 0f
      var gSum = 0f
      var bSum = 0f
      var weightSum = 0f

      for (px in pixels) {
        val alpha = Color.alpha(px)
        if (alpha < 180) continue
        Color.colorToHSV(px, hsv)
        val sat = hsv[1]
        val valB = hsv[2]
        if (valB < 0.14f || valB > 0.96f || sat < 0.18f) continue
        val weight = sat * (0.4f + valB * 0.6f)
        rSum += Color.red(px) * weight
        gSum += Color.green(px) * weight
        bSum += Color.blue(px) * weight
        weightSum += weight
      }
      if (weightSum <= 0.1f) return null
      val avgColor = Color.rgb(
        (rSum / weightSum).roundToInt().coerceIn(0, 255),
        (gSum / weightSum).roundToInt().coerceIn(0, 255),
        (bSum / weightSum).roundToInt().coerceIn(0, 255)
      )
      // Lift brightness gently & tame saturation so obsidian glass glows remain tasteful and atmospheric
      Color.colorToHSV(avgColor, hsv)
      hsv[1] = hsv[1].coerceIn(0.28f, 0.72f)
      hsv[2] = hsv[2].coerceIn(0.55f, 0.88f)
      Color.HSVToColor(hsv)
    } finally {
      if (sample !== bitmap && !sample.isRecycled) {
        sample.recycle()
      }
    }
  }

  private fun resolveAppLabel(packageName: String): String {
    if (packageName.isBlank()) return "Media"
    appLabelCache[packageName]?.let { return it }
    val resolved = runCatching {
      val pm = appContext.packageManager
      val appInfo = pm.getApplicationInfo(packageName, 0)
      pm.getApplicationLabel(appInfo).toString()
    }.getOrNull()?.takeIf { it.isNotBlank() }
      ?: packageName.substringAfterLast('.').replaceFirstChar { it.uppercaseChar() }
    appLabelCache[packageName] = resolved
    return resolved
  }

  private fun hasUsefulMetadata(metadata: MediaMetadata?): Boolean {
    if (metadata == null) return false
    return !metadata.getString(MediaMetadata.METADATA_KEY_TITLE).isNullOrBlank() ||
      !metadata.getString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE).isNullOrBlank()
  }

  private fun isActivelyPlayingState(state: Int?): Boolean =
    state == PlaybackState.STATE_PLAYING || state == PlaybackState.STATE_BUFFERING

  fun togglePlayPause() {
    val controller = activeController ?: return
    val controls = controller.transportControls
    val currentlyPlaying = isActivelyPlayingState(controller.playbackState?.state)
    runCatching {
      if (currentlyPlaying) {
        val nowElapsed = SystemClock.elapsedRealtime()
        MediaPlaybackRegistry.activeMedia.value?.let { current ->
          pausedAtByKey[current.sessionKey] = nowElapsed
          lastPlayingByKey[current.sessionKey] = true
          MediaPlaybackRegistry.update(
            current.copy(pausedAtElapsedRealtimeMs = nowElapsed)
          )
        }
        controls.pause()
      } else {
        MediaPlaybackRegistry.activeMedia.value?.let { current ->
          pausedAtByKey.remove(current.sessionKey)
        }
        controls.play()
      }
    }
  }

  fun skipNext() {
    val controller = activeController ?: return
    runCatching { controller.transportControls.skipToNext() }
  }

  fun skipPrevious() {
    val controller = activeController ?: return
    runCatching { controller.transportControls.skipToPrevious() }
  }

  fun seekTo(positionMs: Long) {
    val controller = activeController ?: return
    val target = positionMs.coerceAtLeast(0L)
    runCatching { controller.transportControls.seekTo(target) }
    MediaPlaybackRegistry.activeMedia.value?.let { current ->
      val clamped = if (current.durationMs > 0L) target.coerceIn(0L, current.durationMs) else target
      MediaPlaybackRegistry.update(
        current.copy(
          positionMs = clamped,
          lastPositionUpdateTimeMs = SystemClock.elapsedRealtime()
        )
      )
    }
  }

  fun seekRelative(deltaMs: Long) {
    val current = MediaPlaybackRegistry.activeMedia.value ?: return
    val nowPos = current.computeLivePositionMs()
    val next = if (current.durationMs > 0L) {
      (nowPos + deltaMs).coerceIn(0L, current.durationMs)
    } else {
      (nowPos + deltaMs).coerceAtLeast(0L)
    }
    seekTo(next)
  }

  fun readMusicVolumePercent(): Int {
    val am = audioManager ?: return 50
    val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    if (maxVol <= 0) return 50
    val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
    return ((cur.toFloat() / maxVol.toFloat()) * 100f).roundToInt().coerceIn(0, 100)
  }

  fun setVolumePercent(percent: Int) {
    val am = audioManager ?: return
    val maxVol = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
    if (maxVol <= 0) return
    val clamped = percent.coerceIn(0, 100)
    val target = ((clamped / 100f) * maxVol).roundToInt().coerceIn(0, maxVol)
    runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0) }
    MediaPlaybackRegistry.activeMedia.value?.let { current ->
      MediaPlaybackRegistry.update(current.copy(volumePercent = clamped))
    }
  }

  fun openActivePlayer(context: Context = appContext): Boolean {
    val pkg = activeController?.packageName?.takeIf { it.isNotBlank() }
      ?: MediaPlaybackRegistry.activeMedia.value?.packageName?.takeIf { it.isNotBlank() }
      ?: lastActivePackageName?.takeIf { it.isNotBlank() }

    // 1. Prefer the package's direct foreground launch intent first when coming from an Activity context,
    //    because Android 14+ BAL restrictions often silently drop cross-app PendingIntent.send() calls.
    //    Omitting FLAG_ACTIVITY_RESET_TASK_IF_NEEDED resumes the exact active player/queue screen.
    if (!pkg.isNullOrBlank()) {
      val launchIntent = runCatching {
        context.packageManager.getLaunchIntentForPackage(pkg)
      }.getOrNull()
      if (launchIntent != null) {
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        if (runCatching { context.startActivity(launchIntent) }.isSuccess) return true
      }

      // 2. Fallback via LauncherApps (works reliably across Android 14–16 activity aliases & work profiles)
      val launchedByLauncherApps = runCatching {
        val launcherApps = context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps
          ?: return@runCatching false
        val firstActivity = launcherApps.getActivityList(pkg, Process.myUserHandle()).firstOrNull()
          ?: return@runCatching false
        launcherApps.startMainActivity(firstActivity.componentName, Process.myUserHandle(), null, null)
        true
      }.getOrDefault(false)
      if (launchedByLauncherApps) return true
    }

    // 3. Fallback to the MediaSession's sessionActivity PendingIntent with BAL opt-in bundle on API 34+
    val sessionActivity = runCatching { activeController?.sessionActivity }.getOrNull()
    if (sessionActivity != null) {
      val sent = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
          @Suppress("DEPRECATION")
          val options = ActivityOptions.makeBasic()
            .setPendingIntentBackgroundActivityStartMode(
              ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
            )
            .toBundle()
          sessionActivity.send(context, 0, null, null, null, null, options)
        } else {
          sessionActivity.send()
        }
      }.isSuccess
      if (sent) return true
    }

    // 4. Final fallback: resolve any MAIN/LAUNCHER or CATEGORY_APP_MUSIC activity for the package
    if (!pkg.isNullOrBlank()) {
      val resolved = runCatching {
        val query = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(pkg)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          context.packageManager.queryIntentActivities(query, PackageManager.ResolveInfoFlags.of(0L))
        } else {
          @Suppress("DEPRECATION")
          context.packageManager.queryIntentActivities(query, 0)
        }.firstOrNull()
      }.getOrNull()
      val ai = resolved?.activityInfo
      if (ai != null) {
        val explicit = Intent(Intent.ACTION_MAIN)
          .addCategory(Intent.CATEGORY_LAUNCHER)
          .setClassName(ai.packageName, ai.name)
          .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        if (runCatching { context.startActivity(explicit) }.isSuccess) return true
      }
    }
    return false
  }

  private companion object {
    const val MAX_ARTWORK_PX = 128
  }
}
