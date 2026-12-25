package com.nooknest.app.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.MediaStore
import com.nooknest.app.engine.MediaSaver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

data class LibraryItem(
  val uri: Uri,
  val displayName: String,
  val title: String,
  val format: OutputFormat,
  val sizeBytes: Long,
  val dateAddedSec: Long,
  val thumbnailUrl: String?,
  val location: VideoSaveLocation = VideoSaveLocation.Downloads,
)

class LibraryRepository(private val context: Context) {
  private val thumbPrefs = context.getSharedPreferences("library_thumbs", Context.MODE_PRIVATE)
  private val _items = MutableStateFlow<List<LibraryItem>>(emptyList())
  val items: StateFlow<List<LibraryItem>> = _items.asStateFlow()

  fun rememberThumbnail(displayName: String, thumbnailUrl: String?) {
    if (!thumbnailUrl.isNullOrBlank()) {
      thumbPrefs.edit().putString(displayName, thumbnailUrl).apply()
    }
  }

  suspend fun refresh() = withContext(Dispatchers.IO) {
    val result = mutableListOf<LibraryItem>()
    queryCollection(
      collection = MediaStore.Downloads.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
      relPathPrefix = "${Environment.DIRECTORY_DOWNLOADS}/${MediaSaver.FOLDER}%",
      location = VideoSaveLocation.Downloads,
      out = result,
    )
    queryCollection(
      collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
      relPathPrefix = "${Environment.DIRECTORY_MOVIES}/${MediaSaver.FOLDER}%",
      location = VideoSaveLocation.CameraRoll,
      out = result,
    )
    _items.value = result.sortedByDescending { it.dateAddedSec }
  }

  private fun queryCollection(
    collection: Uri,
    relPathPrefix: String,
    location: VideoSaveLocation,
    out: MutableList<LibraryItem>,
  ) {
    val projection = arrayOf(
      MediaStore.MediaColumns._ID,
      MediaStore.MediaColumns.DISPLAY_NAME,
      MediaStore.MediaColumns.SIZE,
      MediaStore.MediaColumns.DATE_ADDED,
      MediaStore.MediaColumns.RELATIVE_PATH,
    )
    val selection = "${MediaStore.MediaColumns.RELATIVE_PATH} LIKE ? AND ${MediaStore.MediaColumns.IS_PENDING} = 0"
    val sortOrder = "${MediaStore.MediaColumns.DATE_ADDED} DESC"

    runCatching {
      context.contentResolver.query(collection, projection, selection, arrayOf(relPathPrefix), sortOrder)?.use { c ->
        val idCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
        val nameCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
        val sizeCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
        val dateCol = c.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
        while (c.moveToNext()) {
          val id = c.getLong(idCol)
          val name = c.getString(nameCol) ?: continue
          val format = when {
            name.endsWith(".mp3", ignoreCase = true) -> OutputFormat.Mp3
            name.endsWith(".mp4", ignoreCase = true) -> OutputFormat.Mp4
            name.endsWith(".mov", ignoreCase = true) -> OutputFormat.Mov
            else -> continue
          }
          val uri = ContentUris.withAppendedId(collection, id)
          out += LibraryItem(
            uri = uri,
            displayName = name,
            title = name.substringBeforeLast('.'),
            format = format,
            sizeBytes = c.getLong(sizeCol).coerceAtLeast(0L),
            dateAddedSec = c.getLong(dateCol),
            thumbnailUrl = thumbPrefs.getString(name, null),
            location = location,
          )
        }
      }
    }
  }

  suspend fun delete(item: LibraryItem): Boolean = withContext(Dispatchers.IO) {
    val deleted = runCatching { context.contentResolver.delete(item.uri, null, null) > 0 }.getOrDefault(false)
    if (deleted) {
      thumbPrefs.edit().remove(item.displayName).apply()
      refresh()
    }
    deleted
  }
}
