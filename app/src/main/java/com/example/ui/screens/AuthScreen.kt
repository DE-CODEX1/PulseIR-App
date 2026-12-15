package com.example.ui.screens

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.cloud.GoogleAuthHelper
import com.example.cloud.SignInCancelledException
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.auth.userProfileChangeRequest
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.SetOptions
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

@Composable
fun AuthScreen(
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val colorScheme = MaterialTheme.colorScheme

  var isSignUpMode by remember { mutableStateOf(false) }
  var fullName by remember { mutableStateOf("") }
  var email by remember { mutableStateOf("") }
  var password by remember { mutableStateOf("") }
  var passwordVisible by remember { mutableStateOf(false) }

  var isBusy by remember { mutableStateOf(false) }
  var isAutoChecking by remember { mutableStateOf(true) }
  var errorMessage by remember { mutableStateOf<String?>(null) }
  var infoMessage by remember { mutableStateOf<String?>(null) }

  LaunchedEffect(Unit) {
    try {
      GoogleAuthHelper.attemptAutoSignIn(context)
      Firebase.auth.currentUser?.let { user ->
        saveUserToFirestore(user = user, loginMethod = "google", isNewUser = false)
      }
    } catch (_: Exception) {
    }
    isAutoChecking = false
  }

  Surface(
    modifier = modifier.fillMaxSize(),
    color = colorScheme.background,
  ) {
    Box(
      modifier = Modifier
        .fillMaxSize()
        .windowInsetsPadding(WindowInsets.safeDrawing)
        .padding(horizontal = 20.dp, vertical = 14.dp),
      contentAlignment = Alignment.Center,
    ) {
      Column(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 460.dp)
          .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        // Industrial Hardware Hero Card
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .height(170.dp)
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
                Brush.verticalGradient(
                  colors = listOf(
                    Color(0x550C0F14),
                    Color(0xEB0C0F14),
                  )
                )
              )
          )
          Column(
            modifier = Modifier
              .align(Alignment.BottomStart)
              .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Surface(
              shape = RoundedCornerShape(999.dp),
              color = colorScheme.secondary.copy(alpha = 0.22f),
              border = BorderStroke(1.dp, colorScheme.secondary.copy(alpha = 0.55f)),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Icon(
                  imageVector = Icons.Rounded.SettingsRemote,
                  contentDescription = null,
                  tint = colorScheme.secondary,
                  modifier = Modifier.size(13.dp),
                )
                Text(
                  text = "UNIVERSAL HARDWARE CONTROLLER",
                  style = MaterialTheme.typography.labelSmall,
                  color = Color.White,
                )
              }
            }
            Text(
              text = stringResource(R.string.app_name),
              style = MaterialTheme.typography.headlineMedium,
              fontWeight = FontWeight.Bold,
              color = Color.White,
            )
            Text(
              text = "IR Blaster · Wi-Fi HTTP · Bluetooth BLE · Cloud Sync",
              style = MaterialTheme.typography.bodySmall,
              color = Color(0xFFD5DCE8),
            )
          }
        }

        // Login / Create Account Card
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(22.dp),
          color = colorScheme.surface,
          border = BorderStroke(1.dp, colorScheme.outlineVariant),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            // Mode Switcher Tabs (Sign In vs Create Account)
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(colorScheme.surfaceVariant.copy(alpha = 0.55f))
                .padding(4.dp),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              ModeTabButton(
                text = "Sign In",
                selected = !isSignUpMode,
                onClick = {
                  isSignUpMode = false
                  errorMessage = null
                  infoMessage = null
                },
                modifier = Modifier.weight(1f),
              )
              ModeTabButton(
                text = "Create Account",
                selected = isSignUpMode,
                onClick = {
                  isSignUpMode = true
                  errorMessage = null
                  infoMessage = null
                },
                modifier = Modifier.weight(1f),
              )
            }

            // Primary 1-Tap Google Button (Zero Typing for both Sign In & Create Account)
            Button(
              onClick = {
                if (isBusy) return@Button
                errorMessage = null
                infoMessage = null
                isBusy = true
                scope.launch {
                  val result = GoogleAuthHelper.signInWithGoogle(context)
                  result.onSuccess { user ->
                    saveUserToFirestore(
                      user = user,
                      loginMethod = "google",
                      isNewUser = isSignUpMode,
                    )
                  }
                  result.onFailure { err ->
                    if (err !is SignInCancelledException) {
                      errorMessage = err.localizedMessage ?: "Google authentication failed. Please try again."
                    }
                  }
                  isBusy = false
                }
              },
              enabled = !isBusy && !isAutoChecking,
              modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("google_sign_in_button"),
              shape = RoundedCornerShape(14.dp),
              colors = ButtonDefaults.buttonColors(
                containerColor = colorScheme.primary,
                contentColor = colorScheme.onPrimary,
              ),
            ) {
              if (isBusy || isAutoChecking) {
                CircularProgressIndicator(
                  modifier = Modifier.size(20.dp),
                  strokeWidth = 2.dp,
                  color = colorScheme.onPrimary,
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(if (isAutoChecking) "Checking Google account…" else "Connecting Google…")
              } else {
                Icon(
                  imageVector = Icons.Rounded.AccountCircle,
                  contentDescription = null,
                  modifier = Modifier.size(22.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                  text = if (isSignUpMode) "Create Account with Google" else "Sign in with Google",
                  style = MaterialTheme.typography.titleSmall,
                  fontWeight = FontWeight.Bold,
                )
              }
            }

            // Divider
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 2.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              Box(
                modifier = Modifier
                  .weight(1f)
                  .height(1.dp)
                  .background(colorScheme.outlineVariant)
              )
              Text(
                text = "OR USE EMAIL",
                style = MaterialTheme.typography.labelSmall,
                color = colorScheme.onSurfaceVariant,
              )
              Box(
                modifier = Modifier
                  .weight(1f)
                  .height(1.dp)
                  .background(colorScheme.outlineVariant)
              )
            }

            if (isSignUpMode) {
              OutlinedTextField(
                value = fullName,
                onValueChange = { fullName = it },
                label = { Text("Full Name") },
                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                singleLine = true,
                enabled = !isBusy && !isAutoChecking,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
              )
            }

            OutlinedTextField(
              value = email,
              onValueChange = { email = it },
              label = { Text("Email Address") },
              leadingIcon = { Icon(Icons.Rounded.Email, contentDescription = null) },
              keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
              singleLine = true,
              enabled = !isBusy && !isAutoChecking,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth(),
            )

            OutlinedTextField(
              value = password,
              onValueChange = { password = it },
              label = { Text(if (isSignUpMode) "Password (min 6 chars)" else "Password") },
              leadingIcon = { Icon(Icons.Rounded.Lock, contentDescription = null) },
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
              singleLine = true,
              enabled = !isBusy && !isAutoChecking,
              shape = RoundedCornerShape(14.dp),
              modifier = Modifier.fillMaxWidth(),
            )

            if (!isSignUpMode) {
              Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                TextButton(
                  onClick = {
                    val cleanEmail = email.trim()
                    if (cleanEmail.isEmpty()) {
                      errorMessage = "Enter your email above first to reset password."
                      return@TextButton
                    }
                    errorMessage = null
                    infoMessage = null
                    isBusy = true
                    scope.launch {
                      try {
                        Firebase.auth.sendPasswordResetEmail(cleanEmail).await()
                        infoMessage = "Password reset link sent to $cleanEmail"
                      } catch (e: Exception) {
                        errorMessage = e.localizedMessage ?: "Failed to send reset email."
                      }
                      isBusy = false
                    }
                  },
                  enabled = !isBusy && !isAutoChecking,
                ) {
                  Text("Forgot Password?", style = MaterialTheme.typography.labelMedium)
                }
              }
            }

            if (errorMessage != null) {
              Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = colorScheme.errorContainer,
              ) {
                Text(
                  text = errorMessage.orEmpty(),
                  style = MaterialTheme.typography.bodySmall,
                  color = colorScheme.onErrorContainer,
                  modifier = Modifier.padding(12.dp),
                  textAlign = TextAlign.Center,
                )
              }
            }

            if (infoMessage != null) {
              Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = colorScheme.secondaryContainer,
              ) {
                Text(
                  text = infoMessage.orEmpty(),
                  style = MaterialTheme.typography.bodySmall,
                  color = colorScheme.onSecondaryContainer,
                  modifier = Modifier.padding(12.dp),
                  textAlign = TextAlign.Center,
                )
              }
            }

            // Secondary Email Submit Button
            OutlinedButton(
              onClick = {
                if (isBusy) return@OutlinedButton
                val cleanName = fullName.trim()
                val cleanEmail = email.trim()

                if (isSignUpMode && cleanName.isEmpty()) {
                  errorMessage = "Please enter your full name."
                  return@OutlinedButton
                }
                if (cleanEmail.isEmpty() || password.length < 6) {
                  errorMessage = "Enter a valid email and at least 6-character password."
                  return@OutlinedButton
                }

                errorMessage = null
                infoMessage = null
                isBusy = true

                scope.launch {
                  try {
                    if (isSignUpMode) {
                      val authResult = Firebase.auth
                        .createUserWithEmailAndPassword(cleanEmail, password)
                        .await()
                      val user = authResult.user
                      if (user != null) {
                        val profileUpdates = userProfileChangeRequest {
                          displayName = cleanName
                        }
                        try {
                          user.updateProfile(profileUpdates).await()
                        } catch (_: Exception) {
                        }
                        saveUserToFirestore(
                          user = user,
                          overrideName = cleanName,
                          loginMethod = "email",
                          isNewUser = true,
                        )
                      }
                    } else {
                      val authResult = Firebase.auth
                        .signInWithEmailAndPassword(cleanEmail, password)
                        .await()
                      authResult.user?.let { user ->
                        saveUserToFirestore(
                          user = user,
                          loginMethod = "email",
                          isNewUser = false,
                        )
                      }
                    }
                  } catch (e: Exception) {
                    errorMessage = e.localizedMessage ?: "Authentication failed. Please try again."
                  }
                  isBusy = false
                }
              },
              enabled = !isBusy && !isAutoChecking,
              modifier = Modifier
                .fillMaxWidth()
                .height(48.dp),
              shape = RoundedCornerShape(14.dp),
              border = BorderStroke(1.dp, colorScheme.outline),
            ) {
              Text(
                text = if (isSignUpMode) "Create Account with Email" else "Sign In with Email",
                style = MaterialTheme.typography.titleSmall,
              )
            }
          }
        }

        Text(
          text = stringResource(R.string.auth_privacy_note),
          style = MaterialTheme.typography.bodySmall,
          color = colorScheme.onSurfaceVariant,
          textAlign = TextAlign.Center,
        )
      }
    }
  }
}

@Composable
private fun ModeTabButton(
  text: String,
  selected: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colorScheme = MaterialTheme.colorScheme
  Surface(
    modifier = modifier
      .clip(RoundedCornerShape(10.dp))
      .clickable(onClick = onClick),
    shape = RoundedCornerShape(10.dp),
    color = if (selected) colorScheme.surface else Color.Transparent,
    shadowElevation = if (selected) 2.dp else 0.dp,
  ) {
    Box(
      modifier = Modifier.padding(vertical = 10.dp),
      contentAlignment = Alignment.Center,
    ) {
      Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
        color = if (selected) colorScheme.primary else colorScheme.onSurfaceVariant,
      )
    }
  }
}

private suspend fun saveUserToFirestore(
  user: FirebaseUser,
  overrideName: String? = null,
  loginMethod: String,
  isNewUser: Boolean,
) {
  withContext(NonCancellable) {
    try {
      val resolvedName = overrideName?.takeIf { it.isNotBlank() }
        ?: user.displayName?.takeIf { it.isNotBlank() }
        ?: user.email?.substringBefore("@")
        ?: "PulseIR User"

      val deviceName = "${Build.MANUFACTURER} ${Build.MODEL}".trim()
      val isFirstTimeAccount = isNewUser ||
        (user.metadata?.let { it.creationTimestamp == it.lastSignInTimestamp } == true)

      val userData = hashMapOf<String, Any>(
        "uid" to user.uid,
        "name" to resolvedName,
        "email" to (user.email ?: ""),
        "loginMethod" to loginMethod,
        "deviceModel" to deviceName,
        "lastLoginAt" to FieldValue.serverTimestamp(),
      )

      if (isFirstTimeAccount) {
        userData["createdAt"] = FieldValue.serverTimestamp()
      }

      Firebase.firestore
        .collection("users")
        .document(user.uid)
        .set(userData, SetOptions.merge())
        .await()
    } catch (_: Exception) {
    }
  }
}
