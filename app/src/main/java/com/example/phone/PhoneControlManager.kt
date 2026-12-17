package com.example.phone

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.view.accessibility.AccessibilityManager
import androidx.core.app.NotificationManagerCompat
import com.example.ai.InstalledAppInfo
import com.example.receiver.ReminderAlarmReceiver
import com.example.service.JarvisAccessibilityService

class PhoneControlManager(private val context: Context) {

  fun getInstalledLaunchableApps(): List<InstalledAppInfo> {
    val pm = context.packageManager
    val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
    } else {
      @Suppress("DEPRECATION")
      pm.queryIntentActivities(intent, 0)
    }

    return resolveInfos
      .mapNotNull { info ->
        val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
        if (pkg == context.packageName) return@mapNotNull null
        val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
        if (label.isBlank()) return@mapNotNull null
        InstalledAppInfo(label = label, packageName = pkg)
      }
      .distinctBy { it.packageName }
      .sortedBy { it.label.lowercase() }
  }

  fun launchApp(packageName: String): Boolean {
    val launchIntent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
    launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    return runCatching {
      context.startActivity(launchIntent)
      true
    }.getOrDefault(false)
  }

  fun scheduleOfflineReminder(reminderId: Long, title: String, triggerAtMillis: Long) {
    val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    val intent = Intent(context, ReminderAlarmReceiver::class.java).apply {
      putExtra(ReminderAlarmReceiver.EXTRA_REMINDER_ID, reminderId)
      putExtra(ReminderAlarmReceiver.EXTRA_TITLE, title)
    }
    val pendingIntent = PendingIntent.getBroadcast(
      context,
      reminderId.toInt(),
      intent,
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
  }

  fun isNotificationAccessEnabled(): Boolean {
    return NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
  }

  fun openNotificationAccessSettings() {
    val intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
  }

  fun isAccessibilityServiceEnabled(): Boolean {
    val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
    val enabled = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
    val expectedId = "${context.packageName}/${JarvisAccessibilityService::class.java.name}"
    val altId = "${context.packageName}/.service.JarvisAccessibilityService"
    return enabled.any { it.id == expectedId || it.id == altId || it.id.contains("JarvisAccessibilityService") }
  }

  fun openAccessibilitySettings() {
    val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).apply {
      addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { context.startActivity(intent) }
  }
}
