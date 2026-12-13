package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.model.ChordType
import com.example.model.FmPatch
import com.example.model.MidiNoteFormatter
import com.example.ui.components.HardwarePanel
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.RigColors

private data class QuickChordPad(val label: String, val rootMidi: Int, val chord: ChordType)

private val QUICK_CHORDS = listOf(
    QuickChordPad("Cm7", 48, ChordType.MIN7),
    QuickChordPad("EbMaj7", 51, ChordType.MAJ7),
    QuickChordPad("Fm9", 53, ChordType.MIN9),
    QuickChordPad("G7sus4", 55, ChordType.SUS4),
    QuickChordPad("AbMaj7", 56, ChordType.MAJ7),
    QuickChordPad("BbMaj", 58, ChordType.MAJ),
    QuickChordPad("C5 POW", 48, ChordType.POWER),
    QuickChordPad("Dmin7", 50, ChordType.MIN7)
)

@Composable
fun KeysDeckScreen(
    activePatch: FmPatch,
    allPatches: List<FmPatch>,
    activeNotes: Set<Int>,
    chordMode: ChordType,
    arpEnabled: Boolean,
    holdEnabled: Boolean,
    pitchBend: Float,
    modWheel: Float,
    onSelectPatch: (FmPatch) -> Unit,
    onSetChordMode: (ChordType) -> Unit,
    onToggleArp: () -> Unit,
    onToggleHold: () -> Unit,
    onPitchBendChange: (Float) -> Unit,
    onModWheelChange: (Float) -> Unit,
    onKeyDown: (Int) -> Unit,
    onKeyUp: (Int) -> Unit,
    onChordPadDown: (Int, ChordType) -> Unit,
    onChordPadUp: (Int, ChordType) -> Unit,
    modifier: Modifier = Modifier
) {
    var baseOctave by remember { mutableIntStateOf(2) } // Default C2..C5 = 37 keys
    val baseMidi = (baseOctave + 1) * 12

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(RigColors.ObsidianBg)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Quick FM-1 Voice Strip + Chord / Arp / Hold Controls
        HardwarePanel(
            title = "37-KEY MINI DECK · C$baseOctave–C${baseOctave + 3}",
            accentColor = RigColors.FmCyan,
            badge = activePatch.name.trim(),
            headerTrailing = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                    OctaveBtn(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Octave Down", "keys_oct_down") {
                        baseOctave = (baseOctave - 1).coerceIn(0, 4)
                    }
                    Text("OCT $baseOctave", style = MaterialTheme.typography.labelSmall, color = RigColors.M8Amber)
                    OctaveBtn(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Octave Up", "keys_oct_up") {
                        baseOctave = (baseOctave + 1).coerceIn(0, 4)
                    }
                }
            }
        ) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(allPatches, key = { "${it.id}_${it.name}" }) { patch ->
                    val sel = patch.id == activePatch.id && patch.name == activePatch.name
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minHeight = 32.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (sel) RigColors.FmCyanGlow else RigColors.SurfaceWell)
                            .border(1.dp, if (sel) RigColors.FmCyan else RigColors.BorderHairline, RoundedCornerShape(6.dp))
                            .clickable { onSelectPatch(patch) }
                            .padding(horizontal = 9.dp, vertical = 5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(patch.name.trim(), style = MaterialTheme.typography.labelSmall, color = if (sel) RigColors.FmCyan else RigColors.TextPrimary)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Chord Mode + ARP + HOLD
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ToggleDeckChip("ARP", arpEnabled, RigColors.M8Amber, "keys_arp_toggle", onToggleArp)
                ToggleDeckChip("HOLD", holdEnabled, RigColors.SmkEmerald, "keys_hold_toggle", onToggleHold)
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(ChordType.entries) { ct ->
                        val active = chordMode == ct
                        Box(
                            modifier = Modifier
                                .height(34.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (active) RigColors.FmCyanGlow else RigColors.SurfaceWell)
                                .border(1.dp, if (active) RigColors.FmCyan else RigColors.BorderHairline, RoundedCornerShape(6.dp))
                                .clickable { onSetChordMode(ct) }
                                .padding(horizontal = 8.dp)
                                .testTag("keys_chord_${ct.name.lowercase()}"),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(ct.label, style = MaterialTheme.typography.labelSmall, color = if (active) RigColors.FmCyan else RigColors.TextSecondary)
                        }
                    }
                }
            }
        }

        // 2. Chord Pads (2x4) + Pitch / Mod Strips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(142.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Pitch Bend & Mod Wheel Touch Ribbons
            Surface(
                color = RigColors.SurfaceCard,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, RigColors.BorderHairline),
                modifier = Modifier
                    .width(96.dp)
                    .fillMaxHeight()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(6.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    TouchRibbon(
                        label = "PB",
                        value = (pitchBend + 1f) * 0.5f,
                        bipolar = true,
                        accent = RigColors.M8Amber,
                        springReturn = true,
                        onValueChange = { onPitchBendChange(it * 2f - 1f) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("keys_pitch_ribbon")
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    TouchRibbon(
                        label = "MOD",
                        value = modWheel,
                        bipolar = false,
                        accent = RigColors.FmCyan,
                        springReturn = false,
                        onValueChange = onModWheelChange,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .testTag("keys_mod_ribbon")
                    )
                }
            }

            // 8 Voiced Chord Pads
            Surface(
                color = RigColors.SurfaceCard,
                shape = RoundedCornerShape(10.dp),
                border = BorderStroke(1.dp, RigColors.BorderHairline),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(6.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    for (r in 0 until 2) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            for (c in 0 until 4) {
                                val pad = QUICK_CHORDS[r * 4 + c]
                                val shiftedRoot = (pad.rootMidi + (baseOctave - 2) * 12).coerceIn(24, 96)
                                val isLit = shiftedRoot in activeNotes
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(if (isLit) RigColors.SmkEmeraldGlow else RigColors.SurfaceWell)
                                        .border(
                                            1.dp,
                                            if (isLit) RigColors.SmkEmerald else RigColors.BorderBright,
                                            RoundedCornerShape(7.dp)
                                        )
                                        .pointerInput(shiftedRoot, pad.chord) {
                                            detectTapGestures(
                                                onPress = {
                                                    onChordPadDown(shiftedRoot, pad.chord)
                                                    tryAwaitRelease()
                                                    onChordPadUp(shiftedRoot, pad.chord)
                                                }
                                            )
                                        }
                                        .testTag("keys_chord_pad_${r * 4 + c}"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = pad.label,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isLit) RigColors.SmkEmerald else RigColors.TextPrimary
                                        )
                                        Text(
                                            text = MidiNoteFormatter.format(shiftedRoot),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = RigColors.TextMuted
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Playable 37-Key (3 Full Octaves: C..C) Keyboard Deck
        Surface(
            color = RigColors.ChassisPanel,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, RigColors.BorderHairline),
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(RigColors.SurfaceWell)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "37 KEYS · SCROLL HORIZONTALLY FOR FULL 3 OCTAVES",
                        style = MaterialTheme.typography.labelSmall,
                        color = RigColors.TextSecondary
                    )
                    Text(
                        text = if (activeNotes.isEmpty()) "READY" else activeNotes.sorted().take(4).joinToString(" ") { MidiNoteFormatter.format(it) },
                        style = MaterialTheme.typography.labelSmall,
                        color = RigColors.FmCyan
                    )
                }

                Playable37Keyboard(
                    baseMidi = baseMidi,
                    activeNotes = activeNotes,
                    onKeyDown = onKeyDown,
                    onKeyUp = onKeyUp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(6.dp)
                )
            }
        }
    }
}

@Composable
private fun Playable37Keyboard(
    baseMidi: Int,
    activeNotes: Set<Int>,
    onKeyDown: (Int) -> Unit,
    onKeyUp: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    // 37 semitones starting on C (e.g. C2 to C5): 22 white keys + 15 black keys
    val whiteKeyWidth: Dp = 44.dp
    val blackKeyWidth: Dp = 28.dp
    val scrollState = rememberScrollState()

    val whiteMidis = remember(baseMidi) {
        (0..36).map { baseMidi + it }.filter { !isBlackKey(it) }
    }

    Box(
        modifier = modifier
            .horizontalScroll(scrollState)
            .testTag("keys_37_keyboard")
    ) {
        // White keys layer
        Row(
            modifier = Modifier.fillMaxHeight(),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            whiteMidis.forEach { midi ->
                val pressed = midi in activeNotes
                val isC = midi % 12 == 0
                Box(
                    modifier = Modifier
                        .width(whiteKeyWidth)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(bottomStart = 7.dp, bottomEnd = 7.dp, topStart = 2.dp, topEnd = 2.dp))
                        .background(if (pressed) RigColors.FmCyan else Color(0xFF1F2532))
                        .border(
                            1.dp,
                            if (pressed) Color.White else RigColors.BorderBright,
                            RoundedCornerShape(bottomStart = 7.dp, bottomEnd = 7.dp, topStart = 2.dp, topEnd = 2.dp)
                        )
                        .pointerInput(midi) {
                            detectTapGestures(
                                onPress = {
                                    onKeyDown(midi)
                                    tryAwaitRelease()
                                    onKeyUp(midi)
                                }
                            )
                        }
                        .padding(bottom = 8.dp)
                        .testTag("piano_key_$midi"),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Text(
                        text = if (isC) MidiNoteFormatter.format(midi) else MidiNoteFormatter.format(midi).take(1),
                        fontFamily = JetBrainsMonoFamily,
                        fontSize = 10.sp,
                        fontWeight = if (isC || pressed) FontWeight.Bold else FontWeight.Normal,
                        color = if (pressed) RigColors.ObsidianBg else if (isC) RigColors.FmCyan else RigColors.TextSecondary
                    )
                }
            }
        }

        // Raised black keys overlay
        val stepDp = whiteKeyWidth + 2.dp
        whiteMidis.forEachIndexed { whiteIdx, whiteMidi ->
            val nextMidi = whiteMidi + 1
            if (nextMidi <= baseMidi + 36 && isBlackKey(nextMidi)) {
                val pressed = nextMidi in activeNotes
                val xOffset = stepDp * (whiteIdx + 1) - (blackKeyWidth / 2) - 1.dp
                Box(
                    modifier = Modifier
                        .offset(x = xOffset)
                        .width(blackKeyWidth)
                        .fillMaxHeight(0.58f)
                        .clip(RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 6.dp))
                        .background(if (pressed) RigColors.M8Amber else RigColors.ObsidianBg)
                        .border(
                            1.dp,
                            if (pressed) RigColors.M8Amber else RigColors.BorderHairline,
                            RoundedCornerShape(bottomStart = 6.dp, bottomEnd = 6.dp)
                        )
                        .pointerInput(nextMidi) {
                            detectTapGestures(
                                onPress = {
                                    onKeyDown(nextMidi)
                                    tryAwaitRelease()
                                    onKeyUp(nextMidi)
                                }
                            )
                        }
                        .testTag("piano_key_$nextMidi")
                )
            }
        }
    }
}

@Composable
private fun TouchRibbon(
    label: String,
    value: Float,
    bipolar: Boolean,
    accent: Color,
    springReturn: Boolean,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestOnChange by rememberUpdatedState(onValueChange)
    var current by remember(value) { mutableFloatStateOf(value) }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = accent)
        Spacer(modifier = Modifier.height(3.dp))
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(6.dp))
                .background(RigColors.ObsidianBg)
                .border(1.dp, RigColors.BorderHairline, RoundedCornerShape(6.dp))
                .pointerInput(springReturn) {
                    detectVerticalDragGestures(
                        onDragEnd = {
                            if (springReturn) {
                                current = 0.5f
                                latestOnChange(0.5f)
                            }
                        },
                        onDragCancel = {
                            if (springReturn) {
                                current = 0.5f
                                latestOnChange(0.5f)
                            }
                        },
                        onVerticalDrag = { change, _ ->
                            change.consume()
                            val next = (1f - (change.position.y / size.height.toFloat())).coerceIn(0f, 1f)
                            current = next
                            latestOnChange(next)
                        }
                    )
                }
        ) {
            val midY = size.height / 2f
            val valY = size.height * (1f - current.coerceIn(0f, 1f))
            if (bipolar) {
                drawLine(RigColors.BorderBright, Offset(4f, midY), Offset(size.width - 4f, midY), strokeWidth = 1.dp.toPx())
                val top = minOf(midY, valY)
                val height = kotlin.math.abs(valY - midY)
                drawRoundRect(
                    color = accent.copy(alpha = 0.45f),
                    topLeft = Offset(4.dp.toPx(), top),
                    size = Size(size.width - 8.dp.toPx(), height),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )
            } else {
                drawRoundRect(
                    color = accent.copy(alpha = 0.45f),
                    topLeft = Offset(4.dp.toPx(), valY),
                    size = Size(size.width - 8.dp.toPx(), size.height - valY),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
                )
            }
            // Bright thumb line
            drawRoundRect(
                color = accent,
                topLeft = Offset(3.dp.toPx(), (valY - 3.dp.toPx()).coerceIn(2f, size.height - 6.dp.toPx())),
                size = Size(size.width - 6.dp.toPx(), 6.dp.toPx()),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            )
        }
    }
}

@Composable
private fun ToggleDeckChip(label: String, active: Boolean, accent: Color, tag: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .height(34.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (active) accent.copy(alpha = 0.22f) else RigColors.SurfaceWell)
            .border(1.dp, if (active) accent else RigColors.BorderHairline, RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .padding(horizontal = 10.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) accent else RigColors.TextSecondary)
    }
}

@Composable
private fun OctaveBtn(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    desc: String,
    tag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(32.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(RigColors.SurfaceWell)
            .border(1.dp, RigColors.BorderHairline, RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = desc, tint = RigColors.TextPrimary, modifier = Modifier.size(18.dp))
    }
}

private fun isBlackKey(midi: Int): Boolean {
    return when (midi % 12) {
        1, 3, 6, 8, 10 -> true
        else -> false
    }
}
