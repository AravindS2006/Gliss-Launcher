package com.example.ui

import android.app.Application
import android.content.BroadcastReceiver
import android.content.ComponentCallbacks2
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.PowerManager
import androidx.compose.runtime.Immutable
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.graphics.AppIconCache
import com.example.data.apps.AppIndexHelper
import com.example.data.apps.AppInfo
import com.example.data.apps.AppRepository
import com.example.data.apps.AppSection
import com.example.data.preferences.AlphabetFocusBlur
import com.example.data.preferences.HapticProfile
import com.example.data.preferences.HomeAlphabetVisibility
import com.example.data.preferences.IconSize
import com.example.data.preferences.IconStyle
import com.example.data.preferences.LauncherPreferences
import com.example.data.preferences.PerformanceProfile
import com.example.data.preferences.PreferencesRepository
import com.example.data.preferences.QuickActionMode
import com.example.data.preferences.TypographyStyle
import com.example.data.wallpaper.ProcessedWallpaper
import com.example.data.wallpaper.WallpaperProcessor
import com.example.data.workspace.AgendaEventSnapshot
import com.example.data.workspace.AppFolder
import com.example.data.workspace.BatterySnapshot
import com.example.data.workspace.FocusPauseRequest
import com.example.data.workspace.QuickNote
import com.example.data.workspace.SmartFolderSuggester
import com.example.platform.AgendaCalendarHelper
import com.example.platform.BatteryStatusHelper
import com.example.platform.CallCompatibilityHelper
import com.example.platform.DefaultLauncherHelper
import com.example.platform.GlissLockAccessibilityService
import com.example.platform.GlissMediaListenerService
import com.example.platform.GlissMediaSessionController
import com.example.platform.LockScreenAppHelper
import com.example.platform.MediaPlaybackRegistry
import com.example.platform.NowPlayingMediaState
import com.example.platform.SystemActionsHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class LauncherOverlay {
  NONE,
  SETTINGS,
  WALLPAPER_STUDIO,
  FAVORITES_MANAGER,
  HIDDEN_APPS,
  FOLDERS_MANAGER,
  FOCUS_WELLBEING
}

@Immutable
sealed interface DrawerRowItem {
  val rowKey: String
  val contentType: String
  val sectionKey: String

  @Immutable
  data class RecentStrip(
    override val rowKey: String = "recent_strip",
    override val sectionKey: String = RECENT_SECTION_KEY,
    val apps: List<AppInfo>
  ) : DrawerRowItem {
    override val contentType: String = "recent_strip"
  }

  @Immutable
  data class Header(
    override val rowKey: String,
    val title: String,
    override val sectionKey: String,
    val isFavoritesHeader: Boolean = false,
    val appCount: Int = 0
  ) : DrawerRowItem {
    override val contentType: String = "header"
  }

  @Immutable
  data class App(
    override val rowKey: String,
    override val sectionKey: String,
    val app: AppInfo
  ) : DrawerRowItem {
    override val contentType: String = "app_row"
  }

  companion object {
    const val RECENT_SECTION_KEY = "RECENT"
  }
}

@Immutable
data class LauncherUiState(
  val isLoading: Boolean = true,
  val allApps: List<AppInfo> = emptyList(),
  val visibleApps: List<AppInfo> = emptyList(),
  val sections: List<AppSection> = emptyList(),
  val favoriteApps: List<AppInfo> = emptyList(),
  val recentApps: List<AppInfo> = emptyList(),
  val drawerRows: List<DrawerRowItem> = emptyList(),
  val sectionIndexMap: Map<String, Int> = emptyMap(),
  val homeShortcutApps: List<AppInfo> = emptyList(),
  val hiddenApps: List<AppInfo> = emptyList(),
  val searchQuery: String = "",
  val searchResults: List<AppInfo> = emptyList(),
  val isDrawerOpen: Boolean = false,
  val drawerJumpTarget: String? = null,
  val isSearchActive: Boolean = false,
  val showQuickActions: Boolean = false,
  val showLockAppPickerDialog: Boolean = false,
  val showAccessibilityDisclosureDialog: Boolean = false,
  val showCallCompatibilityDialog: Boolean = false,
  val showMusicAccessDisclosureDialog: Boolean = false,
  val showSetupWizard: Boolean = false,
  val setupStep: Int = 0,
  val showWalkthrough: Boolean = false,
  val walkthroughStep: Int = 0,
  val activeOverlay: LauncherOverlay = LauncherOverlay.NONE,
  val contextMenuApp: AppInfo? = null,
  val isDefaultLauncher: Boolean = false,
  val isAccessibilityLockEnabled: Boolean = false,
  val isMediaListenerEnabled: Boolean = false,
  val activeMedia: NowPlayingMediaState? = null,
  val linkedLockApp: AppInfo? = null,
  val suggestedLockApps: List<AppInfo> = emptyList(),
  val preferences: LauncherPreferences = LauncherPreferences(),
  val wallpaper: ProcessedWallpaper = ProcessedWallpaper(null, null, isTopBright = true),
  val batterySnapshot: BatterySnapshot = BatterySnapshot(),
  val nextAgendaEvent: AgendaEventSnapshot? = null,
  val hasCalendarPermission: Boolean = false,
  val activePopupFolderId: String? = null,
  val folderPickerForApp: AppInfo? = null,
  val showQuickNotesDialog: Boolean = false,
  val focusPauseRequest: FocusPauseRequest? = null,
  val activeFocusMinutesLeft: Int = 0,
  val pinnedHomeFolders: List<AppFolder> = emptyList(),
  val drawerFolders: List<AppFolder> = emptyList(),
  val statusMessage: String? = null
)

private data class AppListPrefsSlice(
  val hiddenKeys: Set<String>,
  val favoriteKeys: List<String>,
  val recentKeys: List<String>,
  val homeShortcutLimit: Int,
  val lockAppComponentKey: String?
)

private data class DerivedAppsBundle(
  val loading: Boolean,
  val allApps: List<AppInfo>,
  val visibleApps: List<AppInfo>,
  val sections: List<AppSection>,
  val favoriteApps: List<AppInfo>,
  val recentApps: List<AppInfo>,
  val drawerRows: List<DrawerRowItem>,
  val sectionIndexMap: Map<String, Int>,
  val homeShortcutApps: List<AppInfo>,
  val hiddenApps: List<AppInfo>,
  val linkedLockApp: AppInfo?,
  val suggestedLockApps: List<AppInfo>
)

private data class TransientUiState(
  val searchQuery: String = "",
  val isDrawerOpen: Boolean = false,
  val drawerJumpTarget: String? = null,
  val isSearchActive: Boolean = false,
  val showQuickActions: Boolean = false,
  val showLockAppPickerDialog: Boolean = false,
  val showAccessibilityDisclosureDialog: Boolean = false,
  val showCallCompatibilityDialog: Boolean = false,
  val showMusicAccessDisclosureDialog: Boolean = false,
  val launchLockAppAfterPick: Boolean = false,
  val showSetupWizard: Boolean = false,
  val setupStep: Int = 0,
  val showWalkthrough: Boolean = false,
  val walkthroughStep: Int = 0,
  val activeOverlay: LauncherOverlay = LauncherOverlay.NONE,
  /** Overlay to return to when [activeOverlay] is closed (e.g. Wallpaper Studio opened from Preferences). */
  val overlayReturnTo: LauncherOverlay = LauncherOverlay.NONE,
  val contextMenuApp: AppInfo? = null,
  val isDefaultLauncher: Boolean = false,
  val isAccessibilityLockEnabled: Boolean = false,
  val isMediaListenerEnabled: Boolean = false,
  val hasCalendarPermission: Boolean = false,
  val batterySnapshot: BatterySnapshot = BatterySnapshot(),
  val nextAgendaEvent: AgendaEventSnapshot? = null,
  val activePopupFolderId: String? = null,
  val folderPickerForApp: AppInfo? = null,
  val showQuickNotesDialog: Boolean = false,
  val focusPauseRequest: FocusPauseRequest? = null,
  val nowEpochMs: Long = System.currentTimeMillis(),
  val statusMessage: String? = null
)

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

  private val appContext = application.applicationContext
  val iconCache = AppIconCache(appContext)
  private val appRepository = AppRepository(appContext) { pkg ->
    iconCache.invalidatePackage(pkg)
  }
  private val preferencesRepository = PreferencesRepository(appContext)
  private val wallpaperProcessor = WallpaperProcessor(appContext)
  private val mediaController = GlissMediaSessionController(appContext)

  // Zero synchronous Binder IPCs on the UI thread during ViewModel construction; populated asynchronously in init.
  private val transientState = MutableStateFlow(TransientUiState())
  private val wallpaperState = MutableStateFlow(
    ProcessedWallpaper(homeBitmap = null, drawerBlurredBitmap = null, isTopBright = true)
  )
  private val userManuallyUnlinkedLockApp = MutableStateFlow(false)

  private val powerManager = appContext.getSystemService(Context.POWER_SERVICE) as? PowerManager
  private val systemBatterySaver = MutableStateFlow(readSystemBatterySaver())
  private val isForegroundFlow = MutableStateFlow(true)
  private var lastStatusRefreshElapsedMs: Long = 0L
  private var batterySaverReceiverRegistered = false
  private var batteryStatusReceiverRegistered = false
  private var lastObservedLocaleTag: String = java.util.Locale.getDefault().toLanguageTag()
  private var focusTickJob: Job? = null
  private val graceUntilByApp = HashMap<String, Long>()
  private val batterySaverReceiver = object : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
      systemBatterySaver.value = readSystemBatterySaver()
    }
  }
  private val batteryStatusReceiver = object : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
      val snapshot = BatteryStatusHelper.readSnapshot(intent)
      transientState.update {
        if (it.batterySnapshot == snapshot) it else it.copy(batterySnapshot = snapshot)
      }
    }
  }

  /** Persisted preferences plus the live system Battery Saver flag, so every effect gate sees one source of truth. */
  private val effectivePreferences = combine(
    preferencesRepository.preferences,
    systemBatterySaver
  ) { prefs, saver ->
    if (prefs.systemBatterySaver == saver) prefs else prefs.copy(systemBatterySaver = saver)
  }.distinctUntilChanged()

  private var knownInstalledComponentKeys: Set<String> = emptySet()

  private val _drawerJumpEvents = MutableSharedFlow<String>(
    extraBufferCapacity = 8,
    onBufferOverflow = BufferOverflow.DROP_OLDEST
  )
  val drawerJumpEvents: SharedFlow<String> = _drawerJumpEvents.asSharedFlow()

  private val _drawerContinuousScrubEvents = MutableSharedFlow<Float>(
    extraBufferCapacity = 4,
    onBufferOverflow = BufferOverflow.DROP_OLDEST
  )
  val drawerContinuousScrubEvents: SharedFlow<Float> = _drawerContinuousScrubEvents.asSharedFlow()

  // Heavy grouping, row flattening & filtering run on Dispatchers.Default ONLY when apps or app-list prefs change
  // (appearance sliders, Battery Saver toggles, clock/haptic settings never trigger a full drawer row rebuild).
  private val appListPrefsSlice = effectivePreferences
    .map { prefs ->
      AppListPrefsSlice(
        hiddenKeys = prefs.hiddenKeys,
        favoriteKeys = prefs.favoriteKeys,
        recentKeys = prefs.recentKeys,
        homeShortcutLimit = prefs.homeShortcutLimit,
        lockAppComponentKey = prefs.lockAppComponentKey
      )
    }
    .distinctUntilChanged()

  private val derivedAppsFlow = combine(
    appRepository.apps,
    appRepository.isLoading,
    appListPrefsSlice,
    userManuallyUnlinkedLockApp
  ) { allApps, loading, prefs, manuallyUnlinked ->
    val appByKey = allApps.associateBy { it.componentKey }
    val hiddenSet = prefs.hiddenKeys
    val visibleApps = allApps.filterNot { it.componentKey in hiddenSet }
    val sections = AppIndexHelper.groupAppsBySection(visibleApps)
    // Hidden apps must not leak back onto the Home dock, Favorites, or Recent quick-recall strip
    val favoriteApps = prefs.favoriteKeys
      .filterNot { it in hiddenSet }
      .mapNotNull { key -> appByKey[key] }
    val recentApps = prefs.recentKeys
      .filterNot { it in hiddenSet }
      .mapNotNull { key -> appByKey[key] }
      .take(PreferencesRepository.MAX_RECENT_APPS)
    val homeShortcutApps = favoriteApps.take(prefs.homeShortcutLimit)
    val hiddenApps = hiddenSet.mapNotNull { key -> appByKey[key] }
      .sortedBy { it.label.lowercase(java.util.Locale.getDefault()) }

    val drawerRows = ArrayList<DrawerRowItem>(visibleApps.size + favoriteApps.size + sections.size + 3)
    val sectionIndexMap = LinkedHashMap<String, Int>(sections.size + 1)
    if (recentApps.isNotEmpty()) {
      drawerRows.add(DrawerRowItem.RecentStrip(apps = recentApps))
    }
    if (favoriteApps.isNotEmpty()) {
      sectionIndexMap["★"] = drawerRows.size
      drawerRows.add(
        DrawerRowItem.Header(
          rowKey = "header_favorites",
          title = "",
          sectionKey = "★",
          isFavoritesHeader = true,
          appCount = favoriteApps.size
        )
      )
      for (fav in favoriteApps) {
        drawerRows.add(DrawerRowItem.App("fav_${fav.componentKey}", "★", fav))
      }
    }
    for (section in sections) {
      sectionIndexMap[section.header] = drawerRows.size
      drawerRows.add(
        DrawerRowItem.Header(
          rowKey = "section_${section.header}",
          title = section.header,
          sectionKey = section.header,
          appCount = section.apps.size
        )
      )
      for (app in section.apps) {
        drawerRows.add(DrawerRowItem.App("${section.header}_${app.componentKey}", section.header, app))
      }
    }

    val linkedLockApp = if (loading) {
      null
    } else {
      LockScreenAppHelper.resolveLinkedApp(prefs.lockAppComponentKey, allApps)
        ?: if (!manuallyUnlinked) LockScreenAppHelper.pickAutoLinkCandidate(allApps) else null
    }
    val suggestedLockApps = LockScreenAppHelper.findSuggestedLockApps(allApps)

    DerivedAppsBundle(
      loading = loading,
      allApps = allApps,
      visibleApps = visibleApps,
      sections = sections,
      favoriteApps = favoriteApps,
      recentApps = recentApps,
      drawerRows = drawerRows,
      sectionIndexMap = sectionIndexMap,
      homeShortcutApps = homeShortcutApps,
      hiddenApps = hiddenApps,
      linkedLockApp = linkedLockApp,
      suggestedLockApps = suggestedLockApps
    )
  }.flowOn(Dispatchers.Default)

  val uiState: StateFlow<LauncherUiState> = combine(
    derivedAppsFlow,
    effectivePreferences,
    wallpaperState,
    transientState,
    MediaPlaybackRegistry.activeMedia
  ) { derived, prefs, wallpaper, transient, activeMedia ->
    val searchResults = if (transient.isSearchActive) {
      AppIndexHelper.filterApps(derived.visibleApps, transient.searchQuery)
    } else {
      emptyList()
    }
    val visibleKeys = derived.visibleApps.mapTo(HashSet()) { it.componentKey }
    val validFolders = prefs.folders.mapNotNull { folder ->
      val filteredKeys = folder.appKeys.filter { it in visibleKeys }
      if (filteredKeys.isEmpty() && folder.appKeys.isNotEmpty()) null
      else folder.copy(appKeys = filteredKeys)
    }
    val pinnedHomeFolders = validFolders.filter { it.pinToHome }
    val focusRemainingMs = prefs.focusSessionEndEpochMs - transient.nowEpochMs
    val activeFocusMinutesLeft = if (focusRemainingMs > 0L) {
      ((focusRemainingMs + 59_999L) / 60_000L).toInt().coerceAtLeast(1)
    } else {
      0
    }

    LauncherUiState(
      isLoading = derived.loading,
      allApps = derived.allApps,
      visibleApps = derived.visibleApps,
      sections = derived.sections,
      favoriteApps = derived.favoriteApps,
      recentApps = derived.recentApps,
      drawerRows = derived.drawerRows,
      sectionIndexMap = derived.sectionIndexMap,
      homeShortcutApps = derived.homeShortcutApps,
      hiddenApps = derived.hiddenApps,
      searchQuery = transient.searchQuery,
      searchResults = searchResults,
      isDrawerOpen = transient.isDrawerOpen,
      drawerJumpTarget = transient.drawerJumpTarget,
      isSearchActive = transient.isSearchActive,
      showQuickActions = transient.showQuickActions,
      showLockAppPickerDialog = transient.showLockAppPickerDialog,
      showAccessibilityDisclosureDialog = transient.showAccessibilityDisclosureDialog,
      showCallCompatibilityDialog = transient.showCallCompatibilityDialog,
      showMusicAccessDisclosureDialog = transient.showMusicAccessDisclosureDialog,
      showSetupWizard = transient.showSetupWizard,
      setupStep = transient.setupStep,
      showWalkthrough = transient.showWalkthrough,
      walkthroughStep = transient.walkthroughStep,
      activeOverlay = transient.activeOverlay,
      contextMenuApp = transient.contextMenuApp,
      isDefaultLauncher = transient.isDefaultLauncher,
      isAccessibilityLockEnabled = transient.isAccessibilityLockEnabled,
      isMediaListenerEnabled = transient.isMediaListenerEnabled,
      activeMedia = activeMedia,
      linkedLockApp = derived.linkedLockApp,
      suggestedLockApps = derived.suggestedLockApps,
      preferences = prefs,
      wallpaper = wallpaper,
      batterySnapshot = transient.batterySnapshot,
      nextAgendaEvent = transient.nextAgendaEvent,
      hasCalendarPermission = transient.hasCalendarPermission,
      activePopupFolderId = transient.activePopupFolderId,
      folderPickerForApp = transient.folderPickerForApp,
      showQuickNotesDialog = transient.showQuickNotesDialog,
      focusPauseRequest = transient.focusPauseRequest,
      activeFocusMinutesLeft = activeFocusMinutesLeft,
      pinnedHomeFolders = pinnedHomeFolders,
      drawerFolders = validFolders,
      statusMessage = transient.statusMessage
    )
  }.stateIn(
    scope = viewModelScope,
    started = SharingStarted.Eagerly,
    initialValue = LauncherUiState()
  )

  init {
    appRepository.startObserving()
    // Keep Battery Saver receiver registered for the ViewModel lifetime (rare broadcast) so opening
    // and closing Recent Apps never executes blocking AMS register/unregister Binder IPCs on UI thread.
    registerBatterySaverReceiver()
    GlissMediaListenerService.connectionListener = { connected ->
      if (connected) {
        refreshSystemStatus(force = true)
      }
    }
    refreshSystemStatus(force = true)

    // Bind active MediaSession listeners strictly while Gliss is foregrounded on Home (never inside App Drawer).
    viewModelScope.launch {
      combine(
        isForegroundFlow,
        transientState.map { it.isDrawerOpen }.distinctUntilChanged(),
        effectivePreferences.map { it.musicBannerEnabled }.distinctUntilChanged(),
        transientState.map { it.isMediaListenerEnabled }.distinctUntilChanged()
      ) { foreground, drawerOpen, bannerEnabled, listenerEnabled ->
        foreground && !drawerOpen && bannerEnabled && listenerEnabled
      }.distinctUntilChanged().collect { shouldListen ->
        mediaController.setActive(shouldListen)
      }
    }

    // Gentle foreground-only minute clock check for active Focus Session countdown (stops when idle).
    viewModelScope.launch {
      combine(
        isForegroundFlow,
        effectivePreferences.map { it.focusSessionEndEpochMs }.distinctUntilChanged()
      ) { foreground, endEpochMs ->
        foreground to endEpochMs
      }.collectLatest { (foreground, endEpochMs) ->
        focusTickJob?.cancel()
        if (!foreground || endEpochMs <= 0L) return@collectLatest
        transientState.update { it.copy(nowEpochMs = System.currentTimeMillis()) }
        focusTickJob = viewModelScope.launch {
          while (true) {
            val now = System.currentTimeMillis()
            if (now >= endEpochMs) {
              val durationMin = uiState.value.preferences.focusSessionDurationMinutes
              preferencesRepository.endFocusSession(recordCompletedMinutes = durationMin)
              transientState.update {
                it.copy(
                  nowEpochMs = now,
                  statusMessage = if (durationMin > 0) "Focus session complete (${durationMin}m)" else null
                )
              }
              break
            }
            transientState.update { it.copy(nowEpochMs = now) }
            delay(30_000L)
          }
        }
      }
    }

    viewModelScope.launch {
      val firstPrefs = preferencesRepository.preferences.first()
      if (!firstPrefs.setupCompleted) {
        transientState.update { it.copy(showSetupWizard = true, setupStep = 0) }
      }
    }

    viewModelScope.launch {
      val (apps, prefs) = combine(appRepository.apps, preferencesRepository.preferences) { a, p ->
        a to p
      }.first { (a, p) -> p.favoritesSeeded || a.isNotEmpty() }

      if (!prefs.favoritesSeeded && apps.isNotEmpty()) {
        val seeded = pickInitialFavorites(apps, prefs.homeShortcutLimit)
        preferencesRepository.updateFavorites(seeded, markSeeded = true)
      }
    }

    viewModelScope.launch {
      effectivePreferences
        .map { prefs ->
          WallpaperKey(
            path = prefs.customWallpaperPath,
            useSystemWallpaper = prefs.useSystemWallpaper,
            grayscale = prefs.grayscaleWallpaper,
            blur = prefs.drawerBlurIntensity,
            lowEffects = prefs.effectiveLowEffects
          )
        }
        .distinctUntilChanged()
        .collectLatest { key ->
          if (key.useSystemWallpaper) {
            wallpaperState.value = ProcessedWallpaper(
              homeBitmap = null,
              drawerBlurredBitmap = null,
              isTopBright = false
            )
          } else {
            val processed = wallpaperProcessor.loadProcessedWallpaper(
              customPath = key.path,
              grayscale = key.grayscale,
              blurIntensity = key.blur,
              lowEffectsMode = key.lowEffects
            )
            wallpaperState.value = processed
          }
        }
    }

    // Auto-detect & persist Lock Screen app on startup and whenever packages are installed/uninstalled
    viewModelScope.launch {
      combine(
        appRepository.apps,
        appRepository.isLoading,
        preferencesRepository.preferences
          .map { it.lockAppComponentKey }
          .distinctUntilChanged(),
        userManuallyUnlinkedLockApp
      ) { allApps, loading, persistedKey, manuallyUnlinked ->
        LockAppSyncInput(allApps, loading, persistedKey, manuallyUnlinked)
      }.collect { (allApps, loading, persistedKey, manuallyUnlinked) ->
        if (loading || allApps.isEmpty()) return@collect

        val currentKeys = allApps.map { it.componentKey }.toSet()
        val newlyInstalled = if (knownInstalledComponentKeys.isEmpty()) {
          emptyList()
        } else {
          allApps.filter { it.componentKey !in knownInstalledComponentKeys }
        }
        knownInstalledComponentKeys = currentKeys

        var effectivelyUnlinked = manuallyUnlinked
        if (effectivelyUnlinked && newlyInstalled.isNotEmpty() &&
          LockScreenAppHelper.pickAutoLinkCandidate(newlyInstalled) != null
        ) {
          effectivelyUnlinked = false
          userManuallyUnlinkedLockApp.value = false
        }

        val resolvedExplicit = LockScreenAppHelper.resolveLinkedApp(persistedKey, allApps)
        if (persistedKey != null && resolvedExplicit == null) {
          // Previously linked Lock Screen app was uninstalled: seamlessly relink another or fall back to Settings
          val replacement = LockScreenAppHelper.pickAutoLinkCandidate(allApps)
          preferencesRepository.setLockAppComponentKey(replacement?.componentKey)
        } else if (persistedKey == null && !effectivelyUnlinked) {
          val candidate = LockScreenAppHelper.pickAutoLinkCandidate(allApps)
          if (candidate != null) {
            preferencesRepository.setLockAppComponentKey(candidate.componentKey)
          }
        }
      }
    }

    // Foreground-only, featherlight icon prewarm in Balanced mode:
    // - Never runs while user is in another app, Battery Saver / Eco is active, or screen pauses.
    // - Delays 1.6s after Home settles and caps at 16 icons on a 2-thread IO pool so it never competes with calls or animations.
    viewModelScope.launch {
      combine(
        derivedAppsFlow.map { it.homeShortcutApps to it.visibleApps }.distinctUntilChanged(),
        effectivePreferences
          .map { it.iconStyle to it.isEcoMode }
          .distinctUntilChanged(),
        isForegroundFlow
      ) { (homeApps, visibleApps), (style, ecoMode), foreground ->
        PrewarmInput(homeApps, visibleApps, style, ecoMode, foreground)
      }.collectLatest { input ->
        iconCache.setLowMemoryCap(input.ecoMode)
        if (!input.foreground || input.ecoMode || input.visibleApps.isEmpty()) return@collectLatest
        delay(1_600L)
        if (!isForegroundFlow.value) return@collectLatest
        val prioritized = LinkedHashMap<String, AppInfo>(20)
        for (app in input.homeApps) prioritized[app.componentKey] = app
        for (app in input.visibleApps) {
          if (prioritized.size >= 16) break
          prioritized[app.componentKey] = app
        }
        iconCache.prewarm(prioritized.values.toList(), input.style, maxCount = 16)
      }
    }
  }

  private data class PrewarmInput(
    val homeApps: List<AppInfo>,
    val visibleApps: List<AppInfo>,
    val style: IconStyle,
    val ecoMode: Boolean,
    val foreground: Boolean
  )

  private data class LockAppSyncInput(
    val allApps: List<AppInfo>,
    val loading: Boolean,
    val persistedKey: String?,
    val manuallyUnlinked: Boolean
  )

  private data class WallpaperKey(
    val path: String?,
    val useSystemWallpaper: Boolean,
    val grayscale: Boolean,
    val blur: Float,
    val lowEffects: Boolean
  )

  private fun pickInitialFavorites(apps: List<AppInfo>, limit: Int): List<String> {
    val priorityHints = listOf(
      "dialer", "phone", "contacts",
      "messaging", "messages", "mms",
      "camera",
      "chrome", "browser",
      "gallery", "photos",
      "settings",
      "calendar", "clock"
    )
    val chosen = LinkedHashSet<String>()
    for (hint in priorityHints) {
      if (chosen.size >= limit) break
      val match = apps.firstOrNull { app ->
        app.componentKey !in chosen &&
          (app.packageName.contains(hint, ignoreCase = true) ||
            app.label.contains(hint, ignoreCase = true))
      }
      if (match != null) chosen.add(match.componentKey)
    }
    for (app in apps) {
      if (chosen.size >= limit) break
      chosen.add(app.componentKey)
    }
    return chosen.toList()
  }

  fun onAppStart() {
    isForegroundFlow.value = true
    appRepository.setForeground(true)
    val currentLocaleTag = java.util.Locale.getDefault().toLanguageTag()
    if (currentLocaleTag != lastObservedLocaleTag) {
      lastObservedLocaleTag = currentLocaleTag
      mediaController.clearAppLabelCache()
      appRepository.refreshApps()
    }
    registerBatteryStatusReceiver()
    refreshAgendaIfOptedIn()
    transientState.update { it.copy(nowEpochMs = System.currentTimeMillis()) }
    // Package/locale receivers stay registered for the ViewModel's lifetime, so returning Home doesn't need a
    // full PackageManager re-query each time; this is only a slow safety net for events missed while frozen.
    appRepository.refreshIfNeeded(minIntervalMs = APP_LIST_SAFETY_REFRESH_MS)
  }

  fun onAppPause() {
    // Immediately cancel any background icon prewarming the moment Recents or another app opens
    // so zero worker threads compete with SystemUI's Recents transition frames.
    isForegroundFlow.value = false
  }

  fun onAppStop() {
    isForegroundFlow.value = false
    appRepository.setForeground(false)
    unregisterBatteryStatusReceiver()
  }

  fun onTrimMemory(level: Int) {
    // Keep pre-warmed icons & wallpaper bitmaps alive across normal app-switches and Recents
    // (TRIM_MEMORY_UI_HIDDEN=20 / TRIM_MEMORY_BACKGROUND=40); only evict under real memory pressure.
    @Suppress("DEPRECATION")
    val isModeratePressure = level >= ComponentCallbacks2.TRIM_MEMORY_MODERATE ||
      level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL
    @Suppress("DEPRECATION")
    val isCriticalPressure = level >= ComponentCallbacks2.TRIM_MEMORY_COMPLETE ||
      level == ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL

    if (isModeratePressure) {
      iconCache.trimForMemoryPressure()
      mediaController.clearArtworkCache()
    }
    if (isCriticalPressure) {
      wallpaperProcessor.trimCache()
    }
  }

  private fun readSystemBatterySaver(): Boolean =
    runCatching { powerManager?.isPowerSaveMode == true }.getOrDefault(false)

  private fun registerBatterySaverReceiver() {
    systemBatterySaver.value = readSystemBatterySaver()
    if (batterySaverReceiverRegistered) return
    val ok = runCatching {
      ContextCompat.registerReceiver(
        appContext,
        batterySaverReceiver,
        IntentFilter(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED),
        ContextCompat.RECEIVER_NOT_EXPORTED
      )
    }.isSuccess
    batterySaverReceiverRegistered = ok
  }

  private fun unregisterBatterySaverReceiver() {
    if (!batterySaverReceiverRegistered) return
    batterySaverReceiverRegistered = false
    runCatching { appContext.unregisterReceiver(batterySaverReceiver) }
  }

  private fun registerBatteryStatusReceiver() {
    if (batteryStatusReceiverRegistered) return
    val sticky = runCatching {
      ContextCompat.registerReceiver(
        appContext,
        batteryStatusReceiver,
        IntentFilter(Intent.ACTION_BATTERY_CHANGED),
        ContextCompat.RECEIVER_NOT_EXPORTED
      )
    }.getOrNull()
    batteryStatusReceiverRegistered = true
    if (sticky != null) {
      val snapshot = BatteryStatusHelper.readSnapshot(sticky)
      transientState.update { it.copy(batterySnapshot = snapshot) }
    }
  }

  private fun unregisterBatteryStatusReceiver() {
    if (!batteryStatusReceiverRegistered) return
    batteryStatusReceiverRegistered = false
    runCatching { appContext.unregisterReceiver(batteryStatusReceiver) }
  }

  private fun refreshAgendaIfOptedIn() {
    viewModelScope.launch(Dispatchers.IO) {
      val hasPerm = AgendaCalendarHelper.hasCalendarPermission(appContext)
      val prefs = preferencesRepository.preferences.first()
      val nextEvent = if (hasPerm && prefs.showMicroWidgets && prefs.agendaCalendarOptIn && prefs.microWidgetAgendaEnabled) {
        AgendaCalendarHelper.loadNextEvent(appContext)
      } else {
        null
      }
      transientState.update {
        if (it.hasCalendarPermission == hasPerm && it.nextAgendaEvent == nextEvent) it
        else it.copy(hasCalendarPermission = hasPerm, nextAgendaEvent = nextEvent)
      }
    }
  }

  fun refreshSystemStatus(knownDefaultLauncher: Boolean? = null, force: Boolean = false) {
    val now = android.os.SystemClock.elapsedRealtime()
    val currentDefault = transientState.value.isDefaultLauncher
    if (!force &&
      knownDefaultLauncher != null &&
      knownDefaultLauncher == currentDefault &&
      lastStatusRefreshElapsedMs > 0L &&
      now - lastStatusRefreshElapsedMs < STATUS_REFRESH_COOLDOWN_MS
    ) {
      return
    }
    lastStatusRefreshElapsedMs = now
    // Offload AccessibilityManager + RoleManager + Calendar permission checks to Dispatchers.IO
    // so resuming Home or returning from calls/Recents never stalls the UI thread.
    viewModelScope.launch(Dispatchers.IO) {
      val isDefault = knownDefaultLauncher ?: DefaultLauncherHelper.isDefaultLauncher(appContext)
      val accessibilityEnabled = GlissLockAccessibilityService.isServiceEnabled(appContext)
      val mediaListenerEnabled = GlissMediaListenerService.isListenerEnabled(appContext)
      val hasCalPerm = AgendaCalendarHelper.hasCalendarPermission(appContext)
      val prefs = preferencesRepository.preferences.first()
      val nextEvent = if (hasCalPerm && prefs.showMicroWidgets && prefs.agendaCalendarOptIn && prefs.microWidgetAgendaEnabled) {
        AgendaCalendarHelper.loadNextEvent(appContext)
      } else {
        null
      }
      val current = transientState.value
      if (current.isDefaultLauncher != isDefault ||
        current.isAccessibilityLockEnabled != accessibilityEnabled ||
        current.isMediaListenerEnabled != mediaListenerEnabled ||
        current.hasCalendarPermission != hasCalPerm ||
        current.nextAgendaEvent != nextEvent
      ) {
        transientState.update {
          it.copy(
            isDefaultLauncher = isDefault,
            isAccessibilityLockEnabled = accessibilityEnabled,
            isMediaListenerEnabled = mediaListenerEnabled,
            hasCalendarPermission = hasCalPerm,
            nextAgendaEvent = nextEvent
          )
        }
      }
      if (accessibilityEnabled) {
        if (prefs.accessibilityLockDeclined) {
          preferencesRepository.setAccessibilityLockDeclined(false)
        }
      }
    }
  }

  fun onHomeIntentReceived() {
    transientState.update {
      it.copy(
        isDrawerOpen = false,
        drawerJumpTarget = null,
        isSearchActive = false,
        searchQuery = "",
        showQuickActions = false,
        showLockAppPickerDialog = false,
        showAccessibilityDisclosureDialog = false,
        showCallCompatibilityDialog = false,
        showMusicAccessDisclosureDialog = false,
        launchLockAppAfterPick = false,
        showWalkthrough = false,
        activeOverlay = LauncherOverlay.NONE,
        overlayReturnTo = LauncherOverlay.NONE,
        contextMenuApp = null,
        activePopupFolderId = null,
        folderPickerForApp = null,
        showQuickNotesDialog = false,
        focusPauseRequest = null,
        statusMessage = null
      )
    }
  }

  fun openDrawer(withSearch: Boolean = false, jumpToSection: String? = null) {
    transientState.update {
      it.copy(
        isDrawerOpen = true,
        drawerJumpTarget = jumpToSection,
        isSearchActive = withSearch,
        searchQuery = if (withSearch) it.searchQuery else "",
        showQuickActions = false,
        activeOverlay = LauncherOverlay.NONE,
        overlayReturnTo = LauncherOverlay.NONE,
        contextMenuApp = null
      )
    }
  }

  fun updateDrawerJumpTarget(sectionKey: String?) {
    if (transientState.value.drawerJumpTarget == sectionKey) return
    transientState.update { it.copy(drawerJumpTarget = sectionKey) }
  }

  fun emitDrawerJump(sectionKey: String) {
    _drawerJumpEvents.tryEmit(sectionKey)
  }

  fun emitDrawerContinuousScrub(continuousIndex: Float) {
    _drawerContinuousScrubEvents.tryEmit(continuousIndex)
  }

  fun closeDrawer() {
    transientState.update {
      it.copy(
        isDrawerOpen = false,
        drawerJumpTarget = null,
        isSearchActive = false,
        searchQuery = "",
        contextMenuApp = null
      )
    }
  }

  fun setSearchActive(active: Boolean) {
    transientState.update {
      it.copy(
        isSearchActive = active,
        searchQuery = if (active) it.searchQuery else ""
      )
    }
  }

  fun updateSearchQuery(query: String) {
    transientState.update { it.copy(searchQuery = query) }
  }

  fun onHomePowerButtonTap(context: Context = appContext) {
    val state = uiState.value
    when (state.preferences.quickActionMode) {
      QuickActionMode.LOCK_SCREEN -> {
        val accessibilityEnabled = GlissLockAccessibilityService.isServiceEnabled(context)
        if (accessibilityEnabled != state.isAccessibilityLockEnabled) {
          transientState.update { it.copy(isAccessibilityLockEnabled = accessibilityEnabled) }
        }
        val showSettingsFallback = state.linkedLockApp == null &&
          !accessibilityEnabled &&
          state.preferences.accessibilityLockDeclined
        if (showSettingsFallback) {
          // User previously declined Accessibility Service and has no installed Lock Screen app -> open Gliss Preferences
          openOverlay(LauncherOverlay.SETTINGS)
        } else {
          triggerScreenLock(context)
        }
      }
      QuickActionMode.QUICK_PANEL -> toggleQuickActions(true)
      QuickActionMode.DIRECT_SEARCH -> openDrawer(withSearch = true)
      QuickActionMode.DIRECT_LIBRARY -> openDrawer(withSearch = false)
      QuickActionMode.LOCK_SETTINGS -> openLockScreenSettings(context)
    }
  }

  fun triggerScreenLock(context: Context = appContext) {
    val state = uiState.value

    // Tier 1: Prefer an installed or explicitly linked Lock Screen app (zero Accessibility permission required)
    val linked = state.linkedLockApp
    if (linked != null) {
      val launched = appRepository.launchApp(linked, context)
      transientState.update {
        it.copy(
          showQuickActions = false,
          showLockAppPickerDialog = !launched,
          launchLockAppAfterPick = !launched,
          contextMenuApp = null,
          statusMessage = if (launched) null else "${linked.label} unavailable — link another Lock Screen app"
        )
      }
      return
    }

    val autoCandidate = if (!userManuallyUnlinkedLockApp.value) {
      LockScreenAppHelper.pickAutoLinkCandidate(state.allApps)
    } else {
      null
    }
    if (autoCandidate != null && appRepository.launchApp(autoCandidate, context)) {
      viewModelScope.launch {
        preferencesRepository.setLockAppComponentKey(autoCandidate.componentKey)
      }
      transientState.update {
        it.copy(
          showQuickActions = false,
          showLockAppPickerDialog = false,
          launchLockAppAfterPick = false,
          contextMenuApp = null,
          statusMessage = "Linked to ${autoCandidate.label}"
        )
      }
      return
    }

    // Tier 2: Use Gliss's narrowly scoped Accessibility Service (GLOBAL_ACTION_LOCK_SCREEN, Android 9+)
    val accessibilityEnabled = GlissLockAccessibilityService.isServiceEnabled(context)
    if (accessibilityEnabled != state.isAccessibilityLockEnabled) {
      transientState.update { it.copy(isAccessibilityLockEnabled = accessibilityEnabled) }
    }
    if (accessibilityEnabled) {
      if (GlissLockAccessibilityService.lockScreenNow()) {
        transientState.update {
          it.copy(
            showQuickActions = false,
            showAccessibilityDisclosureDialog = false,
            contextMenuApp = null,
            statusMessage = null
          )
        }
        return
      }
      // Service enabled in settings but not yet bound or Android < 9
      transientState.update {
        it.copy(
          showQuickActions = false,
          contextMenuApp = null,
          statusMessage = if (GlissLockAccessibilityService.isSupportedOnDevice) {
            "Toggle Gliss One-Tap Screen Lock off & on in Accessibility Settings"
          } else {
            "One-tap Accessibility lock requires Android 9 or newer — link a Lock app instead"
          }
        )
      }
      if (!GlissLockAccessibilityService.isSupportedOnDevice) {
        openLockAppPicker(launchAfterPick = true)
      }
      return
    }

    // Tier 2b: Ask for Accessibility Service via Play-compliant Prominent Disclosure
    if (GlissLockAccessibilityService.isSupportedOnDevice) {
      transientState.update {
        it.copy(
          showQuickActions = false,
          showAccessibilityDisclosureDialog = true,
          contextMenuApp = null
        )
      }
    } else {
      openLockAppPicker(launchAfterPick = true)
    }
  }

  fun openAccessibilityLockSetup(context: Context = appContext) {
    val enabled = GlissLockAccessibilityService.isServiceEnabled(context)
    transientState.update { it.copy(isAccessibilityLockEnabled = enabled) }
    if (enabled) {
      val opened = runCatching {
        context.startActivity(GlissLockAccessibilityService.createAccessibilitySettingsIntent(context))
      }.isSuccess
      if (!opened) {
        transientState.update { it.copy(statusMessage = "Accessibility Settings unavailable.") }
      }
    } else {
      transientState.update {
        it.copy(
          showQuickActions = false,
          showAccessibilityDisclosureDialog = true,
          contextMenuApp = null
        )
      }
    }
  }

  fun acceptAccessibilityDisclosure(context: Context = appContext) {
    transientState.update { it.copy(showAccessibilityDisclosureDialog = false) }
    viewModelScope.launch {
      preferencesRepository.setAccessibilityLockDeclined(false)
    }
    val opened = runCatching {
      context.startActivity(GlissLockAccessibilityService.createAccessibilitySettingsIntent(context))
    }.isSuccess
    if (!opened) {
      transientState.update { it.copy(statusMessage = "Could not open Android Accessibility Settings.") }
    } else {
      transientState.update {
        it.copy(statusMessage = "Find \"Gliss One-Tap Screen Lock\" and turn it ON")
      }
    }
  }

  fun openOwnAppInfo(context: Context = appContext) {
    if (!SystemActionsHelper.openAppInfo(context, context.packageName)) {
      transientState.update { it.copy(statusMessage = "App Info unavailable.") }
    }
  }

  fun declineAccessibilityDisclosure() {
    transientState.update {
      it.copy(
        showAccessibilityDisclosureDialog = false,
        statusMessage = "Bottom button switched to Preferences · Hold for Quick Actions"
      )
    }
    viewModelScope.launch {
      preferencesRepository.setAccessibilityLockDeclined(true)
    }
  }

  fun openLockAppPicker(launchAfterPick: Boolean = false) {
    transientState.update {
      it.copy(
        showQuickActions = false,
        showLockAppPickerDialog = true,
        launchLockAppAfterPick = launchAfterPick,
        contextMenuApp = null
      )
    }
  }

  fun dismissLockAppPicker() {
    transientState.update {
      it.copy(
        showLockAppPickerDialog = false,
        launchLockAppAfterPick = false
      )
    }
  }

  fun selectLockScreenApp(app: AppInfo, context: Context = appContext) {
    val shouldLaunch = transientState.value.launchLockAppAfterPick
    userManuallyUnlinkedLockApp.value = false
    transientState.update {
      it.copy(
        showLockAppPickerDialog = false,
        launchLockAppAfterPick = false
      )
    }
    viewModelScope.launch {
      preferencesRepository.setLockAppComponentKey(app.componentKey)
    }
    if (shouldLaunch) {
      val launched = appRepository.launchApp(app, context)
      if (!launched) {
        transientState.update {
          it.copy(statusMessage = "${app.label} is unavailable.")
        }
      }
    } else {
      transientState.update {
        it.copy(statusMessage = "Lock button linked to ${app.label}")
      }
    }
  }

  fun clearLockScreenApp() {
    userManuallyUnlinkedLockApp.value = true
    val state = uiState.value
    val status = when {
      state.isAccessibilityLockEnabled -> "Lock app unlinked — Gliss Accessibility Lock active"
      state.preferences.accessibilityLockDeclined -> "Lock app unlinked — bottom button opens Preferences"
      else -> "Lock app unlinked — tap Power to enable Accessibility Lock"
    }
    transientState.update {
      it.copy(
        showLockAppPickerDialog = false,
        launchLockAppAfterPick = false,
        statusMessage = status
      )
    }
    viewModelScope.launch {
      preferencesRepository.setLockAppComponentKey(null)
    }
  }

  fun openClockApp() {
    if (!SystemActionsHelper.openClockApp(appContext)) {
      transientState.update { it.copy(statusMessage = "No Clock app found.") }
    }
  }

  fun openCalendarApp() {
    if (!SystemActionsHelper.openCalendarApp(appContext)) {
      transientState.update { it.copy(statusMessage = "No Calendar app found.") }
    }
  }

  fun toggleQuickActions(show: Boolean) {
    transientState.update {
      it.copy(showQuickActions = show, contextMenuApp = null)
    }
    if (show && !uiState.value.preferences.quickActionsDiscovered) {
      markQuickActionsDiscovered()
    }
  }

  fun openOverlay(overlay: LauncherOverlay) {
    transientState.update {
      it.copy(
        activeOverlay = overlay,
        overlayReturnTo = if (it.activeOverlay == LauncherOverlay.SETTINGS && overlay != LauncherOverlay.SETTINGS) {
          LauncherOverlay.SETTINGS
        } else {
          LauncherOverlay.NONE
        },
        showQuickActions = false,
        contextMenuApp = null
      )
    }
    if (overlay == LauncherOverlay.SETTINGS && !uiState.value.preferences.quickActionsDiscovered) {
      markQuickActionsDiscovered()
    }
  }

  fun dismissQuickActionsHint() {
    markQuickActionsDiscovered()
  }

  private fun markQuickActionsDiscovered() {
    viewModelScope.launch {
      preferencesRepository.setQuickActionsDiscovered(true)
    }
  }

  fun closeOverlay() {
    transientState.update {
      it.copy(activeOverlay = it.overlayReturnTo, overlayReturnTo = LauncherOverlay.NONE)
    }
  }

  fun openContextMenu(app: AppInfo) {
    transientState.update { it.copy(contextMenuApp = app, showQuickActions = false) }
  }

  fun closeContextMenu() {
    transientState.update { it.copy(contextMenuApp = null) }
  }

  fun startSetupWizard(initialStep: Int = 0) {
    transientState.update {
      it.copy(
        isDrawerOpen = false,
        drawerJumpTarget = null,
        isSearchActive = false,
        showQuickActions = false,
        showWalkthrough = false,
        activeOverlay = LauncherOverlay.NONE,
        overlayReturnTo = LauncherOverlay.NONE,
        contextMenuApp = null,
        showSetupWizard = true,
        setupStep = initialStep.coerceIn(0, 3)
      )
    }
  }

  fun setSetupStep(step: Int) {
    transientState.update { it.copy(setupStep = step.coerceIn(0, 3)) }
  }

  fun finishSetupWizard(startTourAfter: Boolean = false, skipped: Boolean = false) {
    transientState.update {
      it.copy(
        showSetupWizard = false,
        setupStep = 0,
        showWalkthrough = startTourAfter,
        walkthroughStep = 0,
        statusMessage = if (skipped) "You can re-open Setup anytime in Preferences" else null
      )
    }
    viewModelScope.launch {
      preferencesRepository.setSetupCompleted(true)
    }
  }

  fun startWalkthrough(initialStep: Int = 0) {
    transientState.update {
      it.copy(
        isDrawerOpen = false,
        drawerJumpTarget = null,
        isSearchActive = false,
        showQuickActions = false,
        showSetupWizard = false,
        activeOverlay = LauncherOverlay.NONE,
        overlayReturnTo = LauncherOverlay.NONE,
        contextMenuApp = null,
        showWalkthrough = true,
        walkthroughStep = initialStep.coerceIn(0, 4)
      )
    }
  }

  fun setWalkthroughStep(step: Int) {
    transientState.update { it.copy(walkthroughStep = step.coerceIn(0, 4)) }
  }

  fun finishWalkthrough() {
    transientState.update { it.copy(showWalkthrough = false, walkthroughStep = 0) }
    viewModelScope.launch {
      preferencesRepository.setWalkthroughCompleted(true)
    }
  }

  fun launchApp(app: AppInfo, context: Context = appContext) {
    val prefs = uiState.value.preferences
    val now = System.currentTimeMillis()
    val isGuarded = app.componentKey in prefs.guardedAppKeys && !isEssentialPhoneApp(app)
    val graceUntil = graceUntilByApp[app.componentKey] ?: 0L
    if (isGuarded && now >= graceUntil) {
      val openedToday = prefs.dailyMindfulStats.opensByApp[app.componentKey] ?: 0
      val focusActive = prefs.focusSessionEndEpochMs > now
      transientState.update {
        it.copy(
          activePopupFolderId = null,
          contextMenuApp = null,
          focusPauseRequest = FocusPauseRequest(
            appComponentKey = app.componentKey,
            appLabel = app.label,
            appPackageName = app.packageName,
            opensToday = openedToday,
            isFocusSessionActive = focusActive
          )
        )
      }
      return
    }
    launchAppDirectly(app, context)
  }

  private fun isEssentialPhoneApp(app: AppInfo): Boolean {
    val pkg = app.packageName.lowercase(java.util.Locale.ROOT)
    return pkg.contains("dialer") || pkg.contains("telecom") || pkg.contains("phone") || pkg.contains("contacts")
  }

  private fun launchAppDirectly(app: AppInfo, context: Context) {
    val launched = appRepository.launchApp(app, context)
    if (launched) {
      // Defer DataStore persistence slightly on IO so disk I/O & state rebuild never contend
      // with Android's foreground app launch transition.
      viewModelScope.launch(Dispatchers.IO) {
        delay(550L)
        preferencesRepository.recordRecentLaunch(app.componentKey)
      }
    } else {
      transientState.update {
        it.copy(statusMessage = "${app.label} is unavailable.")
      }
    }
  }

  fun returnToCalmFromFocusPause() {
    transientState.update { it.copy(focusPauseRequest = null) }
    viewModelScope.launch(Dispatchers.IO) {
      preferencesRepository.recordPauseHonored()
    }
  }

  fun proceedAfterFocusPause(context: Context = appContext) {
    val req = transientState.value.focusPauseRequest ?: return
    val graceMinutes = uiState.value.preferences.focusGraceMinutes
    graceUntilByApp[req.appComponentKey] = System.currentTimeMillis() + graceMinutes * 60_000L
    transientState.update { it.copy(focusPauseRequest = null) }
    val targetApp = uiState.value.allApps.firstOrNull { it.componentKey == req.appComponentKey }
    if (targetApp != null) {
      launchAppDirectly(targetApp, context)
    }
    viewModelScope.launch(Dispatchers.IO) {
      preferencesRepository.recordGuardedAppOpen(req.appComponentKey)
    }
  }

  fun openCallCompatibilityDialog() {
    transientState.update {
      it.copy(showCallCompatibilityDialog = true)
    }
  }

  fun dismissCallCompatibilityDialog() {
    transientState.update { it.copy(showCallCompatibilityDialog = false) }
  }

  fun openCallAppNotificationSettings(context: Context = appContext, packageName: String) {
    if (!CallCompatibilityHelper.openAppNotificationSettings(context, packageName)) {
      transientState.update { it.copy(statusMessage = "Notification settings unavailable.") }
    }
  }

  fun openCallAppFullScreenSettings(context: Context = appContext, packageName: String) {
    if (!CallCompatibilityHelper.openFullScreenOrNotificationSettings(context, packageName)) {
      transientState.update { it.copy(statusMessage = "Full-screen alert settings unavailable.") }
    }
  }

  fun openPackageAppInfo(context: Context = appContext, packageName: String) {
    if (!CallCompatibilityHelper.openAppInfoSettings(context, packageName)) {
      transientState.update { it.copy(statusMessage = "App Info unavailable.") }
    }
  }

  fun clearStatusMessage() {
    transientState.update { it.copy(statusMessage = null) }
  }

  // Read-modify-write happens inside a single DataStore transaction, so rapid taps can never drop an update
  // (previously these read uiState.value, which can be stale between emissions or while unsubscribed).
  fun toggleFavorite(app: AppInfo) {
    closeContextMenu()
    viewModelScope.launch { preferencesRepository.toggleFavorite(app.componentKey) }
  }

  fun moveFavorite(componentKey: String, delta: Int) {
    viewModelScope.launch {
      // Step over favorites whose app is no longer installed so every move visibly reorders the dock
      val installedKeys = appRepository.apps.value.mapTo(HashSet()) { it.componentKey }
      val uninstalledFavorites = preferencesRepository.preferences.first().favoriteKeys
        .filterNotTo(HashSet()) { it in installedKeys }
      preferencesRepository.moveFavorite(componentKey, delta, skipKeys = uninstalledFavorites)
    }
  }

  fun toggleHideApp(app: AppInfo) {
    closeContextMenu()
    viewModelScope.launch { preferencesRepository.toggleHidden(app.componentKey) }
  }

  fun openAppInfo(app: AppInfo) {
    SystemActionsHelper.openAppInfo(appContext, app.packageName)
    closeContextMenu()
  }

  fun requestUninstall(app: AppInfo) {
    SystemActionsHelper.requestUninstall(appContext, app.packageName)
    closeContextMenu()
  }

  fun openDeviceSettings() {
    SystemActionsHelper.openDeviceSettings(appContext)
    toggleQuickActions(false)
  }

  fun openLockScreenSettings(context: Context = appContext) {
    if (!SystemActionsHelper.openLockScreenSettings(context)) {
      transientState.update { it.copy(statusMessage = "Screen lock settings unavailable.") }
    }
    toggleQuickActions(false)
  }

  fun openSystemNavigationSettings(context: Context = appContext) {
    if (!SystemActionsHelper.openSystemNavigationSettings(context)) {
      transientState.update { it.copy(statusMessage = "Navigation settings unavailable.") }
    }
  }

  fun applyPickedWallpaper(uri: Uri) {
    viewModelScope.launch {
      val savedPath = wallpaperProcessor.persistPickedWallpaper(uri)
      if (savedPath != null) {
        preferencesRepository.setUseSystemWallpaper(false)
        preferencesRepository.setCustomWallpaperPath(savedPath)
      } else {
        transientState.update { it.copy(statusMessage = "Could not load selected image.") }
      }
    }
  }

  fun restoreDefaultWallpaper() {
    viewModelScope.launch {
      wallpaperProcessor.clearCustomWallpaperFiles()
      preferencesRepository.setUseSystemWallpaper(false)
      preferencesRepository.setCustomWallpaperPath(null)
    }
  }

  fun setUseSystemWallpaper(enabled: Boolean) {
    viewModelScope.launch { preferencesRepository.setUseSystemWallpaper(enabled) }
  }

  fun syncWallpaperToSystem(context: Context = appContext) {
    val prefs = uiState.value.preferences
    viewModelScope.launch {
      val uri = wallpaperProcessor.exportActiveWallpaperForSystemSync(
        customPath = prefs.customWallpaperPath,
        grayscale = prefs.grayscaleWallpaper,
        darkening = prefs.wallpaperDarkening
      )
      if (uri != null && SystemActionsHelper.launchSystemWallpaperSync(context, uri)) {
        transientState.update {
          it.copy(statusMessage = "Tap Set Wallpaper so Recents matches Gliss seamlessly")
        }
      } else {
        transientState.update {
          it.copy(statusMessage = "Could not launch system wallpaper picker.")
        }
      }
    }
  }

  fun setGrayscaleWallpaper(enabled: Boolean) {
    viewModelScope.launch { preferencesRepository.setGrayscaleWallpaper(enabled) }
  }

  fun setWallpaperDarkening(amount: Float) {
    viewModelScope.launch { preferencesRepository.setWallpaperDarkening(amount) }
  }

  fun setDrawerBlurIntensity(amount: Float) {
    viewModelScope.launch { preferencesRepository.setDrawerBlurIntensity(amount) }
  }

  fun setIconStyle(style: IconStyle) {
    viewModelScope.launch { preferencesRepository.setIconStyle(style) }
  }

  fun setIconSize(size: IconSize) {
    viewModelScope.launch { preferencesRepository.setIconSize(size) }
  }

  fun setTypographyStyle(style: TypographyStyle) {
    viewModelScope.launch { preferencesRepository.setTypographyStyle(style) }
  }

  fun setHomeShortcutLimit(limit: Int) {
    viewModelScope.launch { preferencesRepository.setHomeShortcutLimit(limit) }
  }

  fun setShowClock(visible: Boolean) {
    viewModelScope.launch { preferencesRepository.setShowClock(visible) }
  }

  fun setShowDate(visible: Boolean) {
    viewModelScope.launch { preferencesRepository.setShowDate(visible) }
  }

  fun setShowHomeLabels(visible: Boolean) {
    viewModelScope.launch { preferencesRepository.setShowHomeLabels(visible) }
  }

  fun setShowAlphabetIndex(visible: Boolean) {
    viewModelScope.launch { preferencesRepository.setShowAlphabetIndex(visible) }
  }

  fun setShowLeftHiddenAlphabet(enabled: Boolean) {
    viewModelScope.launch { preferencesRepository.setShowLeftHiddenAlphabet(enabled) }
  }

  fun setAlphabetFocusBlur(preset: AlphabetFocusBlur) {
    viewModelScope.launch { preferencesRepository.setAlphabetFocusBlur(preset) }
  }

  fun setHomeAlphabetVisibility(visibility: HomeAlphabetVisibility) {
    viewModelScope.launch { preferencesRepository.setHomeAlphabetVisibility(visibility) }
  }

  fun setSwipeUpOpensDrawer(enabled: Boolean) {
    viewModelScope.launch { preferencesRepository.setSwipeUpOpensDrawer(enabled) }
  }

  fun setShowDrawerTopSearchBar(visible: Boolean) {
    viewModelScope.launch { preferencesRepository.setShowDrawerTopSearchBar(visible) }
  }

  fun setSearchAutoFocusKeyboard(enabled: Boolean) {
    viewModelScope.launch { preferencesRepository.setSearchAutoFocusKeyboard(enabled) }
  }

  fun setPerformanceProfile(profile: PerformanceProfile) {
    viewModelScope.launch { preferencesRepository.setPerformanceProfile(profile) }
  }

  fun toggleEcoMode() {
    val current = uiState.value.preferences.performanceProfile
    val next = if (current == PerformanceProfile.ECO) PerformanceProfile.BALANCED else PerformanceProfile.ECO
    setPerformanceProfile(next)
  }

  fun setReducedMotion(enabled: Boolean) {
    viewModelScope.launch { preferencesRepository.setReducedMotion(enabled) }
  }

  fun setLowEffectsMode(enabled: Boolean) {
    viewModelScope.launch { preferencesRepository.setLowEffectsMode(enabled) }
  }

  fun setHapticFeedback(enabled: Boolean) {
    viewModelScope.launch { preferencesRepository.setHapticFeedback(enabled) }
  }

  fun setHapticProfile(profile: HapticProfile) {
    viewModelScope.launch { preferencesRepository.setHapticProfile(profile) }
  }

  fun setQuickActionMode(mode: QuickActionMode) {
    viewModelScope.launch { preferencesRepository.setQuickActionMode(mode) }
  }

  // --- Folders ---
  fun saveFolder(folder: AppFolder) {
    viewModelScope.launch { preferencesRepository.saveFolder(folder) }
  }

  fun deleteFolder(folderId: String) {
    if (transientState.value.activePopupFolderId == folderId) {
      transientState.update { it.copy(activePopupFolderId = null) }
    }
    viewModelScope.launch { preferencesRepository.deleteFolder(folderId) }
  }

  fun toggleAppInFolder(folderId: String, appComponentKey: String) {
    viewModelScope.launch { preferencesRepository.toggleAppInFolder(folderId, appComponentKey) }
  }

  fun applySmartFolderSuggestions() {
    viewModelScope.launch {
      val state = uiState.value
      val suggested = SmartFolderSuggester.suggestFolders(state.visibleApps, state.preferences.folders)
      if (suggested.isEmpty()) {
        transientState.update { it.copy(statusMessage = "No new smart groups to add.") }
        return@launch
      }
      suggested.forEach { preferencesRepository.saveFolder(it) }
      transientState.update {
        it.copy(statusMessage = "Added ${suggested.size} smart folder${if (suggested.size == 1) "" else "s"}")
      }
    }
  }

  fun setShowFoldersInDrawer(show: Boolean) {
    viewModelScope.launch { preferencesRepository.setShowFoldersInDrawer(show) }
  }

  fun openPopupFolder(folderId: String) {
    transientState.update { it.copy(activePopupFolderId = folderId, contextMenuApp = null) }
  }

  fun closePopupFolder() {
    transientState.update { it.copy(activePopupFolderId = null) }
  }

  fun openFolderPickerForApp(app: AppInfo) {
    transientState.update { it.copy(folderPickerForApp = app, contextMenuApp = null) }
  }

  fun closeFolderPickerForApp() {
    transientState.update { it.copy(folderPickerForApp = null) }
  }

  // --- Quick Notes ---
  fun openQuickNotes() {
    transientState.update { it.copy(showQuickNotesDialog = true, showQuickActions = false) }
  }

  fun closeQuickNotes() {
    transientState.update { it.copy(showQuickNotesDialog = false) }
  }

  fun saveQuickNote(note: QuickNote) {
    viewModelScope.launch { preferencesRepository.upsertNote(note) }
  }

  fun deleteQuickNote(noteId: String) {
    viewModelScope.launch { preferencesRepository.deleteNote(noteId) }
  }

  // --- Micro-Widgets ---
  fun setShowMicroWidgets(enabled: Boolean) {
    viewModelScope.launch {
      preferencesRepository.setShowMicroWidgets(enabled)
      if (enabled) refreshAgendaIfOptedIn()
      else transientState.update { it.copy(nextAgendaEvent = null) }
    }
  }

  fun setMicroWidgetBatteryEnabled(enabled: Boolean) {
    viewModelScope.launch { preferencesRepository.setMicroWidgetBatteryEnabled(enabled) }
  }

  fun setMicroWidgetAgendaEnabled(enabled: Boolean) {
    viewModelScope.launch { preferencesRepository.setMicroWidgetAgendaEnabled(enabled) }
    if (enabled) refreshAgendaIfOptedIn()
  }

  fun setMicroWidgetNotesEnabled(enabled: Boolean) {
    viewModelScope.launch { preferencesRepository.setMicroWidgetNotesEnabled(enabled) }
  }

  fun onCalendarPermissionResult(granted: Boolean) {
    transientState.update { it.copy(hasCalendarPermission = granted) }
    if (granted) {
      viewModelScope.launch {
        preferencesRepository.setAgendaCalendarOptIn(true)
        refreshAgendaIfOptedIn()
      }
    } else {
      openCalendarApp()
    }
  }

  fun openBatterySettings(context: Context = appContext) {
    if (!BatteryStatusHelper.openBatterySettings(context)) {
      transientState.update { it.copy(statusMessage = "Battery settings unavailable.") }
    }
  }

  // --- Focus Pause & Wellbeing ---
  fun toggleGuardedApp(componentKey: String) {
    closeContextMenu()
    viewModelScope.launch { preferencesRepository.toggleGuardedApp(componentKey) }
  }

  fun setFocusPauseSeconds(seconds: Int) {
    viewModelScope.launch { preferencesRepository.setFocusPauseSeconds(seconds) }
  }

  fun setFocusGraceMinutes(minutes: Int) {
    viewModelScope.launch { preferencesRepository.setFocusGraceMinutes(minutes) }
  }

  fun startFocusSession(durationMinutes: Int) {
    val now = System.currentTimeMillis()
    viewModelScope.launch {
      preferencesRepository.startFocusSession(durationMinutes, now)
      transientState.update {
        it.copy(
          showQuickActions = false,
          nowEpochMs = now,
          statusMessage = "Focus session started · ${durationMinutes}m"
        )
      }
    }
  }

  fun endFocusSession() {
    val prefs = uiState.value.preferences
    val elapsedMin = if (prefs.focusSessionEndEpochMs > 0L && prefs.focusSessionDurationMinutes > 0) {
      val remainingMs = (prefs.focusSessionEndEpochMs - System.currentTimeMillis()).coerceAtLeast(0L)
      val done = prefs.focusSessionDurationMinutes - ((remainingMs + 59_999L) / 60_000L).toInt()
      done.coerceAtLeast(0)
    } else 0
    viewModelScope.launch {
      preferencesRepository.endFocusSession(recordCompletedMinutes = elapsedMin)
      transientState.update {
        it.copy(
          showQuickActions = false,
          statusMessage = if (elapsedMin > 0) "Focus ended · ${elapsedMin}m logged" else "Focus ended"
        )
      }
    }
  }

  fun toggleFocusSessionQuickAction() {
    if (uiState.value.activeFocusMinutesLeft > 0) endFocusSession() else startFocusSession(25)
  }

  fun setMusicBannerEnabled(enabled: Boolean) {
    viewModelScope.launch { preferencesRepository.setMusicBannerEnabled(enabled) }
    if (!enabled) {
      mediaController.setActive(false)
    }
  }

  fun setMusicBannerShowWhenPaused(enabled: Boolean) {
    viewModelScope.launch { preferencesRepository.setMusicBannerShowWhenPaused(enabled) }
  }

  fun setMusicBannerAccentGlow(enabled: Boolean) {
    viewModelScope.launch { preferencesRepository.setMusicBannerAccentGlow(enabled) }
  }

  fun openMusicAccessSetup(context: Context = appContext) {
    val enabled = GlissMediaListenerService.isListenerEnabled(context)
    transientState.update { it.copy(isMediaListenerEnabled = enabled) }
    if (enabled) {
      val opened = runCatching {
        context.startActivity(GlissMediaListenerService.createNotificationListenerSettingsIntent(context))
      }.isSuccess
      if (!opened) {
        transientState.update { it.copy(statusMessage = "Notification Access settings unavailable.") }
      }
    } else {
      transientState.update { it.copy(showMusicAccessDisclosureDialog = true) }
    }
  }

  fun acceptMusicAccessDisclosure(context: Context = appContext) {
    transientState.update { it.copy(showMusicAccessDisclosureDialog = false) }
    val opened = runCatching {
      context.startActivity(GlissMediaListenerService.createNotificationListenerSettingsIntent(context))
    }.isSuccess
    if (!opened) {
      transientState.update { it.copy(statusMessage = "Could not open Notification Access settings.") }
    } else {
      transientState.update {
        it.copy(statusMessage = "Enable \"Gliss Music Controls\" for active playback controls")
      }
    }
  }

  fun declineMusicAccessDisclosure() {
    transientState.update { it.copy(showMusicAccessDisclosureDialog = false) }
  }

  fun toggleMediaPlayPause() = mediaController.togglePlayPause()

  fun skipMediaNext() = mediaController.skipNext()

  fun skipMediaPrevious() = mediaController.skipPrevious()

  fun seekMediaTo(positionMs: Long) = mediaController.seekTo(positionMs)

  fun seekMediaRelative(deltaMs: Long) = mediaController.seekRelative(deltaMs)

  fun setMediaVolumePercent(percent: Int) = mediaController.setVolumePercent(percent)

  fun openActiveMediaPlayer(context: Context = appContext) {
    if (!mediaController.openActivePlayer(context)) {
      transientState.update { it.copy(statusMessage = "Music player unavailable.") }
    }
  }

  private companion object {
    const val APP_LIST_SAFETY_REFRESH_MS = 30 * 60_000L
    const val STATUS_REFRESH_COOLDOWN_MS = 15_000L
  }

  fun dismissOnboarding() {
    viewModelScope.launch { preferencesRepository.setOnboardingDismissed(true) }
  }

  override fun onCleared() {
    super.onCleared()
    focusTickJob?.cancel()
    GlissMediaListenerService.connectionListener = null
    mediaController.release()
    appRepository.stopObserving()
    unregisterBatterySaverReceiver()
    unregisterBatteryStatusReceiver()
    iconCache.clear()
  }
}
