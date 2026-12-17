package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.JarvisViewModel
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TasksScreen
import com.example.ui.theme.JarvisAiTheme
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisNavy
import com.example.ui.theme.JarvisVoid
import kotlinx.serialization.Serializable

@Serializable object ChatRoute

@Serializable object TasksRoute

@Serializable object SettingsRoute

private data class NavTabItem<T : Any>(
  val route: T,
  val label: String,
  val icon: ImageVector,
  val testTag: String,
)

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      JarvisAiTheme {
        JarvisAppShell()
      }
    }
  }
}

@Composable
fun JarvisAppShell(viewModel: JarvisViewModel = viewModel()) {
  val context = LocalContext.current
  val navController = rememberNavController()
  val snackbarHostState = remember { SnackbarHostState() }

  val preferences by viewModel.preferences.collectAsStateWithLifecycle()
  val messages by viewModel.messages.collectAsStateWithLifecycle()
  val notes by viewModel.notes.collectAsStateWithLifecycle()
  val reminders by viewModel.reminders.collectAsStateWithLifecycle()
  val tasks by viewModel.tasks.collectAsStateWithLifecycle()
  val memories by viewModel.memories.collectAsStateWithLifecycle()
  val capturedNotifications by viewModel.capturedNotifications.collectAsStateWithLifecycle()
  val llmState by viewModel.llmState.collectAsStateWithLifecycle()
  val streamingReply by viewModel.streamingReply.collectAsStateWithLifecycle()
  val isThinking by viewModel.isThinking.collectAsStateWithLifecycle()
  val voiceStatus by viewModel.voiceStatus.collectAsStateWithLifecycle()
  val backgroundStatus by viewModel.backgroundServiceStatus.collectAsStateWithLifecycle()
  val hardwareProfile by viewModel.hardwareProfile.collectAsStateWithLifecycle()
  val installedModels by viewModel.installedModels.collectAsStateWithLifecycle()
  val modelTransferState by viewModel.modelTransferState.collectAsStateWithLifecycle()
  val isDeviceOnline by viewModel.isNetworkOnline.collectAsStateWithLifecycle()
  val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
  val notificationAccessEnabled by viewModel.notificationAccessEnabled.collectAsStateWithLifecycle()
  val accessibilityConnected by viewModel.accessibilityConnected.collectAsStateWithLifecycle()
  val accessibilitySystem by viewModel.accessibilityEnabledSystem.collectAsStateWithLifecycle()
  val statusBanner by viewModel.statusBanner.collectAsStateWithLifecycle()

  val micPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { granted ->
    if (granted) {
      viewModel.toggleVoiceInput()
    }
  }

  val notifPermissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestPermission(),
  ) { _ ->
    viewModel.startBackgroundService()
  }

  val modelFilePickerLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument(),
  ) { uri ->
    uri?.let { viewModel.importLocalModel(it) }
  }

  LaunchedEffect(statusBanner) {
    val banner = statusBanner
    if (!banner.isNullOrBlank()) {
      snackbarHostState.showSnackbar(banner)
      viewModel.clearStatusBanner()
    }
  }

  val navTabs = remember {
    listOf(
      NavTabItem(ChatRoute, "Jarvis", Icons.Default.AutoAwesome, "nav_tab_chat"),
      NavTabItem(TasksRoute, "Tasks", Icons.Default.TaskAlt, "nav_tab_tasks"),
      NavTabItem(SettingsRoute, "Settings", Icons.Default.Settings, "nav_tab_settings"),
    )
  }

  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentDestination = backStackEntry?.destination

  val navigateToTab: (Any) -> Unit = { route ->
    navController.navigate(route) {
      popUpTo(navController.graph.findStartDestination().id) { saveState = true }
      launchSingleTop = true
      restoreState = true
    }
  }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 600.dp

    Scaffold(
      containerColor = JarvisVoid,
      contentWindowInsets = WindowInsets.safeDrawing,
      snackbarHost = { SnackbarHost(snackbarHostState) },
      bottomBar = {
        if (!useRail) {
          NavigationBar(containerColor = JarvisNavy) {
            navTabs.forEach { tab ->
              val selected = currentDestination?.hasRoute(tab.route::class) == true
              NavigationBarItem(
                selected = selected,
                onClick = { navigateToTab(tab.route) },
                icon = { Icon(tab.icon, contentDescription = tab.label) },
                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag(tab.testTag),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
      ) {
        if (useRail) {
          NavigationRail(containerColor = JarvisNavy) {
            navTabs.forEach { tab ->
              val selected = currentDestination?.hasRoute(tab.route::class) == true
              NavigationRailItem(
                selected = selected,
                onClick = { navigateToTab(tab.route) },
                icon = { Icon(tab.icon, contentDescription = tab.label) },
                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.testTag(tab.testTag),
              )
            }
          }
        }

        Box(
          modifier = Modifier.fillMaxSize(),
          contentAlignment = Alignment.TopCenter,
        ) {
          NavHost(
            navController = navController,
            startDestination = ChatRoute,
            modifier = Modifier
              .fillMaxSize()
              .widthIn(max = 840.dp),
          ) {
            composable<ChatRoute> {
              ChatScreen(
                preferences = preferences,
                messages = messages,
                llmState = llmState,
                streamingReply = streamingReply,
                isThinking = isThinking,
                voiceStatus = voiceStatus,
                isDeviceOnline = isDeviceOnline,
                onSendMessage = viewModel::sendMessage,
                onToggleVoiceInput = {
                  val hasMic = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO,
                  ) == PackageManager.PERMISSION_GRANTED
                  if (hasMic) {
                    viewModel.toggleVoiceInput()
                  } else {
                    micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                  }
                },
                onStopVoiceOutput = viewModel::stopVoiceOutput,
                onCancelInference = viewModel::cancelInference,
                onSelectLanguage = viewModel::setLanguage,
                onConfirmAction = viewModel::confirmAction,
                onDeclineAction = viewModel::declineAction,
                onNavigateToModelSetup = { navigateToTab(SettingsRoute) },
                onDismissSetupBanner = viewModel::dismissSetupBanner,
              )
            }

            composable<TasksRoute> {
              TasksScreen(
                tasks = tasks,
                notes = notes,
                reminders = reminders,
                memories = memories,
                capturedNotifications = capturedNotifications,
                onAddTask = viewModel::addSmartTask,
                onToggleTask = viewModel::toggleTaskCompleted,
                onDeleteTask = viewModel::deleteTask,
                onAddNote = viewModel::addNote,
                onDeleteNote = viewModel::deleteNote,
                onAddReminder = viewModel::addReminder,
                onToggleReminder = viewModel::toggleReminderCompleted,
                onDeleteReminder = viewModel::deleteReminder,
                onAddMemory = viewModel::addMemoryFact,
                onDeleteMemory = viewModel::deleteMemoryFact,
                onDeleteNotification = viewModel::deleteCapturedNotification,
              )
            }

            composable<SettingsRoute> {
              LaunchedEffect(Unit) { viewModel.refreshSystemSnapshot() }
              SettingsScreen(
                preferences = preferences,
                hardwareProfile = hardwareProfile,
                installedModels = installedModels,
                llmState = llmState,
                modelTransferState = modelTransferState,
                backgroundStatus = backgroundStatus,
                notificationAccessEnabled = notificationAccessEnabled,
                accessibilityEnabled = accessibilityConnected || accessibilitySystem,
                installedApps = installedApps,
                isDeviceOnline = isDeviceOnline,
                onSelectLanguage = viewModel::setLanguage,
                onSetVoiceResponses = viewModel::setVoiceResponsesEnabled,
                onSetWakeWordEnabled = { enabled ->
                  if (enabled) {
                    val hasMic = ContextCompat.checkSelfPermission(
                      context,
                      Manifest.permission.RECORD_AUDIO,
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!hasMic) {
                      micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                  }
                  viewModel.setWakeWordEnabled(enabled)
                },
                onSetWakePhrase = viewModel::setWakePhrase,
                onSetBackend = viewModel::setBackend,
                onPickLocalModelFile = {
                  modelFilePickerLauncher.launch(arrayOf("*/*"))
                },
                onStartOptInDownload = viewModel::startOptInDownload,
                onCancelTransfer = viewModel::cancelModelTransfer,
                onLoadModel = viewModel::loadModel,
                onUnloadModel = viewModel::unloadModel,
                onDeleteModel = viewModel::deleteModel,
                onStartBackgroundService = {
                  if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val hasNotif = ContextCompat.checkSelfPermission(
                      context,
                      Manifest.permission.POST_NOTIFICATIONS,
                    ) == PackageManager.PERMISSION_GRANTED
                    if (!hasNotif) {
                      notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                      viewModel.startBackgroundService()
                    }
                  } else {
                    viewModel.startBackgroundService()
                  }
                },
                onPauseBackgroundService = viewModel::pauseBackgroundService,
                onResumeBackgroundService = viewModel::resumeBackgroundService,
                onStopBackgroundService = viewModel::stopBackgroundService,
                onOpenNotificationSettings = viewModel::openNotificationAccessSettings,
                onToggleApprovedAppPackage = viewModel::toggleApprovedNotificationPackage,
                onOpenAccessibilitySettings = viewModel::openAccessibilitySettings,
                onReadScreenAccessibility = viewModel::readScreenViaAccessibility,
                onOpenOfflineTtsInstaller = viewModel::openOfflineTtsInstaller,
                onRefreshDiagnostics = viewModel::refreshSystemSnapshot,
                onClearAllData = viewModel::clearAllLocalData,
              )
            }
          }
        }
      }
    }
  }
}
