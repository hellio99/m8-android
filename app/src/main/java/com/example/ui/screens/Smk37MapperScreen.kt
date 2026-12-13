package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.FmMacroTarget
import com.example.model.PadMode
import com.example.model.SmkControl
import com.example.model.SmkMappingPreset
import com.example.model.SmkPad
import com.example.ui.components.HardwarePanel
import com.example.ui.components.RotaryKnob
import com.example.ui.components.VerticalFader
import com.example.ui.theme.RigColors

@Composable
fun Smk37MapperScreen(
    preset: SmkMappingPreset,
    mutedTrackIndices: Set<Int>,
    onControlChanged: (isKnob: Boolean, controlId: String, newValue: Int) -> Unit,
    onUpdateControlMapping: (isKnob: Boolean, updated: SmkControl) -> Unit,
    onUpdatePadMapping: (SmkPad) -> Unit,
    onPadPress: (SmkPad) -> Unit,
    onPadRelease: (SmkPad) -> Unit,
    onSendM8LearnPulse: (channel: Int, ccNumber: Int, label: String) -> Unit,
    onSavePreset: () -> Unit,
    modifier: Modifier = Modifier
) {
    var mapMode by remember { mutableStateOf(false) }
    var faderBankB by remember { mutableStateOf(false) }
    var selectedControlId by remember { mutableStateOf<String?>("K1") }
    var selectedControlIsKnob by remember { mutableStateOf(true) }
    var selectedPadIdx by remember { mutableIntStateOf(-1) }

    val selectedControl: SmkControl? = if (selectedPadIdx < 0) {
        if (selectedControlIsKnob) preset.knobs.firstOrNull { it.id == selectedControlId }
        else preset.faders.firstOrNull { it.id == selectedControlId }
    } else null

    val selectedPad: SmkPad? = if (selectedPadIdx in preset.pads.indices) preset.pads[selectedPadIdx] else null

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(RigColors.ObsidianBg),
        contentPadding = PaddingValues(10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 1. Mode Switcher (PERFORM vs MAP/LEARN) + Save
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ModeTogglePill(
                    label = "PERFORM LIVE",
                    selected = !mapMode,
                    accent = RigColors.SmkEmerald,
                    tag = "smk_mode_perform",
                    modifier = Modifier.weight(1f),
                    onClick = { mapMode = false }
                )
                ModeTogglePill(
                    label = "MAP · M8 LEARN",
                    selected = mapMode,
                    accent = RigColors.M8Amber,
                    tag = "smk_mode_map",
                    modifier = Modifier.weight(1f),
                    onClick = { mapMode = true }
                )
                Box(
                    modifier = Modifier
                        .size(width = 46.dp, height = 40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(RigColors.SurfaceCard)
                        .border(1.dp, RigColors.SmkEmerald.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                        .clickable { onSavePreset() }
                        .testTag("smk_save_preset_button"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Save, contentDescription = "Save SMK-37 mapping", tint = RigColors.SmkEmerald, modifier = Modifier.size(18.dp))
                }
            }
        }

        // 2. Inline Map Inspector (visible when MAP mode is active)
        item {
            AnimatedVisibility(visible = mapMode) {
                HardwarePanel(
                    title = when {
                        selectedPad != null -> "MAP PAD ${selectedPad.index + 1} · ${selectedPad.label}"
                        selectedControl != null -> "MAP ${selectedControl.id} · ${selectedControl.label}"
                        else -> "TAP ANY KNOB, FADER, OR PAD TO MAP"
                    },
                    accentColor = RigColors.M8Amber,
                    badge = "M8 LEARN READY"
                ) {
                    if (selectedControl != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MapStepper(
                                title = "CC #",
                                value = selectedControl.ccNumber.toString(),
                                accent = RigColors.FmCyan,
                                onMinus = {
                                    onUpdateControlMapping(selectedControlIsKnob, selectedControl.copy(ccNumber = (selectedControl.ccNumber - 1).coerceIn(0, 127)))
                                },
                                onPlus = {
                                    onUpdateControlMapping(selectedControlIsKnob, selectedControl.copy(ccNumber = (selectedControl.ccNumber + 1).coerceIn(0, 127)))
                                },
                                modifier = Modifier.weight(1f)
                            )
                            MapStepper(
                                title = "MIDI CH",
                                value = "CH${selectedControl.channel}",
                                accent = RigColors.M8Amber,
                                onMinus = {
                                    onUpdateControlMapping(selectedControlIsKnob, selectedControl.copy(channel = (selectedControl.channel - 1).coerceIn(1, 16)))
                                },
                                onPlus = {
                                    onUpdateControlMapping(selectedControlIsKnob, selectedControl.copy(channel = (selectedControl.channel + 1).coerceIn(1, 16)))
                                },
                                modifier = Modifier.weight(1f)
                            )
                            // M8 MIDI Learn Pulse button
                            Row(
                                modifier = Modifier
                                    .weight(1.2f)
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(RigColors.M8AmberGlow)
                                    .border(1.dp, RigColors.M8Amber, RoundedCornerShape(8.dp))
                                    .clickable {
                                        onSendM8LearnPulse(selectedControl.channel, selectedControl.ccNumber, selectedControl.label)
                                    }
                                    .padding(horizontal = 8.dp)
                                    .testTag("smk_m8_learn_pulse_button"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Filled.Bolt, contentDescription = "Send MIDI Learn pulse to Dirtywave M8", tint = RigColors.M8Amber, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("LEARN TX", style = MaterialTheme.typography.labelSmall, color = RigColors.M8Amber)
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text("INTERNAL FM-1 / RIG TARGET", style = MaterialTheme.typography.labelSmall, color = RigColors.TextMuted)
                        Spacer(modifier = Modifier.height(4.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            items(FmMacroTarget.entries) { target ->
                                val active = selectedControl.target == target
                                Box(
                                    modifier = Modifier
                                        .defaultMinSize(minHeight = 32.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (active) RigColors.FmCyanGlow else RigColors.SurfaceWell)
                                        .border(1.dp, if (active) RigColors.FmCyan else RigColors.BorderHairline, RoundedCornerShape(6.dp))
                                        .clickable {
                                            onUpdateControlMapping(
                                                selectedControlIsKnob,
                                                selectedControl.copy(target = target, label = target.shortLabel)
                                            )
                                        }
                                        .padding(horizontal = 8.dp, vertical = 5.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(target.shortLabel, style = MaterialTheme.typography.labelSmall, color = if (active) RigColors.FmCyan else RigColors.TextSecondary)
                                }
                            }
                        }
                    } else if (selectedPad != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            PadMode.entries.forEach { mode ->
                                val sel = selectedPad.mode == mode
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(if (sel) RigColors.SmkEmeraldGlow else RigColors.SurfaceWell)
                                        .border(1.dp, if (sel) RigColors.SmkEmerald else RigColors.BorderHairline, RoundedCornerShape(6.dp))
                                        .clickable { onUpdatePadMapping(selectedPad.copy(mode = mode)) },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(mode.label, style = MaterialTheme.typography.labelSmall, color = if (sel) RigColors.SmkEmerald else RigColors.TextSecondary)
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            MapStepper(
                                title = if (selectedPad.mode == PadMode.CC_TOGGLE) "CC #" else "NOTE/TRK",
                                value = selectedPad.noteOrCc.toString(),
                                accent = RigColors.FmCyan,
                                onMinus = { onUpdatePadMapping(selectedPad.copy(noteOrCc = (selectedPad.noteOrCc - 1).coerceIn(0, 127))) },
                                onPlus = { onUpdatePadMapping(selectedPad.copy(noteOrCc = (selectedPad.noteOrCc + 1).coerceIn(0, 127))) },
                                modifier = Modifier.weight(1f)
                            )
                            MapStepper(
                                title = "MIDI CH",
                                value = "CH${selectedPad.channel}",
                                accent = RigColors.M8Amber,
                                onMinus = { onUpdatePadMapping(selectedPad.copy(channel = (selectedPad.channel - 1).coerceIn(1, 16))) },
                                onPlus = { onUpdatePadMapping(selectedPad.copy(channel = (selectedPad.channel + 1).coerceIn(1, 16))) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // 3. 8 Endless Rotary Encoders (2 rows x 4)
        item {
            HardwarePanel(
                title = "SMK-37 · 8 ROTARY ENCODERS",
                accentColor = RigColors.SmkEmerald,
                badge = if (mapMode) "TAP TO MAP" else "DRAG VERT"
            ) {
                for (row in 0 until 2) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        for (col in 0 until 4) {
                            val idx = row * 4 + col
                            val ctrl = preset.knobs.getOrNull(idx) ?: continue
                            val accent = RigColors.accentColor(ctrl.accent)
                            val isSelectedInMap = mapMode && selectedPadIdx < 0 && selectedControlIsKnob && selectedControlId == ctrl.id
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelectedInMap) accent.copy(alpha = 0.14f) else Color.Transparent)
                                    .border(
                                        1.dp,
                                        if (isSelectedInMap) accent else Color.Transparent,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .let { mod ->
                                        if (mapMode) mod.clickable {
                                            selectedPadIdx = -1
                                            selectedControlIsKnob = true
                                            selectedControlId = ctrl.id
                                        } else mod
                                    }
                                    .padding(4.dp)
                            ) {
                                RotaryKnob(
                                    label = "${ctrl.id} ${ctrl.label}",
                                    value = ctrl.value,
                                    minValue = ctrl.minVal,
                                    maxValue = ctrl.maxVal,
                                    accentColor = accent,
                                    subLabel = "CC${ctrl.ccNumber}",
                                    onValueChange = { next ->
                                        if (mapMode) {
                                            selectedPadIdx = -1
                                            selectedControlIsKnob = true
                                            selectedControlId = ctrl.id
                                        } else {
                                            onControlChanged(true, ctrl.id, next)
                                        }
                                    },
                                    testTagName = "smk_knob_${ctrl.id.lowercase()}"
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. 4/8 Bank-Switched Slide Faders
        item {
            val bankFaders = if (faderBankB) preset.faders.drop(4).take(4) else preset.faders.take(4)
            HardwarePanel(
                title = "SMK-37 · FADERS ${if (faderBankB) "5–8" else "1–4"}",
                accentColor = RigColors.FmCyan,
                badge = if (faderBankB) "BANK B" else "BANK A",
                headerTrailing = {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        BankPill("BANK A", !faderBankB, "smk_fader_bank_a") { faderBankB = false }
                        BankPill("BANK B", faderBankB, "smk_fader_bank_b") { faderBankB = true }
                    }
                }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    bankFaders.forEach { fader ->
                        val accent = RigColors.accentColor(fader.accent)
                        val isSelectedInMap = mapMode && selectedPadIdx < 0 && !selectedControlIsKnob && selectedControlId == fader.id
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(if (isSelectedInMap) accent.copy(alpha = 0.14f) else Color.Transparent)
                                .border(
                                    1.dp,
                                    if (isSelectedInMap) accent else Color.Transparent,
                                    RoundedCornerShape(8.dp)
                                )
                                .let { mod ->
                                    if (mapMode) mod.clickable {
                                        selectedPadIdx = -1
                                        selectedControlIsKnob = false
                                        selectedControlId = fader.id
                                    } else mod
                                }
                                .padding(4.dp)
                        ) {
                            VerticalFader(
                                label = "${fader.id} ${fader.label}",
                                ccLabel = "CC${fader.ccNumber}",
                                value = fader.value,
                                accentColor = accent,
                                onValueChange = { next ->
                                    if (mapMode) {
                                        selectedPadIdx = -1
                                        selectedControlIsKnob = false
                                        selectedControlId = fader.id
                                    } else {
                                        onControlChanged(false, fader.id, next)
                                    }
                                },
                                testTagName = "smk_fader_${fader.id.lowercase()}"
                            )
                        }
                    }
                }
            }
        }

        // 5. 16 RGB Performance Pads (4x4)
        item {
            HardwarePanel(
                title = "SMK-37 · 16 RGB VELOCITY PADS",
                accentColor = RigColors.SmkEmerald,
                badge = "NOTE · CHORD · M8 MUTE"
            ) {
                for (row in 0 until 4) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 3.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        for (col in 0 until 4) {
                            val padIdx = row * 4 + col
                            val pad = preset.pads.getOrNull(padIdx) ?: continue
                            val accent = RigColors.accentColor(pad.accent)
                            val isLit = when (pad.mode) {
                                PadMode.CC_TOGGLE -> pad.toggled
                                PadMode.M8_MUTE -> pad.noteOrCc in mutedTrackIndices
                                else -> false
                            }
                            val isSelectedInMap = mapMode && selectedPadIdx == padIdx
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(58.dp)
                                    .pointerInput(pad, mapMode) {
                                        detectTapGestures(
                                            onPress = {
                                                if (mapMode) {
                                                    selectedPadIdx = padIdx
                                                } else {
                                                    onPadPress(pad)
                                                    tryAwaitRelease()
                                                    onPadRelease(pad)
                                                }
                                            }
                                        )
                                    }
                                    .testTag("smk_pad_${padIdx + 1}"),
                                color = when {
                                    isSelectedInMap -> RigColors.M8AmberGlow
                                    isLit -> accent.copy(alpha = 0.28f)
                                    else -> RigColors.SurfaceWell
                                },
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(
                                    width = if (isSelectedInMap || isLit) 1.5.dp else 1.dp,
                                    color = when {
                                        isSelectedInMap -> RigColors.M8Amber
                                        isLit -> accent
                                        else -> accent.copy(alpha = 0.4f)
                                    }
                                )
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(6.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = String.format("P%02d", padIdx + 1),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = RigColors.TextMuted
                                        )
                                        Text(
                                            text = pad.mode.label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accent
                                        )
                                    }
                                    Text(
                                        text = pad.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isLit) Color.White else RigColors.TextPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeTogglePill(
    label: String,
    selected: Boolean,
    accent: Color,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (selected) accent.copy(alpha = 0.18f) else RigColors.SurfaceCard)
            .border(1.dp, if (selected) accent else RigColors.BorderHairline, RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (selected) accent else RigColors.TextSecondary
        )
    }
}

@Composable
private fun BankPill(label: String, active: Boolean, tag: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .defaultMinSize(minHeight = 30.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (active) RigColors.FmCyanGlow else RigColors.SurfaceWell)
            .border(1.dp, if (active) RigColors.FmCyan else RigColors.BorderHairline, RoundedCornerShape(6.dp))
            .clickable { onClick() }
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = if (active) RigColors.FmCyan else RigColors.TextSecondary)
    }
}

@Composable
private fun MapStepper(
    title: String,
    value: String,
    accent: Color,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(RigColors.SurfaceWell)
            .border(1.dp, RigColors.BorderHairline, RoundedCornerShape(8.dp)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(width = 30.dp, height = 42.dp)
                .clickable { onMinus() },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Remove, contentDescription = "Decrease $title", tint = RigColors.TextSecondary, modifier = Modifier.size(15.dp))
        }
        Column(modifier = Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(title, style = MaterialTheme.typography.labelSmall, color = RigColors.TextMuted)
            Text(value, style = MaterialTheme.typography.labelMedium, color = accent, maxLines = 1)
        }
        Box(
            modifier = Modifier
                .size(width = 30.dp, height = 42.dp)
                .clickable { onPlus() },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Add, contentDescription = "Increase $title", tint = RigColors.TextSecondary, modifier = Modifier.size(15.dp))
        }
    }
}
