package com.nooknest.app.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import kotlin.math.roundToInt

data class HlsAudioTrack(
  val groupId: String,
  val playlistUrl: String,
  val isDefault: Boolean,
)

data class HlsVideoTrack(
  val height: Int,
  val fps: Int,
  val bandwidth: Long,
  val codecs: String,
  val playlistUrl: String,
)

data class HlsMasterInfo(
  val bestAudio: HlsAudioTrack?,
  val videoTracks: List<HlsVideoTrack>,
)

/**
 * Parses YouTube VISIONOS HLS master playlists and downloads segments concurrently.
 * Used as an automatic HTTP 403 fallback when YouTube enforces poToken checks on direct URLs.
 */
object HlsDownloader {
  private const val MAX_RETRIES = 3
  private const val CONCURRENCY = 4

  private val attrUriRegex = Regex("""URI="([^"]+)"""")
  private val attrGroupRegex = Regex("""GROUP-ID="([^"]+)"""")
  private val attrResRegex = Regex("""RESOLUTION=(\d+)x(\d+)""")
  private val attrFpsRegex = Regex("""FRAME-RATE=([\d.]+)""")
  private val attrBwRegex = Regex("""BANDWIDTH=(\d+)""")
  private val attrCodecsRegex = Regex("""CODECS="([^"]+)"""")

  private fun visionOsUserAgent(): String =
    YoutubeParsingHelper.getVisionOsUserAgent(Localization.DEFAULT)

  suspend fun parseMaster(masterUrl: String): HlsMasterInfo? = withContext(Dispatchers.IO) {
    runCatching {
      val text = fetchText(masterUrl)
      val lines = text.lines()
      val audioTracks = mutableListOf<HlsAudioTrack>()
      val videoTracks = mutableListOf<HlsVideoTrack>()

      var i = 0
      while (i < lines.size) {
        val line = lines[i].trim()
        if (line.startsWith("#EXT-X-MEDIA:") && line.contains("TYPE=AUDIO")) {
          val uri = attrUriRegex.find(line)?.groupValues?.getOrNull(1)
          if (!uri.isNullOrBlank()) {
            val group = attrGroupRegex.find(line)?.groupValues?.getOrNull(1).orEmpty()
            val isDef = line.contains("DEFAULT=YES", ignoreCase = true)
            audioTracks += HlsAudioTrack(groupId = group, playlistUrl = uri, isDefault = isDef)
          }
        } else if (line.startsWith("#EXT-X-STREAM-INF:")) {
          val nextUrl = lines.getOrNull(i + 1)?.trim().orEmpty()
          if (nextUrl.startsWith("http")) {
            val resMatch = attrResRegex.find(line)
            val height = resMatch?.groupValues?.getOrNull(2)?.toIntOrNull() ?: 0
            val fps = attrFpsRegex.find(line)?.groupValues?.getOrNull(1)?.toFloatOrNull()?.roundToInt() ?: 0
            val bw = attrBwRegex.find(line)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
            val codecs = attrCodecsRegex.find(line)?.groupValues?.getOrNull(1).orEmpty()
            if (height > 0) {
              videoTracks += HlsVideoTrack(
                height = height,
                fps = fps,
                bandwidth = bw,
                codecs = codecs,
                playlistUrl = nextUrl,
              )
            }
            i++
          }
        }
        i++
      }

      // Group 234 is YouTube's high-bitrate stereo AAC track (233 is lower bitrate HE-AAC)
      val bestAudio = audioTracks
        .sortedWith(
          compareByDescending<HlsAudioTrack> { it.isDefault }
            .thenByDescending { it.groupId == "234" }
            .thenByDescending { it.groupId.toIntOrNull() ?: 0 },
        )
        .firstOrNull()

      HlsMasterInfo(bestAudio = bestAudio, videoTracks = videoTracks)
    }.getOrNull()
  }

  /**
   * Downloads an HLS media playlist to [dest]:
   * - If `#EXT-X-MAP` is present (fMP4), writes init map + all fragments -> standard fMP4.
   * - If [stripId3Prefix] is true (HLS packed ADTS AAC audio), strips each segment's leading
   *   ID3v2 timestamp tag so the output is a clean, continuous ADTS `.aac` file.
   * - Otherwise (MPEG-TS), concatenates all `.ts` segments cleanly.
   */
  suspend fun downloadPlaylist(
    playlistUrl: String,
    dest: File,
    stripId3Prefix: Boolean,
    onProgress: (Float) -> Unit,
  ) = withContext(Dispatchers.IO) {
    dest.parentFile?.mkdirs()
    val text = fetchText(playlistUrl)
    val lines = text.lines()

    var mapUrl: String? = null
    val segments = mutableListOf<String>()
    for (raw in lines) {
      val line = raw.trim()
      if (line.startsWith("#EXT-X-MAP:")) {
        mapUrl = attrUriRegex.find(line)?.groupValues?.getOrNull(1)
      } else if (line.startsWith("http")) {
        segments += line
      }
    }
    if (segments.isEmpty()) throw IOException("Empty HLS playlist")

    val totalUnits = segments.size + if (mapUrl != null) 1 else 0
    var completed = 0

    BufferedOutputStream(FileOutputStream(dest), 256 * 1024).use { out ->
      if (mapUrl != null) {
        currentCoroutineContext().ensureActive()
        val initBytes = downloadSegmentWithRetry(mapUrl)
        out.write(initBytes)
        completed++
        onProgress(completed.toFloat() / totalUnits)
      }

      // Download in ordered batches of CONCURRENCY for fast throughput with bounded memory
      var idx = 0
      while (idx < segments.size) {
        currentCoroutineContext().ensureActive()
        val end = minOf(idx + CONCURRENCY, segments.size)
        val batchUrls = segments.subList(idx, end)
        val batchBytes = coroutineScope {
          batchUrls.map { url ->
            async(Dispatchers.IO) { downloadSegmentWithRetry(url) }
          }.awaitAll()
        }
        for (bytes in batchBytes) {
          if (stripId3Prefix) {
            val offset = findId3SkipOffset(bytes)
            if (offset < bytes.size) {
              out.write(bytes, offset, bytes.size - offset)
            }
          } else {
            out.write(bytes)
          }
          completed++
          onProgress((completed.toFloat() / totalUnits).coerceIn(0f, 1f))
        }
        idx = end
      }
    }
    onProgress(1f)
  }

  private fun findId3SkipOffset(data: ByteArray): Int {
    if (data.size < 10) return 0
    if (data[0] != 'I'.code.toByte() || data[1] != 'D'.code.toByte() || data[2] != '3'.code.toByte()) {
      return 0
    }
    val size = ((data[6].toInt() and 0x7F) shl 21) or
      ((data[7].toInt() and 0x7F) shl 14) or
      ((data[8].toInt() and 0x7F) shl 7) or
      (data[9].toInt() and 0x7F)
    val end = 10 + size
    return if (end in 10 until data.size) end else 0
  }

  private suspend fun downloadSegmentWithRetry(url: String): ByteArray {
    var lastErr: Throwable? = null
    for (attempt in 1..MAX_RETRIES) {
      currentCoroutineContext().ensureActive()
      try {
        val req = okhttp3.Request.Builder()
          .url(url)
          .header("User-Agent", visionOsUserAgent())
          .header("Accept", "*/*")
          .build()
        OkHttpDownloader.client.newCall(req).execute().use { res ->
          if (!res.isSuccessful) throw IOException("HLS segment HTTP ${res.code}")
          return res.body.bytes()
        }
      } catch (t: Throwable) {
        currentCoroutineContext().ensureActive()
        lastErr = t
        if (attempt < MAX_RETRIES) delay(350L * attempt)
      }
    }
    throw lastErr ?: IOException("HLS segment failed")
  }

  private fun fetchText(url: String): String {
    val req = okhttp3.Request.Builder()
      .url(url)
      .header("User-Agent", visionOsUserAgent())
      .header("Accept", "*/*")
      .build()
    OkHttpDownloader.client.newCall(req).execute().use { res ->
      if (!res.isSuccessful) throw IOException("HLS manifest HTTP ${res.code}")
      return res.body.string()
    }
  }
}
