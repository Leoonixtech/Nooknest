package com.nooknest.app.download

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import com.nooknest.app.data.LibraryRepository
import com.nooknest.app.data.OutputFormat
import com.nooknest.app.data.VideoSaveLocation
import com.nooknest.app.engine.AudioChoice
import com.nooknest.app.engine.FetchedVideo
import com.nooknest.app.engine.HlsDownloader
import com.nooknest.app.engine.Id3Writer
import com.nooknest.app.engine.MediaSaver
import com.nooknest.app.engine.Mp3Converter
import com.nooknest.app.engine.Mp4Muxer
import com.nooknest.app.engine.StreamDownloader
import com.nooknest.app.engine.VideoChoice
import com.nooknest.app.engine.YouTubeFetcher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

class DownloadCoordinator(
  private val context: Context,
  private val library: LibraryRepository,
) {
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val jobs = ConcurrentHashMap<String, Job>()

  private val _tasks = MutableStateFlow<List<DownloadTask>>(emptyList())
  val tasks: StateFlow<List<DownloadTask>> = _tasks.asStateFlow()

  fun startMp3(video: FetchedVideo, bitrateKbps: Int) {
    val audio = video.bestAudioForMp3 ?: return
    val id = UUID.randomUUID().toString()
    val task = DownloadTask(
      id = id,
      title = video.title,
      channel = video.channel,
      thumbnailUrl = video.thumbnailUrl,
      format = OutputFormat.Mp3,
      qualityLabel = "${bitrateKbps}k",
      phase = DownloadPhase.Fetching,
      savedLocation = VideoSaveLocation.Downloads,
    )
    addTask(task)
    startService()

    val job = scope.launch {
      val workDir = File(context.cacheDir, "nook_$id").apply { mkdirs() }
      try {
        val thumbDeferred = async { YouTubeFetcher.downloadThumbnail(video.thumbnailUrl) }
        val rawAudio = downloadAudioWithHlsFallback(
          audio = audio,
          workDir = workDir,
        ) { p -> updateTask(id) { it.copy(phase = DownloadPhase.Fetching, progress = p) } }

        updateTask(id) { it.copy(phase = DownloadPhase.Converting, progress = 0f) }
        val cover = thumbDeferred.await()
        val id3 = Id3Writer.build(video.title, video.channel, cover)
        val outMp3 = File(workDir, "out.mp3")

        Mp3Converter.convert(
          input = rawAudio,
          output = outMp3,
          bitrateKbps = bitrateKbps,
          id3Tag = id3,
          fallbackDurationUs = video.durationSec * 1_000_000L,
        ) { p -> updateTask(id) { it.copy(phase = DownloadPhase.Converting, progress = p) } }

        updateTask(id) { it.copy(phase = DownloadPhase.Saving, progress = 1f) }
        val saved = MediaSaver.save(context, outMp3, video.title, OutputFormat.Mp3)
        library.rememberThumbnail(saved.displayName, video.thumbnailUrl)
        library.refresh()

        updateTask(id) {
          it.copy(
            phase = DownloadPhase.Done,
            progress = 1f,
            savedUri = saved.uri,
            savedLocation = saved.location,
          )
        }
      } catch (_: CancellationException) {
        updateTask(id) { it.copy(phase = DownloadPhase.Cancelled) }
      } catch (t: Throwable) {
        updateTask(id) {
          it.copy(
            phase = DownloadPhase.Failed,
            errorMessage = t.message?.take(80) ?: "Conversion failed",
          )
        }
      } finally {
        jobs.remove(id)
        workDir.deleteRecursively()
      }
    }
    jobs[id] = job
  }

  fun startVideo(
    video: FetchedVideo,
    choice: VideoChoice,
    format: OutputFormat,
    saveLocation: VideoSaveLocation = VideoSaveLocation.Downloads,
  ) {
    val isMov = format == OutputFormat.Mov
    val id = UUID.randomUUID().toString()
    val task = DownloadTask(
      id = id,
      title = video.title,
      channel = video.channel,
      thumbnailUrl = video.thumbnailUrl,
      format = format,
      qualityLabel = choice.label,
      phase = DownloadPhase.Fetching,
      savedLocation = saveLocation,
    )
    addTask(task)
    startService()

    val job = scope.launch {
      val workDir = File(context.cacheDir, "nook_$id").apply { mkdirs() }
      try {
        var usedHlsVideo = false
        val rawVideo: File = if (choice.videoUrl.isNotBlank()) {
          val directFile = File(workDir, "video.${choice.videoExt}")
          val directResult = runCatching {
            StreamDownloader.download(
              url = choice.videoUrl,
              dest = directFile,
              knownLength = choice.videoLength,
            ) { p ->
              val scale = if (choice.audio != null) 0.85f else 1f
              updateTask(id) { it.copy(phase = DownloadPhase.Fetching, progress = p * scale) }
            }
          }
          if (directResult.isSuccess) {
            directFile
          } else if (!choice.hlsVideoPlaylistUrl.isNullOrBlank()) {
            directFile.delete()
            usedHlsVideo = true
            val hlsFile = File(workDir, "video_hls.${choice.hlsVideoExt}")
            HlsDownloader.downloadPlaylist(
              playlistUrl = choice.hlsVideoPlaylistUrl,
              dest = hlsFile,
              stripId3Prefix = false,
            ) { p ->
              val scale = if (choice.audio != null) 0.85f else 1f
              updateTask(id) { it.copy(phase = DownloadPhase.Fetching, progress = p * scale) }
            }
            hlsFile
          } else {
            throw directResult.exceptionOrNull()!!
          }
        } else if (!choice.hlsVideoPlaylistUrl.isNullOrBlank()) {
          usedHlsVideo = true
          val hlsFile = File(workDir, "video_hls.${choice.hlsVideoExt}")
          HlsDownloader.downloadPlaylist(
            playlistUrl = choice.hlsVideoPlaylistUrl,
            dest = hlsFile,
            stripId3Prefix = false,
          ) { p ->
            val scale = if (choice.audio != null) 0.85f else 1f
            updateTask(id) { it.copy(phase = DownloadPhase.Fetching, progress = p * scale) }
          }
          hlsFile
        } else {
          error("No video stream URL")
        }

        val needAudio = choice.audio != null && (!choice.isProgressive || usedHlsVideo)
        val rawAudio: File? = if (needAudio) {
          downloadAudioWithHlsFallback(
            audio = choice.audio!!,
            workDir = workDir,
            preferHlsFirst = usedHlsVideo,
          ) { p ->
            updateTask(id) { it.copy(phase = DownloadPhase.Fetching, progress = 0.85f + p * 0.15f) }
          }
        } else {
          null
        }

        updateTask(id) { it.copy(phase = DownloadPhase.Converting, progress = 0f) }
        val outFile = File(workDir, "out.${format.ext}")

        var muxResult = runCatching {
          Mp4Muxer.mux(
            video = rawVideo,
            audio = rawAudio,
            output = outFile,
            fallbackDurationUs = video.durationSec * 1_000_000L,
            quickTimeMov = isMov,
          ) { p -> updateTask(id) { it.copy(phase = DownloadPhase.Converting, progress = p) } }
        }

        if (muxResult.isFailure && rawAudio != null) {
          outFile.delete()
          rawVideo.delete()
          val altFile = when {
            !usedHlsVideo && !choice.hlsVideoPlaylistUrl.isNullOrBlank() -> {
              val f = File(workDir, "video_hls_retry.${choice.hlsVideoExt}")
              updateTask(id) { it.copy(phase = DownloadPhase.Fetching, progress = 0f) }
              HlsDownloader.downloadPlaylist(
                playlistUrl = choice.hlsVideoPlaylistUrl,
                dest = f,
                stripId3Prefix = false,
              ) { p -> updateTask(id) { it.copy(phase = DownloadPhase.Fetching, progress = p) } }
              f
            }
            !choice.fallbackVideoUrl.isNullOrBlank() -> {
              val f = File(workDir, "video_alt.${choice.fallbackVideoExt ?: "mp4"}")
              updateTask(id) { it.copy(phase = DownloadPhase.Fetching, progress = 0f) }
              StreamDownloader.download(
                url = choice.fallbackVideoUrl,
                dest = f,
                knownLength = choice.fallbackVideoLength,
              ) { p -> updateTask(id) { it.copy(phase = DownloadPhase.Fetching, progress = p) } }
              f
            }
            else -> null
          }

          if (altFile != null) {
            updateTask(id) { it.copy(phase = DownloadPhase.Converting, progress = 0f) }
            muxResult = runCatching {
              Mp4Muxer.mux(
                video = altFile,
                audio = rawAudio,
                output = outFile,
                fallbackDurationUs = video.durationSec * 1_000_000L,
                quickTimeMov = isMov,
              ) { p -> updateTask(id) { it.copy(phase = DownloadPhase.Converting, progress = p) } }
            }
          }
        }

        val finalFile = if (muxResult.isSuccess && outFile.exists() && outFile.length() > 0L) {
          outFile
        } else if (rawAudio == null && rawVideo.exists()) {
          if (isMov) Mp4Muxer.patchQuickTimeBrand(rawVideo)
          rawVideo
        } else {
          throw muxResult.exceptionOrNull() ?: IllegalStateException("${format.ext.uppercase()} conversion failed")
        }

        updateTask(id) { it.copy(phase = DownloadPhase.Saving, progress = 1f) }
        val saved = MediaSaver.save(context, finalFile, video.title, format, saveLocation)
        library.rememberThumbnail(saved.displayName, video.thumbnailUrl)
        library.refresh()

        updateTask(id) {
          it.copy(
            phase = DownloadPhase.Done,
            progress = 1f,
            savedUri = saved.uri,
            savedLocation = saved.location,
          )
        }
      } catch (_: CancellationException) {
        updateTask(id) { it.copy(phase = DownloadPhase.Cancelled) }
      } catch (t: Throwable) {
        updateTask(id) {
          it.copy(
            phase = DownloadPhase.Failed,
            errorMessage = t.message?.take(80) ?: "Conversion failed",
          )
        }
      } finally {
        jobs.remove(id)
        workDir.deleteRecursively()
      }
    }
    jobs[id] = job
  }

  /** Copies a completed video (MP4 or MOV) to the alternate location (Camera Roll <-> Downloads). */
  fun copyCompletedVideoToOtherLocation(taskId: String) {
    val current = _tasks.value.firstOrNull { it.id == taskId } ?: return
    val uri = current.savedUri ?: return
    if (!current.format.isVideo || current.isCopying || current.copiedToOtherLocation) return

    val target = if (current.savedLocation == VideoSaveLocation.Downloads) {
      VideoSaveLocation.CameraRoll
    } else {
      VideoSaveLocation.Downloads
    }

    updateTask(taskId) { it.copy(isCopying = true) }
    scope.launch {
      runCatching {
        val saved = MediaSaver.copyVideoToLocation(context, uri, current.title, current.format, target)
        library.rememberThumbnail(saved.displayName, current.thumbnailUrl)
        library.refresh()
      }.onSuccess {
        updateTask(taskId) { it.copy(isCopying = false, copiedToOtherLocation = true) }
      }.onFailure {
        updateTask(taskId) { it.copy(isCopying = false) }
      }
    }
  }

  private suspend fun downloadAudioWithHlsFallback(
    audio: AudioChoice,
    workDir: File,
    preferHlsFirst: Boolean = false,
    onProgress: (Float) -> Unit,
  ): File {
    if (preferHlsFirst && !audio.hlsPlaylistUrl.isNullOrBlank()) {
      val hlsFile = File(workDir, "audio_hls.aac")
      HlsDownloader.downloadPlaylist(
        playlistUrl = audio.hlsPlaylistUrl,
        dest = hlsFile,
        stripId3Prefix = true,
        onProgress = onProgress,
      )
      return hlsFile
    }

    if (audio.url.isNotBlank()) {
      val directFile = File(workDir, "audio.${audio.ext}")
      val res = runCatching {
        StreamDownloader.download(
          url = audio.url,
          dest = directFile,
          knownLength = audio.contentLength,
          onProgress = onProgress,
        )
      }
      if (res.isSuccess) return directFile
      directFile.delete()
      if (!audio.hlsPlaylistUrl.isNullOrBlank()) {
        val hlsFile = File(workDir, "audio_hls.aac")
        HlsDownloader.downloadPlaylist(
          playlistUrl = audio.hlsPlaylistUrl,
          dest = hlsFile,
          stripId3Prefix = true,
          onProgress = onProgress,
        )
        return hlsFile
      }
      throw res.exceptionOrNull()!!
    }

    if (!audio.hlsPlaylistUrl.isNullOrBlank()) {
      val hlsFile = File(workDir, "audio_hls.aac")
      HlsDownloader.downloadPlaylist(
        playlistUrl = audio.hlsPlaylistUrl,
        dest = hlsFile,
        stripId3Prefix = true,
        onProgress = onProgress,
      )
      return hlsFile
    }

    error("No audio stream URL")
  }

  fun cancel(id: String) {
    jobs.remove(id)?.cancel()
    updateTask(id) { if (it.isActive) it.copy(phase = DownloadPhase.Cancelled) else it }
  }

  fun dismiss(id: String) {
    _tasks.update { list -> list.filterNot { it.id == id } }
  }

  fun clearFinished() {
    _tasks.update { list -> list.filter { it.isActive } }
  }

  private fun addTask(task: DownloadTask) {
    _tasks.update { listOf(task) + it.take(19) }
  }

  private fun updateTask(id: String, transform: (DownloadTask) -> DownloadTask) {
    _tasks.update { list -> list.map { if (it.id == id) transform(it) else it } }
  }

  private fun startService() {
    runCatching {
      ContextCompat.startForegroundService(context, Intent(context, DownloadService::class.java))
    }
  }
}
