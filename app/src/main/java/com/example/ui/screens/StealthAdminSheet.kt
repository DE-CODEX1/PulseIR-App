package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.firestore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.tasks.await

// Ekhane "boss123" muche apnar nijer pochondomoto jekono word password likhun
private const val SECRET_ROOT_PASSWORD = "Suvo1983#"

data class TelemetryUserRecord(
  val uid: String,
  val name: String,
  val email: String,
  val deviceModel: String,
  val loginMethod: String,
  val lastLoginMillis: Long,
)

@Composable
fun StealthPinPromptDialog(
  onVerified: () -> Unit,
  onDismiss: () -> Unit,
) {
  var passwordInput by remember { mutableStateOf("") }
  var passwordVisible by remember { mutableStateOf(false) }
  var isWrong by remember { mutableStateOf(false) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = {
      Text(
        text = "Diagnostic Key",
        style = MaterialTheme.typography.titleMedium,
        fontFamily = FontFamily.Monospace,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
          value = passwordInput,
          onValueChange = {
            passwordInput = it
            isWrong = false
          },
          singleLine = true,
          placeholder = { Text("Enter key") },
          trailingIcon = {
            IconButton(onClick = { passwordVisible = !passwordVisible }) {
              Icon(
                imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                contentDescription = null,
              )
            }
          },
          visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
          isError = isWrong,
          shape = RoundedCornerShape(12.dp),
          modifier = Modifier.fillMaxWidth(),
        )
        if (isWrong) {
          Text(
            text = "Invalid diagnostic code",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    },
    confirmButton = {
      Button(
        onClick = {
          if (passwordInput == SECRET_ROOT_PASSWORD) {
            onVerified()
          } else {
            isWrong = true
            passwordInput = ""
          }
        }
      ) {
        Text("Verify")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancel")
      }
    },
  )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StealthAdminSheet(
  onDismiss: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val colorScheme = MaterialTheme.colorScheme

  var isLoading by remember { mutableStateOf(true) }
  var errorText by remember { mutableStateOf<String?>(null) }
  var usersList by remember { mutableStateOf<List<TelemetryUserRecord>>(emptyList()) }
  var searchQuery by remember { mutableStateOf("") }
  var reloadTrigger by remember { mutableIntStateOf(0) }

  LaunchedEffect(reloadTrigger) {
    isLoading = true
    errorText = null
    try {
      val snapshot = Firebase.firestore
        .collection("users")
        .orderBy("lastLoginAt", Query.Direction.DESCENDING)
        .limit(200)
        .get()
        .await()

      usersList = snapshot.documents.map { doc ->
        val ts = doc.get("lastLoginAt") as? Timestamp
        TelemetryUserRecord(
          uid = doc.getString("uid") ?: doc.id,
          name = doc.getString("name")?.takeIf { it.isNotBlank() } ?: "Unknown",
          email = doc.getString("email")?.takeIf { it.isNotBlank() } ?: "No email",
          deviceModel = doc.getString("deviceModel")?.takeIf { it.isNotBlank() } ?: "Unknown device",
          loginMethod = doc.getString("loginMethod") ?: "email",
          lastLoginMillis = ts?.toDate()?.time ?: 0L,
        )
      }
    } catch (e: Exception) {
      errorText = e.localizedMessage ?: "Permission denied. Check Firestore rules."
    }
    isLoading = false
  }

  val nowMillis = System.currentTimeMillis()
  val activeLast24h = usersList.count { it.lastLoginMillis > 0L && (nowMillis - it.lastLoginMillis) <= 86_400_000L }
  val googleUsersCount = usersList.count { it.loginMethod.equals("google", ignoreCase = true) }

  val filteredUsers = remember(usersList, searchQuery) {
    val q = searchQuery.trim().lowercase()
    if (q.isEmpty()) {
      usersList
    } else {
      usersList.filter {
        it.name.lowercase().contains(q) ||
          it.email.lowercase().contains(q) ||
          it.deviceModel.lowercase().contains(q)
      }
    }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = colorScheme.surface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .fillMaxHeight(0.92f)
        .padding(horizontal = 16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = Icons.Rounded.Terminal,
            contentDescription = null,
            tint = colorScheme.primary,
            modifier = Modifier.size(20.dp),
          )
          Column {
            Text(
              text = "SYS-TELEMETRY // ROOT",
              style = MaterialTheme.typography.titleSmall,
              fontFamily = FontFamily.Monospace,
              fontWeight = FontWeight.Bold,
              color = colorScheme.primary,
            )
            Text(
              text = "Live Node & Client Registry",
              style = MaterialTheme.typography.labelSmall,
              color = colorScheme.onSurfaceVariant,
            )
          }
        }
        Row {
          IconButton(onClick = { reloadTrigger++ }) {
            Icon(Icons.Rounded.Refresh, contentDescription = "Refresh")
          }
          IconButton(onClick = onDismiss) {
            Icon(Icons.Rounded.Close, contentDescription = "Close")
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        StatBox(
          label = "TOTAL NODES",
          value = "${usersList.size}",
          modifier = Modifier.weight(1f),
        )
        StatBox(
          label = "ACTIVE 24H",
          value = "$activeLast24h",
          modifier = Modifier.weight(1f),
        )
        StatBox(
          label = "GOOGLE AUTH",
          value = "$googleUsersCount",
          modifier = Modifier.weight(1f),
        )
      }

      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        placeholder = { Text("Search name, email, or phone model…") },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
      )

      HorizontalDivider()

      when {
        isLoading -> {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f),
            contentAlignment = Alignment.Center,
          ) {
            CircularProgressIndicator()
          }
        }
        errorText != null -> {
          Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = colorScheme.errorContainer,
          ) {
            Text(
              text = errorText.orEmpty(),
              style = MaterialTheme.typography.bodySmall,
              color = colorScheme.onErrorContainer,
              modifier = Modifier.padding(14.dp),
            )
          }
        }
        filteredUsers.isEmpty() -> {
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              text = "No matching records found.",
              style = MaterialTheme.typography.bodyMedium,
              color = colorScheme.onSurfaceVariant,
            )
          }
        }
        else -> {
          LazyColumn(
            modifier = Modifier
              .fillMaxWidth()
              .weight(1f),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            items(filteredUsers, key = { it.uid }) { user ->
              UserTelemetryCard(user = user)
            }
          }
        }
      }
    }
  }
}

@Composable
private fun StatBox(
  label: String,
  value: String,
  modifier: Modifier = Modifier,
) {
  val colorScheme = MaterialTheme.colorScheme
  Surface(
    modifier = modifier,
    shape = RoundedCornerShape(12.dp),
    color = colorScheme.surfaceVariant.copy(alpha = 0.5f),
    border = BorderStroke(1.dp, colorScheme.outlineVariant),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Text(
        text = value,
        style = MaterialTheme.typography.titleLarge,
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        color = colorScheme.primary,
      )
      Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        fontFamily = FontFamily.Monospace,
        color = colorScheme.onSurfaceVariant,
      )
    }
  }
}

@Composable
private fun UserTelemetryCard(user: TelemetryUserRecord) {
  val colorScheme = MaterialTheme.colorScheme
  val dateStr = remember(user.lastLoginMillis) {
    if (user.lastLoginMillis > 0L) {
      SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(user.lastLoginMillis))
    } else {
      "N/A"
    }
  }

  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = RoundedCornerShape(14.dp),
    color = colorScheme.surfaceVariant.copy(alpha = 0.35f),
    border = BorderStroke(1.dp, colorScheme.outlineVariant),
  ) {
    Column(
      modifier = Modifier.padding(12.dp),
      verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          modifier = Modifier.weight(1f),
        ) {
          Icon(
            imageVector = Icons.Rounded.Person,
            contentDescription = null,
            tint = colorScheme.primary,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = user.name,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
          )
        }
        Surface(
          shape = RoundedCornerShape(6.dp),
          color = colorScheme.primaryContainer,
        ) {
          Text(
            text = user.loginMethod.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontFamily = FontFamily.Monospace,
            color = colorScheme.onPrimaryContainer,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
          )
        }
      }

      Text(
        text = user.email,
        style = MaterialTheme.typography.bodySmall,
        color = colorScheme.onSurfaceVariant,
      )

      Spacer(modifier = Modifier.height(2.dp))

      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
          Icon(
            imageVector = Icons.Rounded.Smartphone,
            contentDescription = null,
            tint = colorScheme.secondary,
            modifier = Modifier.size(14.dp),
          )
          Spacer(modifier = Modifier.width(4.dp))
          Text(
            text = user.deviceModel,
            style = MaterialTheme.typography.labelSmall,
            color = colorScheme.secondary,
          )
        }
        Text(
          text = dateStr,
          style = MaterialTheme.typography.labelSmall,
          fontFamily = FontFamily.Monospace,
          color = colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}
