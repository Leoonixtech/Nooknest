package com.nooknest.app.engine

import android.annotation.SuppressLint
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer

/**
 * On-device conversion to MP4 or QuickTime MOV: remuxes video (H.264, HEVC, AV1, or VP9
 * from DASH MP4, fMP4, or MPEG-TS) and AAC audio (M4A or ADTS AAC) into a synchronized
 * ISO BMFF / QuickTime container.
 */
object Mp4Muxer {

  private class Source(
    val extractor: MediaExtractor,
    val muxTrack: Int,
    val isVideo: Boolean,
    val basePtsUs: Long,
  ) {
    var done = false
    var lastAudioPtsUs: Long = 0L

    fun currentNormalizedPts(): Long {
      val raw = extractor.sampleTime
      if (raw < 0L) return Long.MAX_VALUE
      return (raw - basePtsUs).coerceAtLeast(0L)
    }
  }

  /**
   * Scans the initial samples of a track (up to ~1.5-4s) to find the true minimum presentation
   * timestamp, handling both B-frame open-GOP lead-in and non-zero MPEG-TS starting PTS.
   */
  private fun findMinPtsUs(file: File, trackIndex: Int, maxSamples: Int = 96): Long {
    val probe = MediaExtractor()
    return try {
      probe.setDataSource(file.absolutePath)
      probe.selectTrack(trackIndex)
      var minPts = Long.MAX_VALUE
      var count = 0
      while (count < maxSamples) {
        val t = probe.sampleTime
        if (t < 0L) break
        if (t < minPts) minPts = t
        count++
        if (!probe.advance()) break
      }
      if (minPts == Long.MAX_VALUE) 0L else minPts
    } catch (_: Throwable) {
      0L
    } finally {
      runCatching { probe.release() }
    }
  }

  @SuppressLint("WrongConstant")
  suspend fun mux(
    video: File,
    audio: File?,
    output: File,
    fallbackDurationUs: Long = 0L,
    quickTimeMov: Boolean = false,
    onProgress: (Float) -> Unit,
  ) {
    val extractors = mutableListOf<MediaExtractor>()
    val muxer = MediaMuxer(output.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
    var started = false
    try {
      data class PendingTrack(
        val file: File,
        val trackIndex: Int,
        val isVideo: Boolean,
        val minPtsUs: Long,
        val format: MediaFormat,
      )

      val pending = mutableListOf<PendingTrack>()
      var durationUs = fallbackDurationUs
      var maxInput = 6 * 1024 * 1024

      fun probeTrack(file: File, prefix: String) {
        val ex = MediaExtractor()
        try {
          ex.setDataSource(file.absolutePath)
          for (i in 0 until ex.trackCount) {
            val f = ex.getTrackFormat(i)
            val mime = f.getString(MediaFormat.KEY_MIME) ?: continue
            if (!mime.startsWith(prefix)) continue
            if (f.containsKey(MediaFormat.KEY_DURATION)) {
              durationUs = maxOf(durationUs, f.getLong(MediaFormat.KEY_DURATION))
            }
            if (f.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
              maxInput = maxOf(maxInput, f.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
            }
            val minPts = findMinPtsUs(file, i)
            pending += PendingTrack(
              file = file,
              trackIndex = i,
              isVideo = prefix == "video/",
              minPtsUs = minPts,
              format = f,
            )
            return
          }
        } finally {
          runCatching { ex.release() }
        }
      }

      if (audio == null) {
        probeTrack(video, "video/")
        probeTrack(video, "audio/")
      } else {
        probeTrack(video, "video/")
        probeTrack(audio, "audio/")
      }
      require(pending.isNotEmpty()) { "No tracks to mux" }

      // Keep shared base timestamp when video+audio come from the same container to preserve A/V offset;
      // normalize each track independently when combining separate DASH/HLS files.
      val sharedBaseUs = if (audio == null) pending.minOf { it.minPtsUs } else -1L
      val sources = pending.map { pt ->
        val ex = MediaExtractor().also { extractors += it }
        ex.setDataSource(pt.file.absolutePath)
        ex.selectTrack(pt.trackIndex)
        val muxTrack = muxer.addTrack(pt.format)
        Source(
          extractor = ex,
          muxTrack = muxTrack,
          isVideo = pt.isVideo,
          basePtsUs = if (sharedBaseUs >= 0L) sharedBaseUs else pt.minPtsUs,
        )
      }

      muxer.start()
      started = true
      val buffer = ByteBuffer.allocateDirect(maxOf(maxInput, 6 * 1024 * 1024))
      val info = MediaCodec.BufferInfo()
      var lastProgress = -1f

      while (true) {
        currentCoroutineContext().ensureActive()
        val activeSources = sources.filter { !it.done }
        if (activeSources.isEmpty()) break
        val next = activeSources.minByOrNull { it.currentNormalizedPts() } ?: break
        val ex = next.extractor
        buffer.clear()
        val size = ex.readSampleData(buffer, 0)
        if (size < 0) {
          next.done = true
          continue
        }
        val rawPts = ex.sampleTime
        val shifted = if (rawPts >= 0L) (rawPts - next.basePtsUs).coerceAtLeast(0L) else 0L
        // Preserve true out-of-order B-frame presentation timestamps for video tracks (supported
        // natively by Android MediaMuxer on API 29+); only enforce monotonicity on audio tracks.
        val normalized = if (next.isVideo) {
          shifted
        } else {
          shifted.coerceAtLeast(next.lastAudioPtsUs).also { next.lastAudioPtsUs = it }
        }

        info.offset = 0
        info.size = size
        info.presentationTimeUs = normalized
        info.flags = if (ex.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC != 0) {
          MediaCodec.BUFFER_FLAG_KEY_FRAME
        } else {
          0
        }
        muxer.writeSampleData(next.muxTrack, buffer, info)
        ex.advance()

        if (durationUs > 0) {
          val p = (normalized.toFloat() / durationUs).coerceIn(0f, 1f)
          if (p - lastProgress >= 0.01f) {
            lastProgress = p
            onProgress(p)
          }
        }
      }
      onProgress(1f)
    } finally {
      if (started) runCatching { muxer.stop() }
      runCatching { muxer.release() }
      extractors.forEach { runCatching { it.release() } }
    }

    if (quickTimeMov && output.exists() && output.length() >= 24L) {
      patchQuickTimeBrand(output)
    }
  }

  /**
   * Patches the ISO BMFF `ftyp` box in-place to QuickTime (`qt  `) without altering box size,
   * preserving every `stco`/`co64` sample offset while producing a spec-compliant `.mov` header.
   */
  fun patchQuickTimeBrand(file: File) {
    runCatching {
      RandomAccessFile(file, "rw").use { raf ->
        val header = ByteArray(24)
        if (raf.read(header) < 16) return
        val boxSize = ((header[0].toInt() and 0xFF) shl 24) or
          ((header[1].toInt() and 0xFF) shl 16) or
          ((header[2].toInt() and 0xFF) shl 8) or
          (header[3].toInt() and 0xFF)
        if (header[4] == 'f'.code.toByte() &&
          header[5] == 't'.code.toByte() &&
          header[6] == 'y'.code.toByte() &&
          header[7] == 'p'.code.toByte() &&
          boxSize >= 16
        ) {
          // Major brand: "qt  ", minor version: 0x00000200
          raf.seek(8)
          raf.write(byteArrayOf('q'.code.toByte(), 't'.code.toByte(), ' '.code.toByte(), ' '.code.toByte()))
          raf.write(byteArrayOf(0x00, 0x00, 0x02, 0x00))
          // First compatible brand (if space exists inside ftyp): "qt  "
          if (boxSize >= 20) {
            raf.write(byteArrayOf('q'.code.toByte(), 't'.code.toByte(), ' '.code.toByte(), ' '.code.toByte()))
          }
        }
      }
    }
  }
}
