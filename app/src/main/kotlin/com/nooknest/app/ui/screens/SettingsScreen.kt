package com.nooknest.app.ui.screens

import android.os.Build
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.nooknest.app.R
import com.nooknest.app.data.AppLanguage
import com.nooknest.app.data.AppSettings
import com.nooknest.app.data.OutputFormat
import com.nooknest.app.data.ThemeMode
import com.nooknest.app.data.VideoSaveLocation
import com.nooknest.app.ui.components.ExpressiveSegmentRow
import com.nooknest.app.ui.components.groupedCardShape
import com.nooknest.app.ui.components.openWebsiteUrl
import com.nooknest.app.ui.i18n.LocalStrings
import com.nooknest.app.ui.theme.Palettes

private val defaultBitrates = listOf(128, 192, 320)
private val defaultHeights = listOf(2160, 1080, 720, 480)
private const val AUTHOR_WEBSITE = "https://leoonixtech.github.io/"

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun SettingsScreen(
  settings: AppSettings,
  onThemeMode: (ThemeMode) -> Unit,
  onLanguage: (AppLanguage) -> Unit,
  onPalette: (Int) -> Unit,
  onAmoled: (Boolean) -> Unit,
  onDefaultFormat: (OutputFormat) -> Unit,
  onDefaultMp3Bitrate: (Int) -> Unit,
  onDefaultVideoHeight: (Int) -> Unit,
  onDefaultVideoSaveLocation: (VideoSaveLocation) -> Unit,
) {
  val cs = MaterialTheme.colorScheme
  val strings = LocalStrings.current
  val context = LocalContext.current

  LazyColumn(
    modifier = Modifier
      .fillMaxSize()
      .statusBarsPadding(),
    contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 148.dp),
    verticalArrangement = Arrangement.spacedBy(20.dp),
  ) {
    item(key = "header") {
      Text(
        text = strings.settingsTitle,
        style = MaterialTheme.typography.displaySmall,
        color = cs.onBackground,
      )
    }

    // Appearance + Language (M3 Expressive grouped stack)
    item(key = "appearance") {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GroupTitle(strings.sectionAppearance)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Surface(
            shape = groupedCardShape(0, 3),
            color = cs.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              RowLabel(strings.themeLabel)
              ExpressiveSegmentRow(
                options = ThemeMode.entries,
                selected = settings.themeMode,
                onSelect = onThemeMode,
                label = { strings.themeModeLabel(it) },
              )
            }
          }

          val amoledShape = groupedCardShape(1, 3)
          Surface(
            shape = amoledShape,
            color = cs.surfaceContainerLow,
            modifier = Modifier
              .fillMaxWidth()
              .clip(amoledShape)
              .clickable { onAmoled(!settings.amoled) },
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              Box(
                modifier = Modifier
                  .size(42.dp)
                  .clip(RoundedCornerShape(14.dp))
                  .background(if (settings.amoled) cs.primaryContainer else cs.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  imageVector = Icons.Rounded.Contrast,
                  contentDescription = null,
                  tint = if (settings.amoled) cs.onPrimaryContainer else cs.onSurfaceVariant,
                  modifier = Modifier.size(20.dp),
                )
              }
              Text(
                text = strings.amoledLabel,
                style = MaterialTheme.typography.titleMedium,
                color = cs.onSurface,
                modifier = Modifier.weight(1f),
              )
              Switch(checked = settings.amoled, onCheckedChange = onAmoled)
            }
          }

          Surface(
            shape = groupedCardShape(2, 3),
            color = cs.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              RowLabel(strings.languageLabel)
              ExpressiveSegmentRow(
                options = AppLanguage.entries,
                selected = settings.language,
                onSelect = onLanguage,
                label = { strings.languageOptionLabel(it) },
              )
            }
          }
        }
      }
    }

    // Color Swatches (Single-Tone)
    item(key = "color") {
      val selectedName = if (settings.palette == Palettes.DYNAMIC_INDEX && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        strings.colorDynamic
      } else {
        strings.paletteName(settings.palette)
      }

      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          GroupTitle(strings.sectionColor)
          Box(
            modifier = Modifier
              .clip(CircleShape)
              .background(cs.primaryContainer)
              .padding(horizontal = 11.dp, vertical = 4.dp),
          ) {
            Text(
              text = selectedName,
              style = MaterialTheme.typography.labelSmall,
              color = cs.onPrimaryContainer,
            )
          }
        }

        Surface(
          shape = RoundedCornerShape(26.dp),
          color = cs.surfaceContainerLow,
          modifier = Modifier.fillMaxWidth(),
        ) {
          FlowRow(
            modifier = Modifier
              .fillMaxWidth()
              .padding(18.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
              DynamicColorSwatch(
                selected = settings.palette == Palettes.DYNAMIC_INDEX,
                contentDesc = strings.colorDynamic,
                onClick = { onPalette(Palettes.DYNAMIC_INDEX) },
              )
            }

            Palettes.seeds.forEachIndexed { idx, seed ->
              key(idx) {
                ColorSwatch(
                  color = seed.color,
                  selected = settings.palette == idx,
                  onClick = { onPalette(idx) },
                )
              }
            }
          }
        }
      }
    }

    // Conversion Defaults (including 4K & Save Video destination)
    item(key = "defaults") {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GroupTitle(strings.sectionDefaults)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Surface(
            shape = groupedCardShape(0, 4),
            color = cs.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              RowLabel(strings.defaultFormatLabel)
              ExpressiveSegmentRow(
                options = OutputFormat.entries,
                selected = settings.format,
                onSelect = onDefaultFormat,
                label = { it.ext.uppercase() },
              )
            }
          }

          Surface(
            shape = groupedCardShape(1, 4),
            color = cs.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              RowLabel("MP3")
              ExpressiveSegmentRow(
                options = defaultBitrates,
                selected = settings.mp3Bitrate,
                onSelect = onDefaultMp3Bitrate,
                label = { "${it}k" },
              )
            }
          }

          Surface(
            shape = groupedCardShape(2, 4),
            color = cs.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              RowLabel(strings.defaultVideoQualityLabel)
              ExpressiveSegmentRow(
                options = defaultHeights,
                selected = settings.videoHeight,
                onSelect = onDefaultVideoHeight,
                label = { if (it >= 2160) "4K" else "${it}p" },
              )
            }
          }

          Surface(
            shape = groupedCardShape(3, 4),
            color = cs.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(18.dp),
              verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              RowLabel(strings.defaultVideoSaveLabel)
              ExpressiveSegmentRow(
                options = VideoSaveLocation.entries,
                selected = settings.videoSaveLocation,
                onSelect = onDefaultVideoSaveLocation,
                label = { strings.saveLocationLabel(it) },
                icon = {
                  if (it == VideoSaveLocation.Downloads) Icons.Rounded.Folder else Icons.Rounded.PhotoLibrary
                },
              )
            }
          }
        }
      }
    }

    // About App Section (with Made by Leoonix + Website button)
    item(key = "about") {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GroupTitle(strings.sectionAbout)
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Surface(
            shape = groupedCardShape(0, 3),
            color = cs.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
              Box(
                modifier = Modifier
                  .size(52.dp)
                  .clip(RoundedCornerShape(18.dp))
                  .background(cs.primaryContainer),
                contentAlignment = Alignment.Center,
              ) {
                Icon(
                  painter = painterResource(R.drawable.ic_nooknest),
                  contentDescription = null,
                  tint = cs.onPrimaryContainer,
                  modifier = Modifier.size(28.dp),
                )
              }
              Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
              ) {
                Text(
                  text = "Nooknest",
                  style = MaterialTheme.typography.titleLarge,
                  color = cs.onSurface,
                )
                Text(
                  text = strings.aboutSubtitle,
                  style = MaterialTheme.typography.bodySmall,
                  color = cs.onSurfaceVariant,
                )
              }
              Box(
                modifier = Modifier
                  .clip(CircleShape)
                  .background(cs.primaryContainer)
                  .padding(horizontal = 12.dp, vertical = 5.dp),
              ) {
                Text(
                  text = "v.1.1",
                  style = MaterialTheme.typography.labelMedium,
                  color = cs.onPrimaryContainer,
                )
              }
            }
          }

          // Made by Leoonix + Website link button
          val authorShape = groupedCardShape(1, 3)
          Surface(
            shape = authorShape,
            color = cs.surfaceContainerLow,
            modifier = Modifier
              .fillMaxWidth()
              .clip(authorShape)
              .clickable { openWebsiteUrl(context, AUTHOR_WEBSITE) },
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 13.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Code,
                contentDescription = null,
                tint = cs.onSurfaceVariant,
                modifier = Modifier.size(20.dp),
              )
              Text(
                text = strings.madeByLeoonix,
                style = MaterialTheme.typography.titleSmall,
                color = cs.onSurface,
                modifier = Modifier.weight(1f),
              )
              Row(
                modifier = Modifier
                  .clip(CircleShape)
                  .background(cs.primaryContainer)
                  .clickable { openWebsiteUrl(context, AUTHOR_WEBSITE) }
                  .padding(horizontal = 13.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp),
              ) {
                Text(
                  text = strings.websiteButton,
                  style = MaterialTheme.typography.labelMedium,
                  color = cs.onPrimaryContainer,
                )
                Icon(
                  imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                  contentDescription = null,
                  tint = cs.onPrimaryContainer,
                  modifier = Modifier.size(14.dp),
                )
              }
            }
          }

          AboutInfoRow(
            shape = groupedCardShape(2, 3),
            icon = Icons.Rounded.Folder,
            label = strings.folderLabel,
            value = if (settings.videoSaveLocation == VideoSaveLocation.CameraRoll) {
              "Downloads / Movies"
            } else {
              "Downloads/Nooknest"
            },
          )
        }
      }
    }
  }
}

@Composable
private fun GroupTitle(text: String) {
  Text(
    text = text,
    style = MaterialTheme.typography.titleSmall,
    color = MaterialTheme.colorScheme.primary,
    modifier = Modifier.padding(start = 6.dp),
  )
}

@Composable
private fun RowLabel(text: String) {
  Text(
    text = text,
    style = MaterialTheme.typography.titleSmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
  )
}

@Composable
private fun AboutInfoRow(
  shape: Shape,
  icon: ImageVector,
  label: String,
  value: String,
) {
  val cs = MaterialTheme.colorScheme
  Surface(
    shape = shape,
    color = cs.surfaceContainerLow,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 18.dp, vertical = 15.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        imageVector = icon,
        contentDescription = null,
        tint = cs.onSurfaceVariant,
        modifier = Modifier.size(20.dp),
      )
      Text(
        text = label,
        style = MaterialTheme.typography.bodyMedium,
        color = cs.onSurfaceVariant,
        modifier = Modifier.weight(1f),
      )
      Text(
        text = value,
        style = MaterialTheme.typography.labelLarge,
        color = cs.onSurface,
      )
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun ColorSwatch(
  color: Color,
  selected: Boolean,
  onClick: () -> Unit,
) {
  val cs = MaterialTheme.colorScheme
  val corner by animateDpAsState(
    targetValue = if (selected) 16.dp else 24.dp,
    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
    label = "swatch_corner",
  )

  Box(
    modifier = Modifier
      .size(48.dp)
      .clip(RoundedCornerShape(corner))
      .background(color)
      .then(
        if (selected) {
          Modifier.border(2.5.dp, cs.onSurface, RoundedCornerShape(corner))
        } else {
          Modifier
        },
      )
      .clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    if (selected) {
      Icon(
        imageVector = Icons.Rounded.Check,
        contentDescription = null,
        tint = Color.White,
        modifier = Modifier.size(22.dp),
      )
    }
  }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun DynamicColorSwatch(
  selected: Boolean,
  contentDesc: String,
  onClick: () -> Unit,
) {
  val cs = MaterialTheme.colorScheme
  val corner by animateDpAsState(
    targetValue = if (selected) 16.dp else 24.dp,
    animationSpec = MaterialTheme.motionScheme.fastSpatialSpec(),
    label = "dyn_corner",
  )
  val gradient = Brush.sweepGradient(
    listOf(
      Color(0xFF4285F4),
      Color(0xFF9C27B0),
      Color(0xFFE91E63),
      Color(0xFFFF9800),
      Color(0xFF4CAF50),
      Color(0xFF4285F4),
    ),
  )

  Box(
    modifier = Modifier
      .size(48.dp)
      .clip(RoundedCornerShape(corner))
      .background(gradient)
      .then(
        if (selected) {
          Modifier.border(2.5.dp, cs.onSurface, RoundedCornerShape(corner))
        } else {
          Modifier
        },
      )
      .clickable(onClick = onClick),
    contentAlignment = Alignment.Center,
  ) {
    Box(
      modifier = Modifier
        .size(32.dp)
        .clip(CircleShape)
        .background(cs.surface.copy(alpha = 0.88f)),
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = if (selected) Icons.Rounded.Check else Icons.Rounded.Wallpaper,
        contentDescription = contentDesc,
        tint = cs.onSurface,
        modifier = Modifier.size(16.dp),
      )
    }
  }
}
