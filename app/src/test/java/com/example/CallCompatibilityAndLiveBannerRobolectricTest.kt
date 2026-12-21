package com.example

import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.ResolveInfo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.test.core.app.ApplicationProvider
import com.example.data.apps.AppInfo
import com.example.data.apps.AppRepository
import com.example.data.wallpaper.WallpaperProcessor
import com.example.platform.CallCompatibilityHelper
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
import kotlin.math.max

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], qualifiers = "w411dp-h915dp-xxhdpi")
class CallCompatibilityAndLiveBannerRobolectricTest {

  private val composeTestRule = createAndroidComposeRule<MainActivity>()

  private val resetRule = object : ExternalResource() {
    override fun before() {
      runBlocking {
        val repo = com.example.data.preferences.PreferencesRepository(
          ApplicationProvider.getApplicationContext()
        )
        repo.resetAllForTest()
        repo.setSetupCompleted(true)
      }
    }
  }

  @get:Rule
  val ruleChain: RuleChain = RuleChain.outerRule(resetRule).around(composeTestRule)

  @Test
  fun `manifest isolates MainActivity and declares zero NotificationListenerService`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val pkgInfo = context.packageManager.getPackageInfo(
      context.packageName,
      PackageManager.GET_ACTIVITIES or PackageManager.GET_SERVICES
    )
    val mainInfo = pkgInfo.activities?.first { it.name == MainActivity::class.java.name }!!
    assertTrue(
      "MainActivity taskAffinity should be empty or isolated from default package affinity",
      mainInfo.taskAffinity.isNullOrEmpty()
    )
    assertTrue(
      "MainActivity should set FLAG_RESUME_WHILE_PAUSING so incoming call UI resumes immediately",
      (mainInfo.flags and ActivityInfo.FLAG_RESUME_WHILE_PAUSING) != 0
    )
    assertTrue(
      "MainActivity should exclude itself from Recents",
      (mainInfo.flags and ActivityInfo.FLAG_EXCLUDE_FROM_RECENTS) != 0
    )

    val services = pkgInfo.services?.toList().orEmpty()
    assertFalse(
      "Gliss must not run any call-interception listener service",
      services.any { it.name.contains("CallListener", ignoreCase = true) }
    )
    val nlsServices = services.filter {
      it.permission == android.Manifest.permission.BIND_NOTIFICATION_LISTENER_SERVICE
    }
    assertEquals("Expected only the media-only GlissMediaListenerService", 1, nlsServices.size)
    assertEquals("com.example.platform.GlissMediaListenerService", nlsServices.single().name)

    // Confirm onNotificationPosted / onNotificationRemoved are safe instant no-ops
    val mediaListener = com.example.platform.GlissMediaListenerService()
    mediaListener.onNotificationPosted(null)
    mediaListener.onNotificationRemoved(null)
  }

  @Test
  fun `oem call guide covers Battery Saver and native call alerts across major vendors`() {
    val vivoGuide = CallCompatibilityHelper.oemCallGuideFor(manufacturer = "vivo", brand = "iQOO")
    assertTrue(vivoGuide.deviceFamily.contains("Vivo / iQOO"))
    assertTrue(vivoGuide.summary.contains("Battery Saver"))
    assertTrue(vivoGuide.checklist.any { it.contains("WhatsApp") })

    val xiaomiGuide = CallCompatibilityHelper.oemCallGuideFor(manufacturer = "Xiaomi", brand = "Redmi")
    assertTrue(xiaomiGuide.deviceFamily.contains("Xiaomi"))
    assertTrue(xiaomiGuide.checklist.any { it.contains("No restrictions") })

    val genericGuide = CallCompatibilityHelper.oemCallGuideFor(manufacturer = "Google", brand = "Pixel")
    assertTrue(genericGuide.summary.contains("Battery Saver"))
    assertEquals(3, genericGuide.checklist.size)
  }

  @Test
  fun `app repository preserves calling app tasks without task reset while resetting standard apps`() {
    val context = composeTestRule.activity
    val shadowPm = shadowOf(context.packageManager)

    fun registerFakeApp(pkg: String, cls: String, label: String) {
      val pkgInfo = PackageInfo().apply {
        packageName = pkg
        applicationInfo = android.content.pm.ApplicationInfo().apply {
          packageName = pkg
          nonLocalizedLabel = label
        }
      }
      @Suppress("DEPRECATION")
      shadowPm.installPackage(pkgInfo)
      val launchIntent = Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_LAUNCHER)
        `package` = pkg
      }
      val ri = ResolveInfo().apply {
        activityInfo = ActivityInfo().apply {
          packageName = pkg
          name = cls
          exported = true
          applicationInfo = pkgInfo.applicationInfo
        }
      }
      @Suppress("DEPRECATION")
      shadowPm.addResolveInfoForIntent(launchIntent, ri)
    }

    registerFakeApp("com.whatsapp", "com.whatsapp.Main", "WhatsApp")
    registerFakeApp("com.google.android.dialer", "com.google.android.dialer.DialtactsActivity", "Phone")
    registerFakeApp("com.example.notes", "com.example.notes.NotesActivity", "Notes")

    val discovered = CallCompatibilityHelper.discoverCallingApps(context)
    assertTrue(discovered.any { it.packageName == "com.whatsapp" })

    val repo = AppRepository(context)

    // Calling apps (WhatsApp, Phone) must omit FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
    val waApp = AppInfo("WhatsApp", "com.whatsapp", "com.whatsapp.Main", "com.whatsapp/com.whatsapp.Main", "W", false)
    assertTrue(repo.launchApp(waApp, context))
    val waIntent = shadowOf(context).nextStartedActivity
      ?: shadowOf(context.application).nextStartedActivity
    assertNotNull(waIntent)
    assertEquals(0, waIntent!!.flags and Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)

    assertTrue(repo.launchPackageResumingExistingTask("com.google.android.dialer", context))
    val dialerIntent = shadowOf(context).nextStartedActivity
      ?: shadowOf(context.application).nextStartedActivity
    assertNotNull(dialerIntent)
    assertEquals(0, dialerIntent!!.flags and Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)

    // Non-calling app retains normal reset behavior
    val notesApp = AppInfo("Notes", "com.example.notes", "com.example.notes.NotesActivity", "com.example.notes/com.example.notes.NotesActivity", "N", false)
    assertTrue(repo.launchApp(notesApp, context))
    val notesIntent = shadowOf(context).nextStartedActivity
      ?: shadowOf(context.application).nextStartedActivity
    assertNotNull(notesIntent)
    assertTrue((notesIntent!!.flags and Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED) != 0)
  }

  @Test
  fun `battery saver wallpaper processor uses compact 720p decode and skips drawer blur`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val processor = WallpaperProcessor(context)
    processor.trimCache()
    val lowPowerWallpaper = processor.loadProcessedWallpaper(
      customPath = null,
      grayscale = false,
      blurIntensity = 0.78f,
      lowEffectsMode = true
    )
    assertNotNull(lowPowerWallpaper.homeBitmap)
    assertNull("Battery Saver / Low Power must skip blurred drawer bitmap allocation", lowPowerWallpaper.drawerBlurredBitmap)
    val bmp = lowPowerWallpaper.homeBitmap!!
    assertTrue(
      "Expected 720p cap in low-effects / Battery Saver mode, got ${bmp.width}x${bmp.height}",
      max(bmp.width, bmp.height) <= 720
    )
  }

  @Test
  fun `settings call compatibility dialog opens cleanly without custom call banner or disclosure`() {
    composeTestRule.onNodeWithTag("home_quick_actions_button").performTouchInput { longClick() }
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("qa_preferences").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("settings_call_compat_row").performScrollTo().assertIsDisplayed().performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("call_compatibility_dialog").assertIsDisplayed()
    composeTestRule.onNodeWithTag("call_oem_guide_card", useUnmergedTree = true).performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("call_compat_gliss_app_info_button").performScrollTo().assertIsDisplayed()
    composeTestRule.onNodeWithTag("enable_live_call_banner_button").assertDoesNotExist()
    composeTestRule.onNodeWithTag("call_banner_disclosure_dialog").assertDoesNotExist()
    composeTestRule.onNodeWithTag("live_call_banner").assertDoesNotExist()

    composeTestRule.onNodeWithTag("call_compat_close_button").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("call_compatibility_dialog").assertDoesNotExist()
  }
}
