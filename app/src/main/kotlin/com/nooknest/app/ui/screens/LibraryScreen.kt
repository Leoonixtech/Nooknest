package com.nooknest.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Theaters
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.nooknest.app.data.LibraryItem
import com.nooknest.app.data.OutputFormat
import com.nooknest.app.data.VideoSaveLocation
import com.nooknest.app.ui.components.ExpressiveFilterPill
import com.nooknest.app.ui.components.formatFileSize
import com.nooknest.app.ui.components.groupedCardShape
import com.nooknest.app.ui.components.openMediaUri
import com.nooknest.app.ui.components.shareMediaUri
import com.nooknest.app.ui.i18n.LocalStrings

private enum class LibraryFilter { All, Mp3, Mp4, Mov }

@Composable
fun LibraryScreen(
  items: List<LibraryItem>,
  onDelete: (LibraryItem) -> Unit,
) {
  val cs = MaterialTheme.colorScheme
  val strings = LocalStrings.current
  val context = LocalContext.current
  var filter by remember { mutableStateOf(LibraryFilter.All) }
  var pendingDelete by remember { mutableStateOf<LibraryItem?>(null) }

  val visible = remember(items, filter) {
    when (filter) {
      LibraryFilter.All -> items
      LibraryFilter.Mp3 -> items.filter { it.format == OutputFormat.Mp3 }
      LibraryFilter.Mp4 -> items.filter { it.format == OutputFormat.Mp4 }
      LibraryFilter.Mov -> items.filter { it.format == OutputFormat.Mov }
    }
  }

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding(),
    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 148.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    item(key = "header") {
      Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Text(
          text = strings.libraryTitle,
          style = MaterialTheme.typography.displaySmall,
          color = cs.onBackground,
        )
        if (items.isNotEmpty()) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            ExpressiveFilterPill(
              label = strings.filterAll,
              selected = filter == LibraryFilter.All,
              onClick = { filter = LibraryFilter.All },
            )
            ExpressiveFilterPill(
              label = "MP3",
              selected = filter == LibraryFilter.Mp3,
              onClick = { filter = LibraryFilter.Mp3 },
            )
            ExpressiveFilterPill(
              label = "MP4",
              selected = filter == LibraryFilter.Mp4,
              onClick = { filter = LibraryFilter.Mp4 },
            )
            ExpressiveFilterPill(
              label = "MOV",
              selected = filter == LibraryFilter.Mov,
              onClick = { filter = LibraryFilter.Mov },
            )
          }
        }
      }
    }

    if (visible.isEmpty()) {
      item(key = "empty") {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .padding(top = 120.dp),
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
                imageVector = Icons.Rounded.FolderOpen,
                contentDescription = null,
                tint = cs.onPrimaryContainer,
                modifier = Modifier.size(30.dp),
              )
            }
            Text(
              text = strings.noFilesYet,
              style = MaterialTheme.typography.titleMedium,
              color = cs.onSurfaceVariant.copy(alpha = 0.78f),
            )
          }
        }
      }
    } else {
      item(key = "list_group") {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          visible.forEachIndexed { idx, item ->
            key(item.uri.toString()) {
              val shape = groupedCardShape(idx, visible.size)
              Surface(
                shape = shape,
                color = cs.surfaceContainerLow,
                modifier = Modifier
                  .fillMaxWidth()
                  .clip(shape)
                  .clickable { openMediaUri(context, item.uri, item.format.mime, strings.noPlayerFound) },
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                  Box(
                    modifier = Modifier
                      .size(56.dp)
                      .clip(RoundedCornerShape(16.dp))
                      .background(cs.primaryContainer),
                    contentAlignment = Alignment.Center,
                  ) {
                    if (!item.thumbnailUrl.isNullOrBlank()) {
                      AsyncImage(
                        model = item.thumbnailUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize(),
                      )
                    } else {
                      Icon(
                        imageVector = when (item.format) {
                          OutputFormat.Mp3 -> Icons.Rounded.MusicNote
                          OutputFormat.Mp4 -> Icons.Rounded.Movie
                          OutputFormat.Mov -> Icons.Rounded.Theaters
                        },
                        contentDescription = null,
                        tint = cs.onPrimaryContainer,
                        modifier = Modifier.size(24.dp),
                      )
                    }
                  }

                  Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                  ) {
                    Text(
                      text = item.title,
                      style = MaterialTheme.typography.titleSmall,
                      color = cs.onSurface,
                      maxLines = 2,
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
                          text = item.format.ext.uppercase(),
                          style = MaterialTheme.typography.labelSmall,
                          color = cs.onPrimaryContainer,
                        )
                      }
                      if (item.location == VideoSaveLocation.CameraRoll) {
                        Icon(
                          imageVector = Icons.Rounded.PhotoLibrary,
                          contentDescription = strings.locationCameraRollTag,
                          tint = cs.onSurfaceVariant,
                          modifier = Modifier.size(13.dp),
                        )
                      }
                      val sizeLabel = formatFileSize(item.sizeBytes)
                      if (sizeLabel.isNotBlank()) {
                        Text(
                          text = sizeLabel,
                          style = MaterialTheme.typography.labelSmall,
                          color = cs.onSurfaceVariant,
                        )
                      }
                    }
                  }

                  IconButton(onClick = { shareMediaUri(context, item.uri, item.format.mime) }) {
                    Icon(
                      imageVector = Icons.Rounded.Share,
                      contentDescription = strings.shareDesc,
                      tint = cs.onSurfaceVariant,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                  IconButton(onClick = { pendingDelete = item }) {
                    Icon(
                      imageVector = Icons.Outlined.DeleteOutline,
                      contentDescription = strings.deleteAction,
                      tint = cs.onSurfaceVariant,
                      modifier = Modifier.size(20.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  pendingDelete?.let { target ->
    AlertDialog(
      onDismissRequest = { pendingDelete = null },
      title = { Text(strings.deleteFileTitle) },
      text = {
        Text(
          text = target.displayName,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            onDelete(target)
            pendingDelete = null
          },
        ) {
          Text(strings.deleteAction, color = cs.error)
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDelete = null }) {
          Text(strings.cancelAction)
        }
      },
    )
  }
}
