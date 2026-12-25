package com.nooknest.app.engine

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

class HttpStatusException(val code: Int, message: String) : IOException(message)

/**
 * Downloads YouTube media streams using chunked byte-range requests with fast fail on HTTP 403
 * so the caller can switch immediately to HLS fallback without stalling.
 */
object StreamDownloader {
  private const val CHUNK_BYTES = 2L * 1024L * 1024L
  private const val BUFFER_SIZE = 64 * 1024
  private const val MAX_RETRIES = 3

  suspend fun download(
    url: String,
    dest: File,
    knownLength: Long = -1L,
    onProgress: (Float) -> Unit,
  ) {
    if (url.isBlank()) throw HttpStatusException(403, "No direct stream URL")
    dest.parentFile?.mkdirs()
    var totalLength = knownLength

    if (totalLength > 0L) {
      downloadChunked(url, dest, totalLength, onProgress)
      return
    }

    var downloaded = 0L
    val firstReq = OkHttpDownloader.buildStreamRequest(url, 0L, CHUNK_BYTES - 1L)
    OkHttpDownloader.client.newCall(firstReq).execute().use { res ->
      if (!res.isSuccessful) throw HttpStatusException(res.code, "HTTP ${res.code}")
      val contentRange = res.header("Content-Range")
      val parsedTotal = contentRange?.substringAfter('/')?.toLongOrNull()
      val contentLength = res.body.contentLength().takeIf { it > 0L }
      totalLength = parsedTotal ?: contentLength ?: -1L

      BufferedOutputStream(FileOutputStream(dest), BUFFER_SIZE).use { out ->
        val input = res.body.byteStream()
        val buf = ByteArray(BUFFER_SIZE)
        while (true) {
          currentCoroutineContext().ensureActive()
          val n = input.read(buf)
          if (n < 0) break
          out.write(buf, 0, n)
          downloaded += n
          if (totalLength > 0L) {
            onProgress((downloaded.toFloat() / totalLength).coerceIn(0f, 1f))
          }
        }
      }

      if (res.code == 200 || (totalLength > 0L && downloaded >= totalLength) || totalLength <= 0L) {
        onProgress(1f)
        return
      }
    }

    downloadChunked(url, dest, totalLength, onProgress, startOffset = downloaded)
  }

  private suspend fun downloadChunked(
    url: String,
    dest: File,
    totalLength: Long,
    onProgress: (Float) -> Unit,
    startOffset: Long = 0L,
  ) {
    var pos = startOffset
    var lastReported = -1f

    BufferedOutputStream(FileOutputStream(dest, startOffset > 0L), BUFFER_SIZE).use { out ->
      val buf = ByteArray(BUFFER_SIZE)
      while (pos < totalLength) {
        currentCoroutineContext().ensureActive()
        val end = minOf(pos + CHUNK_BYTES - 1L, totalLength - 1L)
        var attempt = 0
        var lastError: Throwable? = null
        var chunkDone = false

        while (attempt < MAX_RETRIES && !chunkDone) {
          attempt++
          try {
            val req = OkHttpDownloader.buildStreamRequest(url, pos, end)
            OkHttpDownloader.client.newCall(req).execute().use { res ->
              if (res.code == 403) throw HttpStatusException(403, "HTTP 403")
              if (!res.isSuccessful) throw HttpStatusException(res.code, "HTTP ${res.code}")
              val input = res.body.byteStream()
              var chunkRead = 0L
              while (true) {
                currentCoroutineContext().ensureActive()
                val n = input.read(buf)
                if (n < 0) break
                out.write(buf, 0, n)
                chunkRead += n
                pos += n
                val p = (pos.toFloat() / totalLength).coerceIn(0f, 1f)
                if (p - lastReported >= 0.005f) {
                  lastReported = p
                  onProgress(p)
                }
              }
              if (chunkRead == 0L) throw IOException("Unexpected EOF at $pos/$totalLength")
              if (res.code == 200) {
                pos = totalLength
              }
              chunkDone = true
            }
          } catch (e: HttpStatusException) {
            // Do not waste retries on 403 — let caller immediately switch to HLS fallback
            if (e.code == 403) throw e
            currentCoroutineContext().ensureActive()
            lastError = e
            if (attempt < MAX_RETRIES) delay(400L * attempt)
          } catch (t: Throwable) {
            currentCoroutineContext().ensureActive()
            lastError = t
            if (attempt < MAX_RETRIES) delay(400L * attempt)
          }
        }
        if (!chunkDone) {
          throw lastError ?: IOException("Failed to download stream")
        }
      }
    }
    onProgress(1f)
  }
}
