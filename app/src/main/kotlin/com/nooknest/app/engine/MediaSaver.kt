package com.nooknest.app.engine

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import com.nooknest.app.data.OutputFormat
import com.nooknest.app.data.VideoSaveLocation
import java.io.File

data class SavedMedia(
  val uri: Uri,
  val displayName: String,
  val location: VideoSaveLocation,
)

/**
 * Publishes converted files to either Downloads/Nooknest (Files — with Videos/ isolated via
 * `.nomedia` so videos saved to Downloads do not leak into the device Camera Roll / Gallery)
 * or Movies/Nooknest (Camera Roll / Gallery).
 */
object MediaSaver {
  const val FOLDER = "Nooknest"
  private const val VIDEOS_SUBFOLDER = "Videos"
  private const val TAG = "NooknestMedia"

  fun save(
    context: Context,
    file: File,
    title: String,
    format: OutputFormat,
    videoLocation: VideoSaveLocation = VideoSaveLocation.Downloads,
  ): SavedMedia {
    val effectiveLocation = if (format.isVideo) videoLocation else VideoSaveLocation.Downloads
    val resolver = context.contentResolver
    val name = sanitize(title).ifBlank { "nooknest_${System.currentTimeMillis()}" } + "." + format.ext
    val (collection, relPath) = collectionAndPath(effectiveLocation, format.isVideo)

    if (format.isVideo && effectiveLocation == VideoSaveLocation.Downloads) {
      ensureNoMediaMarker(context, relPath)
    }

    val values = ContentValues().apply {
      put(MediaStore.MediaColumns.DISPLAY_NAME, name)
      put(MediaStore.MediaColumns.MIME_TYPE, format.mime)
      put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
      put(MediaStore.MediaColumns.IS_PENDING, 1)
    }
    val uri = resolver.insert(collection, values) ?: error("Could not create file")
    try {
      resolver.openOutputStream(uri)!!.use { out -> file.inputStream().use { it.copyTo(out, 256 * 1024) } }
      values.clear()
      values.put(MediaStore.MediaColumns.IS_PENDING, 0)
      resolver.update(uri, values, null, null)
    } catch (t: Throwable) {
      runCatching { resolver.delete(uri, null, null) }
      throw t
    }
    return SavedMedia(uri = uri, displayName = name, location = effectiveLocation)
  }

  /** Copies an already-saved video (MP4 or MOV) URI to the opposite destination (Camera Roll <-> Downloads). */
  fun copyVideoToLocation(
    context: Context,
    sourceUri: Uri,
    title: String,
    format: OutputFormat,
    targetLocation: VideoSaveLocation,
  ): SavedMedia {
    val resolver = context.contentResolver
    val name = sanitize(title).ifBlank { "nooknest_${System.currentTimeMillis()}" } + "." + format.ext
    val (collection, relPath) = collectionAndPath(targetLocation, isVideo = true)

    if (targetLocation == VideoSaveLocation.Downloads) {
      ensureNoMediaMarker(context, relPath)
    }

    val values = ContentValues().apply {
      put(MediaStore.MediaColumns.DISPLAY_NAME, name)
      put(MediaStore.MediaColumns.MIME_TYPE, format.mime)
      put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
      put(MediaStore.MediaColumns.IS_PENDING, 1)
    }
    val destUri = resolver.insert(collection, values) ?: error("Could not create file")
    try {
      resolver.openInputStream(sourceUri)!!.use { input ->
        resolver.openOutputStream(destUri)!!.use { out ->
          input.copyTo(out, 256 * 1024)
        }
      }
      values.clear()
      values.put(MediaStore.MediaColumns.IS_PENDING, 0)
      resolver.update(destUri, values, null, null)
    } catch (t: Throwable) {
      runCatching { resolver.delete(destUri, null, null) }
      throw t
    }
    return SavedMedia(uri = destUri, displayName = name, location = targetLocation)
  }

  /**
   * Places a real `.nomedia` marker inside `Download/Nooknest/Videos/` so Android's MediaScanner
   * keeps videos saved to Downloads out of Camera Roll / Gallery apps while keeping them visible
   * in Files/Downloads and Nooknest's Library (and leaving MP3s in `Download/Nooknest/` indexed
   * for music players).
   *
   * Note: `MediaStore.Downloads.insert(DISPLAY_NAME = ".nomedia")` silently renames hidden files
   * to `_.nomedia`, which MediaScanner ignores. Direct `File` creation via Android's FUSE
   * MediaProvider creates a genuine `.nomedia` marker inside app-owned subdirectories.
   */
  private fun ensureNoMediaMarker(context: Context, relPath: String) {
    val dir = File(
      Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
      "$FOLDER/$VIDEOS_SUBFOLDER",
    )
    val marker = File(dir, ".nomedia")
    if (marker.exists()) return

    // Strategy 1: Direct File creation (works via FUSE MediaProvider on Android 11+)
    val createdViaFile = runCatching {
      if (!dir.exists()) dir.mkdirs()
      marker.exists() || marker.createNewFile()
    }
    if (createdViaFile.getOrDefault(false) && marker.exists()) {
      return
    }
    Log.w(TAG, "File .nomedia failed: ${createdViaFile.exceptionOrNull()?.message}")

    // Strategy 2: MediaStore.Files fallback (for Android 10 / OEMs blocking direct File mkdirs)
    val resolver = context.contentResolver
    val filesUri = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
    val createdViaMediaStore = runCatching {
      val v = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, ".nomedia")
        put(MediaStore.MediaColumns.MIME_TYPE, "application/octet-stream")
        put(MediaStore.MediaColumns.RELATIVE_PATH, relPath)
      }
      val uri = resolver.insert(filesUri, v)
      if (uri != null) {
        resolver.openOutputStream(uri)?.close()
        // Delete if MediaProvider sanitized the name to _.nomedia
        val actualName = resolver.query(
          uri,
          arrayOf(MediaStore.MediaColumns.DISPLAY_NAME),
          null,
          null,
          null,
        )?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
        if (actualName != ".nomedia") {
          resolver.delete(uri, null, null)
          false
        } else {
          true
        }
      } else {
        false
      }
    }
    if (!createdViaMediaStore.getOrDefault(false)) {
      Log.w(TAG, "MediaStore.Files .nomedia fallback failed: ${createdViaMediaStore.exceptionOrNull()?.message}")
    }
  }

  private fun collectionAndPath(location: VideoSaveLocation, isVideo: Boolean): Pair<Uri, String> = when (location) {
    VideoSaveLocation.Downloads ->
      MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) to
        if (isVideo) "${Environment.DIRECTORY_DOWNLOADS}/$FOLDER/$VIDEOS_SUBFOLDER"
        else "${Environment.DIRECTORY_DOWNLOADS}/$FOLDER"
    VideoSaveLocation.CameraRoll ->
      MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) to
        "${Environment.DIRECTORY_MOVIES}/$FOLDER"
  }

  private fun sanitize(s: String) = s.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), " ")
    .replace(Regex("\\s+"), " ").trim().take(120)
}
