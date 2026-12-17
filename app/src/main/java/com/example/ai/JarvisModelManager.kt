package com.example.ai

import android.content.Context
import android.net.Uri
import com.example.device.DeviceProfiler
import com.example.device.OfflineModelCatalog
import com.example.device.OfflineModelSpec
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request

sealed interface ModelTransferState {
  data object Idle : ModelTransferState

  data class Downloading(
    val modelId: String,
    val progress: Float,
    val bytesReadMb: Long,
    val totalMb: Long,
  ) : ModelTransferState

  data class Importing(val fileName: String, val progress: Float) : ModelTransferState

  data class Completed(val modelName: String, val path: String) : ModelTransferState

  data class Error(val message: String) : ModelTransferState
}

data class InstalledModelInfo(
  val id: String,
  val displayName: String,
  val path: String,
  val sizeMb: Long,
  val isCustom: Boolean,
)

class JarvisModelManager(
  private val context: Context,
  private val deviceProfiler: DeviceProfiler,
) {
  private val httpClient = OkHttpClient.Builder()
    .followRedirects(true)
    .followSslRedirects(true)
    .build()

  private val _transferState = MutableStateFlow<ModelTransferState>(ModelTransferState.Idle)
  val transferState: StateFlow<ModelTransferState> = _transferState.asStateFlow()

  private val _installedModels = MutableStateFlow<List<InstalledModelInfo>>(emptyList())
  val installedModels: StateFlow<List<InstalledModelInfo>> = _installedModels.asStateFlow()

  private var activeTransferJob: Job? = null

  init {
    refreshInstalledModels()
  }

  fun refreshInstalledModels() {
    val modelsDir = deviceProfiler.modelsDirectory()
    val files = modelsDir.listFiles()?.filter { it.isFile && it.name.endsWith(".litertlm") && it.length() > 1_000_000L }.orEmpty()
    val list = files.map { file ->
      val catalogMatch = OfflineModelCatalog.models.firstOrNull { it.fileName == file.name }
      InstalledModelInfo(
        id = catalogMatch?.id ?: "custom_${file.name}",
        displayName = catalogMatch?.displayName ?: file.nameWithoutExtension,
        path = file.absolutePath,
        sizeMb = file.length() / (1024L * 1024L),
        isCustom = catalogMatch == null,
      )
    }
    _installedModels.value = list
  }

  suspend fun importLocalModelUri(uri: Uri): Result<InstalledModelInfo> = withContext(Dispatchers.IO) {
    val resolver = context.contentResolver
    val displayName = resolveDisplayName(uri) ?: "custom_model.litertlm"
    val safeFileName = if (displayName.endsWith(".litertlm", ignoreCase = true)) {
      displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")
    } else {
      "${displayName.replace(Regex("[^A-Za-z0-9._-]"), "_")}.litertlm"
    }

    val targetFile = File(deviceProfiler.modelsDirectory(), safeFileName)
    val tempFile = File(deviceProfiler.modelsDirectory(), "$safeFileName.tmp")

    return@withContext try {
      _transferState.value = ModelTransferState.Importing(safeFileName, 0f)
      val totalBytes = resolver.openFileDescriptor(uri, "r")?.use { it.statSize } ?: -1L
      resolver.openInputStream(uri)?.use { input ->
        FileOutputStream(tempFile).use { output ->
          val buffer = ByteArray(64 * 1024)
          var copied = 0L
          while (true) {
            currentCoroutineContext().ensureActive()
            val read = input.read(buffer)
            if (read == -1) break
            output.write(buffer, 0, read)
            copied += read
            val pct = if (totalBytes > 0) (copied.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0.5f
            _transferState.value = ModelTransferState.Importing(safeFileName, pct)
          }
          output.flush()
        }
      } ?: error("Unable to open selected file stream.")

      if (tempFile.length() < 1_000_000L) {
        tempFile.delete()
        error("Selected file is too small to be a valid .litertlm model.")
      }

      if (targetFile.exists()) targetFile.delete()
      if (!tempFile.renameTo(targetFile)) {
        tempFile.copyTo(targetFile, overwrite = true)
        tempFile.delete()
      }

      refreshInstalledModels()
      val info = InstalledModelInfo(
        id = "custom_${targetFile.name}",
        displayName = targetFile.nameWithoutExtension,
        path = targetFile.absolutePath,
        sizeMb = targetFile.length() / (1024L * 1024L),
        isCustom = true,
      )
      _transferState.value = ModelTransferState.Completed(info.displayName, info.path)
      Result.success(info)
    } catch (e: CancellationException) {
      tempFile.delete()
      _transferState.value = ModelTransferState.Idle
      throw e
    } catch (e: Exception) {
      tempFile.delete()
      val msg = e.message ?: "Failed to import model file."
      _transferState.value = ModelTransferState.Error(msg)
      Result.failure(e)
    }
  }

  suspend fun downloadModelOptIn(spec: OfflineModelSpec): Result<InstalledModelInfo> = withContext(Dispatchers.IO) {
    val hw = deviceProfiler.inspectHardware()
    if (hw.freeStorageMb < spec.approxSizeMb + 250L) {
      val msg = "Insufficient free storage (${hw.freeStorageMb} MB free, need at least ${spec.approxSizeMb + 250L} MB)."
      _transferState.value = ModelTransferState.Error(msg)
      return@withContext Result.failure(IllegalStateException(msg))
    }

    val targetFile = deviceProfiler.getLocalModelFile(spec)
    val tempFile = File(targetFile.parentFile, "${spec.fileName}.download")

    return@withContext try {
      _transferState.value = ModelTransferState.Downloading(spec.id, 0f, 0L, spec.approxSizeMb)
      val request = Request.Builder().url(spec.downloadUrl).build()
      httpClient.newCall(request).execute().use { response ->
        if (!response.isSuccessful) {
          error("Download failed with HTTP ${response.code}. Check internet connection or import a local .litertlm file.")
        }
        val body = response.body ?: error("Empty response body from model host.")
        val totalBytes = body.contentLength().takeIf { it > 0 } ?: (spec.approxSizeMb * 1024L * 1024L)
        body.byteStream().use { input ->
          FileOutputStream(tempFile).use { output ->
            val buffer = ByteArray(64 * 1024)
            var downloaded = 0L
            while (true) {
              currentCoroutineContext().ensureActive()
              val read = input.read(buffer)
              if (read == -1) break
              output.write(buffer, 0, read)
              downloaded += read
              val progress = (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
              _transferState.value = ModelTransferState.Downloading(
                modelId = spec.id,
                progress = progress,
                bytesReadMb = downloaded / (1024L * 1024L),
                totalMb = totalBytes / (1024L * 1024L),
              )
            }
            output.flush()
          }
        }
      }

      if (tempFile.length() < 10_000_000L) {
        tempFile.delete()
        error("Downloaded file appears incomplete (${tempFile.length()} bytes).")
      }

      if (targetFile.exists()) targetFile.delete()
      if (!tempFile.renameTo(targetFile)) {
        tempFile.copyTo(targetFile, overwrite = true)
        tempFile.delete()
      }

      refreshInstalledModels()
      val info = InstalledModelInfo(
        id = spec.id,
        displayName = spec.displayName,
        path = targetFile.absolutePath,
        sizeMb = targetFile.length() / (1024L * 1024L),
        isCustom = false,
      )
      _transferState.value = ModelTransferState.Completed(info.displayName, info.path)
      Result.success(info)
    } catch (e: CancellationException) {
      tempFile.delete()
      _transferState.value = ModelTransferState.Idle
      throw e
    } catch (e: Exception) {
      tempFile.delete()
      val msg = e.message ?: "Model download failed."
      _transferState.value = ModelTransferState.Error(msg)
      Result.failure(e)
    }
  }

  fun cancelActiveTransfer() {
    activeTransferJob?.cancel()
    _transferState.value = ModelTransferState.Idle
  }

  fun registerTransferJob(job: Job) {
    activeTransferJob = job
  }

  fun clearTransferStatus() {
    if (_transferState.value is ModelTransferState.Completed || _transferState.value is ModelTransferState.Error) {
      _transferState.value = ModelTransferState.Idle
    }
  }

  fun deleteModel(path: String): Boolean {
    val file = File(path)
    val deleted = file.exists() && file.delete()
    refreshInstalledModels()
    return deleted
  }

  private fun resolveDisplayName(uri: Uri): String? {
    return try {
      context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)
        ?.use { cursor ->
          if (cursor.moveToFirst()) {
            val idx = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (idx >= 0) cursor.getString(idx) else null
          } else null
        }
    } catch (_: Exception) {
      uri.lastPathSegment
    }
  }
}
