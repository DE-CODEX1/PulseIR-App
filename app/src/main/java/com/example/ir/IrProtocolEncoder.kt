package com.example.ir

import kotlin.math.roundToInt

/**
 * Generates real infrared pulse-width modulation (PWM) timing arrays in microseconds
 * compatible with Android's ConsumerIrManager.transmit(carrierFrequency, pattern).
 */
object IrProtocolEncoder {

  data class EncodedIrFrame(
    val carrierHz: Int,
    val pattern: IntArray,
    val hexSummary: String,
    val protocolLabel: String,
  )

  fun encodePresetCommand(
    preset: RemoteDevicePreset,
    spec: IrCommandSpec,
    rc5ToggleBit: Boolean = false,
    repeatBoost: Boolean = false,
  ): EncodedIrFrame {
    val basePattern =
      when (preset.protocol) {
        IrProtocol.NEC -> encodeNec(spec.address, spec.command)
        IrProtocol.SAMSUNG32 -> encodeSamsung32(spec.address, spec.command)
        IrProtocol.SONY12 -> encodeSony12(spec.address, spec.command)
        IrProtocol.RC5 -> encodeRc5(spec.address, spec.command, rc5ToggleBit)
        IrProtocol.AC_STATE -> encodeNec(spec.address, spec.command)
        IrProtocol.RAW_PRONTO -> encodeNec(spec.address, spec.command)
      }

    val finalPattern =
      if (repeatBoost && preset.protocol != IrProtocol.SONY12) {
        appendRepeatBurst(basePattern, gapUs = 38000)
      } else {
        basePattern
      }

    val hex =
      when (preset.protocol) {
        IrProtocol.SONY12 ->
          String.format("ADDR 0x%02X · CMD 0x%02X", spec.address and 0x1F, spec.command and 0x7F)
        IrProtocol.RC5 ->
          String.format(
            "SYS 0x%02X · CMD 0x%02X · T=%d",
            spec.address and 0x1F,
            spec.command and 0x3F,
            if (rc5ToggleBit) 1 else 0,
          )
        else ->
          String.format("0x%04X · 0x%02X", spec.address and 0xFFFF, spec.command and 0xFF)
      }

    return EncodedIrFrame(
      carrierHz = preset.carrierHz,
      pattern = finalPattern,
      hexSummary = hex,
      protocolLabel = preset.protocol.displayName,
    )
  }

  /**
   * Standard NEC 32-bit IR frame (38 kHz):
   * 9000µs mark, 4500µs space, 32 bits LSB-first (8-bit addr + ~addr or 16-bit extended addr,
   * 8-bit cmd + ~cmd), trailing 562µs mark.
   */
  fun encodeNec(address: Int, command: Int): IntArray {
    val pulses = ArrayList<Int>(68)
    pulses.add(9000)
    pulses.add(4500)

    val addrLow = address and 0xFF
    val addrHigh =
      if (address > 0xFF) (address shr 8) and 0xFF else (addrLow.inv() and 0xFF)
    val cmd = command and 0xFF
    val cmdInv = cmd.inv() and 0xFF

    val frame32: Long =
      addrLow.toLong() or
        (addrHigh.toLong() shl 8) or
        (cmd.toLong() shl 16) or
        (cmdInv.toLong() shl 24)

    for (bit in 0 until 32) {
      pulses.add(562)
      val isOne = ((frame32 shr bit) and 1L) == 1L
      pulses.add(if (isOne) 1687 else 562)
    }
    pulses.add(562)
    pulses.add(39750)
    return pulses.toIntArray()
  }

  /**
   * Samsung 32-bit IR frame (38 kHz):
   * 4500µs mark, 4500µs space, 8-bit addr repeated twice, 8-bit cmd + ~cmd,
   * trailing 560µs mark and 39750µs inter-frame space (exact 68-pulse standard Samsung pattern).
   */
  fun encodeSamsung32(address: Int, command: Int): IntArray {
    val pulses = ArrayList<Int>(68)
    pulses.add(4500)
    pulses.add(4500)

    val addrByte = address and 0xFF
    val addrSecond = if (address > 0xFF) (address shr 8) and 0xFF else addrByte
    val cmd = command and 0xFF
    val cmdInv = cmd.inv() and 0xFF

    val frame32: Long =
      addrByte.toLong() or
        (addrSecond.toLong() shl 8) or
        (cmd.toLong() shl 16) or
        (cmdInv.toLong() shl 24)

    for (bit in 0 until 32) {
      pulses.add(560)
      val isOne = ((frame32 shr bit) and 1L) == 1L
      pulses.add(if (isOne) 1690 else 560)
    }
    pulses.add(560)
    pulses.add(39750)
    return pulses.toIntArray()
  }

  /**
   * Sony SIRC 12-bit IR frame (40 kHz):
   * 2400µs start mark + 600µs space, 7-bit command LSB-first, 5-bit address LSB-first.
   * Per Sony specification, repeated 3 times with 45ms frame spacing.
   */
  fun encodeSony12(address: Int, command: Int): IntArray {
    val singleFrame = ArrayList<Int>(26)
    singleFrame.add(2400)
    val cmd = command and 0x7F
    val addr = address and 0x1F

    for (bit in 0 until 7) {
      singleFrame.add(600)
      singleFrame.add(if (((cmd shr bit) and 1) == 1) 1200 else 600)
    }
    for (bit in 0 until 5) {
      singleFrame.add(600)
      singleFrame.add(if (((addr shr bit) and 1) == 1) 1200 else 600)
    }

    val frameDuration = singleFrame.sum()
    val gap = (45000 - frameDuration).coerceAtLeast(18000)

    val repeated = ArrayList<Int>(singleFrame.size * 3 + 2)
    repeat(3) { idx ->
      repeated.addAll(singleFrame)
      if (idx < 2) {
        repeated.add(gap)
      }
    }
    return repeated.toIntArray()
  }

  /**
   * Philips RC5 14-bit Manchester bi-phase frame (36 kHz, 889µs half-bit).
   * Start1=1, Start2=1, Toggle, 5-bit address MSB-first, 6-bit command MSB-first.
   */
  fun encodeRc5(address: Int, command: Int, toggleBit: Boolean): IntArray {
    val bits = BooleanArray(14)
    bits[0] = true
    bits[1] = true
    bits[2] = toggleBit
    val addr = address and 0x1F
    val cmd = command and 0x3F
    for (i in 0 until 5) {
      bits[3 + i] = ((addr shr (4 - i)) and 1) == 1
    }
    for (i in 0 until 6) {
      bits[8 + i] = ((cmd shr (5 - i)) and 1) == 1
    }

    // Represent half-bits: RC5 logic 1 = space then mark, logic 0 = mark then space
    val halfBits = ArrayList<Boolean>(28)
    for (bit in bits) {
      if (bit) {
        halfBits.add(false)
        halfBits.add(true)
      } else {
        halfBits.add(true)
        halfBits.add(false)
      }
    }

    // Drop leading space so pattern begins with a mark burst
    val startIndex = halfBits.indexOfFirst { it }.coerceAtLeast(0)
    val runs = ArrayList<Int>(28)
    var currentState = halfBits[startIndex]
    var currentDuration = 889
    for (i in (startIndex + 1) until halfBits.size) {
      if (halfBits[i] == currentState) {
        currentDuration += 889
      } else {
        runs.add(currentDuration)
        currentState = halfBits[i]
        currentDuration = 889
      }
    }
    runs.add(currentDuration)
    return runs.toIntArray()
  }

  /**
   * Encodes a full stateful 48-bit Air Conditioner IR frame (38 kHz) containing brand seed,
   * power bit, temperature (16..30°C), mode, fan speed, swing, turbo, sleep, and checksum.
   */
  fun encodeAcState(preset: RemoteDevicePreset, state: AcState): EncodedIrFrame {
    val clampedTemp = state.temperatureC.coerceIn(16, 30)
    val byte0 = preset.brandSeed and 0xFF
    val byte1 =
      (if (state.isPoweredOn) 0x80 else 0x00) or
        ((state.mode.protocolCode and 0x07) shl 4) or
        ((clampedTemp - 16) and 0x0F)
    val byte2 =
      ((state.fanSpeed.protocolCode and 0x03) shl 6) or
        (if (state.swingOn) 0x20 else 0x00) or
        (if (state.turboOn) 0x10 else 0x00) or
        (if (state.sleepOn) 0x08 else 0x00) or
        0x04
    val byte3 = (byte0 xor byte1 xor byte2) and 0xFF
    val byte4 = ((byte0 + byte1 + byte2 + byte3) and 0xFF)
    val byte5 = byte4.inv() and 0xFF

    val bytes = intArrayOf(byte0, byte1, byte2, byte3, byte4, byte5)
    val pulses = ArrayList<Int>(100)
    pulses.add(9000)
    pulses.add(4500)
    for (b in bytes) {
      for (bit in 0 until 8) {
        pulses.add(560)
        val isOne = ((b shr bit) and 1) == 1
        pulses.add(if (isOne) 1690 else 560)
      }
    }
    pulses.add(560)

    val hex =
      bytes.joinToString(" ") { String.format("%02X", it) }

    return EncodedIrFrame(
      carrierHz = preset.carrierHz,
      pattern = pulses.toIntArray(),
      hexSummary = hex,
      protocolLabel = "${preset.brand} AC · 48-bit",
    )
  }

  /**
   * Parses standard Pronto CCF Hex (format `0000 <freqCode> <seq1Len> <seq2Len> <bursts...>`)
   * into exact carrier frequency (Hz) and microsecond pattern array.
   */
  fun parseProntoHex(input: String): Result<Pair<Int, IntArray>> {
    val tokens = input.trim().split(Regex("[\\s,]+")).filter { it.isNotBlank() }
    if (tokens.size < 6) {
      return Result.failure(IllegalArgumentException("Pronto Hex requires at least 6 hex words."))
    }
    val words =
      try {
        tokens.map { it.toInt(16) }
      } catch (_: NumberFormatException) {
        return Result.failure(IllegalArgumentException("Invalid hexadecimal token in Pronto code."))
      }

    if (words[0] != 0x0000) {
      return Result.failure(
        IllegalArgumentException("Only raw learned Pronto format (starting with 0000) is supported.")
      )
    }
    val freqCode = words[1]
    if (freqCode <= 0) {
      return Result.failure(IllegalArgumentException("Invalid Pronto carrier frequency word."))
    }

    val cycleUs = freqCode * 0.241246
    val carrierHz = (1_000_000.0 / cycleUs).roundToInt().coerceIn(20_000, 60_000)
    val seq1Pairs = words[2]
    val seq2Pairs = words[3]
    val expectedBurstWords = (seq1Pairs + seq2Pairs) * 2
    val burstWords = words.drop(4)

    if (burstWords.isEmpty()) {
      return Result.failure(IllegalArgumentException("No mark/space burst pairs found in Pronto code."))
    }
    val usableWords =
      if (expectedBurstWords in 2..burstWords.size) {
        burstWords.take(expectedBurstWords)
      } else {
        burstWords
      }

    val pattern =
      usableWords
        .map { cycles -> (cycles * cycleUs).roundToInt().coerceAtLeast(50) }
        .toIntArray()

    return Result.success(carrierHz to pattern)
  }

  /**
   * Parses raw comma- or space-separated microsecond pulse durations (e.g. `9000, 4500, 560, 560`).
   */
  fun parseRawMicroseconds(input: String): Result<IntArray> {
    val tokens = input.trim().split(Regex("[\\s,;]+")).filter { it.isNotBlank() }
    if (tokens.size < 2) {
      return Result.failure(
        IllegalArgumentException("Enter at least 2 microsecond durations (mark, space).")
      )
    }
    val values =
      try {
        tokens.map { it.toInt() }
      } catch (_: NumberFormatException) {
        return Result.failure(IllegalArgumentException("Raw pattern must contain integer µs values."))
      }
    if (values.any { it <= 0 || it > 500_000 }) {
      return Result.failure(
        IllegalArgumentException("Each duration must be between 1 and 500,000 µs.")
      )
    }
    return Result.success(values.toIntArray())
  }

  private fun appendRepeatBurst(pattern: IntArray, gapUs: Int): IntArray {
    return if (pattern.size % 2 == 0) {
      val out = IntArray(pattern.size * 2)
      pattern.copyInto(out, 0)
      pattern.copyInto(out, pattern.size)
      out
    } else {
      val out = IntArray(pattern.size * 2 + 1)
      pattern.copyInto(out, 0)
      out[pattern.size] = gapUs
      pattern.copyInto(out, pattern.size + 1)
      out
    }
  }

  const val SAMPLE_NEC_PRONTO =
    "0000 006D 0022 0000 0155 00AB 0015 0015 0015 0015 0015 0040 0015 0015 " +
      "0015 0015 0015 0015 0015 0015 0015 0015 0015 0040 0015 0040 0015 0015 " +
      "0015 0040 0015 0040 0015 0040 0015 0040 0015 0040 0015 0015 0015 0015 " +
      "0015 0015 0015 0040 0015 0015 0015 0015 0015 0015 0015 0015 0015 0040 " +
      "0015 0040 0015 0040 0015 0015 0015 0040 0015 0040 0015 0040 0015 0040 0015 05ED"

  const val SAMPLE_RAW_MICROSECONDS =
    "9000, 4500, 562, 562, 562, 562, 562, 1687, 562, 562, 562, 562, 562, 562, 562, 562, 562, 562, 562"
}
