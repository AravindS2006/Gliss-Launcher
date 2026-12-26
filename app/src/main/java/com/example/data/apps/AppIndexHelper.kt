package com.example.data.apps

import java.text.Collator
import java.text.Normalizer
import java.util.Locale

object AppIndexHelper {

  val ALPHABET_RAIL_LETTERS: List<String> = ('A'..'Z').map { it.toString() } + "#"

  fun computeSectionChar(label: String, locale: Locale = Locale.getDefault()): String {
    val trimmed = label.trim()
    if (trimmed.isEmpty()) return "#"
    val firstCodePoint = Character.codePointAt(trimmed, 0)
    val firstStr = String(Character.toChars(firstCodePoint))
    val decomposed = Normalizer.normalize(firstStr, Normalizer.Form.NFD)
    val baseChar = decomposed.firstOrNull { Character.isLetterOrDigit(it) } ?: firstStr.first()
    val upper = baseChar.toString().uppercase(locale)
    return if (upper.length == 1 && upper[0] in 'A'..'Z') upper else "#"
  }

  fun sortAppsAlphabetically(apps: List<AppInfo>, locale: Locale = Locale.getDefault()): List<AppInfo> {
    val collator = Collator.getInstance(locale).apply {
      strength = Collator.PRIMARY
    }
    return apps.sortedWith { a, b ->
      val aIsHash = a.sectionChar == "#"
      val bIsHash = b.sectionChar == "#"
      when {
        aIsHash && !bIsHash -> 1
        !aIsHash && bIsHash -> -1
        else -> {
          val cmp = collator.compare(a.label, b.label)
          if (cmp != 0) cmp else a.componentKey.compareTo(b.componentKey)
        }
      }
    }
  }

  fun groupAppsBySection(sortedApps: List<AppInfo>): List<AppSection> {
    if (sortedApps.isEmpty()) return emptyList()
    val grouped = LinkedHashMap<String, MutableList<AppInfo>>()
    for (app in sortedApps) {
      grouped.getOrPut(app.sectionChar) { mutableListOf() }.add(app)
    }
    return grouped.entries.map { (header, items) ->
      AppSection(header = header, apps = items)
    }
  }

  /**
   * Returns the apps matching [query], best matches first. Matching is case- and accent-insensitive
   * for Latin scripts ("cafe" finds "Café") while preserving non-Latin scripts (Indic, Arabic, Hebrew,
   * CJK, Korean, Thai, Cyrillic, Greek) cleanly without stripping vowel marks or Jamo.
   * Ties keep the original (alphabetical) order.
   */
  fun filterApps(apps: List<AppInfo>, query: String, locale: Locale = Locale.getDefault()): List<AppInfo> {
    val q = normalizeForSearch(query, locale)
    if (q.isEmpty()) return apps
    val tokens = q.split(' ')
    return apps
      .mapIndexedNotNull { index, app ->
        val score = matchScore(app, q, tokens, locale)
        if (score > 0) IndexedValue(index, app) to score else null
      }
      .sortedWith(compareByDescending<Pair<IndexedValue<AppInfo>, Int>> { it.second }.thenBy { it.first.index })
      .map { it.first.value }
  }

  internal fun normalizeForSearch(text: String, locale: Locale = Locale.getDefault()): String {
    val trimmed = text.trim().replace(WHITESPACE, " ")
    if (trimmed.isEmpty()) return ""
    val nfc = Normalizer.normalize(trimmed, Normalizer.Form.NFC)
    val sb = StringBuilder(nfc.length)
    var i = 0
    while (i < nfc.length) {
      val cp = Character.codePointAt(nfc, i)
      i += Character.charCount(cp)
      val script = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
        Character.UnicodeScript.of(cp)
      } else {
        null
      }
      val isLatin = if (script != null) {
        script == Character.UnicodeScript.LATIN
      } else {
        cp in 0..0x024F || cp in 0x1E00..0x1EFF
      }
      if (isLatin) {
        val decomposed = Normalizer.normalize(String(Character.toChars(cp)), Normalizer.Form.NFD)
        sb.append(COMBINING_MARKS.replace(decomposed, ""))
      } else {
        sb.appendCodePoint(cp)
      }
    }
    return sb.toString().lowercase(locale)
  }

  private fun matchScore(app: AppInfo, q: String, tokens: List<String>, locale: Locale): Int {
    val label = normalizeForSearch(app.label, locale)
    val words = label.split(WORD_SEPARATORS).filter { it.isNotEmpty() }
    return when {
      label == q -> 100
      label.startsWith(q) -> 80
      words.any { it.startsWith(q) } -> 60
      q.length >= 2 && !q.contains(' ') && words.joinToString("") { firstGrapheme(it) }.startsWith(q) -> 50
      label.contains(q) -> 40
      tokens.size > 1 && tokens.all { token -> words.any { it.startsWith(token) } } -> 35
      tokens.size > 1 && tokens.all { label.contains(it) } -> 30
      // Skip the reverse-domain prefix ("com.", "org.") so short queries like "co" don't match every app
      app.packageName.substringAfter('.').lowercase(Locale.ROOT).contains(q) -> 10
      else -> 0
    }
  }

  private fun firstGrapheme(word: String): String {
    if (word.isEmpty()) return ""
    val cp = Character.codePointAt(word, 0)
    return String(Character.toChars(cp))
  }

  private val COMBINING_MARKS = Regex("\\p{Mn}+")
  private val WHITESPACE = Regex("\\s+")
  private val WORD_SEPARATORS = Regex("[^\\p{L}\\p{M}\\p{N}]+")
}
