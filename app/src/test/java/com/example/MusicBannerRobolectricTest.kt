package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.preferences.PreferencesRepository
import com.example.platform.GlissMediaListenerService
import com.example.platform.MediaPlaybackRegistry
import com.example.platform.NowPlayingMediaState
import com.example.platform.formatMediaTime
import com.example.platform.shouldShowMusicBanner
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
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class MusicBannerRobolectricTest {

  private val composeTestRule = createAndroidComposeRule<MainActivity>()

  private val resetRule = object : ExternalResource() {
    override fun before() {
      MediaPlaybackRegistry.clear()
      runBlocking {
        val repo = PreferencesRepository(ApplicationProvider.getApplicationContext())
        repo.resetAllForTest()
        repo.setSetupCompleted(true)
        repo.setOnboardingDismissed(true)
      }
    }

    override fun after() {
      MediaPlaybackRegistry.clear()
    }
  }

  @get:Rule
  val ruleChain: RuleChain = RuleChain.outerRule(resetRule).around(composeTestRule)

  private fun samplePlayingTrack(
    isPlaying: Boolean = true,
    positionMs: Long = 84_000L,
    durationMs: Long = 225_000L,
    canSeek: Boolean = true
  ) = NowPlayingMediaState(
    sessionKey = "com.spotify.music|Midnight Glass|Velvet Echo|Obsidian",
    packageName = "com.spotify.music",
    appLabel = "Spotify",
    title = "Midnight Glass",
    artist = "Velvet Echo",
    album = "Obsidian",
    accentColorArgb = 0xFF6B8FD4.toInt(),
    isPlaying = isPlaying,
    positionMs = positionMs,
    durationMs = durationMs,
    lastPositionUpdateTimeMs = 10_000L,
    playbackSpeed = 1f,
    canSkipPrev = true,
    canSkipNext = true,
    canSeek = canSeek,
    volumePercent = 64
  )

  @Test
  fun `visibility policy and time interpolation match playing-only contract`() {
    val playing = samplePlayingTrack(isPlaying = true, positionMs = 30_000L, durationMs = 180_000L)
    val paused = samplePlayingTrack(isPlaying = false, positionMs = 30_000L, durationMs = 180_000L)

    assertFalse(shouldShowMusicBanner(null, musicBannerEnabled = true, showWhenPaused = false))
    assertFalse(shouldShowMusicBanner(paused, musicBannerEnabled = true, showWhenPaused = false))
    assertTrue(shouldShowMusicBanner(paused, musicBannerEnabled = true, showWhenPaused = true))
    assertTrue(shouldShowMusicBanner(playing, musicBannerEnabled = true, showWhenPaused = false))
    assertFalse(shouldShowMusicBanner(playing, musicBannerEnabled = false, showWhenPaused = true))

    val recentlyPaused = paused.copy(pausedAtElapsedRealtimeMs = 10_000L)
    assertTrue(
      shouldShowMusicBanner(
        recentlyPaused,
        musicBannerEnabled = true,
        showWhenPaused = false,
        nowElapsedRealtimeMs = 25_000L
      )
    )
    assertFalse(
      shouldShowMusicBanner(
        recentlyPaused,
        musicBannerEnabled = true,
        showWhenPaused = false,
        nowElapsedRealtimeMs = 45_000L
      )
    )

    assertEquals(35_000L, playing.computeLivePositionMs(nowElapsedRealtimeMs = 15_000L))
    assertEquals(180_000L, playing.computeLivePositionMs(nowElapsedRealtimeMs = 999_999L))
    assertEquals(30_000L, paused.computeLivePositionMs(nowElapsedRealtimeMs = 90_000L))
    assertEquals("1:24", formatMediaTime(84_000L))
    assertEquals("3:45", formatMediaTime(225_000L))
    assertEquals("1:02:05", formatMediaTime(3_725_000L))

    // Media-only service notifications must remain pure no-ops
    val listener = GlissMediaListenerService()
    listener.onNotificationPosted(null)
    listener.onNotificationRemoved(null)
  }

  @Test
  fun `music banner stays hidden when idle or paused and appears while playing`() {
    composeTestRule.onNodeWithTag("music_banner").assertDoesNotExist()

    composeTestRule.runOnUiThread {
      MediaPlaybackRegistry.updateForTest(samplePlayingTrack(isPlaying = false))
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("music_banner").assertDoesNotExist()

    composeTestRule.runOnUiThread {
      MediaPlaybackRegistry.updateForTest(samplePlayingTrack(isPlaying = true))
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("music_banner").assertIsDisplayed()
    composeTestRule.onNodeWithTag("music_banner_title", useUnmergedTree = true).assertTextContains("Midnight Glass")
    composeTestRule.onNodeWithTag("music_banner_artist", useUnmergedTree = true).assertTextContains("Velvet Echo")
    composeTestRule.onNodeWithTag("music_banner_artwork", useUnmergedTree = true).assertIsDisplayed()
    composeTestRule.onNodeWithTag("music_banner_play_pause").assertIsDisplayed()
    composeTestRule.onNodeWithTag("music_banner_next").assertIsDisplayed()
    composeTestRule.onNodeWithTag("music_banner_expand_toggle").assertIsDisplayed()
    composeTestRule.onNodeWithTag("music_banner_equalizer", useUnmergedTree = true).assertIsDisplayed()
  }

  @Test
  fun `tapping expand toggle reveals full controller with prev seekbar timestamps volume and open player`() {
    composeTestRule.runOnUiThread {
      MediaPlaybackRegistry.updateForTest(samplePlayingTrack(isPlaying = true))
    }
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("music_banner_expanded_controls").assertDoesNotExist()
    composeTestRule.onNodeWithTag("music_banner_expand_toggle").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("music_banner_expanded_controls").assertIsDisplayed()
    composeTestRule.onNodeWithTag("music_banner_prev").assertIsDisplayed()
    composeTestRule.onNodeWithTag("music_banner_seekbar").assertIsDisplayed()
    composeTestRule.onNodeWithTag("music_banner_elapsed_time").assertIsDisplayed()
    composeTestRule.onNodeWithTag("music_banner_total_time").assertTextContains("3:45")
    composeTestRule.onNodeWithTag("music_banner_rewind_10").assertIsDisplayed()
    composeTestRule.onNodeWithTag("music_banner_forward_10").assertIsDisplayed()
    composeTestRule.onNodeWithTag("music_banner_volume_slider").assertIsDisplayed()
    composeTestRule.onNodeWithTag("music_banner_mute_toggle").assertIsDisplayed()
    composeTestRule.onNodeWithTag("music_banner_open_app").assertIsDisplayed()

    // Collapse back to compact capsule
    composeTestRule.onNodeWithTag("music_banner_expand_toggle").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("music_banner_expanded_controls").assertDoesNotExist()
  }

  @Test
  fun `settings media section exposes toggles and Play-compliant disclosure dialog`() {
    composeTestRule.onNodeWithTag("home_quick_actions_button").performTouchInput { longClick() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("qa_preferences").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("settings_music_access_row").performScrollTo().assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("music_access_disclosure_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("music_disclosure_allow_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("music_disclosure_decline_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("music_access_disclosure_dialog").assertDoesNotExist()

    // Toggle Keep Visible When Paused ON and verify paused banner renders on Home
    composeTestRule.onNodeWithTag("pref_music_show_when_paused").performScrollTo().performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_back_button").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.runOnUiThread {
      MediaPlaybackRegistry.updateForTest(samplePlayingTrack(isPlaying = false))
    }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("music_banner").assertIsDisplayed()
  }
}
