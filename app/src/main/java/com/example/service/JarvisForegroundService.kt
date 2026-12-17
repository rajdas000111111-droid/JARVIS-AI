package com.example.service

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.JarvisApplication
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class BackgroundServiceState {
  STOPPED,
  ACTIVE,
  PAUSED,
}

data class BackgroundServiceStatus(
  val state: BackgroundServiceState = BackgroundServiceState.STOPPED,
  val wakeWordListening: Boolean = false,
  val statusDetail: String = "Background assistant stopped",
)

class JarvisForegroundService : Service() {

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private val handler = Handler(Looper.getMainLooper())
  private var isCurrentlyPaused = false
  private var isWakeListeningEnabled = false

  override fun onBind(intent: Intent?): IBinder? = null

  override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
    when (intent?.action) {
      ACTION_PAUSE -> {
        isCurrentlyPaused = true
        stopWakeLoop()
        updateForegroundNotification()
        _serviceStatus.value = BackgroundServiceStatus(
          state = BackgroundServiceState.PAUSED,
          wakeWordListening = false,
          statusDetail = "Paused • Mic inactive",
        )
      }
      ACTION_RESUME, ACTION_START, null -> {
        isCurrentlyPaused = false
        val requestedWake = intent?.getBooleanExtra(EXTRA_WAKE_WORD, isWakeListeningEnabled) ?: isWakeListeningEnabled
        isWakeListeningEnabled = requestedWake
        updateForegroundNotification()
        if (isWakeListeningEnabled && hasMicPermission()) {
          startWakeLoop()
          _serviceStatus.value = BackgroundServiceStatus(
            state = BackgroundServiceState.ACTIVE,
            wakeWordListening = true,
            statusDetail = "Active • Listening for wake phrase",
          )
        } else {
          stopWakeLoop()
          _serviceStatus.value = BackgroundServiceStatus(
            state = BackgroundServiceState.ACTIVE,
            wakeWordListening = false,
            statusDetail = if (isWakeListeningEnabled) "Active • Grant mic permission for wake-word" else "Active • Ready (Mic standby)",
          )
        }
      }
      ACTION_SET_WAKE_WORD -> {
        isWakeListeningEnabled = intent.getBooleanExtra(EXTRA_WAKE_WORD, false)
        if (!isCurrentlyPaused) {
          updateForegroundNotification()
          if (isWakeListeningEnabled && hasMicPermission()) {
            startWakeLoop()
            _serviceStatus.value = BackgroundServiceStatus(
              state = BackgroundServiceState.ACTIVE,
              wakeWordListening = true,
              statusDetail = "Active • Listening for wake phrase",
            )
          } else {
            stopWakeLoop()
            _serviceStatus.value = BackgroundServiceStatus(
              state = BackgroundServiceState.ACTIVE,
              wakeWordListening = false,
              statusDetail = "Active • Ready (Mic standby)",
            )
          }
        }
      }
      ACTION_STOP -> {
        stopWakeLoop()
        _serviceStatus.value = BackgroundServiceStatus(
          state = BackgroundServiceState.STOPPED,
          wakeWordListening = false,
          statusDetail = "Background assistant stopped",
        )
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        return START_NOT_STICKY
      }
    }
    return START_STICKY
  }

  private fun hasMicPermission(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

  private fun startWakeLoop() {
    val app = application as? JarvisApplication ?: return
    if (isCurrentlyPaused || !isWakeListeningEnabled || !hasMicPermission()) return

    serviceScope.launch {
      val prefs = app.container.preferencesRepository.getCurrent()
      val wakeWord = prefs.wakePhrase.lowercase().ifBlank { "jarvis" }
      app.container.voiceController.startListening(
        language = prefs.language,
        wakeMode = true,
        onResult = { spoken ->
          val lower = spoken.lowercase()
          if (lower.contains(wakeWord)) {
            val command = lower.substringAfter(wakeWord).trim().ifBlank { spoken }
            serviceScope.launch {
              app.container.assistantCoordinator.submitUserQuery(command, fromVoice = true)
            }
          }
        },
        onEnded = {
          if (!isCurrentlyPaused && isWakeListeningEnabled && hasMicPermission()) {
            handler.postDelayed({ startWakeLoop() }, 900L)
          }
        },
      )
    }
  }

  private fun stopWakeLoop() {
    handler.removeCallbacksAndMessages(null)
    val app = application as? JarvisApplication ?: return
    app.container.voiceController.stopListening()
  }

  private fun updateForegroundNotification() {
    val notification = buildNotification()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
      val fgsType = if (!isCurrentlyPaused && isWakeListeningEnabled && hasMicPermission()) {
        ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
      } else {
        ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
      }
      startForeground(NOTIFICATION_ID, notification, fgsType)
    } else {
      startForeground(NOTIFICATION_ID, notification)
    }
  }

  private fun buildNotification(): Notification {
    val openIntent = Intent(this, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
    }
    val openPending = PendingIntent.getActivity(
      this, 100, openIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )

    val pauseOrResumeAction = if (isCurrentlyPaused) {
      val resumeIntent = Intent(this, JarvisForegroundService::class.java).apply { action = ACTION_RESUME }
      val resumePending = PendingIntent.getService(
        this, 101, resumeIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
      NotificationCompat.Action.Builder(0, "Resume", resumePending).build()
    } else {
      val pauseIntent = Intent(this, JarvisForegroundService::class.java).apply { action = ACTION_PAUSE }
      val pausePending = PendingIntent.getService(
        this, 102, pauseIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
      )
      NotificationCompat.Action.Builder(0, "Pause", pausePending).build()
    }

    val stopIntent = Intent(this, JarvisForegroundService::class.java).apply { action = ACTION_STOP }
    val stopPending = PendingIntent.getService(
      this, 103, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
    val stopAction = NotificationCompat.Action.Builder(0, "Stop", stopPending).build()

    val statusText = when {
      isCurrentlyPaused -> "Paused • Microphone off • 100% Offline"
      isWakeListeningEnabled && hasMicPermission() -> "Active • Wake-word listening ON • 100% Offline"
      else -> "Active • Quick Controls Ready • 100% Offline"
    }

    return NotificationCompat.Builder(this, JarvisApplication.CHANNEL_FOREGROUND_SERVICE)
      .setSmallIcon(R.mipmap.ic_launcher)
      .setContentTitle("Jarvis AI (On-Device)")
      .setContentText(statusText)
      .setOngoing(true)
      .setOnlyAlertOnce(true)
      .setContentIntent(openPending)
      .addAction(pauseOrResumeAction)
      .addAction(stopAction)
      .build()
  }

  override fun onDestroy() {
    stopWakeLoop()
    serviceScope.cancel()
    _serviceStatus.value = BackgroundServiceStatus(
      state = BackgroundServiceState.STOPPED,
      wakeWordListening = false,
      statusDetail = "Background assistant stopped",
    )
    super.onDestroy()
  }

  companion object {
    const val NOTIFICATION_ID = 4201
    const val ACTION_START = "com.example.action.START_JARVIS"
    const val ACTION_PAUSE = "com.example.action.PAUSE_JARVIS"
    const val ACTION_RESUME = "com.example.action.RESUME_JARVIS"
    const val ACTION_STOP = "com.example.action.STOP_JARVIS"
    const val ACTION_SET_WAKE_WORD = "com.example.action.SET_WAKE_WORD"
    const val EXTRA_WAKE_WORD = "extra_wake_word"

    private val _serviceStatus = MutableStateFlow(BackgroundServiceStatus())
    val serviceStatus: StateFlow<BackgroundServiceStatus> = _serviceStatus.asStateFlow()

    fun startService(context: Context, wakeWordEnabled: Boolean) {
      val intent = Intent(context, JarvisForegroundService::class.java).apply {
        action = ACTION_START
        putExtra(EXTRA_WAKE_WORD, wakeWordEnabled)
      }
      ContextCompat.startForegroundService(context, intent)
    }

    fun sendControlAction(context: Context, action: String, wakeWordEnabled: Boolean? = null) {
      val intent = Intent(context, JarvisForegroundService::class.java).apply {
        this.action = action
        if (wakeWordEnabled != null) putExtra(EXTRA_WAKE_WORD, wakeWordEnabled)
      }
      context.startService(intent)
    }
  }
}
