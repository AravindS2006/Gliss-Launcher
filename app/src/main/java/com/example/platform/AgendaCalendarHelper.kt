package com.example.platform

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.database.Cursor
import android.provider.CalendarContract
import android.text.format.DateFormat
import androidx.core.content.ContextCompat
import androidx.core.os.ConfigurationCompat
import com.example.R
import com.example.data.workspace.AgendaEventSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Strictly opt-in, zero-background Calendar reader for the Home Agenda Micro-Widget.
 *
 * Accuracy & privacy guarantees:
 * - Queries only when the user enables Micro-Widgets + Agenda and grants READ_CALENDAR at runtime.
 * - Filters strictly to calendars marked VISIBLE = 1 in the user's Calendar app (excludes hidden,
 *   unsynced, or disabled holiday/secondary calendars), and skips canceled, declined, or deleted events.
 * - Handles Android CalendarContract's UTC-midnight storage for all-day events properly so events
 *   never shift onto the wrong day due to timezone offsets.
 */
object AgendaCalendarHelper {

  private const val MILLIS_PER_DAY = 24L * 60L * 60L * 1000L
  private const val WINDOW_MS = 48L * 60L * 60L * 1000L
  private val UTC_ZONE: TimeZone = TimeZone.getTimeZone("UTC")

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
      val endWindowMs = nowMs + WINDOW_MS
      // Pad the Instances query window by ±24h so UTC-encoded all-day events are never clipped
      val queryStartMs = nowMs - MILLIS_PER_DAY
      val queryEndMs = endWindowMs + MILLIS_PER_DAY

      val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
      ContentUris.appendId(builder, queryStartMs)
      ContentUris.appendId(builder, queryEndMs)

      val baseProjection = arrayOf(
        CalendarContract.Instances.EVENT_ID,
        CalendarContract.Instances.TITLE,
        CalendarContract.Instances.BEGIN,
        CalendarContract.Instances.END,
        CalendarContract.Instances.ALL_DAY,
        CalendarContract.Instances.VISIBLE,
        CalendarContract.Instances.STATUS,
        CalendarContract.Instances.SELF_ATTENDEE_STATUS,
        CalendarContract.Events.DELETED
      )

      val selection = "${CalendarContract.Instances.VISIBLE} = 1"
      val sortOrder = "${CalendarContract.Instances.BEGIN} ASC"

      val cursor = runCatching {
        context.contentResolver.query(builder.build(), baseProjection, selection, null, sortOrder)
      }.getOrNull() ?: run {
        // Defensive fallback if an OEM provider omits DELETED/STATUS columns on Instances
        val minimalProjection = arrayOf(
          CalendarContract.Instances.EVENT_ID,
          CalendarContract.Instances.TITLE,
          CalendarContract.Instances.BEGIN,
          CalendarContract.Instances.END,
          CalendarContract.Instances.ALL_DAY,
          CalendarContract.Instances.VISIBLE
        )
        context.contentResolver.query(builder.build(), minimalProjection, selection, null, sortOrder)
      } ?: return@withContext null

      cursor.use { c ->
        val idCol = c.getColumnIndex(CalendarContract.Instances.EVENT_ID)
        val titleCol = c.getColumnIndex(CalendarContract.Instances.TITLE)
        val beginCol = c.getColumnIndex(CalendarContract.Instances.BEGIN)
        val endCol = c.getColumnIndex(CalendarContract.Instances.END)
        val allDayCol = c.getColumnIndex(CalendarContract.Instances.ALL_DAY)
        val visibleCol = c.getColumnIndex(CalendarContract.Instances.VISIBLE)
        val statusCol = c.getColumnIndex(CalendarContract.Instances.STATUS)
        val attendeeCol = c.getColumnIndex(CalendarContract.Instances.SELF_ATTENDEE_STATUS)
        val deletedCol = c.getColumnIndex(CalendarContract.Events.DELETED)

        val localNow = Calendar.getInstance().apply { timeInMillis = nowMs }
        val todayOrdinal = dateOrdinal(localNow)

        data class Candidate(
          val snapshot: AgendaEventSnapshot,
          val sortKeyMs: Long
        )

        var best: Candidate? = null

        while (c.moveToNext()) {
          if (!isColumnVisible(c, visibleCol)) continue
          if (deletedCol >= 0 && !c.isNull(deletedCol) && c.getInt(deletedCol) == 1) continue
          if (statusCol >= 0 && !c.isNull(statusCol) &&
            c.getInt(statusCol) == CalendarContract.Events.STATUS_CANCELED
          ) {
            continue
          }
          if (attendeeCol >= 0 && !c.isNull(attendeeCol) &&
            c.getInt(attendeeCol) == CalendarContract.Attendees.ATTENDEE_STATUS_DECLINED
          ) {
            continue
          }

          val title = if (titleCol >= 0) c.getString(titleCol)?.trim().orEmpty() else ""
          if (title.isBlank()) continue

          val id = if (idCol >= 0) c.getLong(idCol) else 0L
          val begin = if (beginCol >= 0) c.getLong(beginCol) else continue
          val end = if (endCol >= 0) c.getLong(endCol) else begin
          val allDay = allDayCol >= 0 && !c.isNull(allDayCol) && c.getInt(allDayCol) == 1

          val sortKeyMs: Long
          if (allDay) {
            // CalendarContract stores all-day BEGIN/END as UTC midnight, with exclusive END date.
            val startUtc = Calendar.getInstance(UTC_ZONE).apply { timeInMillis = begin }
            val endUtc = Calendar.getInstance(UTC_ZONE).apply { timeInMillis = end }
            val startOrdinal = dateOrdinal(startUtc)
            var endOrdinal = dateOrdinal(endUtc)
            if (endOrdinal <= startOrdinal) {
              endOrdinal = startOrdinal + 1
            }
            // Skip all-day events that ended before today or start beyond 2 days from now
            if (endOrdinal <= todayOrdinal) continue
            if (startOrdinal > todayOrdinal + 2) continue

            // Anchor sort order to local midnight of the effective day (today if ongoing)
            val effectiveDayOffset = (startOrdinal - todayOrdinal).coerceAtLeast(0)
            sortKeyMs = localDayStartMs(localNow, effectiveDayOffset)
          } else {
            // Timed event: skip already-ended or beyond the 48h window
            if (end in 1..nowMs) continue
            if (end == 0L && begin < nowMs) continue
            if (begin > endWindowMs) continue
            sortKeyMs = begin
          }

          val snapshot = AgendaEventSnapshot(
            id = id,
            title = title,
            startTimeMs = begin,
            endTimeMs = end,
            isAllDay = allDay,
            formattedTime = formatEventTime(context, begin, allDay, nowMs, todayOrdinal)
          )
          if (best == null || sortKeyMs < best.sortKeyMs) {
            best = Candidate(snapshot = snapshot, sortKeyMs = sortKeyMs)
          }
        }
        best?.snapshot
      }
    }.getOrNull()
  }

  private fun isColumnVisible(cursor: Cursor, visibleCol: Int): Boolean {
    if (visibleCol < 0 || cursor.isNull(visibleCol)) return true
    return cursor.getInt(visibleCol) == 1
  }

  private fun dateOrdinal(cal: Calendar): Int {
    val year = cal.get(Calendar.YEAR)
    val dayOfYear = cal.get(Calendar.DAY_OF_YEAR)
    return year * 1000 + dayOfYear
  }

  private fun localDayStartMs(localNow: Calendar, dayOffset: Int): Long {
    return (localNow.clone() as Calendar).apply {
      add(Calendar.DAY_OF_YEAR, dayOffset)
      set(Calendar.HOUR_OF_DAY, 0)
      set(Calendar.MINUTE, 0)
      set(Calendar.SECOND, 0)
      set(Calendar.MILLISECOND, 0)
    }.timeInMillis
  }

  internal fun formatEventTime(
    context: Context,
    beginMs: Long,
    isAllDay: Boolean,
    nowMs: Long,
    todayOrdinal: Int = dateOrdinal(Calendar.getInstance().apply { timeInMillis = nowMs })
  ): String {
    val locale = ConfigurationCompat.getLocales(context.resources.configuration)[0]
      ?: Locale.getDefault()

    val eventDayCal = if (isAllDay) {
      Calendar.getInstance(UTC_ZONE).apply { timeInMillis = beginMs }
    } else {
      Calendar.getInstance().apply { timeInMillis = beginMs }
    }
    val tomorrowCal = Calendar.getInstance().apply {
      timeInMillis = nowMs
      add(Calendar.DAY_OF_YEAR, 1)
    }
    val eventOrdinal = dateOrdinal(eventDayCal)
    val tomorrowOrdinal = dateOrdinal(tomorrowCal)

    val isToday = eventOrdinal <= todayOrdinal
    val isTomorrow = eventOrdinal == tomorrowOrdinal

    if (isAllDay) {
      return when {
        isToday -> context.getString(R.string.agenda_today_all_day)
        isTomorrow -> context.getString(R.string.agenda_tomorrow_all_day)
        else -> {
          // Use UTC zone so the weekday label matches the true all-day date across timezones
          val dayPattern = DateFormat.getBestDateTimePattern(locale, "EEE")
          val dayName = SimpleDateFormat(dayPattern, locale).apply { timeZone = UTC_ZONE }.format(Date(beginMs))
          "$dayName · ${context.getString(R.string.agenda_all_day)}"
        }
      }
    }

    if (isToday && beginMs <= nowMs) {
      return context.getString(R.string.agenda_now)
    }

    val timeStr = DateFormat.getTimeFormat(context).format(Date(beginMs))
    return when {
      isToday -> timeStr
      isTomorrow -> context.getString(R.string.agenda_tomorrow_time, timeStr)
      else -> {
        val dayPattern = DateFormat.getBestDateTimePattern(locale, "EEE")
        val dayName = SimpleDateFormat(dayPattern, locale).format(Date(beginMs))
        "$dayName · $timeStr"
      }
    }
  }
}
