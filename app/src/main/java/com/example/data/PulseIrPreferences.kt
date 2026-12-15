package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ir.IrDeviceCatalog
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.pulseIrDataStore: DataStore<Preferences> by preferencesDataStore(
  name = "pulse_ir_prefs"
)

data class PulseIrSettings(
  val activeDeviceId: String = "tv_samsung_smart",
  val pinnedDeviceIds: Set<String> = IrDeviceCatalog.defaultPinnedIds,
  val hapticsEnabled: Boolean = true,
  val darkThemeEnabled: Boolean = true,
  val repeatBoostEnabled: Boolean = false,
)

class PulseIrPreferences(private val context: Context) {

  private object Keys {
    val ACTIVE_DEVICE_ID = stringPreferencesKey("active_device_id")
    val PINNED_DEVICE_IDS = stringSetPreferencesKey("pinned_device_ids")
    val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
    val DARK_THEME_ENABLED = booleanPreferencesKey("dark_theme_enabled")
    val REPEAT_BOOST_ENABLED = booleanPreferencesKey("repeat_boost_enabled")
  }

  val settingsFlow: Flow<PulseIrSettings> =
    context.pulseIrDataStore.data.map { prefs ->
      PulseIrSettings(
        activeDeviceId = prefs[Keys.ACTIVE_DEVICE_ID] ?: "tv_samsung_smart",
        pinnedDeviceIds = prefs[Keys.PINNED_DEVICE_IDS] ?: IrDeviceCatalog.defaultPinnedIds,
        hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
        darkThemeEnabled = prefs[Keys.DARK_THEME_ENABLED] ?: true,
        repeatBoostEnabled = prefs[Keys.REPEAT_BOOST_ENABLED] ?: false,
      )
    }

  suspend fun setActiveDeviceId(deviceId: String) {
    context.pulseIrDataStore.edit { prefs ->
      prefs[Keys.ACTIVE_DEVICE_ID] = deviceId
    }
  }

  suspend fun togglePinnedDevice(deviceId: String) {
    context.pulseIrDataStore.edit { prefs ->
      val current = prefs[Keys.PINNED_DEVICE_IDS] ?: IrDeviceCatalog.defaultPinnedIds
      val updated =
        if (current.contains(deviceId)) {
          if (current.size > 1) current - deviceId else current
        } else {
          current + deviceId
        }
      prefs[Keys.PINNED_DEVICE_IDS] = updated
    }
  }

  suspend fun setHapticsEnabled(enabled: Boolean) {
    context.pulseIrDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
  }

  suspend fun setDarkThemeEnabled(enabled: Boolean) {
    context.pulseIrDataStore.edit { it[Keys.DARK_THEME_ENABLED] = enabled }
  }

  suspend fun setRepeatBoostEnabled(enabled: Boolean) {
    context.pulseIrDataStore.edit { it[Keys.REPEAT_BOOST_ENABLED] = enabled }
  }
}
