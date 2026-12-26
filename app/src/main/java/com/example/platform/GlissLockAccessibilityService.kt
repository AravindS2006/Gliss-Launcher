package com.example.platform

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityManager
import java.lang.ref.WeakReference

/**
 * Narrowly scoped Accessibility Service dedicated exclusively to locking the screen via
 * [AccessibilityService.GLOBAL_ACTION_LOCK_SCREEN] when the user taps the Gliss Launcher
 * lock button on devices without a dedicated Lock Screen app.
 *
 * Subscribes to zero accessibility events and sets `canRetrieveWindowContent="false"` so it
 * never reads screen content, keystrokes, or window hierarchy and consumes zero idle CPU.
 */
class GlissLockAccessibilityService : AccessibilityService() {

  override fun onServiceConnected() {
    super.onServiceConnected()
    instanceRef = WeakReference(this)
    // Explicitly enforce zero accessibility event subscriptions and scope packageNames to Gliss
    // so AccessibilityManagerService never dispatches cross-app events or wakes this process in background.
    runCatching {
      val info = serviceInfo ?: AccessibilityServiceInfo()
      info.eventTypes = 0
      info.feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
      info.notificationTimeout = 100
      info.packageNames = arrayOf(packageName)
      serviceInfo = info
    }
  }

  override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    // Intentionally empty: zero event types requested in XML config.
  }

  override fun onInterrupt() {
    // No ongoing accessibility feedback or gestures to interrupt.
  }

  override fun onUnbind(intent: Intent?): Boolean {
    clearInstance()
    return super.onUnbind(intent)
  }

  override fun onDestroy() {
    clearInstance()
    super.onDestroy()
  }

  private fun clearInstance() {
    if (instanceRef?.get() === this) {
      instanceRef = null
    }
  }

  companion object {
    @Volatile
    private var instanceRef: WeakReference<GlissLockAccessibilityService>? = null

    val isSupportedOnDevice: Boolean
      get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P

    fun lockScreenNow(): Boolean {
      if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
      val service = instanceRef?.get() ?: return false
      return runCatching {
        service.performGlobalAction(GLOBAL_ACTION_LOCK_SCREEN)
      }.getOrDefault(false)
    }

    fun isServiceEnabled(context: Context): Boolean {
      if (instanceRef?.get() != null) return true

      val expectedComponent = ComponentName(context, GlissLockAccessibilityService::class.java)
      val expectedFull = expectedComponent.flattenToString()
      val expectedShort = expectedComponent.flattenToShortString()
      val expectedClassName = GlissLockAccessibilityService::class.java.name

      val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager
      if (am != null) {
        val enabled = runCatching {
          am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        }.getOrDefault(emptyList())
        val matched = enabled.any { info ->
          val id = info.id.orEmpty()
          id.equals(expectedFull, ignoreCase = true) ||
            id.equals(expectedShort, ignoreCase = true) ||
            (info.resolveInfo?.serviceInfo?.let { si ->
              si.packageName == context.packageName && si.name == expectedClassName
            } == true)
        }
        if (matched) return true
      }

      val settingValue = runCatching {
        Settings.Secure.getString(
          context.contentResolver,
          Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        )
      }.getOrNull().orEmpty()

      if (settingValue.isBlank()) return false
      return settingValue.split(':').any { token ->
        val trimmed = token.trim()
        trimmed.equals(expectedFull, ignoreCase = true) ||
          trimmed.equals(expectedShort, ignoreCase = true)
      }
    }

    const val EXTRA_FRAGMENT_ARG_KEY = ":settings:fragment_args_key"
    const val EXTRA_SHOW_FRAGMENT_ARGS = ":settings:show_fragment_args"

    /**
     * Builds an Accessibility Settings intent that automatically scrolls to and highlights
     * Gliss One-Tap Screen Lock on Pixel, AOSP, OnePlus, Nothing, Motorola, and supported
     * Samsung/OEM builds, while cleanly falling back to the Accessibility Settings list on
     * devices that ignore highlight extras.
     */
    fun createAccessibilitySettingsIntent(context: Context? = null): Intent {
      return Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (context != null) {
          val componentName = ComponentName(
            context.packageName,
            GlissLockAccessibilityService::class.java.name
          ).flattenToString()
          putExtra(EXTRA_FRAGMENT_ARG_KEY, componentName)
          putExtra(
            EXTRA_SHOW_FRAGMENT_ARGS,
            android.os.Bundle().apply {
              putString(EXTRA_FRAGMENT_ARG_KEY, componentName)
            }
          )
        }
      }
    }
  }
}

data class OemAccessibilityGuide(
  val deviceFamily: String,
  val menuSectionName: String,
  val steps: List<String>,
  val restrictedSettingHint: String
)

object DeviceCompatibilityGuide {

  const val SERVICE_DISPLAY_NAME = "Gliss One-Tap Screen Lock"

  fun accessibilityGuideFor(
    manufacturer: String = Build.MANUFACTURER.orEmpty(),
    brand: String = Build.BRAND.orEmpty()
  ): OemAccessibilityGuide {
    val vendor = "$manufacturer $brand".lowercase(java.util.Locale.ROOT)
    return when {
      vendor.contains("samsung") -> OemAccessibilityGuide(
        deviceFamily = "Samsung One UI",
        menuSectionName = "Installed apps",
        steps = listOf(
          "Tap \"Installed apps\"",
          "Tap \"$SERVICE_DISPLAY_NAME\"",
          "Turn ON the top switch, then tap \"Allow\""
        ),
        restrictedSettingHint = "If the switch is greyed out (Restricted setting): tap Open App Info below → tap ⋮ (top-right) → Allow restricted settings → return here."
      )
      vendor.contains("xiaomi") || vendor.contains("redmi") || vendor.contains("poco") -> OemAccessibilityGuide(
        deviceFamily = "Xiaomi / HyperOS / MIUI",
        menuSectionName = "Downloaded apps",
        steps = listOf(
          "Tap \"Downloaded apps\"",
          "Tap \"$SERVICE_DISPLAY_NAME\"",
          "Turn ON \"Use $SERVICE_DISPLAY_NAME\" → wait & tap \"OK\""
        ),
        restrictedSettingHint = "If blocked by Restricted setting: tap Open App Info below → scroll down & enable \"Allow restricted settings\" → return here."
      )
      vendor.contains("oneplus") || vendor.contains("oppo") || vendor.contains("realme") -> OemAccessibilityGuide(
        deviceFamily = "OnePlus / Oppo / Realme",
        menuSectionName = "Downloaded apps",
        steps = listOf(
          "Tap \"Downloaded apps\" (or \"Installed services\")",
          "Tap \"$SERVICE_DISPLAY_NAME\"",
          "Turn ON \"$SERVICE_DISPLAY_NAME\" → tap \"Allow\""
        ),
        restrictedSettingHint = "If the toggle is locked (Restricted setting): tap Open App Info below → tap ⋮ (top-right) → Allow restricted settings → return here."
      )
      vendor.contains("vivo") || vendor.contains("iqoo") -> OemAccessibilityGuide(
        deviceFamily = "Vivo / iQOO",
        menuSectionName = "Downloaded apps",
        steps = listOf(
          "Scroll to \"Downloaded apps\" and tap \"$SERVICE_DISPLAY_NAME\"",
          "Turn ON \"Use $SERVICE_DISPLAY_NAME\"",
          "Tap \"Allow\" on the confirmation popup"
        ),
        restrictedSettingHint = "If greyed out: tap Open App Info below → tap ⋮ (top-right) → Allow restricted settings → return here."
      )
      vendor.contains("huawei") || vendor.contains("honor") -> OemAccessibilityGuide(
        deviceFamily = "Honor / Huawei",
        menuSectionName = "Installed services",
        steps = listOf(
          "Tap \"Installed services\" (or \"Downloaded apps\")",
          "Tap \"$SERVICE_DISPLAY_NAME\"",
          "Turn ON \"$SERVICE_DISPLAY_NAME\" → tap \"OK\""
        ),
        restrictedSettingHint = "If the toggle is disabled: tap Open App Info below → tap ⋮ (top-right) → Allow restricted settings → return here."
      )
      else -> OemAccessibilityGuide(
        deviceFamily = "Android Accessibility",
        menuSectionName = "Downloaded apps",
        steps = listOf(
          "Scroll to \"Downloaded apps\" → tap \"$SERVICE_DISPLAY_NAME\"",
          "Turn ON \"Use $SERVICE_DISPLAY_NAME\"",
          "Tap \"Allow\" on the confirmation popup"
        ),
        restrictedSettingHint = "On Android 13+: if the toggle is greyed out as a Restricted setting, tap Open App Info below → tap ⋮ (top-right) → Allow restricted settings."
      )
    }
  }

  /**
   * Returns true on OEM ROMs (Xiaomi MIUI/HyperOS, Redmi, Poco) whose SystemUI restricts
   * full-screen navigation gestures exclusively to the stock system launcher at the OS level.
   */
  fun isGestureRestrictedByOem(
    manufacturer: String = Build.MANUFACTURER.orEmpty(),
    brand: String = Build.BRAND.orEmpty()
  ): Boolean {
    val vendor = "$manufacturer $brand".lowercase(java.util.Locale.ROOT)
    return vendor.contains("xiaomi") || vendor.contains("redmi") || vendor.contains("poco")
  }
}
