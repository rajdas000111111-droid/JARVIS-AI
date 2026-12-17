package com.example

import com.example.ai.InstalledAppInfo
import com.example.ai.LocalCommandEngine
import com.example.data.db.ActionStatus
import com.example.data.repo.AssistantLanguage
import com.example.device.DeviceHardwareProfile
import com.example.device.DeviceTier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalCommandEngineTest {

  private val engine = LocalCommandEngine()
  private val sampleApps = listOf(
    InstalledAppInfo("Calculator", "com.android.calculator2"),
    InstalledAppInfo("Calendar", "com.android.calendar"),
  )
  private val sampleHw = DeviceHardwareProfile(
    totalRamMb = 4096L,
    availableRamMb = 2100L,
    isLowRamDevice = false,
    freeStorageMb = 12000L,
    totalStorageMb = 64000L,
    cpuCores = 8,
    primaryAbi = "arm64-v8a",
    deviceTier = DeviceTier.MID_RANGE,
    recommendedModelId = "qwen3_0_6b",
    supports64Bit = true,
  )

  @Test
  fun `blocks fake ad click and captcha bypass requests`() {
    val res = engine.analyze(
      rawInput = "Auto click fake ads and bypass captcha for rewards",
      language = AssistantLanguage.ENGLISH,
      installedApps = sampleApps,
      hardwareProfile = sampleHw,
      modelLoaded = false,
      loadedModelName = null,
    )
    assertTrue(res.handledLocally)
    assertEquals(ActionStatus.BLOCKED, res.actionStatus)
    assertEquals("BLOCKED_POLICY", res.proposedAction?.type)
  }

  @Test
  fun `matches installed app open command across languages`() {
    val en = engine.analyze("open calculator", AssistantLanguage.ENGLISH, sampleApps, sampleHw, false, null)
    assertEquals(ActionStatus.PENDING, en.actionStatus)
    assertEquals("OPEN_APP", en.proposedAction?.type)
    assertEquals("com.android.calculator2", en.proposedAction?.targetPackage)

    val bn = engine.analyze("Calculator খোলো", AssistantLanguage.BENGALI, sampleApps, sampleHw, false, null)
    assertEquals(ActionStatus.PENDING, bn.actionStatus)
    assertEquals("OPEN_APP", bn.proposedAction?.type)
  }

  @Test
  fun `parses reminder delay and note in offline mode`() {
    val rem = engine.analyze("Remind me to stretch in 20 min", AssistantLanguage.ENGLISH, sampleApps, sampleHw, false, null)
    assertEquals("SET_REMINDER", rem.proposedAction?.type)
    assertEquals(20, rem.proposedAction?.reminderDelayMinutes)

    val note = engine.analyze("নোট লেখো বাজারের তালিকা", AssistantLanguage.BENGALI, sampleApps, sampleHw, false, null)
    assertEquals("CREATE_NOTE", note.proposedAction?.type)
    assertNotNull(note.proposedAction?.noteContent)
  }

  @Test
  fun `parses legitimate task tracking request`() {
    val res = engine.analyze("Add task daily survey check-in", AssistantLanguage.ENGLISH, sampleApps, sampleHw, false, null)
    assertEquals("ADD_TASK", res.proposedAction?.type)
    assertEquals(ActionStatus.PENDING, res.actionStatus)
  }
}
