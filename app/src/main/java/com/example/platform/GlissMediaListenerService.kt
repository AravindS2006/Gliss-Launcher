package com.example.platform

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/**
 * Strictly media-only NotificationListenerService required by Android solely so
 * [android.media.session.MediaSessionManager.getActiveSessions] can observe active media playback.
 *
 * Call-safety & battery-safety guarantee:
 * - [onNotificationPosted] and [onNotificationRemoved] are empty instant no-ops.
 * - Gliss NEVER reads, parses, stores, or acts on incoming Phone calls, WhatsApp calls,
 *   messages, OTPs, or any personal notifications.
 * - Zero PackageManager IPCs, zero wakelocks, and zero idle background work.
 */
class GlissMediaListenerService : NotificationListenerService() {

  override fun onListenerConnected() {
    super.onListenerConnected()
    isConnected = true
    connectionListener?.invoke(true)
  }

  override fun onListenerDisconnected() {
    isConnected = false
    connectionListener?.invoke(false)
    super.onListenerDisconnected()
  }

  override fun onNotificationPosted(sbn: StatusBarNotification?) {
    // Deliberate instant no-op: Gliss never inspects notifications or interferes with calls.
  }

  override fun onNotificationRemoved(sbn: StatusBarNotification?) {
    // Deliberate instant no-op.
  }

  companion object {
    private const val ENABLED_NOTIFICATION_LISTENERS_SETTING = "enabled_notification_listeners"

    @Volatile
    var isConnected: Boolean = false
      internal set

    @Volatile
    var connectionListener: ((Boolean) -> Unit)? = null

    fun componentName(context: Context): ComponentName =
      ComponentName(context.applicationContext ?: context, GlissMediaListenerService::class.java)

    /**
     * Checks whether the user enabled Gliss's media-only Notification Access entry in Android Settings.
     * Call off the UI thread (e.g. Dispatchers.IO) during launcher startup/resume.
     */
    fun isListenerEnabled(context: Context): Boolean {
      val appCtx = context.applicationContext ?: context
      val raw = runCatching {
        Settings.Secure.getString(appCtx.contentResolver, ENABLED_NOTIFICATION_LISTENERS_SETTING)
      }.getOrNull() ?: return false
      if (raw.isBlank()) return false
      val target = componentName(appCtx)
      return raw.split(':').any { entry ->
        val parsed = ComponentName.unflattenFromString(entry.trim())
        parsed != null &&
          parsed.packageName == target.packageName &&
          parsed.className == target.className
      }
    }

    /**
     * Opens Android's Notification Access settings screen so the user can toggle Gliss Media Controls.
     * On Android 11+ (R), hints the system to scroll to/highlight Gliss's entry when supported by OEMs.
     */
    fun createNotificationListenerSettingsIntent(context: Context): Intent {
      val target = componentName(context)
      return Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
          putExtra(
            Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
            target.flattenToString()
          )
        }
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
    }
  }
}
