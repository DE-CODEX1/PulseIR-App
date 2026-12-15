package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.ir.IrHardwareInfo
import com.example.ir.IrTransmissionEvent
import com.example.ui.theme.JetBrainsMonoFamily

/**
 * Top hardware emitter bezel displaying real ConsumerIrManager status, pulsing crimson IR LED,
 * and an oscilloscope waveform rendering the actual microsecond mark/space burst pattern.
 */
@Composable
fun IrEmitterStatusStrip(
  hardwareInfo: IrHardwareInfo,
  lastEvent: IrTransmissionEvent?,
  pulseTriggerId: Long,
  modifier: Modifier = Modifier,
) {
  val flashAlpha = remember { Animatable(0f) }

  LaunchedEffect(pulseTriggerId) {
    if (pulseTriggerId > 0L) {
      flashAlpha.snapTo(1f)
      flashAlpha.animateTo(0f, animationSpec = tween(durationMillis = 480))
    }
  }

  val colorScheme = MaterialTheme.colorScheme
  val statusColor =
    when {
      flashAlpha.value > 0.1f -> colorScheme.primary
      hardwareInfo.hasIrEmitter -> colorScheme.secondary
      else -> colorScheme.tertiary
    }

  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(20.dp),
    color = colorScheme.surface,
    border = BorderStroke(
      width = 1.dp,
      color = if (flashAlpha.value > 0.15f) {
        colorScheme.primary.copy(alpha = 0.55f + 0.45f * flashAlpha.value)
      } else {
        colorScheme.outlineVariant
      },
    ),
    tonalElevation = 2.dp,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 14.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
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
          // Physical-style glowing IR emitter diode indicator
          Box(
            modifier = Modifier.size(16.dp),
            contentAlignment = Alignment.Center,
          ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
              val glowRadius = size.minDimension * (0.45f + 0.35f * flashAlpha.value)
              drawCircle(
                color = statusColor.copy(alpha = 0.25f + 0.45f * flashAlpha.value),
                radius = glowRadius,
              )
              drawCircle(
                color = statusColor,
                radius = size.minDimension * 0.28f,
              )
            }
          }

          Column {
            val statusTitle =
              if (hardwareInfo.hasIrEmitter) {
                stringResource(R.string.status_ir_ready)
              } else {
                stringResource(R.string.status_ir_unavailable)
              }
            Text(
              text = statusTitle,
              style = MaterialTheme.typography.labelLarge,
              color = colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            val subtitle =
              when {
                lastEvent != null && lastEvent.carrierHz > 0 ->
                  "${lastEvent.commandLabel} · ${lastEvent.carrierHz / 1000.0} kHz · ${lastEvent.hexSummary}"
                lastEvent != null ->
                  "${lastEvent.commandLabel} · ${lastEvent.protocolLabel} · ${lastEvent.hexSummary}"
                hardwareInfo.carrierRanges.isNotEmpty() ->
                  "Hardware: ${hardwareInfo.carrierRanges.joinToString(", ") { it.formattedKhz() }}"
                else ->
                  "ConsumerIrManager checked · Signal waveform preview active"
              }
            Text(
              text = subtitle,
              style = MaterialTheme.typography.labelSmall,
              color = colorScheme.onSurfaceVariant,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }

        if (lastEvent != null) {
          Surface(
            shape = RoundedCornerShape(8.dp),
            color = if (lastEvent.transmittedOnHardware) {
              colorScheme.secondaryContainer
            } else {
              colorScheme.tertiaryContainer
            },
          ) {
            Text(
              text = if (lastEvent.transmittedOnHardware) "TX OK" else "NO IR",
              style = MaterialTheme.typography.labelSmall,
              color = if (lastEvent.transmittedOnHardware) {
                colorScheme.onSecondaryContainer
              } else {
                colorScheme.onTertiaryContainer
              },
              modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            )
          }
        }
      }

      // Live PWM Oscilloscope Waveform Strip
      IrPulseOscilloscope(
        pattern = lastEvent?.pattern,
        flashStrength = flashAlpha.value,
        modifier = Modifier
          .fillMaxWidth()
          .height(26.dp),
      )
    }
  }
}

@Composable
fun IrPulseOscilloscope(
  pattern: IntArray?,
  flashStrength: Float,
  modifier: Modifier = Modifier,
) {
  val colorScheme = MaterialTheme.colorScheme
  val traceColor =
    if (flashStrength > 0.05f) colorScheme.primary else colorScheme.secondary.copy(alpha = 0.72f)
  val gridColor = colorScheme.outlineVariant

  Box(
    modifier = modifier
      .clip(RoundedCornerShape(8.dp))
      .background(colorScheme.surfaceContainerLowest),
  ) {
    Canvas(modifier = Modifier.fillMaxSize()) {
      val midY = size.height * 0.5f
      val highY = size.height * 0.2f
      val lowY = size.height * 0.82f

      // Subtle oscilloscope baseline
      drawLine(
        color = gridColor,
        start = Offset(0f, lowY),
        end = Offset(size.width, lowY),
        strokeWidth = 1f,
      )

      if (pattern == null || pattern.isEmpty()) {
        drawLine(
          color = colorScheme.onSurfaceVariant.copy(alpha = 0.25f),
          start = Offset(8f, midY),
          end = Offset(size.width - 8f, midY),
          strokeWidth = 1.5f,
        )
        return@Canvas
      }

      val visiblePulses = pattern.take(46)
      val totalUs = visiblePulses.sum().coerceAtLeast(1).toFloat()
      val padX = 8f
      val drawWidth = (size.width - padX * 2).coerceAtLeast(1f)
      val path = Path()
      var cursorX = padX
      path.moveTo(cursorX, lowY)

      visiblePulses.forEachIndexed { idx, durationUs ->
        val isMark = idx % 2 == 0
        val segW = (durationUs / totalUs) * drawWidth
        val targetY = if (isMark) highY else lowY
        path.lineTo(cursorX, targetY)
        cursorX += segW
        path.lineTo(cursorX, targetY)
      }
      path.lineTo(cursorX, lowY)

      drawPath(
        path = path,
        color = traceColor,
        style = Stroke(
          width = 2.2f + flashStrength * 1.4f,
          cap = StrokeCap.Round,
          join = StrokeJoin.Miter,
        ),
      )
    }
  }
}

enum class TactileButtonTone {
  NEUTRAL,
  POWER_CRIMSON,
  ACCENT_CYAN,
  ACCENT_AMBER,
}

@Composable
fun TactileKeyButton(
  onClick: () -> Unit,
  contentDescriptionText: String,
  testTagName: String,
  modifier: Modifier = Modifier,
  label: String? = null,
  icon: ImageVector? = null,
  tone: TactileButtonTone = TactileButtonTone.NEUTRAL,
  shape: RoundedCornerShape = RoundedCornerShape(16.dp),
  minHeight: Dp = 54.dp,
  hapticsEnabled: Boolean = true,
  isActive: Boolean = false,
) {
  val haptic = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val scale by animateFloatAsState(
    targetValue = if (isPressed) 0.94f else 1f,
    animationSpec = spring(stiffness = Spring.StiffnessHigh),
    label = "tactile_scale",
  )

  val colorScheme = MaterialTheme.colorScheme
  val containerColor =
    when {
      tone == TactileButtonTone.POWER_CRIMSON -> colorScheme.primary
      tone == TactileButtonTone.ACCENT_CYAN && isActive -> colorScheme.secondary
      tone == TactileButtonTone.ACCENT_CYAN -> colorScheme.secondaryContainer
      tone == TactileButtonTone.ACCENT_AMBER && isActive -> colorScheme.tertiary
      tone == TactileButtonTone.ACCENT_AMBER -> colorScheme.tertiaryContainer
      isActive -> colorScheme.primaryContainer
      else -> colorScheme.surfaceContainerHigh
    }

  val contentColor =
    when {
      tone == TactileButtonTone.POWER_CRIMSON -> colorScheme.onPrimary
      tone == TactileButtonTone.ACCENT_CYAN && isActive -> colorScheme.onSecondary
      tone == TactileButtonTone.ACCENT_CYAN -> colorScheme.onSecondaryContainer
      tone == TactileButtonTone.ACCENT_AMBER && isActive -> colorScheme.onTertiary
      tone == TactileButtonTone.ACCENT_AMBER -> colorScheme.onTertiaryContainer
      isActive -> colorScheme.onPrimaryContainer
      else -> colorScheme.onSurface
    }

  val borderColor =
    when {
      tone == TactileButtonTone.POWER_CRIMSON -> colorScheme.primary
      isActive -> contentColor.copy(alpha = 0.45f)
      else -> colorScheme.outline.copy(alpha = 0.55f)
    }

  Surface(
    modifier = modifier
      .scale(scale)
      .minimumInteractiveComponentSize()
      .height(minHeight)
      .testTag(testTagName)
      .semantics { contentDescription = contentDescriptionText }
      .clip(shape)
      .clickable(
        interactionSource = interactionSource,
        indication = androidx.compose.material3.ripple(),
        role = Role.Button,
        onClick = {
          if (hapticsEnabled) {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
          }
          onClick()
        },
      ),
    shape = shape,
    color = containerColor,
    contentColor = contentColor,
    border = BorderStroke(1.dp, borderColor),
    shadowElevation = if (isPressed) 1.dp else 3.dp,
  ) {
    Row(
      modifier = Modifier
        .fillMaxSize()
        .padding(horizontal = 10.dp),
      verticalAlignment = Alignment.CenterVertically,
      horizontalArrangement = Arrangement.Center,
    ) {
      if (icon != null) {
        Icon(
          imageVector = icon,
          contentDescription = null,
          modifier = Modifier.size(20.dp),
        )
        if (!label.isNullOrBlank()) {
          Spacer(modifier = Modifier.width(6.dp))
        }
      }
      if (!label.isNullOrBlank()) {
        Text(
          text = label,
          style = MaterialTheme.typography.labelLarge,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
    }
  }
}

/**
 * Braun-inspired vertical dual-zone rocker pillar for Volume +/- or Channel +/-.
 */
@Composable
fun RockerPillarControl(
  title: String,
  onUp: () -> Unit,
  onDown: () -> Unit,
  upContentDescription: String,
  downContentDescription: String,
  upTestTag: String,
  downTestTag: String,
  hapticsEnabled: Boolean,
  modifier: Modifier = Modifier,
  useArrows: Boolean = false,
) {
  val haptic = LocalHapticFeedback.current
  val colorScheme = MaterialTheme.colorScheme

  Surface(
    modifier = modifier
      .width(72.dp)
      .height(176.dp),
    shape = RoundedCornerShape(36.dp),
    color = colorScheme.surfaceContainerHigh,
    border = BorderStroke(1.dp, colorScheme.outline.copy(alpha = 0.65f)),
    shadowElevation = 4.dp,
  ) {
    Column(
      modifier = Modifier.fillMaxSize(),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .testTag(upTestTag)
          .semantics { contentDescription = upContentDescription }
          .clickable(
            role = Role.Button,
            onClick = {
              if (hapticsEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              }
              onUp()
            },
          ),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = if (useArrows) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.Add,
          contentDescription = null,
          tint = colorScheme.onSurface,
          modifier = Modifier.size(26.dp),
        )
      }

      HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        color = colorScheme.outlineVariant,
      )
      Text(
        text = title,
        fontFamily = JetBrainsMonoFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        letterSpacing = 1.sp,
        color = colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(vertical = 4.dp),
      )
      HorizontalDivider(
        modifier = Modifier.padding(horizontal = 16.dp),
        color = colorScheme.outlineVariant,
      )

      Box(
        modifier = Modifier
          .weight(1f)
          .fillMaxWidth()
          .testTag(downTestTag)
          .semantics { contentDescription = downContentDescription }
          .clickable(
            role = Role.Button,
            onClick = {
              if (hapticsEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              }
              onDown()
            },
          ),
        contentAlignment = Alignment.Center,
      ) {
        Icon(
          imageVector = if (useArrows) Icons.Rounded.KeyboardArrowDown else Icons.Rounded.Remove,
          contentDescription = null,
          tint = colorScheme.onSurface,
          modifier = Modifier.size(26.dp),
        )
      }
    }
  }
}

/**
 * Circular machined D-Pad wheel with 48dp+ directional pads and raised OK core button.
 */
@Composable
fun PrecisionDPad(
  onUp: () -> Unit,
  onDown: () -> Unit,
  onLeft: () -> Unit,
  onRight: () -> Unit,
  onOk: () -> Unit,
  hapticsEnabled: Boolean,
  modifier: Modifier = Modifier,
) {
  val haptic = LocalHapticFeedback.current
  val colorScheme = MaterialTheme.colorScheme

  fun trigger(action: () -> Unit) {
    if (hapticsEnabled) {
      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
    }
    action()
  }

  Box(
    modifier = modifier
      .size(188.dp)
      .clip(CircleShape)
      .background(
        Brush.radialGradient(
          colors = listOf(
            colorScheme.surfaceContainerHigh,
            colorScheme.surface,
          ),
        )
      )
      .border(1.5.dp, colorScheme.outline.copy(alpha = 0.7f), CircleShape),
    contentAlignment = Alignment.Center,
  ) {
    // Up
    Box(
      modifier = Modifier
        .align(Alignment.TopCenter)
        .padding(top = 6.dp)
        .size(54.dp)
        .clip(CircleShape)
        .testTag("dpad_up_button")
        .semantics { contentDescription = "Navigate Up" }
        .clickable(role = Role.Button) { trigger(onUp) },
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Rounded.KeyboardArrowUp,
        contentDescription = null,
        tint = colorScheme.onSurface,
        modifier = Modifier.size(28.dp),
      )
    }

    // Down
    Box(
      modifier = Modifier
        .align(Alignment.BottomCenter)
        .padding(bottom = 6.dp)
        .size(54.dp)
        .clip(CircleShape)
        .testTag("dpad_down_button")
        .semantics { contentDescription = "Navigate Down" }
        .clickable(role = Role.Button) { trigger(onDown) },
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.Rounded.KeyboardArrowDown,
        contentDescription = null,
        tint = colorScheme.onSurface,
        modifier = Modifier.size(28.dp),
      )
    }

    // Left
    Box(
      modifier = Modifier
        .align(Alignment.CenterStart)
        .padding(start = 6.dp)
        .size(54.dp)
        .clip(CircleShape)
        .testTag("dpad_left_button")
        .semantics { contentDescription = "Navigate Left" }
        .clickable(role = Role.Button) { trigger(onLeft) },
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
        contentDescription = null,
        tint = colorScheme.onSurface,
        modifier = Modifier.size(28.dp),
      )
    }

    // Right
    Box(
      modifier = Modifier
        .align(Alignment.CenterEnd)
        .padding(end = 6.dp)
        .size(54.dp)
        .clip(CircleShape)
        .testTag("dpad_right_button")
        .semantics { contentDescription = "Navigate Right" }
        .clickable(role = Role.Button) { trigger(onRight) },
      contentAlignment = Alignment.Center,
    ) {
      Icon(
        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
        contentDescription = null,
        tint = colorScheme.onSurface,
        modifier = Modifier.size(28.dp),
      )
    }

    // Center OK Button
    Surface(
      modifier = Modifier
        .size(68.dp)
        .clip(CircleShape)
        .testTag("dpad_ok_button")
        .semantics { contentDescription = "Select OK" }
        .clickable(role = Role.Button) { trigger(onOk) },
      shape = CircleShape,
      color = colorScheme.surfaceVariant,
      border = BorderStroke(1.5.dp, colorScheme.secondary.copy(alpha = 0.65f)),
      shadowElevation = 5.dp,
    ) {
      Box(contentAlignment = Alignment.Center) {
        Text(
          text = "OK",
          style = MaterialTheme.typography.titleMedium,
          fontFamily = JetBrainsMonoFamily,
          color = colorScheme.secondary,
        )
      }
    }
  }
}

/**
 * Ergonomic cross-layout Navigation / OK pad with large 84dp x 56dp directional keys
 * and a bold high-contrast central OK action key.
 */
@Composable
fun CrossNavigationPad(
  onUp: () -> Unit,
  onDown: () -> Unit,
  onLeft: () -> Unit,
  onRight: () -> Unit,
  onOk: () -> Unit,
  hapticsEnabled: Boolean,
  modifier: Modifier = Modifier,
) {
  val colorScheme = MaterialTheme.colorScheme

  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = RoundedCornerShape(24.dp),
    color = colorScheme.surface,
    border = BorderStroke(1.dp, colorScheme.outlineVariant),
    tonalElevation = 1.dp,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(vertical = 16.dp, horizontal = 12.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      TactileKeyButton(
        onClick = onUp,
        contentDescriptionText = stringResource(R.string.cd_dpad_up),
        testTagName = "dpad_up_button",
        icon = Icons.Rounded.KeyboardArrowUp,
        shape = RoundedCornerShape(16.dp),
        minHeight = 56.dp,
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.width(88.dp),
      )

      Row(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        TactileKeyButton(
          onClick = onLeft,
          contentDescriptionText = stringResource(R.string.cd_dpad_left),
          testTagName = "dpad_left_button",
          icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
          shape = RoundedCornerShape(16.dp),
          minHeight = 56.dp,
          hapticsEnabled = hapticsEnabled,
          modifier = Modifier.width(88.dp),
        )

        TactileKeyButton(
          onClick = onOk,
          contentDescriptionText = stringResource(R.string.cd_dpad_ok),
          testTagName = "dpad_ok_button",
          label = "OK",
          tone = TactileButtonTone.ACCENT_CYAN,
          isActive = true,
          shape = RoundedCornerShape(16.dp),
          minHeight = 56.dp,
          hapticsEnabled = hapticsEnabled,
          modifier = Modifier.width(88.dp),
        )

        TactileKeyButton(
          onClick = onRight,
          contentDescriptionText = stringResource(R.string.cd_dpad_right),
          testTagName = "dpad_right_button",
          icon = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
          shape = RoundedCornerShape(16.dp),
          minHeight = 56.dp,
          hapticsEnabled = hapticsEnabled,
          modifier = Modifier.width(88.dp),
        )
      }

      TactileKeyButton(
        onClick = onDown,
        contentDescriptionText = stringResource(R.string.cd_dpad_down),
        testTagName = "dpad_down_button",
        icon = Icons.Rounded.KeyboardArrowDown,
        shape = RoundedCornerShape(16.dp),
        minHeight = 56.dp,
        hapticsEnabled = hapticsEnabled,
        modifier = Modifier.width(88.dp),
      )
    }
  }
}

