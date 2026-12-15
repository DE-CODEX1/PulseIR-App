package com.example.update

import android.content.Context
import android.content.Intent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.google.android.play.core.appupdate.AppUpdateInfo
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONObject

sealed interface AppUpdateUiState {
  data object Idle : AppUpdateUiState
  data object Checking : AppUpdateUiState
  data object UpToDate : AppUpdateUiState
  data class UpdateAvailable(
    val availableVersionCode: Int,
    val versionName: String = "1.0.$availableVersionCode",
    val releaseNotes: String = "A new version of PulseIR is available.",
    val apkUrl: String = "",
    val updatePriority: Int = 5,
    val isFlexibleAllowed: Boolean = true,
    val isImmediateAllowed: Boolean = true,
    val appUpdateInfo: AppUpdateInfo? = null,
  ) : AppUpdateUiState

  data class Downloading(
    val bytesDownloaded: Long,
    val totalBytesToDownload: Long,
  ) : AppUpdateUiState {
    val progressFraction: Float
      get() = if (totalBytesToDownload > 0L) {
        (bytesDownloaded.toFloat() / totalBytesToDownload.toFloat()).coerceIn(0f, 1f)
      } else {
        0f
      }
  }

  data object DownloadedReadyToInstall : AppUpdateUiState
  data class InfoMessage(val message: String) : AppUpdateUiState
}

/**
 * Checks GitHub Releases for new PulseIR APK versions, downloads updates in-app,
 * and launches Android's package installer for seamless updates without uninstalling.
 */
class PlayAppUpdateController(context: Context) {

  companion object {
    private const val VERSION_JSON_URL =
      "https://github.com/DE-CODEX1/PulseIR-App/releases/latest/download/version.json"
    private const val GITHUB_API_LATEST_URL =
      "https://api.github.com/repos/DE-CODEX1/PulseIR-App/releases/latest"
  }

  private val appContext: Context = context.applicationContext
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

  private val _updateState = MutableStateFlow<AppUpdateUiState>(AppUpdateUiState.Idle)
  val updateState: StateFlow<AppUpdateUiState> = _updateState.asStateFlow()

  private var downloadedApkFile: File? = null

  fun registerListener() = Unit

  fun unregisterListener() = Unit

  fun checkAndAutoStartImmediateUpdate(launcher: ActivityResultLauncher<IntentSenderRequest>) {
    checkForUpdate(silent = true)
  }

  fun checkForUpdate(silent: Boolean = false) {
    if (!silent) {
      _updateState.value = AppUpdateUiState.Checking
    }
    scope.launch {
      try {
        val remoteInfo = fetchLatestReleaseInfo()
        if (remoteInfo == null) {
          if (!silent) {
            _updateState.value =
              AppUpdateUiState.InfoMessage("Unable to check updates right now. Check internet connection.")
          }
          return@launch
        }

        val currentCode = BuildConfig.VERSION_CODE
        val currentName = BuildConfig.VERSION_NAME

        val hasNewerVersion =
          remoteInfo.versionCode > currentCode ||
            (remoteInfo.versionName.isNotBlank() &&
              remoteInfo.versionName != currentName &&
              remoteInfo.versionCode >= currentCode)

        if (hasNewerVersion && remoteInfo.apkUrl.isNotBlank()) {
          _updateState.value = AppUpdateUiState.UpdateAvailable(
            availableVersionCode = remoteInfo.versionCode,
            versionName = remoteInfo.versionName,
            releaseNotes = remoteInfo.releaseNotes,
            apkUrl = remoteInfo.apkUrl,
          )
        } else if (!silent) {
          _updateState.value = AppUpdateUiState.UpToDate
        }
      } catch (_: Exception) {
        if (!silent) {
          _updateState.value = AppUpdateUiState.InfoMessage("Could not check for updates.")
        }
      }
    }
  }

  fun resumeStalledUpdateIfNeeded(launcher: ActivityResultLauncher<IntentSenderRequest>) = Unit

  fun startUpdateFlow(
    launcher: ActivityResultLauncher<IntentSenderRequest>,
    preferImmediate: Boolean = true,
  ) {
    startDownloadAndInstall()
  }

  fun startDownloadAndInstall() {
    val current = _updateState.value as? AppUpdateUiState.UpdateAvailable ?: return
    val apkUrl = current.apkUrl
    if (apkUrl.isBlank()) {
      _updateState.value = AppUpdateUiState.InfoMessage("Invalid update download link.")
      return
    }

    _updateState.value = AppUpdateUiState.Downloading(0L, 0L)

    scope.launch {
      try {
        val updatesDir = File(appContext.cacheDir, "updates").apply { mkdirs() }
        val targetFile = File(updatesDir, "PulseIR-v${current.versionName}.apk")
        if (targetFile.exists()) {
          targetFile.delete()
        }

        val connection = openRedirectConnection(apkUrl)
        val totalBytes = connection.contentLengthLong.coerceAtLeast(0L)
        var downloadedBytes = 0L

        connection.inputStream.use { input ->
          FileOutputStream(targetFile).use { output ->
            val buffer = ByteArray(8 * 1024)
            var bytesRead: Int
            var lastEmitTime = 0L
            while (input.read(buffer).also { bytesRead = it } != -1) {
              output.write(buffer, 0, bytesRead)
              downloadedBytes += bytesRead
              val now = System.currentTimeMillis()
              if (now - lastEmitTime >= 150L) {
                lastEmitTime = now
                _updateState.value = AppUpdateUiState.Downloading(downloadedBytes, totalBytes)
              }
            }
            output.flush()
          }
        }

        downloadedApkFile = targetFile
        _updateState.value = AppUpdateUiState.DownloadedReadyToInstall
        installApkFile(targetFile)
      } catch (e: Exception) {
        _updateState.value =
          AppUpdateUiState.InfoMessage("Download failed: ${e.localizedMessage ?: "Please try again."}")
      }
    }
  }

  fun onUpdateFlowResult(resultCode: Int): Boolean = true

  fun completeDownloadedUpdate() {
    val file = downloadedApkFile ?: return
    if (file.exists()) {
      installApkFile(file)
    }
  }

  fun dismissBanner() {
    if (_updateState.value is AppUpdateUiState.InfoMessage ||
      _updateState.value is AppUpdateUiState.UpToDate
    ) {
      _updateState.value = AppUpdateUiState.Idle
    }
  }

  private fun installApkFile(apkFile: File) {
    try {
      val apkUri = FileProvider.getUriForFile(
        appContext,
        "${appContext.packageName}.fileprovider",
        apkFile,
      )
      val installIntent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(apkUri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      appContext.startActivity(installIntent)
    } catch (e: Exception) {
      _updateState.value =
        AppUpdateUiState.InfoMessage("Unable to open installer: ${e.localizedMessage ?: "Check install permission."}")
    }
  }

  private fun fetchLatestReleaseInfo(): RemoteReleaseInfo? {
    // 1. Primary: direct version.json from latest GitHub Release
    try {
      val conn = openRedirectConnection(VERSION_JSON_URL)
      if (conn.responseCode in 200..299) {
        val text = conn.inputStream.bufferedReader().use { it.readText() }
        val json = JSONObject(text)
        val vCode = json.optInt("versionCode", 0)
        val vName = json.optString("versionName", "")
        val url = json.optString("apkUrl", "")
        val notes = json.optString("releaseNotes", "New PulseIR update is available.")
        if (vCode > 0 && url.isNotBlank()) {
          return RemoteReleaseInfo(vCode, vName, notes, url)
        }
      }
    } catch (_: Exception) {
    }

    // 2. Fallback: GitHub Releases REST API
    return try {
      val conn = openRedirectConnection(GITHUB_API_LATEST_URL).apply {
        setRequestProperty("Accept", "application/vnd.github+json")
      }
      if (conn.responseCode in 200..299) {
        val text = conn.inputStream.bufferedReader().use { it.readText() }
        val json = JSONObject(text)
        val tag = json.optString("tag_name", "").removePrefix("v")
        val runNum = tag.substringAfterLast(".").toIntOrNull() ?: 0
        val vCode = if (runNum > 0) runNum + 10 else 0
        val assets = json.optJSONArray("assets")
        var apkDownloadUrl = ""
        if (assets != null) {
          for (i in 0 until assets.length()) {
            val asset = assets.getJSONObject(i)
            if (asset.optString("name").endsWith(".apk")) {
              apkDownloadUrl = asset.optString("browser_download_url", "")
              break
            }
          }
        }
        val notes = json.optString("body", "New PulseIR update is available.")
        if (vCode > 0 && apkDownloadUrl.isNotBlank()) {
          RemoteReleaseInfo(vCode, tag, notes, apkDownloadUrl)
        } else {
          null
        }
      } else {
        null
      }
    } catch (_: Exception) {
      null
    }
  }

  private fun openRedirectConnection(urlString: String): HttpURLConnection {
    var currentUrl = urlString
    var redirects = 0
    while (redirects < 6) {
      val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
        instanceFollowRedirects = false
        connectTimeout = 12_000
        readTimeout = 20_000
        useCaches = false
        setRequestProperty("Cache-Control", "no-cache")
      }
      val code = conn.responseCode
      if (code in 300..399) {
        val location = conn.getHeaderField("Location") ?: return conn
        currentUrl = URL(URL(currentUrl), location).toString()
        conn.disconnect()
        redirects++
      } else {
        return conn
      }
    }
    return URL(currentUrl).openConnection() as HttpURLConnection
  }

  private data class RemoteReleaseInfo(
    val versionCode: Int,
    val versionName: String,
    val releaseNotes: String,
    val apkUrl: String,
  )
}
