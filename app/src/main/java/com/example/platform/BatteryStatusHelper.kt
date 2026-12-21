package com.example.platform

import android.content.Context
import android.content.Intent
import android.os.BatteryManager
import android.provider.Settings
import com.example.data.workspace.BatterySnapshot

/**
 * Zero-permission, foreground-only battery snapshot helper.
 * Reads sticky ACTION_BATTERY_CHANGED intent without spawning any background service or polling loop.
 */
object BatteryStatusHelper {

  fun readSnapshot(intent: Intent?): BatterySnapshot {
    if (intent == null) return BatterySnapshot()
    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
    val percent = if (level >= 0 && scale > 0) {
      ((level * 100f) / scale.toFloat()).toInt().coerceIn(0, 100)
    } else {
      -1
    }
    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
    val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
      status == BatteryManager.BATTERY_STATUS_FULL
    val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
    return BatterySnapshot(
      percent = percent,
      isCharging = isCharging,
      temperatureTenthsC = tempTenths
    )
  }

  fun openBatterySettings(context: Context): Boolean {
    val candidates = listOf(
      Intent(Intent.ACTION_POWER_USAGE_SUMMARY),
      Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS),
      Intent(Settings.ACTION_SETTINGS)
    )
    for (intent in candidates) {
      intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      if (runCatching { context.startActivity(intent) }.isSuccess) {
        return true
      }
    }
    return false
  }
}
