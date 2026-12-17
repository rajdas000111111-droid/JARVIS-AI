package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.JarvisApplication
import com.example.ai.InstalledAppInfo
import com.example.ai.InstalledModelInfo
import com.example.ai.LlmEngineState
import com.example.ai.ModelTransferState
import com.example.data.db.CapturedNotificationEntity
import com.example.data.db.ChatMessageEntity
import com.example.data.db.MemoryFactEntity
import com.example.data.db.NoteEntity
import com.example.data.db.ReminderEntity
import com.example.data.db.TaskCategory
import com.example.data.db.TaskEntity
import com.example.data.repo.AssistantLanguage
import com.example.data.repo.InferenceBackendOption
import com.example.data.repo.JarvisPreferences
import com.example.device.DeviceHardwareProfile
import com.example.device.OfflineModelCatalog
import com.example.device.OfflineModelSpec
import com.example.service.AccessibilityAssistBridge
import com.example.service.BackgroundServiceState
import com.example.service.BackgroundServiceStatus
import com.example.service.JarvisForegroundService
import com.example.voice.VoiceUiStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class JarvisViewModel(application: Application) : AndroidViewModel(application) {

  private val container = (application as JarvisApplication).container
  private val repository = container.repository
  private val prefsRepo = container.preferencesRepository
  private val deviceProfiler = container.deviceProfiler
  private val modelManager = container.modelManager
  private val llmManager = container.llmEngineManager
  private val phoneControl = container.phoneControlManager
  private val voiceController = container.voiceController
  private val coordinator = container.assistantCoordinator

  val preferences: StateFlow<JarvisPreferences> = prefsRepo.preferencesFlow.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = JarvisPreferences(),
  )

  val messages: StateFlow<List<ChatMessageEntity>> = repository.messages.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = emptyList(),
  )

  val notes: StateFlow<List<NoteEntity>> = repository.notes.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = emptyList(),
  )

  val reminders: StateFlow<List<ReminderEntity>> = repository.reminders.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = emptyList(),
  )

  val tasks: StateFlow<List<TaskEntity>> = repository.tasks.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = emptyList(),
  )

  val memories: StateFlow<List<MemoryFactEntity>> = repository.memories.stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = emptyList(),
  )

  val capturedNotifications: StateFlow<List<CapturedNotificationEntity>> =
    repository.capturedNotifications.stateIn(
      scope = viewModelScope,
      started = SharingStarted.WhileSubscribed(5000),
      initialValue = emptyList(),
    )

  val llmState: StateFlow<LlmEngineState> = llmManager.state
  val streamingReply: StateFlow<String?> = coordinator.streamingReply
  val isThinking: StateFlow<Boolean> = coordinator.isThinking
  val voiceStatus: StateFlow<VoiceUiStatus> = voiceController.status
  val backgroundServiceStatus: StateFlow<BackgroundServiceStatus> = JarvisForegroundService.serviceStatus
  val installedModels: StateFlow<List<InstalledModelInfo>> = modelManager.installedModels
  val modelTransferState: StateFlow<ModelTransferState> = modelManager.transferState
  val accessibilityConnected: StateFlow<Boolean> = AccessibilityAssistBridge.connected

  val isNetworkOnline: StateFlow<Boolean> = container.networkMonitor.observeIsOnline().stateIn(
    scope = viewModelScope,
    started = SharingStarted.WhileSubscribed(5000),
    initialValue = false,
  )

  private val _hardwareProfile = MutableStateFlow(deviceProfiler.inspectHardware())
  val hardwareProfile: StateFlow<DeviceHardwareProfile> = _hardwareProfile.asStateFlow()

  private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
  val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

  private val _notificationAccessEnabled = MutableStateFlow(phoneControl.isNotificationAccessEnabled())
  val notificationAccessEnabled: StateFlow<Boolean> = _notificationAccessEnabled.asStateFlow()

  private val _accessibilityEnabledSystem = MutableStateFlow(phoneControl.isAccessibilityServiceEnabled())
  val accessibilityEnabledSystem: StateFlow<Boolean> = _accessibilityEnabledSystem.asStateFlow()

  private val _statusBanner = MutableStateFlow<String?>(null)
  val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

  init {
    refreshSystemSnapshot()
    autoLoadInstalledModelIfPresent()
  }

  fun refreshSystemSnapshot() {
    _hardwareProfile.value = deviceProfiler.inspectHardware()
    _notificationAccessEnabled.value = phoneControl.isNotificationAccessEnabled()
    _accessibilityEnabledSystem.value = phoneControl.isAccessibilityServiceEnabled()
    modelManager.refreshInstalledModels()
    viewModelScope.launch(Dispatchers.IO) {
      _installedApps.value = phoneControl.getInstalledLaunchableApps()
    }
  }

  private fun autoLoadInstalledModelIfPresent() {
    viewModelScope.launch {
      val prefs = prefsRepo.getCurrent()
      val installed = modelManager.installedModels.value
      val target = installed.firstOrNull { it.id == prefs.selectedModelId } ?: installed.firstOrNull()
      if (target != null && !llmManager.isReady()) {
        val memoriesList = repository.getAllMemories()
        llmManager.loadModel(
          modelPath = target.path,
          modelDisplayName = target.displayName,
          preferredBackend = prefs.backend,
          language = prefs.language,
          userName = prefs.userName,
          memories = memoriesList,
        )
      }
    }
  }

  fun sendMessage(text: String, fromVoice: Boolean = false) {
    if (text.isBlank()) return
    viewModelScope.launch {
      coordinator.submitUserQuery(text, fromVoice = fromVoice)
    }
  }

  fun cancelInference() {
    llmManager.cancelGeneration()
  }

  fun toggleVoiceInput() {
    val current = voiceStatus.value.voiceState
    if (current == com.example.voice.VoiceState.LISTENING) {
      voiceController.stopListening()
      return
    }
    if (current == com.example.voice.VoiceState.SPEAKING) {
      voiceController.stopSpeaking()
      return
    }
    val lang = preferences.value.language
    voiceController.startListening(
      language = lang,
      wakeMode = false,
      onResult = { spoken ->
        sendMessage(spoken, fromVoice = true)
      },
    )
  }

  fun stopVoiceOutput() {
    voiceController.stopSpeaking()
  }

  fun confirmAction(message: ChatMessageEntity) {
    viewModelScope.launch {
      coordinator.confirmProposedAction(message)
    }
  }

  fun declineAction(message: ChatMessageEntity) {
    viewModelScope.launch {
      coordinator.declineProposedAction(message)
    }
  }

  fun setLanguage(language: AssistantLanguage) {
    viewModelScope.launch {
      prefsRepo.setLanguage(language)
      voiceController.setLanguage(language)
      if (llmManager.isReady()) {
        val prefs = prefsRepo.getCurrent()
        llmManager.resetConversation(language, prefs.userName, repository.getAllMemories())
      }
    }
  }

  fun setVoiceResponsesEnabled(enabled: Boolean) {
    viewModelScope.launch {
      prefsRepo.setVoiceResponsesEnabled(enabled)
      if (!enabled) voiceController.stopSpeaking()
    }
  }

  fun setWakePhrase(phrase: String) {
    viewModelScope.launch { prefsRepo.setWakePhrase(phrase) }
  }

  fun setWakeWordEnabled(enabled: Boolean) {
    viewModelScope.launch {
      prefsRepo.setWakeWordEnabled(enabled)
      val bgState = backgroundServiceStatus.value.state
      if (bgState != BackgroundServiceState.STOPPED) {
        JarvisForegroundService.sendControlAction(
          getApplication(),
          JarvisForegroundService.ACTION_SET_WAKE_WORD,
          wakeWordEnabled = enabled,
        )
      }
    }
  }

  fun startBackgroundService() {
    JarvisForegroundService.startService(
      getApplication(),
      wakeWordEnabled = preferences.value.wakeWordEnabled,
    )
  }

  fun pauseBackgroundService() {
    JarvisForegroundService.sendControlAction(
      getApplication(),
      JarvisForegroundService.ACTION_PAUSE,
    )
  }

  fun resumeBackgroundService() {
    JarvisForegroundService.sendControlAction(
      getApplication(),
      JarvisForegroundService.ACTION_RESUME,
      wakeWordEnabled = preferences.value.wakeWordEnabled,
    )
  }

  fun stopBackgroundService() {
    JarvisForegroundService.sendControlAction(
      getApplication(),
      JarvisForegroundService.ACTION_STOP,
    )
  }

  fun setBackend(backend: InferenceBackendOption) {
    viewModelScope.launch {
      prefsRepo.setBackend(backend)
      val currentPath = llmState.value.loadedModelPath
      val currentName = llmState.value.loadedModelName
      if (currentPath != null && currentName != null) {
        val prefs = prefsRepo.getCurrent()
        llmManager.loadModel(
          modelPath = currentPath,
          modelDisplayName = currentName,
          preferredBackend = backend,
          language = prefs.language,
          userName = prefs.userName,
          memories = repository.getAllMemories(),
        )
      }
    }
  }

  fun importLocalModel(uri: Uri) {
    val job = viewModelScope.launch {
      val result = modelManager.importLocalModelUri(uri)
      result.onSuccess { info ->
        prefsRepo.setSelectedModelId(info.id)
        loadModel(info)
        _statusBanner.value = "Imported ${info.displayName} (${info.sizeMb} MB) offline."
      }
    }
    modelManager.registerTransferJob(job)
  }

  fun startOptInDownload(spec: OfflineModelSpec) {
    val job = viewModelScope.launch {
      val result = modelManager.downloadModelOptIn(spec)
      result.onSuccess { info ->
        prefsRepo.setSelectedModelId(info.id)
        loadModel(info)
        _statusBanner.value = "Downloaded & verified ${info.displayName}. Ready for 100% offline use."
      }
    }
    modelManager.registerTransferJob(job)
  }

  fun cancelModelTransfer() {
    modelManager.cancelActiveTransfer()
  }

  fun loadModel(info: InstalledModelInfo) {
    viewModelScope.launch {
      val prefs = prefsRepo.getCurrent()
      prefsRepo.setSelectedModelId(info.id)
      llmManager.loadModel(
        modelPath = info.path,
        modelDisplayName = info.displayName,
        preferredBackend = prefs.backend,
        language = prefs.language,
        userName = prefs.userName,
        memories = repository.getAllMemories(),
      )
    }
  }

  fun unloadModel() {
    viewModelScope.launch { llmManager.unload() }
  }

  fun deleteModel(info: InstalledModelInfo) {
    viewModelScope.launch {
      if (llmState.value.loadedModelPath == info.path) {
        llmManager.unload()
      }
      modelManager.deleteModel(info.path)
      _hardwareProfile.value = deviceProfiler.inspectHardware()
    }
  }

  fun dismissSetupBanner() {
    viewModelScope.launch { prefsRepo.setSetupDismissed(true) }
  }

  fun addNote(title: String, content: String, tag: String = "General") {
    if (title.isBlank() && content.isBlank()) return
    viewModelScope.launch {
      repository.addNote(
        title = title.trim().ifBlank { "Untitled Note" },
        content = content.trim(),
        tag = tag,
      )
    }
  }

  fun deleteNote(id: Long) {
    viewModelScope.launch { repository.deleteNote(id) }
  }

  fun addReminder(title: String, delayMinutes: Int) {
    if (title.isBlank()) return
    viewModelScope.launch {
      val triggerAt = System.currentTimeMillis() + delayMinutes.coerceAtLeast(1) * 60_000L
      val id = repository.addReminder(title.trim(), triggerAt)
      phoneControl.scheduleOfflineReminder(id, title.trim(), triggerAt)
    }
  }

  fun toggleReminderCompleted(reminder: ReminderEntity) {
    viewModelScope.launch { repository.setReminderCompleted(reminder.id, !reminder.isCompleted) }
  }

  fun deleteReminder(id: Long) {
    viewModelScope.launch { repository.deleteReminder(id) }
  }

  fun addSmartTask(
    title: String,
    appName: String,
    category: TaskCategory,
    rewardNote: String,
  ) {
    if (title.isBlank()) return
    viewModelScope.launch {
      repository.addTask(
        title = title.trim(),
        appName = appName.trim(),
        category = category,
        rewardNote = rewardNote.trim(),
      )
    }
  }

  fun toggleTaskCompleted(task: TaskEntity) {
    viewModelScope.launch { repository.toggleTaskCompleted(task) }
  }

  fun deleteTask(id: Long) {
    viewModelScope.launch { repository.deleteTask(id) }
  }

  fun addMemoryFact(key: String, value: String) {
    if (key.isBlank() || value.isBlank()) return
    viewModelScope.launch {
      repository.addMemory(key.trim(), value.trim(), source = "Manual")
      if (key.trim().equals("Name", ignoreCase = true)) {
        prefsRepo.setUserName(value.trim())
      }
    }
  }

  fun deleteMemoryFact(id: Long) {
    viewModelScope.launch { repository.deleteMemory(id) }
  }

  fun deleteCapturedNotification(id: Long) {
    viewModelScope.launch { repository.deleteCapturedNotification(id) }
  }

  fun toggleApprovedNotificationPackage(packageName: String, approved: Boolean) {
    viewModelScope.launch { prefsRepo.toggleApprovedNotificationPackage(packageName, approved) }
  }

  fun openNotificationAccessSettings() = phoneControl.openNotificationAccessSettings()

  fun openAccessibilitySettings() = phoneControl.openAccessibilitySettings()

  fun openOfflineTtsInstaller() = voiceController.openOfflineTtsInstaller()

  fun readScreenViaAccessibility() {
    val summary = AccessibilityAssistBridge.readCurrentScreenSummary()
    val message = if (summary.isNullOrBlank()) {
      "No active screen text found or Accessibility Service is disabled."
    } else {
      "Screen Summary: $summary"
    }
    _statusBanner.value = message
    if (preferences.value.voiceResponsesEnabled) {
      voiceController.speak(message)
    }
  }

  fun clearAllLocalData() {
    viewModelScope.launch {
      repository.clearAllLocalData()
      _statusBanner.value = "All local conversations, notes, reminders, tasks, and memories cleared."
    }
  }

  fun clearStatusBanner() {
    _statusBanner.value = null
    voiceController.clearError()
    modelManager.clearTransferStatus()
  }
}
