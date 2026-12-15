package com.example.cloud

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

object GoogleAuthHelper {
  private const val TAG = "GoogleAuthHelper"

  tailrec fun Context?.findActivity(): Activity? =
    when (this) {
      is Activity -> this
      is ContextWrapper -> baseContext.findActivity()
      else -> null
    }

  suspend fun attemptAutoSignIn(context: Context): Result<FirebaseUser?> {
    if (Firebase.auth.currentUser != null) {
      return Result.success(Firebase.auth.currentUser)
    }
    val activity = context.findActivity() ?: return Result.success(null)
    val webClientId = context.getString(R.string.default_web_client_id)
    if (webClientId.isBlank()) return Result.success(null)

    return try {
      val credentialManager = CredentialManager.create(activity)
      val googleIdOption =
        GetGoogleIdOption.Builder()
          .setFilterByAuthorizedAccounts(true)
          .setAutoSelectEnabled(true)
          .setServerClientId(webClientId)
          .build()

      val request =
        GetCredentialRequest.Builder()
          .addCredentialOption(googleIdOption)
          .build()

      val response = credentialManager.getCredential(activity, request)
      val credential = response.credential
      if (credential is CustomCredential &&
        credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
      ) {
        val token = GoogleIdTokenCredential.createFrom(credential.data).idToken
        val authResult =
          Firebase.auth
            .signInWithCredential(GoogleAuthProvider.getCredential(token, null))
            .await()
        Result.success(authResult.user)
      } else {
        Result.success(null)
      }
    } catch (e: CancellationException) {
      throw e
    } catch (_: NoCredentialException) {
      Result.success(null)
    } catch (_: GetCredentialCancellationException) {
      Result.success(null)
    } catch (e: Exception) {
      Log.w(TAG, "Silent auto sign-in unavailable: ${e.message}")
      Result.success(null)
    }
  }

  suspend fun signInWithGoogle(context: Context): Result<FirebaseUser> {
    val activity =
      context.findActivity()
        ?: return Result.failure(IllegalStateException("Unable to resolve Activity context for Sign-In."))
    val webClientId = context.getString(R.string.default_web_client_id)
    if (webClientId.isBlank()) {
      return Result.failure(IllegalStateException("Google Sign-In client ID is missing."))
    }

    return try {
      val credentialManager = CredentialManager.create(activity)
      val signInOption = GetSignInWithGoogleOption.Builder(webClientId).build()
      val request =
        GetCredentialRequest.Builder()
          .addCredentialOption(signInOption)
          .build()

      val response = credentialManager.getCredential(activity, request)
      val credential = response.credential
      if (credential is CustomCredential &&
        credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
      ) {
        val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
        val authResult =
          Firebase.auth
            .signInWithCredential(GoogleAuthProvider.getCredential(idToken, null))
            .await()
        val user =
          authResult.user
            ?: return Result.failure(IllegalStateException("Google Sign-In succeeded without a Firebase user."))
        Result.success(user)
      } else {
        Result.failure(IllegalStateException("Unexpected credential type returned."))
      }
    } catch (e: CancellationException) {
      throw e
    } catch (_: GetCredentialCancellationException) {
      Result.failure(SignInCancelledException())
    } catch (e: GetCredentialException) {
      Log.e(TAG, "Credential Manager sign-in failed", e)
      Result.failure(e)
    } catch (e: Exception) {
      Log.e(TAG, "Firebase Google sign-in failed", e)
      Result.failure(e)
    }
  }

  suspend fun signOut(context: Context) {
    withContext(NonCancellable) {
      runCatching {
        CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
      }
      Firebase.auth.signOut()
    }
  }
}

class SignInCancelledException : Exception("Sign-in canceled.")
