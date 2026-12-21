package com.example.data.workspace

import androidx.compose.runtime.Immutable
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class MicroWidgetKind(val displayName: String) {
  BATTERY("Battery"),
  AGENDA("Agenda"),
  NOTES("Notes")
}

@Immutable
data class AppFolder(
  val id: String,
  val name: String,
  val appKeys: List<String>,
  val pinToHome: Boolean = true,
  val categoryTag: String? = null
)

@Immutable
data class QuickNote(
  val id: String,
  val text: String,
  val isChecklist: Boolean = false,
  val isCompleted: Boolean = false,
  val isPinned: Boolean = false,
  val updatedAtMs: Long = 0L
)

@Immutable
data class BatterySnapshot(
  val percent: Int = -1,
  val isCharging: Boolean = false,
  val temperatureTenthsC: Int = 0
) {
  val hasReading: Boolean get() = percent in 0..100
  val isWarm: Boolean get() = temperatureTenthsC >= 400
}

@Immutable
data class AgendaEventSnapshot(
  val id: Long,
  val title: String,
  val startTimeMs: Long,
  val endTimeMs: Long,
  val isAllDay: Boolean,
  val formattedTime: String
)

@Immutable
data class DailyMindfulStats(
  val dateKey: String = todayDateKey(),
  val opensByApp: Map<String, Int> = emptyMap(),
  val pausesHonored: Int = 0,
  val focusMinutesCompleted: Int = 0
) {
  fun normalizedForToday(todayKey: String = todayDateKey()): DailyMindfulStats {
    return if (dateKey == todayKey) this else DailyMindfulStats(dateKey = todayKey)
  }

  val totalGuardedOpens: Int get() = opensByApp.values.sum()
}

@Immutable
data class FocusPauseRequest(
  val appComponentKey: String,
  val appLabel: String,
  val appPackageName: String,
  val opensToday: Int,
  val isFocusSessionActive: Boolean
)

fun todayDateKey(nowMs: Long = System.currentTimeMillis()): String {
  return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(nowMs))
}

/**
 * Fault-tolerant, zero-dependency JSON codec using Android's built-in org.json package.
 * Keeps Gliss 100% offline with zero extra libraries or database overhead.
 */
object WorkspaceCodec {

  fun encodeFolders(folders: List<AppFolder>): String {
    val array = JSONArray()
    folders.forEach { folder ->
      val obj = JSONObject()
      obj.put("id", folder.id)
      obj.put("name", folder.name)
      obj.put("pin", folder.pinToHome)
      if (!folder.categoryTag.isNullOrBlank()) {
        obj.put("cat", folder.categoryTag)
      }
      val keys = JSONArray()
      folder.appKeys.distinct().forEach { keys.put(it) }
      obj.put("apps", keys)
      array.put(obj)
    }
    return array.toString()
  }

  fun decodeFolders(raw: String?): List<AppFolder> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching {
      val array = JSONArray(raw)
      val out = ArrayList<AppFolder>(array.length())
      for (i in 0 until array.length()) {
        val obj = array.optJSONObject(i) ?: continue
        val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
        val name = obj.optString("name").trim().takeIf { it.isNotBlank() } ?: continue
        val pin = obj.optBoolean("pin", true)
        val cat = obj.optString("cat").takeIf { it.isNotBlank() }
        val appsJson = obj.optJSONArray("apps")
        val keys = ArrayList<String>()
        if (appsJson != null) {
          for (j in 0 until appsJson.length()) {
            val k = appsJson.optString(j)
            if (k.isNotBlank() && k !in keys) keys.add(k)
          }
        }
        out.add(AppFolder(id = id, name = name, appKeys = keys, pinToHome = pin, categoryTag = cat))
      }
      out
    }.getOrDefault(emptyList())
  }

  fun encodeNotes(notes: List<QuickNote>): String {
    val array = JSONArray()
    notes.take(MAX_QUICK_NOTES).forEach { note ->
      val obj = JSONObject()
      obj.put("id", note.id)
      obj.put("text", note.text)
      obj.put("check", note.isChecklist)
      obj.put("done", note.isCompleted)
      obj.put("pin", note.isPinned)
      obj.put("ts", note.updatedAtMs)
      array.put(obj)
    }
    return array.toString()
  }

  fun decodeNotes(raw: String?): List<QuickNote> {
    if (raw.isNullOrBlank()) return emptyList()
    return runCatching {
      val array = JSONArray(raw)
      val out = ArrayList<QuickNote>(array.length())
      for (i in 0 until array.length()) {
        val obj = array.optJSONObject(i) ?: continue
        val id = obj.optString("id").takeIf { it.isNotBlank() } ?: continue
        val text = obj.optString("text").trim().takeIf { it.isNotBlank() } ?: continue
        out.add(
          QuickNote(
            id = id,
            text = text,
            isChecklist = obj.optBoolean("check", false),
            isCompleted = obj.optBoolean("done", false),
            isPinned = obj.optBoolean("pin", false),
            updatedAtMs = obj.optLong("ts", 0L)
          )
        )
      }
      out
    }.getOrDefault(emptyList())
  }

  fun encodeMindfulStats(stats: DailyMindfulStats): String {
    val obj = JSONObject()
    obj.put("date", stats.dateKey)
    obj.put("pauses", stats.pausesHonored.coerceAtLeast(0))
    obj.put("focusMin", stats.focusMinutesCompleted.coerceAtLeast(0))
    val opensObj = JSONObject()
    stats.opensByApp.forEach { (k, v) ->
      if (k.isNotBlank() && v > 0) opensObj.put(k, v)
    }
    obj.put("opens", opensObj)
    return obj.toString()
  }

  fun decodeMindfulStats(raw: String?, todayKey: String = todayDateKey()): DailyMindfulStats {
    if (raw.isNullOrBlank()) return DailyMindfulStats(dateKey = todayKey)
    return runCatching {
      val obj = JSONObject(raw)
      val date = obj.optString("date").takeIf { it.isNotBlank() } ?: return@runCatching DailyMindfulStats(dateKey = todayKey)
      if (date != todayKey) return@runCatching DailyMindfulStats(dateKey = todayKey)
      val opensMap = LinkedHashMap<String, Int>()
      val opensObj = obj.optJSONObject("opens")
      if (opensObj != null) {
        val iter = opensObj.keys()
        while (iter.hasNext()) {
          val k = iter.next()
          val count = opensObj.optInt(k, 0)
          if (k.isNotBlank() && count > 0) opensMap[k] = count
        }
      }
      DailyMindfulStats(
        dateKey = date,
        opensByApp = opensMap,
        pausesHonored = obj.optInt("pauses", 0).coerceAtLeast(0),
        focusMinutesCompleted = obj.optInt("focusMin", 0).coerceAtLeast(0)
      )
    }.getOrDefault(DailyMindfulStats(dateKey = todayKey))
  }

  const val MAX_QUICK_NOTES = 12
  const val MAX_FOLDERS = 12
}
