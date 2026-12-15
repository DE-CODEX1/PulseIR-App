package com.example.ui.screens

import android.content.Context
import android.hardware.ConsumerIrManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Input
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PowerSettingsNew
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SettingsRemote
import androidx.compose.material.icons.rounded.VolumeDown
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import org.json.JSONArray
import org.json.JSONObject

enum class UniversalCategory(val label: String) {
  ALL("All"),
  TV("TV"),
  AC("AC"),
  STB("DTH / STB"),
  FAN("Fan / Cooler"),
  AUDIO_LED("Audio / LED"),
}

enum class IrWireProtocol {
  NEC,
  SAMSUNG,
  SONY,
  PANASONIC,
  RC5,
}

enum class UniversalButton {
  POWER,
  MUTE,
  VOL_UP,
  VOL_DOWN,
  CH_UP,
  CH_DOWN,
  UP,
  DOWN,
  LEFT,
  RIGHT,
  OK,
  BACK,
  HOME,
  INPUT,
}

data class IrCodeSet(
  val codeIndex: Int,
  val protocol: IrWireProtocol,
  val address: Int,
  val commands: Map<UniversalButton, Int>,
)

data class UniversalBrandEntry(
  val id: String,
  val brand: String,
  val category: UniversalCategory,
  val subtitle: String,
  val codeSets: List<IrCodeSet>,
)

data class SavedMatchedDevice(
  val id: String,
  val brandId: String,
  val brand: String,
  val category: UniversalCategory,
  val codeSetIndex: Int,
)

private object UniversalCodeFactory {
  fun necTv(addr: Int, pwr: Int = 0x08, vUp: Int = 0x02, vDn: Int = 0x03, cUp: Int = 0x00, cDn: Int = 0x01, mute: Int = 0x09): Map<UniversalButton, Int> =
    mapOf(
      UniversalButton.POWER to pwr,
      UniversalButton.VOL_UP to vUp,
      UniversalButton.VOL_DOWN to vDn,
      UniversalButton.CH_UP to cUp,
      UniversalButton.CH_DOWN to cDn,
      UniversalButton.MUTE to mute,
      UniversalButton.UP to 0x40,
      UniversalButton.DOWN to 0x41,
      UniversalButton.LEFT to 0x07,
      UniversalButton.RIGHT to 0x06,
      UniversalButton.OK to 0x44,
      UniversalButton.BACK to 0x28,
      UniversalButton.HOME to 0x7C,
      UniversalButton.INPUT to 0x0B,
    )

  fun acMap(pwr: Int = 0x01, tempUp: Int = 0x02, tempDn: Int = 0x03, mode: Int = 0x04, fan: Int = 0x05): Map<UniversalButton, Int> =
    mapOf(
      UniversalButton.POWER to pwr,
      UniversalButton.CH_UP to tempUp,
      UniversalButton.CH_DOWN to tempDn,
      UniversalButton.VOL_UP to fan,
      UniversalButton.VOL_DOWN to mode,
      UniversalButton.INPUT to mode,
      UniversalButton.MUTE to 0x06,
      UniversalButton.UP to tempUp,
      UniversalButton.DOWN to tempDn,
      UniversalButton.LEFT to 0x07,
      UniversalButton.RIGHT to 0x08,
      UniversalButton.OK to 0x09,
      UniversalButton.BACK to 0x0A,
      UniversalButton.HOME to 0x0B,
    )

  fun fanMap(pwr: Int = 0x01, spdUp: Int = 0x02, spdDn: Int = 0x03, timer: Int = 0x04, boost: Int = 0x05): Map<UniversalButton, Int> =
    mapOf(
      UniversalButton.POWER to pwr,
      UniversalButton.CH_UP to spdUp,
      UniversalButton.CH_DOWN to spdDn,
      UniversalButton.VOL_UP to spdUp,
      UniversalButton.VOL_DOWN to spdDn,
      UniversalButton.INPUT to timer,
      UniversalButton.MUTE to boost,
      UniversalButton.UP to spdUp,
      UniversalButton.DOWN to spdDn,
      UniversalButton.LEFT to 0x06,
      UniversalButton.RIGHT to 0x07,
      UniversalButton.OK to pwr,
      UniversalButton.BACK to 0x08,
      UniversalButton.HOME to boost,
    )

  private fun brand(
    id: String,
    name: String,
    cat: UniversalCategory,
    sub: String,
    sets: List<IrCodeSet>,
  ) = UniversalBrandEntry(id, name, cat, sub, sets)

  val MASTER_CATALOG: List<UniversalBrandEntry> = listOf(
    // --- TV BRANDS (26) ---
    brand("tv_samsung", "Samsung TV", UniversalCategory.TV, "Smart / LED / QLED / Crystal", listOf(
      IrCodeSet(1, IrWireProtocol.SAMSUNG, 0x0707, necTv(0x0707, pwr = 0x02, vUp = 0x07, vDn = 0x0B, cUp = 0x12, cDn = 0x10, mute = 0x0F)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x04FB, necTv(0x04FB)),
      IrCodeSet(3, IrWireProtocol.SAMSUNG, 0x0707, necTv(0x0707, pwr = 0xE6, vUp = 0x07, vDn = 0x0B, cUp = 0x12, cDn = 0x10, mute = 0x0F)),
    )),
    brand("tv_lg", "LG TV", UniversalCategory.TV, "WebOS / OLED / NanoCell / LED", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x04FB, necTv(0x04FB, pwr = 0x08, vUp = 0x02, vDn = 0x03, cUp = 0x00, cDn = 0x01, mute = 0x09)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x20DF, necTv(0x20DF, pwr = 0x10, vUp = 0x40, vDn = 0xC0, cUp = 0x00, cDn = 0x80, mute = 0x90)),
      IrCodeSet(3, IrWireProtocol.NEC, 0x08F7, necTv(0x08F7)),
    )),
    brand("tv_sony", "Sony Bravia TV", UniversalCategory.TV, "Google TV / Android TV / LED", listOf(
      IrCodeSet(1, IrWireProtocol.SONY, 0x01, necTv(0x01, pwr = 0x15, vUp = 0x12, vDn = 0x13, cUp = 0x10, cDn = 0x11, mute = 0x14)),
      IrCodeSet(2, IrWireProtocol.SONY, 0x01, necTv(0x01, pwr = 0x2E, vUp = 0x12, vDn = 0x13, cUp = 0x10, cDn = 0x11, mute = 0x14)),
      IrCodeSet(3, IrWireProtocol.NEC, 0x00FF, necTv(0x00FF)),
    )),
    brand("tv_mi", "Mi / Xiaomi TV", UniversalCategory.TV, "PatchWall / Android / Google TV", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x00FF, necTv(0x00FF, pwr = 0x0A, vUp = 0x1B, vDn = 0x1F, cUp = 0x18, cDn = 0x19, mute = 0x0C)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x04FB, necTv(0x04FB)),
      IrCodeSet(3, IrWireProtocol.NEC, 0x807F, necTv(0x807F)),
    )),
    brand("tv_redmi", "Redmi Smart TV", UniversalCategory.TV, "Fire OS / Android TV Series", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x00FF, necTv(0x00FF, pwr = 0x0A, vUp = 0x1B, vDn = 0x1F, cUp = 0x18, cDn = 0x19, mute = 0x0C)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x40BF, necTv(0x40BF)),
    )),
    brand("tv_oneplus", "OnePlus TV", UniversalCategory.TV, "Y Series / U Series / Q Series", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x00FF, necTv(0x00FF, pwr = 0x0D, vUp = 0x1A, vDn = 0x1E, cUp = 0x1B, cDn = 0x1F, mute = 0x0E)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x40BF, necTv(0x40BF)),
      IrCodeSet(3, IrWireProtocol.NEC, 0x08F7, necTv(0x08F7)),
    )),
    brand("tv_realme", "Realme Smart TV", UniversalCategory.TV, "Full HD / 4K / SLED", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x00FF, necTv(0x00FF, pwr = 0x0D, vUp = 0x1A, vDn = 0x1E, cUp = 0x1B, cDn = 0x1F, mute = 0x0E)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x20DF, necTv(0x20DF)),
    )),
    brand("tv_vu", "Vu TV", UniversalCategory.TV, "GloLED / Cinema / Android TV", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x00BF, necTv(0x00BF, pwr = 0x0D, vUp = 0x44, vDn = 0x43, cUp = 0x48, cDn = 0x49, mute = 0x0E)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x40BF, necTv(0x40BF)),
      IrCodeSet(3, IrWireProtocol.NEC, 0x04FB, necTv(0x04FB)),
    )),
    brand("tv_tcl", "TCL / iFFALCON TV", UniversalCategory.TV, "QLED / MiniLED / Google TV", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x06F9, necTv(0x06F9, pwr = 0x0D, vUp = 0x1A, vDn = 0x1E, cUp = 0x1B, cDn = 0x1F, mute = 0x0E)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x40BF, necTv(0x40BF)),
      IrCodeSet(3, IrWireProtocol.NEC, 0x00FF, necTv(0x00FF)),
    )),
    brand("tv_hisense", "Hisense TV", UniversalCategory.TV, "VIDAA / Google TV / ULED", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x00BF, necTv(0x00BF, pwr = 0x0D, vUp = 0x44, vDn = 0x43, cUp = 0x48, cDn = 0x49, mute = 0x0E)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x04FB, necTv(0x04FB)),
    )),
    brand("tv_panasonic", "Panasonic TV", UniversalCategory.TV, "Viera / 4K Android / LED", listOf(
      IrCodeSet(1, IrWireProtocol.PANASONIC, 0x0080, necTv(0x0080, pwr = 0x3D, vUp = 0x20, vDn = 0x21, cUp = 0x34, cDn = 0x35, mute = 0x32)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x00FF, necTv(0x00FF)),
    )),
    brand("tv_philips", "Philips TV", UniversalCategory.TV, "Ambilight / SAPHI / LED", listOf(
      IrCodeSet(1, IrWireProtocol.RC5, 0x00, necTv(0x00, pwr = 0x0C, vUp = 0x10, vDn = 0x11, cUp = 0x20, cDn = 0x21, mute = 0x0D)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x04FB, necTv(0x04FB)),
    )),
    brand("tv_toshiba", "Toshiba TV", UniversalCategory.TV, "REGZA / VIDAA / LED", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x40BF, necTv(0x40BF, pwr = 0x12, vUp = 0x1A, vDn = 0x1E, cUp = 0x1B, cDn = 0x1F, mute = 0x10)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x00BF, necTv(0x00BF)),
    )),
    brand("tv_sharp", "Sharp TV", UniversalCategory.TV, "Aquos / Android LED", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x5AA5, necTv(0x5AA5)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x04FB, necTv(0x04FB)),
    )),
    brand("tv_haier", "Haier TV", UniversalCategory.TV, "Smart LED / Google TV", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x18E7, necTv(0x18E7, pwr = 0x0A, vUp = 0x1A, vDn = 0x1E, cUp = 0x1B, cDn = 0x1F, mute = 0x0C)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x00FF, necTv(0x00FF)),
    )),
    brand("tv_motorola", "Motorola TV", UniversalCategory.TV, "Envision / Revou / Android", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x00FF, necTv(0x00FF, pwr = 0x0D, vUp = 0x1A, vDn = 0x1E, cUp = 0x1B, cDn = 0x1F, mute = 0x0E)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x40BF, necTv(0x40BF)),
    )),
    brand("tv_nokia", "Nokia Smart TV", UniversalCategory.TV, "PureBook / Android TV", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x00FF, necTv(0x00FF, pwr = 0x0D, vUp = 0x1A, vDn = 0x1E, cUp = 0x1B, cDn = 0x1F, mute = 0x0E)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x04FB, necTv(0x04FB)),
    )),
    brand("tv_acer", "Acer Smart TV", UniversalCategory.TV, "Advanced I / H / G Series", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x00FF, necTv(0x00FF, pwr = 0x0D, vUp = 0x1A, vDn = 0x1E, cUp = 0x1B, cDn = 0x1F, mute = 0x0E)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x40BF, necTv(0x40BF)),
    )),
    brand("tv_thomson", "Thomson / Kodak TV", UniversalCategory.TV, "OATHPRO / QLED / JioTele OS", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x00FF, necTv(0x00FF, pwr = 0x0D, vUp = 0x1A, vDn = 0x1E, cUp = 0x1B, cDn = 0x1F, mute = 0x0E)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x807F, necTv(0x807F)),
    )),
    brand("tv_blaupunkt", "Blaupunkt TV", UniversalCategory.TV, "CyberSound / Google TV", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x00FF, necTv(0x00FF, pwr = 0x0D, vUp = 0x1A, vDn = 0x1E, cUp = 0x1B, cDn = 0x1F, mute = 0x0E)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x40BF, necTv(0x40BF)),
    )),
    brand("tv_onida", "Onida TV", UniversalCategory.TV, "Fire TV / LEO / Classic LED", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x04FB, necTv(0x04FB)),
      IrCodeSet(2, IrWireProtocol.RC5, 0x00, necTv(0x00, pwr = 0x0C, vUp = 0x10, vDn = 0x11, cUp = 0x20, cDn = 0x21, mute = 0x0D)),
    )),
    brand("tv_videocon", "Videocon TV", UniversalCategory.TV, "LED / LCD / CRT Series", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x04FB, necTv(0x04FB)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x00FF, necTv(0x00FF)),
    )),
    brand("tv_micromax", "Micromax TV", UniversalCategory.TV, "Canvas / HD & FHD LED", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x00FF, necTv(0x00FF)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x40BF, necTv(0x40BF)),
    )),
    brand("tv_bpl", "BPL TV", UniversalCategory.TV, "Vivid / Android / LED", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x00FF, necTv(0x00FF)),
      IrCodeSet(2, IrWireProtocol.RC5, 0x00, necTv(0x00, pwr = 0x0C, vUp = 0x10, vDn = 0x11, cUp = 0x20, cDn = 0x21, mute = 0x0D)),
    )),
    brand("tv_sansui", "Sansui TV", UniversalCategory.TV, "JSW / Prime / Android TV", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x40BF, necTv(0x40BF)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x00FF, necTv(0x00FF)),
    )),
    brand("tv_croma", "Croma / MarQ TV", UniversalCategory.TV, "Fire TV / Google / LED", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x00FF, necTv(0x00FF)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x04FB, necTv(0x04FB)),
    )),

    // --- AC BRANDS (14) ---
    brand("ac_voltas", "Voltas AC", UniversalCategory.AC, "Split / Window / Adjustable Inverter", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x12ED, acMap(pwr = 0x01, tempUp = 0x02, tempDn = 0x03)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x807F, acMap(pwr = 0x10, tempUp = 0x11, tempDn = 0x12)),
      IrCodeSet(3, IrWireProtocol.NEC, 0x20DF, acMap()),
    )),
    brand("ac_daikin", "Daikin AC", UniversalCategory.AC, "FTKF / Inverter / Split AC", listOf(
      IrCodeSet(1, IrWireProtocol.PANASONIC, 0x11DA, acMap(pwr = 0x27, tempUp = 0x28, tempDn = 0x29)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x16E9, acMap()),
    )),
    brand("ac_lg", "LG Dual Inverter AC", UniversalCategory.AC, "AI Convertible / Window / Split", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x8877, acMap(pwr = 0x00, tempUp = 0x01, tempDn = 0x02)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x04FB, acMap()),
    )),
    brand("ac_bluestar", "Blue Star AC", UniversalCategory.AC, "Inverter Split / Heavy Duty", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x14EB, acMap(pwr = 0x01, tempUp = 0x02, tempDn = 0x03)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x807F, acMap()),
    )),
    brand("ac_lloyd", "Lloyd AC", UniversalCategory.AC, "Stellar / Heavy Duty / Inverter", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x18E7, acMap(pwr = 0x01, tempUp = 0x02, tempDn = 0x03)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x40BF, acMap()),
    )),
    brand("ac_carrier", "Carrier AC", UniversalCategory.AC, "Flexicool / Ester / Split", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x4DB2, acMap(pwr = 0xDE, tempUp = 0xD8, tempDn = 0xD9)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x12ED, acMap()),
    )),
    brand("ac_hitachi", "Hitachi AC", UniversalCategory.AC, "Kaze / Yoshi / Shizen Inverter", listOf(
      IrCodeSet(1, IrWireProtocol.PANASONIC, 0x0110, acMap()),
      IrCodeSet(2, IrWireProtocol.NEC, 0x1AE5, acMap()),
    )),
    brand("ac_samsung", "Samsung WindFree AC", UniversalCategory.AC, "Convertible 5-in-1 / Split", listOf(
      IrCodeSet(1, IrWireProtocol.SAMSUNG, 0x0101, acMap()),
      IrCodeSet(2, IrWireProtocol.NEC, 0x0707, acMap()),
    )),
    brand("ac_whirlpool", "Whirlpool AC", UniversalCategory.AC, "3D Cool / Magicool Inverter", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x1CE3, acMap()),
      IrCodeSet(2, IrWireProtocol.NEC, 0x807F, acMap()),
    )),
    brand("ac_godrej", "Godrej AC", UniversalCategory.AC, "5-in-1 Convertible / Split", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x1EE1, acMap()),
      IrCodeSet(2, IrWireProtocol.NEC, 0x12ED, acMap()),
    )),
    brand("ac_panasonic", "Panasonic Miraie AC", UniversalCategory.AC, "Twin Cool / Inverter Split", listOf(
      IrCodeSet(1, IrWireProtocol.PANASONIC, 0x0220, acMap()),
      IrCodeSet(2, IrWireProtocol.NEC, 0x0080, acMap()),
    )),
    brand("ac_haier", "Haier Kinouchi AC", UniversalCategory.AC, "Supersonic / Frost Self-Clean", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x22DD, acMap()),
      IrCodeSet(2, IrWireProtocol.NEC, 0x18E7, acMap()),
    )),
    brand("ac_ogeneral", "O General AC", UniversalCategory.AC, "Hyper Tropical / Split / Window", listOf(
      IrCodeSet(1, IrWireProtocol.PANASONIC, 0x1463, acMap()),
      IrCodeSet(2, IrWireProtocol.NEC, 0x24DB, acMap()),
    )),
    brand("ac_tcl", "TCL / MarQ AC", UniversalCategory.AC, "Ultra Inverter / Split AC", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x26D9, acMap()),
      IrCodeSet(2, IrWireProtocol.NEC, 0x06F9, acMap()),
    )),

    // --- DTH / SET-TOP BOX BRANDS (8) ---
    brand("stb_tataplay", "Tata Play (Tata Sky)", UniversalCategory.STB, "HD / Binge+ / Universal DTH", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x00FF, necTv(0x00FF, pwr = 0x0C, vUp = 0x10, vDn = 0x11, cUp = 0x20, cDn = 0x21, mute = 0x0D)),
      IrCodeSet(2, IrWireProtocol.RC5, 0x05, necTv(0x05, pwr = 0x0C, vUp = 0x10, vDn = 0x11, cUp = 0x20, cDn = 0x21, mute = 0x0D)),
      IrCodeSet(3, IrWireProtocol.NEC, 0x28D7, necTv(0x28D7)),
    )),
    brand("stb_airtel", "Airtel Digital TV", UniversalCategory.STB, "Xstream Box / HD Set-Top Box", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x2AD5, necTv(0x2AD5, pwr = 0x01, vUp = 0x02, vDn = 0x03, cUp = 0x04, cDn = 0x05, mute = 0x06)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x00FF, necTv(0x00FF)),
    )),
    brand("stb_dishtv", "Dish TV", UniversalCategory.STB, "DishNXT HD / DishSMRT Hub", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x2CD3, necTv(0x2CD3)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x00FF, necTv(0x00FF)),
    )),
    brand("stb_d2h", "Videocon d2h", UniversalCategory.STB, "d2h Stream / HD Box", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x2ED1, necTv(0x2ED1)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x04FB, necTv(0x04FB)),
    )),
    brand("stb_sundirect", "Sun Direct DTH", UniversalCategory.STB, "HD / SD Set-Top Box", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x30CF, necTv(0x30CF)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x00FF, necTv(0x00FF)),
    )),
    brand("stb_jio", "Jio Set-Top Box", UniversalCategory.STB, "JioFiber / AirFiber STB (IR)", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x32CD, necTv(0x32CD)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x807F, necTv(0x807F)),
    )),
    brand("stb_freedish", "DD Free Dish / MPEG-4", UniversalCategory.STB, "Solid / Catvision / Free-to-Air", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x00FF, necTv(0x00FF, pwr = 0x0A, vUp = 0x1A, vDn = 0x1E, cUp = 0x1B, cDn = 0x1F, mute = 0x0C)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x807F, necTv(0x807F)),
    )),
    brand("stb_cable", "Hathway / DEN / GTPL", UniversalCategory.STB, "Digital Cable Set-Top Box", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x34CB, necTv(0x34CB)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x00FF, necTv(0x00FF)),
    )),

    // --- FAN & COOLER BRANDS (6) ---
    brand("fan_atomberg", "Atomberg BLDC Fan", UniversalCategory.FAN, "Renesa / Efficio / Studio+", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x01FE, fanMap(pwr = 0x01, spdUp = 0x02, spdDn = 0x03, timer = 0x04, boost = 0x05)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x807F, fanMap()),
    )),
    brand("fan_orient", "Orient Electric Fan", UniversalCategory.FAN, "Aeroquiet / Ecotech BLDC", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x03FC, fanMap()),
      IrCodeSet(2, IrWireProtocol.NEC, 0x01FE, fanMap()),
    )),
    brand("fan_crompton", "Crompton Energion Fan", UniversalCategory.FAN, "SilentPro / BLDC Ceiling Fan", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x05FA, fanMap()),
      IrCodeSet(2, IrWireProtocol.NEC, 0x00FF, fanMap()),
    )),
    brand("fan_usha", "Usha / Havells Fan", UniversalCategory.FAN, "Helea / Stealth / BLDC Fan", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x07F8, fanMap()),
      IrCodeSet(2, IrWireProtocol.NEC, 0x01FE, fanMap()),
    )),
    brand("fan_symphony", "Symphony Air Cooler", UniversalCategory.FAN, "Diet / Sumo / Touch / Winter", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x09F6, fanMap(pwr = 0x01, spdUp = 0x02, spdDn = 0x03, timer = 0x08, boost = 0x09)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x807F, fanMap()),
    )),
    brand("fan_bajaj", "Bajaj / Kenstar Cooler", UniversalCategory.FAN, "Desert & Personal Air Cooler", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x0BF4, fanMap()),
      IrCodeSet(2, IrWireProtocol.NEC, 0x00FF, fanMap()),
    )),

    // --- AUDIO / PROJECTOR / LED BRANDS (8) ---
    brand("aud_sony", "Sony Home Theater", UniversalCategory.AUDIO_LED, "HT-S20R / Soundbar / AV", listOf(
      IrCodeSet(1, IrWireProtocol.SONY, 0x10, necTv(0x10, pwr = 0x15, vUp = 0x12, vDn = 0x13, mute = 0x14)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x00FF, necTv(0x00FF)),
    )),
    brand("aud_jbl", "JBL Soundbar / Cinema", UniversalCategory.AUDIO_LED, "SB241 / Bar 2.1 / Cinema", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x36C9, necTv(0x36C9)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x00FF, necTv(0x00FF)),
    )),
    brand("aud_boat", "boAt Aavante Soundbar", UniversalCategory.AUDIO_LED, "Aavante Bar / Home Audio", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x38C7, necTv(0x38C7)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x807F, necTv(0x807F)),
    )),
    brand("aud_zebronics", "Zebronics Juke Bar", UniversalCategory.AUDIO_LED, "Soundbar / 5.1 Tower Speaker", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x3AC5, necTv(0x3AC5)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x00FF, necTv(0x00FF)),
    )),
    brand("aud_philips", "Philips Soundbar", UniversalCategory.AUDIO_LED, "Tab / MMS / Home Audio", listOf(
      IrCodeSet(1, IrWireProtocol.RC5, 0x10, necTv(0x10, pwr = 0x0C, vUp = 0x10, vDn = 0x11, mute = 0x0D)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x04FB, necTv(0x04FB)),
    )),
    brand("prj_epson", "Epson Projector", UniversalCategory.AUDIO_LED, "EB / Home Cinema Projector", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x8355, necTv(0x8355, pwr = 0x90)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x00FF, necTv(0x00FF)),
    )),
    brand("prj_benq", "BenQ / Wanbo Projector", UniversalCategory.AUDIO_LED, "Smart LED / DLP Projector", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x000C, necTv(0x000C, pwr = 0x02)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x00FF, necTv(0x00FF)),
    )),
    brand("led_rgb", "RGB LED Strip (24/44-Key)", UniversalCategory.AUDIO_LED, "Room Strip Light / Fairy LED", listOf(
      IrCodeSet(1, IrWireProtocol.NEC, 0x00FF, necTv(0x00FF, pwr = 0x07, vUp = 0x05, vDn = 0x04, cUp = 0x09, cDn = 0x08, mute = 0x06)),
      IrCodeSet(2, IrWireProtocol.NEC, 0x00EF, necTv(0x00EF, pwr = 0x03, vUp = 0x00, vDn = 0x01, mute = 0x02)),
    )),
  )
}

private class PulseBuilder {
  private val list = mutableListOf<Int>()
  private var currentLevel = false

  fun add(mark: Boolean, durationUs: Int) {
    if (durationUs <= 0) return
    if (list.isEmpty()) {
      if (!mark) return
      list.add(durationUs)
      currentLevel = true
    } else if (currentLevel == mark) {
      list[list.lastIndex] = list.last() + durationUs
    } else {
      list.add(durationUs)
      currentLevel = mark
    }
  }

  fun build(): IntArray {
    if (list.isNotEmpty() && list.size % 2 == 0) {
      list.removeAt(list.lastIndex)
    }
    return list.toIntArray()
  }
}

private object IrSignalTransmitter {
  fun transmit(context: Context, codeSet: IrCodeSet, button: UniversalButton): Boolean {
    val cmd = codeSet.commands[button] ?: codeSet.commands[UniversalButton.POWER] ?: 0x01
    val (freq, pattern) = encode(codeSet.protocol, codeSet.address, cmd)
    return try {
      val mgr = context.getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager
      if (mgr != null && mgr.hasIrEmitter() && pattern.isNotEmpty()) {
        mgr.transmit(freq, pattern)
        true
      } else {
        false
      }
    } catch (_: Exception) {
      false
    }
  }

  private fun encode(protocol: IrWireProtocol, address: Int, command: Int): Pair<Int, IntArray> {
    val pb = PulseBuilder()
    return when (protocol) {
      IrWireProtocol.NEC -> {
        val lowAddr = address and 0xFF
        val highAddr = if (address > 0xFF) (address shr 8) and 0xFF else (lowAddr.inv() and 0xFF)
        val cmdByte = command and 0xFF
        val invCmd = cmdByte.inv() and 0xFF
        val frame = (lowAddr.toLong()) or
          (highAddr.toLong() shl 8) or
          (cmdByte.toLong() shl 16) or
          (invCmd.toLong() shl 24)

        pb.add(true, 9000)
        pb.add(false, 4500)
        for (i in 0 until 32) {
          val bit = ((frame shr i) and 1L) == 1L
          pb.add(true, 562)
          pb.add(false, if (bit) 1687 else 562)
        }
        pb.add(true, 562)
        38000 to pb.build()
      }

      IrWireProtocol.SAMSUNG -> {
        val addrByte = address and 0xFF
        val cmdByte = command and 0xFF
        val invCmd = cmdByte.inv() and 0xFF
        val frame = (addrByte.toLong()) or
          (addrByte.toLong() shl 8) or
          (cmdByte.toLong() shl 16) or
          (invCmd.toLong() shl 24)

        pb.add(true, 4500)
        pb.add(false, 4500)
        for (i in 0 until 32) {
          val bit = ((frame shr i) and 1L) == 1L
          pb.add(true, 560)
          pb.add(false, if (bit) 1690 else 560)
        }
        pb.add(true, 560)
        38000 to pb.build()
      }

      IrWireProtocol.SONY -> {
        val frame = ((command and 0x7F) or ((address and 0x1F) shl 7))
        repeat(3) { rep ->
          pb.add(true, 2400)
          pb.add(false, 600)
          for (i in 0 until 12) {
            val bit = ((frame shr i) and 1) == 1
            pb.add(true, if (bit) 1200 else 600)
            pb.add(false, 600)
          }
          if (rep < 2) pb.add(false, 25000)
        }
        40000 to pb.build()
      }

      IrWireProtocol.PANASONIC -> {
        val frame = (0x4004L) or
          ((address and 0xFFFF).toLong() shl 16) or
          ((command and 0xFF).toLong() shl 32) or
          (((command xor 0xFF) and 0xFF).toLong() shl 40)
        pb.add(true, 3500)
        pb.add(false, 1750)
        for (i in 0 until 48) {
          val bit = ((frame shr i) and 1L) == 1L
          pb.add(true, 435)
          pb.add(false, if (bit) 1300 else 435)
        }
        pb.add(true, 435)
        37000 to pb.build()
      }

      IrWireProtocol.RC5 -> {
        val frame = (1 shl 13) or (1 shl 12) or ((address and 0x1F) shl 6) or (command and 0x3F)
        for (i in 13 downTo 0) {
          val bit = ((frame shr i) and 1) == 1
          if (bit) {
            pb.add(false, 889)
            pb.add(true, 889)
          } else {
            pb.add(true, 889)
            pb.add(false, 889)
          }
        }
        36000 to pb.build()
      }
    }
  }
}

private object MatchedDeviceStorage {
  private const val PREF_NAME = "pulseir_universal_db"
  private const val KEY_LIST = "matched_devices_json"

  fun load(context: Context): List<SavedMatchedDevice> {
    val raw = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
      .getString(KEY_LIST, null) ?: return emptyList()
    return try {
      val arr = JSONArray(raw)
      buildList {
        for (i in 0 until arr.length()) {
          val obj = arr.getJSONObject(i)
          val cat = runCatching {
            UniversalCategory.valueOf(obj.getString("category"))
          }.getOrDefault(UniversalCategory.TV)
          add(
            SavedMatchedDevice(
              id = obj.getString("id"),
              brandId = obj.getString("brandId"),
              brand = obj.getString("brand"),
              category = cat,
              codeSetIndex = obj.getInt("codeSetIndex"),
            )
          )
        }
      }
    } catch (_: Exception) {
      emptyList()
    }
  }

  fun save(context: Context, list: List<SavedMatchedDevice>) {
    val arr = JSONArray()
    list.forEach { item ->
      arr.put(
        JSONObject().apply {
          put("id", item.id)
          put("brandId", item.brandId)
          put("brand", item.brand)
          put("category", item.category.name)
          put("codeSetIndex", item.codeSetIndex)
        }
      )
    }
    context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
      .edit()
      .putString(KEY_LIST, arr.toString())
      .apply()
  }
}

private fun triggerLightHaptic(context: Context) {
  try {
    val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
      (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
      @Suppress("DEPRECATION")
      context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
      vibrator?.vibrate(VibrationEffect.createOneShot(28L, VibrationEffect.DEFAULT_AMPLITUDE))
    } else {
      @Suppress("DEPRECATION")
      vibrator?.vibrate(28L)
    }
  } catch (_: Exception) {
  }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun UniversalIrMatcherSheet(
  onDismiss: () -> Unit,
) {
  val context = LocalContext.current
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val colorScheme = MaterialTheme.colorScheme

  val hasIrHardware = remember(context) {
    try {
      (context.getSystemService(Context.CONSUMER_IR_SERVICE) as? ConsumerIrManager)?.hasIrEmitter() == true
    } catch (_: Exception) {
      false
    }
  }

  var savedDevices by remember { mutableStateOf(MatchedDeviceStorage.load(context)) }
  var selectedCategory by remember { mutableStateOf(UniversalCategory.ALL) }
  var searchQuery by remember { mutableStateOf("") }

  // Active Matcher or Active Remote State
  var matchingBrand by remember { mutableStateOf<UniversalBrandEntry?>(null) }
  var matchingCodeIndex by remember { mutableIntStateOf(0) }
  var activeRemotePair by remember { mutableStateOf<Pair<UniversalBrandEntry, IrCodeSet>?>(null) }
  var statusBanner by remember { mutableStateOf<String?>(null) }

  val filteredBrands = remember(selectedCategory, searchQuery) {
    val q = searchQuery.trim().lowercase()
    UniversalCodeFactory.MASTER_CATALOG.filter { entry ->
      val catOk = selectedCategory == UniversalCategory.ALL || entry.category == selectedCategory
      val textOk = q.isEmpty() ||
        entry.brand.lowercase().contains(q) ||
        entry.subtitle.lowercase().contains(q)
      catOk && textOk
    }
  }

  fun sendSignal(brand: UniversalBrandEntry, codeSet: IrCodeSet, btn: UniversalButton) {
    triggerLightHaptic(context)
    val sentHardware = IrSignalTransmitter.transmit(context, codeSet, btn)
    statusBanner = if (sentHardware) {
      "Sent ${btn.name} → ${brand.brand} (Code ${codeSet.codeIndex} • ${codeSet.protocol.name})"
    } else {
      "Simulated ${btn.name} → ${brand.brand} (Code ${codeSet.codeIndex}) — Phone has no built-in IR"
    }
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
    containerColor = colorScheme.surface,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .fillMaxHeight(0.93f)
        .padding(horizontal = 16.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      // Top Header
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
            imageVector = Icons.Rounded.AutoFixHigh,
            contentDescription = null,
            tint = colorScheme.primary,
          )
          Column {
            Text(
              text = "Universal Device Hub (${UniversalCodeFactory.MASTER_CATALOG.size} Brands)",
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
            )
            Text(
              text = if (hasIrHardware) "IR Blaster Hardware Active" else "Preview Mode (No IR Sensor)",
              style = MaterialTheme.typography.labelSmall,
              color = if (hasIrHardware) colorScheme.primary else colorScheme.onSurfaceVariant,
            )
          }
        }
        IconButton(onClick = onDismiss) {
          Icon(Icons.Rounded.Close, contentDescription = "Close")
        }
      }

      if (statusBanner != null) {
        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(10.dp),
          color = colorScheme.secondaryContainer,
        ) {
          Text(
            text = statusBanner.orEmpty(),
            style = MaterialTheme.typography.labelMedium,
            fontFamily = FontFamily.Monospace,
            color = colorScheme.onSecondaryContainer,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          )
        }
      }

      // View 1: Full Active Remote Controller
      val currentRemote = activeRemotePair
      if (currentRemote != null) {
        val (brand, codeSet) = currentRemote
        ActiveUniversalRemotePad(
          brand = brand,
          codeSet = codeSet,
          onPressButton = { btn -> sendSignal(brand, codeSet, btn) },
          onBackToCatalog = {
            activeRemotePair = null
            statusBanner = null
          },
        )
        return@Column
      }

      // View 2: "Works? Yes / Try Next" Smart Auto-Matcher
      val targetBrand = matchingBrand
      if (targetBrand != null) {
        val safeIdx = matchingCodeIndex.coerceIn(0, targetBrand.codeSets.lastIndex)
        val currentCodeSet = targetBrand.codeSets[safeIdx]

        Surface(
          modifier = Modifier.fillMaxWidth(),
          shape = RoundedCornerShape(18.dp),
          color = colorScheme.surfaceVariant.copy(alpha = 0.45f),
          border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.4f)),
        ) {
          Column(
            modifier = Modifier.padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(
                text = targetBrand.brand,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
              )
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = colorScheme.primaryContainer,
              ) {
                Text(
                  text = "Code ${safeIdx + 1} of ${targetBrand.codeSets.size}",
                  style = MaterialTheme.typography.labelMedium,
                  fontFamily = FontFamily.Monospace,
                  color = colorScheme.onPrimaryContainer,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
              }
            }

            Text(
              text = "Point phone at your ${targetBrand.category.label} and tap Test Power:",
              style = MaterialTheme.typography.bodyMedium,
              color = colorScheme.onSurfaceVariant,
            )

            Button(
              onClick = { sendSignal(targetBrand, currentCodeSet, UniversalButton.POWER) },
              shape = CircleShape,
              colors = ButtonDefaults.buttonColors(containerColor = colorScheme.error),
              modifier = Modifier.size(88.dp),
            ) {
              Icon(
                imageVector = Icons.Rounded.PowerSettingsNew,
                contentDescription = "Test Power",
                modifier = Modifier.size(38.dp),
              )
            }

            Text(
              text = "Did your device turn ON / OFF?",
              style = MaterialTheme.typography.titleSmall,
              fontWeight = FontWeight.SemiBold,
            )

            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
              OutlinedButton(
                onClick = {
                  val nextIdx = (safeIdx + 1) % targetBrand.codeSets.size
                  matchingCodeIndex = nextIdx
                  sendSignal(targetBrand, targetBrand.codeSets[nextIdx], UniversalButton.POWER)
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Try Next Code")
              }

              Button(
                onClick = {
                  val newSaved = SavedMatchedDevice(
                    id = "${targetBrand.id}_${safeIdx}_${System.currentTimeMillis()}",
                    brandId = targetBrand.id,
                    brand = targetBrand.brand,
                    category = targetBrand.category,
                    codeSetIndex = safeIdx,
                  )
                  val updated = listOf(newSaved) + savedDevices.filterNot {
                    it.brandId == targetBrand.id && it.codeSetIndex == safeIdx
                  }
                  savedDevices = updated
                  MatchedDeviceStorage.save(context, updated)
                  activeRemotePair = targetBrand to currentCodeSet
                  matchingBrand = null
                },
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(12.dp),
              ) {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Yes, Save!")
              }
            }

            OutlinedButton(
              onClick = {
                matchingBrand = null
                statusBanner = null
              },
              shape = RoundedCornerShape(10.dp),
            ) {
              Text("Cancel")
            }
          }
        }
        return@Column
      }

      // View 3: Saved Matched Devices + 62-Brand Master Directory
      if (savedDevices.isNotEmpty()) {
        Text(
          text = "My Matched Devices (${savedDevices.size})",
          style = MaterialTheme.typography.labelLarge,
          color = colorScheme.primary,
          fontWeight = FontWeight.Bold,
        )
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(savedDevices, key = { it.id }) { saved ->
            val brandEntry = UniversalCodeFactory.MASTER_CATALOG.find { it.id == saved.brandId }
            if (brandEntry != null) {
              val cs = brandEntry.codeSets.getOrElse(saved.codeSetIndex) { brandEntry.codeSets.first() }
              Surface(
                shape = RoundedCornerShape(14.dp),
                color = colorScheme.primaryContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, colorScheme.primary.copy(alpha = 0.35f)),
              ) {
                Row(
                  modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                  verticalAlignment = Alignment.CenterVertically,
                  horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                  Column {
                    Text(
                      text = saved.brand,
                      style = MaterialTheme.typography.labelLarge,
                      fontWeight = FontWeight.Bold,
                    )
                    Text(
                      text = "${saved.category.label} • Code ${saved.codeSetIndex + 1}",
                      style = MaterialTheme.typography.labelSmall,
                      color = colorScheme.onSurfaceVariant,
                    )
                  }
                  IconButton(
                    onClick = { sendSignal(brandEntry, cs, UniversalButton.POWER) },
                    modifier = Modifier.size(32.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.PowerSettingsNew,
                      contentDescription = "Power",
                      tint = colorScheme.error,
                      modifier = Modifier.size(18.dp),
                    )
                  }
                  FilledTonalButton(
                    onClick = { activeRemotePair = brandEntry to cs },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                  ) {
                    Text("Open", style = MaterialTheme.typography.labelMedium)
                  }
                  IconButton(
                    onClick = {
                      val updated = savedDevices.filterNot { it.id == saved.id }
                      savedDevices = updated
                      MatchedDeviceStorage.save(context, updated)
                    },
                    modifier = Modifier.size(28.dp),
                  ) {
                    Icon(
                      imageVector = Icons.Rounded.Delete,
                      contentDescription = "Remove",
                      modifier = Modifier.size(16.dp),
                    )
                  }
                }
              }
            }
          }
        }
      }

      // Search & Category Filter
      OutlinedTextField(
        value = searchQuery,
        onValueChange = { searchQuery = it },
        placeholder = { Text("Search Samsung, Voltas, Tata Play, Atomberg…") },
        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
        singleLine = true,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
      )

      FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        UniversalCategory.entries.forEach { cat ->
          FilterChip(
            selected = selectedCategory == cat,
            onClick = { selectedCategory = cat },
            label = { Text(cat.label) },
          )
        }
      }

      HorizontalDivider()

      LazyColumn(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f),
        contentPadding = PaddingValues(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(filteredBrands, key = { it.id }) { entry ->
          Surface(
            onClick = {
              matchingBrand = entry
              matchingCodeIndex = 0
              sendSignal(entry, entry.codeSets.first(), UniversalButton.POWER)
            },
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = colorScheme.surfaceVariant.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, colorScheme.outlineVariant),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = Icons.Rounded.SettingsRemote,
                  contentDescription = null,
                  tint = colorScheme.primary,
                )
                Column {
                  Text(
                    text = entry.brand,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                  )
                  Text(
                    text = "${entry.category.label} • ${entry.subtitle}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colorScheme.onSurfaceVariant,
                  )
                }
              }
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = colorScheme.secondaryContainer,
              ) {
                Text(
                  text = "${entry.codeSets.size} codes",
                  style = MaterialTheme.typography.labelSmall,
                  fontFamily = FontFamily.Monospace,
                  color = colorScheme.onSecondaryContainer,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ActiveUniversalRemotePad(
  brand: UniversalBrandEntry,
  codeSet: IrCodeSet,
  onPressButton: (UniversalButton) -> Unit,
  onBackToCatalog: () -> Unit,
) {
  val colorScheme = MaterialTheme.colorScheme
  val upLabel = when (brand.category) {
    UniversalCategory.AC -> "TEMP +"
    UniversalCategory.FAN -> "SPEED +"
    else -> "CH +"
  }
  val downLabel = when (brand.category) {
    UniversalCategory.AC -> "TEMP -"
    UniversalCategory.FAN -> "SPEED -"
    else -> "CH -"
  }

  Column(
    modifier = Modifier
      .fillMaxWidth()
      .padding(vertical = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      OutlinedButton(onClick = onBackToCatalog, shape = RoundedCornerShape(10.dp)) {
        Icon(Icons.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(modifier = Modifier.width(4.dp))
        Text("All Brands")
      }
      Column(horizontalAlignment = Alignment.End) {
        Text(
          text = brand.brand,
          style = MaterialTheme.typography.titleMedium,
          fontWeight = FontWeight.Bold,
        )
        Text(
          text = "${brand.category.label} • Code ${codeSet.codeIndex}",
          style = MaterialTheme.typography.labelSmall,
          color = colorScheme.primary,
        )
      }
    }

    // Power, Mute, Input Row
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceEvenly,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Button(
        onClick = { onPressButton(UniversalButton.POWER) },
        shape = CircleShape,
        colors = ButtonDefaults.buttonColors(containerColor = colorScheme.error),
        modifier = Modifier.size(64.dp),
      ) {
        Icon(Icons.Rounded.PowerSettingsNew, contentDescription = "Power", modifier = Modifier.size(28.dp))
      }
      FilledTonalButton(
        onClick = { onPressButton(UniversalButton.MUTE) },
        shape = CircleShape,
        modifier = Modifier.size(56.dp),
      ) {
        Icon(Icons.Rounded.VolumeOff, contentDescription = "Mute")
      }
      FilledTonalButton(
        onClick = { onPressButton(UniversalButton.INPUT) },
        shape = CircleShape,
        modifier = Modifier.size(56.dp),
      ) {
        Icon(Icons.Rounded.Input, contentDescription = "Input / Mode")
      }
    }

    // Volume & Channel / Temp / Speed Rockers
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
      Surface(
        shape = RoundedCornerShape(24.dp),
        color = colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, colorScheme.outlineVariant),
      ) {
        Column(
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          IconButton(onClick = { onPressButton(UniversalButton.VOL_UP) }) {
            Icon(Icons.Rounded.VolumeUp, contentDescription = "Vol +")
          }
          Text("VOL", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
          IconButton(onClick = { onPressButton(UniversalButton.VOL_DOWN) }) {
            Icon(Icons.Rounded.VolumeDown, contentDescription = "Vol -")
          }
        }
      }

      Surface(
        shape = RoundedCornerShape(24.dp),
        color = colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, colorScheme.outlineVariant),
      ) {
        Column(
          modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
          horizontalAlignment = Alignment.CenterHorizontally,
          verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          IconButton(onClick = { onPressButton(UniversalButton.CH_UP) }) {
            Icon(Icons.Rounded.Add, contentDescription = upLabel)
          }
          Text(upLabel.removeSuffix(" +"), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
          IconButton(onClick = { onPressButton(UniversalButton.CH_DOWN) }) {
            Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = downLabel)
          }
        }
      }
    }

    // D-Pad Navigation
    Surface(
      shape = RoundedCornerShape(28.dp),
      color = colorScheme.surfaceVariant.copy(alpha = 0.4f),
      border = BorderStroke(1.dp, colorScheme.outlineVariant),
    ) {
      Column(
        modifier = Modifier.padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        IconButton(onClick = { onPressButton(UniversalButton.UP) }) {
          Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = "Up", modifier = Modifier.size(30.dp))
        }
        Row(
          horizontalArrangement = Arrangement.spacedBy(18.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(onClick = { onPressButton(UniversalButton.LEFT) }) {
            Icon(Icons.Rounded.KeyboardArrowLeft, contentDescription = "Left", modifier = Modifier.size(30.dp))
          }
          Button(
            onClick = { onPressButton(UniversalButton.OK) },
            shape = CircleShape,
            modifier = Modifier.size(62.dp),
          ) {
            Text("OK", fontWeight = FontWeight.Bold)
          }
          IconButton(onClick = { onPressButton(UniversalButton.RIGHT) }) {
            Icon(Icons.Rounded.KeyboardArrowRight, contentDescription = "Right", modifier = Modifier.size(30.dp))
          }
        }
        IconButton(onClick = { onPressButton(UniversalButton.DOWN) }) {
          Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Down", modifier = Modifier.size(30.dp))
        }
      }
    }

    // Back & Home
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
      OutlinedButton(
        onClick = { onPressButton(UniversalButton.BACK) },
        shape = RoundedCornerShape(12.dp),
      ) {
        Icon(Icons.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Back")
      }
      OutlinedButton(
        onClick = { onPressButton(UniversalButton.HOME) },
        shape = RoundedCornerShape(12.dp),
      ) {
        Icon(Icons.Rounded.Home, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.width(6.dp))
        Text("Home")
      }
    }

    Spacer(modifier = Modifier.height(12.dp))
  }
}
