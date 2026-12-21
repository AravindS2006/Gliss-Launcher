package com.example.platform

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.CalendarContract
import androidx.core.content.ContextCompat
import com.example.data.workspace.AgendaEventSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/**
 * Strictly opt-in, zero-background Calendar reader for the Home Agenda Micro-Widget.
 * Only queries when the user enables Agenda and grants READ_CALENDAR at runtime.
 */
object AgendaCalendarHelper {

  fun hasCalendarPermission(context: Context): Boolean {
    return ContextCompat.checkSelfPermission(
      context,
      Manifest.permission.READ_CALENDAR
    ) == PackageManager.PERMISSION_GRANTED
  }

  suspend fun loadNextEvent(context: Context): AgendaEventSnapshot? = withContext(Dispatchers.IO) {
    if (!hasCalendarPermission(context)) return@withContext null
    runCatching {
      val nowMs = System.currentTimeMillis()
      val endWindowMs = nowMs + 48L * 60L * 60L * 1000L
      val builder: Uri.Builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
      android.content.ContentUris.appendId(builder, nowMs)
      android.content.ContentUris.appendId(builder, endWindowMs)

      val projection = arrayOf(
        CalendarContract.Instances.EVENT_ID,
        CalendarContract.Instances.TITLE,
        CalendarContract.Instances.BEGIN,
        CalendarContract.Instances.END,
        CalendarContract.Instances.ALL_DAY
      )

      context.contentResolver.query(
        builder.build(),
        projection,
        null,
        null,
        "${CalendarContract.Instances.BEGIN} ASC"
      )?.use { cursor ->
        while (cursor.moveToNext()) {
          val id = cursor.getLong(0)
          val title = cursor.getString(1)?.trim().orEmpty()
          val begin = cursor.getLong(2)
          val end = cursor.getLong(3)
          val allDay = cursor.getInt(4) == 1
          if (title.isBlank()) continue
          if (end in 1 until nowMs) continue
          return@withContext AgendaEventSnapshot(
            id = id,
            title = title,
            startTimeMs = begin,
            endTimeMs = end,
            isAllDay = allDay,
            formattedTime = formatEventTime(begin, allDay, nowMs)
          )
        }
      }
      null
    }.getOrNull()
  }

  private fun formatEventTime(beginMs: Long, isAllDay: Boolean, nowMs: Long): String {
    val startCal = Calendar.getInstance().apply { timeInMillis = beginMs }
    val nowCal = Calendar.getInstance().apply { timeInMillis = nowMs }
    val isToday = startCal.get(Calendar.YEAR) == nowCal.get(Calendar.YEAR) &&
      startCal.get(Calendar.DAY_OF_YEAR) == nowCal.get(Calendar.DAY_OF_YEAR)
    val tomorrowCal = (nowCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, 1) }
    val isTomorrow = startCal.get(Calendar.YEAR) == tomorrowCal.get(Calendar.YEAR) &&
      startCal.get(Calendar.DAY_OF_YEAR) == tomorrowCal.get(Calendar.DAY_OF_YEAR)

    val dayPrefix = when {
      isToday -> if (isAllDay) "Today · All day" else ""
      isTomorrow -> if (isAllDay) "Tomorrow · All day" else "Tomorrow · "
      else -> SimpleDateFormat("EEE · ", Locale.getDefault()).format(Date(beginMs))
    }
    if (isAllDay) return dayPrefix.ifBlank { "All day" }
    val timeStr = SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(beginMs))
    return if (isToday && beginMs <= nowMs) "Now" else "$dayPrefix$timeStr"
  }
}
