package com.example.service

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

object AccessibilityAssistBridge {
  @Volatile private var serviceRef: JarvisAccessibilityService? = null

  private val _connected = MutableStateFlow(false)
  val connected: StateFlow<Boolean> = _connected.asStateFlow()

  internal fun attach(service: JarvisAccessibilityService) {
    serviceRef = service
    _connected.value = true
  }

  internal fun detach(service: JarvisAccessibilityService) {
    if (serviceRef === service) {
      serviceRef = null
      _connected.value = false
    }
  }

  fun performBack(): Boolean = serviceRef?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK) ?: false

  fun performHome(): Boolean = serviceRef?.performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME) ?: false

  fun readCurrentScreenSummary(): String? = serviceRef?.extractVisibleTextSummary()
}

/**
 * User-enabled Accessibility Service strictly for explicit assistive commands
 * (reading screen text aloud on request, navigating Back/Home).
 * Never performs automated ad clicks, CAPTCHA interaction, or background tampering.
 */
class JarvisAccessibilityService : AccessibilityService() {

  override fun onServiceConnected() {
    super.onServiceConnected()
    AccessibilityAssistBridge.attach(this)
  }

  override fun onAccessibilityEvent(event: AccessibilityEvent?) {
    // Passive; only reads on explicit user command via AccessibilityAssistBridge
  }

  override fun onInterrupt() {
    AccessibilityAssistBridge.detach(this)
  }

  override fun onDestroy() {
    AccessibilityAssistBridge.detach(this)
    super.onDestroy()
  }

  fun extractVisibleTextSummary(): String? {
    val root = rootInActiveWindow ?: return null
    val collected = mutableListOf<String>()
    collectText(root, collected, maxItems = 18)
    return collected.takeIf { it.isNotEmpty() }?.joinToString(" • ")
  }

  private fun collectText(node: AccessibilityNodeInfo?, out: MutableList<String>, maxItems: Int) {
    if (node == null || out.size >= maxItems) return
    val txt = node.text?.toString()?.trim()
    if (!txt.isNullOrBlank() && txt.length >= 2) {
      out.add(txt)
    }
    for (i in 0 until node.childCount) {
      if (out.size >= maxItems) break
      collectText(node.getChild(i), out, maxItems)
    }
  }
}
