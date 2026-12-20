package com.example

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DevicesOther
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.SettingsRemote
import androidx.compose.material.icons.outlined.WifiTethering
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.DevicesOther
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.cloud.CloudIrCatalogUiState
import com.example.cloud.CloudRemoteRepository
import com.example.cloud.CloudRemotesUiState
import com.example.cloud.CloudSavedRemote
import com.example.cloud.CloudSyncViewModel
import com.example.cloud.GoogleAuthHelper
import com.example.cloud.IrRemoteModel
import com.example.connectivity.BluetoothRemoteController
import com.example.ir.RemoteKey
import com.example.ui.PulseIrTab
import com.example.ui.PulseIrUiState
import com.example.ui.PulseIrViewModel
import com.example.ui.TransportMode
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ConnectivityScreen
import com.example.ui.screens.DevicesCatalogScreen
import com.example.ui.screens.IrLabScreen
import com.example.ui.screens.RemoteDeckScreen
import com.example.ui.screens.StealthAdminSheet
import com.example.ui.screens.StealthPinPromptDialog
import com.example.ui.screens.UniversalIrMatcherSheet
import com.example.ui.theme.PulseIrTheme
import com.example.update.AppUpdateUiState
import com.example.update.PlayAppUpdateController
import com.google.android.gms.ads.MobileAds
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private const val CASHFREE_PRO_PAYMENT_URL = "https://payments.cashfree.com/forms/pulseir-pro"

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    try {
      if (FirebaseApp.getApps(this).isEmpty()) {
        FirebaseApp.initializeApp(this)
      }
    } catch (_: Exception) {
    }
    enableEdgeToEdge()
    MobileAds.initialize(this) {}
    RewardedAdHelper.load(this)
    setContent {
      val context = LocalContext.current
      val lifecycleOwner = LocalLifecycleOwner.current
      val viewModel: PulseIrViewModel = viewModel()
      val uiState by viewModel.uiState.collectAsStateWithLifecycle()
      val darkTheme = uiState.settings.darkThemeEnabled

      val updateController = remember(context) { PlayAppUpdateController(context) }
      val updateState by updateController.updateState.collectAsStateWithLifecycle()
      var dismissPopupForSession by remember { mutableStateOf(false) }

      // Stealth Admin Trigger States
      var showStealthPinDialog by remember { mutableStateOf(false) }
      var showStealthAdminSheet by remember { mutableStateOf(false) }

      // 62-Brand Universal Device Hub & Smart Matcher State
      var showUniversalHubSheet by remember { mutableStateOf(false) }

      // Pro Upgrade Dialog State
      var showProUpgradeDialog by remember { mutableStateOf(false) }

      val snackbarHostState = remember { SnackbarHostState() }
      val coroutineScope = rememberCoroutineScope()
      var hasNotifiedMissingIr by remember { mutableStateOf(false) }

      val bluetoothPermissionLauncher =
        rememberLauncherForActivityResult(
          contract = ActivityResultContracts.RequestMultiplePermissions()
        ) { grants ->
          val allGranted = grants.values.all { it }
          viewModel.onBluetoothPermissionsResult(allGranted)
        }

      LaunchedEffect(updateController) {
        updateController.checkForUpdate(silent = true)
      }

      LaunchedEffect(updateState) {
        if (updateState is AppUpdateUiState.Downloading ||
          updateState is AppUpdateUiState.DownloadedReadyToInstall
        ) {
          dismissPopupForSession = false
        }
      }

      LaunchedEffect(uiState.connectivityNoticeId) {
        val notice = uiState.connectivityNotice ?: return@LaunchedEffect
        if (uiState.connectivityNoticeId > 0L) {
          snackbarHostState.currentSnackbarData?.dismiss()
          snackbarHostState.showSnackbar(
            message = notice,
            duration = SnackbarDuration.Short,
          )
        }
      }

      LaunchedEffect(uiState.pulseTriggerId) {
        val event = uiState.lastEvent ?: return@LaunchedEffect
        val feedback =
          when {
            event.errorMessage != null -> event.errorMessage
            uiState.transportMode == TransportMode.IR &&
              !event.transmittedOnHardware &&
              !hasNotifiedMissingIr -> {
              hasNotifiedMissingIr = true
              "No IR blaster detected on this phone — waveform preview shown."
            }
            else -> null
          }
        if (feedback != null) {
          snackbarHostState.currentSnackbarData?.dismiss()
          snackbarHostState.showSnackbar(
            message = feedback,
            duration = SnackbarDuration.Short,
          )
        }
      }

      DisposableEffect(lifecycleOwner, updateController) {
        val observer = LifecycleEventObserver { _, event ->
          when (event) {
            Lifecycle.Event.ON_START -> updateController.registerListener()
            Lifecycle.Event.ON_RESUME -> viewModel.refreshHardwareInfo()
            Lifecycle.Event.ON_STOP -> updateController.unregisterListener()
            else -> Unit
          }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
          lifecycleOwner.lifecycle.removeObserver(observer)
          updateController.unregisterListener()
        }
      }

      SideEffect {
        val barStyle =
          if (darkTheme) {
            SystemBarStyle.dark(Color.Transparent.toArgb())
          } else {
            SystemBarStyle.light(Color.Transparent.toArgb(), Color.Transparent.toArgb())
          }
        enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
      }

      val isFirebaseReady = remember {
        try {
          FirebaseApp.getApps(context).isNotEmpty() || FirebaseApp.initializeApp(context) != null
        } catch (_: Exception) {
          false
        }
      }

      var currentUser by remember {
        mutableStateOf(
          if (isFirebaseReady) {
            try {
              Firebase.auth.currentUser
            } catch (_: Exception) {
              null
            }
          } else {
            null
          }
        )
      }

      DisposableEffect(isFirebaseReady) {
        if (!isFirebaseReady) {
          onDispose {}
        } else {
          val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
          }
          try {
            Firebase.auth.addAuthStateListener(listener)
          } catch (_: Exception) {
          }
          onDispose {
            try {
              Firebase.auth.removeAuthStateListener(listener)
            } catch (_: Exception) {
            }
          }
        }
      }

      // Real-time Pro License Listener (pro_licenses/{email})
      var isPro by remember { mutableStateOf(false) }

      // 24-Hour Rewarded Ad Pro Trial State
      val prefs = remember { context.getSharedPreferences("pulseir_prefs", Context.MODE_PRIVATE) }
      var tempProUntil by remember { mutableLongStateOf(prefs.getLong("temp_pro_until", 0L)) }
      val hasActivePro = isPro || tempProUntil > System.currentTimeMillis()

      DisposableEffect(isFirebaseReady, currentUser?.email) {
        val email = currentUser?.email?.lowercase()
        if (!isFirebaseReady || email.isNullOrEmpty()) {
          isPro = false
          onDispose {}
        } else {
          val registration = try {
            FirebaseFirestore.getInstance()
              .collection("pro_licenses")
              .document(email)
              .addSnapshotListener { snapshot, error ->
                if (error != null) {
                  isPro = false
                  return@addSnapshotListener
                }
                isPro = snapshot?.exists() == true && snapshot.getBoolean("isPro") == true
              }
          } catch (_: Exception) {
            null
          }
          onDispose {
            registration?.remove()
          }
        }
      }

      val openPaymentPage: () -> Unit = {
        try {
          val intent = Intent(Intent.ACTION_VIEW, Uri.parse(CASHFREE_PRO_PAYMENT_URL))
          context.startActivity(intent)
        } catch (_: Exception) {
          coroutineScope.launch {
            snackbarHostState.showSnackbar("Unable to open payment link.")
          }
        }
      }

      PulseIrTheme(darkTheme = darkTheme) {
        if (!dismissPopupForSession) {
          AutoUpdatePopupDialog(
            updateState = updateState,
            onStartUpdate = { updateController.startDownloadAndInstall() },
            onCompleteUpdate = { updateController.completeDownloadedUpdate() },
            onDismiss = { dismissPopupForSession = true },
          )
        }

        if (showStealthPinDialog) {
          StealthPinPromptDialog(
            onVerified = {
              showStealthPinDialog = false
              showStealthAdminSheet = true
            },
            onDismiss = { showStealthPinDialog = false },
          )
        }

        if (showStealthAdminSheet) {
          StealthAdminSheet(
            onDismiss = { showStealthAdminSheet = false },
          )
        }

        if (showUniversalHubSheet) {
          UniversalIrMatcherSheet(
            onDismiss = { showUniversalHubSheet = false },
          )
        }

        if (showProUpgradeDialog) {
          ProUpgradeDialog(
            userEmail = currentUser?.email,
            onUpgradeClick = {
              showProUpgradeDialog = false
              openPaymentPage()
            },
            onWatchAdClick = {
              val activity = context as? Activity ?: return@ProUpgradeDialog
              RewardedAdHelper.show(
                activity = activity,
                onRewardEarned = {
                  val unlockUntil = System.currentTimeMillis() + (24 * 60 * 60 * 1000L)
                  prefs.edit().putLong("temp_pro_until", unlockUntil).apply()
                  tempProUntil = unlockUntil
                  showProUpgradeDialog = false
                  coroutineScope.launch {
                    snackbarHostState.showSnackbar("Pro unlocked for 24 hours!")
                  }
                },
                onNotReady = {
                  coroutineScope.launch {
                    snackbarHostState.showSnackbar("Ad loading... try again in a few seconds.")
                  }
                },
              )
            },
            onDismiss = { showProUpgradeDialog = false },
          )
        }

        val signedInUser = currentUser
        if (signedInUser == null) {
          AuthScreen()
        } else {
          // First-time Onboarding Guide (Free vs Pro Mode)
          var showOnboardingGuide by remember(hasActivePro) {
            mutableStateOf(!OnboardingPrefs.hasSeenGuide(context, hasActivePro))
          }

          if (showOnboardingGuide) {
            AppOnboardingDialog(
              isPro = hasActivePro,
              onDismiss = {
                OnboardingPrefs.markGuideSeen(context, hasActivePro)
                showOnboardingGuide = false
              },
              onUpgradeClick = {
                showProUpgradeDialog = true
              },
            )
          }

          val uid = signedInUser.uid
          key(uid) {
            val appContext = context.applicationContext
            val cloudViewModel: CloudSyncViewModel =
              viewModel(
                key = uid,
                factory = viewModelFactory {
                  initializer {
                    CloudSyncViewModel(
                      repository = CloudRemoteRepository(appContext),
                      userId = uid,
                    )
                  }
                },
              )
            val cloudState by cloudViewModel.remotesState.collectAsStateWithLifecycle()
            val isCloudSaving by cloudViewModel.isSaving.collectAsStateWithLifecycle()
            val cloudIrCatalogState by cloudViewModel.cloudIrCatalogState.collectAsStateWithLifecycle()
            val isPublishingIrCatalog by cloudViewModel.isPublishingCatalog.collectAsStateWithLifecycle()
            val cloudNotice by cloudViewModel.cloudNotice.collectAsStateWithLifecycle()
            val cloudNoticeId by cloudViewModel.cloudNoticeId.collectAsStateWithLifecycle()

            LaunchedEffect(cloudNoticeId) {
              val msg = cloudNotice ?: return@LaunchedEffect
              if (cloudNoticeId > 0L) {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(
                  message = msg,
                  duration = SnackbarDuration.Short,
                )
              }
            }

            PulseIrAppShell(
              uiState = uiState,
              updateState = updateState,
              currentUserId = uid,
              isPro = hasActivePro,
              cloudState = cloudState,
              isCloudSaving = isCloudSaving,
              cloudIrCatalogState = cloudIrCatalogState,
              isPublishingIrCatalog = isPublishingIrCatalog,
              userDisplayName = signedInUser.displayName,
              userEmail = signedInUser.email,
              snackbarHostState = snackbarHostState,
              viewModel = viewModel,
              onSecretTrigger = { showStealthPinDialog = true },
              onOpenUniversalHub = {
                if (hasActivePro) {
                  showUniversalHubSheet = true
                } else {
                  showProUpgradeDialog = true
                }
              },
              onRequestProUpgrade = { showProUpgradeDialog = true },
              onRefreshIrCatalog = { cloudViewModel.refreshIrCatalog() },
              onPublishActiveIrCatalog = { cloudViewModel.publishPresetToIrCatalog(uiState.activeDevice) },
              onSelectCloudIrRemote = { remote -> viewModel.selectCloudIrRemote(remote, switchToRemoteTab = true) },
              onTestCloudIrPower = { remote -> viewModel.transmitCloudIrRemotePower(remote) },
              onDeleteCloudIrRemote = { remote -> cloudViewModel.deleteFromIrCatalog(remote) },
              onSaveCurrentToCloud = {
                when (uiState.transportMode) {
                  TransportMode.IR -> cloudViewModel.saveIrPreset(uiState.activeDevice)
                  TransportMode.WIFI -> {
                    val selected = uiState.selectedWifiDevice
                    if (selected != null) {
                      cloudViewModel.saveWifiDevice(
                        device = selected,
                        endpoint = uiState.customWifiEndpoint,
                        method = uiState.customWifiMethod,
                      )
                    } else {
                      cloudViewModel.saveWifiProfile(
                        name = "${uiState.manualWifiProtocol.displayName} (${uiState.manualWifiHost})",
                        host = uiState.manualWifiHost,
                        port = uiState.manualWifiPort.toIntOrNull() ?: 80,
                        protocolName = uiState.manualWifiProtocol.name,
                        endpoint = uiState.customWifiEndpoint,
                        method = uiState.customWifiMethod,
                      )
                    }
                  }
                  TransportMode.BLUETOOTH -> {
                    val connected = uiState.connectedBluetoothDevice
                    if (connected != null) {
                      cloudViewModel.saveBleDevice(
                        device = connected,
                        serviceUuid = uiState.bleServiceUuid,
                        charUuid = uiState.bleCharUuid,
                        payload = uiState.bleCommandPayload,
                      )
                    } else {
                      cloudViewModel.saveBleProfile(
                        name = "BLE ${uiState.bleManualMac}",
                        mac = uiState.bleManualMac,
                        serviceUuid = uiState.bleServiceUuid,
                        charUuid = uiState.bleCharUuid,
                        payload = uiState.bleCommandPayload,
                      )
                    }
                  }
                }
              },
              onApplyCloudRemote = { remote -> viewModel.applyCloudSavedRemote(remote) },
              onDeleteCloudRemote = { remote -> cloudViewModel.deleteRemote(remote) },
              onSignOut = {
                coroutineScope.launch {
                  GoogleAuthHelper.signOut(context)
                }
              },
              onRequestBluetoothPermissions = {
                val required = BluetoothRemoteController.requiredRuntimePermissions()
                if (required.isEmpty()) {
                  viewModel.onBluetoothPermissionsResult(true)
                } else {
                  bluetoothPermissionLauncher.launch(required)
                }
              },
              onCheckForUpdate = {
                dismissPopupForSession = false
                updateController.checkForUpdate(silent = false)
              },
              onStartUpdate = { updateController.startDownloadAndInstall() },
              onCompleteUpdate = { updateController.completeDownloadedUpdate() },
            )
          }
        }
      }
    }
  }
}

@Composable
private fun ProUpgradeDialog(
  userEmail: String?,
  onUpgradeClick: () -> Unit,
  onWatchAdClick: () -> Unit,
  onDismiss: () -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    icon = {
      Icon(
        imageVector = Icons.Rounded.WorkspacePremium,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(36.dp),
      )
    },
    title = {
      Text(
        text = "Unlock PulseIR Pro — ₹99",
        fontWeight = FontWeight.Bold,
      )
    },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "One-time lifetime upgrade to unlock:\n• 62-Brand Universal Device Hub & Smart Matcher\n• Full IR Lab (Pronto/RAW codes & custom carrier Hz)",
          style = MaterialTheme.typography.bodyMedium,
        )
        if (!userEmail.isNullOrEmpty()) {
          Text(
            text = "Important: Pay using your logged-in email:\n$userEmail",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
          )
        }
        TextButton(onClick = onWatchAdClick) {
          Text("Watch Ad – Try Pro Free for 24h")
        }
      }
    },
    confirmButton = {
      Button(onClick = onUpgradeClick) {
        Text("Upgrade ₹99")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Later")
      }
    },
  )
}

@Composable
private fun ProLockedScreen(
  featureName: String,
  userEmail: String?,
  onUpgradeClick: () -> Unit,
) {
  Box(
    modifier = Modifier
      .fillMaxSize()
      .padding(24.dp),
    contentAlignment = Alignment.Center,
  ) {
    Column(
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Icon(
        imageVector = Icons.Rounded.Lock,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = Modifier.size(48.dp),
      )
      Text(
        text = "$featureName is a Pro Feature",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
      )
      Text(
        text = "Upgrade to PulseIR Pro for ₹99 (one-time lifetime) to unlock $featureName and the 62-Brand Universal Device Hub.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      if (!userEmail.isNullOrEmpty()) {
        Text(
          text = "Use email: $userEmail during checkout",
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.primary,
          textAlign = TextAlign.Center,
        )
      }
      Button(
        onClick = onUpgradeClick,
        modifier = Modifier.padding(top = 8.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.WorkspacePremium,
          contentDescription = null,
          modifier = Modifier.size(18.dp),
        )
        Text(
          text = "  Upgrade Now — ₹99",
          fontWeight = FontWeight.SemiBold,
        )
      }
    }
  }
}

@Composable
private fun AutoUpdatePopupDialog(
  updateState: AppUpdateUiState,
  onStartUpdate: () -> Unit,
  onCompleteUpdate: () -> Unit,
  onDismiss: () -> Unit,
) {
  when (updateState) {
    is AppUpdateUiState.UpdateAvailable -> {
      AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
          Icon(
            imageVector = Icons.Rounded.SystemUpdate,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(32.dp),
          )
        },
        title = {
          Text(
            text = "New Update Available (v${updateState.versionName})",
            fontWeight = FontWeight.Bold,
          )
        },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = "Installed: v${BuildConfig.VERSION_NAME}  →  New: v${updateState.versionName}",
              style = MaterialTheme.typography.labelLarge,
              color = MaterialTheme.colorScheme.primary,
            )
            Text(
              text = updateState.releaseNotes,
              style = MaterialTheme.typography.bodyMedium,
            )
          }
        },
        confirmButton = {
          Button(onClick = onStartUpdate) {
            Text("Update Now")
          }
        },
        dismissButton = {
          TextButton(onClick = onDismiss) {
            Text("Later")
          }
        },
      )
    }

    is AppUpdateUiState.Downloading -> {
      val pct = (updateState.progressFraction * 100).toInt()
      AlertDialog(
        onDismissRequest = {},
        icon = {
          Icon(
            imageVector = Icons.Rounded.SystemUpdate,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(32.dp),
          )
        },
        title = {
          Text(text = "Downloading Update…", fontWeight = FontWeight.Bold)
        },
        text = {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (updateState.totalBytesToDownload > 0L) {
              LinearProgressIndicator(
                progress = { updateState.progressFraction },
                modifier = Modifier.fillMaxWidth(),
              )
              Text(
                text = "$pct% downloaded",
                style = MaterialTheme.typography.labelMedium,
              )
            } else {
              LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
              Text(
                text = "Downloading PulseIR APK…",
                style = MaterialTheme.typography.labelMedium,
              )
            }
          }
        },
        confirmButton = {},
      )
    }

    AppUpdateUiState.DownloadedReadyToInstall -> {
      AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
          Icon(
            imageVector = Icons.Rounded.SystemUpdate,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(32.dp),
          )
        },
        title = {
          Text(text = "Update Ready to Install", fontWeight = FontWeight.Bold)
        },
        text = {
          Text(
            text = "Tap Install Update to upgrade PulseIR to the newest version without losing your saved remotes.",
            style = MaterialTheme.typography.bodyMedium,
          )
        },
        confirmButton = {
          Button(onClick = onCompleteUpdate) {
            Text("Install Update")
          }
        },
        dismissButton = {
          TextButton(onClick = onDismiss) {
            Text("Later")
          }
        },
      )
    }

    else -> Unit
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PulseIrAppShell(
  uiState: PulseIrUiState,
  updateState: AppUpdateUiState,
  currentUserId: String,
  isPro: Boolean,
  cloudState: CloudRemotesUiState,
  isCloudSaving: Boolean,
  cloudIrCatalogState: CloudIrCatalogUiState,
  isPublishingIrCatalog: Boolean,
  userDisplayName: String?,
  userEmail: String?,
  snackbarHostState: SnackbarHostState,
  viewModel: PulseIrViewModel,
  onSecretTrigger: () -> Unit,
  onOpenUniversalHub: () -> Unit,
  onRequestProUpgrade: () -> Unit,
  onRefreshIrCatalog: () -> Unit,
  onPublishActiveIrCatalog: () -> Unit,
  onSelectCloudIrRemote: (IrRemoteModel) -> Unit,
  onTestCloudIrPower: (IrRemoteModel) -> Unit,
  onDeleteCloudIrRemote: (IrRemoteModel) -> Unit,
  onSaveCurrentToCloud: () -> Unit,
  onApplyCloudRemote: (CloudSavedRemote) -> Unit,
  onDeleteCloudRemote: (CloudSavedRemote) -> Unit,
  onSignOut: () -> Unit,
  onRequestBluetoothPermissions: () -> Unit,
  onCheckForUpdate: () -> Unit,
  onStartUpdate: () -> Unit,
  onCompleteUpdate: () -> Unit,
) {
  if (uiState.activeTab != PulseIrTab.REMOTE) {
    BackHandler {
      viewModel.selectTab(PulseIrTab.REMOTE)
    }
  }

  val navItems = listOf(
    Triple(
      PulseIrTab.REMOTE,
      stringResource(R.string.nav_remote),
      Icons.Rounded.SettingsRemote to Icons.Outlined.SettingsRemote,
    ),
    Triple(
      PulseIrTab.CONNECT,
      stringResource(R.string.nav_connect),
      Icons.Rounded.WifiTethering to Icons.Outlined.WifiTethering,
    ),
    Triple(
      PulseIrTab.DEVICES,
      stringResource(R.string.nav_devices),
      Icons.Rounded.DevicesOther to Icons.Outlined.DevicesOther,
    ),
    Triple(
      PulseIrTab.LAB,
      stringResource(R.string.nav_ir_lab),
      Icons.Rounded.Memory to Icons.Outlined.Memory,
    ),
  )

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavigationRail = maxWidth >= 600.dp

    if (useNavigationRail) {
      Row(
        modifier = Modifier
          .fillMaxSize()
          .windowInsetsPadding(WindowInsets.safeDrawing),
      ) {
        NavigationRail(
          modifier = Modifier.fillMaxHeight(),
          containerColor = MaterialTheme.colorScheme.surface,
        ) {
          navItems.forEach { (tab, label, icons) ->
            val selected = uiState.activeTab == tab
            NavigationRailItem(
              selected = selected,
              onClick = { viewModel.selectTab(tab) },
              modifier = Modifier.testTag("nav_rail_${tab.route}"),
              icon = {
                Icon(
                  imageVector = if (selected) icons.first else icons.second,
                  contentDescription = label,
                )
              },
              label = { Text(label) },
            )
          }
        }

        Scaffold(
          modifier = Modifier.weight(1f),
          contentWindowInsets = WindowInsets(0, 0, 0, 0),
          snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
          topBar = {
            PulseIrTopBar(
              activeTab = uiState.activeTab,
              isPro = isPro,
              onSecretTrigger = onSecretTrigger,
              onOpenUniversalHub = onOpenUniversalHub,
            )
          },
        ) { innerPadding ->
          PulseIrScreenContent(
            uiState = uiState,
            updateState = updateState,
            currentUserId = currentUserId,
            isPro = isPro,
            cloudState = cloudState,
            isCloudSaving = isCloudSaving,
            cloudIrCatalogState = cloudIrCatalogState,
            isPublishingIrCatalog = isPublishingIrCatalog,
            userDisplayName = userDisplayName,
            userEmail = userEmail,
            viewModel = viewModel,
            onRequestProUpgrade = onRequestProUpgrade,
            onRefreshIrCatalog = onRefreshIrCatalog,
            onPublishActiveIrCatalog = onPublishActiveIrCatalog,
            onSelectCloudIrRemote = onSelectCloudIrRemote,
            onTestCloudIrPower = onTestCloudIrPower,
            onDeleteCloudIrRemote = onDeleteCloudIrRemote,
            onSaveCurrentToCloud = onSaveCurrentToCloud,
            onApplyCloudRemote = onApplyCloudRemote,
            onDeleteCloudRemote = onDeleteCloudRemote,
            onSignOut = onSignOut,
            onRequestBluetoothPermissions = onRequestBluetoothPermissions,
            onCheckForUpdate = onCheckForUpdate,
            onStartUpdate = onStartUpdate,
            onCompleteUpdate = onCompleteUpdate,
            modifier = Modifier.padding(innerPadding),
          )
        }
      }
    } else {
      Scaffold(
        modifier = Modifier.fillMaxSize(),
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
          PulseIrTopBar(
            activeTab = uiState.activeTab,
            isPro = isPro,
            onSecretTrigger = onSecretTrigger,
            onOpenUniversalHub = onOpenUniversalHub,
          )
        },
        bottomBar = {
          NavigationBar(
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
          ) {
            navItems.forEach { (tab, label, icons) ->
              val selected = uiState.activeTab == tab
              NavigationBarItem(
                selected = selected,
                onClick = { viewModel.selectTab(tab) },
                modifier = Modifier.testTag("nav_bar_${tab.route}"),
                icon = {
                  Icon(
                    imageVector = if (selected) icons.first else icons.second,
                    contentDescription = label,
                  )
                },
                label = { Text(label) },
              )
            }
          }
        },
      ) { innerPadding ->
        PulseIrScreenContent(
          uiState = uiState,
          updateState = updateState,
          currentUserId = currentUserId,
          isPro = isPro,
          cloudState = cloudState,
          isCloudSaving = isCloudSaving,
          cloudIrCatalogState = cloudIrCatalogState,
          isPublishingIrCatalog = isPublishingIrCatalog,
          userDisplayName = userDisplayName,
          userEmail = userEmail,
          viewModel = viewModel,
          onRequestProUpgrade = onRequestProUpgrade,
          onRefreshIrCatalog = onRefreshIrCatalog,
          onPublishActiveIrCatalog = onPublishActiveIrCatalog,
          onSelectCloudIrRemote = onSelectCloudIrRemote,
          onTestCloudIrPower = onTestCloudIrPower,
          onDeleteCloudIrRemote = onDeleteCloudIrRemote,
          onSaveCurrentToCloud = onSaveCurrentToCloud,
          onApplyCloudRemote = onApplyCloudRemote,
          onDeleteCloudRemote = onDeleteCloudRemote,
          onSignOut = onSignOut,
          onRequestBluetoothPermissions = onRequestBluetoothPermissions,
          onCheckForUpdate = onCheckForUpdate,
          onStartUpdate = onStartUpdate,
          onCompleteUpdate = onCompleteUpdate,
          modifier = Modifier.padding(innerPadding),
        )
      }
    }
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PulseIrTopBar(
  activeTab: PulseIrTab,
  isPro: Boolean,
  onSecretTrigger: () -> Unit,
  onOpenUniversalHub: () -> Unit,
) {
  val titleText =
    when (activeTab) {
      PulseIrTab.REMOTE -> stringResource(R.string.app_name)
      PulseIrTab.CONNECT -> stringResource(R.string.nav_connect)
      PulseIrTab.DEVICES -> stringResource(R.string.nav_devices)
      PulseIrTab.LAB -> stringResource(R.string.nav_ir_lab)
    }

  var tapCount by remember { mutableIntStateOf(0) }
  var lastTapTime by remember { mutableLongStateOf(0L) }

  CenterAlignedTopAppBar(
    title = {
      Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
          text = if (isPro && activeTab == PulseIrTab.REMOTE) "$titleText PRO" else titleText,
          style = MaterialTheme.typography.titleLarge,
        )
        if (activeTab == PulseIrTab.REMOTE) {
          Text(
            text = "v${BuildConfig.VERSION_NAME}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
              .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
              ) {
                val now = System.currentTimeMillis()
                if (now - lastTapTime > 1500L) {
                  tapCount = 1
                } else {
                  tapCount++
                }
                lastTapTime = now
                if (tapCount >= 5) {
                  tapCount = 0
                  onSecretTrigger()
                }
              }
              .padding(horizontal = 12.dp, vertical = 2.dp),
          )
        }
      }
    },
    actions = {
      if (activeTab == PulseIrTab.REMOTE || activeTab == PulseIrTab.DEVICES) {
        IconButton(onClick = onOpenUniversalHub) {
          Icon(
            imageVector = if (isPro) Icons.Rounded.AutoFixHigh else Icons.Rounded.WorkspacePremium,
            contentDescription = "62-Brand Universal Device Hub",
            tint = MaterialTheme.colorScheme.primary,
          )
        }
      }
    },
    colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
      containerColor = MaterialTheme.colorScheme.background,
      titleContentColor = MaterialTheme.colorScheme.onBackground,
    ),
  )
}

@Composable
private fun PulseIrScreenContent(
  uiState: PulseIrUiState,
  updateState: AppUpdateUiState,
  currentUserId: String,
  isPro: Boolean,
  cloudState: CloudRemotesUiState,
  isCloudSaving: Boolean,
  cloudIrCatalogState: CloudIrCatalogUiState,
  isPublishingIrCatalog: Boolean,
  userDisplayName: String?,
  userEmail: String?,
  viewModel: PulseIrViewModel,
  onRequestProUpgrade: () -> Unit,
  onRefreshIrCatalog: () -> Unit,
  onPublishActiveIrCatalog: () -> Unit,
  onSelectCloudIrRemote: (IrRemoteModel) -> Unit,
  onTestCloudIrPower: (IrRemoteModel) -> Unit,
  onDeleteCloudIrRemote: (IrRemoteModel) -> Unit,
  onSaveCurrentToCloud: () -> Unit,
  onApplyCloudRemote: (CloudSavedRemote) -> Unit,
  onDeleteCloudRemote: (CloudSavedRemote) -> Unit,
  onSignOut: () -> Unit,
  onRequestBluetoothPermissions: () -> Unit,
  onCheckForUpdate: () -> Unit,
  onStartUpdate: () -> Unit,
  onCompleteUpdate: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(modifier = modifier.fillMaxSize()) {
    PlayUpdateBanner(
      updateState = updateState,
      onStartUpdate = onStartUpdate,
      onCompleteUpdate = onCompleteUpdate,
    )

    Box(modifier = Modifier.weight(1f)) {
      val cloudIrRemotesList =
        (cloudIrCatalogState as? CloudIrCatalogUiState.Success)?.remotes.orEmpty()

      when (uiState.activeTab) {
        PulseIrTab.REMOTE -> RemoteDeckScreen(
          uiState = uiState,
          cloudIrRemotes = cloudIrRemotesList,
          onPressKey = { key -> viewModel.pressRemoteKey(key) },
          onSelectDevice = { preset -> viewModel.selectDevice(preset, switchToRemoteTab = false) },
          onSelectCloudIrRemote = { remote -> viewModel.selectCloudIrRemote(remote, switchToRemoteTab = false) },
          onTogglePin = { id -> viewModel.togglePinDevice(id) },
          onOpenDevicesCatalog = { viewModel.selectTab(PulseIrTab.DEVICES) },
          onOpenConnectTab = { viewModel.selectTab(PulseIrTab.CONNECT) },
          onSelectTransportMode = { mode -> viewModel.selectTransportMode(mode) },
          onToggleNumpad = { visible -> viewModel.setNumpadVisible(visible) },
        )
        PulseIrTab.CONNECT -> ConnectivityScreen(
          uiState = uiState,
          onRefreshStatus = { viewModel.refreshHardwareInfo() },
          onScanWifi = { viewModel.scanWifiDevices() },
          onSelectWifiDevice = { device -> viewModel.selectWifiDevice(device, switchToRemote = true) },
          onDisconnectWifi = { viewModel.disconnectWifiDevice() },
          onManualHostChange = { viewModel.updateManualWifiHost(it) },
          onManualPortChange = { viewModel.updateManualWifiPort(it) },
          onManualProtocolChange = { viewModel.updateManualWifiProtocol(it) },
          onConnectManualWifi = { viewModel.connectManualWifiDevice() },
          onCustomEndpointChange = { viewModel.updateCustomWifiEndpoint(it) },
          onCustomMethodChange = { viewModel.updateCustomWifiMethod(it) },
          onApplyWifiPreset = { endpoint, method -> viewModel.applyWifiHttpPreset(endpoint, method) },
          onSendCustomHttpCommand = { viewModel.sendCustomWifiHttpCommand() },
          onRequestBluetoothPermissions = onRequestBluetoothPermissions,
          onStartBluetoothScan = { viewModel.startBluetoothScan() },
          onStopBluetoothScan = { viewModel.stopBluetoothScan() },
          onConnectBluetooth = { device -> viewModel.connectBluetoothDevice(device) },
          onDisconnectBluetooth = { viewModel.disconnectBluetoothDevice() },
          onBleManualMacChange = { viewModel.updateBleManualMac(it) },
          onConnectBleByMac = { viewModel.connectBluetoothByMac() },
          onSelectBleTarget = { viewModel.selectBleWritableTarget(it) },
          onBleServiceUuidChange = { viewModel.updateBleServiceUuid(it) },
          onBleCharUuidChange = { viewModel.updateBleCharUuid(it) },
          onBlePayloadChange = { viewModel.updateBleCommandPayload(it) },
          onTriggerBleBulbPreset = { turnOn -> viewModel.triggerBleSmartBulbPreset(turnOn) },
          onSendBleGattCommand = { viewModel.sendCustomBleGattCommand() },
        )
        PulseIrTab.DEVICES -> DevicesCatalogScreen(
          uiState = uiState,
          currentUserId = currentUserId,
          cloudState = cloudState,
          isCloudSaving = isCloudSaving,
          cloudIrCatalogState = cloudIrCatalogState,
          isPublishingIrCatalog = isPublishingIrCatalog,
          onSaveCurrentToCloud = onSaveCurrentToCloud,
          onApplyCloudRemote = onApplyCloudRemote,
          onDeleteCloudRemote = onDeleteCloudRemote,
          onRefreshIrCatalog = onRefreshIrCatalog,
          onPublishActiveIrCatalog = onPublishActiveIrCatalog,
          onSelectCloudIrRemote = onSelectCloudIrRemote,
          onTestCloudIrPower = onTestCloudIrPower,
          onDeleteCloudIrRemote = onDeleteCloudIrRemote,
          onSearchChange = { viewModel.setSearchQuery(it) },
          onSelectCategory = { viewModel.selectCategoryFilter(it) },
          onSelectDevice = { preset -> viewModel.selectDevice(preset, switchToRemoteTab = true) },
          onTestPower = { preset -> viewModel.pressRemoteKey(RemoteKey.POWER, targetDevice = preset) },
          onTogglePin = { id -> viewModel.togglePinDevice(id) },
        )
        PulseIrTab.LAB -> {
          if (isPro) {
            IrLabScreen(
              uiState = uiState,
              updateState = updateState,
              userDisplayName = userDisplayName,
              userEmail = userEmail,
              onSignOut = onSignOut,
              onCheckForUpdate = onCheckForUpdate,
              onStartUpdate = onStartUpdate,
              onCompleteUpdate = onCompleteUpdate,
              onRefreshHardware = { viewModel.refreshHardwareInfo() },
              onCustomInputChange = { viewModel.updateCustomInputText(it) },
              onCarrierChange = { viewModel.updateCustomCarrierHz(it) },
              onLoadSamplePronto = { viewModel.loadSamplePronto() },
              onLoadSampleRaw = { viewModel.loadSampleRaw() },
              onTransmitCustom = { viewModel.transmitCustomInput() },
              onReplayEvent = { event -> viewModel.replayEvent(event) },
              onClearHistory = { viewModel.clearHistory() },
              onToggleHaptics = { viewModel.setHapticsEnabled(it) },
              onToggleRepeatBoost = { viewModel.setRepeatBoostEnabled(it) },
              onToggleDarkTheme = { viewModel.setDarkThemeEnabled(it) },
            )
          } else {
            ProLockedScreen(
              featureName = "IR Lab",
              userEmail = userEmail,
              onUpgradeClick = onRequestProUpgrade,
            )
          }
        }
      }
    }

    if (!isPro) {
      BannerAdView()
    }
  }
}

@Composable
private fun PlayUpdateBanner(
  updateState: AppUpdateUiState,
  onStartUpdate: () -> Unit,
  onCompleteUpdate: () -> Unit,
) {
  val visible =
    updateState is AppUpdateUiState.UpdateAvailable ||
      updateState is AppUpdateUiState.Downloading ||
      updateState is AppUpdateUiState.DownloadedReadyToInstall

  AnimatedVisibility(visible = visible) {
    val colorScheme = MaterialTheme.colorScheme
    Surface(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 6.dp)
        .testTag("play_update_banner"),
      shape = RoundedCornerShape(16.dp),
      color = colorScheme.secondaryContainer,
      border = BorderStroke(1.dp, colorScheme.secondary.copy(alpha = 0.45f)),
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
          ) {
            Icon(
              imageVector = Icons.Rounded.SystemUpdate,
              contentDescription = null,
              tint = colorScheme.onSecondaryContainer,
              modifier = Modifier.size(18.dp),
            )
            val text =
              when (updateState) {
                is AppUpdateUiState.UpdateAvailable -> "New PulseIR v${updateState.versionName} available"
                is AppUpdateUiState.Downloading -> {
                  val pct = (updateState.progressFraction * 100).toInt()
                  if (updateState.totalBytesToDownload > 0L) "Downloading update ($pct%)…" else "Downloading update…"
                }
                AppUpdateUiState.DownloadedReadyToInstall -> "Update ready to install"
                else -> ""
              }
            Text(
              text = text,
              style = MaterialTheme.typography.labelLarge,
              color = colorScheme.onSecondaryContainer,
            )
          }

          when (updateState) {
            is AppUpdateUiState.UpdateAvailable -> {
              TextButton(
                onClick = onStartUpdate,
                modifier = Modifier.testTag("banner_update_now_button"),
              ) {
                Text("Update")
              }
            }
            AppUpdateUiState.DownloadedReadyToInstall -> {
              TextButton(
                onClick = onCompleteUpdate,
                modifier = Modifier.testTag("banner_restart_install_button"),
              ) {
                Text("Install")
              }
            }
            else -> Unit
          }
        }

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
      }
    }
  }
}
