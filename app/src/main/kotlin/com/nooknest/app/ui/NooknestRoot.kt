package com.nooknest.app.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nooknest.app.ui.components.FloatingDock
import com.nooknest.app.ui.screens.FetchScreen
import com.nooknest.app.ui.screens.LibraryScreen
import com.nooknest.app.ui.screens.SettingsScreen

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun NooknestRoot(viewModel: NooknestViewModel) {
  val settings by viewModel.settings.collectAsStateWithLifecycle()
  val tab by viewModel.tab.collectAsStateWithLifecycle()
  val fetch by viewModel.fetch.collectAsStateWithLifecycle()
  val tasks by viewModel.tasks.collectAsStateWithLifecycle()
  val library by viewModel.library.collectAsStateWithLifecycle()

  val context = LocalContext.current
  val notifLauncher = rememberLauncherForActivityResult(
    ActivityResultContracts.RequestPermission(),
  ) { /* Download runs even if notification permission is declined */ }

  val startDownloadWithPermission = {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      val granted = ContextCompat.checkSelfPermission(
        context,
        Manifest.permission.POST_NOTIFICATIONS,
      ) == PackageManager.PERMISSION_GRANTED
      if (!granted) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    viewModel.startDownload()
  }

  val activeCount = tasks.count { it.isActive }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
  ) {
    Crossfade(
      targetState = tab,
      animationSpec = MaterialTheme.motionScheme.fastEffectsSpec(),
      label = "tab_fade",
    ) { currentTab ->
      when (currentTab) {
        AppTab.Download -> FetchScreen(
          state = fetch,
          tasks = tasks,
          onUrlChange = viewModel::onUrlChanged,
          onClearUrl = viewModel::clearUrl,
          onFetch = viewModel::fetchVideo,
          onSelectFormat = viewModel::selectFormat,
          onSelectMp3Bitrate = viewModel::selectMp3Bitrate,
          onSelectVideoHeight = viewModel::selectVideoHeight,
          onSelectVideoSaveLocation = viewModel::selectVideoSaveLocation,
          onStartDownload = startDownloadWithPermission,
          onCancelTask = viewModel::cancelTask,
          onDismissTask = viewModel::dismissTask,
          onClearActivity = viewModel::clearActivity,
          onCopyTaskToOtherLocation = viewModel::copyTaskToOtherLocation,
        )
        AppTab.Library -> LibraryScreen(
          items = library,
          onDelete = viewModel::deleteLibraryItem,
        )
        AppTab.Settings -> SettingsScreen(
          settings = settings,
          onThemeMode = viewModel::setThemeMode,
          onLanguage = viewModel::setLanguage,
          onPalette = viewModel::setPalette,
          onAmoled = viewModel::setAmoled,
          onDefaultFormat = viewModel::setDefaultFormat,
          onDefaultMp3Bitrate = viewModel::setDefaultMp3Bitrate,
          onDefaultVideoHeight = viewModel::setDefaultVideoHeight,
          onDefaultVideoSaveLocation = viewModel::setDefaultVideoSaveLocation,
        )
      }
    }

    FloatingDock(
      selectedTab = tab,
      onSelectTab = viewModel::selectTab,
      activeCount = activeCount,
      modifier = Modifier.align(Alignment.BottomCenter),
    )
  }
}
