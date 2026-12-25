package com.nooknest.app.engine

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import com.nooknest.app.data.OutputFormat
import com.nooknest.app.data.VideoSaveLocation
import java.io.File

data class SavedMedia(
  val uri: Uri,
  val displayName: String,
  val location: VideoSaveLocation,
)

/**
 * Publishes converted files to either Downloads/Nooknest (Files)
 * or Movies/Nooknest (Camera Roll / Gallery).
 */
object MediaSaver {
  const val FOLDER = "Nooknest"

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
    val (collection, relPath) = collectionAndPath(effectiveLocation)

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
    val (collection, relPath) = collectionAndPath(targetLocation)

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

  private fun collectionAndPath(location: VideoSaveLocation): Pair<Uri, String> = when (location) {
    VideoSaveLocation.Downloads ->
      MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) to
        "${Environment.DIRECTORY_DOWNLOADS}/$FOLDER"
    VideoSaveLocation.CameraRoll ->
      MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY) to
        "${Environment.DIRECTORY_MOVIES}/$FOLDER"
  }

  private fun sanitize(s: String) = s.replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), " ")
    .replace(Regex("\\s+"), " ").trim().take(120)
}
