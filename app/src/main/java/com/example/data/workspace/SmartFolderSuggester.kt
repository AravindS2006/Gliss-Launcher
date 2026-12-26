package com.example.data.workspace

import android.content.pm.ApplicationInfo
import android.os.Build
import com.example.data.apps.AppInfo
import java.util.UUID

/**
 * 100% offline smart folder suggester powered by Android's ApplicationInfo.category
 * metadata plus conservative local package/name keywords. Zero network, zero telemetry.
 */
object SmartFolderSuggester {

  fun suggestFolders(apps: List<AppInfo>, existingFolders: List<AppFolder>): List<AppFolder> {
    if (apps.isEmpty()) return emptyList()
    val existingNames = existingFolders.map { it.name.lowercase(java.util.Locale.ROOT) }.toSet()

    val social = mutableListOf<AppInfo>()
    val media = mutableListOf<AppInfo>()
    val work = mutableListOf<AppInfo>()
    val finance = mutableListOf<AppInfo>()
    val travel = mutableListOf<AppInfo>()
    val games = mutableListOf<AppInfo>()

    for (app in apps) {
      val bucket = classifyApp(app)
      when (bucket) {
        "Social" -> social.add(app)
        "Media" -> media.add(app)
        "Work" -> work.add(app)
        "Finance" -> finance.add(app)
        "Travel" -> travel.add(app)
        "Games" -> games.add(app)
      }
    }

    val candidates = listOf(
      "Social" to social,
      "Media" to media,
      "Work" to work,
      "Finance" to finance,
      "Travel" to travel,
      "Games" to games
    )

    return candidates.mapNotNull { (name, members) ->
      if (name.lowercase(java.util.Locale.ROOT) in existingNames || members.size < 2) return@mapNotNull null
      AppFolder(
        id = "folder_${UUID.randomUUID()}",
        name = name,
        appKeys = members.take(12).map { it.componentKey },
        pinToHome = name in setOf("Social", "Work", "Media"),
        categoryTag = name
      )
    }
  }

  private fun classifyApp(app: AppInfo): String? {
    val pkg = app.packageName.lowercase(java.util.Locale.ROOT)
    val label = app.label.lowercase(java.util.Locale.ROOT)

    // Explicit finance & travel keyword pass first (Android has no CATEGORY_FINANCE)
    if (matchesAny(pkg, label, "bank", "pay", "wallet", "upi", "gpay", "phonepe", "paytm", "finance", "invest", "stock", "crypto", "venmo", "cashapp", "revolut")) {
      return "Finance"
    }
    if (matchesAny(pkg, label, "maps", "uber", "lyft", "ola", "rapido", "transit", "flight", "airbnb", "booking", "waze", "navigation", "trip")) {
      return "Travel"
    }

    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      when (app.category) {
        ApplicationInfo.CATEGORY_SOCIAL -> return "Social"
        ApplicationInfo.CATEGORY_AUDIO,
        ApplicationInfo.CATEGORY_VIDEO,
        ApplicationInfo.CATEGORY_IMAGE -> return "Media"
        ApplicationInfo.CATEGORY_PRODUCTIVITY -> return "Work"
        ApplicationInfo.CATEGORY_GAME -> return "Games"
        ApplicationInfo.CATEGORY_MAPS -> return "Travel"
      }
    }

    return when {
      matchesAny(pkg, label, "whatsapp", "telegram", "signal", "instagram", "twitter", "x.", "reddit", "discord", "slack", "messenger", "snapchat", "tiktok", "facebook", "threads", "linkedin") -> "Social"
      matchesAny(pkg, label, "spotify", "youtube", "netflix", "music", "podcast", "vlc", "prime", "disney", "twitch", "soundcloud", "deezer", "gallery", "photos") -> "Media"
      matchesAny(pkg, label, "gmail", "outlook", "mail", "docs", "sheets", "drive", "notion", "todo", "tasks", "calendar", "notes", "keep", "zoom", "teams", "meet", "office", "pdf", "trello", "jira") -> "Work"
      matchesAny(pkg, label, "game", "chess", "pubg", "cod", "minecraft", "clash", "brawl", "pokemon") -> "Games"
      else -> null
    }
  }

  private fun matchesAny(pkg: String, label: String, vararg tokens: String): Boolean {
    return tokens.any { token -> pkg.contains(token) || label.contains(token) }
  }
}
