package com.example

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.os.Build
import com.example.ai.JarvisModelManager
import com.example.ai.LiteRtLmEngineManager
import com.example.ai.LocalCommandEngine
import com.example.data.db.ActionStatus
import com.example.data.db.ChatMessageEntity
import com.example.data.db.EngineSource
import com.example.data.db.JarvisDatabase
import com.example.data.db.MessageRole
import com.example.data.db.ProposedAction
import com.example.data.db.TaskCategory
import com.example.data.repo.AppPreferencesRepository
import com.example.data.repo.JarvisRepository
import com.example.device.DeviceProfiler
import com.example.device.NetworkStatusMonitor
import com.example.phone.PhoneControlManager
import com.example.voice.OfflineVoiceController
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class JarvisAssistantCoordinator(
  private val repository: JarvisRepository,
  private val preferencesRepository: AppPreferencesRepository,
  private val deviceProfiler: DeviceProfiler,
  private val localCommandEngine: LocalCommandEngine,
  private val llmEngineManager: LiteRtLmEngineManager,
  private val phoneControlManager: PhoneControlManager,
  private val voiceController: OfflineVoiceController,
) {
  private val json = Json { ignoreUnknownKeys = true }

  private val _streamingReply = MutableStateFlow<String?>(null)
  val streamingReply: StateFlow<String?> = _streamingReply.asStateFlow()

  private val _isThinking = MutableStateFlow(false)
  val isThinking: StateFlow<Boolean> = _isThinking.asStateFlow()

  suspend fun submitUserQuery(rawText: String, fromVoice: Boolean = false) {
    val text = rawText.trim()
    if (text.isBlank()) return

    val prefs = preferencesRepository.getCurrent()
    repository.addMessage(
      ChatMessageEntity(
        role = MessageRole.USER.name,
        content = text,
        languageCode = prefs.language.code,
        engineSource = EngineSource.SYSTEM.name,
      )
    )

    _isThinking.value = true
    try {
      val installedApps = phoneControlManager.getInstalledLaunchableApps()
      val hw = deviceProfiler.inspectHardware()
      val engineState = llmEngineManager.state.value
      val modelReady = llmEngineManager.isReady()

      val localResult = localCommandEngine.analyze(
        rawInput = text,
        language = prefs.language,
        installedApps = installedApps,
        hardwareProfile = hw,
        modelLoaded = modelReady,
        loadedModelName = engineState.loadedModelName,
      )

      if (localResult.handledLocally) {
        val actionJson = localResult.proposedAction?.let { json.encodeToString(it) }
        repository.addMessage(
          ChatMessageEntity(
            role = MessageRole.ASSISTANT.name,
            content = localResult.replyText,
            languageCode = prefs.language.code,
            engineSource = EngineSource.COMMAND_BRAIN.name,
            proposedActionJson = actionJson,
            actionStatus = localResult.actionStatus.name,
          )
        )
        if (fromVoice || prefs.voiceResponsesEnabled) {
          voiceController.speak(localResult.replyText)
        }
        return
      }

      // Open-ended prompt handled by local on-device LiteRT-LM model
      _streamingReply.value = ""
      val result = llmEngineManager.generateStreamingReply(text) { partial ->
        _streamingReply.value = partial
      }
      _streamingReply.value = null

      val finalText = result.getOrElse { err ->
        "Local LiteRT-LM error: ${err.message ?: "Unable to generate response."}"
      }.ifBlank { "I processed that locally, but the model returned an empty response." }

      repository.addMessage(
        ChatMessageEntity(
          role = MessageRole.ASSISTANT.name,
          content = finalText,
          languageCode = prefs.language.code,
          engineSource = EngineSource.LITERT_LM.name,
        )
      )
      if (fromVoice || prefs.voiceResponsesEnabled) {
        voiceController.speak(finalText)
      }
    } finally {
      _streamingReply.value = null
      _isThinking.value = false
    }
  }

  suspend fun confirmProposedAction(message: ChatMessageEntity) {
    val actionJson = message.proposedActionJson ?: return
    val action = runCatching { json.decodeFromString<ProposedAction>(actionJson) }.getOrNull() ?: return

    val resultFeedback = when (action.type) {
      "OPEN_APP" -> {
        val pkg = action.targetPackage.orEmpty()
        val ok = phoneControlManager.launchApp(pkg)
        if (ok) "Launched ${action.targetAppName ?: pkg}." else "Could not launch ${action.targetAppName ?: pkg}."
      }
      "CREATE_NOTE" -> {
        val title = action.noteTitle ?: "Quick Note"
        val content = action.noteContent ?: action.summary
        repository.addNote(title = title, content = content, tag = "Voice/Chat")
        "Saved note \"$title\" to local Room memory."
      }
      "SET_REMINDER" -> {
        val title = action.reminderTitle ?: "Jarvis Reminder"
        val minutes = action.reminderDelayMinutes ?: 15
        val triggerAt = System.currentTimeMillis() + minutes * 60_000L
        val id = repository.addReminder(title = title, triggerAtMillis = triggerAt)
        phoneControlManager.scheduleOfflineReminder(id, title, triggerAt)
        "Scheduled offline reminder \"$title\" in $minutes minute(s)."
      }
      "ADD_TASK" -> {
        val title = action.taskTitle ?: action.summary
        val cat = runCatching { TaskCategory.valueOf(action.taskCategory ?: "") }.getOrDefault(TaskCategory.GENERAL)
        repository.addTask(
          title = title,
          appName = action.targetAppName.orEmpty(),
          category = cat,
          rewardNote = action.taskRewardNote.orEmpty(),
        )
        "Added \"$title\" to your Smart Task Dashboard."
      }
      "SAVE_MEMORY" -> {
        val key = action.memoryKey ?: "Preference"
        val value = action.memoryValue ?: action.summary
        repository.addMemory(key = key, value = value, source = "Assistant")
        if (key.equals("Name", ignoreCase = true)) {
          preferencesRepository.setUserName(value)
        }
        "Remembered \"$key: $value\" locally."
      }
      "READ_NOTIFICATIONS" -> {
        if (!phoneControlManager.isNotificationAccessEnabled()) {
          phoneControlManager.openNotificationAccessSettings()
          "Notification Access is not enabled yet. Opened Android Notification Access Settings so you can grant permission explicitly."
        } else {
          val unread = repository.getUnreadNotifications()
          if (unread.isEmpty()) {
            "No unread notifications from your approved apps."
          } else {
            repository.markNotificationsRead()
            val summary = unread.take(5).joinToString("\n") { "• [${it.appLabel}] ${it.title}: ${it.text}" }
            "Approved notifications:\n$summary"
          }
        }
      }
      else -> "Executed action."
    }

    repository.updateActionStatus(message.id, ActionStatus.EXECUTED)
    repository.addMessage(
      ChatMessageEntity(
        role = MessageRole.SYSTEM.name,
        content = resultFeedback,
        engineSource = EngineSource.SYSTEM.name,
      )
    )
    val prefs = preferencesRepository.getCurrent()
    if (prefs.voiceResponsesEnabled) {
      voiceController.speak(resultFeedback)
    }
  }

  suspend fun declineProposedAction(message: ChatMessageEntity) {
    repository.updateActionStatus(message.id, ActionStatus.DECLINED)
    repository.addMessage(
      ChatMessageEntity(
        role = MessageRole.SYSTEM.name,
        content = "Action declined by operator.",
        engineSource = EngineSource.SYSTEM.name,
      )
    )
  }
}

class JarvisContainer(application: Application) {
  val database = JarvisDatabase.getInstance(application)
  val repository = JarvisRepository(database)
  val preferencesRepository = AppPreferencesRepository(application)
  val deviceProfiler = DeviceProfiler(application)
  val networkMonitor = NetworkStatusMonitor(application)
  val modelManager = JarvisModelManager(application, deviceProfiler)
  val llmEngineManager = LiteRtLmEngineManager(application, deviceProfiler)
  val phoneControlManager = PhoneControlManager(application)
  val voiceController = OfflineVoiceController(application)
  val localCommandEngine = LocalCommandEngine()
  val assistantCoordinator = JarvisAssistantCoordinator(
    repository = repository,
    preferencesRepository = preferencesRepository,
    deviceProfiler = deviceProfiler,
    localCommandEngine = localCommandEngine,
    llmEngineManager = llmEngineManager,
    phoneControlManager = phoneControlManager,
    voiceController = voiceController,
  )
}

class JarvisApplication : Application() {

  lateinit var container: JarvisContainer
    private set

  override fun onCreate() {
    super.onCreate()
    createNotificationChannels()
    container = JarvisContainer(this)
  }

  private fun createNotificationChannels() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      val manager = getSystemService(NotificationManager::class.java)
      val serviceChannel = NotificationChannel(
        CHANNEL_FOREGROUND_SERVICE,
        getString(R.string.notification_channel_service_name),
        NotificationManager.IMPORTANCE_LOW,
      ).apply {
        description = getString(R.string.notification_channel_service_desc)
      }
      val reminderChannel = NotificationChannel(
        CHANNEL_REMINDERS,
        getString(R.string.notification_channel_reminder_name),
        NotificationManager.IMPORTANCE_HIGH,
      ).apply {
        description = getString(R.string.notification_channel_reminder_desc)
      }
      manager.createNotificationChannel(serviceChannel)
      manager.createNotificationChannel(reminderChannel)
    }
  }

  companion object {
    const val CHANNEL_FOREGROUND_SERVICE = "jarvis_background_service"
    const val CHANNEL_REMINDERS = "jarvis_reminders"
  }
}
