package com.example.data.apps

import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.LauncherApps
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Process
import android.os.SystemClock
import android.os.UserHandle
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

class AppRepository(
  private val context: Context,
  private val onIconsInvalidated: (String?) -> Unit = {}
) {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val _apps = MutableStateFlow<List<AppInfo>>(emptyList())
  val apps: StateFlow<List<AppInfo>> = _apps.asStateFlow()

  private val _isLoading = MutableStateFlow(true)
  val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

  private var lastLaunchElapsedMs: Long = 0L
  private var lastLaunchedComponent: String? = null

  private val launcherApps: LauncherApps? =
    context.getSystemService(Context.LAUNCHER_APPS_SERVICE) as? LauncherApps

  private val launcherAppsCallback = object : LauncherApps.Callback() {
    override fun onPackageRemoved(packageName: String?, user: UserHandle?) {
      onPackageMutation(packageName)
    }

    override fun onPackageAdded(packageName: String?, user: UserHandle?) {
      onPackageMutation(packageName)
    }

    override fun onPackageChanged(packageName: String?, user: UserHandle?) {
      onPackageMutation(packageName, isMinorChange = true)
    }

    override fun onPackagesAvailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) {
      onPackageMutation(null)
    }

    override fun onPackagesUnavailable(packageNames: Array<out String>?, user: UserHandle?, replacing: Boolean) {
      onPackageMutation(null)
    }
  }

  private val packageReceiver = object : BroadcastReceiver() {
    override fun onReceive(ctx: Context?, intent: Intent?) {
      val pkg = intent?.data?.schemeSpecificPart
      val isMinor = intent?.action == Intent.ACTION_PACKAGE_CHANGED
      onPackageMutation(pkg, isMinorChange = isMinor)
    }
  }

  private val systemStateReceiver = object : BroadcastReceiver() {
    override fun onReceive(ctx: Context?, intent: Intent?) {
      if (intent?.action == Intent.ACTION_EXTERNAL_APPLICATIONS_AVAILABLE ||
        intent?.action == Intent.ACTION_EXTERNAL_APPLICATIONS_UNAVAILABLE ||
        intent?.action == Intent.ACTION_USER_UNLOCKED
      ) {
        onIconsInvalidated(null)
      }
      onPackageMutation(null)
    }
  }

  private var registered = false
  private var callbackThread: HandlerThread? = null
  private var refreshJob: kotlinx.coroutines.Job? = null
  private var lastRefreshElapsedMs: Long = 0L
  private var lastMinorChangeElapsedMs: Long = 0L

  @Volatile
  private var isForeground: Boolean = true

  @Volatile
  private var pendingForegroundRefresh: Boolean = false

  private fun onPackageMutation(packageName: String?, isMinorChange: Boolean = false) {
    if (isMinorChange) {
      // OEM Battery Saver / Play Services fire ACTION_PACKAGE_CHANGED frequently for internal component
      // toggles; rate-limit strictly, invalidate only the specific package icon, and never queue a
      // full PackageManager re-scan on Home return from background churn.
      val now = SystemClock.elapsedRealtime()
      if (now - lastMinorChangeElapsedMs < 30_000L) return
      lastMinorChangeElapsedMs = now
      if (!packageName.isNullOrBlank()) {
        onIconsInvalidated(packageName)
      }
      if (isForeground && !packageName.isNullOrBlank()) {
        scheduleDebouncedRefresh(delayMs = 500L)
      }
      return
    }
    onIconsInvalidated(packageName)
    if (!isForeground) {
      pendingForegroundRefresh = true
      return
    }
    scheduleDebouncedRefresh()
  }

  fun setForeground(active: Boolean) {
    isForeground = active
    if (active && pendingForegroundRefresh) {
      pendingForegroundRefresh = false
      refreshApps()
    }
  }

  fun startObserving() {
    if (!registered) {
      registered = true
      val handlerThread = HandlerThread("GlissPackageObserver", Process.THREAD_PRIORITY_BACKGROUND).apply {
        start()
      }
      callbackThread = handlerThread
      val bgHandler = Handler(handlerThread.looper)
      runCatching {
        launcherApps?.registerCallback(launcherAppsCallback, bgHandler)
      }
      val packageFilter = IntentFilter().apply {
        addAction(Intent.ACTION_PACKAGE_ADDED)
        addAction(Intent.ACTION_PACKAGE_REMOVED)
        addAction(Intent.ACTION_PACKAGE_CHANGED)
        addAction(Intent.ACTION_PACKAGE_REPLACED)
        addDataScheme("package")
      }
      val systemFilter = IntentFilter().apply {
        addAction(Intent.ACTION_LOCALE_CHANGED)
        addAction(Intent.ACTION_EXTERNAL_APPLICATIONS_AVAILABLE)
        addAction(Intent.ACTION_EXTERNAL_APPLICATIONS_UNAVAILABLE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
          addAction(Intent.ACTION_USER_UNLOCKED)
        }
      }
      runCatching {
        ContextCompat.registerReceiver(context, packageReceiver, packageFilter, ContextCompat.RECEIVER_NOT_EXPORTED)
      }
      runCatching {
        ContextCompat.registerReceiver(context, systemStateReceiver, systemFilter, ContextCompat.RECEIVER_NOT_EXPORTED)
      }
    }
    refreshApps()
  }

  fun stopObserving() {
    if (!registered) return
    registered = false
    refreshJob?.cancel()
    refreshJob = null
    runCatching { launcherApps?.unregisterCallback(launcherAppsCallback) }
    runCatching { context.unregisterReceiver(packageReceiver) }
    runCatching { context.unregisterReceiver(systemStateReceiver) }
    runCatching { callbackThread?.quitSafely() }
    callbackThread = null
  }

  fun refreshIfNeeded(minIntervalMs: Long = 1_000L) {
    if (pendingForegroundRefresh || SystemClock.elapsedRealtime() - lastRefreshElapsedMs >= minIntervalMs) {
      pendingForegroundRefresh = false
      refreshApps()
    }
  }

  private fun scheduleDebouncedRefresh(delayMs: Long = 250L) {
    refreshJob?.cancel()
    refreshJob = scope.launch {
      kotlinx.coroutines.delay(delayMs)
      lastRefreshElapsedMs = SystemClock.elapsedRealtime()
      val discovered = queryLaunchableApps()
      _apps.value = discovered
      _isLoading.value = false
    }
  }

  fun refreshApps() {
    pendingForegroundRefresh = false
    lastRefreshElapsedMs = SystemClock.elapsedRealtime()
    refreshJob?.cancel()
    refreshJob = scope.launch {
      val discovered = queryLaunchableApps()
      _apps.value = discovered
      _isLoading.value = false
    }
  }

  suspend fun queryLaunchableApps(): List<AppInfo> = withContext(Dispatchers.IO) {
    val locale = androidx.core.os.ConfigurationCompat.getLocales(context.resources.configuration)[0]
      ?: Locale.getDefault()
    val ownPackage = context.packageName
    val pm = context.packageManager

    val launcherEntries = runCatching {
      launcherApps?.getActivityList(null, Process.myUserHandle()).orEmpty()
    }.getOrDefault(emptyList())

    val rawList: List<AppInfo> = if (launcherEntries.isNotEmpty()) {
      launcherEntries.mapNotNull { info ->
        runCatching {
          val component = info.componentName
          if (component.packageName == ownPackage) return@mapNotNull null
          val label = info.label?.toString()?.trim().takeUnless { it.isNullOrEmpty() }
            ?: component.packageName
          val isSystem = (info.applicationInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
          val appCategory = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            info.applicationInfo.category
          } else {
            -1
          }
          AppInfo(
            label = label,
            packageName = component.packageName,
            activityName = component.className,
            componentKey = "${component.packageName}/${component.className}",
            sectionChar = AppIndexHelper.computeSectionChar(label, locale),
            isSystemApp = isSystem,
            category = appCategory
          )
        }.getOrNull()
      }
    } else {
      val mainIntent = Intent(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_LAUNCHER)
      }
      val resolved = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
          pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
          @Suppress("DEPRECATION")
          pm.queryIntentActivities(mainIntent, 0)
        }
      }.getOrDefault(emptyList())
      resolved.mapNotNull { ri ->
        runCatching {
          val ai = ri.activityInfo ?: return@mapNotNull null
          if (ai.packageName == ownPackage) return@mapNotNull null
          val label = ri.loadLabel(pm)?.toString()?.trim().takeUnless { it.isNullOrEmpty() }
            ?: ai.packageName
          val appFlags = ai.applicationInfo?.flags ?: 0
          val appCategory = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            ai.applicationInfo?.category ?: -1
          } else {
            -1
          }
          AppInfo(
            label = label,
            packageName = ai.packageName,
            activityName = ai.name,
            componentKey = "${ai.packageName}/${ai.name}",
            sectionChar = AppIndexHelper.computeSectionChar(label, locale),
            isSystemApp = (appFlags and ApplicationInfo.FLAG_SYSTEM) != 0,
            category = appCategory
          )
        }.getOrNull()
      }
    }

    val deduplicated = rawList.distinctBy { it.componentKey }
    AppIndexHelper.sortAppsAlphabetically(deduplicated, locale)
  }

  fun launchApp(app: AppInfo, callerContext: Context = context): Boolean {
    val now = SystemClock.elapsedRealtime()
    if (lastLaunchedComponent == app.componentKey && now - lastLaunchElapsedMs < 350L) {
      // Duplicate tap swallowed: the first tap already launched the app, so this is not a failure.
      // Returning false here used to surface "<app> is unavailable" and re-open the lock app picker.
      return true
    }

    val component = ComponentName(app.packageName, app.activityName)
    val preserveTask = isCallingPackage(app.packageName)
    val launched = try {
      val launchIntent = Intent.makeMainActivity(component).apply {
        addFlags(
          if (preserveTask) Intent.FLAG_ACTIVITY_NEW_TASK
          else Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        )
      }
      callerContext.startActivity(launchIntent)
      true
    } catch (primaryEx: ActivityNotFoundException) {
      launchViaFallbacks(component, app.packageName, callerContext, primaryEx)
    } catch (_: SecurityException) {
      launchViaFallbacks(component, app.packageName, callerContext, null)
    } catch (_: IllegalArgumentException) {
      launchViaFallbacks(component, app.packageName, callerContext, null)
    } catch (_: Throwable) {
      launchViaFallbacks(component, app.packageName, callerContext, null)
    }
    // Only arm the debounce after a successful launch so a failed attempt can be retried immediately.
    if (launched) {
      lastLaunchedComponent = app.componentKey
      lastLaunchElapsedMs = now
    }
    return launched
  }

  private fun isCallingPackage(pkg: String): Boolean {
    return pkg in CALLING_PACKAGES ||
      pkg.contains("dialer", ignoreCase = true) ||
      pkg.contains("incallui", ignoreCase = true) ||
      pkg.contains("telecom", ignoreCase = true)
  }

  private companion object {
    val CALLING_PACKAGES = setOf(
      "com.whatsapp",
      "com.whatsapp.w4b",
      "org.telegram.messenger",
      "org.telegram.messenger.web",
      "com.google.android.apps.tachyon",
      "org.thoughtcrime.securesms",
      "com.truecaller",
      "com.discord",
      "com.viber.voip",
      "com.facebook.orca",
      "us.zoom.videomeetings",
      "com.google.android.dialer",
      "com.android.dialer",
      "com.vivo.dialer",
      "com.samsung.android.dialer",
      "com.oneplus.dialer"
    )
  }

  /**
   * Brings an app (such as Phone, WhatsApp, or Telegram during a ringing/ongoing call) to the
   * foreground without [Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED] so an active InCall/VoIP
   * screen is never reset to the main tab.
   */
  fun launchPackageResumingExistingTask(packageName: String, callerContext: Context = context): Boolean {
    val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName)?.apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK
    } ?: return false
    return runCatching {
      callerContext.startActivity(launchIntent)
      true
    }.getOrElse {
      runCatching {
        val component = launchIntent.component ?: return@getOrElse false
        launcherApps?.startMainActivity(component, Process.myUserHandle(), null, null)
        true
      }.getOrDefault(false)
    }
  }

  private fun launchViaFallbacks(
    component: ComponentName,
    packageName: String,
    callerContext: Context,
    primaryFailure: ActivityNotFoundException?
  ): Boolean {
    // Fallback 1: Official LauncherApps API (handles activity-alias & OEM launcher restrictions cleanly)
    val startedByLauncherApps = runCatching {
      val lApps = launcherApps ?: return@runCatching false
      val exists = lApps.getActivityList(packageName, Process.myUserHandle())
        ?.any { it.componentName == component } == true
      if (exists) {
        lApps.startMainActivity(component, Process.myUserHandle(), null, null)
        true
      } else {
        false
      }
    }.getOrDefault(false)
    if (startedByLauncherApps) return true

    // Fallback 2: PackageManager default launch intent (recovers if an app updated its main activity class name)
    val preserveTask = isCallingPackage(packageName)
    val startedByPackage = runCatching {
      val fallbackIntent = context.packageManager.getLaunchIntentForPackage(packageName)?.apply {
        addFlags(
          if (preserveTask) Intent.FLAG_ACTIVITY_NEW_TASK
          else Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED
        )
      } ?: return@runCatching false
      callerContext.startActivity(fallbackIntent)
      true
    }.getOrDefault(false)
    if (startedByPackage) {
      refreshApps()
      return true
    }

    if (primaryFailure != null) {
      refreshApps()
    }
    return false
  }
}
