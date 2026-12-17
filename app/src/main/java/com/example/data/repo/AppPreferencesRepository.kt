package com.example.data.repo

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.jarvisDataStore: DataStore<Preferences> by preferencesDataStore(name = "jarvis_prefs")

enum class AssistantLanguage(
  val code: String,
  val displayName: String,
  val nativeLabel: String,
  val sttLocaleTag: String,
  val ttsLanguageTag: String,
) {
  ENGLISH("en", "English", "EN", "en-IN", "en-IN"),
  HINDI("hi", "Hindi", "हिन्दी", "hi-IN", "hi-IN"),
  BENGALI("bn", "Bengali", "বাংলা", "bn-IN", "bn-IN");

  companion object {
    fun fromCode(code: String?): AssistantLanguage =
      entries.firstOrNull { it.code == code } ?: ENGLISH
  }
}

enum class InferenceBackendOption(val id: String, val label: String) {
  CPU("CPU", "CPU (Universal)"),
  GPU("GPU", "GPU (OpenCL Accelerated)"),
}

data class JarvisPreferences(
  val language: AssistantLanguage = AssistantLanguage.ENGLISH,
  val voiceResponsesEnabled: Boolean = true,
  val wakeWordEnabled: Boolean = false,
  val wakePhrase: String = "jarvis",
  val backend: InferenceBackendOption = InferenceBackendOption.CPU,
  val selectedModelId: String = "qwen3_0_6b",
  val customModelPath: String? = null,
  val approvedNotificationPackages: Set<String> = emptySet(),
  val setupDismissed: Boolean = false,
  val userName: String = "Operator",
)

class AppPreferencesRepository(private val context: Context) {

  private object Keys {
    val LANGUAGE = stringPreferencesKey("language_code")
    val VOICE_RESPONSES = booleanPreferencesKey("voice_responses")
    val WAKE_WORD_ENABLED = booleanPreferencesKey("wake_word_enabled")
    val WAKE_PHRASE = stringPreferencesKey("wake_phrase")
    val BACKEND = stringPreferencesKey("inference_backend")
    val SELECTED_MODEL_ID = stringPreferencesKey("selected_model_id")
    val CUSTOM_MODEL_PATH = stringPreferencesKey("custom_model_path")
    val APPROVED_NOTIF_PACKAGES = stringSetPreferencesKey("approved_notif_packages")
    val SETUP_DISMISSED = booleanPreferencesKey("setup_dismissed")
    val USER_NAME = stringPreferencesKey("user_name")
  }

  val preferencesFlow: Flow<JarvisPreferences> = context.jarvisDataStore.data.map { prefs ->
    JarvisPreferences(
      language = AssistantLanguage.fromCode(prefs[Keys.LANGUAGE]),
      voiceResponsesEnabled = prefs[Keys.VOICE_RESPONSES] ?: true,
      wakeWordEnabled = prefs[Keys.WAKE_WORD_ENABLED] ?: false,
      wakePhrase = prefs[Keys.WAKE_PHRASE] ?: "jarvis",
      backend = if (prefs[Keys.BACKEND] == InferenceBackendOption.GPU.id) {
        InferenceBackendOption.GPU
      } else {
        InferenceBackendOption.CPU
      },
      selectedModelId = prefs[Keys.SELECTED_MODEL_ID] ?: "qwen3_0_6b",
      customModelPath = prefs[Keys.CUSTOM_MODEL_PATH],
      approvedNotificationPackages = prefs[Keys.APPROVED_NOTIF_PACKAGES] ?: emptySet(),
      setupDismissed = prefs[Keys.SETUP_DISMISSED] ?: false,
      userName = prefs[Keys.USER_NAME] ?: "Operator",
    )
  }

  suspend fun getCurrent(): JarvisPreferences = preferencesFlow.first()

  suspend fun setLanguage(language: AssistantLanguage) {
    context.jarvisDataStore.edit { it[Keys.LANGUAGE] = language.code }
  }

  suspend fun setVoiceResponsesEnabled(enabled: Boolean) {
    context.jarvisDataStore.edit { it[Keys.VOICE_RESPONSES] = enabled }
  }

  suspend fun setWakeWordEnabled(enabled: Boolean) {
    context.jarvisDataStore.edit { it[Keys.WAKE_WORD_ENABLED] = enabled }
  }

  suspend fun setWakePhrase(phrase: String) {
    val clean = phrase.trim().lowercase().ifBlank { "jarvis" }
    context.jarvisDataStore.edit { it[Keys.WAKE_PHRASE] = clean }
  }

  suspend fun setBackend(backend: InferenceBackendOption) {
    context.jarvisDataStore.edit { it[Keys.BACKEND] = backend.id }
  }

  suspend fun setSelectedModelId(modelId: String) {
    context.jarvisDataStore.edit { it[Keys.SELECTED_MODEL_ID] = modelId }
  }

  suspend fun setCustomModelPath(path: String?) {
    context.jarvisDataStore.edit {
      if (path.isNullOrBlank()) it.remove(Keys.CUSTOM_MODEL_PATH)
      else it[Keys.CUSTOM_MODEL_PATH] = path
    }
  }

  suspend fun toggleApprovedNotificationPackage(packageName: String, approved: Boolean) {
    context.jarvisDataStore.edit { prefs ->
      val current = prefs[Keys.APPROVED_NOTIF_PACKAGES]?.toMutableSet() ?: mutableSetOf()
      if (approved) current.add(packageName) else current.remove(packageName)
      prefs[Keys.APPROVED_NOTIF_PACKAGES] = current
    }
  }

  suspend fun setSetupDismissed(dismissed: Boolean) {
    context.jarvisDataStore.edit { it[Keys.SETUP_DISMISSED] = dismissed }
  }

  suspend fun setUserName(name: String) {
    val clean = name.trim().ifBlank { "Operator" }
    context.jarvisDataStore.edit { it[Keys.USER_NAME] = clean }
  }
}
