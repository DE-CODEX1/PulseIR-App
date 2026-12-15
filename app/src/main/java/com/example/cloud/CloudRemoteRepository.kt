package com.example.cloud

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

data class SaveRemoteRequest(
  val name: String,
  val transportType: String,
  val subtitle: String,
  val presetId: String? = null,
  val wifiHost: String? = null,
  val wifiPort: Int? = null,
  val wifiProtocol: String? = null,
  val wifiEndpoint: String? = null,
  val wifiMethod: String? = null,
  val bleMac: String? = null,
  val bleServiceUuid: String? = null,
  val bleCharUuid: String? = null,
  val blePayload: String? = null,
)

class CloudRemoteRepository(
  private val db: FirebaseFirestore,
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
  )

  private fun requireUserId(): String {
    return Firebase.auth.currentUser?.uid
      ?: throw IllegalStateException("Please sign in with Google to sync remotes.")
  }

  private fun savedRemotesCollection(userId: String) =
    db.collection("users").document(userId).collection("saved_remotes")

  fun observeSavedRemotes(userId: String): Flow<List<CloudSavedRemote>> {
    return savedRemotesCollection(userId)
      .orderBy("updatedAt", Query.Direction.DESCENDING)
      .snapshots()
      .map { snapshot ->
        snapshot.documents.mapNotNull { doc ->
          doc.toObject(
            CloudSavedRemote::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
      }
  }

  suspend fun saveRemote(request: SaveRemoteRequest): Result<String> {
    val cleanName = request.name.trim().take(80)
    if (cleanName.isEmpty()) {
      return Result.failure(IllegalArgumentException("Remote name cannot be empty."))
    }
    val transport = request.transportType.uppercase()
    if (transport !in ALLOWED_TRANSPORTS) {
      return Result.failure(IllegalArgumentException("Unsupported transport type: $transport"))
    }
    val validPort = request.wifiPort?.takeIf { it in 1..65535 }
    val validMethod = request.wifiMethod?.uppercase()?.takeIf { it == "GET" || it == "POST" }

    var writePath: String? = null
    return try {
      val uid = requireUserId()
      val docRef = savedRemotesCollection(uid).document()
      writePath = "users/$uid/saved_remotes/${docRef.id}"

      val payload: Map<String, Any> =
        mapOf<String, Any?>(
          "name" to cleanName,
          "transportType" to transport,
          "subtitle" to request.subtitle.trim().take(120),
          "presetId" to request.presetId?.trim()?.take(64)?.ifEmpty { null },
          "wifiHost" to request.wifiHost?.trim()?.take(100)?.ifEmpty { null },
          "wifiPort" to validPort,
          "wifiProtocol" to request.wifiProtocol?.trim()?.take(40)?.ifEmpty { null },
          "wifiEndpoint" to request.wifiEndpoint?.trim()?.take(200)?.ifEmpty { null },
          "wifiMethod" to validMethod,
          "bleMac" to request.bleMac?.trim()?.take(32)?.ifEmpty { null },
          "bleServiceUuid" to request.bleServiceUuid?.trim()?.take(64)?.ifEmpty { null },
          "bleCharUuid" to request.bleCharUuid?.trim()?.take(64)?.ifEmpty { null },
          "blePayload" to request.blePayload?.trim()?.take(120)?.ifEmpty { null },
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }.mapValues { (_, v) -> v!! }

      docRef.set(payload).await()
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      FirestoreErrorHandler.logFirestoreError(e, OperationType.CREATE, writePath)
      Result.failure(e)
    }
  }

  suspend fun renameRemote(remoteId: String, newName: String): Result<Unit> {
    val cleanName = newName.trim().take(80)
    if (cleanName.isEmpty()) {
      return Result.failure(IllegalArgumentException("Remote name cannot be empty."))
    }
    if (!VALID_ID_REGEX.matches(remoteId)) {
      return Result.failure(IllegalArgumentException("Invalid remote document ID."))
    }

    var path: String? = null
    return try {
      val uid = requireUserId()
      path = "users/$uid/saved_remotes/$remoteId"
      savedRemotesCollection(uid)
        .document(remoteId)
        .update(
          mapOf(
            "name" to cleanName,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      FirestoreErrorHandler.logFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteRemote(remoteId: String): Result<Unit> {
    if (!VALID_ID_REGEX.matches(remoteId)) {
      return Result.failure(IllegalArgumentException("Invalid remote document ID."))
    }
    var path: String? = null
    return try {
      val uid = requireUserId()
      path = "users/$uid/saved_remotes/$remoteId"
      savedRemotesCollection(uid).document(remoteId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      FirestoreErrorHandler.logFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  /**
   * Fetches all shared IR remotes from the cloud "ir_remotes" collection.
   */
  fun getAllRemotes(
    onSuccess: (List<IrRemoteModel>) -> Unit,
    onFailure: (String) -> Unit,
  ) {
    if (Firebase.auth.currentUser == null) {
      onFailure("Please sign in with Google to load cloud IR remotes.")
      return
    }
    db.collection(IR_REMOTES_COLLECTION)
      .get()
      .addOnSuccessListener { result ->
        val remoteList =
          result.documents.mapNotNull { doc ->
            doc.toObject(
              IrRemoteModel::class.java,
              DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
          }
        onSuccess(remoteList)
      }
      .addOnFailureListener { e ->
        FirestoreErrorHandler.logFirestoreError(e, OperationType.LIST, IR_REMOTES_COLLECTION)
        onFailure("Error: ${e.message ?: "Unable to fetch cloud IR remotes."}")
      }
  }

  suspend fun publishIrRemote(
    brand: String,
    deviceName: String,
    category: String,
    protocol: String,
    frequency: Int,
    buttons: Map<String, List<Long>>,
  ): Result<String> {
    val cleanBrand = brand.trim().take(60)
    val cleanDeviceName = deviceName.trim().take(80)
    val cleanCategory = category.uppercase().takeIf { it in ALLOWED_CATEGORIES } ?: "TV"
    val cleanProtocol = protocol.trim().take(40).ifEmpty { "IR" }
    val validFreq = frequency.coerceIn(20_000, 60_000)

    if (cleanBrand.isEmpty()) {
      return Result.failure(IllegalArgumentException("Brand name is required."))
    }

    val sanitizedButtons =
      buttons.entries
        .take(32)
        .mapNotNull { (key, pulses) ->
          val cleanKey = key.trim().uppercase()
          val cleanPulses = pulses.filter { it > 0L }.take(512)
          if (cleanKey.isNotEmpty() && cleanPulses.size >= 2) cleanKey to cleanPulses else null
        }
        .toMap()

    var path: String? = null
    return try {
      val uid = requireUserId()
      val docRef = db.collection(IR_REMOTES_COLLECTION).document()
      path = "$IR_REMOTES_COLLECTION/${docRef.id}"

      val payload: Map<String, Any> =
        mapOf<String, Any?>(
          "brand" to cleanBrand,
          "deviceName" to cleanDeviceName.ifEmpty { null },
          "category" to cleanCategory,
          "protocol" to cleanProtocol,
          "frequency" to validFreq,
          "buttons" to sanitizedButtons,
          "authorUid" to uid,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ).filterValues { it != null }.mapValues { (_, v) -> v!! }

      docRef.set(payload).await()
      Result.success(docRef.id)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      FirestoreErrorHandler.logFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteIrRemote(remoteId: String): Result<Unit> {
    if (!VALID_ID_REGEX.matches(remoteId)) {
      return Result.failure(IllegalArgumentException("Invalid IR remote document ID."))
    }
    val path = "$IR_REMOTES_COLLECTION/$remoteId"
    return try {
      requireUserId()
      db.collection(IR_REMOTES_COLLECTION).document(remoteId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      FirestoreErrorHandler.logFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  companion object {
    const val IR_REMOTES_COLLECTION = "ir_remotes"
    private val ALLOWED_TRANSPORTS = setOf("IR", "WIFI", "BLUETOOTH")
    private val ALLOWED_CATEGORIES = setOf("TV", "AC", "SET_TOP_BOX", "AUDIO", "FAN", "PROJECTOR")
    private val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_-]{1,128}$")
  }
}
