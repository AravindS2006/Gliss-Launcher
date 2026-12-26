package com.example.platform

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.telecom.TelecomManager

data class CallingAppCandidate(
  val packageName: String,
  val label: String,
  val roleLabel: String
)

data class OemCallGuide(
  val deviceFamily: String,
  val summary: String,
  val checklist: List<String>
)

object CallCompatibilityHelper {

  private val knownVoipPackages = listOf(
    "com.whatsapp" to "WhatsApp",
    "com.whatsapp.w4b" to "WhatsApp Business",
    "org.telegram.messenger" to "Telegram",
    "org.telegram.messenger.web" to "Telegram",
    "com.google.android.apps.tachyon" to "Google Meet",
    "org.thoughtcrime.securesms" to "Signal",
    "com.truecaller" to "Truecaller"
  )

  private val fallbackDialerPackages = listOf(
    "com.google.android.dialer",
    "com.vivo.dialer",
    "com.samsung.android.dialer",
    "com.oneplus.dialer",
    "com.android.dialer",
    "com.android.contacts"
  )

  fun oemCallGuideFor(
    manufacturer: String = Build.MANUFACTURER.orEmpty(),
    brand: String = Build.BRAND.orEmpty()
  ): OemCallGuide {
    val vendor = "$manufacturer $brand".lowercase(java.util.Locale.ROOT)
    return when {
      vendor.contains("vivo") || vendor.contains("iqoo") -> OemCallGuide(
        deviceFamily = "Vivo / iQOO (Funtouch OS / OriginOS)",
        summary = "Vivo & iQOO aggressively pause background call screens under Battery Saver and link floating alerts to the stock launcher unless allowed on Phone & WhatsApp.",
        checklist = listOf(
          "Tap Pop-up below for Phone & WhatsApp → Incoming calls → enable Floating notifications & Lock screen.",
          "Tap Full-Screen / App Info → allow Display over other apps, Show on Lock screen & Background pop-ups.",
          "In App Info → Battery → select Unrestricted so Battery Saver never delays incoming calls."
        )
      )
      vendor.contains("xiaomi") || vendor.contains("redmi") || vendor.contains("poco") -> OemCallGuide(
        deviceFamily = "Xiaomi / HyperOS / MIUI",
        summary = "MIUI & HyperOS delay or hide incoming call pop-ups—especially in Battery Saver—unless background pop-ups and unrestricted battery are enabled per calling app.",
        checklist = listOf(
          "Tap App Info → Other permissions → allow Display pop-up windows while running in the background & Show on Lock screen.",
          "Tap Pop-up below → turn ON Floating notifications for Incoming calls.",
          "In App Info → Battery saver → select No restrictions for Phone & WhatsApp."
        )
      )
      vendor.contains("oneplus") || vendor.contains("oppo") || vendor.contains("realme") -> OemCallGuide(
        deviceFamily = "OnePlus / Oppo / Realme",
        summary = "ColorOS & OxygenOS throttle VoIP wake-ups and call screens in Battery Saver when calling apps stay in optimized battery mode.",
        checklist = listOf(
          "Tap Pop-up below → Incoming calls → enable Banner & Lock screen alerts.",
          "Tap Full-Screen below to verify full-screen call alerts are allowed.",
          "In App Info → Battery usage → enable Allow background activity."
        )
      )
      vendor.contains("samsung") -> OemCallGuide(
        deviceFamily = "Samsung One UI",
        summary = "Android 14+ & One UI can mute VoIP full-screen intents or delay incoming call UI if Sleeping apps or Battery Saver restrictions apply.",
        checklist = listOf(
          "Tap Pop-up below → Incoming calls → set to Alert & Show as pop-up.",
          "Tap Full-Screen below and make sure Phone & WhatsApp are allowed.",
          "In App Info → Battery → select Unrestricted."
        )
      )
      else -> OemCallGuide(
        deviceFamily = "Android 14+ Call Compatibility",
        summary = "Android 14+ and Battery Saver throttle Full-Screen Call intents unless notifications, full-screen alerts, and unrestricted battery are enabled on your Phone & VoIP apps.",
        checklist = listOf(
          "Tap Pop-up below for Phone & WhatsApp → verify Incoming calls is set to Urgent / Pop on screen.",
          "Tap Full-Screen below to confirm Full-screen notifications are allowed.",
          "Tap App Info below → Battery → choose Unrestricted so Battery Saver never delays ringing screens."
        )
      )
    }
  }

  fun discoverCallingApps(context: Context): List<CallingAppCandidate> {
    val pm = context.packageManager
    val seen = LinkedHashSet<String>()
    val result = ArrayList<CallingAppCandidate>()

    val defaultDialerPkg = resolveDefaultDialerPackage(context)
    if (defaultDialerPkg != null && seen.add(defaultDialerPkg)) {
      val label = resolvePackageLabel(pm, defaultDialerPkg) ?: "Phone"
      result.add(
        CallingAppCandidate(
          packageName = defaultDialerPkg,
          label = label,
          roleLabel = "Default Phone"
        )
      )
    } else {
      for (dialerPkg in fallbackDialerPackages) {
        if (seen.contains(dialerPkg)) continue
        val label = resolvePackageLabel(pm, dialerPkg)
        if (label != null && seen.add(dialerPkg)) {
          result.add(
            CallingAppCandidate(
              packageName = dialerPkg,
              label = label,
              roleLabel = "Phone"
            )
          )
          break
        }
      }
    }

    for ((pkg, defaultName) in knownVoipPackages) {
      if (seen.contains(pkg)) continue
      val label = resolvePackageLabel(pm, pkg)
      if (label != null && seen.add(pkg)) {
        result.add(
          CallingAppCandidate(
            packageName = pkg,
            label = label.ifBlank { defaultName },
            roleLabel = "VoIP & Calls"
          )
        )
      }
    }
    return result
  }

  fun resolveDefaultDialerPackage(context: Context): String? {
    val telecom = context.getSystemService(Context.TELECOM_SERVICE) as? TelecomManager
    val telecomPkg = runCatching { telecom?.defaultDialerPackage }.getOrNull()
    if (!telecomPkg.isNullOrBlank() && telecomPkg != "android") {
      return telecomPkg
    }
    val dialIntent = Intent(Intent.ACTION_DIAL)
    val resolved = runCatching {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.packageManager.resolveActivity(
          dialIntent,
          PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong())
        )
      } else {
        @Suppress("DEPRECATION")
        context.packageManager.resolveActivity(dialIntent, PackageManager.MATCH_DEFAULT_ONLY)
      }
    }.getOrNull()
    val pkg = resolved?.activityInfo?.packageName
    if (pkg.isNullOrBlank() || pkg == "android" || pkg.contains("resolver", ignoreCase = true)) {
      return null
    }
    return pkg
  }

  fun openCallingAppPackage(context: Context, packageName: String): Boolean {
    val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)?.apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK
    } ?: return false
    return runCatching {
      context.startActivity(launchIntent)
      true
    }.getOrDefault(false)
  }

  fun openAppNotificationSettings(context: Context, targetPackageName: String): Boolean {
    val intents = listOf(
      Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
        putExtra(Settings.EXTRA_APP_PACKAGE, targetPackageName)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      },
      createAppInfoIntent(targetPackageName)
    )
    return startFirstAvailable(context, intents)
  }

  fun openFullScreenOrNotificationSettings(context: Context, targetPackageName: String): Boolean {
    val candidates = buildList {
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
        add(
          Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT).apply {
            data = Uri.fromParts("package", targetPackageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
          }
        )
      }
      add(
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
          putExtra(Settings.EXTRA_APP_PACKAGE, targetPackageName)
          addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
      )
      add(createAppInfoIntent(targetPackageName))
    }
    return startFirstAvailable(context, candidates)
  }

  fun openAppInfoSettings(context: Context, targetPackageName: String): Boolean {
    return startFirstAvailable(context, listOf(createAppInfoIntent(targetPackageName)))
  }

  fun createAppInfoIntent(targetPackageName: String): Intent {
    return Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
      data = Uri.fromParts("package", targetPackageName, null)
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
  }

  private fun startFirstAvailable(context: Context, candidates: List<Intent>): Boolean {
    for (intent in candidates) {
      val ok = runCatching {
        context.startActivity(intent)
        true
      }.getOrDefault(false)
      if (ok) return true
    }
    return false
  }

  private fun resolvePackageLabel(pm: PackageManager, packageName: String): String? {
    return runCatching {
      val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
      } else {
        @Suppress("DEPRECATION")
        pm.getApplicationInfo(packageName, 0)
      }
      pm.getApplicationLabel(appInfo).toString().trim()
    }.getOrNull()?.takeIf { it.isNotEmpty() }
  }
}
