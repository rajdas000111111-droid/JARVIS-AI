package com.example.service

import android.app.Notification
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.JarvisApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

class JarvisNotificationListenerService : NotificationListenerService() {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  override fun onNotificationPosted(sbn: StatusBarNotification?) {
    val notification = sbn ?: return
    val pkg = notification.packageName ?: return
    if (pkg == packageName) return

    val extras = notification.notification?.extras ?: return
    val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString()?.trim().orEmpty()
    val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString()?.trim().orEmpty()
    if (title.isBlank() && text.isBlank()) return

    val app = application as? JarvisApplication ?: return
    scope.launch {
      val prefs = app.container.preferencesRepository.getCurrent()
      // Only store notifications from apps the user explicitly approved
      if (pkg !in prefs.approvedNotificationPackages) return@launch

      val label = runCatching {
        val ai = packageManager.getApplicationInfo(pkg, PackageManager.ApplicationInfoFlags.of(0L))
        packageManager.getApplicationLabel(ai).toString()
      }.getOrElse {
        runCatching {
          @Suppress("DEPRECATION")
          val ai = packageManager.getApplicationInfo(pkg, 0)
          packageManager.getApplicationLabel(ai).toString()
        }.getOrDefault(pkg)
      }

      app.container.repository.saveCapturedNotification(
        packageName = pkg,
        appLabel = label,
        title = title.ifBlank { label },
        text = text,
      )
    }
  }

  override fun onDestroy() {
    scope.cancel()
    super.onDestroy()
  }
}
