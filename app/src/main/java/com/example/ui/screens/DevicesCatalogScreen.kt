package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.cloud.CloudIrCatalogUiState
import com.example.cloud.CloudRemotesUiState
import com.example.cloud.CloudSavedRemote
import com.example.cloud.IrRemoteModel
import com.example.ir.DeviceCategory
import com.example.ir.RemoteDevicePreset
import com.example.ui.PulseIrUiState
import com.example.ui.TransportMode
import com.example.ui.components.CloudIrCatalogCard
import com.example.ui.components.CloudSavedRemotesCard

@Composable
fun DevicesCatalogScreen(
  uiState: PulseIrUiState,
  currentUserId: String,
  cloudState: CloudRemotesUiState,
  isCloudSaving: Boolean,
  cloudIrCatalogState: CloudIrCatalogUiState,
  isPublishingIrCatalog: Boolean,
  onSaveCurrentToCloud: () -> Unit,
  onApplyCloudRemote: (CloudSavedRemote) -> Unit,
  onDeleteCloudRemote: (CloudSavedRemote) -> Unit,
  onRefreshIrCatalog: () -> Unit,
  onPublishActiveIrCatalog: () -> Unit,
  onSelectCloudIrRemote: (IrRemoteModel) -> Unit,
  onTestCloudIrPower: (IrRemoteModel) -> Unit,
  onDeleteCloudIrRemote: (IrRemoteModel) -> Unit,
  onSearchChange: (String) -> Unit,
  onSelectCategory: (DeviceCategory?) -> Unit,
  onSelectDevice: (RemoteDevicePreset) -> Unit,
  onTestPower: (RemoteDevicePreset) -> Unit,
  onTogglePin: (String) -> Unit,
  modifier: Modifier = Modifier,
) {
  Box(
    modifier = modifier.fillMaxSize(),
    contentAlignment = Alignment.TopCenter,
  ) {
    LazyColumn(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 680.dp),
      contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Industrial Hero Banner Card
      item {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(148.dp)
            .clip(RoundedCornerShape(24.dp)),
        ) {
          Image(
            painter = painterResource(id = R.drawable.img_ir_hero_banner_1797260602891),
            contentDescription = stringResource(R.string.cd_hero_banner),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize(),
          )
          Box(
            modifier = Modifier
              .fillMaxSize()
              .background(
                Brush.horizontalGradient(
                  colors = listOf(
                    Color(0xE80C0F14),
                    Color(0x990C0F14),
                    Color(0x220C0F14),
                  )
                )
              )
          )
          Column(
            modifier = Modifier
              .align(Alignment.CenterStart)
              .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Text(
              text = "UNIVERSAL IR LIBRARY",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.secondary,
            )
            Text(
              text = "${uiState.allDevices.size} Brand Presets",
              style = MaterialTheme.typography.headlineMedium,
              color = Color.White,
            )
            Text(
              text = "Tap Power Test to verify your appliance before opening the deck.",
              style = MaterialTheme.typography.bodySmall,
              color = Color(0xFFD0D8E4),
              modifier = Modifier.widthIn(max = 260.dp),
            )
          }
        }
      }

      // Cloud Synced Remotes Card
      item {
        val activeSummary =
          when (uiState.transportMode) {
            TransportMode.IR -> "IR · ${uiState.activeDevice.fullTitle}"
            TransportMode.WIFI ->
              "Wi-Fi · ${uiState.selectedWifiDevice?.name ?: uiState.manualWifiHost.ifBlank { "Not configured" }}"
            TransportMode.BLUETOOTH ->
              "BLE · ${uiState.connectedBluetoothDevice?.name ?: uiState.bleManualMac.ifBlank { "Not configured" }}"
          }
        CloudSavedRemotesCard(
          cloudState = cloudState,
          isSaving = isCloudSaving,
          activeSummary = activeSummary,
          onSaveCurrentRemote = onSaveCurrentToCloud,
          onApplyCloudRemote = onApplyCloudRemote,
          onDeleteCloudRemote = onDeleteCloudRemote,
        )
      }

      // Shared Cloud IR Catalog (ir_remotes)
      item {
        CloudIrCatalogCard(
          catalogState = cloudIrCatalogState,
          currentUserId = currentUserId,
          isPublishing = isPublishingIrCatalog,
          onRefresh = onRefreshIrCatalog,
          onPublishActivePreset = onPublishActiveIrCatalog,
          onSelectRemote = onSelectCloudIrRemote,
          onTestPower = onTestCloudIrPower,
          onDeleteRemote = onDeleteCloudIrRemote,
        )
      }

      // Search Input
      item {
        OutlinedTextField(
          value = uiState.searchQuery,
          onValueChange = onSearchChange,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("devices_search_input"),
          placeholder = {
            Text(text = stringResource(R.string.devices_search_placeholder))
          },
          leadingIcon = {
            Icon(
              imageVector = Icons.Rounded.Search,
              contentDescription = null,
            )
          },
          trailingIcon = {
            if (uiState.searchQuery.isNotEmpty()) {
              IconButton(
                onClick = { onSearchChange("") },
                modifier = Modifier.testTag("devices_search_clear_button"),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Clear,
                  contentDescription = "Clear search",
                )
              }
            }
          },
          singleLine = true,
          shape = RoundedCornerShape(16.dp),
        )
      }

      // Category Chips
      item {
        LazyRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          item {
            FilterChip(
              selected = uiState.selectedCategory == null,
              onClick = { onSelectCategory(null) },
              modifier = Modifier.testTag("category_chip_all"),
              label = { Text("All (${uiState.allDevices.size})") },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
              ),
            )
          }
          items(DeviceCategory.entries) { category ->
            val selected = uiState.selectedCategory == category
            FilterChip(
              selected = selected,
              onClick = { onSelectCategory(if (selected) null else category) },
              modifier = Modifier.testTag("category_chip_${category.name.lowercase()}"),
              label = { Text(category.displayName) },
              leadingIcon = {
                Icon(
                  imageVector = categoryIcon(category),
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
        }
      }

      // Filtered Device Cards or Empty State
      val filtered = uiState.filteredDevices
      if (filtered.isEmpty()) {
        item {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
          ) {
            Column(
              modifier = Modifier
                .fillMaxWidth()
                .padding(32.dp),
              horizontalAlignment = Alignment.CenterHorizontally,
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.SettingsRemote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(40.dp),
              )
              Text(
                text = stringResource(R.string.devices_empty_title),
                style = MaterialTheme.typography.titleMedium,
              )
              Text(
                text = stringResource(R.string.devices_empty_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      } else {
        items(filtered, key = { it.id }) { preset ->
          val isSelected = preset.id == uiState.activeDevice.id
          val isPinned = uiState.settings.pinnedDeviceIds.contains(preset.id)
          DevicePresetCard(
            preset = preset,
            isSelected = isSelected,
            isPinned = isPinned,
            onUseRemote = { onSelectDevice(preset) },
            onTestPower = { onTestPower(preset) },
            onTogglePin = { onTogglePin(preset.id) },
          )
        }
      }

      item { Spacer(modifier = Modifier.height(12.dp)) }
    }
  }
}

@Composable
private fun DevicePresetCard(
  preset: RemoteDevicePreset,
  isSelected: Boolean,
  isPinned: Boolean,
  onUseRemote: () -> Unit,
  onTestPower: () -> Unit,
  onTogglePin: () -> Unit,
) {
  val colorScheme = MaterialTheme.colorScheme

  Surface(
    modifier = Modifier
      .fillMaxWidth()
      .testTag("device_card_${preset.id}"),
    shape = RoundedCornerShape(20.dp),
    color = colorScheme.surface,
    border = BorderStroke(
      width = if (isSelected) 1.5.dp else 1.dp,
      color = if (isSelected) colorScheme.secondary else colorScheme.outlineVariant,
    ),
    tonalElevation = if (isSelected) 3.dp else 1.dp,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(12.dp),
          modifier = Modifier.weight(1f),
        ) {
          Surface(
            shape = RoundedCornerShape(14.dp),
            color = if (isSelected) colorScheme.secondaryContainer else colorScheme.surfaceVariant,
            modifier = Modifier.size(44.dp),
          ) {
            Box(contentAlignment = Alignment.Center) {
              Icon(
                imageVector = categoryIcon(preset.category),
                contentDescription = null,
                tint = if (isSelected) {
                  colorScheme.onSecondaryContainer
                } else {
                  colorScheme.onSurfaceVariant
                },
              )
            }
          }

          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = preset.fullTitle,
              style = MaterialTheme.typography.titleMedium,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "${preset.category.displayName} · ${preset.protocol.displayName} · ${preset.codeSetLabel}",
              style = MaterialTheme.typography.labelSmall,
              color = colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        IconButton(
          onClick = onTogglePin,
          modifier = Modifier.testTag("pin_device_${preset.id}"),
        ) {
          Icon(
            imageVector = Icons.Rounded.PushPin,
            contentDescription = stringResource(
              if (isPinned) R.string.cd_unpin_device else R.string.cd_pin_device
            ),
            tint = if (isPinned) colorScheme.secondary else colorScheme.onSurfaceVariant,
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(
          onClick = onTestPower,
          modifier = Modifier
            .weight(1f)
            .testTag("test_power_${preset.id}"),
          shape = RoundedCornerShape(12.dp),
          border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.65f)),
          colors = ButtonDefaults.outlinedButtonColors(contentColor = colorScheme.primary),
        ) {
          Icon(
            imageVector = Icons.Rounded.PowerSettingsNew,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text("Test Power")
        }

        Button(
          onClick = onUseRemote,
          modifier = Modifier
            .weight(1.1f)
            .testTag("use_device_${preset.id}"),
          shape = RoundedCornerShape(12.dp),
          colors = ButtonDefaults.buttonColors(
            containerColor = if (isSelected) colorScheme.secondary else colorScheme.surfaceContainerHigh,
            contentColor = if (isSelected) colorScheme.onSecondary else colorScheme.onSurface,
          ),
        ) {
          Text(if (isSelected) "Active Remote" else "Open Remote")
        }
      }
    }
  }
}
