package com.example.device

import android.app.ActivityManager
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.os.StatFs
import java.io.File
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

enum class DeviceTier(val label: String) {
  LOW_RAM("Entry / Low-RAM"),
  MID_RANGE("Balanced Mid-Range"),
  HIGH_END("High-Memory Flagship"),
}

data class DeviceHardwareProfile(
  val totalRamMb: Long,
  val availableRamMb: Long,
  val isLowRamDevice: Boolean,
  val freeStorageMb: Long,
  val totalStorageMb: Long,
  val cpuCores: Int,
  val primaryAbi: String,
  val deviceTier: DeviceTier,
  val recommendedModelId: String,
  val supports64Bit: Boolean,
)

data class OfflineModelSpec(
  val id: String,
  val displayName: String,
  val repoId: String,
  val fileName: String,
  val quantization: String,
  val approxSizeMb: Long,
  val minRamMb: Long,
  val languages: String,
  val description: String,
) {
  val downloadUrl: String
    get() = "https://huggingface.co/$repoId/resolve/main/$fileName"
}

object OfflineModelCatalog {
  val models: List<OfflineModelSpec> = listOf(
    OfflineModelSpec(
      id = "qwen3_0_6b",
      displayName = "Qwen3 0.6B (LiteRT-LM)",
      repoId = "litert-community/Qwen3-0.6B",
      fileName = "Qwen3-0.6B.litertlm",
      quantization = "INT4 / Quantized",
      approxSizeMb = 620L,
      minRamMb = 2500L,
      languages = "English, Hindi, Bengali (multilingual)",
      description = "Ultra-lightweight model built for low-RAM and mid-range phones. Fast cold start on CPU or GPU.",
    ),
    OfflineModelSpec(
      id = "gemma4_e2b",
      displayName = "Gemma 4 E2B Instruct (LiteRT-LM)",
      repoId = "litert-community/gemma-4-E2B-it-litert-lm",
      fileName = "gemma-4-E2B-it.litertlm",
      quantization = "INT4 Quantized",
      approxSizeMb = 2650L,
      minRamMb = 5500L,
      languages = "English, Hindi, Bengali",
      description = "Higher reasoning capability and stronger Bengali/Hindi fluency for devices with 6 GB+ RAM.",
    ),
  )

  fun findById(id: String): OfflineModelSpec =
    models.firstOrNull { it.id == id } ?: models.first()
}

class DeviceProfiler(private val context: Context) {

  fun inspectHardware(): DeviceHardwareProfile {
    val activityManager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    val memInfo = ActivityManager.MemoryInfo()
    activityManager.getMemoryInfo(memInfo)

    val totalRamMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(512L)
    val availRamMb = (memInfo.availMem / (1024L * 1024L)).coerceAtLeast(0L)
    val isLowRam = activityManager.isLowRamDevice

    val statFs = StatFs(context.filesDir.absolutePath)
    val freeStorageMb = statFs.availableBytes / (1024L * 1024L)
    val totalStorageMb = statFs.totalBytes / (1024L * 1024L)

    val abis = Build.SUPPORTED_ABIS.toList()
    val supports64Bit = abis.any { it.contains("64") }

    val tier = when {
      isLowRam || totalRamMb < 3600L -> DeviceTier.LOW_RAM
      totalRamMb < 5800L -> DeviceTier.MID_RANGE
      else -> DeviceTier.HIGH_END
    }

    val recommendedModel = when (tier) {
      DeviceTier.HIGH_END -> if (freeStorageMb >= 3200L) "gemma4_e2b" else "qwen3_0_6b"
      DeviceTier.MID_RANGE, DeviceTier.LOW_RAM -> "qwen3_0_6b"
    }

    return DeviceHardwareProfile(
      totalRamMb = totalRamMb,
      availableRamMb = availRamMb,
      isLowRamDevice = isLowRam,
      freeStorageMb = freeStorageMb,
      totalStorageMb = totalStorageMb,
      cpuCores = Runtime.getRuntime().availableProcessors(),
      primaryAbi = abis.firstOrNull() ?: "arm64-v8a",
      deviceTier = tier,
      recommendedModelId = recommendedModel,
      supports64Bit = supports64Bit,
    )
  }

  fun modelsDirectory(): File = File(context.filesDir, "models").apply { mkdirs() }

  fun getLocalModelFile(spec: OfflineModelSpec): File = File(modelsDirectory(), spec.fileName)

  fun isModelInstalled(spec: OfflineModelSpec): Boolean {
    val file = getLocalModelFile(spec)
    // Verify file exists and is non-trivial (> 1 MB)
    return file.exists() && file.length() > 1_000_000L
  }
}

class NetworkStatusMonitor(private val context: Context) {
  fun isNetworkAvailable(): Boolean {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val network = cm.activeNetwork ?: return false
    val caps = cm.getNetworkCapabilities(network) ?: return false
    return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
  }

  fun observeIsOnline(): Flow<Boolean> = callbackFlow {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    trySend(isNetworkAvailable())
    val callback = object : ConnectivityManager.NetworkCallback() {
      override fun onAvailable(network: Network) {
        trySend(isNetworkAvailable())
      }

      override fun onLost(network: Network) {
        trySend(isNetworkAvailable())
      }

      override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
        trySend(isNetworkAvailable())
      }
    }
    try {
      cm.registerDefaultNetworkCallback(callback)
    } catch (_: Exception) {
      trySend(false)
    }
    awaitClose {
      try {
        cm.unregisterNetworkCallback(callback)
      } catch (_: Exception) {}
    }
  }.distinctUntilChanged()
}
