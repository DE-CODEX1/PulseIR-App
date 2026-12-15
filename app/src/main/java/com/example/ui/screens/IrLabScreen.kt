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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.R
import com.example.ir.IrTransmissionEvent
import com.example.ui.PulseIrUiState
import com.example.ui.components.CloudAccountCard
import com.example.ui.components.IrEmitterStatusStrip
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.update.AppUpdateUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun IrLabScreen(
  uiState: PulseIrUiState,
  updateState: AppUpdateUiState,
  userDisplayName: String?,
  userEmail: String?,
  onSignOut: () -> Unit,
  onCheckForUpdate: () -> Unit,
  onStartUpdate: () -> Unit,
  onCompleteUpdate: () -> Unit,
  onRefreshHardware: () -> Unit,
  onCustomInputChange: (String) -> Unit,
  onCarrierChange: (Int) -> Unit,
  onLoadSamplePronto: () -> Unit,
  onLoadSampleRaw: () -> Unit,
  onTransmitCustom: () -> Unit,
  onReplayEvent: (IrTransmissionEvent) -> Unit,
  onClearHistory: () -> Unit,
  onToggleHaptics: (Boolean) -> Unit,
  onToggleRepeatBoost: (Boolean) -> Unit,
  onToggleDarkTheme: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colorScheme = MaterialTheme.colorScheme
  val carrierPresets = listOf(36000, 38000, 40000, 56000)

  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 680.dp),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      // Signed-In Cloud Account Card
      item {
        CloudAccountCard(
          userDisplayName = userDisplayName,
          userEmail = userEmail,
          onSignOut = onSignOut,
        )
      }

      // Live Emitter Strip
      item {
        IrEmitterStatusStrip(
          hardwareInfo = uiState.hardwareInfo,
          lastEvent = uiState.lastEvent,
          pulseTriggerId = uiState.pulseTriggerId,
        )
      }

      // Hardware Diagnostics Card
      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(20.dp),
          color = colorScheme.surface,
          border = BorderStroke(1.dp, colorScheme.outlineVariant),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Memory,
                  contentDescription = null,
                  tint = colorScheme.secondary,
                )
                Text(
                  text = "ConsumerIrManager Hardware",
                  style = MaterialTheme.typography.titleMedium,
                )
              }
              IconButton(
                onClick = onRefreshHardware,
                modifier = Modifier.testTag("lab_refresh_hardware_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Refresh,
                  contentDescription = "Refresh IR Hardware Status",
                )
              }
            }

            DiagnosticRow(
              label = "IR Blaster Emitter",
              value = if (uiState.hardwareInfo.hasIrEmitter) "DETECTED" else "NOT PRESENT",
              isPositive = uiState.hardwareInfo.hasIrEmitter,
            )
            DiagnosticRow(
              label = "Carrier Frequencies",
              value = if (uiState.hardwareInfo.carrierRanges.isNotEmpty()) {
                uiState.hardwareInfo.carrierRanges.joinToString(", ") { it.formattedKhz() }
              } else {
                "None reported by HAL"
              },
              isPositive = uiState.hardwareInfo.carrierRanges.isNotEmpty(),
            )
            DiagnosticRow(
              label = "Manifest Permission",
              value = "TRANSMIT_IR + consumerir (optional)",
              isPositive = true,
            )
          }
        }
      }

      // Pronto Hex / Raw Microseconds Lab Transmitter
      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(20.dp),
          color = colorScheme.surface,
          border = BorderStroke(1.dp, colorScheme.outlineVariant),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.Sensors,
                contentDescription = null,
                tint = colorScheme.primary,
              )
              Text(
                text = "Custom Signal Transmitter",
                style = MaterialTheme.typography.titleMedium,
              )
            }

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              carrierPresets.forEach { freq ->
                FilterChip(
                  selected = uiState.customCarrierHz == freq,
                  onClick = { onCarrierChange(freq) },
                  modifier = Modifier.testTag("lab_carrier_${freq}"),
                  label = { Text("${freq / 1000} kHz") },
                )
              }
            }

            OutlinedTextField(
              value = uiState.customInputText,
              onValueChange = onCustomInputChange,
              modifier = Modifier
                .fillMaxWidth()
                .testTag("lab_pronto_input"),
              label = { Text(stringResource(R.string.lab_pronto_label)) },
              textStyle = TextStyle(
                fontFamily = JetBrainsMonoFamily,
                fontSize = 12.sp,
                lineHeight = 18.sp,
              ),
              minLines = 3,
              maxLines = 5,
              isError = uiState.customInputError != null,
              supportingText = uiState.customInputError?.let { err ->
                { Text(text = err, color = colorScheme.error) }
              },
              shape = RoundedCornerShape(14.dp),
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              OutlinedButton(
                onClick = onLoadSamplePronto,
                modifier = Modifier
                  .weight(1f)
                  .testTag("lab_load_pronto_button"),
                shape = RoundedCornerShape(12.dp),
              ) {
                Text("NEC Pronto", maxLines = 1)
              }
              OutlinedButton(
                onClick = onLoadSampleRaw,
                modifier = Modifier
                  .weight(1f)
                  .testTag("lab_load_raw_button"),
                shape = RoundedCornerShape(12.dp),
              ) {
                Text("Raw µs", maxLines = 1)
              }
            }

            Button(
              onClick = onTransmitCustom,
              modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("lab_transmit_button"),
              shape = RoundedCornerShape(14.dp),
              colors = ButtonDefaults.buttonColors(
                containerColor = colorScheme.primary,
                contentColor = colorScheme.onPrimary,
              ),
            ) {
              Icon(
                imageVector = Icons.Rounded.Sensors,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
              )
              Spacer(modifier = Modifier.width(8.dp))
              Text(stringResource(R.string.lab_transmit_button))
            }
          }
        }
      }

      // Remote Preferences Card
      item {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(20.dp),
          color = colorScheme.surface,
          border = BorderStroke(1.dp, colorScheme.outlineVariant),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Text(
              text = "Controller Settings",
              style = MaterialTheme.typography.titleMedium,
            )
            SettingSwitchRow(
              title = "Tactile Haptics",
              subtitle = "Crisp mechanical click feedback on every key press",
              checked = uiState.settings.hapticsEnabled,
              testTag = "setting_haptics_switch",
              onCheckedChange = onToggleHaptics,
            )
            HorizontalDivider(color = colorScheme.outlineVariant)
            SettingSwitchRow(
              title = "Long-Range Double Burst",
              subtitle = "Transmits a second NEC/Samsung frame for distant receivers",
              checked = uiState.settings.repeatBoostEnabled,
              testTag = "setting_repeat_boost_switch",
              onCheckedChange = onToggleRepeatBoost,
            )
            HorizontalDivider(color = colorScheme.outlineVariant)
            SettingSwitchRow(
              title = "Obsidian Dark Chassis",
              subtitle = "Toggle between Obsidian Dark and Brushed Silver Light",
              checked = uiState.settings.darkThemeEnabled,
              testTag = "setting_dark_theme_switch",
              onCheckedChange = onToggleDarkTheme,
            )
          }
        }
      }

      // Google Play In-App Updates Card
      item {
        PlayAppUpdateCard(
          updateState = updateState,
          onCheckForUpdate = onCheckForUpdate,
          onStartUpdate = onStartUpdate,
          onCompleteUpdate = onCompleteUpdate,
        )
      }

      // Recent Transmission Log Header
      item {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Recent IR Bursts (${uiState.history.size})",
            style = MaterialTheme.typography.titleMedium,
          )
          if (uiState.history.isNotEmpty()) {
            TextButton(
              onClick = onClearHistory,
              modifier = Modifier.testTag("lab_clear_log_button"),
            ) {
              Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
              )
              Spacer(modifier = Modifier.width(4.dp))
              Text(stringResource(R.string.lab_clear_log))
            }
          }
        }
      }

      if (uiState.history.isEmpty()) {
        item {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = colorScheme.surface,
            border = BorderStroke(1.dp, colorScheme.outlineVariant),
          ) {
            Text(
              text = stringResource(R.string.lab_empty_log),
              style = MaterialTheme.typography.bodySmall,
              color = colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(18.dp),
            )
          }
        }
      } else {
        items(uiState.history, key = { it.id }) { event ->
          TransmissionLogRow(
            event = event,
            onReplay = { onReplayEvent(event) },
          )
        }
      }

      item { Spacer(modifier = Modifier.height(12.dp)) }
    }
  }
}

@Composable
private fun DiagnosticRow(
  label: String,
  value: String,
  isPositive: Boolean,
) {
  val colorScheme = MaterialTheme.colorScheme
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      text = label,
      style = MaterialTheme.typography.bodyMedium,
      color = colorScheme.onSurfaceVariant,
    )
    Row(
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Icon(
        imageVector = if (isPositive) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
        contentDescription = null,
        tint = if (isPositive) colorScheme.secondary else colorScheme.tertiary,
        modifier = Modifier.size(15.dp),
      )
      Text(
        text = value,
        style = MaterialTheme.typography.labelMedium,
        color = colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun SettingSwitchRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  testTag: String,
  onCheckedChange: (Boolean) -> Unit,
) {
  Row(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 4.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.SpaceBetween,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(text = title, style = MaterialTheme.typography.titleSmall)
      Text(
        text = subtitle,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = Modifier.testTag(testTag),
    )
  }
}

@Composable
private fun TransmissionLogRow(
  event: IrTransmissionEvent,
  onReplay: () -> Unit,
) {
  val colorScheme = MaterialTheme.colorScheme
  val timeStr = SimpleDateFormat("HH:mm:ss", Locale.US).format(Date(event.timestampMs))

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(16.dp),
    color = colorScheme.surface,
    border = BorderStroke(1.dp, colorScheme.outlineVariant),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(
        modifier = Modifier.weight(1f),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Text(
          text = "${event.deviceName} · ${event.commandLabel}",
          style = MaterialTheme.typography.titleSmall,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        val metaText =
          if (event.carrierHz > 0) {
            "$timeStr · ${event.protocolLabel} · ${event.carrierHz / 1000} kHz · ${event.pattern.size} pulses"
          } else {
            "$timeStr · ${event.protocolLabel}"
          }
        Text(
          text = metaText,
          style = MaterialTheme.typography.labelSmall,
          color = colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = event.errorMessage ?: event.hexSummary,
          style = MaterialTheme.typography.labelSmall,
          color = if (event.errorMessage != null) colorScheme.error else colorScheme.secondary,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      IconButton(
        onClick = onReplay,
        modifier = Modifier.testTag("replay_event_${event.id}"),
      ) {
        Icon(
          imageVector = Icons.Rounded.Replay,
          contentDescription = "Replay IR signal",
          tint = colorScheme.onSurface,
        )
      }
    }
  }
}

@Composable
private fun PlayAppUpdateCard(
  updateState: AppUpdateUiState,
  onCheckForUpdate: () -> Unit,
  onStartUpdate: () -> Unit,
  onCompleteUpdate: () -> Unit,
) {
  val colorScheme = MaterialTheme.colorScheme
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    color = colorScheme.surface,
    border = BorderStroke(1.dp, colorScheme.outlineVariant),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.SystemUpdate,
            contentDescription = null,
            tint = colorScheme.secondary,
          )
          Text(
            text = stringResource(R.string.update_section_title),
            style = MaterialTheme.typography.titleMedium,
          )
        }
        Text(
          text = "v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
          style = MaterialTheme.typography.labelMedium,
          color = colorScheme.onSurfaceVariant,
        )
      }

      val statusSummary =
        when (updateState) {
          AppUpdateUiState.Idle ->
            "Play Core In-App Updates ready. Check Google Play for new releases."
          AppUpdateUiState.Checking ->
            "Checking Google Play Store for available updates…"
          AppUpdateUiState.UpToDate ->
            "PulseIR is up to date."
          is AppUpdateUiState.UpdateAvailable ->
            "Update available (build ${updateState.availableVersionCode}). Download in background via Google Play."
          is AppUpdateUiState.Downloading -> {
            val pct = (updateState.progressFraction * 100).toInt()
            if (updateState.totalBytesToDownload > 0L) {
              "Downloading update… $pct%"
            } else {
              "Preparing update download…"
            }
          }
          AppUpdateUiState.DownloadedReadyToInstall ->
            stringResource(R.string.update_ready_banner)
          is AppUpdateUiState.InfoMessage ->
            updateState.message
        }

      Text(
        text = statusSummary,
        style = MaterialTheme.typography.bodySmall,
        color = colorScheme.onSurfaceVariant,
      )

      if (updateState is AppUpdateUiState.Downloading) {
        if (updateState.totalBytesToDownload > 0L) {
          LinearProgressIndicator(
            progress = { updateState.progressFraction },
            modifier = Modifier.fillMaxWidth(),
          )
        } else {
          LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }
      }

      when (updateState) {
        is AppUpdateUiState.UpdateAvailable -> {
          Button(
            onClick = onStartUpdate,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("lab_download_update_button"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = colorScheme.secondary,
              contentColor = colorScheme.onSecondary,
            ),
          ) {
            Icon(
              imageVector = Icons.Rounded.Download,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.update_download_button))
          }
        }
        AppUpdateUiState.DownloadedReadyToInstall -> {
          Button(
            onClick = onCompleteUpdate,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("lab_complete_update_button"),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
              containerColor = colorScheme.primary,
              contentColor = colorScheme.onPrimary,
            ),
          ) {
            Text(stringResource(R.string.update_restart_button))
          }
        }
        AppUpdateUiState.Checking -> {
          OutlinedButton(
            onClick = {},
            enabled = false,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("lab_check_update_button"),
            shape = RoundedCornerShape(12.dp),
          ) {
            CircularProgressIndicator(
              modifier = Modifier.size(16.dp),
              strokeWidth = 2.dp,
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text("Checking…")
          }
        }
        is AppUpdateUiState.Downloading -> Unit
        else -> {
          OutlinedButton(
            onClick = onCheckForUpdate,
            modifier = Modifier
              .fillMaxWidth()
              .testTag("lab_check_update_button"),
            shape = RoundedCornerShape(12.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Refresh,
              contentDescription = null,
              modifier = Modifier.size(18.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(stringResource(R.string.update_check_button))
          }
        }
      }
    }
  }
}
