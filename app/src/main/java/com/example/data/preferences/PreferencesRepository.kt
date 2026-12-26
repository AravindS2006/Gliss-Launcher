package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStoreFile
import com.example.data.workspace.AppFolder
import com.example.data.workspace.QuickNote
import com.example.data.workspace.WorkspaceCodec
import com.example.data.workspace.todayDateKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap

private object MistDataStoreRegistry {
  private val stores = ConcurrentHashMap<String, DataStore<Preferences>>()

  fun get(context: Context): DataStore<Preferences> {
    val appCtx = context.applicationContext ?: context
    val key = runCatching { appCtx.filesDir.canonicalPath }.getOrDefault(appCtx.packageName)
    return stores.computeIfAbsent(key) {
      PreferenceDataStoreFactory.create(
        corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() },
        produceFile = { appCtx.preferencesDataStoreFile("mist_launcher_preferences") }
      )
    }
  }
}

class PreferencesRepository(private val context: Context) {

  private val dataStore: DataStore<Preferences>
    get() = MistDataStoreRegistry.get(context)

  private object Keys {
    val FAVORITE_KEYS_ORDERED = stringPreferencesKey("favorite_keys_ordered")
    val RECENT_KEYS_ORDERED = stringPreferencesKey("recent_keys_ordered")
    val HOME_SHORTCUT_LIMIT = intPreferencesKey("home_shortcut_limit")
    val HIDDEN_KEYS = stringSetPreferencesKey("hidden_keys")
    val CUSTOM_WALLPAPER_PATH = stringPreferencesKey("custom_wallpaper_path")
    val USE_SYSTEM_WALLPAPER = booleanPreferencesKey("use_system_wallpaper")
    val GRAYSCALE_WALLPAPER = booleanPreferencesKey("grayscale_wallpaper")
    val WALLPAPER_DARKENING = floatPreferencesKey("wallpaper_darkening")
    val DRAWER_BLUR_INTENSITY = floatPreferencesKey("drawer_blur_intensity")
    val ICON_STYLE = stringPreferencesKey("icon_style")
    val ICON_SIZE = stringPreferencesKey("icon_size")
    val TYPOGRAPHY_STYLE = stringPreferencesKey("typography_style")
    val SHOW_CLOCK = booleanPreferencesKey("show_clock")
    val SHOW_DATE = booleanPreferencesKey("show_date")
    val SHOW_HOME_LABELS = booleanPreferencesKey("show_home_labels")
    val SHOW_ALPHABET_INDEX = booleanPreferencesKey("show_alphabet_index")
    val SHOW_LEFT_HIDDEN_ALPHABET = booleanPreferencesKey("show_left_hidden_alphabet")
    val ALPHABET_FOCUS_BLUR = stringPreferencesKey("alphabet_focus_blur")
    val HOME_ALPHABET_VISIBILITY = stringPreferencesKey("home_alphabet_visibility")
    val SWIPE_UP_OPENS_DRAWER = booleanPreferencesKey("swipe_up_opens_drawer")
    val SHOW_DRAWER_TOP_SEARCH_BAR = booleanPreferencesKey("show_drawer_top_search_bar")
    val SEARCH_AUTO_FOCUS_KEYBOARD = booleanPreferencesKey("search_auto_focus_keyboard")
    val PERFORMANCE_PROFILE = stringPreferencesKey("performance_profile")
    val REDUCED_MOTION = booleanPreferencesKey("reduced_motion")
    val LOW_EFFECTS_MODE = booleanPreferencesKey("low_effects_mode")
    val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
    val HAPTIC_PROFILE = stringPreferencesKey("haptic_profile")
    val QUICK_ACTION_MODE = stringPreferencesKey("quick_action_mode")
    val LOCK_APP_COMPONENT_KEY = stringPreferencesKey("lock_app_component_key")
    val ACCESSIBILITY_LOCK_DECLINED = booleanPreferencesKey("accessibility_lock_declined")
    val SETUP_COMPLETED = booleanPreferencesKey("setup_completed")
    val ONBOARDING_DISMISSED = booleanPreferencesKey("onboarding_dismissed")
    val WALKTHROUGH_COMPLETED = booleanPreferencesKey("walkthrough_completed")
    val QUICK_ACTIONS_DISCOVERED = booleanPreferencesKey("quick_actions_discovered")
    val FAVORITES_SEEDED = booleanPreferencesKey("favorites_seeded")
    val MUSIC_BANNER_ENABLED = booleanPreferencesKey("music_banner_enabled")
    val MUSIC_BANNER_SHOW_WHEN_PAUSED = booleanPreferencesKey("music_banner_show_when_paused")
    val MUSIC_BANNER_ACCENT_GLOW = booleanPreferencesKey("music_banner_accent_glow")
    // Micro-Widgets
    val SHOW_MICRO_WIDGETS = booleanPreferencesKey("show_micro_widgets")
    val MICRO_WIDGET_BATTERY = booleanPreferencesKey("micro_widget_battery")
    val MICRO_WIDGET_AGENDA = booleanPreferencesKey("micro_widget_agenda")
    val MICRO_WIDGET_NOTES = booleanPreferencesKey("micro_widget_notes")
    val AGENDA_CALENDAR_OPT_IN = booleanPreferencesKey("agenda_calendar_opt_in")
    // Folders & Notes
    val FOLDERS_JSON = stringPreferencesKey("folders_json")
    val SHOW_FOLDERS_IN_DRAWER = booleanPreferencesKey("show_folders_in_drawer")
    val QUICK_NOTES_JSON = stringPreferencesKey("quick_notes_json")
    // Focus Pause & Guardrails
    val GUARDED_APP_KEYS = stringSetPreferencesKey("guarded_app_keys")
    val FOCUS_PAUSE_SECONDS = intPreferencesKey("focus_pause_seconds")
    val FOCUS_GRACE_MINUTES = intPreferencesKey("focus_grace_minutes")
    val FOCUS_SESSION_END_MS = longPreferencesKey("focus_session_end_ms")
    val FOCUS_SESSION_DURATION_MIN = intPreferencesKey("focus_session_duration_min")
    val MINDFUL_STATS_JSON = stringPreferencesKey("mindful_stats_json")
  }

  val preferences: Flow<LauncherPreferences> = dataStore.data
    .catch { exception ->
      if (exception is IOException) {
        emit(emptyPreferences())
      } else {
        throw exception
      }
    }
    .map { prefs ->
      val orderedFavorites = decodeOrderedKeys(prefs[Keys.FAVORITE_KEYS_ORDERED])
      val orderedRecents = decodeOrderedKeys(prefs[Keys.RECENT_KEYS_ORDERED]).take(MAX_RECENT_APPS)

      LauncherPreferences(
        favoriteKeys = orderedFavorites,
        recentKeys = orderedRecents,
        homeShortcutLimit = (prefs[Keys.HOME_SHORTCUT_LIMIT] ?: 6).coerceIn(4, 7),
        hiddenKeys = prefs[Keys.HIDDEN_KEYS] ?: emptySet(),
        customWallpaperPath = prefs[Keys.CUSTOM_WALLPAPER_PATH]?.takeIf { it.isNotBlank() },
        useSystemWallpaper = prefs[Keys.USE_SYSTEM_WALLPAPER] ?: false,
        grayscaleWallpaper = prefs[Keys.GRAYSCALE_WALLPAPER] ?: true,
        wallpaperDarkening = (prefs[Keys.WALLPAPER_DARKENING] ?: 0.14f).coerceIn(0f, 0.85f),
        drawerBlurIntensity = (prefs[Keys.DRAWER_BLUR_INTENSITY] ?: 0.78f).coerceIn(0f, 1f),
        iconStyle = parseEnum(prefs[Keys.ICON_STYLE], IconStyle.PURE_MONO),
        iconSize = parseEnum(prefs[Keys.ICON_SIZE], IconSize.COMPACT),
        typographyStyle = parseEnum(prefs[Keys.TYPOGRAPHY_STYLE], TypographyStyle.CLEAN_SANS),
        showClock = prefs[Keys.SHOW_CLOCK] ?: true,
        showDate = prefs[Keys.SHOW_DATE] ?: true,
        showHomeLabels = prefs[Keys.SHOW_HOME_LABELS] ?: false,
        showAlphabetIndex = prefs[Keys.SHOW_ALPHABET_INDEX] ?: true,
        showLeftHiddenAlphabet = prefs[Keys.SHOW_LEFT_HIDDEN_ALPHABET] ?: true,
        alphabetFocusBlur = parseEnum(prefs[Keys.ALPHABET_FOCUS_BLUR], AlphabetFocusBlur.FROSTED),
        homeAlphabetVisibility = parseEnum(
          prefs[Keys.HOME_ALPHABET_VISIBILITY],
          HomeAlphabetVisibility.VISIBLE
        ).let { if (it == HomeAlphabetVisibility.OFF) HomeAlphabetVisibility.VISIBLE else it },
        swipeUpOpensDrawer = prefs[Keys.SWIPE_UP_OPENS_DRAWER] ?: false,
        showDrawerTopSearchBar = prefs[Keys.SHOW_DRAWER_TOP_SEARCH_BAR] ?: true,
        searchAutoFocusKeyboard = prefs[Keys.SEARCH_AUTO_FOCUS_KEYBOARD] ?: true,
        performanceProfile = parsePerformanceProfile(prefs[Keys.PERFORMANCE_PROFILE]),
        reducedMotion = prefs[Keys.REDUCED_MOTION] ?: false,
        lowEffectsMode = prefs[Keys.LOW_EFFECTS_MODE] ?: false,
        hapticFeedback = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
        hapticProfile = parseEnum(prefs[Keys.HAPTIC_PROFILE], HapticProfile.BALANCED),
        quickActionMode = parseEnum(prefs[Keys.QUICK_ACTION_MODE], QuickActionMode.LOCK_SCREEN),
        lockAppComponentKey = prefs[Keys.LOCK_APP_COMPONENT_KEY]?.takeIf { it.isNotBlank() },
        accessibilityLockDeclined = prefs[Keys.ACCESSIBILITY_LOCK_DECLINED] ?: false,
        setupCompleted = prefs[Keys.SETUP_COMPLETED] ?: false,
        onboardingDismissed = prefs[Keys.ONBOARDING_DISMISSED] ?: false,
        walkthroughCompleted = prefs[Keys.WALKTHROUGH_COMPLETED] ?: false,
        quickActionsDiscovered = prefs[Keys.QUICK_ACTIONS_DISCOVERED] ?: false,
        favoritesSeeded = prefs[Keys.FAVORITES_SEEDED] ?: false,
        musicBannerEnabled = prefs[Keys.MUSIC_BANNER_ENABLED] ?: true,
        musicBannerShowWhenPaused = prefs[Keys.MUSIC_BANNER_SHOW_WHEN_PAUSED] ?: false,
        musicBannerAccentGlow = prefs[Keys.MUSIC_BANNER_ACCENT_GLOW] ?: true,
        showMicroWidgets = prefs[Keys.SHOW_MICRO_WIDGETS] ?: false,
        microWidgetBatteryEnabled = prefs[Keys.MICRO_WIDGET_BATTERY] ?: true,
        microWidgetAgendaEnabled = prefs[Keys.MICRO_WIDGET_AGENDA] ?: true,
        microWidgetNotesEnabled = prefs[Keys.MICRO_WIDGET_NOTES] ?: true,
        agendaCalendarOptIn = prefs[Keys.AGENDA_CALENDAR_OPT_IN] ?: false,
        folders = WorkspaceCodec.decodeFolders(prefs[Keys.FOLDERS_JSON]),
        showFoldersInDrawer = prefs[Keys.SHOW_FOLDERS_IN_DRAWER] ?: true,
        quickNotes = WorkspaceCodec.decodeNotes(prefs[Keys.QUICK_NOTES_JSON]),
        guardedAppKeys = prefs[Keys.GUARDED_APP_KEYS] ?: emptySet(),
        focusPauseSeconds = (prefs[Keys.FOCUS_PAUSE_SECONDS] ?: 8).coerceIn(5, 15),
        focusGraceMinutes = (prefs[Keys.FOCUS_GRACE_MINUTES] ?: 5).coerceIn(5, 15),
        focusSessionEndEpochMs = prefs[Keys.FOCUS_SESSION_END_MS] ?: 0L,
        focusSessionDurationMinutes = prefs[Keys.FOCUS_SESSION_DURATION_MIN] ?: 0,
        dailyMindfulStats = WorkspaceCodec.decodeMindfulStats(prefs[Keys.MINDFUL_STATS_JSON])
      )
    }

  private fun parsePerformanceProfile(raw: String?): PerformanceProfile {
    return when (raw) {
      "POWER_SAVER", "ECO" -> PerformanceProfile.ECO
      "ULTRA_SMOOTH", "BALANCED", null, "" -> PerformanceProfile.BALANCED
      else -> parseEnum(raw, PerformanceProfile.BALANCED)
    }
  }

  suspend fun updateFavorites(favoriteKeys: List<String>, markSeeded: Boolean = true) {
    dataStore.edit { prefs ->
      prefs[Keys.FAVORITE_KEYS_ORDERED] = favoriteKeys.distinct().joinToString("|")
      if (markSeeded) {
        prefs[Keys.FAVORITES_SEEDED] = true
      }
    }
  }

  suspend fun toggleFavorite(componentKey: String) {
    dataStore.edit { prefs ->
      val current = decodeOrderedKeys(prefs[Keys.FAVORITE_KEYS_ORDERED]).toMutableList()
      if (!current.remove(componentKey)) current.add(componentKey)
      prefs[Keys.FAVORITE_KEYS_ORDERED] = current.distinct().joinToString("|")
      prefs[Keys.FAVORITES_SEEDED] = true
    }
  }

  suspend fun moveFavorite(componentKey: String, delta: Int, skipKeys: Set<String> = emptySet()) {
    dataStore.edit { prefs ->
      val current = decodeOrderedKeys(prefs[Keys.FAVORITE_KEYS_ORDERED]).toMutableList()
      val hidden = prefs[Keys.HIDDEN_KEYS] ?: emptySet()
      val shown = current.filterNot { it in hidden || it in skipKeys }
      val shownIndex = shown.indexOf(componentKey)
      if (shownIndex == -1) return@edit
      val shownTarget = (shownIndex + delta).coerceIn(0, shown.lastIndex)
      if (shownTarget == shownIndex) return@edit
      val neighbor = shown[shownTarget]
      current.remove(componentKey)
      val neighborIndex = current.indexOf(neighbor)
      current.add(if (delta > 0) neighborIndex + 1 else neighborIndex, componentKey)
      prefs[Keys.FAVORITE_KEYS_ORDERED] = current.joinToString("|")
    }
  }

  suspend fun toggleHidden(componentKey: String) {
    dataStore.edit { prefs ->
      val hidden = (prefs[Keys.HIDDEN_KEYS] ?: emptySet()).toMutableSet()
      if (!hidden.remove(componentKey)) hidden.add(componentKey)
      prefs[Keys.HIDDEN_KEYS] = hidden
    }
  }

  suspend fun recordRecentLaunch(componentKey: String) {
    if (componentKey.isBlank()) return
    dataStore.edit { prefs ->
      val updated = ArrayList<String>(MAX_RECENT_APPS)
      updated.add(componentKey)
      for (key in decodeOrderedKeys(prefs[Keys.RECENT_KEYS_ORDERED])) {
        if (key != componentKey && updated.size < MAX_RECENT_APPS) {
          updated.add(key)
        }
      }
      prefs[Keys.RECENT_KEYS_ORDERED] = updated.joinToString("|")
    }
  }

  // --- Folders ---
  suspend fun saveFolder(folder: AppFolder) {
    dataStore.edit { prefs ->
      val current = WorkspaceCodec.decodeFolders(prefs[Keys.FOLDERS_JSON]).toMutableList()
      val idx = current.indexOfFirst { it.id == folder.id }
      if (idx >= 0) {
        current[idx] = folder
      } else if (current.size < WorkspaceCodec.MAX_FOLDERS) {
        current.add(folder)
      }
      prefs[Keys.FOLDERS_JSON] = WorkspaceCodec.encodeFolders(current)
    }
  }

  suspend fun deleteFolder(folderId: String) {
    dataStore.edit { prefs ->
      val current = WorkspaceCodec.decodeFolders(prefs[Keys.FOLDERS_JSON])
        .filterNot { it.id == folderId }
      prefs[Keys.FOLDERS_JSON] = WorkspaceCodec.encodeFolders(current)
    }
  }

  suspend fun toggleAppInFolder(folderId: String, appComponentKey: String) {
    dataStore.edit { prefs ->
      val current = WorkspaceCodec.decodeFolders(prefs[Keys.FOLDERS_JSON]).toMutableList()
      val idx = current.indexOfFirst { it.id == folderId }
      if (idx < 0) return@edit
      val folder = current[idx]
      val apps = folder.appKeys.toMutableList()
      if (!apps.remove(appComponentKey)) apps.add(appComponentKey)
      current[idx] = folder.copy(appKeys = apps)
      prefs[Keys.FOLDERS_JSON] = WorkspaceCodec.encodeFolders(current)
    }
  }

  suspend fun setShowFoldersInDrawer(show: Boolean) {
    dataStore.edit { it[Keys.SHOW_FOLDERS_IN_DRAWER] = show }
  }

  // --- Quick Notes ---
  suspend fun upsertNote(note: QuickNote) {
    dataStore.edit { prefs ->
      val current = WorkspaceCodec.decodeNotes(prefs[Keys.QUICK_NOTES_JSON]).toMutableList()
      // When pinning a note, keep only one pinned headline note for calm Home clarity
      val normalized = if (note.isPinned) {
        current.map { if (it.id != note.id) it.copy(isPinned = false) else it }.toMutableList()
      } else {
        current
      }
      val idx = normalized.indexOfFirst { it.id == note.id }
      if (idx >= 0) {
        normalized[idx] = note
      } else {
        normalized.add(0, note)
      }
      prefs[Keys.QUICK_NOTES_JSON] = WorkspaceCodec.encodeNotes(normalized)
    }
  }

  suspend fun deleteNote(noteId: String) {
    dataStore.edit { prefs ->
      val updated = WorkspaceCodec.decodeNotes(prefs[Keys.QUICK_NOTES_JSON])
        .filterNot { it.id == noteId }
      prefs[Keys.QUICK_NOTES_JSON] = WorkspaceCodec.encodeNotes(updated)
    }
  }

  // --- Micro-Widgets ---
  suspend fun setShowMicroWidgets(enabled: Boolean) {
    dataStore.edit { it[Keys.SHOW_MICRO_WIDGETS] = enabled }
  }

  suspend fun setMicroWidgetBatteryEnabled(enabled: Boolean) {
    dataStore.edit { it[Keys.MICRO_WIDGET_BATTERY] = enabled }
  }

  suspend fun setMicroWidgetAgendaEnabled(enabled: Boolean) {
    dataStore.edit { it[Keys.MICRO_WIDGET_AGENDA] = enabled }
  }

  suspend fun setMicroWidgetNotesEnabled(enabled: Boolean) {
    dataStore.edit { it[Keys.MICRO_WIDGET_NOTES] = enabled }
  }

  suspend fun setAgendaCalendarOptIn(optIn: Boolean) {
    dataStore.edit { it[Keys.AGENDA_CALENDAR_OPT_IN] = optIn }
  }

  // --- Focus Pause & Mindful Guardrails ---
  suspend fun toggleGuardedApp(componentKey: String) {
    dataStore.edit { prefs ->
      val current = (prefs[Keys.GUARDED_APP_KEYS] ?: emptySet()).toMutableSet()
      if (!current.remove(componentKey)) current.add(componentKey)
      prefs[Keys.GUARDED_APP_KEYS] = current
    }
  }

  suspend fun setFocusPauseSeconds(seconds: Int) {
    dataStore.edit { it[Keys.FOCUS_PAUSE_SECONDS] = seconds.coerceIn(5, 15) }
  }

  suspend fun setFocusGraceMinutes(minutes: Int) {
    dataStore.edit { it[Keys.FOCUS_GRACE_MINUTES] = minutes.coerceIn(5, 15) }
  }

  suspend fun startFocusSession(durationMinutes: Int, nowEpochMs: Long = System.currentTimeMillis()) {
    val safeMin = durationMinutes.coerceIn(1, 180)
    dataStore.edit { prefs ->
      prefs[Keys.FOCUS_SESSION_END_MS] = nowEpochMs + safeMin * 60_000L
      prefs[Keys.FOCUS_SESSION_DURATION_MIN] = safeMin
    }
  }

  suspend fun endFocusSession(recordCompletedMinutes: Int = 0) {
    dataStore.edit { prefs ->
      prefs[Keys.FOCUS_SESSION_END_MS] = 0L
      prefs[Keys.FOCUS_SESSION_DURATION_MIN] = 0
      if (recordCompletedMinutes > 0) {
        val today = todayDateKey()
        val stats = WorkspaceCodec.decodeMindfulStats(prefs[Keys.MINDFUL_STATS_JSON], today)
        prefs[Keys.MINDFUL_STATS_JSON] = WorkspaceCodec.encodeMindfulStats(
          stats.copy(focusMinutesCompleted = stats.focusMinutesCompleted + recordCompletedMinutes)
        )
      }
    }
  }

  suspend fun recordGuardedAppOpen(componentKey: String) {
    dataStore.edit { prefs ->
      val today = todayDateKey()
      val stats = WorkspaceCodec.decodeMindfulStats(prefs[Keys.MINDFUL_STATS_JSON], today)
      val nextMap = stats.opensByApp.toMutableMap()
      nextMap[componentKey] = (nextMap[componentKey] ?: 0) + 1
      prefs[Keys.MINDFUL_STATS_JSON] = WorkspaceCodec.encodeMindfulStats(
        stats.copy(opensByApp = nextMap)
      )
    }
  }

  suspend fun recordPauseHonored() {
    dataStore.edit { prefs ->
      val today = todayDateKey()
      val stats = WorkspaceCodec.decodeMindfulStats(prefs[Keys.MINDFUL_STATS_JSON], today)
      prefs[Keys.MINDFUL_STATS_JSON] = WorkspaceCodec.encodeMindfulStats(
        stats.copy(pausesHonored = stats.pausesHonored + 1)
      )
    }
  }

  private fun decodeOrderedKeys(raw: String?): List<String> =
    raw?.split("|")?.filter { it.isNotBlank() } ?: emptyList()

  suspend fun setHiddenKeys(hiddenKeys: Set<String>) {
    dataStore.edit { prefs -> prefs[Keys.HIDDEN_KEYS] = hiddenKeys }
  }

  suspend fun setCustomWallpaperPath(path: String?) {
    dataStore.edit { prefs ->
      if (path.isNullOrBlank()) prefs.remove(Keys.CUSTOM_WALLPAPER_PATH)
      else prefs[Keys.CUSTOM_WALLPAPER_PATH] = path
    }
  }

  suspend fun setUseSystemWallpaper(enabled: Boolean) {
    dataStore.edit { it[Keys.USE_SYSTEM_WALLPAPER] = enabled }
  }

  suspend fun setGrayscaleWallpaper(enabled: Boolean) {
    dataStore.edit { it[Keys.GRAYSCALE_WALLPAPER] = enabled }
  }

  suspend fun setWallpaperDarkening(amount: Float) {
    dataStore.edit { it[Keys.WALLPAPER_DARKENING] = amount.coerceIn(0f, 0.85f) }
  }

  suspend fun setDrawerBlurIntensity(amount: Float) {
    dataStore.edit { it[Keys.DRAWER_BLUR_INTENSITY] = amount.coerceIn(0f, 1f) }
  }

  suspend fun setIconStyle(style: IconStyle) {
    dataStore.edit { it[Keys.ICON_STYLE] = style.name }
  }

  suspend fun setIconSize(size: IconSize) {
    dataStore.edit { it[Keys.ICON_SIZE] = size.name }
  }

  suspend fun setTypographyStyle(style: TypographyStyle) {
    dataStore.edit { it[Keys.TYPOGRAPHY_STYLE] = style.name }
  }

  suspend fun setHomeShortcutLimit(limit: Int) {
    dataStore.edit { it[Keys.HOME_SHORTCUT_LIMIT] = limit.coerceIn(4, 7) }
  }

  suspend fun setShowClock(visible: Boolean) {
    dataStore.edit { it[Keys.SHOW_CLOCK] = visible }
  }

  suspend fun setShowDate(visible: Boolean) {
    dataStore.edit { it[Keys.SHOW_DATE] = visible }
  }

  suspend fun setShowHomeLabels(visible: Boolean) {
    dataStore.edit { it[Keys.SHOW_HOME_LABELS] = visible }
  }

  suspend fun setShowAlphabetIndex(visible: Boolean) {
    dataStore.edit { it[Keys.SHOW_ALPHABET_INDEX] = visible }
  }

  suspend fun setShowLeftHiddenAlphabet(enabled: Boolean) {
    dataStore.edit { it[Keys.SHOW_LEFT_HIDDEN_ALPHABET] = enabled }
  }

  suspend fun setAlphabetFocusBlur(preset: AlphabetFocusBlur) {
    dataStore.edit { it[Keys.ALPHABET_FOCUS_BLUR] = preset.name }
  }

  suspend fun setHomeAlphabetVisibility(visibility: HomeAlphabetVisibility) {
    dataStore.edit { it[Keys.HOME_ALPHABET_VISIBILITY] = visibility.name }
  }

  suspend fun setSwipeUpOpensDrawer(enabled: Boolean) {
    dataStore.edit { it[Keys.SWIPE_UP_OPENS_DRAWER] = enabled }
  }

  suspend fun setShowDrawerTopSearchBar(visible: Boolean) {
    dataStore.edit { it[Keys.SHOW_DRAWER_TOP_SEARCH_BAR] = visible }
  }

  suspend fun setSearchAutoFocusKeyboard(enabled: Boolean) {
    dataStore.edit { it[Keys.SEARCH_AUTO_FOCUS_KEYBOARD] = enabled }
  }

  suspend fun setPerformanceProfile(profile: PerformanceProfile) {
    dataStore.edit { it[Keys.PERFORMANCE_PROFILE] = profile.name }
  }

  suspend fun setReducedMotion(enabled: Boolean) {
    dataStore.edit { it[Keys.REDUCED_MOTION] = enabled }
  }

  suspend fun setLowEffectsMode(enabled: Boolean) {
    dataStore.edit { it[Keys.LOW_EFFECTS_MODE] = enabled }
  }

  suspend fun setHapticFeedback(enabled: Boolean) {
    dataStore.edit { it[Keys.HAPTIC_FEEDBACK] = enabled }
  }

  suspend fun setHapticProfile(profile: HapticProfile) {
    dataStore.edit { it[Keys.HAPTIC_PROFILE] = profile.name }
  }

  suspend fun setQuickActionMode(mode: QuickActionMode) {
    dataStore.edit { it[Keys.QUICK_ACTION_MODE] = mode.name }
  }

  suspend fun setLockAppComponentKey(componentKey: String?) {
    dataStore.edit { prefs ->
      if (componentKey.isNullOrBlank()) prefs.remove(Keys.LOCK_APP_COMPONENT_KEY)
      else prefs[Keys.LOCK_APP_COMPONENT_KEY] = componentKey
    }
  }

  suspend fun setAccessibilityLockDeclined(declined: Boolean) {
    dataStore.edit { it[Keys.ACCESSIBILITY_LOCK_DECLINED] = declined }
  }

  suspend fun setSetupCompleted(completed: Boolean) {
    dataStore.edit { it[Keys.SETUP_COMPLETED] = completed }
  }

  suspend fun setOnboardingDismissed(dismissed: Boolean) {
    dataStore.edit { it[Keys.ONBOARDING_DISMISSED] = dismissed }
  }

  suspend fun setWalkthroughCompleted(completed: Boolean) {
    dataStore.edit { it[Keys.WALKTHROUGH_COMPLETED] = completed }
  }

  suspend fun setQuickActionsDiscovered(discovered: Boolean) {
    dataStore.edit { it[Keys.QUICK_ACTIONS_DISCOVERED] = discovered }
  }

  suspend fun setMusicBannerEnabled(enabled: Boolean) {
    dataStore.edit { it[Keys.MUSIC_BANNER_ENABLED] = enabled }
  }

  suspend fun setMusicBannerShowWhenPaused(enabled: Boolean) {
    dataStore.edit { it[Keys.MUSIC_BANNER_SHOW_WHEN_PAUSED] = enabled }
  }

  suspend fun setMusicBannerAccentGlow(enabled: Boolean) {
    dataStore.edit { it[Keys.MUSIC_BANNER_ACCENT_GLOW] = enabled }
  }

  @androidx.annotation.VisibleForTesting
  internal suspend fun resetAllForTest() {
    dataStore.edit { it.clear() }
  }

  private inline fun <reified T : Enum<T>> parseEnum(raw: String?, fallback: T): T {
    if (raw.isNullOrBlank()) return fallback
    return enumValues<T>().firstOrNull { it.name == raw } ?: fallback
  }

  companion object {
    const val MAX_RECENT_APPS = 4
  }
}
