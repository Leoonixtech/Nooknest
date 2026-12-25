package com.nooknest.app.engine

import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.localization.Localization
import org.schabi.newpipe.extractor.services.youtube.YoutubeParsingHelper
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * OkHttp-backed NewPipe Downloader + shared HTTP client for media streaming & thumbnails.
 */
object OkHttpDownloader : Downloader() {
  const val DESKTOP_UA =
    "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:140.0) Gecko/20100101 Firefox/140.0"

  val client: OkHttpClient = OkHttpClient.Builder()
    .connectTimeout(25, TimeUnit.SECONDS)
    .readTimeout(35, TimeUnit.SECONDS)
    .writeTimeout(25, TimeUnit.SECONDS)
    .followRedirects(true)
    .followSslRedirects(true)
    .build()

  @Throws(IOException::class, ReCaptchaException::class)
  override fun execute(request: Request): Response {
    val method = request.httpMethod()
    val url = request.url()
    val bodyBytes = request.dataToSend()
    val body = when {
      bodyBytes != null -> bodyBytes.toRequestBody(null)
      method.equals("POST", ignoreCase = true) || method.equals("PUT", ignoreCase = true) ->
        ByteArray(0).toRequestBody(null)
      else -> null
    }

    val builder = okhttp3.Request.Builder()
      .method(method, body)
      .url(url)

    var hasUserAgent = false
    var hasCookie = false
    for ((name, values) in request.headers()) {
      if (name.equals("User-Agent", ignoreCase = true)) hasUserAgent = true
      if (name.equals("Cookie", ignoreCase = true)) hasCookie = true
      builder.removeHeader(name)
      for (value in values) {
        builder.addHeader(name, value)
      }
    }
    if (!hasUserAgent) {
      builder.header("User-Agent", DESKTOP_UA)
    }
    if (!hasCookie && url.contains("youtube.com", ignoreCase = true)) {
      builder.header("Cookie", "SOCS=CAI")
    }

    client.newCall(builder.build()).execute().use { res ->
      if (res.code == 429) {
        throw ReCaptchaException("Rate limited by YouTube", url)
      }
      val text = res.body?.string().orEmpty()
      val latestUrl = res.request.url.toString()
      return Response(res.code, res.message, res.headers.toMultimap(), text, latestUrl)
    }
  }

  /** Builds a stream download request with the exact client headers expected by YouTube. */
  fun buildStreamRequest(url: String, rangeStart: Long? = null, rangeEnd: Long? = null): okhttp3.Request {
    val ua = when {
      YoutubeParsingHelper.isVisionOsStreamingUrl(url) ->
        YoutubeParsingHelper.getVisionOsUserAgent(Localization.DEFAULT)
      url.contains("&c=ANDROID", ignoreCase = true) ->
        "com.google.android.youtube/20.10.38 (Linux; U; Android 14) gzip"
      url.contains("&c=IOS", ignoreCase = true) ->
        "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)"
      else -> DESKTOP_UA
    }

    return okhttp3.Request.Builder()
      .url(url)
      .header("User-Agent", ua)
      .header("Accept", "*/*")
      .header("Accept-Encoding", "identity")
      .apply {
        if (YoutubeParsingHelper.isWebStreamingUrl(url)) {
          header("Origin", "https://www.youtube.com")
          header("Referer", "https://www.youtube.com/")
        }
        if (rangeStart != null) {
          val range = if (rangeEnd != null) "bytes=$rangeStart-$rangeEnd" else "bytes=$rangeStart-"
          header("Range", range)
        }
      }
      .build()
  }
}
