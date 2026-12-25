package com.nooknest.app.engine

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import java.io.ByteArrayOutputStream

/** Minimal ID3v2.3 tag writer (title, artist, cover art). */
object Id3Writer {

  fun build(title: String?, artist: String?, cover: ByteArray?): ByteArray {
    val frames = ByteArrayOutputStream()
    title?.takeIf { it.isNotBlank() }?.let { frames.write(textFrame("TIT2", it)) }
    artist?.takeIf { it.isNotBlank() }?.let { frames.write(textFrame("TPE1", it)) }
    cover?.let { squareJpeg(it) }?.let { frames.write(apicFrame(it)) }

    val body = frames.toByteArray()
    val out = ByteArrayOutputStream()
    out.write(byteArrayOf('I'.code.toByte(), 'D'.code.toByte(), '3'.code.toByte(), 3, 0, 0))
    out.write(syncSafe(body.size))
    out.write(body)
    return out.toByteArray()
  }

  private fun textFrame(id: String, text: String): ByteArray {
    val payload = ByteArrayOutputStream()
    payload.write(1) // UTF-16 with BOM
    payload.write(byteArrayOf(0xFF.toByte(), 0xFE.toByte()))
    payload.write(text.toByteArray(Charsets.UTF_16LE))
    return frame(id, payload.toByteArray())
  }

  private fun apicFrame(jpeg: ByteArray): ByteArray {
    val payload = ByteArrayOutputStream()
    payload.write(0) // ISO-8859-1
    payload.write("image/jpeg".toByteArray(Charsets.ISO_8859_1))
    payload.write(0)
    payload.write(3) // front cover
    payload.write(0) // empty description
    payload.write(jpeg)
    return frame("APIC", payload.toByteArray())
  }

  private fun frame(id: String, data: ByteArray): ByteArray {
    val out = ByteArrayOutputStream()
    out.write(id.toByteArray(Charsets.ISO_8859_1))
    val s = data.size
    out.write(byteArrayOf((s ushr 24).toByte(), (s ushr 16).toByte(), (s ushr 8).toByte(), s.toByte()))
    out.write(byteArrayOf(0, 0))
    out.write(data)
    return out.toByteArray()
  }

  private fun syncSafe(size: Int): ByteArray = byteArrayOf(
    ((size shr 21) and 0x7F).toByte(),
    ((size shr 14) and 0x7F).toByte(),
    ((size shr 7) and 0x7F).toByte(),
    (size and 0x7F).toByte(),
  )

  /** Center-crops the thumbnail to a square album cover and re-encodes it as JPEG. */
  private fun squareJpeg(bytes: ByteArray): ByteArray? = runCatching {
    val src = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
    val side = minOf(src.width, src.height)
    val sq = Bitmap.createBitmap(src, (src.width - side) / 2, (src.height - side) / 2, side, side)
    val scaled = if (side > 800) Bitmap.createScaledBitmap(sq, 800, 800, true) else sq
    ByteArrayOutputStream().also { scaled.compress(Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()
  }.getOrNull()
}
