package com.example

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read app name verify package id HOME intent filter and Play-compliant scoped permissions`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Gliss Launcher", appName)
    assertEquals("com.gliss.launcher", context.packageName)

    val homeIntent = Intent(Intent.ACTION_MAIN).apply {
      addCategory(Intent.CATEGORY_HOME)
      addCategory(Intent.CATEGORY_DEFAULT)
    }
    val matches = context.packageManager.queryIntentActivities(
      homeIntent,
      PackageManager.MATCH_DEFAULT_ONLY
    )
    assertTrue(matches.any { it.activityInfo.packageName == context.packageName })

    val pkgInfo = context.packageManager.getPackageInfo(
      context.packageName,
      PackageManager.GET_PERMISSIONS or PackageManager.GET_SERVICES or PackageManager.GET_RECEIVERS
    )
    val internalCorePermission = "${context.packageName}.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION"
    val requested = pkgInfo.requestedPermissions?.toList().orEmpty()
      .filterNot { it == internalCorePermission }
    assertTrue("Expected zero manifest <uses-permission> declarations, found: $requested", requested.isEmpty())
    assertFalse(requested.any { it.startsWith("android.permission.") })
    assertFalse(requested.contains(android.Manifest.permission.WRITE_SETTINGS))
    assertFalse(requested.contains(android.Manifest.permission.REQUEST_DELETE_PACKAGES))
    assertFalse(requested.contains(android.Manifest.permission.INTERNET))

    assertFalse(requested.contains(android.Manifest.permission.SYSTEM_ALERT_WINDOW))
    assertFalse(requested.contains(android.Manifest.permission.READ_CALL_LOG))
    assertFalse(requested.contains(android.Manifest.permission.READ_PHONE_STATE))
    assertFalse(requested.contains(android.Manifest.permission.CALL_PHONE))
    assertFalse(requested.contains(android.Manifest.permission.QUERY_ALL_PACKAGES))

    // Verify ONLY the two strictly scoped, optional services are declared:
    // 1. GlissLockAccessibilityService (not exported, one-tap screen lock)
    // 2. GlissMediaListenerService (exported, media-only NotificationListenerService with no-op notification callbacks)
    val services = pkgInfo.services?.toList().orEmpty().sortedBy { it.name }
    assertEquals("Expected only the two optional Gliss services, found: ${services.map { it.name }}", 2, services.size)
    val lockService = services.single { it.name == "com.example.platform.GlissLockAccessibilityService" }
    assertFalse("Accessibility service must not be exported", lockService.exported)
    assertEquals(android.Manifest.permission.BIND_ACCESSIBILITY_SERVICE, lockService.permission)

    val mediaService = services.single { it.name == "com.example.platform.GlissMediaListenerService" }
    assertTrue("Media NotificationListenerService must be exported for system binding", mediaService.exported)
    assertEquals(android.Manifest.permission.BIND_NOTIFICATION_LISTENER_SERVICE, mediaService.permission)
    assertFalse(services.any { it.name.contains("CallListener", ignoreCase = true) })

    val receiverPermissions = pkgInfo.receivers?.mapNotNull { it.permission }.orEmpty()
    assertFalse(receiverPermissions.contains(android.Manifest.permission.BIND_DEVICE_ADMIN))

    assertTrue(BuildConfig.VERSION_NAME.isNotBlank())
    assertTrue("Expected positive VERSION_CODE for any GitHub tag, was ${BuildConfig.VERSION_CODE}", BuildConfig.VERSION_CODE >= 1)
  }
}
