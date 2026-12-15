package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.BluetoothDisabled
import androidx.compose.material.icons.rounded.BluetoothSearching
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiFind
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.connectivity.BleWritableTarget
import com.example.connectivity.BluetoothRemoteDevice
import com.example.connectivity.WifiSmartDevice
import com.example.connectivity.WifiTvProtocol
import com.example.ui.PulseIrUiState

@Composable
fun ConnectivityScreen(
  uiState: PulseIrUiState,
  onRefreshStatus: () -> Unit,
  onScanWifi: () -> Unit,
  onSelectWifiDevice: (WifiSmartDevice) -> Unit,
  onDisconnectWifi: () -> Unit,
  onManualHostChange: (String) -> Unit,
  onManualPortChange: (String) -> Unit,
  onManualProtocolChange: (WifiTvProtocol) -> Unit,
  onConnectManualWifi: () -> Unit,
  onCustomEndpointChange: (String) -> Unit,
  onCustomMethodChange: (String) -> Unit,
  onApplyWifiPreset: (endpoint: String, method: String) -> Unit,
  onSendCustomHttpCommand: () -> Unit,
  onRequestBluetoothPermissions: () -> Unit,
  onStartBluetoothScan: () -> Unit,
  onStopBluetoothScan: () -> Unit,
  onConnectBluetooth: (BluetoothRemoteDevice) -> Unit,
  onDisconnectBluetooth: () -> Unit,
  onBleManualMacChange: (String) -> Unit,
  onConnectBleByMac: () -> Unit,
  onSelectBleTarget: (BleWritableTarget) -> Unit,
  onBleServiceUuidChange: (String) -> Unit,
  onBleCharUuidChange: (String) -> Unit,
  onBlePayloadChange: (String) -> Unit,
  onTriggerBleBulbPreset: (Boolean) -> Unit,
  onSendBleGattCommand: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colorScheme = MaterialTheme.colorScheme

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 680.dp),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
      // --- WI-FI SMART TV CONTROL CARD ---
      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(22.dp),
          color = colorScheme.surface,
          border = BorderStroke(
            width = 1.dp,
            color = if (uiState.selectedWifiDevice != null) {
              colorScheme.secondary.copy(alpha = 0.65f)
            } else {
              colorScheme.outlineVariant
            },
          ),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = if (uiState.wifiStatus.isWifiConnected) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                  contentDescription = null,
                  tint = if (uiState.wifiStatus.isWifiConnected) colorScheme.secondary else colorScheme.tertiary,
                )
                Column {
                  Text(
                    text = "Wi-Fi Smart TV Remote",
                    style = MaterialTheme.typography.titleMedium,
                  )
                  Text(
                    text = uiState.wifiStatus.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                  )
                }
              }

              IconButton(
                onClick = onRefreshStatus,
                modifier = Modifier.testTag("connect_refresh_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Refresh,
                  contentDescription = "Refresh network and Bluetooth status",
                )
              }
            }

            // Active Connected Wi-Fi TV Banner
            uiState.selectedWifiDevice?.let { activeWifi ->
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = colorScheme.secondaryContainer,
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.CheckCircle,
                      contentDescription = null,
                      tint = colorScheme.onSecondaryContainer,
                      modifier = Modifier.size(18.dp),
                    )
                    Column {
                      Text(
                        text = activeWifi.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = colorScheme.onSecondaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                      )
                      Text(
                        text = "${activeWifi.host}:${activeWifi.port} · ${activeWifi.protocol.displayName}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                      )
                    }
                  }
                  IconButton(
                    onClick = onDisconnectWifi,
                    modifier = Modifier.testTag("wifi_disconnect_button"),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.LinkOff,
                      contentDescription = "Disconnect Wi-Fi TV",
                      tint = colorScheme.onSecondaryContainer,
                    )
                  }
                }
              }
            }

            // Scan LAN Smart TVs Button
            Button(
              onClick = onScanWifi,
              enabled = !uiState.isWifiScanning,
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("wifi_scan_button"),
              shape = RoundedCornerShape(14.dp),
              colors = ButtonDefaults.buttonColors(
                containerColor = colorScheme.secondary,
                contentColor = colorScheme.onSecondary,
              ),
            ) {
              if (uiState.isWifiScanning) {
                CircularProgressIndicator(
                  modifier = Modifier.size(18.dp),
                  strokeWidth = 2.dp,
                  color = colorScheme.onSecondary,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.wifi_scanning_label))
              } else {
                Icon(
                  imageVector = Icons.Rounded.WifiFind,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.wifi_scan_button))
              }
            }

            // Discovered Wi-Fi Smart TVs
            if (uiState.wifiDevices.isNotEmpty()) {
              Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                  text = "Discovered / Saved Wi-Fi Targets",
                  style = MaterialTheme.typography.labelMedium,
                  color = colorScheme.onSurfaceVariant,
                )
                uiState.wifiDevices.forEach { device ->
                  val isSelected = uiState.selectedWifiDevice?.id == device.id
                  Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = colorScheme.surfaceVariant,
                    border = BorderStroke(
                      1.dp,
                      if (isSelected) colorScheme.secondary else colorScheme.outlineVariant,
                    ),
                  ) {
                    Row(
                      modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                      verticalAlignment = Alignment.CenterVertically,
                      horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                      Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f),
                      ) {
                        Icon(
                          imageVector = Icons.Rounded.Tv,
                          contentDescription = null,
                          tint = colorScheme.secondary,
                        )
                        Column {
                          Text(
                            text = device.name,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                          )
                          Text(
                            text = "${device.host}:${device.port} · ${device.discoverySource}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.onSurfaceVariant,
                          )
                        }
                      }
                      OutlinedButton(
                        onClick = { onSelectWifiDevice(device) },
                        modifier = Modifier.testTag("select_wifi_${device.host}"),
                        shape = RoundedCornerShape(10.dp),
                      ) {
                        Text(if (isSelected) "Open" else "Connect")
                      }
                    }
                  }
                }
              }
            }

            HorizontalDivider(color = colorScheme.outlineVariant)

            // Manual LAN IP Connection
            Text(
              text = "Direct LAN IP Setup",
              style = MaterialTheme.typography.labelMedium,
              color = colorScheme.onSurfaceVariant,
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              items(WifiTvProtocol.entries) { proto ->
                FilterChip(
                  selected = uiState.manualWifiProtocol == proto,
                  onClick = { onManualProtocolChange(proto) },
                  modifier = Modifier.testTag("wifi_proto_${proto.name.lowercase()}"),
                  label = { Text(proto.displayName) },
                )
              }
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedTextField(
                value = uiState.manualWifiHost,
                onValueChange = onManualHostChange,
                modifier = Modifier
                  .weight(1.6f)
                  .testTag("wifi_manual_ip_input"),
                label = { Text("TV Local IP") },
                placeholder = { Text("192.168.1.50") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
              )
              OutlinedTextField(
                value = uiState.manualWifiPort,
                onValueChange = onManualPortChange,
                modifier = Modifier
                  .weight(0.9f)
                  .testTag("wifi_manual_port_input"),
                label = { Text("Port") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(12.dp),
              )
            }

            OutlinedButton(
              onClick = onConnectManualWifi,
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("wifi_manual_connect_button"),
              shape = RoundedCornerShape(12.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Lan,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(stringResource(R.string.wifi_manual_connect))
            }

            HorizontalDivider(color = colorScheme.outlineVariant)

            // Direct HTTP Endpoint Runner (e.g. Tasmota / ESP / Smart Plug)
            Text(
              text = "Direct Wi-Fi HTTP Command",
              style = MaterialTheme.typography.labelMedium,
              color = colorScheme.onSurfaceVariant,
            )

            LazyRow(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              items(listOf("POST", "GET")) { method ->
                FilterChip(
                  selected = uiState.customWifiMethod == method,
                  onClick = { onCustomMethodChange(method) },
                  modifier = Modifier.testTag("wifi_http_method_${method.lowercase()}"),
                  label = { Text(method) },
                )
              }
              item {
                FilterChip(
                  selected = uiState.customWifiEndpoint == "/power/toggle",
                  onClick = { onApplyWifiPreset("/power/toggle", "POST") },
                  modifier = Modifier.testTag("wifi_preset_power_toggle"),
                  label = { Text("/power/toggle") },
                )
              }
              item {
                FilterChip(
                  selected = uiState.customWifiEndpoint == "/cm?cmnd=Power%20TOGGLE",
                  onClick = { onApplyWifiPreset("/cm?cmnd=Power%20TOGGLE", "GET") },
                  modifier = Modifier.testTag("wifi_preset_tasmota"),
                  label = { Text("Tasmota") },
                )
              }
            }

            OutlinedTextField(
              value = uiState.customWifiEndpoint,
              onValueChange = onCustomEndpointChange,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("wifi_http_endpoint_input"),
              label = { Text("HTTP Endpoint") },
              placeholder = { Text("/cm?cmnd=Power%20TOGGLE") },
              singleLine = true,
              shape = RoundedCornerShape(12.dp),
            )

            Button(
              onClick = onSendCustomHttpCommand,
              enabled = !uiState.isSendingHttpCommand,
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("wifi_send_http_button"),
              shape = RoundedCornerShape(12.dp),
              colors = ButtonDefaults.buttonColors(
                containerColor = colorScheme.primary,
                contentColor = colorScheme.onPrimary,
              ),
            ) {
              if (uiState.isSendingHttpCommand) {
                CircularProgressIndicator(
                  modifier = Modifier.size(18.dp),
                  strokeWidth = 2.dp,
                  color = colorScheme.onPrimary,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Sending HTTP ${uiState.customWifiMethod}…")
              } else {
                Text("Send HTTP ${uiState.customWifiMethod} Command")
              }
            }
          }
        }
      }

      // --- BLUETOOTH REMOTE CONTROL CARD ---
      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(22.dp),
          color = colorScheme.surface,
          border = BorderStroke(
            width = 1.dp,
            color = if (uiState.connectedBluetoothDevice != null) {
              colorScheme.secondary.copy(alpha = 0.65f)
            } else {
              colorScheme.outlineVariant
            },
          ),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Icon(
                imageVector = when {
                  uiState.connectedBluetoothDevice != null -> Icons.Rounded.BluetoothConnected
                  !uiState.bluetoothStatus.isEnabled -> Icons.Rounded.BluetoothDisabled
                  else -> Icons.Rounded.Bluetooth
                },
                contentDescription = null,
                tint = if (uiState.bluetoothStatus.isEnabled && uiState.bluetoothStatus.hasRequiredPermissions) {
                  colorScheme.secondary
                } else {
                  colorScheme.tertiary
                },
              )
              Column {
                Text(
                  text = "Bluetooth Remote Link",
                  style = MaterialTheme.typography.titleMedium,
                )
                Text(
                  text = uiState.bluetoothStatus.summary,
                  style = MaterialTheme.typography.bodySmall,
                  color = colorScheme.onSurfaceVariant,
                )
              }
            }

            // Active Connected Bluetooth Device Banner
            uiState.connectedBluetoothDevice?.let { activeBt ->
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = colorScheme.secondaryContainer,
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = activeBt.name,
                      style = MaterialTheme.typography.titleSmall,
                      color = colorScheme.onSecondaryContainer,
                    )
                    Text(
                      text = "BLE GATT · ${activeBt.address}",
                      style = MaterialTheme.typography.labelSmall,
                      color = colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                    )
                  }
                  OutlinedButton(
                    onClick = onDisconnectBluetooth,
                    modifier = Modifier.testTag("bt_disconnect_button"),
                    shape = RoundedCornerShape(10.dp),
                  ) {
                    Text("Disconnect")
                  }
                }
              }
            }

            if (!uiState.bluetoothStatus.hasRequiredPermissions) {
              Button(
                onClick = onRequestBluetoothPermissions,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(48.dp)
                  .testTag("bt_request_permission_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                  containerColor = colorScheme.primary,
                  contentColor = colorScheme.onPrimary,
                ),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Security,
                  contentDescription = null,
                  modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(stringResource(R.string.bt_grant_permission))
              }
            } else {
              Button(
                onClick = if (uiState.isBluetoothScanning) onStopBluetoothScan else onStartBluetoothScan,
                enabled = !uiState.isBluetoothConnecting,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(48.dp)
                  .testTag("bt_scan_button"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                  containerColor = if (uiState.isBluetoothScanning) colorScheme.primary else colorScheme.surfaceContainerHigh,
                  contentColor = if (uiState.isBluetoothScanning) colorScheme.onPrimary else colorScheme.onSurface,
                ),
              ) {
                if (uiState.isBluetoothScanning) {
                  Icon(
                    imageVector = Icons.Rounded.Stop,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text("Stop Scan (${uiState.discoveredBluetoothDevices.size} found)")
                } else {
                  Icon(
                    imageVector = Icons.Rounded.BluetoothSearching,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                  )
                  Spacer(modifier = Modifier.width(8.dp))
                  Text(stringResource(R.string.bt_scan_button))
                }
              }

              // Paired Devices Section
              if (uiState.pairedBluetoothDevices.isNotEmpty()) {
                Text(
                  text = "Paired Bluetooth Devices (${uiState.pairedBluetoothDevices.size})",
                  style = MaterialTheme.typography.labelMedium,
                  color = colorScheme.onSurfaceVariant,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  uiState.pairedBluetoothDevices.forEach { btDevice ->
                    BluetoothDeviceRow(
                      device = btDevice,
                      isConnecting = uiState.isBluetoothConnecting,
                      onConnect = { onConnectBluetooth(btDevice) },
                    )
                  }
                }
              } else {
                Text(
                  text = "No paired Bluetooth devices found on this phone yet.",
                  style = MaterialTheme.typography.bodySmall,
                  color = colorScheme.onSurfaceVariant,
                )
              }

              // Newly Discovered Nearby Devices
              if (uiState.discoveredBluetoothDevices.isNotEmpty()) {
                HorizontalDivider(color = colorScheme.outlineVariant)
                Text(
                  text = "Nearby Discovered Devices (${uiState.discoveredBluetoothDevices.size})",
                  style = MaterialTheme.typography.labelMedium,
                  color = colorScheme.onSurfaceVariant,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                  uiState.discoveredBluetoothDevices.forEach { btDevice ->
                    BluetoothDeviceRow(
                      device = btDevice,
                      isConnecting = uiState.isBluetoothConnecting,
                      onConnect = { onConnectBluetooth(btDevice) },
                    )
                  }
                }
              }

              HorizontalDivider(color = colorScheme.outlineVariant)

              // Direct BLE GATT MAC Connection
              Text(
                text = "Direct BLE GATT Connect (MAC)",
                style = MaterialTheme.typography.labelMedium,
                color = colorScheme.onSurfaceVariant,
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
              ) {
                OutlinedTextField(
                  value = uiState.bleManualMac,
                  onValueChange = onBleManualMacChange,
                  modifier = Modifier
                    .weight(1.4f)
                    .testTag("ble_manual_mac_input"),
                  label = { Text("MAC Address") },
                  placeholder = { Text("AA:BB:CC:DD:EE:FF") },
                  singleLine = true,
                  shape = RoundedCornerShape(12.dp),
                )
                OutlinedButton(
                  onClick = onConnectBleByMac,
                  enabled = !uiState.isBluetoothConnecting,
                  modifier = Modifier
                    .height(54.dp)
                    .testTag("ble_manual_connect_button"),
                  shape = RoundedCornerShape(12.dp),
                ) {
                  Text(if (uiState.isBluetoothConnecting) "…" else "Connect")
                }
              }

              // Discovered Writable GATT Characteristics Picker
              if (uiState.bleWritableTargets.isNotEmpty()) {
                Text(
                  text = "Writable GATT Characteristics (${uiState.bleWritableTargets.size})",
                  style = MaterialTheme.typography.labelMedium,
                  color = colorScheme.secondary,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  items(uiState.bleWritableTargets) { target ->
                    val selected =
                      uiState.bleServiceUuid == target.serviceUuid &&
                        uiState.bleCharUuid == target.characteristicUuid
                    FilterChip(
                      selected = selected,
                      onClick = { onSelectBleTarget(target) },
                      modifier = Modifier.testTag("ble_target_${target.characteristicUuid.take(8)}"),
                      label = { Text(target.characteristicUuid.take(8).uppercase()) },
                    )
                  }
                }
              }

              // BLE GATT Characteristic Command Writer
              Text(
                text = "BLE GATT Characteristic Write",
                style = MaterialTheme.typography.labelMedium,
                color = colorScheme.onSurfaceVariant,
              )
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                OutlinedButton(
                  onClick = { onTriggerBleBulbPreset(true) },
                  modifier = Modifier
                    .weight(1f)
                    .testTag("ble_bulb_on_preset_button"),
                  shape = RoundedCornerShape(10.dp),
                ) {
                  Text("Bulb ON (CC 23 33)", maxLines = 1)
                }
                OutlinedButton(
                  onClick = { onTriggerBleBulbPreset(false) },
                  modifier = Modifier
                    .weight(1f)
                    .testTag("ble_bulb_off_preset_button"),
                  shape = RoundedCornerShape(10.dp),
                ) {
                  Text("Bulb OFF (CC 24 33)", maxLines = 1)
                }
              }
              OutlinedTextField(
                value = uiState.bleServiceUuid,
                onValueChange = onBleServiceUuidChange,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("ble_service_uuid_input"),
                label = { Text("Service UUID") },
                placeholder = { Text("0000ffe5-0000-1000-8000-00805f9b34fb") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
              )
              OutlinedTextField(
                value = uiState.bleCharUuid,
                onValueChange = onBleCharUuidChange,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("ble_char_uuid_input"),
                label = { Text("Characteristic UUID") },
                placeholder = { Text("0000ffe9-0000-1000-8000-00805f9b34fb") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
              )
              OutlinedTextField(
                value = uiState.bleCommandPayload,
                onValueChange = onBlePayloadChange,
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("ble_payload_input"),
                label = { Text("Command Bytes (Hex or Text)") },
                placeholder = { Text("A1 01 FF") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
              )
              Button(
                onClick = onSendBleGattCommand,
                enabled = uiState.connectedBluetoothDevice != null,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(48.dp)
                  .testTag("ble_send_command_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                  containerColor = colorScheme.secondary,
                  contentColor = colorScheme.onSecondary,
                ),
              ) {
                Text("Write BLE GATT Command")
              }
            }
          }
        }
      }

      item { Spacer(modifier = Modifier.height(12.dp)) }
    }
  }
}

@Composable
private fun BluetoothDeviceRow(
  device: BluetoothRemoteDevice,
  isConnecting: Boolean,
  onConnect: () -> Unit,
) {
  val colorScheme = MaterialTheme.colorScheme
  Surface(
    shape = RoundedCornerShape(14.dp),
    color = colorScheme.surfaceVariant,
    border = BorderStroke(
      1.dp,
      if (device.isConnected) colorScheme.secondary else colorScheme.outlineVariant,
    ),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 12.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
        Text(
          text = device.name,
          style = MaterialTheme.typography.titleSmall,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "${device.address} · ${if (device.isPaired) "Paired" else "Nearby"}",
          style = MaterialTheme.typography.labelSmall,
          color = colorScheme.onSurfaceVariant,
        )
      }

      OutlinedButton(
        onClick = onConnect,
        enabled = !isConnecting && !device.isConnected,
        modifier = Modifier.testTag("bt_connect_${device.address}"),
        shape = RoundedCornerShape(10.dp),
      ) {
        Text(if (device.isConnected) "Active" else "Connect")
      }
    }
  }
}
