package com.example.cloud

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.connectivity.BluetoothRemoteDevice
import com.example.connectivity.WifiSmartDevice
import com.example.ir.IrProtocolEncoder
import com.example.ir.RemoteDevicePreset
import com.example.ir.RemoteKey
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface CloudRemotesUiState {
  data object Loading : CloudRemotesUiState
  data class Success(val remotes: List<CloudSavedRemote>) : CloudRemotesUiState
  data class Error(val message: String) : CloudRemotesUiState
}

sealed interface CloudIrCatalogUiState {
  data object Loading : CloudIrCatalogUiState
  data class Success(val remotes: List<IrRemoteModel>) : CloudIrCatalogUiState
  data class Error(val message: String) : CloudIrCatalogUiState
}

class CloudSyncViewModel(
  private val repository: CloudRemoteRepository,
  private val userId: String,
) : ViewModel() {

  val remotesState: StateFlow<CloudRemotesUiState> =
    repository
      .observeSavedRemotes(userId)
      .map<List<CloudSavedRemote>, CloudRemotesUiState> { CloudRemotesUiState.Success(it) }
      .catch { error ->
        val firestoreError =
          generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError != null) {
          FirestoreErrorHandler.logFirestoreError(
            firestoreError,
            OperationType.LIST,
            "users/$userId/saved_remotes",
          )
          emit(
            CloudRemotesUiState.Error(
              firestoreError.localizedMessage ?: "Unable to sync cloud remotes."
            )
          )
        } else if (error is CancellationException) {
          throw error
        } else {
          FirestoreErrorHandler.logFirestoreError(
            error,
            OperationType.LIST,
            "users/$userId/saved_remotes",
          )
          emit(CloudRemotesUiState.Error(error.localizedMessage ?: "Cloud sync error."))
        }
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = CloudRemotesUiState.Loading,
      )

  private val _isSaving = MutableStateFlow(false)
  val isSaving: StateFlow<Boolean> = _isSaving.asStateFlow()

  private val _cloudNotice = MutableStateFlow<String?>(null)
  val cloudNotice: StateFlow<String?> = _cloudNotice.asStateFlow()

  private val _cloudNoticeId = MutableStateFlow(0L)
  val cloudNoticeId: StateFlow<Long> = _cloudNoticeId.asStateFlow()

  fun saveIrPreset(preset: RemoteDevicePreset, customName: String = preset.fullTitle) {
    launchSave(
      SaveRemoteRequest(
        name = customName.ifBlank { preset.fullTitle },
        transportType = "IR",
        subtitle = "${preset.brand} · ${preset.protocol.displayName} · ${preset.carrierHz / 1000} kHz",
        presetId = preset.id,
      )
    )
  }

  fun saveWifiProfile(
    name: String,
    host: String,
    port: Int,
    protocolName: String,
    endpoint: String,
    method: String,
  ) {
    val cleanHost = host.trim()
    if (cleanHost.isEmpty()) {
      emitNotice("Enter or select a Wi-Fi IP before saving to cloud.")
      return
    }
    launchSave(
      SaveRemoteRequest(
        name = name.trim().ifEmpty { "Wi-Fi $cleanHost" },
        transportType = "WIFI",
        subtitle = "$cleanHost:$port · ${method.uppercase()} ${endpoint.ifBlank { "/power/toggle" }}",
        wifiHost = cleanHost,
        wifiPort = port.coerceIn(1, 65535),
        wifiProtocol = protocolName,
        wifiEndpoint = endpoint.trim().ifEmpty { "/power/toggle" },
        wifiMethod = if (method.equals("GET", ignoreCase = true)) "GET" else "POST",
      )
    )
  }

  fun saveWifiDevice(device: WifiSmartDevice, endpoint: String, method: String) {
    saveWifiProfile(
      name = device.name,
      host = device.host,
      port = device.port,
      protocolName = device.protocol.name,
      endpoint = endpoint,
      method = method,
    )
  }

  fun saveBleProfile(
    name: String,
    mac: String,
    serviceUuid: String,
    charUuid: String,
    payload: String,
  ) {
    val cleanMac = mac.trim()
    if (cleanMac.isEmpty()) {
      emitNotice("Connect or enter a Bluetooth MAC address before saving to cloud.")
      return
    }
    val shortChar = charUuid.trim().take(8).ifEmpty { "GATT" }
    launchSave(
      SaveRemoteRequest(
        name = name.trim().ifEmpty { "BLE $cleanMac" },
        transportType = "BLUETOOTH",
        subtitle = "$cleanMac · $shortChar · ${payload.trim().ifEmpty { "CC 23 33" }}",
        bleMac = cleanMac,
        bleServiceUuid = serviceUuid.trim(),
        bleCharUuid = charUuid.trim(),
        blePayload = payload.trim().ifEmpty { "CC 23 33" },
      )
    )
  }

  fun saveBleDevice(
    device: BluetoothRemoteDevice,
    serviceUuid: String,
    charUuid: String,
    payload: String,
  ) {
    saveBleProfile(
      name = device.name,
      mac = device.address,
      serviceUuid = serviceUuid,
      charUuid = charUuid,
      payload = payload,
    )
  }

  fun deleteRemote(remote: CloudSavedRemote) {
    viewModelScope.launch {
      repository.deleteRemote(remote.id).fold(
        onSuccess = { emitNotice("Removed \"${remote.name}\" from cloud.") },
        onFailure = { err -> emitNotice(err.localizedMessage ?: "Failed to remove remote.") },
      )
    }
  }

  private val _cloudIrCatalogState =
    MutableStateFlow<CloudIrCatalogUiState>(CloudIrCatalogUiState.Loading)
  val cloudIrCatalogState: StateFlow<CloudIrCatalogUiState> = _cloudIrCatalogState.asStateFlow()

  private val _isPublishingCatalog = MutableStateFlow(false)
  val isPublishingCatalog: StateFlow<Boolean> = _isPublishingCatalog.asStateFlow()

  init {
    refreshIrCatalog()
  }

  fun refreshIrCatalog() {
    _cloudIrCatalogState.value = CloudIrCatalogUiState.Loading
    repository.getAllRemotes(
      onSuccess = { remotes ->
        _cloudIrCatalogState.value = CloudIrCatalogUiState.Success(remotes)
      },
      onFailure = { errorMsg ->
        _cloudIrCatalogState.value = CloudIrCatalogUiState.Error(errorMsg)
      },
    )
  }

  fun publishPresetToIrCatalog(preset: RemoteDevicePreset) {
    if (_isPublishingCatalog.value) return
    val keysToExport =
      listOf(
        RemoteKey.POWER,
        RemoteKey.MUTE,
        RemoteKey.VOL_UP,
        RemoteKey.VOL_DOWN,
        RemoteKey.CH_UP,
        RemoteKey.CH_DOWN,
        RemoteKey.UP,
        RemoteKey.DOWN,
        RemoteKey.LEFT,
        RemoteKey.RIGHT,
        RemoteKey.OK,
        RemoteKey.INPUT,
        RemoteKey.BACK,
        RemoteKey.HOME,
        RemoteKey.MENU,
        RemoteKey.INFO,
      )

    val buttonsMap: Map<String, List<Long>> =
      buildMap {
        keysToExport.forEach { key ->
          val spec = preset.commands[key] ?: return@forEach
          val pulses =
            IrProtocolEncoder.encodePresetCommand(
              preset = preset,
              spec = spec,
              rc5ToggleBit = false,
              repeatBoost = false,
            ).pattern.map { it.toLong() }
          if (pulses.size >= 2) {
            put(key.name, pulses)
          }
        }
      }

    viewModelScope.launch {
      _isPublishingCatalog.value = true
      repository.publishIrRemote(
        brand = preset.brand,
        deviceName = preset.fullTitle,
        category = preset.category.name,
        protocol = preset.protocol.name,
        frequency = preset.carrierHz,
        buttons = buttonsMap,
      ).fold(
        onSuccess = {
          emitNotice("Published \"${preset.fullTitle}\" (${buttonsMap.size} keys) to ir_remotes.")
          refreshIrCatalog()
        },
        onFailure = { err ->
          emitNotice(err.localizedMessage ?: "Failed to publish IR remote.")
        },
      )
      _isPublishingCatalog.value = false
    }
  }

  fun deleteFromIrCatalog(remote: IrRemoteModel) {
    viewModelScope.launch {
      repository.deleteIrRemote(remote.id).fold(
        onSuccess = {
          emitNotice("Deleted \"${remote.displayTitle()}\" from ir_remotes.")
          refreshIrCatalog()
        },
        onFailure = { err ->
          emitNotice(err.localizedMessage ?: "Failed to delete cloud IR remote.")
        },
      )
    }
  }

  private fun launchSave(request: SaveRemoteRequest) {
    if (_isSaving.value) return
    viewModelScope.launch {
      _isSaving.value = true
      repository.saveRemote(request).fold(
        onSuccess = { emitNotice("Saved \"${request.name}\" to PulseIR Cloud.") },
        onFailure = { err -> emitNotice(err.localizedMessage ?: "Cloud save failed.") },
      )
      _isSaving.value = false
    }
  }

  private fun emitNotice(message: String) {
    _cloudNotice.value = message
    _cloudNoticeId.value += 1L
  }
}
