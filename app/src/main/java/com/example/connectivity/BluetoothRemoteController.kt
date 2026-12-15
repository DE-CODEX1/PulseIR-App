package com.example.connectivity

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.BluetoothStatusCodes
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.ir.RemoteKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.UUID
import kotlin.coroutines.resume

data class BluetoothRemoteDevice(
  val address: String,
  val name: String,
  val isPaired: Boolean,
  val isConnected: Boolean = false,
  val isBle: Boolean = false,
)

data class BleWritableTarget(
  val serviceUuid: String,
  val characteristicUuid: String,
  val supportsWriteNoResponse: Boolean,
)

data class BluetoothHardwareStatus(
  val isSupported: Boolean,
  val isEnabled: Boolean,
  val hasRequiredPermissions: Boolean,
  val summary: String,
)

/**
 * Manages real Android Bluetooth & BLE GATT discovery, connection (connectGatt + discoverServices),
 * and characteristic byte-array writes with Android 12+ (BLUETOOTH_SCAN / BLUETOOTH_CONNECT)
 * runtime permission safety and Android 13+ writeCharacteristic compatibility.
 */
class BluetoothRemoteController(context: Context) {

  private val appContext = context.applicationContext
  private val bluetoothManager =
    appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
  private val adapter: BluetoothAdapter?
    get() = bluetoothManager?.adapter

  private var bluetoothGatt: BluetoothGatt? = null
  private var connectedAddress: String? = null
  private var discoveredTargets: List<BleWritableTarget> = emptyList()
  private var discoveryReceiver: BroadcastReceiver? = null
  private var activeBleScanCallback: ScanCallback? = null

  companion object {
    const val SMART_BULB_SERVICE_UUID = "0000ffe5-0000-1000-8000-00805f9b34fb"
    const val SMART_BULB_CHAR_UUID = "0000ffe9-0000-1000-8000-00805f9b34fb"

    fun requiredRuntimePermissions(): Array<String> =
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        arrayOf(
          Manifest.permission.BLUETOOTH_SCAN,
          Manifest.permission.BLUETOOTH_CONNECT,
        )
      } else {
        emptyArray()
      }

    /**
     * Parses either hex bytes (e.g. "A1 02 FF" or "0x01,0x02") or plain ASCII text into a ByteArray.
     */
    fun parseCommandBytes(input: String): Result<ByteArray> {
      val trimmed = input.trim()
      if (trimmed.isEmpty()) {
        return Result.failure(IllegalArgumentException("Enter hex bytes (e.g. A1 02 FF) or text."))
      }
      val tokens = trimmed.split(Regex("[\\s,;]+")).filter { it.isNotBlank() }
      val looksLikeHex =
        tokens.isNotEmpty() &&
          tokens.all { token ->
            val clean = token.removePrefix("0x").removePrefix("0X")
            clean.length in 1..2 && clean.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }
          }

      return if (looksLikeHex) {
        try {
          val bytes =
            tokens.map { token ->
              token.removePrefix("0x").removePrefix("0X").toInt(16).toByte()
            }.toByteArray()
          Result.success(bytes)
        } catch (_: NumberFormatException) {
          Result.failure(IllegalArgumentException("Invalid hexadecimal byte sequence."))
        }
      } else {
        Result.success(trimmed.toByteArray(Charsets.UTF_8))
      }
    }
  }

  sealed interface ActionResult {
    data class Success(
      val detail: String,
      val writableTargets: List<BleWritableTarget> = emptyList(),
    ) : ActionResult

    data class Failed(val reason: String) : ActionResult
  }

  fun hasBluetoothPermissions(): Boolean {
    val perms = requiredRuntimePermissions()
    if (perms.isEmpty()) return true
    return perms.all { perm ->
      ContextCompat.checkSelfPermission(appContext, perm) == PackageManager.PERMISSION_GRANTED
    }
  }

  fun inspectStatus(): BluetoothHardwareStatus {
    val btAdapter = adapter ?: return BluetoothHardwareStatus(
      isSupported = false,
      isEnabled = false,
      hasRequiredPermissions = hasBluetoothPermissions(),
      summary = "Bluetooth hardware is not available on this device",
    )

    val hasPerms = hasBluetoothPermissions()
    val enabled =
      try {
        btAdapter.isEnabled
      } catch (_: SecurityException) {
        false
      }

    val summary =
      when {
        !hasPerms -> "Grant Bluetooth Scan & Connect permissions to discover & connect BLE devices"
        !enabled -> "Bluetooth is turned off — enable Bluetooth in system settings"
        connectedAddress != null ->
          "BLE GATT Connected ($connectedAddress · ${discoveredTargets.size} writable char(s))"
        else -> "Bluetooth LE ready — select a paired device, scan nearby, or connect by MAC"
      }

    return BluetoothHardwareStatus(
      isSupported = true,
      isEnabled = enabled,
      hasRequiredPermissions = hasPerms,
      summary = summary,
    )
  }

  @SuppressLint("MissingPermission")
  fun getPairedDevices(): List<BluetoothRemoteDevice> {
    if (!hasBluetoothPermissions()) return emptyList()
    val btAdapter = adapter ?: return emptyList()
    return try {
      btAdapter.bondedDevices?.map { device ->
        BluetoothRemoteDevice(
          address = device.address,
          name = device.name?.takeIf { it.isNotBlank() } ?: "Bluetooth Device (${device.address.takeLast(5)})",
          isPaired = true,
          isConnected = device.address == connectedAddress && bluetoothGatt != null,
          isBle = device.type == BluetoothDevice.DEVICE_TYPE_LE || device.type == BluetoothDevice.DEVICE_TYPE_DUAL,
        )
      }?.sortedBy { it.name.lowercase() } ?: emptyList()
    } catch (_: SecurityException) {
      emptyList()
    }
  }

  @SuppressLint("MissingPermission")
  fun startScan(
    onDeviceFound: (BluetoothRemoteDevice) -> Unit,
    onScanFinished: () -> Unit,
  ): ActionResult {
    if (!hasBluetoothPermissions()) {
      return ActionResult.Failed("Bluetooth permissions are required before scanning.")
    }
    val btAdapter = adapter ?: return ActionResult.Failed("Bluetooth adapter unavailable.")
    if (!btAdapter.isEnabled) {
      return ActionResult.Failed("Turn on Bluetooth to scan for nearby devices.")
    }

    stopScan()

    // 1. Start BLE scan via BluetoothLeScanner for modern BLE smart devices / remotes
    val bleScanner = btAdapter.bluetoothLeScanner
    if (bleScanner != null) {
      val leCallback =
        object : ScanCallback() {
          override fun onScanResult(callbackType: Int, result: ScanResult) {
            if (!hasBluetoothPermissions()) return
            val device = result.device ?: return
            val safeName =
              runCatching { result.scanRecord?.deviceName ?: device.name }
                .getOrNull()?.takeIf { it.isNotBlank() }
                ?: "BLE Device (${device.address.takeLast(5)})"
            val bonded =
              runCatching { device.bondState == BluetoothDevice.BOND_BONDED }.getOrDefault(false)
            onDeviceFound(
              BluetoothRemoteDevice(
                address = device.address,
                name = safeName,
                isPaired = bonded,
                isConnected = device.address == connectedAddress && bluetoothGatt != null,
                isBle = true,
              )
            )
          }
        }
      runCatching {
        bleScanner.startScan(leCallback)
        activeBleScanCallback = leCallback
      }
    }

    // 2. Also run Classic Bluetooth discovery so both BLE & Classic devices appear
    val receiver =
      object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
          when (intent?.action) {
            BluetoothDevice.ACTION_FOUND -> {
              val device: BluetoothDevice? =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                  intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
                } else {
                  @Suppress("DEPRECATION")
                  intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
                }
              if (device != null && hasBluetoothPermissions()) {
                val safeName =
                  runCatching { device.name }.getOrNull()?.takeIf { it.isNotBlank() }
                    ?: "BT Device (${device.address.takeLast(5)})"
                val bonded =
                  runCatching { device.bondState == BluetoothDevice.BOND_BONDED }.getOrDefault(false)
                onDeviceFound(
                  BluetoothRemoteDevice(
                    address = device.address,
                    name = safeName,
                    isPaired = bonded,
                    isConnected = device.address == connectedAddress && bluetoothGatt != null,
                    isBle = device.type == BluetoothDevice.DEVICE_TYPE_LE,
                  )
                )
              }
            }
            BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
              stopScan()
              onScanFinished()
            }
          }
        }
      }

    val filter =
      IntentFilter().apply {
        addAction(BluetoothDevice.ACTION_FOUND)
        addAction(BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
      }

    return try {
      ContextCompat.registerReceiver(
        appContext,
        receiver,
        filter,
        ContextCompat.RECEIVER_EXPORTED,
      )
      discoveryReceiver = receiver
      if (btAdapter.isDiscovering) {
        btAdapter.cancelDiscovery()
      }
      val classicStarted = btAdapter.startDiscovery()
      if (classicStarted || activeBleScanCallback != null) {
        ActionResult.Success("Scanning BLE & Bluetooth devices…")
      } else {
        stopScan()
        ActionResult.Failed("Could not start Bluetooth discovery.")
      }
    } catch (e: SecurityException) {
      stopScan()
      ActionResult.Failed("Missing Bluetooth scan permission: ${e.message}")
    } catch (e: Exception) {
      stopScan()
      ActionResult.Failed(e.message ?: "Bluetooth scan failed.")
    }
  }

  @SuppressLint("MissingPermission")
  fun stopScan() {
    activeBleScanCallback?.let { cb ->
      if (hasBluetoothPermissions()) {
        runCatching { adapter?.bluetoothLeScanner?.stopScan(cb) }
      }
    }
    activeBleScanCallback = null

    discoveryReceiver?.let { receiver ->
      runCatching { appContext.unregisterReceiver(receiver) }
    }
    discoveryReceiver = null
    if (hasBluetoothPermissions()) {
      runCatching {
        if (adapter?.isDiscovering == true) {
          adapter?.cancelDiscovery()
        }
      }
    }
  }

  /**
   * Connects to a Bluetooth device by MAC address via BLE GATT (connectGatt + discoverServices)
   * and returns all discovered writable GATT characteristics.
   */
  @SuppressLint("MissingPermission")
  suspend fun connectToDevice(
    macAddress: String,
    displayName: String? = null,
    onUnexpectedDisconnect: () -> Unit = {},
  ): ActionResult =
    withContext(Dispatchers.IO) {
      if (!hasBluetoothPermissions()) {
        return@withContext ActionResult.Failed("Grant Bluetooth Connect permission first.")
      }
      val btAdapter = adapter ?: return@withContext ActionResult.Failed("Bluetooth adapter unavailable.")
      if (!btAdapter.isEnabled) {
        return@withContext ActionResult.Failed("Enable Bluetooth first.")
      }

      val normalizedMac = macAddress.trim().uppercase()
      if (!BluetoothAdapter.checkBluetoothAddress(normalizedMac)) {
        return@withContext ActionResult.Failed("Invalid MAC address format (use AA:BB:CC:DD:EE:FF).")
      }

      disconnect()
      stopScan()

      val remoteDevice =
        try {
          btAdapter.getRemoteDevice(normalizedMac)
        } catch (e: IllegalArgumentException) {
          return@withContext ActionResult.Failed("Invalid Bluetooth address: ${e.message}")
        }

      val result =
        withTimeoutOrNull(10_000L) {
          suspendCancellableCoroutine<ActionResult> { cont ->
            var completed = false
            val callback =
              object : BluetoothGattCallback() {
                override fun onConnectionStateChange(
                  gatt: BluetoothGatt,
                  status: Int,
                  newState: Int,
                ) {
                  if (newState == BluetoothProfile.STATE_CONNECTED && status == BluetoothGatt.GATT_SUCCESS) {
                    gatt.discoverServices()
                  } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    if (!completed && cont.isActive) {
                      completed = true
                      disconnect()
                      cont.resume(
                        ActionResult.Failed(
                          "BLE GATT connection failed (status $status) for ${displayName ?: normalizedMac}."
                        )
                      )
                    } else {
                      disconnect()
                      onUnexpectedDisconnect()
                    }
                  }
                }

                override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                  if (completed || !cont.isActive) return
                  completed = true
                  if (status == BluetoothGatt.GATT_SUCCESS) {
                    val writable =
                      gatt.services.orEmpty().flatMap { service ->
                        service.characteristics.orEmpty().mapNotNull { ch ->
                          val props = ch.properties
                          val canWrite = (props and BluetoothGattCharacteristic.PROPERTY_WRITE) != 0
                          val canWriteNoResp =
                            (props and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0
                          if (canWrite || canWriteNoResp) {
                            BleWritableTarget(
                              serviceUuid = service.uuid.toString(),
                              characteristicUuid = ch.uuid.toString(),
                              supportsWriteNoResponse = canWriteNoResp && !canWrite,
                            )
                          } else {
                            null
                          }
                        }
                      }
                    connectedAddress = normalizedMac
                    discoveredTargets = writable
                    val label = displayName ?: normalizedMac
                    cont.resume(
                      ActionResult.Success(
                        detail = "BLE GATT connected to $label (${gatt.services?.size ?: 0} services, ${writable.size} writable)",
                        writableTargets = writable,
                      )
                    )
                  } else {
                    disconnect()
                    cont.resume(ActionResult.Failed("GATT service discovery failed (status $status)."))
                  }
                }
              }

            try {
              bluetoothGatt =
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                  remoteDevice.connectGatt(appContext, false, callback, BluetoothDevice.TRANSPORT_LE)
                } else {
                  remoteDevice.connectGatt(appContext, false, callback)
                }
            } catch (e: SecurityException) {
              completed = true
              cont.resume(ActionResult.Failed("Bluetooth connect permission denied: ${e.message}"))
            } catch (e: Exception) {
              completed = true
              cont.resume(ActionResult.Failed(e.message ?: "Unable to connect via BLE GATT."))
            }

            cont.invokeOnCancellation {
              if (!completed) {
                disconnect()
              }
            }
          }
        }

      result ?: run {
        disconnect()
        ActionResult.Failed("BLE GATT connection timed out for ${displayName ?: normalizedMac}.")
      }
    }

  /**
   * Writes a raw ByteArray command to the specified GATT Service UUID & Characteristic UUID
   * on the currently connected BLE device.
   */
  @SuppressLint("MissingPermission")
  suspend fun sendBluetoothCommand(
    serviceUuid: String,
    charUuid: String,
    commandBytes: ByteArray,
  ): ActionResult =
    withContext(Dispatchers.IO) {
      if (!hasBluetoothPermissions()) {
        return@withContext ActionResult.Failed("Grant Bluetooth Connect permission first.")
      }
      val gatt = bluetoothGatt
        ?: return@withContext ActionResult.Failed("No BLE GATT device connected. Connect in the Connect tab.")

      val parsedServiceUuid =
        try {
          UUID.fromString(serviceUuid.trim())
        } catch (_: IllegalArgumentException) {
          return@withContext ActionResult.Failed("Invalid Service UUID format.")
        }

      val parsedCharUuid =
        try {
          UUID.fromString(charUuid.trim())
        } catch (_: IllegalArgumentException) {
          return@withContext ActionResult.Failed("Invalid Characteristic UUID format.")
        }

      val service = gatt.getService(parsedServiceUuid)
        ?: return@withContext ActionResult.Failed("GATT service $serviceUuid not found on connected device.")
      val characteristic = service.getCharacteristic(parsedCharUuid)
        ?: return@withContext ActionResult.Failed("Characteristic $charUuid not found in service.")

      val writeType =
        if (
          (characteristic.properties and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE) != 0 &&
            (characteristic.properties and BluetoothGattCharacteristic.PROPERTY_WRITE) == 0
        ) {
          BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
        } else {
          BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
        }

      try {
        val written =
          if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            gatt.writeCharacteristic(characteristic, commandBytes, writeType) ==
              BluetoothStatusCodes.SUCCESS
          } else {
            @Suppress("DEPRECATION")
            characteristic.writeType = writeType
            @Suppress("DEPRECATION")
            characteristic.value = commandBytes
            @Suppress("DEPRECATION")
            gatt.writeCharacteristic(characteristic)
          }

        if (written) {
          val hexPreview = commandBytes.joinToString(" ") { String.format("%02X", it) }
          ActionResult.Success("BLE Write OK · [$hexPreview] → ${charUuid.take(8)}…")
        } else {
          ActionResult.Failed("BLE writeCharacteristic returned false (device busy or read-only).")
        }
      } catch (e: SecurityException) {
        ActionResult.Failed("Bluetooth permission denied: ${e.message}")
      } catch (e: Exception) {
        ActionResult.Failed(e.message ?: "BLE GATT write failed.")
      }
    }

  /**
   * Sends a RemoteKey command over the active BLE GATT link using the selected or first
   * discovered writable GATT characteristic.
   */
  suspend fun sendRemoteKeyOverBle(
    key: RemoteKey,
    preferredServiceUuid: String,
    preferredCharUuid: String,
  ): ActionResult {
    val targetService =
      preferredServiceUuid.trim().ifEmpty { discoveredTargets.firstOrNull()?.serviceUuid.orEmpty() }
    val targetChar =
      preferredCharUuid.trim().ifEmpty { discoveredTargets.firstOrNull()?.characteristicUuid.orEmpty() }

    if (targetService.isEmpty() || targetChar.isEmpty()) {
      return ActionResult.Failed(
        "No writable BLE GATT characteristic selected. Pick or enter Service & Char UUID in Connect."
      )
    }

    val payload = byteArrayOf(0xA1.toByte(), (key.ordinal and 0xFF).toByte())
    return sendBluetoothCommand(
      serviceUuid = targetService,
      charUuid = targetChar,
      commandBytes = payload,
    )
  }

  @SuppressLint("MissingPermission")
  fun disconnect() {
    runCatching {
      bluetoothGatt?.disconnect()
      bluetoothGatt?.close()
    }
    bluetoothGatt = null
    connectedAddress = null
    discoveredTargets = emptyList()
  }

  fun cleanup() {
    stopScan()
    disconnect()
  }
}
