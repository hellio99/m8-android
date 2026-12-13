package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RigColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Recessed dark hardware module panel with hairline zinc border and optional accent header.
 */
@Composable
fun HardwarePanel(
    title: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    badge: String? = null,
    headerTrailing: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier,
        color = RigColors.SurfaceCard,
        shape = RoundedCornerShape(10.dp),
        border = BorderStroke(1.dp, RigColors.BorderHairline)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(accentColor)
                    )
                    Text(
                        text = title.uppercase(),
                        style = MaterialTheme.typography.titleSmall,
                        color = RigColors.TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (badge != null) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(4.dp))
                                .background(accentColor.copy(alpha = 0.14f))
                                .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(4.dp))
                                .padding(horizontal = 5.dp, vertical = 1.dp)
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall,
                                color = accentColor
                            )
                        }
                    }
                }
                if (headerTrailing != null) {
                    headerTrailing()
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            content()
        }
    }
}

/**
 * Precision 270-degree vertical-drag rotary encoder knob styled after dark modular hardware.
 */
@Composable
fun RotaryKnob(
    label: String,
    value: Int,
    minValue: Int,
    maxValue: Int,
    accentColor: Color,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    valueText: String = value.toString(),
    subLabel: String? = null,
    defaultValue: Int = (minValue + maxValue) / 2,
    knobSize: Dp = 54.dp,
    testTagName: String? = null
) {
    val fraction = ((value - minValue).toFloat() / (maxValue - minValue).coerceAtLeast(1)).coerceIn(0f, 1f)
    val latestValue by rememberUpdatedState(value)
    val latestOnChange by rememberUpdatedState(onValueChange)
    var dragAccum by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = modifier
            .defaultMinSize(minWidth = 56.dp, minHeight = 76.dp)
            .let { if (testTagName != null) it.testTag(testTagName) else it }
            .semantics { contentDescription = "$label $valueText" }
            .pointerInput(minValue, maxValue) {
                detectTapGestures(
                    onDoubleTap = { latestOnChange(defaultValue) }
                )
            }
            .pointerInput(minValue, maxValue) {
                detectVerticalDragGestures(
                    onDragStart = { dragAccum = latestValue.toFloat() },
                    onVerticalDrag = { change, dragAmount ->
                        change.consume()
                        val range = (maxValue - minValue).coerceAtLeast(1)
                        val sensitivity = range / 150f
                        dragAccum = (dragAccum - dragAmount * sensitivity).coerceIn(minValue.toFloat(), maxValue.toFloat())
                        val next = dragAccum.roundToInt().coerceIn(minValue, maxValue)
                        if (next != latestValue) {
                            latestOnChange(next)
                        }
                    }
                )
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = RigColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(3.dp))
        Canvas(modifier = Modifier.size(knobSize)) {
            val strokePx = 4.2.dp.toPx()
            val inset = strokePx / 2f + 2.dp.toPx()
            val arcSize = Size(size.width - inset * 2, size.height - inset * 2)
            val topLeft = Offset(inset, inset)
            val startAngle = 135f
            val sweepTotal = 270f

            // Background recessed track
            drawArc(
                color = RigColors.BorderHairline,
                startAngle = startAngle,
                sweepAngle = sweepTotal,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
            // Glowing value arc
            if (fraction > 0.005f) {
                drawArc(
                    color = accentColor,
                    startAngle = startAngle,
                    sweepAngle = sweepTotal * fraction,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx, cap = StrokeCap.Round)
                )
            }

            // Machined inner cap
            val center = Offset(size.width / 2f, size.height / 2f)
            val capRadius = size.minDimension * 0.31f
            drawCircle(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF232936), Color(0xFF0E1117))
                ),
                radius = capRadius,
                center = center
            )
            drawCircle(
                color = RigColors.BorderBright,
                radius = capRadius,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )

            // Indicator needle
            val angleDeg = startAngle + sweepTotal * fraction
            val angleRad = (angleDeg * PI / 180.0).toFloat()
            val innerStart = Offset(
                center.x + cos(angleRad) * (capRadius * 0.25f),
                center.y + sin(angleRad) * (capRadius * 0.25f)
            )
            val outerEnd = Offset(
                center.x + cos(angleRad) * (capRadius * 0.88f),
                center.y + sin(angleRad) * (capRadius * 0.88f)
            )
            drawLine(
                color = accentColor,
                start = innerStart,
                end = outerEnd,
                strokeWidth = 2.2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        Text(
            text = valueText,
            fontFamily = JetBrainsMonoFamily,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = RigColors.TextPrimary
        )
        if (subLabel != null) {
            Text(
                text = subLabel,
                style = MaterialTheme.typography.labelSmall,
                color = accentColor.copy(alpha = 0.8f),
                maxLines = 1
            )
        }
    }
}

/**
 * Tactile vertical console fader for SMK-37 Bank A/B slide potentiometers.
 */
@Composable
fun VerticalFader(
    label: String,
    ccLabel: String,
    value: Int,
    accentColor: Color,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 132.dp,
    testTagName: String? = null
) {
    val fraction = (value.coerceIn(0, 127) / 127f)
    val latestOnChange by rememberUpdatedState(onValueChange)
    val latestValue by rememberUpdatedState(value)
    var dragVal by remember { mutableFloatStateOf(value.toFloat()) }

    Column(
        modifier = modifier
            .defaultMinSize(minWidth = 52.dp)
            .let { if (testTagName != null) it.testTag(testTagName) else it }
            .semantics { contentDescription = "$label $ccLabel value $value" },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = RigColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Canvas(
            modifier = Modifier
                .width(44.dp)
                .height(height)
                .pointerInput(Unit) {
                    detectVerticalDragGestures(
                        onDragStart = { dragVal = latestValue.toFloat() },
                        onVerticalDrag = { change, dragAmount ->
                            change.consume()
                            val delta = -(dragAmount / size.height.toFloat()) * 127f
                            dragVal = (dragVal + delta).coerceIn(0f, 127f)
                            val next = dragVal.roundToInt().coerceIn(0, 127)
                            if (next != latestValue) latestOnChange(next)
                        }
                    )
                }
        ) {
            val trackW = 6.dp.toPx()
            val trackX = (size.width - trackW) / 2f
            val padY = 12.dp.toPx()
            val trackH = size.height - padY * 2

            // Scale tick marks
            for (t in 0..4) {
                val ty = padY + (trackH * t / 4f)
                drawLine(
                    color = RigColors.BorderHairline,
                    start = Offset(4.dp.toPx(), ty),
                    end = Offset(trackX - 4.dp.toPx(), ty),
                    strokeWidth = 1.dp.toPx()
                )
                drawLine(
                    color = RigColors.BorderHairline,
                    start = Offset(trackX + trackW + 4.dp.toPx(), ty),
                    end = Offset(size.width - 4.dp.toPx(), ty),
                    strokeWidth = 1.dp.toPx()
                )
            }

            // Recessed track groove
            drawRoundRect(
                color = RigColors.ObsidianBg,
                topLeft = Offset(trackX, padY),
                size = Size(trackW, trackH),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            )
            // Active fill
            val fillH = trackH * fraction
            drawRoundRect(
                color = accentColor,
                topLeft = Offset(trackX, padY + trackH - fillH),
                size = Size(trackW, fillH),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            )
            // Machined fader cap
            val thumbW = 28.dp.toPx()
            val thumbH = 16.dp.toPx()
            val thumbY = (padY + trackH - fillH - thumbH / 2f).coerceIn(2.dp.toPx(), size.height - thumbH - 2.dp.toPx())
            val thumbX = (size.width - thumbW) / 2f
            drawRoundRect(
                color = Color(0xFF272E3B),
                topLeft = Offset(thumbX, thumbY),
                size = Size(thumbW, thumbH),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
            )
            drawRoundRect(
                color = accentColor.copy(alpha = 0.7f),
                topLeft = Offset(thumbX, thumbY),
                size = Size(thumbW, thumbH),
                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                style = Stroke(width = 1.dp.toPx())
            )
            // Center indicator notch on cap
            drawLine(
                color = accentColor,
                start = Offset(thumbX + 5.dp.toPx(), thumbY + thumbH / 2f),
                end = Offset(thumbX + thumbW - 5.dp.toPx(), thumbY + thumbH / 2f),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = String.format("%03d", value),
            style = MaterialTheme.typography.labelMedium,
            color = RigColors.TextPrimary
        )
        Text(
            text = ccLabel,
            style = MaterialTheme.typography.labelSmall,
            color = accentColor.copy(alpha = 0.85f)
        )
    }
}

/**
 * Real-time mini oscilloscope displaying the live 6-operator FM PCM audio waveform.
 */
@Composable
fun LiveOscilloscope(
    samples: FloatArray,
    peakLevel: Float,
    modifier: Modifier = Modifier
) {
    Canvas(
        modifier = modifier
            .clip(RoundedCornerShape(6.dp))
            .background(RigColors.ObsidianBg)
            .border(1.dp, RigColors.BorderHairline, RoundedCornerShape(6.dp))
            .semantics { contentDescription = "Live audio waveform oscilloscope" }
    ) {
        val midY = size.height / 2f
        // Center graticule
        drawLine(
            color = RigColors.BorderHairline.copy(alpha = 0.6f),
            start = Offset(0f, midY),
            end = Offset(size.width, midY),
            strokeWidth = 1.dp.toPx()
        )
        if (samples.isEmpty()) return@Canvas
        val path = Path()
        val dx = size.width / (samples.size - 1).coerceAtLeast(1)
        for (i in samples.indices) {
            val x = i * dx
            val y = midY - samples[i].coerceIn(-1f, 1f) * (size.height * 0.44f)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        val waveColor = when {
            peakLevel > 0.82f -> RigColors.M8Amber
            peakLevel > 0.03f -> RigColors.FmCyan
            else -> RigColors.FmCyanDim.copy(alpha = 0.55f)
        }
        drawPath(
            path = path,
            color = waveColor,
            style = Stroke(width = 1.7.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

/**
 * Persistent top hardware transport & telemetry strip across all 5 workspaces.
 */
@Composable
fun TopConsoleBar(
    patchName: String,
    bpm: Int,
    isPlaying: Boolean,
    audioMuted: Boolean,
    hardwareCount: Int,
    scopeSamples: FloatArray,
    peakLevel: Float,
    onTogglePlay: () -> Unit,
    onChangeBpm: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onPanic: () -> Unit
) {
    Surface(
        color = RigColors.ChassisPanel,
        border = BorderStroke(1.dp, RigColors.BorderHairline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Play / Stop transport button (48dp touch target)
                Box(
                    modifier = Modifier
                        .size(width = 48.dp, height = 40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isPlaying) RigColors.M8Amber else RigColors.SurfaceWell)
                        .border(
                            1.dp,
                            if (isPlaying) RigColors.M8Amber else RigColors.BorderBright,
                            RoundedCornerShape(8.dp)
                        )
                        .clickable { onTogglePlay() }
                        .testTag("transport_play_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                        contentDescription = if (isPlaying) "Stop" else "Play",
                        tint = if (isPlaying) RigColors.ObsidianBg else RigColors.M8Amber,
                        modifier = Modifier.size(22.dp)
                    )
                }

                // BPM stepper pill
                Row(
                    modifier = Modifier
                        .height(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(RigColors.SurfaceWell)
                        .border(1.dp, RigColors.BorderHairline, RoundedCornerShape(8.dp)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clickable { onChangeBpm((bpm - 2).coerceIn(40, 240)) }
                            .testTag("bpm_minus_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Remove,
                            contentDescription = "Decrease BPM",
                            tint = RigColors.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = bpm.toString(),
                            style = MaterialTheme.typography.labelLarge,
                            color = RigColors.M8Amber
                        )
                        Text(
                            text = "BPM",
                            style = MaterialTheme.typography.labelSmall,
                            color = RigColors.TextMuted
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clickable { onChangeBpm((bpm + 2).coerceIn(40, 240)) }
                            .testTag("bpm_plus_button"),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Increase BPM",
                            tint = RigColors.TextSecondary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                // Live Oscilloscope + Active Patch readout
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = patchName.trim().ifBlank { "FM-1" },
                            style = MaterialTheme.typography.labelMedium,
                            color = RigColors.FmCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(if (hardwareCount > 0) RigColors.SmkEmerald else RigColors.FmCyanDim)
                            )
                            Text(
                                text = if (hardwareCount > 0) "MIDI $hardwareCount" else "VIRT",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (hardwareCount > 0) RigColors.SmkEmerald else RigColors.TextSecondary
                            )
                        }
                    }
                    LiveOscilloscope(
                        samples = scopeSamples,
                        peakLevel = peakLevel,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(22.dp)
                    )
                }

                // Audio Mute toggle
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (audioMuted) RigColors.DangerRedGlow else RigColors.SurfaceWell)
                        .border(
                            1.dp,
                            if (audioMuted) RigColors.DangerRed else RigColors.BorderHairline,
                            RoundedCornerShape(8.dp)
                        )
                        .clickable { onToggleMute() }
                        .testTag("audio_mute_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (audioMuted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                        contentDescription = if (audioMuted) "Unmute internal FM audio" else "Mute internal FM audio",
                        tint = if (audioMuted) RigColors.DangerRed else RigColors.SmkEmerald,
                        modifier = Modifier.size(18.dp)
                    )
                }

                // MIDI Panic button
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(RigColors.SurfaceWell)
                        .border(1.dp, RigColors.DangerRed.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                        .clickable { onPanic() }
                        .testTag("midi_panic_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Warning,
                        contentDescription = "MIDI Panic All Notes Off",
                        tint = RigColors.DangerRed,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
