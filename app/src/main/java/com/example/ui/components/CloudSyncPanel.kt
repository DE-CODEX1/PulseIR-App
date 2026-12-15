package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.cloud.CloudIrCatalogUiState
import com.example.cloud.CloudRemotesUiState
import com.example.cloud.CloudSavedRemote
import com.example.cloud.IrRemoteModel
import com.example.ui.TransportMode

@Composable
fun CloudSavedRemotesCard(
  cloudState: CloudRemotesUiState,
  isSaving: Boolean,
  activeSummary: String,
  onSaveCurrentRemote: () -> Unit,
  onApplyCloudRemote: (CloudSavedRemote) -> Unit,
  onDeleteCloudRemote: (CloudSavedRemote) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colorScheme = MaterialTheme.colorScheme

  Surface(
    modifier = modifier
      .fillMaxWidth()
      .testTag("cloud_saved_remotes_card"),
    shape = RoundedCornerShape(20.dp),
    color = colorScheme.surface,
    border = BorderStroke(1.dp, colorScheme.secondary.copy(alpha = 0.45f)),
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
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = Icons.Rounded.CloudDone,
            contentDescription = null,
            tint = colorScheme.secondary,
            modifier = Modifier.size(20.dp),
          )
          Column {
            Text(
              text = stringResource(R.string.cloud_synced_remotes_title),
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text = "Active: $activeSummary",
              style = MaterialTheme.typography.labelSmall,
              color = colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        FilledTonalButton(
          onClick = onSaveCurrentRemote,
          enabled = !isSaving,
          modifier = Modifier.testTag("cloud_save_active_button"),
          shape = RoundedCornerShape(12.dp),
        ) {
          if (isSaving) {
            CircularProgressIndicator(
              modifier = Modifier.size(15.dp),
              strokeWidth = 2.dp,
            )
          } else {
            Icon(
              imageVector = Icons.Rounded.CloudUpload,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
          }
          Spacer(modifier = Modifier.width(6.dp))
          Text(stringResource(R.string.cloud_save_current_button))
        }
      }

      when (cloudState) {
        CloudRemotesUiState.Loading -> {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            Text(
              text = "Syncing your saved remotes…",
              style = MaterialTheme.typography.bodySmall,
              color = colorScheme.onSurfaceVariant,
            )
          }
        }
        is CloudRemotesUiState.Error -> {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = colorScheme.errorContainer,
          ) {
            Text(
              text = cloudState.message,
              style = MaterialTheme.typography.bodySmall,
              color = colorScheme.onErrorContainer,
              modifier = Modifier.padding(12.dp),
            )
          }
        }
        is CloudRemotesUiState.Success -> {
          if (cloudState.remotes.isEmpty()) {
            Text(
              text = stringResource(R.string.cloud_empty_remotes_hint),
              style = MaterialTheme.typography.bodySmall,
              color = colorScheme.onSurfaceVariant,
            )
          } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              cloudState.remotes.forEach { remote ->
                CloudRemoteRow(
                  remote = remote,
                  onApply = { onApplyCloudRemote(remote) },
                  onDelete = { onDeleteCloudRemote(remote) },
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CloudRemoteRow(
  remote: CloudSavedRemote,
  onApply: () -> Unit,
  onDelete: () -> Unit,
) {
  val colorScheme = MaterialTheme.colorScheme
  val icon =
    when (remote.resolvedTransportMode()) {
      TransportMode.IR -> Icons.Rounded.Sensors
      TransportMode.WIFI -> Icons.Rounded.Wifi
      TransportMode.BLUETOOTH -> Icons.Rounded.Bluetooth
    }

  Surface(
    onClick = onApply,
    modifier = Modifier
      .fillMaxWidth()
      .testTag("cloud_remote_item_${remote.id}"),
    shape = RoundedCornerShape(14.dp),
    color = colorScheme.surfaceVariant.copy(alpha = 0.55f),
    border = BorderStroke(1.dp, colorScheme.outlineVariant),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.weight(1f),
      ) {
        Surface(
          shape = RoundedCornerShape(10.dp),
          color = colorScheme.secondaryContainer,
          modifier = Modifier.size(34.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = icon,
              contentDescription = remote.transportType,
              tint = colorScheme.onSecondaryContainer,
              modifier = Modifier.size(18.dp),
            )
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = remote.name,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = "${remote.resolvedTransportMode().shortLabel} · ${remote.subtitle}",
            style = MaterialTheme.typography.labelSmall,
            color = colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      IconButton(
        onClick = onDelete,
        modifier = Modifier.testTag("cloud_delete_${remote.id}"),
      ) {
        Icon(
          imageVector = Icons.Rounded.DeleteOutline,
          contentDescription = "Delete synced remote ${remote.name}",
          tint = colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
fun CloudAccountCard(
  userDisplayName: String?,
  userEmail: String?,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colorScheme = MaterialTheme.colorScheme
  Surface(
    modifier = modifier
      .fillMaxWidth()
      .testTag("cloud_account_card"),
    shape = RoundedCornerShape(20.dp),
    color = colorScheme.surface,
    border = BorderStroke(1.dp, colorScheme.outlineVariant),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(16.dp),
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
          color = colorScheme.secondaryContainer,
          modifier = Modifier.size(42.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = Icons.Rounded.Person,
              contentDescription = null,
              tint = colorScheme.onSecondaryContainer,
            )
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(
            text = userDisplayName?.takeIf { it.isNotBlank() } ?: "Google Account",
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
          Text(
            text = userEmail?.takeIf { it.isNotBlank() } ?: "Cloud Sync Connected",
            style = MaterialTheme.typography.bodySmall,
            color = colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      OutlinedButton(
        onClick = onSignOut,
        modifier = Modifier.testTag("cloud_sign_out_button"),
        shape = RoundedCornerShape(12.dp),
      ) {
        Icon(
          imageVector = Icons.AutoMirrored.Rounded.Logout,
          contentDescription = null,
          modifier = Modifier.size(16.dp),
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(stringResource(R.string.auth_sign_out))
      }
    }
  }
}

@Composable
fun CloudIrCatalogCard(
  catalogState: CloudIrCatalogUiState,
  currentUserId: String,
  isPublishing: Boolean,
  onRefresh: () -> Unit,
  onPublishActivePreset: () -> Unit,
  onSelectRemote: (IrRemoteModel) -> Unit,
  onTestPower: (IrRemoteModel) -> Unit,
  onDeleteRemote: (IrRemoteModel) -> Unit,
  modifier: Modifier = Modifier,
) {
  val colorScheme = MaterialTheme.colorScheme

  Surface(
    modifier = modifier
      .fillMaxWidth()
      .testTag("cloud_ir_catalog_card"),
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
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = Icons.Rounded.CloudDownload,
            contentDescription = null,
            tint = colorScheme.primary,
            modifier = Modifier.size(20.dp),
          )
          Text(
            text = stringResource(R.string.cloud_ir_catalog_title),
            style = MaterialTheme.typography.titleMedium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        IconButton(
          onClick = onRefresh,
          modifier = Modifier.testTag("cloud_ir_catalog_refresh_button"),
        ) {
          Icon(
            imageVector = Icons.Rounded.Refresh,
            contentDescription = "Refresh ir_remotes catalog",
          )
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        FilledTonalButton(
          onClick = onPublishActivePreset,
          enabled = !isPublishing,
          modifier = Modifier
            .fillMaxWidth()
            .testTag("cloud_ir_catalog_publish_button"),
          shape = RoundedCornerShape(12.dp),
        ) {
          if (isPublishing) {
            CircularProgressIndicator(
              modifier = Modifier.size(16.dp),
              strokeWidth = 2.dp,
            )
          } else {
            Icon(
              imageVector = Icons.Rounded.CloudUpload,
              contentDescription = null,
              modifier = Modifier.size(16.dp),
            )
          }
          Spacer(modifier = Modifier.width(6.dp))
          Text(stringResource(R.string.cloud_ir_catalog_publish))
        }
      }

      when (catalogState) {
        CloudIrCatalogUiState.Loading -> {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            Text(
              text = "Fetching ir_remotes from Firestore…",
              style = MaterialTheme.typography.bodySmall,
              color = colorScheme.onSurfaceVariant,
            )
          }
        }
        is CloudIrCatalogUiState.Error -> {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = colorScheme.errorContainer,
          ) {
            Text(
              text = catalogState.message,
              style = MaterialTheme.typography.bodySmall,
              color = colorScheme.onErrorContainer,
              modifier = Modifier.padding(12.dp),
            )
          }
        }
        is CloudIrCatalogUiState.Success -> {
          if (catalogState.remotes.isEmpty()) {
            Text(
              text = stringResource(R.string.cloud_ir_catalog_empty),
              style = MaterialTheme.typography.bodySmall,
              color = colorScheme.onSurfaceVariant,
            )
          } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
              catalogState.remotes.forEach { remote ->
                CloudIrCatalogRow(
                  remote = remote,
                  canDelete = remote.authorUid == currentUserId,
                  onSelect = { onSelectRemote(remote) },
                  onTestPower = { onTestPower(remote) },
                  onDelete = { onDeleteRemote(remote) },
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun CloudIrCatalogRow(
  remote: IrRemoteModel,
  canDelete: Boolean,
  onSelect: () -> Unit,
  onTestPower: () -> Unit,
  onDelete: () -> Unit,
) {
  val colorScheme = MaterialTheme.colorScheme
  Surface(
    onClick = onSelect,
    modifier = Modifier
      .fillMaxWidth()
      .testTag("cloud_ir_catalog_item_${remote.id}"),
    shape = RoundedCornerShape(14.dp),
    color = colorScheme.surfaceVariant.copy(alpha = 0.55f),
    border = BorderStroke(1.dp, colorScheme.outlineVariant),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(start = 12.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = remote.displayTitle(),
          style = MaterialTheme.typography.titleSmall,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
        Text(
          text = "${remote.category} · ${remote.resolvedFrequencyHz() / 1000} kHz · ${remote.buttons.size} keys",
          style = MaterialTheme.typography.labelSmall,
          color = colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }

      Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(
          onClick = onTestPower,
          modifier = Modifier.testTag("cloud_ir_power_${remote.id}"),
        ) {
          Icon(
            imageVector = Icons.Rounded.PowerSettingsNew,
            contentDescription = "Test power for ${remote.displayTitle()}",
            tint = colorScheme.primary,
          )
        }
        if (canDelete) {
          IconButton(
            onClick = onDelete,
            modifier = Modifier.testTag("cloud_ir_delete_${remote.id}"),
          ) {
            Icon(
              imageVector = Icons.Rounded.DeleteOutline,
              contentDescription = "Delete ${remote.displayTitle()}",
              tint = colorScheme.onSurfaceVariant,
            )
          }
        }
      }
    }
  }
}
