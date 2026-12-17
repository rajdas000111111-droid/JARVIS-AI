package com.example.ai

import android.content.Context
import com.example.data.db.MemoryFactEntity
import com.example.data.repo.AssistantLanguage
import com.example.data.repo.InferenceBackendOption
import com.example.device.DeviceProfiler
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.Conversation
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.SamplerConfig
import java.io.File
import java.util.concurrent.Executors
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

enum class LlmStatus {
  UNLOADED,
  LOADING,
  READY,
  GENERATING,
  ERROR,
}

data class LlmEngineState(
  val status: LlmStatus = LlmStatus.UNLOADED,
  val loadedModelPath: String? = null,
  val loadedModelName: String? = null,
  val activeBackend: InferenceBackendOption = InferenceBackendOption.CPU,
  val errorMessage: String? = null,
)

class LiteRtLmEngineManager(
  private val context: Context,
  private val deviceProfiler: DeviceProfiler,
) {
  // Single-thread background executor owning Engine & Conversation lifecycle per LiteRT-LM guidance
  private val executor = Executors.newSingleThreadExecutor { runnable ->
    Thread(runnable, "jarvis-litertlm-engine").apply { isDaemon = true }
  }
  private val engineDispatcher = executor.asCoroutineDispatcher()
  private val engineScope = CoroutineScope(SupervisorJob() + engineDispatcher)
  private val mutex = Mutex()

  private var engine: Engine? = null
  private var conversation: Conversation? = null

  private val _state = MutableStateFlow(LlmEngineState())
  val state: StateFlow<LlmEngineState> = _state.asStateFlow()

  @Volatile private var isStreamingActive = false

  fun isReady(): Boolean = _state.value.status == LlmStatus.READY && engine != null && conversation != null

  suspend fun loadModel(
    modelPath: String,
    modelDisplayName: String,
    preferredBackend: InferenceBackendOption,
    language: AssistantLanguage,
    userName: String,
    memories: List<MemoryFactEntity>,
  ): Result<Unit> = withContext(engineDispatcher) {
    mutex.withLock {
      val file = File(modelPath)
      if (!file.exists() || file.length() < 1_000_000L) {
        val msg = "Model file not found at $modelPath"
        _state.value = LlmEngineState(status = LlmStatus.ERROR, errorMessage = msg)
        return@withLock Result.failure(IllegalStateException(msg))
      }

      val hw = deviceProfiler.inspectHardware()
      if (hw.availableRamMb < 450L) {
        val msg = "Low free RAM (${hw.availableRamMb} MB available). Close background apps before loading the neural model."
        _state.value = LlmEngineState(status = LlmStatus.ERROR, errorMessage = msg)
        return@withLock Result.failure(IllegalStateException(msg))
      }

      if (engine?.engineConfig?.modelPath == modelPath && _state.value.status == LlmStatus.READY) {
        return@withLock Result.success(Unit)
      }

      releaseInternal()
      _state.value = LlmEngineState(
        status = LlmStatus.LOADING,
        loadedModelPath = modelPath,
        loadedModelName = modelDisplayName,
        activeBackend = preferredBackend,
      )

      val systemPrompt = buildSystemInstruction(language, userName, memories)

      // Try preferred backend, falling back cleanly to CPU if GPU fails on this device
      val attempts = if (preferredBackend == InferenceBackendOption.GPU) {
        listOf(InferenceBackendOption.GPU to Backend.GPU(), InferenceBackendOption.CPU to Backend.CPU())
      } else {
        listOf(InferenceBackendOption.CPU to Backend.CPU())
      }

      var lastError: Exception? = null
      for ((option, backendObj) in attempts) {
        try {
          val config = EngineConfig(
            modelPath = modelPath,
            backend = backendObj,
            cacheDir = context.cacheDir.path,
          )
          val newEngine = Engine(config)
          newEngine.initialize()
          val newConversation = newEngine.createConversation(
            ConversationConfig(
              systemInstruction = Contents.of(systemPrompt),
              samplerConfig = SamplerConfig(topK = 20, topP = 0.92, temperature = 0.7),
            )
          )
          engine = newEngine
          conversation = newConversation
          _state.value = LlmEngineState(
            status = LlmStatus.READY,
            loadedModelPath = modelPath,
            loadedModelName = modelDisplayName,
            activeBackend = option,
          )
          return@withLock Result.success(Unit)
        } catch (e: Exception) {
          lastError = e
          runCatching { conversation?.close() }
          conversation = null
          // Only close engine if initialize succeeded; if initialize threw, never call close()
          engine = null
        }
      }

      val errMsg = lastError?.message ?: "Failed to initialize LiteRT-LM model."
      _state.value = LlmEngineState(status = LlmStatus.ERROR, errorMessage = errMsg)
      Result.failure(lastError ?: IllegalStateException(errMsg))
    }
  }

  suspend fun generateStreamingReply(
    prompt: String,
    onChunk: (accumulatedText: String) -> Unit,
  ): Result<String> = withContext(engineDispatcher) {
    val activeConv = conversation
    if (activeConv == null || _state.value.status != LlmStatus.READY) {
      return@withContext Result.failure(IllegalStateException("LiteRT-LM engine is not loaded."))
    }

    _state.update { it.copy(status = LlmStatus.GENERATING, errorMessage = null) }
    isStreamingActive = true
    val builder = StringBuilder()

    return@withContext try {
      activeConv.sendMessageAsync(prompt).collect { message ->
        builder.append(message.toString())
        onChunk(builder.toString())
      }
      Result.success(builder.toString().trim())
    } catch (e: CancellationException) {
      runCatching { activeConv.cancelProcess() }
      throw e
    } catch (e: Exception) {
      _state.update { it.copy(errorMessage = e.message) }
      Result.failure(e)
    } finally {
      isStreamingActive = false
      _state.update { current ->
        if (current.status == LlmStatus.GENERATING && engine != null) {
          current.copy(status = LlmStatus.READY)
        } else {
          current
        }
      }
    }
  }

  suspend fun resetConversation(
    language: AssistantLanguage,
    userName: String,
    memories: List<MemoryFactEntity>,
  ) = withContext(engineDispatcher) {
    mutex.withLock {
      val currentEngine = engine ?: return@withLock
      while (isStreamingActive) {
        runCatching { conversation?.cancelProcess() }
        delay(50)
      }
      runCatching { conversation?.close() }
      conversation = currentEngine.createConversation(
        ConversationConfig(
          systemInstruction = Contents.of(buildSystemInstruction(language, userName, memories)),
          samplerConfig = SamplerConfig(topK = 20, topP = 0.92, temperature = 0.7),
        )
      )
    }
  }

  fun cancelGeneration() {
    engineScope.launch {
      if (isStreamingActive) {
        runCatching { conversation?.cancelProcess() }
      }
    }
  }

  suspend fun unload() = withContext(engineDispatcher) {
    mutex.withLock {
      releaseInternal()
    }
  }

  private suspend fun releaseInternal() {
    _state.update { it.copy(status = LlmStatus.UNLOADED) }
    while (isStreamingActive) {
      runCatching { conversation?.cancelProcess() }
      delay(100)
    }
    runCatching { conversation?.close() }
    conversation = null
    runCatching { engine?.close() }
    engine = null
    _state.value = LlmEngineState(status = LlmStatus.UNLOADED)
  }

  fun shutdown() {
    engineScope.launch {
      mutex.withLock { releaseInternal() }
      executor.shutdown()
    }.invokeOnCompletion {
      engineScope.cancel()
    }
  }

  private fun buildSystemInstruction(
    language: AssistantLanguage,
    userName: String,
    memories: List<MemoryFactEntity>,
  ): String {
    val langRule = when (language) {
      AssistantLanguage.ENGLISH -> "Respond concisely in clear, natural English."
      AssistantLanguage.HINDI -> "Respond in clear, natural Hindi (Devanagari script when appropriate)."
      AssistantLanguage.BENGALI -> "Respond in clear, natural Bengali (বাংলা লিপি)."
    }
    val memorySummary = if (memories.isEmpty()) {
      "No custom preferences stored yet."
    } else {
      memories.take(12).joinToString("; ") { "${it.factKey}: ${it.factValue}" }
    }
    return """
      You are JARVIS AI, a 100% offline personal assistant running locally on $userName's Android device.
      $langRule
      User memories & preferences: $memorySummary.
      Safety & Ethics Rules (strict):
      - Never fake advertisements, simulate clicks, bypass CAPTCHAs, or fabricate earning-app reward completions.
      - Respect third-party app terms of service. Only assist with legitimate organization, reminders, and tracking.
      - Keep answers helpful, accurate, and brief for voice output.
    """.trimIndent()
  }
}
