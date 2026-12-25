package com.nooknest.app.download

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.nooknest.app.MainActivity
import com.nooknest.app.NooknestApp
import com.nooknest.app.R
import com.nooknest.app.data.AppLanguage
import com.nooknest.app.ui.i18n.stringsFor
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class DownloadService : LifecycleService() {

  override fun onCreate() {
    super.onCreate()
    val app = application as NooknestApp
    val initialStrings = stringsFor(AppLanguage.System)
    ensureChannel(initialStrings.notifChannelName)
    val initial = buildNotification(title = "Nooknest", subtitle = initialStrings.notifStarting, progress = -1)
    ServiceCompat.startForeground(
      this,
      NOTIF_ID,
      initial,
      ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC,
    )

    val manager = getSystemService(NotificationManager::class.java)

    lifecycleScope.launch {
      combine(app.downloads.tasks, app.settings.settings) { tasks, settings ->
        tasks to stringsFor(settings.language)
      }.collectLatest { (tasks, strings) ->
        val active = tasks.firstOrNull { it.isActive }
        if (active == null) {
          stopForeground(STOP_FOREGROUND_REMOVE)
          stopSelf()
        } else {
          val pct = (active.progress * 100).toInt().coerceIn(0, 100)
          val stage = when (active.phase) {
            DownloadPhase.Fetching -> "${strings.stageFetching} · $pct%"
            DownloadPhase.Converting -> "${strings.stageConverting} · $pct%"
            DownloadPhase.Saving -> "${strings.stageSaving}…"
            else -> ""
          }
          val n = buildNotification(
            title = active.title,
            subtitle = stage,
            progress = if (active.phase == DownloadPhase.Saving) -1 else pct,
          )
          manager.notify(NOTIF_ID, n)
        }
      }
    }
  }

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    super.onStartCommand(intent, flags, startId)
    return START_NOT_STICKY
  }

  private fun buildNotification(title: String, subtitle: String, progress: Int): Notification {
    val openIntent = PendingIntent.getActivity(
      this,
      0,
      Intent(this, MainActivity::class.java),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    return NotificationCompat.Builder(this, CHANNEL_ID)
      .setSmallIcon(R.drawable.ic_nooknest)
      .setContentTitle(title)
      .setContentText(subtitle)
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .setSilent(true)
      .setContentIntent(openIntent)
      .apply {
        if (progress < 0) setProgress(0, 0, true) else setProgress(100, progress, false)
      }
      .build()
  }

  private fun ensureChannel(name: String) {
    val nm = getSystemService(NotificationManager::class.java)
    if (nm.getNotificationChannel(CHANNEL_ID) == null) {
      nm.createNotificationChannel(
        NotificationChannel(CHANNEL_ID, name, NotificationManager.IMPORTANCE_LOW).apply {
          setShowBadge(false)
        },
      )
    }
  }

  companion object {
    private const val CHANNEL_ID = "nooknest_downloads"
    private const val NOTIF_ID = 1001
  }
}
