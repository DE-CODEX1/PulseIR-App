package com.example.ir

import android.content.Context
import android.hardware.ConsumerIrManager

/**
 * Hardware interface wrapping Android's ConsumerIrManager system service.
 * Accurately reports whether the physical device contains an IR emitter and transmits real
 * carrier-modulated microsecond patterns without faking hardware responses.
 */
class IrBlasterController(context: Context) {

  private val irManager: ConsumerIrManager? =
    context.applicationContext.getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager

  sealed interface TransmitResult {
    data object TransmittedOnHardware : TransmitResult
    data object NoIrHardware : TransmitResult
    data class Failed(val reason: String) : TransmitResult
  }

  fun inspectHardware(): IrHardwareInfo {
    val manager = irManager ?: return IrHardwareInfo(
      hasIrEmitter = false,
      carrierRanges = emptyList(),
      serviceAvailable = false,
    )

    val hasEmitter =
      try {
        manager.hasIrEmitter()
      } catch (_: Throwable) {
        false
      }

    val ranges =
      if (hasEmitter) {
        try {
          manager.carrierFrequencies?.map { range ->
            IrCarrierRange(minHz = range.minFrequency, maxHz = range.maxFrequency)
          } ?: emptyList()
        } catch (_: Throwable) {
          emptyList()
        }
      } else {
        emptyList()
      }

    return IrHardwareInfo(
      hasIrEmitter = hasEmitter,
      carrierRanges = ranges,
      serviceAvailable = true,
    )
  }

  fun transmit(carrierFrequencyHz: Int, pattern: IntArray): TransmitResult {
    if (pattern.isEmpty()) {
      return TransmitResult.Failed("IR pattern is empty.")
    }
    val manager = irManager ?: return TransmitResult.NoIrHardware
    val hasEmitter =
      try {
        manager.hasIrEmitter()
      } catch (_: Throwable) {
        false
      }

    if (!hasEmitter) {
      return TransmitResult.NoIrHardware
    }

    return try {
      manager.transmit(carrierFrequencyHz, pattern)
      TransmitResult.TransmittedOnHardware
    } catch (se: SecurityException) {
      TransmitResult.Failed("Missing TRANSMIT_IR permission: ${se.message}")
    } catch (e: IllegalArgumentException) {
      TransmitResult.Failed("Invalid IR signal pattern: ${e.message}")
    } catch (e: Throwable) {
      TransmitResult.Failed(e.message ?: "IR transmission failed.")
    }
  }
}
