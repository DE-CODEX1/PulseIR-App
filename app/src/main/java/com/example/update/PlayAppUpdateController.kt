package com.example.update

import android.content.Context
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.IntentSenderRequest
import com.google.android.play.core.appupdate.AppUpdateInfo
import com.google.android.play.core.appupdate.AppUpdateManager
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.appupdate.AppUpdateOptions
import com.google.android.play.core.install.InstallException
import com.google.android.play.core.install.InstallStateUpdatedListener
import com.google.android.play.core.install.model.AppUpdateType
import com.google.android.play.core.install.model.InstallErrorCode
import com.google.android.play.core.install.model.InstallStatus
import com.google.android.play.core.install.model.UpdateAvailability
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface AppUpdateUiState {
  data object Idle : AppUpdateUiState
  data object Checking : AppUpdateUiState
  data object UpToDate : AppUpdateUiState
  data class UpdateAvailable(
    val availableVersionCode: Int,
    val updatePriority: Int,
    val isFlexibleAllowed: Boolean,
    val isImmediateAllowed: Boolean,
    val appUpdateInfo: AppUpdateInfo,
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
 * Manages Google Play In-App Updates (Flexible & Immediate) via Play Core AppUpdateManager.
 */
class PlayAppUpdateController(context: Context) {

  private val appUpdateManager: AppUpdateManager =
    AppUpdateManagerFactory.create(context.applicationContext)

  private val _updateState = MutableStateFlow<AppUpdateUiState>(AppUpdateUiState.Idle)
  val updateState: StateFlow<AppUpdateUiState> = _updateState.asStateFlow()

  private var isListenerRegistered = false

  private val installStateListener = InstallStateUpdatedListener { state ->
    when (state.installStatus()) {
      InstallStatus.PENDING -> {
        _updateState.value = AppUpdateUiState.Downloading(0L, 0L)
      }
      InstallStatus.DOWNLOADING -> {
        _updateState.value = AppUpdateUiState.Downloading(
          bytesDownloaded = state.bytesDownloaded(),
          totalBytesToDownload = state.totalBytesToDownload(),
        )
      }
      InstallStatus.DOWNLOADED -> {
        _updateState.value = AppUpdateUiState.DownloadedReadyToInstall
      }
      InstallStatus.INSTALLED -> {
        _updateState.value = AppUpdateUiState.UpToDate
      }
      InstallStatus.CANCELED -> {
        _updateState.value = AppUpdateUiState.InfoMessage("Update download canceled.")
      }
      InstallStatus.FAILED -> {
        _updateState.value = AppUpdateUiState.InfoMessage(
          "Update failed (code ${state.installErrorCode()}). Try again from Google Play."
        )
      }
      else -> Unit
    }
  }

  fun registerListener() {
    if (!isListenerRegistered) {
      appUpdateManager.registerListener(installStateListener)
      isListenerRegistered = true
    }
  }

  fun unregisterListener() {
    if (isListenerRegistered) {
      appUpdateManager.unregisterListener(installStateListener)
      isListenerRegistered = false
    }
  }

  /**
   * Checks Google Play on app launch and automatically launches the Immediate in-app update flow
   * when an immediate update is available, or surfaces a banner if only flexible update is allowed.
   */
  fun checkAndAutoStartImmediateUpdate(launcher: ActivityResultLauncher<IntentSenderRequest>) {
    appUpdateManager.appUpdateInfo
      .addOnSuccessListener { info ->
        if (info.installStatus() == InstallStatus.DOWNLOADED) {
          _updateState.value = AppUpdateUiState.DownloadedReadyToInstall
          return@addOnSuccessListener
        }

        val availability = info.updateAvailability()
        val immediateAllowed = info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)
        val flexibleAllowed = info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)

        if (availability == UpdateAvailability.UPDATE_AVAILABLE && immediateAllowed) {
          _updateState.value = AppUpdateUiState.UpdateAvailable(
            availableVersionCode = info.availableVersionCode(),
            updatePriority = info.updatePriority(),
            isFlexibleAllowed = flexibleAllowed,
            isImmediateAllowed = true,
            appUpdateInfo = info,
          )
          runCatching {
            appUpdateManager.startUpdateFlowForResult(
              info,
              launcher,
              AppUpdateOptions.newBuilder(AppUpdateType.IMMEDIATE).build(),
            )
          }
        } else if (availability == UpdateAvailability.UPDATE_AVAILABLE && flexibleAllowed) {
          _updateState.value = AppUpdateUiState.UpdateAvailable(
            availableVersionCode = info.availableVersionCode(),
            updatePriority = info.updatePriority(),
            isFlexibleAllowed = true,
            isImmediateAllowed = false,
            appUpdateInfo = info,
          )
        }
      }
      .addOnFailureListener {
        // Silent on launch when installed outside Google Play (e.g. local build / sideload)
      }
  }

  fun checkForUpdate(silent: Boolean = false) {
    if (!silent) {
      _updateState.value = AppUpdateUiState.Checking
    }
    appUpdateManager.appUpdateInfo
      .addOnSuccessListener { info ->
        handleAppUpdateInfo(info, silent = silent)
      }
      .addOnFailureListener { error ->
        if (silent) {
          if (_updateState.value is AppUpdateUiState.Checking) {
            _updateState.value = AppUpdateUiState.Idle
          }
        } else {
          _updateState.value = AppUpdateUiState.InfoMessage(friendlyErrorMessage(error))
        }
      }
  }

  fun resumeStalledUpdateIfNeeded(launcher: ActivityResultLauncher<IntentSenderRequest>) {
    appUpdateManager.appUpdateInfo
      .addOnSuccessListener { info ->
        if (info.installStatus() == InstallStatus.DOWNLOADED) {
          _updateState.value = AppUpdateUiState.DownloadedReadyToInstall
        } else if (
          info.updateAvailability() == UpdateAvailability.DEVELOPER_TRIGGERED_UPDATE_IN_PROGRESS
        ) {
          runCatching {
            appUpdateManager.startUpdateFlowForResult(
              info,
              launcher,
              AppUpdateOptions.newBuilder(AppUpdateType.IMMEDIATE).build(),
            )
          }
        }
      }
  }

  fun startUpdateFlow(
    launcher: ActivityResultLauncher<IntentSenderRequest>,
    preferImmediate: Boolean = true,
  ) {
    val current = _updateState.value as? AppUpdateUiState.UpdateAvailable ?: return
    val updateType =
      when {
        preferImmediate && current.isImmediateAllowed -> AppUpdateType.IMMEDIATE
        current.isFlexibleAllowed -> AppUpdateType.FLEXIBLE
        current.isImmediateAllowed -> AppUpdateType.IMMEDIATE
        else -> {
          _updateState.value = AppUpdateUiState.InfoMessage("Update flow is not permitted on this device.")
          return
        }
      }

    val started =
      runCatching {
        appUpdateManager.startUpdateFlowForResult(
          current.appUpdateInfo,
          launcher,
          AppUpdateOptions.newBuilder(updateType).build(),
        )
      }.getOrDefault(false)

    if (!started) {
      _updateState.value = AppUpdateUiState.InfoMessage("Unable to launch Google Play update dialog.")
    }
  }

  fun onUpdateFlowResult(resultCode: Int): Boolean {
    return if (resultCode != android.app.Activity.RESULT_OK) {
      _updateState.value = AppUpdateUiState.InfoMessage("Update canceled. You can update anytime in IR Lab.")
      false
    } else {
      true
    }
  }

  fun completeDownloadedUpdate() {
    appUpdateManager.completeUpdate()
  }

  fun dismissBanner() {
    if (_updateState.value is AppUpdateUiState.InfoMessage || _updateState.value is AppUpdateUiState.UpToDate) {
      _updateState.value = AppUpdateUiState.Idle
    }
  }

  private fun handleAppUpdateInfo(info: AppUpdateInfo, silent: Boolean) {
    if (info.installStatus() == InstallStatus.DOWNLOADED) {
      _updateState.value = AppUpdateUiState.DownloadedReadyToInstall
      return
    }

    val availability = info.updateAvailability()
    val flexibleAllowed = info.isUpdateTypeAllowed(AppUpdateType.FLEXIBLE)
    val immediateAllowed = info.isUpdateTypeAllowed(AppUpdateType.IMMEDIATE)

    if (
      availability == UpdateAvailability.UPDATE_AVAILABLE &&
        (flexibleAllowed || immediateAllowed)
    ) {
      _updateState.value = AppUpdateUiState.UpdateAvailable(
        availableVersionCode = info.availableVersionCode(),
        updatePriority = info.updatePriority(),
        isFlexibleAllowed = flexibleAllowed,
        isImmediateAllowed = immediateAllowed,
        appUpdateInfo = info,
      )
    } else if (!silent) {
      _updateState.value = AppUpdateUiState.UpToDate
    }
  }

  private fun friendlyErrorMessage(error: Exception): String {
    val installEx = error as? InstallException
    return when (installEx?.errorCode) {
      InstallErrorCode.ERROR_APP_NOT_OWNED ->
        "Installed outside Google Play — Play Store manages in-app updates for Play installs."
      InstallErrorCode.ERROR_PLAY_STORE_NOT_FOUND ->
        "Google Play Store is unavailable on this device."
      InstallErrorCode.ERROR_API_NOT_AVAILABLE ->
        "In-app updates are not supported on this Android version."
      else ->
        "Update check unavailable right now (requires Google Play Store release)."
    }
  }
}
