package com.example.ir

enum class DeviceCategory(val displayName: String) {
  TV("TV"),
  AC("AC"),
  SET_TOP_BOX("Set-Top Box"),
  AUDIO("Audio"),
  FAN("Fan"),
  PROJECTOR("Projector"),
}

enum class IrProtocol(val displayName: String, val defaultCarrierHz: Int) {
  NEC("NEC 32-bit", 38000),
  SAMSUNG32("Samsung 32-bit", 38000),
  SONY12("Sony SIRC 12-bit", 40000),
  RC5("Philips RC5", 36000),
  AC_STATE("AC State Frame", 38000),
  RAW_PRONTO("Raw / Pronto", 38000),
}

enum class RemoteKey(val shortLabel: String) {
  POWER("PWR"),
  INPUT("SRC"),
  MUTE("MUTE"),
  VOL_UP("VOL+"),
  VOL_DOWN("VOL-"),
  CH_UP("CH+"),
  CH_DOWN("CH-"),
  UP("UP"),
  DOWN("DOWN"),
  LEFT("LEFT"),
  RIGHT("RIGHT"),
  OK("OK"),
  HOME("HOME"),
  BACK("BACK"),
  MENU("MENU"),
  INFO("INFO"),
  PLAY_PAUSE("PLAY"),
  REWIND("REW"),
  FAST_FORWARD("FWD"),
  STOP("STOP"),
  DIGIT_0("0"),
  DIGIT_1("1"),
  DIGIT_2("2"),
  DIGIT_3("3"),
  DIGIT_4("4"),
  DIGIT_5("5"),
  DIGIT_6("6"),
  DIGIT_7("7"),
  DIGIT_8("8"),
  DIGIT_9("9"),
  // AC specific
  AC_TEMP_UP("TEMP+"),
  AC_TEMP_DOWN("TEMP-"),
  AC_MODE("MODE"),
  AC_FAN("FAN"),
  AC_SWING("SWING"),
  AC_TURBO("TURBO"),
  AC_SLEEP("SLEEP"),
  // Fan / Audio specific
  FAN_SPEED("SPEED"),
  FAN_OSCILLATE("OSC"),
  FAN_TIMER("TIMER"),
  BASS_UP("BASS+"),
  EQ("EQ"),
  BLUETOOTH("BT"),
}

enum class AcMode(val displayName: String, val protocolCode: Int) {
  COOL("COOL", 0x01),
  DRY("DRY", 0x02),
  FAN("FAN", 0x03),
  HEAT("HEAT", 0x04),
  AUTO("AUTO", 0x00),
}

enum class AcFanSpeed(val displayName: String, val protocolCode: Int, val bars: Int) {
  AUTO("AUTO", 0x00, 0),
  LOW("LOW", 0x01, 1),
  MEDIUM("MED", 0x02, 2),
  HIGH("HIGH", 0x03, 3),
}

data class AcState(
  val isPoweredOn: Boolean = true,
  val temperatureC: Int = 24,
  val mode: AcMode = AcMode.COOL,
  val fanSpeed: AcFanSpeed = AcFanSpeed.AUTO,
  val swingOn: Boolean = true,
  val turboOn: Boolean = false,
  val sleepOn: Boolean = false,
)

data class IrCommandSpec(
  val key: RemoteKey,
  val label: String,
  val address: Int,
  val command: Int,
)

data class RemoteDevicePreset(
  val id: String,
  val brand: String,
  val modelSeries: String,
  val category: DeviceCategory,
  val protocol: IrProtocol,
  val carrierHz: Int = protocol.defaultCarrierHz,
  val codeSetLabel: String,
  val brandSeed: Int = 0x10,
  val commands: Map<RemoteKey, IrCommandSpec> = emptyMap(),
) {
  val fullTitle: String
    get() = "$brand $modelSeries"
}

data class IrCarrierRange(val minHz: Int, val maxHz: Int) {
  fun formattedKhz(): String {
    val minK = minHz / 1000.0
    val maxK = maxHz / 1000.0
    return if (minHz == maxHz) {
      String.format("%.1f kHz", minK)
    } else {
      String.format("%.0f–%.0f kHz", minK, maxK)
    }
  }
}

data class IrHardwareInfo(
  val hasIrEmitter: Boolean,
  val carrierRanges: List<IrCarrierRange>,
  val serviceAvailable: Boolean,
)

data class IrTransmissionEvent(
  val id: Long,
  val timestampMs: Long,
  val deviceName: String,
  val commandLabel: String,
  val protocolLabel: String,
  val hexSummary: String,
  val carrierHz: Int,
  val pattern: IntArray,
  val transmittedOnHardware: Boolean,
  val errorMessage: String? = null,
) {
  override fun equals(other: Any?): Boolean {
    if (this === other) return true
    if (other !is IrTransmissionEvent) return false
    return id == other.id
  }

  override fun hashCode(): Int = id.hashCode()
}
