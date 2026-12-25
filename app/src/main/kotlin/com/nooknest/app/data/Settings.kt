package com.nooknest.app.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "settings")

enum class ThemeMode { System, Light, Dark }

enum class AppLanguage { System, English, Polish }

enum class VideoSaveLocation { Downloads, CameraRoll }

enum class OutputFormat(val ext: String, val mime: String) {
  Mp3("mp3", "audio/mpeg"),
  Mp4("mp4", "video/mp4"),
  Mov("mov", "video/quicktime");

  val isVideo: Boolean get() = this == Mp4 || this == Mov
}

data class AppSettings(
  val themeMode: ThemeMode = ThemeMode.System,
  val language: AppLanguage = AppLanguage.System,
  /** -1 = Dynamic wallpaper color, otherwise index into [Palettes.seeds]. */
  val palette: Int = 0,
  val amoled: Boolean = false,
  val format: OutputFormat = OutputFormat.Mp3,
  val mp3Bitrate: Int = 192,
  val videoHeight: Int = 1080,
  val videoSaveLocation: VideoSaveLocation = VideoSaveLocation.Downloads,
)

class SettingsRepository(private val context: Context) {
  private object Keys {
    val themeMode = stringPreferencesKey("theme_mode")
    val language = stringPreferencesKey("language")
    val palette = intPreferencesKey("palette")
    val amoled = booleanPreferencesKey("pure_black")
    val format = stringPreferencesKey("format")
    val mp3Bitrate = intPreferencesKey("mp3_bitrate")
    val videoHeight = intPreferencesKey("video_height")
    val videoSaveLocation = stringPreferencesKey("video_save_location")
  }

  val settings: Flow<AppSettings> = context.dataStore.data.map { p ->
    AppSettings(
      themeMode = p[Keys.themeMode]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() } ?: ThemeMode.System,
      language = p[Keys.language]?.let { runCatching { AppLanguage.valueOf(it) }.getOrNull() } ?: AppLanguage.System,
      palette = p[Keys.palette] ?: 0,
      amoled = p[Keys.amoled] ?: false,
      format = p[Keys.format]?.let { runCatching { OutputFormat.valueOf(it) }.getOrNull() } ?: OutputFormat.Mp3,
      mp3Bitrate = p[Keys.mp3Bitrate] ?: 192,
      videoHeight = p[Keys.videoHeight] ?: 1080,
      videoSaveLocation = p[Keys.videoSaveLocation]?.let { runCatching { VideoSaveLocation.valueOf(it) }.getOrNull() }
        ?: VideoSaveLocation.Downloads,
    )
  }

  suspend fun setThemeMode(v: ThemeMode) = context.dataStore.edit { it[Keys.themeMode] = v.name }
  suspend fun setLanguage(v: AppLanguage) = context.dataStore.edit { it[Keys.language] = v.name }
  suspend fun setPalette(v: Int) = context.dataStore.edit { it[Keys.palette] = v }
  suspend fun setAmoled(v: Boolean) = context.dataStore.edit { it[Keys.amoled] = v }
  suspend fun setFormat(v: OutputFormat) = context.dataStore.edit { it[Keys.format] = v.name }
  suspend fun setMp3Bitrate(v: Int) = context.dataStore.edit { it[Keys.mp3Bitrate] = v }
  suspend fun setVideoHeight(v: Int) = context.dataStore.edit { it[Keys.videoHeight] = v }
  suspend fun setVideoSaveLocation(v: VideoSaveLocation) =
    context.dataStore.edit { it[Keys.videoSaveLocation] = v.name }
}
