package com.nooknest.app.download

import android.net.Uri
import com.nooknest.app.data.OutputFormat
import com.nooknest.app.data.VideoSaveLocation

enum class DownloadPhase {
  Fetching,
  Converting,
  Saving,
  Done,
  Failed,
  Cancelled,
}

data class DownloadTask(
  val id: String,
  val title: String,
  val channel: String,
  val thumbnailUrl: String?,
  val format: OutputFormat,
  val qualityLabel: String,
  val phase: DownloadPhase,
  val progress: Float = 0f,
  val savedUri: Uri? = null,
  val savedLocation: VideoSaveLocation = VideoSaveLocation.Downloads,
  val copiedToOtherLocation: Boolean = false,
  val isCopying: Boolean = false,
  val errorMessage: String? = null,
  val createdAtMs: Long = System.currentTimeMillis(),
) {
  val isActive: Boolean
    get() = phase == DownloadPhase.Fetching || phase == DownloadPhase.Converting || phase == DownloadPhase.Saving
}
