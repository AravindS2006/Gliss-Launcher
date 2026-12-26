package com.example

import android.content.pm.ApplicationInfo
import com.example.data.apps.AppInfo
import com.example.data.preferences.LauncherPreferences
import com.example.data.preferences.PerformanceProfile
import com.example.data.workspace.AppFolder
import com.example.data.workspace.DailyMindfulStats
import com.example.data.workspace.QuickNote
import com.example.data.workspace.SmartFolderSuggester
import com.example.data.workspace.WorkspaceCodec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class WorkspaceAndFocusUnitTest {

  @Test
  fun `workspace codec round-trips folders notes and mindful stats accurately`() {
    val folders = listOf(
      AppFolder(
        id = "folder_work",
        name = "Work",
        appKeys = listOf("com.a/Main", "com.b/Main"),
        pinToHome = true,
        categoryTag = "Work"
      )
    )
    val decodedFolders = WorkspaceCodec.decodeFolders(WorkspaceCodec.encodeFolders(folders))
    assertEquals(1, decodedFolders.size)
    assertEquals("Work", decodedFolders.single().name)
    assertTrue(decodedFolders.single().pinToHome)
    assertEquals(listOf("com.a/Main", "com.b/Main"), decodedFolders.single().appKeys)

    val notes = listOf(
      QuickNote(
        id = "note_1",
        text = "Call Alex at 4pm",
        isChecklist = true,
        isCompleted = false,
        isPinned = true,
        updatedAtMs = 123456L
      )
    )
    val decodedNotes = WorkspaceCodec.decodeNotes(WorkspaceCodec.encodeNotes(notes))
    assertEquals(1, decodedNotes.size)
    assertEquals("Call Alex at 4pm", decodedNotes.single().text)
    assertTrue(decodedNotes.single().isPinned)
    assertTrue(decodedNotes.single().isChecklist)

    val stats = DailyMindfulStats(
      dateKey = "2026-12-21",
      opensByApp = mapOf("com.instagram.android/Main" to 3),
      pausesHonored = 2,
      focusMinutesCompleted = 50
    )
    val decodedStats = WorkspaceCodec.decodeMindfulStats(
      WorkspaceCodec.encodeMindfulStats(stats),
      todayKey = "2026-12-21"
    )
    assertEquals(3, decodedStats.totalGuardedOpens)
    assertEquals(2, decodedStats.pausesHonored)
    assertEquals(50, decodedStats.focusMinutesCompleted)

    // Rollover to a new day resets stats cleanly
    val rolled = WorkspaceCodec.decodeMindfulStats(
      WorkspaceCodec.encodeMindfulStats(stats),
      todayKey = "2026-12-22"
    )
    assertEquals("2026-12-22", rolled.dateKey)
    assertEquals(0, rolled.totalGuardedOpens)
    assertEquals(0, rolled.pausesHonored)
  }

  @Test
  fun `smart folder suggester groups apps offline without duplicating existing folders`() {
    val apps = listOf(
      AppInfo("Instagram", "com.instagram.android", "Main", "ig/Main", "I", false, category = ApplicationInfo.CATEGORY_SOCIAL),
      AppInfo("Discord", "com.discord", "Main", "dc/Main", "D", false, category = ApplicationInfo.CATEGORY_SOCIAL),
      AppInfo("Spotify", "com.spotify.music", "Main", "sp/Main", "S", false, category = ApplicationInfo.CATEGORY_AUDIO),
      AppInfo("YouTube", "com.google.android.youtube", "Main", "yt/Main", "Y", false, category = ApplicationInfo.CATEGORY_VIDEO),
      AppInfo("GPay", "com.google.android.apps.nbu.paisa.user", "Main", "gp/Main", "G", false),
      AppInfo("Bank App", "com.mybank.mobile", "Main", "bk/Main", "B", false)
    )
    val suggested = SmartFolderSuggester.suggestFolders(apps, existingFolders = emptyList())
    val names = suggested.map { it.name }.toSet()
    assertTrue(names.contains("Social"))
    assertTrue(names.contains("Media"))
    assertTrue(names.contains("Finance"))

    val existing = listOf(AppFolder("f1", "Social", listOf("ig/Main"), pinToHome = true))
    val nextSuggestions = SmartFolderSuggester.suggestFolders(apps, existingFolders = existing)
    assertFalse(nextSuggestions.any { it.name == "Social" })
    assertTrue(nextSuggestions.any { it.name == "Media" })
  }

  @Test
  fun `balanced and eco modes sync cleanly with system battery saver`() {
    val defaultPrefs = LauncherPreferences()
    assertEquals(PerformanceProfile.BALANCED, defaultPrefs.performanceProfile)
    assertEquals("Balanced", defaultPrefs.performanceProfile.displayName)
    assertEquals("Eco", PerformanceProfile.ECO.displayName)
    assertFalse(defaultPrefs.isEcoMode)
    assertFalse(defaultPrefs.isAutoEcoBySystemSaver)

    val saverActive = defaultPrefs.copy(systemBatterySaver = true)
    assertTrue(saverActive.isEcoMode)
    assertTrue(saverActive.isAutoEcoBySystemSaver)
    assertTrue(saverActive.effectiveReducedMotion)
    assertTrue(saverActive.effectiveLowEffects)

    val manualEco = defaultPrefs.copy(performanceProfile = PerformanceProfile.ECO)
    assertTrue(manualEco.isEcoMode)
    assertFalse(manualEco.isAutoEcoBySystemSaver)
  }

  @Test
  fun `micro widgets are disabled by default`() {
    assertFalse(LauncherPreferences().showMicroWidgets)
  }

  @Test
  fun `app index search supports accented latin and non latin scripts cleanly`() {
    val apps = listOf(
      AppInfo("Café Notes", "com.cafe.notes", "Main", "cafe/Main", "C", false),
      AppInfo("அமைப்புகள்", "com.android.settings.ta", "Main", "ta/Main", "#", false),
      AppInfo("सेटिंग्स", "com.android.settings.hi", "Main", "hi/Main", "#", false),
      AppInfo("الإعدادات", "com.android.settings.ar", "Main", "ar/Main", "#", false),
      AppInfo("設定", "com.android.settings.ja", "Main", "ja/Main", "#", false),
      AppInfo("설정", "com.android.settings.ko", "Main", "ko/Main", "#", false),
      AppInfo("İstanbul Guide", "com.tr.guide", "Main", "tr/Main", "I", false)
    )

    assertEquals("Café Notes", com.example.data.apps.AppIndexHelper.filterApps(apps, "cafe").single().label)
    assertEquals("அமைப்புகள்", com.example.data.apps.AppIndexHelper.filterApps(apps, "அமை").single().label)
    assertEquals("सेटिंग्स", com.example.data.apps.AppIndexHelper.filterApps(apps, "सेटिं").single().label)
    assertEquals("الإعدادات", com.example.data.apps.AppIndexHelper.filterApps(apps, "الإع").single().label)
    assertEquals("設定", com.example.data.apps.AppIndexHelper.filterApps(apps, "設定").single().label)
    assertEquals("설정", com.example.data.apps.AppIndexHelper.filterApps(apps, "설정").single().label)

    // Turkish dotted/dotless casing stays safe
    val trLocale = java.util.Locale.forLanguageTag("tr-TR")
    assertEquals("I", com.example.data.apps.AppIndexHelper.computeSectionChar("ısparta", trLocale))
    assertEquals("C", com.example.data.apps.AppIndexHelper.computeSectionChar("Café", java.util.Locale.FRENCH))
    assertEquals("#", com.example.data.apps.AppIndexHelper.computeSectionChar("அமைப்புகள்", java.util.Locale.forLanguageTag("ta-IN")))
  }
}
