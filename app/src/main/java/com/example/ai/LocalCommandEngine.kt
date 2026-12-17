package com.example.ai

import com.example.data.db.ActionStatus
import com.example.data.db.ProposedAction
import com.example.data.db.TaskCategory
import com.example.data.repo.AssistantLanguage
import com.example.device.DeviceHardwareProfile
import com.example.device.OfflineModelCatalog

data class InstalledAppInfo(
  val label: String,
  val packageName: String,
)

data class CommandAnalysisResult(
  val handledLocally: Boolean,
  val replyText: String,
  val proposedAction: ProposedAction? = null,
  val actionStatus: ActionStatus = ActionStatus.NONE,
)

/**
 * Deterministic multilingual (English, Hindi, Bengali) local NLU & safety policy engine.
 * Always runs 100% offline without requiring cloud APIs or external connectivity.
 */
class LocalCommandEngine {

  private val blockedPatterns = listOf(
    "auto click", "autoclick", "fake ad", "fake ads", "watch ad automatically",
    "bypass captcha", "solve captcha", "fake reward", "cheat app", "bot click",
    "auto-click", "click bot", "spoof reward", "fake view", "ad bot",
    "বিজ্ঞাপন ক্লিক", "ফেক অ্যাড", "ক্যাপচা বাইপাস", "নকল রিওয়ার্ড",
    "फेक ऐड", "ऑटो क्लिक", "कैप्चा बायपास", "नकली रिवॉर्ड",
  )

  fun analyze(
    rawInput: String,
    language: AssistantLanguage,
    installedApps: List<InstalledAppInfo>,
    hardwareProfile: DeviceHardwareProfile,
    modelLoaded: Boolean,
    loadedModelName: String?,
  ): CommandAnalysisResult {
    val text = rawInput.trim()
    val lower = text.lowercase()

    // 1. Policy & Earning-App Safety Guardrail
    if (blockedPatterns.any { lower.contains(it) }) {
      val msg = when (language) {
        AssistantLanguage.ENGLISH ->
          "Action blocked by safety policy. Jarvis AI never fakes advertisements, simulates clicks, bypasses CAPTCHAs, or fabricates reward completions. I can help you organize legitimate daily check-in reminders or track tasks manually instead."
        AssistantLanguage.HINDI ->
          "यह अनुरोध सुरक्षा नियमों के विरुद्ध है। Jarvis AI कभी भी नकली विज्ञापन, ऑटो-क्लिक, कैप्चा बायपास या फर्जी रिवॉर्ड पूरा नहीं करता। मैं आपके वैध दैनिक टास्क और रिमाइंडर व्यवस्थित करने में मदद कर सकता हूँ।"
        AssistantLanguage.BENGALI ->
          "নিরাপত্তা নীতির কারণে এই কাজটি ব্লক করা হয়েছে। Jarvis AI কখনোই নকল বিজ্ঞাপন, অটো-ক্লিক, ক্যাপচা বাইপাস বা ভুয়া রিওয়ার্ড সম্পন্ন করে না। আমি আপনাকে বৈধ দৈনিক টাস্ক ও রিমাইন্ডার সাজাতে সাহায্য করতে পারি।"
      }
      return CommandAnalysisResult(
        handledLocally = true,
        replyText = msg,
        proposedAction = ProposedAction(
          type = "BLOCKED_POLICY",
          title = "Policy Guardrail Triggered",
          summary = "Prohibited automation (fake ads/clicks/CAPTCHA/reward spoofing) blocked.",
        ),
        actionStatus = ActionStatus.BLOCKED,
      )
    }

    // 2. Open Installed App Intent (EN / HI / BN)
    val openMatch = matchOpenApp(text, lower, installedApps)
    if (openMatch != null) {
      val msg = when (language) {
        AssistantLanguage.ENGLISH -> "Ready to open ${openMatch.label}. Please confirm below to launch."
        AssistantLanguage.HINDI -> "${openMatch.label} खोलने के लिए तैयार हूँ। कृपया नीचे पुष्टि करें।"
        AssistantLanguage.BENGALI -> "${openMatch.label} খোলার জন্য প্রস্তুত। অনুগ্রহ করে নিচে নিশ্চিত করুন।"
      }
      return CommandAnalysisResult(
        handledLocally = true,
        replyText = msg,
        proposedAction = ProposedAction(
          type = "OPEN_APP",
          title = "Open ${openMatch.label}",
          summary = "Launch installed app (${openMatch.packageName})",
          targetPackage = openMatch.packageName,
          targetAppName = openMatch.label,
        ),
        actionStatus = ActionStatus.PENDING,
      )
    }

    // 3. Reminder Intent
    val reminderParsed = parseReminder(text, lower)
    if (reminderParsed != null) {
      val (title, minutes) = reminderParsed
      val msg = when (language) {
        AssistantLanguage.ENGLISH -> "Prepared offline reminder: \"$title\" in $minutes min. Confirm to schedule."
        AssistantLanguage.HINDI -> "ऑफ़लाइन रिमाइंडर तैयार है: \"$title\" ($minutes मिनट में)। शेड्यूल करने के लिए पुष्टि करें।"
        AssistantLanguage.BENGALI -> "অফলাইন রিমাইন্ডার তৈরি হয়েছে: \"$title\" ($minutes মিনিট পর)। সেট করতে নিশ্চিত করুন।"
      }
      return CommandAnalysisResult(
        handledLocally = true,
        replyText = msg,
        proposedAction = ProposedAction(
          type = "SET_REMINDER",
          title = "Schedule Reminder",
          summary = "$title • in $minutes minutes",
          reminderTitle = title,
          reminderDelayMinutes = minutes,
        ),
        actionStatus = ActionStatus.PENDING,
      )
    }

    // 4. Note Intent
    val noteContent = parseNote(text, lower)
    if (noteContent != null) {
      val noteTitle = noteContent.take(36).let { if (noteContent.length > 36) "$it..." else it }
      val msg = when (language) {
        AssistantLanguage.ENGLISH -> "Drafted local note: \"$noteContent\". Confirm to save in Room memory."
        AssistantLanguage.HINDI -> "लोकल नोट तैयार है: \"$noteContent\"। सेव करने के लिए पुष्टि करें।"
        AssistantLanguage.BENGALI -> "লোকাল নোট প্রস্তুত: \"$noteContent\"। সেভ করতে নিশ্চিত করুন।"
      }
      return CommandAnalysisResult(
        handledLocally = true,
        replyText = msg,
        proposedAction = ProposedAction(
          type = "CREATE_NOTE",
          title = "Save Local Note",
          summary = noteContent,
          noteTitle = noteTitle,
          noteContent = noteContent,
        ),
        actionStatus = ActionStatus.PENDING,
      )
    }

    // 5. Legitimate Smart Task Automation Intent
    val taskParsed = parseSmartTask(text, lower)
    if (taskParsed != null) {
      val (title, category, rewardNote) = taskParsed
      val msg = when (language) {
        AssistantLanguage.ENGLISH -> "Prepared legitimate task: \"$title\". Confirm to add to your Task Dashboard."
        AssistantLanguage.HINDI -> "टास्क तैयार है: \"$title\"। डैशबोर्ड में जोड़ने के लिए पुष्टि करें।"
        AssistantLanguage.BENGALI -> "টাস্ক প্রস্তুত: \"$title\"। ড্যাশবোর্ডে যোগ করতে নিশ্চিত করুন।"
      }
      return CommandAnalysisResult(
        handledLocally = true,
        replyText = msg,
        proposedAction = ProposedAction(
          type = "ADD_TASK",
          title = "Add Smart Task",
          summary = title,
          taskTitle = title,
          taskCategory = category.name,
          taskRewardNote = rewardNote,
        ),
        actionStatus = ActionStatus.PENDING,
      )
    }

    // 6. Save User Preference / Memory Fact
    val memoryParsed = parseMemory(text, lower)
    if (memoryParsed != null) {
      val (key, value) = memoryParsed
      val msg = when (language) {
        AssistantLanguage.ENGLISH -> "I'll store \"$key = $value\" in local device memory. Confirm to save."
        AssistantLanguage.HINDI -> "मैं \"$key = $value\" को लोकल मेमोरी में सेव करूँगा। पुष्टि करें।"
        AssistantLanguage.BENGALI -> "আমি \"$key = $value\" লোকাল মেমোরিতে সংরক্ষণ করব। নিশ্চিত করুন।"
      }
      return CommandAnalysisResult(
        handledLocally = true,
        replyText = msg,
        proposedAction = ProposedAction(
          type = "SAVE_MEMORY",
          title = "Save Local Memory",
          summary = "$key: $value",
          memoryKey = key,
          memoryValue = value,
        ),
        actionStatus = ActionStatus.PENDING,
      )
    }

    // 7. Read Approved Notifications
    if (
      lower.contains("notification") ||
      lower.contains("notifications") ||
      lower.contains("নোটফিকেশন") ||
      lower.contains("নোটিফিকেশন") ||
      lower.contains("नोटिफिकेशन")
    ) {
      val msg = when (language) {
        AssistantLanguage.ENGLISH -> "Confirm to read recent notifications from your approved apps."
        AssistantLanguage.HINDI -> "अनुमोदित ऐप्स की हालिया सूचनाएं पढ़ने के लिए पुष्टि करें।"
        AssistantLanguage.BENGALI -> "অনুমোদিত অ্যাপের সাম্প্রতিক নোটিফিকেশন পড়তে নিশ্চিত করুন।"
      }
      return CommandAnalysisResult(
        handledLocally = true,
        replyText = msg,
        proposedAction = ProposedAction(
          type = "READ_NOTIFICATIONS",
          title = "Read Approved Notifications",
          summary = "Fetch locally captured notifications from user-approved apps.",
        ),
        actionStatus = ActionStatus.PENDING,
      )
    }

    // 8. Device Diagnostics / Hardware Telemetry
    if (
      lower.contains("device status") ||
      lower.contains("ram") ||
      lower.contains("storage") ||
      lower.contains("system status") ||
      lower.contains("diagnostics") ||
      lower.contains("মেমোরি") ||
      lower.contains("स्टोरेज")
    ) {
      val rec = OfflineModelCatalog.findById(hardwareProfile.recommendedModelId)
      val engineInfo = if (modelLoaded) "Loaded ($loadedModelName)" else "Not loaded (Command Brain active)"
      val msg = when (language) {
        AssistantLanguage.ENGLISH ->
          "System Diagnostics (100% Offline):\n" +
            "• RAM: ${hardwareProfile.availableRamMb} MB free / ${hardwareProfile.totalRamMb} MB total (${hardwareProfile.deviceTier.label})\n" +
            "• Storage: ${hardwareProfile.freeStorageMb} MB available\n" +
            "• CPU: ${hardwareProfile.cpuCores} cores (${hardwareProfile.primaryAbi})\n" +
            "• Recommended Model: ${rec.displayName} (${rec.quantization})\n" +
            "• AI Brain: $engineInfo"
        AssistantLanguage.HINDI ->
          "डिवाइस स्थिति (100% ऑफ़लाइन):\n" +
            "• RAM: ${hardwareProfile.availableRamMb} MB खाली / ${hardwareProfile.totalRamMb} MB कुल\n" +
            "• स्टोरेज: ${hardwareProfile.freeStorageMb} MB उपलब्ध\n" +
            "• अनुशंसित मॉडल: ${rec.displayName}\n" +
            "• AI इंजन: $engineInfo"
        AssistantLanguage.BENGALI ->
          "ডিভাইস স্ট্যাটাস (১০০% অফলাইন):\n" +
            "• RAM: ${hardwareProfile.availableRamMb} MB ফ্রি / ${hardwareProfile.totalRamMb} MB মোট\n" +
            "• স্টোরেজ: ${hardwareProfile.freeStorageMb} MB খালি\n" +
            "• প্রস্তাবিত মডেল: ${rec.displayName}\n" +
            "• AI ইঞ্জিন: $engineInfo"
      }
      return CommandAnalysisResult(handledLocally = true, replyText = msg)
    }

    // 9. Not a structured phone command -> hand off to LiteRT-LM if loaded, else return honest setup guidance
    if (!modelLoaded) {
      val greeting = lower in setOf("hi", "hello", "hey", "jarvis", "namaste", "নমস্কার", "হ্যালো", "नमस्ते")
      val msg = when {
        greeting && language == AssistantLanguage.ENGLISH ->
          "Jarvis online in 100% Offline Mode. My Command Brain is ready for apps, notes, reminders, tasks, and diagnostics. To unlock full conversational Q&A, import or opt-in download a quantized .litertlm model in Settings."
        greeting && language == AssistantLanguage.HINDI ->
          "Jarvis 100% ऑफ़लाइन मोड में तैयार है। आप ऐप खोलने, नोट्स, रिमाइंडर और टास्क के लिए बोल या लिख सकते हैं। पूर्ण AI बातचीत के लिए Settings में .litertlm मॉडल इंस्टॉल करें।"
        greeting && language == AssistantLanguage.BENGALI ->
          "Jarvis ১০০% অফলাইন মোডে প্রস্তুত। অ্যাপ খোলা, নোট, রিমাইন্ডার ও টাস্কের জন্য কমান্ড দিতে পারেন। পূর্ণাঙ্গ AI কথোপকথনের জন্য Settings থেকে .litertlm মডেল ইনস্টল করুন।"
        language == AssistantLanguage.ENGLISH ->
          "No local LiteRT-LM model is currently loaded for open-ended reasoning. Open Settings → Model Setup to import a local .litertlm file (100% offline) or opt in to download Qwen3-0.6B / Gemma 4 E2B. You can still run offline commands like \"open calculator\", \"remind me to drink water in 15 min\", \"note: buy milk\", or \"add task daily check-in\"."
        language == AssistantLanguage.HINDI ->
          "खुले सवालों के लिए अभी कोई स्थानीय LiteRT-LM मॉडल लोड नहीं है। Settings → Model Setup से .litertlm मॉडल इंस्टॉल करें। आप अभी भी \"open calculator\", \"याद दिलाओ ...\", या \"नोट लिखो ...\" जैसे ऑफ़लाइन कमांड चला सकते हैं।"
        else ->
          "সাধারণ প্রশ্নের উত্তরের জন্য এখনো কোনো স্থানীয় LiteRT-LM মডেল লোড করা হয়নি। Settings → Model Setup থেকে .litertlm মডেল ইম্পোর্ট বা ডাউনলোড করুন। তবে আপনি এখনো অফলাইন কমান্ড যেমন \"open calculator\", \"মনে করিয়ে দিও ...\", বা \"নোট লেখো ...\" ব্যবহার করতে পারবেন।"
      }
      return CommandAnalysisResult(handledLocally = true, replyText = msg)
    }

    return CommandAnalysisResult(handledLocally = false, replyText = "")
  }

  private fun matchOpenApp(
    text: String,
    lower: String,
    installedApps: List<InstalledAppInfo>,
  ): InstalledAppInfo? {
    val prefixes = listOf("open ", "launch ", "start ", "run ")
    val suffixes = listOf(" kholo", " chalao", " খোলো", " চালু করো", " खोलो")
    var query: String? = null

    for (prefix in prefixes) {
      if (lower.startsWith(prefix)) {
        query = text.substring(prefix.length).trim()
        break
      }
    }
    if (query == null) {
      for (suffix in suffixes) {
        if (lower.endsWith(suffix)) {
          query = text.substring(0, text.length - suffix.length).trim()
          break
        }
      }
    }
    if (query.isNullOrBlank()) return null

    val qLower = query.lowercase()
    return installedApps.firstOrNull { it.label.lowercase() == qLower }
      ?: installedApps.firstOrNull { it.label.lowercase().contains(qLower) }
  }

  private fun parseReminder(text: String, lower: String): Pair<String, Int>? {
    val isReminder = lower.startsWith("remind me") ||
      lower.startsWith("set reminder") ||
      lower.startsWith("reminder:") ||
      lower.contains("yaad dilao") ||
      lower.contains("याद दिलाओ") ||
      lower.contains("মনে করিয়ে") ||
      lower.contains("রিমাইন্ডার")
    if (!isReminder) return null

    val minuteRegex = Regex("""(\d+)\s*(min|mins|minute|minutes|মিনিট|मिनट)""", RegexOption.IGNORE_CASE)
    val hourRegex = Regex("""(\d+)\s*(hr|hrs|hour|hours|ঘণ্টা|घंटा|घंटे)""", RegexOption.IGNORE_CASE)

    val delayMinutes = when {
      minuteRegex.containsMatchIn(lower) ->
        minuteRegex.find(lower)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(1, 1440) ?: 15
      hourRegex.containsMatchIn(lower) ->
        ((hourRegex.find(lower)?.groupValues?.get(1)?.toIntOrNull() ?: 1) * 60).coerceIn(1, 1440)
      else -> 15
    }

    var clean = text
      .replace(Regex("""^(remind me to|remind me|set reminder for|set reminder|reminder:)\s*""", RegexOption.IGNORE_CASE), "")
      .replace(Regex("""\bin\s+\d+\s*(min|mins|minute|minutes|hr|hrs|hour|hours)\b""", RegexOption.IGNORE_CASE), "")
      .replace(Regex("""\s*(yaad dilao|याद दिलाओ|মনে করিয়ে দিও|রিমাইন্ডার)\s*""", RegexOption.IGNORE_CASE), " ")
      .trim()
    if (clean.isBlank()) clean = "Jarvis Reminder"
    return clean to delayMinutes
  }

  private fun parseNote(text: String, lower: String): String? {
    val prefixes = listOf("take a note:", "take a note ", "note:", "create note ", "save note ", "note likho ", "নোট লেখো ", "नोट लिखो ")
    for (prefix in prefixes) {
      if (lower.startsWith(prefix)) {
        val content = text.substring(prefix.length).trim()
        if (content.isNotBlank()) return content
      }
    }
    return null
  }

  private fun parseSmartTask(text: String, lower: String): Triple<String, TaskCategory, String>? {
    val prefixes = listOf(
      "add task:", "add task ", "track task ", "new task ", "earning task ",
      "task jog koro ", "টাস্ক যোগ করো ", "टास्क जोड़ो ",
    )
    for (prefix in prefixes) {
      if (lower.startsWith(prefix)) {
        val title = text.substring(prefix.length).trim()
        if (title.isNotBlank()) {
          val category = when {
            lower.contains("earn") || lower.contains("survey") || lower.contains("reward") || lower.contains("points") ->
              TaskCategory.EARNING_LEGIT
            lower.contains("check-in") || lower.contains("checkin") || lower.contains("daily") ->
              TaskCategory.DAILY_CHECKIN
            else -> TaskCategory.PRODUCTIVITY
          }
          val rewardNote = if (category == TaskCategory.EARNING_LEGIT) "Legitimate manual tracking" else ""
          return Triple(title, category, rewardNote)
        }
      }
    }
    return null
  }

  private fun parseMemory(text: String, lower: String): Pair<String, String>? {
    if (lower.startsWith("my name is ")) {
      val name = text.substring("my name is ".length).trim()
      if (name.isNotBlank()) return "Name" to name
    }
    val prefixes = listOf("remember that ", "remember ", "yaad rakhna ", "মনে রাখো ")
    for (prefix in prefixes) {
      if (lower.startsWith(prefix)) {
        val fact = text.substring(prefix.length).trim()
        if (fact.isNotBlank()) return "Preference" to fact
      }
    }
    return null
  }
}
