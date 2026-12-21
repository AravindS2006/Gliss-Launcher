package com.example

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.ResolveInfo
import android.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.text.font.FontWeight
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.core.graphics.AppIconCache
import com.example.data.preferences.PreferencesRepository
import com.example.ui.DrawerRowItem
import com.example.ui.LauncherViewModel
import com.example.ui.drawer.DrawerFocusAlphaKey
import com.example.ui.drawer.DrawerFocusBlurRadiusKey
import com.example.ui.drawer.buildOvpAppLabel
import com.example.ui.drawer.buildSearchHighlightedLabel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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
class DrawerCognitivePsychologyRobolectricTest {

  private val composeTestRule = createEmptyComposeRule()

  private val resetPreferencesRule = object : ExternalResource() {
    override fun before() {
      runBlocking {
        val repo = PreferencesRepository(ApplicationProvider.getApplicationContext())
        repo.resetAllForTest()
        repo.setSetupCompleted(true)
      }
    }
  }

  @get:Rule
  val ruleChain: RuleChain = RuleChain.outerRule(resetPreferencesRule).around(composeTestRule)

  private fun registerApps(context: Context, names: List<String>) {
    val shadowPm = shadowOf(context.packageManager)
    val mainIntent = Intent(Intent.ACTION_MAIN).apply {
      addCategory(Intent.CATEGORY_LAUNCHER)
    }
    for (name in names) {
      val pkg = "com.psych.${name.lowercase()}"
      val cls = "$pkg.MainActivity"
      val appInfo = ApplicationInfo().apply {
        packageName = pkg
        nonLocalizedLabel = name
        flags = 0
      }
      val activityInfo = ActivityInfo().apply {
        packageName = pkg
        this.name = cls
        nonLocalizedLabel = name
        applicationInfo = appInfo
        exported = true
      }
      val resolveInfo = ResolveInfo().apply {
        this.activityInfo = activityInfo
        nonLocalizedLabel = name
      }
      shadowPm.addResolveInfoForIntent(mainIntent, resolveInfo)
    }
  }

  @Test
  fun `chromatic accent extractor distinguishes brand hues and ignores pure greyscale icons`() {
    val greenPixels = IntArray(400) { Color.rgb(37, 211, 102) }
    val redPixels = IntArray(400) { Color.rgb(234, 67, 53) }
    val greyPixels = IntArray(400) { if (it % 2 == 0) Color.WHITE else Color.rgb(28, 28, 30) }

    val greenAccent = AppIconCache.extractDominantAccentColor(greenPixels, step = 1)
    val redAccent = AppIconCache.extractDominantAccentColor(redPixels, step = 1)
    val greyAccent = AppIconCache.extractDominantAccentColor(greyPixels, step = 1)

    assertNotNull("Expected vivid green icon to produce chromatic glass tint", greenAccent)
    assertNotNull("Expected vivid red icon to produce chromatic glass tint", redAccent)
    assertNull("Expected pure monochrome/greyscale icon to remain untinted glass", greyAccent)

    val greenHsv = FloatArray(3)
    val redHsv = FloatArray(3)
    Color.colorToHSV(greenAccent!!, greenHsv)
    Color.colorToHSV(redAccent!!, redHsv)

    assertTrue("Expected green hue around ~140 deg, was ${greenHsv[0]}", greenHsv[0] in 110f..170f)
    assertTrue("Expected red hue near 0/360 deg, was ${redHsv[0]}", redHsv[0] <= 25f || redHsv[0] >= 335f)
  }

  @Test
  fun `recent launch tracking maintains MRU order deduplicates and caps at four apps`() = runBlocking {
    val repo = PreferencesRepository(ApplicationProvider.getApplicationContext())
    repo.recordRecentLaunch("com.a/Main")
    repo.recordRecentLaunch("com.b/Main")
    repo.recordRecentLaunch("com.c/Main")
    repo.recordRecentLaunch("com.d/Main")
    repo.recordRecentLaunch("com.e/Main")
    // Re-launching com.c moves it back to index 0 without creating a duplicate
    repo.recordRecentLaunch("com.c/Main")

    val recents = repo.preferences.first().recentKeys
    assertEquals(listOf("com.c/Main", "com.e/Main", "com.d/Main", "com.b/Main"), recents)
  }

  @Test
  fun `ovp and search highlighting formatters preserve text and weight key anchor spans`() {
    val ovp = buildOvpAppLabel("Spotify")
    assertEquals("Spotify", ovp.text)
    assertEquals(FontWeight.SemiBold, ovp.spanStyles.first().item.fontWeight)
    assertEquals(0, ovp.spanStyles.first().start)
    assertEquals(1, ovp.spanStyles.first().end)

    val highlighted = buildSearchHighlightedLabel("Calculator", "cul")
    assertEquals("Calculator", highlighted.text)
    val matchSpan = highlighted.spanStyles.first { it.item.fontWeight == FontWeight.SemiBold }
    assertEquals(3, matchSpan.start)
    assertEquals(6, matchSpan.end)
  }

  @Test
  fun `drawer quick search pill opens search and recent strip renders MRU apps while preserving section offsets`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    registerApps(context, listOf("Alpha", "Calculator", "Gallery", "Spotify", "Weather"))
    val repo = PreferencesRepository(context)
    runBlocking {
      repo.recordRecentLaunch("com.psych.weather/com.psych.weather.MainActivity")
      repo.recordRecentLaunch("com.psych.spotify/com.psych.spotify.MainActivity")
    }

    ActivityScenario.launch(MainActivity::class.java).use { scenario ->
      var mainActivity: MainActivity? = null
      scenario.onActivity { mainActivity = it }
      val viewModel = androidx.lifecycle.ViewModelProvider(requireNotNull(mainActivity))[LauncherViewModel::class.java]

      composeTestRule.waitUntil(timeoutMillis = 10_000L) {
        Thread.sleep(20)
        !viewModel.uiState.value.isLoading &&
          viewModel.uiState.value.recentApps.size == 2
      }

      // RecentStrip is row 0, so Favorites ("★") or first letter section index shifts cleanly to >= 1
      val state = viewModel.uiState.value
      assertTrue("Expected RecentStrip at drawerRows[0]", state.drawerRows.firstOrNull() is DrawerRowItem.RecentStrip)
      val firstSectionIndex = state.sectionIndexMap.values.minOrNull() ?: 0
      assertTrue("Expected sectionIndexMap entries to account for RecentStrip offset", firstSectionIndex >= 1)

      // Open drawer by jumping to top section "A" so alphabet focus blur is active
      scenario.onActivity { viewModel.openDrawer(withSearch = false, jumpToSection = "A") }
      composeTestRule.waitUntil(timeoutMillis = 10_000L) {
        composeTestRule.onAllNodesWithTag("drawer_recent_strip", useUnmergedTree = true)
          .fetchSemanticsNodes().isNotEmpty()
      }
      composeTestRule.waitForIdle()
      val recentNode = composeTestRule.onNodeWithTag("drawer_recent_strip", useUnmergedTree = true)
        .assertIsDisplayed()
        .fetchSemanticsNode()
      assertEquals(0f, recentNode.config[DrawerFocusBlurRadiusKey], 0.001f)
      assertEquals(1f, recentNode.config[DrawerFocusAlphaKey], 0.001f)
      composeTestRule.onNodeWithTag("drawer_recent_app_com.psych.spotify", useUnmergedTree = true).assertIsDisplayed()
      composeTestRule.onNodeWithTag("drawer_recent_app_com.psych.weather", useUnmergedTree = true).assertIsDisplayed()

      // Hiding Spotify removes it from the Recent strip immediately
      scenario.onActivity {
        val spotify = viewModel.uiState.value.allApps.first { it.packageName == "com.psych.spotify" }
        viewModel.toggleHideApp(spotify)
      }
      composeTestRule.waitUntil(timeoutMillis = 10_000L) {
        org.robolectric.shadows.ShadowLooper.idleMainLooper()
        Thread.sleep(20)
        viewModel.uiState.value.recentApps.none { it.packageName == "com.psych.spotify" } &&
          composeTestRule.onAllNodesWithTag("drawer_recent_app_com.psych.spotify", useUnmergedTree = true)
            .fetchSemanticsNodes().isEmpty()
      }

      // Tapping the top Quick Search pill opens Search directly
      composeTestRule.onNodeWithTag("drawer_quick_search_pill", useUnmergedTree = true)
        .assertIsDisplayed()
        .performClick()
      composeTestRule.waitForIdle()
      composeTestRule.onNodeWithTag("drawer_search_input").assertIsDisplayed()
    }
  }

  @Test
  fun `obsidian mono silver relief preserves achromatic contrast and all three icon styles persist cleanly`() = runBlocking {
    // 1. Silver-halide relief produces crisp zero-color tonal separation from multi-color artwork
    val pixels = intArrayOf(
      Color.TRANSPARENT,
      Color.rgb(220, 40, 40),   // mid-dark saturated red petal
      Color.rgb(250, 220, 50),  // bright yellow petal
      Color.rgb(255, 255, 255)  // pure white highlight center
    )
    AppIconCache.applySilverReliefRamp(pixels, minLum = 0.28f, maxLum = 1f)
    assertEquals(0, Color.alpha(pixels[0]))
    for (idx in 1..3) {
      val r = Color.red(pixels[idx])
      val g = Color.green(pixels[idx])
      val b = Color.blue(pixels[idx])
      assertTrue("Expected pure achromatic monochrome pixel at $idx, got ($r,$g,$b)", kotlin.math.abs(r - g) <= 2 && kotlin.math.abs(r - b) <= 3)
    }
    assertTrue(
      "Expected brighter logo regions to map brighter than darker regions for shape recognition",
      Color.red(pixels[3]) > Color.red(pixels[1]) + 40
    )

    // 2. Default style is Obsidian Mono (PURE_MONO); Prism Glass (DOT_MONO) and Original remain selectable
    val repo = PreferencesRepository(ApplicationProvider.getApplicationContext())
    assertEquals(com.example.data.preferences.IconStyle.PURE_MONO, repo.preferences.first().iconStyle)

    repo.setIconStyle(com.example.data.preferences.IconStyle.DOT_MONO)
    assertEquals(com.example.data.preferences.IconStyle.DOT_MONO, repo.preferences.first().iconStyle)

    repo.setIconStyle(com.example.data.preferences.IconStyle.ORIGINAL)
    assertEquals(com.example.data.preferences.IconStyle.ORIGINAL, repo.preferences.first().iconStyle)

    repo.setIconStyle(com.example.data.preferences.IconStyle.PURE_MONO)
    assertEquals(com.example.data.preferences.IconStyle.PURE_MONO, repo.preferences.first().iconStyle)
  }
}
