package com.example.ui

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.R
import com.example.core.graphics.AppIconCache
import com.example.core.haptics.LocalMistHaptics
import com.example.core.haptics.MistHapticEvent
import com.example.core.haptics.rememberMistHaptics
import android.os.Build
import com.example.data.apps.AppIndexHelper
import com.example.data.apps.AppInfo
import com.example.data.preferences.IconStyle
import com.example.data.workspace.AppFolder
import com.example.platform.DeviceCompatibilityGuide
import com.example.platform.rememberSystemClockSnapshot
import com.example.ui.components.AlphabetRailSide
import com.example.ui.components.GlassSurface
import com.example.ui.components.MistAppIcon
import com.example.ui.drawer.AppDrawerScreen
import com.example.ui.home.HomeScreen
import com.example.ui.overlays.AppContextMenuDialog
import com.example.ui.overlays.FocusPauseOverlay
import com.example.ui.overlays.FocusWellbeingScreen
import com.example.ui.overlays.FolderEditorDialog
import com.example.ui.overlays.FoldersManagerScreen
import com.example.ui.overlays.PopUpFolderDialog
import com.example.ui.overlays.PostInstallSetupOverlay
import com.example.ui.overlays.QuickActionsOverlay
import com.example.ui.overlays.QuickNotesDialog
import com.example.ui.overlays.WalkthroughOverlay
import com.example.ui.settings.CallCompatibilityDialog
import com.example.ui.settings.FavoritesManagerScreen
import com.example.ui.settings.HiddenAppsScreen
import com.example.ui.settings.MusicAccessDisclosureDialog
import com.example.ui.settings.SettingsScreen
import com.example.ui.settings.WallpaperStudioScreen
import com.example.ui.theme.EditorialDisplayFontFamily
import com.example.ui.theme.FunctionalSansFontFamily
import com.example.ui.theme.MistColors
import kotlinx.coroutines.delay

@Composable
fun LauncherRoot(
  uiState: LauncherUiState,
  iconCache: AppIconCache,
  viewModel: LauncherViewModel,
  onRequestDefaultHome: () -> Unit,
  onLightStatusBarChanged: (Boolean) -> Unit
) {
  val prefs = uiState.preferences
  val context = LocalContext.current
  val clockSnapshot = rememberSystemClockSnapshot()
  val mistHaptics = rememberMistHaptics(enabled = prefs.hapticFeedback, profile = prefs.hapticProfile)
  var activeHomeScrubSide by remember { mutableStateOf<AlphabetRailSide?>(null) }
  val homeScrubPullRatio = remember { mutableFloatStateOf(0f) }
  val homeSwipeUpRatio = remember { mutableFloatStateOf(0f) }
  val drawerPullFraction = remember { mutableFloatStateOf(0f) }
  val density = LocalDensity.current
  val drawerSlideTravelPx = with(density) { 112.dp.toPx() }

  LaunchedEffect(uiState.isDrawerOpen, uiState.activeOverlay) {
    if (!uiState.isDrawerOpen || uiState.activeOverlay != LauncherOverlay.NONE) {
      activeHomeScrubSide = null
      homeScrubPullRatio.floatValue = 0f
      homeSwipeUpRatio.floatValue = 0f
      drawerPullFraction.floatValue = 0f
    }
  }

  var editingPopupFolder by remember { mutableStateOf<AppFolder?>(null) }
  val calendarPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission()
  ) { granted ->
    viewModel.onCalendarPermissionResult(granted)
  }

  // Calmly absorb system Back press when resting on the Home workspace so Android does not finish & reload Home
  val isRestingOnHome = !uiState.isDrawerOpen &&
    uiState.activeOverlay == LauncherOverlay.NONE &&
    !uiState.showQuickActions &&
    !uiState.showSetupWizard &&
    !uiState.showWalkthrough &&
    uiState.contextMenuApp == null &&
    uiState.activePopupFolderId == null &&
    uiState.folderPickerForApp == null &&
    !uiState.showQuickNotesDialog &&
    uiState.focusPauseRequest == null &&
    !uiState.showLockAppPickerDialog &&
    !uiState.showAccessibilityDisclosureDialog &&
    !uiState.showCallCompatibilityDialog &&
    !uiState.showMusicAccessDisclosureDialog
  BackHandler(enabled = isRestingOnHome) {
    // Deliberate calm no-op on Home screen
  }

  val isOverlayBlockingLightTop = uiState.isDrawerOpen ||
    uiState.showQuickActions ||
    uiState.showSetupWizard ||
    uiState.showWalkthrough ||
    uiState.contextMenuApp != null ||
    uiState.activePopupFolderId != null ||
    uiState.folderPickerForApp != null ||
    uiState.showQuickNotesDialog ||
    uiState.focusPauseRequest != null ||
    uiState.showLockAppPickerDialog ||
    uiState.showAccessibilityDisclosureDialog ||
    uiState.showCallCompatibilityDialog ||
    uiState.showMusicAccessDisclosureDialog ||
    uiState.activeOverlay == LauncherOverlay.SETTINGS ||
    uiState.activeOverlay == LauncherOverlay.FAVORITES_MANAGER ||
    uiState.activeOverlay == LauncherOverlay.HIDDEN_APPS ||
    uiState.activeOverlay == LauncherOverlay.FOLDERS_MANAGER ||
    uiState.activeOverlay == LauncherOverlay.FOCUS_WELLBEING

  val useDarkStatusIcons = !isOverlayBlockingLightTop && uiState.wallpaper.isTopBright
  LaunchedEffect(useDarkStatusIcons) {
    onLightStatusBarChanged(useDarkStatusIcons)
  }

  LaunchedEffect(uiState.statusMessage) {
    if (uiState.statusMessage != null) {
      delay(2600L)
      viewModel.clearStatusMessage()
    }
  }

  // Read drawerProgressState.value ONLY inside derivedStateOf and graphicsLayer lambdas (0 per-frame recompositions!)
  val drawerProgressState = animateFloatAsState(
    targetValue = if (uiState.isDrawerOpen) 1f else 0f,
    animationSpec = if (prefs.effectiveReducedMotion) {
      snap()
    } else {
      spring(
        dampingRatio = 0.84f,
        stiffness = 310f,
        visibilityThreshold = 0.001f
      )
    },
    label = "drawer_progress"
  )

  val showDrawerLayer by remember {
    derivedStateOf { drawerProgressState.value > 0.003f }
  }
  val showHomeLayer by remember {
    derivedStateOf {
      drawerProgressState.value < 0.997f ||
        activeHomeScrubSide != null ||
        drawerPullFraction.floatValue > 0.01f
    }
  }
  val effectiveDrawerProgressProvider: () -> Float = remember(drawerProgressState, drawerPullFraction) {
    {
      (drawerProgressState.value * (1f - drawerPullFraction.floatValue * 0.62f)).coerceIn(0f, 1f)
    }
  }
  val homeTransitionProgressProvider: () -> Float = remember(
    effectiveDrawerProgressProvider,
    homeSwipeUpRatio
  ) {
    {
      maxOf(effectiveDrawerProgressProvider(), homeSwipeUpRatio.floatValue * 0.32f).coerceIn(0f, 1f)
    }
  }

  val isDrawerTransitioningProvider: () -> Boolean = remember(drawerProgressState, drawerPullFraction) {
    {
      drawerProgressState.value < 0.992f || drawerPullFraction.floatValue > 0.01f
    }
  }
  val showBaseWallpaper by remember {
    derivedStateOf {
      !prefs.useSystemWallpaper &&
        (prefs.effectiveLowEffects ||
          uiState.wallpaper.drawerBlurredBitmap == null ||
          drawerProgressState.value < 0.995f ||
          drawerPullFraction.floatValue > 0.01f)
    }
  }

  CompositionLocalProvider(LocalMistHaptics provides mistHaptics) {
  val homeBmp = uiState.wallpaper.homeBitmap
  val needsFallbackBaseFill = !prefs.useSystemWallpaper && homeBmp == null
  Box(
    modifier = Modifier
      .fillMaxSize()
      .then(
        if (needsFallbackBaseFill) Modifier.background(MistColors.NearBlack) else Modifier
      )
  ) {
    // 1. Base sharp wallpaper layer (skipped in Device System Wallpaper mode, while IO decode finishes, or when opaque drawer backdrop covers Home)
    if (showBaseWallpaper && homeBmp != null) {
      Image(
        bitmap = homeBmp,
        contentDescription = stringResource(R.string.cd_home_wallpaper),
        contentScale = ContentScale.Crop,
        modifier = Modifier.fillMaxSize()
      )
    }

    // User-configurable wallpaper darkening veil (skipped when fully covered by opaque drawer backdrop)
    if (prefs.wallpaperDarkening > 0f && (prefs.useSystemWallpaper || showBaseWallpaper)) {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(MistColors.NearBlack.copy(alpha = prefs.wallpaperDarkening))
      )
    }

    // 2. Single-pass pre-baked frosted backdrop for the App Drawer (zero extra gradient overdraw layers!)
    if (showDrawerLayer) {
      val drawerBmp = if (prefs.useSystemWallpaper) null else uiState.wallpaper.drawerBlurredBitmap
      if (!prefs.effectiveLowEffects && drawerBmp != null) {
        Image(
          bitmap = drawerBmp,
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = effectiveDrawerProgressProvider() }
        )
      } else {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = effectiveDrawerProgressProvider() }
            .background(
              if (prefs.useSystemWallpaper) Color(0xD60B0C10)
              else Color(0xC20D0E12)
            )
        )
      }
    }

    // 3. App Drawer layer (silky GPU-only liquid glide with density-aware travel & subtle depth bloom)
    if (showDrawerLayer && uiState.activeOverlay == LauncherOverlay.NONE) {
      AppDrawerScreen(
        uiState = uiState,
        iconCache = iconCache,
        drawerJumpEvents = viewModel.drawerJumpEvents,
        drawerContinuousScrubEvents = viewModel.drawerContinuousScrubEvents,
        hideRightAlphabetRail = activeHomeScrubSide != null,
        hideLeftAlphabetRail = activeHomeScrubSide == AlphabetRailSide.LEFT,
        homeScrubPullProvider = { homeScrubPullRatio.floatValue },
        isDrawerTransitioningProvider = isDrawerTransitioningProvider,
        onPullDismissFractionChanged = { frac ->
          drawerPullFraction.floatValue = frac
        },
        onJumpTargetHandled = { viewModel.updateDrawerJumpTarget(null) },
        onLaunchApp = { viewModel.launchApp(it, context) },
        onLongPressApp = { viewModel.openContextMenu(it) },
        onSearchActiveChange = { viewModel.setSearchActive(it) },
        onSearchQueryChange = { viewModel.updateSearchQuery(it) },
        onOpenFolder = { viewModel.openPopupFolder(it.id) },
        onCloseDrawer = { viewModel.closeDrawer() },
        modifier = Modifier.graphicsLayer {
          val p = drawerProgressState.value
          alpha = (p * 1.38f).coerceIn(0f, 1f)
          translationY = (1f - p) * drawerSlideTravelPx
          if (!prefs.effectiveReducedMotion) {
            val s = 0.968f + (0.032f * p)
            scaleX = s
            scaleY = s
            transformOrigin = DRAWER_SLIDE_ORIGIN
          }
        }
      )
    }

    // 4. Home Screen layer (stays alive during active Home Alphabet Rail drag & pull-dismiss reveal)
    if (showHomeLayer && uiState.activeOverlay == LauncherOverlay.NONE) {
      HomeScreen(
        uiState = uiState,
        clockSnapshot = clockSnapshot,
        iconCache = iconCache,
        drawerProgressProvider = homeTransitionProgressProvider,
        activeHomeScrubSide = activeHomeScrubSide,
        onScrubToDrawerSection = { key, side ->
          activeHomeScrubSide = side
          if (viewModel.uiState.value.isDrawerOpen) {
            viewModel.emitDrawerJump(key)
          } else {
            viewModel.openDrawer(withSearch = false, jumpToSection = key)
          }
        },
        onOpenDrawer = { viewModel.openDrawer(withSearch = false) },
        onSwipeUpPullChanged = { ratio -> homeSwipeUpRatio.floatValue = ratio },
        onScrubPullChanged = { pull ->
          homeScrubPullRatio.floatValue = pull
        },
        onContinuousScrub = { continuousIdx ->
          viewModel.emitDrawerContinuousScrub(continuousIdx)
        },
        onScrubDragEnd = {
          activeHomeScrubSide = null
          homeScrubPullRatio.floatValue = 0f
        },
        onLaunchApp = { viewModel.launchApp(it, context) },
        onLongPressApp = { viewModel.openContextMenu(it) },
        onPowerButtonTap = { viewModel.onHomePowerButtonTap(context) },
        onPowerButtonLongPress = { viewModel.toggleQuickActions(true) },
        onClockClick = { viewModel.openClockApp() },
        onDateClick = { viewModel.openCalendarApp() },
        onRequestDefaultHome = onRequestDefaultHome,
        onStartTour = { viewModel.startWalkthrough() },
        onOpenSetupWizard = { viewModel.startSetupWizard() },
        onDismissOnboarding = { viewModel.dismissOnboarding() },
        onDismissQuickActionsHint = { viewModel.dismissQuickActionsHint() },
        onMediaTogglePlayPause = viewModel::toggleMediaPlayPause,
        onMediaSkipPrevious = viewModel::skipMediaPrevious,
        onMediaSkipNext = viewModel::skipMediaNext,
        onMediaSeekTo = viewModel::seekMediaTo,
        onMediaSeekRelative = viewModel::seekMediaRelative,
        onMediaVolumeChange = viewModel::setMediaVolumePercent,
        onMediaOpenPlayer = { viewModel.openActiveMediaPlayer(context) },
        onBatteryWidgetClick = { viewModel.openBatterySettings(context) },
        onToggleEcoMode = viewModel::toggleEcoMode,
        onAgendaWidgetClick = {
          if (!uiState.hasCalendarPermission) {
            calendarPermissionLauncher.launch(Manifest.permission.READ_CALENDAR)
          } else {
            viewModel.openCalendarApp()
          }
        },
        onNotesWidgetClick = { viewModel.openQuickNotes() },
        onFocusSessionClick = { viewModel.openOverlay(LauncherOverlay.FOCUS_WELLBEING) },
        onOpenFolder = { viewModel.openPopupFolder(it.id) },
        onManageFolders = { viewModel.openOverlay(LauncherOverlay.FOLDERS_MANAGER) }
      )
    }

    // 5. Secondary Settings / Customization overlays
    val overlayFadeDuration = if (prefs.effectiveReducedMotion) 0 else 160
    AnimatedVisibility(
      visible = uiState.activeOverlay == LauncherOverlay.SETTINGS,
      enter = fadeIn(tween(overlayFadeDuration)),
      exit = fadeOut(tween(overlayFadeDuration))
    ) {
      SettingsScreen(
        uiState = uiState,
        onSetPerformanceProfile = viewModel::setPerformanceProfile,
        onSetIconStyle = viewModel::setIconStyle,
        onSetIconSize = viewModel::setIconSize,
        onSetTypographyStyle = viewModel::setTypographyStyle,
        onSetShowClock = viewModel::setShowClock,
        onSetShowDate = viewModel::setShowDate,
        onSetShowHomeLabels = viewModel::setShowHomeLabels,
        onSetShowAlphabetIndex = viewModel::setShowAlphabetIndex,
        onSetShowLeftHiddenAlphabet = viewModel::setShowLeftHiddenAlphabet,
        onSetAlphabetFocusBlur = viewModel::setAlphabetFocusBlur,
        onSetHomeAlphabetVisibility = viewModel::setHomeAlphabetVisibility,
        onSetHomeShortcutLimit = viewModel::setHomeShortcutLimit,
        onSetQuickActionMode = viewModel::setQuickActionMode,
        onSetSwipeUpOpensDrawer = viewModel::setSwipeUpOpensDrawer,
        onSetShowDrawerTopSearchBar = viewModel::setShowDrawerTopSearchBar,
        onSetSearchAutoFocus = viewModel::setSearchAutoFocusKeyboard,
        onSetReducedMotion = viewModel::setReducedMotion,
        onSetLowEffectsMode = viewModel::setLowEffectsMode,
        onSetHapticFeedback = viewModel::setHapticFeedback,
        onSetHapticProfile = viewModel::setHapticProfile,
        onOpenWallpaperStudio = { viewModel.openOverlay(LauncherOverlay.WALLPAPER_STUDIO) },
        onOpenFavoritesManager = { viewModel.openOverlay(LauncherOverlay.FAVORITES_MANAGER) },
        onOpenHiddenApps = { viewModel.openOverlay(LauncherOverlay.HIDDEN_APPS) },
        onOpenLockAppPicker = {
          viewModel.openLockAppPicker(launchAfterPick = false)
        },
        onOpenAccessibilityLockSetup = {
          viewModel.openAccessibilityLockSetup(context)
        },
        onOpenLockScreenSettings = { viewModel.openLockScreenSettings(context) },
        onOpenSystemNavigationSettings = { viewModel.openSystemNavigationSettings(context) },
        onOpenCallCompatibility = { viewModel.openCallCompatibilityDialog() },
        onRequestDefaultHome = onRequestDefaultHome,
        onStartSetupWizard = { viewModel.startSetupWizard() },
        onStartWalkthrough = { viewModel.startWalkthrough() },
        onSetMusicBannerEnabled = viewModel::setMusicBannerEnabled,
        onSetMusicBannerShowWhenPaused = viewModel::setMusicBannerShowWhenPaused,
        onSetMusicBannerAccentGlow = viewModel::setMusicBannerAccentGlow,
        onOpenMusicAccessSetup = { viewModel.openMusicAccessSetup(context) },
        onSetShowMicroWidgets = viewModel::setShowMicroWidgets,
        onSetMicroWidgetBatteryEnabled = viewModel::setMicroWidgetBatteryEnabled,
        onSetMicroWidgetAgendaEnabled = viewModel::setMicroWidgetAgendaEnabled,
        onSetMicroWidgetNotesEnabled = viewModel::setMicroWidgetNotesEnabled,
        onOpenFoldersManager = { viewModel.openOverlay(LauncherOverlay.FOLDERS_MANAGER) },
        onOpenFocusWellbeing = { viewModel.openOverlay(LauncherOverlay.FOCUS_WELLBEING) },
        onClose = { viewModel.closeOverlay() }
      )
    }

    AnimatedVisibility(
      visible = uiState.activeOverlay == LauncherOverlay.WALLPAPER_STUDIO,
      enter = fadeIn(tween(overlayFadeDuration)),
      exit = fadeOut(tween(overlayFadeDuration))
    ) {
      WallpaperStudioScreen(
        uiState = uiState,
        onPickWallpaperUri = viewModel::applyPickedWallpaper,
        onRestoreDefault = viewModel::restoreDefaultWallpaper,
        onSetUseSystemWallpaper = viewModel::setUseSystemWallpaper,
        onSyncToSystemWallpaper = { viewModel.syncWallpaperToSystem(context) },
        onSetGrayscale = viewModel::setGrayscaleWallpaper,
        onSetDarkening = viewModel::setWallpaperDarkening,
        onSetBlurIntensity = viewModel::setDrawerBlurIntensity,
        onClose = { viewModel.closeOverlay() }
      )
    }

    AnimatedVisibility(
      visible = uiState.activeOverlay == LauncherOverlay.FAVORITES_MANAGER,
      enter = fadeIn(tween(overlayFadeDuration)),
      exit = fadeOut(tween(overlayFadeDuration))
    ) {
      FavoritesManagerScreen(
        uiState = uiState,
        iconCache = iconCache,
        onToggleFavorite = viewModel::toggleFavorite,
        onMoveFavorite = viewModel::moveFavorite,
        onClose = { viewModel.closeOverlay() }
      )
    }

    AnimatedVisibility(
      visible = uiState.activeOverlay == LauncherOverlay.HIDDEN_APPS,
      enter = fadeIn(tween(overlayFadeDuration)),
      exit = fadeOut(tween(overlayFadeDuration))
    ) {
      HiddenAppsScreen(
        uiState = uiState,
        iconCache = iconCache,
        onUnhideApp = viewModel::toggleHideApp,
        onClose = { viewModel.closeOverlay() }
      )
    }

    AnimatedVisibility(
      visible = uiState.activeOverlay == LauncherOverlay.FOLDERS_MANAGER,
      enter = fadeIn(tween(overlayFadeDuration)),
      exit = fadeOut(tween(overlayFadeDuration))
    ) {
      FoldersManagerScreen(
        folders = uiState.preferences.folders,
        showFoldersInDrawer = uiState.preferences.showFoldersInDrawer,
        allApps = uiState.visibleApps,
        iconCache = iconCache,
        iconStyle = prefs.iconStyle,
        lowPowerMode = prefs.effectiveLowEffects,
        onSaveFolder = viewModel::saveFolder,
        onDeleteFolder = viewModel::deleteFolder,
        onApplySmartSuggestions = viewModel::applySmartFolderSuggestions,
        onSetShowFoldersInDrawer = viewModel::setShowFoldersInDrawer,
        onClose = { viewModel.closeOverlay() }
      )
    }

    AnimatedVisibility(
      visible = uiState.activeOverlay == LauncherOverlay.FOCUS_WELLBEING,
      enter = fadeIn(tween(overlayFadeDuration)),
      exit = fadeOut(tween(overlayFadeDuration))
    ) {
      FocusWellbeingScreen(
        allApps = uiState.visibleApps,
        guardedAppKeys = prefs.guardedAppKeys,
        pauseDurationSeconds = prefs.focusPauseSeconds,
        graceMinutes = prefs.focusGraceMinutes,
        activeFocusMinutesLeft = uiState.activeFocusMinutesLeft,
        stats = prefs.dailyMindfulStats,
        iconCache = iconCache,
        iconStyle = prefs.iconStyle,
        lowPowerMode = prefs.effectiveLowEffects,
        onStartFocusSession = viewModel::startFocusSession,
        onEndFocusSession = viewModel::endFocusSession,
        onToggleGuardedApp = viewModel::toggleGuardedApp,
        onSetPauseSeconds = viewModel::setFocusPauseSeconds,
        onSetGraceMinutes = viewModel::setFocusGraceMinutes,
        onClose = { viewModel.closeOverlay() }
      )
    }

    // 6. Quick Actions Panel
    val quickDuration = if (prefs.effectiveReducedMotion) 0 else 150
    AnimatedVisibility(
      visible = uiState.showQuickActions,
      enter = fadeIn(tween(quickDuration)),
      exit = fadeOut(tween(quickDuration))
    ) {
      QuickActionsOverlay(
        isDefaultLauncher = uiState.isDefaultLauncher,
        linkedLockAppLabel = uiState.linkedLockApp?.label,
        isAccessibilityLockEnabled = uiState.isAccessibilityLockEnabled,
        isEcoMode = prefs.isEcoMode,
        activeFocusMinutesLeft = uiState.activeFocusMinutesLeft,
        reducedMotion = prefs.effectiveReducedMotion,
        lowPowerMode = prefs.effectiveLowEffects,
        onLockScreen = { viewModel.triggerScreenLock(context) },
        onToggleEcoMode = viewModel::toggleEcoMode,
        onToggleFocusSession = viewModel::toggleFocusSessionQuickAction,
        onOpenQuickNotes = viewModel::openQuickNotes,
        onOpenFolders = { viewModel.openOverlay(LauncherOverlay.FOLDERS_MANAGER) },
        onOpenLibrary = { viewModel.openDrawer(withSearch = false) },
        onOpenSearch = { viewModel.openDrawer(withSearch = true) },
        onOpenWallpaper = { viewModel.openOverlay(LauncherOverlay.WALLPAPER_STUDIO) },
        onOpenFavorites = { viewModel.openOverlay(LauncherOverlay.FAVORITES_MANAGER) },
        onOpenPreferences = { viewModel.openOverlay(LauncherOverlay.SETTINGS) },
        onOpenDeviceSettings = { viewModel.openDeviceSettings() },
        onRequestDefaultHome = {
          viewModel.toggleQuickActions(false)
          onRequestDefaultHome()
        },
        onDismiss = { viewModel.toggleQuickActions(false) }
      )
    }

    // 6b. Link an Android Lock Screen app dialog
    if (uiState.showLockAppPickerDialog) {
      LockAppPickerDialog(
        suggestedApps = uiState.suggestedLockApps,
        allApps = uiState.allApps,
        linkedApp = uiState.linkedLockApp,
        iconCache = iconCache,
        iconStyle = prefs.iconStyle,
        reducedMotion = prefs.effectiveReducedMotion,
        lowPowerMode = prefs.effectiveLowEffects,
        onSelectApp = { viewModel.selectLockScreenApp(it, context) },
        onClearLink = { viewModel.clearLockScreenApp() },
        onOpenSecuritySettings = {
          viewModel.dismissLockAppPicker()
          viewModel.openLockScreenSettings(context)
        },
        onDismiss = { viewModel.dismissLockAppPicker() }
      )
    }

    // 6c. Google Play-compliant Prominent Disclosure for Gliss One-Tap Screen Lock Accessibility Service
    if (uiState.showAccessibilityDisclosureDialog) {
      AccessibilityLockDisclosureDialog(
        onAllow = { viewModel.acceptAccessibilityDisclosure(context) },
        onOpenAppInfo = { viewModel.openOwnAppInfo(context) },
        onDecline = { viewModel.declineAccessibilityDisclosure() }
      )
    }

    // 6d. Phone & WhatsApp Call Pop-up Compatibility Troubleshooter (zero background service)
    if (uiState.showCallCompatibilityDialog) {
      CallCompatibilityDialog(
        onOpenNotificationSettings = { pkg ->
          viewModel.openCallAppNotificationSettings(context, pkg)
        },
        onOpenFullScreenSettings = { pkg ->
          viewModel.openCallAppFullScreenSettings(context, pkg)
        },
        onOpenAppInfo = { pkg -> viewModel.openPackageAppInfo(context, pkg) },
        onDismiss = { viewModel.dismissCallCompatibilityDialog() }
      )
    }

    // 6e. Play-compliant Prominent Disclosure for media-only Notification Access
    if (uiState.showMusicAccessDisclosureDialog) {
      MusicAccessDisclosureDialog(
        onAllow = { viewModel.acceptMusicAccessDisclosure(context) },
        onDecline = { viewModel.declineMusicAccessDisclosure() }
      )
    }

    // 7. Interactive Frosted Feature Walkthrough Tour
    AnimatedVisibility(
      visible = uiState.showWalkthrough,
      enter = fadeIn(tween(quickDuration)),
      exit = fadeOut(tween(quickDuration))
    ) {
      WalkthroughOverlay(
        currentStep = uiState.walkthroughStep,
        reducedMotion = prefs.effectiveReducedMotion,
        swipeUpOpensDrawer = prefs.swipeUpOpensDrawer,
        iconStyle = prefs.iconStyle,
        performanceProfile = prefs.performanceProfile,
        onSetSwipeUpOpensDrawer = viewModel::setSwipeUpOpensDrawer,
        onOpenSetupWizard = { viewModel.startSetupWizard() },
        onStepChange = { viewModel.setWalkthroughStep(it) },
        onFinish = { viewModel.finishWalkthrough() }
      )
    }

    // 7b. Post-Install Guided Setup & Preference Prompts
    AnimatedVisibility(
      visible = uiState.showSetupWizard,
      enter = fadeIn(tween(quickDuration)),
      exit = fadeOut(tween(quickDuration))
    ) {
      PostInstallSetupOverlay(
        currentStep = uiState.setupStep,
        preferences = prefs,
        isDefaultLauncher = uiState.isDefaultLauncher,
        onStepChange = { viewModel.setSetupStep(it) },
        onSetSwipeUpOpensDrawer = viewModel::setSwipeUpOpensDrawer,
        onSetHomeAlphabetVisibility = viewModel::setHomeAlphabetVisibility,
        onSetShowLeftHiddenAlphabet = viewModel::setShowLeftHiddenAlphabet,
        onSetIconStyle = viewModel::setIconStyle,
        onSetUseSystemWallpaper = viewModel::setUseSystemWallpaper,
        onSetGrayscaleWallpaper = viewModel::setGrayscaleWallpaper,
        onSetTypographyStyle = viewModel::setTypographyStyle,
        onSetPerformanceProfile = viewModel::setPerformanceProfile,
        onSetShowDrawerTopSearchBar = viewModel::setShowDrawerTopSearchBar,
        onSetHapticFeedback = viewModel::setHapticFeedback,
        onRequestDefaultHome = onRequestDefaultHome,
        onOpenCallCompatibility = { viewModel.openCallCompatibilityDialog() },
        onFinishSetup = { viewModel.finishSetupWizard(startTourAfter = false, skipped = false) },
        onFinishAndTakeTour = { viewModel.finishSetupWizard(startTourAfter = true, skipped = false) },
        onSkipSetup = { viewModel.finishSetupWizard(startTourAfter = false, skipped = true) }
      )
    }

    // 8. Contextual Frosted Pop-Up App Preview
    val contextApp = uiState.contextMenuApp
    if (contextApp != null) {
      val favIndex = uiState.favoriteApps.indexOfFirst { it.componentKey == contextApp.componentKey }
      AppContextMenuDialog(
        app = contextApp,
        isFavorite = favIndex >= 0,
        favoriteIndex = favIndex,
        favoriteCount = uiState.favoriteApps.size,
        isHidden = contextApp.componentKey in prefs.hiddenKeys,
        isGuarded = contextApp.componentKey in prefs.guardedAppKeys,
        iconCache = iconCache,
        iconStyle = prefs.iconStyle,
        reducedMotion = prefs.effectiveReducedMotion,
        lowPowerMode = prefs.effectiveLowEffects,
        onToggleFavorite = { viewModel.toggleFavorite(contextApp) },
        onMoveFavoriteEarlier = { viewModel.moveFavorite(contextApp.componentKey, -1) },
        onMoveFavoriteLater = { viewModel.moveFavorite(contextApp.componentKey, 1) },
        onAddToFolder = { viewModel.openFolderPickerForApp(contextApp) },
        onToggleGuard = { viewModel.toggleGuardedApp(contextApp.componentKey) },
        onOpenAppInfo = { viewModel.openAppInfo(contextApp) },
        onToggleHide = { viewModel.toggleHideApp(contextApp) },
        onUninstall = { viewModel.requestUninstall(contextApp) },
        onDismiss = { viewModel.closeContextMenu() }
      )
    }

    // 8b. Pop-Up Folder glass deck
    val activePopupFolder = uiState.activePopupFolderId?.let { id ->
      uiState.drawerFolders.firstOrNull { it.id == id }
    }
    if (activePopupFolder != null) {
      val appByKey = remember(uiState.visibleApps) {
        uiState.visibleApps.associateBy { it.componentKey }
      }
      val folderApps = remember(activePopupFolder, appByKey) {
        activePopupFolder.appKeys.mapNotNull { appByKey[it] }
      }
      PopUpFolderDialog(
        folder = activePopupFolder,
        apps = folderApps,
        iconCache = iconCache,
        iconStyle = prefs.iconStyle,
        reducedMotion = prefs.effectiveReducedMotion,
        lowPowerMode = prefs.effectiveLowEffects,
        onLaunchApp = { app ->
          viewModel.closePopupFolder()
          viewModel.launchApp(app, context)
        },
        onEditFolder = {
          editingPopupFolder = activePopupFolder
          viewModel.closePopupFolder()
        },
        onTogglePin = {
          viewModel.saveFolder(activePopupFolder.copy(pinToHome = !activePopupFolder.pinToHome))
        },
        onDismiss = { viewModel.closePopupFolder() }
      )
    }

    editingPopupFolder?.let { folderToEdit ->
      FolderEditorDialog(
        initialFolder = folderToEdit,
        allApps = uiState.visibleApps,
        iconCache = iconCache,
        iconStyle = prefs.iconStyle,
        lowPowerMode = prefs.effectiveLowEffects,
        onSave = { updated ->
          viewModel.saveFolder(updated)
          editingPopupFolder = null
        },
        onDelete = { id ->
          viewModel.deleteFolder(id)
          editingPopupFolder = null
        },
        onDismiss = { editingPopupFolder = null }
      )
    }

    // 8c. Quick Add-to-Folder Picker from App Context Menu
    uiState.folderPickerForApp?.let { targetApp ->
      AddToFolderDialog(
        app = targetApp,
        folders = prefs.folders,
        lowPowerMode = prefs.effectiveLowEffects,
        onToggleFolder = { folderId ->
          viewModel.toggleAppInFolder(folderId, targetApp.componentKey)
        },
        onOpenManager = {
          viewModel.closeFolderPickerForApp()
          viewModel.openOverlay(LauncherOverlay.FOLDERS_MANAGER)
        },
        onDismiss = { viewModel.closeFolderPickerForApp() }
      )
    }

    // 8d. Offline Quick Notes & Checklist sheet
    if (uiState.showQuickNotesDialog) {
      QuickNotesDialog(
        notes = prefs.quickNotes,
        lowEffects = prefs.effectiveLowEffects,
        onSaveNote = viewModel::saveQuickNote,
        onDeleteNote = viewModel::deleteQuickNote,
        onDismiss = viewModel::closeQuickNotes
      )
    }

    // 8e. Mindful Focus Pause guard overlay
    uiState.focusPauseRequest?.let { req ->
      FocusPauseOverlay(
        request = req,
        pauseDurationSeconds = prefs.focusPauseSeconds,
        graceMinutes = prefs.focusGraceMinutes,
        isEcoMode = prefs.isEcoMode,
        onReturnToCalm = viewModel::returnToCalmFromFocusPause,
        onProceedAnyway = { viewModel.proceedAfterFocusPause(context) }
      )
    }

    // 9. Transient status pill
    AnimatedVisibility(
      visible = uiState.statusMessage != null,
      enter = if (prefs.effectiveReducedMotion) EnterTransition.None else fadeIn(tween(150)),
      exit = if (prefs.effectiveReducedMotion) ExitTransition.None else fadeOut(tween(150)),
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .navigationBarsPadding()
        .padding(bottom = 86.dp)
    ) {
      GlassSurface(shape = RoundedCornerShape(16.dp)) {
        Text(
          text = uiState.statusMessage.orEmpty(),
          fontFamily = FunctionalSansFontFamily,
          fontSize = 13.sp,
          color = MistColors.OffWhite,
          modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 10.dp)
            .testTag("launcher_status_pill")
        )
      }
    }
  }
  }
}

private val DRAWER_SLIDE_ORIGIN = TransformOrigin(0.5f, 0.25f)

@Composable
private fun LockAppPickerDialog(
  suggestedApps: List<AppInfo>,
  allApps: List<AppInfo>,
  linkedApp: AppInfo?,
  iconCache: AppIconCache,
  iconStyle: IconStyle,
  reducedMotion: Boolean,
  lowPowerMode: Boolean,
  onSelectApp: (AppInfo) -> Unit,
  onClearLink: () -> Unit,
  onOpenSecuritySettings: () -> Unit,
  onDismiss: () -> Unit
) {
  val haptics = LocalMistHaptics.current
  var filterQuery by remember { mutableStateOf("") }
  val suggestedKeys = remember(suggestedApps) { suggestedApps.map { it.componentKey }.toSet() }
  val filteredSuggested = remember(suggestedApps, filterQuery) {
    AppIndexHelper.filterApps(suggestedApps, filterQuery)
  }
  val filteredOtherApps = remember(allApps, suggestedKeys, filterQuery) {
    val others = allApps.filterNot { it.componentKey in suggestedKeys }
    AppIndexHelper.filterApps(others, filterQuery)
  }

  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    GlassSurface(
      shape = RoundedCornerShape(24.dp),
      backgroundColor = Color(0xEC16171B),
      modifier = Modifier
        .padding(horizontal = 16.dp, vertical = 28.dp)
        .fillMaxWidth()
        .widthIn(max = 440.dp)
        .heightIn(max = 580.dp)
        .testTag("lock_app_picker_dialog")
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 20.dp, vertical = 18.dp)
      ) {
        Text(
          text = stringResource(R.string.lock_app_dialog_title),
          fontFamily = EditorialDisplayFontFamily,
          fontSize = 24.sp,
          color = MistColors.PureWhite
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
          text = if (linkedApp != null) {
            "Currently linked to ${linkedApp.label}. Pick another Android Lock Screen app or utility below."
          } else {
            stringResource(R.string.lock_app_dialog_body)
          },
          fontFamily = FunctionalSansFontFamily,
          fontSize = 12.5.sp,
          lineHeight = 18.sp,
          color = MistColors.OffWhite.copy(alpha = 0.86f)
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 44.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0x36FFFFFF))
            .border(0.7.dp, Color(0x40FFFFFF), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
          Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = MistColors.MistGrey,
            modifier = Modifier.size(18.dp)
          )
          Spacer(modifier = Modifier.width(8.dp))
          Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
            if (filterQuery.isEmpty()) {
              Text(
                text = "Filter installed apps (e.g. Lock Screen)…",
                fontFamily = FunctionalSansFontFamily,
                fontSize = 13.sp,
                color = MistColors.FrostedGrey
              )
            }
            BasicTextField(
              value = filterQuery,
              onValueChange = { filterQuery = it },
              singleLine = true,
              textStyle = TextStyle(
                fontFamily = FunctionalSansFontFamily,
                fontSize = 13.5.sp,
                color = MistColors.PureWhite
              ),
              cursorBrush = SolidColor(MistColors.PureWhite),
              modifier = Modifier
                .fillMaxWidth()
                .testTag("lock_app_picker_search")
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .weight(1f, fill = false)
            .heightIn(min = 120.dp, max = 280.dp)
            .testTag("lock_app_picker_list"),
          contentPadding = PaddingValues(vertical = 4.dp),
          verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
          if (filteredSuggested.isNotEmpty()) {
            item(key = "hdr_suggested") {
              Text(
                text = "DETECTED LOCK SCREEN APPS",
                fontFamily = FunctionalSansFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.5.sp,
                letterSpacing = 0.9.sp,
                color = MistColors.FrostedGrey,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
              )
            }
            items(
              items = filteredSuggested,
              key = { "sugg_${it.componentKey}" }
            ) { app ->
              LockPickerAppRow(
                app = app,
                isLinked = linkedApp?.componentKey == app.componentKey,
                iconCache = iconCache,
                iconStyle = iconStyle,
                reducedMotion = reducedMotion,
                lowPowerMode = lowPowerMode,
                onClick = {
                  haptics.trigger(MistHapticEvent.CONFIRM)
                  onSelectApp(app)
                }
              )
            }
          }

          if (filteredOtherApps.isNotEmpty()) {
            item(key = "hdr_all") {
              Text(
                text = if (filteredSuggested.isEmpty()) "INSTALLED APPS" else "ALL OTHER APPS",
                fontFamily = FunctionalSansFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 10.5.sp,
                letterSpacing = 0.9.sp,
                color = MistColors.FrostedGrey,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
              )
            }
            items(
              items = filteredOtherApps,
              key = { "all_${it.componentKey}" }
            ) { app ->
              LockPickerAppRow(
                app = app,
                isLinked = linkedApp?.componentKey == app.componentKey,
                iconCache = iconCache,
                iconStyle = iconStyle,
                reducedMotion = reducedMotion,
                lowPowerMode = lowPowerMode,
                onClick = {
                  haptics.trigger(MistHapticEvent.CONFIRM)
                  onSelectApp(app)
                }
              )
            }
          }

          if (filteredSuggested.isEmpty() && filteredOtherApps.isEmpty()) {
            item(key = "empty_lock_apps") {
              Text(
                text = "No matching apps found. Install a Lock Screen app or open Android Lock Screen Settings below.",
                fontFamily = FunctionalSansFontFamily,
                fontSize = 12.5.sp,
                color = MistColors.MistGrey,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 14.dp)
              )
            }
          }
        }

        HorizontalDivider(
          color = MistColors.HairlineDivider,
          modifier = Modifier.padding(vertical = 8.dp)
        )

        OutlinedButton(
          onClick = {
            haptics.trigger(MistHapticEvent.TAP_LIGHT)
            onOpenSecuritySettings()
          },
          shape = RoundedCornerShape(14.dp),
          modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("lock_open_security_settings_button")
        ) {
          Icon(
            imageVector = Icons.Outlined.Lock,
            contentDescription = null,
            tint = MistColors.OffWhite,
            modifier = Modifier.size(16.dp)
          )
          Spacer(modifier = Modifier.width(8.dp))
          Text(
            text = stringResource(R.string.lock_dialog_open_security_settings),
            fontFamily = FunctionalSansFontFamily,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = MistColors.OffWhite
          )
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = if (linkedApp != null) Arrangement.SpaceBetween else Arrangement.End
        ) {
          if (linkedApp != null) {
            TextButton(
              onClick = {
                haptics.trigger(MistHapticEvent.TAP_LIGHT)
                onClearLink()
              },
              modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag("lock_clear_link_button")
            ) {
              Text(
                text = "Unlink App",
                fontFamily = FunctionalSansFontFamily,
                fontSize = 12.5.sp,
                color = MistColors.MistGrey
              )
            }
          }
          TextButton(
            onClick = {
              haptics.trigger(MistHapticEvent.TAP_LIGHT)
              onDismiss()
            },
            modifier = Modifier
              .heightIn(min = 48.dp)
              .testTag("lock_dialog_cancel_button")
          ) {
            Text(
              text = stringResource(R.string.lock_dialog_cancel),
              fontFamily = FunctionalSansFontFamily,
              fontSize = 12.5.sp,
              color = MistColors.MistGrey
            )
          }
        }
      }
    }
  }
}

@Composable
private fun LockPickerAppRow(
  app: AppInfo,
  isLinked: Boolean,
  iconCache: AppIconCache,
  iconStyle: IconStyle,
  reducedMotion: Boolean,
  lowPowerMode: Boolean,
  onClick: () -> Unit
) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    modifier = Modifier
      .fillMaxWidth()
      .heightIn(min = 48.dp)
      .clip(RoundedCornerShape(12.dp))
      .background(if (isLinked) Color(0x28FFFFFF) else Color.Transparent)
      .clickable(onClick = onClick)
      .padding(horizontal = 8.dp, vertical = 6.dp)
      .testTag("lock_picker_app_${app.packageName}")
  ) {
    MistAppIcon(
      app = app,
      iconCache = iconCache,
      iconStyle = iconStyle,
      tileSize = 32.dp,
      reducedMotion = reducedMotion,
      lowPowerMode = lowPowerMode
    )
    Spacer(modifier = Modifier.width(12.dp))
    Column(modifier = Modifier.weight(1f)) {
      Text(
        text = app.label,
        fontFamily = FunctionalSansFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        color = MistColors.PureWhite,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
      Text(
        text = app.packageName,
        fontFamily = FunctionalSansFontFamily,
        fontSize = 10.5.sp,
        color = MistColors.FrostedGrey,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
      )
    }
    if (isLinked) {
      Icon(
        imageVector = Icons.Rounded.CheckCircle,
        contentDescription = "Linked",
        tint = MistColors.PureWhite,
        modifier = Modifier.size(18.dp)
      )
    }
  }
}

@Composable
private fun AccessibilityLockDisclosureDialog(
  onAllow: () -> Unit,
  onOpenAppInfo: () -> Unit,
  onDecline: () -> Unit
) {
  val haptics = LocalMistHaptics.current
  val oemGuide = remember { DeviceCompatibilityGuide.accessibilityGuideFor() }
  val isAndroid13Plus = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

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
        .testTag("accessibility_disclosure_dialog")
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
              .size(40.dp)
              .clip(RoundedCornerShape(12.dp))
              .background(Color(0x24FFFFFF))
              .border(0.7.dp, Color(0x42FFFFFF), RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
          ) {
            Icon(
              imageVector = Icons.Rounded.PowerSettingsNew,
              contentDescription = null,
              tint = MistColors.PureWhite,
              modifier = Modifier.size(20.dp)
            )
          }
          Spacer(modifier = Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "ACCESSIBILITY DISCLOSURE",
              fontFamily = FunctionalSansFontFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = 10.5.sp,
              letterSpacing = 1.0.sp,
              color = MistColors.FrostedGrey
            )
            Text(
              text = stringResource(R.string.accessibility_disclosure_title),
              fontFamily = EditorialDisplayFontFamily,
              fontSize = 23.sp,
              lineHeight = 27.sp,
              color = MistColors.PureWhite
            )
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
          text = stringResource(R.string.accessibility_disclosure_body),
          fontFamily = FunctionalSansFontFamily,
          fontSize = 12.5.sp,
          lineHeight = 18.sp,
          color = MistColors.OffWhite.copy(alpha = 0.88f)
        )

        Spacer(modifier = Modifier.height(12.dp))

        // Exact OEM-tailored step-by-step instructions showing the exact menu & switch to tap
        Column(
          verticalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x22FFFFFF))
            .border(0.75.dp, Color(0x45FFFFFF), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("accessibility_oem_steps_card")
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
          ) {
            Text(
              text = "EXACT STEPS (${oemGuide.deviceFamily.uppercase(java.util.Locale.getDefault())})",
              fontFamily = FunctionalSansFontFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = 10.sp,
              letterSpacing = 0.9.sp,
              color = MistColors.PureWhite.copy(alpha = 0.85f)
            )
          }
          // Highlighted badge showing exact service name to look for
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(8.dp))
              .background(Color(0x2EFFFFFF))
              .border(0.6.dp, Color(0x52FFFFFF), RoundedCornerShape(8.dp))
              .padding(horizontal = 10.dp, vertical = 5.dp)
          ) {
            Text(
              text = "Look for: ${DeviceCompatibilityGuide.SERVICE_DISPLAY_NAME}",
              fontFamily = FunctionalSansFontFamily,
              fontWeight = FontWeight.SemiBold,
              fontSize = 12.sp,
              color = MistColors.PureWhite
            )
          }
          oemGuide.steps.forEachIndexed { idx, stepText ->
            Row(
              verticalAlignment = Alignment.Top,
              modifier = Modifier.fillMaxWidth()
            ) {
              Box(
                modifier = Modifier
                  .padding(top = 1.dp)
                  .size(18.dp)
                  .clip(RoundedCornerShape(9.dp))
                  .background(MistColors.PureWhite),
                contentAlignment = Alignment.Center
              ) {
                Text(
                  text = "${idx + 1}",
                  fontFamily = FunctionalSansFontFamily,
                  fontWeight = FontWeight.Bold,
                  fontSize = 10.5.sp,
                  color = MistColors.NearBlack
                )
              }
              Spacer(modifier = Modifier.width(8.dp))
              Text(
                text = stepText,
                fontFamily = FunctionalSansFontFamily,
                fontSize = 12.5.sp,
                lineHeight = 17.5.sp,
                color = MistColors.PureWhite.copy(alpha = 0.94f),
                modifier = Modifier.weight(1f)
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Column(
          verticalArrangement = Arrangement.spacedBy(7.dp),
          modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Color(0x14FFFFFF))
            .border(0.6.dp, Color(0x26FFFFFF), RoundedCornerShape(14.dp))
            .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
          DisclosureBulletRow(text = stringResource(R.string.accessibility_disclosure_bullet_scope))
          DisclosureBulletRow(text = stringResource(R.string.accessibility_disclosure_bullet_privacy))
          DisclosureBulletRow(text = stringResource(R.string.accessibility_disclosure_bullet_offline))
        }

        if (isAndroid13Plus) {
          Spacer(modifier = Modifier.height(10.dp))
          Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(12.dp))
              .background(Color(0x16FFFFFF))
              .padding(horizontal = 12.dp, vertical = 10.dp)
          ) {
            Text(
              text = oemGuide.restrictedSettingHint,
              fontFamily = FunctionalSansFontFamily,
              fontSize = 11.5.sp,
              lineHeight = 16.sp,
              color = MistColors.OffWhite.copy(alpha = 0.80f)
            )
            OutlinedButton(
              onClick = {
                haptics.trigger(MistHapticEvent.TAP_LIGHT)
                onOpenAppInfo()
              },
              shape = RoundedCornerShape(10.dp),
              colors = ButtonDefaults.outlinedButtonColors(contentColor = MistColors.PureWhite),
              modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 40.dp)
                .testTag("accessibility_open_app_info_button")
            ) {
              Text(
                text = "Restricted setting? Open App Info",
                fontFamily = FunctionalSansFontFamily,
                fontSize = 12.sp,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
              )
            }
          }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
          text = stringResource(R.string.accessibility_disclosure_footnote),
          fontFamily = FunctionalSansFontFamily,
          fontSize = 11.5.sp,
          lineHeight = 16.sp,
          color = MistColors.MistGrey.copy(alpha = 0.85f)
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
            .testTag("accessibility_allow_button")
        ) {
          Text(
            text = stringResource(R.string.accessibility_disclosure_allow),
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
            .testTag("accessibility_decline_button")
        ) {
          Text(
            text = stringResource(R.string.accessibility_disclosure_decline),
            fontFamily = FunctionalSansFontFamily,
            fontSize = 13.sp,
            maxLines = 1,
            softWrap = false,
            color = MistColors.MistGrey
          )
        }
      }
    }
  }
}

@Composable
private fun DisclosureBulletRow(text: String) {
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

@Composable
private fun AddToFolderDialog(
  app: AppInfo,
  folders: List<AppFolder>,
  lowPowerMode: Boolean,
  onToggleFolder: (String) -> Unit,
  onOpenManager: () -> Unit,
  onDismiss: () -> Unit
) {
  val haptics = LocalMistHaptics.current
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false)
  ) {
    GlassSurface(
      shape = RoundedCornerShape(24.dp),
      backgroundColor = Color(0xF215161B),
      lowPowerMode = lowPowerMode,
      modifier = Modifier
        .padding(horizontal = 20.dp, vertical = 28.dp)
        .fillMaxWidth()
        .widthIn(max = 380.dp)
        .testTag("add_to_folder_dialog")
    ) {
      Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 18.dp)) {
        Text(
          text = "ADD TO FOLDER",
          fontFamily = FunctionalSansFontFamily,
          fontWeight = FontWeight.SemiBold,
          fontSize = 10.sp,
          letterSpacing = 1.0.sp,
          color = MistColors.FrostedGrey
        )
        Text(
          text = app.label,
          fontFamily = EditorialDisplayFontFamily,
          fontSize = 24.sp,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
          color = MistColors.PureWhite
        )
        Spacer(modifier = Modifier.height(10.dp))
        if (folders.isEmpty()) {
          Text(
            text = "No folders yet. Create custom folders or run one-tap Smart Auto-Group in Folders Manager.",
            fontFamily = FunctionalSansFontFamily,
            fontSize = 12.5.sp,
            lineHeight = 18.sp,
            color = MistColors.MistGrey
          )
        } else {
          LazyColumn(
            modifier = Modifier
              .fillMaxWidth()
              .heightIn(max = 260.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
          ) {
            items(items = folders, key = { it.id }) { folder ->
              val included = app.componentKey in folder.appKeys
              Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                  .fillMaxWidth()
                  .heightIn(min = 48.dp)
                  .clip(RoundedCornerShape(12.dp))
                  .background(if (included) Color(0x22FFFFFF) else Color.Transparent)
                  .clickable {
                    haptics.trigger(MistHapticEvent.TAP_LIGHT)
                    onToggleFolder(folder.id)
                  }
                  .padding(horizontal = 10.dp, vertical = 6.dp)
                  .testTag("add_to_folder_row_${folder.id}")
              ) {
                Icon(
                  imageVector = Icons.Outlined.Folder,
                  contentDescription = null,
                  tint = MistColors.OffWhite,
                  modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                  text = folder.name,
                  fontFamily = FunctionalSansFontFamily,
                  fontSize = 14.sp,
                  color = MistColors.OffWhite,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                  modifier = Modifier.weight(1f)
                )
                Icon(
                  imageVector = if (included) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                  contentDescription = null,
                  tint = if (included) MistColors.PureWhite else MistColors.FrostedGrey,
                  modifier = Modifier.size(20.dp)
                )
              }
            }
          }
        }
        Spacer(modifier = Modifier.height(10.dp))
        HorizontalDivider(color = MistColors.HairlineDivider)
        Spacer(modifier = Modifier.height(6.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically
        ) {
          TextButton(
            onClick = {
              haptics.trigger(MistHapticEvent.TAP_LIGHT)
              onOpenManager()
            },
            modifier = Modifier.heightIn(min = 48.dp)
          ) {
            Text(
              text = "Manage Folders",
              fontFamily = FunctionalSansFontFamily,
              fontSize = 12.5.sp,
              color = MistColors.PureWhite
            )
          }
          TextButton(
            onClick = {
              haptics.trigger(MistHapticEvent.TAP_LIGHT)
              onDismiss()
            },
            modifier = Modifier.heightIn(min = 48.dp)
          ) {
            Text(
              text = "Done",
              fontFamily = FunctionalSansFontFamily,
              fontSize = 12.5.sp,
              color = MistColors.MistGrey
            )
          }
        }
      }
    }
  }
}
