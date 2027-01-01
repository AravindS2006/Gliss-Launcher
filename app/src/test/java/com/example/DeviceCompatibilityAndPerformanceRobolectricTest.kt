package com.example

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import com.example.data.wallpaper.WallpaperProcessor
import com.example.platform.DeviceCompatibilityGuide
import com.example.platform.GlissLockAccessibilityService
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DeviceCompatibilityAndPerformanceRobolectricTest {

  @Test
  fun `accessibility settings intent includes highlight extras targeting GlissLockAccessibilityService`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val intent = GlissLockAccessibilityService.createAccessibilitySettingsIntent(context)
    val expected = ComponentName(
      context.packageName,
      GlissLockAccessibilityService::class.java.name
    ).flattenToString()

    assertEquals(Settings.ACTION_ACCESSIBILITY_SETTINGS, intent.action)
    assertEquals(expected, intent.getStringExtra(GlissLockAccessibilityService.EXTRA_FRAGMENT_ARG_KEY))
    val args = intent.getBundleExtra(GlissLockAccessibilityService.EXTRA_SHOW_FRAGMENT_ARGS)
    assertNotNull(args)
    assertEquals(expected, args?.getString(GlissLockAccessibilityService.EXTRA_FRAGMENT_ARG_KEY))
  }

  @Test
  fun `oem accessibility guide provides exact manufacturer menu names and service label`() {
    val samsung = DeviceCompatibilityGuide.accessibilityGuideFor("samsung", "samsung")
    assertEquals("Installed apps", samsung.menuSectionName)
    assertTrue(samsung.steps.any { it.contains(DeviceCompatibilityGuide.SERVICE_DISPLAY_NAME) })

    val xiaomi = DeviceCompatibilityGuide.accessibilityGuideFor("Xiaomi", "Redmi")
    assertEquals("Downloaded apps", xiaomi.menuSectionName)
    assertTrue(xiaomi.restrictedSettingHint.contains("Allow restricted settings"))

    val oneplus = DeviceCompatibilityGuide.accessibilityGuideFor("OnePlus", "OnePlus")
    assertEquals("Downloaded apps", oneplus.menuSectionName)
    assertTrue(oneplus.steps.isNotEmpty())

    val pixel = DeviceCompatibilityGuide.accessibilityGuideFor("Google", "google")
    assertEquals("Downloaded apps", pixel.menuSectionName)
    assertTrue(pixel.restrictedSettingHint.contains("Open App Info"))
  }

  @Test
  fun `gesture navigation oem restriction detector accurately flags Xiaomi MIUI HyperOS devices`() {
    assertTrue(DeviceCompatibilityGuide.isGestureRestrictedByOem("Xiaomi", "Xiaomi"))
    assertTrue(DeviceCompatibilityGuide.isGestureRestrictedByOem("Xiaomi", "POCO"))
    assertTrue(DeviceCompatibilityGuide.isGestureRestrictedByOem("Redmi", "Redmi"))
    assertFalse(DeviceCompatibilityGuide.isGestureRestrictedByOem("Google", "google"))
    assertFalse(DeviceCompatibilityGuide.isGestureRestrictedByOem("samsung", "samsung"))
    assertFalse(DeviceCompatibilityGuide.isGestureRestrictedByOem("OnePlus", "OnePlus"))
  }

  @Test
  fun `theme enables windowShowWallpaper so SystemUI Recents keeps wallpaper surface active`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val typed = context.theme.obtainStyledAttributes(
      R.style.Theme_MistLauncher,
      intArrayOf(android.R.attr.windowShowWallpaper)
    )
    try {
      assertTrue(
        "Theme.MistLauncher must enable android:windowShowWallpaper to prevent Recents flash & lag",
        typed.getBoolean(0, false)
      )
    } finally {
      typed.recycle()
    }
  }

  @Test
  fun `wallpaper processor pre-bakes home and drawer bitmaps and exports FileProvider uri for system sync`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val processor = WallpaperProcessor(context)
    val processed = processor.loadProcessedWallpaper(
      customPath = null,
      grayscale = true,
      blurIntensity = 0.78f,
      lowEffectsMode = false
    )
    assertNotNull("Expected pre-baked home wallpaper bitmap", processed.homeBitmap)
    assertNotNull("Expected pre-baked frosted drawer bitmap", processed.drawerBlurredBitmap)
    assertEquals(
      "Home wallpaper must be full 32-bit ARGB_8888 to prevent RGB_565 green/magenta banding strips",
      androidx.compose.ui.graphics.ImageBitmapConfig.Argb8888,
      processed.homeBitmap?.config
    )
    assertEquals(
      "Blurred drawer wallpaper must be full 32-bit ARGB_8888 to prevent dark contour banding strips",
      androidx.compose.ui.graphics.ImageBitmapConfig.Argb8888,
      processed.drawerBlurredBitmap?.config
    )

    val syncUri = processor.exportActiveWallpaperForSystemSync(
      customPath = null,
      grayscale = true,
      darkening = 0.14f
    )
    assertNotNull("Expected FileProvider content URI for zero-permission system wallpaper sync", syncUri)
    assertEquals("content", syncUri?.scheme)
    assertEquals("${context.packageName}.fileprovider", syncUri?.authority)
  }
}
