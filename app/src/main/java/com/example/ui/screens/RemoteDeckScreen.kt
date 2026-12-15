package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Dialpad
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Input
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WindPower
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.R
import com.example.cloud.IrRemoteModel
import com.example.ir.AcMode
import com.example.ir.AcState
import com.example.ir.DeviceCategory
import com.example.ir.RemoteDevicePreset
import com.example.ir.RemoteKey
import com.example.ui.PulseIrUiState
import com.example.ui.TransportMode
import com.example.ui.components.CrossNavigationPad
import com.example.ui.components.IrEmitterStatusStrip
import com.example.ui.components.TactileButtonTone
import com.example.ui.components.TactileKeyButton
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SpaceGroteskFamily

@Composable
fun RemoteDeckScreen(
  uiState: PulseIrUiState,
  cloudIrRemotes: List<IrRemoteModel>,
  onPressKey: (RemoteKey) -> Unit,
  onSelectDevice: (RemoteDevicePreset) -> Unit,
  onSelectCloudIrRemote: (IrRemoteModel) -> Unit,
  onTogglePin: (String) -> Unit,
  onOpenDevicesCatalog: () -> Unit,
  onOpenConnectTab: () -> Unit,
  onSelectTransportMode: (TransportMode) -> Unit,
  onToggleNumpad: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val scrollState = rememberScrollState()
  val activeDevice = uiState.activeDevice
  val activeCloudRemote = uiState.activeCloudIrRemote
  val haptics = uiState.settings.hapticsEnabled
  val isPinned = uiState.settings.pinnedDeviceIds.contains(activeDevice.id)
  var showDevicePickerDialog by remember { mutableStateOf(false) }

  if (showDevicePickerDialog) {
    BackHandler { showDevicePickerDialog = false }
    DeviceSelectorDialog(
      cloudIrRemotes = cloudIrRemotes,
      builtInDevices = uiState.allDevices,
      selectedCloudId = activeCloudRemote?.id,
      selectedBuiltInId = if (activeCloudRemote == null) activeDevice.id else null,
      onSelectCloud = { remote ->
        showDevicePickerDialog = false
        onSelectCloudIrRemote(remote)
      },
      onSelectBuiltIn = { preset ->
        showDevicePickerDialog = false
        onSelectDevice(preset)
      },
      onDismiss = { showDevicePickerDialog = false },
    )
  }

  if (uiState.numpadVisible) {
    BackHandler { onToggleNumpad(false) }
    NumpadOverlayDialog(
      deviceTitle = activeCloudRemote?.displayTitle() ?: activeDevice.fullTitle,
      hapticsEnabled = haptics,
      onPressDigit = { key -> onPressKey(key) },
      onDismiss = { onToggleNumpad(false) },
    )
  }

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 600.dp)
        .verticalScroll(scrollState)
        .padding(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Top Pinned Device Quick-Switch Strip
      LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(end = 8.dp),
      ) {
        items(uiState.pinnedDevices, key = { it.id }) { preset ->
          val selected = preset.id == activeDevice.id
          FilterChip(
            selected = selected,
            onClick = { onSelectDevice(preset) },
            modifier = Modifier.testTag("pinned_device_chip_${preset.id}"),
            label = {
              Text(
                text = "${preset.brand} ${preset.category.displayName}",
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
              )
            },
            leadingIcon = {
              Icon(
                imageVector = categoryIcon(preset.category),
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
              selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
              selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
            ),
          )
        }
        item {
          FilterChip(
            selected = false,
            onClick = onOpenDevicesCatalog,
            modifier = Modifier.testTag("add_more_devices_chip"),
            label = {
              Text(
                text = "All Brands",
                style = MaterialTheme.typography.labelLarge,
              )
            },
            leadingIcon = {
              Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            },
          )
        }
      }

      // Active Device Hardware Header (Tap to open Select Your Device brand picker)
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Surface(
          onClick = { showDevicePickerDialog = true },
          modifier = Modifier
            .weight(1f)
            .testTag("active_device_selector_button"),
          shape = RoundedCornerShape(14.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                text = activeCloudRemote?.displayTitle() ?: activeDevice.fullTitle,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              val subtitleText =
                if (activeCloudRemote != null) {
                  "Cloud IR · ${activeCloudRemote.resolvedFrequencyHz() / 1000} kHz · ${activeCloudRemote.buttons.size} keys"
                } else {
                  "${activeDevice.protocol.displayName} · ${activeDevice.carrierHz / 1000} kHz · ${activeDevice.codeSetLabel}"
                }
              Text(
                text = subtitleText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
            Icon(
              imageVector = Icons.Rounded.ArrowDropDown,
              contentDescription = "Select device",
              tint = MaterialTheme.colorScheme.secondary,
              modifier = Modifier.size(28.dp),
            )
          }
        }

        if (activeCloudRemote == null) {
          IconButton(
            onClick = { onTogglePin(activeDevice.id) },
            modifier = Modifier.testTag("active_device_pin_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.PushPin,
              contentDescription = stringResource(
                if (isPinned) R.string.cd_unpin_device else R.string.cd_pin_device
              ),
              tint = if (isPinned) {
                MaterialTheme.colorScheme.secondary
              } else {
                MaterialTheme.colorScheme.onSurfaceVariant
              },
            )
          }
        }
      }

      // Tri-Mode Hardware Transport Selector: IR Blaster | Wi-Fi | Bluetooth
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        TransportMode.entries.forEach { mode ->
          val selected = uiState.transportMode == mode
          val modeIcon =
            when (mode) {
              TransportMode.IR -> Icons.Rounded.Sensors
              TransportMode.WIFI -> Icons.Rounded.Wifi
              TransportMode.BLUETOOTH -> Icons.Rounded.Bluetooth
            }
          FilterChip(
            selected = selected,
            onClick = { onSelectTransportMode(mode) },
            modifier = Modifier
              .weight(1f)
              .testTag("transport_mode_${mode.name.lowercase()}"),
            label = {
              Text(
                text = mode.shortLabel,
                style = MaterialTheme.typography.labelLarge,
                maxLines = 1,
              )
            },
            leadingIcon = {
              Icon(
                imageVector = modeIcon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
            },
            colors = FilterChipDefaults.filterChipColors(
              selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
              selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
              selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
          )
        }
      }

      // Active Transport Target Strip when in Wi-Fi or Bluetooth mode
      if (uiState.transportMode == TransportMode.WIFI) {
        val target = uiState.selectedWifiDevice
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = target?.name ?: "No Wi-Fi Smart TV connected",
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = if (target != null) {
                  "${target.host}:${target.port} · ${target.protocol.displayName}"
                } else {
                  "Scan LAN or enter TV IP to control over Wi-Fi"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            TextButton(
              onClick = onOpenConnectTab,
              modifier = Modifier.testTag("remote_setup_wifi_button"),
            ) {
              Text(if (target != null) "Change" else "Connect")
            }
          }
        }
      } else if (uiState.transportMode == TransportMode.BLUETOOTH) {
        val target = uiState.connectedBluetoothDevice
        Surface(
          shape = RoundedCornerShape(16.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.5f)),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = target?.name ?: "No Bluetooth device connected",
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
              Text(
                text = if (target != null) {
                  "BLE GATT · ${target.address}"
                } else {
                  "Grant permission & connect a BLE device"
                },
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            TextButton(
              onClick = onOpenConnectTab,
              modifier = Modifier.testTag("remote_setup_bt_button"),
            ) {
              Text(if (target != null) "Manage" else "Connect")
            }
          }
        }
      }

      // Live IR Emitter Hardware Bezel + Oscilloscope
      IrEmitterStatusStrip(
        hardwareInfo = uiState.hardwareInfo,
        lastEvent = uiState.lastEvent,
        pulseTriggerId = uiState.pulseTriggerId,
      )

      // Category-Specific Tactile Remote Deck
      if (activeCloudRemote != null) {
        StandardTvRemoteDeck(
          hapticsEnabled = haptics,
          onPressKey = onPressKey,
          onOpenNumpad = { onToggleNumpad(true) },
        )
      } else {
        when (activeDevice.category) {
          DeviceCategory.AC -> AcRemoteDeck(
            acState = uiState.activeAcState,
            hapticsEnabled = haptics,
            onPressKey = onPressKey,
          )
          DeviceCategory.AUDIO -> AudioRemoteDeck(
            hapticsEnabled = haptics,
            onPressKey = onPressKey,
          )
          DeviceCategory.FAN -> FanRemoteDeck(
            speedLevel = uiState.fanSpeedLevel,
            oscillating = uiState.fanOscillating,
            hapticsEnabled = haptics,
            onPressKey = onPressKey,
          )
          DeviceCategory.TV,
          DeviceCategory.SET_TOP_BOX,
          DeviceCategory.PROJECTOR,
          -> StandardTvRemoteDeck(
            hapticsEnabled = haptics,
            onPressKey = onPressKey,
            onOpenNumpad = { onToggleNumpad(true) },
          )
        }
      }

      Spacer(modifier = Modifier.height(12.dp))
    }
  }
}

@Composable
private fun StandardTvRemoteDeck(
  hapticsEnabled: Boolean,
  onPressKey: (RemoteKey) -> Unit,
  onOpenNumpad: () -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    // Primary Power & Mute Row
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      TactileKeyButton(
        onClick = { onPressKey(RemoteKey.POWER) },
        contentDescriptionText = stringResource(R.string.cd_power_button),
        testTagName = "remote_power_button",
        icon = Icons.Rounded.PowerSettingsNew,
        label = "POWER",
        tone = TactileButtonTone.POWER_CRIMSON,
        minHeight = 60.dp,
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.weight(1f),
      )
      TactileKeyButton(
        onClick = { onPressKey(RemoteKey.MUTE) },
        contentDescriptionText = stringResource(R.string.cd_mute_button),
        testTagName = "remote_mute_button",
        icon = Icons.AutoMirrored.Rounded.VolumeOff,
        label = "MUTE",
        minHeight = 60.dp,
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.weight(1f),
      )
    }

    // Volume & Channel Dual-Column Control Cluster
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
      // Volume Column
      Surface(
        modifier = Modifier.weight(1f),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(10.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          TactileKeyButton(
            onClick = { onPressKey(RemoteKey.VOL_UP) },
            contentDescriptionText = stringResource(R.string.cd_volume_up),
            testTagName = "remote_vol_up_button",
            label = "VOL +",
            minHeight = 58.dp,
            hapticsEnabled = hapticsEnabled,
            modifier = Modifier.fillMaxWidth(),
          )
          TactileKeyButton(
            onClick = { onPressKey(RemoteKey.VOL_DOWN) },
            contentDescriptionText = stringResource(R.string.cd_volume_down),
            testTagName = "remote_vol_down_button",
            label = "VOL -",
            minHeight = 58.dp,
            hapticsEnabled = hapticsEnabled,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }

      // Channel Column
      Surface(
        modifier = Modifier.weight(1f),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
      ) {
        Column(
          modifier = Modifier
            .fillMaxWidth()
            .padding(10.dp),
          verticalArrangement = Arrangement.spacedBy(10.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          TactileKeyButton(
            onClick = { onPressKey(RemoteKey.CH_UP) },
            contentDescriptionText = stringResource(R.string.cd_channel_up),
            testTagName = "remote_ch_up_button",
            label = "CH +",
            minHeight = 58.dp,
            hapticsEnabled = hapticsEnabled,
            modifier = Modifier.fillMaxWidth(),
          )
          TactileKeyButton(
            onClick = { onPressKey(RemoteKey.CH_DOWN) },
            contentDescriptionText = stringResource(R.string.cd_channel_down),
            testTagName = "remote_ch_down_button",
            label = "CH -",
            minHeight = 58.dp,
            hapticsEnabled = hapticsEnabled,
            modifier = Modifier.fillMaxWidth(),
          )
        }
      }
    }

    // Cross-Style OK / Directional Navigation Pad
    CrossNavigationPad(
      onUp = { onPressKey(RemoteKey.UP) },
      onDown = { onPressKey(RemoteKey.DOWN) },
      onLeft = { onPressKey(RemoteKey.LEFT) },
      onRight = { onPressKey(RemoteKey.RIGHT) },
      onOk = { onPressKey(RemoteKey.OK) },
      hapticsEnabled = hapticsEnabled,
    )

    // Quick Utility Row: Source, Numpad, Back, Home
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      TactileKeyButton(
        onClick = { onPressKey(RemoteKey.INPUT) },
        contentDescriptionText = stringResource(R.string.cd_input_button),
        testTagName = "remote_input_button",
        icon = Icons.Rounded.Input,
        minHeight = 50.dp,
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.weight(1f),
      )
      TactileKeyButton(
        onClick = onOpenNumpad,
        contentDescriptionText = stringResource(R.string.cd_numpad_button),
        testTagName = "remote_numpad_button",
        icon = Icons.Rounded.Dialpad,
        tone = TactileButtonTone.ACCENT_CYAN,
        minHeight = 50.dp,
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.weight(1f),
      )
      TactileKeyButton(
        onClick = { onPressKey(RemoteKey.BACK) },
        contentDescriptionText = "Back",
        testTagName = "remote_back_button",
        icon = Icons.AutoMirrored.Rounded.ArrowBack,
        minHeight = 50.dp,
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.weight(1f),
      )
      TactileKeyButton(
        onClick = { onPressKey(RemoteKey.HOME) },
        contentDescriptionText = "Smart Home",
        testTagName = "remote_home_button",
        icon = Icons.Rounded.Home,
        minHeight = 50.dp,
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.weight(1f),
      )
      TactileKeyButton(
        onClick = { onPressKey(RemoteKey.MENU) },
        contentDescriptionText = "Menu",
        testTagName = "remote_menu_button",
        icon = Icons.Rounded.Menu,
        minHeight = 50.dp,
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.weight(0.9f),
      )
      TactileKeyButton(
        onClick = { onPressKey(RemoteKey.INFO) },
        contentDescriptionText = "Info",
        testTagName = "remote_info_button",
        icon = Icons.Rounded.Info,
        minHeight = 50.dp,
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.weight(0.9f),
      )
    }

    // Media Transport Deck
    Surface(
      shape = RoundedCornerShape(20.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        TactileKeyButton(
          onClick = { onPressKey(RemoteKey.REWIND) },
          contentDescriptionText = "Rewind",
          testTagName = "remote_rewind_button",
          icon = Icons.Rounded.FastRewind,
          minHeight = 48.dp,
          hapticsEnabled = hapticsEnabled,
          modifier = Modifier.weight(1f),
        )
        TactileKeyButton(
          onClick = { onPressKey(RemoteKey.PLAY_PAUSE) },
          contentDescriptionText = "Play or Pause",
          testTagName = "remote_play_pause_button",
          icon = Icons.Rounded.PlayArrow,
          tone = TactileButtonTone.ACCENT_CYAN,
          minHeight = 48.dp,
          hapticsEnabled = hapticsEnabled,
          modifier = Modifier.weight(1.25f),
        )
        TactileKeyButton(
          onClick = { onPressKey(RemoteKey.STOP) },
          contentDescriptionText = "Stop",
          testTagName = "remote_stop_button",
          icon = Icons.Rounded.Stop,
          minHeight = 48.dp,
          hapticsEnabled = hapticsEnabled,
          modifier = Modifier.weight(1f),
        )
        TactileKeyButton(
          onClick = { onPressKey(RemoteKey.FAST_FORWARD) },
          contentDescriptionText = "Fast Forward",
          testTagName = "remote_ff_button",
          icon = Icons.Rounded.FastForward,
          minHeight = 48.dp,
          hapticsEnabled = hapticsEnabled,
          modifier = Modifier.weight(1f),
        )
      }
    }
  }
}

@Composable
private fun AcRemoteDeck(
  acState: AcState,
  hapticsEnabled: Boolean,
  onPressKey: (RemoteKey) -> Unit,
) {
  val colorScheme = MaterialTheme.colorScheme

  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // Backlit Digital Thermostat LCD Panel
    Surface(
      modifier = Modifier.fillMaxWidth(),
      shape = RoundedCornerShape(24.dp),
      color = colorScheme.surfaceContainerLowest,
      border = BorderStroke(
        width = 1.5.dp,
        color = if (acState.isPoweredOn) {
          colorScheme.secondary.copy(alpha = 0.55f)
        } else {
          colorScheme.outlineVariant
        },
      ),
    ) {
      Box(
        modifier = Modifier
          .fillMaxWidth()
          .background(
            Brush.linearGradient(
              colors = listOf(
                if (acState.isPoweredOn) {
                  colorScheme.secondaryContainer.copy(alpha = 0.35f)
                } else {
                  colorScheme.surface
                },
                colorScheme.surfaceContainerLowest,
              )
            )
          )
          .padding(20.dp),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth(),
          verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Icon(
                imageVector = acModeIcon(acState.mode),
                contentDescription = null,
                tint = if (acState.isPoweredOn) colorScheme.secondary else colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp),
              )
              Text(
                text = if (acState.isPoweredOn) "MODE · ${acState.mode.displayName}" else "STANDBY",
                style = MaterialTheme.typography.labelMedium,
                color = if (acState.isPoweredOn) colorScheme.secondary else colorScheme.onSurfaceVariant,
              )
            }
            Text(
              text = "FAN · ${acState.fanSpeed.displayName}",
              style = MaterialTheme.typography.labelMedium,
              color = colorScheme.onSurfaceVariant,
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = if (acState.isPoweredOn) "${acState.temperatureC}°C" else "--°C",
              fontFamily = SpaceGroteskFamily,
              fontWeight = FontWeight.Bold,
              fontSize = 56.sp,
              lineHeight = 60.sp,
              color = if (acState.isPoweredOn) colorScheme.onSurface else colorScheme.onSurfaceVariant,
              modifier = Modifier.testTag("ac_temperature_readout"),
            )

            Column(
              horizontalAlignment = Alignment.End,
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (acState.swingOn && acState.isPoweredOn) {
                  StatusPillTag(text = "SWING", color = colorScheme.secondary)
                }
                if (acState.turboOn && acState.isPoweredOn) {
                  StatusPillTag(text = "TURBO", color = colorScheme.tertiary)
                }
                if (acState.sleepOn && acState.isPoweredOn) {
                  StatusPillTag(text = "SLEEP", color = colorScheme.primary)
                }
              }
              Text(
                text = "RANGE 16°C – 30°C",
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }

    // Power + Temperature Steppers
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      TactileKeyButton(
        onClick = { onPressKey(RemoteKey.POWER) },
        contentDescriptionText = stringResource(R.string.cd_power_button),
        testTagName = "ac_power_button",
        icon = Icons.Rounded.PowerSettingsNew,
        label = if (acState.isPoweredOn) "OFF" else "ON",
        tone = TactileButtonTone.POWER_CRIMSON,
        minHeight = 64.dp,
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.weight(1.1f),
      )
      TactileKeyButton(
        onClick = { onPressKey(RemoteKey.AC_TEMP_DOWN) },
        contentDescriptionText = "Decrease Temperature",
        testTagName = "ac_temp_down_button",
        icon = Icons.Rounded.Remove,
        label = "COOLER",
        tone = TactileButtonTone.ACCENT_CYAN,
        minHeight = 64.dp,
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.weight(1f),
      )
      TactileKeyButton(
        onClick = { onPressKey(RemoteKey.AC_TEMP_UP) },
        contentDescriptionText = "Increase Temperature",
        testTagName = "ac_temp_up_button",
        icon = Icons.Rounded.Add,
        label = "WARMER",
        tone = TactileButtonTone.ACCENT_AMBER,
        minHeight = 64.dp,
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.weight(1f),
      )
    }

    // Mode + Fan + Swing
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      TactileKeyButton(
        onClick = { onPressKey(RemoteKey.AC_MODE) },
        contentDescriptionText = "Cycle AC Mode",
        testTagName = "ac_mode_button",
        icon = acModeIcon(acState.mode),
        label = "MODE",
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.weight(1f),
      )
      TactileKeyButton(
        onClick = { onPressKey(RemoteKey.AC_FAN) },
        contentDescriptionText = "Cycle AC Fan Speed",
        testTagName = "ac_fan_button",
        icon = Icons.Rounded.Air,
        label = "FAN",
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.weight(1f),
      )
      TactileKeyButton(
        onClick = { onPressKey(RemoteKey.AC_SWING) },
        contentDescriptionText = "Toggle Louver Swing",
        testTagName = "ac_swing_button",
        icon = Icons.Rounded.SwapVert,
        label = "SWING",
        tone = TactileButtonTone.ACCENT_CYAN,
        isActive = acState.swingOn && acState.isPoweredOn,
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.weight(1f),
      )
    }

    // Turbo + Sleep
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      TactileKeyButton(
        onClick = { onPressKey(RemoteKey.AC_TURBO) },
        contentDescriptionText = "Toggle Turbo Mode",
        testTagName = "ac_turbo_button",
        icon = Icons.Rounded.Bolt,
        label = "TURBO JET",
        tone = TactileButtonTone.ACCENT_AMBER,
        isActive = acState.turboOn && acState.isPoweredOn,
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.weight(1f),
      )
      TactileKeyButton(
        onClick = { onPressKey(RemoteKey.AC_SLEEP) },
        contentDescriptionText = "Toggle Sleep Mode",
        testTagName = "ac_sleep_button",
        icon = Icons.Rounded.Bedtime,
        label = "ECO SLEEP",
        isActive = acState.sleepOn && acState.isPoweredOn,
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
private fun AudioRemoteDeck(
  hapticsEnabled: Boolean,
  onPressKey: (RemoteKey) -> Unit,
) {
  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      TactileKeyButton(
        onClick = { onPressKey(RemoteKey.POWER) },
        contentDescriptionText = stringResource(R.string.cd_power_button),
        testTagName = "audio_power_button",
        icon = Icons.Rounded.PowerSettingsNew,
        label = "POWER",
        tone = TactileButtonTone.POWER_CRIMSON,
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.weight(1.2f),
      )
      TactileKeyButton(
        onClick = { onPressKey(RemoteKey.INPUT) },
        contentDescriptionText = "Audio Source",
        testTagName = "audio_input_button",
        icon = Icons.Rounded.Input,
        label = "SOURCE",
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.weight(1f),
      )
      TactileKeyButton(
        onClick = { onPressKey(RemoteKey.BLUETOOTH) },
        contentDescriptionText = "Bluetooth Pair",
        testTagName = "audio_bt_button",
        icon = Icons.Rounded.Bluetooth,
        label = "BT",
        tone = TactileButtonTone.ACCENT_CYAN,
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.weight(0.9f),
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      TactileKeyButton(
        onClick = { onPressKey(RemoteKey.VOL_DOWN) },
        contentDescriptionText = stringResource(R.string.cd_volume_down),
        testTagName = "audio_vol_down_button",
        icon = Icons.Rounded.Remove,
        label = "VOL -",
        minHeight = 64.dp,
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.weight(1f),
      )
      TactileKeyButton(
        onClick = { onPressKey(RemoteKey.MUTE) },
        contentDescriptionText = stringResource(R.string.cd_mute_button),
        testTagName = "audio_mute_button",
        icon = Icons.AutoMirrored.Rounded.VolumeOff,
        minHeight = 64.dp,
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.weight(0.75f),
      )
      TactileKeyButton(
        onClick = { onPressKey(RemoteKey.VOL_UP) },
        contentDescriptionText = stringResource(R.string.cd_volume_up),
        testTagName = "audio_vol_up_button",
        icon = Icons.Rounded.Add,
        label = "VOL +",
        minHeight = 64.dp,
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.weight(1f),
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      TactileKeyButton(
        onClick = { onPressKey(RemoteKey.REWIND) },
        contentDescriptionText = "Previous Track",
        testTagName = "audio_prev_button",
        icon = Icons.Rounded.FastRewind,
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.weight(1f),
      )
      TactileKeyButton(
        onClick = { onPressKey(RemoteKey.PLAY_PAUSE) },
        contentDescriptionText = "Play Pause",
        testTagName = "audio_play_button",
        icon = Icons.Rounded.PlayArrow,
        label = "PLAY",
        tone = TactileButtonTone.ACCENT_CYAN,
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.weight(1.3f),
      )
      TactileKeyButton(
        onClick = { onPressKey(RemoteKey.FAST_FORWARD) },
        contentDescriptionText = "Next Track",
        testTagName = "audio_next_button",
        icon = Icons.Rounded.FastForward,
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.weight(1f),
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      TactileKeyButton(
        onClick = { onPressKey(RemoteKey.BASS_UP) },
        contentDescriptionText = "Bass Boost",
        testTagName = "audio_bass_button",
        icon = Icons.Rounded.GraphicEq,
        label = "BASS BOOST",
        tone = TactileButtonTone.ACCENT_AMBER,
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.weight(1f),
      )
      TactileKeyButton(
        onClick = { onPressKey(RemoteKey.EQ) },
        contentDescriptionText = "EQ Mode",
        testTagName = "audio_eq_button",
        icon = Icons.Rounded.Equalizer,
        label = "EQ PRESET",
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
private fun FanRemoteDeck(
  speedLevel: Int,
  oscillating: Boolean,
  hapticsEnabled: Boolean,
  onPressKey: (RemoteKey) -> Unit,
) {
  val colorScheme = MaterialTheme.colorScheme
  Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Surface(
      shape = RoundedCornerShape(22.dp),
      color = colorScheme.surfaceContainerLowest,
      border = BorderStroke(1.dp, colorScheme.outlineVariant),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Text(
            text = "BLDC SPEED STEP",
            style = MaterialTheme.typography.labelSmall,
            color = colorScheme.onSurfaceVariant,
          )
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (step in 1..5) {
              Box(
                modifier = Modifier
                  .width(26.dp)
                  .height(10.dp)
                  .clip(RoundedCornerShape(4.dp))
                  .background(
                    if (step <= speedLevel) colorScheme.secondary else colorScheme.surfaceVariant
                  )
              )
            }
          }
        }
        StatusPillTag(
          text = if (oscillating) "BREEZE ON" else "STEADY",
          color = if (oscillating) colorScheme.secondary else colorScheme.onSurfaceVariant,
        )
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      TactileKeyButton(
        onClick = { onPressKey(RemoteKey.POWER) },
        contentDescriptionText = stringResource(R.string.cd_power_button),
        testTagName = "fan_power_button",
        icon = Icons.Rounded.PowerSettingsNew,
        label = "POWER",
        tone = TactileButtonTone.POWER_CRIMSON,
        minHeight = 60.dp,
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.weight(1f),
      )
      TactileKeyButton(
        onClick = { onPressKey(RemoteKey.FAN_SPEED) },
        contentDescriptionText = "Cycle Fan Speed",
        testTagName = "fan_speed_button",
        icon = Icons.Rounded.WindPower,
        label = "SPEED $speedLevel",
        tone = TactileButtonTone.ACCENT_CYAN,
        minHeight = 60.dp,
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.weight(1f),
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      TactileKeyButton(
        onClick = { onPressKey(RemoteKey.VOL_DOWN) },
        contentDescriptionText = "Decrease Fan Speed",
        testTagName = "fan_speed_down_button",
        icon = Icons.Rounded.Remove,
        label = "SLOWER",
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.weight(1f),
      )
      TactileKeyButton(
        onClick = { onPressKey(RemoteKey.VOL_UP) },
        contentDescriptionText = "Increase Fan Speed",
        testTagName = "fan_speed_up_button",
        icon = Icons.Rounded.Add,
        label = "FASTER",
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.weight(1f),
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      TactileKeyButton(
        onClick = { onPressKey(RemoteKey.FAN_OSCILLATE) },
        contentDescriptionText = "Toggle Breeze Mode",
        testTagName = "fan_oscillate_button",
        icon = Icons.Rounded.Air,
        label = "BREEZE",
        isActive = oscillating,
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.weight(1f),
      )
      TactileKeyButton(
        onClick = { onPressKey(RemoteKey.FAN_TIMER) },
        contentDescriptionText = "Fan Timer",
        testTagName = "fan_timer_button",
        icon = Icons.Rounded.Timer,
        label = "TIMER",
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.weight(1f),
      )
      TactileKeyButton(
        onClick = { onPressKey(RemoteKey.AC_SLEEP) },
        contentDescriptionText = "Night Mode",
        testTagName = "fan_night_button",
        icon = Icons.Rounded.Bedtime,
        label = "NIGHT",
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
private fun NumpadOverlayDialog(
  deviceTitle: String,
  hapticsEnabled: Boolean,
  onPressDigit: (RemoteKey) -> Unit,
  onDismiss: () -> Unit,
) {
  val rows = listOf(
    listOf(RemoteKey.DIGIT_1, RemoteKey.DIGIT_2, RemoteKey.DIGIT_3),
    listOf(RemoteKey.DIGIT_4, RemoteKey.DIGIT_5, RemoteKey.DIGIT_6),
    listOf(RemoteKey.DIGIT_7, RemoteKey.DIGIT_8, RemoteKey.DIGIT_9),
  )

  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(28.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      tonalElevation = 8.dp,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = "Channel Keypad",
              style = MaterialTheme.typography.titleLarge,
            )
            Text(
              text = deviceTitle,
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("numpad_close_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = stringResource(R.string.cd_close_dialog),
            )
          }
        }

        rows.forEach { rowKeys ->
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            rowKeys.forEach { digitKey ->
              TactileKeyButton(
                onClick = { onPressDigit(digitKey) },
                contentDescriptionText = "Digit ${digitKey.shortLabel}",
                testTagName = "numpad_digit_${digitKey.shortLabel}",
                label = digitKey.shortLabel,
                shape = CircleShape,
                minHeight = 56.dp,
                hapticsEnabled = hapticsEnabled,
                modifier = Modifier.weight(1f),
              )
            }
          }
        }

        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.Center,
        ) {
          TactileKeyButton(
            onClick = { onPressDigit(RemoteKey.DIGIT_0) },
            contentDescriptionText = "Digit 0",
            testTagName = "numpad_digit_0",
            label = "0",
            shape = CircleShape,
            minHeight = 56.dp,
            hapticsEnabled = hapticsEnabled,
            modifier = Modifier.width(112.dp),
          )
        }
      }
    }
  }
}

@Composable
private fun StatusPillTag(text: String, color: androidx.compose.ui.graphics.Color) {
  Surface(
    shape = RoundedCornerShape(6.dp),
    color = color.copy(alpha = 0.16f),
    border = BorderStroke(1.dp, color.copy(alpha = 0.45f)),
  ) {
    Text(
      text = text,
      fontFamily = JetBrainsMonoFamily,
      fontSize = 10.sp,
      fontWeight = FontWeight.SemiBold,
      color = color,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
    )
  }
}

fun categoryIcon(category: DeviceCategory): ImageVector =
  when (category) {
    DeviceCategory.TV -> Icons.Rounded.Tv
    DeviceCategory.AC -> Icons.Rounded.AcUnit
    DeviceCategory.SET_TOP_BOX -> Icons.Rounded.SettingsRemote
    DeviceCategory.AUDIO -> Icons.Rounded.Speaker
    DeviceCategory.FAN -> Icons.Rounded.WindPower
    DeviceCategory.PROJECTOR -> Icons.Rounded.Videocam
  }

private fun acModeIcon(mode: AcMode): ImageVector =
  when (mode) {
    AcMode.COOL -> Icons.Rounded.AcUnit
    AcMode.DRY -> Icons.Rounded.WaterDrop
    AcMode.FAN -> Icons.Rounded.Air
    AcMode.HEAT -> Icons.Rounded.WbSunny
    AcMode.AUTO -> Icons.Rounded.Tune
  }

@Composable
private fun DeviceSelectorDialog(
  cloudIrRemotes: List<IrRemoteModel>,
  builtInDevices: List<RemoteDevicePreset>,
  selectedCloudId: String?,
  selectedBuiltInId: String?,
  onSelectCloud: (IrRemoteModel) -> Unit,
  onSelectBuiltIn: (RemoteDevicePreset) -> Unit,
  onDismiss: () -> Unit,
) {
  val colorScheme = MaterialTheme.colorScheme
  Dialog(onDismissRequest = onDismiss) {
    Surface(
      shape = RoundedCornerShape(24.dp),
      color = colorScheme.surface,
      border = BorderStroke(1.dp, colorScheme.outline),
      tonalElevation = 8.dp,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Select Your Device",
            style = MaterialTheme.typography.titleLarge,
          )
          IconButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("device_picker_close_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Close,
              contentDescription = stringResource(R.string.cd_close_dialog),
            )
          }
        }

        Column(
          modifier = Modifier
            .fillMaxWidth()
            .height(380.dp)
            .verticalScroll(rememberScrollState()),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          if (cloudIrRemotes.isNotEmpty()) {
            Text(
              text = "CLOUD IR REMOTES (${cloudIrRemotes.size})",
              style = MaterialTheme.typography.labelSmall,
              color = colorScheme.secondary,
            )
            cloudIrRemotes.forEach { remote ->
              val isSelected = remote.id == selectedCloudId
              Surface(
                onClick = { onSelectCloud(remote) },
                modifier = Modifier
                  .fillMaxWidth()
                  .testTag("picker_cloud_${remote.id}"),
                shape = RoundedCornerShape(14.dp),
                color = if (isSelected) colorScheme.secondaryContainer else colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = BorderStroke(
                  width = 1.dp,
                  color = if (isSelected) colorScheme.secondary else colorScheme.outlineVariant,
                ),
              ) {
                Row(
                  modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Icon(
                    imageVector = Icons.Rounded.CloudDone,
                    contentDescription = null,
                    tint = colorScheme.secondary,
                    modifier = Modifier.size(18.dp),
                  )
                  Column(modifier = Modifier.weight(1f)) {
                    Text(
                      text = remote.displayTitle(),
                      style = MaterialTheme.typography.titleSmall,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                      text = "${remote.brand} (${remote.category}) · ${remote.resolvedFrequencyHz() / 1000} kHz · ${remote.buttons.size} keys",
                      style = MaterialTheme.typography.labelSmall,
                      color = colorScheme.onSurfaceVariant,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                    )
                  }
                }
              }
            }
            Spacer(modifier = Modifier.height(6.dp))
          }

          Text(
            text = "BUILT-IN BRAND PRESETS (${builtInDevices.size})",
            style = MaterialTheme.typography.labelSmall,
            color = colorScheme.onSurfaceVariant,
          )
          builtInDevices.forEach { preset ->
            val isSelected = preset.id == selectedBuiltInId
            Surface(
              onClick = { onSelectBuiltIn(preset) },
              modifier = Modifier
                .fillMaxWidth()
                .testTag("picker_builtin_${preset.id}"),
              shape = RoundedCornerShape(14.dp),
              color = if (isSelected) colorScheme.primaryContainer else colorScheme.surfaceVariant.copy(alpha = 0.45f),
              border = BorderStroke(
                width = 1.dp,
                color = if (isSelected) colorScheme.primary else colorScheme.outlineVariant,
              ),
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Icon(
                  imageVector = categoryIcon(preset.category),
                  contentDescription = null,
                  tint = if (isSelected) colorScheme.onPrimaryContainer else colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(18.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = preset.fullTitle,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${preset.brand} (${preset.category.displayName}) · ${preset.protocol.displayName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
              }
            }
          }
        }
      }
    }
  }
}
