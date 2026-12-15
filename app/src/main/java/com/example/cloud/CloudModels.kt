package com.example.cloud

import androidx.annotation.Keep
import com.example.ir.DeviceCategory
import com.example.ui.TransportMode
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class CloudSavedRemote(
  @DocumentId
  val id: String = "",
  val name: String = "",
  val transportType: String = "IR",
  val subtitle: String = "",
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
  @ServerTimestamp
  val createdAt: Timestamp? = null,
  @ServerTimestamp
  val updatedAt: Timestamp? = null,
) {
  fun resolvedTransportMode(): TransportMode {
    return when (transportType.uppercase()) {
      "WIFI" -> TransportMode.WIFI
      "BLUETOOTH" -> TransportMode.BLUETOOTH
      else -> TransportMode.IR
    }
  }
}

@Keep
@IgnoreExtraProperties
data class IrRemoteModel(
  @DocumentId
  val id: String = "",
  val brand: String = "",
  val deviceName: String = "",
  val category: String = "TV",
  val protocol: String = "IR",
  val frequency: Int = 38000,
  val buttons: Map<String, List<Long>> = emptyMap(),
  val authorUid: String = "",
  @ServerTimestamp
  val createdAt: Timestamp? = null,
  @ServerTimestamp
  val updatedAt: Timestamp? = null,
) {
  fun displayTitle(): String {
    val cleanDevice = deviceName.trim()
    val cleanBrand = brand.trim()
    return when {
      cleanDevice.isNotEmpty() && cleanBrand.isNotEmpty() &&
        !cleanDevice.contains(cleanBrand, ignoreCase = true) -> "$cleanBrand $cleanDevice"
      cleanDevice.isNotEmpty() -> cleanDevice
      cleanBrand.isNotEmpty() -> "$cleanBrand $category"
      else -> "Cloud IR Remote"
    }
  }

  fun resolvedFrequencyHz(): Int {
    return if (frequency in 20_000..60_000) frequency else 38_000
  }

  fun patternFor(buttonKey: String): IntArray? {
    val raw =
      buttons[buttonKey]
        ?: buttons.entries.firstOrNull { it.key.equals(buttonKey, ignoreCase = true) }?.value
        ?: return null
    val cleaned = raw.mapNotNull { value -> value.toInt().takeIf { it > 0 } }.toIntArray()
    return cleaned.takeIf { it.size >= 2 }
  }

  fun resolvedCategory(): DeviceCategory {
    return DeviceCategory.entries.firstOrNull { it.name.equals(category, ignoreCase = true) }
      ?: DeviceCategory.TV
  }
}
