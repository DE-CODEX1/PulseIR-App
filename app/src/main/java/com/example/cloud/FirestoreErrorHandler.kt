package com.example.cloud

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import org.json.JSONArray
import org.json.JSONObject

enum class OperationType {
  CREATE,
  UPDATE,
  DELETE,
  LIST,
  GET,
  WRITE,
}

object FirestoreErrorHandler {
  private const val TAG = "FirestoreError"

  fun logFirestoreError(
    error: Throwable,
    operationType: OperationType,
    path: String?,
  ) {
    val currentUser = Firebase.auth.currentUser
    val providerArray = JSONArray()
    currentUser?.providerData?.forEach { info ->
      providerArray.put(
        JSONObject().apply {
          put("providerId", info.providerId)
          put("displayName", info.displayName ?: JSONObject.NULL)
          put("email", info.email ?: JSONObject.NULL)
        }
      )
    }

    val payload =
      JSONObject().apply {
        put("error", error.message ?: error.javaClass.simpleName)
        put("operationType", operationType.name.lowercase())
        put("path", path ?: JSONObject.NULL)
        put(
          "authInfo",
          JSONObject().apply {
            put("userId", currentUser?.uid ?: JSONObject.NULL)
            put("email", currentUser?.email ?: JSONObject.NULL)
            put("emailVerified", currentUser?.isEmailVerified ?: false)
            put("providerInfo", providerArray)
          },
        )
      }

    Log.e(TAG, payload.toString(), error)
  }
}
