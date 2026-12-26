package com.nooknest.app.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.nooknest.app.NooknestApp
import com.nooknest.app.data.AppLanguage
import com.nooknest.app.data.AppSettings
import com.nooknest.app.data.LibraryItem
import com.nooknest.app.data.OutputFormat
import com.nooknest.app.data.ThemeMode
import com.nooknest.app.data.VideoSaveLocation
import com.nooknest.app.download.DownloadTask
import com.nooknest.app.engine.FetchedVideo
import com.nooknest.app.engine.VideoChoice
import com.nooknest.app.engine.YouTubeFetcher
import com.nooknest.app.ui.i18n.stringsFor
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppTab { Download, Library, Settings }

data class FetchUiState(
  val urlInput: String = "",
  val isFetching: Boolean = false,
  val video: FetchedVideo? = null,
  val error: String? = null,
  val selectedFormat: OutputFormat = OutputFormat.Mp3,
  val selectedMp3Bitrate: Int = 192,
  val selectedVideoHeight: Int = 1080,
  val selectedVideoSaveLocation: VideoSaveLocation = VideoSaveLocation.Downloads,
) {
  val selectedVideoChoice: VideoChoice?
    get() {
      val list = video?.mp4Choices.orEmpty()
      if (list.isEmpty()) return null
      return list.firstOrNull { it.height == selectedVideoHeight }
        ?: list.firstOrNull { it.height <= selectedVideoHeight }
        ?: list.first()
    }
}

class NooknestViewModel(application: Application) : AndroidViewModel(application) {
  private val app = application as NooknestApp
  private val settingsRepo = app.settings
  private val libraryRepo = app.library
  private val downloads = app.downloads

  val settings: StateFlow<AppSettings> = settingsRepo.settings
    .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

  val tasks: StateFlow<List<DownloadTask>> = downloads.tasks
  val library: StateFlow<List<LibraryItem>> = libraryRepo.items

  private val _tab = MutableStateFlow(AppTab.Download)
  val tab: StateFlow<AppTab> = _tab.asStateFlow()

  private val _fetch = MutableStateFlow(FetchUiState())
  val fetch: StateFlow<FetchUiState> = _fetch.asStateFlow()

  private var fetchJob: Job? = null
  private var defaultsSynced = false

  init {
    viewModelScope.launch { libraryRepo.refresh() }
    viewModelScope.launch {
      settingsRepo.settings.collect { s ->
        if (!defaultsSynced) {
          defaultsSynced = true
          _fetch.update {
            it.copy(
              selectedFormat = s.format,
              selectedMp3Bitrate = s.mp3Bitrate,
              selectedVideoHeight = s.videoHeight,
              selectedVideoSaveLocation = s.videoSaveLocation,
            )
          }
        }
      }
    }
  }

  fun selectTab(tab: AppTab) {
    _tab.value = tab
    if (tab == AppTab.Library) {
      viewModelScope.launch { libraryRepo.refresh() }
    }
  }

  fun onUrlChanged(value: String) {
    _fetch.update { it.copy(urlInput = value, error = null) }
  }

  fun clearUrl() {
    fetchJob?.cancel()
    _fetch.update { it.copy(urlInput = "", isFetching = false, video = null, error = null) }
  }

  fun fetchFromShare(sharedText: String) {
    val url = YouTubeFetcher.extractUrl(sharedText) ?: return
    _tab.value = AppTab.Download
    _fetch.update { it.copy(urlInput = url, error = null) }
    fetchVideo(url)
  }

  fun fetchVideo(overrideUrl: String? = null) {
    val raw = (overrideUrl ?: _fetch.value.urlInput).trim()
    if (raw.isBlank()) return
    fetchJob?.cancel()
    fetchJob = viewModelScope.launch {
      val s = settingsRepo.settings.first()
      _fetch.update {
        it.copy(
          urlInput = raw,
          isFetching = true,
          error = null,
          video = null,
          selectedFormat = s.format,
          selectedMp3Bitrate = s.mp3Bitrate,
          selectedVideoHeight = s.videoHeight,
          selectedVideoSaveLocation = s.videoSaveLocation,
        )
      }
      runCatching { YouTubeFetcher.fetch(raw) }
        .onSuccess { fetched ->
          val preferredHeight = fetched.mp4Choices
            .firstOrNull { it.height <= s.videoHeight }?.height
            ?: fetched.mp4Choices.firstOrNull()?.height
            ?: s.videoHeight
          val defaultFormat = if (s.format == OutputFormat.Mp3 && fetched.bestAudioForMp3 == null && fetched.mp4Choices.isNotEmpty()) {
            OutputFormat.Mp4
          } else if (s.format.isVideo && fetched.mp4Choices.isEmpty() && fetched.bestAudioForMp3 != null) {
            OutputFormat.Mp3
          } else {
            s.format
          }
          _fetch.update {
            it.copy(
              isFetching = false,
              video = fetched,
              selectedFormat = defaultFormat,
              selectedVideoHeight = preferredHeight,
              error = null,
            )
          }
        }
        .onFailure { t ->
          _fetch.update {
            it.copy(
              isFetching = false,
              error = friendlyError(t),
            )
          }
        }
    }
  }

  fun selectFormat(format: OutputFormat) {
    _fetch.update { it.copy(selectedFormat = format) }
  }

  fun selectMp3Bitrate(kbps: Int) {
    _fetch.update { it.copy(selectedMp3Bitrate = kbps) }
  }

  fun selectVideoHeight(height: Int) {
    _fetch.update { it.copy(selectedVideoHeight = height) }
  }

  fun selectVideoSaveLocation(location: VideoSaveLocation) {
    _fetch.update { it.copy(selectedVideoSaveLocation = location) }
  }

  fun startDownload() {
    val state = _fetch.value
    val video = state.video ?: return
    val strings = stringsFor(settings.value.language)
    when (state.selectedFormat) {
      OutputFormat.Mp3 -> {
        if (video.bestAudioForMp3 == null) {
          _fetch.update { it.copy(error = strings.errNoAudio) }
          return
        }
        downloads.startMp3(video, state.selectedMp3Bitrate)
      }
      OutputFormat.Mp4, OutputFormat.Mov -> {
        val choice = state.selectedVideoChoice
        if (choice == null) {
          _fetch.update { it.copy(error = strings.errNoVideo) }
          return
        }
        downloads.startVideo(video, choice, state.selectedFormat, state.selectedVideoSaveLocation)
      }
    }
  }

  fun cancelTask(id: String) = downloads.cancel(id)
  fun dismissTask(id: String) = downloads.dismiss(id)
  fun clearActivity() = downloads.clearFinished()
  fun copyTaskToOtherLocation(id: String) = downloads.copyCompletedVideoToOtherLocation(id)
  fun deleteLibraryItem(item: LibraryItem) = viewModelScope.launch { libraryRepo.delete(item) }

  // Settings updates
  fun setThemeMode(v: ThemeMode) = viewModelScope.launch { settingsRepo.setThemeMode(v) }
  fun setLanguage(v: AppLanguage) = viewModelScope.launch { settingsRepo.setLanguage(v) }
  fun setPalette(v: Int) = viewModelScope.launch { settingsRepo.setPalette(v) }
  fun setAmoled(v: Boolean) = viewModelScope.launch { settingsRepo.setAmoled(v) }
  fun setDefaultFormat(v: OutputFormat) = viewModelScope.launch {
    settingsRepo.setFormat(v)
    _fetch.update { it.copy(selectedFormat = v) }
  }
  fun setDefaultMp3Bitrate(v: Int) = viewModelScope.launch {
    settingsRepo.setMp3Bitrate(v)
    _fetch.update { it.copy(selectedMp3Bitrate = v) }
  }
  fun setDefaultVideoHeight(v: Int) = viewModelScope.launch {
    settingsRepo.setVideoHeight(v)
    _fetch.update { it.copy(selectedVideoHeight = v) }
  }
  fun setDefaultVideoSaveLocation(v: VideoSaveLocation) = viewModelScope.launch {
    settingsRepo.setVideoSaveLocation(v)
    _fetch.update { it.copy(selectedVideoSaveLocation = v) }
  }

  private fun friendlyError(t: Throwable): String {
    val strings = stringsFor(settings.value.language)
    val msg = t.message.orEmpty()
    return when {
      msg.contains("Invalid YouTube", ignoreCase = true) -> strings.errInvalidLink
      msg.contains("Rate limited", ignoreCase = true) -> strings.errRateLimited
      msg.contains("Unable to resolve host", ignoreCase = true) -> strings.errNoConnection
      msg.contains("unavailable", ignoreCase = true) || msg.contains("private", ignoreCase = true) ->
        strings.errUnavailable
      else -> msg.take(72).ifBlank { strings.errFetchFailed }
    }
  }
}
