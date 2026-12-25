package com.nooknest.app.engine

import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.AudioStream
import org.schabi.newpipe.extractor.stream.AudioTrackType
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.VideoStream

data class AudioChoice(
  val url: String,
  val format: MediaFormat?,
  val bitrateKbps: Int,
  val contentLength: Long,
  val ext: String,
  val hlsPlaylistUrl: String? = null,
)

data class VideoChoice(
  val height: Int,
  val fps: Int,
  val label: String,
  val videoUrl: String,
  val videoExt: String,
  val videoLength: Long,
  val audio: AudioChoice?,
  val isProgressive: Boolean,
  val fallbackVideoUrl: String? = null,
  val fallbackVideoExt: String? = null,
  val fallbackVideoLength: Long = -1L,
  val hlsVideoPlaylistUrl: String? = null,
  val hlsVideoExt: String = "ts",
) {
  val is4K: Boolean get() = height >= 2160

  val estimatedBytes: Long
    get() {
      val v = videoLength.coerceAtLeast(0L)
      val a = audio?.contentLength?.coerceAtLeast(0L) ?: 0L
      return if (v > 0L) v + a else 0L
    }
}

data class FetchedVideo(
  val id: String,
  val url: String,
  val title: String,
  val channel: String,
  val durationSec: Long,
  val thumbnailUrl: String?,
  val bestAudioForMp3: AudioChoice?,
  val mp4Choices: List<VideoChoice>,
) {
  val has4K: Boolean get() = mp4Choices.any { it.is4K }
}

object YouTubeFetcher {
  private val urlRegex = Regex(
    """https?://(?:www\.|m\.|music\.)?(?:youtube\.com/[^\s]+|youtu\.be/[^\s]+)""",
    RegexOption.IGNORE_CASE,
  )

  fun extractUrl(raw: String): String? {
    val trimmed = raw.trim()
    if (trimmed.isBlank()) return null
    urlRegex.find(trimmed)?.let { return it.value.trimEnd('.', ',', ')', ']', '"', '\'') }
    if (trimmed.contains("youtu.be/", ignoreCase = true) ||
      trimmed.contains("youtube.com/", ignoreCase = true)
    ) {
      val token = trimmed.split(Regex("\\s+")).firstOrNull {
        it.contains("youtu.be/", ignoreCase = true) || it.contains("youtube.com/", ignoreCase = true)
      } ?: return null
      return if (token.startsWith("http", ignoreCase = true)) token else "https://$token"
    }
    return null
  }

  suspend fun fetch(rawInput: String): FetchedVideo = withContext(Dispatchers.IO) {
    val cleanUrl = extractUrl(rawInput) ?: throw IllegalArgumentException("Invalid YouTube link")
    val info = StreamInfo.getInfo(ServiceList.YouTube, cleanUrl)

    // Parse HLS master playlist (VISIONOS) when available so HTTP 403 direct streams fall back seamlessly
    val hlsMaster = info.hlsUrl?.takeIf { it.isNotBlank() }?.let { HlsDownloader.parseMaster(it) }
    val hlsAudioUrl = hlsMaster?.bestAudio?.playlistUrl

    val thumb = info.thumbnails
      .sortedByDescending { it.width * it.height }
      .firstOrNull { it.url.isNotBlank() }
      ?.url

    val usableAudio = info.audioStreams
      .filter { it.isUrl && it.content.isNotBlank() && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP }

    val preferredAudioPool = usableAudio
      .filter { it.audioTrackType == null || it.audioTrackType == AudioTrackType.ORIGINAL }
      .ifEmpty { usableAudio }

    // MediaMuxer MP4 expects M4A/AAC audio
    val bestM4aAudio = preferredAudioPool
      .filter { it.format == MediaFormat.M4A || it.codec.orEmpty().startsWith("mp4a", ignoreCase = true) }
      .maxByOrNull { it.averageBitrate.takeIf { b -> b > 0 } ?: it.bitrate }
      ?.toAudioChoice(hlsAudioUrl)
      ?: hlsAudioUrl?.let {
        AudioChoice(url = "", format = MediaFormat.M4A, bitrateKbps = 128, contentLength = -1L, ext = "aac", hlsPlaylistUrl = it)
      }

    // For MP3 conversion, prefer M4A/AAC (or HLS ADTS AAC fallback), then WebM Opus
    val bestAudioForMp3 = bestM4aAudio ?: preferredAudioPool
      .filter {
        it.format == MediaFormat.M4A ||
          it.format == MediaFormat.WEBMA_OPUS ||
          it.format == MediaFormat.WEBMA ||
          it.format == MediaFormat.OPUS
      }
      .maxByOrNull { it.averageBitrate.takeIf { b -> b > 0 } ?: it.bitrate }
      ?.toAudioChoice(hlsAudioUrl)
      ?: preferredAudioPool.maxByOrNull { it.averageBitrate.takeIf { b -> b > 0 } ?: it.bitrate }?.toAudioChoice(hlsAudioUrl)

    val mp4Choices = buildMp4Choices(info, bestM4aAudio, hlsMaster)

    FetchedVideo(
      id = info.id.orEmpty(),
      url = cleanUrl,
      title = info.name.orEmpty().ifBlank { "YouTube Video" },
      channel = info.uploaderName.orEmpty(),
      durationSec = info.duration.coerceAtLeast(0L),
      thumbnailUrl = thumb,
      bestAudioForMp3 = bestAudioForMp3,
      mp4Choices = mp4Choices,
    )
  }

  private fun buildMp4Choices(
    info: StreamInfo,
    m4aAudio: AudioChoice?,
    hlsMaster: HlsMasterInfo?,
  ): List<VideoChoice> {
    val progressiveMp4 = info.videoStreams
      .filter {
        it.isUrl && it.content.isNotBlank() &&
          it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP &&
          it.format == MediaFormat.MPEG_4
      }

    val videoOnlyCandidates = info.videoOnlyStreams
      .filter {
        it.isUrl && it.content.isNotBlank() &&
          it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP &&
          (it.format == MediaFormat.MPEG_4 || it.format == MediaFormat.WEBM) &&
          codecMuxRank(it.codec, it.format) > 0
      }

    // Index best HLS video track per normalized height (preferring avc1 -> vp09 SDR -> vp09 HDR)
    val hlsByHeight: Map<Int, HlsVideoTrack> = hlsMaster?.videoTracks
      .orEmpty()
      .filter { it.height in 144..2160 }
      .groupBy { normalizeHeight(it.height) }
      .mapValues { (_, tracks) ->
        tracks.sortedWith(
          compareByDescending<HlsVideoTrack> { hlsCodecRank(it.codecs) }
            .thenByDescending { it.fps <= 60 }
            .thenByDescending { it.fps }
            .thenByDescending { it.bandwidth },
        ).first()
      }

    val byHeight = linkedMapOf<Int, VideoChoice>()

    if (m4aAudio != null) {
      val grouped = videoOnlyCandidates
        .filter { resolveHeight(it) in 144..2160 }
        .groupBy { normalizeHeight(resolveHeight(it)) }

      for ((height, list) in grouped) {
        val ranked = list.sortedWith(
          compareByDescending<VideoStream> { codecMuxRank(it.codec, it.format) }
            .thenByDescending { it.fps <= 60 }
            .thenByDescending { it.fps }
            .thenByDescending { it.bitrate },
        )
        val picked = ranked.first()
        val fallback = ranked.firstOrNull {
          it !== picked && codecMuxRank(it.codec, it.format) != codecMuxRank(picked.codec, picked.format)
        }
        val hlsTrack = hlsByHeight[height]
        val fps = picked.fps.coerceAtLeast(0)
        byHeight[height] = VideoChoice(
          height = height,
          fps = fps,
          label = formatResolutionLabel(height, fps),
          videoUrl = picked.content,
          videoExt = picked.format?.suffix ?: "mp4",
          videoLength = picked.itagItem?.contentLength ?: -1L,
          audio = m4aAudio,
          isProgressive = false,
          fallbackVideoUrl = fallback?.content,
          fallbackVideoExt = fallback?.format?.suffix,
          fallbackVideoLength = fallback?.itagItem?.contentLength ?: -1L,
          hlsVideoPlaylistUrl = hlsTrack?.playlistUrl,
          hlsVideoExt = if (hlsTrack?.codecs.orEmpty().contains("vp09", ignoreCase = true)) "mp4" else "ts",
        )
      }
    }

    // Fill in any progressive MP4 resolutions not already present
    for (stream in progressiveMp4) {
      val height = normalizeHeight(resolveHeight(stream))
      if (height <= 0 || height > 2160) continue
      if (!byHeight.containsKey(height)) {
        val fps = stream.fps.coerceAtLeast(0)
        val hlsTrack = hlsByHeight[height]
        byHeight[height] = VideoChoice(
          height = height,
          fps = fps,
          label = formatResolutionLabel(height, fps),
          videoUrl = stream.content,
          videoExt = "mp4",
          videoLength = stream.itagItem?.contentLength ?: -1L,
          audio = if (hlsTrack != null) m4aAudio else null,
          isProgressive = true,
          hlsVideoPlaylistUrl = hlsTrack?.playlistUrl,
          hlsVideoExt = if (hlsTrack?.codecs.orEmpty().contains("vp09", ignoreCase = true)) "mp4" else "ts",
        )
      }
    }

    // Also include any HLS-only resolutions (e.g., 4K when only HLS carries it)
    if (m4aAudio != null && m4aAudio.hlsPlaylistUrl != null) {
      for ((height, hlsTrack) in hlsByHeight) {
        if (!byHeight.containsKey(height)) {
          val estBytes = if (info.duration > 0 && hlsTrack.bandwidth > 0) {
            (hlsTrack.bandwidth / 8L) * info.duration
          } else {
            -1L
          }
          byHeight[height] = VideoChoice(
            height = height,
            fps = hlsTrack.fps,
            label = formatResolutionLabel(height, hlsTrack.fps),
            videoUrl = "",
            videoExt = if (hlsTrack.codecs.contains("vp09", ignoreCase = true)) "mp4" else "ts",
            videoLength = estBytes,
            audio = m4aAudio,
            isProgressive = false,
            hlsVideoPlaylistUrl = hlsTrack.playlistUrl,
            hlsVideoExt = if (hlsTrack.codecs.contains("vp09", ignoreCase = true)) "mp4" else "ts",
          )
        }
      }
    }

    return byHeight.values.sortedByDescending { it.height }
  }

  private fun hlsCodecRank(codecs: String): Int {
    val c = codecs.lowercase()
    return when {
      c.contains("avc1") -> 3
      c.contains("vp09.00") -> 2 // 8-bit SDR VP9 (widest compatibility)
      c.contains("vp09") -> 1
      else -> 0
    }
  }

  private fun codecMuxRank(codec: String?, format: MediaFormat?): Int {
    val c = codec.orEmpty().lowercase()
    return when {
      c.startsWith("avc") || c.startsWith("mp4v") -> 4
      c.startsWith("hev") || c.startsWith("hvc") -> 3
      c.startsWith("av01") && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> 2
      c.startsWith("vp9") || c.startsWith("vp09") -> 1
      c.isBlank() && format == MediaFormat.MPEG_4 -> 3
      else -> 0
    }
  }

  private fun normalizeHeight(h: Int): Int = when {
    h in 2000..2200 -> 2160
    h in 1350..1500 -> 1440
    h in 1000..1120 -> 1080
    h in 680..760 -> 720
    h in 440..520 -> 480
    h in 320..390 -> 360
    h in 210..270 -> 240
    else -> h
  }

  private fun formatResolutionLabel(height: Int, fps: Int): String = when {
    height >= 2160 -> if (fps > 30) "4K $fps" else "4K"
    height >= 1440 -> if (fps > 30) "1440p$fps" else "1440p"
    else -> if (fps > 30) "${height}p$fps" else "${height}p"
  }

  private fun resolveHeight(s: VideoStream): Int {
    if (s.height > 0) return s.height
    val res = s.getResolution().orEmpty()
    if (res.contains("4k", ignoreCase = true)) return 2160
    val digits = Regex("(\\d{3,4})p").find(res)?.groupValues?.getOrNull(1)
    return digits?.toIntOrNull() ?: 0
  }

  private fun AudioStream.toAudioChoice(hlsPlaylistUrl: String?): AudioChoice = AudioChoice(
    url = content,
    format = format,
    bitrateKbps = averageBitrate.takeIf { it > 0 } ?: (bitrate / 1000).coerceAtLeast(128),
    contentLength = itagItem?.contentLength ?: -1L,
    ext = format?.suffix ?: "m4a",
    hlsPlaylistUrl = hlsPlaylistUrl,
  )

  suspend fun downloadThumbnail(url: String?): ByteArray? = withContext(Dispatchers.IO) {
    if (url.isNullOrBlank()) return@withContext null
    runCatching {
      val req = okhttp3.Request.Builder()
        .url(url)
        .header("User-Agent", OkHttpDownloader.DESKTOP_UA)
        .build()
      OkHttpDownloader.client.newCall(req).execute().use { res ->
        if (res.isSuccessful) res.body.bytes() else null
      }
    }.getOrNull()
  }
}
