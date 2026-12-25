package com.nooknest.app.ui.i18n

import androidx.compose.runtime.staticCompositionLocalOf
import com.nooknest.app.data.AppLanguage
import com.nooknest.app.data.ThemeMode
import com.nooknest.app.data.VideoSaveLocation
import java.util.Locale

data class AppStrings(
  // Navigation tabs
  val tabDownload: String,
  val tabLibrary: String,
  val tabSettings: String,

  // Download screen
  val downloadTitle: String,
  val activeCount: (Int) -> String,
  val youtubeLinkHint: String,
  val pasteDesc: String,
  val clearDesc: String,
  val fetchButton: String,
  val fetchingVideo: String,
  val idlePrompt: String,
  val saveTo: String,
  val saveDownloads: String,
  val saveCameraRoll: String,
  val downloadMp3Cta: (Int) -> String,
  val downloadMp4Cta: (String?) -> String,
  val downloadMovCta: (String?) -> String,
  val activityTitle: String,
  val clearActivity: String,
  val stageFetching: String,
  val stageConverting: String,
  val stageSaving: String,
  val stageSaved: String,
  val stageFailed: String,
  val stageCancelled: String,
  val saveToCameraRollAction: String,
  val saveToDownloadsAction: String,
  val savedToCameraRollBadge: String,
  val savedToDownloadsBadge: String,
  val cancelDesc: String,
  val openDesc: String,
  val shareDesc: String,
  val dismissDesc: String,

  // Library screen
  val libraryTitle: String,
  val filterAll: String,
  val noFilesYet: String,
  val deleteFileTitle: String,
  val deleteAction: String,
  val cancelAction: String,
  val noPlayerFound: String,
  val locationCameraRollTag: String,

  // Settings screen
  val settingsTitle: String,
  val sectionAppearance: String,
  val themeLabel: String,
  val themeSystem: String,
  val themeLight: String,
  val themeDark: String,
  val amoledLabel: String,
  val languageLabel: String,
  val languageSystem: String,
  val sectionColor: String,
  val colorDynamic: String,
  val colorNames: List<String>,
  val sectionDefaults: String,
  val defaultFormatLabel: String,
  val defaultVideoQualityLabel: String,
  val defaultVideoSaveLabel: String,
  val sectionAbout: String,
  val aboutSubtitle: String,
  val madeByLeoonix: String,
  val websiteButton: String,
  val folderLabel: String,

  // Errors & notifications
  val errInvalidLink: String,
  val errRateLimited: String,
  val errNoConnection: String,
  val errUnavailable: String,
  val errFetchFailed: String,
  val errNoAudio: String,
  val errNoVideo: String,
  val notifStarting: String,
  val notifChannelName: String,
) {
  fun themeModeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.System -> themeSystem
    ThemeMode.Light -> themeLight
    ThemeMode.Dark -> themeDark
  }

  fun languageOptionLabel(lang: AppLanguage): String = when (lang) {
    AppLanguage.System -> languageSystem
    AppLanguage.English -> "English"
    AppLanguage.Polish -> "Polski"
  }

  fun saveLocationLabel(loc: VideoSaveLocation): String = when (loc) {
    VideoSaveLocation.Downloads -> saveDownloads
    VideoSaveLocation.CameraRoll -> saveCameraRoll
  }

  fun paletteName(index: Int): String = colorNames.getOrElse(index) { colorNames.first() }
}

val EnglishStrings = AppStrings(
  tabDownload = "Download",
  tabLibrary = "Library",
  tabSettings = "Settings",

  downloadTitle = "Download",
  activeCount = { n -> "$n active" },
  youtubeLinkHint = "YouTube link",
  pasteDesc = "Paste",
  clearDesc = "Clear",
  fetchButton = "Fetch",
  fetchingVideo = "Fetching video…",
  idlePrompt = "Paste a YouTube link",
  saveTo = "Save to",
  saveDownloads = "Downloads",
  saveCameraRoll = "Camera Roll",
  downloadMp3Cta = { kbps -> "Download MP3 · ${kbps}k" },
  downloadMp4Cta = { q -> if (q != null) "Download MP4 · $q" else "Download MP4" },
  downloadMovCta = { q -> if (q != null) "Download MOV · $q" else "Download MOV" },
  activityTitle = "Activity",
  clearActivity = "Clear",
  stageFetching = "Fetching",
  stageConverting = "Converting",
  stageSaving = "Saving",
  stageSaved = "Saved",
  stageFailed = "Failed",
  stageCancelled = "Cancelled",
  saveToCameraRollAction = "Save to Camera Roll",
  saveToDownloadsAction = "Save to Downloads",
  savedToCameraRollBadge = "In Camera Roll",
  savedToDownloadsBadge = "In Downloads",
  cancelDesc = "Cancel",
  openDesc = "Open",
  shareDesc = "Share",
  dismissDesc = "Dismiss",

  libraryTitle = "Library",
  filterAll = "All",
  noFilesYet = "No files yet",
  deleteFileTitle = "Delete file?",
  deleteAction = "Delete",
  cancelAction = "Cancel",
  noPlayerFound = "No player found",
  locationCameraRollTag = "Camera Roll",

  settingsTitle = "Settings",
  sectionAppearance = "Appearance",
  themeLabel = "Theme",
  themeSystem = "System",
  themeLight = "Light",
  themeDark = "Dark",
  amoledLabel = "AMOLED",
  languageLabel = "Language",
  languageSystem = "System",
  sectionColor = "Color",
  colorDynamic = "Dynamic",
  colorNames = listOf("Cobalt", "Sage", "Coral", "Violet", "Amber", "Rose", "Teal", "Slate"),
  sectionDefaults = "Defaults",
  defaultFormatLabel = "Format",
  defaultVideoQualityLabel = "Video",
  defaultVideoSaveLabel = "Save video to",
  sectionAbout = "About",
  aboutSubtitle = "YouTube to MP3, MP4 & MOV",
  madeByLeoonix = "Made by Leoonix",
  websiteButton = "Website",
  folderLabel = "Folder",

  errInvalidLink = "Invalid YouTube link",
  errRateLimited = "Rate limited — try again soon",
  errNoConnection = "No connection",
  errUnavailable = "Video unavailable",
  errFetchFailed = "Couldn't fetch video",
  errNoAudio = "No audio stream found",
  errNoVideo = "No video stream found",
  notifStarting = "Starting…",
  notifChannelName = "Downloads",
)

val PolishStrings = AppStrings(
  tabDownload = "Pobierz",
  tabLibrary = "Biblioteka",
  tabSettings = "Ustawienia",

  downloadTitle = "Pobierz",
  activeCount = { n ->
    when {
      n == 1 -> "1 aktywne"
      n in 2..4 -> "$n aktywne"
      else -> "$n aktywnych"
    }
  },
  youtubeLinkHint = "Link YouTube",
  pasteDesc = "Wklej",
  clearDesc = "Wyczyść",
  fetchButton = "Sprawdź",
  fetchingVideo = "Pobieranie informacji…",
  idlePrompt = "Wklej link z YouTube",
  saveTo = "Zapisz w",
  saveDownloads = "Pobrane",
  saveCameraRoll = "Galeria",
  downloadMp3Cta = { kbps -> "Pobierz MP3 · ${kbps}k" },
  downloadMp4Cta = { q -> if (q != null) "Pobierz MP4 · $q" else "Pobierz MP4" },
  downloadMovCta = { q -> if (q != null) "Pobierz MOV · $q" else "Pobierz MOV" },
  activityTitle = "Aktywność",
  clearActivity = "Wyczyść",
  stageFetching = "Pobieranie",
  stageConverting = "Konwertowanie",
  stageSaving = "Zapisywanie",
  stageSaved = "Zapisano",
  stageFailed = "Błąd",
  stageCancelled = "Anulowano",
  saveToCameraRollAction = "Zapisz w galerii",
  saveToDownloadsAction = "Zapisz w Pobranych",
  savedToCameraRollBadge = "W galerii",
  savedToDownloadsBadge = "W Pobranych",
  cancelDesc = "Anuluj",
  openDesc = "Otwórz",
  shareDesc = "Udostępnij",
  dismissDesc = "Zamknij",

  libraryTitle = "Biblioteka",
  filterAll = "Wszystkie",
  noFilesYet = "Brak plików",
  deleteFileTitle = "Usunąć plik?",
  deleteAction = "Usuń",
  cancelAction = "Anuluj",
  noPlayerFound = "Brak odtwarzacza",
  locationCameraRollTag = "Galeria",

  settingsTitle = "Ustawienia",
  sectionAppearance = "Wygląd",
  themeLabel = "Motyw",
  themeSystem = "Systemowy",
  themeLight = "Jasny",
  themeDark = "Ciemny",
  amoledLabel = "AMOLED",
  languageLabel = "Język",
  languageSystem = "Systemowy",
  sectionColor = "Kolor",
  colorDynamic = "Dynamiczny",
  colorNames = listOf("Kobalt", "Szałwia", "Koral", "Fiolet", "Bursztyn", "Róż", "Turkus", "Grafit"),
  sectionDefaults = "Domyślne",
  defaultFormatLabel = "Format",
  defaultVideoQualityLabel = "Wideo",
  defaultVideoSaveLabel = "Zapis wideo",
  sectionAbout = "O aplikacji",
  aboutSubtitle = "YouTube na MP3, MP4 i MOV",
  madeByLeoonix = "Twórca: Leoonix",
  websiteButton = "Strona",
  folderLabel = "Folder",

  errInvalidLink = "Nieprawidłowy link YouTube",
  errRateLimited = "Limit zapytań — spróbuj później",
  errNoConnection = "Brak połączenia",
  errUnavailable = "Film niedostępny",
  errFetchFailed = "Nie udało się pobrać informacji",
  errNoAudio = "Nie znaleziono ścieżki audio",
  errNoVideo = "Nie znaleziono strumienia wideo",
  notifStarting = "Uruchamianie…",
  notifChannelName = "Pobieranie",
)

fun stringsFor(language: AppLanguage): AppStrings = when (language) {
  AppLanguage.English -> EnglishStrings
  AppLanguage.Polish -> PolishStrings
  AppLanguage.System -> if (Locale.getDefault().language.equals("pl", ignoreCase = true)) {
    PolishStrings
  } else {
    EnglishStrings
  }
}

val LocalStrings = staticCompositionLocalOf { EnglishStrings }
