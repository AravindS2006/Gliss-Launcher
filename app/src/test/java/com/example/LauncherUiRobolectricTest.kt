package com.example

import android.content.ComponentName
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
import android.provider.Settings
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class LauncherUiRobolectricTest {

  private val composeTestRule = createAndroidComposeRule<MainActivity>()

  private val resetPreferencesRule = object : ExternalResource() {
    override fun before() {
      runBlocking {
        val repo = com.example.data.preferences.PreferencesRepository(
          androidx.test.core.app.ApplicationProvider.getApplicationContext()
        )
        repo.resetAllForTest()
        repo.setSetupCompleted(true)
      }
    }
  }

  @get:Rule
  val ruleChain: RuleChain = RuleChain.outerRule(resetPreferencesRule).around(composeTestRule)

  private fun registerApp(pkg: String, label: String) {
    val shadowPm = shadowOf(composeTestRule.activity.packageManager)
    val mainIntent = Intent(Intent.ACTION_MAIN).apply {
      addCategory(Intent.CATEGORY_LAUNCHER)
    }
    val cls = "$pkg.MainActivity"
    val appInfo = ApplicationInfo().apply {
      packageName = pkg
      nonLocalizedLabel = label
      flags = 0
    }
    val activityInfo = ActivityInfo().apply {
      packageName = pkg
      name = cls
      nonLocalizedLabel = label
      applicationInfo = appInfo
      exported = true
    }
    val resolveInfo = ResolveInfo().apply {
      this.activityInfo = activityInfo
      nonLocalizedLabel = label
    }
    shadowPm.addResolveInfoForIntent(mainIntent, resolveInfo)
    ComponentName(pkg, cls)
  }

  @Test
  fun `home screen absorbs system back and follows 3-tier lock app accessibility disclosure and preferences fallback`() {
    val activity = composeTestRule.activity
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_clock_area").assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_clock_text", useUnmergedTree = true).assertExists()
    composeTestRule.onNodeWithTag("home_date_text", useUnmergedTree = true).assertExists()
    composeTestRule.onNodeWithTag("home_alphabet_rail_container").assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_quick_actions_button").assertIsDisplayed()

    // Pressing system Back while resting on Home must NOT finish/reload MainActivity
    composeTestRule.runOnUiThread {
      activity.onBackPressedDispatcher.onBackPressed()
    }
    composeTestRule.waitForIdle()
    assertFalse("Back press on Home must not finish MainActivity", activity.isFinishing)
    composeTestRule.onNodeWithTag("home_screen").assertIsDisplayed()

    // Tier 2 (no Lock Screen app & Accessibility not yet declined): Power button opens prominent disclosure
    composeTestRule.onNodeWithContentDescription("Lock screen or hold for quick actions")
      .assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_quick_actions_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("accessibility_disclosure_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("accessibility_allow_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("accessibility_decline_button").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    // Tier 3 (user chose Not Now): bottom-right button smoothly switches to Preferences icon
    composeTestRule.onNodeWithTag("accessibility_disclosure_dialog").assertDoesNotExist()
    composeTestRule.waitUntil(timeoutMillis = 10_000L) {
      Thread.sleep(20)
      composeTestRule.onAllNodesWithContentDescription("Open Gliss Preferences or hold for quick actions")
        .fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithContentDescription("Open Gliss Preferences or hold for quick actions")
      .assertIsDisplayed()
    ShadowSystemClock.advanceBy(Duration.ofMillis(400))
    composeTestRule.onNodeWithTag("home_quick_actions_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_screen").assertIsDisplayed()

    // Verify offline Trust Shield card, Lock app picker, and Accessibility Lock row exist inside Preferences
    composeTestRule.onNodeWithTag("settings_trust_shield_card").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_accessibility_lock_row").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_lock_app_row").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("lock_app_picker_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("lock_dialog_cancel_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_back_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_screen").assertIsDisplayed()

    // Tier 1 (device has an installed Lock Screen app): Gliss auto-detects & prioritizes it, switching icon back to Power
    val customLockPkg = "com.example.lockscreenapp"
    registerApp(customLockPkg, "Touch Lock")
    activity.sendBroadcast(Intent(Intent.ACTION_PACKAGE_ADDED).apply {
      data = android.net.Uri.parse("package:$customLockPkg")
    })
    composeTestRule.waitForIdle()
    val viewModel = androidx.lifecycle.ViewModelProvider(activity)[com.example.ui.LauncherViewModel::class.java]
    composeTestRule.waitUntil(timeoutMillis = 10_000L) {
      Thread.sleep(25)
      composeTestRule.onAllNodesWithContentDescription("Lock screen or hold for quick actions")
        .fetchSemanticsNodes().isNotEmpty() &&
        viewModel.uiState.value.linkedLockApp?.packageName == customLockPkg
    }
    composeTestRule.waitForIdle()

    // Tapping Power directly launches the linked Lock Screen app (no setup dialog shown)
    composeTestRule.onNodeWithContentDescription("Lock screen or hold for quick actions")
      .assertIsDisplayed()
    ShadowSystemClock.advanceBy(Duration.ofMillis(400))
    composeTestRule.onNodeWithTag("home_quick_actions_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("accessibility_disclosure_dialog").assertDoesNotExist()
    composeTestRule.onNodeWithTag("lock_app_picker_dialog").assertDoesNotExist()
    val directLaunch = shadowOf(activity).nextStartedActivity
      ?: shadowOf(activity.application).nextStartedActivity
    assertEquals(customLockPkg, directLaunch?.component?.packageName)

    // Manual unlink via Preferences -> Linked Lock Screen App restores declined Preferences fallback cleanly
    composeTestRule.onNodeWithTag("home_quick_actions_button").performTouchInput { longClick() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("quick_actions_overlay").assertIsDisplayed()
    composeTestRule.onNodeWithTag("qa_lock_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("qa_calm_screen").assertDoesNotExist()
    composeTestRule.onNodeWithTag("qa_preferences").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_lock_app_row").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("lock_clear_link_button").assertIsDisplayed().performClick()
    composeTestRule.waitUntil(timeoutMillis = 10_000L) {
      Thread.sleep(25)
      composeTestRule.onAllNodesWithTag("lock_app_picker_dialog").fetchSemanticsNodes().isEmpty() &&
        viewModel.uiState.value.linkedLockApp == null
    }
    assertNull(viewModel.uiState.value.linkedLockApp)
    composeTestRule.onNodeWithTag("settings_back_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithContentDescription("Open Gliss Preferences or hold for quick actions")
      .assertIsDisplayed()

    // Quick Actions omits Screen Lock Settings cleanly and still provides Default Home switcher
    composeTestRule.onNodeWithTag("home_quick_actions_button").performTouchInput { longClick() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("quick_actions_overlay").assertIsDisplayed()
    composeTestRule.onNodeWithTag("qa_lock_settings").assertDoesNotExist()
    composeTestRule.onNodeWithTag("qa_default_home").assertIsDisplayed()
    composeTestRule.runOnUiThread {
      activity.onBackPressedDispatcher.onBackPressed()
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("quick_actions_overlay").assertDoesNotExist()
    composeTestRule.onNodeWithTag("home_screen").assertIsDisplayed()
  }

  @Test
  fun `open drawer search empty state and return home`() {
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_drawer_handle").assertDoesNotExist()

    // Direct swipe up on Home screen must not open the drawer
    composeTestRule.onNodeWithTag("home_screen").performTouchInput {
      val centerX = width / 2f
      down(androidx.compose.ui.geometry.Offset(centerX, height * 0.7f))
      moveBy(androidx.compose.ui.geometry.Offset(0f, -height * 0.35f))
      up()
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("app_drawer_screen").assertDoesNotExist()

    // Only the alphabet rail opens the drawer from Home
    composeTestRule.onNodeWithTag("alphabet_rail").performTouchInput {
      click(centerRight)
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("app_drawer_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("drawer_search_button").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("drawer_search_input").assertIsDisplayed()
    composeTestRule.onNodeWithTag("drawer_search_input").performTextInput("zzzz_no_match")
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("search_empty_state").assertIsDisplayed()
    composeTestRule.onNodeWithTag("search_clear_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("search_close_button").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("drawer_close_handle").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_screen").assertIsDisplayed()

    // Hidden left-edge alphabet rail opens drawer with zero duplicate right-side alphabet rails (<= 1, never 2!)
    composeTestRule.onNodeWithTag("home_left_alphabet_rail_container").assertIsDisplayed()
    composeTestRule.onNodeWithTag("left_alphabet_rail").performTouchInput {
      down(centerLeft)
      moveBy(androidx.compose.ui.geometry.Offset(40f, 60f))
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("app_drawer_screen").assertIsDisplayed()
    org.junit.Assert.assertTrue(
      composeTestRule.onAllNodesWithTag("alphabet_rail").fetchSemanticsNodes().size <= 1
    )
    composeTestRule.onNodeWithTag("left_alphabet_rail").performTouchInput {
      up()
    }
    composeTestRule.waitForIdle()
    org.junit.Assert.assertTrue(
      composeTestRule.onAllNodesWithTag("alphabet_rail").fetchSemanticsNodes().size <= 1
    )
    composeTestRule.onNodeWithTag("drawer_app_list").performTouchInput {
      swipeDown()
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("app_drawer_screen").assertDoesNotExist()
    composeTestRule.onNodeWithTag("home_screen").assertIsDisplayed()
  }

  @Test
  fun `long press power opens quick actions preferences wallpaper studio and favorites manager`() {
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_quick_actions_button").performTouchInput { longClick() }
    composeTestRule.waitForIdle()

    // Gliss Preferences sits prominently at the very top of Quick Actions (above Lock Screen),
    // and Guided Feature Tour is removed from Quick Actions.
    val prefsTop = composeTestRule.onNodeWithTag("qa_preferences").assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top
    val lockTop = composeTestRule.onNodeWithTag("qa_lock_screen").assertIsDisplayed().fetchSemanticsNode().boundsInRoot.top
    org.junit.Assert.assertTrue(
      "Expected Gliss Preferences ($prefsTop) to be placed above Lock Screen ($lockTop) in Quick Actions",
      prefsTop < lockTop
    )
    composeTestRule.onNodeWithTag("qa_walkthrough").assertDoesNotExist()

    composeTestRule.onNodeWithTag("qa_preferences").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_screen").assertIsDisplayed()

    // Defaults to Balanced and can switch to Eco and back
    composeTestRule.onNodeWithTag("perf_mode_balanced").assertIsDisplayed()
    composeTestRule.onNodeWithTag("perf_mode_eco").assertIsDisplayed().performClick()
    composeTestRule.waitUntil(timeoutMillis = 10_000L) {
      Thread.sleep(20)
      composeTestRule.onAllNodesWithText("Eco active", substring = true)
        .fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithText("Eco active", substring = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("perf_mode_balanced").performClick()
    composeTestRule.waitUntil(timeoutMillis = 10_000L) {
      Thread.sleep(20)
      composeTestRule.onAllNodesWithText("Balanced active", substring = true)
        .fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithText("Balanced active", substring = true).assertIsDisplayed()

    // Alphabet Focus Blur, Haptic Feel presets & GitHub-tag BuildConfig version are accessible in Preferences
    composeTestRule.onNodeWithTag("focus_blur_deep").performScrollTo().assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("haptic_profile_crisp").performScrollTo().assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_lock_app_row").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_version_info").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Gliss Launcher v${BuildConfig.VERSION_NAME}", substring = true).assertIsDisplayed()

    composeTestRule.onNodeWithTag("settings_back_button").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("home_quick_actions_button").performTouchInput { longClick() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("qa_wallpaper").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("wallpaper_studio_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("wallpaper_back_button").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("home_quick_actions_button").performTouchInput { longClick() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("qa_favorites").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("favorites_manager_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("favorites_back_button").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("home_screen").assertIsDisplayed()
  }

  @Test
  fun `interactive walkthrough tour launches steps navigates and replays from quick actions`() {
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_start_tour_button").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("walkthrough_overlay").assertIsDisplayed()
    composeTestRule.onNodeWithTag("walkthrough_step_counter", useUnmergedTree = true).assertIsDisplayed()

    // Step forward through all 5 steps (music widget temporarily removed from tour) and finish
    repeat(4) {
      composeTestRule.onNodeWithTag("walkthrough_next_button").performClick()
      composeTestRule.waitForIdle()
    }
    composeTestRule.onNodeWithTag("walkthrough_back_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("walkthrough_done_button").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("walkthrough_overlay").assertDoesNotExist()
    composeTestRule.onNodeWithTag("home_screen").assertIsDisplayed()

    // Quick Actions omits Guided Tour cleanly; replay tour anytime from Preferences -> Guide & Version
    composeTestRule.onNodeWithTag("home_quick_actions_button").performTouchInput { longClick() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("qa_walkthrough").assertDoesNotExist()
    composeTestRule.onNodeWithTag("qa_preferences").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_walkthrough_row").performScrollTo().assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("walkthrough_overlay").assertIsDisplayed()
    composeTestRule.onNodeWithTag("walkthrough_skip_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("walkthrough_overlay").assertDoesNotExist()
  }

  @Test
  fun `preferences toggles control drawer top search bar visibility and home swipe up to open drawer`() {
    composeTestRule.waitForIdle()
    val viewModel = androidx.lifecycle.ViewModelProvider(composeTestRule.activity)[com.example.ui.LauncherViewModel::class.java]

    // Open Preferences from top of Quick Actions
    composeTestRule.onNodeWithTag("home_quick_actions_button").performTouchInput { longClick() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("qa_preferences").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    // 1. Disable top search bar in drawer (leaving bottom search button only)
    composeTestRule.onNodeWithTag("pref_drawer_top_search_bar").performScrollTo().assertIsDisplayed().performClick()
    waitUntilMainIdle { !viewModel.uiState.value.preferences.showDrawerTopSearchBar }

    // 2. Enable Swipe Up & Slide for opening the drawer from Home
    composeTestRule.onNodeWithTag("pref_drawer_open_swipe_and_slide").performScrollTo().assertIsDisplayed().performClick()
    waitUntilMainIdle { viewModel.uiState.value.preferences.swipeUpOpensDrawer }

    composeTestRule.onNodeWithTag("settings_back_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_screen").assertIsDisplayed()

    // Swiping up on Home now opens the App Drawer smoothly
    composeTestRule.onNodeWithTag("home_screen").performTouchInput {
      val centerX = width / 2f
      down(androidx.compose.ui.geometry.Offset(centerX, height * 0.72f))
      moveBy(androidx.compose.ui.geometry.Offset(0f, -height * 0.35f))
      advanceEventTime(20L)
      up()
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("app_drawer_screen").assertIsDisplayed()

    // Top search bar pill is hidden, while the bottom-right search button still opens Search
    composeTestRule.onNodeWithTag("drawer_quick_search_pill", useUnmergedTree = true).assertDoesNotExist()
    composeTestRule.onNodeWithTag("drawer_search_button").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("drawer_search_input").assertIsDisplayed()
    composeTestRule.onNodeWithTag("search_close_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("drawer_quick_search_pill", useUnmergedTree = true).assertDoesNotExist()

    // Return Home and switch back to Alphabet Slide only -> swipe up on Home no longer opens drawer
    composeTestRule.onNodeWithTag("drawer_close_handle").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("home_quick_actions_button").performTouchInput { longClick() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("qa_preferences").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("pref_drawer_open_slide_only").performScrollTo().performClick()
    waitUntilMainIdle { !viewModel.uiState.value.preferences.swipeUpOpensDrawer }
    composeTestRule.onNodeWithTag("settings_back_button").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("home_screen").performTouchInput {
      val centerX = width / 2f
      down(androidx.compose.ui.geometry.Offset(centerX, height * 0.72f))
      moveBy(androidx.compose.ui.geometry.Offset(0f, -height * 0.35f))
      advanceEventTime(20L)
      up()
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("app_drawer_screen").assertDoesNotExist()
  }

  /**
   * Robolectric runs tests on the main looper thread, so state that arrives from a background DataStore write
   * is only delivered when the looper is pumped. Idle it explicitly on every poll instead of relying on timing.
   */
  private fun waitUntilMainIdle(timeoutMillis: Long = 10_000L, condition: () -> Boolean) {
    composeTestRule.waitUntil(timeoutMillis) {
      Thread.sleep(20)
      shadowOf(android.os.Looper.getMainLooper()).idle()
      condition()
    }
  }

  @Test
  fun `skipping tour surfaces hold for preferences hint pill when power icon is active and dismisses on open`() {
    val activity = composeTestRule.activity
    val lockPkg = "com.example.lockscreenapp"
    registerApp(lockPkg, "Lock Screen")
    activity.sendBroadcast(Intent(Intent.ACTION_PACKAGE_ADDED).apply {
      data = android.net.Uri.parse("package:$lockPkg")
    })
    composeTestRule.waitForIdle()
    val viewModel = androidx.lifecycle.ViewModelProvider(activity)[com.example.ui.LauncherViewModel::class.java]
    waitUntilMainIdle {
      composeTestRule.onAllNodesWithContentDescription("Lock screen or hold for quick actions")
        .fetchSemanticsNodes().isNotEmpty() &&
        viewModel.uiState.value.linkedLockApp?.packageName == lockPkg
    }
    composeTestRule.waitForIdle()

    // User opens tour and immediately hits Skip
    composeTestRule.onNodeWithTag("home_start_tour_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("walkthrough_skip_button").performClick()
    composeTestRule.waitForIdle()
    // Skipping persists walkthroughCompleted asynchronously (DataStore on IO); wait for it and for the
    // walkthrough overlay to finish fading out so it can't swallow the next tap or keep the onboarding card up.
    waitUntilMainIdle {
      viewModel.uiState.value.preferences.walkthroughCompleted &&
        composeTestRule.onAllNodesWithTag("walkthrough_overlay").fetchSemanticsNodes().isEmpty()
    }
    composeTestRule.waitForIdle()
    // Dismiss onboarding card if still visible (e.g. when device has another default Home app) and wait until
    // the dismissal is persisted, since the hint pill only appears once the onboarding card is gone.
    if (composeTestRule.onAllNodesWithTag("onboarding_dismiss_button").fetchSemanticsNodes().isNotEmpty()) {
      composeTestRule.onNodeWithTag("onboarding_dismiss_button").performClick()
      waitUntilMainIdle {
        viewModel.uiState.value.preferences.onboardingDismissed
      }
      composeTestRule.waitForIdle()
    }

    // Subtle Hold ⏻ for Quick Actions hint appears cleanly above the Power icon
    try {
      waitUntilMainIdle {
        composeTestRule.onAllNodesWithTag("power_hold_hint_pill").fetchSemanticsNodes().isNotEmpty()
      }
    } catch (e: androidx.compose.ui.test.ComposeTimeoutException) {
      val s = viewModel.uiState.value
      val p = s.preferences
      throw AssertionError(
        "power_hold_hint_pill never appeared: isDefaultLauncher=${s.isDefaultLauncher}, " +
          "onboardingDismissed=${p.onboardingDismissed}, walkthroughCompleted=${p.walkthroughCompleted}, " +
          "quickActionsDiscovered=${p.quickActionsDiscovered}, quickActionMode=${p.quickActionMode}, " +
          "isDrawerOpen=${s.isDrawerOpen}, activeOverlay=${s.activeOverlay}, showWalkthrough=${s.showWalkthrough}",
        e
      )
    }
    composeTestRule.onNodeWithTag("power_hold_hint_pill").assertIsDisplayed()
    composeTestRule.onNodeWithText("Hold ⏻ for Quick Actions").assertIsDisplayed()

    // Tapping the hint action opens Quick Actions and permanently marks Quick Actions as discovered
    composeTestRule.onNodeWithTag("power_hold_hint_action").assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("quick_actions_overlay").assertIsDisplayed()
    waitUntilMainIdle {
      viewModel.uiState.value.preferences.quickActionsDiscovered
    }
    composeTestRule.runOnUiThread {
      activity.onBackPressedDispatcher.onBackPressed()
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("power_hold_hint_pill").assertDoesNotExist()
  }

  @Test
  fun `lock button responds on first off-center tap with slight upward wobble even when swipe up opens drawer`() {
    val activity = composeTestRule.activity
    val lockPkg = "com.example.lockscreenapp"
    registerApp(lockPkg, "Touch Lock")
    activity.sendBroadcast(Intent(Intent.ACTION_PACKAGE_ADDED).apply {
      data = android.net.Uri.parse("package:$lockPkg")
    })
    val viewModel = androidx.lifecycle.ViewModelProvider(activity)[com.example.ui.LauncherViewModel::class.java]
    viewModel.setSwipeUpOpensDrawer(true)
    waitUntilMainIdle {
      viewModel.uiState.value.preferences.swipeUpOpensDrawer &&
        viewModel.uiState.value.linkedLockApp?.packageName == lockPkg
    }
    composeTestRule.waitForIdle()

    // Tap near the outer rim with a slight upward drift (simulating a thumb stretch in the bottom-right corner)
    composeTestRule.onNodeWithTag("home_quick_actions_button").performTouchInput {
      val rimX = width * 0.88f
      val rimY = height * 0.22f
      down(androidx.compose.ui.geometry.Offset(rimX, rimY))
      advanceEventTime(40L)
      moveBy(androidx.compose.ui.geometry.Offset(0f, -20f))
      advanceEventTime(40L)
      up()
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("app_drawer_screen").assertDoesNotExist()
    val launched = shadowOf(activity).nextStartedActivity
      ?: shadowOf(activity.application).nextStartedActivity
    assertEquals(lockPkg, launched?.component?.packageName)
  }
}
