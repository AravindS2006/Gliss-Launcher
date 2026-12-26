package com.example.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Immutable
data class ClockSnapshot(
  val formattedTime: String,
  val formattedDate: String
)

private class CachedFormatters(
  val locale: Locale,
  val is24Hour: Boolean,
  val timeFormatter: SimpleDateFormat,
  val weekdayFormatter: SimpleDateFormat,
  val monthDayFormatter: SimpleDateFormat
)

private val formatterLock = Any()
private var cachedFormatters: CachedFormatters? = null

fun formatCurrentClockSnapshot(context: Context, nowMillis: Long = System.currentTimeMillis()): ClockSnapshot {
  val now = Date(nowMillis)
  val locale = androidx.core.os.ConfigurationCompat.getLocales(context.resources.configuration)[0]
    ?: Locale.getDefault()
  val is24Hour = DateFormat.is24HourFormat(context)
  return synchronized(formatterLock) {
    val active = cachedFormatters?.takeIf { it.locale == locale && it.is24Hour == is24Hour }
      ?: CachedFormatters(
        locale = locale,
        is24Hour = is24Hour,
        timeFormatter = SimpleDateFormat(if (is24Hour) "HH:mm" else "h:mm", locale),
        weekdayFormatter = SimpleDateFormat("EEE", locale),
        monthDayFormatter = SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, "MMMd"), locale)
      ).also { cachedFormatters = it }
    ClockSnapshot(
      formattedTime = active.timeFormatter.format(now),
      formattedDate = "${active.weekdayFormatter.format(now)} · ${active.monthDayFormatter.format(now)}"
    )
  }
}

@Composable
fun rememberSystemClockSnapshot(): ClockSnapshot {
  val context = LocalContext.current
  val lifecycleOwner = LocalLifecycleOwner.current
  var snapshot by remember { mutableStateOf(formatCurrentClockSnapshot(context)) }

  DisposableEffect(context, lifecycleOwner) {
    var lastMinuteBucket = System.currentTimeMillis() / 60_000L
    var isStarted = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
    var needsRefreshOnStart = false

    fun refreshIfChanged(force: Boolean = false) {
      val nowMillis = System.currentTimeMillis()
      val bucket = nowMillis / 60_000L
      if (!force && bucket == lastMinuteBucket) return
      lastMinuteBucket = bucket
      val next = formatCurrentClockSnapshot(context, nowMillis)
      if (next != snapshot) {
        snapshot = next
      }
    }

    val receiver = object : BroadcastReceiver() {
      override fun onReceive(ctx: Context?, intent: Intent?) {
        val action = intent?.action
        val force = action == Intent.ACTION_TIME_CHANGED ||
          action == Intent.ACTION_TIMEZONE_CHANGED ||
          action == Intent.ACTION_LOCALE_CHANGED
        if (!isStarted) {
          needsRefreshOnStart = true
          if (force) lastMinuteBucket = -1L
          return
        }
        refreshIfChanged(force = force)
      }
    }
    val filter = IntentFilter().apply {
      addAction(Intent.ACTION_TIME_TICK)
      addAction(Intent.ACTION_TIME_CHANGED)
      addAction(Intent.ACTION_TIMEZONE_CHANGED)
      addAction(Intent.ACTION_LOCALE_CHANGED)
    }

    // Register once for the Composable's lifetime (never register/unregister on ON_START/ON_STOP)
    // so opening or dismissing Recent Apps performs ZERO blocking AMS Binder IPCs on the UI thread.
    val receiverRegistered = runCatching {
      ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }.isSuccess

    val lifecycleObserver = LifecycleEventObserver { _, event ->
      when (event) {
        Lifecycle.Event.ON_START -> {
          isStarted = true
          val force = needsRefreshOnStart
          needsRefreshOnStart = false
          refreshIfChanged(force = force)
        }
        Lifecycle.Event.ON_STOP -> {
          isStarted = false
        }
        else -> Unit
      }
    }
    lifecycleOwner.lifecycle.addObserver(lifecycleObserver)

    onDispose {
      if (receiverRegistered) {
        runCatching { context.unregisterReceiver(receiver) }
      }
      lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
    }
  }

  return snapshot
}
