package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.connectivity.BleWritableTarget
import com.example.connectivity.BluetoothHardwareStatus
import com.example.connectivity.BluetoothRemoteController
import com.example.connectivity.BluetoothRemoteDevice
import com.example.connectivity.WifiNetworkStatus
import com.example.connectivity.WifiRemoteController
import com.example.connectivity.WifiSmartDevice
import com.example.connectivity.WifiTvProtocol
import com.example.data.PulseIrPreferences
import com.example.data.PulseIrSettings
import com.example.ir.AcFanSpeed
import com.example.ir.AcMode
import com.example.ir.AcState
import com.example.ir.DeviceCategory
import com.example.ir.IrBlasterController
import com.example.ir.IrDeviceCatalog
import com.example.ir.IrHardwareInfo
import com.example.ir.IrProtocolEncoder
import com.example.ir.IrTransmissionEvent
import com.example.ir.RemoteDevicePreset
import com.example.ir.RemoteKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicLong

enum class PulseIrTab(val route: String) {
  REMOTE("remote"),
  CONNECT("connect"),
  DEVICES("devices"),
  LAB("ir_lab"),
}

enum class TransportMode(val shortLabel: String) {
  IR("IR"),
  WIFI("Wi-Fi"),
  BLUETOOTH("Bluetooth"),
}

data class PulseIrUiState(
  val hardwareInfo: IrHardwareInfo = IrHardwareInfo(false, emptyList(), false),
  val settings: PulseIrSettings = PulseIrSettings(),
  val activeDevice: RemoteDevicePreset = IrDeviceCatalog.presets.first(),
  val activeCloudIrRemote: com.example.cloud.IrRemoteModel? = null,
  val allDevices: List<RemoteDevicePreset> = IrDeviceCatalog.presets,
  val acStates: Map<String, AcState> = emptyMap(),
  val fanSpeedLevel: Int = 3,
  val fanOscillating: Boolean = true,
  val lastEvent: IrTransmissionEvent? = null,
  val pulseTriggerId: Long = 0L,
  val history: List<IrTransmissionEvent> = emptyList(),
  val activeTab: PulseIrTab = PulseIrTab.REMOTE,
  val transportMode: TransportMode = TransportMode.IR,
  val selectedCategory: DeviceCategory? = null,
  val searchQuery: String = "",
  val numpadVisible: Boolean = false,
  val customInputText: String = IrProtocolEncoder.SAMPLE_NEC_PRONTO,
  val customCarrierHz: Int = 38000,
  val customInputError: String? = null,
  // Wi-Fi Smart TV State
  val wifiStatus: WifiNetworkStatus = WifiNetworkStatus(false, false, "Checking Wi-Fi…"),
  val isWifiScanning: Boolean = false,
  val wifiDevices: List<WifiSmartDevice> = emptyList(),
  val selectedWifiDevice: WifiSmartDevice? = null,
  val manualWifiHost: String = "",
  val manualWifiPort: String = "80",
  val manualWifiProtocol: WifiTvProtocol = WifiTvProtocol.TASMOTA_IOT,
  val customWifiEndpoint: String = "/cm?cmnd=Power%20TOGGLE",
  val customWifiMethod: String = "POST",
  val isSendingHttpCommand: Boolean = false,
  // Bluetooth Remote State
  val bluetoothStatus: BluetoothHardwareStatus =
    BluetoothHardwareStatus(false, false, false, "Checking Bluetooth…"),
  val isBluetoothScanning: Boolean = false,
  val isBluetoothConnecting: Boolean = false,
  val pairedBluetoothDevices: List<BluetoothRemoteDevice> = emptyList(),
  val discoveredBluetoothDevices: List<BluetoothRemoteDevice> = emptyList(),
  val connectedBluetoothDevice: BluetoothRemoteDevice? = null,
  val bleManualMac: String = "",
  val bleWritableTargets: List<BleWritableTarget> = emptyList(),
  val bleServiceUuid: String = BluetoothRemoteController.SMART_BULB_SERVICE_UUID,
  val bleCharUuid: String = BluetoothRemoteController.SMART_BULB_CHAR_UUID,
  val bleCommandPayload: String = "CC 23 33",
  val connectivityNotice: String? = null,
  val connectivityNoticeId: Long = 0L,
) {
  val pinnedDevices: List<RemoteDevicePreset>
    get() = allDevices.filter { settings.pinnedDeviceIds.contains(it.id) }
      .ifEmpty { listOf(activeDevice) }

  val activeAcState: AcState
    get() = acStates[activeDevice.id] ?: AcState()

  val filteredDevices: List<RemoteDevicePreset>
    get() = allDevices.filter { device ->
      val categoryMatches = selectedCategory == null || device.category == selectedCategory
      val query = searchQuery.trim()
      val queryMatches =
        query.isEmpty() ||
          device.brand.contains(query, ignoreCase = true) ||
          device.modelSeries.contains(query, ignoreCase = true) ||
          device.category.displayName.contains(query, ignoreCase = true) ||
          device.protocol.displayName.contains(query, ignoreCase = true)
      categoryMatches && queryMatches
    }
}

class PulseIrViewModel(application: Application) : AndroidViewModel(application) {

  private val irController = IrBlasterController(application)
  private val wifiController = WifiRemoteController(application)
  private val bluetoothController = BluetoothRemoteController(application)
  private val preferences = PulseIrPreferences(application)
  private val eventIdCounter = AtomicLong(1L)
  private val noticeIdCounter = AtomicLong(1L)
  private var rc5ToggleBit = false

  private val _uiState =
    MutableStateFlow(
      PulseIrUiState(
        hardwareInfo = irController.inspectHardware(),
        wifiStatus = wifiController.inspectWifiStatus(),
        bluetoothStatus = bluetoothController.inspectStatus(),
        pairedBluetoothDevices = bluetoothController.getPairedDevices(),
      )
    )
  val uiState: StateFlow<PulseIrUiState> = _uiState.asStateFlow()

  init {
    viewModelScope.launch {
      preferences.settingsFlow.collect { loadedSettings ->
        val resolvedDevice = IrDeviceCatalog.findById(loadedSettings.activeDeviceId)
        _uiState.update { current ->
          current.copy(
            settings = loadedSettings,
            activeDevice = resolvedDevice,
          )
        }
      }
    }
  }

  override fun onCleared() {
    bluetoothController.cleanup()
    super.onCleared()
  }

  fun refreshHardwareInfo() {
    _uiState.update {
      it.copy(
        hardwareInfo = irController.inspectHardware(),
        wifiStatus = wifiController.inspectWifiStatus(),
        bluetoothStatus = bluetoothController.inspectStatus(),
        pairedBluetoothDevices = bluetoothController.getPairedDevices(),
      )
    }
  }

  fun selectTab(tab: PulseIrTab) {
    _uiState.update { it.copy(activeTab = tab, numpadVisible = false) }
    if (tab == PulseIrTab.CONNECT) {
      refreshHardwareInfo()
    }
  }

  fun selectTransportMode(mode: TransportMode) {
    _uiState.update { it.copy(transportMode = mode) }
    if (mode != TransportMode.IR) {
      refreshHardwareInfo()
    }
  }

  fun setNumpadVisible(visible: Boolean) {
    _uiState.update { it.copy(numpadVisible = visible) }
  }

  fun selectDevice(device: RemoteDevicePreset, switchToRemoteTab: Boolean = false) {
    _uiState.update { current ->
      current.copy(
        activeDevice = device,
        activeCloudIrRemote = null,
        transportMode = TransportMode.IR,
        activeTab = if (switchToRemoteTab) PulseIrTab.REMOTE else current.activeTab,
        numpadVisible = false,
      )
    }
    viewModelScope.launch {
      preferences.setActiveDeviceId(device.id)
    }
  }

  fun selectCloudIrRemote(
    remote: com.example.cloud.IrRemoteModel,
    switchToRemoteTab: Boolean = true,
  ) {
    _uiState.update { current ->
      current.copy(
        activeCloudIrRemote = remote,
        transportMode = TransportMode.IR,
        activeTab = if (switchToRemoteTab) PulseIrTab.REMOTE else current.activeTab,
        numpadVisible = false,
      )
    }
    postNotice("${remote.displayTitle()} selected from ir_remotes.")
  }

  fun togglePinDevice(deviceId: String) {
    viewModelScope.launch {
      preferences.togglePinnedDevice(deviceId)
    }
  }

  fun applyCloudSavedRemote(remote: com.example.cloud.CloudSavedRemote) {
    when (remote.resolvedTransportMode()) {
      TransportMode.IR -> {
        val preset = remote.presetId?.let { IrDeviceCatalog.findById(it) } ?: _uiState.value.activeDevice
        _uiState.update {
          it.copy(
            transportMode = TransportMode.IR,
            activeDevice = preset,
            activeTab = PulseIrTab.REMOTE,
            numpadVisible = false,
          )
        }
        viewModelScope.launch { preferences.setActiveDeviceId(preset.id) }
        postNotice("Loaded IR remote \"${remote.name}\" from cloud.")
      }
      TransportMode.WIFI -> {
        val host = remote.wifiHost.orEmpty().trim()
        val port = remote.wifiPort ?: 80
        val protocol =
          WifiTvProtocol.entries.firstOrNull { it.name == remote.wifiProtocol }
            ?: WifiTvProtocol.TASMOTA_IOT
        val endpoint = remote.wifiEndpoint?.ifBlank { "/cm?cmnd=Power%20TOGGLE" } ?: "/cm?cmnd=Power%20TOGGLE"
        val method = if (remote.wifiMethod.equals("GET", ignoreCase = true)) "GET" else "POST"
        if (host.isNotEmpty()) {
          val wifiDevice =
            WifiSmartDevice(
              id = "cloud_${remote.id}",
              name = remote.name,
              host = host,
              port = port,
              protocol = protocol,
              discoverySource = "Cloud Sync",
            )
          _uiState.update { current ->
            current.copy(
              manualWifiHost = host,
              manualWifiPort = port.toString(),
              manualWifiProtocol = protocol,
              customWifiEndpoint = endpoint,
              customWifiMethod = method,
              wifiDevices = (listOf(wifiDevice) + current.wifiDevices).distinctBy { "${it.host}:${it.port}" },
              selectedWifiDevice = wifiDevice,
              transportMode = TransportMode.WIFI,
              activeTab = PulseIrTab.CONNECT,
            )
          }
          postNotice("Loaded Wi-Fi profile \"${remote.name}\" ($host:$port).")
        }
      }
      TransportMode.BLUETOOTH -> {
        val mac = remote.bleMac.orEmpty().trim()
        val serviceUuid = remote.bleServiceUuid?.ifBlank { BluetoothRemoteController.SMART_BULB_SERVICE_UUID }
          ?: BluetoothRemoteController.SMART_BULB_SERVICE_UUID
        val charUuid = remote.bleCharUuid?.ifBlank { BluetoothRemoteController.SMART_BULB_CHAR_UUID }
          ?: BluetoothRemoteController.SMART_BULB_CHAR_UUID
        val payload = remote.blePayload?.ifBlank { "CC 23 33" } ?: "CC 23 33"
        _uiState.update {
          it.copy(
            bleManualMac = mac,
            bleServiceUuid = serviceUuid,
            bleCharUuid = charUuid,
            bleCommandPayload = payload,
            transportMode = TransportMode.BLUETOOTH,
            activeTab = PulseIrTab.CONNECT,
          )
        }
        postNotice("Loaded BLE profile \"${remote.name}\". Tap Connect by MAC to send.")
      }
    }
  }

  fun transmitCloudIrRemotePower(remote: com.example.cloud.IrRemoteModel) {
    val pattern = remote.patternFor(RemoteKey.POWER.name)
    if (pattern != null) {
      val carrier = remote.resolvedFrequencyHz()
      dispatchTransmission(
        deviceName = remote.displayTitle(),
        commandLabel = "POWER (Cloud IR)",
        protocolLabel = remote.protocol.ifBlank { "Cloud IR" },
        hexSummary = "${pattern.size} pulses · ${carrier / 1000} kHz",
        carrierHz = carrier,
        pattern = pattern,
      )
    } else {
      val matchedPreset =
        IrDeviceCatalog.presets.firstOrNull { preset ->
          preset.brand.equals(remote.brand, ignoreCase = true) &&
            preset.category == remote.resolvedCategory()
        } ?: IrDeviceCatalog.presets.firstOrNull {
          it.brand.equals(remote.brand, ignoreCase = true)
        }
      if (matchedPreset != null) {
        pressRemoteKey(RemoteKey.POWER, targetDevice = matchedPreset)
      } else {
        postNotice("POWER code not found in \"${remote.displayTitle()}\".")
      }
    }
  }

  fun setSearchQuery(query: String) {
    _uiState.update { it.copy(searchQuery = query) }
  }

  fun selectCategoryFilter(category: DeviceCategory?) {
    _uiState.update { it.copy(selectedCategory = category) }
  }

  fun setHapticsEnabled(enabled: Boolean) {
    viewModelScope.launch { preferences.setHapticsEnabled(enabled) }
  }

  fun setDarkThemeEnabled(enabled: Boolean) {
    viewModelScope.launch { preferences.setDarkThemeEnabled(enabled) }
  }

  fun setRepeatBoostEnabled(enabled: Boolean) {
    viewModelScope.launch { preferences.setRepeatBoostEnabled(enabled) }
  }

  fun updateCustomInputText(text: String) {
    _uiState.update { it.copy(customInputText = text, customInputError = null) }
  }

  fun updateCustomCarrierHz(freqHz: Int) {
    _uiState.update { it.copy(customCarrierHz = freqHz) }
  }

  fun loadSamplePronto() {
    _uiState.update {
      it.copy(
        customInputText = IrProtocolEncoder.SAMPLE_NEC_PRONTO,
        customCarrierHz = 38000,
        customInputError = null,
      )
    }
  }

  fun loadSampleRaw() {
    _uiState.update {
      it.copy(
        customInputText = IrProtocolEncoder.SAMPLE_RAW_MICROSECONDS,
        customCarrierHz = 38000,
        customInputError = null,
      )
    }
  }

  fun clearHistory() {
    _uiState.update { it.copy(history = emptyList()) }
  }

  // --- Wi-Fi Smart TV Actions ---

  fun updateManualWifiHost(host: String) {
    _uiState.update { it.copy(manualWifiHost = host) }
  }

  fun updateManualWifiPort(port: String) {
    _uiState.update { it.copy(manualWifiPort = port.filter { ch -> ch.isDigit() }.take(5)) }
  }

  fun updateManualWifiProtocol(protocol: WifiTvProtocol) {
    _uiState.update {
      it.copy(
        manualWifiProtocol = protocol,
        manualWifiPort = protocol.defaultPort.toString(),
      )
    }
  }

  fun updateCustomWifiEndpoint(endpoint: String) {
    _uiState.update { it.copy(customWifiEndpoint = endpoint) }
  }

  fun updateCustomWifiMethod(method: String) {
    _uiState.update { it.copy(customWifiMethod = method) }
  }

  fun applyWifiHttpPreset(endpoint: String, method: String) {
    _uiState.update {
      it.copy(
        customWifiEndpoint = endpoint,
        customWifiMethod = method,
      )
    }
  }

  fun sendCustomWifiHttpCommand() {
    val state = _uiState.value
    val host = state.manualWifiHost.trim().ifEmpty { state.selectedWifiDevice?.host.orEmpty() }
    val port = state.manualWifiPort.toIntOrNull() ?: state.selectedWifiDevice?.port ?: 80
    val endpoint = state.customWifiEndpoint.trim()
    val method = state.customWifiMethod

    if (host.isEmpty()) {
      postNotice("Enter a device IP (e.g. 192.168.1.105) before sending an HTTP command.")
      return
    }
    if (state.isSendingHttpCommand) return

    viewModelScope.launch {
      _uiState.update { it.copy(isSendingHttpCommand = true) }
      val result =
        wifiController.sendHttpCommand(
          deviceIp = host,
          port = port,
          endpoint = endpoint,
          method = method,
        )
      val eventId = eventIdCounter.getAndIncrement()
      val (ok, detail, errorMsg) =
        when (result) {
          is WifiRemoteController.SendResult.Sent -> Triple(true, result.detail, null)
          is WifiRemoteController.SendResult.Failed -> Triple(false, host, result.reason)
        }

      val event =
        IrTransmissionEvent(
          id = eventId,
          timestampMs = System.currentTimeMillis(),
          deviceName = "Wi-Fi HTTP ($host)",
          commandLabel = "$method $endpoint",
          protocolLabel = "Wi-Fi HTTP",
          hexSummary = detail,
          carrierHz = 0,
          pattern = intArrayOf(400, 400, 800, 400, 1200, 400),
          transmittedOnHardware = ok,
          errorMessage = errorMsg,
        )

      _uiState.update { current ->
        current.copy(
          isSendingHttpCommand = false,
          lastEvent = event,
          pulseTriggerId = eventId,
          history = (listOf(event) + current.history).take(30),
        )
      }
      postNotice(if (ok) detail else (errorMsg ?: "Wi-Fi HTTP request failed."))
    }
  }

  fun scanWifiDevices() {
    val status = wifiController.inspectWifiStatus()
    _uiState.update { it.copy(wifiStatus = status) }
    if (!status.isWifiConnected) {
      postNotice("Connect your phone to Wi-Fi to scan local Smart TVs.")
      return
    }
    if (_uiState.value.isWifiScanning) return

    viewModelScope.launch {
      _uiState.update { it.copy(isWifiScanning = true) }
      val devices = wifiController.discoverLanDevices()
      _uiState.update { current ->
        val merged =
          (current.wifiDevices.filter { it.discoverySource == "Manual IP" } + devices)
            .distinctBy { "${it.host}:${it.port}" }
        current.copy(
          isWifiScanning = false,
          wifiDevices = merged,
        )
      }
      if (devices.isEmpty()) {
        postNotice("No Smart TVs responded to LAN discovery. Try Connect by IP below.")
      } else {
        postNotice("Found ${devices.size} Wi-Fi Smart TV(s) on your local network.")
      }
    }
  }

  fun connectManualWifiDevice() {
    val state = _uiState.value
    val host = state.manualWifiHost.trim()
    val port = state.manualWifiPort.toIntOrNull()
    if (host.isEmpty()) {
      postNotice("Enter your Smart TV's local IP address (e.g. 192.168.1.50).")
      return
    }
    if (port == null || port !in 1..65535) {
      postNotice("Enter a valid TCP port (1–65535).")
      return
    }

    val manualDevice =
      WifiSmartDevice(
        id = "wifi_$host:$port",
        name = "${state.manualWifiProtocol.displayName} ($host)",
        host = host,
        port = port,
        protocol = state.manualWifiProtocol,
        discoverySource = "Manual IP",
      )

    _uiState.update { current ->
      val updated = (listOf(manualDevice) + current.wifiDevices).distinctBy { "${it.host}:${it.port}" }
      current.copy(
        wifiDevices = updated,
        selectedWifiDevice = manualDevice,
        transportMode = TransportMode.WIFI,
      )
    }
    postNotice("Selected ${manualDevice.name}. Switching Remote to Wi-Fi mode.")
  }

  fun selectWifiDevice(device: WifiSmartDevice, switchToRemote: Boolean = false) {
    _uiState.update {
      it.copy(
        selectedWifiDevice = device,
        transportMode = TransportMode.WIFI,
        activeTab = if (switchToRemote) PulseIrTab.REMOTE else it.activeTab,
      )
    }
    postNotice("Wi-Fi Remote target set to ${device.name}.")
  }

  fun disconnectWifiDevice() {
    _uiState.update { it.copy(selectedWifiDevice = null) }
    postNotice("Disconnected Wi-Fi TV target.")
  }

  // --- Bluetooth Remote Actions ---

  fun onBluetoothPermissionsResult(granted: Boolean) {
    refreshHardwareInfo()
    if (granted) {
      postNotice("Bluetooth permissions granted. Paired devices loaded.")
    } else {
      postNotice("Bluetooth permissions denied. Enable them to scan or connect.")
    }
  }

  fun startBluetoothScan() {
    val status = bluetoothController.inspectStatus()
    _uiState.update {
      it.copy(
        bluetoothStatus = status,
        pairedBluetoothDevices = bluetoothController.getPairedDevices(),
      )
    }
    if (!status.hasRequiredPermissions || !status.isEnabled) {
      postNotice(status.summary)
      return
    }

    _uiState.update { it.copy(isBluetoothScanning = true, discoveredBluetoothDevices = emptyList()) }
    val result =
      bluetoothController.startScan(
        onDeviceFound = { device ->
          _uiState.update { current ->
            val updated = (current.discoveredBluetoothDevices + device).distinctBy { it.address }
            current.copy(discoveredBluetoothDevices = updated)
          }
        },
        onScanFinished = {
          _uiState.update { it.copy(isBluetoothScanning = false) }
        },
      )

    if (result is BluetoothRemoteController.ActionResult.Failed) {
      _uiState.update { it.copy(isBluetoothScanning = false) }
      postNotice(result.reason)
    }
  }

  fun stopBluetoothScan() {
    bluetoothController.stopScan()
    _uiState.update { it.copy(isBluetoothScanning = false) }
  }

  fun updateBleManualMac(mac: String) {
    _uiState.update { it.copy(bleManualMac = mac.uppercase().take(17)) }
  }

  fun updateBleServiceUuid(uuid: String) {
    _uiState.update { it.copy(bleServiceUuid = uuid) }
  }

  fun updateBleCharUuid(uuid: String) {
    _uiState.update { it.copy(bleCharUuid = uuid) }
  }

  fun updateBleCommandPayload(payload: String) {
    _uiState.update { it.copy(bleCommandPayload = payload) }
  }

  fun selectBleWritableTarget(target: BleWritableTarget) {
    _uiState.update {
      it.copy(
        bleServiceUuid = target.serviceUuid,
        bleCharUuid = target.characteristicUuid,
      )
    }
  }

  fun triggerBleSmartBulbPreset(turnOn: Boolean) {
    val payload = if (turnOn) "CC 23 33" else "CC 24 33"
    _uiState.update {
      it.copy(
        bleServiceUuid = BluetoothRemoteController.SMART_BULB_SERVICE_UUID,
        bleCharUuid = BluetoothRemoteController.SMART_BULB_CHAR_UUID,
        bleCommandPayload = payload,
      )
    }
    if (_uiState.value.connectedBluetoothDevice != null) {
      sendCustomBleGattCommand()
    } else {
      postNotice("Smart Bulb ${if (turnOn) "ON" else "OFF"} ($payload) loaded. Connect a BLE device to send.")
    }
  }

  fun connectBluetoothByMac() {
    val mac = _uiState.value.bleManualMac.trim()
    if (mac.isEmpty()) {
      postNotice("Enter a Bluetooth MAC address (e.g. AA:BB:CC:DD:EE:FF).")
      return
    }
    connectBluetoothDevice(
      BluetoothRemoteDevice(
        address = mac,
        name = "BLE Device ($mac)",
        isPaired = false,
        isBle = true,
      )
    )
  }

  fun connectBluetoothDevice(device: BluetoothRemoteDevice) {
    if (_uiState.value.isBluetoothConnecting) return
    viewModelScope.launch {
      _uiState.update { it.copy(isBluetoothConnecting = true, isBluetoothScanning = false) }
      val result =
        bluetoothController.connectToDevice(
          macAddress = device.address,
          displayName = device.name,
          onUnexpectedDisconnect = {
            _uiState.update { s ->
              s.copy(
                connectedBluetoothDevice = null,
                bleWritableTargets = emptyList(),
                bluetoothStatus = bluetoothController.inspectStatus(),
                pairedBluetoothDevices = bluetoothController.getPairedDevices(),
              )
            }
          },
        )
      when (result) {
        is BluetoothRemoteController.ActionResult.Success -> {
          val firstTarget = result.writableTargets.firstOrNull()
          _uiState.update {
            it.copy(
              isBluetoothConnecting = false,
              connectedBluetoothDevice = device.copy(isConnected = true),
              bleWritableTargets = result.writableTargets,
              bleServiceUuid = firstTarget?.serviceUuid ?: it.bleServiceUuid,
              bleCharUuid = firstTarget?.characteristicUuid ?: it.bleCharUuid,
              transportMode = TransportMode.BLUETOOTH,
              bluetoothStatus = bluetoothController.inspectStatus(),
              pairedBluetoothDevices = bluetoothController.getPairedDevices(),
            )
          }
          postNotice(result.detail)
        }
        is BluetoothRemoteController.ActionResult.Failed -> {
          _uiState.update {
            it.copy(
              isBluetoothConnecting = false,
              connectedBluetoothDevice = null,
              bleWritableTargets = emptyList(),
              bluetoothStatus = bluetoothController.inspectStatus(),
              pairedBluetoothDevices = bluetoothController.getPairedDevices(),
            )
          }
          postNotice(result.reason)
        }
      }
    }
  }

  fun sendCustomBleGattCommand() {
    val state = _uiState.value
    val parsed = BluetoothRemoteController.parseCommandBytes(state.bleCommandPayload)
    val bytes =
      parsed.getOrElse { err ->
        postNotice(err.message ?: "Invalid BLE payload.")
        return
      }

    viewModelScope.launch {
      val result =
        bluetoothController.sendBluetoothCommand(
          serviceUuid = state.bleServiceUuid,
          charUuid = state.bleCharUuid,
          commandBytes = bytes,
        )
      val eventId = eventIdCounter.getAndIncrement()
      val (ok, detail, errorMsg) =
        when (result) {
          is BluetoothRemoteController.ActionResult.Success -> Triple(true, result.detail, null)
          is BluetoothRemoteController.ActionResult.Failed ->
            Triple(false, state.bleCharUuid.take(8), result.reason)
        }

      val event =
        IrTransmissionEvent(
          id = eventId,
          timestampMs = System.currentTimeMillis(),
          deviceName = state.connectedBluetoothDevice?.name ?: "BLE GATT",
          commandLabel = "GATT Write (${bytes.size}B)",
          protocolLabel = "BLE GATT",
          hexSummary = detail,
          carrierHz = 0,
          pattern = intArrayOf(600, 300, 600, 300, 900, 300),
          transmittedOnHardware = ok,
          errorMessage = errorMsg,
        )

      _uiState.update { current ->
        current.copy(
          lastEvent = event,
          pulseTriggerId = eventId,
          history = (listOf(event) + current.history).take(30),
        )
      }
      postNotice(if (ok) detail else (errorMsg ?: "BLE GATT write failed."))
    }
  }

  fun disconnectBluetoothDevice() {
    bluetoothController.disconnect()
    _uiState.update {
      it.copy(
        connectedBluetoothDevice = null,
        bleWritableTargets = emptyList(),
        bluetoothStatus = bluetoothController.inspectStatus(),
        pairedBluetoothDevices = bluetoothController.getPairedDevices(),
      )
    }
    postNotice("Bluetooth GATT disconnected.")
  }

  // --- Remote Key Dispatch (IR / Wi-Fi / Bluetooth) ---

  fun pressRemoteKey(key: RemoteKey, targetDevice: RemoteDevicePreset? = null) {
    val state = _uiState.value

    // If explicitly testing an IR catalog preset, always use IR Blaster
    if (targetDevice == null && state.transportMode == TransportMode.WIFI) {
      dispatchWifiKey(key)
      return
    }
    if (targetDevice == null && state.transportMode == TransportMode.BLUETOOTH) {
      dispatchBluetoothKey(key)
      return
    }

    val cloudRemote = if (targetDevice == null) state.activeCloudIrRemote else null
    if (cloudRemote != null) {
      val pattern = cloudRemote.patternFor(key.name)
      if (pattern != null) {
        val freq = cloudRemote.resolvedFrequencyHz()
        dispatchTransmission(
          deviceName = cloudRemote.displayTitle(),
          commandLabel = key.name,
          protocolLabel = "Cloud IR · ${cloudRemote.protocol}",
          hexSummary = "${pattern.size} pulses · ${freq / 1000} kHz",
          carrierHz = freq,
          pattern = pattern,
        )
      } else {
        postNotice("${key.name} code is not defined in ${cloudRemote.displayTitle()}.")
      }
      return
    }

    val device = targetDevice ?: state.activeDevice

    if (device.category == DeviceCategory.AC) {
      handleAcKey(device, key)
      return
    }

    if (device.category == DeviceCategory.FAN) {
      when (key) {
        RemoteKey.FAN_SPEED -> _uiState.update {
          it.copy(fanSpeedLevel = if (it.fanSpeedLevel >= 5) 1 else it.fanSpeedLevel + 1)
        }
        RemoteKey.VOL_UP -> _uiState.update {
          it.copy(fanSpeedLevel = (it.fanSpeedLevel + 1).coerceAtMost(5))
        }
        RemoteKey.VOL_DOWN -> _uiState.update {
          it.copy(fanSpeedLevel = (it.fanSpeedLevel - 1).coerceAtLeast(1))
        }
        RemoteKey.FAN_OSCILLATE -> _uiState.update {
          it.copy(fanOscillating = !it.fanOscillating)
        }
        else -> Unit
      }
    }

    val spec = device.commands[key] ?: return
    val toggle = rc5ToggleBit
    rc5ToggleBit = !rc5ToggleBit

    val encoded =
      IrProtocolEncoder.encodePresetCommand(
        preset = device,
        spec = spec,
        rc5ToggleBit = toggle,
        repeatBoost = state.settings.repeatBoostEnabled,
      )

    dispatchTransmission(
      deviceName = device.fullTitle,
      commandLabel = spec.label,
      protocolLabel = encoded.protocolLabel,
      hexSummary = encoded.hexSummary,
      carrierHz = encoded.carrierHz,
      pattern = encoded.pattern,
    )
  }

  private fun dispatchWifiKey(key: RemoteKey) {
    val target = _uiState.value.selectedWifiDevice
    if (target == null) {
      postNotice("No Wi-Fi Smart TV selected. Open the Connect tab to scan or enter an IP.")
      return
    }
    viewModelScope.launch {
      val result = wifiController.sendCommand(target, key)
      val eventId = eventIdCounter.getAndIncrement()
      val (ok, detail, errorMsg) =
        when (result) {
          is WifiRemoteController.SendResult.Sent -> Triple(true, result.detail, null)
          is WifiRemoteController.SendResult.Failed -> Triple(false, target.host, result.reason)
        }

      val event =
        IrTransmissionEvent(
          id = eventId,
          timestampMs = System.currentTimeMillis(),
          deviceName = target.name,
          commandLabel = key.shortLabel,
          protocolLabel = "Wi-Fi · ${target.protocol.displayName}",
          hexSummary = detail,
          carrierHz = 0,
          pattern = intArrayOf(400, 400, 800, 400, 1200, 400),
          transmittedOnHardware = ok,
          errorMessage = errorMsg,
        )

      _uiState.update { current ->
        current.copy(
          lastEvent = event,
          pulseTriggerId = eventId,
          history = (listOf(event) + current.history).take(30),
        )
      }
    }
  }

  private fun dispatchBluetoothKey(key: RemoteKey) {
    val state = _uiState.value
    val target = state.connectedBluetoothDevice
    if (target == null) {
      postNotice("No BLE GATT device connected. Connect in the Connect tab first.")
      return
    }
    viewModelScope.launch {
      val result =
        bluetoothController.sendRemoteKeyOverBle(
          key = key,
          preferredServiceUuid = state.bleServiceUuid,
          preferredCharUuid = state.bleCharUuid,
        )
      val eventId = eventIdCounter.getAndIncrement()
      val (ok, detail, errorMsg) =
        when (result) {
          is BluetoothRemoteController.ActionResult.Success -> Triple(true, result.detail, null)
          is BluetoothRemoteController.ActionResult.Failed -> Triple(false, target.address, result.reason)
        }

      val event =
        IrTransmissionEvent(
          id = eventId,
          timestampMs = System.currentTimeMillis(),
          deviceName = target.name,
          commandLabel = key.shortLabel,
          protocolLabel = "BLE GATT",
          hexSummary = detail,
          carrierHz = 0,
          pattern = intArrayOf(600, 300, 600, 300, 900, 300),
          transmittedOnHardware = ok,
          errorMessage = errorMsg,
        )

      _uiState.update { current ->
        current.copy(
          lastEvent = event,
          pulseTriggerId = eventId,
          history = (listOf(event) + current.history).take(30),
          bluetoothStatus = bluetoothController.inspectStatus(),
        )
      }
    }
  }

  private fun handleAcKey(device: RemoteDevicePreset, key: RemoteKey) {
    val currentAc = _uiState.value.acStates[device.id] ?: AcState()
    val updatedAc =
      when (key) {
        RemoteKey.POWER -> currentAc.copy(isPoweredOn = !currentAc.isPoweredOn)
        RemoteKey.AC_TEMP_UP ->
          currentAc.copy(
            isPoweredOn = true,
            temperatureC = (currentAc.temperatureC + 1).coerceAtMost(30),
          )
        RemoteKey.AC_TEMP_DOWN ->
          currentAc.copy(
            isPoweredOn = true,
            temperatureC = (currentAc.temperatureC - 1).coerceAtLeast(16),
          )
        RemoteKey.AC_MODE -> {
          val modes = AcMode.entries
          val nextMode = modes[(modes.indexOf(currentAc.mode) + 1) % modes.size]
          currentAc.copy(isPoweredOn = true, mode = nextMode)
        }
        RemoteKey.AC_FAN -> {
          val speeds = AcFanSpeed.entries
          val nextSpeed = speeds[(speeds.indexOf(currentAc.fanSpeed) + 1) % speeds.size]
          currentAc.copy(isPoweredOn = true, fanSpeed = nextSpeed)
        }
        RemoteKey.AC_SWING -> currentAc.copy(isPoweredOn = true, swingOn = !currentAc.swingOn)
        RemoteKey.AC_TURBO ->
          currentAc.copy(
            isPoweredOn = true,
            turboOn = !currentAc.turboOn,
            sleepOn = if (!currentAc.turboOn) false else currentAc.sleepOn,
          )
        RemoteKey.AC_SLEEP ->
          currentAc.copy(
            isPoweredOn = true,
            sleepOn = !currentAc.sleepOn,
            turboOn = if (!currentAc.sleepOn) false else currentAc.turboOn,
          )
        else -> currentAc
      }

    _uiState.update { s ->
      s.copy(acStates = s.acStates + (device.id to updatedAc))
    }

    val encoded = IrProtocolEncoder.encodeAcState(device, updatedAc)
    val cmdSummary =
      if (!updatedAc.isPoweredOn) {
        "Power OFF"
      } else {
        "${key.shortLabel} · ${updatedAc.temperatureC}°C ${updatedAc.mode.displayName}"
      }

    dispatchTransmission(
      deviceName = device.fullTitle,
      commandLabel = cmdSummary,
      protocolLabel = encoded.protocolLabel,
      hexSummary = encoded.hexSummary,
      carrierHz = encoded.carrierHz,
      pattern = encoded.pattern,
    )
  }

  fun transmitCustomInput() {
    val state = _uiState.value
    val raw = state.customInputText.trim()
    if (raw.isEmpty()) {
      _uiState.update { it.copy(customInputError = "Enter a Pronto Hex code or raw µs timings.") }
      return
    }

    val looksLikePronto =
      raw.startsWith("0000") || raw.any { it in 'a'..'f' || it in 'A'..'F' }

    if (looksLikePronto) {
      val parsed = IrProtocolEncoder.parseProntoHex(raw)
      parsed.fold(
        onSuccess = { (carrierHz, pattern) ->
          _uiState.update { it.copy(customInputError = null, customCarrierHz = carrierHz) }
          dispatchTransmission(
            deviceName = "IR Signal Lab",
            commandLabel = "Pronto Hex (${pattern.size} pulses)",
            protocolLabel = "Pronto CCF",
            hexSummary = raw.take(23).uppercase(),
            carrierHz = carrierHz,
            pattern = pattern,
          )
        },
        onFailure = { err ->
          _uiState.update { it.copy(customInputError = err.message ?: "Invalid Pronto Hex.") }
        },
      )
    } else {
      val parsed = IrProtocolEncoder.parseRawMicroseconds(raw)
      parsed.fold(
        onSuccess = { pattern ->
          _uiState.update { it.copy(customInputError = null) }
          dispatchTransmission(
            deviceName = "IR Signal Lab",
            commandLabel = "Raw Burst (${pattern.size} pulses)",
            protocolLabel = "Raw µs",
            hexSummary = "${pattern.take(4).joinToString(",")}…",
            carrierHz = state.customCarrierHz,
            pattern = pattern,
          )
        },
        onFailure = { err ->
          _uiState.update { it.copy(customInputError = err.message ?: "Invalid raw µs pattern.") }
        },
      )
    }
  }

  fun replayEvent(event: IrTransmissionEvent) {
    if (event.carrierHz <= 0) {
      postNotice("Replay is available for IR pulse frames.")
      return
    }
    dispatchTransmission(
      deviceName = event.deviceName,
      commandLabel = "${event.commandLabel} (Replay)",
      protocolLabel = event.protocolLabel,
      hexSummary = event.hexSummary,
      carrierHz = event.carrierHz,
      pattern = event.pattern,
    )
  }

  private fun dispatchTransmission(
    deviceName: String,
    commandLabel: String,
    protocolLabel: String,
    hexSummary: String,
    carrierHz: Int,
    pattern: IntArray,
  ) {
    viewModelScope.launch {
      val result =
        withContext(Dispatchers.IO) {
          irController.transmit(carrierHz, pattern)
        }

      val eventId = eventIdCounter.getAndIncrement()
      val (onHardware, errorMsg) =
        when (result) {
          IrBlasterController.TransmitResult.TransmittedOnHardware -> true to null
          IrBlasterController.TransmitResult.NoIrHardware -> false to null
          is IrBlasterController.TransmitResult.Failed -> false to result.reason
        }

      val event =
        IrTransmissionEvent(
          id = eventId,
          timestampMs = System.currentTimeMillis(),
          deviceName = deviceName,
          commandLabel = commandLabel,
          protocolLabel = protocolLabel,
          hexSummary = hexSummary,
          carrierHz = carrierHz,
          pattern = pattern,
          transmittedOnHardware = onHardware,
          errorMessage = errorMsg,
        )

      _uiState.update { current ->
        current.copy(
          lastEvent = event,
          pulseTriggerId = eventId,
          history = (listOf(event) + current.history).take(30),
        )
      }
    }
  }

  private fun postNotice(message: String) {
    _uiState.update {
      it.copy(
        connectivityNotice = message,
        connectivityNoticeId = noticeIdCounter.getAndIncrement(),
      )
    }
  }
}
