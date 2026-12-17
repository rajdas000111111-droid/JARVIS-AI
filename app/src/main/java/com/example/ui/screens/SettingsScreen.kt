package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccessibilityNew
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ai.InstalledAppInfo
import com.example.ai.InstalledModelInfo
import com.example.ai.LlmEngineState
import com.example.ai.LlmStatus
import com.example.ai.ModelTransferState
import com.example.data.repo.AssistantLanguage
import com.example.data.repo.InferenceBackendOption
import com.example.data.repo.JarvisPreferences
import com.example.device.DeviceHardwareProfile
import com.example.device.OfflineModelCatalog
import com.example.device.OfflineModelSpec
import com.example.service.BackgroundServiceState
import com.example.service.BackgroundServiceStatus
import com.example.ui.components.HudMetricChip
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisAzure
import com.example.ui.theme.JarvisBorder
import com.example.ui.theme.JarvisCrimson
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisNavy
import com.example.ui.theme.JarvisSurfaceElevated
import com.example.ui.theme.JarvisVoid

@Composable
fun SettingsScreen(
  preferences: JarvisPreferences,
  hardwareProfile: DeviceHardwareProfile,
  installedModels: List<InstalledModelInfo>,
  llmState: LlmEngineState,
  modelTransferState: ModelTransferState,
  backgroundStatus: BackgroundServiceStatus,
  notificationAccessEnabled: Boolean,
  accessibilityEnabled: Boolean,
  installedApps: List<InstalledAppInfo>,
  isDeviceOnline: Boolean,
  onSelectLanguage: (AssistantLanguage) -> Unit,
  onSetVoiceResponses: (Boolean) -> Unit,
  onSetWakeWordEnabled: (Boolean) -> Unit,
  onSetWakePhrase: (String) -> Unit,
  onSetBackend: (InferenceBackendOption) -> Unit,
  onPickLocalModelFile: () -> Unit,
  onStartOptInDownload: (OfflineModelSpec) -> Unit,
  onCancelTransfer: () -> Unit,
  onLoadModel: (InstalledModelInfo) -> Unit,
  onUnloadModel: () -> Unit,
  onDeleteModel: (InstalledModelInfo) -> Unit,
  onStartBackgroundService: () -> Unit,
  onPauseBackgroundService: () -> Unit,
  onResumeBackgroundService: () -> Unit,
  onStopBackgroundService: () -> Unit,
  onOpenNotificationSettings: () -> Unit,
  onToggleApprovedAppPackage: (String, Boolean) -> Unit,
  onOpenAccessibilitySettings: () -> Unit,
  onReadScreenAccessibility: () -> Unit,
  onOpenOfflineTtsInstaller: () -> Unit,
  onRefreshDiagnostics: () -> Unit,
  onClearAllData: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var wakePhraseDraft by remember(preferences.wakePhrase) { mutableStateOf(preferences.wakePhrase) }
  var showClearConfirm by remember { mutableStateOf(false) }
  var pendingDownloadSpec by remember { mutableStateOf<OfflineModelSpec?>(null) }

  LazyColumn(
    modifier = modifier
      .fillMaxSize()
      .background(Brush.verticalGradient(listOf(JarvisVoid, JarvisNavy.copy(alpha = 0.55f), JarvisVoid)))
      .testTag("settings_list"),
    contentPadding = PaddingValues(16.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    item {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Column {
          Text(
            text = "System & Offline Engine",
            style = MaterialTheme.typography.headlineSmall,
            color = JarvisCyan,
          )
          Text(
            text = "Hardware optimization, local models, background & privacy.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        IconButton(
          onClick = onRefreshDiagnostics,
          modifier = Modifier.testTag("refresh_diagnostics_button"),
        ) {
          Icon(Icons.Default.Refresh, contentDescription = "Refresh hardware diagnostics", tint = JarvisCyan)
        }
      }
    }

    // 1. Device Optimization & Hardware Profiler
    item {
      SectionCard(title = "Device Optimization", icon = Icons.Default.Memory, accent = JarvisCyan) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          HudMetricChip(
            label = "RAM",
            value = "${hardwareProfile.availableRamMb}/${hardwareProfile.totalRamMb} MB",
            modifier = Modifier.weight(1f),
          )
          HudMetricChip(
            label = "FREE",
            value = "${hardwareProfile.freeStorageMb} MB",
            accent = JarvisEmerald,
            modifier = Modifier.weight(1f),
          )
        }
        Spacer(Modifier.height(8.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          HudMetricChip(
            label = "TIER",
            value = hardwareProfile.deviceTier.label,
            accent = JarvisAzure,
            modifier = Modifier.weight(1f),
          )
          HudMetricChip(
            label = "CPU",
            value = "${hardwareProfile.cpuCores}x ${hardwareProfile.primaryAbi}",
            accent = JarvisAmber,
            modifier = Modifier.weight(1f),
          )
        }
        val recommended = OfflineModelCatalog.findById(hardwareProfile.recommendedModelId)
        Spacer(Modifier.height(8.dp))
        Text(
          text = "Recommended for this phone: ${recommended.displayName} (${recommended.quantization}, ~${recommended.approxSizeMb} MB).",
          style = MaterialTheme.typography.bodyMedium,
          color = JarvisEmerald,
        )
      }
    }

    // 2. LiteRT-LM Model Setup & Quantized Model Manager
    item {
      SectionCard(title = "On-Device LiteRT-LM Brain", icon = Icons.Default.CloudDownload, accent = JarvisAzure) {
        Text(
          text = when (llmState.status) {
            LlmStatus.READY -> "Active: ${llmState.loadedModelName} (${llmState.activeBackend.id})"
            LlmStatus.LOADING -> "Loading ${llmState.loadedModelName ?: "model"}..."
            LlmStatus.GENERATING -> "Generating reply locally..."
            LlmStatus.ERROR -> "Engine Error: ${llmState.errorMessage ?: "Unknown"}"
            LlmStatus.UNLOADED -> "No neural model loaded (Local Command Brain active)"
          },
          style = MaterialTheme.typography.labelLarge,
          color = if (llmState.status == LlmStatus.ERROR) JarvisCrimson else JarvisCyan,
        )

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          InferenceBackendOption.entries.forEach { option ->
            FilterChip(
              selected = preferences.backend == option,
              onClick = { onSetBackend(option) },
              label = { Text(option.label) },
            )
          }
        }

        // Transfer Progress
        when (modelTransferState) {
          is ModelTransferState.Downloading -> {
            Spacer(Modifier.height(8.dp))
            Text(
              text = "Downloading ${modelTransferState.modelId}: ${(modelTransferState.progress * 100).toInt()}% (${modelTransferState.bytesReadMb}/${modelTransferState.totalMb} MB)",
              style = MaterialTheme.typography.labelMedium,
              color = JarvisCyan,
            )
            LinearProgressIndicator(
              progress = { modelTransferState.progress },
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            )
            OutlinedButton(onClick = onCancelTransfer) { Text("Cancel Download") }
          }
          is ModelTransferState.Importing -> {
            Spacer(Modifier.height(8.dp))
            Text("Importing ${modelTransferState.fileName} offline...", style = MaterialTheme.typography.labelMedium)
            LinearProgressIndicator(
              progress = { modelTransferState.progress },
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 6.dp),
            )
          }
          is ModelTransferState.Error -> {
            Spacer(Modifier.height(6.dp))
            Text(modelTransferState.message, style = MaterialTheme.typography.bodyMedium, color = JarvisCrimson)
          }
          else -> {}
        }

        Spacer(Modifier.height(10.dp))
        Button(
          onClick = onPickLocalModelFile,
          colors = ButtonDefaults.buttonColors(containerColor = JarvisCyan, contentColor = JarvisVoid),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("import_local_model_button"),
        ) {
          Icon(Icons.Default.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text("Import Local .litertlm File (100% Offline)")
        }

        Spacer(Modifier.height(10.dp))
        Text(
          text = "Installed Local Models (${installedModels.size})",
          style = MaterialTheme.typography.labelLarge,
        )
        if (installedModels.isEmpty()) {
          Text(
            text = "No .litertlm models stored yet. Import a file above or choose an opt-in download below.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        } else {
          installedModels.forEach { model ->
            val isLoaded = llmState.loadedModelPath == model.path && llmState.status == LlmStatus.READY
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(model.displayName, style = MaterialTheme.typography.bodyLarge)
                Text("${model.sizeMb} MB", style = MaterialTheme.typography.labelSmall, color = JarvisAzure)
              }
              if (isLoaded) {
                OutlinedButton(onClick = onUnloadModel) { Text("Unload") }
              } else {
                Button(
                  onClick = { onLoadModel(model) },
                  colors = ButtonDefaults.buttonColors(containerColor = JarvisSurfaceElevated, contentColor = JarvisCyan),
                ) { Text("Load") }
              }
              IconButton(onClick = { onDeleteModel(model) }) {
                Icon(Icons.Default.DeleteForever, contentDescription = "Delete model file", tint = JarvisCrimson)
              }
            }
          }
        }

        Spacer(Modifier.height(10.dp))
        Text(
          text = "Optional Opt-In Model Downloads (Requires Permission)",
          style = MaterialTheme.typography.labelLarge,
          color = JarvisAmber,
        )
        OfflineModelCatalog.models.forEach { spec ->
          val enoughStorage = hardwareProfile.freeStorageMb >= spec.approxSizeMb + 250L
          val enoughRam = hardwareProfile.totalRamMb >= spec.minRamMb
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(spec.displayName, style = MaterialTheme.typography.bodyLarge)
              Text(
                text = "${spec.approxSizeMb} MB • ${spec.quantization} • Min ${spec.minRamMb} MB RAM",
                style = MaterialTheme.typography.labelSmall,
                color = if (enoughRam && enoughStorage) JarvisEmerald else JarvisAmber,
              )
              Text(spec.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            OutlinedButton(
              onClick = { pendingDownloadSpec = spec },
              enabled = modelTransferState !is ModelTransferState.Downloading && enoughStorage,
              modifier = Modifier.testTag("download_model_${spec.id}"),
            ) {
              Text(if (enoughStorage) "Download" else "Low Space")
            }
          }
        }
      }
    }

    // 3. Background Mode (Foreground Service) & Wake-Word
    item {
      SectionCard(title = "Background Service & Voice Activation", icon = Icons.Default.RecordVoiceOver, accent = JarvisEmerald) {
        Text(
          text = "Status: ${backgroundStatus.statusDetail}",
          style = MaterialTheme.typography.labelLarge,
          color = when (backgroundStatus.state) {
            BackgroundServiceState.ACTIVE -> JarvisEmerald
            BackgroundServiceState.PAUSED -> JarvisAmber
            BackgroundServiceState.STOPPED -> MaterialTheme.colorScheme.onSurfaceVariant
          },
        )
        Spacer(Modifier.height(8.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = onStartBackgroundService,
            colors = ButtonDefaults.buttonColors(containerColor = JarvisEmerald, contentColor = JarvisVoid),
            modifier = Modifier
              .weight(1f)
              .testTag("bg_start_button"),
          ) {
            Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(if (backgroundStatus.state == BackgroundServiceState.PAUSED) "Resume" else "Start")
          }
          OutlinedButton(
            onClick = {
              if (backgroundStatus.state == BackgroundServiceState.PAUSED) onResumeBackgroundService()
              else onPauseBackgroundService()
            },
            enabled = backgroundStatus.state != BackgroundServiceState.STOPPED,
            modifier = Modifier
              .weight(1f)
              .testTag("bg_pause_button"),
          ) {
            Icon(Icons.Default.Pause, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(if (backgroundStatus.state == BackgroundServiceState.PAUSED) "Resume" else "Pause")
          }
          OutlinedButton(
            onClick = onStopBackgroundService,
            enabled = backgroundStatus.state != BackgroundServiceState.STOPPED,
            modifier = Modifier
              .weight(1f)
              .testTag("bg_stop_button"),
          ) {
            Icon(Icons.Default.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Stop")
          }
        }

        Spacer(Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Voice Responses (Android TTS)", style = MaterialTheme.typography.bodyLarge)
            Text("Speak assistant replies offline", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
          }
          Switch(
            checked = preferences.voiceResponsesEnabled,
            onCheckedChange = onSetVoiceResponses,
            modifier = Modifier.testTag("toggle_voice_responses"),
          )
        }

        Spacer(Modifier.height(8.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("User-Controlled Wake-Word Mode", style = MaterialTheme.typography.bodyLarge)
            Text(
              text = "Only listens when Foreground Service is active & unpaused (persistent notification shown).",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = preferences.wakeWordEnabled,
            onCheckedChange = onSetWakeWordEnabled,
            modifier = Modifier.testTag("toggle_wake_word"),
          )
        }

        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          OutlinedTextField(
            value = wakePhraseDraft,
            onValueChange = { wakePhraseDraft = it },
            label = { Text("Wake phrase") },
            singleLine = true,
            modifier = Modifier.weight(1f),
          )
          OutlinedButton(onClick = { onSetWakePhrase(wakePhraseDraft) }) {
            Text("Save")
          }
        }

        Spacer(Modifier.height(8.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          AssistantLanguage.entries.forEach { lang ->
            FilterChip(
              selected = preferences.language == lang,
              onClick = { onSelectLanguage(lang) },
              label = { Text("${lang.displayName} (${lang.nativeLabel})") },
            )
          }
        }
        TextButton(onClick = onOpenOfflineTtsInstaller) {
          Text("Install / Manage Offline Voice Packs in Android Settings")
        }
      }
    }

    // 4. Phone Control Permissions (Notification Reader & Accessibility)
    item {
      SectionCard(title = "Phone Control & Explicit Permissions", icon = Icons.Default.NotificationsActive, accent = JarvisAmber) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Notification Reader", style = MaterialTheme.typography.bodyLarge)
            Text(
              text = if (notificationAccessEnabled) "Enabled • Reading approved apps only" else "Disabled • Tap to grant Notification Access",
              style = MaterialTheme.typography.bodyMedium,
              color = if (notificationAccessEnabled) JarvisEmerald else JarvisAmber,
            )
          }
          OutlinedButton(
            onClick = onOpenNotificationSettings,
            modifier = Modifier.testTag("open_notif_access_button"),
          ) {
            Text(if (notificationAccessEnabled) "Manage" else "Enable")
          }
        }

        if (installedApps.isNotEmpty()) {
          Spacer(Modifier.height(8.dp))
          Text("Approved Apps for Notification Reading:", style = MaterialTheme.typography.labelLarge)
          installedApps.take(6).forEach { app ->
            val approved = app.packageName in preferences.approvedNotificationPackages
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(app.label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
              Switch(
                checked = approved,
                onCheckedChange = { onToggleApprovedAppPackage(app.packageName, it) },
              )
            }
          }
        }

        Spacer(Modifier.height(10.dp))
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text("Assistive Accessibility Service", style = MaterialTheme.typography.bodyLarge)
            Text(
              text = if (accessibilityEnabled) "Connected • User-initiated screen read & navigation only" else "Disabled (Optional) • Never clicks ads or CAPTCHAs",
              style = MaterialTheme.typography.bodyMedium,
              color = if (accessibilityEnabled) JarvisEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          OutlinedButton(
            onClick = onOpenAccessibilitySettings,
            modifier = Modifier.testTag("open_accessibility_button"),
          ) {
            Icon(Icons.Default.AccessibilityNew, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(if (accessibilityEnabled) "Settings" else "Grant")
          }
        }
        if (accessibilityEnabled) {
          Spacer(Modifier.height(6.dp))
          OutlinedButton(onClick = onReadScreenAccessibility) {
            Text("Test Read Current Screen Summary")
          }
        }
      }
    }

    // 5. Offline Requirements & Data Privacy
    item {
      SectionCard(title = "Offline Verification & Data Control", icon = Icons.Default.CloudOff, accent = JarvisCyan) {
        Text(
          text = "• Core AI, speech, TTS, Room memory, notes, reminders, and app launch run 100% offline.\n" +
            "• Only optional steps requiring internet: (1) opt-in .litertlm model download (you can import locally offline instead), and (2) Android system offline STT/TTS language pack installation if not pre-installed.\n" +
            "• Current radio status: ${if (isDeviceOnline) "Network connected (unused by Jarvis core)" else "Air-gapped offline"}.",
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
          onClick = { showClearConfirm = true },
          border = BorderStroke(1.dp, JarvisCrimson.copy(alpha = 0.6f)),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("clear_local_data_button"),
        ) {
          Text("Delete All Local Conversations, Notes & Tasks", color = JarvisCrimson)
        }
      }
    }

    item { Spacer(Modifier.height(24.dp)) }
  }

  pendingDownloadSpec?.let { spec ->
    AlertDialog(
      onDismissRequest = { pendingDownloadSpec = null },
      title = { Text("Confirm Model Download") },
      text = {
        Text(
          "Download ${spec.displayName} (~${spec.approxSizeMb} MB, ${spec.quantization}) from Hugging Face litert-community?\n\n" +
            "This is the only optional step that uses internet. Once saved, Jarvis runs 100% offline."
        )
      },
      confirmButton = {
        Button(
          onClick = {
            onStartOptInDownload(spec)
            pendingDownloadSpec = null
          },
          colors = ButtonDefaults.buttonColors(containerColor = JarvisCyan, contentColor = JarvisVoid),
        ) {
          Text("Download Now")
        }
      },
      dismissButton = {
        TextButton(onClick = { pendingDownloadSpec = null }) { Text("Cancel") }
      },
    )
  }

  if (showClearConfirm) {
    AlertDialog(
      onDismissRequest = { showClearConfirm = false },
      title = { Text("Delete All Local Data?") },
      text = { Text("This permanently deletes your offline chat history, notes, reminders, tasks, and memories from this device.") },
      confirmButton = {
        Button(
          onClick = {
            onClearAllData()
            showClearConfirm = false
          },
          colors = ButtonDefaults.buttonColors(containerColor = JarvisCrimson),
        ) { Text("Delete All") }
      },
      dismissButton = {
        TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
      },
    )
  }
}

@Composable
private fun SectionCard(
  title: String,
  icon: androidx.compose.ui.graphics.vector.ImageVector,
  accent: androidx.compose.ui.graphics.Color,
  content: @Composable () -> Unit,
) {
  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = JarvisSurfaceElevated),
    border = BorderStroke(1.dp, JarvisBorder),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(14.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(20.dp))
        Text(title, style = MaterialTheme.typography.titleMedium, color = accent)
      }
      Spacer(Modifier.height(10.dp))
      content()
    }
  }
}
