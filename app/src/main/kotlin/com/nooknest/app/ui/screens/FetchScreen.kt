package com.nooknest.app.ui.screens

import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Theaters
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ContainedLoadingIndicator
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.nooknest.app.data.OutputFormat
import com.nooknest.app.data.VideoSaveLocation
import com.nooknest.app.download.DownloadPhase
import com.nooknest.app.download.DownloadTask
import com.nooknest.app.engine.FetchedVideo
import com.nooknest.app.ui.FetchUiState
import com.nooknest.app.ui.components.ExpressiveQualityChip
import com.nooknest.app.ui.components.ExpressiveSegmentRow
import com.nooknest.app.ui.components.formatDuration
import com.nooknest.app.ui.components.formatFileSize
import com.nooknest.app.ui.components.groupedCardShape
import com.nooknest.app.ui.components.openMediaUri
import com.nooknest.app.ui.components.shareMediaUri
import com.nooknest.app.ui.i18n.LocalStrings

private val mp3Bitrates = listOf(128, 192, 320)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FetchScreen(
  state: FetchUiState,
  tasks: List<DownloadTask>,
  onUrlChange: (String) -> Unit,
  onClearUrl: () -> Unit,
  onFetch: (String?) -> Unit,
  onSelectFormat: (OutputFormat) -> Unit,
  onSelectMp3Bitrate: (Int) -> Unit,
  onSelectVideoHeight: (Int) -> Unit,
  onSelectVideoSaveLocation: (VideoSaveLocation) -> Unit,
  onStartDownload: () -> Unit,
  onCancelTask: (String) -> Unit,
  onDismissTask: (String) -> Unit,
  onClearActivity: () -> Unit,
  onCopyTaskToOtherLocation: (String) -> Unit,
) {
  val cs = MaterialTheme.colorScheme
  val strings = LocalStrings.current
  val context = LocalContext.current
  val focusManager = LocalFocusManager.current
  val activeCount = tasks.count { it.isActive }
  val hasClearableTasks = tasks.any { !it.isActive }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding(),
    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 148.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // Clean, bold expressive header — no icon, no app name clutter
    item(key = "header") {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = strings.downloadTitle,
          style = MaterialTheme.typography.displaySmall,
          color = cs.onBackground,
        )
        if (activeCount > 0) {
          Box(
            modifier = Modifier
              .clip(CircleShape)
              .background(cs.primaryContainer)
              .padding(horizontal = 12.dp, vertical = 6.dp),
          ) {
            Text(
              text = strings.activeCount(activeCount),
              style = MaterialTheme.typography.labelMedium,
              color = cs.onPrimaryContainer,
            )
          }
        }
      }
    }

    // Hero Link Input Pill
    item(key = "input") {
      Surface(
        shape = CircleShape,
        color = cs.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(start = 18.dp, end = 8.dp, top = 7.dp, bottom = 7.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Link,
            contentDescription = null,
            tint = cs.primary,
            modifier = Modifier.size(20.dp),
          )

          Box(modifier = Modifier.weight(1f)) {
            if (state.urlInput.isEmpty()) {
              Text(
                text = strings.youtubeLinkHint,
                style = MaterialTheme.typography.bodyLarge,
                color = cs.onSurfaceVariant.copy(alpha = 0.65f),
                maxLines = 1,
              )
            }
            BasicTextField(
              value = state.urlInput,
              onValueChange = onUrlChange,
              singleLine = true,
              textStyle = MaterialTheme.typography.bodyLarge.copy(color = cs.onSurface),
              cursorBrush = SolidColor(cs.primary),
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
              keyboardActions = KeyboardActions(
                onGo = {
                  focusManager.clearFocus()
                  onFetch(null)
                },
              ),
              modifier = Modifier.fillMaxWidth(),
            )
          }

          if (state.urlInput.isEmpty()) {
            IconButton(
              onClick = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                val clip = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString()?.trim()
                if (!clip.isNullOrBlank()) {
                  onUrlChange(clip)
                  focusManager.clearFocus()
                  onFetch(clip)
                }
              },
            ) {
              Icon(
                imageVector = Icons.Rounded.ContentPaste,
                contentDescription = strings.pasteDesc,
                tint = cs.onSurfaceVariant,
              )
            }
          } else {
            IconButton(onClick = onClearUrl) {
              Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = strings.clearDesc,
                tint = cs.onSurfaceVariant,
              )
            }
          }

          Button(
            onClick = {
              focusManager.clearFocus()
              onFetch(null)
            },
            enabled = state.urlInput.isNotBlank() && !state.isFetching,
            shape = CircleShape,
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = cs.primary,
              contentColor = cs.onPrimary,
            ),
          ) {
            if (state.isFetching) {
              LoadingIndicator(
                modifier = Modifier.size(20.dp),
                color = cs.onPrimary,
              )
            } else {
              Text(strings.fetchButton, style = MaterialTheme.typography.labelLarge)
            }
          }
        }
      }
    }

    // M3 Expressive Contained Morphing Loader while fetching
    if (state.isFetching) {
      item(key = "fetching") {
        Surface(
          shape = RoundedCornerShape(30.dp),
          color = cs.surfaceContainerLow,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            ContainedLoadingIndicator(
              modifier = Modifier.size(52.dp),
              containerColor = cs.primaryContainer,
              indicatorColor = cs.onPrimaryContainer,
            )
            Text(
              text = strings.fetchingVideo,
              style = MaterialTheme.typography.titleSmall,
              color = cs.onSurfaceVariant,
            )
          }
        }
      }
    }

    // Concise Error Banner
    if (state.error != null) {
      item(key = "error") {
        Surface(
          shape = RoundedCornerShape(22.dp),
          color = cs.errorContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.ErrorOutline,
              contentDescription = null,
              tint = cs.onErrorContainer,
              modifier = Modifier.size(20.dp),
            )
            Text(
              text = state.error,
              style = MaterialTheme.typography.bodyMedium,
              color = cs.onErrorContainer,
              modifier = Modifier.weight(1f),
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }

    // Fetched Video Preview Card
    item(key = "preview") {
      AnimatedVisibility(
        visible = state.video != null,
        enter = fadeIn(MaterialTheme.motionScheme.defaultEffectsSpec()) +
          expandVertically(MaterialTheme.motionScheme.defaultSpatialSpec()),
        exit = fadeOut(MaterialTheme.motionScheme.fastEffectsSpec()) +
          shrinkVertically(MaterialTheme.motionScheme.fastSpatialSpec()),
      ) {
        val video = state.video
        if (video != null) {
          VideoPreviewCard(
            video = video,
            state = state,
            onSelectFormat = onSelectFormat,
            onSelectMp3Bitrate = onSelectMp3Bitrate,
            onSelectVideoHeight = onSelectVideoHeight,
            onSelectVideoSaveLocation = onSelectVideoSaveLocation,
            onDownload = onStartDownload,
          )
        }
      }
    }

    // Activity Queue with Clear Button
    if (tasks.isNotEmpty()) {
      item(key = "activity_title") {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(start = 6.dp, top = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Text(
            text = strings.activityTitle,
            style = MaterialTheme.typography.titleSmall,
            color = cs.onSurfaceVariant,
          )
          if (hasClearableTasks) {
            Box(
              modifier = Modifier
                .clip(CircleShape)
                .background(cs.surfaceContainerHigh)
                .clickable(onClick = onClearActivity)
                .padding(horizontal = 13.dp, vertical = 6.dp),
            ) {
              Text(
                text = strings.clearActivity,
                style = MaterialTheme.typography.labelMedium,
                color = cs.primary,
              )
            }
          }
        }
      }
      item(key = "activity_group") {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          tasks.forEachIndexed { idx, task ->
            key(task.id) {
              TaskCard(
                task = task,
                shape = groupedCardShape(idx, tasks.size),
                onCancel = { onCancelTask(task.id) },
                onDismiss = { onDismissTask(task.id) },
                onOpen = {
                  task.savedUri?.let { openMediaUri(context, it, task.format.mime, strings.noPlayerFound) }
                },
                onShare = { task.savedUri?.let { shareMediaUri(context, it, task.format.mime) } },
                onCopyToOtherLocation = { onCopyTaskToOtherLocation(task.id) },
              )
            }
          }
        }
      }
    } else if (state.video == null && !state.isFetching && state.error == null) {
      item(key = "idle") {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 96.dp),
          contentAlignment = Alignment.Center,
        ) {
          Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            Box(
              modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(cs.primaryContainer.copy(alpha = 0.65f)),
              contentAlignment = Alignment.Center,
            ) {
              Icon(
                imageVector = Icons.Rounded.Download,
                contentDescription = null,
                tint = cs.onPrimaryContainer,
                modifier = Modifier.size(32.dp),
              )
            }
            Text(
              text = strings.idlePrompt,
              style = MaterialTheme.typography.titleMedium,
              color = cs.onSurfaceVariant.copy(alpha = 0.78f),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun VideoPreviewCard(
  video: FetchedVideo,
  state: FetchUiState,
  onSelectFormat: (OutputFormat) -> Unit,
  onSelectMp3Bitrate: (Int) -> Unit,
  onSelectVideoHeight: (Int) -> Unit,
  onSelectVideoSaveLocation: (VideoSaveLocation) -> Unit,
  onDownload: () -> Unit,
) {
  val cs = MaterialTheme.colorScheme
  val strings = LocalStrings.current
  val durationText = formatDuration(video.durationSec)
  val ctaLabel = when (state.selectedFormat) {
    OutputFormat.Mp3 -> strings.downloadMp3Cta(state.selectedMp3Bitrate)
    OutputFormat.Mp4 -> strings.downloadMp4Cta(state.selectedVideoChoice?.label)
    OutputFormat.Mov -> strings.downloadMovCta(state.selectedVideoChoice?.label)
  }

  Surface(
    shape = RoundedCornerShape(32.dp),
    color = cs.surfaceContainerLow,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier.padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(15.dp),
    ) {
      // 16:9 Thumbnail with high-contrast duration + optional 4K badge
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .aspectRatio(16f / 9f)
          .clip(RoundedCornerShape(22.dp))
          .background(cs.surfaceContainerHighest),
      ) {
        if (!video.thumbnailUrl.isNullOrBlank()) {
          AsyncImage(
            model = video.thumbnailUrl,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
        }
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(
              Brush.verticalGradient(
                0.55f to Color.Transparent,
                1f to Color.Black.copy(alpha = 0.50f),
              ),
            ),
        )
        if (video.has4K) {
          Box(
            modifier = Modifier
              .align(Alignment.TopEnd)
              .padding(10.dp)
              .clip(CircleShape)
              .background(cs.primary)
              .padding(horizontal = 10.dp, vertical = 4.dp),
          ) {
            Text(
              text = "4K",
              style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
              color = cs.onPrimary,
            )
          }
        }
        if (durationText.isNotBlank()) {
          Box(
            modifier = Modifier
              .align(Alignment.BottomEnd)
              .padding(10.dp)
              .clip(CircleShape)
              .background(Color.Black.copy(alpha = 0.76f))
              .padding(horizontal = 10.dp, vertical = 4.dp),
          ) {
            Text(
              text = durationText,
              style = MaterialTheme.typography.labelSmall,
              color = Color.White,
            )
          }
        }
      }

      // Title + Channel
      Column(
        modifier = Modifier.padding(horizontal = 2.dp),
        verticalArrangement = Arrangement.spacedBy(3.dp),
      ) {
        Text(
          text = video.title,
          style = MaterialTheme.typography.titleLarge,
          color = cs.onSurface,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
        if (video.channel.isNotBlank()) {
          Text(
            text = video.channel,
            style = MaterialTheme.typography.bodyMedium,
            color = cs.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      // Format Switcher (MP3 / MP4 / MOV)
      ExpressiveSegmentRow(
        options = OutputFormat.entries,
        selected = state.selectedFormat,
        onSelect = onSelectFormat,
        height = 48.dp,
        label = { it.ext.uppercase() },
        icon = {
          when (it) {
            OutputFormat.Mp3 -> Icons.Rounded.MusicNote
            OutputFormat.Mp4 -> Icons.Rounded.Movie
            OutputFormat.Mov -> Icons.Rounded.Theaters
          }
        },
        enabled = {
          if (it == OutputFormat.Mp3) video.bestAudioForMp3 != null else video.mp4Choices.isNotEmpty()
        },
      )

      // Quality Selector
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        key(state.selectedFormat.isVideo) {
          if (state.selectedFormat == OutputFormat.Mp3) {
            for (kbps in mp3Bitrates) {
              key("mp3_$kbps") {
                val estBytes = if (video.durationSec > 0) (video.durationSec * kbps * 125L) else 0L
                ExpressiveQualityChip(
                  label = "${kbps}k",
                  sublabel = formatFileSize(estBytes).takeIf { it.isNotBlank() },
                  selected = state.selectedMp3Bitrate == kbps,
                  onClick = { onSelectMp3Bitrate(kbps) },
                )
              }
            }
          } else {
            for (choice in video.mp4Choices) {
              key("video_${choice.height}") {
                ExpressiveQualityChip(
                  label = choice.label,
                  sublabel = formatFileSize(choice.estimatedBytes).takeIf { it.isNotBlank() },
                  selected = state.selectedVideoChoice?.height == choice.height,
                  highlightBadge = choice.is4K,
                  onClick = { onSelectVideoHeight(choice.height) },
                )
              }
            }
          }
        }
      }

      // Save destination toggle for video formats (Downloads vs Camera Roll)
      if (state.selectedFormat.isVideo) {
        ExpressiveSegmentRow(
          options = VideoSaveLocation.entries,
          selected = state.selectedVideoSaveLocation,
          onSelect = onSelectVideoSaveLocation,
          height = 42.dp,
          label = { strings.saveLocationLabel(it) },
          icon = {
            if (it == VideoSaveLocation.Downloads) Icons.Rounded.Folder else Icons.Rounded.PhotoLibrary
          },
        )
      }

      // Primary CTA
      Button(
        onClick = onDownload,
        shape = CircleShape,
        modifier = Modifier
          .fillMaxWidth()
          .height(56.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = cs.primary,
          contentColor = cs.onPrimary,
        ),
      ) {
        Icon(
          imageVector = Icons.Rounded.Download,
          contentDescription = null,
          modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(8.dp))
        Text(
          text = ctaLabel,
          style = MaterialTheme.typography.titleSmall,
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun TaskCard(
  task: DownloadTask,
  shape: Shape,
  onCancel: () -> Unit,
  onDismiss: () -> Unit,
  onOpen: () -> Unit,
  onShare: () -> Unit,
  onCopyToOtherLocation: () -> Unit,
) {
  val cs = MaterialTheme.colorScheme
  val strings = LocalStrings.current
  val pct = (task.progress * 100).toInt().coerceIn(0, 100)
  val stageText = when (task.phase) {
    DownloadPhase.Fetching -> strings.stageFetching
    DownloadPhase.Converting -> strings.stageConverting
    DownloadPhase.Saving -> strings.stageSaving
    DownloadPhase.Done -> strings.stageSaved
    DownloadPhase.Failed -> task.errorMessage ?: strings.stageFailed
    DownloadPhase.Cancelled -> strings.stageCancelled
  }

  Surface(
    shape = shape,
    color = cs.surfaceContainerLow,
    modifier = Modifier
      .fillMaxWidth()
      .clip(shape)
      .clickable(enabled = task.phase == DownloadPhase.Done) { onOpen() },
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Box(
          modifier = Modifier
            .size(52.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(cs.surfaceContainerHighest),
          contentAlignment = Alignment.Center,
        ) {
          if (!task.thumbnailUrl.isNullOrBlank()) {
            AsyncImage(
              model = task.thumbnailUrl,
              contentDescription = null,
              contentScale = ContentScale.Crop,
              modifier = Modifier.fillMaxSize(),
            )
          } else {
            Icon(
              imageVector = when (task.format) {
                OutputFormat.Mp3 -> Icons.Rounded.MusicNote
                OutputFormat.Mp4 -> Icons.Rounded.Movie
                OutputFormat.Mov -> Icons.Rounded.Theaters
              },
              contentDescription = null,
              tint = cs.primary,
            )
          }
        }

        Column(
          modifier = Modifier.weight(1f),
          verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
          Text(
            text = task.title,
            style = MaterialTheme.typography.titleSmall,
            color = cs.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            Box(
              modifier = Modifier
                .clip(CircleShape)
                .background(cs.primaryContainer)
                .padding(horizontal = 8.dp, vertical = 2.dp),
            ) {
              Text(
                text = "${task.format.ext.uppercase()} · ${task.qualityLabel}",
                style = MaterialTheme.typography.labelSmall,
                color = cs.onPrimaryContainer,
              )
            }
            if (task.phase == DownloadPhase.Done) {
              Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = null,
                tint = cs.primary,
                modifier = Modifier.size(14.dp),
              )
            }
            Text(
              text = stageText,
              style = MaterialTheme.typography.labelSmall,
              color = when (task.phase) {
                DownloadPhase.Failed -> cs.error
                DownloadPhase.Done -> cs.primary
                else -> cs.onSurfaceVariant
              },
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        when (task.phase) {
          DownloadPhase.Fetching, DownloadPhase.Converting, DownloadPhase.Saving -> {
            Row(verticalAlignment = Alignment.CenterVertically) {
              if (task.phase != DownloadPhase.Saving) {
                Text(
                  text = "$pct%",
                  style = MaterialTheme.typography.labelLarge,
                  color = cs.primary,
                )
              }
              IconButton(onClick = onCancel) {
                Icon(Icons.Rounded.Close, contentDescription = strings.cancelDesc, tint = cs.onSurfaceVariant)
              }
            }
          }
          DownloadPhase.Done -> {
            Row {
              IconButton(onClick = onOpen) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = strings.openDesc, tint = cs.primary)
              }
              IconButton(onClick = onShare) {
                Icon(Icons.Rounded.Share, contentDescription = strings.shareDesc, tint = cs.onSurfaceVariant)
              }
            }
          }
          DownloadPhase.Failed, DownloadPhase.Cancelled -> {
            IconButton(onClick = onDismiss) {
              Icon(Icons.Rounded.Close, contentDescription = strings.dismissDesc, tint = cs.onSurfaceVariant)
            }
          }
        }
      }

      if (task.isActive) {
        if (task.phase == DownloadPhase.Saving) {
          LinearWavyProgressIndicator(
            modifier = Modifier.fillMaxWidth(),
            color = cs.primary,
            trackColor = cs.surfaceContainerHighest,
          )
        } else {
          LinearWavyProgressIndicator(
            progress = { task.progress.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth(),
            color = cs.primary,
            trackColor = cs.surfaceContainerHighest,
          )
        }
      } else if (task.phase == DownloadPhase.Done && task.format.isVideo) {
        // Post-conversion 1-tap save to Camera Roll or Downloads
        val targetIsCameraRoll = task.savedLocation == VideoSaveLocation.Downloads
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          // Current saved location pill
          Row(
            modifier = Modifier
              .clip(CircleShape)
              .background(cs.surfaceContainerHigh)
              .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Icon(
              imageVector = if (task.savedLocation == VideoSaveLocation.CameraRoll) {
                Icons.Rounded.PhotoLibrary
              } else {
                Icons.Rounded.Folder
              },
              contentDescription = null,
              tint = cs.onSurfaceVariant,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = strings.saveLocationLabel(task.savedLocation),
              style = MaterialTheme.typography.labelSmall,
              color = cs.onSurfaceVariant,
            )
          }

          // Quick action to also save to the other destination (Camera Roll <-> Downloads)
          Row(
            modifier = Modifier
              .clip(CircleShape)
              .background(
                if (task.copiedToOtherLocation) cs.primaryContainer else cs.surfaceContainerHighest,
              )
              .clickable(enabled = !task.copiedToOtherLocation && !task.isCopying) {
                onCopyToOtherLocation()
              }
              .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Icon(
              imageVector = when {
                task.copiedToOtherLocation -> Icons.Rounded.Check
                targetIsCameraRoll -> Icons.Rounded.PhotoLibrary
                else -> Icons.Rounded.Folder
              },
              contentDescription = null,
              tint = if (task.copiedToOtherLocation) cs.onPrimaryContainer else cs.primary,
              modifier = Modifier.size(14.dp),
            )
            Text(
              text = when {
                task.copiedToOtherLocation && targetIsCameraRoll -> strings.savedToCameraRollBadge
                task.copiedToOtherLocation -> strings.savedToDownloadsBadge
                targetIsCameraRoll -> strings.saveToCameraRollAction
                else -> strings.saveToDownloadsAction
              },
              style = MaterialTheme.typography.labelSmall,
              color = if (task.copiedToOtherLocation) cs.onPrimaryContainer else cs.primary,
            )
          }
        }
      }
    }
  }
}
