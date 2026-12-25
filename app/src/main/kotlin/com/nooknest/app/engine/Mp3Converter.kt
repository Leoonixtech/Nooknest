package com.nooknest.app.engine

import android.media.AudioFormat
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.nio.ByteOrder

/**
 * On-device conversion: decodes any Android-supported audio (AAC / Opus / Vorbis…)
 * with MediaCodec and re-encodes the PCM to MP3 with LAME.
 */
object Mp3Converter {

  suspend fun convert(
    input: File,
    output: File,
    bitrateKbps: Int,
    id3Tag: ByteArray?,
    fallbackDurationUs: Long = 0L,
    onProgress: (Float) -> Unit,
  ) {
    val extractor = MediaExtractor()
    var codec: MediaCodec? = null
    var encoder: LameMp3Encoder? = null
    try {
      extractor.setDataSource(input.absolutePath)
      val track = (0 until extractor.trackCount).firstOrNull {
        extractor.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
      } ?: error("No audio track")
      extractor.selectTrack(track)
      val inFormat = extractor.getTrackFormat(track)
      val mime = inFormat.getString(MediaFormat.KEY_MIME)!!
      val durationUs = if (inFormat.containsKey(MediaFormat.KEY_DURATION)) {
        inFormat.getLong(MediaFormat.KEY_DURATION)
      } else {
        fallbackDurationUs
      }

      var sampleRate = inFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
      var channels = inFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
      var pcmEncoding = AudioFormat.ENCODING_PCM_16BIT

      codec = MediaCodec.createDecoderByType(mime).apply {
        inFormat.setInteger(MediaFormat.KEY_PCM_ENCODING, AudioFormat.ENCODING_PCM_16BIT)
        configure(inFormat, null, null, 0)
        start()
      }

      BufferedOutputStream(FileOutputStream(output), 256 * 1024).use { out ->
        id3Tag?.let { out.write(it) }
        val info = MediaCodec.BufferInfo()
        var inputDone = false
        var outputDone = false
        var left = IntArray(0)
        var right = IntArray(0)
        var lastProgress = -1f

        while (!outputDone) {
          currentCoroutineContext().ensureActive()
          if (!inputDone) {
            val inIdx = codec.dequeueInputBuffer(10_000)
            if (inIdx >= 0) {
              val buf = codec.getInputBuffer(inIdx)!!
              val size = extractor.readSampleData(buf, 0)
              if (size < 0) {
                codec.queueInputBuffer(inIdx, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                inputDone = true
              } else {
                codec.queueInputBuffer(inIdx, 0, size, extractor.sampleTime, 0)
                extractor.advance()
              }
            }
          }

          val outIdx = codec.dequeueOutputBuffer(info, 10_000)
          when {
            outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
              val f = codec.outputFormat
              sampleRate = f.getInteger(MediaFormat.KEY_SAMPLE_RATE)
              channels = f.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
              if (f.containsKey(MediaFormat.KEY_PCM_ENCODING)) pcmEncoding = f.getInteger(MediaFormat.KEY_PCM_ENCODING)
            }
            outIdx >= 0 -> {
              if (info.size > 0) {
                val buf = codec.getOutputBuffer(outIdx)!!
                buf.position(info.offset)
                buf.limit(info.offset + info.size)
                buf.order(ByteOrder.nativeOrder())
                val outChannels = if (channels >= 2) 2 else 1
                if (encoder == null) encoder = LameMp3Encoder(sampleRate, outChannels, bitrateKbps)

                val bytesPerSample = if (pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT) 4 else 2
                val frames = info.size / (bytesPerSample * channels)
                if (frames > 0) {
                  if (left.size < frames) {
                    left = IntArray(frames)
                    right = IntArray(frames)
                  }
                  if (pcmEncoding == AudioFormat.ENCODING_PCM_FLOAT) {
                    val fb = buf.asFloatBuffer()
                    for (i in 0 until frames) {
                      val base = i * channels
                      left[i] = floatToInt(fb.get(base))
                      right[i] = if (channels >= 2) floatToInt(fb.get(base + 1)) else left[i]
                    }
                  } else {
                    val sb = buf.asShortBuffer()
                    for (i in 0 until frames) {
                      val base = i * channels
                      left[i] = sb.get(base).toInt() shl 16
                      right[i] = if (channels >= 2) sb.get(base + 1).toInt() shl 16 else left[i]
                    }
                  }
                  val (bytes, n) = encoder.encode(left, right, frames)
                  if (n > 0) out.write(bytes, 0, n)
                }

                if (durationUs > 0) {
                  val p = (info.presentationTimeUs.toFloat() / durationUs).coerceIn(0f, 1f)
                  if (p - lastProgress >= 0.005f) {
                    lastProgress = p
                    onProgress(p)
                  }
                }
              }
              codec.releaseOutputBuffer(outIdx, false)
              if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outputDone = true
            }
          }
        }
        encoder?.flush()?.let { (bytes, n) -> if (n > 0) out.write(bytes, 0, n) }
      }
      onProgress(1f)
    } finally {
      encoder?.close()
      runCatching { codec?.stop() }
      runCatching { codec?.release() }
      extractor.release()
    }
  }

  private fun floatToInt(f: Float): Int {
    val c = f.coerceIn(-1f, 1f)
    return (c * 32767f).toInt() shl 16
  }
}
