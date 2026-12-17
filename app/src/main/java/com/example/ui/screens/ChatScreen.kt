package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.LlmEngineState
import com.example.ai.LlmStatus
import com.example.data.db.ActionStatus
import com.example.data.db.ChatMessageEntity
import com.example.data.db.EngineSource
import com.example.data.db.MessageRole
import com.example.data.db.ProposedAction
import com.example.data.repo.AssistantLanguage
import com.example.data.repo.JarvisPreferences
import com.example.ui.components.JarvisArcOrb
import com.example.ui.components.OfflineStatusPill
import com.example.ui.components.VoiceWaveformVisualizer
import com.example.ui.theme.JarvisAmber
import com.example.ui.theme.JarvisAzure
import com.example.ui.theme.JarvisBorder
import com.example.ui.theme.JarvisCrimson
import com.example.ui.theme.JarvisCyan
import com.example.ui.theme.JarvisEmerald
import com.example.ui.theme.JarvisNavy
import com.example.ui.theme.JarvisSurfaceBright
import com.example.ui.theme.JarvisSurfaceElevated
import com.example.ui.theme.JarvisVoid
import com.example.voice.VoiceState
import com.example.voice.VoiceUiStatus
import kotlinx.serialization.json.Json

private val actionJsonParser = Json { ignoreUnknownKeys = true }

@Composable
fun ChatScreen(
  preferences: JarvisPreferences,
  messages: List<ChatMessageEntity>,
  llmState: LlmEngineState,
  streamingReply: String?,
  isThinking: Boolean,
  voiceStatus: VoiceUiStatus,
  isDeviceOnline: Boolean,
  onSendMessage: (String) -> Unit,
  onToggleVoiceInput: () -> Unit,
  onStopVoiceOutput: () -> Unit,
  onCancelInference: () -> Unit,
  onSelectLanguage: (AssistantLanguage) -> Unit,
  onConfirmAction: (ChatMessageEntity) -> Unit,
  onDeclineAction: (ChatMessageEntity) -> Unit,
  onNavigateToModelSetup: () -> Unit,
  onDismissSetupBanner: () -> Unit,
  modifier: Modifier = Modifier,
) {
  var inputText by remember { mutableStateOf("") }
  val listState = rememberLazyListState()

  LaunchedEffect(messages.size, streamingReply) {
    if (messages.isNotEmpty() || streamingReply != null) {
      val target = (messages.size + if (streamingReply != null) 1 else 0) - 1
      if (target >= 0) {
        listState.animateScrollToItem(target)
      }
    }
  }

  Column(
    modifier = modifier
      .fillMaxSize()
      .background(
        Brush.verticalGradient(
          colors = listOf(JarvisVoid, JarvisNavy.copy(alpha = 0.72f), JarvisVoid)
        )
      ),
  ) {
    // Top HUD Status Bar
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 10.dp),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      OfflineStatusPill(isDeviceOnline = isDeviceOnline)

      Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        AssistantLanguage.entries.forEach { lang ->
          val selected = lang == preferences.language
          FilterChip(
            selected = selected,
            onClick = { onSelectLanguage(lang) },
            label = {
              Text(
                text = lang.nativeLabel,
                style = MaterialTheme.typography.labelSmall,
              )
            },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = JarvisCyan.copy(alpha = 0.2f),
              selectedLabelColor = JarvisCyan,
            ),
            modifier = Modifier.testTag("lang_chip_${lang.code}"),
          )
        }
      }
    }

    // Hero Arc-Reactor Orb & Live Waveform Card
    Card(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp),
      shape = MaterialTheme.shapes.large,
      colors = CardDefaults.cardColors(containerColor = JarvisSurfaceElevated.copy(alpha = 0.92f)),
      border = BorderStroke(1.dp, JarvisBorder),
    ) {
      Box(modifier = Modifier.fillMaxWidth()) {
        Image(
          painter = painterResource(id = R.drawable.img_jarvis_hud_bg_1797498939815),
          contentDescription = null,
          contentScale = ContentScale.Crop,
          modifier = Modifier
            .matchParentSize()
            .alpha(0.16f),
        )
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(14.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp),
          ) {
            JarvisArcOrb(
              voiceState = voiceStatus.voiceState,
              isThinking = isThinking,
              rmsLevel = voiceStatus.rmsLevel,
              orbSize = 86.dp,
            )

            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "J.A.R.V.I.S",
                style = MaterialTheme.typography.titleLarge,
                color = JarvisCyan,
              )
              Spacer(modifier = Modifier.height(2.dp))
              val statusLabel = when {
                voiceStatus.voiceState == VoiceState.LISTENING -> "Listening (Offline STT)..."
                voiceStatus.voiceState == VoiceState.SPEAKING -> "Speaking locally..."
                isThinking -> "Processing on-device..."
                llmState.status == LlmStatus.LOADING -> "Initializing LiteRT-LM weights..."
                llmState.status == LlmStatus.READY -> "${llmState.loadedModelName} • ${llmState.activeBackend.id}"
                else -> "Local Command Brain Ready"
              }
              Text(
                text = statusLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )

              if (voiceStatus.partialTranscript.isNotBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                  text = "\"${voiceStatus.partialTranscript}\"",
                  style = MaterialTheme.typography.labelMedium,
                  color = JarvisEmerald,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }

            if (voiceStatus.voiceState == VoiceState.SPEAKING) {
              IconButton(
                onClick = onStopVoiceOutput,
                modifier = Modifier.testTag("stop_tts_button"),
              ) {
                Icon(
                  imageVector = Icons.Default.VolumeOff,
                  contentDescription = "Stop speaking",
                  tint = JarvisAmber,
                )
              }
            } else if (llmState.status == LlmStatus.GENERATING) {
              IconButton(
                onClick = onCancelInference,
                modifier = Modifier.testTag("cancel_inference_button"),
              ) {
                Icon(
                  imageVector = Icons.Default.Stop,
                  contentDescription = "Stop generation",
                  tint = JarvisCrimson,
                )
              }
            }
          }

          Spacer(modifier = Modifier.height(10.dp))
          VoiceWaveformVisualizer(
            voiceState = voiceStatus.voiceState,
            rmsLevel = voiceStatus.rmsLevel,
            isThinking = isThinking,
          )
        }
      }
    }

    // Optional First-Launch Model Setup Banner (Never auto-downloads)
    AnimatedVisibility(
      visible = llmState.status == LlmStatus.UNLOADED && !preferences.setupDismissed,
    ) {
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 8.dp),
        shape = MaterialTheme.shapes.medium,
        color = JarvisSurfaceBright,
        border = BorderStroke(1.dp, JarvisCyan.copy(alpha = 0.4f)),
      ) {
        Row(
          modifier = Modifier.padding(12.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Icon(
            imageVector = Icons.Default.Memory,
            contentDescription = "Local model setup",
            tint = JarvisCyan,
          )
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Install a Local LiteRT-LM Model",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
              text = "Import a .litertlm file offline or opt in to download Qwen3 / Gemma.",
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          TextButton(
            onClick = onNavigateToModelSetup,
            modifier = Modifier.testTag("banner_setup_model_button"),
          ) {
            Text("Setup")
          }
          IconButton(
            onClick = onDismissSetupBanner,
            modifier = Modifier.testTag("dismiss_setup_banner_button"),
          ) {
            Icon(
              imageVector = Icons.Default.Close,
              contentDescription = "Dismiss setup banner",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(18.dp),
            )
          }
        }
      }
    }

    // Voice Error Hint
    voiceStatus.lastError?.let { err ->
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = MaterialTheme.shapes.small,
        color = JarvisCrimson.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, JarvisCrimson.copy(alpha = 0.5f)),
      ) {
        Text(
          text = err,
          style = MaterialTheme.typography.bodyMedium,
          color = JarvisCrimson,
          modifier = Modifier.padding(10.dp),
        )
      }
    }

    // Chat Message Feed
    LazyColumn(
      state = listState,
      modifier = Modifier
        .weight(1f)
        .fillMaxWidth()
        .testTag("chat_message_list"),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      if (messages.isEmpty() && streamingReply == null) {
        item {
          EmptyChatStarterCard(onQuickPrompt = onSendMessage)
        }
      }

      items(messages, key = { it.id }) { msg ->
        ChatBubbleItem(
          message = msg,
          onConfirmAction = { onConfirmAction(msg) },
          onDeclineAction = { onDeclineAction(msg) },
        )
      }

      if (streamingReply != null) {
        item {
          StreamingAssistantBubble(text = streamingReply.ifBlank { "..." })
        }
      }
    }

    // Quick Action Command Chips
    val quickPrompts = remember(preferences.language) {
      when (preferences.language) {
        AssistantLanguage.ENGLISH -> listOf(
          "Device status",
          "Remind me to hydrate in 15 min",
          "Note: Check daily summary",
          "Add task Daily Check-in",
          "Read notifications",
        )
        AssistantLanguage.HINDI -> listOf(
          "Device status",
          "15 मिनट में पानी पीने की याद दिलाओ",
          "नोट लिखो आज के काम",
          "टास्क जोड़ो Daily Check-in",
          "नोटिफिकेशन पढ़ो",
        )
        AssistantLanguage.BENGALI -> listOf(
          "Device status",
          "১৫ মিনিট পর জল খাওয়ার কথা মনে করিয়ে দিও",
          "নোট লেখো আজকের পরিকল্পনা",
          "টাস্ক যোগ করো Daily Check-in",
          "নোটিফিকেশন পড়ো",
        )
      }
    }

    LazyRow(
      contentPadding = PaddingValues(horizontal = 16.dp),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      items(quickPrompts) { prompt ->
        AssistChip(
          onClick = { onSendMessage(prompt) },
          label = { Text(prompt, style = MaterialTheme.typography.labelSmall) },
          leadingIcon = {
            Icon(
              imageVector = Icons.Default.Bolt,
              contentDescription = null,
              tint = JarvisCyan,
              modifier = Modifier.size(16.dp),
            )
          },
          colors = AssistChipDefaults.assistChipColors(
            containerColor = JarvisSurfaceElevated,
            labelColor = MaterialTheme.colorScheme.onSurface,
          ),
        )
      }
    }

    Spacer(modifier = Modifier.height(6.dp))

    // Bottom Input & Voice Bar
    Surface(
      color = JarvisNavy,
      tonalElevation = 4.dp,
      border = BorderStroke(1.dp, JarvisBorder),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = inputText,
          onValueChange = { inputText = it },
          placeholder = {
            Text(
              text = when (preferences.language) {
                AssistantLanguage.ENGLISH -> "Command or ask Jarvis offline..."
                AssistantLanguage.HINDI -> "Jarvis को ऑफ़लाइन कमांड दें..."
                AssistantLanguage.BENGALI -> "Jarvis-কে অফলাইনে কমান্ড দিন..."
              },
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          },
          singleLine = true,
          keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
          keyboardActions = KeyboardActions(
            onSend = {
              if (inputText.isNotBlank() && !isThinking) {
                onSendMessage(inputText)
                inputText = ""
              }
            }
          ),
          colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = JarvisCyan,
            unfocusedBorderColor = JarvisBorder,
            focusedContainerColor = JarvisVoid,
            unfocusedContainerColor = JarvisVoid,
          ),
          shape = RoundedCornerShape(24.dp),
          modifier = Modifier
            .weight(1f)
            .testTag("chat_input_field"),
        )

        IconButton(
          onClick = {
            if (inputText.isNotBlank() && !isThinking) {
              onSendMessage(inputText)
              inputText = ""
            }
          },
          enabled = inputText.isNotBlank() && !isThinking,
          modifier = Modifier
            .clip(CircleShape)
            .background(
              if (inputText.isNotBlank() && !isThinking) JarvisCyan.copy(alpha = 0.2f)
              else JarvisSurfaceElevated
            )
            .testTag("send_message_button"),
        ) {
          Icon(
            imageVector = Icons.AutoMirrored.Filled.Send,
            contentDescription = "Send command",
            tint = if (inputText.isNotBlank() && !isThinking) JarvisCyan else MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }

        val isListening = voiceStatus.voiceState == VoiceState.LISTENING
        FloatingActionButton(
          onClick = onToggleVoiceInput,
          containerColor = if (isListening) JarvisCrimson else JarvisCyan,
          contentColor = JarvisVoid,
          shape = CircleShape,
          modifier = Modifier
            .size(50.dp)
            .testTag("voice_mic_fab"),
        ) {
          Icon(
            imageVector = if (isListening) Icons.Default.Stop else Icons.Default.Mic,
            contentDescription = if (isListening) "Stop voice input" else "Start offline voice input",
          )
        }
      }
    }
  }
}

@Composable
private fun EmptyChatStarterCard(onQuickPrompt: (String) -> Unit) {
  Card(
    shape = MaterialTheme.shapes.large,
    colors = CardDefaults.cardColors(containerColor = JarvisSurfaceElevated.copy(alpha = 0.85f)),
    border = BorderStroke(1.dp, JarvisBorder),
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Text(
        text = "100% On-Device Personal Assistant",
        style = MaterialTheme.typography.titleMedium,
        color = JarvisCyan,
      )
      Text(
        text = "Speak or type in English, Hindi, or Bengali. Open apps, save notes, set offline alarms, track legitimate tasks, and chat with local LiteRT-LM models—zero cloud dependency.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
          onClick = { onQuickPrompt("Device status") },
          border = BorderStroke(1.dp, JarvisCyan.copy(alpha = 0.5f)),
        ) {
          Text("Run Diagnostics")
        }
      }
    }
  }
}

@Composable
private fun ChatBubbleItem(
  message: ChatMessageEntity,
  onConfirmAction: () -> Unit,
  onDeclineAction: () -> Unit,
) {
  val isUser = message.role == MessageRole.USER.name
  val isSystem = message.role == MessageRole.SYSTEM.name

  val parsedAction = remember(message.proposedActionJson) {
    message.proposedActionJson?.let { raw ->
      runCatching { actionJsonParser.decodeFromString<ProposedAction>(raw) }.getOrNull()
    }
  }

  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
  ) {
    Surface(
      shape = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomStart = if (isUser) 18.dp else 4.dp,
        bottomEnd = if (isUser) 4.dp else 18.dp,
      ),
      color = when {
        isUser -> JarvisCyan.copy(alpha = 0.16f)
        isSystem -> JarvisEmerald.copy(alpha = 0.12f)
        else -> JarvisSurfaceElevated
      },
      border = BorderStroke(
        1.dp,
        when {
          isUser -> JarvisCyan.copy(alpha = 0.45f)
          isSystem -> JarvisEmerald.copy(alpha = 0.4f)
          else -> JarvisBorder
        },
      ),
      modifier = Modifier.widthIn(max = 320.dp),
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (!isUser) {
          val badgeText = when (message.engineSource) {
            EngineSource.LITERT_LM.name -> "LITERT-LM • ON-DEVICE"
            EngineSource.COMMAND_BRAIN.name -> "COMMAND BRAIN • OFFLINE"
            else -> "SYSTEM EXECUTION"
          }
          Text(
            text = badgeText,
            style = MaterialTheme.typography.labelSmall,
            color = if (isSystem) JarvisEmerald else JarvisAzure,
          )
        }

        Text(
          text = message.content,
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )

        if (parsedAction != null) {
          ActionConfirmationBox(
            action = parsedAction,
            status = runCatching { ActionStatus.valueOf(message.actionStatus) }.getOrDefault(ActionStatus.NONE),
            onConfirm = onConfirmAction,
            onDecline = onDeclineAction,
          )
        }
      }
    }
  }
}

@Composable
private fun ActionConfirmationBox(
  action: ProposedAction,
  status: ActionStatus,
  onConfirm: () -> Unit,
  onDecline: () -> Unit,
) {
  val borderTint = when (status) {
    ActionStatus.BLOCKED -> JarvisCrimson
    ActionStatus.EXECUTED -> JarvisEmerald
    ActionStatus.DECLINED -> MaterialTheme.colorScheme.outline
    else -> JarvisAmber
  }

  Surface(
    shape = RoundedCornerShape(12.dp),
    color = JarvisVoid.copy(alpha = 0.7f),
    border = BorderStroke(1.dp, borderTint.copy(alpha = 0.6f)),
    modifier = Modifier
      .fillMaxWidth()
      .padding(top = 4.dp),
  ) {
    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(
          imageVector = Icons.Default.Shield,
          contentDescription = null,
          tint = borderTint,
          modifier = Modifier.size(16.dp),
        )
        Text(
          text = action.title,
          style = MaterialTheme.typography.labelLarge,
          color = borderTint,
        )
      }
      Text(
        text = action.summary,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      when (status) {
        ActionStatus.PENDING -> {
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
              onClick = onConfirm,
              colors = ButtonDefaults.buttonColors(containerColor = JarvisCyan, contentColor = JarvisVoid),
              modifier = Modifier
                .weight(1f)
                .testTag("confirm_action_button"),
            ) {
              Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("Confirm")
            }
            OutlinedButton(
              onClick = onDecline,
              modifier = Modifier
                .weight(1f)
                .testTag("decline_action_button"),
            ) {
              Text("Decline")
            }
          }
        }
        ActionStatus.EXECUTED -> {
          Text(
            text = "Confirmed & Executed",
            style = MaterialTheme.typography.labelSmall,
            color = JarvisEmerald,
          )
        }
        ActionStatus.DECLINED -> {
          Text(
            text = "Declined",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
        ActionStatus.BLOCKED -> {
          Text(
            text = "Blocked by Safety & Play Policy",
            style = MaterialTheme.typography.labelSmall,
            color = JarvisCrimson,
          )
        }
        ActionStatus.NONE -> {}
      }
    }
  }
}

@Composable
private fun StreamingAssistantBubble(text: String) {
  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
    Surface(
      shape = RoundedCornerShape(18.dp),
      color = JarvisSurfaceElevated,
      border = BorderStroke(1.dp, JarvisCyan.copy(alpha = 0.55f)),
      modifier = Modifier.widthIn(max = 320.dp),
    ) {
      Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
          text = "LITERT-LM • STREAMING",
          style = MaterialTheme.typography.labelSmall,
          color = JarvisCyan,
        )
        Text(
          text = text,
          style = MaterialTheme.typography.bodyLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
      }
    }
  }
}
