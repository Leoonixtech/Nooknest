package com.nooknest.app.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.nooknest.app.ui.AppTab
import com.nooknest.app.ui.i18n.LocalStrings
import java.util.Locale

fun groupedCardShape(index: Int, count: Int, outer: Dp = 26.dp, inner: Dp = 6.dp): Shape = when {
  count <= 1 -> RoundedCornerShape(outer)
  index == 0 -> RoundedCornerShape(topStart = outer, topEnd = outer, bottomStart = inner, bottomEnd = inner)
  index == count - 1 -> RoundedCornerShape(topStart = inner, topEnd = inner, bottomStart = outer, bottomEnd = outer)
  else -> RoundedCornerShape(inner)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun <T> ExpressiveSegmentRow(
  options: List<T>,
  selected: T,
  onSelect: (T) -> Unit,
  label: (T) -> String,
  modifier: Modifier = Modifier,
  height: Dp = 46.dp,
  icon: ((T) -> ImageVector)? = null,
  enabled: (T) -> Boolean = { true },
) {
  val cs = MaterialTheme.colorScheme

  Row(
    modifier = modifier
      .fillMaxWidth()
      .clip(CircleShape)
      .background(cs.surfaceContainerHighest)
      .padding(4.dp),
    horizontalArrangement = Arrangement.spacedBy(4.dp),
  ) {
    for (opt in options) {
      key(opt) {
        val isSelected = opt == selected
        val isEnabled = enabled(opt)
        val bg by animateColorAsState(
          targetValue = if (isSelected) cs.primary else Color.Transparent,
          animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
          label = "seg_bg",
        )
        val fg by animateColorAsState(
          targetValue = when {
            !isEnabled -> cs.onSurface.copy(alpha = 0.34f)
            isSelected -> cs.onPrimary
            else -> cs.onSurfaceVariant
          },
          animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
          label = "seg_fg",
        )
        val corner by animateDpAsState(
          targetValue = if (isSelected) 24.dp else 14.dp,
          animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
          label = "seg_corner",
        )

        Row(
          modifier = Modifier
            .weight(1f)
            .height(height)
            .clip(RoundedCornerShape(corner))
            .background(bg)
            .clickable(enabled = isEnabled) { onSelect(opt) },
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.Center,
        ) {
          if (icon != null) {
            Icon(
              imageVector = icon(opt),
              contentDescription = null,
              tint = fg,
              modifier = Modifier.size(18.dp),
            )
            Spacer(Modifier.width(6.dp))
          }
          Text(
            text = label(opt),
            style = MaterialTheme.typography.labelLarge,
            color = fg,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveQualityChip(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  sublabel: String? = null,
  highlightBadge: Boolean = false,
) {
  val cs = MaterialTheme.colorScheme
  val bg by animateColorAsState(
    targetValue = if (selected) cs.primaryContainer else cs.surfaceContainerHigh,
    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
    label = "q_bg",
  )
  val fg by animateColorAsState(
    targetValue = if (selected) cs.onPrimaryContainer else cs.onSurface,
    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
    label = "q_fg",
  )
  val corner by animateDpAsState(
    targetValue = if (selected) 16.dp else 26.dp,
    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
    label = "q_corner",
  )

  Row(
    modifier = modifier
      .clip(RoundedCornerShape(corner))
      .background(bg)
      .clickable(onClick = onClick)
      .padding(horizontal = 15.dp, vertical = 10.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    if (selected) {
      Icon(
        imageVector = Icons.Rounded.Check,
        contentDescription = null,
        tint = fg,
        modifier = Modifier.size(16.dp),
      )
    }
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
      Text(
        text = label,
        style = MaterialTheme.typography.labelLarge.copy(
          fontWeight = if (selected || highlightBadge) FontWeight.Bold else FontWeight.SemiBold,
        ),
        color = fg,
        maxLines = 1,
      )
      if (!sublabel.isNullOrBlank()) {
        Text(
          text = sublabel,
          style = MaterialTheme.typography.labelSmall,
          color = fg.copy(alpha = if (selected) 0.80f else 0.62f),
          maxLines = 1,
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun ExpressiveFilterPill(
  label: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val cs = MaterialTheme.colorScheme
  val bg by animateColorAsState(
    targetValue = if (selected) cs.primaryContainer else cs.surfaceContainerHigh,
    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
    label = "f_bg",
  )
  val fg by animateColorAsState(
    targetValue = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant,
    animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
    label = "f_fg",
  )
  val corner by animateDpAsState(
    targetValue = if (selected) 14.dp else 22.dp,
    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
    label = "f_corner",
  )

  Box(
    modifier = modifier
      .clip(RoundedCornerShape(corner))
      .background(bg)
      .clickable(onClick = onClick)
      .padding(horizontal = 14.dp, vertical = 8.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.labelMedium,
      color = fg,
      maxLines = 1,
    )
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun FloatingDock(
  selectedTab: AppTab,
  onSelectTab: (AppTab) -> Unit,
  activeCount: Int,
  modifier: Modifier = Modifier,
) {
  val cs = MaterialTheme.colorScheme
  val strings = LocalStrings.current
  val items = listOf(
    Triple(AppTab.Download, strings.tabDownload, Pair(Icons.Rounded.Download, Icons.Rounded.Download)),
    Triple(AppTab.Library, strings.tabLibrary, Pair(Icons.Rounded.Folder, Icons.Outlined.Folder)),
    Triple(AppTab.Settings, strings.tabSettings, Pair(Icons.Rounded.Settings, Icons.Outlined.Settings)),
  )

  Box(
    modifier = modifier
      .fillMaxWidth()
      .navigationBarsPadding()
      .padding(horizontal = 24.dp, vertical = 14.dp),
    contentAlignment = Alignment.Center,
  ) {
    Surface(
      shape = CircleShape,
      color = cs.surfaceContainerHighest,
      shadowElevation = 8.dp,
      tonalElevation = 4.dp,
    ) {
      Row(
        modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        for ((tab, title, icons) in items) {
          key(tab) {
            val selected = tab == selectedTab
            val pillBg by animateColorAsState(
              targetValue = if (selected) cs.primaryContainer else Color.Transparent,
              animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
              label = "dock_bg",
            )
            val fg by animateColorAsState(
              targetValue = if (selected) cs.onPrimaryContainer else cs.onSurfaceVariant,
              animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
              label = "dock_fg",
            )
            val hPad by animateDpAsState(
              targetValue = if (selected) 20.dp else 16.dp,
              animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
              label = "dock_pad",
            )

            Row(
              modifier = Modifier
                .clip(CircleShape)
                .background(pillBg)
                .clickable(
                  interactionSource = remember { MutableInteractionSource() },
                  indication = null,
                ) { onSelectTab(tab) }
                .padding(horizontal = hPad, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.Center,
            ) {
              Box {
                Icon(
                  imageVector = if (selected) icons.first else icons.second,
                  contentDescription = title,
                  tint = fg,
                  modifier = Modifier.size(22.dp),
                )
                if (tab == AppTab.Download && activeCount > 0) {
                  Box(
                    modifier = Modifier
                      .align(Alignment.TopEnd)
                      .size(8.dp)
                      .clip(CircleShape)
                      .background(cs.primary),
                  )
                }
              }
              if (selected) {
                Spacer(Modifier.width(8.dp))
                Text(
                  text = title,
                  style = MaterialTheme.typography.labelLarge,
                  color = fg,
                  maxLines = 1,
                )
              }
            }
          }
        }
      }
    }
  }
}

fun formatDuration(seconds: Long): String {
  if (seconds <= 0L) return ""
  val h = seconds / 3600
  val m = (seconds % 3600) / 60
  val s = seconds % 60
  return if (h > 0) {
    String.format(Locale.US, "%d:%02d:%02d", h, m, s)
  } else {
    String.format(Locale.US, "%d:%02d", m, s)
  }
}

fun formatFileSize(bytes: Long): String {
  if (bytes <= 0L) return ""
  val kb = bytes / 1024.0
  val mb = kb / 1024.0
  val gb = mb / 1024.0
  return when {
    gb >= 1.0 -> String.format(Locale.US, "%.1f GB", gb)
    mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
    else -> String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
  }
}

fun openMediaUri(context: Context, uri: Uri, mime: String, noPlayerMsg: String) {
  val intent = Intent(Intent.ACTION_VIEW).apply {
    setDataAndType(uri, mime)
    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
  }
  runCatching { context.startActivity(Intent.createChooser(intent, null)) }
    .onFailure { Toast.makeText(context, noPlayerMsg, Toast.LENGTH_SHORT).show() }
}

fun shareMediaUri(context: Context, uri: Uri, mime: String) {
  val intent = Intent(Intent.ACTION_SEND).apply {
    type = mime
    putExtra(Intent.EXTRA_STREAM, uri)
    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
  }
  runCatching { context.startActivity(Intent.createChooser(intent, null)) }
}

fun openWebsiteUrl(context: Context, url: String) {
  val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
  runCatching { context.startActivity(intent) }
}
