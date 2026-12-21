package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.preferences.IconStyle
import com.example.data.preferences.PerformanceProfile
import com.example.data.preferences.PreferencesRepository
import com.example.ui.LauncherViewModel
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class PostInstallSetupRobolectricTest {

  private val composeTestRule = createAndroidComposeRule<MainActivity>()

  private val resetPreferencesRule = object : ExternalResource() {
    override fun before() {
      runBlocking {
        PreferencesRepository(ApplicationProvider.getApplicationContext()).resetAllForTest()
      }
    }
  }

  @get:Rule
  val ruleChain: RuleChain = RuleChain.outerRule(resetPreferencesRule).around(composeTestRule)

  private fun waitUntilMainIdle(timeoutMillis: Long = 10_000L, condition: () -> Boolean) {
    composeTestRule.waitUntil(timeoutMillis) {
      Thread.sleep(20)
      shadowOf(android.os.Looper.getMainLooper()).idle()
      condition()
    }
  }

  @Test
  fun `fresh install prompts user to choose drawer gesture theme performance search and guides properly`() {
    val viewModel = androidx.lifecycle.ViewModelProvider(composeTestRule.activity)[LauncherViewModel::class.java]

    // 1. Fresh install automatically opens the Post-Install Setup Wizard
    waitUntilMainIdle {
      composeTestRule.onAllNodesWithTag("setup_wizard_overlay").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithTag("setup_wizard_overlay").assertIsDisplayed()
    composeTestRule.onNodeWithTag("setup_step_title", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithText("How should apps open?", substring = true).assertIsDisplayed()

    // Verify clear explanation and selectable options for Alphabet Slide vs Swipe Up
    composeTestRule.onNodeWithTag("setup_drawer_slide_only").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("setup_drawer_swipe_and_slide").performScrollTo().assertIsDisplayed().performClick()
    waitUntilMainIdle { viewModel.uiState.value.preferences.swipeUpOpensDrawer }

    // Advance to Step 2: Theme, Icon Style & Wallpaper
    composeTestRule.onNodeWithTag("setup_next_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Pick your theme & look", substring = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("setup_icon_dot_mono").performScrollTo().assertIsDisplayed().performClick()
    composeTestRule.onNodeWithTag("setup_wall_color").performScrollTo().assertIsDisplayed().performClick()
    waitUntilMainIdle {
      val p = viewModel.uiState.value.preferences
      p.iconStyle == IconStyle.DOT_MONO && !p.grayscaleWallpaper && !p.useSystemWallpaper
    }

    // Advance to Step 3: Ultra-Smooth vs Low Power & Search Bar layout
    composeTestRule.onNodeWithTag("setup_next_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithText("Performance & search layout", substring = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("setup_perf_power_saver").performScrollTo().assertIsDisplayed().performClick()
    composeTestRule.onNodeWithTag("setup_search_bottom_only").performScrollTo().assertIsDisplayed().performClick()
    waitUntilMainIdle {
      val p = viewModel.uiState.value.preferences
      p.performanceProfile == PerformanceProfile.POWER_SAVER && !p.showDrawerTopSearchBar
    }

    // Advance to Step 4: Quick Control Guide reflects chosen Swipe Up + A-Z Slide mode & system actions
    composeTestRule.onNodeWithTag("setup_next_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("setup_guide_drawer_card", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithText("Open Apps: Swipe Up or Slide A–Z Edge", substring = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("setup_guide_power_card", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("setup_default_home_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("setup_call_compat_button").performScrollTo().assertIsDisplayed()

    // Finish Setup -> marks setupCompleted=true and lands on Home with applied choices
    composeTestRule.onNodeWithTag("setup_finish_button").performClick()
    waitUntilMainIdle {
      viewModel.uiState.value.preferences.setupCompleted &&
        composeTestRule.onAllNodesWithTag("setup_wizard_overlay").fetchSemanticsNodes().isEmpty()
    }
    composeTestRule.onNodeWithTag("home_screen").assertIsDisplayed()

    // Swiping up on Home now opens the App Drawer because the user chose Swipe Up & Alphabet Slide in Setup
    composeTestRule.onNodeWithTag("home_screen").performTouchInput {
      val centerX = width / 2f
      down(androidx.compose.ui.geometry.Offset(centerX, height * 0.72f))
      moveBy(androidx.compose.ui.geometry.Offset(0f, -height * 0.35f))
      advanceEventTime(20L)
      up()
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("app_drawer_screen").assertIsDisplayed()
    composeTestRule.onNodeWithTag("drawer_quick_search_pill", useUnmergedTree = true).assertDoesNotExist()
    composeTestRule.onNodeWithTag("drawer_close_handle").performClick()
    composeTestRule.waitForIdle()

    // Re-open Preferences -> Guide & Version -> First-Time Setup Wizard replays cleanly
    composeTestRule.onNodeWithTag("home_quick_actions_button").performTouchInput { longClick() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("qa_preferences").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_setup_wizard_row").performScrollTo().assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("setup_wizard_overlay").assertIsDisplayed()
    composeTestRule.onNodeWithTag("setup_skip_button").performClick()
    composeTestRule.waitForIdle()
    assertTrue(viewModel.uiState.value.preferences.setupCompleted)
  }

  @Test
  fun `skipping setup shows A-Z hint on Home and walkthrough tour clarifies swipe-up off with live toggle`() {
    val viewModel = androidx.lifecycle.ViewModelProvider(composeTestRule.activity)[LauncherViewModel::class.java]

    waitUntilMainIdle {
      composeTestRule.onAllNodesWithTag("setup_wizard_overlay").fetchSemanticsNodes().isNotEmpty()
    }
    composeTestRule.onNodeWithTag("setup_skip_button").performClick()
    waitUntilMainIdle {
      viewModel.uiState.value.preferences.setupCompleted &&
        composeTestRule.onAllNodesWithTag("setup_wizard_overlay").fetchSemanticsNodes().isEmpty()
    }

    // Because Swipe Up is OFF by default and tour is not yet completed, Home shows Slide A-Z edge hint & Setup Guide CTA
    assertFalse(viewModel.uiState.value.preferences.swipeUpOpensDrawer)
    composeTestRule.onNodeWithTag("home_alphabet_hint_pill").assertIsDisplayed()
    composeTestRule.onNodeWithTag("home_open_setup_button").assertIsDisplayed()

    // Launch Tour -> Step 3 explicitly states Swipe Up Is OFF and provides interactive switch
    composeTestRule.onNodeWithTag("home_start_tour_button").performClick()
    composeTestRule.waitForIdle()
    repeat(2) {
      composeTestRule.onNodeWithTag("walkthrough_next_button").performClick()
      composeTestRule.waitForIdle()
    }
    composeTestRule.onNodeWithText("Slide A–Z Edge (Swipe Up Is OFF)", substring = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("walkthrough_drawer_slide_only").assertIsDisplayed()
    composeTestRule.onNodeWithTag("walkthrough_drawer_swipe_and_slide").assertIsDisplayed().performClick()
    waitUntilMainIdle { viewModel.uiState.value.preferences.swipeUpOpensDrawer }
    composeTestRule.onNodeWithText("A–Z Edge Slide & Swipe Up Active", substring = true).assertIsDisplayed()

    composeTestRule.onNodeWithTag("walkthrough_skip_button").performClick()
    composeTestRule.waitForIdle()
    assertTrue(viewModel.uiState.value.preferences.walkthroughCompleted)
  }
}
