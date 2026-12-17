package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.JarvisDatabase
import com.example.data.repo.JarvisRepository
import com.example.device.DeviceProfiler
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @get:Rule
  val composeTestRule = createAndroidComposeRule<MainActivity>()

  @Test
  fun `read string from context matches Jarvis AI`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("Jarvis AI", appName)
  }

  @Test
  fun `device profiler inspects hardware and recommends valid catalog model`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val profile = DeviceProfiler(context).inspectHardware()
    assertTrue(profile.totalRamMb > 0)
    assertTrue(profile.cpuCores >= 1)
    assertTrue(profile.recommendedModelId in setOf("qwen3_0_6b", "gemma4_e2b"))
  }

  @Test
  fun `room repository persists notes tasks and memories locally`() = runBlocking {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val db = Room.inMemoryDatabaseBuilder(context, JarvisDatabase::class.java)
      .allowMainThreadQueries()
      .build()
    try {
      val repo = JarvisRepository(db)
      repo.addNote("Offline Spec", "Runs locally on Room", "Tech")
      repo.addTask("Daily Check-in", "RewardsApp")
      repo.addMemory("Language", "Bengali")

      assertEquals(1, repo.notes.first().size)
      assertEquals(1, repo.tasks.first().size)
      assertEquals(1, repo.memories.first().size)
    } finally {
      db.close()
    }
  }

  @Test
  fun `navigation tabs and offline chat command work in UI`() {
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("offline_status_pill").assertIsDisplayed()
    composeTestRule.onNodeWithTag("jarvis_ai_orb").assertIsDisplayed()

    composeTestRule.onNodeWithTag("chat_input_field").performTextInput("Device status")
    composeTestRule.onNodeWithTag("send_message_button").performClick()
    composeTestRule.waitForIdle()

    composeTestRule.onNodeWithTag("nav_tab_tasks").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("tasks_add_fab").assertIsDisplayed()

    composeTestRule.onNodeWithTag("nav_tab_settings").performClick()
    composeTestRule.waitForIdle()
    composeTestRule.onNodeWithTag("refresh_diagnostics_button").assertIsDisplayed()
    composeTestRule.onNodeWithTag("settings_list")
      .performScrollToNode(hasTestTag("import_local_model_button"))
    composeTestRule.onNodeWithTag("import_local_model_button").assertIsDisplayed()
  }
}
